package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.security.CryptoService;
import lk.agrimarket.web.Dto.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Entity -> DTO mapping. The ONLY place that decides which personal fields leave the server. */
@Component
public class Views {
    private final CryptoService crypto;
    private final Repos.Orders orders;
    private final Repos.Reviews reviews;
    private final Repos.Listings listings;

    public Views(CryptoService crypto, Repos.Orders orders, Repos.Reviews reviews, Repos.Listings listings) {
        this.crypto = crypto;
        this.orders = orders;
        this.reviews = reviews;
        this.listings = listings;
    }

    public static String fileUrl(String name) { return name == null ? null : "/api/files/" + name; }

    public PublicUser publicUser(User u) {
        if (u.getStatus() == UserStatus.DELETED) {
            return new PublicUser(u.getId(), u.getRole(), "Deleted user", u.getDistrict(), "", null, null, null,
                    null, false, 0, null, 0, null);
        }
        Double avg = reviews.avgRating(u.getId());
        Double rounded = avg == null ? null : BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP).doubleValue();
        Long active = u.getRole() == Role.FARMER ? listings.countByFarmerIdAndStatus(u.getId(), ListingStatus.ACTIVE) : null;
        return new PublicUser(u.getId(), u.getRole(), u.getFullName(), u.getDistrict(), u.getCity(),
                u.getBusinessType(), fileUrl(u.getPhotoFile()), u.getProfileDetails(), u.getCreatedAt(),
                u.isPhoneVerified(), orders.completedFor(u.getId()), rounded,
                reviews.countByRevieweeId(u.getId()), active);
    }

    public Me me(User u) {
        return new Me(u.getId(), u.getRole(), u.getFullName(), crypto.decrypt(u.getPhoneEnc()),
                crypto.decrypt(u.getEmailEnc()), u.getDistrict(), u.getCity(), u.getBusinessType(),
                crypto.decrypt(u.getAddressEnc()), u.getProfileDetails(), fileUrl(u.getPhotoFile()),
                u.getPreferredLang(), u.isPhoneVerified(), u.getCreatedAt(),
                u.getBankName(), u.getBankBranch(), u.getBankHolder(), crypto.decrypt(u.getBankAccountEnc()));
    }

    public ListingDto listing(Listing l) {
        return new ListingDto(l.getId(), l.getProductName(), l.getCategory(), l.getAvailableQty(), l.getPricePerKg(),
                l.getGrade(), l.getDistrict(), l.getCity(), l.getAvailableDate(), l.getDescription(), l.getStatus(),
                l.getImages().stream().map(i -> fileUrl(i.getFileName())).toList(),
                publicUser(l.getFarmer()), l.getCreatedAt(), l.getUpdatedAt());
    }

    public RequirementDto requirement(Requirement r) {
        return new RequirementDto(r.getId(), r.getProductName(), r.getCategory(), r.getQuantity(), r.getMaxPrice(),
                r.getGrade(), r.getDistrict(), r.getCity(), r.getRequiredDate(), r.getDescription(), r.getStatus(),
                publicUser(r.getBuyer()), r.getCreatedAt());
    }

    /** Contact details are revealed only to the two parties of an accepted offer / live order. */
    public OfferDto offer(Offer o, Long viewerId) {
        boolean viewerIsBuyer = o.getBuyer().getId().equals(viewerId);
        boolean viewerIsFarmer = o.getFarmer().getId().equals(viewerId);
        Side viewerSide = viewerIsBuyer ? Side.BUYER : Side.FARMER;
        boolean canRespond = o.getStatus() == OfferStatus.PENDING && (viewerIsBuyer || viewerIsFarmer)
                && o.getMadeBy() != viewerSide;
        String phone = null;
        Long orderId = null;
        var order = orders.findByOfferId(o.getId());
        if (order.isPresent()) orderId = order.get().getId();
        if (o.getStatus() == OfferStatus.ACCEPTED && (viewerIsBuyer || viewerIsFarmer)) {
            User other = viewerIsBuyer ? o.getFarmer() : o.getBuyer();
            phone = crypto.decrypt(other.getPhoneEnc());
        }
        return new OfferDto(o.getId(), o.getParentOfferId(), o.getListing().getId(), o.getListing().getProductName(),
                o.getListing().getPricePerKg(), o.getRequirement() == null ? null : o.getRequirement().getId(),
                publicUser(o.getBuyer()), publicUser(o.getFarmer()), o.getMadeBy(), o.getQuantity(), o.getPricePerKg(),
                total(o.getQuantity(), o.getPricePerKg()), o.getStatus(), o.getMessage(), o.getDeliveryLocation(),
                o.getAgreedDate(), o.isInspectionAgreed(), o.getCreatedAt(), o.getExpiresAt(), orderId, canRespond, phone);
    }

    public OrderDto order(Order o, Long viewerId) {
        boolean viewerIsBuyer = o.getBuyer().getId().equals(viewerId);
        boolean party = viewerIsBuyer || o.getFarmer().getId().equals(viewerId);
        String phone = null;
        if (party && o.getStatus() != OrderStatus.CANCELLED) {
            User other = viewerIsBuyer ? o.getFarmer() : o.getBuyer();
            phone = crypto.decrypt(other.getPhoneEnc());
        }
        return new OrderDto(o.getId(), o.getOrderNo(), o.getOffer().getId(), o.getListing().getId(),
                publicUser(o.getBuyer()), publicUser(o.getFarmer()), o.getProductName(), o.getQuantity(),
                o.getPricePerKg(), o.getTotalAmount(), o.getDeliveryLocation(), o.getAgreedDate(),
                o.isInspectionAgreed(), o.getStatus(), o.isQtyReserved(), o.getCreatedAt(), o.getUpdatedAt(), phone,
                reviews.existsByOrderIdAndReviewerId(o.getId(), viewerId));
    }

    public static BigDecimal total(BigDecimal qty, BigDecimal price) {
        return qty.multiply(price).setScale(2, RoundingMode.HALF_UP);
    }
}
