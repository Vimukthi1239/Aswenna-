package lk.agrimarket.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Application settings. All secrets come from environment variables (see application.yml). */
@ConfigurationProperties(prefix = "app")
public record AppProps(
        Security security,
        Otp otp,
        Storage storage,
        Cors cors,
        Offer offer,
        Admin admin) {

    public record Security(String jwtSecret, String encryptionKey, String hmacKey,
                           long accessTokenMinutes, long refreshTokenDays, boolean secureCookies) {}

    public record Otp(boolean exposeInResponse, long ttlMinutes) {}

    public record Storage(String uploadDir, long maxImageBytes) {}

    public record Cors(List<String> allowedOrigins) {}

    public record Offer(long expiryHours) {}

    /** Optional first-admin bootstrap. Leave password empty to skip. */
    public record Admin(String phone, String password, String name) {}
}
