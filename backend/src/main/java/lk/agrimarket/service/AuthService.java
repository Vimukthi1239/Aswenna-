package lk.agrimarket.service;

import lk.agrimarket.config.AppProps;
import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import lk.agrimarket.security.JwtService;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

@Service
@Transactional(noRollbackFor = ApiException.class)   // failed-login counters / OTP attempts must persist
public class AuthService {
    private static final int MAX_FAILED = 5;
    private static final Duration LOCK = Duration.ofMinutes(15);
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final Pattern PHONE = Pattern.compile("^(?:\\+94|0)?(\\d{9})$");
    private static final Pattern HAS_LETTER = Pattern.compile(".*[A-Za-z].*");
    private static final Pattern HAS_DIGIT = Pattern.compile(".*\\d.*");

    private final Repos.Users users;
    private final Repos.Otps otps;
    private final Repos.RefreshTokens refreshTokens;
    private final PasswordEncoder encoder;
    private final CryptoService crypto;
    private final JwtService jwt;
    private final Views views;
    private final SmsSender sms;
    private final AuditService audit;
    private final AppProps props;
    private final String dummyHash;

    public AuthService(Repos.Users users, Repos.Otps otps, Repos.RefreshTokens refreshTokens, PasswordEncoder encoder,
                       CryptoService crypto, JwtService jwt, Views views, SmsSender sms, AuditService audit,
                       AppProps props) {
        this.users = users;
        this.otps = otps;
        this.refreshTokens = refreshTokens;
        this.encoder = encoder;
        this.crypto = crypto;
        this.jwt = jwt;
        this.views = views;
        this.sms = sms;
        this.audit = audit;
        this.props = props;
        this.dummyHash = encoder.encode("timing-equalizer-password");
    }

    public record Session(AuthResponse body, String refreshToken) {}

    // ---------- helpers ----------
    public static String normalizePhone(String raw) {
        String cleaned = raw == null ? "" : raw.replaceAll("[\\s\\-()]", "");
        var m = PHONE.matcher(cleaned);
        if (!m.matches()) throw ApiException.badRequest("INVALID_PHONE", "Enter a valid Sri Lankan phone number");
        return "+94" + m.group(1);
    }

    public static void checkPassword(String pw) {
        if (pw.length() < 8 || !HAS_LETTER.matcher(pw).matches() || !HAS_DIGIT.matcher(pw).matches()) {
            throw ApiException.badRequest("WEAK_PASSWORD", "Password must be 8+ characters with letters and numbers");
        }
    }

    // ---------- register / otp ----------
    public RegisterResponse register(RegisterRequest r) {
        if (r.role() == Role.ADMIN) throw ApiException.forbidden("FORBIDDEN", "Not allowed");
        if (r.role() == Role.BUYER && r.businessType() == null) {
            throw ApiException.badRequest("BUSINESS_TYPE_REQUIRED", "Business type is required for buyers");
        }
        checkPassword(r.password());
        String phone = normalizePhone(r.phone());
        String phoneHash = crypto.blindIndex(phone);
        var existingByPhone = users.findByPhoneHash(phoneHash);
        if (existingByPhone.isPresent() && existingByPhone.get().getStatus() != UserStatus.PENDING_VERIFICATION) {
            throw ApiException.conflict("PHONE_TAKEN", "This phone number is already registered");
        }
        User u = existingByPhone.orElseGet(User::new);
        String email = r.email() == null || r.email().isBlank() ? null : r.email().trim().toLowerCase();
        String emailHash = email == null ? null : crypto.blindIndex(email);
        if (emailHash != null && users.findByEmailHash(emailHash)
                .filter(x -> u.getId() == null || !x.getId().equals(u.getId())).isPresent()) {
            throw ApiException.conflict("EMAIL_TAKEN", "This email is already registered");
        }
        Instant now = Instant.now();
        u.setRole(r.role());
        u.setFullName(r.fullName().trim());
        u.setPhoneHash(phoneHash);
        u.setPhoneEnc(crypto.encrypt(phone));
        u.setEmailHash(emailHash);
        u.setEmailEnc(crypto.encrypt(email));
        u.setPasswordHash(encoder.encode(r.password()));
        u.setDistrict(r.district());
        u.setCity(r.city().trim());
        u.setBusinessType(r.role() == Role.BUYER ? r.businessType() : null);
        u.setAddressEnc(crypto.encrypt(blankToNull(r.address())));
        u.setProfileDetails(blankToNull(r.profileDetails()));
        u.setStatus(UserStatus.PENDING_VERIFICATION);
        u.setPhoneVerified(false);
        u.setPreferredLang(r.preferredLang() == null ? "si" : r.preferredLang());
        u.setConsentAt(now);
        u.setCreatedAt(now);
        u.setLastActiveAt(now);
        users.save(u);
        audit.log(u.getId(), "USER_REGISTERED", "USER", u.getId(), u.getRole().name());
        String code = issueOtp(u, phone);
        return new RegisterResponse(u.getId(), true, props.otp().exposeInResponse() ? code : null);
    }

    private String issueOtp(User u, String phone) {
        otps.findByUserIdAndUsedFalse(u.getId()).forEach(o -> o.setUsed(true));
        String code = crypto.randomDigits(6);
        OtpCode o = new OtpCode();
        o.setUserId(u.getId());
        o.setCodeHash(crypto.blindIndex(u.getId() + ":" + code));
        o.setExpiresAt(Instant.now().plus(Duration.ofMinutes(props.otp().ttlMinutes())));
        otps.save(o);
        sms.sendOtp(phone, code);
        return code;
    }

