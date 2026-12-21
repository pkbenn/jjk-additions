package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.domain.Domains;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleSupplier;

/**
 * Idle Death Gamble (Hakari). Outside the domain, coarse cursed energy thrown hard:
 * G: Rough Energy, a gritty short-range blow that staggers.
 * V: Shutter Slam, metal shutters slam in on a target from both sides and pin them for a moment.
 * B: Ball Rush, a spray of steel balls fired in a spread.
 * Every hit builds Fever (0-100), which raises the odds of the next gamble.
 *
 * The domain (X) is the technique. Unlike every other domain it can be cast at any health, costs a third of the
 * energy and comes back in 30 seconds: it's a roll, and you keep pulling the lever. Inside, everyone watches the
 * reels. Three spins; on a spin, two matching reels make a "reach" (green, red, gold or rainbow, best odds last), and
 * the caster gets a moment to drop the ball into the slot (a timing QTE) to improve the odds. A full match is the
 * JACKPOT: the domain ends and for 75 seconds the caster's cursed energy never runs out and their body heals itself
 * faster than most things can hurt it. No jackpot: a little Fever is left over for the next try.
 */
public final class IdleDeathGamble {
    // ---------------------------------------------------------------- the moves
    public static final double ROUGH_RANGE = 3.8, SHUTTER_RANGE = 16, BALL_RANGE = 18, BALL_SPREAD = 13;
    public static final int BALLS = 9, SHUTTER_DELAY = 7;
    public static final float FEVER_MAX = 100, FEVER_ROUGH = 8, FEVER_SHUTTER = 12, FEVER_BALL = 3, FEVER_LEFTOVER = 25;

    // ---------------------------------------------------------------- the gamble
    public static final int SPINS = 3, SPIN = 80, REEL1 = 20, REEL2 = 40, RESOLVE = 66, JACKPOT_PAUSE = 30;
    public static final int JACKPOT_TICKS = 75 * 20;
    /** Reach colours: green, red, gold, rainbow. */
    public static final String[] COLOURS = {"GREEN", "RED", "GOLD", "RAINBOW"};
    static final float[] JACKPOT_GIVEN = {0.06f, 0.15f, 0.35f, 1f};
    static final float[] COLD_WEIGHTS = {60, 30, 9, 1}, HOT_WEIGHTS = {30, 40, 25, 5};
    static final float[] QTE_MULT = {0.5f, 1f, 1.3f};
    /** The dice (the self-test swaps them out). */
    public static DoubleSupplier rng = Math::random;

    static final class Game {
        float fever;
        int spin = -1, r1, r2, r3, colour = -1, answer = -1;
        boolean jackpot;
        int endIn = -1;
    }

    static final Map<UUID, Game> GAMES = new HashMap<>();

    // ================================================================ keys

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> rough(p, d);
            case 2 -> shutter(p, d);
            case 3 -> balls(p, d);
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void fever(ServerPlayer p, SorcererData d, float amount) {
        d.fever = Math.min(FEVER_MAX, d.fever + amount);
        d.feverAt = p.level().getGameTime();
    }

