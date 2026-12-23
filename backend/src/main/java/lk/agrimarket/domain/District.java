package lk.agrimarket.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** The 25 districts of Sri Lanka with an adjacency map used for "nearby" search. */
public enum District {
    COLOMBO, GAMPAHA, KALUTARA, KANDY, MATALE, NUWARA_ELIYA, GALLE, MATARA, HAMBANTOTA,
    JAFFNA, KILINOCHCHI, MANNAR, VAVUNIYA, MULLAITIVU, BATTICALOA, AMPARA, TRINCOMALEE,
    KURUNEGALA, PUTTALAM, ANURADHAPURA, POLONNARUWA, BADULLA, MONARAGALA, RATNAPURA, KEGALLE;

    private static final Map<District, Set<District>> NEIGHBOURS = new EnumMap<>(District.class);

    private static void link(District a, District... others) {
        for (District b : others) {
            NEIGHBOURS.computeIfAbsent(a, k -> EnumSet.noneOf(District.class)).add(b);
            NEIGHBOURS.computeIfAbsent(b, k -> EnumSet.noneOf(District.class)).add(a);
        }
    }

    static {
        link(COLOMBO, GAMPAHA, KALUTARA, KEGALLE, RATNAPURA);
        link(GAMPAHA, KURUNEGALA, PUTTALAM, KEGALLE);
        link(KALUTARA, GALLE, RATNAPURA);
        link(KANDY, MATALE, NUWARA_ELIYA, KEGALLE, KURUNEGALA);
        link(MATALE, NUWARA_ELIYA, ANURADHAPURA, POLONNARUWA, KURUNEGALA);
        link(NUWARA_ELIYA, BADULLA, RATNAPURA, KEGALLE);
        link(GALLE, MATARA, RATNAPURA);
        link(MATARA, HAMBANTOTA, RATNAPURA);
        link(HAMBANTOTA, MONARAGALA, BADULLA, RATNAPURA);
        link(JAFFNA, KILINOCHCHI);
        link(KILINOCHCHI, MANNAR, MULLAITIVU, VAVUNIYA);
        link(MANNAR, VAVUNIYA, PUTTALAM, ANURADHAPURA);
        link(VAVUNIYA, MULLAITIVU, ANURADHAPURA, TRINCOMALEE);
        link(MULLAITIVU, TRINCOMALEE);
        link(BATTICALOA, POLONNARUWA, TRINCOMALEE, AMPARA);
        link(AMPARA, POLONNARUWA, MONARAGALA, BADULLA);
        link(TRINCOMALEE, ANURADHAPURA, POLONNARUWA);
        link(KURUNEGALA, PUTTALAM, KEGALLE, ANURADHAPURA);
        link(PUTTALAM, ANURADHAPURA);
        link(ANURADHAPURA, POLONNARUWA);
        link(BADULLA, MONARAGALA, RATNAPURA);
        link(MONARAGALA, RATNAPURA);
        link(RATNAPURA, KEGALLE);
    }

    public Set<District> neighbours() {
        return NEIGHBOURS.getOrDefault(this, Set.of());
    }
}
