package lk.agrimarket.service;

import lk.agrimarket.domain.Enums.DeliveryProvider;
import lk.agrimarket.domain.Enums.ShipmentStatus;

import java.util.Optional;

/**
 * Extension point for courier / ride-hailing partners (PickMe Flash, HelaGo, ...).
 *
 * Neither provider publishes an open public API: access needs a business partnership and credentials from them.
 * Until then every provider is handled by {@link ManualProviderAdapter} (tracking link + manual milestones).
 * When a partner API is approved, add a @Component implementing this interface for that provider, return true from
 * {@link #apiConnected()}, and implement {@link #fetchStatus(String)} (or call ShipmentService from a webhook).
 */
public interface DeliveryProviderAdapter {
    DeliveryProvider provider();

    /** true only when a real partner API is wired in and credentials are configured. */
    boolean apiConnected();

    /** Latest status from the provider for a tracking reference; empty when unknown / not supported. */
    default Optional<ShipmentStatus> fetchStatus(String trackingRef) { return Optional.empty(); }
}
