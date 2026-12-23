package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class ListingService {
    private static final int MAX_IMAGES = 6;
    private static final Set<OrderStatus> LIVE_ORDER =
            EnumSet.of(OrderStatus.PENDING_CONFIRMATION, OrderStatus.CONFIRMED, OrderStatus.PROCESSING, OrderStatus.DISPUTED);

    private final Repos.Listings listings;
    private final Repos.Orders orders;
    private final Repos.SavedSearches saved;
    private final UserService userService;
    private final FileStorageService files;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Views views;

    public ListingService(Repos.Listings listings, Repos.Orders orders, Repos.SavedSearches saved,
                          UserService userService, FileStorageService files, NotificationService notifications,
                          AuditService audit, Views views) {
        this.listings = listings; this.orders = orders; this.saved = saved; this.userService = userService;
        this.files = files; this.notifications = notifications; this.audit = audit; this.views = views;
    }

    /** Escapes LIKE wildcards so user input is treated literally. */
    public static String like(String s) {
        return "%" + s.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public record SearchParams(String q, Category category, District district, String city, BigDecimal minPrice,
                               BigDecimal maxPrice, BigDecimal minQty, Grade grade, Long farmerId, String sort,
                               int page, int size) {}

    public static Specification<Listing> activeSpec(SearchParams p) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("status"), ListingStatus.ACTIVE));
            ps.add(cb.equal(root.join("farmer").get("status"), UserStatus.ACTIVE));
            ps.add(cb.greaterThan(root.<BigDecimal>get("availableQty"), BigDecimal.ZERO));
            if (p.q() != null && !p.q().isBlank())
                ps.add(cb.like(cb.lower(root.get("productName")), like(p.q()), '\\'));
            if (p.category() != null) ps.add(cb.equal(root.get("category"), p.category()));
            if (p.district() != null) ps.add(cb.equal(root.get("district"), p.district()));
            if (p.city() != null && !p.city().isBlank())
                ps.add(cb.like(cb.lower(root.get("city")), like(p.city()), '\\'));
            if (p.minPrice() != null) ps.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("pricePerKg"), p.minPrice()));
            if (p.maxPrice() != null) ps.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("pricePerKg"), p.maxPrice()));
            if (p.minQty() != null) ps.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("availableQty"), p.minQty()));
            if (p.grade() != null) ps.add(cb.equal(root.get("grade"), p.grade()));
            if (p.farmerId() != null) ps.add(cb.equal(root.join("farmer").get("id"), p.farmerId()));
            return cb.and(ps.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    static Sort sortFor(String sort) {
        if (sort == null) return Sort.by(Sort.Direction.DESC, "createdAt");
        return switch (sort) {
            case "priceAsc" -> Sort.by(Sort.Direction.ASC, "pricePerKg");
            case "priceDesc" -> Sort.by(Sort.Direction.DESC, "pricePerKg");
            case "qtyDesc" -> Sort.by(Sort.Direction.DESC, "availableQty");
            default -> Sort.by(Sort.Direction.DESC, "createdAt");
        };
    }

    @Transactional(readOnly = true)
    public PageDto<ListingDto> search(SearchParams p) {
        Pageable pg = PageRequest.of(Math.max(0, p.page()), Math.min(50, Math.max(1, p.size())), sortFor(p.sort()));
        Page<Listing> page = listings.findAll(activeSpec(p), pg);
        return new PageDto<>(page.map(views::listing).getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public ListingDto get(Long id, Long viewerId, boolean admin) {
        Listing l = listings.findById(id).orElseThrow(() -> ApiException.notFound("Listing"));
        boolean owner = viewerId != null && l.getFarmer().getId().equals(viewerId);
        if (l.getStatus() == ListingStatus.REMOVED && !admin) throw ApiException.notFound("Listing");
        if (l.getFarmer().getStatus() != UserStatus.ACTIVE && !owner && !admin) throw ApiException.notFound("Listing");
        return views.listing(l);
    }

    @Transactional(readOnly = true)
    public List<ListingDto> mine(Long farmerId) {
        return listings.findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(farmerId, ListingStatus.REMOVED)
                .stream().map(views::listing).toList();
    }

    public ListingDto create(Long farmerId, ListingRequest r) {
        User farmer = userService.require(farmerId);
        if (farmer.getRole() != Role.FARMER) throw ApiException.forbidden("FARMERS_ONLY", "Only farmers can post products");
        if (r.availableDate().isBefore(java.time.LocalDate.now().minusDays(1))) {
            throw ApiException.badRequest("PAST_DATE", "Available date cannot be in the past");
        }
        Listing l = new Listing();
        l.setFarmer(farmer);
        apply(l, r);
        l.setStatus(ListingStatus.ACTIVE);
        l.setCreatedAt(Instant.now());
        l.setUpdatedAt(l.getCreatedAt());
        listings.save(l);
        alertSavedSearches(l);
        return views.listing(l);
    }

    private void apply(Listing l, ListingRequest r) {
        l.setProductName(r.productName().trim());
        l.setCategory(r.category());
        l.setAvailableQty(r.availableQty());
        l.setPricePerKg(r.pricePerKg());
        l.setGrade(r.grade());
        l.setDistrict(r.district());
        l.setCity(r.city().trim());
        l.setAvailableDate(r.availableDate());
        l.setDescription(r.description() == null || r.description().isBlank() ? null : r.description().trim());
    }

    private void alertSavedSearches(Listing l) {
        saved.findByProductNameIgnoreCase(l.getProductName()).stream()
                .filter(s -> !s.getUserId().equals(l.getFarmer().getId()))
                .filter(s -> s.getDistrict() == null || s.getDistrict() == l.getDistrict())
                .forEach(s -> notifications.notify(s.getUserId(), "SAVED_SEARCH_MATCH",
                        "New listing: " + l.getProductName() + " in " + l.getDistrict(), "/market/" + l.getId()));
    }

    /** Ownership check = IDOR protection. */
    private Listing owned(Long farmerId, Long id) {
        Listing l = listings.findById(id).orElseThrow(() -> ApiException.notFound("Listing"));
        if (!l.getFarmer().getId().equals(farmerId) || l.getStatus() == ListingStatus.REMOVED) {
            throw ApiException.notFound("Listing");
        }
        return l;
    }

    public ListingDto update(Long farmerId, Long id, ListingRequest r) {
        Listing l = owned(farmerId, id);
        apply(l, r);
        l.setUpdatedAt(Instant.now());
        if (l.getAvailableQty().signum() > 0 && l.getStatus() == ListingStatus.SOLD) l.setStatus(ListingStatus.ACTIVE);
        return views.listing(l);
    }

    public ListingDto updateQuantity(Long farmerId, Long id, BigDecimal qty) {
        Listing l = owned(farmerId, id);
        l.setAvailableQty(qty);
        if (qty.signum() == 0) l.setStatus(ListingStatus.SOLD);
        else if (l.getStatus() == ListingStatus.SOLD) l.setStatus(ListingStatus.ACTIVE);
        l.setUpdatedAt(Instant.now());
        return views.listing(l);
    }

    public ListingDto updatePrice(Long farmerId, Long id, BigDecimal price) {
        Listing l = owned(farmerId, id);
        l.setPricePerKg(price);
        l.setUpdatedAt(Instant.now());
        return views.listing(l);
    }

    public ListingDto setStatus(Long farmerId, Long id, ListingStatus status) {
        if (status == ListingStatus.REMOVED) throw ApiException.badRequest("BAD_REQUEST", "Use DELETE to remove a listing");
        Listing l = owned(farmerId, id);
        if (status == ListingStatus.ACTIVE && l.getAvailableQty().signum() == 0) {
            throw ApiException.badRequest("NO_STOCK", "Set an available quantity first");
        }
        l.setStatus(status);
        l.setUpdatedAt(Instant.now());
        return views.listing(l);
    }

    public void delete(Long farmerId, Long id) {
        Listing l = owned(farmerId, id);
        boolean live = orders.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(farmerId, farmerId).stream()
                .anyMatch(o -> o.getListing().getId().equals(id) && LIVE_ORDER.contains(o.getStatus()));
        if (live) throw ApiException.conflict("ACTIVE_ORDERS", "This listing has open orders");
        l.setStatus(ListingStatus.REMOVED);
        l.getImages().forEach(i -> files.delete(i.getFileName()));
        l.getImages().clear();
        l.setUpdatedAt(Instant.now());
    }

    public ListingDto addImage(Long farmerId, Long id, MultipartFile file) {
        Listing l = owned(farmerId, id);
        if (l.getImages().size() >= MAX_IMAGES) throw ApiException.badRequest("TOO_MANY_IMAGES", "Maximum " + MAX_IMAGES + " images");
        ListingImage img = new ListingImage();
        img.setListing(l);
        img.setFileName(files.storeImage(file));
        img.setPosition(l.getImages().size());
        l.getImages().add(img);
        l.setUpdatedAt(Instant.now());
        listings.save(l);
        return views.listing(l);
    }

    public ListingDto removeImage(Long farmerId, Long id, int index) {
        Listing l = owned(farmerId, id);
        if (index < 0 || index >= l.getImages().size()) throw ApiException.notFound("Image");
        ListingImage img = l.getImages().remove(index);
        files.delete(img.getFileName());
        for (int i = 0; i < l.getImages().size(); i++) l.getImages().get(i).setPosition(i);
        return views.listing(l);
    }

    @Transactional(readOnly = true)
    public PriceInsight insight(String product, District district) {
        if (product == null || product.isBlank()) throw ApiException.badRequest("BAD_REQUEST", "product is required");
        String p = product.trim();
        return new PriceInsight(p, round(listings.avgPrice(p)),
                district == null ? null : round(listings.avgPriceInDistrict(p, district)),
                listings.minPrice(p), listings.maxPrice(p));
    }

    private static BigDecimal round(Double v) {
        return v == null ? null : BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
