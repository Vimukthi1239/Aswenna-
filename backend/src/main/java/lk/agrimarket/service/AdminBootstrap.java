package lk.agrimarket.service;

import lk.agrimarket.config.AppProps;
import lk.agrimarket.domain.Entities.User;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.domain.District;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;

/** Creates the first administrator from environment variables (only if none exists and a password is supplied). */
@Component
public class AdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private final Repos.Users users;
    private final CryptoService crypto;
    private final PasswordEncoder encoder;
    private final AppProps props;

    public AdminBootstrap(Repos.Users users, CryptoService crypto, PasswordEncoder encoder, AppProps props) {
        this.users = users; this.crypto = crypto; this.encoder = encoder; this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        var a = props.admin();
        if (a == null || a.password() == null || a.password().isBlank() || a.phone() == null || a.phone().isBlank()) return;
        if (users.countByRole(Role.ADMIN) > 0) return;
        String phone = AuthService.normalizePhone(a.phone());
        AuthService.checkPassword(a.password());
        Instant now = Instant.now();
        User u = new User();
        u.setRole(Role.ADMIN);
        u.setFullName(a.name() == null || a.name().isBlank() ? "Administrator" : a.name());
        u.setPhoneHash(crypto.blindIndex(phone));
        u.setPhoneEnc(crypto.encrypt(phone));
        u.setPasswordHash(encoder.encode(a.password()));
        u.setDistrict(District.COLOMBO);
        u.setCity("Colombo");
        u.setStatus(UserStatus.ACTIVE);
        u.setPhoneVerified(true);
        u.setConsentAt(now);
        u.setCreatedAt(now);
        u.setLastActiveAt(now);
        users.save(u);
        log.info("Bootstrap administrator created");
    }
}
