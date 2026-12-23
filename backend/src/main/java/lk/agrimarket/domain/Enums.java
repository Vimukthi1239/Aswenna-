package lk.agrimarket.domain;

public final class Enums {
    private Enums() {}

    public enum Role { FARMER, BUYER, ADMIN }

    public enum UserStatus { PENDING_VERIFICATION, ACTIVE, SUSPENDED, DELETED }

    public enum ListingStatus { ACTIVE, SOLD, UNAVAILABLE, REMOVED }

    public enum RequirementStatus { OPEN, FULFILLED, CLOSED, REMOVED }

    public enum OfferStatus { PENDING, ACCEPTED, REJECTED, COUNTER_OFFERED, EXPIRED }

    public enum Side { BUYER, FARMER }

    public enum OrderStatus { PENDING_CONFIRMATION, CONFIRMED, PROCESSING, COMPLETED, CANCELLED, DISPUTED }

    public enum ReportStatus { OPEN, RESOLVED, DISMISSED }

    public enum Category {
        VEGETABLES, FRUITS, GRAINS_CEREALS, SPICES, ROOTS_TUBERS, PULSES, COCONUT_PRODUCTS, OTHER
    }

    /** Farmer-declared quality (never presented as platform-verified). */
    public enum Grade { GRADE_A, GRADE_B, GRADE_C, ORGANIC, MIXED }

    public enum BusinessType {
        VEGETABLE_SHOP, WHOLESALE, SUPERMARKET, RESTAURANT, FOOD_PROCESSING, COLLECTOR, INDIVIDUAL
    }

    /** How the produce travels. PICKME_FLASH / HELAGO are tracked manually until a partner API is available. */
    public enum DeliveryProvider { SELF_TRANSPORT, BUYER_PICKUP, PICKME_FLASH, HELAGO, OTHER_COURIER }

    /** Declaration order matters: statuses may only move forward (or to FAILED). */
    public enum ShipmentStatus { CREATED, PICKED_UP, IN_TRANSIT, OUT_FOR_DELIVERY, DELIVERED, FAILED }

    public enum PaymentMethod { CARD_PAYMENT, ONLINE_TRANSFER, CASH_ON_MEETUP }

    public enum PaymentStage { DEPOSIT_40, BALANCE_60, FULL_100 }

    public enum PaymentTxStatus { PENDING_VERIFICATION, VERIFIED, REJECTED }

    public enum CourierPayer { BUYER, FARMER, SPLIT_50_50 }

    public enum CourierPaymentMode { DIRECT_TO_COURIER, PAY_TO_FARMER }

    public enum ReportReason { FAKE_LISTING, SPAM, FAKE_ACCOUNT, WRONG_INFORMATION, ILLEGAL_CONTENT, ABUSE, OTHER }
}
