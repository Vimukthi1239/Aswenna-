package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.Notification;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.NotificationDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class NotificationService {
    private final Repos.Notifications repo;

    public NotificationService(Repos.Notifications repo) { this.repo = repo; }

    /** type is a stable key the UI translates; text is an English fallback. */
    public void notify(Long userId, String type, String text, String link) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setText(text.substring(0, Math.min(text.length(), 300)));
        n.setLink(link);
        n.setRead(false);
        n.setCreatedAt(Instant.now());
        repo.save(n);
    }

    @Transactional(readOnly = true)
    public List<NotificationDto> list(Long userId) {
        return repo.findTop50ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(n -> new NotificationDto(n.getId(), n.getType(), n.getText(), n.getLink(), n.isRead(), n.getCreatedAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public long unread(Long userId) { return repo.countByUserIdAndReadFalse(userId); }

    public void markRead(Long userId, Long id) {
        Notification n = repo.findById(id).orElseThrow(() -> ApiException.notFound("Notification"));
        if (!n.getUserId().equals(userId)) throw ApiException.notFound("Notification");
        n.setRead(true);
    }

    public void markAllRead(Long userId) {
        repo.findByUserIdAndReadFalse(userId).forEach(n -> n.setRead(true));
    }
}
