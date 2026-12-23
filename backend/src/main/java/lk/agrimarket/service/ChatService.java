package lk.agrimarket.service;

import lk.agrimarket.domain.Entities.*;
import lk.agrimarket.domain.Enums.*;
import lk.agrimarket.repo.Repos;
import lk.agrimarket.web.ApiException;
import lk.agrimarket.web.Dto.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** Inquiry system + basic chat between one buyer and one farmer. Only the two participants can read a thread. */
@Service
@Transactional
public class ChatService {
    private final Repos.Conversations conversations;
    private final Repos.Messages messages;
    private final Repos.Listings listings;
    private final Repos.Requirements requirements;
    private final UserService userService;
    private final NotificationService notifications;
    private final Views views;

    public ChatService(Repos.Conversations conversations, Repos.Messages messages, Repos.Listings listings,
                       Repos.Requirements requirements, UserService userService,
                       NotificationService notifications, Views views) {
        this.conversations = conversations; this.messages = messages; this.listings = listings;
        this.requirements = requirements; this.userService = userService;
        this.notifications = notifications; this.views = views;
    }

    public ConversationDto start(Long userId, StartConversationRequest r) {
        User me = userService.require(userId);
        User other = userService.require(r.otherUserId());
        if (other.getStatus() != UserStatus.ACTIVE) throw ApiException.notFound("User");
        boolean ok = (me.getRole() == Role.BUYER && other.getRole() == Role.FARMER)
                || (me.getRole() == Role.FARMER && other.getRole() == Role.BUYER);
        if (!ok) throw ApiException.badRequest("BAD_REQUEST", "Conversations are between a buyer and a farmer");
        if (userService.eitherBlocked(userId, other.getId())) throw ApiException.forbidden("BLOCKED", "You cannot contact this user");

        User buyer = me.getRole() == Role.BUYER ? me : other;
        User farmer = me.getRole() == Role.FARMER ? me : other;
        Listing listing = r.listingId() == null ? null : listings.findById(r.listingId()).orElseThrow(() -> ApiException.notFound("Listing"));
        Requirement req = r.requirementId() == null ? null : requirements.findById(r.requirementId()).orElseThrow(() -> ApiException.notFound("Requirement"));
        if (listing != null && !listing.getFarmer().getId().equals(farmer.getId())) throw ApiException.badRequest("BAD_REQUEST", "Listing does not belong to this farmer");
        if (req != null && !req.getBuyer().getId().equals(buyer.getId())) throw ApiException.badRequest("BAD_REQUEST", "Requirement does not belong to this buyer");

        Long lid = listing == null ? null : listing.getId();
        Long rid = req == null ? null : req.getId();
        Conversation c = conversations.findByBuyerIdAndFarmerId(buyer.getId(), farmer.getId()).stream()
                .filter(x -> Objects.equals(x.getListing() == null ? null : x.getListing().getId(), lid)
                        && Objects.equals(x.getRequirement() == null ? null : x.getRequirement().getId(), rid))
                .findFirst().orElse(null);
        Instant now = Instant.now();
        if (c == null) {
            c = new Conversation();
            c.setBuyer(buyer);
            c.setFarmer(farmer);
            c.setListing(listing);
            c.setRequirement(req);
            c.setSubject(listing != null ? listing.getProductName() : req != null ? req.getProductName() : null);
            c.setCreatedAt(now);
            c.setLastMessageAt(now);
            conversations.save(c);
        }
        append(c, userId, r.message());
        return toDto(c, userId);
    }

    private Conversation party(Long userId, Long id) {
        Conversation c = conversations.findById(id).orElseThrow(() -> ApiException.notFound("Conversation"));
        if (!c.getBuyer().getId().equals(userId) && !c.getFarmer().getId().equals(userId)) throw ApiException.notFound("Conversation");
        return c;
    }

    private void append(Conversation c, Long senderId, String body) {
        Message m = new Message();
        m.setConversationId(c.getId());
        m.setSenderId(senderId);
        m.setBody(body.trim());
        m.setCreatedAt(Instant.now());
        messages.save(m);
        c.setLastMessageAt(m.getCreatedAt());
        Long target = c.getBuyer().getId().equals(senderId) ? c.getFarmer().getId() : c.getBuyer().getId();
        notifications.notify(target, "NEW_MESSAGE", "New message" + (c.getSubject() == null ? "" : " about " + c.getSubject()),
                "/chat/" + c.getId());
    }

    private ConversationDto toDto(Conversation c, Long viewer) {
        User other = c.getBuyer().getId().equals(viewer) ? c.getFarmer() : c.getBuyer();
        String last = messages.findFirstByConversationIdOrderByCreatedAtDesc(c.getId()).map(Message::getBody).orElse("");
        return new ConversationDto(c.getId(), c.getSubject(), views.publicUser(other),
                c.getListing() == null ? null : c.getListing().getId(),
                c.getRequirement() == null ? null : c.getRequirement().getId(),
                last.length() > 120 ? last.substring(0, 120) + "…" : last, c.getLastMessageAt(),
                messages.countByConversationIdAndSenderIdNotAndReadAtIsNull(c.getId(), viewer));
    }

    @Transactional(readOnly = true)
    public List<ConversationDto> mine(Long userId) {
        return conversations.findByBuyerIdOrFarmerIdOrderByLastMessageAtDesc(userId, userId).stream()
                .map(c -> toDto(c, userId)).toList();
    }

    /** Opening a thread marks the other person's messages as read. */
    public List<MessageDto> thread(Long userId, Long id) {
        Conversation c = party(userId, id);
        Instant now = Instant.now();
        messages.findByConversationIdAndSenderIdNotAndReadAtIsNull(id, userId).forEach(m -> m.setReadAt(now));
        return messages.findByConversationIdOrderByCreatedAtAsc(id).stream()
                .map(m -> new MessageDto(m.getId(), m.getSenderId(), m.getBody(), m.getCreatedAt())).toList();
    }

    public MessageDto send(Long userId, Long id, String body) {
        Conversation c = party(userId, id);
        Long otherId = c.getBuyer().getId().equals(userId) ? c.getFarmer().getId() : c.getBuyer().getId();
        if (userService.eitherBlocked(userId, otherId)) throw ApiException.forbidden("BLOCKED", "You cannot contact this user");
        User other = userService.require(otherId);
        if (other.getStatus() != UserStatus.ACTIVE) throw ApiException.conflict("USER_UNAVAILABLE", "This user is no longer available");
        append(c, userId, body);
        Message m = messages.findFirstByConversationIdOrderByCreatedAtDesc(id).orElseThrow();
        return new MessageDto(m.getId(), m.getSenderId(), m.getBody(), m.getCreatedAt());
    }

    @Transactional(readOnly = true)
    public ConversationDto get(Long userId, Long id) { return toDto(party(userId, id), userId); }
}
