package com.jacob.jjk.innate;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * JJK Additions, Auspicious Beasts Summon: four beasts worn like a mask, each for one thing.
 * G Kaichi: a horned bolt that hunts what you aimed at. V Reiki: slides you over the ground. Sneak + V Kirin: takes part
 * of every hit for you, then hands some of it back. B Ryu: a dragon straight through everything ahead.
 * They hit and hold up like the Ten Shadows do: the same damage and health multipliers and the same grade table.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class AuspiciousBeasts {
    /** What one sorcerer has going. */
    static final class State {
        Vec3 kaichi;
        LivingEntity prey;
        int kaichiLeft, slideLeft, kirinLeft;
        float kirinHealth, taken;
        Vec3 ryu, ryuDir;
        int ryuLeft;
        final Set<UUID> ryuHit = new HashSet<>();
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Blocks a tick. */
    static final double KAICHI_SPEED = 1.1, RYU_SPEED = 2.2;

    static double num(String key) {
        return CurseNumbers.get("beasts." + key);
    }

    static float damage(String key) {
        return (float) (num(key) * CurseNumbers.get("shikigami.damage"));
    }

    static State state(ServerPlayer p) {
        return STATES.computeIfAbsent(p.getUUID(), k -> new State());
    }

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> {
                LivingEntity prey = Aim.entity(p, 32, 2.5, LivingEntity.class, e -> true);
                if (prey == null) {
                    Sorcery.bar(p, "Kaichi needs something to hunt", ChatFormatting.GRAY);
                    return;
                }
                if (Tech.ready(p, d, 1, 15, 80, 0, "Kaichi")) kaichi(p, prey);
            }
            case 2 -> {
                if (p.isShiftKeyDown()) {
                    if (Tech.ready(p, d, 4, 30, 700, 2, "Kirin")) kirin(p, d.grade());
                } else if (Tech.ready(p, d, 2, 12, 100, 0, "Reiki")) {
                    state(p).slideLeft = (int) Math.round(num("reikiSeconds") * 20);
                    Tech.sound(p, ModSounds.PROJ_DASH.get(), 1f, 0.8f);
                }
            }
            case 3 -> {
                if (Tech.ready(p, d, 3, 45, 240, 3, "Ryu")) ryu(p);
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    static void kaichi(ServerPlayer p, LivingEntity prey) {
        State s = state(p);
        s.kaichi = p.getEyePosition().add(p.getLookAngle());
        s.prey = prey;
        s.kaichiLeft = (int) Math.round(num("kaichiSeconds") * 20);
        Tech.anim(p, AnimIds.SHADOW_SIGN);
        Tech.sound(p, ModSounds.HAND_SIGN.get(), 1f, 1.2f);
    }

    static void kirin(ServerPlayer p, int grade) {
        State s = state(p);
        s.kirinLeft = (int) Math.round(num("kirinSeconds") * 20);
        s.kirinHealth = (float) (num("kirinHealth") * CurseNumbers.get("shikigami.health") * CurseNumbers.gradeScale(grade));
        s.taken = 0;
        Tech.anim(p, AnimIds.RED_SCALE);
        Tech.sound(p, ModSounds.RED_SCALE.get(), 1.2f, 1.3f);
    }

    static void ryu(ServerPlayer p) {
        State s = state(p);
        s.ryu = p.getEyePosition();
        s.ryuDir = p.getLookAngle();
        s.ryuLeft = (int) Math.ceil(num("ryuRange") / RYU_SPEED);
        s.ryuHit.clear();
        Tech.anim(p, AnimIds.SPEECH_HEAVY);
        Tech.sound(p, ModSounds.TOTALITY_HOWL.get(), 2f, 0.6f);
    }

    static void hurt(ServerPlayer p, LivingEntity e, float dmg) {
        e.hurt(JjkDamage.tag(JjkDamage.technique(p, p)), dmg);
    }

    public static void tick(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        var sl = p.serverLevel();
        if (s.kaichiLeft > 0) {
            if (--s.kaichiLeft == 0 || !s.prey.isAlive() || s.prey.level() != sl) s.kaichiLeft = 0;
            else {
                Vec3 to = s.prey.getBoundingBox().getCenter().subtract(s.kaichi);
                s.kaichi = to.length() <= KAICHI_SPEED ? s.kaichi.add(to) : s.kaichi.add(to.normalize().scale(KAICHI_SPEED));
                sl.sendParticles(ParticleTypes.END_ROD, s.kaichi.x, s.kaichi.y, s.kaichi.z, 3, 0.08, 0.08, 0.08, 0.01);
                sl.sendParticles(ParticleTypes.CRIT, s.kaichi.x, s.kaichi.y, s.kaichi.z, 4, 0.15, 0.15, 0.15, 0.05);
                if (!sl.getBlockState(net.minecraft.core.BlockPos.containing(s.kaichi)).getCollisionShape(sl, net.minecraft.core.BlockPos.containing(s.kaichi)).isEmpty()) s.kaichiLeft = 0;   // walls stop it
                else if (s.prey.getBoundingBox().inflate(0.4).contains(s.kaichi)) {
                    s.kaichiLeft = 0;
                    hurt(p, s.prey, damage("kaichiDamage"));
                    Tech.sound(s.prey, ModSounds.SOUL_TOUCH.get(), 1f, 1.4f);
                }
            }
        }
        if (s.slideLeft > 0) {
            s.slideLeft--;
            Vec3 look = p.getLookAngle().multiply(1, 0, 1);
            if (look.lengthSqr() > 1e-4) {
                Vec3 v = look.normalize().scale(num("reikiSpeed"));
                boolean step = p.horizontalCollision && p.onGround();
                p.setDeltaMovement(v.x, step ? 0.45 : Math.min(0.1, p.getDeltaMovement().y), v.z);
                p.hurtMarked = true;
            }
            p.resetFallDistance();
            sl.sendParticles(ParticleTypes.FALLING_WATER, p.getX(), p.getY() + 0.1, p.getZ(), 6, 0.4, 0.05, 0.4, 0);
        }
        if (s.kirinLeft > 0) {
            if (p.tickCount % 5 == 0) sl.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.6, 0.4, 0);
            if (--s.kirinLeft == 0 || s.kirinHealth <= 0) crash(p, s);
        }
        if (s.ryuLeft > 0) {
            s.ryuLeft--;
            Vec3 from = s.ryu, to = from.add(s.ryuDir.scale(RYU_SPEED));
            var wall = sl.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            boolean stop = wall.getType() != net.minecraft.world.phys.HitResult.Type.MISS;
            if (stop) to = wall.getLocation();
            s.ryu = to;
            for (LivingEntity e : List.copyOf(sl.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(from, to).inflate(1.6), e -> Aim.valid(p, e))))
                if (s.ryuHit.add(e.getUUID())) {
                    hurt(p, e, damage("ryuDamage"));
                    e.push(s.ryuDir.x * 0.8, 0.35, s.ryuDir.z * 0.8);
                    e.hurtMarked = true;
                }
            double a = p.tickCount * 0.9;   // the body winds as it flies
            for (int i = 0; i < 6; i++) {
                Vec3 at = from.lerp(to, i / 6.0).add(Math.cos(a + i * 0.3) * 0.5, Math.sin(a + i * 0.3) * 0.5, 0);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 4, 0.2, 0.2, 0.2, 0.01);
                sl.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 1, 0.3, 0.3, 0.3, 0.01);
            }
            if (stop || s.ryuLeft == 0) {
                s.ryuLeft = 0;
                com.jacob.jjk.domain.Domains.impact(sl, to, 2, 30, p);
            }
        }
    }

    /** Kirin lets go: what it numbed comes back, some of it, and never the last of your health. */
    static void crash(ServerPlayer p, State s) {
        s.kirinLeft = 0;
        int t = (int) Math.round(num("kirinCrashSeconds") * 20);
        p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, t, 0, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, t, 0, false, true));
        float back = (float) (s.taken * num("kirinPayback"));
        if (back > 0 && !p.isCreative()) p.setHealth(Math.max(Math.min(p.getHealth(), 1), p.getHealth() - back));
        s.taken = 0;
        Sorcery.bar(p, "Kirin leaves you, and the pain comes back", ChatFormatting.DARK_RED);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || s.kirinLeft <= 0) return;
        float took = Math.min(s.kirinHealth, (float) (event.getNewDamage() * num("kirinResist")));
        s.kirinHealth -= took;
        s.taken += took;
        event.setNewDamage(event.getNewDamage() - took);
    }

    static void gone(net.minecraft.world.entity.player.Player p) {
        STATES.remove(p.getUUID());
    }

    @SubscribeEvent
    public static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        gone(event.getEntity());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        gone(event.getEntity());
    }

    @SubscribeEvent
    public static void onTravel(PlayerEvent.PlayerChangedDimensionEvent event) {
        gone(event.getEntity());
    }

    private AuspiciousBeasts() {}
}
