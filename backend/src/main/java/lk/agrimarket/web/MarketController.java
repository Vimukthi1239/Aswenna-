package lk.agrimarket.web;

import jakarta.validation.Valid;
import lk.agrimarket.domain.District;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.security.AuthPrincipal;
import lk.agrimarket.service.*;
import lk.agrimarket.web.Dto.*;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MarketController {
    private final ListingService listings;
    private final RequirementService requirements;
    private final PeopleService people;

    public MarketController(ListingService listings, RequirementService requirements, PeopleService people) {
        this.listings = listings;
        this.requirements = requirements;
        this.people = people;
    }

    // ---------------- listings ----------------
    /** Public browsing: shows only farmer first name-level info (district/city), never contact details. */
    @GetMapping("/listings")
    public PageDto<ListingDto> searchListings(
            @RequestParam(required = false) String q, @RequestParam(required = false) Category category,
            @RequestParam(required = false) District district, @RequestParam(required = false) String city,
            @RequestParam(required = false) BigDecimal minPrice, @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) BigDecimal minQty, @RequestParam(required = false) Grade grade,
            @RequestParam(required = false) Long farmerId, @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return listings.search(new ListingService.SearchParams(q, category, district, city, minPrice, maxPrice,
                minQty, grade, farmerId, sort, page, size));
    }

    @GetMapping("/listings/{id}")
    public ListingDto listing(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
        return listings.get(id, p == null ? null : p.id(), p != null && p.isAdmin());
    }

    @GetMapping("/listings/mine")
    @PreAuthorize("hasRole('FARMER')")
    public List<ListingDto> myListings(@AuthenticationPrincipal AuthPrincipal p) { return listings.mine(p.id()); }

    @PostMapping("/listings")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto createListing(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody ListingRequest r) {
        return listings.create(p.id(), r);
    }

    @PutMapping("/listings/{id}")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto updateListing(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody ListingRequest r) {
        return listings.update(p.id(), id, r);
    }

    @PatchMapping("/listings/{id}/quantity")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto quantity(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody QuantityRequest r) {
        return listings.updateQuantity(p.id(), id, r.availableQty());
    }

    @PatchMapping("/listings/{id}/price")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto price(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody PriceRequest r) {
        return listings.updatePrice(p.id(), id, r.pricePerKg());
    }

    @PatchMapping("/listings/{id}/status")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto status(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody ListingStatusRequest r) {
        return listings.setStatus(p.id(), id, r.status());
    }

    @DeleteMapping("/listings/{id}")
    @PreAuthorize("hasRole('FARMER')")
    public ResponseEntity<Void> deleteListing(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        listings.delete(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/listings/{id}/images", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto addImage(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @RequestPart("file") MultipartFile file) {
        return listings.addImage(p.id(), id, file);
    }

    @DeleteMapping("/listings/{id}/images/{index}")
    @PreAuthorize("hasRole('FARMER')")
    public ListingDto removeImage(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @PathVariable int index) {
        return listings.removeImage(p.id(), id, index);
    }

    @GetMapping("/insights/price")
    public PriceInsight insight(@RequestParam String product, @RequestParam(required = false) District district) {
        return listings.insight(product, district);
    }

    // ---------------- buying requirements ----------------
    @GetMapping("/requirements")
    public PageDto<RequirementDto> searchRequirements(
            @RequestParam(required = false) String q, @RequestParam(required = false) Category category,
            @RequestParam(required = false) District district, @RequestParam(required = false) String city,
            @RequestParam(required = false) BigDecimal minQty, @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) Grade grade,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return requirements.search(new RequirementService.SearchParams(q, category, district, city, minQty, minPrice,
                grade, null, page, size));
    }

    @GetMapping("/requirements/{id}")
    public RequirementDto requirement(@PathVariable Long id, @AuthenticationPrincipal AuthPrincipal p) {
        return requirements.get(id, p == null ? null : p.id(), p != null && p.isAdmin());
    }

    @GetMapping("/requirements/mine")
    @PreAuthorize("hasRole('BUYER')")
    public List<RequirementDto> myRequirements(@AuthenticationPrincipal AuthPrincipal p) { return requirements.mine(p.id()); }

    @PostMapping("/requirements")
    @PreAuthorize("hasRole('BUYER')")
    public RequirementDto createRequirement(@AuthenticationPrincipal AuthPrincipal p, @Valid @RequestBody RequirementRequest r) {
        return requirements.create(p.id(), r);
    }

    @PutMapping("/requirements/{id}")
    @PreAuthorize("hasRole('BUYER')")
    public RequirementDto updateRequirement(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody RequirementRequest r) {
        return requirements.update(p.id(), id, r);
    }

    @PatchMapping("/requirements/{id}/status")
    @PreAuthorize("hasRole('BUYER')")
    public RequirementDto requirementStatus(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id, @Valid @RequestBody RequirementStatusRequest r) {
        return requirements.setStatus(p.id(), id, r.status());
    }

    @DeleteMapping("/requirements/{id}")
    @PreAuthorize("hasRole('BUYER')")
    public ResponseEntity<Void> deleteRequirement(@AuthenticationPrincipal AuthPrincipal p, @PathVariable Long id) {
        requirements.delete(p.id(), id);
        return ResponseEntity.noContent().build();
    }

    // ---------------- people / nearby / matches ----------------
    @GetMapping("/farmers")
    public PageDto<PeopleService.PersonDto> farmers(
            @RequestParam(required = false) String product, @RequestParam(required = false) District district,
            @RequestParam(required = false) String city, @RequestParam(required = false) BigDecimal minQty,
            @RequestParam(required = false) BigDecimal maxPrice, @RequestParam(required = false) Grade grade,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return people.findFarmers(product, district, city, minQty, maxPrice, grade, page, size);
    }

    @GetMapping("/buyers")
    public PageDto<PeopleService.PersonDto> buyers(
            @RequestParam(required = false) String product, @RequestParam(required = false) District district,
            @RequestParam(required = false) String city, @RequestParam(required = false) BigDecimal minQty,
            @RequestParam(required = false) BigDecimal minPrice, @RequestParam(required = false) Grade grade,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "12") int size) {
        return people.findBuyers(product, district, city, minQty, minPrice, grade, page, size);
    }

    @GetMapping("/nearby/farmers")
    public List<PeopleService.PersonDto> nearbyFarmers(@AuthenticationPrincipal AuthPrincipal p, @RequestParam(required = false) District district) {
        return people.nearby(p.id(), Role.FARMER, district);
    }

    @GetMapping("/nearby/buyers")
    public List<PeopleService.PersonDto> nearbyBuyers(@AuthenticationPrincipal AuthPrincipal p, @RequestParam(required = false) District district) {
        return people.nearby(p.id(), Role.BUYER, district);
    }

    @GetMapping("/matches")
    public Map<String, Object> matches(@AuthenticationPrincipal AuthPrincipal p) {
        return requirements.matches(p.id(), p.role());
    }
}
