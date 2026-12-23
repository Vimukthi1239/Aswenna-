package lk.agrimarket.repo;

import jakarta.persistence.LockModeType;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Entities.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class Repos {
    private Repos() {}

    public interface Users extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
        Optional<User> findByPhoneHash(String phoneHash);
        Optional<User> findByEmailHash(String emailHash);
        long countByRole(Role role);
        long countByRoleAndStatus(Role role, UserStatus status);
        long countByLastActiveAtAfter(Instant since);
    }

    public interface Otps extends JpaRepository<OtpCode, Long> {
        List<OtpCode> findByUserIdAndUsedFalse(Long userId);
    }

    public interface RefreshTokens extends JpaRepository<RefreshToken, Long> {
        Optional<RefreshToken> findByTokenHash(String tokenHash);
        List<RefreshToken> findByUserIdAndRevokedFalse(Long userId);
    }

    public interface Listings extends JpaRepository<Listing, Long>, JpaSpecificationExecutor<Listing> {
        List<Listing> findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(Long farmerId, ListingStatus status);
        long countByStatus(ListingStatus status);
        long countByFarmerIdAndStatus(Long farmerId, ListingStatus status);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select l from Listing l where l.id = :id")
        Optional<Listing> lockById(@Param("id") Long id);

        @Query("select avg(l.pricePerKg) from Listing l where lower(l.productName) = lower(:p) and l.status = 'ACTIVE'")
        Double avgPrice(@Param("p") String product);

        @Query("select avg(l.pricePerKg) from Listing l where lower(l.productName) = lower(:p) and l.status = 'ACTIVE' and l.district = :d")
        Double avgPriceInDistrict(@Param("p") String product, @Param("d") District district);

        @Query("select min(l.pricePerKg) from Listing l where lower(l.productName) = lower(:p) and l.status = 'ACTIVE'")
        BigDecimal minPrice(@Param("p") String product);

        @Query("select max(l.pricePerKg) from Listing l where lower(l.productName) = lower(:p) and l.status = 'ACTIVE'")
        BigDecimal maxPrice(@Param("p") String product);
    }

    public interface Requirements extends JpaRepository<Requirement, Long>, JpaSpecificationExecutor<Requirement> {
        List<Requirement> findByBuyerIdAndStatusNotOrderByCreatedAtDesc(Long buyerId, RequirementStatus status);
        long countByStatus(RequirementStatus status);
    }

    public interface Offers extends JpaRepository<Offer, Long> {
        List<Offer> findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(Long buyerId, Long farmerId);
        List<Offer> findByStatusAndExpiresAtBefore(OfferStatus status, Instant now);
        List<Offer> findByListingIdAndStatus(Long listingId, OfferStatus status);
        List<Offer> findByParentOfferId(Long parentOfferId);
        long countByStatus(OfferStatus status);
    }

    public interface Conversations extends JpaRepository<Conversation, Long> {
        List<Conversation> findByBuyerIdOrFarmerIdOrderByLastMessageAtDesc(Long buyerId, Long farmerId);

        List<Conversation> findByBuyerIdAndFarmerId(Long buyerId, Long farmerId);
    }

    public interface Messages extends JpaRepository<Message, Long> {
        List<Message> findByConversationIdOrderByCreatedAtAsc(Long conversationId);
        Optional<Message> findFirstByConversationIdOrderByCreatedAtDesc(Long conversationId);
        long countByConversationIdAndSenderIdNotAndReadAtIsNull(Long conversationId, Long senderId);
        List<Message> findByConversationIdAndSenderIdNotAndReadAtIsNull(Long conversationId, Long senderId);
    }

    public interface Orders extends JpaRepository<Order, Long> {
        List<Order> findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(Long buyerId, Long farmerId);
        Optional<Order> findByOfferId(Long offerId);
        boolean existsByOrderNo(String orderNo);
        long countByStatus(OrderStatus status);

        @Query("select count(o) from PurchaseOrder o where (o.farmer.id = :u or o.buyer.id = :u) and o.status = 'COMPLETED'")
        long completedFor(@Param("u") Long userId);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select o from PurchaseOrder o where o.id = :id")
        Optional<Order> lockById(@Param("id") Long id);
    }

    public interface Reviews extends JpaRepository<Review, Long> {
        List<Review> findByRevieweeIdOrderByCreatedAtDesc(Long revieweeId);
        boolean existsByOrderIdAndReviewerId(Long orderId, Long reviewerId);

        @Query("select avg(r.rating) from Review r where r.revieweeId = :u")
        Double avgRating(@Param("u") Long userId);

        long countByRevieweeId(Long userId);
    }

    public interface Reports extends JpaRepository<Report, Long> {
        List<Report> findByStatusOrderByCreatedAtDesc(ReportStatus status);
        long countByStatusAndTargetUserIdNotNull(ReportStatus status);
        long countByStatusAndTargetListingIdNotNull(ReportStatus status);
    }

    public interface Blocks extends JpaRepository<UserBlock, Long> {
        boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
        Optional<UserBlock> findByBlockerIdAndBlockedId(Long blockerId, Long blockedId);
        List<UserBlock> findByBlockerId(Long blockerId);
    }

    public interface Notifications extends JpaRepository<Notification, Long> {
        List<Notification> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);
        long countByUserIdAndReadFalse(Long userId);
        List<Notification> findByUserIdAndReadFalse(Long userId);
    }

    public interface SavedSearches extends JpaRepository<SavedSearch, Long> {
        List<SavedSearch> findByUserId(Long userId);
        List<SavedSearch> findByProductNameIgnoreCase(String productName);
    }

    public interface Shipments extends JpaRepository<Shipment, Long> {
        Optional<Shipment> findByOrderId(Long orderId);
    }

    public interface ShipmentEvents extends JpaRepository<ShipmentEvent, Long> {
        List<ShipmentEvent> findByShipmentIdOrderByCreatedAtAsc(Long shipmentId);
    }

    public interface OrderPayments extends JpaRepository<OrderPayment, Long> {
        List<OrderPayment> findByOrderIdOrderByCreatedAtAsc(Long orderId);
    }

    public interface AuditLogs extends JpaRepository<AuditLog, Long> {
        Page<AuditLog> findAllByOrderByCreatedAtDesc(Pageable pageable);
    }
}
