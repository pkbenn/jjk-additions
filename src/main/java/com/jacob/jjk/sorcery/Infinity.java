package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Infinity (Limitless): the space between you and anything coming at you never quite closes. Toggled on its own key.
 * While it's up it drains cursed energy every second, and every attack it stops costs energy in proportion to the blow;
 * run dry and it fails. Projectiles that come close hang in the air.
 *
 * The Six Eyes are what make it practical: their precision makes it cheap to hold. Without them a Limitless sorcerer
 * can still raise it from Grade 2, but it burns through their energy in seconds (a Grade 2 lasts about a quarter of a
 * minute from full, less while blocking): an emergency shield, not a way of life.
 *
 * Hard to get through, on purpose:
 * - a domain's sure-hit (and anything its caster does to you inside their domain) isn't stopped;
 * - the Inverted Spear of Heaven cuts straight through and switches it off for a while;
 * - Mahoraga adapts to it after a few blocked hits, then its blows land;
 * - overwhelming it: too much stopped too fast (three quarters of your max health within three seconds) shatters it,
 *   and a Black Flash breaks through on its own.
 * A shattered Infinity can't be raised again for a while.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Infinity {
    /** Upkeep per second, and energy per point of damage stopped: with the Six Eyes, and without them. */
    public static final float UPKEEP = 4f, COST_PER_DAMAGE = 1f, UPKEEP_BLIND = 20f, COST_PER_DAMAGE_BLIND = 3f;
    /** Without the Six Eyes: the grade it can first be raised at, and the share of max energy needed to raise it. */
    public static final int MIN_GRADE_BLIND = 2;
    public static final float RAISE_SHARE_BLIND = 0.3f;
    /** Overwhelmed: this share of max health stopped within WINDOW ticks shatters it. */
    public static final float OVERWHELM_SHARE = 0.75f;
    public static final int WINDOW = 60, BROKEN_TICKS = 200, SPEAR_TICKS = 100;
    /** How close a projectile gets before it stops. */
    public static final double REACH = 2.2;

    static final Map<UUID, Deque<float[]>> LOAD = new HashMap<>();

    private Infinity() {}

    public static boolean canUse(SorcererData d) {
        return d.innate == Innate.LIMITLESS && d.restriction == Restriction.NONE && (d.sixEyes || d.grade() >= MIN_GRADE_BLIND);
    }

    public static float upkeep(SorcererData d) {
        return d.sixEyes ? UPKEEP : UPKEEP_BLIND;
    }

    public static float costPerDamage(SorcererData d) {
        return d.sixEyes ? COST_PER_DAMAGE : COST_PER_DAMAGE_BLIND;
    }

    public static boolean up(LivingEntity e) {
        return e instanceof ServerPlayer p && Sorcery.data(p).infinity;
    }

    static long now(ServerPlayer p) {
        return p.server.overworld().getGameTime();
    }

    /** The key. */
    public static void toggle(ServerPlayer p) {
        if (com.jacob.jjk.cine.Cinematics.inCutscene(p)) return;
        SorcererData d = Sorcery.data(p);
        if (d.infinity) {
            set(p, d, false);
            return;
        }
        if (!canUse(d)) {
            Sorcery.bar(p, d.innate == Innate.LIMITLESS ? "Infinity needs " + Grades.NAMES[MIN_GRADE_BLIND] + " (or the Six Eyes)" : "Only Limitless can hold Infinity", ChatFormatting.GRAY);
            return;
        }
        if (d.takeoverTicks > 0 || com.jacob.jjk.prison.PrisonRealm.isPrisoner(p)) return;
        long now = now(p);
        if (d.infinityReadyAt > now) {
            Sorcery.bar(p, String.format("Infinity is broken (%ds)", (d.infinityReadyAt - now + 19) / 20), ChatFormatting.DARK_AQUA);
            return;
        }
        if (d.energy < (d.sixEyes ? UPKEEP * 3 : d.maxEnergy() * RAISE_SHARE_BLIND)) {
            Sorcery.bar(p, "Not enough cursed energy to hold Infinity", ChatFormatting.BLUE);
            return;
        }
        set(p, d, true);
    }

    static void set(ServerPlayer p, SorcererData d, boolean on) {
        d.infinity = on;
        LOAD.remove(p.getUUID());
        Fx.on(p, FxType.INFINITY_TOGGLE, on ? 1 : 0);
        sound(p, on ? ModSounds.INFINITY_ON.get() : ModSounds.INFINITY_OFF.get(), 1f, 1f);
        Sorcery.bar(p, on ? (d.sixEyes ? "Infinity" : "Infinity - without the Six Eyes it burns through your energy") : "Infinity lowered",
                on ? (d.sixEyes ? ChatFormatting.AQUA : ChatFormatting.GOLD) : ChatFormatting.GRAY);
        if (on) com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.INFINITY);
        Sorcery.sync(p);
    }

    /** Shattered or cut: down, and it can't be raised again for a while. */
    public static void breakIt(ServerPlayer p, SorcererData d, int ticks, String why) {
        if (!d.infinity) return;
        d.infinity = false;
        d.infinityReadyAt = now(p) + ticks;
        LOAD.remove(p.getUUID());
        Fx.on(p, FxType.INFINITY_TOGGLE, -1);
        sound(p, ModSounds.INFINITY_BREAK.get(), 1.4f, 1f);
        Sorcery.bar(p, why, ChatFormatting.DARK_AQUA);
        Sorcery.sync(p);
    }

    /** Player tick: upkeep, and anything thrown hangs in the air short of you. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (!d.infinity) return;
        if (!canUse(d) || d.takeoverTicks > 0 || !p.isAlive() || p.isSpectator()) {
            set(p, d, false);
            return;
        }
        if (p.tickCount % 20 == 0) {
            float up = upkeep(d);
            if (d.energy < up) {
                breakIt(p, d, BROKEN_TICKS / 2, "Your cursed energy ran dry - Infinity fails");
                return;
            }
            d.energy -= up;
            if (!d.sixEyes) Sorcery.sync(p);   // (the bar visibly drains)
        }
        if (p.tickCount % 30 == 0) Fx.on(p, FxType.INFINITY_TOGGLE, 2);   // the faint shimmer others see
        for (Projectile pr : p.serverLevel().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(REACH + 1.5),
                x -> x.getOwner() != p && x.getDeltaMovement().lengthSqr() > 1e-4)) {
            Vec3 to = p.getBoundingBox().getCenter().subtract(pr.position());
            if (to.length() > REACH + 0.6 || pr.getDeltaMovement().dot(to) <= 0) continue;   // only what's coming at you
            pr.setDeltaMovement(pr.getDeltaMovement().scale(0.05));
            pr.hurtMarked = true;
        }
    }

    // ---------------------------------------------------------------- stopping things

    /** Whether Infinity has anything to stop here: an attack from someone or something, not the world itself. */
    static boolean blockable(ServerPlayer p, DamageSource s) {
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypeTags.IS_DROWNING)
                || s.is(DamageTypeTags.IS_FIRE) && s.getEntity() == null || s.is(DamageTypeTags.IS_FREEZING) || s.is(DamageTypeTags.WITHER_IMMUNE_TO)) return false;
        Entity by = s.getEntity(), direct = s.getDirectEntity();
        if (by == p || direct == p) return false;
        return by != null || direct != null || s.is(DamageTypeTags.IS_EXPLOSION);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        SorcererData d = Sorcery.data(p);
        if (!d.infinity || event.isCanceled()) return;
        DamageSource s = event.getSource();
        if (!blockable(p, s)) return;
        Entity by = s.getEntity();
        // ---- what gets through
        if (com.jacob.jjk.domain.Domains.sureHit(p, by)) return;   // the domain's sure-hit: Infinity can't keep it out
        if (by instanceof LivingEntity lb && s.getDirectEntity() == by && lb.getMainHandItem().is(ModItems.INVERTED_SPEAR.get())) {
            breakIt(p, d, SPEAR_TICKS, "The Inverted Spear of Heaven cuts through your Infinity");
            return;
        }
        if (by instanceof com.jacob.jjk.shadows.MahoragaEntity m && s.getDirectEntity() == m) {
            if (m.adaptedToInfinity()) {
                breakIt(p, d, BROKEN_TICKS, "Mahoraga has adapted to Infinity");
                return;
            }
            m.struggleWithInfinity();
        }
        if (by instanceof ServerPlayer bp && s.getDirectEntity() == bp) {
            SorcererData bd = Sorcery.data(bp);
            if (bd.fistCharged && bp.getRandom().nextFloat() < Sorcery.BLACK_FLASH_CHANCE) {   // a Black Flash distorts the space itself
                bd.forceBlackFlash = true;
                breakIt(p, d, BROKEN_TICKS, "A Black Flash breaks through your Infinity!");
                return;
            }
        }
        // ---- stopped
        float amount = event.getAmount();
        event.setCanceled(true);
        float cost = amount * costPerDamage(d);
        Vec3 from = by != null ? by.position().add(0, by.getBbHeight() * 0.6, 0) : s.getDirectEntity() != null ? s.getDirectEntity().position() : p.position().add(p.getLookAngle());
        Vec3 c = p.getBoundingBox().getCenter();
        Vec3 dir = from.subtract(c);
        dir = dir.lengthSqr() < 1e-4 ? p.getLookAngle() : dir.normalize();
        Fx.at(p.serverLevel(), FxType.INFINITY_BLOCK, c.add(dir.scale(0.9)), dir, Math.min(1f, amount / 20f));
        sound(p, ModSounds.INFINITY_BLOCK.get(), 0.9f, 0.9f + p.getRandom().nextFloat() * 0.2f);
        if (d.energy < cost) {
            d.energy = 0;
            breakIt(p, d, BROKEN_TICKS, "Your cursed energy can't hold Infinity - it gives way");
            return;
        }
        d.energy -= cost;
        // overwhelmed?
        long now = now(p);
        Deque<float[]> q = LOAD.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        q.addLast(new float[]{now, amount});
        float sum = 0;
        for (var it = q.iterator(); it.hasNext(); ) {
            float[] e = it.next();
            if (e[0] < now - WINDOW) it.remove();
            else sum += e[1];
        }
        if (sum >= p.getMaxHealth() * OVERWHELM_SHARE) breakIt(p, d, BROKEN_TICKS, "Overwhelmed - your Infinity shatters!");
        else Sorcery.sync(p);
    }

    static void sound(ServerPlayer p, SoundEvent e, float vol, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), e, SoundSource.PLAYERS, vol, pitch);
    }

    /** Test hook. */
    public static float load(ServerPlayer p) {
        float s = 0;
        Deque<float[]> q = LOAD.get(p.getUUID());
        if (q != null) for (float[] e : q) s += e[1];
        return s;
    }

    public static void clear() {
        LOAD.clear();
    }
}