    /** Always answers the same way so it cannot be used to discover registered numbers. */
    public RegisterResponse resendOtp(String rawPhone) {
        String phone = normalizePhone(rawPhone);
        var found = users.findByPhoneHash(crypto.blindIndex(phone))
                .filter(u -> u.getStatus() == UserStatus.PENDING_VERIFICATION);
        String code = found.map(u -> issueOtp(u, phone)).orElse(null);
        return new RegisterResponse(null, true, props.otp().exposeInResponse() ? code : null);
    }

    public Session verifyOtp(String rawPhone, String code) {
        String phone = normalizePhone(rawPhone);
        User u = users.findByPhoneHash(crypto.blindIndex(phone))
                .filter(x -> x.getStatus() == UserStatus.PENDING_VERIFICATION)
                .orElseThrow(() -> ApiException.badRequest("OTP_INVALID", "Invalid or expired code"));
        OtpCode o = otps.findByUserIdAndUsedFalse(u.getId()).stream().findFirst()
                .orElseThrow(() -> ApiException.badRequest("OTP_INVALID", "Invalid or expired code"));
        if (o.getExpiresAt().isBefore(Instant.now()) || o.getAttempts() >= MAX_OTP_ATTEMPTS) {
            o.setUsed(true);
            throw ApiException.badRequest("OTP_INVALID", "Invalid or expired code");
        }
        if (!java.security.MessageDigest.isEqual(
                o.getCodeHash().getBytes(), crypto.blindIndex(u.getId() + ":" + code).getBytes())) {
            o.setAttempts(o.getAttempts() + 1);
            otps.save(o);
            throw ApiException.badRequest("OTP_INVALID", "Invalid or expired code");
        }
        o.setUsed(true);
        u.setPhoneVerified(true);
        u.setStatus(UserStatus.ACTIVE);
        audit.log(u.getId(), "PHONE_VERIFIED", "USER", u.getId(), null);
        return startSession(u);
    }

    // ---------- login / tokens ----------
    public Session login(String rawPhone, String password) {
        String phone;
        try { phone = normalizePhone(rawPhone); }
        catch (ApiException e) { throw ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong phone number or password"); }
        var found = users.findByPhoneHash(crypto.blindIndex(phone));
        if (found.isEmpty() || found.get().getStatus() == UserStatus.DELETED) {
            encoder.matches(password, dummyHash);   // equalize timing
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong phone number or password");
        }
        User u = found.get();
        Instant now = Instant.now();
        if (u.getLockedUntil() != null && u.getLockedUntil().isAfter(now)) {
            throw new ApiException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS, "ACCOUNT_LOCKED",
                    "Too many failed attempts. Try again later.");
        }
        if (!encoder.matches(password, u.getPasswordHash())) {
            u.setFailedAttempts(u.getFailedAttempts() + 1);
            if (u.getFailedAttempts() >= MAX_FAILED) {
                u.setLockedUntil(now.plus(LOCK));
                u.setFailedAttempts(0);
                audit.log(u.getId(), "ACCOUNT_LOCKED", "USER", u.getId(), "too many failed logins");
            }
            users.save(u);
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Wrong phone number or password");
        }
        u.setFailedAttempts(0);
        u.setLockedUntil(null);
        if (u.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw ApiException.forbidden("PHONE_NOT_VERIFIED", "Please verify your phone number");
        }
        if (u.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("ACCOUNT_SUSPENDED", "This account has been suspended");
        }
        return startSession(u);
    }

    private Session startSession(User u) {
        String raw = crypto.randomToken();
        RefreshToken t = new RefreshToken();
        t.setUserId(u.getId());
        t.setTokenHash(CryptoService.sha256(raw));
        t.setExpiresAt(Instant.now().plus(Duration.ofDays(props.security().refreshTokenDays())));
        refreshTokens.save(t);
        u.setLastActiveAt(Instant.now());
        AuthResponse body = new AuthResponse(jwt.issueAccessToken(u.getId(), u.getRole()),
                jwt.accessTtlSeconds(), views.me(u));
        return new Session(body, raw);
    }

    /** Rotating refresh tokens; presenting an already-used token revokes the whole family (theft detection). */
    public Session refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) throw ApiException.unauthorized("UNAUTHORIZED", "Please sign in");
        RefreshToken t = refreshTokens.findByTokenHash(CryptoService.sha256(rawToken))
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Please sign in"));
        if (t.isRevoked()) {
            refreshTokens.findByUserIdAndRevokedFalse(t.getUserId()).forEach(x -> x.setRevoked(true));
            audit.log(t.getUserId(), "REFRESH_TOKEN_REUSE", "USER", t.getUserId(), "possible token theft");
            throw ApiException.unauthorized("UNAUTHORIZED", "Please sign in");
        }
        if (t.getExpiresAt().isBefore(Instant.now())) {
            t.setRevoked(true);
            throw ApiException.unauthorized("UNAUTHORIZED", "Please sign in");
        }
        User u = users.findById(t.getUserId()).filter(x -> x.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Please sign in"));
        t.setRevoked(true);
        return startSession(u);
    }

    public void logout(String rawToken) {
        if (rawToken == null) return;
        refreshTokens.findByTokenHash(CryptoService.sha256(rawToken)).ifPresent(t -> t.setRevoked(true));
    }

    public void revokeAll(Long userId) {
        refreshTokens.findByUserIdAndRevokedFalse(userId).forEach(t -> t.setRevoked(true));
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
