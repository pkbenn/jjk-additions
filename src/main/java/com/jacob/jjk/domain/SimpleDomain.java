package com.jacob.jjk.domain;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.innate.Aim;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Simple Domain, for techniques without a domain of their own. A small circle of your own around you: while it's up,
 * sure-hits can't find you, and anything hostile that steps inside it is cut down automatically. It costs cursed
 * energy every second (three times as much inside an enemy domain, which grinds it down), and you have to plant
 * your feet to hold it.
 */
public final class SimpleDomain {
    public static final double RADIUS = 2.6;
    public static final int MIN_GRADE = 2, COOLDOWN = 200, EMPTY_COOLDOWN = 400, COUNTER_GAP = 15;
    public static final float DRAIN = 2f, ERODE = 3f, MIN_START = 10f;

    static final class State {
        ServerPlayer p;
        int ticks;
        final Map<UUID, Integer> lastCut = new HashMap<>();
    }

    static final Map<UUID, State> ACTIVE = new HashMap<>();

    public static boolean active(LivingEntity e) {
        return ACTIVE.containsKey(e.getUUID());
    }

    static void toggle(ServerPlayer p, SorcererData d) {
        if (active(p)) {
            stop(p, COOLDOWN, "You let your Simple Domain fall");
            return;
        }
        if (d.grade() < MIN_GRADE) {
            Sorcery.bar(p, "Simple Domain needs " + Grades.NAMES[MIN_GRADE], ChatFormatting.GRAY);
            return;
        }
        long now = Domains.now(p);
        if (d.simpleReadyAt > now) {
            Sorcery.bar(p, String.format("Simple Domain ready in %.1fs", (d.simpleReadyAt - now) / 20f), ChatFormatting.GRAY);
            return;
        }
        if (d.energy < MIN_START) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        State s = new State();
        s.p = p;
        ACTIVE.put(p.getUUID(), s);
        com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.SIMPLE_DOMAIN);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SIMPLE_DOMAIN);
        Fx.on(p, FxType.SIMPLE_DOMAIN, 1);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SIMPLE_DOMAIN.get(), SoundSource.PLAYERS, 1.4f, 1f);
        Sorcery.bar(p, "Simple Domain", ChatFormatting.AQUA);
    }

    static void stop(ServerPlayer p, int cooldown, String why) {
        if (ACTIVE.remove(p.getUUID()) == null) return;
        Sorcery.data(p).simpleReadyAt = Domains.now(p) + cooldown;
        Fx.on(p, FxType.SIMPLE_DOMAIN, 0);
        Fx.on(p, FxType.CAST_ANIM, -1);
        if (why != null) Sorcery.bar(p, why, ChatFormatting.GRAY);
        DomainSync.send(p);
    }

    static boolean hostile(ServerPlayer p, LivingEntity e) {
        if (!Aim.valid(p, e)) return false;
        if (e instanceof CurseEntity c) return !(c.isServant() && c.master() == p);
        return e instanceof Enemy || e instanceof Player;
    }

    static void tick(MinecraftServer server) {
        for (State s : new ArrayList<>(ACTIVE.values())) {
            ServerPlayer p = s.p;
            if (p.isRemoved() || !p.isAlive() || p.hasDisconnected()) {
                ACTIVE.remove(p.getUUID());
                continue;
            }
            if (Stun.isStunned(p) && !DomainEffects.voidFrozen(p)) {
                stop(p, COOLDOWN, "Your Simple Domain broke");
                continue;
            }
            s.ticks++;
            SorcererData d = Sorcery.data(p);
            boolean eroding = Domains.holding(p) != null;
            d.energy -= (eroding ? DRAIN * ERODE : DRAIN) / 20f;
            if (d.energy <= 0) {
                d.energy = 0;
                stop(p, EMPTY_COOLDOWN, "Your Simple Domain gave out");
                continue;
            }
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 1, false, false));
            if (s.ticks % 4 != 0) continue;
            for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(RADIUS), e -> hostile(p, e) && e.distanceTo(p) <= RADIUS + 0.3)) {
                Integer last = s.lastCut.get(e.getUUID());
                if (last != null && s.ticks - last < COUNTER_GAP) continue;
                s.lastCut.put(e.getUUID(), s.ticks);
                Vec3 away = e.position().subtract(p.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
                e.invulnerableTime = 0;
                e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(p.damageSources().playerAttack(p)), 4 + d.grade());
                e.knockback(0.6, -away.x, -away.z);
                Fx.onDir(e, FxType.SIMPLE_CUT, away, 0);
                p.level().playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.SIMPLE_CUT.get(), SoundSource.PLAYERS, 1.2f, 0.9f + p.getRandom().nextFloat() * 0.2f);
            }
            if (s.ticks % 20 == 0) Sorcery.sync(p);
        }
    }

    static void clear() {
        ACTIVE.clear();
    }

    private SimpleDomain() {}
}
