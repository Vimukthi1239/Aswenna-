package lk.agrimarket.service;

import jakarta.persistence.criteria.Predicate;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
@Transactional
public class RequirementService {
    private final Repos.Requirements requirements;
    private final Repos.Listings listings;
    private final Repos.SavedSearches saved;
    private final UserService userService;
    private final NotificationService notifications;
    private final Views views;

    public RequirementService(Repos.Requirements requirements, Repos.Listings listings, Repos.SavedSearches saved,
                              UserService userService, NotificationService notifications, Views views) {
        this.requirements = requirements; this.listings = listings; this.saved = saved;
        this.userService = userService; this.notifications = notifications; this.views = views;
    }

    public record SearchParams(String q, Category category, District district, String city, BigDecimal minQty,
                               BigDecimal maxPrice, Grade grade, Long buyerId, int page, int size) {}

    public static Specification<Requirement> openSpec(SearchParams p) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("status"), RequirementStatus.OPEN));
            ps.add(cb.equal(root.join("buyer").get("status"), UserStatus.ACTIVE));
            ps.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("requiredDate"), LocalDate.now()));
            if (p.q() != null && !p.q().isBlank())
                ps.add(cb.like(cb.lower(root.get("productName")), ListingService.like(p.q()), '\\'));
            if (p.category() != null) ps.add(cb.equal(root.get("category"), p.category()));
            if (p.district() != null) ps.add(cb.equal(root.get("district"), p.district()));
            if (p.city() != null && !p.city().isBlank())
                ps.add(cb.like(cb.lower(root.get("city")), ListingService.like(p.city()), '\\'));
            if (p.minQty() != null) ps.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("quantity"), p.minQty()));
            if (p.maxPrice() != null)   // buyer's max price must be at least what the farmer wants... shown as filter "pays at least"
                ps.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("maxPrice"), p.maxPrice()));
            if (p.grade() != null) ps.add(cb.equal(root.get("grade"), p.grade()));
            if (p.buyerId() != null) ps.add(cb.equal(root.join("buyer").get("id"), p.buyerId()));
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    @Transactional(readOnly = true)
    public PageDto<RequirementDto> search(SearchParams p) {
        Pageable pg = PageRequest.of(Math.max(0, p.page()), Math.min(50, Math.max(1, p.size())),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Requirement> page = requirements.findAll(openSpec(p), pg);
        return new PageDto<>(page.map(views::requirement).getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    @Transactional(readOnly = true)
    public RequirementDto get(Long id, Long viewerId, boolean admin) {
        Requirement r = requirements.findById(id).orElseThrow(() -> ApiException.notFound("Requirement"));
        boolean owner = viewerId != null && r.getBuyer().getId().equals(viewerId);
        if (r.getStatus() == RequirementStatus.REMOVED && !admin) throw ApiException.notFound("Requirement");
        if (r.getBuyer().getStatus() != UserStatus.ACTIVE && !owner && !admin) throw ApiException.notFound("Requirement");
        return views.requirement(r);
    }

    @Transactional(readOnly = true)
    public List<RequirementDto> mine(Long buyerId) {
        return requirements.findByBuyerIdAndStatusNotOrderByCreatedAtDesc(buyerId, RequirementStatus.REMOVED)
                .stream().map(views::requirement).toList();
    }

    public RequirementDto create(Long buyerId, RequirementRequest r) {
        User buyer = userService.require(buyerId);
        if (buyer.getRole() != Role.BUYER) throw ApiException.forbidden("BUYERS_ONLY", "Only buyers can post requirements");
        if (r.requiredDate().isBefore(LocalDate.now())) throw ApiException.badRequest("PAST_DATE", "Required date cannot be in the past");
        Requirement q = new Requirement();
        q.setBuyer(buyer);
        apply(q, r);
        q.setStatus(RequirementStatus.OPEN);
        q.setCreatedAt(Instant.now());
        requirements.save(q);
        saved.findByProductNameIgnoreCase(q.getProductName()).stream()
                .filter(s -> !s.getUserId().equals(buyerId))
                .filter(s -> s.getDistrict() == null || s.getDistrict() == q.getDistrict())
                .forEach(s -> notifications.notify(s.getUserId(), "SAVED_SEARCH_MATCH",
                        "New buyer requirement: " + q.getProductName(), "/market?tab=requirements"));
        return views.requirement(q);
    }

    private void apply(Requirement q, RequirementRequest r) {
        q.setProductName(r.productName().trim());
        q.setCategory(r.category());
        q.setQuantity(r.quantity());
        q.setMaxPrice(r.maxPrice());
        q.setGrade(r.grade());
        q.setDistrict(r.district());
        q.setCity(r.city() == null || r.city().isBlank() ? null : r.city().trim());
        q.setRequiredDate(r.requiredDate());
        q.setDescription(r.description() == null || r.description().isBlank() ? null : r.description().trim());
    }

    private Requirement owned(Long buyerId, Long id) {
        Requirement q = requirements.findById(id).orElseThrow(() -> ApiException.notFound("Requirement"));
        if (!q.getBuyer().getId().equals(buyerId) || q.getStatus() == RequirementStatus.REMOVED) {
            throw ApiException.notFound("Requirement");
        }
        return q;
    }

    public RequirementDto update(Long buyerId, Long id, RequirementRequest r) {
        Requirement q = owned(buyerId, id);
        apply(q, r);
        return views.requirement(q);
    }

    public RequirementDto setStatus(Long buyerId, Long id, RequirementStatus status) {
        if (status == RequirementStatus.REMOVED) throw ApiException.badRequest("BAD_REQUEST", "Use DELETE to remove");
        Requirement q = owned(buyerId, id);
        q.setStatus(status);
        return views.requirement(q);
    }

    public void delete(Long buyerId, Long id) {
        owned(buyerId, id).setStatus(RequirementStatus.REMOVED);
    }

    /** "Matches for you": farmers see matching buyer requirements, buyers see matching listings. */
    @Transactional(readOnly = true)
    public Map<String, Object> matches(Long userId, Role role) {
        User me = userService.require(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        if (role == Role.FARMER) {
            Set<String> products = new HashSet<>();
            listings.findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(userId, ListingStatus.REMOVED).stream()
                    .filter(l -> l.getStatus() == ListingStatus.ACTIVE)
                    .forEach(l -> products.add(l.getProductName().toLowerCase()));
            Set<District> area = EnumSet.of(me.getDistrict());
            area.addAll(me.getDistrict().neighbours());
            List<RequirementDto> res = requirements.findAll(openSpec(new SearchParams(null, null, null, null, null, null, null, null, 0, 200)))
                    .stream().filter(r -> products.contains(r.getProductName().toLowerCase()))
                    .sorted(Comparator.comparing((Requirement r) -> !area.contains(r.getDistrict()))
                            .thenComparing(Requirement::getCreatedAt, Comparator.reverseOrder()))
                    .limit(20).map(views::requirement).toList();
            out.put("requirements", res);
        } else if (role == Role.BUYER) {
            Set<String> products = new HashSet<>();
            requirements.findByBuyerIdAndStatusNotOrderByCreatedAtDesc(userId, RequirementStatus.REMOVED).stream()
                    .filter(r -> r.getStatus() == RequirementStatus.OPEN)
                    .forEach(r -> products.add(r.getProductName().toLowerCase()));
            Set<District> area = EnumSet.of(me.getDistrict());
            area.addAll(me.getDistrict().neighbours());
            List<ListingDto> res = listings.findAll(ListingService.activeSpec(new ListingService.SearchParams(
                            null, null, null, null, null, null, null, null, null, null, 0, 200)))
                    .stream().filter(l -> products.contains(l.getProductName().toLowerCase()))
                    .sorted(Comparator.comparing((Listing l) -> !area.contains(l.getDistrict()))
                            .thenComparing(Listing::getPricePerKg))
                    .limit(20).map(views::listing).toList();
            out.put("listings", res);
        }
        return out;
    }
}
