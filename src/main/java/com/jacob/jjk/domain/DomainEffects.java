package com.jacob.jjk.domain;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.IdleTransfiguration;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.shadows.ShikigamiEntity;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * What each domain does to the people caught in it (its sure-hit), and what it gives its caster. A Simple Domain, or
 * having no cursed energy at all (the physical Heavenly Restriction), keeps the sure-hit from landing.
 */
public final class DomainEffects {
    /** Held still by the Infinite Void (they can still answer with a domain of their own), and until when. */
    static final Map<UUID, Long> FROZEN = new HashMap<>();
    /** Currently being hit by a sure-hit (the Prison Realm counts that as distracted). */
    static final Map<UUID, Long> STRUCK = new HashMap<>();

    public static boolean voidFrozen(LivingEntity e) {
        Long until = FROZEN.get(e.getUUID());
        return until != null && until >= e.level().getGameTime();
    }

    public static boolean struck(LivingEntity e) {
        Long until = STRUCK.get(e.getUUID());
        return until != null && until >= e.level().getGameTime();
    }

    static boolean ally(LivingEntity owner, LivingEntity e) {
        if (owner instanceof CurseEntity) return e instanceof CurseEntity c && !c.isServant();   // curses don't turn on curses
        if (e instanceof CurseEntity c && c.isServant() && c.master() == owner) return true;
        return e instanceof ShikigamiEntity s && s.owner() == owner;
    }

    /** Untouchable by sure-hits: a raised Simple Domain, or no cursed energy for it to find. */
    public static boolean immune(LivingEntity e) {
        if (SimpleDomain.active(e)) return true;
        return e instanceof ServerPlayer sp && Sorcery.data(sp).restriction == Restriction.PHYSICAL;
    }

    /** How long Infinite Void holds a player completely before they start surfacing between waves. */
    public static final int PLAYER_VOID_TICKS = 200;

