package com.jacob.jjk.curse;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Grade 1, in a ghast's body. Its cry heals the curses around it, and it lets go of slow wisps that follow you: outrun
 * them or put a wall in between. They never touch a block.
 */
public class MournerEntity extends CursedMob {
    private static final class Wisp {
        Vec3 at, going;
        final LivingEntity after;
        int left;

        Wisp(Vec3 at, Vec3 going, LivingEntity after, int left) {
            this.at = at;
            this.going = going;
            this.after = after;
            this.left = left;
        }
    }

    private final List<Wisp> wisps = new ArrayList<>();
    /** Client: ticks left with its eyes and mouth open. */
    private int crying;

    public MournerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.MOURNER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(480, 24, 0.22, 0, 48);
    }

    @Override
    protected boolean flies() {
        return true;
    }

    @Override
    protected double hoverDistance() {
        return 10;
    }

    @Override
    protected double hoverHeight() {
        return 5;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("wisps", 20, seconds("wispCooldown"), 0, 40, () -> SoundEvents.GHAST_WARN, this::wisps),
                new Skill("cry", 30, seconds("cryCooldown"), 0, 48, null, t -> cry()));
    }

    @Override
    protected boolean ready(String anim, LivingEntity t) {
        return !anim.equals("cry") || !hurtNearby().isEmpty();
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        level().broadcastEntityEvent(this, (byte) 4);
        if (anim.equals("cry")) playSound(SoundEvents.GHAST_SCREAM, 0.6f, 0.6f);
    }

    private void wisps(LivingEntity t) {
        int count = (int) n("wispCount");
        for (int i = 0; i < count; i++) {
            Vec3 from = local((i - (count - 1) / 2.0) * 1.4, getBbHeight() * 0.4, getBbWidth() * 0.5 + 0.2);
            wisps.add(new Wisp(from, from.subtract(center(this)).normalize().scale(n("wispSpeed")), t, seconds("wispSeconds")));
        }
    }

    /** The curses it would heal: never itself, never a boss. */
    private List<CurseEntity> hurtNearby() {
        double r = n("cryBlocks");
        return level().getEntitiesOfClass(CurseEntity.class, getBoundingBox().inflate(r), c -> c != this && c.isAlive() && c.getHealth() < c.getMaxHealth()
                && !BossArena.boss(c) && (isServant() ? friendlyTo(c) : !c.isServant()) && c.distanceToSqr(this) <= r * r);
    }

    public void cry() {
        for (CurseEntity c : hurtNearby()) {
            c.heal((float) (c.getMaxHealth() * n("cryHeal")));
            line(center(this), center(c), ParticleTypes.SOUL, 0.6);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        wisps.removeIf(this::spent);
    }

    /** One tick of one wisp. Gone when it hits someone, meets a block or runs out. */
    private boolean spent(Wisp w) {
        if (--w.left <= 0 || !validTarget(w.after) || w.after.level() != level()) return true;
        w.going = w.going.lerp(center(w.after).subtract(w.at).normalize().scale(n("wispSpeed")), 0.15);
        Vec3 next = w.at.add(w.going);
        boolean wall = level().clip(new ClipContext(w.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        w.at = next;
        sl().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, next.x, next.y, next.z, 3, 0.1, 0.1, 0.1, 0.005);
        if (wall) return true;
        List<LivingEntity> hit = victims(new AABB(next, next).inflate(0.35));
        if (hit.isEmpty()) return false;
        hit(hit.getFirst(), n("wispDamage"));
        sl().sendParticles(ParticleTypes.SCULK_SOUL, next.x, next.y, next.z, 8, 0.2, 0.2, 0.2, 0.03);
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) crying = 30;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        if (crying > 0) crying--;
    }

    public boolean crying() {
        return crying > 0;
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.GHAST_AMBIENT;
    }
}
