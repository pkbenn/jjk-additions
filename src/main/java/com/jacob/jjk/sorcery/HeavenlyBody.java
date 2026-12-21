package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Everything Heavenly Restriction changes: stats, curse stealth, and the physical arts that replace techniques. */
public final class HeavenlyBody {
    /** Curses can't sense a body-restricted player (no cursed energy to feel) beyond this distance: basically touching. */
    public static final double CURSE_SENSE_RANGE = 1.5;
    /** ...and without cursed energy of their own, they can't see curses beyond this distance either. */
    public static final double SEE_CURSES_RANGE = 5;
    /** Leap Strike's crater. */
    public static final double CRATER_RADIUS = 2.2;
    /** True while a physical art deals its damage: the arts hurt curses fully even without a cursed tool. */
    public static boolean artHit;
    /** Unshackled: movement speed multiplier on top of everything else (2.5x). */
    public static final double UNSHACKLED_SPEED = 1.5;
    private static final ResourceLocation UNSHACKLED_SPEED_MOD = JJKMod.id("unshackled_speed"), UNSHACKLED_STEP_MOD = JJKMod.id("unshackled_step");

    private static final ResourceLocation SPEED = JJKMod.id("restriction_speed"), ATTACK_SPEED = JJKMod.id("restriction_attack_speed"),
            ARMOR = JJKMod.id("restriction_armor"), KNOCKBACK = JJKMod.id("restriction_knockback"), FALL = JJKMod.id("restriction_fall"),
            JUMP = JJKMod.id("restriction_jump"), STEP = JJKMod.id("restriction_step");

    // ---------------------------------------------------------------- the roll

    /** First join: 4% body restriction. (The cursed-energy restriction isn't rolled: it comes with Puppet Manipulation.)
     *  Restricted players never get the Six Eyes. */
    public static Restriction roll(net.minecraft.util.RandomSource random) {
        return random.nextFloat() < 0.04f ? Restriction.PHYSICAL : Restriction.NONE;
    }

    /** Puppet Manipulation and the Cursed Energy restriction are one package: give it with the technique, take it away
     *  when the technique changes to something else. (The body restriction is left alone.) */
    public static void bindToInnate(ServerPlayer p, SorcererData d) {
        if (d.innate == Innate.PUPPET_MANIPULATION && d.restriction != Restriction.CURSED) grant(p, d, Restriction.CURSED);
        else if (d.innate != Innate.PUPPET_MANIPULATION && d.restriction == Restriction.CURSED) grant(p, d, Restriction.NONE);
    }

