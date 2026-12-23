package lk.agrimarket.service;

import lk.agrimarket.config.AppProps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * SMS gateway seam. Replace this bean with a real provider (Dialog/Mobitel/Twilio, etc.) in production.
 * The OTP value is only written to the log when app.otp.expose-in-response=true (development only).
 */
@Component
public class SmsSender {
    private static final Logger log = LoggerFactory.getLogger(SmsSender.class);
    private final boolean dev;

    public SmsSender(AppProps props) { this.dev = props.otp().exposeInResponse(); }

    public void sendOtp(String phone, String code) {
        String masked = "****" + phone.substring(Math.max(0, phone.length() - 4));
        if (dev) log.info("[DEV ONLY] OTP for {} is {}", masked, code);
        else log.info("OTP SMS queued for {} (no SMS provider configured)", masked);
    }
}
