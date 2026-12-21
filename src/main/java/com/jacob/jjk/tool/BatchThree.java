package com.jacob.jjk.tool;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.network.FxPayload;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.HeavenlyBody;
import com.jacob.jjk.sorcery.Qte;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Technique;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The third batch of cursed tools: Kashimo's Staff, Mei Mei's Battle Axe, the Black Rope and Kamutoke. Item classes
 * and their server logic live together here; ToolEvents forwards melee hits and server ticks.
 */
public final class BatchThree {

    // ================================================================ shared helpers

    private static void sound(ServerLevel sl, Vec3 at, SoundEvent s, float vol, float pitch) {
        sl.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    private static void hurt(ServerLevel sl, ServerPlayer p, LivingEntity e, float dmg) {
        ToolEvents.abilityHit = true;
        e.invulnerableTime = 0;
        e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg);
        ToolEvents.abilityHit = false;
    }

    /** What the player is aiming at within range, with a little aim assist. */
    static LivingEntity aimed(ServerPlayer p, double range, double assist) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), far = eye.add(look.scale(range));
        var bh = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 end = bh.getType() == HitResult.Type.MISS ? far : bh.getLocation();
        Vec3 reach = eye.add(look.scale(Math.min(range, end.distanceTo(eye) + 1.5)));
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(p.level(), p, eye, reach, p.getBoundingBox().expandTowards(reach.subtract(eye)).inflate(1.5),
                e -> e instanceof LivingEntity && e.isAlive() && e != p && !e.isSpectator(), (float) assist);
        return eh != null ? (LivingEntity) eh.getEntity() : null;
    }

    /** Where the player is looking on the ground (or at an entity's feet), within range. */
    static Vec3 aimPoint(ServerPlayer p, double range) {
        LivingEntity t = aimed(p, range, 0.5);
        if (t != null) return t.position();
        Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(range));
        var bh = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 hit = bh.getType() == HitResult.Type.MISS ? far : bh.getLocation();
        // drop to the ground below the point
        BlockPos.MutableBlockPos bp = BlockPos.containing(hit.x, hit.y + 0.5, hit.z).mutable();
        for (int i = 0; i < 24 && p.level().getBlockState(bp.below()).getCollisionShape(p.level(), bp.below()).isEmpty(); i++) bp.move(0, -1, 0);
        return new Vec3(hit.x, bp.getY(), hit.z);
    }

    private static boolean foe(ServerPlayer p, LivingEntity e) {
        return e != p && e.isAlive() && !(e instanceof Player) && !e.isSpectator();
    }

    // ================================================================ Kashimo's Staff

    /** Every hit stores static (up to 5). At full charge, right-click: Discharge, lightning that chains through enemies. */
    public static class KashimoStaff extends CursedToolItem {
        public static final int MAX_STACKS = 5, MAX_HOPS = 5, COOLDOWN = 40, DECAY_TICKS = 300;
        public static final double CHAIN_RANGE = 7, AIM_RANGE = 12;

        public KashimoStaff(Properties p) {
            super(p, 11, 1.4, "Grade 1", "Every hit builds static charge (5 stacks).", "Right-click at full charge: Discharge.",
                    "Lightning chains through up to 5 enemies", "and locks them up for a moment.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer sp) {
                SorcererData d = Sorcery.data(sp);
                if (d.staticCharge < MAX_STACKS) {
                    sp.displayClientMessage(Component.literal("Static " + d.staticCharge + "/" + MAX_STACKS + " - land more hits first.").withStyle(ChatFormatting.AQUA), true);
                    return InteractionResultHolder.fail(stack);
                }
                if (discharge(sp) == 0) {
                    sp.displayClientMessage(Component.literal("Nothing to discharge into.").withStyle(ChatFormatting.GRAY), true);
                    return InteractionResultHolder.fail(stack);
                }
                sp.getCooldowns().addCooldown(this, COOLDOWN);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** A staff hit: one more static stack. */
    static void staffHit(ServerPlayer p, LivingEntity target) {
        SorcererData d = Sorcery.data(p);
        d.staticCharge = Math.min(KashimoStaff.MAX_STACKS, d.staticCharge + 1);
        d.staticTick = p.level().getGameTime();
        Fx.on(p, FxType.STATIC_CHARGE, d.staticCharge);
        Fx.at(p.serverLevel(), FxType.STATIC_HIT, ToolEvents.center(target), target.position().subtract(p.position()).normalize(), d.staticCharge);
        sound(p.serverLevel(), target.position(), ModSounds.STATIC_BUILD.get(), 0.8f, 0.9f + d.staticCharge * 0.08f);
    }

    /** Discharge: the bolt leaps from the staff to the first enemy, then on to the nearest unstruck one, up to 5. */
    public static int discharge(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        LivingEntity first = aimed(p, KashimoStaff.AIM_RANGE, 1.0);
        if (first == null) {   // nothing under the crosshair: the closest enemy in front
            LivingEntity best = null;
            double bd = 8 * 8;
            Vec3 look = p.getLookAngle();
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8), e -> foe(p, e))) {
                Vec3 to = e.position().subtract(p.position());
                if (to.normalize().dot(look) < 0.3) continue;
                double dd = to.lengthSqr();
                if (dd < bd) { bd = dd; best = e; }
            }
            first = best;
        }
        if (first == null) return 0;
        List<LivingEntity> chain = new ArrayList<>();
        Set<UUID> hit = new HashSet<>();
        LivingEntity cur = first;
        while (cur != null && chain.size() < KashimoStaff.MAX_HOPS) {
            chain.add(cur);
            hit.add(cur.getUUID());
            LivingEntity next = null;
            double bd = KashimoStaff.CHAIN_RANGE * KashimoStaff.CHAIN_RANGE;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, cur.getBoundingBox().inflate(KashimoStaff.CHAIN_RANGE), e -> foe(p, e) && !hit.contains(e.getUUID()))) {
                double dd = e.distanceToSqr(cur);
                if (dd < bd) { bd = dd; next = e; }
            }
            cur = next;
        }
        SorcererData d = Sorcery.data(p);
        d.staticCharge = 0;
        Fx.on(p, FxType.STATIC_CHARGE, 0);
        Fx.on(p, FxType.CAST_ANIM, 25);
        Fx.on(p, FxType.DISCHARGE, chain.size());
        sound(sl, p.position(), ModSounds.DISCHARGE.get(), 1.4f, 1f);
        Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(1.2)).add(0, -0.2, 0);
        for (int i = 0; i < chain.size(); i++) {
            LivingEntity t = chain.get(i);
            Vec3 a = i == 0 ? from : ToolEvents.center(chain.get(i - 1));
            int hop = i;
            CurseTasks.later(sl, 1 + i * 2, () -> {   // the bolt visibly travels hop by hop
                if (!t.isAlive()) return;
                Vec3 b = ToolEvents.center(t);
                Fx.at(sl, FxType.BOLT, a, b.subtract(a), 0);
                hurt(sl, p, t, 9 - hop);
                if (hop == 0) com.jacob.jjk.sorcery.Stun.apply(t, 20, p);   // the full charge locks the first body up
                else t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 4));   // the rest are slowed by the current
                sound(sl, b, ModSounds.ARC_JUMP.get(), 1f, 0.9f + hop * 0.08f);
            });
        }
        return chain.size();
    }

    // ================================================================ Mei Mei's Battle Axe

    /** Hold right-click to wind up a spinning cleave; sneak + right-click to send crows (Bird Strike). */
    public static class MeiMeiAxe extends ChargedToolItem {
        public static final int MIN_CHARGE = 8, FULL_CHARGE = 30, CLEAVE_COOLDOWN = 30, CROW_COOLDOWN = 200;

        public MeiMeiAxe(Properties p) {
            super(p, 15, 0.8, "Grade 1", "Hold right-click: wind up, release to cleave", "everything around you.",
                    "Sneak + right-click: Bird Strike. Three crows", "dive at your target; the last one bursts.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown()) {
                if (player instanceof ServerPlayer sp) {
                    SorcererData d = Sorcery.data(sp);
                    if (sp.level().getGameTime() < d.crowsBackAt) {
                        sp.displayClientMessage(Component.literal("The crows haven't come back yet.").withStyle(ChatFormatting.GRAY), true);
                        return InteractionResultHolder.fail(stack);
                    }
                    if (!birdStrike(sp)) {
                        sp.displayClientMessage(Component.literal("Bird Strike: no target in sight.").withStyle(ChatFormatting.GRAY), true);
                        return InteractionResultHolder.fail(stack);
                    }
                    d.crowsBackAt = sp.level().getGameTime() + CROW_COOLDOWN;
                }
                return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
            }
            return super.use(level, player, hand);
        }

        @Override
        protected void onStart(Player p) {
            Fx.on(p, FxType.CAST_ANIM, 26);
            if (p.level() instanceof ServerLevel sl) sound(sl, p.position(), ModSounds.AXE_WINDUP.get(), 1f, 1f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            if (!(p instanceof ServerPlayer sp)) return;
            if (held < MIN_CHARGE) {
                Fx.on(sp, FxType.CAST_ANIM, -1);   // let go too early: stand back down
                return;
            }
            cleave(sp, held);
            sp.getCooldowns().addCooldown(this, CLEAVE_COOLDOWN);
        }
    }

    /** The spinning cleave. Returns how many were hit. */
    public static int cleave(ServerPlayer p, int held) {
        ServerLevel sl = p.serverLevel();
        float k = Mth.clamp((held - MeiMeiAxe.MIN_CHARGE) / (float) (MeiMeiAxe.FULL_CHARGE - MeiMeiAxe.MIN_CHARGE), 0, 1);
        double radius = 3.5 + 1.2 * k;
        float dmg = 8 + 8 * k;
        int n = 0;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius, 1.5, radius), e -> e != p && e.isAlive())) {
            if (e.distanceToSqr(p) > radius * radius) continue;
            ToolEvents.abilityHit = true;
            e.invulnerableTime = 0;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), dmg);
            ToolEvents.abilityHit = false;
            Vec3 push = e.position().subtract(p.position()).multiply(1, 0, 1);
            push = push.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : push.normalize();
            e.setDeltaMovement(push.scale(0.8 + 0.9 * k).add(0, 0.35 + 0.2 * k, 0));
            e.hurtMarked = true;
            n++;
        }
        Fx.on(p, FxType.CAST_ANIM, 27);
        Fx.on(p, FxType.AXE_CLEAVE, (float) radius + (k >= 1 ? 100 : 0));
        sound(sl, p.position(), ModSounds.AXE_CLEAVE.get(), 1.2f + 0.4f * k, 1.05f - 0.15f * k);
        return n;
    }

    /** Bird Strike: three crows. Two peck and peel away; the third dives and bursts. */
    public static boolean birdStrike(ServerPlayer p) {
        LivingEntity t = aimed(p, 24, 1.2);
        if (t == null) return false;
        ServerLevel sl = p.serverLevel();
        Fx.on(p, FxType.CAST_ANIM, 28);
        int[] arrive = {10, 15, 22};
        Vec3 shoulder = p.getEyePosition().add(0, -0.2, 0);
        for (int i = 0; i < 3; i++) {
            int idx = i;
            // client flies a crow from the shoulder to the (moving) target, arriving on this tick
            PacketDistributor.sendToPlayersNear(sl, null, shoulder.x, shoulder.y, shoulder.z, 96,
                    new FxPayload(FxType.CROW.ordinal(), shoulder.x, shoulder.y, shoulder.z, arrive[i], i, t.getId(), t.getId(), p.getId()));
            CurseTasks.later(sl, i * 3 + 1, () -> sound(sl, p.position(), ModSounds.CROW_CAW.get(), 1f, 0.9f + idx * 0.1f));
            CurseTasks.later(sl, arrive[i], () -> {
                if (!t.isAlive()) return;
                Vec3 c = ToolEvents.center(t);
                if (idx < 2) {
                    hurt(sl, p, t, 4);
                    Vec3 knock = t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.25);
                    t.setDeltaMovement(t.getDeltaMovement().add(knock.x, 0.1, knock.z));
                    t.hurtMarked = true;
                    sound(sl, c, ModSounds.CROW_PECK.get(), 1f, 1f);
                } else {
                    for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(2.5), e -> e != p && e.isAlive()))
                        hurt(sl, p, e, e == t ? 12 : 7);
                    Fx.at(sl, FxType.CROW_BURST, c, Vec3.ZERO, 0);
                    sound(sl, c, ModSounds.CROW_BURST.get(), 1.4f, 1f);
                }
            });
        }
        return true;
    }

    // ================================================================ Black Rope

    /** Unravels techniques: a 6-block lash that disrupts, and the Unravel QTE against a curse's wind-up. */
    public static class BlackRope extends CursedToolItem {
        public static final double LASH_RANGE = 6;
        public static final int LASH_COOLDOWN = 25, MIN_WINDUP = 8;

        public BlackRope(Properties p) {
            super(p, 8, 1.8, "Grade 1", "Hold it when a curse winds up an ability:", "left-click as the ring closes to Unravel it.",
                    "Right-click: lash (6 blocks). Disrupts", "techniques and curse abilities.");
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (hand != InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
            if (player instanceof ServerPlayer sp) {
                lash(sp);
                sp.getCooldowns().addCooldown(this, LASH_COOLDOWN);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** The lash: the rope snaps out; whatever it catches has its technique disrupted. Returns the target hit, or null. */
    public static LivingEntity lash(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        LivingEntity t = aimed(p, BlackRope.LASH_RANGE, 0.8);
        Vec3 hand = p.getEyePosition().add(0, -0.35, 0);
        Vec3 end = t != null ? ToolEvents.center(t) : hand.add(p.getLookAngle().scale(BlackRope.LASH_RANGE));
        PacketDistributor.sendToPlayersNear(sl, null, hand.x, hand.y, hand.z, 64,
                new FxPayload(FxType.ROPE_LASH.ordinal(), hand.x, hand.y, hand.z, (float) (end.x - hand.x), (float) (end.y - hand.y), (float) (end.z - hand.z), t != null ? 1 : 0, p.getId()));
        Fx.on(p, FxType.CAST_ANIM, 29);
        sound(sl, p.position(), ModSounds.ROPE_LASH.get(), 1f, 1f);
        if (t != null) {
            CurseTasks.later(sl, 3, () -> {
                if (!t.isAlive()) return;
                ToolEvents.abilityHit = true;
                t.invulnerableTime = 0;
                t.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), 4);
                ToolEvents.abilityHit = false;
                disrupt(sl, p, t, 30);
            });
        }
        return t;
    }

    /** Techniques come apart: curses lose their abilities for a while, a player's charging technique fizzles. */
    static void disrupt(ServerLevel sl, ServerPlayer p, LivingEntity t, int ticks) {
        if (t instanceof CurseEntity c) c.seal(ticks);
        else if (t instanceof ServerPlayer tp) {
            SorcererData d = Sorcery.data(tp);
            if (d.qteTechnique >= 0) {
                Technique tech = Technique.byId(d.qteTechnique);
                if (tech != null) Qte.fizzle(tp, d, tech);
            }
        }
        Fx.at(sl, FxType.UNRAVEL, ToolEvents.center(t), t.position().subtract(p.position()).normalize(), 0);
    }

    private record PendingUnravel(int curseId, long open, int ticks) {}

    private static final Map<UUID, PendingUnravel> UNRAVEL = new HashMap<>();

    /**
     * A curse is winding up an ability aimed at this player. If they hold the Black Rope, prompt them: a ring closes
     * as the ability is about to fire. Called by CurseEntity.telegraph.
     */
    public static void openUnravel(ServerPlayer p, CurseEntity c, int windupTicks) {
        if (windupTicks < BlackRope.MIN_WINDUP || !p.getMainHandItem().is(ModItems.BLACK_ROPE.get()) || p.distanceToSqr(c) > 24 * 24) return;
        long now = p.level().getGameTime();
        PendingUnravel cur = UNRAVEL.get(p.getUUID());
        if (cur != null && now <= cur.open + cur.ticks) return;
        UNRAVEL.put(p.getUUID(), new PendingUnravel(c.getId(), now, windupTicks));
        Vec3 at = ToolEvents.center(c);
        PacketDistributor.sendToPlayer(p, new FxPayload(FxType.UNRAVEL_PROMPT.ordinal(), at.x, at.y, at.z, 0, 0, 0, windupTicks, c.getId()));
    }

    /**
     * The player's answer. quality: 0 mistimed, 1 good (ability cancelled, 3s without abilities), 2 perfect (6s, and
     * the snapped technique backlashes on the curse). Returns whether it counted.
     */
    public static boolean unravel(ServerPlayer p, int curseId, int quality) {
        PendingUnravel u = UNRAVEL.remove(p.getUUID());
        ServerLevel sl = p.serverLevel();
        if (u == null || u.curseId != curseId || sl.getGameTime() > u.open + u.ticks || !p.getMainHandItem().is(ModItems.BLACK_ROPE.get())) return false;
        if (!(sl.getEntity(curseId) instanceof CurseEntity c) || !c.isAlive()) return false;
        if (quality <= 0) {
            sound(sl, p.position(), ModSounds.ROPE_MISS.get(), 0.9f, 1f);
            return false;
        }
        c.seal(quality >= 2 ? 120 : 60);
        if (quality >= 2) hurt(sl, p, c, 6);
        Vec3 at = ToolEvents.center(c);
        Fx.at(sl, FxType.UNRAVEL, at, at.subtract(p.getEyePosition()).normalize(), quality);
        Fx.on(p, FxType.CAST_ANIM, 32);
        sound(sl, at, ModSounds.UNRAVEL.get(), quality >= 2 ? 1.5f : 1.1f, quality >= 2 ? 1f : 1.1f);
        Sorcery.bar(p, quality >= 2 ? "Unraveled" : "Frayed", quality >= 2 ? ChatFormatting.DARK_RED : ChatFormatting.GRAY);
        return true;
    }

    // ================================================================ Kamutoke

    /**
     * Hold right-click to raise it: a storm gathers over where you look and the sky pulses three times. Release on the
     * third thunderclap for three full strikes; close for two; otherwise one weak one.
     */
    public static class Kamutoke extends ChargedToolItem {
        public static final int[] PULSES = {20, 35, 50};
        public static final int PERFECT_TOL = 2, GOOD_TOL = 5, MAX_HOLD = 70, COOLDOWN = 1200, FIZZLE_COOLDOWN = 40;
        public static final double RANGE = 30;

        public Kamutoke(Properties p) {
            super(p, 12, 1.2, "Special Grade", "Hold right-click: raise it. A storm gathers", "where you look, and the sky pulses three times.",
                    "Release on the third thunderclap for three", "full strikes. 60s cooldown.");
        }

        @Override
        protected void onStart(Player p) {
            Fx.on(p, FxType.CAST_ANIM, 30);
            if (p.level() instanceof ServerLevel sl) sound(sl, p.position(), ModSounds.STORM_GATHER.get(), 1.2f, 1f);
        }

        @Override
        protected void onRelease(Player p, int held) {
            if (p instanceof ServerPlayer sp) call(sp, held);
        }
    }

    /** Quality of a release: 2 perfect, 1 good, 0 weak, -1 fizzle (released before the first pulse). */
    public static int kamutokeQuality(int held) {
        if (held < Kamutoke.PULSES[0]) return -1;
        int d = Math.abs(held - Kamutoke.PULSES[2]);
        return d <= Kamutoke.PERFECT_TOL ? 2 : d <= Kamutoke.GOOD_TOL ? 1 : 0;
    }

    public static int lastKamutokeStrikes;

    /** Release: the lightning comes down. Returns the number of strikes. */
    public static int call(ServerPlayer p, int held) {
        ServerLevel sl = p.serverLevel();
        Item kam = ModItems.KAMUTOKE.get();
        int q = kamutokeQuality(held);
        if (q < 0) {
            Fx.on(p, FxType.CAST_ANIM, -1);
            Fx.on(p, FxType.KAMUTOKE_FIZZLE);
            sound(sl, p.position(), ModSounds.KAMUTOKE_FIZZLE.get(), 1f, 1f);
            p.getCooldowns().addCooldown(kam, Kamutoke.FIZZLE_COOLDOWN);
            lastKamutokeStrikes = 0;
            return 0;
        }
        Vec3 point = aimPoint(p, Kamutoke.RANGE);
        int strikes = q == 2 ? 3 : q == 1 ? 2 : 1;
        float dmg = q == 2 ? 16 : q == 1 ? 13 : 9;
        Fx.on(p, FxType.CAST_ANIM, 31);
        if (q == 2) Sorcery.bar(p, "Kamutoke", ChatFormatting.YELLOW);
        for (int i = 0; i < strikes; i++) {
            int idx = i;
            Vec3 at = i == 0 ? point : point.add((p.getRandom().nextDouble() - 0.5) * 3, 0, (p.getRandom().nextDouble() - 0.5) * 3);
            CurseTasks.later(sl, 2 + i * 5, () -> strike(sl, p, at, dmg, q == 2 && idx == strikes - 1, q));
        }
        p.getCooldowns().addCooldown(kam, Kamutoke.COOLDOWN);
        lastKamutokeStrikes = strikes;
        return strikes;
    }

    /** One lightning strike: damage falls off over 3.5 blocks; a perfect call's last strike leaves a crater. */
    static void strike(ServerLevel sl, ServerPlayer p, Vec3 at, float dmg, boolean crater, int q) {
        Fx.at(sl, FxType.KAMUTOKE_STRIKE, at, Vec3.ZERO, q + (crater ? 10 : 0));
        com.jacob.jjk.domain.Domains.impact(sl, at, 3.5, crater ? 60 : 40, p);
        sound(sl, at, ModSounds.KAMUTOKE_STRIKE.get(), 3f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(3.5, 4, 3.5), e -> e != p && e.isAlive())) {
            double d = e.position().distanceTo(at);
            if (d > 3.5) continue;
            hurt(sl, p, e, (float) (dmg * (1 - d / 5)));
            if (d <= 1.5) com.jacob.jjk.sorcery.Stun.apply(e, 30, p);   // a direct hit
            Vec3 push = e.position().subtract(at).multiply(1, 0, 1);
            push = push.lengthSqr() < 1e-4 ? new Vec3(0, 0, 0) : push.normalize().scale(0.6);
            e.setDeltaMovement(push.x, 0.5, push.z);
            e.hurtMarked = true;
        }
        if (crater) HeavenlyBody.crater(sl, BlockPos.containing(at.x, at.y - 0.5, at.z), p);
    }

    // ================================================================ hooks from ToolEvents

    /** Melee hits with the batch-three tools. */
    static void onMelee(ServerPlayer p, ItemStack held, LivingEntity target) {
        ServerLevel sl = p.serverLevel();
        if (held.is(ModItems.KASHIMO_STAFF.get())) {
            staffHit(p, target);
        } else if (held.is(ModItems.MEIMEI_AXE.get())) {
            Fx.at(sl, FxType.TOOL_SLASH, ToolEvents.center(target), target.position().subtract(p.position()).normalize(), 3);
            sound(sl, target.position(), ModSounds.AXE_HIT.get(), 1.1f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        } else if (held.is(ModItems.BLACK_ROPE.get())) {
            disrupt(sl, p, target, 20);
            sound(sl, target.position(), ModSounds.ROPE_LASH.get(), 0.7f, 1.2f);
        }
    }

    static void tick(net.minecraft.server.MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            SorcererData d = Sorcery.data(p);
            long now = p.level().getGameTime();
            if (d.staticCharge > 0 && now - d.staticTick > KashimoStaff.DECAY_TICKS) {   // static bleeds away when idle
                d.staticCharge = 0;
                Fx.on(p, FxType.STATIC_CHARGE, 0);
            }
            if (p.isUsingItem() && p.getUseItem().is(ModItems.KAMUTOKE.get()) && p.getTicksUsingItem() >= Kamutoke.MAX_HOLD)
                p.releaseUsingItem();   // held too long: the storm breaks on its own (one weak strike)
            if (p.isUsingItem() && p.getTicksUsingItem() % 20 == 10) {   // held stances: re-sent so anyone who just came into view sees them
                ItemStack use = p.getUseItem();
                int stance = use.is(ModItems.SPLIT_SOUL_KATANA.get()) ? 13 : use.is(ModItems.YUTA_KATANA.get()) ? 17
                        : use.is(ModItems.MEIMEI_AXE.get()) ? 26 : use.is(ModItems.KAMUTOKE.get()) ? 30 : -1;
                if (stance >= 0) Fx.on(p, FxType.STANCE_SYNC, stance);
            }
        }
        UNRAVEL.entrySet().removeIf(en -> server.overworld().getGameTime() > en.getValue().open + en.getValue().ticks + 40);
    }

    public static void clear() {
        UNRAVEL.clear();
    }

    private BatchThree() {}
}
