package lk.agrimarket.web;

import jakarta.validation.Valid;
import lk.agrimarket.config.AppProps;
import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.service.AuthService;
import lk.agrimarket.web.Dto.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private static final String COOKIE = "agri_refresh";
    private final AuthService auth;
    private final AppProps props;

    public AuthController(AuthService auth, AppProps props) {
        this.auth = auth;
        this.props = props;
    }

    @PostMapping("/auth/register")
    public RegisterResponse register(@Valid @RequestBody RegisterRequest r) { return auth.register(r); }

    @PostMapping("/auth/resend-otp")
    public RegisterResponse resend(@Valid @RequestBody PhoneRequest r) { return auth.resendOtp(r.phone()); }

    @PostMapping("/auth/verify-otp")
    public ResponseEntity<AuthResponse> verify(@Valid @RequestBody VerifyOtpRequest r) {
        return withCookie(auth.verifyOtp(r.phone(), r.code()));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest r) {
        return withCookie(auth.login(r.phone(), r.password()));
    }

    /** Needs the X-Requested-With header: a cross-site form/image request cannot add it. */
    @PostMapping("/auth/refresh")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = COOKIE, required = false) String token,
                                                @RequestHeader(name = "X-Requested-With", required = false) String xrw) {
        if (xrw == null) throw ApiException.forbidden("FORBIDDEN", "Missing header");
        try {
            return withCookie(auth.refresh(token));
        } catch (ApiException e) {
            return ResponseEntity.status(e.status())
                    .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
                    .body(null);
        }
    }

    @PostMapping("/auth/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String token) {
        auth.logout(token);
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    private ResponseEntity<AuthResponse> withCookie(AuthService.Session s) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie(s.refreshToken(), Duration.ofDays(props.security().refreshTokenDays())).toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(s.body());
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value)
                .httpOnly(true).secure(props.security().secureCookies()).sameSite("Strict")
                .path("/api/auth").maxAge(maxAge).build();
    }

    /** Static reference data used by the forms and filters. */
    @GetMapping("/meta")
    public Map<String, Object> meta() {
        Map<String, Object> m = new LinkedHashMap<>();
        Map<String, List<String>> districts = new LinkedHashMap<>();
        for (District d : District.values()) {
            districts.put(d.name(), d.neighbours().stream().map(Enum::name).sorted().toList());
        }
        m.put("districts", districts);
        m.put("categories", Arrays.stream(Category.values()).map(Enum::name).toList());
        m.put("grades", Arrays.stream(Grade.values()).map(Enum::name).toList());
        m.put("businessTypes", Arrays.stream(BusinessType.values()).map(Enum::name).toList());
        m.put("deliveryProviders", Arrays.stream(DeliveryProvider.values()).map(Enum::name).toList());
        m.put("reportReasons", Arrays.stream(ReportReason.values()).map(Enum::name).toList());
        return m;
    }
}
