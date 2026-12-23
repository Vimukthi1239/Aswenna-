package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;

@Service
@Transactional
public class UserService {
    private static final Set<OrderStatus> LIVE_ORDER = EnumSet.of(
            OrderStatus.PENDING_CONFIRMATION, OrderStatus.CONFIRMED, OrderStatus.PROCESSING, OrderStatus.DISPUTED);

    private final Repos.Users users;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final Repos.Offers offers;
    private final Repos.Orders orders;
    private final Repos.Reviews reviews;
    private final Repos.Blocks blocks;
    private final Repos.SavedSearches saved;
    private final CryptoService crypto;
    private final PasswordEncoder encoder;
    private final FileStorageService files;
    private final AuthService auth;
    private final AuditService audit;
    private final Views views;

    public UserService(Repos.Users users, Repos.Listings listings, Repos.Requirements requirements,
                       Repos.Offers offers, Repos.Orders orders, Repos.Reviews reviews, Repos.Blocks blocks,
                       Repos.SavedSearches saved, CryptoService crypto,
                       PasswordEncoder encoder, FileStorageService files, AuthService auth, AuditService audit,
                       Views views) {
        this.users = users; this.listings = listings; this.requirements = requirements; this.offers = offers;
        this.orders = orders; this.reviews = reviews; this.blocks = blocks; this.saved = saved;
        this.crypto = crypto; this.encoder = encoder; this.files = files;
        this.auth = auth; this.audit = audit; this.views = views;
    }

    public User require(Long id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User"));
    }

    @Transactional(readOnly = true)
    public Me me(Long id) { return views.me(require(id)); }

    public Me updateProfile(Long id, UpdateProfileRequest r) {
        User u = require(id);
        u.setFullName(r.fullName().trim());
        String email = r.email() == null || r.email().isBlank() ? null : r.email().trim().toLowerCase();
        String hash = email == null ? null : crypto.blindIndex(email);
        if (hash != null) {
            users.findByEmailHash(hash).filter(x -> !x.getId().equals(id)).ifPresent(x -> {
                throw ApiException.conflict("EMAIL_TAKEN", "This email is already registered");
            });
        }
        u.setEmailHash(hash);
        u.setEmailEnc(crypto.encrypt(email));
        u.setDistrict(r.district());
        u.setCity(r.city().trim());
        if (u.getRole() == Role.BUYER && r.businessType() != null) u.setBusinessType(r.businessType());
        u.setAddressEnc(crypto.encrypt(r.address() == null || r.address().isBlank() ? null : r.address().trim()));
        u.setProfileDetails(r.profileDetails() == null || r.profileDetails().isBlank() ? null : r.profileDetails().trim());
        if (r.preferredLang() != null) u.setPreferredLang(r.preferredLang());
        if (u.getRole() == Role.FARMER) {
            u.setBankName(clean(r.bankName()));
            u.setBankBranch(clean(r.bankBranch()));
            u.setBankHolder(clean(r.bankHolder()));
            u.setBankAccountEnc(crypto.encrypt(clean(r.bankAccount())));
        }
        return views.me(u);
    }

