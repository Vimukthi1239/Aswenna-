package lk.agrimarket.service;

import jakarta.persistence.criteria.Predicate;
import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class AdminService {
    private final Repos.Users users;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final Repos.Offers offers;
    private final Repos.Orders orders;
    private final Repos.Reports reports;
    private final Repos.AuditLogs auditLogs;
    private final AuthService auth;
    private final OrderService orderService;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Views views;

    public AdminService(Repos.Users users, Repos.Listings listings, Repos.Requirements requirements,
                        Repos.Offers offers, Repos.Orders orders, Repos.Reports reports, Repos.AuditLogs auditLogs,
                        AuthService auth, OrderService orderService, NotificationService notifications,
                        AuditService audit, Views views) {
        this.users = users; this.listings = listings; this.requirements = requirements; this.offers = offers;
        this.orders = orders; this.reports = reports; this.auditLogs = auditLogs; this.auth = auth;
        this.orderService = orderService; this.notifications = notifications; this.audit = audit; this.views = views;
    }

    @Transactional(readOnly = true)
    public DashboardDto dashboard() {
        return new DashboardDto(
                users.countByRoleAndStatus(Role.FARMER, UserStatus.ACTIVE),
                users.countByRoleAndStatus(Role.BUYER, UserStatus.ACTIVE),
                listings.count(), listings.countByStatus(ListingStatus.ACTIVE),
                requirements.count(), offers.count(), orders.count(),
                users.countByLastActiveAtAfter(Instant.now().minus(7, ChronoUnit.DAYS)),
                reports.countByStatusAndTargetUserIdNotNull(ReportStatus.OPEN),
                reports.countByStatusAndTargetListingIdNotNull(ReportStatus.OPEN),
                reports.findByStatusOrderByCreatedAtDesc(ReportStatus.OPEN).size(),
                orders.countByStatus(OrderStatus.DISPUTED));
    }

    @Transactional(readOnly = true)
    public PageDto<AdminUserDto> users(Role role, UserStatus status, String q, int page, int size) {
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (role != null) ps.add(cb.equal(root.get("role"), role));
            if (status != null) ps.add(cb.equal(root.get("status"), status));
            if (q != null && !q.isBlank()) ps.add(cb.like(cb.lower(root.get("fullName")), ListingService.like(q), '\\'));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<User> p = users.findAll(spec, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "createdAt")));
        return new PageDto<>(p.map(u -> new AdminUserDto(u.getId(), u.getRole(), u.getFullName(), u.getDistrict(),
                u.getCity(), u.getStatus(), u.isPhoneVerified(), u.getCreatedAt(), u.getLastActiveAt())).getContent(),
                p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }

    public void setUserStatus(Long adminId, Long userId, UserStatus status) {
        if (status != UserStatus.ACTIVE && status != UserStatus.SUSPENDED) {
            throw ApiException.badRequest("BAD_REQUEST", "Status must be ACTIVE or SUSPENDED");
        }
        User u = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (u.getRole() == Role.ADMIN || u.getId().equals(adminId)) throw ApiException.forbidden("FORBIDDEN", "Cannot change this account");
        if (u.getStatus() == UserStatus.DELETED || u.getStatus() == UserStatus.PENDING_VERIFICATION) {
            throw ApiException.conflict("BAD_STATE", "Account is not in a state that can be changed");
        }
        u.setStatus(status);
        if (status == UserStatus.SUSPENDED) auth.revokeAll(userId);
        audit.log(adminId, status == UserStatus.SUSPENDED ? "USER_SUSPENDED" : "USER_REACTIVATED", "USER", userId, null);
    }

    @Transactional(readOnly = true)
    public PageDto<ListingDto> listings(ListingStatus status, String q, int page, int size) {
        Specification<Listing> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            if (status != null) ps.add(cb.equal(root.get("status"), status));
            if (q != null && !q.isBlank()) ps.add(cb.like(cb.lower(root.get("productName")), ListingService.like(q), '\\'));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        Page<Listing> p = listings.findAll(spec, PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)),
                Sort.by(Sort.Direction.DESC, "createdAt")));
        return new PageDto<>(p.map(views::listing).getContent(), p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }

    public void removeListing(Long adminId, Long listingId, String reason) {
        Listing l = listings.findById(listingId).orElseThrow(() -> ApiException.notFound("Listing"));
        l.setStatus(ListingStatus.REMOVED);
        l.setUpdatedAt(Instant.now());
        audit.log(adminId, "LISTING_REMOVED", "LISTING", listingId, reason);
        notifications.notify(l.getFarmer().getId(), "LISTING_REMOVED",
                "Your listing \"" + l.getProductName() + "\" was removed by moderators", "/dashboard");
    }

    @Transactional(readOnly = true)
    public List<ReportDto> reports(ReportStatus status) {
        return reports.findByStatusOrderByCreatedAtDesc(status == null ? ReportStatus.OPEN : status).stream().map(r -> new ReportDto(
                r.getId(), r.getReporterId(), name(r.getReporterId()), r.getTargetUserId(),
                r.getTargetUserId() == null ? null : name(r.getTargetUserId()), r.getTargetListingId(),
                r.getTargetListingId() == null ? null : listings.findById(r.getTargetListingId()).map(Listing::getProductName).orElse("-"),
                r.getReason(), r.getDetails(), r.getStatus(), r.getCreatedAt(), r.getResolution())).toList();
    }

    private String name(Long id) { return users.findById(id).map(User::getFullName).orElse("-"); }

    public void resolveReport(Long adminId, Long id, ResolveReportRequest r) {
        Report rep = reports.findById(id).orElseThrow(() -> ApiException.notFound("Report"));
        if (rep.getStatus() != ReportStatus.OPEN) throw ApiException.conflict("BAD_STATE", "Report already handled");
        rep.setStatus(Boolean.TRUE.equals(r.actionTaken()) ? ReportStatus.RESOLVED : ReportStatus.DISMISSED);
        rep.setResolvedBy(adminId);
        rep.setResolution(r.resolution());
        audit.log(adminId, "REPORT_" + rep.getStatus(), "REPORT", id, r.resolution());
        notifications.notify(rep.getReporterId(), "REPORT_HANDLED", "Your report was reviewed", "/dashboard");
    }

    @Transactional(readOnly = true)
    public List<OrderDto> orders(OrderStatus status, Long adminId) {
        List<Order> list = status == null ? orders.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                : orders.findAll(Sort.by(Sort.Direction.DESC, "createdAt")).stream().filter(o -> o.getStatus() == status).toList();
        return list.stream().limit(300).map(o -> views.order(o, adminId)).toList();
    }

    public OrderDto resolveDispute(Long adminId, Long orderId, boolean complete) {
        return orderService.adminResolve(adminId, orderId, complete);
    }

    @Transactional(readOnly = true)
    public PageDto<AuditDto> audit(int page, int size) {
        Page<AuditLog> p = auditLogs.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size))));
        return new PageDto<>(p.map(a -> new AuditDto(a.getId(), a.getActorId(), a.getAction(), a.getTargetType(),
                a.getTargetId(), a.getDetails(), a.getCreatedAt())).getContent(),
                p.getNumber(), p.getSize(), p.getTotalElements(), p.getTotalPages());
    }
}
