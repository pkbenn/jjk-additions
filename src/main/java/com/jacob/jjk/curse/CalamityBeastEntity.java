package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.EventHooks;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Special Grade but no boss, in a ravager's body. Some nights one gets loose on the plains far from spawn: the whole
 * server hears where, and it's gone by dawn. It charges in a straight line and roars people away. The one curse that
 * breaks anything, and only leaves and crops.
 */
public class CalamityBeastEntity extends CursedMob {
    private static final TicketType<ChunkPos> ARRIVAL = TicketType.create("jjk_calamity", Comparator.comparingLong(ChunkPos::toLong), 600);
    private static final String NIGHT = "jjk_calamity_night";

    private int charging;
    private Vec3 heading = Vec3.ZERO;
    private final Set<LivingEntity> struck = new HashSet<>();
    /** Client: ticks left of a bite and of a roar. */
    private int bite, roar;

    public CalamityBeastEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.CALAMITY_BEAST;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(1500, 36, 0.32, 10, 48).add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("charge", 25, seconds("chargeCooldown"), 4, n("chargeBlocks"), () -> SoundEvents.RAVAGER_AMBIENT, this::charge),
                new Skill("roar", 20, seconds("roarCooldown"), 0, n("roarBlocks"), null, t -> roar()));
    }

    // ---------------------------------------------------------------- the charge

    /** At where they were a moment ago, in a straight line: step aside. */
    private void charge(LivingEntity t) {
        Vec3 to = aimed(t).subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 0.01) return;
        heading = to.normalize();
        charging = (int) Math.ceil(n("chargeBlocks") / n("chargeSpeed"));
        struck.clear();
    }

    @Override
    protected boolean busy() {
        return charging > 0 || super.busy();
    }

    @Override
    protected void onSealed() {
        super.onSealed();
        charging = 0;
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        getNavigation().stop();
        if (anim.equals("roar") && left % 4 == 0) ring(position(), n("roarBlocks"), ParticleTypes.CLOUD);
        if (anim.equals("charge") && left % 4 == 0) dust(position(), 0.8, 12);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (charging > 0) {
            charging--;
            getNavigation().stop();
            setYRot((float) Math.toDegrees(Math.atan2(-heading.x, heading.z)));
            yBodyRot = yHeadRot = getYRot();
            trample(getBoundingBox().inflate(0.2).expandTowards(heading.scale(n("chargeSpeed") + 0.5)));
            setDeltaMovement(heading.x * n("chargeSpeed"), getDeltaMovement().y, heading.z * n("chargeSpeed"));
            for (LivingEntity e : victims(getBoundingBox().inflate(0.4).expandTowards(heading.scale(n("chargeSpeed"))))) {
                if (!struck.add(e)) continue;
                hit(e, n("chargeDamage"));
                push(e, heading.scale(0.9).add(0, 0.4, 0));
            }
            if (tickCount % 3 == 0) dust(position(), 0.6, 10);
        } else if (horizontalCollision) trample(getBoundingBox().inflate(0.2));
    }

    /** Leaves and crops in its way, nothing else, and not where mobs mayn't change the world. */
    public void trample(AABB box) {
        if (n("tramples") <= 0 || !EventHooks.canEntityGrief(level(), this)) return;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY + 0.21, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            var s = level().getBlockState(p);
            if (s.is(BlockTags.LEAVES) || s.is(BlockTags.CROPS)) level().destroyBlock(p, true, this);
        }
    }

    // ---------------------------------------------------------------- the roar

    @Override
    protected void started(String anim, LivingEntity t) {
        if (anim.equals("roar")) {
            level().broadcastEntityEvent(this, (byte) 5);
            playSound(SoundEvents.RAVAGER_ROAR, 0.8f, 0.7f);
        }
    }

    private void roar() {
        double r = n("roarBlocks");
        for (LivingEntity e : victims(getBoundingBox().inflate(r))) {
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            if (away.lengthSqr() > (r + 0.4) * (r + 0.4)) continue;
            hit(e, n("roarDamage"));
            push(e, away.normalize().scale(n("roarPush")).add(0, 0.4, 0));
        }
        sl().sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 40, 1, 0.6, 1, 0.3);
    }

    // ---------------------------------------------------------------- how it looks

    @Override
    public boolean doHurtTarget(Entity target) {
        level().broadcastEntityEvent(this, (byte) 4);
        return super.doHurtTarget(target);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 4) bite = 10;
        else if (id == 5) roar = 20;
        else super.handleEntityEvent(id);
    }

    public int biteTick() {
        return bite;
    }

    public int roarTick() {
        return roar;
    }

    @Override
    protected SoundEvent calmSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    // ---------------------------------------------------------------- its night

    private static long night(Level level) {
        return level.getDayTime() / 24000;
    }

    @Override
    public void tick() {
        super.tick();
        if (bite > 0) bite--;
        if (roar > 0) roar--;
        if (!(level() instanceof ServerLevel sl) || tickCount % 20 != 1 || !getPersistentData().contains(NIGHT)) return;
        if (Kenjaku.night(sl) && getPersistentData().getLong(NIGHT) == night(sl)) return;   // (one left behind in an unloaded chunk goes as soon as it's seen again)
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(0.5), getZ(), 40, 1, 1, 1, 0.02);
        discard();
    }

    /** Nightfall: one roll for the whole server. Where it's headed, or null. The land there loads in its own time, then it arrives. */
    public static BlockPos nightfall(ServerLevel ow, RandomSource r) {
        if (ow.getServer().getPlayerCount() == 0 || ow.getDifficulty() == Difficulty.PEACEFUL || r.nextDouble() >= CurseNumbers.get("calamity_beast.nightChance")) return null;
        BlockPos at = plains(ow, r);
        if (at != null) expect(ow, at, 30);
        return at;
    }

    /** Plains at least the configured distance from world spawn. */
    public static BlockPos plains(ServerLevel ow, RandomSource r) {
        double out = CurseNumbers.get("calamity_beast.spawnBlocks");
        BlockPos spawn = ow.getSharedSpawnPos();
        for (int i = 0; i < 4; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            var found = ow.findClosestBiome3d(b -> b.is(Tags.Biomes.IS_PLAINS), BlockPos.containing(spawn.getX() + Math.cos(a) * (out + 500), 80, spawn.getZ() + Math.sin(a) * (out + 500)), 640, 32, 64);
            if (found == null) continue;
            BlockPos p = found.getFirst();
            if (Math.hypot(p.getX() - spawn.getX(), p.getZ() - spawn.getZ()) >= out + 16 && ow.getWorldBorder().isWithinBounds(p)) return p;
        }
        return null;
    }

    private static void expect(ServerLevel ow, BlockPos at, int tries) {
        ChunkPos c = new ChunkPos(at);
        ow.getChunkSource().addRegionTicket(ARRIVAL, c, 3, c);
        CurseTasks.later(ow, 20, () -> {
            if (!ow.isPositionEntityTicking(at)) {
                if (tries > 0) expect(ow, at, tries - 1);
            } else if (Kenjaku.night(ow)) arrive(ow, at);
        });
    }

    /** It's here, and everyone knows. Null if there's no room for it or one is loose already. */
    public static CalamityBeastEntity arrive(ServerLevel ow, BlockPos at) {
        EntityType<CalamityBeastEntity> type = ModEntities.type(CurseType.CALAMITY_BEAST);
        if (!ow.getEntities(type, b -> b.isAlive() && b.getPersistentData().contains(NIGHT)).isEmpty()) return null;
        CalamityBeastEntity b = type.create(ow);
        if (b == null || !CursedSwaps.settle(ow, b, at, 12)) return null;
        b.finalizeSpawn(ow, ow.getCurrentDifficultyAt(b.blockPosition()), MobSpawnType.EVENT, null);
        b.setPersistenceRequired();
        b.getPersistentData().putLong(NIGHT, night(ow));
        if (!ow.addFreshEntity(b)) return null;
        ow.getServer().getPlayerList().broadcastSystemMessage(Component.literal("A Calamity Beast is loose on the plains near " + b.getBlockX() + ", " + b.getBlockZ()
                + ". It will be gone by dawn.").withStyle(ChatFormatting.DARK_RED), false);
        return b;
    }
}
