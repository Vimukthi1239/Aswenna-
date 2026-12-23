package lk.agrimarket.service;

import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Optional sample marketplace data when running with profile "demo". Never active in prod. */
@Component
@Profile("demo")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private final Repos.Users users;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final CryptoService crypto;
    private final PasswordEncoder encoder;

    public DemoDataSeeder(Repos.Users users, Repos.Listings listings, Repos.Requirements requirements,
                          CryptoService crypto, PasswordEncoder encoder) {
        this.users = users; this.listings = listings; this.requirements = requirements;
        this.crypto = crypto; this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (listings.count() > 0) return;

        User f1 = makeUser(Role.FARMER, "Sunil Bandara", "+94711000001", District.ANURADHAPURA, "Thambuttegama",
                null, "No. 14, Wewa Road, Thambuttegama", "12 years cultivating chilli, pumpkin and maize.");
        User f2 = makeUser(Role.FARMER, "Nimalasiri Perera", "+94711000002", District.NUWARA_ELIYA, "Kandapola",
                null, "Upper Estate Lane, Kandapola", "Up-country fresh vegetables harvested daily.");
        User f3 = makeUser(Role.FARMER, "K. Sivakumar", "+94711000003", District.JAFFNA, "Chavakachcheri",
                null, "Temple Street, Chavakachcheri", "Red onion, mango and palmyrah produce grower.");
        User f4 = makeUser(Role.FARMER, "Chaminda Rathnayake", "+94711000004", District.KURUNEGALA, "Kuliyapitiya",
                null, "Pannala Road, Kuliyapitiya", "Coconut and spice estate supplier.");

        User b1 = makeUser(Role.BUYER, "Lanka Fresh Mart", "+94772000001", District.COLOMBO, "Pettah",
                BusinessType.WHOLESALE, "4th Cross Street, Colombo 11", "Daily wholesale vegetable & spice buyer.");
        User b2 = makeUser(Role.BUYER, "Rajarata Super Center", "+94772000002", District.ANURADHAPURA, "New Town",
                BusinessType.SUPERMARKET, "Main Street, Anuradhapura", "Regional supermarket chain sourcing directly from farmers.");
        User b3 = makeUser(Role.BUYER, "Hillside Spice Exports", "+94772000003", District.KANDY, "Peradeniya",
                BusinessType.FOOD_PROCESSING, "Gannoruwa Road, Peradeniya", "Food processing & dehydration facility.");

        addListing(f1, "Green Chilli", Category.VEGETABLES, "1200", "250", Grade.GRADE_A,
                "Freshly picked Thambuttegama green chilli, sorted and bagged in 25kg sacks.");
        addListing(f1, "Pumpkin", Category.VEGETABLES, "2500", "95", Grade.GRADE_A,
                "Dry-zone sweet pumpkin ready for immediate wholesale collection.");
        addListing(f2, "Carrot", Category.VEGETABLES, "900", "310", Grade.GRADE_A,
                "Washed Kandapola Grade-A carrots harvested this morning.");
        addListing(f2, "Leeks", Category.VEGETABLES, "650", "240", Grade.ORGANIC,
                "Compost-grown up-country leeks, clean white stems.");
        addListing(f3, "Red Onion", Category.VEGETABLES, "1500", "380", Grade.GRADE_A,
                "Cured Jaffna red onion with strong aroma and dry outer skin.");
        addListing(f4, "King Coconut & Mature Coconut", Category.COCONUT_PRODUCTS, "3000", "165", Grade.GRADE_A,
                "Dehusked mature coconuts priced per kg equivalent.");
        addListing(f4, "Black Pepper", Category.SPICES, "320", "1850", Grade.ORGANIC,
                "Sun-dried high-piperine whole black pepper.");

        addRequirement(b2, "Green Chilli", Category.VEGETABLES, "1000", "255", Grade.GRADE_A,
                District.ANURADHAPURA, "New Town", 5, "Looking for single-farm clean batch for weekly store distribution.");
        addRequirement(b1, "Carrot", Category.VEGETABLES, "800", "320", Grade.GRADE_A,
                District.NUWARA_ELIYA, null, 4, "Need early-morning load ready at collection point.");
        addRequirement(b1, "Red Onion", Category.VEGETABLES, "1200", "395", Grade.GRADE_A,
                District.JAFFNA, null, 7, "Dry, well-cured bulbs only.");
        addRequirement(b3, "Black Pepper", Category.SPICES, "250", "1900", Grade.ORGANIC,
                District.KANDY, "Peradeniya", 10, "Moisture below 12%, pre-delivery sample inspection preferred.");

        log.info("Demo marketplace data seeded (Demo password for sample accounts: Demo12345)");
    }

    private User makeUser(Role role, String name, String phone, District district, String city,
                          BusinessType bt, String address, String details) {
        String hash = crypto.blindIndex(phone);
        var existing = users.findByPhoneHash(hash);
        if (existing.isPresent()) return existing.get();
        Instant now = Instant.now();
        User u = new User();
        u.setRole(role);
        u.setFullName(name);
        u.setPhoneHash(hash);
        u.setPhoneEnc(crypto.encrypt(phone));
        u.setPasswordHash(encoder.encode("Demo12345"));
        u.setDistrict(district);
        u.setCity(city);
        u.setBusinessType(bt);
        u.setAddressEnc(crypto.encrypt(address));
        u.setProfileDetails(details);
        u.setStatus(UserStatus.ACTIVE);
        u.setPhoneVerified(true);
        u.setPreferredLang("si");
        u.setConsentAt(now);
        u.setCreatedAt(now);
        u.setLastActiveAt(now);
        if (role == Role.FARMER) {
            u.setBankName("Bank of Ceylon");
            u.setBankBranch(city);
            u.setBankHolder(name);
            u.setBankAccountEnc(crypto.encrypt("80012345" + phone.substring(phone.length() - 2)));
        }
        return users.save(u);
    }

    private void addListing(User farmer, String name, Category cat, String qty, String price, Grade grade, String desc) {
        Instant now = Instant.now();
        Listing l = new Listing();
        l.setFarmer(farmer);
        l.setProductName(name);
        l.setCategory(cat);
        l.setAvailableQty(new BigDecimal(qty));
        l.setPricePerKg(new BigDecimal(price));
        l.setGrade(grade);
        l.setDistrict(farmer.getDistrict());
        l.setCity(farmer.getCity());
        l.setAvailableDate(LocalDate.now());
        l.setDescription(desc);
        l.setStatus(ListingStatus.ACTIVE);
        l.setCreatedAt(now);
        l.setUpdatedAt(now);
        listings.save(l);
    }

    private void addRequirement(User buyer, String name, Category cat, String qty, String maxPrice, Grade grade,
                                District district, String city, int daysAhead, String desc) {
        Requirement r = new Requirement();
        r.setBuyer(buyer);
        r.setProductName(name);
        r.setCategory(cat);
        r.setQuantity(new BigDecimal(qty));
        r.setMaxPrice(new BigDecimal(maxPrice));
        r.setGrade(grade);
        r.setDistrict(district);
        r.setCity(city);
        r.setRequiredDate(LocalDate.now().plusDays(daysAhead));
        r.setDescription(desc);
        r.setStatus(RequirementStatus.OPEN);
        r.setCreatedAt(Instant.now());
        requirements.save(r);
    }
}
