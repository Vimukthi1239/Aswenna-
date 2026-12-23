package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.Report;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.ReportRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@Transactional
public class ReportService {
    private final Repos.Reports reports;
    private final Repos.Users users;
    private final Repos.Listings listings;
    private final AuditService audit;

    public ReportService(Repos.Reports reports, Repos.Users users, Repos.Listings listings, AuditService audit) {
        this.reports = reports; this.users = users; this.listings = listings; this.audit = audit;
    }

    public void create(Long reporterId, ReportRequest r) {
        if ((r.targetUserId() == null) == (r.targetListingId() == null)) {
            throw ApiException.badRequest("BAD_REQUEST", "Report either a user or a listing");
        }
        if (r.targetUserId() != null) {
            if (r.targetUserId().equals(reporterId)) throw ApiException.badRequest("BAD_REQUEST", "You cannot report yourself");
            users.findById(r.targetUserId()).orElseThrow(() -> ApiException.notFound("User"));
        } else {
            var l = listings.findById(r.targetListingId()).orElseThrow(() -> ApiException.notFound("Listing"));
            if (l.getFarmer().getId().equals(reporterId)) throw ApiException.badRequest("BAD_REQUEST", "You cannot report your own listing");
        }
        Report rep = new Report();
        rep.setReporterId(reporterId);
        rep.setTargetUserId(r.targetUserId());
        rep.setTargetListingId(r.targetListingId());
        rep.setReason(r.reason());
        rep.setDetails(r.details() == null || r.details().isBlank() ? null : r.details().trim());
        rep.setStatus(ReportStatus.OPEN);
        rep.setCreatedAt(Instant.now());
        reports.save(rep);
        audit.log(reporterId, "REPORT_FILED", rep.getTargetUserId() != null ? "USER" : "LISTING",
                rep.getTargetUserId() != null ? rep.getTargetUserId() : rep.getTargetListingId(), r.reason().name());
    }
}
