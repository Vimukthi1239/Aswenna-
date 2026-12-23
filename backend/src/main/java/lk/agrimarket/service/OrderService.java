package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Order lifecycle + stock reservation.
 * Rules (from the business proposal):
 *  - one order is always fulfilled by exactly ONE farmer (an order points to one offer -> one listing -> one farmer)
 *  - Confirm  => quantity is reserved (deducted from the farmer's available stock)
 *  - Cancel   => reserved quantity returns to available stock
 */
@Service
@Transactional
public class OrderService {
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Set<OrderStatus> CANCELLABLE =
            EnumSet.of(OrderStatus.PENDING_CONFIRMATION, OrderStatus.CONFIRMED, OrderStatus.PROCESSING);
    private final SecureRandom random = new SecureRandom();

    private final Repos.Orders orders;
    private final Repos.Listings listings;
    private final Repos.Reviews reviews;
    private final PaymentService payments;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Views views;

    public OrderService(Repos.Orders orders, Repos.Listings listings, Repos.Reviews reviews,
                        PaymentService payments, NotificationService notifications, AuditService audit, Views views) {
        this.orders = orders; this.listings = listings; this.reviews = reviews;
        this.payments = payments;
        this.notifications = notifications; this.audit = audit; this.views = views;
    }

    /** Called when an offer is accepted. */
    public Order createFromOffer(Offer o) {
        Order order = new Order();
        order.setOrderNo(newOrderNo());
        order.setOffer(o);
        order.setBuyer(o.getBuyer());
        order.setFarmer(o.getFarmer());
        order.setListing(o.getListing());
        order.setProductName(o.getListing().getProductName());
        order.setQuantity(o.getQuantity());
        order.setPricePerKg(o.getPricePerKg());
        order.setTotalAmount(Views.total(o.getQuantity(), o.getPricePerKg()));
        order.setDeliveryLocation(o.getDeliveryLocation());
        order.setAgreedDate(o.getAgreedDate());
        order.setInspectionAgreed(o.isInspectionAgreed());
        order.setStatus(OrderStatus.PENDING_CONFIRMATION);
        order.setQtyReserved(false);
        order.setCreatedAt(Instant.now());
        order.setUpdatedAt(order.getCreatedAt());
        orders.save(order);
        notifications.notify(o.getFarmer().getId(), "ORDER_CREATED",
                "New order " + order.getOrderNo() + " awaiting your confirmation", "/orders/" + order.getId());
        notifications.notify(o.getBuyer().getId(), "ORDER_CREATED",
                "Order " + order.getOrderNo() + " created", "/orders/" + order.getId());
        return order;
    }

    private String newOrderNo() {
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder("AGM-");
            for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            String no = sb.toString();
            if (!orders.existsByOrderNo(no)) return no;
        }
        throw new IllegalStateException("Could not allocate order number");
    }

    private Order party(Long userId, Long orderId) {
        Order o = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) {
            throw ApiException.notFound("Order");      // do not reveal existence
        }
        return o;
    }

    @Transactional(readOnly = true)
    public List<OrderDto> mine(Long userId) {
        return orders.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(userId, userId).stream()
                .map(o -> views.order(o, userId)).toList();
    }

    @Transactional(readOnly = true)
    public OrderDto get(Long userId, Long id) { return views.order(party(userId, id), userId); }

    private Long other(Order o, Long me) {
        return o.getBuyer().getId().equals(me) ? o.getFarmer().getId() : o.getBuyer().getId();
    }

    private OrderDto done(Order o, Long actor, String action, String notifyType, String text) {
        o.setUpdatedAt(Instant.now());
        audit.log(actor, action, "ORDER", o.getId(), o.getOrderNo());
        notifications.notify(other(o, actor), notifyType, text + " (" + o.getOrderNo() + ")", "/orders/" + o.getId());
        return views.order(o, actor);
    }

    /** Farmer confirms -> stock is reserved under a row lock so two orders cannot over-reserve. */
    public OrderDto confirm(Long userId, Long id) {
        Order o = party(userId, id);
        if (!o.getFarmer().getId().equals(userId)) throw ApiException.forbidden("FORBIDDEN", "Only the farmer can confirm");
        if (o.getStatus() != OrderStatus.PENDING_CONFIRMATION) throw ApiException.conflict("BAD_STATE", "Order is not awaiting confirmation");
        Listing l = listings.lockById(o.getListing().getId()).orElseThrow(() -> ApiException.notFound("Listing"));
        if (l.getStatus() == ListingStatus.REMOVED || l.getAvailableQty().compareTo(o.getQuantity()) < 0) {
            throw ApiException.conflict("INSUFFICIENT_STOCK", "Not enough stock available to confirm this order");
        }
        l.setAvailableQty(l.getAvailableQty().subtract(o.getQuantity()));
        if (l.getAvailableQty().signum() == 0 && l.getStatus() == ListingStatus.ACTIVE) l.setStatus(ListingStatus.SOLD);
        l.setUpdatedAt(Instant.now());
        o.setQtyReserved(true);
        o.setStatus(OrderStatus.CONFIRMED);
        return done(o, userId, "ORDER_CONFIRMED", "ORDER_CONFIRMED", "Order confirmed");
    }

    public OrderDto startProcessing(Long userId, Long id) {
        Order o = party(userId, id);
        if (!o.getFarmer().getId().equals(userId)) throw ApiException.forbidden("FORBIDDEN", "Only the farmer can do this");
        if (o.getStatus() != OrderStatus.CONFIRMED) throw ApiException.conflict("BAD_STATE", "Order must be confirmed first");
        payments.requireDepositForPacking(o);
        o.setStatus(OrderStatus.PROCESSING);
        return done(o, userId, "ORDER_PROCESSING", "ORDER_PROCESSING", "Farmer started packing your order");
    }

    /** The buyer confirms receipt; requires 100% payment (including any meetup cash) to be verified first. */
    public OrderDto complete(Long userId, Long id) {
        Order o = party(userId, id);
        if (!o.getBuyer().getId().equals(userId)) throw ApiException.forbidden("FORBIDDEN", "Only the buyer can mark an order completed");
        if (o.getStatus() != OrderStatus.PROCESSING && o.getStatus() != OrderStatus.CONFIRMED) {
            throw ApiException.conflict("BAD_STATE", "Order cannot be completed in its current state");
        }
        payments.requireFullPaymentForCompletion(o);
        o.setStatus(OrderStatus.COMPLETED);
        return done(o, userId, "ORDER_COMPLETED", "ORDER_COMPLETED", "Order completed");
    }

    public OrderDto cancel(Long userId, Long id) {
        Order o = party(userId, id);
        if (!CANCELLABLE.contains(o.getStatus())) throw ApiException.conflict("BAD_STATE", "Order cannot be cancelled now");
        if (payments.buildSummary(o).verifiedPaidAmount().signum() > 0) {
            throw ApiException.conflict("PAYMENT_ALREADY_MADE",
                    "A payment has already been verified on this order. Please raise a dispute for admin-mediated refund & cancellation.");
        }
        restoreStock(o);
        o.setStatus(OrderStatus.CANCELLED);
        return done(o, userId, "ORDER_CANCELLED", "ORDER_CANCELLED", "Order cancelled");
    }

    public OrderDto dispute(Long userId, Long id) {
        Order o = party(userId, id);
        if (o.getStatus() != OrderStatus.CONFIRMED && o.getStatus() != OrderStatus.PROCESSING) {
            throw ApiException.conflict("BAD_STATE", "Only confirmed or processing orders can be disputed");
        }
        o.setStatus(OrderStatus.DISPUTED);
        return done(o, userId, "ORDER_DISPUTED", "ORDER_DISPUTED", "Order marked as disputed");
    }

    /** Cancelled -> reserved quantity goes back to available stock. */
    private void restoreStock(Order o) {
        if (!o.isQtyReserved()) return;
        Listing l = listings.lockById(o.getListing().getId()).orElseThrow(() -> ApiException.notFound("Listing"));
        l.setAvailableQty(l.getAvailableQty().add(o.getQuantity()));
        if (l.getStatus() == ListingStatus.SOLD && l.getAvailableQty().signum() > 0) l.setStatus(ListingStatus.ACTIVE);
        l.setUpdatedAt(Instant.now());
        o.setQtyReserved(false);
    }

    /** Admin decision on a disputed order. */
    public OrderDto adminResolve(Long adminId, Long id, boolean complete) {
        Order o = orders.findById(id).orElseThrow(() -> ApiException.notFound("Order"));
        if (o.getStatus() != OrderStatus.DISPUTED) throw ApiException.conflict("BAD_STATE", "Order is not disputed");
        if (complete) {
            o.setStatus(OrderStatus.COMPLETED);
        } else {
            restoreStock(o);
            o.setStatus(OrderStatus.CANCELLED);
        }
        o.setUpdatedAt(Instant.now());
        audit.log(adminId, "ORDER_DISPUTE_RESOLVED", "ORDER", id, complete ? "completed" : "cancelled");
        String text = "Dispute resolved by admin: " + (complete ? "completed" : "cancelled") + " (" + o.getOrderNo() + ")";
        notifications.notify(o.getBuyer().getId(), "ORDER_DISPUTE_RESOLVED", text, "/orders/" + id);
        notifications.notify(o.getFarmer().getId(), "ORDER_DISPUTE_RESOLVED", text, "/orders/" + id);
        return views.order(o, adminId);
    }

    public ReviewDto review(Long userId, Long orderId, ReviewRequest r) {
        Order o = party(userId, orderId);
        if (o.getStatus() != OrderStatus.COMPLETED) throw ApiException.conflict("BAD_STATE", "You can review after the order is completed");
        if (reviews.existsByOrderIdAndReviewerId(orderId, userId)) throw ApiException.conflict("ALREADY_REVIEWED", "You already reviewed this order");
        Review rv = new Review();
        rv.setOrderId(orderId);
        rv.setReviewerId(userId);
        rv.setRevieweeId(other(o, userId));
        rv.setRating(r.rating());
        rv.setComment(r.comment() == null || r.comment().isBlank() ? null : r.comment().trim());
        rv.setCreatedAt(Instant.now());
        reviews.save(rv);
        notifications.notify(rv.getRevieweeId(), "REVIEW_RECEIVED", "You received a new review", "/users/" + rv.getRevieweeId());
        String name = o.getBuyer().getId().equals(userId) ? o.getBuyer().getFullName() : o.getFarmer().getFullName();
        return new ReviewDto(rv.getId(), orderId, name, rv.getRating(), rv.getComment(), rv.getCreatedAt());
    }
}
