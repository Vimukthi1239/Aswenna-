package lk.agrimarket.web;

import jakarta.validation.Valid;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.security.AuthPrincipal;
import lk.agrimarket.service.AdminService;
import lk.agrimarket.web.Dto.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService admin;

    public AdminController(AdminService admin) { this.admin = admin; }

    @GetMapping("/dashboard")
    public DashboardDto dashboard() { return admin.dashboard(); }

    @GetMapping("/users")
    public PageDto<AdminUserDto> users(@RequestParam(required = false) Role role, @RequestParam(required = false) UserStatus status,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return admin.users(role, status, q, page, size);
    }

    public record StatusBody(UserStatus status) {}

    @PatchMapping("/users/{id}/status")
    public ResponseEntity<Void> userStatus(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @RequestBody StatusBody b) {
        admin.setUserStatus(p.id(), id, b.status());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/listings")
    public PageDto<ListingDto> listings(@RequestParam(required = false) ListingStatus status, @RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return admin.listings(status, q, page, size);
    }

    public record ReasonBody(String reason) {}

    @DeleteMapping("/listings/{id}")
    public ResponseEntity<Void> removeListing(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id,
                                              @RequestBody(required = false) ReasonBody b) {
        admin.removeListing(p.id(), id, b == null ? null : b.reason());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reports")
    public List<ReportDto> reports(@RequestParam(required = false) ReportStatus status) { return admin.reports(status); }

    @PostMapping("/reports/{id}/resolve")
    public ResponseEntity<Void> resolve(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody ResolveReportRequest r) {
        admin.resolveReport(p.id(), id, r);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/orders")
    public List<OrderDto> orders(@AuthenticationPrincipal AuthPrincipal p, @RequestParam(required = false) OrderStatus status) {
        return admin.orders(status, p.id());
    }

    public record DisputeBody(boolean complete) {}

    @PostMapping("/orders/{id}/resolve-dispute")
    public OrderDto resolveDispute(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @RequestBody DisputeBody b) {
        return admin.resolveDispute(p.id(), id, b.complete());
    }

    @GetMapping("/audit")
    public PageDto<AuditDto> audit(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        return admin.audit(page, size);
    }
}
