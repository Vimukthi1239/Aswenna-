package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Delivery tracking for one order. Only the order's farmer dispatches / updates; the buyer (and the farmer) can read it.
 * Tracking links are restricted to https:// so a malicious "javascript:" link can never reach another user's browser.
 */
@Service
@Transactional
public class ShipmentService {
    private final Repos.Shipments shipments;
    private final Repos.ShipmentEvents events;
    private final Repos.Orders orders;
    private final OrderService orderService;
    private final PaymentService paymentService;
    private final CryptoService crypto;
    private final NotificationService notifications;
    private final AuditService audit;
    private final List<DeliveryProviderAdapter> adapters;

    public ShipmentService(Repos.Shipments shipments, Repos.ShipmentEvents events, Repos.Orders orders,
                           OrderService orderService, PaymentService paymentService, CryptoService crypto,
                           NotificationService notifications, AuditService audit,
                           List<DeliveryProviderAdapter> adapters) {
        this.shipments = shipments; this.events = events; this.orders = orders;
        this.orderService = orderService; this.paymentService = paymentService;
        this.crypto = crypto; this.notifications = notifications; this.audit = audit; this.adapters = adapters;
    }

    public boolean apiConnected(DeliveryProvider p) {
        return adapters.stream().anyMatch(a -> a.provider() == p && a.apiConnected());
    }

    private Order party(Long userId, Long orderId) {
        Order o = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) throw ApiException.notFound("Order");
        return o;
    }

    private Order farmerOf(Long userId, Long orderId) {
        Order o = party(userId, orderId);
        if (!o.getFarmer().getId().equals(userId)) throw ApiException.forbidden("FORBIDDEN", "Only the farmer dispatches this order");
        return o;
    }

    static String safeUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        try {
            URI u = new URI(s);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null) throw new IllegalArgumentException();
        } catch (Exception e) {
            throw ApiException.badRequest("INVALID_TRACKING_URL", "Tracking link must be a valid https:// link");
        }
        return s;
    }

    private static String clean(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    private void apply(Shipment s, ShipmentRequest r) {
        s.setProvider(r.provider());
        s.setTrackingRef(clean(r.trackingRef()));
        s.setTrackingUrl(safeUrl(r.trackingUrl()));
        s.setDriverName(clean(r.driverName()));
        s.setDriverPhoneEnc(crypto.encrypt(clean(r.driverPhone())));
        s.setVehicleNo(clean(r.vehicleNo()));
        if (r.estimatedDate() != null && r.estimatedDate().isBefore(LocalDate.now())) {
            throw ApiException.badRequest("PAST_DATE", "Estimated date cannot be in the past");
        }
        s.setEstimatedDate(r.estimatedDate());
        s.setUpdatedAt(Instant.now());
    }

    private void addEvent(Shipment s, ShipmentStatus st, String note, String loc, Long actor) {
        ShipmentEvent e = new ShipmentEvent();
        e.setShipmentId(s.getId());
        e.setStatus(st);
        e.setNote(clean(note));
        e.setLocationText(clean(loc));
        e.setActorId(actor);
        e.setCreatedAt(Instant.now());
        events.save(e);
    }

    public ShipmentDto create(Long userId, Long orderId, ShipmentRequest r) {
        Order o = farmerOf(userId, orderId);
        if (o.getStatus() != OrderStatus.CONFIRMED && o.getStatus() != OrderStatus.PROCESSING) {
            throw ApiException.conflict("BAD_STATE", "Confirm the order before arranging delivery");
        }
        paymentService.requirePaymentForDispatch(o, r.provider());
        if (shipments.findByOrderId(orderId).isPresent()) throw ApiException.conflict("SHIPMENT_EXISTS", "Delivery is already arranged");
        Shipment s = new Shipment();
        s.setOrderId(orderId);
        s.setStatus(ShipmentStatus.CREATED);
        s.setCreatedAt(Instant.now());
        apply(s, r);
        shipments.save(s);
        addEvent(s, ShipmentStatus.CREATED, "Delivery arranged via " + r.provider(), null, userId);
        audit.log(userId, "SHIPMENT_CREATED", "ORDER", orderId, r.provider().name());
        notifications.notify(o.getBuyer().getId(), "SHIPMENT_CREATED",
                "Delivery arranged for order " + o.getOrderNo(), "/orders/" + orderId);
        return toDto(s, true);
    }

    /** Edit provider / tracking details while the shipment is still open. */
    public ShipmentDto updateDetails(Long userId, Long orderId, ShipmentRequest r) {
        Order o = farmerOf(userId, orderId);
        paymentService.requirePaymentForDispatch(o, r.provider());
        Shipment s = shipments.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound("Shipment"));
        if (s.getStatus() == ShipmentStatus.DELIVERED || s.getStatus() == ShipmentStatus.FAILED) {
            throw ApiException.conflict("BAD_STATE", "This delivery is already closed");
        }
        apply(s, r);
        return toDto(s, true);
    }

    public ShipmentDto addMilestone(Long userId, Long orderId, ShipmentEventRequest r) {
        Order o = farmerOf(userId, orderId);
        Shipment s = shipments.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound("Shipment"));
        paymentService.requirePaymentForDispatch(o, s.getProvider());
        if (s.getStatus() == ShipmentStatus.DELIVERED || s.getStatus() == ShipmentStatus.FAILED) {
            throw ApiException.conflict("BAD_STATE", "This delivery is already closed");
        }
        ShipmentStatus next = r.status();
        if (next == ShipmentStatus.CREATED || (next != ShipmentStatus.FAILED && next.ordinal() <= s.getStatus().ordinal())) {
            throw ApiException.badRequest("INVALID_TRANSITION", "Status can only move forward");
        }
        s.setStatus(next);
        s.setUpdatedAt(Instant.now());
        addEvent(s, next, r.note(), r.locationText(), userId);
        if (next == ShipmentStatus.PICKED_UP && o.getStatus() == OrderStatus.CONFIRMED) {
            orderService.startProcessing(userId, orderId);
        }
        audit.log(userId, "SHIPMENT_" + next, "ORDER", orderId, null);
        String text = switch (next) {
            case PICKED_UP -> "Your produce was picked up";
            case IN_TRANSIT -> "Your produce is on the way";
            case OUT_FOR_DELIVERY -> "Your produce is out for delivery";
            case DELIVERED -> "Delivered! Please confirm receipt to complete the order";
            case FAILED -> "Delivery problem reported";
            default -> "Delivery updated";
        };
        notifications.notify(o.getBuyer().getId(), "SHIPMENT_" + next, text + " (" + o.getOrderNo() + ")", "/orders/" + orderId);
        return toDto(s, true);
    }

    @Transactional(readOnly = true)
    public Optional<ShipmentDto> get(Long userId, Long orderId) {
        party(userId, orderId);
        return shipments.findByOrderId(orderId).map(s -> toDto(s, true));
    }

    private ShipmentDto toDto(Shipment s, boolean includeEvents) {
        List<ShipmentEventDto> evs = includeEvents
                ? events.findByShipmentIdOrderByCreatedAtAsc(s.getId()).stream()
                    .map(e -> new ShipmentEventDto(e.getStatus(), e.getNote(), e.getLocationText(), e.getCreatedAt())).toList()
                : List.of();
        return new ShipmentDto(s.getId(), s.getOrderId(), s.getProvider(), s.getStatus(), s.getTrackingRef(),
                s.getTrackingUrl(), s.getDriverName(), crypto.decrypt(s.getDriverPhoneEnc()), s.getVehicleNo(),
                s.getEstimatedDate(), apiConnected(s.getProvider()), evs);
    }
}