    public static boolean rough(ServerPlayer p, SorcererData d) {
        LivingEntity t = Aim.entity(p, ROUGH_RANGE, 0.6, LivingEntity.class, e -> true);
        if (t == null) {
            Sorcery.bar(p, "Nothing in reach", ChatFormatting.GRAY);
            return false;
        }
        if (!Tech.ready(p, d, 1, 10, 12, 0, "Rough Energy")) return false;
        Tech.anim(p, AnimIds.ROUGH_PUNCH);
        Vec3 dir = t.position().subtract(p.position()).multiply(1, 0, 1);
        dir = dir.lengthSqr() < 1e-4 ? p.getLookAngle() : dir.normalize();
        t.invulnerableTime = 0;
        if (t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 5 + d.grade())) {
            t.knockback(0.45, -dir.x, -dir.z);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 2, false, false));   // the grit staggers
            fever(p, d, FEVER_ROUGH);
        }
        Fx.at((ServerLevel) p.level(), FxType.ROUGH_HIT, t.getBoundingBox().getCenter(), dir, 1);
        sound(t, ModSounds.ROUGH_HIT.get(), 1.2f, 0.9f + p.getRandom().nextFloat() * 0.2f);
        return true;
    }

    public static boolean shutter(ServerPlayer p, SorcererData d) {
        LivingEntity t = Aim.entity(p, SHUTTER_RANGE, 1.0, LivingEntity.class, e -> true);
        if (t == null) {
            Sorcery.bar(p, "Nothing to shut in", ChatFormatting.GRAY);
            return false;
        }
        if (!Tech.ready(p, d, 2, 20, 100, 1, "Shutter Slam")) return false;
        Tech.anim(p, AnimIds.SHUTTER_CALL);
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 to = t.position().subtract(p.position()).multiply(1, 0, 1);
        Vec3 side = to.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : new Vec3(-to.z, 0, to.x).normalize();
        Fx.at(sl, FxType.SHUTTER, t.position(), side, Math.max(t.getBbWidth(), t.getBbHeight() * 0.5f) + 0.6f);
        int grade = d.grade();
        CurseTasks.later(sl, SHUTTER_DELAY, () -> {
            if (!t.isAlive() || t.level() != sl) return;
            t.invulnerableTime = 0;
            if (t.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 9 + grade * 1.5f)) {
                Stun.apply(t, 20, p);
                fever(p, Sorcery.data(p), FEVER_SHUTTER);
                Sorcery.sync(p);
            }
            sound(t, ModSounds.SHUTTER_SLAM.get(), 1.6f, 1f);
            Domains.impact(sl, t.getBoundingBox().getCenter(), 1.5, 12, p);
        });
        return true;
    }

    /** Returns how many balls found a body. */
    public static int balls(ServerPlayer p, SorcererData d) {
        if (!Tech.ready(p, d, 3, 18, 60, 0, "Ball Rush")) return -1;
        Tech.anim(p, AnimIds.BALL_RUSH);
        ServerLevel sl = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Vec3 up = Math.abs(look.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 right = look.cross(up).normalize(), upv = right.cross(look).normalize();
        float dmg = 1.8f + 0.35f * d.grade();
        int hits = 0;
        Set<Integer> wallHit = new HashSet<>();
        for (int i = 0; i < BALLS; i++) {
            // a fixed spread pattern (a ring of eight round one in the middle), so the hits are fair and readable
            double a = i == 0 ? 0 : (i - 1) * Math.PI * 2 / (BALLS - 1);
            double spread = i == 0 ? 0 : Math.toRadians(BALL_SPREAD) * (0.55 + 0.45 * ((i % 2) == 0 ? 1 : 0.6));
            Vec3 dir = look.add(right.scale(Math.cos(a) * Math.tan(spread))).add(upv.scale(Math.sin(a) * Math.tan(spread))).normalize();
            var clip = sl.clip(new ClipContext(eye, eye.add(dir.scale(BALL_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            double len = clip.getType() == HitResult.Type.MISS ? BALL_RANGE : clip.getLocation().distanceTo(eye);
            Vec3 end = eye.add(dir.scale(len));
            LivingEntity best = null;
            double bestT = len;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5), e -> Aim.valid(p, e))) {
                var box = e.getBoundingBox().inflate(0.25);
                var h = box.clip(eye, end);
                if (h.isPresent()) {
                    double tt = h.get().distanceTo(eye);
                    if (tt < bestT) {
                        bestT = tt;
                        best = e;
                    }
                }
            }
            if (best != null) {
                best.invulnerableTime = 0;
                if (best.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg)) {
                    hits++;
                    best.setDeltaMovement(best.getDeltaMovement().add(dir.scale(0.12)));
                    best.hurtMarked = true;
                }
            } else if (clip.getType() != HitResult.Type.MISS && wallHit.add(clip.getBlockPos().hashCode())) {
                Domains.impact(sl, clip.getLocation(), 1, 3, p);
            }
        }
        if (hits > 0) fever(p, d, FEVER_BALL * hits);
        Fx.at(sl, FxType.BALL_RUSH, eye.add(0, -0.25, 0), look, (float) BALL_RANGE);
        sound(p, ModSounds.BALL_RUSH.get(), 1.3f, 1f);
        return hits;
    }

    // ================================================================ every tick, per player

    public static void tick(ServerPlayer p, SorcererData d) {
        long now = p.level().getGameTime();
        if (d.fever > 0 && now - d.feverAt > 100) d.fever = Math.max(0, d.fever - 0.05f);   // cools off a point a second
        if (d.jackpotTicks > 0) {
            d.jackpotTicks--;
            d.energy = d.maxEnergy();   // it never runs out
            if (d.jackpotTicks % 10 == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1.5f);   // 3 health a second, without thinking
            if (p.hasEffect(ModEffects.BLEEDING)) p.removeEffect(ModEffects.BLEEDING);
            if (d.jackpotTicks % 10 == 0) Fx.on(p, FxType.JACKPOT_AURA, d.jackpotTicks);
            if (d.jackpotTicks % 20 == 0) Sorcery.sync(p);
            if (d.jackpotTicks == 0) {
                Sorcery.bar(p, "The jackpot runs dry.", ChatFormatting.GRAY);
                Sorcery.sync(p);
            }
        }
    }

    public static boolean jackpot(ServerPlayer p) {
        return Sorcery.data(p).jackpotTicks > 0;
    }

    // ================================================================ the domain

    /** Odds of a reach on a spin, for this much Fever. */
    public static float reachChance(float fever) {
        return 0.30f + 0.40f * Math.min(1, fever / FEVER_MAX);
    }

    /** Chance of a jackpot on a reach of this colour, after a QTE of this quality (-1 = never answered = 0). */
    public static float jackpotChance(int colour, int quality) {
        if (colour == 3) return 1f;   // rainbow: it's already decided
        return Math.min(1f, JACKPOT_GIVEN[colour] * QTE_MULT[Math.max(0, quality)]);
    }

    static int pickColour(float fever) {
        float f = Math.min(1, fever / FEVER_MAX), total = 0;
        float[] w = new float[4];
        for (int i = 0; i < 4; i++) total += w[i] = COLD_WEIGHTS[i] + (HOT_WEIGHTS[i] - COLD_WEIGHTS[i]) * f;
        double r = rng.getAsDouble() * total;
        for (int i = 0; i < 4; i++) if ((r -= w[i]) < 0) return i;
        return 0;
    }

    static int reel() {
        return 1 + (int) (rng.getAsDouble() * 7) % 7;
    }

    /** Any number but this one. */
    static int other(int n) {
        return 1 + (n - 1 + 1 + (int) (rng.getAsDouble() * 6) % 6) % 7;
    }

    /** Called by Domains every tick of an Idle Death Gamble once it has landed. Returns true to end the domain now. */
    public static boolean domainTick(Domains.Active a, ServerPlayer owner, List<ServerPlayer> watchers, Vec3 center) {
        SorcererData d = Sorcery.data(owner);
        Game g = GAMES.computeIfAbsent(owner.getUUID(), u -> {
            Game n = new Game();
            n.fever = d.fever;   // the Fever goes into the machine
            d.fever = 0;
            return n;
        });
        ServerLevel level = (ServerLevel) owner.level();
        if (g.endIn >= 0) {
            if (--g.endIn <= 0) return true;
            return false;
        }
        int local = a.age() - Domains.LANDING;
        int spin = local / SPIN, t = local % SPIN;
        if (spin >= SPINS) return false;
        if (t == 0) {   // a new spin: its script is decided now, the reels play it out
            g.spin = spin;
            g.answer = -1;
            g.r1 = reel();
            boolean reach = rng.getAsDouble() < reachChance(g.fever);
            g.colour = reach ? pickColour(g.fever) : -1;
            g.r2 = reach ? g.r1 : other(g.r1);
            for (ServerPlayer w : watchers) Fx.only(w, FxType.GAMBLE_REELS, center, new Vec3(g.r1, g.r2, g.colour), spin);
            sound(level, center, ModSounds.REEL_SPIN.get(), 2f, 1f);
        }
        if (t == REEL1 || t == REEL2) sound(level, center, ModSounds.REEL_STOP.get(), 1.6f, t == REEL1 ? 1f : 1.12f);
        if (t == REEL2 && g.colour >= 0) {
            sound(level, center, ModSounds.REACH.get(), 2f, 1f + g.colour * 0.05f);
            for (ServerPlayer w : watchers) Sorcery.bar(w, COLOURS[g.colour] + " REACH!", reachColour(g.colour));
            if (!(owner instanceof net.neoforged.neoforge.common.util.FakePlayer)) Fx.only(owner, FxType.GAMBLE_QTE, center, Vec3.ZERO, g.colour);
        }
        if (t == RESOLVE) {
            g.jackpot = g.colour >= 0 && rng.getAsDouble() < jackpotChance(g.colour, g.answer);
            g.r3 = g.jackpot ? g.r1 : other(g.r1);
            for (ServerPlayer w : watchers) Fx.only(w, FxType.GAMBLE_RESULT, center, new Vec3(g.r3, g.jackpot ? 1 : 0, spin), g.colour);
            if (g.jackpot) {
                sound(level, center, ModSounds.JACKPOT.get(), 3f, 1f);
                for (ServerPlayer w : watchers) Sorcery.title(w, Component.literal("JACKPOT").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal(w == owner ? "Your cursed energy is endless" : owner.getGameProfile().getName() + " hit the jackpot").withStyle(ChatFormatting.YELLOW));
                g.endIn = JACKPOT_PAUSE;
            } else {
                sound(level, center, ModSounds.REEL_STOP.get(), 1.6f, 0.8f);
                if (spin == SPINS - 1) sound(level, center, ModSounds.GAMBLE_MISS.get(), 2f, 1f);
            }
        }
        return false;
    }

    static ChatFormatting reachColour(int c) {
        return switch (c) {
            case 0 -> ChatFormatting.GREEN;
            case 1 -> ChatFormatting.RED;
            case 2 -> ChatFormatting.GOLD;
            default -> ChatFormatting.LIGHT_PURPLE;
        };
    }

    /** The caster's answer to a reach (0 missed the slot, 1 in, 2 dead centre). Only counts during a reach. */
    public static void answer(ServerPlayer p, int quality) {
        Game g = GAMES.get(p.getUUID());
        if (g == null || g.colour < 0 || g.answer >= 0) return;
        g.answer = Math.max(0, Math.min(2, quality));
        if (g.answer == 2) Sorcery.bar(p, "Right in the slot!", ChatFormatting.GOLD);
    }

    /** The domain has ended, whatever ended it. A jackpot pays out; a miss leaves a little Fever behind. */
    public static void domainEnd(UUID owner, ServerPlayer p) {
        Game g = GAMES.remove(owner);
        if (g == null || p == null) return;
        SorcererData d = Sorcery.data(p);
        if (g.jackpot) {
            d.jackpotTicks = JACKPOT_TICKS;
            d.energy = d.maxEnergy();
            ServerLevel sl = (ServerLevel) p.level();
            CurseTasks.later(sl, 2, () -> {   // after they're back in the world
                Fx.on(p, FxType.JACKPOT_BURST);
                Fx.on(p, FxType.CAST_ANIM, AnimIds.JACKPOT);
                sound(p, ModSounds.JACKPOT_PULSE.get(), 2f, 1f);
            });
        } else {
            d.fever = Math.max(d.fever, FEVER_LEFTOVER);
            Sorcery.bar(p, "No jackpot. The machine's still warm.", ChatFormatting.GRAY);
        }
        Sorcery.sync(p);
    }

    /** Did the gamble that just ran pay out? (Domains asks before burning the technique out.) */
    public static boolean paying(UUID owner) {
        Game g = GAMES.get(owner);
        return g != null && g.jackpot;
    }

    public static void clear() {
        GAMES.clear();
    }

    static void sound(net.minecraft.world.entity.Entity at, SoundEvent s, float vol, float pitch) {
        at.level().playSound(null, at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), s, SoundSource.PLAYERS, vol, pitch);
    }

    static void sound(ServerLevel l, Vec3 at, SoundEvent s, float vol, float pitch) {
        l.playSound(null, at.x, at.y + 1, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    private IdleDeathGamble() {}
}