    private static String clean(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    public Me uploadPhoto(Long id, MultipartFile file) {
        User u = require(id);
        String name = files.storeImage(file);
        String old = u.getPhotoFile();
        u.setPhotoFile(name);
        if (old != null) files.delete(old);
        return views.me(u);
    }

    public void changePassword(Long id, ChangePasswordRequest r) {
        User u = require(id);
        if (!encoder.matches(r.currentPassword(), u.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_CREDENTIALS", "Current password is wrong");
        }
        AuthService.checkPassword(r.newPassword());
        u.setPasswordHash(encoder.encode(r.newPassword()));
        auth.revokeAll(id);
        audit.log(id, "PASSWORD_CHANGED", "USER", id, null);
    }

    /** Right to erasure: personal data is wiped; records other parties rely on (orders) stay anonymised. */
    public void deleteAccount(Long id, String password) {
        User u = require(id);
        if (u.getRole() == Role.ADMIN) throw ApiException.forbidden("FORBIDDEN", "Admin accounts cannot be self-deleted");
        if (!encoder.matches(password, u.getPasswordHash())) {
            throw ApiException.badRequest("INVALID_CREDENTIALS", "Password is wrong");
        }
        boolean live = orders.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(id, id).stream()
                .anyMatch(o -> LIVE_ORDER.contains(o.getStatus()));
        if (live) throw ApiException.conflict("ACTIVE_ORDERS", "Finish or cancel your open orders first");

        listings.findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(id, ListingStatus.REMOVED).forEach(l -> {
            l.setStatus(ListingStatus.REMOVED);
            l.getImages().forEach(i -> files.delete(i.getFileName()));
            l.getImages().clear();
        });
        requirements.findByBuyerIdAndStatusNotOrderByCreatedAtDesc(id, RequirementStatus.REMOVED)
                .forEach(r -> r.setStatus(RequirementStatus.REMOVED));
        offers.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(id, id).stream()
                .filter(o -> o.getStatus() == OfferStatus.PENDING)
                .forEach(o -> o.setStatus(OfferStatus.EXPIRED));
        saved.deleteAll(saved.findByUserId(id));
        if (u.getPhotoFile() != null) files.delete(u.getPhotoFile());

        u.setFullName("Deleted user");
        u.setPhoneHash(crypto.blindIndex("deleted:" + id + ":" + UUID.randomUUID()));
        u.setPhoneEnc(crypto.encrypt("deleted"));
        u.setEmailHash(null);
        u.setEmailEnc(null);
        u.setAddressEnc(null);
        u.setProfileDetails(null);
        u.setBankName(null);
        u.setBankBranch(null);
        u.setBankHolder(null);
        u.setBankAccountEnc(null);
        u.setPhotoFile(null);
        u.setCity("-");
        u.setPasswordHash(encoder.encode(UUID.randomUUID().toString()));
        u.setStatus(UserStatus.DELETED);
        u.setPhoneVerified(false);
        auth.revokeAll(id);
        audit.log(id, "ACCOUNT_DELETED", "USER", id, null);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> export(Long id) {
        User u = require(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", Instant.now());
        out.put("profile", views.me(u));
        out.put("listings", listings.findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(id, ListingStatus.REMOVED)
                .stream().map(views::listing).toList());
        out.put("buyingRequirements", requirements.findByBuyerIdAndStatusNotOrderByCreatedAtDesc(id, RequirementStatus.REMOVED)
                .stream().map(views::requirement).toList());
        out.put("offers", offers.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(id, id).stream()
                .map(o -> views.offer(o, id)).toList());
        out.put("orders", orders.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(id, id).stream()
                .map(o -> views.order(o, id)).toList());
        out.put("reviewsAboutMe", reviews.findByRevieweeIdOrderByCreatedAtDesc(id).stream()
                .map(r -> Map.of("rating", r.getRating(), "comment", String.valueOf(r.getComment()), "createdAt", r.getCreatedAt()))
                .toList());
        out.put("savedSearches", saved.findByUserId(id).stream()
                .map(s -> new SavedSearchDto(s.getId(), s.getProductName(), s.getDistrict())).toList());
        return out;
    }

    @Transactional(readOnly = true)
    public PublicUser publicProfile(Long id) {
        User u = require(id);
        if (u.getStatus() != UserStatus.ACTIVE && u.getStatus() != UserStatus.DELETED) throw ApiException.notFound("User");
        return views.publicUser(u);
    }

    @Transactional(readOnly = true)
    public List<ReviewDto> userReviews(Long id) {
        return reviews.findByRevieweeIdOrderByCreatedAtDesc(id).stream().map(r -> new ReviewDto(
                r.getId(), r.getOrderId(), users.findById(r.getReviewerId()).map(User::getFullName).orElse("-"),
                r.getRating(), r.getComment(), r.getCreatedAt())).toList();
    }

    // ---------- blocking ----------
    public void block(Long me, Long other) {
        if (me.equals(other)) throw ApiException.badRequest("BAD_REQUEST", "Cannot block yourself");
        require(other);
        if (!blocks.existsByBlockerIdAndBlockedId(me, other)) {
            UserBlock b = new UserBlock();
            b.setBlockerId(me);
            b.setBlockedId(other);
            blocks.save(b);
        }
    }

    public void unblock(Long me, Long other) {
        blocks.findByBlockerIdAndBlockedId(me, other).ifPresent(blocks::delete);
    }

    @Transactional(readOnly = true)
    public List<PublicUser> blocked(Long me) {
        return blocks.findByBlockerId(me).stream()
                .map(b -> views.publicUser(require(b.getBlockedId()))).toList();
    }

    @Transactional(readOnly = true)
    public boolean eitherBlocked(Long a, Long b) {
        return blocks.existsByBlockerIdAndBlockedId(a, b) || blocks.existsByBlockerIdAndBlockedId(b, a);
    }

    // ---------- saved searches ----------
    @Transactional(readOnly = true)
    public List<SavedSearchDto> savedSearches(Long id) {
        return saved.findByUserId(id).stream().map(s -> new SavedSearchDto(s.getId(), s.getProductName(), s.getDistrict())).toList();
    }

    public SavedSearchDto saveSearch(Long id, SavedSearchRequest r) {
        SavedSearch s = new SavedSearch();
        s.setUserId(id);
        s.setProductName(r.productName().trim());
        s.setDistrict(r.district());
        s.setCreatedAt(Instant.now());
        saved.save(s);
        return new SavedSearchDto(s.getId(), s.getProductName(), s.getDistrict());
    }

    public void deleteSavedSearch(Long id, Long searchId) {
        saved.findById(searchId).filter(s -> s.getUserId().equals(id)).ifPresent(saved::delete);
    }
}
