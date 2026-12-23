package lk.agrimarket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.test.context.web.ServletTestExecutionListener;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestExecutionListeners(
        value = {ServletTestExecutionListener.class, DependencyInjectionTestExecutionListener.class},
        mergeMode = TestExecutionListeners.MergeMode.REPLACE_DEFAULTS)
class AgriMarketSecurityAndRulesTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;
    @Autowired JdbcTemplate jdbc;

    record AuthCtx(long userId, String token, Cookie refreshCookie) {}

    private AuthCtx registerAndVerify(String role, String name, String phone, String email, String district,
                                      String city, String businessType, String address) throws Exception {
        var payload = new java.util.LinkedHashMap<String, Object>();
        payload.put("role", role);
        payload.put("fullName", name);
        payload.put("phone", phone);
        payload.put("email", email);
        payload.put("password", "StrongPass123");
        payload.put("district", district);
        payload.put("city", city);
        payload.put("businessType", businessType);
        payload.put("address", address);
        payload.put("preferredLang", "si");
        payload.put("consent", true);

        MvcResult reg = mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode regNode = om.readTree(reg.getResponse().getContentAsString());
        String otp = regNode.get("devOtp").asText();
        long userId = regNode.get("userId").asLong();

        MvcResult ver = mvc.perform(post("/api/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("phone", phone, "code", otp))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode verNode = om.readTree(ver.getResponse().getContentAsString());
        Cookie cookie = ver.getResponse().getCookie("agri_refresh");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isTrue();
        return new AuthCtx(userId, verNode.get("accessToken").asText(), cookie);
    }

    @Test
    void personalDataIsEncryptedAtRestAndHiddenUntilDealAccepted() throws Exception {
        AuthCtx farmer = registerAndVerify("FARMER", "Kamal Silva", "0714445551", "kamal.secret@example.com",
                "ANURADHAPURA", "Mihintale", null, "No 99 Secret Lane Mihintale");
        AuthCtx buyer = registerAndVerify("BUYER", "Metro Veg Mart", "0778889991", "metro.secret@example.com",
                "COLOMBO", "Pettah", "WHOLESALE", "No 12 Hidden Cross St");
        AuthCtx outsider = registerAndVerify("BUYER", "Outsider Shop", "0778889992", null,
                "GAMPAHA", "Negombo", "VEGETABLE_SHOP", "No 5 Beach Rd");

        // 1. Verify database columns are AES-GCM encrypted (plaintext never appears in DB)
        Map<String, Object> rawRow = jdbc.queryForMap(
                "select phone_enc, email_enc, address_enc, password_hash from users where id = ?", farmer.userId());
        assertThat(rawRow.get("phone_enc").toString()).doesNotContain("714445551");
        assertThat(rawRow.get("email_enc").toString()).doesNotContain("kamal.secret");
        assertThat(rawRow.get("address_enc").toString()).doesNotContain("Secret Lane");
        assertThat(rawRow.get("password_hash").toString()).startsWith("$2a$12$");

        // 2. Create listing and verify public endpoints NEVER expose phone, email, or exact street address
        String listingJson = mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + farmer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Green Chilli",
                                "category", "VEGETABLES",
                                "availableQty", 1200,
                                "pricePerKg", 250,
                                "grade", "GRADE_A",
                                "district", "ANURADHAPURA",
                                "city", "Mihintale",
                                "availableDate", LocalDate.now().toString(),
                                "description", "Fresh harvest"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(listingJson).doesNotContain("714445551", "kamal.secret", "Secret Lane");
        long listingId = om.readTree(listingJson).get("id").asLong();

        String pubProfile = mvc.perform(get("/api/users/" + farmer.userId()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(pubProfile).doesNotContain("714445551", "kamal.secret", "Secret Lane");

        // 3. Pending offer STILL hides counterpartPhone
        String offerJson = mvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "listingId", listingId,
                                "quantity", 500,
                                "pricePerKg", 240,
                                "inspectionAgreed", true))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode offerNode = om.readTree(offerJson);
        assertThat(offerNode.get("counterpartPhone").isNull()).isTrue();
        long offerId = offerNode.get("id").asLong();

        // 4. Outsider cannot view private offer (IDOR -> 404)
        mvc.perform(get("/api/offers/" + offerId)
                        .header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isNotFound());

        // 5. Farmer accepts offer -> contact phone is now revealed ONLY to the two deal parties
        String acceptedJson = mvc.perform(post("/api/offers/" + offerId + "/accept")
                        .header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(om.readTree(acceptedJson).get("counterpartPhone").asText()).isEqualTo("+94778889991");

        String buyerOfferView = mvc.perform(get("/api/offers/" + offerId)
                        .header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(om.readTree(buyerOfferView).get("counterpartPhone").asText()).isEqualTo("+94714445551");
    }

    @Test
    void enforcesSingleFarmerPerOrderNegotiationAndStockReservation() throws Exception {
        AuthCtx farmerSmall = registerAndVerify("FARMER", "Farmer A", "0715550001", null,
                "ANURADHAPURA", "Kekirawa", null, null);
        AuthCtx farmerLarge = registerAndVerify("FARMER", "Farmer C", "0715550003", null,
                "ANURADHAPURA", "Nochchiyagama", null, null);
        AuthCtx buyer = registerAndVerify("BUYER", "Super Buyer", "0775550009", null,
                "ANURADHAPURA", "New Town", "SUPERMARKET", null);

        // Farmer A has 400 kg; Farmer C has 1200 kg (exact PDF §10 scenario)
        long smallListingId = om.readTree(mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + farmerSmall.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Green Chilli", "category", "VEGETABLES",
                                "availableQty", 400, "pricePerKg", 250, "grade", "GRADE_A",
                                "district", "ANURADHAPURA", "city", "Kekirawa",
                                "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        long largeListingId = om.readTree(mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + farmerLarge.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Green Chilli", "category", "VEGETABLES",
                                "availableQty", 1200, "pricePerKg", 250, "grade", "GRADE_A",
                                "district", "ANURADHAPURA", "city", "Nochchiyagama",
                                "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        // Buyer posts 1000 kg requirement
        long reqId = om.readTree(mvc.perform(post("/api/requirements")
                        .header("Authorization", "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Green Chilli", "category", "VEGETABLES",
                                "quantity", 1000, "maxPrice", 250, "grade", "GRADE_A",
                                "district", "ANURADHAPURA", "requiredDate", LocalDate.now().plusDays(5).toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        // Farmer A (400 kg) CANNOT answer the 1000 kg requirement
        mvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + farmerSmall.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "listingId", smallListingId, "requirementId", reqId,
                                "quantity", 400, "pricePerKg", 245))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("CANNOT_SUPPLY_FULL"));

        // Farmer C (1200 kg) offers 1000 kg @ Rs. 250 -> Buyer counters 230 -> Farmer counters 240 -> Buyer accepts
        long o1 = om.readTree(mvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + farmerLarge.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "listingId", largeListingId, "requirementId", reqId,
                                "quantity", 1000, "pricePerKg", 250, "inspectionAgreed", true))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        long o2 = om.readTree(mvc.perform(post("/api/offers/" + o1 + "/counter")
                        .header("Authorization", "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("quantity", 1000, "pricePerKg", 230))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        long o3 = om.readTree(mvc.perform(post("/api/offers/" + o2 + "/counter")
                        .header("Authorization", "Bearer " + farmerLarge.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("quantity", 1000, "pricePerKg", 240))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        JsonNode accepted = om.readTree(mvc.perform(post("/api/offers/" + o3 + "/accept")
                        .header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long orderId = accepted.get("orderId").asLong();

        // Thread has all 3 steps in chronological order
        mvc.perform(get("/api/offers/" + o3 + "/thread")
                        .header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3));

        // Farmer confirms order -> stock drops from 1200 to 200
        mvc.perform(post("/api/orders/" + orderId + "/confirm")
                        .header("Authorization", "Bearer " + farmerLarge.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.qtyReserved").value(true))
                .andExpect(jsonPath("$.inspectionAgreed").value(true));

        mvc.perform(get("/api/listings/" + largeListingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQty").value(200.0));

        // Cancel order -> stock returns to 1200
        mvc.perform(post("/api/orders/" + orderId + "/cancel")
                        .header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(get("/api/listings/" + largeListingId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableQty").value(1200.0));
    }

    @Test
    void deliveryTrackingFlowIsFarmerControlledAndSafe() throws Exception {
        AuthCtx farmer = registerAndVerify("FARMER", "Ship Farmer", "0717770001", null, "KANDY", "Gampola", null, null);
        AuthCtx buyer = registerAndVerify("BUYER", "Ship Buyer", "0777770002", null, "COLOMBO", "Pettah", "WHOLESALE", null);
        AuthCtx outsider = registerAndVerify("BUYER", "Ship Outsider", "0777770003", null, "GALLE", "Galle", "RESTAURANT", null);

        long listingId = om.readTree(mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + farmer.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("productName", "Carrot", "category", "VEGETABLES",
                                "availableQty", 500, "pricePerKg", 300, "district", "KANDY", "city", "Gampola",
                                "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long offerId = om.readTree(mvc.perform(post("/api/offers")
                        .header("Authorization", "Bearer " + buyer.token()).contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of("listingId", listingId, "quantity", 100, "pricePerKg", 290))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long orderId = om.readTree(mvc.perform(post("/api/offers/" + offerId + "/accept")
                        .header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("orderId").asLong();

        Map<String, Object> req = Map.of("provider", "PICKME_FLASH", "trackingRef", "PMF-1001",
                "trackingUrl", "https://example.com/track/PMF-1001", "driverName", "Nuwan", "driverPhone", "0719990000");

        // cannot arrange delivery before the order is confirmed
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(req))).andExpect(status().isConflict());
        mvc.perform(post("/api/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk());

        // even after confirmation, cannot pack without 40% deposit and cannot ship via courier without 100% payment
        mvc.perform(post("/api/orders/" + orderId + "/processing").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("DEPOSIT_REQUIRED"));
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(req)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("DEPOSIT_REQUIRED"));

        // buyer pays 40% deposit via card -> packing unlocks, but PickMe shipping still requires remaining 60%
        mvc.perform(post("/api/orders/" + orderId + "/payments").header("Authorization", "Bearer " + buyer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stage\":\"DEPOSIT_40\",\"method\":\"CARD_PAYMENT\",\"cardHolder\":\"Ship Buyer\",\"cardLast4\":\"4242\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.depositSatisfied").value(true))
                .andExpect(jsonPath("$.fullyPaid").value(false));
        mvc.perform(post("/api/orders/" + orderId + "/processing").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PROCESSING"));
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(req)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PAYMENT_REQUIRED_BEFORE_DISPATCH"));

        // buyer pays remaining 60% balance -> full payment unlocked!
        mvc.perform(post("/api/orders/" + orderId + "/payments").header("Authorization", "Bearer " + buyer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"stage\":\"BALANCE_60\",\"method\":\"CARD_PAYMENT\",\"cardHolder\":\"Ship Buyer\",\"cardLast4\":\"4242\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullyPaid").value(true));

        // buyer cannot dispatch; javascript: links are rejected
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + buyer.token())
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(req))).andExpect(status().isForbidden());
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("provider", "HELAGO", "trackingUrl", "javascript:alert(1)"))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INVALID_TRACKING_URL"));

        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsString(req)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CREATED"))
                .andExpect(jsonPath("$.providerApiConnected").value(false));

        // driver phone is encrypted at rest
        assertThat(jdbc.queryForObject("select driver_phone_enc from shipments where order_id = ?", String.class, orderId))
                .doesNotContain("719990000");

        // outsider cannot see it; buyer can
        mvc.perform(get("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + outsider.token()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.trackingRef").value("PMF-1001"));

        // milestones only move forward
        mvc.perform(post("/api/orders/" + orderId + "/shipment/events").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_TRANSIT\",\"locationText\":\"Kandy\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_TRANSIT"));
        mvc.perform(post("/api/orders/" + orderId + "/shipment/events").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PICKED_UP\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("INVALID_TRANSITION"));
        mvc.perform(post("/api/orders/" + orderId + "/shipment/events").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.events.length()").value(3));
    }

    @Test
    void enforcesDepositPackingCourierSplitBankPrivacyAndCashMeetup() throws Exception {
        AuthCtx farmer = registerAndVerify("FARMER", "Bank Farmer", "0718880001", null, "ANURADHAPURA", "Kekirawa", null, null);
        AuthCtx buyer = registerAndVerify("BUYER", "Meetup Buyer", "0778880002", null, "ANURADHAPURA", "New Town", "SUPERMARKET", null);
        AuthCtx outsider = registerAndVerify("BUYER", "Other Buyer", "0778880003", null, "COLOMBO", "Fort", "WHOLESALE", null);

        // Farmer saves bank payout details -> encrypted at rest and hidden from public endpoints
        mvc.perform(put("/api/me").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of(
                        "fullName", "Bank Farmer", "district", "ANURADHAPURA", "city", "Kekirawa",
                        "preferredLang", "si", "bankName", "Bank of Ceylon", "bankBranch", "Kekirawa",
                        "bankHolder", "Bank Farmer", "bankAccount", "8009998881"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bankAccount").value("8009998881"));

        String rawBankEnc = jdbc.queryForObject("select bank_account_enc from users where id = ?", String.class, farmer.userId());
        assertThat(rawBankEnc).doesNotContain("8009998881");
        String publicUser = mvc.perform(get("/api/users/" + farmer.userId())).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(publicUser).doesNotContain("8009998881", "Bank of Ceylon");

        // Create Rs. 20,000 order (100 kg * Rs. 200) -> 40% mandatory deposit = Rs. 8,000
        long listingId = om.readTree(mvc.perform(post("/api/listings")
                .header("Authorization", "Bearer " + farmer.token()).contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("productName", "Red Onion", "category", "VEGETABLES",
                        "availableQty", 300, "pricePerKg", 200, "district", "ANURADHAPURA", "city", "Kekirawa",
                        "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long offerId = om.readTree(mvc.perform(post("/api/offers")
                .header("Authorization", "Bearer " + buyer.token()).contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("listingId", listingId, "quantity", 100, "pricePerKg", 200))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        long orderId = om.readTree(mvc.perform(post("/api/offers/" + offerId + "/accept")
                .header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("orderId").asLong();

        // Bank account stays hidden before order is CONFIRMED
        mvc.perform(get("/api/orders/" + orderId + "/payments").header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.farmerBank").isEmpty());

        mvc.perform(post("/api/orders/" + orderId + "/confirm").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk());

        // Set 50/50 split courier fee Rs. 1,200 added to farmer bill -> buyer share 600, total payable 20,600
        mvc.perform(put("/api/orders/" + orderId + "/courier-fee").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"courierFee\":1200,\"courierPayer\":\"SPLIT_50_50\",\"courierPaymentMode\":\"PAY_TO_FARMER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.buyerCourierShare").value(600.0))
                .andExpect(jsonPath("$.farmerCourierShare").value(600.0))
                .andExpect(jsonPath("$.buyerPayableToFarmer").value(20600.0))
                .andExpect(jsonPath("$.depositRequired").value(8000.0))
                .andExpect(jsonPath("$.farmerBank.accountNumber").value("8009998881"));

        // Buyer submits 40% deposit via Online Bank Transfer + private slip image
        JsonNode afterSub = om.readTree(mvc.perform(post("/api/orders/" + orderId + "/payments")
                .header("Authorization", "Bearer " + buyer.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stage\":\"DEPOSIT_40\",\"method\":\"ONLINE_TRANSFER\",\"referenceNo\":\"CEFT-7711\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long pay1Id = afterSub.get("payments").get(0).get("id").asLong();

        BufferedImage slipImg = new BufferedImage(24, 24, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(slipImg, "png", baos);
        MockMultipartFile slip = new MockMultipartFile("file", "slip.png", "image/png", baos.toByteArray());
        mvc.perform(multipart("/api/orders/" + orderId + "/payments/" + pay1Id + "/slip").file(slip)
                .header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk());

        // Private slip cannot be viewed by an outsider OR via public /api/files/
        String slipName = jdbc.queryForObject("select slip_file from order_payments where id = ?", String.class, pay1Id);
        mvc.perform(get("/api/files/" + slipName)).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderId + "/payments/" + pay1Id + "/slip")
                .header("Authorization", "Bearer " + outsider.token())).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/" + orderId + "/payments/" + pay1Id + "/slip")
                .header("Authorization", "Bearer " + farmer.token())).andExpect(status().isOk());

        // Unverified transfer still blocks packing; once farmer confirms receipt, packing & meetup pickup unlock!
        mvc.perform(post("/api/orders/" + orderId + "/processing").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/orders/" + orderId + "/payments/" + pay1Id + "/verify")
                .header("Authorization", "Bearer " + farmer.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approved\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.depositSatisfied").value(true));

        // Unilateral cancel is blocked once money is confirmed
        mvc.perform(post("/api/orders/" + orderId + "/cancel").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PAYMENT_ALREADY_MADE"));

        mvc.perform(post("/api/orders/" + orderId + "/processing").header("Authorization", "Bearer " + farmer.token()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/orders/" + orderId + "/shipment").header("Authorization", "Bearer " + farmer.token())
                .contentType(MediaType.APPLICATION_JSON).content("{\"provider\":\"BUYER_PICKUP\"}"))
                .andExpect(status().isOk());

        // Cannot complete order before remaining Rs. 12,600 is paid; settle Cash-in-Hand at meetup!
        mvc.perform(post("/api/orders/" + orderId + "/complete").header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error").value("PAYMENT_INCOMPLETE"));

        JsonNode cashSub = om.readTree(mvc.perform(post("/api/orders/" + orderId + "/payments")
                .header("Authorization", "Bearer " + buyer.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"stage\":\"BALANCE_60\",\"method\":\"CASH_ON_MEETUP\",\"note\":\"Handed cash at farm gate\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        long pay2Id = cashSub.get("payments").get(1).get("id").asLong();

        mvc.perform(post("/api/orders/" + orderId + "/payments/" + pay2Id + "/verify")
                .header("Authorization", "Bearer " + farmer.token()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"approved\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullyPaid").value(true));

        mvc.perform(post("/api/orders/" + orderId + "/complete").header("Authorization", "Bearer " + buyer.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void enforcesRbacIdorSafeUploadsTokenTheftAndErasure() throws Exception {
        AuthCtx farmer1 = registerAndVerify("FARMER", "Farmer One", "0716660001", null,
                "KANDY", "Peradeniya", null, null);
        AuthCtx farmer2 = registerAndVerify("FARMER", "Farmer Two", "0716660002", null,
                "MATALE", "Dambulla", null, null);
        AuthCtx buyer = registerAndVerify("BUYER", "Buyer One", "0776660003", null,
                "COLOMBO", "Nugegoda", "RESTAURANT", null);

        // RBAC: buyer cannot create listing, non-admin cannot read admin dashboard
        mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + buyer.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Tomato", "category", "VEGETABLES",
                                "availableQty", 100, "pricePerKg", 150,
                                "district", "COLOMBO", "city", "Nugegoda",
                                "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/admin/dashboard")
                        .header("Authorization", "Bearer " + farmer1.token()))
                .andExpect(status().isForbidden());

        long l1 = om.readTree(mvc.perform(post("/api/listings")
                        .header("Authorization", "Bearer " + farmer1.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(om.writeValueAsString(Map.of(
                                "productName", "Tomato", "category", "VEGETABLES",
                                "availableQty", 100, "pricePerKg", 150,
                                "district", "KANDY", "city", "Peradeniya",
                                "availableDate", LocalDate.now().toString()))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("id").asLong();

        // IDOR: farmer2 cannot modify farmer1's listing
        mvc.perform(patch("/api/listings/" + l1 + "/price")
                        .header("Authorization", "Bearer " + farmer2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pricePerKg\": 10}"))
                .andExpect(status().isNotFound());

        // Safe uploads: script disguised as .jpg is rejected; valid PNG is re-encoded to safe .jpg
        MockMultipartFile evil = new MockMultipartFile("file", "evil.jpg", "image/jpeg",
                "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/listings/" + l1 + "/images").file(evil)
                        .header("Authorization", "Bearer " + farmer1.token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("FILE_TYPE"));

        BufferedImage img = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        MockMultipartFile good = new MockMultipartFile("file", "crop.png", "image/png", baos.toByteArray());
        String withImg = mvc.perform(multipart("/api/listings/" + l1 + "/images").file(good)
                        .header("Authorization", "Bearer " + farmer1.token()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String imgUrl = om.readTree(withImg).get("images").get(0).asText();
        mvc.perform(get(imgUrl)).andExpect(status().isOk()).andExpect(header().string("X-Content-Type-Options", "nosniff"));

        // Path traversal attempts -> rejected by Spring Security StrictHttpFirewall (400) and filename allow-list (404)
        mvc.perform(get("/api/files/..%2F..%2Fpom.xml")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/files/not-a-valid-uuid.jpg")).andExpect(status().isNotFound());

        // Refresh token rotation + reuse theft detection
        MvcResult refreshed = mvc.perform(post("/api/auth/refresh")
                        .cookie(buyer.refreshCookie())
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk()).andReturn();
        Cookie rotatedCookie = refreshed.getResponse().getCookie("agri_refresh");
        // Presenting the old (already used) cookie revokes the entire session family!
        mvc.perform(post("/api/auth/refresh")
                        .cookie(buyer.refreshCookie())
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/refresh")
                        .cookie(rotatedCookie)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized());

        // Re-registering an unverified phone number updates pending registration and issues a fresh OTP (no 409 lock-out)
        var unverifiedPayload = new java.util.LinkedHashMap<String, Object>();
        unverifiedPayload.put("role", "FARMER");
        unverifiedPayload.put("fullName", "Retry Farmer");
        unverifiedPayload.put("phone", "0716669999");
        unverifiedPayload.put("password", "StrongPass123");
        unverifiedPayload.put("district", "KANDY");
        unverifiedPayload.put("city", "Gampola");
        unverifiedPayload.put("preferredLang", "si");
        unverifiedPayload.put("consent", true);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(unverifiedPayload))).andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(unverifiedPayload))).andExpect(status().isOk());

        // Right to erasure wipes personal data and revokes bearer access immediately
        mvc.perform(post("/api/me/delete")
                        .header("Authorization", "Bearer " + farmer2.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"StrongPass123\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/me")
                        .header("Authorization", "Bearer " + farmer2.token()))
                .andExpect(status().isUnauthorized());
    }
}
