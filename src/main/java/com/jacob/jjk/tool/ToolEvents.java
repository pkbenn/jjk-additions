package com.jacob.jjk.tool;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.HeavenlyBody;
import com.jacob.jjk.sorcery.Qte;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Technique;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;

/** Server side of the cursed tools: what each one does when it hits, plus the right-click abilities. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class ToolEvents {
    /** True while a tool ability deals its own damage, so the per-hit bonuses don't stack on top. */
    static boolean abilityHit;   // package-visible: BatchThree sets it around its own ability hits

    // ---------------------------------------------------------------- helpers

    public static boolean isCursedTool(ItemStack stack) {
        return stack.getItem() instanceof CursedToolItem;
    }

    public static boolean wearingGlasses(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MAKI_GLASSES.get());
    }

    /** How much stronger than an ordinary person the wielder is: everything adding to melee damage beyond a plain hit with the Cloud. */
    public static double strength(Player p) {
        return Math.max(0, p.getAttributeValue(Attributes.ATTACK_DAMAGE) - PlayfulCloudItem.CLOUD_DAMAGE);
    }

    static Vec3 center(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    // ---------------------------------------------------------------- melee hits

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent event) {
        if (abilityHit || !event.getSource().is(DamageTypes.PLAYER_ATTACK)) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p) || event.getSource().getDirectEntity() != p) return;
        ItemStack held = p.getMainHandItem();
        LivingEntity target = event.getEntity();
        ServerLevel sl = p.serverLevel();
        Vec3 dir = target.position().subtract(p.position()).multiply(1, 0, 1).normalize();
        if (held.is(ModItems.SLAUGHTER_DEMON.get())) {
            if (target instanceof CurseEntity) {
                event.setAmount(event.getAmount() * 1.5f);
                bleed(target, p);
            }
            Fx.at(sl, FxType.TOOL_SLASH, center(target), dir, 0);
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.BLADE_SLASH.get(), SoundSource.PLAYERS, 1f, 1.05f + p.getRandom().nextFloat() * 0.15f);
        } else if (held.is(ModItems.INVERTED_SPEAR.get())) {
            nullify(target, p);
        } else if (held.is(ModItems.PLAYFUL_CLOUD.get())) {
            event.setAmount(event.getAmount() + (float) strength(p));
            Fx.at(sl, FxType.TOOL_SLASH, center(target), dir, 1);
        } else if (held.is(ModItems.SPLIT_SOUL_KATANA.get())) {
            soulCut(event, target, p);
        } else if (held.is(ModItems.DRAGON_BONE.get())) {
            SorcererData d = Sorcery.data(p);
            if (d.dragonCharge > 0) event.setAmount(event.getAmount() + dragonRelease(p, d, target));
        } else if (held.is(ModItems.YUTA_KATANA.get())) {
            SorcererData d = Sorcery.data(p);
            if (d.restriction != com.jacob.jjk.sorcery.Restriction.PHYSICAL && d.energy >= 4) {
                d.energy -= 4;
                event.setAmount(event.getAmount() + 5);
                Sorcery.sync(p);
                Fx.at(sl, FxType.TOOL_SLASH, center(target), dir, 2);
                sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.CRESCENT_HIT.get(), SoundSource.PLAYERS, 0.9f, 1.1f);
            }
            sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.BLADE_SLASH.get(), SoundSource.PLAYERS, 1f, 0.9f + p.getRandom().nextFloat() * 0.1f);
        } else if (held.is(ModItems.KASHIMO_STAFF.get()) || held.is(ModItems.MEIMEI_AXE.get()) || held.is(ModItems.BLACK_ROPE.get())) {
            BatchThree.onMelee(p, held, target);
        } else if (held.is(ModItems.NOBARA_HAMMER.get())) {
            Nails n = NAILS.get(target);
            if (n != null && n.owner == p) {
                int count = n.count;
                NAILS.remove(target);
                CurseTasks.later(sl, 8, () -> {
                    if (!target.isAlive()) return;
                    abilityHit = true;
                    target.invulnerableTime = 0;
                    target.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), 4f * count);
                    abilityHit = false;
                    Fx.at(sl, FxType.RESONANCE, center(target), Vec3.ZERO, count);
                    sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.RESONANCE_BEAT.get(), SoundSource.PLAYERS, 1f, 1f);
                });
            }
        }
    }

    // ================================================================ batch 2

    // ---------------------------------------------------------------- Split Soul Katana

    /** A soul cut: armor does nothing, and the curse can't regenerate for 10s. */
    private static void soulCut(LivingIncomingDamageEvent event, LivingEntity target, ServerPlayer p) {
        event.addReductionModifier(net.neoforged.neoforge.common.damagesource.DamageContainer.Reduction.ARMOR, (c, r) -> 0f);
        if (target instanceof CurseEntity c) c.soulWound(200);
        Fx.at(p.serverLevel(), FxType.SOUL_CUT, center(target), target.position().subtract(p.position()).normalize(), target.getBbHeight());
    }

    /** Quick Draw: a dash-cut through everything in a line. held = ticks in the stance; perfect if released as the ring closes. */
    public static int quickDraw(ServerPlayer p, int held) {
        ServerLevel sl = p.serverLevel();
        int ring = BatchTwoItems.SplitSoulKatana.RING_TICKS;
        int quality = Math.abs(held - ring) <= 1 ? 2 : held >= ring / 2 && held < ring * 2 ? 1 : 0;
        double reach = quality > 0 ? 6 : 3;
        float dmg = quality == 2 ? 28 : quality == 1 ? 16 : 10;
        Vec3 fwd = p.getLookAngle().multiply(1, 0, 1);
        if (fwd.lengthSqr() < 1e-4) fwd = Vec3.directionFromRotation(0, p.getYRot());
        fwd = fwd.normalize();
        Vec3 start = p.position(), mid = start.add(0, p.getBbHeight() * 0.5, 0);
        var clip = sl.clip(new net.minecraft.world.level.ClipContext(mid, mid.add(fwd.scale(reach)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        double dist = clip.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? reach : Math.max(0, clip.getLocation().distanceTo(mid) - 0.6);
        Vec3 end = start.add(fwd.scale(dist));
        while (dist > 0 && !sl.noCollision(p, p.getBoundingBox().move(end.subtract(start)))) {
            dist -= 0.5;
            end = start.add(fwd.scale(Math.max(0, dist)));
        }
        Fx.on(p, FxType.CAST_ANIM, 14);
        var payload = new com.jacob.jjk.network.FxPayload(FxType.QUICKDRAW.ordinal(), start.x, start.y, start.z, (float) fwd.x, (float) fwd.y, (float) fwd.z, (float) dist + quality * 100, p.getId());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(sl, null, start.x, start.y, start.z, 128, payload);
        int hits = 0;
        net.minecraft.world.phys.AABB path = new net.minecraft.world.phys.AABB(start, end).inflate(1.2, 0.5, 1.2).expandTowards(0, p.getBbHeight(), 0);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, path, e -> e != p && e.isAlive())) {
            e.invulnerableTime = 0;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), dmg);   // goes through onHit: soul cut (no armor, no regen)
            hits++;
        }
        p.teleportTo(end.x, end.y, end.z);
        p.fallDistance = 0;
        sl.playSound(null, end.x, end.y, end.z, com.jacob.jjk.registry.ModSounds.QUICKDRAW_DASH.get(), SoundSource.PLAYERS, 1f, 1f);
        sl.playSound(null, end.x, end.y, end.z, com.jacob.jjk.registry.ModSounds.QUICKDRAW_CUT.get(), SoundSource.PLAYERS, quality == 2 ? 1.5f : 1f, quality == 2 ? 1.05f : quality == 1 ? 0.95f : 0.85f);
        if (quality == 2) {
            Sorcery.bar(p, "Perfect draw", ChatFormatting.AQUA);
        }
        lastQuickDrawQuality = quality;
        return hits;
    }

    public static int lastQuickDrawQuality = -1;

    // ---------------------------------------------------------------- Chain of a Thousand Miles

    /** Throw the chain. Returns what it hooked: an entity, a block position, or nothing. */
    public static Object chainThrow(ServerPlayer p, boolean withSpear) {
        ServerLevel sl = p.serverLevel();
        double range = BatchTwoItems.Chain.RANGE;
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), far = eye.add(look.scale(range));
        var blockHit = sl.clip(new net.minecraft.world.level.ClipContext(eye, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        Vec3 blockEnd = blockHit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? far : blockHit.getLocation();
        // Aim assist: a fat hitbox, and a mob still counts if the ray clips the ground or a wall just short of it.
        Vec3 assistEnd = eye.add(look.scale(Math.min(range, blockEnd.distanceTo(eye) + 1.5)));
        var entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(sl, p, eye, assistEnd,
                p.getBoundingBox().expandTowards(assistEnd.subtract(eye)).inflate(1.5), e -> e instanceof LivingEntity && e.isAlive() && e != p, 0.7f);
        Fx.on(p, FxType.CAST_ANIM, 15);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.CHAIN_THROW.get(), SoundSource.PLAYERS, 1.2f, 1f);
        Vec3 hand = p.position().add(0, 1.3, 0);
        if (entityHit != null && entityHit.getEntity() instanceof LivingEntity t) {
            Vec3 tc = center(t);
            sendChain(p, hand, tc, withSpear ? 2 : 1);
            CurseTasks.later(sl, 3, () -> {
                if (!t.isAlive()) return;
                abilityHit = true;
                t.invulnerableTime = 0;
                t.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), withSpear ? 6 : 3);
                abilityHit = false;
                if (withSpear) nullify(t, p);
                sl.playSound(null, t.getX(), t.getY(), t.getZ(), com.jacob.jjk.registry.ModSounds.CHAIN_HOOK.get(), SoundSource.PLAYERS, 1.3f, 1f);
                sl.playSound(null, p.getX(), p.getY() + 1, p.getZ(), com.jacob.jjk.registry.ModSounds.REEL_RATTLE.get(), SoundSource.PLAYERS, 1f, 1f);
                reelMob(sl, p, t, 0);
            });
            return t;
        }
        sendChain(p, hand, blockEnd, 0);
        if (blockHit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            Vec3 target = blockHit.getLocation();
            CurseTasks.later(sl, 3, () -> {
                sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.CHAIN_GRAPPLE.get(), SoundSource.PLAYERS, 1.2f, 1f);
                sl.playSound(null, p.getX(), p.getY() + 1, p.getZ(), com.jacob.jjk.registry.ModSounds.REEL_RATTLE.get(), SoundSource.PLAYERS, 1f, 1.1f);
                reelSelf(sl, p, target, 0);
            });
            return blockHit.getBlockPos();
        }
        return null;
    }

    /** How many ticks the chain keeps reeling before it lets go. */
    public static final int REEL_TICKS = 18;

    /**
     * Reel a hooked mob in. The old single yank lost most of its speed to ground friction, so a mob 10+ blocks out
     * only slid a few blocks; this sets its velocity every tick (knockback resistance and its own AI can't fight it)
     * until it's in front of the thrower, then lets go.
     */
    static void reelMob(ServerLevel sl, ServerPlayer p, LivingEntity t, int tick) {
        if (!t.isAlive() || !p.isAlive() || t.level() != p.level()) return;
        Vec3 stop = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6 + t.getBbWidth() / 2));
        Vec3 to = stop.subtract(t.position());
        double d = to.length();
        if (d < 0.8 || tick >= REEL_TICKS) {
            t.setDeltaMovement(t.getDeltaMovement().scale(0.2));
            t.hurtMarked = true;
            return;
        }
        double speed = Math.min(1.9, 0.35 + d * 0.32);
        // a little lift so it clears the ground and small steps on the way in
        t.setDeltaMovement(to.normalize().scale(speed).add(0, t.onGround() ? 0.25 : 0.06, 0));
        t.hurtMarked = true;
        t.fallDistance = 0;
        if (t instanceof net.minecraft.world.entity.Mob m) {
            m.getNavigation().stop();
            if (m.isNoAi()) m.move(net.minecraft.world.entity.MoverType.SELF, t.getDeltaMovement());   // frozen mobs don't travel on their own
        }
        CurseTasks.later(sl, 1, () -> reelMob(sl, p, t, tick + 1));
    }

    /** Zip the thrower to the block the chain bit into, a pull every tick until they arrive. */
    static void reelSelf(ServerLevel sl, ServerPlayer p, Vec3 target, int tick) {
        if (!p.isAlive()) return;
        Vec3 to = target.subtract(p.position().add(0, 0.9, 0));
        double d = to.length();
        p.fallDistance = 0;
        Sorcery.data(p).noFallUntil = sl.getGameTime() + 60;
        if (d < 1.6 || tick >= REEL_TICKS || p.isShiftKeyDown() && tick > 2) {
            p.setDeltaMovement(p.getDeltaMovement().scale(0.4).add(0, 0.25, 0));
            p.hurtMarked = true;
            return;
        }
        p.setDeltaMovement(to.normalize().scale(Math.min(1.8, 0.4 + d * 0.3)).add(0, 0.08, 0));
        p.hurtMarked = true;
        CurseTasks.later(sl, 1, () -> reelSelf(sl, p, target, tick + 1));
    }

    private static void sendChain(ServerPlayer p, Vec3 from, Vec3 to, int kind) {
        Vec3 d = to.subtract(from);
        var payload = new com.jacob.jjk.network.FxPayload(FxType.CHAIN.ordinal(), from.x, from.y, from.z, (float) d.x, (float) d.y, (float) d.z, kind, p.getId());
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(p.serverLevel(), null, from.x, from.y, from.z, 128, payload);
    }

    @SubscribeEvent
    public static void onFall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && Sorcery.data(p).noFallUntil > p.level().getGameTime()) event.setCanceled(true);
    }

    // ---------------------------------------------------------------- Dragon-Bone

    @SubscribeEvent
    public static void onBlock(net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.getUseItem().is(ModItems.DRAGON_BONE.get()) || !event.getBlocked()) return;
        float absorbed = event.getOriginalBlockedDamage() * 0.7f;
        event.setBlockedDamage(absorbed);
        event.setShieldDamage(0);
        charge(p, absorbed);
        openParry(p, event.getDamageSource().getEntity() instanceof LivingEntity a ? a : null, absorbed);
    }

    // ---------------------------------------------------------------- Dragon-Bone perfect parry (QTE)

    /** How long (ticks) the server waits for the client's answer to a parry prompt. */
    public static final int PARRY_WINDOW = 20;

    /** A block landed: prompt the blocker to time a parry. One prompt at a time. */
    public static void openParry(ServerPlayer p, LivingEntity attacker, float absorbed) {
        SorcererData d = Sorcery.data(p);
        long now = p.level().getGameTime();
        if (d.parryOpen && now - d.parryTick <= PARRY_WINDOW) return;
        d.parryOpen = true;
        d.parryTick = now;
        d.parryAttacker = attacker == null ? -1 : attacker.getId();
        d.parryAmount = absorbed;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jacob.jjk.network.FxPayload(FxType.PARRY_PROMPT.ordinal(),
                p.getX(), p.getY(), p.getZ(), 0, 0, 0, d.parryAttacker, p.getId()));
    }

    /**
     * The client's answer to the parry prompt. quality: 0 = mistimed, 1 = good, 2 = perfect. A perfect parry stores the
     * blocked force a second time and staggers the attacker; a good one stores half again. Returns whether it counted.
     */
    public static boolean parry(ServerPlayer p, int attackerId, int quality) {
        SorcererData d = Sorcery.data(p);
        ServerLevel sl = p.serverLevel();
        if (!d.parryOpen || sl.getGameTime() - d.parryTick > PARRY_WINDOW || !p.getMainHandItem().is(ModItems.DRAGON_BONE.get())) return false;
        d.parryOpen = false;
        if (quality <= 0) {
            Fx.on(p, FxType.PARRY, 0);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.PARRY_MISS.get(), SoundSource.PLAYERS, 0.9f, 1f);
            return false;
        }
        charge(p, quality >= 2 ? d.parryAmount : d.parryAmount * 0.5f);
        if (d.parryAttacker >= 0 && attackerId == d.parryAttacker && sl.getEntity(attackerId) instanceof LivingEntity a && a.isAlive() && a.distanceTo(p) < 8) {
            Vec3 push = a.position().subtract(p.position()).multiply(1, 0, 1);
            push = push.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1) : push;
            a.setDeltaMovement(push.normalize().scale(quality >= 2 ? 1.3 : 0.6).add(0, quality >= 2 ? 0.4 : 0.2, 0));
            a.hurtMarked = true;
            if (quality >= 2) {  // stunned for two seconds
                com.jacob.jjk.sorcery.Stun.apply(a, 40, p);
            }
        }
        Fx.on(p, FxType.CAST_ANIM, 21);
        Fx.on(p, FxType.PARRY, quality);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), quality >= 2 ? com.jacob.jjk.registry.ModSounds.PARRY_PERFECT.get() : com.jacob.jjk.registry.ModSounds.PARRY_GOOD.get(), SoundSource.PLAYERS, quality >= 2 ? 1.4f : 1f, 1f);
        return true;
    }

    /** Store blocked force in the blade (capped). */
    public static void charge(ServerPlayer p, float amount) {
        SorcererData d = Sorcery.data(p);
        d.dragonCharge = Math.min(BatchTwoItems.DragonBone.MAX_CHARGE, d.dragonCharge + amount);
        d.dragonChargeTick = p.level().getGameTime();
        Fx.on(p, FxType.DRAGON_BLOCK, d.dragonCharge);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.DRAGON_GUARD.get(), SoundSource.PLAYERS, 1f, 0.9f + d.dragonCharge / 150f);
        Sorcery.sync(p);
    }

    /** Release everything stored: extra damage to the target, and a shockwave around it. Returns the extra damage. */
    public static float dragonRelease(ServerPlayer p, SorcererData d, LivingEntity target) {
        ServerLevel sl = p.serverLevel();
        float charge = d.dragonCharge;
        d.dragonCharge = 0;
        Fx.on(p, FxType.CAST_ANIM, 16);
        Vec3 dir = target.position().subtract(p.position()).normalize();
        Fx.at(sl, FxType.DRAGON_RELEASE, center(target), dir, charge);
        if (charge > 15) com.jacob.jjk.world.Terrain.groundCrater(sl, target.position(), 1.4 + Math.min(1.6, charge / 40.0), 1.0, p, com.jacob.jjk.world.Terrain.SOFT);
        sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.DRAGON_RELEASE.get(), SoundSource.PLAYERS, 0.8f + charge / 50f, 1.1f - charge / 200f);
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3), e -> e != p && e != target && e.isAlive())) {
            abilityHit = true;
            e.invulnerableTime = 0;
            e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), charge * 0.5f);
            abilityHit = false;
            Vec3 out = e.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(0.8 + charge / 60);
            e.setDeltaMovement(out.x, 0.4, out.z);
            e.hurtMarked = true;
        }
        target.setDeltaMovement(dir.multiply(1, 0, 1).normalize().scale(0.8 + charge / 40).add(0, 0.4, 0));
        target.hurtMarked = true;
        Sorcery.sync(p);
        return charge;
    }

    // ---------------------------------------------------------------- Yuta's Katana

    /** A flying slash of cursed energy. Longer charge = more damage and more energy. */
    public static boolean ceSlash(ServerPlayer p, int held) {
        int min = BatchTwoItems.YutaKatana.MIN_CHARGE, full = BatchTwoItems.YutaKatana.FULL_CHARGE;
        if (held < min) {
            Fx.on(p, FxType.CAST_ANIM, 18);
            return false;
        }
        SorcererData d = Sorcery.data(p);
        float k = Math.min(1f, (held - min) / (float) (full - min));
        float cost = 20 + 20 * k;
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            Fx.on(p, FxType.CAST_ANIM, 18);
            return false;
        }
        d.energy -= cost;
        Sorcery.sync(p);
        ServerLevel sl = p.serverLevel();
        float dmg = 10 + 12 * k;
        Vec3 start = p.getEyePosition().add(0, -0.3, 0), dir = p.getLookAngle();
        Fx.on(p, FxType.CAST_ANIM, 18);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.YUTA_SLASH.get(), SoundSource.PLAYERS, 1f + k * 0.5f, 1.1f - k * 0.15f);
        // travel up to 15 blocks at 1.25 blocks/tick, cutting through everything, stopping at walls
        double range = 15, speed = 1.25;
        var clip = sl.clip(new net.minecraft.world.level.ClipContext(start, start.add(dir.scale(range)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        double len = clip.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? range : clip.getLocation().distanceTo(start);
        Fx.at(sl, FxType.CE_CRESCENT, start, dir, (float) len + (k >= 1 ? 100 : 0));
        java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
        int steps = (int) Math.ceil(len / speed);
        for (int i = 0; i <= steps; i++) {
            double s = Math.min(len, i * speed);
            CurseTasks.later(sl, i + 1, () -> {
                Vec3 at = start.add(dir.scale(s));
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(1.6, 1.0, 1.6), e -> e != p && e.isAlive())) {
                    if (!hit.add(e.getUUID())) continue;
                    abilityHit = true;
                    e.invulnerableTime = 0;
                    e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg);
                    abilityHit = false;
                    Fx.at(sl, FxType.TOOL_SLASH, center(e), dir, 2);
                    sl.playSound(null, e.getX(), e.getY(), e.getZ(), com.jacob.jjk.registry.ModSounds.CRESCENT_HIT.get(), SoundSource.PLAYERS, 1.2f, 1f);
                }
            });
        }
        return true;
    }

    // ---------------------------------------------------------------- Nobara's Hammer & Nails

    private static final class Nails {
        final ServerPlayer owner;
        int count;
        long until;

        Nails(ServerPlayer owner) {
            this.owner = owner;
        }
    }

    private static final java.util.Map<LivingEntity, Nails> NAILS = new java.util.WeakHashMap<>();

    public static int nailsIn(LivingEntity e) {
        Nails n = NAILS.get(e);
        return n == null ? 0 : n.count;
    }

    /** Three nails in a small spread. Each sticks in whatever it hits (up to five per target). */
    public static int throwNails(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Fx.on(p, FxType.CAST_ANIM, 19);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.NAIL_THROW.get(), SoundSource.PLAYERS, 1f, 1f);
        int stuck = 0;
        Vec3 eye = p.getEyePosition();
        for (int i = -1; i <= 1; i++) {
            Vec3 dir = Vec3.directionFromRotation(p.getXRot(), p.getYRot() + i * 6);
            Vec3 far = eye.add(dir.scale(16));
            var bh = sl.clip(new net.minecraft.world.level.ClipContext(eye, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            Vec3 end = bh.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? far : bh.getLocation();
            var eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(sl, p, eye, end, p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1),
                    e -> e instanceof LivingEntity && e.isAlive() && e != p, 0.2f);
            if (eh != null) end = eh.getLocation();
            Fx.at(sl, FxType.NAIL_THROW, eye.add(0, -0.2, 0), dir, (float) end.distanceTo(eye));
            if (eh != null && eh.getEntity() instanceof LivingEntity t) {
                abilityHit = true;
                t.invulnerableTime = 0;
                t.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), 2);
                abilityHit = false;
                Nails n = NAILS.computeIfAbsent(t, k -> new Nails(p));
                n.count = Math.min(5, n.count + 1);
                sl.playSound(null, t.getX(), t.getY(), t.getZ(), com.jacob.jjk.registry.ModSounds.NAIL_STICK.get(), SoundSource.PLAYERS, 0.9f, 0.9f + n.count * 0.05f);
                n.until = sl.getGameTime() + 600;
                stuck++;
            }
        }
        return stuck;
    }

    /** Resonance: every target carrying this player's nails within 30 blocks takes the blow. Returns how many. */
    /** A Resonance in progress: the targets (with their nails) and which rhythm beats have been struck. */
    private static final class PendingResonance {
        final ServerPlayer owner;
        final java.util.List<LivingEntity> targets = new java.util.ArrayList<>();
        final java.util.List<Integer> counts = new java.util.ArrayList<>();
        final boolean[] done;
        final long start;
        int perfects;

        PendingResonance(ServerPlayer owner, int beats, long start) {
            this.owner = owner;
            this.done = new boolean[beats];
            this.start = start;
        }
    }

    private static final java.util.Map<java.util.UUID, PendingResonance> RESONANCE = new java.util.HashMap<>();
    /** Ticks before an unfinished rhythm is closed out (unstruck beats count as misses). */
    public static final int RESONANCE_TIMEOUT = 160;

    /**
     * Straw Doll: starts Resonance. Every target carrying this player's nails (within 30 blocks) is marked, and the
     * client gets a rhythm QTE with one beat per nail (3 to 6). Returns the number of targets, or -1 if one is already
     * in progress.
     */
    public static int resonance(ServerPlayer p) {
        if (RESONANCE.containsKey(p.getUUID())) return -1;
        ServerLevel sl = p.serverLevel();
        java.util.List<LivingEntity> ts = new java.util.ArrayList<>();
        java.util.List<Integer> cs = new java.util.ArrayList<>();
        int total = 0;
        for (var it = NAILS.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            LivingEntity t = en.getKey();
            Nails n = en.getValue();
            if (n.owner != p || !t.isAlive() || t.level() != sl || t.distanceTo(p) > 30) continue;
            ts.add(t);
            cs.add(n.count);
            total += n.count;
            it.remove();
        }
        if (ts.isEmpty()) return 0;
        PendingResonance r = new PendingResonance(p, Math.max(3, Math.min(6, total)), sl.getGameTime());
        r.targets.addAll(ts);
        r.counts.addAll(cs);
        RESONANCE.put(p.getUUID(), r);
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jacob.jjk.network.FxPayload(FxType.RESONANCE_QTE.ordinal(),
                p.getX(), p.getY(), p.getZ(), 0, 0, 0, r.done.length, p.getId()));
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.RESONANCE_START.get(), SoundSource.PLAYERS, 1f, 1f);
        return ts.size();
    }

    /** Beats in this player's current Resonance (0 if none). */
    public static int resonanceBeats(ServerPlayer p) {
        PendingResonance r = RESONANCE.get(p.getUUID());
        return r == null ? 0 : r.done.length;
    }

    /**
     * One rhythm beat struck. quality: 0 = miss, 1 = good, 2 = perfect. Each beat sends its share of the blow through
     * every nail right away (perfect 1.6x, good 1x, miss 0.35x). A flawless run adds a finisher worth a quarter more.
     */
    public static void resonanceBeat(ServerPlayer p, int beat, int quality) {
        PendingResonance r = RESONANCE.get(p.getUUID());
        if (r == null || beat < 0 || beat >= r.done.length || r.done[beat]) return;
        r.done[beat] = true;
        if (quality >= 2) r.perfects++;
        ServerLevel sl = p.serverLevel();
        float mult = quality >= 2 ? 1.6f : quality == 1 ? 1f : 0.35f;
        for (int i = 0; i < r.targets.size(); i++) {
            LivingEntity t = r.targets.get(i);
            if (!t.isAlive() || t.level() != sl) continue;
            int nails = r.counts.get(i);
            hurtResonance(sl, p, t, (3 + 3f * nails) / r.done.length * mult);
            Fx.at(sl, FxType.RESONANCE, center(t), Vec3.ZERO, Math.min(quality, 2) * 100 + nails);
            sl.playSound(null, t.getX(), t.getY(), t.getZ(), quality > 0 ? com.jacob.jjk.registry.ModSounds.RESONANCE_BEAT.get() : com.jacob.jjk.registry.ModSounds.RESONANCE_MISS.get(), SoundSource.PLAYERS, quality >= 2 ? 1.3f : quality == 1 ? 1f : 0.7f, 0.92f + beat * 0.05f);
        }
        Fx.on(p, FxType.CAST_ANIM, beat % 2 == 0 ? 22 : 23);   // alternate hammer blows on the doll
        boolean all = true;
        for (boolean b : r.done) all &= b;
        if (all) finishResonance(r);
    }

    private static void hurtResonance(ServerLevel sl, ServerPlayer p, LivingEntity t, float dmg) {
        abilityHit = true;
        t.invulnerableTime = 0;
        t.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)), dmg);
        abilityHit = false;
    }

    private static void finishResonance(PendingResonance r) {
        RESONANCE.remove(r.owner.getUUID());
        if (r.perfects < r.done.length) return;
        Fx.on(r.owner, FxType.CAST_ANIM, 24);
        CurseTasks.later(r.owner.serverLevel(), 4, () -> finisherBlow(r));   // lands as the overhead slam comes down
    }

    private static void finisherBlow(PendingResonance r) {
        ServerLevel sl = r.owner.serverLevel();  // flawless: the finisher
        for (int i = 0; i < r.targets.size(); i++) {
            LivingEntity t = r.targets.get(i);
            if (!t.isAlive() || t.level() != sl) continue;
            int nails = r.counts.get(i);
            hurtResonance(sl, r.owner, t, (3 + 3f * nails) * 0.25f);
            Fx.at(sl, FxType.RESONANCE, center(t), Vec3.ZERO, 300 + nails);
            sl.playSound(null, t.getX(), t.getY(), t.getZ(), com.jacob.jjk.registry.ModSounds.RESONANCE_FINISHER.get(), SoundSource.PLAYERS, 1.6f, 1f);
        }
    }

    // ---------------------------------------------------------------- Slaughter Demon: cursed bleed

    /** Slaughter Demon's cuts on a curse keep bleeding (the Bleeding effect: 1 a second for 5s, credited to the wielder). */
    public static void bleed(LivingEntity target, ServerPlayer source) {
        com.jacob.jjk.registry.ModEffects.bleed(target, source);
    }

    public static boolean isBleeding(LivingEntity e) {
        return e.hasEffect(com.jacob.jjk.registry.ModEffects.BLEEDING);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        BatchThree.tick(event.getServer());
        NAILS.entrySet().removeIf(en -> !en.getKey().isAlive() || en.getValue().until < now);
        for (PendingResonance r : new java.util.ArrayList<>(RESONANCE.values())) {  // close out abandoned rhythms
            if (r.owner.isRemoved()) RESONANCE.remove(r.owner.getUUID());
            else if (r.owner.level().getGameTime() - r.start > RESONANCE_TIMEOUT)
                for (int b = 0; b < r.done.length; b++) if (!r.done[b]) resonanceBeat(r.owner, b, 0);
        }
        if (now % 15 == 0) NAILS.forEach((t, n) -> Fx.on(t, FxType.NAIL_MARK, n.count));
        if (now % 6 == 0) {
            for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
                SorcererData d = Sorcery.data(p);
                if (d.dragonCharge <= 0) continue;
                if (p.level().getGameTime() - d.dragonChargeTick > 400) {  // the stored force fades after 20s
                    d.dragonCharge = 0;
                    Sorcery.sync(p);
                } else if (p.getMainHandItem().is(ModItems.DRAGON_BONE.get())) {
                    Fx.on(p, FxType.DRAGON_CHARGED, d.dragonCharge);
                }
            }
        }
    }

    // ---------------------------------------------------------------- Inverted Spear of Heaven: nullification

    /** Cuts whatever technique the target has going: seals a curse's abilities, or breaks a sorcerer's cast. */
    public static void nullify(LivingEntity target, ServerPlayer source) {
        ServerLevel sl = source.serverLevel();
        boolean cut = false;
        if (target instanceof CurseEntity c) {
            c.seal(120);
            cut = true;
        } else if (target instanceof ServerPlayer tp) {
            SorcererData d = Sorcery.data(tp);
            if (d.qteTechnique >= 0) {
                Technique t = Technique.byId(d.qteTechnique);
                if (t != null) Qte.fizzle(tp, d, t);
                cut = true;
            }
            if (d.fistCharged || d.blowCharged || d.unshackledTicks > 0) cut = true;
            d.fistCharged = false;
            d.blowCharged = false;
            if (d.unshackledTicks > 0) {
                d.unshackledTicks = 0;
                HeavenlyBody.setUnshackled(tp, false);
            }
            if (cut) {
                Sorcery.bar(tp, "Your technique was severed.", ChatFormatting.DARK_RED);
                Sorcery.sync(tp);
            }
        }
        Fx.at(sl, FxType.NULLIFY, center(target), target.position().subtract(source.position()).normalize(), cut ? 1 : 0);
        if (cut) sl.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.NULLIFY.get(), SoundSource.PLAYERS, 1.2f, 1f);
    }

    // ---------------------------------------------------------------- Playful Cloud: whirlwind

    public static final double WHIRL_RADIUS = 3.4;

    public static void whirlwind(ServerPlayer p) {
        ServerLevel sl = p.serverLevel();
        Fx.on(p, FxType.CAST_ANIM, 9);
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.STAFF_SPIN.get(), SoundSource.PLAYERS, 1f, 1f);
        for (int k = 0; k < 5; k++) {
            int kk = k;
            CurseTasks.later(sl, 1 + k * 3, () -> {
                if (!p.isAlive() || !p.getMainHandItem().is(ModItems.PLAYFUL_CLOUD.get())) return;
                Fx.on(p, FxType.CLOUD_SPIN, (float) WHIRL_RADIUS);
                sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.STAFF_WHOOSH.get(), SoundSource.PLAYERS, 0.9f, 0.9f + kk * 0.06f);
                float dmg = (float) (2 + strength(p) * 0.5);
                for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(WHIRL_RADIUS, 1, WHIRL_RADIUS), e -> e != p && e.isAlive())) {
                    if (e.distanceToSqr(p) > WHIRL_RADIUS * WHIRL_RADIUS) continue;
                    abilityHit = true;
                    e.invulnerableTime = 0;
                    e.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), dmg);
                    abilityHit = false;
                    Vec3 out = e.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.35);
                    e.push(out.x, 0.12, out.z);
                    e.hurtMarked = true;
                }
            });
        }
    }

    // ---------------------------------------------------------------- Nanami's blade: Ratio

    /** quality: 0 = missed the point (plain hit), 1 = close (1.8x), 2 = exactly 7:3 (3x). */
    private static final java.util.Map<java.util.UUID, Integer> RATIO_TARGET = new java.util.HashMap<>();

    /** Lining up a 7:3 strike (the Ratio screen is open). */
    public static boolean aimingRatio(java.util.UUID player) {
        return RATIO_TARGET.containsKey(player);
    }

    /** The Ratio QTE opened (or was cancelled) on the client: show everyone the raised blade and the 7:3 lines. */
    public static void ratioAim(ServerPlayer p, int targetId) {
        if (!p.getMainHandItem().is(ModItems.NANAMI_BLADE.get())) return;
        ServerLevel sl = p.serverLevel();
        Integer old = RATIO_TARGET.remove(p.getUUID());
        if (targetId < 0) {
            if (old != null) sendRatioAim(sl, p, old, 0);
            Fx.on(p, FxType.CAST_ANIM, -1);
            return;
        }
        if (!(sl.getEntity(targetId) instanceof LivingEntity t) || t.distanceTo(p) > NanamiBladeItem.REACH + 2) return;
        RATIO_TARGET.put(p.getUUID(), targetId);
        Fx.on(p, FxType.CAST_ANIM, 33);
        sendRatioAim(sl, p, targetId, 1);
    }

    private static void sendRatioAim(ServerLevel sl, ServerPlayer p, int targetId, int on) {
        if (!(sl.getEntity(targetId) instanceof Entity t)) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersNear(sl, null, t.getX(), t.getY(), t.getZ(), 128,
                new com.jacob.jjk.network.FxPayload(FxType.RATIO_AIM.ordinal(), t.getX(), t.getY(), t.getZ(), p.getId(), 0, 0, on, targetId));
    }

    public static void ratio(ServerPlayer p, int entityId, int quality) {
        Integer aimed = RATIO_TARGET.remove(p.getUUID());
        if (aimed != null) sendRatioAim(p.serverLevel(), p, aimed, 0);
        Item blade = ModItems.NANAMI_BLADE.get();
        if (!p.getMainHandItem().is(blade) || p.getCooldowns().isOnCooldown(blade)) return;
        Entity e = p.level().getEntity(entityId);
        if (!(e instanceof LivingEntity target) || !target.isAlive() || target.distanceTo(p) > NanamiBladeItem.REACH + 1.5) return;
        ServerLevel sl = p.serverLevel();
        float mult = quality >= 2 ? 3f : quality == 1 ? 1.8f : 1f;
        float dmg = (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) * mult;
        p.getCooldowns().addCooldown(blade, NanamiBladeItem.COOLDOWN);
        p.swing(InteractionHand.MAIN_HAND, true);
        Fx.on(p, FxType.CAST_ANIM, 10);
        Vec3 dir = target.position().subtract(p.position()).normalize();
        Vec3 point = target.position().add(0, target.getBbHeight() * 0.7, 0);  // the 7:3 point, seven tenths of the way up
        abilityHit = true;
        target.invulnerableTime = 0;
        target.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(sl.damageSources().playerAttack(p)), dmg);
        abilityHit = false;
        if (quality >= 2) {
            target.setDeltaMovement(dir.multiply(1, 0, 1).normalize().scale(1.4).add(0, 0.35, 0));
            target.hurtMarked = true;
            com.jacob.jjk.sorcery.Stun.apply(target, 20, p);
        }
        sl.playSound(null, target.getX(), target.getY(), target.getZ(), quality >= 2 ? com.jacob.jjk.registry.ModSounds.RATIO_PERFECT.get() : com.jacob.jjk.registry.ModSounds.RATIO_HIT.get(), SoundSource.PLAYERS, quality >= 2 ? 1.5f : 1f, quality == 0 ? 0.85f : 1f);
        Fx.at(sl, FxType.RATIO_HIT, point, dir, quality);
        if (quality >= 2) Sorcery.bar(p, "7:3", ChatFormatting.GOLD);
    }

    // ---------------------------------------------------------------- spawn chances

    /** Chance for each tool to drop from an exorcised curse, by curse grade. */
    public static void curseDrops(CurseType type, LivingEntity victim) {
        var r = victim.getRandom();
        int g = type.grade;
        // [min grade, chance, item]; at most one tool per kill, rarest first
        Object[][] table = {
                {4, 0.06f, ModItems.PLAYFUL_CLOUD.get()}, {4, 0.04f, ModItems.INVERTED_SPEAR.get()},
                {4, 0.02f, ModItems.KAMUTOKE.get()},
                {4, 0.04f, ModItems.SPLIT_SOUL_KATANA.get()}, {4, 0.04f, ModItems.CHAIN.get()},
                {3, 0.03f, ModItems.BLACK_ROPE.get()},
                {3, 0.04f, ModItems.NANAMI_BLADE.get()}, {3, 0.04f, ModItems.DRAGON_BONE.get()}, {3, 0.03f, ModItems.YUTA_KATANA.get()},
                {2, 0.02f, ModItems.MAKI_GLASSES.get()}, {2, 0.04f, ModItems.NOBARA_HAMMER.get()},
                {2, 0.04f, ModItems.KASHIMO_STAFF.get()}, {2, 0.04f, ModItems.MEIMEI_AXE.get()},
                {1, 0.03f, ModItems.SLAUGHTER_DEMON.get()}, {1, 0.05f, ModItems.STRAW_DOLL.get()},
        };
        for (Object[] row : table) {
            if (g >= (int) row[0] && r.nextFloat() < (float) row[1]) {
                if (!Quality.keepCursed(r)) return;   // JJK Additions: cursedToolRate
                ItemStack drop = new ItemStack((Item) row[2]);
                Quality.grade(drop, com.jacob.jjk.config.ServerConfig.grades(com.jacob.jjk.config.ServerConfig.Q_CURSE.get(g)), 0, r);
                victim.level().addFreshEntity(new ItemEntity(victim.level(), victim.getX(), victim.getY() + 1, victim.getZ(), drop));
                return;
            }
        }
    }

    public static void clear() {
        NAILS.clear();
        RESONANCE.clear();
        RATIO_TARGET.clear();
        BatchThree.clear();
        abilityHit = false;
    }

    private ToolEvents() {}
}
