package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Players flinch when they're hit: a small jolt for light hits, a stagger for heavy ones (a fifth of their health or more). */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class HitReactions {
    /** Fewest ticks between two flinches, so a flurry of small hits doesn't lock the body up. */
    public static final int GAP = 8;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() < 1.5f || !p.isAlive()) return;
        long now = p.level().getGameTime();
        Long last = LAST.get(p.getUUID());
        boolean heavy = event.getNewDamage() >= p.getMaxHealth() * 0.2f;
        if (last != null && now - last < (heavy ? 3 : GAP)) return;
        LAST.put(p.getUUID(), now);
        Fx.on(p, FxType.HIT_REACT, heavy ? 1 : 0);
    }

    public static void prune(long now) {
        LAST.values().removeIf(t -> t < now - 200);
    }

    private HitReactions() {}
}
