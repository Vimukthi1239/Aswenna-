package lk.agrimarket.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lk.agrimarket.domain.Enums.UserStatus;
import lk.agrimarket.repo.Repos;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Validates the bearer token and re-checks the account status on every request (so suspensions apply at once). */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwt;
    private final Repos.Users users;

    public JwtAuthFilter(JwtService jwt, Repos.Users users) {
        this.jwt = jwt;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String header = req.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            jwt.parse(header.substring(7)).flatMap(p ->
                    users.findById(p.id()).filter(u -> u.getStatus() == UserStatus.ACTIVE).map(u -> {
                        Instant now = Instant.now();
                        if (u.getLastActiveAt() == null || Duration.between(u.getLastActiveAt(), now).toMinutes() >= 5) {
                            u.setLastActiveAt(now);
                            users.save(u);
                        }
                        return new AuthPrincipal(u.getId(), u.getRole());
                    })
            ).ifPresent(p -> {
                var auth = new UsernamePasswordAuthenticationToken(
                        p, null, List.of(new SimpleGrantedAuthority("ROLE_" + p.role().name())));
                SecurityContextHolder.getContext().setAuthentication(auth);
            });
        }
        chain.doFilter(req, res);
    }
}