    static net.minecraft.world.damagesource.DamageSource hit(LivingEntity owner) {
        return com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(owner, owner));
    }

    static void apply(Domains.Active a, LivingEntity owner, LivingEntity v) {
        int t = a.age() - Domains.sureHitTicks();   // JJK Additions: timed from when the sure-hit starts
        if (ally(owner, v) || immune(v)) return;
        long now = v.level().getGameTime();
        STRUCK.put(v.getUUID(), now + 5);
        int phase = Math.floorMod(v.getUUID().hashCode(), 40);   // stagger the pulses so victims aren't hit in lockstep
        switch (a.type) {
            case INFINITE_VOID -> {
                // Infinite information, all at once: they can't move, act, or think - only fight back with a domain.
                // A player is swamped for the first 10 seconds - long enough that Gojo should win the exchange - then
                // surfaces between waves (frozen 1s in every 3), so a tough sorcerer has a sliver of a chance.
                boolean swamped = !(v instanceof ServerPlayer) || t < PLAYER_VOID_TICKS || (t + phase) % 60 < 20;
                if (swamped) {
                    FROZEN.put(v.getUUID(), now + 3);
                    var cur = v.getEffect(ModEffects.STUNNED);
                    if (cur == null || cur.getDuration() < 10) v.addEffect(new MobEffectInstance(ModEffects.STUNNED, v instanceof ServerPlayer ? 4 : 30, 0, false, false, true));
                } else {
                    v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 2, false, false));
                }
                if (v instanceof Mob m) {
                    m.getNavigation().stop();
                    m.setDeltaMovement(0, Math.min(0, m.getDeltaMovement().y), 0);
                }
                if ((t + phase) % 40 == 0) {
                    v.hurt(hit(owner), 1.5f);
                    Fx.on(v, FxType.VOID_OVERLOAD);
                }
            }
            case COFFIN_OF_THE_IRON_MOUNTAIN -> {
                // Inside a volcano: the heat builds the longer you're in it.
                if ((t + phase) % 10 == 0) {
                    float dmg = 0.75f + t / 200f;
                    v.invulnerableTime = 0;
                    v.hurt(hit(owner), dmg);
                    if (!(v instanceof ServerPlayer)) v.igniteForSeconds(2);   // players get a heat haze on screen instead of the fire overlay
                }
            }
            case CHIMERA_SHADOW_GARDEN -> {
                // Knee-deep in shadow: slow everywhere, and every few seconds it drags you down and holds you.
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 1, false, false));
                if ((t + phase) % 60 == 0) {
                    v.addEffect(new MobEffectInstance(ModEffects.STUNNED, 20, 0, false, false, true));
                    v.invulnerableTime = 0;
                    v.hurt(hit(owner), 3);
                    Fx.on(v, FxType.SHADOW_GRAB, 20);
                    v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.SHADOW_DISMISS.get(), SoundSource.PLAYERS, 1.2f, 0.8f);
                }
            }
            case SELF_EMBODIMENT_OF_PERFECTION -> {
                // The caster's hand is on every soul in here: transfiguration builds until the body gives.
                if ((t + phase) % 40 == 0) {
                    v.invulnerableTime = 0;
                    var cur = v.getEffect(ModEffects.TRANSFIGURED);
                    float dmg = 2 + (cur == null ? 0 : cur.getAmplifier() * 1.5f);
                    if (owner instanceof ServerPlayer sp) IdleTransfiguration.soulHit(sp, v, dmg, 1);
                    else {   // the Flesh Disaster's hand on your soul
                        v.hurt(hit(owner), dmg);
                        int lvl = ModEffects.transfigure(v, owner, 1);
                        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, lvl, false, false));
                        Fx.onDir(v, FxType.SOUL_TOUCH, v.position().subtract(owner.position()), 10 + lvl * 6);
                    }
                }
            }
            case IDLE_DEATH_GAMBLE -> {
                // The rules of the game are forced on everyone: no harm, but nobody can look away from the reels.
                if ((t + phase) % 20 == 0) v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, false, false));
            }
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> {
                // The shore is theirs: every couple of seconds a school of the sea's shikigami tears through you.
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 0, false, false));
                if ((t + phase) % 40 == 0) {
                    v.invulnerableTime = 0;
                    v.hurt(hit(owner), 3.5f);
                    Fx.on(v, FxType.DOMAIN_SWARM, 1);
                    v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.DOMAIN_SWARM.get(), SoundSource.HOSTILE, 1.3f, 0.9f + v.getRandom().nextFloat() * 0.2f);
                }
            }
            case CANOPY_OF_TEN_THOUSAND_ROOTS -> {
                // Roots come up through the moss and hold you; what they take, the grove keeps.
                v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 25, 0, false, false));
                if ((t + phase) % 60 == 0) {
                    v.addEffect(new MobEffectInstance(ModEffects.STUNNED, 15, 0, false, false, true));
                    v.invulnerableTime = 0;
                    if (v.hurt(hit(owner), 2.5f)) owner.heal(5);
                    Fx.on(v, FxType.DOMAIN_ROOTS, 15);
                    v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.DOMAIN_ROOTS.get(), SoundSource.HOSTILE, 1.3f, 0.9f + v.getRandom().nextFloat() * 0.2f);
                }
            }
            case MAW_OF_THE_CHARNEL_PIT -> {
                // The floor is teeth: wherever you stand, a mouth opens under you.
                if ((t + phase) % 50 == 0) {
                    v.invulnerableTime = 0;
                    v.hurt(hit(owner), 4.5f);
                    v.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0, false, true));
                    Fx.on(v, FxType.DOMAIN_MAW, 1);
                    v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.DOMAIN_MAW.get(), SoundSource.HOSTILE, 1.4f, 0.85f + v.getRandom().nextFloat() * 0.2f);
                }
            }
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> {
                // She won't let go: everyone is drawn up the aisle to her, and held tighter the closer they come.
                Vec3 to = owner.position().subtract(v.position()).multiply(1, 0, 1);
                if (to.length() > 2.5) {
                    Vec3 pull = to.normalize().scale(0.06);
                    v.setDeltaMovement(v.getDeltaMovement().add(pull));
                    v.hurtMarked = true;
                }
                if ((t + phase) % 40 == 0) {
                    v.invulnerableTime = 0;
                    v.hurt(hit(owner), 3f);
                    v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false));
                    Fx.on(v, FxType.DOMAIN_EMBRACE, 1);
                    v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.DOMAIN_EMBRACE.get(), SoundSource.HOSTILE, 1.2f, 0.9f + v.getRandom().nextFloat() * 0.2f);
                }
            }
            case TIME_CELL_MOON_PALACE -> {
                // Every motion has to be drawn at 24 frames a second: move too fast and you're caught in a frame.
                if ((t + phase) % 10 == 0) {
                    Vec3 last = a.lastPos.put(v.getUUID(), v.position());
                    int next = a.nextHit.getOrDefault(v.getUUID(), 0);
                    if (last != null && t >= next && v.position().subtract(last).horizontalDistance() > 0.8) {
                        v.addEffect(new MobEffectInstance(ModEffects.STUNNED, 24, 0, false, false, true));
                        v.invulnerableTime = 0;
                        v.hurt(hit(owner), 4);
                        Fx.on(v, FxType.FRAME, 24);
                        v.level().playSound(null, v.getX(), v.getY(), v.getZ(), ModSounds.FRAME_FREEZE.get(), SoundSource.PLAYERS, 1.2f, 1f);
                        a.nextHit.put(v.getUUID(), t + 34);
                    }
                }
            }
        }
    }

    /** The caster inside their own domain: techniques come back twice as fast, plus the domain's own gift. */
    static void caster(Domains.Active a, ServerPlayer p, SorcererData d) {
        for (int i = 0; i < d.innateCd.length; i++) if (d.innateCd[i] > 0) d.innateCd[i]--;
        for (int i = 0; i < d.cooldowns.length; i++) if (d.cooldowns[i] > 0) d.cooldowns[i]--;
        switch (a.type) {
            case COFFIN_OF_THE_IRON_MOUNTAIN -> {
                p.clearFire();
                p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 40, 0, false, false));
            }
            case TIME_CELL_MOON_PALACE -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 1, false, false));
            case CHIMERA_SHADOW_GARDEN -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 40, 0, false, false));
            default -> {}
        }
    }

    /** A curse inside its own domain: what the domain gives it. */
    static void curseCaster(Domains.Active a, LivingEntity c) {
        if (c.tickCount % 20 != 0) return;
        switch (a.type) {
            case COFFIN_OF_THE_IRON_MOUNTAIN -> c.clearFire();
            case HORIZON_OF_THE_CAPTIVATING_SKANDHA -> c.heal(c.getMaxHealth() * 0.01f);   // the sea mends it
            case MAW_OF_THE_CHARNEL_PIT -> c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 40, 0, false, false));
            case CHAPEL_OF_THE_UNBROKEN_PROMISE -> c.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 40, 0, false, false));
            default -> {}
        }
    }

    /** Leaving the domain: lift the Void's hold at once. */
    static void release(LivingEntity e) {
        if (FROZEN.remove(e.getUUID()) != null) e.removeEffect(ModEffects.STUNNED);
        STRUCK.remove(e.getUUID());
    }

    static void tickFrozen() {
        if (FROZEN.size() > 256) FROZEN.clear();
        if (STRUCK.size() > 256) STRUCK.clear();
    }

    public static void prune(long now) {
        FROZEN.values().removeIf(t -> t < now - 200);
        STRUCK.values().removeIf(t -> t < now - 200);
    }

    static void clear() {
        FROZEN.clear();
        STRUCK.clear();
    }

    private DomainEffects() {}
}
