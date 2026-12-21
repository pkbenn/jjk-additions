package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.Aim;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.*;

/**
 * Reverse Cursed Technique: cursed energy multiplied by itself into positive energy, which heals. It isn't taught; it's
 * understood, once, at death's door (Grade 1 and up, below 20% health in a real fight, with 30% of your energy left).
 * After that, hold the key to channel it: wounds close at a steady rate for twice the energy, you move slowly and
 * can't cast while you do, and a stun breaks it. It can repair a domain-burnt technique three times as fast, but it
 * can't mend damage done to the soul. A Special Grade can put it out: aim at an ally to heal them, or at a curse,
 * which positive energy burns.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Rct {
    public static final int MIN_GRADE = 3;
    public static final float AWAKEN_HP = 0.2f, AWAKEN_CE = 0.3f, COST_PER_HP = 2f, BURNOUT_COST = 0.15f, OUTPUT_RANGE = 5;

    static final class State {
        ServerPlayer p;
        int ticks;
        LivingEntity target;
        float burnStore;
    }

    static final Map<UUID, State> ACTIVE = new HashMap<>();

    /** Health healed per second. */
    public static float rate(int grade, boolean sixEyes) {
        return 2 + Math.max(0, grade - MIN_GRADE) * 1.5f + (sixEyes ? 1 : 0);
    }

    public static boolean active(Entity e) {
        return ACTIVE.containsKey(e.getUUID());
    }

    public static boolean outputting(Entity e) {
        State s = ACTIVE.get(e.getUUID());
        return s != null && s.target != null;
    }

    public static void start(ServerPlayer p) {
        if (active(p) || p.isSpectator()) return;
        SorcererData d = Sorcery.data(p);
        if (d.restriction == Restriction.PHYSICAL) return;
        if (!d.rctAwakened) {
            Sorcery.bar(p, d.grade() < MIN_GRADE ? "Reverse Cursed Technique is beyond you (Grade 1)" : "You haven't grasped Reverse Cursed Technique yet...", ChatFormatting.GRAY);
            return;
        }
        if (p.level().dimension() == com.jacob.jjk.prison.PrisonRealm.DIM) return;
        if (Stun.isStunned(p)) {
            Sorcery.bar(p, "You're stunned", ChatFormatting.YELLOW);
            return;
        }
        if (com.jacob.jjk.domain.Domains.casting(p) || d.qteTechnique >= 0) return;
        if (d.energy < 5) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        State s = new State();
        s.p = p;
        ACTIVE.put(p.getUUID(), s);
        Fx.onDir(p, FxType.RCT, new Vec3(-1, 0, 0), 1);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.RCT_SELF);
        sound(p, ModSounds.RCT_START.get(), 1.2f, 1f);
        Sorcery.sync(p);
        com.jacob.jjk.domain.DomainSync.send(p);
    }

    public static void stop(ServerPlayer p, String why) {
        if (ACTIVE.remove(p.getUUID()) == null) return;
        Fx.onDir(p, FxType.RCT, new Vec3(-1, 0, 0), 0);
        Fx.on(p, FxType.CAST_ANIM, -1);
        if (why != null) Sorcery.bar(p, why, ChatFormatting.GRAY);
        Sorcery.sync(p);
        com.jacob.jjk.domain.DomainSync.send(p);
    }

    static boolean burns(ServerPlayer p, LivingEntity e) {
        return e instanceof CurseEntity c && !(c.isServant() && c.master() == p);
    }

    static LivingEntity aim(ServerPlayer p, SorcererData d) {
        if (d.grade() < Grades.SPECIAL) return null;
        return Aim.entity(p, OUTPUT_RANGE, 0.8, LivingEntity.class, e -> e != p && e.isAlive() && !e.isSpectator());
    }

    static void tick() {
        for (State s : new ArrayList<>(ACTIVE.values())) {
            ServerPlayer p = s.p;
            if (p.isRemoved() || !p.isAlive() || p.hasDisconnected()) {
                ACTIVE.remove(p.getUUID());
                continue;
            }
            if (Stun.isStunned(p)) {
                stop(p, "Your concentration broke");
                continue;
            }
            SorcererData d = Sorcery.data(p);
            s.ticks++;
            if (s.ticks % 10 == 1) {   // who it's pointed at
                LivingEntity t = aim(p, d);
                if (t != s.target) {
                    s.target = t;
                    Fx.onDir(p, FxType.RCT, new Vec3(t == null ? -1 : t.getId(), 0, 0), t != null && burns(p, t) ? 2 : 1);
                    Fx.on(p, FxType.CAST_ANIM, t == null ? AnimIds.RCT_SELF : AnimIds.RCT_OUT);
                }
            }
            if (s.target != null && (!s.target.isAlive() || s.target.distanceTo(p) > OUTPUT_RANGE + 2)) s.target = null;
            float mult = com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
            float amount = rate(d.grade(), d.sixEyes) / 20f;
            float cost = 0;
            if (s.target == null) {
                float heal = Math.min(amount, p.getMaxHealth() - p.getHealth());
                if (heal > 0) {
                    p.heal(heal);
                    cost += heal * COST_PER_HP * mult;
                }
                long now = p.level().getServer().overworld().getGameTime();
                if (d.burnoutUntil > now) {   // mending the burnt-out technique: two extra ticks of recovery every tick
                    d.burnoutUntil = Math.max(now, d.burnoutUntil - 2);
                    cost += BURNOUT_COST * mult;
                }
                if (p.hasEffect(ModEffects.BLEEDING)) p.removeEffect(ModEffects.BLEEDING);
            } else if (burns(p, s.target)) {
                s.burnStore += amount * 2;
                cost += amount * 2 * COST_PER_HP * 0.5f * mult;
                if (s.ticks % 5 == 0) {
                    s.target.invulnerableTime = 0;
                    s.target.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), s.burnStore);
                    s.burnStore = 0;
                    if (s.ticks % 20 == 0) sound(s.target, ModSounds.RCT_BURN.get(), 1f, 0.9f + p.getRandom().nextFloat() * 0.2f);
                }
            } else {
                float heal = Math.min(amount, s.target.getMaxHealth() - s.target.getHealth());
                if (heal > 0) {
                    s.target.heal(heal);
                    cost += heal * COST_PER_HP * mult;
                }
                if (s.target.hasEffect(ModEffects.BLEEDING)) s.target.removeEffect(ModEffects.BLEEDING);
            }
            if (d.energy < cost) {
                d.energy = 0;
                stop(p, "Your cursed energy ran dry");
                continue;
            }
            d.energy -= cost;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 1, false, false));
            if (s.ticks % 30 == 0) sound(p, ModSounds.RCT_HUM.get(), 0.6f, 1f);
            if (s.ticks % 10 == 0) Sorcery.sync(p);
        }
    }

    /** At death's door, with energy still in hand, it clicks. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getNewDamage() <= 0) return;
        SorcererData d = Sorcery.data(p);
        if (canAwaken(p, d, event.getSource().getEntity())) awaken(p, d);
    }

    public static boolean canAwaken(ServerPlayer p, SorcererData d, Entity attacker) {
        if (d.rctAwakened || d.restriction == Restriction.PHYSICAL || d.grade() < MIN_GRADE) return false;
        if (!p.isAlive() || p.getHealth() > p.getMaxHealth() * AWAKEN_HP) return false;
        if (attacker == null || attacker == p) return false;   // it has to be a real fight
        return d.energy >= d.maxEnergy() * AWAKEN_CE;
    }

    public static void awaken(ServerPlayer p, SorcererData d) {
        d.rctAwakened = true;
        p.heal(p.getMaxHealth() * 0.2f);
        Fx.on(p, FxType.RCT_AWAKEN);
        sound(p, ModSounds.RCT_AWAKEN.get(), 2f, 1f);
        Sorcery.title(p, Component.literal("AWAKENED").withStyle(ChatFormatting.GOLD),
                Component.literal("Reverse Cursed Technique - hold [H] to heal").withStyle(ChatFormatting.WHITE));
        Sorcery.addXp(p, d, 25);
        Sorcery.sync(p);
        com.jacob.jjk.domain.DomainSync.send(p);
    }

    static void sound(Entity at, net.minecraft.sounds.SoundEvent s, float vol, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        tick();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private Rct() {}
}
