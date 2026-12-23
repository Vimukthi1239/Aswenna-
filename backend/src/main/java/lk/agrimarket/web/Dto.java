package lk.agrimarket.web;

import jakarta.validation.constraints.*;
import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** API request/response shapes. Responses to other users never include phone, email or address. */
public final class Dto {
    private Dto() {}

    // ---------- responses ----------
    public record PageDto<T>(List<T> items, int page, int size, long total, int totalPages) {}

    /** What any other user is allowed to see about someone. */
    public record PublicUser(Long id, Role role, String name, District district, String city,
                             BusinessType businessType, String photoUrl, String profileDetails,
                             Instant memberSince, boolean phoneVerified, long completedOrders,
                             Double avgRating, long reviewCount, Long activeListings) {}

    /** The signed-in user's own data (decrypted). */
    public record Me(Long id, Role role, String name, String phone, String email, District district, String city,
                     BusinessType businessType, String address, String profileDetails, String photoUrl,
                     String preferredLang, boolean phoneVerified, Instant memberSince,
                     String bankName, String bankBranch, String bankHolder, String bankAccount) {}

    public record ListingDto(Long id, String productName, Category category, BigDecimal availableQty,
                             BigDecimal pricePerKg, Grade grade, District district, String city,
                             LocalDate availableDate, String description, ListingStatus status,
                             List<String> images, PublicUser farmer, Instant createdAt, Instant updatedAt) {}

    public record RequirementDto(Long id, String productName, Category category, BigDecimal quantity,
                                 BigDecimal maxPrice, Grade grade, District district, String city,
                                 LocalDate requiredDate, String description, RequirementStatus status,
                                 PublicUser buyer, Instant createdAt) {}

    public record OfferDto(Long id, Long parentOfferId, Long listingId, String productName,
                           BigDecimal listedPricePerKg, Long requirementId, PublicUser buyer, PublicUser farmer,
                           Side madeBy, BigDecimal quantity, BigDecimal pricePerKg, BigDecimal totalAmount,
                           OfferStatus status, String message, String deliveryLocation, LocalDate agreedDate,
                           boolean inspectionAgreed, Instant createdAt, Instant expiresAt, Long orderId,
                           boolean canRespond, String counterpartPhone) {}

    public record OrderDto(Long id, String orderNo, Long offerId, Long listingId, PublicUser buyer, PublicUser farmer,
                           String productName, BigDecimal quantity, BigDecimal pricePerKg, BigDecimal totalAmount,
                           String deliveryLocation, LocalDate agreedDate, boolean inspectionAgreed, OrderStatus status,
                           boolean qtyReserved, Instant createdAt, Instant updatedAt, String counterpartPhone,
                           boolean reviewed) {}

    public record ConversationDto(Long id, String subject, PublicUser other, Long listingId, Long requirementId,
                                  String lastMessage, Instant lastMessageAt, long unread) {}

    public record MessageDto(Long id, Long senderId, String body, Instant createdAt) {}

    public record NotificationDto(Long id, String type, String text, String link, boolean read, Instant createdAt) {}

    public record ReviewDto(Long id, Long orderId, String reviewerName, int rating, String comment, Instant createdAt) {}

    public record SavedSearchDto(Long id, String productName, District district) {}

    public record PriceInsight(String product, BigDecimal avgPerKg, BigDecimal avgInDistrict,
                               BigDecimal minPerKg, BigDecimal maxPerKg) {}

    public record AuthResponse(String accessToken, long expiresInSeconds, Me user) {}

    public record RegisterResponse(Long userId, boolean otpRequired, String devOtp) {}

    // ---------- requests ----------
    public record RegisterRequest(
            @NotNull Role role,
            @NotBlank @Size(max = 150) String fullName,
            @NotBlank @Size(max = 20) String phone,
            @Email @Size(max = 150) String email,
            @NotBlank @Size(min = 8, max = 72) String password,
            @NotNull District district,
            @NotBlank @Size(max = 100) String city,
            BusinessType businessType,
            @Size(max = 300) String address,
            @Size(max = 1000) String profileDetails,
            @Pattern(regexp = "si|ta|en") String preferredLang,
            @AssertTrue(message = "Consent is required") boolean consent) {}

    public record VerifyOtpRequest(@NotBlank String phone, @NotBlank @Pattern(regexp = "\\d{6}") String code) {}

    public record PhoneRequest(@NotBlank String phone) {}

    public record LoginRequest(@NotBlank String phone, @NotBlank String password) {}

