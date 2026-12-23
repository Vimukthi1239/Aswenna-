package lk.agrimarket.service;

import java.math.BigDecimal;

/**
 * Seam for PCI-safe card payment gateways (e.g. PayHere Sri Lanka / Stripe hosted checkout).
 * Implementations must NEVER store or log full 16-digit card numbers (PAN) or CVV codes.
 */
public interface PaymentGatewayAdapter {
    record ChargeResult(String gatewayReference, String cardLast4) {}

    boolean sandboxMode();

    ChargeResult chargeCard(String orderNo, BigDecimal amount, String cardHolder, String cardLast4);
}
