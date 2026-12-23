package lk.agrimarket.service;

import lk.agrimarket.security.CryptoService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Development / sandbox card checkout adapter.
 * Accepts only non-sensitive cardholder name + last-4 digits (never full PAN or CVV) and issues a signed reference.
 * Replace with a @Primary PayHere / Stripe hosted-checkout adapter when merchant credentials are provisioned.
 */
@Component
public class SandboxCardGatewayAdapter implements PaymentGatewayAdapter {
    private final CryptoService crypto;

    public SandboxCardGatewayAdapter(CryptoService crypto) {
        this.crypto = crypto;
    }

    @Override
    public boolean sandboxMode() {
        return true;
    }

    @Override
    public ChargeResult chargeCard(String orderNo, BigDecimal amount, String cardHolder, String cardLast4) {
        String last4 = (cardLast4 == null || !cardLast4.matches("\\d{4}")) ? "4242" : cardLast4;
        String ref = "CARD-SBX-" + crypto.randomDigits(8).toUpperCase(Locale.ROOT);
        return new ChargeResult(ref, last4);
    }
}
