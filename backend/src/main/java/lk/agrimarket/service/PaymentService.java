package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Enforces the platform's agricultural trade payment & courier fee rules:
 *  1. 40% advance deposit of goods subtotal must be paid & verified BEFORE the farmer starts packing (PROCESSING).
 *  2. 100% of buyer-payable amount must be paid & verified BEFORE the farmer ships goods via courier/vehicle.
 *     (For in-person BUYER_PICKUP meetups, once the 40% deposit is verified and packed, the remaining 60% may be
 *      settled Cash-in-Hand at handover and confirmed by the farmer before order completion.)
 *  3. Flexible courier fee: paid by BUYER, FARMER, or SPLIT_50_50; settled either DIRECT_TO_COURIER or PAY_TO_FARMER.
 *  4. Encrypted farmer bank details unlock ONLY to parties of a confirmed/active order; slip photos live in private storage.
 */
@Service
@Transactional
public class PaymentService {
    private static final BigDecimal DEPOSIT_RATE = new BigDecimal("0.40");
    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final Set<OrderStatus> PAYABLE_STATES = EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.PROCESSING);
    private static final Set<OrderStatus> BANK_VISIBLE_STATES =
            EnumSet.of(OrderStatus.CONFIRMED, OrderStatus.PROCESSING, OrderStatus.COMPLETED, OrderStatus.DISPUTED);

    private final Repos.Orders orders;
    private final Repos.OrderPayments payments;
    private final CryptoService crypto;
    private final FileStorageService files;
    private final PaymentGatewayAdapter gateway;
    private final NotificationService notifications;
    private final AuditService audit;

    public PaymentService(Repos.Orders orders, Repos.OrderPayments payments, CryptoService crypto,
                          FileStorageService files, PaymentGatewayAdapter gateway,
                          NotificationService notifications, AuditService audit) {
        this.orders = orders; this.payments = payments; this.crypto = crypto;
        this.files = files; this.gateway = gateway;
        this.notifications = notifications; this.audit = audit;
    }

    private Order partyOrAdmin(Long userId, boolean admin, Long orderId) {
        Order o = orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!admin && !o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) {
            throw ApiException.notFound("Order");
        }
        return o;
    }

    @Transactional(readOnly = true)
    public OrderPaymentSummaryDto summary(Long userId, boolean admin, Long orderId) {
        return buildSummary(partyOrAdmin(userId, admin, orderId));
    }

    @Transactional(readOnly = true)
    public OrderPaymentSummaryDto buildSummary(Order o) {
        BigDecimal goods = o.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal depositReq = goods.multiply(DEPOSIT_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = (o.getCourierFee() == null ? BigDecimal.ZERO : o.getCourierFee()).setScale(2, RoundingMode.HALF_UP);
        CourierPayer payer = o.getCourierPayer() == null ? CourierPayer.BUYER : o.getCourierPayer();
        CourierPaymentMode mode = o.getCourierPaymentMode() == null ? CourierPaymentMode.DIRECT_TO_COURIER : o.getCourierPaymentMode();

        BigDecimal buyerShare = switch (payer) {
            case BUYER -> fee;
            case FARMER -> BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            case SPLIT_50_50 -> fee.multiply(HALF).setScale(2, RoundingMode.HALF_UP);
        };
        BigDecimal farmerShare = fee.subtract(buyerShare).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

        BigDecimal payableToFarmer = mode == CourierPaymentMode.PAY_TO_FARMER
                ? goods.add(buyerShare)
                : goods;

        List<OrderPayment> list = payments.findByOrderIdOrderByCreatedAtAsc(o.getId());
        BigDecimal verified = list.stream()
                .filter(p -> p.getStatus() == PaymentTxStatus.VERIFIED)
                .map(OrderPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal pending = list.stream()
                .filter(p -> p.getStatus() == PaymentTxStatus.PENDING_VERIFICATION)
                .map(OrderPayment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal remaining = payableToFarmer.subtract(verified).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        boolean depositOk = verified.compareTo(depositReq) >= 0;
        boolean fullOk = verified.compareTo(payableToFarmer) >= 0;

        FarmerBankDto bank = null;
        User f = o.getFarmer();
        if (BANK_VISIBLE_STATES.contains(o.getStatus()) && f.getBankName() != null && f.getBankAccountEnc() != null) {
            bank = new FarmerBankDto(f.getBankName(), f.getBankBranch(), f.getBankHolder(),
                    crypto.decrypt(f.getBankAccountEnc()));
        }

        List<PaymentTxDto> txs = list.stream()
                .map(p -> new PaymentTxDto(p.getId(), p.getStage(), p.getMethod(), p.getStatus(), p.getAmount(),
                        p.getReferenceNo(), p.getCardLast4(), p.getSlipFile() != null, p.getNote(),
                        p.getRejectionNote(), p.getCreatedAt(), p.getVerifiedAt()))
                .toList();

        return new OrderPaymentSummaryDto(o.getId(), goods, depositReq, fee, payer, mode, o.getCourierNote(),
                buyerShare, farmerShare, payableToFarmer, verified, pending, remaining,
                depositOk, fullOk, gateway.sandboxMode(), bank, txs);
    }

    /** Configure courier fee amount, who pays (BUYER / FARMER / SPLIT_50_50), and settlement mode. */
    public OrderPaymentSummaryDto updateCourierFee(Long userId, Long orderId, CourierFeeRequest r) {
        Order o = orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) {
            throw ApiException.notFound("Order");
        }
        if (!PAYABLE_STATES.contains(o.getStatus())) {
            throw ApiException.conflict("BAD_STATE", "Courier fee can only be updated on confirmed/processing orders");
        }

        BigDecimal fee = r.courierFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal buyerShare = switch (r.courierPayer()) {
            case BUYER -> fee;
            case FARMER -> BigDecimal.ZERO;
            case SPLIT_50_50 -> fee.multiply(HALF).setScale(2, RoundingMode.HALF_UP);
        };
        BigDecimal newPayable = r.courierPaymentMode() == CourierPaymentMode.PAY_TO_FARMER
                ? o.getTotalAmount().add(buyerShare)
                : o.getTotalAmount();

        OrderPaymentSummaryDto current = buildSummary(o);
        if (newPayable.compareTo(current.verifiedPaidAmount()) < 0) {
            throw ApiException.conflict("ALREADY_PAID_MORE",
                    "Cannot reduce payable total below the amount already paid");
        }

        o.setCourierFee(fee);
        o.setCourierPayer(r.courierPayer());
        o.setCourierPaymentMode(r.courierPaymentMode());
        o.setCourierNote(clean(r.courierNote()));
        o.setUpdatedAt(Instant.now());

        Long other = o.getBuyer().getId().equals(userId) ? o.getFarmer().getId() : o.getBuyer().getId();
        audit.log(userId, "COURIER_FEE_UPDATED", "ORDER", orderId,
                "Rs." + fee + " " + r.courierPayer() + " " + r.courierPaymentMode());
        notifications.notify(other, "COURIER_FEE_UPDATED",
                "Courier fee updated on order " + o.getOrderNo() + " (Rs. " + fee + ", " + r.courierPayer() + ")",
                "/orders/" + orderId);
        return buildSummary(o);
    }

    /** Buyer records/pays the 40% advance deposit, remaining 60% balance, or 100% full payment. */
    public OrderPaymentSummaryDto submitPayment(Long userId, Long orderId, SubmitPaymentRequest r) {
        Order o = orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) {
            throw ApiException.notFound("Order");
        }
        if (!o.getBuyer().getId().equals(userId)) {
            throw ApiException.forbidden("BUYER_ONLY", "Only the buyer submits order payments");
        }
        if (!PAYABLE_STATES.contains(o.getStatus())) {
            throw ApiException.conflict("BAD_STATE", "Farmer must confirm the order before payment");
        }

        OrderPaymentSummaryDto s = buildSummary(o);
        if (s.fullyPaid()) {
            throw ApiException.conflict("ALREADY_PAID", "This order is already fully paid");
        }
        if (s.pendingAmount().signum() > 0) {
            throw ApiException.conflict("PAYMENT_PENDING_VERIFICATION",
                    "A payment is already awaiting farmer confirmation");
        }

        BigDecimal depositGap = s.depositRequired().subtract(s.verifiedPaidAmount()).max(BigDecimal.ZERO);
        BigDecimal amount;
        if (r.customAmount() != null) {
            amount = r.customAmount().setScale(2, RoundingMode.HALF_UP);
            if (!s.depositSatisfied() && amount.compareTo(depositGap) < 0) {
                throw ApiException.badRequest("BELOW_DEPOSIT_MINIMUM",
                        "First payment must cover at least the 40% deposit (Rs. " + depositGap + ")");
            }
            if (amount.compareTo(s.remainingToFarmer()) > 0) {
                throw ApiException.badRequest("AMOUNT_EXCEEDS_BALANCE",
                        "Amount exceeds remaining balance (Rs. " + s.remainingToFarmer() + ")");
            }
        } else {
            amount = switch (r.stage()) {
                case DEPOSIT_40 -> {
                    if (s.depositSatisfied()) {
                        throw ApiException.conflict("DEPOSIT_ALREADY_PAID", "40% deposit is already paid");
                    }
                    yield depositGap;
                }
                case BALANCE_60, FULL_100 -> s.remainingToFarmer();
            };
        }

        if (amount.signum() <= 0) {
            throw ApiException.conflict("ALREADY_PAID", "Nothing left to pay");
        }

        Instant now = Instant.now();
        OrderPayment tx = new OrderPayment();
        tx.setOrderId(orderId);
        tx.setStage(r.stage());
        tx.setMethod(r.method());
        tx.setAmount(amount);
        tx.setNote(clean(r.note()));
        tx.setCreatedBy(userId);
        tx.setCreatedAt(now);

        if (r.method() == PaymentMethod.CARD_PAYMENT) {
            if (r.cardHolder() == null || r.cardHolder().isBlank()) {
                throw ApiException.badRequest("CARD_HOLDER_REQUIRED", "Cardholder name is required");
            }
            var charge = gateway.chargeCard(o.getOrderNo(), amount, r.cardHolder().trim(), r.cardLast4());
            tx.setReferenceNo(charge.gatewayReference());
            tx.setCardLast4(charge.cardLast4());
            tx.setStatus(PaymentTxStatus.VERIFIED);
            tx.setVerifiedAt(now);
        } else if (r.method() == PaymentMethod.ONLINE_TRANSFER) {
            String ref = clean(r.referenceNo());
            if (ref == null) {
                throw ApiException.badRequest("REFERENCE_REQUIRED", "Enter the bank transfer reference / receipt number");
            }
            tx.setReferenceNo(ref);
            tx.setStatus(PaymentTxStatus.PENDING_VERIFICATION);
        } else { // CASH_ON_MEETUP
            tx.setReferenceNo(clean(r.referenceNo()));
            tx.setStatus(PaymentTxStatus.PENDING_VERIFICATION);
        }

        payments.save(tx);
        audit.log(userId, "PAYMENT_SUBMITTED", "ORDER", orderId,
                r.stage() + " " + r.method() + " Rs." + amount + " [" + tx.getStatus() + "]");

        if (tx.getStatus() == PaymentTxStatus.VERIFIED) {
            OrderPaymentSummaryDto after = buildSummary(o);
            String msg = after.fullyPaid()
                    ? "Full payment (Rs. " + amount + ") received via card — you can pack & dispatch order " + o.getOrderNo()
                    : "40% deposit (Rs. " + amount + ") received via card — you can now start packing order " + o.getOrderNo();
            notifications.notify(o.getFarmer().getId(), "PAYMENT_VERIFIED", msg, "/orders/" + orderId);
            return after;
        } else {
            String how = r.method() == PaymentMethod.CASH_ON_MEETUP ? "Cash in Hand" : "Online Bank Transfer";
            notifications.notify(o.getFarmer().getId(), "PAYMENT_AWAITING_CONFIRMATION",
                    "Buyer recorded Rs. " + amount + " (" + how + ") for order " + o.getOrderNo() + " — please confirm receipt",
                    "/orders/" + orderId);
            return buildSummary(o);
        }
    }

    public OrderPaymentSummaryDto uploadSlip(Long buyerId, Long orderId, Long paymentId, MultipartFile file) {
        Order o = partyOrAdmin(buyerId, false, orderId);
        if (!o.getBuyer().getId().equals(buyerId)) {
            throw ApiException.forbidden("BUYER_ONLY", "Only the buyer can attach a payment slip");
        }
        OrderPayment tx = payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("Payment"));
        if (!tx.getOrderId().equals(orderId)) throw ApiException.notFound("Payment");
        if (tx.getStatus() == PaymentTxStatus.REJECTED) {
            throw ApiException.conflict("BAD_STATE", "Cannot attach a slip to a rejected payment");
        }
        String stored = files.storePrivateSlip(file);
        tx.setSlipFile(stored);
        audit.log(buyerId, "PAYMENT_SLIP_UPLOADED", "ORDER", orderId, "payment#" + paymentId);
        return buildSummary(o);
    }

    @Transactional(readOnly = true)
    public Resource loadSlip(Long viewerId, boolean admin, Long orderId, Long paymentId) {
        partyOrAdmin(viewerId, admin, orderId);
        OrderPayment tx = payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("Payment"));
        if (!tx.getOrderId().equals(orderId) || tx.getSlipFile() == null) throw ApiException.notFound("Slip");
        return files.loadPrivateSlip(tx.getSlipFile());
    }

    /** Farmer confirms receipt (or rejects an unreceived bank slip / cash entry). */
    public OrderPaymentSummaryDto verifyPayment(Long farmerId, Long orderId, Long paymentId, VerifyPaymentRequest r) {
        Order o = orders.lockById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
        if (!o.getBuyer().getId().equals(farmerId) && !o.getFarmer().getId().equals(farmerId)) {
            throw ApiException.notFound("Order");
        }
        if (!o.getFarmer().getId().equals(farmerId)) {
            throw ApiException.forbidden("FARMER_ONLY", "Only the farmer confirms receipt of payment");
        }
        OrderPayment tx = payments.findById(paymentId).orElseThrow(() -> ApiException.notFound("Payment"));
        if (!tx.getOrderId().equals(orderId)) throw ApiException.notFound("Payment");
        if (tx.getStatus() != PaymentTxStatus.PENDING_VERIFICATION) {
            throw ApiException.conflict("BAD_STATE", "This payment has already been processed");
        }

        if (Boolean.TRUE.equals(r.approved())) {
            tx.setStatus(PaymentTxStatus.VERIFIED);
            tx.setVerifiedBy(farmerId);
            tx.setVerifiedAt(Instant.now());
            audit.log(farmerId, "PAYMENT_CONFIRMED", "ORDER", orderId, "payment#" + paymentId + " Rs." + tx.getAmount());
            notifications.notify(o.getBuyer().getId(), "PAYMENT_VERIFIED",
                    "Farmer confirmed your payment of Rs. " + tx.getAmount() + " (" + o.getOrderNo() + ")",
                    "/orders/" + orderId);
        } else {
            tx.setStatus(PaymentTxStatus.REJECTED);
            tx.setVerifiedBy(farmerId);
            tx.setVerifiedAt(Instant.now());
            tx.setRejectionNote(clean(r.rejectionNote()));
            audit.log(farmerId, "PAYMENT_REJECTED", "ORDER", orderId, "payment#" + paymentId);
            notifications.notify(o.getBuyer().getId(), "PAYMENT_REJECTED",
                    "Payment of Rs. " + tx.getAmount() + " was not confirmed by farmer (" + o.getOrderNo() + ")",
                    "/orders/" + orderId);
        }
        return buildSummary(o);
    }

    // ---------- Mandatory Business-Rule Gates ----------

    /** Gate 1: Farmer cannot start packing (PROCESSING) until at least the 40% advance deposit is VERIFIED. */
    @Transactional(readOnly = true)
    public void requireDepositForPacking(Order o) {
        OrderPaymentSummaryDto s = buildSummary(o);
        if (!s.depositSatisfied()) {
            throw ApiException.conflict("DEPOSIT_REQUIRED",
                    "Buyer must pay at least the 40% advance deposit (Rs. " + s.depositRequired()
                            + ") and have it confirmed before packing starts");
        }
    }

    /**
     * Gate 2: Farmer cannot ship/dispatch goods via courier or vehicle until 100% of buyerPayableToFarmer is VERIFIED.
     * For in-person BUYER_PICKUP meetups, 40% deposit is required upfront and remaining 60% may be paid Cash-in-Hand at meetup.
     */
    @Transactional(readOnly = true)
    public void requirePaymentForDispatch(Order o, DeliveryProvider provider) {
        OrderPaymentSummaryDto s = buildSummary(o);
        if (!s.depositSatisfied()) {
            throw ApiException.conflict("DEPOSIT_REQUIRED",
                    "40% advance deposit (Rs. " + s.depositRequired() + ") must be confirmed before delivery");
        }
        if (provider != DeliveryProvider.BUYER_PICKUP && !s.fullyPaid()) {
            throw ApiException.conflict("PAYMENT_REQUIRED_BEFORE_DISPATCH",
                    "Buyer must complete full payment (remaining Rs. " + s.remainingToFarmer()
                            + ") before produce is shipped");
        }
    }

    /** Gate 3: Order cannot be marked COMPLETED until 100% of buyerPayableToFarmer (including meetup cash) is VERIFIED. */
    @Transactional(readOnly = true)
    public void requireFullPaymentForCompletion(Order o) {
        OrderPaymentSummaryDto s = buildSummary(o);
        if (!s.fullyPaid()) {
            throw ApiException.conflict("PAYMENT_INCOMPLETE",
                    "Full payment (remaining Rs. " + s.remainingToFarmer()
                            + ") must be paid and confirmed by the farmer before completing the order");
        }
    }

    private static String clean(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