    public static void grant(ServerPlayer p, SorcererData d, Restriction r) {
        d.restriction = r;
        if (r != Restriction.NONE) d.sixEyes = false;
        Sorcery.applyAttributes(p, d);
        d.energy = Math.min(d.energy, d.maxEnergy());
        if (r == Restriction.NONE) return;
        p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Restricted").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(r == Restriction.PHYSICAL ? "Zero cursed energy. Superhuman body." : "Frail body. Vast cursed energy.").withStyle(ChatFormatting.WHITE)));
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.RESTRICTION_GRANT.get(), SoundSource.PLAYERS, 1.2f, 1f);
        if (r == Restriction.PHYSICAL) {
            p.sendSystemMessage(Component.literal("You were born without cursed energy. Your keys are now physical arts: R Flash Step, G Crushing Blow, "
                    + "V Leap Strike (Grade 2), B Unshackled (Special Grade). Curses can't sense you until you're right next to them, but you can't see them beyond 5 blocks either.").withStyle(ChatFormatting.GOLD));
        } else {
            p.sendSystemMessage(Component.literal("Your body is frail, but your cursed energy reserve is 2.5x larger and refills twice as fast: enough to work puppets from a distance.").withStyle(ChatFormatting.GOLD));
        }
    }

    // ---------------------------------------------------------------- stats

    /** Adds the restriction's stat changes (called from Sorcery.applyAttributes). Grade 0..4. */
    public static void applyAttributes(ServerPlayer p, SorcererData d) {
        int g = d.grade();
        boolean body = d.restriction == Restriction.PHYSICAL, frail = d.restriction == Restriction.CURSED;
        set(p, Attributes.MOVEMENT_SPEED, SPEED, body ? 0.10 + 0.04 * g : frail ? -0.12 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(p, Attributes.ATTACK_SPEED, ATTACK_SPEED, body ? 0.4 + 0.2 * g : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.ARMOR, ARMOR, body ? 2 + g : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.KNOCKBACK_RESISTANCE, KNOCKBACK, body ? 0.1 * g : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.SAFE_FALL_DISTANCE, FALL, body ? 4 + 2 * g : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.JUMP_STRENGTH, JUMP, body ? 0.05 + 0.02 * g : 0, AttributeModifier.Operation.ADD_VALUE);
        set(p, Attributes.STEP_HEIGHT, STEP, body ? 0.5 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Extra melee damage on top of the normal grade/finger bonus. */
    public static double bonusDamage(SorcererData d) {
        return d.restriction == Restriction.PHYSICAL ? 2 + 1.5 * d.grade() : 0;
    }

    /** Extra max health on top of the normal grade/finger bonus (negative for the frail kind). */
    public static double bonusHealth(SorcererData d) {
        return d.restriction == Restriction.PHYSICAL ? 4 + 3 * d.grade() : d.restriction == Restriction.CURSED ? -6 : 0;
    }

    private static void set(ServerPlayer p, Holder<Attribute> attr, ResourceLocation id, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        inst.removeModifier(id);
        if (amount != 0) inst.addPermanentModifier(new AttributeModifier(id, amount, op));
    }

    // ---------------------------------------------------------------- curse stealth

    /** Used by curses' targeting: a body-restricted player gives off no cursed energy, so curses only notice them up close. */
    public static boolean visibleToCurse(Mob curse, LivingEntity target) {
        if (!(target instanceof Player p)) return true;
        SorcererData d = p.getData(ModAttachments.SORCERER);
        return d.restriction != Restriction.PHYSICAL || curse.distanceToSqr(p) <= CURSE_SENSE_RANGE * CURSE_SENSE_RANGE;
    }

    // ---------------------------------------------------------------- physical arts

    public static void use(ServerPlayer p, SorcererData d, int id) {
        PhysicalArt art = PhysicalArt.byId(id);
        if (art == null) return;
        if (d.grade() < art.minGrade) {
            Sorcery.bar(p, art.displayName + " requires " + Grades.NAMES[art.minGrade], ChatFormatting.GRAY);
            return;
        }
        int cd = d.cooldowns[id];
        if (cd > 0) {
            Sorcery.bar(p, String.format("%s ready in %.1fs", art.displayName, cd / 20f), ChatFormatting.GRAY);
            return;
        }
        d.cooldowns[id] = art.cooldown;
        switch (art) {
            case FLASH_STEP -> { if (com.jacob.jjk.armor.CursedArmor.canDash(p)) flashStep(p, d); else d.cooldowns[id] = 0; }
            case CRUSHING_BLOW -> {
                d.blowCharged = true;
                d.blowTimer = 100;
                Fx.on(p, FxType.CAST_ANIM, 4);
                Fx.on(p, FxType.CRUSH_CHARGE);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.CRUSH_CHARGE.get(), SoundSource.PLAYERS, 1f, 1f);
                Sorcery.bar(p, "Your next blow will crush.", ChatFormatting.GOLD);
            }
            case LEAP_STRIKE -> {
                if (!com.jacob.jjk.armor.CursedArmor.canDash(p)) { d.cooldowns[id] = 0; return; }
                Vec3 fwd = p.getLookAngle().multiply(1, 0, 1).normalize();
                p.setDeltaMovement(fwd.scale(1.3).add(0, 1.05, 0));
                p.hurtMarked = true;
                d.leaping = true;
                d.leapTicks = 0;
                Fx.on(p, FxType.CAST_ANIM, 6);
                Fx.on(p, FxType.LEAP_LAUNCH);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.LEAP_LAUNCH.get(), SoundSource.PLAYERS, 1.2f, 1f);
            }
            case UNSHACKLED -> {
                d.unshackledTicks = 200;
                Fx.on(p, FxType.CAST_ANIM, 8);
                Fx.on(p, FxType.UNSHACKLED_START);
                setUnshackled(p, true);
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 200, 0, false, false, true));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 200, 1, false, false, true));
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.UNSHACKLED.get(), SoundSource.PLAYERS, 1.4f, 1f);
                Sorcery.bar(p, "Unshackled.", ChatFormatting.GOLD);
            }
        }
        Sorcery.sync(p);
    }

    /** Dash up to 8 blocks the way you're facing, stopping short of walls, hitting everything you pass through. */
    public static Vec3 flashStep(ServerPlayer p, SorcererData d) {
        ServerLevel sl = p.serverLevel();
        Vec3 fwd = p.getLookAngle().multiply(1, 0, 1);
        if (fwd.lengthSqr() < 1e-4) fwd = Vec3.directionFromRotation(0, p.getYRot());
        fwd = fwd.normalize();
        Vec3 start = p.position();
        Vec3 mid = start.add(0, p.getBbHeight() * 0.5, 0);
        var clip = sl.clip(new ClipContext(mid, mid.add(fwd.scale(8)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double dist = clip.getType() == HitResult.Type.MISS ? 8 : Math.max(0, clip.getLocation().distanceTo(mid) - 0.6);
        Vec3 end = start.add(fwd.scale(dist));
        while (dist > 0 && !sl.noCollision(p, p.getBoundingBox().move(end.subtract(start)))) {
            dist -= 0.5;
            end = start.add(fwd.scale(Math.max(0, dist)));
        }
        Fx.on(p, FxType.CAST_ANIM, 3);
        sendWithEntity(p, FxType.FLASH_STEP, start, fwd, (float) dist);
        float dmg = 4 + 2 * d.grade();
        Set<UUID> hit = new HashSet<>();
        AABB path = new AABB(start, end).inflate(1.0, 1.0, 1.0).expandTowards(0, p.getBbHeight(), 0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, path, e -> e != p && e.isAlive())) {
            if (!hit.add(e.getUUID())) continue;
            artHit = true;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(sl.damageSources().playerAttack(p)), dmg);
            artHit = false;
            Fx.at(sl, FxType.CRUSH_HIT, e.position().add(0, e.getBbHeight() * 0.5, 0), fwd, 0);
        }
        p.teleportTo(end.x, end.y, end.z);
        p.fallDistance = 0;
        sl.playSound(null, end.x, end.y, end.z, com.jacob.jjk.registry.ModSounds.FLASH_STEP.get(), SoundSource.PLAYERS, 1.1f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        return end;
    }

    /** Crushing Blow and Unshackled change how hard melee hits land. Returns the new damage. */
    public static float onMeleeHit(ServerPlayer p, SorcererData d, LivingEntity target, float amount) {
        if (!d.blowCharged) return amount;
        d.blowCharged = false;
        Vec3 dir = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        target.setDeltaMovement(dir.scale(2.4).add(0, 0.6, 0));
        target.hurtMarked = true;
        ServerLevel sl = p.serverLevel();
        Fx.on(p, FxType.CAST_ANIM, 5);
        Fx.at(sl, FxType.CRUSH_HIT, target.position().add(0, target.getBbHeight() * 0.5, 0), dir, 0);
        com.jacob.jjk.world.Terrain.groundCrater(sl, target.position(), 1.4, 0.9, p, com.jacob.jjk.world.Terrain.SOFT);
        sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.CRUSH_HIT.get(), SoundSource.PLAYERS, 1.4f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        Sorcery.sync(p);
        return amount * 2.5f;
    }

    /** Server tick for restricted players. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.blowCharged) {
            if (--d.blowTimer <= 0) d.blowCharged = false;
            else if (p.tickCount % 10 == 0) Fx.on(p, FxType.CRUSH_CHARGE);
        }
        if (d.unshackledTicks > 0) {
            if (--d.unshackledTicks == 0) setUnshackled(p, false);
            if (p.tickCount % 3 == 0) Fx.on(p, FxType.UNSHACKLED_AURA);
            if (d.unshackledTicks % 16 == 0)   // a racing heartbeat, heard by you and anyone close
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.HEARTBEAT.get(), SoundSource.PLAYERS, 0.6f, 1.15f);
        }
        if (d.leaping) {
            d.leapTicks++;
            p.fallDistance = 0;
            if ((d.leapTicks > 4 && p.onGround()) || d.leapTicks > 80) {
                d.leaping = false;
                if (p.onGround()) leapSlam(p, d);
            }
        }
    }

    /** Unshackled's speed: a big temporary multiplier, plus step-up so you don't snag on single blocks at that speed. */
    public static void setUnshackled(ServerPlayer p, boolean on) {
        AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED), step = p.getAttribute(Attributes.STEP_HEIGHT);
        if (speed != null) {
            speed.removeModifier(UNSHACKLED_SPEED_MOD);
            if (on) speed.addTransientModifier(new AttributeModifier(UNSHACKLED_SPEED_MOD, UNSHACKLED_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (step != null) {
            step.removeModifier(UNSHACKLED_STEP_MOD);
            if (on) step.addTransientModifier(new AttributeModifier(UNSHACKLED_STEP_MOD, 0.5, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    /**
     * Leap Strike's crater: knocks out soft ground (dirt, grass, sand, gravel, stone...) in a small bowl, deeper in the
     * middle. Never touches hard blocks (ores, deepslate, obsidian...), anything with storage, or fluids, and does
     * goes through Terrain, so it heals and respects protection. Returns how many blocks were removed.
     */
    public static int crater(ServerLevel sl, BlockPos center, net.minecraft.world.entity.Entity p) {
        int removed = 0;
        int r = (int) Math.ceil(CRATER_RADIUS);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > CRATER_RADIUS) continue;
            int depth = d < 0.8 ? 2 : 1;
            for (int k = 0; k < depth; k++) {
                BlockPos bp = center.offset(dx, -k, dz);
                var st = sl.getBlockState(bp);
                if (st.isAir() || !st.getFluidState().isEmpty() || st.hasBlockEntity()) break;
                float hardness = st.getDestroySpeed(sl, bp);
                if (hardness < 0 || hardness > 2.0f) break;
                if (k == 0 && !sl.getBlockState(bp.above()).getCollisionShape(sl, bp.above()).isEmpty()) break; // don't dig under things
                if (!com.jacob.jjk.world.Terrain.breakAt(sl, bp, p, 2.0f, false)) break;   // heals, respects claims
                removed++;
            }
        }
        return removed;
    }

    /** Landing from Leap Strike: shockwave around you. */
    public static void leapSlam(ServerPlayer p, SorcererData d) {
        ServerLevel sl = p.serverLevel();
        float dmg = 8 + 2 * d.grade();
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.5, 1.5, 3.5), e -> e != p && e.isAlive())) {
            artHit = true;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(sl.damageSources().playerAttack(p)), dmg);
            artHit = false;
            Vec3 push = e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.9);
            e.setDeltaMovement(push.x, 0.55, push.z);
            e.hurtMarked = true;
        }
        Fx.on(p, FxType.CAST_ANIM, 7);
        Fx.on(p, FxType.LEAP_SLAM, 3.5f);  // sent first, so clients sample the ground before the crater replaces it
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, p.getBlockStateOn()), p.getX(), p.getY() + 0.1, p.getZ(), 40, 2, 0.1, 2, 0.2);
        crater(sl, BlockPos.containing(p.getX(), p.getY() - 0.5, p.getZ()), p);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.LEAP_SLAM.get(), SoundSource.PLAYERS, 1.6f, 1f);
    }

    /** An effect tied to the player (so clients can draw their afterimages) but at a given position and direction. */
    private static void sendWithEntity(ServerPlayer p, FxType type, Vec3 pos, Vec3 dir, float param) {
        var payload = new com.jacob.jjk.network.FxPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) dir.x, (float) dir.y, (float) dir.z, param, p.getId());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(p.serverLevel(), null, pos.x, pos.y, pos.z, 128, payload);
    }

    private HeavenlyBody() {}
}
