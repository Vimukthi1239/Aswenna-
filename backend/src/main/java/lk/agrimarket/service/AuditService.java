package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.AuditLog;
import lk.agrimarket.repo.Repos;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class AuditService {
    private final Repos.AuditLogs logs;

    public AuditService(Repos.AuditLogs logs) { this.logs = logs; }

    @Transactional(propagation = Propagation.REQUIRED)
    public void log(Long actorId, String action, String targetType, Long targetId, String details) {
        AuditLog a = new AuditLog();
        a.setActorId(actorId);
        a.setAction(action);
        a.setTargetType(targetType);
        a.setTargetId(targetId);
        a.setDetails(details == null ? null : details.substring(0, Math.min(details.length(), 500)));
        a.setCreatedAt(Instant.now());
        logs.save(a);
    }
}
