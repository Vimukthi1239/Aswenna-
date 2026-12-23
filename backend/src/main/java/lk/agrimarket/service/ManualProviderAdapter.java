package lk.agrimarket.service;

import lk.agrimarket.domain.Enums.DeliveryProvider;
import org.springframework.stereotype.Component;

/** Default adapter: no API, the farmer updates milestones and may attach the provider's own tracking link. */
@Component
public class ManualProviderAdapter implements DeliveryProviderAdapter {
    @Override
    public DeliveryProvider provider() { return null; }   // null = fallback for every provider without a dedicated adapter

    @Override
    public boolean apiConnected() { return false; }
}