    public record UpdateProfileRequest(
            @NotBlank @Size(max = 150) String fullName,
            @Email @Size(max = 150) String email,
            @NotNull District district,
            @NotBlank @Size(max = 100) String city,
            BusinessType businessType,
            @Size(max = 300) String address,
            @Size(max = 1000) String profileDetails,
            @Pattern(regexp = "si|ta|en") String preferredLang,
            @Size(max = 80) String bankName,
            @Size(max = 80) String bankBranch,
            @Size(max = 150) String bankHolder,
            @Size(max = 40) String bankAccount) {}

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 72) String newPassword) {}

    public record DeleteAccountRequest(@NotBlank String password) {}

    public record ListingRequest(
            @NotBlank @Size(max = 100) String productName,
            @NotNull Category category,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal availableQty,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal pricePerKg,
            Grade grade,
            @NotNull District district,
            @NotBlank @Size(max = 100) String city,
            @NotNull LocalDate availableDate,
            @Size(max = 2000) String description) {}

    public record QuantityRequest(@NotNull @DecimalMin("0.00") @Digits(integer = 9, fraction = 2) BigDecimal availableQty) {}

    public record PriceRequest(@NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal pricePerKg) {}

    public record ListingStatusRequest(@NotNull ListingStatus status) {}

    public record RequirementRequest(
            @NotBlank @Size(max = 100) String productName,
            @NotNull Category category,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal quantity,
            @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal maxPrice,
            Grade grade,
            @NotNull District district,
            @Size(max = 100) String city,
            @NotNull LocalDate requiredDate,
            @Size(max = 2000) String description) {}

    public record RequirementStatusRequest(@NotNull RequirementStatus status) {}

    /** Buyer -> listing (requirementId null) or Farmer -> requirement (requirementId + listingId set). */
    public record CreateOfferRequest(
            @NotNull Long listingId,
            Long requirementId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal quantity,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal pricePerKg,
            @Size(max = 1000) String message,
            @Size(max = 200) String deliveryLocation,
            LocalDate agreedDate,
            Boolean inspectionAgreed) {}

    public record CounterOfferRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal quantity,
            @NotNull @DecimalMin("0.01") @Digits(integer = 9, fraction = 2) BigDecimal pricePerKg,
            @Size(max = 1000) String message,
            @Size(max = 200) String deliveryLocation,
            LocalDate agreedDate,
            Boolean inspectionAgreed) {}

    public record StartConversationRequest(@NotNull Long otherUserId, Long listingId, Long requirementId,
                                           @NotBlank @Size(max = 2000) String message) {}

    public record SendMessageRequest(@NotBlank @Size(max = 2000) String body) {}

    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {}

    public record ReportRequest(Long targetUserId, Long targetListingId, @NotNull ReportReason reason,
                                @Size(max = 1000) String details) {}

    public record ResolveReportRequest(@NotNull Boolean actionTaken, @Size(max = 500) String resolution) {}

    public record SavedSearchRequest(@NotBlank @Size(max = 100) String productName, District district) {}

    public record AdminUserDto(Long id, Role role, String name, District district, String city,
                               UserStatus status, boolean phoneVerified, Instant createdAt, Instant lastActiveAt) {}

    public record ReportDto(Long id, Long reporterId, String reporterName, Long targetUserId, String targetUserName,
                            Long targetListingId, String targetListingTitle, ReportReason reason, String details,
                            ReportStatus status, Instant createdAt, String resolution) {}

    public record AuditDto(Long id, Long actorId, String action, String targetType, Long targetId,
                           String details, Instant createdAt) {}

    // ---------- delivery tracking ----------
    public record ShipmentEventDto(ShipmentStatus status, String note, String locationText, Instant createdAt) {}

    public record ShipmentDto(Long id, Long orderId, DeliveryProvider provider, ShipmentStatus status,
                              String trackingRef, String trackingUrl, String driverName, String driverPhone,
                              String vehicleNo, LocalDate estimatedDate, boolean providerApiConnected,
                              List<ShipmentEventDto> events) {}

    public record ShipmentRequest(
            @NotNull DeliveryProvider provider,
            @Size(max = 60) String trackingRef,
            @Size(max = 300) String trackingUrl,
            @Size(max = 100) String driverName,
            @Size(max = 20) String driverPhone,
            @Size(max = 20) String vehicleNo,
            LocalDate estimatedDate) {}

    public record ShipmentEventRequest(@NotNull ShipmentStatus status, @Size(max = 300) String note,
                                       @Size(max = 100) String locationText) {}

    // ---------- order payments, 40% packing deposit & courier fees ----------
    public record FarmerBankDto(String bankName, String bankBranch, String accountHolder, String accountNumber) {}

    public record PaymentTxDto(Long id, PaymentStage stage, PaymentMethod method, PaymentTxStatus status,
                               BigDecimal amount, String referenceNo, String cardLast4, boolean hasSlip,
                               String note, String rejectionNote, Instant createdAt, Instant verifiedAt) {}

    public record OrderPaymentSummaryDto(
            Long orderId,
            BigDecimal goodsTotal,
            BigDecimal depositRequired,
            BigDecimal courierFee,
            CourierPayer courierPayer,
            CourierPaymentMode courierPaymentMode,
            String courierNote,
            BigDecimal buyerCourierShare,
            BigDecimal farmerCourierShare,
            BigDecimal buyerPayableToFarmer,
            BigDecimal verifiedPaidAmount,
            BigDecimal pendingAmount,
            BigDecimal remainingToFarmer,
            boolean depositSatisfied,
            boolean fullyPaid,
            boolean cardSandboxMode,
            FarmerBankDto farmerBank,
            List<PaymentTxDto> payments) {}

    public record CourierFeeRequest(
            @NotNull @DecimalMin("0.00") @Digits(integer = 9, fraction = 2) BigDecimal courierFee,
            @NotNull CourierPayer courierPayer,
            @NotNull CourierPaymentMode courierPaymentMode,
            @Size(max = 250) String courierNote) {}

    /**
     * Submit a payment for an order.
     * Note: raw card PAN/CVV are NEVER accepted here — for CARD_PAYMENT only cardHolder + last4/gatewayToken are used.
     */
    public record SubmitPaymentRequest(
            @NotNull PaymentStage stage,
            @NotNull PaymentMethod method,
            @DecimalMin("0.01") @Digits(integer = 11, fraction = 2) BigDecimal customAmount,
            @Size(max = 100) String referenceNo,
            @Pattern(regexp = "\\d{4}") String cardLast4,
            @Size(max = 120) String cardHolder,
            @Size(max = 400) String note) {}

    public record VerifyPaymentRequest(@NotNull Boolean approved, @Size(max = 300) String rejectionNote) {}

    public record DashboardDto(long totalFarmers, long totalBuyers, long totalListings, long activeListings,
                               long totalRequirements, long totalOffers, long totalOrders, long activeUsers7d,
                               long reportedUsers, long reportedListings, long openReports, long disputedOrders) {}
}
