package com.jacob.jjk.curse;

import com.jacob.jjk.protect.FairFight;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Special Grade: she shapes liquid metal. Blades first; below 60% health she closes herself in insect armour; below 30%
 * it all goes into the Perfect Sphere, which kills whatever it touches and is slower than a walk. She has to stand still
 * to steer it, so the way to win is to lead it off and come back round to her.
 */
public class QuicksilverAlchemistEntity extends SkilledCurse {
    private static final EntityDataAccessor<Boolean> ARMOUR = SynchedEntityData.defineId(QuicksilverAlchemistEntity.class, EntityDataSerializers.BOOLEAN);
    public static final int FORMING = 45;

    private Vec3 orb;
    private int orbAge;
    private final List<Entity> orbShown = new ArrayList<>();

    public QuicksilverAlchemistEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.QUICKSILVER_ALCHEMIST;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2300, 28, 0.31, 8, 64);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ARMOUR, false);
    }

    public boolean armoured() {
        return entityData.get(ARMOUR);
    }

    /** Where the sphere is, or null. */
    public Vec3 orb() {
        return orb;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("blades", 18, 80, 4, 26, ModSounds.CHAIN_THROW, this::blades),
                new Skill("spikes", 16, 95, 0, 22, ModSounds.ICE_SPIKE, t -> {
                    for (int i = 0; i < 3; i++) CurseTasks.later(sl(), 1 + i * 11, () -> {
                        if (isAlive() && validTarget(getTarget())) spike(floor(getTarget().position().add(0, 0.5, 0)));
                    });
                }),
                new Skill("horn", 20, 90, 3, 20, ModSounds.TEKE_SKITTER, this::horn),
                new Skill("sphere", FORMING, 100, 0, 40, ModSounds.UZUMAKI_CHARGE, t -> {
                    orb = local(0, 4.2, 0);
                    orbAge = 0;
                }));
    }

    @Override
    protected boolean ready(String anim, LivingEntity t) {
        float left = getHealth() / getMaxHealth();
        return switch (anim) {
            case "horn" -> armoured();
            case "blades" -> !armoured();
            case "sphere" -> left < n("sphereBelow");
            default -> true;
        };
    }

    @Override
    protected boolean busy() {
        return orb != null || super.busy();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return orb == null && super.doHurtTarget(target);
    }

    // ---------------------------------------------------------------- blades, spikes, horn

    private Vec3 bladeDir(Vec3 at, int i) {
        return at.subtract(position()).multiply(1, 0, 1).normalize().yRot((i - 1) * 0.38f);
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        if (!anim.equals("sphere")) return;
        for (ServerPlayer p : sl().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(48)))
            Sorcery.title(p, Component.literal("PERFECT SPHERE").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), Component.literal("Don't let it touch you. You can outwalk it").withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (t == null) return;
        switch (anim) {
            case "blades" -> { if (left % 4 == 0) for (int i = 0; i < 3; i++) line(position().add(0, 0.9, 0), position().add(0, 0.9, 0).add(bladeDir(t.position(), i).scale(18)), ParticleTypes.CRIT, 1.2); }
            case "horn" -> { if (left % 4 == 0) line(position().add(0, 0.6, 0), t.position().add(0, 0.6, 0), ParticleTypes.CRIT, 0.7); }
            case "sphere" -> {
                getNavigation().stop();
                Vec3 at = local(0, 4.2, 0);
                sl().sendParticles(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, 6, 0.9 * left / FORMING + 0.2, 0.9 * left / FORMING + 0.2, 0.9 * left / FORMING + 0.2, 0.01);
            }
            default -> {}
        }
    }

    private void blades(LivingEntity t) {
        Vec3 from = position().add(0, 0.9, 0);
        for (int i = 0; i < 3; i++) {
            Vec3 to = from.add(bladeDir(aimed(t), i).scale(18));
            line(from, to, ParticleTypes.SWEEP_ATTACK, 2.2);
            for (LivingEntity e : victims(new AABB(from, to).inflate(1.5)))
                if (hasLineOfSight(e) && e.getBoundingBox().inflate(0.55).clip(from, to).isPresent()) hit(e, n("bladeDamage"));
        }
        playSound(ModSounds.CRESCENT_HIT.get(), 1.6f, 1.3f);
    }

    private void spike(Vec3 at) {
        for (int i = 0; i < 4; i++) CurseTasks.later(sl(), 1 + i * 4, () -> ring(at, 1.6, ParticleTypes.CRIT));
        CurseTasks.later(sl(), 17, () -> {
            if (!isAlive()) return;
            Props.show(sl(), Blocks.IRON_BLOCK.defaultBlockState(), at, 0.5f, 2.4f, 0.5f, 14);
            Props.show(sl(), Blocks.IRON_BLOCK.defaultBlockState(), at.add(0.6, 0, 0.3), 0.3f, 1.5f, 0.3f, 14);
            Props.show(sl(), Blocks.IRON_BLOCK.defaultBlockState(), at.add(-0.5, 0, -0.5), 0.3f, 1.8f, 0.3f, 14);
            hitRound(at, 1.6, 2.4, n("spikeDamage"), 0.4);
            sl().playSound(null, at.x, at.y, at.z, ModSounds.QUICKDRAW_CUT.get(), SoundSource.HOSTILE, 1.4f, 1.4f);
        });
    }

    /** Head down, straight at where they stood. */
    private void horn(LivingEntity t) {
        Vec3 from = position(), d = aimed(t).subtract(from).multiply(1, 0, 1), to = from.add(d.normalize().scale(d.length() + 2));
        for (LivingEntity e : victims(new AABB(from, to).inflate(1.6, 2, 1.6)))
            if (e.getBoundingBox().inflate(1).clip(from.add(0, 1, 0), to.add(0, 1, 0)).isPresent()) {
                hit(e, n("hornDamage"));
                push(e, d.normalize().scale(0.8).add(0, 0.4, 0));
            }
        dust(from, 0.6, 20);
        Vec3 land = floor(to.add(0, 1.2, 0));
        if (Math.abs(land.y - from.y) < 5 && BossArena.inside(this, land)) jumpTo(land);
        playSound(ModSounds.IMPACT_HEAVY.get(), 1.6f, 1.2f);
    }

    // ---------------------------------------------------------------- armour

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        float left = getHealth() / getMaxHealth();
        boolean want = !isServant() && left < n("armourBelow") && left >= n("sphereBelow");
        if (want != armoured()) {
            entityData.set(ARMOUR, want);
            playSound(want ? ModSounds.REINFORCE.get() : ModSounds.GATE_FAIL.get(), 2f, 0.8f);
            sl().sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.3, getZ(), 60, 0.5, 1, 0.5, 0.3);
        }
        if (orb != null) sphere();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, !level().isClientSide && armoured() ? amount * (1 - (float) n("armourCut")) : amount);
    }

    // ---------------------------------------------------------------- the sphere

    private void sphere() {
        LivingEntity t = getTarget();
        getNavigation().stop();
        if (++orbAge > seconds("sphereSeconds") || isSealed()) {
            endSphere();
            return;
        }
        if (validTarget(t)) {
            Vec3 d = CurseEntity.center(t).subtract(orb);
            orb = orb.add(d.normalize().scale(Math.min(d.length(), n("sphereSpeed"))));
        }
        double r = n("sphereRadius");
        if (orbShown.isEmpty()) for (float[] s : new float[][]{{1, 0.62f}, {0.62f, 1}}) {   // a block-built ball: two crossed boxes and a core
            float w = (float) (r * 2 * s[0]), h = (float) (r * 2 * s[1]);
            Entity e = Props.show(sl(), Blocks.IRON_BLOCK.defaultBlockState(), orb.add(0, -h / 2, 0), w, h, w, seconds("sphereSeconds") + 5);
            if (e != null) orbShown.add(e);
        }
        for (int i = 0; i < orbShown.size(); i++) orbShown.get(i).teleportTo(orb.x, orb.y - r * (i == 0 ? 0.62 : 1), orb.z);
        sl().sendParticles(ParticleTypes.END_ROD, orb.x, orb.y, orb.z, 2, r * 0.6, r * 0.6, r * 0.6, 0.01);
        if (orbAge % 10 == 0) sl().playSound(null, orb.x, orb.y, orb.z, ModSounds.HEARTBEAT.get(), SoundSource.HOSTILE, 2f, 0.7f);
        for (LivingEntity e : victims(new AABB(orb, orb).inflate(r)))
            if (e.getBoundingBox().distanceToSqr(orb) <= r * r) touch(e);
    }

    /** One touch. The only thing in the mod allowed past the fairness cap: it's slow, loud and announced. */
    private void touch(LivingEntity e) {
        double share = n("sphereShare");
        DamageSource s = JjkDamage.technique(this, this);
        FairFight.exempt(s);
        e.invulnerableTime = 0;
        e.hurt(s, (float) (e.getMaxHealth() * share) * (share >= 1 ? 20 : 0.5f));   // (0.5: the difficulty multiplier doubles it back)
        sl().playSound(null, orb.x, orb.y, orb.z, ModSounds.IMPACT_MASSIVE.get(), SoundSource.HOSTILE, 2f, 1.2f);
        endSphere();
    }

    private void endSphere() {
        if (orb != null) sl().sendParticles(ParticleTypes.WHITE_SMOKE, orb.x, orb.y, orb.z, 50, 0.6, 0.6, 0.6, 0.08);
        orb = null;
        orbShown.forEach(Entity::discard);
        orbShown.clear();
    }

    @Override
    public void remove(RemovalReason reason) {
        orbShown.forEach(Entity::discard);
        super.remove(reason);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) endSphere();
    }
}
