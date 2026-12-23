package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cursed Spirit Manipulation (Geto's technique). Beat a curse down, then take it in: it's compressed into a dark orb
 * and swallowed. Absorbed curses are kept and can be released to fight for you, and at Special Grade every lesser curse
 * held can be compressed together and fired as Maximum: Uzumaki.
 *
 * G: absorb the weakened curse you're looking at (or, looking at nothing, pick which stored curse to release).
 * V: tap for the release wheel (pick which curse comes out); hold for ten seconds to let every curse out at once.
 * B: call every released curse back; with none out, Maximum: Uzumaki.
 */
public final class SpiritManipulation {
    public static final float ABSORB_AT = 0.35f;
    public static final int ABSORB_TICKS = 16, UZUMAKI_MIN = 4;
    public static final double ABSORB_RANGE = 12, UZUMAKI_RANGE = 32, UZUMAKI_RADIUS = 2.5;

    /** Released curses, by master. */
    static final Map<UUID, List<CurseEntity>> OUT = new HashMap<>();

    /** How many curses can be held, by grade (Grade 4 .. Special Grade). */
    public static final int[] CAPACITY = {10, 15, 20, 25, 35};

    public static int capacity(int grade) {
        return CAPACITY[Math.max(0, Math.min(CAPACITY.length - 1, grade))];
    }

    public static int capacity(SorcererData d) {
        return capacity(d.grade());
    }

    /** Hold V this long (after the short tap window) to release everything at once. */
    public static int massTicks() {
        return com.jacob.jjk.config.CurseNumbers.ticks("charge.releaseAllSeconds");
    }

    public static int uzumakiTicks() {
        return com.jacob.jjk.config.CurseNumbers.ticks("charge.uzumakiSeconds");
    }

    /** Letting everything out at once costs this share of each curse's normal release cost. */
    public static final float MASS_COST = 0.5f;
    /** When each player started channelling a mass release (game time). */
    public static final Map<UUID, Long> CHARGING = new HashMap<>();
    /** A mass release is a rampage, not a standing army: for this long nothing drains, then they all sink back in. */
    public static int rampageTicks() {
        return com.jacob.jjk.config.CurseNumbers.ticks("charge.releaseAllLasts");
    }

    /** When each player's rampage ends (game time). */
    public static final Map<UUID, Long> RAMPAGE_UNTIL = new HashMap<>();

    public static int maxOut(SorcererData d) {
        return 1 + (d.grade() >= 2 ? 1 : 0) + (d.grade() >= Grades.SPECIAL ? 1 : 0);
    }

    static float releaseCost(CurseType t) {
        return 10 + t.grade * 10;
    }

    static float upkeep(CurseType t) {
        return 0.5f + t.grade * 0.6f;
    }

    public static CurseType type(String id) {
        return CurseType.byId(id);
    }

    public static int[] ordinals(SorcererData d) {
        int[] o = new int[d.spirits.size()];
        for (int i = 0; i < o.length; i++) {
            CurseType t = type(d.spirits.get(i));
            o[i] = t == null ? 0 : t.ordinal();
        }
        return o;
    }

    /** Filled in per player each sync from OUT (SorcererData can't see it). */
    public static int outCount(SorcererData d) {
        return d.spiritOutCache;
    }

    public static List<CurseEntity> out(ServerPlayer p) {
        return OUT.getOrDefault(p.getUUID(), List.of());
    }

    /** Test hook: count a curse that already serves this player as released. */
    public static void adopt(ServerPlayer p, CurseEntity c) {
        OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>()).add(c);
    }

    /** Could this curse be taken in by this sorcerer right now? Null if yes, otherwise why not. */
    public static String absorbProblem(ServerPlayer p, SorcererData d, CurseEntity c) {
        CurseType t = c.curseType();
        if (c.isServant()) return "That curse already serves someone";
        if (c instanceof com.jacob.jjk.curse.GorgerEntity g && !g.whole()) return "That's only a piece of one";   // JJK Additions
        if (!t.absorbable) return t.displayName + " can't be absorbed";
        if (t.grade > d.grade()) return t.displayName + " is too strong to take in (" + Grades.NAMES[t.grade] + ")";
        if (c.getHealth() > c.getMaxHealth() * ABSORB_AT) return "Weaken it first";
        if (d.spirits.size() >= capacity(d)) return "You can't hold any more curses";
        return null;
    }

    // ================================================================ keys

    public static void key(ServerPlayer p, SorcererData d, int id) {
        if (d.absorbing != null || d.uzumaki > 0 || charging(p)) return;
        switch (id) {
            case 1 -> {
                CurseEntity c = Aim.entity(p, ABSORB_RANGE, 1.0, CurseEntity.class, x -> !x.isServant());
                if (c != null) startAbsorb(p, d, c);
                else if (!d.spirits.isEmpty()) {
                    d.spiritSel = Math.floorMod(d.spiritSel + 1, d.spirits.size());
                    CurseType t = type(d.spirits.get(d.spiritSel));
                    Sorcery.bar(p, "Release: " + (t == null ? "?" : t.displayName) + "  (" + (d.spiritSel + 1) + "/" + d.spirits.size() + ")", ChatFormatting.DARK_PURPLE);
                } else Sorcery.bar(p, "You hold no curses. Beat one down and absorb it.", ChatFormatting.GRAY);
            }
            case 2 -> release(p, d);
            case 3 -> {
                if (!out(p).isEmpty()) recallAll(p, true);
                else uzumaki(p, d);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    // ================================================================ absorbing

    static void startAbsorb(ServerPlayer p, SorcererData d, CurseEntity c) {
        String why = absorbProblem(p, d, c);
        if (why != null) {
            Sorcery.bar(p, why, ChatFormatting.GRAY);
            return;
        }
        d.absorbing = c;
        d.absorbTicks = ABSORB_TICKS;
        Stun.apply(c, ABSORB_TICKS + 6, p);
        c.setNoAi(true);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_ABSORB);
        Fx.onDir(c, FxType.SPIRIT_ABSORB, p.getEyePosition().subtract(c.position()), ABSORB_TICKS);
        p.level().playSound(null, c.getX(), c.getY() + 1, c.getZ(), ModSounds.SPIRIT_ABSORB.get(), SoundSource.PLAYERS, 1.4f, 1f);
    }

    static void finishAbsorb(ServerPlayer p, SorcererData d) {
        var e = d.absorbing;
        d.absorbing = null;
        if (!(e instanceof CurseEntity c) || !c.isAlive() || c.distanceToSqr(p) > (ABSORB_RANGE + 4) * (ABSORB_RANGE + 4)) {
            if (e instanceof CurseEntity c2 && c2.isAlive()) c2.setNoAi(false);
            Sorcery.bar(p, "It slipped away", ChatFormatting.GRAY);
            return;
        }
        CurseType t = c.curseType();
        d.spirits.add(t.id);
        d.spiritSel = d.spirits.size() - 1;
        int gained = com.jacob.jjk.sorcery.JjkDamage.scaled(c, com.jacob.jjk.world.Respawns.xp(c, com.jacob.jjk.sorcery.Grades.killXp(t.xp)));   // the same rules as a kill
        c.discard();   // taken in whole: no corpse, no drops
        Sorcery.addXp(p, d, gained);   // it counts as an exorcism
        d.exorcised.merge(t.id, 1, Integer::sum);
        Fx.on(p, FxType.SPIRIT_SWALLOW);
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SPIRIT_SWALLOW.get(), SoundSource.PLAYERS, 1.2f, 1f);
        p.displayClientMessage(Component.literal("Absorbed " + t.displayName + ". It tastes like a rag soaked in vomit.  +" + gained + " XP")
                .withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    // ================================================================ releasing

    static void release(ServerPlayer p, SorcererData d) {
        if (d.spirits.isEmpty()) {
            Sorcery.bar(p, "You hold no curses", ChatFormatting.GRAY);
            return;
        }
        List<CurseEntity> out = OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        if (out.size() >= maxOut(d)) {
            Sorcery.bar(p, "You can only keep " + maxOut(d) + " out at once", ChatFormatting.GRAY);
            return;
        }
        d.spiritSel = Math.floorMod(d.spiritSel, d.spirits.size());
        CurseType t = type(d.spirits.get(d.spiritSel));
        if (t == null) {
            d.spirits.remove(d.spiritSel);
            return;
        }
        float cost = releaseCost(t) * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        if (!(p.level() instanceof ServerLevel sl)) return;
        CurseEntity c = ModEntities.<CurseEntity>type(t).create(sl);
        if (c == null) return;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        Vec3 at = p.position().add(look.scale(2.0 + t.width * 0.5));
        c.moveTo(at.x, at.y, at.z, p.getYRot(), 0);
        if (!sl.noCollision(c)) c.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        c.yHeadRot = c.yBodyRot = c.getYRot();
        c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        c.serve(p);
        sl.addFreshEntity(c);
        d.energy -= cost;
        d.spirits.remove(d.spiritSel);
        if (!d.spirits.isEmpty()) d.spiritSel = Math.floorMod(d.spiritSel, d.spirits.size());
        out.add(c);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_RELEASE);
        Fx.at(sl, FxType.SPIRIT_RELEASE, c.position(), look, c.getBbHeight());
        Fx.on(c, FxType.SPIRIT_EMERGE, 14);
        sl.playSound(null, at.x, at.y, at.z, ModSounds.SPIRIT_RELEASE.get(), SoundSource.PLAYERS, 1.4f, 1f);
    }

    /** The release wheel: let out one curse of this kind. */
    public static void releaseType(ServerPlayer p, int typeOrdinal) {
        SorcererData d = Sorcery.data(p);
        if (d.innate != com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION || d.absorbing != null || d.uzumaki > 0 || charging(p)) return;
        if (!Sorcery.canAct(p, d)) {
            Sorcery.bar(p, "You can't release a curse right now", ChatFormatting.GRAY);   // (stunned, mid-sign, and so on)
            return;
        }
        if (typeOrdinal < 0 || typeOrdinal >= CurseType.values().length) return;
        int i = d.spirits.indexOf(CurseType.values()[typeOrdinal].id);
        if (i < 0) return;
        d.spiritSel = i;
        release(p, d);
        Sorcery.sync(p);
    }

    public static boolean charging(ServerPlayer p) {
        return CHARGING.containsKey(p.getUUID());
    }

    /** Hold V: start (1), stop (0) or finish (2) channelling every curse out at once. */
    public static void mass(ServerPlayer p, int stage) {
        SorcererData d = Sorcery.data(p);
        long now = p.level().getGameTime();
        if (stage == 1) {
            if (d.innate != com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION || d.absorbing != null || d.uzumaki > 0 || !Sorcery.canAct(p, d)) return;
            if (d.spirits.isEmpty()) {
                Sorcery.bar(p, "You hold no curses", ChatFormatting.GRAY);
                return;
            }
            CHARGING.put(p.getUUID(), now);
            FIRE_WHEN_READY.remove(p.getUUID());
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, massTicks() + 40, 2, false, false));
            p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.UZUMAKI_CHARGE.get(), SoundSource.PLAYERS, 1.6f, 0.6f);
            Sorcery.bar(p, "Opening yourself up... (hold)", ChatFormatting.DARK_PURPLE);
            return;
        }
        Long start = CHARGING.get(p.getUUID());
        if (start == null) return;
        if (stage == 0) {
            stopCharging(p);
            return;
        }
        // the server keeps the time, not the client: a client that's early (or a server that's lagging) waits for it
        if (now - start < massTicks() - 10) {
            FIRE_WHEN_READY.add(p.getUUID());
            return;
        }
        stopCharging(p);
        if (!Sorcery.canAct(p, d)) return;
        releaseAll(p, d);
        Sorcery.sync(p);
    }

    static final java.util.Set<UUID> FIRE_WHEN_READY = new java.util.HashSet<>();

    static void stopCharging(ServerPlayer p) {
        CHARGING.remove(p.getUUID());
        FIRE_WHEN_READY.remove(p.getUUID());
        p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    /** While channelling: rifts keep tearing open on the ground around the sorcerer, bigger as the ten seconds run out. */
    static void chargeFx(ServerPlayer p, long elapsed) {
        if (elapsed % 8 != 0 || !(p.level() instanceof ServerLevel sl)) return;
        float f = Math.min(1f, elapsed / (float) massTicks());
        double ang = p.getRandom().nextDouble() * Math.PI * 2, r = 3.5 + p.getRandom().nextDouble() * (1.5 + f * 3);   // (kept out of the camera)
        Vec3 at = p.position().add(Math.cos(ang) * r, 0.05, Math.sin(ang) * r);
        Fx.at(sl, FxType.SPIRIT_RELEASE, at, new Vec3(Math.cos(ang), 0, Math.sin(ang)), 0.5f + f * 1.6f);
        if (elapsed % 40 == 0) sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SPIRIT_ABSORB.get(), SoundSource.PLAYERS, 0.6f + f, 0.5f + f * 0.4f);
    }

    /** Every held curse pours out around its master, as many as the cursed energy pays for (half price each). */
    public static int releaseAll(ServerPlayer p, SorcererData d) {
        if (!(p.level() instanceof ServerLevel sl) || d.spirits.isEmpty()) return 0;
        List<CurseEntity> out = OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        float mult = com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes) * MASS_COST;
        int n = 0, held = d.spirits.size();
        for (int i = d.spirits.size() - 1; i >= 0; i--) {
            CurseType t = type(d.spirits.get(i));
            if (t == null) {
                d.spirits.remove(i);
                continue;
            }
            float cost = releaseCost(t) * mult;
            if (d.energy < cost) continue;
            CurseEntity c = ModEntities.<CurseEntity>type(t).create(sl);
            if (c == null) continue;
            double ang = (n * 2.39996) + p.getRandom().nextDouble() * 0.3, r = 2.5 + Math.sqrt(n) * 1.3 + t.width * 0.5;   // a spiral, outward
            Vec3 at = p.position().add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
            c.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(ang) - 90, 0);
            if (!sl.noCollision(c)) c.moveTo(at.x, at.y + 1, at.z, c.getYRot(), 0);
            if (!sl.noCollision(c)) c.moveTo(p.getX(), p.getY(), p.getZ(), c.getYRot(), 0);
            c.yHeadRot = c.yBodyRot = c.getYRot();
            c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
            c.serve(p);
            sl.addFreshEntity(c);
            d.energy -= cost;
            d.spirits.remove(i);
            out.add(c);
            Fx.at(sl, FxType.SPIRIT_RELEASE, c.position(), c.position().subtract(p.position()).normalize(), c.getBbHeight());
            Fx.on(c, FxType.SPIRIT_EMERGE, 14);
            n++;
        }
        d.spiritSel = 0;
        if (n > 0) RAMPAGE_UNTIL.put(p.getUUID(), sl.getGameTime() + rampageTicks());
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SPIRIT_RELEASE);
        com.jacob.jjk.cine.Cinematics.impact(sl, p.position().add(0, 1, 0), Math.min(1f, 0.3f + n / 20f));
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SPIRIT_RELEASE.get(), SoundSource.PLAYERS, 3f, 0.6f);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.UZUMAKI_FIRE.get(), SoundSource.PLAYERS, 1.5f, 0.5f);
        String left = d.spirits.isEmpty() ? "" : "  (" + (held - n) + " stayed inside: not enough cursed energy)";
        Sorcery.bar(p, "Released " + n + " curses at once for " + rampageTicks() / 20 + "s" + left, ChatFormatting.DARK_PURPLE);
        return n;
    }

    /** Every released curse sinks back into its master. */
    public static void recallAll(ServerPlayer p, boolean fx) {
        RAMPAGE_UNTIL.remove(p.getUUID());
        List<CurseEntity> out = OUT.remove(p.getUUID());
        if (out == null) return;
        SorcererData d = Sorcery.data(p);
        for (CurseEntity c : out) {
            if (c.isAlive()) {
                d.spirits.add(c.curseType().id);
                if (fx && c.level() instanceof ServerLevel sl) Fx.onDir(c, FxType.SPIRIT_ABSORB, p.getEyePosition().subtract(c.position()), 8);
                c.discard();
            }
        }
        if (fx && !out.isEmpty()) p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.SPIRIT_ABSORB.get(), SoundSource.PLAYERS, 0.9f, 1.4f);
    }

    /** A released curse was destroyed: it's gone for good. */
    public static void onServantDied(CurseEntity c) {
        ServerPlayer p = c.master();
        if (p == null) return;
        List<CurseEntity> out = OUT.get(p.getUUID());
        if (out == null || !out.remove(c)) return;
        p.displayClientMessage(Component.literal("Your " + c.curseType().displayName + " was exorcised.").withStyle(ChatFormatting.DARK_RED), true);
    }

    // ================================================================ Maximum: Uzumaki

    static List<Integer> uzumakiFuel(SorcererData d) {
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < d.spirits.size(); i++) {
            CurseType t = type(d.spirits.get(i));
            if (t != null && t.grade < Grades.SPECIAL) idx.add(i);
        }
        return idx;
    }

    static void uzumaki(ServerPlayer p, SorcererData d) {
        if (d.grade() < Grades.SPECIAL) {
            Sorcery.bar(p, "Nothing out to recall. (Maximum: Uzumaki needs Special Grade)", ChatFormatting.GRAY);
            return;
        }
        if (uzumakiFuel(d).size() < UZUMAKI_MIN) {
            Sorcery.bar(p, "Maximum: Uzumaki needs " + UZUMAKI_MIN + " lesser curses to compress", ChatFormatting.GRAY);
            return;
        }
        float cost = 60 * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        d.energy -= cost;
        d.uzumaki = uzumakiTicks();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, uzumakiTicks() + 5, 3, false, false));
        Fx.on(p, FxType.CAST_ANIM, AnimIds.UZUMAKI);
        Fx.on(p, FxType.UZUMAKI_CHARGE, uzumakiTicks());
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.UZUMAKI_CHARGE.get(), SoundSource.PLAYERS, 2f, 1f);
        Sorcery.bar(p, "Maximum: Uzumaki", ChatFormatting.DARK_PURPLE);
    }

    /** Every lesser curse held is compressed into one spiral and fired. The more (and stronger) they were, the harder it hits. */
    public static List<LivingEntity> fireUzumaki(ServerPlayer p, SorcererData d) {
        List<Integer> fuel = uzumakiFuel(d);
        float power = 0;
        for (int i = fuel.size() - 1; i >= 0; i--) {
            CurseType t = type(d.spirits.get(fuel.get(i)));
            power += (t.grade + 1) * 5;
            d.spirits.remove((int) fuel.get(i));
        }
        d.spiritSel = 0;
        power = Math.max(20, Math.min(90, power));
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var clip = p.level().clip(new ClipContext(eye, eye.add(look.scale(UZUMAKI_RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = clip.getType() == HitResult.Type.MISS ? UZUMAKI_RANGE : clip.getLocation().distanceTo(eye);
        List<LivingEntity> hit = new ArrayList<>();
        AABB box = p.getBoundingBox().expandTowards(look.scale(len)).inflate(UZUMAKI_RADIUS + 1);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, e -> Aim.valid(p, e) && !(e instanceof CurseEntity c && c.master() == p))) {
            if (!e.getBoundingBox().inflate(UZUMAKI_RADIUS).clip(eye, eye.add(look.scale(len))).isPresent()) continue;
            if (e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), power)) {
                e.setDeltaMovement(e.getDeltaMovement().add(look.scale(1.4)).add(0, 0.3, 0));
                e.hurtMarked = true;
            }
            hit.add(e);
        }
        Fx.at((ServerLevel) p.level(), FxType.UZUMAKI_FIRE, eye.add(look.scale(0.8)).add(0, -0.3, 0), look.scale(len), power);
        if (clip.getType() == HitResult.Type.BLOCK) com.jacob.jjk.world.Terrain.crater((ServerLevel) p.level(), clip.getLocation(), 2 + power / 30.0, 1.5 + power / 60.0, p, com.jacob.jjk.world.Terrain.STONE);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), eye.add(look.scale(len)), UZUMAKI_RADIUS, power, p);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.UZUMAKI_FIRE);
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.UZUMAKI_FIRE.get(), SoundSource.PLAYERS, 3f, 1f);
        return hit;
    }

    // ================================================================ ticking

    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.absorbing != null) {
            if (!d.absorbing.isAlive()) {
                d.absorbing = null;
                Sorcery.bar(p, "It slipped away", ChatFormatting.GRAY);
            } else if (--d.absorbTicks <= 0) finishAbsorb(p, d);
        }
        if (d.uzumaki > 0 && --d.uzumaki == 0) fireUzumaki(p, d);
        Long start = CHARGING.get(p.getUUID());
        if (start != null) {
            long elapsed = p.level().getGameTime() - start;
            if (d.innate != com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION || !Sorcery.canAct(p, d) || elapsed > massTicks() + 200) {
                stopCharging(p);   // stunned, sealed, or the client never finished: drop it
            } else if (FIRE_WHEN_READY.contains(p.getUUID()) && elapsed >= massTicks() - 10) {
                mass(p, 2);
            } else chargeFx(p, elapsed);
        }
        List<CurseEntity> out = OUT.get(p.getUUID());
        d.spiritOutCache = out == null ? 0 : out.size();
        Long until = RAMPAGE_UNTIL.get(p.getUUID());
        if (until != null && (out == null || out.isEmpty())) RAMPAGE_UNTIL.remove(p.getUUID());
        else if (until != null && p.level().getGameTime() >= until) {   // the rampage is over
            RAMPAGE_UNTIL.remove(p.getUUID());
            recallAll(p, true);
            Sorcery.bar(p, "The procession ends: your curses sink back into you", ChatFormatting.DARK_PURPLE);
            return;
        }
        if (out == null || out.isEmpty()) return;
        out.removeIf(c -> c.isRemoved() || !c.isAlive());
        for (CurseEntity c : List.copyOf(out)) {   // wandered too far, or another dimension: back inside
            if (c.level() != p.level() || c.distanceToSqr(p) > 72 * 72) {
                out.remove(c);
                d.spirits.add(c.curseType().id);
                c.discard();
            }
        }
        if (p.level().getGameTime() % 20 == 0 && !out.isEmpty() && !RAMPAGE_UNTIL.containsKey(p.getUUID())) {   // (a rampage costs nothing to keep)
            float drain = 0;
            for (CurseEntity c : out) drain += upkeep(c.curseType());
            if (d.sixEyes) drain *= 0.5f;
            d.energy = Math.max(0, d.energy - drain);
            if (d.energy <= 0) {
                recallAll(p, true);
                Sorcery.bar(p, "Out of cursed energy: your curses sink back into you", ChatFormatting.BLUE);
            }
        }
    }

    public static void tickWorld(MinecraftServer server) {}

    public static void clear() {
        CHARGING.clear();
        FIRE_WHEN_READY.clear();
        RAMPAGE_UNTIL.clear();
        OUT.clear();
    }

    private SpiritManipulation() {}
}
