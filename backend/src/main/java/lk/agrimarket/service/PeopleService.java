package lk.agrimarket.service;

import jakarta.persistence.criteria.Predicate;
import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.domain.District;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.Dto.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/** Find Farmers / Find Buyers / Nearby search. District + city based (GPS & maps come later). Only public data is returned. */
@Service
@Transactional(readOnly = true)
public class PeopleService {
    public record PersonDto(PublicUser user, List<String> products, String proximity) {}

    private final Repos.Users users;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final UserService userService;
    private final Views views;

    public PeopleService(Repos.Users users, Repos.Listings listings, Repos.Requirements requirements,
                         UserService userService, Views views) {
        this.users = users; this.listings = listings; this.requirements = requirements;
        this.userService = userService; this.views = views;
    }

    /** Farmers who currently have matching stock. */
    public PageDto<PersonDto> findFarmers(String product, District district, String city, BigDecimal minQty,
                                          BigDecimal maxPrice, Grade grade, int page, int size) {
        var params = new ListingService.SearchParams(product, null, district, city, null, maxPrice, minQty, grade,
                null, "priceAsc", 0, 500);
        Map<Long, List<Listing>> byFarmer = listings.findAll(ListingService.activeSpec(params),
                PageRequest.of(0, 500, ListingService.sortFor("priceAsc"))).stream()
                .collect(Collectors.groupingBy(l -> l.getFarmer().getId(), LinkedHashMap::new, Collectors.toList()));
        List<PersonDto> all = byFarmer.values().stream().map(ls -> new PersonDto(
                views.publicUser(ls.get(0).getFarmer()),
                ls.stream().map(Listing::getProductName).distinct().toList(), null)).toList();
        return paginate(all, page, size);
    }

    /** Buyers who currently need matching produce. */
    public PageDto<PersonDto> findBuyers(String product, District district, String city, BigDecimal minQty,
                                         BigDecimal maxPrice, Grade grade, int page, int size) {
        var params = new RequirementService.SearchParams(product, null, district, city, minQty, maxPrice, grade, null, 0, 500);
        Map<Long, List<Requirement>> byBuyer = requirements.findAll(RequirementService.openSpec(params),
                PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "createdAt"))).stream()
                .collect(Collectors.groupingBy(r -> r.getBuyer().getId(), LinkedHashMap::new, Collectors.toList()));
        List<PersonDto> all = byBuyer.values().stream().map(rs -> new PersonDto(
                views.publicUser(rs.get(0).getBuyer()),
                rs.stream().map(Requirement::getProductName).distinct().toList(), null)).toList();
        return paginate(all, page, size);
    }

    /** Nearby: same city first, then same district, then neighbouring districts. */
    public List<PersonDto> nearby(Long meId, Role target, District districtOverride) {
        User me = userService.require(meId);
        District base = districtOverride != null ? districtOverride : me.getDistrict();
        Set<District> area = EnumSet.of(base);
        area.addAll(base.neighbours());
        Specification<User> spec = (root, q, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("role"), target));
            ps.add(cb.equal(root.get("status"), UserStatus.ACTIVE));
            ps.add(root.get("district").in(area));
            ps.add(cb.notEqual(root.get("id"), meId));
            return cb.and(ps.toArray(new Predicate[0]));
        };
        String myCity = me.getCity().trim().toLowerCase();
        return users.findAll(spec, PageRequest.of(0, 300)).stream()
                .map(u -> {
                    String prox = u.getDistrict() == base
                            ? (u.getCity().trim().equalsIgnoreCase(myCity) && base == me.getDistrict() ? "SAME_AREA" : "SAME_DISTRICT")
                            : "NEIGHBOUR_DISTRICT";
                    List<String> products = target == Role.FARMER
                            ? listings.findByFarmerIdAndStatusNotOrderByUpdatedAtDesc(u.getId(), ListingStatus.REMOVED).stream()
                                .filter(l -> l.getStatus() == ListingStatus.ACTIVE).map(Listing::getProductName).distinct().toList()
                            : requirements.findByBuyerIdAndStatusNotOrderByCreatedAtDesc(u.getId(), RequirementStatus.REMOVED).stream()
                                .filter(r -> r.getStatus() == RequirementStatus.OPEN).map(Requirement::getProductName).distinct().toList();
                    return new PersonDto(views.publicUser(u), products, prox);
                })
                .sorted(Comparator.comparingInt((PersonDto p) -> rank(p.proximity()))
                        .thenComparing(p -> -p.products().size()))
                .toList();
    }

    private static int rank(String p) {
        return switch (p) { case "SAME_AREA" -> 0; case "SAME_DISTRICT" -> 1; default -> 2; };
    }

    private static <T> PageDto<T> paginate(List<T> all, int page, int size) {
        int s = Math.min(50, Math.max(1, size));
        int p = Math.max(0, page);
        int from = Math.min(all.size(), p * s);
        int to = Math.min(all.size(), from + s);
        return new PageDto<>(all.subList(from, to), p, s, all.size(), (int) Math.ceil(all.size() / (double) s));
    }
}
