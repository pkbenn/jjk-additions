package com.jacob.jjk.protect;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.shadows.ShikigamiEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * JJK Additions: nobody dies before they can react. Curse techniques ignore armour and the difficulty settings multiply
 * them, so everything wild curses do to one player in one second is capped at a share of that player's maximum health.
 * A healthy player always survives the first mistake; players hitting each other (curses they own included) are not touched.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class FairFight {
    private record Burst(long from, float taken) {}

    private static final Map<Player, Burst> BURSTS = new WeakHashMap<>();

    private static final java.util.Set<net.minecraft.world.damagesource.DamageSource> EXEMPT = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    /** The one deliberate exception (the Perfect Sphere): this hit isn't capped. */
    public static void exempt(net.minecraft.world.damagesource.DamageSource s) {
        EXEMPT.add(s);
    }

    static boolean wild(Entity e) {
        return e instanceof CurseEntity c && !c.isServant() || e instanceof ShikigamiEntity s && s.isWild();
    }

    /** How much of a hit gets through at this moment, and remember it. */
    public static float allow(Player p, float damage, long now) {
        double share = CurseNumbers.get("fairness.burstShare");
        if (share >= 1) return damage;
        Burst b = BURSTS.get(p);
        if (b == null || now - b.from >= 20) b = new Burst(now, 0);
        float ok = Math.max(0, Math.min(damage, (float) (p.getMaxHealth() * share) - b.taken));
        BURSTS.put(p, new Burst(b.from, b.taken + ok));
        return ok;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof Player p && !p.level().isClientSide && wild(event.getSource().getEntity()) && !EXEMPT.contains(event.getSource()))
            event.setNewDamage(allow(p, event.getNewDamage(), p.level().getGameTime()));
    }

    private FairFight() {}
}
