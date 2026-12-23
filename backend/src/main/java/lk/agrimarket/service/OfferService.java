package lk.agrimarket.service;

import lk.agrimarket.config.AppProps;
import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Two-way offers and price negotiation.
 *  Method 1: farmer -> buyer requirement.   Method 2: buyer -> farmer listing.
 * Every offer references exactly one listing, hence exactly one farmer: quantities of different farmers
 * are never merged into one order. If the offer answers a buyer requirement, the farmer must be able to
 * supply the WHOLE required quantity from his own stock.
 */
@Service
@Transactional
public class OfferService {
    private final Repos.Offers offers;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final UserService userService;
    private final OrderService orderService;
    private final NotificationService notifications;
    private final AuditService audit;
    private final Views views;
    private final AppProps props;

    public OfferService(Repos.Offers offers, Repos.Listings listings, Repos.Requirements requirements,
                        UserService userService, OrderService orderService, NotificationService notifications,
                        AuditService audit, Views views, AppProps props) {
        this.offers = offers; this.listings = listings; this.requirements = requirements;
        this.userService = userService; this.orderService = orderService; this.notifications = notifications;
        this.audit = audit; this.views = views; this.props = props;
    }

    private Instant newExpiry() { return Instant.now().plus(Duration.ofHours(props.offer().expiryHours())); }

    private void validateTerms(Listing l, Requirement req, BigDecimal qty) {
        if (l.getStatus() != ListingStatus.ACTIVE || l.getFarmer().getStatus() != UserStatus.ACTIVE) {
            throw ApiException.conflict("LISTING_UNAVAILABLE", "This listing is not available");
        }
        if (qty.compareTo(l.getAvailableQty()) > 0) {
            throw ApiException.badRequest("QUANTITY_EXCEEDS_STOCK", "Quantity is more than the farmer's available stock");
        }
        if (req != null) {
            if (l.getAvailableQty().compareTo(req.getQuantity()) < 0) {
                throw ApiException.badRequest("CANNOT_SUPPLY_FULL",
                        "One order must be supplied by one farmer: stock is below the required quantity");
            }
            if (qty.compareTo(req.getQuantity()) > 0) {
                throw ApiException.badRequest("QUANTITY_EXCEEDS_REQUIREMENT", "Quantity is more than required");
            }
        }
    }

    private void checkDate(LocalDate d) {
        if (d != null && d.isBefore(LocalDate.now())) throw ApiException.badRequest("PAST_DATE", "Date cannot be in the past");
    }

