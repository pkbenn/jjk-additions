package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModEffects;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.List;

/** Grade 3, in a skeleton's body: it shoots like one, but its arrows mark you, and every curse hits a marked player harder. */
@EventBusSubscriber(modid = JJKMod.MODID)
public class MarrowArcherEntity extends CursedMob implements RangedAttackMob {
    public MarrowArcherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.MARROW_ARCHER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(112, 8, 0.25, 0, 16);
    }

    @Override
    protected List<Skill> skills() {
        return List.of();
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(4, new RangedBowAttackGoal<>(this, 1.0, 20, 15));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 1.0));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        setDropChance(EquipmentSlot.MAINHAND, 0);
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    /** A skeleton's own shot. */
    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), power, getMainHandItem().isEmpty() ? null : getMainHandItem());
        arrow.setBaseDamage(n("arrowDamage") / 1.6);   // (an arrow's damage is this times its speed)
        double x = target.getX() - getX(), y = target.getY(1 / 3.0) - arrow.getY(), z = target.getZ() - getZ();
        arrow.shoot(x, y + Math.sqrt(x * x + z * z) * 0.2, z, 1.6f, 14 - level().getDifficulty().getId() * 4);
        playSound(SoundEvents.SKELETON_SHOOT, 1, 1 / (random.nextFloat() * 0.4f + 0.8f));
        level().addFreshEntity(arrow);
    }

    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (event.getNewDamage() > 0 && event.getSource().getDirectEntity() instanceof AbstractArrow && event.getSource().getEntity() instanceof MarrowArcherEntity)
            event.getEntity().addEffect(new MobEffectInstance(ModEffects.MARROW_MARK, CurseNumbers.ticks("marrow_archer.markSeconds")));
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.SKELETON_AMBIENT;
    }
}
