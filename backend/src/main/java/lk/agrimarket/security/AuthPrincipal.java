package lk.agrimarket.security;

import lk.agrimarket.domain.Enums.Role;

public record AuthPrincipal(long id, Role role) {
    public boolean isAdmin() { return role == Role.ADMIN; }
}
