package lk.agrimarket.domain;

import jakarta.persistence.*;
import lk.agrimarket.domain.Enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** JPA domain entities using standard Java getters/setters (no Lombok plugin required in any IDE). */
public final class Entities {
    private Entities() {}

    @Entity(name = "AppUser")
    @Table(name = "users")
    public static class User {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @Enumerated(EnumType.STRING) private Role role;
        private String fullName;
        private String phoneHash;
        private String phoneEnc;
        private String emailHash;
        private String emailEnc;
        private String passwordHash;
        @Enumerated(EnumType.STRING) private District district;
        private String city;
        @Enumerated(EnumType.STRING) private BusinessType businessType;
        private String addressEnc;
        private String profileDetails;
        private String photoFile;
        @Enumerated(EnumType.STRING) private UserStatus status;
        private boolean phoneVerified;
        private int failedAttempts;
        private Instant lockedUntil;
        private String preferredLang = "si";
        private String bankName;
        private String bankBranch;
        private String bankHolder;
        private String bankAccountEnc;
        private Instant consentAt;
        private Instant createdAt;
        private Instant lastActiveAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Role getRole() { return role; }
        public void setRole(Role role) { this.role = role; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getPhoneHash() { return phoneHash; }
        public void setPhoneHash(String phoneHash) { this.phoneHash = phoneHash; }
        public String getPhoneEnc() { return phoneEnc; }
        public void setPhoneEnc(String phoneEnc) { this.phoneEnc = phoneEnc; }
        public String getEmailHash() { return emailHash; }
        public void setEmailHash(String emailHash) { this.emailHash = emailHash; }
        public String getEmailEnc() { return emailEnc; }
        public void setEmailEnc(String emailEnc) { this.emailEnc = emailEnc; }
        public String getPasswordHash() { return passwordHash; }
        public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
        public District getDistrict() { return district; }
        public void setDistrict(District district) { this.district = district; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public BusinessType getBusinessType() { return businessType; }
        public void setBusinessType(BusinessType businessType) { this.businessType = businessType; }
        public String getAddressEnc() { return addressEnc; }
        public void setAddressEnc(String addressEnc) { this.addressEnc = addressEnc; }
        public String getProfileDetails() { return profileDetails; }
        public void setProfileDetails(String profileDetails) { this.profileDetails = profileDetails; }
        public String getPhotoFile() { return photoFile; }
        public void setPhotoFile(String photoFile) { this.photoFile = photoFile; }
        public UserStatus getStatus() { return status; }
        public void setStatus(UserStatus status) { this.status = status; }
        public boolean isPhoneVerified() { return phoneVerified; }
        public void setPhoneVerified(boolean phoneVerified) { this.phoneVerified = phoneVerified; }
        public int getFailedAttempts() { return failedAttempts; }
        public void setFailedAttempts(int failedAttempts) { this.failedAttempts = failedAttempts; }
        public Instant getLockedUntil() { return lockedUntil; }
        public void setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }
        public String getPreferredLang() { return preferredLang; }
        public void setPreferredLang(String preferredLang) { this.preferredLang = preferredLang; }
        public String getBankName() { return bankName; }
        public void setBankName(String bankName) { this.bankName = bankName; }
        public String getBankBranch() { return bankBranch; }
        public void setBankBranch(String bankBranch) { this.bankBranch = bankBranch; }
        public String getBankHolder() { return bankHolder; }
        public void setBankHolder(String bankHolder) { this.bankHolder = bankHolder; }
        public String getBankAccountEnc() { return bankAccountEnc; }
        public void setBankAccountEnc(String bankAccountEnc) { this.bankAccountEnc = bankAccountEnc; }
        public Instant getConsentAt() { return consentAt; }
        public void setConsentAt(Instant consentAt) { this.consentAt = consentAt; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getLastActiveAt() { return lastActiveAt; }
        public void setLastActiveAt(Instant lastActiveAt) { this.lastActiveAt = lastActiveAt; }
    }

    @Entity(name = "OtpCode")
    @Table(name = "otp_codes")
    public static class OtpCode {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long userId;
        private String codeHash;
        private Instant expiresAt;
        private int attempts;
        private boolean used;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getCodeHash() { return codeHash; }
        public void setCodeHash(String codeHash) { this.codeHash = codeHash; }
        public Instant getExpiresAt() { return expiresAt; }
        public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
        public int getAttempts() { return attempts; }
        public void setAttempts(int attempts) { this.attempts = attempts; }
        public boolean isUsed() { return used; }
        public void setUsed(boolean used) { this.used = used; }
    }

    @Entity(name = "RefreshToken")
    @Table(name = "refresh_tokens")
    public static class RefreshToken {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long userId;
        private String tokenHash;
        private Instant expiresAt;
        private boolean revoked;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getTokenHash() { return tokenHash; }
        public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
        public Instant getExpiresAt() { return expiresAt; }
        public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
        public boolean isRevoked() { return revoked; }
        public void setRevoked(boolean revoked) { this.revoked = revoked; }
    }

    @Entity(name = "Listing")
    @Table(name = "listings")
    public static class Listing {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "farmer_id") private User farmer;
        private String productName;
        @Enumerated(EnumType.STRING) private Category category;
        private BigDecimal availableQty;
        private BigDecimal pricePerKg;
        @Enumerated(EnumType.STRING) private Grade grade;
        @Enumerated(EnumType.STRING) private District district;
        private String city;
        private LocalDate availableDate;
        private String description;
        @Enumerated(EnumType.STRING) private ListingStatus status;
        private Instant createdAt;
        private Instant updatedAt;
        @OneToMany(mappedBy = "listing", cascade = CascadeType.ALL, orphanRemoval = true)
        @OrderBy("position ASC")
        private List<ListingImage> images = new ArrayList<>();

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public User getFarmer() { return farmer; }
        public void setFarmer(User farmer) { this.farmer = farmer; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public Category getCategory() { return category; }
        public void setCategory(Category category) { this.category = category; }
        public BigDecimal getAvailableQty() { return availableQty; }
        public void setAvailableQty(BigDecimal availableQty) { this.availableQty = availableQty; }
        public BigDecimal getPricePerKg() { return pricePerKg; }
        public void setPricePerKg(BigDecimal pricePerKg) { this.pricePerKg = pricePerKg; }
        public Grade getGrade() { return grade; }
        public void setGrade(Grade grade) { this.grade = grade; }
        public District getDistrict() { return district; }
        public void setDistrict(District district) { this.district = district; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public LocalDate getAvailableDate() { return availableDate; }
        public void setAvailableDate(LocalDate availableDate) { this.availableDate = availableDate; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public ListingStatus getStatus() { return status; }
        public void setStatus(ListingStatus status) { this.status = status; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
        public List<ListingImage> getImages() { return images; }
        public void setImages(List<ListingImage> images) { this.images = images; }
    }

    @Entity(name = "ListingImage")
    @Table(name = "listing_images")
    public static class ListingImage {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id") private Listing listing;
        private String fileName;
        private int position;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Listing getListing() { return listing; }
        public void setListing(Listing listing) { this.listing = listing; }
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        public int getPosition() { return position; }
        public void setPosition(int position) { this.position = position; }
    }

    @Entity(name = "Requirement")
    @Table(name = "requirements")
    public static class Requirement {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "buyer_id") private User buyer;
        private String productName;
        @Enumerated(EnumType.STRING) private Category category;
        private BigDecimal quantity;
        private BigDecimal maxPrice;
        @Enumerated(EnumType.STRING) private Grade grade;
        @Enumerated(EnumType.STRING) private District district;
        private String city;
        private LocalDate requiredDate;
        private String description;
        @Enumerated(EnumType.STRING) private RequirementStatus status;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public User getBuyer() { return buyer; }
        public void setBuyer(User buyer) { this.buyer = buyer; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public Category getCategory() { return category; }
        public void setCategory(Category category) { this.category = category; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public BigDecimal getMaxPrice() { return maxPrice; }
        public void setMaxPrice(BigDecimal maxPrice) { this.maxPrice = maxPrice; }
        public Grade getGrade() { return grade; }
        public void setGrade(Grade grade) { this.grade = grade; }
        public District getDistrict() { return district; }
        public void setDistrict(District district) { this.district = district; }
        public String getCity() { return city; }
        public void setCity(String city) { this.city = city; }
        public LocalDate getRequiredDate() { return requiredDate; }
        public void setRequiredDate(LocalDate requiredDate) { this.requiredDate = requiredDate; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public RequirementStatus getStatus() { return status; }
        public void setStatus(RequirementStatus status) { this.status = status; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    @Entity(name = "Offer")
    @Table(name = "offers")
    public static class Offer {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long parentOfferId;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id") private Listing listing;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "requirement_id") private Requirement requirement;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "buyer_id") private User buyer;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "farmer_id") private User farmer;
        @Enumerated(EnumType.STRING) private Side madeBy;
        private BigDecimal quantity;
        private BigDecimal pricePerKg;
        @Enumerated(EnumType.STRING) private OfferStatus status;
        private String message;
        private String deliveryLocation;
        private LocalDate agreedDate;
        private boolean inspectionAgreed;
        private Instant createdAt;
        private Instant expiresAt;
        private Instant respondedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getParentOfferId() { return parentOfferId; }
        public void setParentOfferId(Long parentOfferId) { this.parentOfferId = parentOfferId; }
        public Listing getListing() { return listing; }
        public void setListing(Listing listing) { this.listing = listing; }
        public Requirement getRequirement() { return requirement; }
        public void setRequirement(Requirement requirement) { this.requirement = requirement; }
        public User getBuyer() { return buyer; }
        public void setBuyer(User buyer) { this.buyer = buyer; }
        public User getFarmer() { return farmer; }
        public void setFarmer(User farmer) { this.farmer = farmer; }
        public Side getMadeBy() { return madeBy; }
        public void setMadeBy(Side madeBy) { this.madeBy = madeBy; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public BigDecimal getPricePerKg() { return pricePerKg; }
        public void setPricePerKg(BigDecimal pricePerKg) { this.pricePerKg = pricePerKg; }
        public OfferStatus getStatus() { return status; }
        public void setStatus(OfferStatus status) { this.status = status; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getDeliveryLocation() { return deliveryLocation; }
        public void setDeliveryLocation(String deliveryLocation) { this.deliveryLocation = deliveryLocation; }
        public LocalDate getAgreedDate() { return agreedDate; }
        public void setAgreedDate(LocalDate agreedDate) { this.agreedDate = agreedDate; }
        public boolean isInspectionAgreed() { return inspectionAgreed; }
        public void setInspectionAgreed(boolean inspectionAgreed) { this.inspectionAgreed = inspectionAgreed; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getExpiresAt() { return expiresAt; }
        public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
        public Instant getRespondedAt() { return respondedAt; }
        public void setRespondedAt(Instant respondedAt) { this.respondedAt = respondedAt; }
    }

    @Entity(name = "Conversation")
    @Table(name = "conversations")
    public static class Conversation {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "buyer_id") private User buyer;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "farmer_id") private User farmer;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "listing_id") private Listing listing;
        @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "requirement_id") private Requirement requirement;
        private String subject;
        private Instant createdAt;
        private Instant lastMessageAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public User getBuyer() { return buyer; }
        public void setBuyer(User buyer) { this.buyer = buyer; }
        public User getFarmer() { return farmer; }
        public void setFarmer(User farmer) { this.farmer = farmer; }
        public Listing getListing() { return listing; }
        public void setListing(Listing listing) { this.listing = listing; }
        public Requirement getRequirement() { return requirement; }
        public void setRequirement(Requirement requirement) { this.requirement = requirement; }
        public String getSubject() { return subject; }
        public void setSubject(String subject) { this.subject = subject; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getLastMessageAt() { return lastMessageAt; }
        public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    }

    @Entity(name = "Message")
    @Table(name = "messages")
    public static class Message {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long conversationId;
        private Long senderId;
        private String body;
        private Instant createdAt;
        private Instant readAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getConversationId() { return conversationId; }
        public void setConversationId(Long conversationId) { this.conversationId = conversationId; }
        public Long getSenderId() { return senderId; }
        public void setSenderId(Long senderId) { this.senderId = senderId; }
        public String getBody() { return body; }
        public void setBody(String body) { this.body = body; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getReadAt() { return readAt; }
        public void setReadAt(Instant readAt) { this.readAt = readAt; }
    }

    @Entity(name = "PurchaseOrder")
    @Table(name = "orders")
    public static class Order {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private String orderNo;
        @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "offer_id") private Offer offer;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "buyer_id") private User buyer;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "farmer_id") private User farmer;
        @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "listing_id") private Listing listing;
        private String productName;
        private BigDecimal quantity;
        private BigDecimal pricePerKg;
        private BigDecimal totalAmount;
        private String deliveryLocation;
        private LocalDate agreedDate;
        private boolean inspectionAgreed;
        @Enumerated(EnumType.STRING) private OrderStatus status;
        private boolean qtyReserved;
        private BigDecimal courierFee = BigDecimal.ZERO;
        @Enumerated(EnumType.STRING) private CourierPayer courierPayer = CourierPayer.BUYER;
        @Enumerated(EnumType.STRING) private CourierPaymentMode courierPaymentMode = CourierPaymentMode.DIRECT_TO_COURIER;
        private String courierNote;
        private Instant createdAt;
        private Instant updatedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getOrderNo() { return orderNo; }
        public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
        public Offer getOffer() { return offer; }
        public void setOffer(Offer offer) { this.offer = offer; }
        public User getBuyer() { return buyer; }
        public void setBuyer(User buyer) { this.buyer = buyer; }
        public User getFarmer() { return farmer; }
        public void setFarmer(User farmer) { this.farmer = farmer; }
        public Listing getListing() { return listing; }
        public void setListing(Listing listing) { this.listing = listing; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
        public BigDecimal getPricePerKg() { return pricePerKg; }
        public void setPricePerKg(BigDecimal pricePerKg) { this.pricePerKg = pricePerKg; }
        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
        public String getDeliveryLocation() { return deliveryLocation; }
        public void setDeliveryLocation(String deliveryLocation) { this.deliveryLocation = deliveryLocation; }
        public LocalDate getAgreedDate() { return agreedDate; }
        public void setAgreedDate(LocalDate agreedDate) { this.agreedDate = agreedDate; }
        public boolean isInspectionAgreed() { return inspectionAgreed; }
        public void setInspectionAgreed(boolean inspectionAgreed) { this.inspectionAgreed = inspectionAgreed; }
        public OrderStatus getStatus() { return status; }
        public void setStatus(OrderStatus status) { this.status = status; }
        public boolean isQtyReserved() { return qtyReserved; }
        public void setQtyReserved(boolean qtyReserved) { this.qtyReserved = qtyReserved; }
        public BigDecimal getCourierFee() { return courierFee; }
        public void setCourierFee(BigDecimal courierFee) { this.courierFee = courierFee; }
        public CourierPayer getCourierPayer() { return courierPayer; }
        public void setCourierPayer(CourierPayer courierPayer) { this.courierPayer = courierPayer; }
        public CourierPaymentMode getCourierPaymentMode() { return courierPaymentMode; }
        public void setCourierPaymentMode(CourierPaymentMode courierPaymentMode) { this.courierPaymentMode = courierPaymentMode; }
        public String getCourierNote() { return courierNote; }
        public void setCourierNote(String courierNote) { this.courierNote = courierNote; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    }

    @Entity(name = "Review")
    @Table(name = "reviews")
    public static class Review {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long orderId;
        private Long reviewerId;
        private Long revieweeId;
        private int rating;
        private String comment;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }
        public Long getReviewerId() { return reviewerId; }
        public void setReviewerId(Long reviewerId) { this.reviewerId = reviewerId; }
        public Long getRevieweeId() { return revieweeId; }
        public void setRevieweeId(Long revieweeId) { this.revieweeId = revieweeId; }
        public int getRating() { return rating; }
        public void setRating(int rating) { this.rating = rating; }
        public String getComment() { return comment; }
        public void setComment(String comment) { this.comment = comment; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    @Entity(name = "Report")
    @Table(name = "reports")
    public static class Report {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long reporterId;
        private Long targetUserId;
        private Long targetListingId;
        @Enumerated(EnumType.STRING) private ReportReason reason;
        private String details;
        @Enumerated(EnumType.STRING) private ReportStatus status;
        private Instant createdAt;
        private Long resolvedBy;
        private String resolution;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getReporterId() { return reporterId; }
        public void setReporterId(Long reporterId) { this.reporterId = reporterId; }
        public Long getTargetUserId() { return targetUserId; }
        public void setTargetUserId(Long targetUserId) { this.targetUserId = targetUserId; }
        public Long getTargetListingId() { return targetListingId; }
        public void setTargetListingId(Long targetListingId) { this.targetListingId = targetListingId; }
        public ReportReason getReason() { return reason; }
        public void setReason(ReportReason reason) { this.reason = reason; }
        public String getDetails() { return details; }
        public void setDetails(String details) { this.details = details; }
        public ReportStatus getStatus() { return status; }
        public void setStatus(ReportStatus status) { this.status = status; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Long getResolvedBy() { return resolvedBy; }
        public void setResolvedBy(Long resolvedBy) { this.resolvedBy = resolvedBy; }
        public String getResolution() { return resolution; }
        public void setResolution(String resolution) { this.resolution = resolution; }
    }

    @Entity(name = "UserBlock")
    @Table(name = "user_blocks")
    public static class UserBlock {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long blockerId;
        private Long blockedId;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getBlockerId() { return blockerId; }
        public void setBlockerId(Long blockerId) { this.blockerId = blockerId; }
        public Long getBlockedId() { return blockedId; }
        public void setBlockedId(Long blockedId) { this.blockedId = blockedId; }
    }

    @Entity(name = "Notification")
    @Table(name = "notifications")
    public static class Notification {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long userId;
        private String type;
        private String text;
        private String link;
        @Column(name = "is_read") private boolean read;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
        public String getLink() { return link; }
        public void setLink(String link) { this.link = link; }
        public boolean isRead() { return read; }
        public void setRead(boolean read) { this.read = read; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    @Entity(name = "SavedSearch")
    @Table(name = "saved_searches")
    public static class SavedSearch {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long userId;
        private String productName;
        @Enumerated(EnumType.STRING) private District district;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getProductName() { return productName; }
        public void setProductName(String productName) { this.productName = productName; }
        public District getDistrict() { return district; }
        public void setDistrict(District district) { this.district = district; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    @Entity(name = "Shipment")
    @Table(name = "shipments")
    public static class Shipment {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long orderId;
        @Enumerated(EnumType.STRING) private DeliveryProvider provider;
        @Enumerated(EnumType.STRING) private ShipmentStatus status;
        private String trackingRef;
        private String trackingUrl;
        private String driverName;
        private String driverPhoneEnc;
        private String vehicleNo;
        private LocalDate estimatedDate;
        private Instant createdAt;
        private Instant updatedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }
        public DeliveryProvider getProvider() { return provider; }
        public void setProvider(DeliveryProvider provider) { this.provider = provider; }
        public ShipmentStatus getStatus() { return status; }
        public void setStatus(ShipmentStatus status) { this.status = status; }
        public String getTrackingRef() { return trackingRef; }
        public void setTrackingRef(String trackingRef) { this.trackingRef = trackingRef; }
        public String getTrackingUrl() { return trackingUrl; }
        public void setTrackingUrl(String trackingUrl) { this.trackingUrl = trackingUrl; }
        public String getDriverName() { return driverName; }
        public void setDriverName(String driverName) { this.driverName = driverName; }
        public String getDriverPhoneEnc() { return driverPhoneEnc; }
        public void setDriverPhoneEnc(String driverPhoneEnc) { this.driverPhoneEnc = driverPhoneEnc; }
        public String getVehicleNo() { return vehicleNo; }
        public void setVehicleNo(String vehicleNo) { this.vehicleNo = vehicleNo; }
        public LocalDate getEstimatedDate() { return estimatedDate; }
        public void setEstimatedDate(LocalDate estimatedDate) { this.estimatedDate = estimatedDate; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    }

    @Entity(name = "ShipmentEvent")
    @Table(name = "shipment_events")
    public static class ShipmentEvent {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long shipmentId;
        @Enumerated(EnumType.STRING) private ShipmentStatus status;
        private String note;
        private String locationText;
        private Long actorId;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getShipmentId() { return shipmentId; }
        public void setShipmentId(Long shipmentId) { this.shipmentId = shipmentId; }
        public ShipmentStatus getStatus() { return status; }
        public void setStatus(ShipmentStatus status) { this.status = status; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public String getLocationText() { return locationText; }
        public void setLocationText(String locationText) { this.locationText = locationText; }
        public Long getActorId() { return actorId; }
        public void setActorId(Long actorId) { this.actorId = actorId; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }

    @Entity(name = "OrderPayment")
    @Table(name = "order_payments")
    public static class OrderPayment {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long orderId;
        @Enumerated(EnumType.STRING) private PaymentStage stage;
        @Enumerated(EnumType.STRING) private PaymentMethod method;
        @Enumerated(EnumType.STRING) private PaymentTxStatus status;
        private BigDecimal amount;
        private String referenceNo;
        private String cardLast4;
        private String slipFile;
        private String note;
        private Long createdBy;
        private Long verifiedBy;
        private String rejectionNote;
        private Instant createdAt;
        private Instant verifiedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getOrderId() { return orderId; }
        public void setOrderId(Long orderId) { this.orderId = orderId; }
        public PaymentStage getStage() { return stage; }
        public void setStage(PaymentStage stage) { this.stage = stage; }
        public PaymentMethod getMethod() { return method; }
        public void setMethod(PaymentMethod method) { this.method = method; }
        public PaymentTxStatus getStatus() { return status; }
        public void setStatus(PaymentTxStatus status) { this.status = status; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public String getReferenceNo() { return referenceNo; }
        public void setReferenceNo(String referenceNo) { this.referenceNo = referenceNo; }
        public String getCardLast4() { return cardLast4; }
        public void setCardLast4(String cardLast4) { this.cardLast4 = cardLast4; }
        public String getSlipFile() { return slipFile; }
        public void setSlipFile(String slipFile) { this.slipFile = slipFile; }
        public String getNote() { return note; }
        public void setNote(String note) { this.note = note; }
        public Long getCreatedBy() { return createdBy; }
        public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
        public Long getVerifiedBy() { return verifiedBy; }
        public void setVerifiedBy(Long verifiedBy) { this.verifiedBy = verifiedBy; }
        public String getRejectionNote() { return rejectionNote; }
        public void setRejectionNote(String rejectionNote) { this.rejectionNote = rejectionNote; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
        public Instant getVerifiedAt() { return verifiedAt; }
        public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    }

    @Entity(name = "AuditLog")
    @Table(name = "audit_logs")
    public static class AuditLog {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
        private Long actorId;
        private String action;
        private String targetType;
        private Long targetId;
        private String details;
        private Instant createdAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getActorId() { return actorId; }
        public void setActorId(Long actorId) { this.actorId = actorId; }
        public String getAction() { return action; }
        public void setAction(String action) { this.action = action; }
        public String getTargetType() { return targetType; }
        public void setTargetType(String targetType) { this.targetType = targetType; }
        public Long getTargetId() { return targetId; }
        public void setTargetId(Long targetId) { this.targetId = targetId; }
        public String getDetails() { return details; }
        public void setDetails(String details) { this.details = details; }
        public Instant getCreatedAt() { return createdAt; }
        public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    }
}
