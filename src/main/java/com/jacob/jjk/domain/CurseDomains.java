package com.jacob.jjk.domain;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The late-game curses' own Domain Expansions. A Disaster, the Finger Bearer or Rika, pushed below its threshold with
 * a player close by, stops, forms a hand sign for two seconds and opens its domain. The same counters work on it as on
 * a sorcerer's: hit it hard enough during the sign, raise a Simple Domain, answer with a domain of your own (a clash),
 * break the barrier from outside, or put the curse down.
 */
public final class CurseDomains {
    /** Below this share of its health a curse will open its domain (Rika holds on longer). */
    public static final float THRESHOLD = 0.5f, RIKA_THRESHOLD = 0.35f;
    /** The hand sign breaks after this share of the curse's max health in damage. */
    public static final float BREAK_SHARE = 0.04f;
    /** Clash strength (a full-energy Special Grade sorcerer is 60), and how much the barrier holds. */
    public static final float REFINEMENT = 50, BARRIER = 220;
    public static final int COOLDOWN = 1800, FAIL_COOLDOWN = 600, FIRST_DELAY = 100;

    static final Map<UUID, Long> READY = new HashMap<>();
    /** Curses we froze for the hand sign (so we only unfreeze those). */
    static final Set<UUID> FROZE = new HashSet<>();

    public static DomainType of(CurseType t) {
        return switch (t) {
            case CINDER_DISASTER -> DomainType.COFFIN_OF_THE_IRON_MOUNTAIN;
            case FLESH_DISASTER -> DomainType.SELF_EMBODIMENT_OF_PERFECTION;
            case TIDE_DISASTER -> DomainType.HORIZON_OF_THE_CAPTIVATING_SKANDHA;
            case GROVE_DISASTER -> DomainType.CANOPY_OF_TEN_THOUSAND_ROOTS;
            case FINGER_BEARER -> DomainType.MAW_OF_THE_CHARNEL_PIT;
            case RIKA -> DomainType.CHAPEL_OF_THE_UNBROKEN_PROMISE;
            case FRAMEBOUND_HEIR -> DomainType.TIME_CELL_MOON_PALACE;   // JJK Additions
            default -> null;
        };
    }

    /** Server tick for every curse. */
    public static void tick(CurseEntity c) {
        if (c.level().isClientSide || com.jacob.jjk.curse.Kenjaku.stored(c)) return;   // JJK Additions: stored copies stay in his arena
        boolean casting = Domains.casting(c);
        if (casting) {   // held still through the sign
            if (!c.isNoAi()) {
                c.setNoAi(true);
                FROZE.add(c.getUUID());
            }
            c.setDeltaMovement(0, Math.min(0, c.getDeltaMovement().y), 0);
            return;
        }
        if (FROZE.remove(c.getUUID())) c.setNoAi(false);
        if (c.tickCount % 10 != 0) return;
        DomainType type = of(c.curseType());
        if (type == null || c.isServant() || c.techniqueSealed() || Domains.owned(c) != null) return;
        long now = c.level().getGameTime();
        if (now < READY.computeIfAbsent(c.getUUID(), k -> now + FIRST_DELAY)) return;
        float at = c.curseType() == CurseType.RIKA ? RIKA_THRESHOLD : THRESHOLD;
        if (c.getHealth() > c.getMaxHealth() * at) return;
        if (!(c.getTarget() instanceof Player p) || !p.isAlive() || p.isCreative() || p.isSpectator() || p.distanceTo(c) > Domains.RADIUS) return;
        if (Domains.holding(c) != null || Domains.holding(p) != null) return;
        Domains.castCurse(c, type);
    }

    static void failed(LivingEntity c) {
        READY.put(c.getUUID(), c.level().getGameTime() + FAIL_COOLDOWN);
        if (FROZE.remove(c.getUUID()) && c instanceof Mob m) m.setNoAi(false);
    }

    static void closed(LivingEntity c) {
        READY.put(c.getUUID(), c.level().getGameTime() + COOLDOWN);
    }

    /** Test hook: let this curse open its domain on its next check. */
    public static void ready(LivingEntity c) {
        READY.put(c.getUUID(), 0L);
    }

    public static void clear() {
        READY.clear();
        FROZE.clear();
    }

    private CurseDomains() {}
}
