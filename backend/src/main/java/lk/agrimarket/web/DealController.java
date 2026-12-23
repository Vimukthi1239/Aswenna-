package lk.agrimarket.web;

import jakarta.validation.Valid;
import lk.agrimarket.security.AuthPrincipal;
import lk.agrimarket.service.*;
import lk.agrimarket.web.Dto.*;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/** Offers, negotiation, orders, reviews, chat and reports. Every method is scoped to the signed-in user. */
@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('FARMER','BUYER')")
public class DealController {
    private final OfferService offers;
    private final OrderService orders;
    private final ChatService chat;
    private final ReportService reports;
    private final ShipmentService shipments;
    private final PaymentService payments;

    public DealController(OfferService offers, OrderService orders, ChatService chat, ReportService reports,
                          ShipmentService shipments, PaymentService payments) {
        this.offers = offers; this.orders = orders; this.chat = chat;
        this.reports = reports; this.shipments = shipments; this.payments = payments;
    }

    // ---------------- offers ----------------
    @PostMapping("/offers")
    public OfferDto createOffer(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody CreateOfferRequest r) {
        return offers.create(p.id(), p.role(), r);
    }

    @GetMapping("/offers")
    public List<OfferDto> myOffers(@AuthenticationPrincipal AuthPrincipal p) { return offers.mine(p.id()); }

    @GetMapping("/offers/{id}")
    public OfferDto offer(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return offers.get(p.id(), id); }

    @GetMapping("/offers/{id}/thread")
    public List<OfferDto> thread(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return offers.thread(p.id(), id); }

    @PostMapping("/offers/{id}/accept")
    public OfferDto accept(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return offers.accept(p.id(), id); }

    @PostMapping("/offers/{id}/reject")
    public OfferDto reject(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return offers.reject(p.id(), id); }

    @PostMapping("/offers/{id}/counter")
    public OfferDto counter(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody CounterOfferRequest r) {
        return offers.counter(p.id(), id, r);
    }

    // ---------------- orders ----------------
    @GetMapping("/orders")
    public List<OrderDto> myOrders(@AuthenticationPrincipal AuthPrincipal p) { return orders.mine(p.id()); }

    @GetMapping("/orders/{id}")
    public OrderDto order(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.get(p.id(), id); }

    @PostMapping("/orders/{id}/confirm")
    public OrderDto confirm(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.confirm(p.id(), id); }

    @PostMapping("/orders/{id}/processing")
    public OrderDto processing(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.startProcessing(p.id(), id); }

    @PostMapping("/orders/{id}/complete")
    public OrderDto complete(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.complete(p.id(), id); }

    @PostMapping("/orders/{id}/cancel")
    public OrderDto cancel(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.cancel(p.id(), id); }

    @PostMapping("/orders/{id}/dispute")
    public OrderDto dispute(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return orders.dispute(p.id(), id); }

    @PostMapping("/orders/{id}/review")
    public ReviewDto review(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody ReviewRequest r) {
        return orders.review(p.id(), id, r);
    }

    // ---------------- payments, 40% deposit & courier fee ----------------
    @GetMapping("/orders/{id}/payments")
    @PreAuthorize("hasAnyRole('FARMER','BUYER','ADMIN')")
    public OrderPaymentSummaryDto paymentSummary(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        return payments.summary(p.id(), p.isAdmin(), id);
    }

    @PutMapping("/orders/{id}/courier-fee")
    public OrderPaymentSummaryDto updateCourierFee(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                   @Valid @RequestBody CourierFeeRequest r) {
        return payments.updateCourierFee(p.id(), id, r);
    }

    @PostMapping("/orders/{id}/payments")
    public OrderPaymentSummaryDto submitPayment(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                @Valid @RequestBody SubmitPaymentRequest r) {
        return payments.submitPayment(p.id(), id, r);
    }

    @PostMapping(value = "/orders/{id}/payments/{paymentId}/slip", consumes = "multipart/form-data")
    public OrderPaymentSummaryDto uploadPaymentSlip(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                    @PathVariable Long paymentId, @RequestPart("file") MultipartFile file) {
        return payments.uploadSlip(p.id(), id, paymentId, file);
    }

    @GetMapping("/orders/{id}/payments/{paymentId}/slip")
    @PreAuthorize("hasAnyRole('FARMER','BUYER','ADMIN')")
    public ResponseEntity<Resource> viewPaymentSlip(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                    @PathVariable Long paymentId) {
        Resource r = payments.loadSlip(p.id(), p.isAdmin(), id, paymentId);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; img-src 'self'")
                .body(r);
    }

    @PostMapping("/orders/{id}/payments/{paymentId}/verify")
    public OrderPaymentSummaryDto verifyPayment(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                                @PathVariable Long paymentId, @Valid @RequestBody VerifyPaymentRequest r) {
        return payments.verifyPayment(p.id(), id, paymentId, r);
    }

    // ---------------- delivery tracking ----------------
    @GetMapping("/orders/{id}/shipment")
    public ResponseEntity<ShipmentDto> shipment(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        return shipments.get(p.id(), id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/orders/{id}/shipment")
    public ShipmentDto createShipment(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                      @Valid @RequestBody ShipmentRequest r) {
        return shipments.create(p.id(), id, r);
    }

    @PutMapping("/orders/{id}/shipment")
    public ShipmentDto updateShipment(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                      @Valid @RequestBody ShipmentRequest r) {
        return shipments.updateDetails(p.id(), id, r);
    }

    @PostMapping("/orders/{id}/shipment/events")
    public ShipmentDto shipmentEvent(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                     @Valid @RequestBody ShipmentEventRequest r) {
        return shipments.addMilestone(p.id(), id, r);
    }

    // ---------------- chat / inquiries ----------------
    @GetMapping("/conversations")
    public List<ConversationDto> conversations(@AuthenticationPrincipal AuthPrincipal p) { return chat.mine(p.id()); }

    @PostMapping("/conversations")
    public ConversationDto start(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody StartConversationRequest r) {
        return chat.start(p.id(), r);
    }

    @GetMapping("/conversations/{id}")
    public ConversationDto conversation(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return chat.get(p.id(), id); }

    @GetMapping("/conversations/{id}/messages")
    public List<MessageDto> messages(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) { return chat.thread(p.id(), id); }

    @PostMapping("/conversations/{id}/messages")
    public MessageDto send(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody SendMessageRequest r) {
        return chat.send(p.id(), id, r.body());
    }

    // ---------------- reports ----------------
    @PostMapping("/reports")
    public ResponseEntity<Void> report(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ReportRequest r) {
        reports.create(p.id(), r);
        return ResponseEntity.noContent().build();
    }
}
