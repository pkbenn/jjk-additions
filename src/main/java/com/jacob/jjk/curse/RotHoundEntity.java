package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.List;

/** Grade 4, in a wolf's body: forests at night, in packs. One of each pack howls, and the rest come at you faster and harder. */
public class RotHoundEntity extends CursedMob {
    private static final ResourceLocation HOWL = JJKMod.id("howl");
    private int howl;

    public RotHoundEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.ROT_HOUND;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(24, 4, 0.3, 0, 20);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new LeapAtTargetGoal(this, 0.4f));
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
    }

    /** The one that spawns on its own brings the rest of its pack. */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        if (why == MobSpawnType.NATURAL) {
            int min = (int) n("packMin");
            for (int i = Mth.nextInt(random, min, Math.max(min, (int) n("packMax"))); i > 1; i--) {
                RotHoundEntity h = (RotHoundEntity) getType().create(level.getLevel());
                h.moveTo(getX(), getY(), getZ(), random.nextFloat() * 360, 0);
                for (int tries = 0; tries < 6; tries++) {
                    double x = getX() + random.nextInt(7) - 3, z = getZ() + random.nextInt(7) - 3;
                    if (!level.noCollision(h, h.getBoundingBox().move(x - h.getX(), 0, z - h.getZ()))) continue;
                    h.moveTo(x, getY(), z);
                    break;
                }
                h.finalizeSpawn(level, difficulty, MobSpawnType.REINFORCEMENT, null);
                level.addFreshEntity(h);
            }
        }
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    private List<RotHoundEntity> pack() {
        return level().getEntitiesOfClass(RotHoundEntity.class, getBoundingBox().inflate(24), h -> h != this && h.isAlive() && h.master() == master());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        // damage numbers are doubled for curses, but Strength I should add no more than it always does
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (hasEffect(MobEffects.DAMAGE_BOOST)) damage.addOrUpdateTransientModifier(new AttributeModifier(HOWL, -1.5, AttributeModifier.Operation.ADD_VALUE));
        else damage.removeModifier(HOWL);
        if (howl > 0) howl--;
        else if (tickCount % 10 == 0 && !isSealed() && validTarget(getTarget())) howl();
    }

    /** One of a pack does the howling: when it dies, the next takes over. */
    public void howl() {
        List<RotHoundEntity> pack = pack();
        if (pack.isEmpty() || pack.stream().anyMatch(h -> h.getId() < getId())) return;
        howl = seconds("howlCooldown");
        playSound(SoundEvents.WOLF_HOWL, 1f, 0.75f);
        sl().sendParticles(ParticleTypes.SCULK_SOUL, getX(), getEyeY() + 0.3, getZ(), 6, 0.2, 0.2, 0.2, 0.03);
        LivingEntity prey = getTarget();
        for (RotHoundEntity h : pack) {
            h.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds("howlSeconds")));
            h.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, seconds("howlSeconds")));
            if (h.getTarget() == null && prey != null) h.setTarget(prey);
        }
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.WOLF_AMBIENT;
    }
}