    public OfferDto create(Long userId, Role role, CreateOfferRequest r) {
        if (role != Role.BUYER && role != Role.FARMER) throw ApiException.forbidden("FORBIDDEN", "Not allowed");
        checkDate(r.agreedDate());
        Listing l = listings.findById(r.listingId()).orElseThrow(() -> ApiException.notFound("Listing"));
        Requirement req = r.requirementId() == null ? null :
                requirements.findById(r.requirementId()).orElseThrow(() -> ApiException.notFound("Requirement"));
        User me = userService.require(userId);
        User buyer, farmer;
        if (role == Role.BUYER) {
            buyer = me;
            farmer = l.getFarmer();
            if (req != null && !req.getBuyer().getId().equals(userId)) throw ApiException.notFound("Requirement");
        } else {
            farmer = me;
            if (!l.getFarmer().getId().equals(userId)) throw ApiException.notFound("Listing");
            if (req == null) throw ApiException.badRequest("REQUIREMENT_REQUIRED", "Pick the buyer requirement to answer");
            if (req.getStatus() != RequirementStatus.OPEN || req.getBuyer().getStatus() != UserStatus.ACTIVE) {
                throw ApiException.conflict("REQUIREMENT_CLOSED", "This requirement is closed");
            }
            if (req.getCategory() != l.getCategory()) {
                throw ApiException.badRequest("CATEGORY_MISMATCH", "Your listing is in a different category");
            }
            buyer = req.getBuyer();
        }
        if (userService.eitherBlocked(buyer.getId(), farmer.getId())) {
            throw ApiException.forbidden("BLOCKED", "You cannot contact this user");
        }
        validateTerms(l, req, r.quantity());
        boolean duplicate = offers.findByListingIdAndStatus(l.getId(), OfferStatus.PENDING).stream()
                .anyMatch(o -> o.getBuyer().getId().equals(buyer.getId()));
        if (duplicate) throw ApiException.conflict("DUPLICATE_OFFER", "You already have an open offer for this listing");

        Offer o = new Offer();
        o.setListing(l);
        o.setRequirement(req);
        o.setBuyer(buyer);
        o.setFarmer(farmer);
        o.setMadeBy(role == Role.BUYER ? Side.BUYER : Side.FARMER);
        o.setQuantity(r.quantity());
        o.setPricePerKg(r.pricePerKg());
        o.setStatus(OfferStatus.PENDING);
        o.setMessage(clean(r.message()));
        o.setDeliveryLocation(clean(r.deliveryLocation()));
        o.setAgreedDate(r.agreedDate());
        o.setInspectionAgreed(Boolean.TRUE.equals(r.inspectionAgreed()));
        o.setCreatedAt(Instant.now());
        o.setExpiresAt(newExpiry());
        offers.save(o);
        User target = role == Role.BUYER ? farmer : buyer;
        notifications.notify(target.getId(), "OFFER_RECEIVED",
                "New offer for " + l.getProductName() + ": Rs. " + r.pricePerKg() + "/kg", "/offers/" + o.getId());
        return views.offer(o, userId);
    }

    private static String clean(String s) { return s == null || s.isBlank() ? null : s.trim(); }

    private Offer party(Long userId, Long id) {
        Offer o = offers.findById(id).orElseThrow(() -> ApiException.notFound("Offer"));
        if (!o.getBuyer().getId().equals(userId) && !o.getFarmer().getId().equals(userId)) throw ApiException.notFound("Offer");
        return o;
    }

    /** The receiving party (the side that did NOT make the offer) is the only one who may respond. */
    private Offer respondable(Long userId, Long id) {
        Offer o = party(userId, id);
        Side me = o.getBuyer().getId().equals(userId) ? Side.BUYER : Side.FARMER;
        if (o.getMadeBy() == me) throw ApiException.forbidden("FORBIDDEN", "You cannot respond to your own offer");
        if (o.getStatus() == OfferStatus.PENDING && o.getExpiresAt().isBefore(Instant.now())) {
            o.setStatus(OfferStatus.EXPIRED);
            offers.save(o);
        }
        if (o.getStatus() != OfferStatus.PENDING) throw ApiException.conflict("OFFER_NOT_PENDING", "This offer is no longer open");
        return o;
    }

    public OfferDto accept(Long userId, Long id) {
        Offer o = respondable(userId, id);
        Listing l = listings.lockById(o.getListing().getId()).orElseThrow(() -> ApiException.notFound("Listing"));
        if (l.getStatus() != ListingStatus.ACTIVE || l.getAvailableQty().compareTo(o.getQuantity()) < 0) {
            throw ApiException.conflict("STOCK_CHANGED", "Stock has changed; this offer can no longer be accepted");
        }
        o.setStatus(OfferStatus.ACCEPTED);
        o.setRespondedAt(Instant.now());
        Order order = orderService.createFromOffer(o);
        audit.log(userId, "OFFER_ACCEPTED", "OFFER", id, order.getOrderNo());
        Long maker = o.getMadeBy() == Side.BUYER ? o.getBuyer().getId() : o.getFarmer().getId();
        notifications.notify(maker, "OFFER_ACCEPTED", "Your offer was accepted", "/offers/" + id);
        return views.offer(o, userId);
    }

