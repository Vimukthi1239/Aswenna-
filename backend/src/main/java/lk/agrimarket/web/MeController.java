package lk.agrimarket.web;

import jakarta.validation.Valid;
import lk.agrimarket.security.AuthPrincipal;
import lk.agrimarket.service.NotificationService;
import lk.agrimarket.service.UserService;
import lk.agrimarket.web.Dto.*;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MeController {
    private final UserService users;
    private final NotificationService notifications;

    public MeController(UserService users, NotificationService notifications) {
        this.users = users;
        this.notifications = notifications;
    }

    @GetMapping("/me")
    public Me me(@AuthenticationPrincipal AuthPrincipal p) { return users.me(p.id()); }

    @PutMapping("/me")
    public Me update(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody UpdateProfileRequest r) {
        return users.updateProfile(p.id(), r);
    }

    @PostMapping(value = "/me/photo", consumes = "multipart/form-data")
    public Me photo(@AuthenticationPrincipal AuthPrincipal p, @RequestPart("file") MultipartFile file) {
        return users.uploadPhoto(p.id(), file);
    }

    @PostMapping("/me/password")
    public ResponseEntity<Void> password(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ChangePasswordRequest r) {
        users.changePassword(p.id(), r);
        return ResponseEntity.noContent().build();
    }

    /** Right to erasure. */
    @PostMapping("/me/delete")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody DeleteAccountRequest r) {
        users.deleteAccount(p.id(), r.password());
        return ResponseEntity.noContent().build();
    }

    /** Right of access / data portability. */
    @GetMapping("/me/export")
    public ResponseEntity<Map<String, Object>> export(@AuthenticationPrincipal AuthPrincipal p) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"my-agrimarket-data.json\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(users.export(p.id()));
    }

    // ----- other users -----
    @GetMapping("/users/{id}")
    public PublicUser profile(@PathVariable Long id) { return users.publicProfile(id); }

    @GetMapping("/users/{id}/reviews")
    public List<ReviewDto> reviews(@PathVariable Long id) { return users.userReviews(id); }

    @PostMapping("/users/{id}/block")
    public ResponseEntity<Void> block(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        users.block(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/users/{id}/block")
    public ResponseEntity<Void> unblock(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        users.unblock(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me/blocks")
    public List<PublicUser> blocks(@AuthenticationPrincipal AuthPrincipal p) { return users.blocked(p.id()); }

    // ----- saved searches -----
    @GetMapping("/me/saved-searches")
    public List<SavedSearchDto> saved(@AuthenticationPrincipal AuthPrincipal p) { return users.savedSearches(p.id()); }

    @PostMapping("/me/saved-searches")
    public SavedSearchDto saveSearch(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody SavedSearchRequest r) {
        return users.saveSearch(p.id(), r);
    }

    @DeleteMapping("/me/saved-searches/{id}")
    public ResponseEntity<Void> deleteSearch(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        users.deleteSavedSearch(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    // ----- notifications -----
    @GetMapping("/notifications")
    public List<NotificationDto> notifications(@AuthenticationPrincipal AuthPrincipal p) { return notifications.list(p.id()); }

    @GetMapping("/notifications/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal AuthPrincipal p) { return Map.of("count", notifications.unread(p.id())); }

    @PostMapping("/notifications/{id}/read")
    public ResponseEntity<Void> read(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        notifications.markRead(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/notifications/read-all")
    public ResponseEntity<Void> readAll(@AuthenticationPrincipal AuthPrincipal p) {
        notifications.markAllRead(p.id());
        return ResponseEntity.noContent().build();
    }
}
