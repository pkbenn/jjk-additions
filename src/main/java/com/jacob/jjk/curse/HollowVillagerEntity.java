package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 3: one of the villagers isn't one. Try to trade with it, or turn your back on it up close, and it stops pretending. */
public class HollowVillagerEntity extends CursedMob {
    private static final EntityDataAccessor<VillagerData> DATA_LOOK = SynchedEntityData.defineId(HollowVillagerEntity.class, EntityDataSerializers.VILLAGER_DATA);
    private static final int HOME = 32;

    public HollowVillagerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);   // villagers start out indoors
    }

    @Override
    public CurseType curseType() {
        return CurseType.HOLLOW_VILLAGER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(128, 10, 0.3, 0, 24);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, new VillagerData(VillagerType.PLAINS, VillagerProfession.FARMER, 1));
    }

    @Override
    public boolean disguised() {
        return true;
    }

    /** Its clothes: a villager's biome and a trade. */
    public VillagerData look() {
        return entityData.get(DATA_LOOK);
    }

    private void dress(VillagerType type) {
        List<VillagerProfession> trades = BuiltInRegistries.VILLAGER_PROFESSION.stream().filter(p -> p != VillagerProfession.NONE && p != VillagerProfession.NITWIT).toList();
        entityData.set(DATA_LOOK, new VillagerData(type, trades.get(random.nextInt(trades.size())), 1));
    }

    /** Take a villager's place in its village. */
    void settle(VillagerData as, BlockPos home) {
        dress(as.getType());
        restrictTo(home, HOME);
        setPersistenceRequired();
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why, SpawnGroupData group) {
        dress(VillagerType.byBiome(level.getBiome(blockPosition())));
        return super.finalizeSpawn(level, difficulty, why, group);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("lunge", 10, 80, 3, 8, ModSounds.TEKE_LUNGE, t -> {
            Vec3 to = t.position().subtract(position()).normalize();
            setDeltaMovement(to.x * 1.1, 0.35, to.z * 1.1);
        }));
    }

    @Override
    protected void registerGoals() {
        waitFor(this::backTurned);
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
    }

    public boolean backTurned(Player p) {
        Vec3 to = position().subtract(p.position()).multiply(1, 0, 1), look = p.getViewVector(1).multiply(1, 0, 1);
        return distanceTo(p) <= n("backBlocks") && to.dot(look) < 0;
    }

    /** Asking to trade is a mistake too. */
    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (!concealed()) return super.mobInteract(p, hand);
        if (!level().isClientSide) {
            reveal();
            if (validTarget(p)) setTarget(p);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** "You may not rest now, there are monsters nearby" would give it away. */
    @Override
    public boolean isPreventingPlayerRest(Player p) {
        return !concealed();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        VillagerData.CODEC.encodeStart(NbtOps.INSTANCE, look()).ifSuccess(t -> tag.put("Look", t));
        if (hasRestriction()) tag.putLong("Home", getRestrictCenter().asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Look")) VillagerData.CODEC.parse(NbtOps.INSTANCE, tag.get("Look")).ifSuccess(l -> entityData.set(DATA_LOOK, l));
        if (tag.contains("Home")) restrictTo(BlockPos.of(tag.getLong("Home")), HOME);
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.VILLAGER_AMBIENT;
    }
}