    public OfferDto reject(Long userId, Long id) {
        Offer o = respondable(userId, id);
        o.setStatus(OfferStatus.REJECTED);
        o.setRespondedAt(Instant.now());
        Long maker = o.getMadeBy() == Side.BUYER ? o.getBuyer().getId() : o.getFarmer().getId();
        notifications.notify(maker, "OFFER_REJECTED", "Your offer was declined", "/offers/" + id);
        return views.offer(o, userId);
    }

    public OfferDto counter(Long userId, Long id, CounterOfferRequest r) {
        Offer parent = respondable(userId, id);
        checkDate(r.agreedDate());
        validateTerms(parent.getListing(), parent.getRequirement(), r.quantity());
        parent.setStatus(OfferStatus.COUNTER_OFFERED);
        parent.setRespondedAt(Instant.now());

        Side me = parent.getBuyer().getId().equals(userId) ? Side.BUYER : Side.FARMER;
        Offer c = new Offer();
        c.setParentOfferId(parent.getId());
        c.setListing(parent.getListing());
        c.setRequirement(parent.getRequirement());
        c.setBuyer(parent.getBuyer());
        c.setFarmer(parent.getFarmer());
        c.setMadeBy(me);
        c.setQuantity(r.quantity());
        c.setPricePerKg(r.pricePerKg());
        c.setStatus(OfferStatus.PENDING);
        c.setMessage(clean(r.message()));
        c.setDeliveryLocation(r.deliveryLocation() == null ? parent.getDeliveryLocation() : clean(r.deliveryLocation()));
        c.setAgreedDate(r.agreedDate() == null ? parent.getAgreedDate() : r.agreedDate());
        c.setInspectionAgreed(r.inspectionAgreed() == null ? parent.isInspectionAgreed() : r.inspectionAgreed());
        c.setCreatedAt(Instant.now());
        c.setExpiresAt(newExpiry());
        offers.save(c);
        Long target = me == Side.BUYER ? c.getFarmer().getId() : c.getBuyer().getId();
        notifications.notify(target, "COUNTER_OFFER", "Counter offer: Rs. " + r.pricePerKg() + "/kg", "/offers/" + c.getId());
        return views.offer(c, userId);
    }

    @Transactional(readOnly = true)
    public OfferDto get(Long userId, Long id) { return views.offer(party(userId, id), userId); }

    @Transactional(readOnly = true)
    public List<OfferDto> mine(Long userId) {
        return offers.findByBuyerIdOrFarmerIdOrderByCreatedAtDesc(userId, userId).stream()
                .map(o -> views.offer(o, userId)).toList();
    }

    /** Whole negotiation chain (e.g. 250 -> 230 -> 240 -> accepted), oldest first. */
    @Transactional(readOnly = true)
    public List<OfferDto> thread(Long userId, Long id) {
        Offer root = party(userId, id);
        while (root.getParentOfferId() != null) {
            var parent = offers.findById(root.getParentOfferId());
            if (parent.isEmpty()) break;
            root = parent.get();
        }
        List<Offer> chain = new ArrayList<>();
        Offer cur = root;
        while (cur != null) {
            chain.add(cur);
            List<Offer> kids = offers.findByParentOfferId(cur.getId());
            cur = kids.isEmpty() ? null : kids.stream().min(Comparator.comparing(Offer::getCreatedAt)).get();
        }
        return chain.stream().map(x -> views.offer(x, userId)).toList();
    }

    @Scheduled(fixedDelay = 300_000)
    public void expireOverdue() {
        offers.findByStatusAndExpiresAtBefore(OfferStatus.PENDING, Instant.now()).forEach(o -> {
            o.setStatus(OfferStatus.EXPIRED);
            Long maker = o.getMadeBy() == Side.BUYER ? o.getBuyer().getId() : o.getFarmer().getId();
            notifications.notify(maker, "OFFER_EXPIRED", "Your offer expired", "/offers/" + o.getId());
        });
    }
}
