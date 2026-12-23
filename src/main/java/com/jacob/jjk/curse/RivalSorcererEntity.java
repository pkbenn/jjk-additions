package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.tool.Quality;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * JJK Additions: a rival sorcerer. A person with one of the players' own techniques, at the nearest player's grade or a
 * little under, never above Grade 1. If it carries a cursed tool you can see it in its hand: that's what it drops.
 */
public class RivalSorcererEntity extends HumanSorcerer {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(RivalSorcererEntity.class, EntityDataSerializers.INT);
    public static final int LOOKS = 4, MAX_GRADE = 3;
    static final String[] NAMES = {"Aizawa", "Kurosaki", "Mizuhara", "Shinonome", "Tachibana", "Hoshino", "Kagami", "Saegusa", "Onodera", "Amagai", "Ukita", "Hibiki"};
    static final String[] KEYS = {"grade4", "grade3", "grade2", "grade1"};
    private static final int[] XP = {6, 14, 30, 55};

    private int grade;
    private Innate technique = Innate.BLOOD_MANIPULATION;
    private int calm;

    public RivalSorcererEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0);   // (it drops what it holds itself, once: see below)
    }

    @Override
    public CurseType curseType() {
        return CurseType.RIVAL_SORCERER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(160, 10, 0.31, 6, 40);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOOK, 0);
    }

    @Override
    protected String look() {
        return "rival_" + Math.floorMod(entityData.get(LOOK), LOOKS);
    }

    @Override
    public int grade() {
        return grade;
    }

    public Innate technique() {
        return technique;
    }

    @Override
    public int killXp() {
        return XP[grade];
    }

    @Override
    protected float mundane() {
        return 1;   // a person: plain steel works
    }

    // ---------------------------------------------------------------- who turns up

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, diff, reason, data);
        var p = level.getNearestPlayer(getX(), getY(), getZ(), 128, false);
        int g = p == null ? 0 : Sorcery.data(p).grade();
        if (g > 0 && random.nextFloat() < CurseNumbers.get("rival.lowerGradeChance")) g--;
        Innate[] all = Innate.values();
        setup(g, all[random.nextInt(all.length)]);
        return out;
    }

    /** Its grade (capped at Grade 1) and technique, and everything that follows from them. */
    public void setup(int g, Innate t) {
        grade = Math.max(0, Math.min(MAX_GRADE, g));
        technique = t;
        // the difficulty multipliers double these again, like every curse's
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(1, CurseNumbers.get("rival.health_" + KEYS[grade]) / 2));
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(CurseNumbers.get("rival.melee_" + KEYS[grade]) / 2);
        setHealth(getMaxHealth());
        entityData.set(LOOK, random.nextInt(LOOKS));
        setCustomName(Component.literal(NAMES[random.nextInt(NAMES.length)] + ", " + CurseType.GRADE_NAMES[grade] + " Sorcerer").withStyle(ChatFormatting.GOLD));
        ItemStack tool = ItemStack.EMPTY;
        if (random.nextFloat() < CurseNumbers.get("rival.toolShare")) {
            tool = BossRewards.rare("rivalTool", random);
            Quality.grade(tool, ServerConfig.grades(ServerConfig.Q_CURSE.get(grade)), 0, random);
        }
        setItemSlot(EquipmentSlot.OFFHAND, tool);   // (the off hand, so the weapon's own damage isn't added to its blows)
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("rivalGrade", grade);
        tag.putString("rivalTechnique", technique.name());
        tag.putInt("rivalLook", entityData.get(LOOK));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        grade = Math.max(0, Math.min(MAX_GRADE, tag.getInt("rivalGrade")));
        for (Innate t : Innate.values()) if (t.name().equals(tag.getString("rivalTechnique"))) technique = t;
        entityData.set(LOOK, tag.getInt("rivalLook"));
    }

    // ---------------------------------------------------------------- the fight

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("technique", 22, 90, 0, 20, ModSounds.HAND_SIGN, this::technique),
                new Skill("step", 1, 50, 0, 5, ModSounds.DODGE, t -> {   // breaks away sideways
                    Vec3 away = position().subtract(t.position()).multiply(1, 0, 1).normalize();
                    push(this, away.yRot(random.nextBoolean() ? 1 : -1).scale(0.9).add(0, 0.25, 0));
                }));
    }

    /** Thrown at where they stood 0.4 s ago. The close-range ones miss whoever has moved; none reach through a wall. */
    private void technique(LivingEntity t) {
        boolean touch = switch (technique) {
            case TEN_SHADOWS, IDLE_TRANSFIGURATION, PROJECTION_SORCERY -> true;
            default -> false;
        };
        if (!hasLineOfSight(t) || touch && sidestepped(t)) {
            sl().sendParticles(ParticleTypes.POOF, getX(), getY() + 1.2, getZ(), 6, 0.3, 0.3, 0.3, 0.02);
            return;
        }
        float power = (float) CurseNumbers.get("rival.power_" + KEYS[grade]);
        if (technique == Innate.ENERGY_DISCHARGE || technique == Innate.PUPPET_MANIPULATION)
            beam(aimed(t).add(0, t.getBbHeight() * 0.5, 0).subtract(muzzle()), 24, 0.7, 18 * power, 0.5f);
        else RikaCopy.cast(this, sl(), technique, t, aimed(t), power);
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        if (anim.equals("technique") && t instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal(getName().getString().split(",")[0] + ": " + technique.displayName + "!").withStyle(ChatFormatting.YELLOW), true);
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (!anim.equals("technique")) return;
        super.windUp(anim, t, left);
        Vec3 hand = local(0, 1.35, 0.7);
        sl().sendParticles(ParticleTypes.SOUL_FIRE_FLAME, hand.x, hand.y, hand.z, 2, 0.12, 0.12, 0.12, 0.01);
    }

    /** Nobody to fight for a few minutes: it moves on. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        calm = validTarget(getTarget()) ? 0 : calm + 1;
        if (calm > CurseNumbers.get("rival.leaveMinutes") * 1200) discard();
    }

    /** What it held, or else something rare. Only for a player's kill, and never a finger. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean byPlayer) {
        super.dropCustomDeathLoot(level, source, byPlayer);
        if (byPlayer) spawnAtLocation(loot());
    }

    public ItemStack loot() {
        ItemStack held = getItemBySlot(EquipmentSlot.OFFHAND);
        return held.isEmpty() ? BossRewards.rare("rivalRare", random) : held.copy();
    }

    /** What a rival says on sight. */
    void greet(ServerPlayer p) {
        String[] lines = {"So you're the one they keep talking about.", "That cursed energy of yours is worth something. Hand it over.",
                "Nothing personal. You're a good warm-up.", "I felt you from a mile off. Learn to hide it. Oh well.", "Let's see whose technique is better."};
        p.sendSystemMessage(Component.literal("<" + getName().getString().split(",")[0] + "> " + lines[random.nextInt(lines.length)]).withStyle(ChatFormatting.GOLD));
        p.displayClientMessage(Component.literal(getName().getString() + ": " + technique.displayName).withStyle(ChatFormatting.GOLD), true);
        level().playSound(null, getX(), getY(), getZ(), ModSounds.FLASH_STEP.get(), SoundSource.HOSTILE, 1.5f, 0.8f);
    }
}
