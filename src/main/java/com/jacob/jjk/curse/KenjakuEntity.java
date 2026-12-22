package com.jacob.jjk.curse;

import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.protect.JoinProtection;
import com.jacob.jjk.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * JJK Additions: Kenjaku. Disguised he wears a random online player's skin and name (the client looks the skin up; no
 * tab-list entry), stands passive and takes no damage. A hit or a player close by reveals him: the top of his head
 * opens, the boss bar shows and the arena rules apply. Revealed, he releases weaker stored copies of the four
 * Disasters (Kenjaku.stored), at most a few at once, on a fixed timer. With nobody left in his arena he resets:
 * his copies vanish and he puts the disguise back on.
 */
public class KenjakuEntity extends CurseEntity {
    static final CurseType[] STORED = {CurseType.CINDER_DISASTER, CurseType.GROVE_DISASTER, CurseType.TIDE_DISASTER, CurseType.FLESH_DISASTER};
    public static final String FALLBACK_NAME = "Suguru Geto";

    private static final EntityDataAccessor<Boolean> DISGUISED = SynchedEntityData.defineId(KenjakuEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> SKIN = SynchedEntityData.defineId(KenjakuEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    final List<UUID> copies = new ArrayList<>();
    CurseType lastReleased;
    long nextRelease, emptySince, calmSince, gravityReady, uzumakiReady;
    /** Ticks left charging Maximum: Uzumaki, and how many copies went into it. */
    int uzumakiCharge, uzumakiCopies;
    /** Came hunting a player at night (not tied to a site): leaves after sunrise instead of resetting. */
    public boolean hunter;
    String disguiseName = FALLBACK_NAME;

    public KenjakuEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 120;
        if (bossBar != null) bossBar.setVisible(false);
    }

    @Override
    public CurseType curseType() {
        return CurseType.KENJAKU;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1050 * CurseEntity.HP_SCALE)   // x2 difficulty = 4200 even without the bossHealth entry
                .add(Attributes.ATTACK_DAMAGE, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ARMOR, 12)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DISGUISED, true);
        builder.define(SKIN, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
    }

    public boolean disguised() {
        return entityData.get(DISGUISED);
    }

    /** The online player whose skin he wears (the client falls back to Geto's when it can't find it). */
    public Optional<UUID> skin() {
        return entityData.get(SKIN);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance diff, MobSpawnType reason, SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, diff, reason, data);
        List<ServerPlayer> online = level.getLevel().getServer().getPlayerList().getPlayers();
        if (!online.isEmpty()) {
            ServerPlayer p = online.get(random.nextInt(online.size()));
            entityData.set(SKIN, Optional.of(p.getUUID()));
            disguiseName = p.getGameProfile().getName();
        }
        disguise();
        return out;
    }

    void disguise() {
        entityData.set(DISGUISED, true);
        setCustomName(Component.literal(disguiseName));
        setCustomNameVisible(true);
        super.setTarget(null);
        if (bossBar != null) bossBar.setVisible(false);
    }

    /** The stitches part: the fight starts. */
    public void reveal(Player by) {
        if (!disguised() || !(level() instanceof ServerLevel sl)) return;
        entityData.set(DISGUISED, false);
        setCustomName(null);
        setCustomNameVisible(false);
        if (bossBar != null) bossBar.setVisible(true);
        long now = sl.getGameTime();
        nextRelease = now + 100;   // a breath before the first release
        emptySince = 0;
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 2f, 0.6f);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.HONEY_BLOCK_BREAK, SoundSource.HOSTILE, 1.5f, 0.5f);
        sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, getX(), getY() + 1.9, getZ(), 12, 0.25, 0.1, 0.25, 0.1);
        sl.sendParticles(ParticleTypes.SQUID_INK, getX(), getY() + 1.9, getZ(), 30, 0.3, 0.3, 0.3, 0.05);
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(32)))
            com.jacob.jjk.sorcery.Sorcery.title(p, Component.literal("Kenjaku").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("The stitches part. That was never " + disguiseName).withStyle(ChatFormatting.GRAY));
        if (by != null && !by.isCreative() && !by.isSpectator()) super.setTarget(by);
    }

    /** A hunter's morning: he walks off, copies and all. */
    void leave(ServerLevel sl) {
        clearCopies();
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 40, 0.5, 1, 0.5, 0.02);
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(64)))
            p.sendSystemMessage(Component.literal("<Kenjaku> Morning already. Another time, then.").withStyle(ChatFormatting.DARK_RED));
        discard();
    }

    /** His arena is empty: the copies go back in, and so does he. */
    void reset() {
        uzumakiCharge = 0;
        uzumakiCopies = 0;
        clearCopies();
        disguise();
    }

    void clearCopies() {
        if (!(level() instanceof ServerLevel sl)) return;
        for (UUID id : copies) {
            Entity e = sl.getEntity(id);
            if (e != null) {
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, e.getX(), e.getY() + 1, e.getZ(), 20, 0.5, 1, 0.5, 0.02);
                e.discard();
            }
        }
        copies.clear();
    }

    /** How many of his copies are out (and forgets the rest). */
    int copiesAlive(ServerLevel sl) {
        copies.removeIf(id -> {
            Entity e = sl.getEntity(id);
            return e == null || !e.isAlive();
        });
        return copies.size();
    }

    /** Release one stored disaster beside him, never the one he released last. Null if it couldn't be placed. */
    Entity release(ServerLevel sl) {
        List<CurseType> pool = new ArrayList<>(List.of(STORED));
        pool.remove(lastReleased);
        CurseType t = pool.get(random.nextInt(pool.size()));
        CurseEntity c = ModEntities.CURSES.get(t).get().create(sl);
        if (c == null) return null;
        double a = random.nextDouble() * Math.PI * 2;
        Vec3 at = position().add(Math.cos(a) * 3, 0, Math.sin(a) * 3);
        if (!BossArena.inside(this, at)) at = position();
        c.moveTo(at.x, at.y, at.z, random.nextFloat() * 360, 0);
        c.getPersistentData().putUUID(Kenjaku.STORED_TAG, getUUID());
        c.getPersistentData().putBoolean("jjk_lured", true);   // half XP, as lured curses
        CompoundTag arena = getPersistentData().getCompound(BossArena.TAG);
        if (!arena.isEmpty()) c.getPersistentData().put(BossArena.TAG, arena.copy());   // his arena is theirs
        c.finalizeSpawn(sl, sl.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        c.setCustomName(Component.literal("Stored " + t.displayName));
        c.setPersistenceRequired();
        sl.addFreshEntity(c);
        if (sl.getEntity(c.getUUID()) == null) return null;
        copies.add(c.getUUID());
        lastReleased = t;
        if (getTarget() != null) c.setTarget(getTarget());
        sl.sendParticles(ParticleTypes.SOUL, at.x, at.y + 1, at.z, 30, 0.5, 1, 0.5, 0.05);
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.HOSTILE, 2f, 0.7f);
        return c;
    }

    static double sq(double d) {
        return d * d;
    }

    /** Gravity: every player near him is slammed to the ground and held there; anyone flying drops. */
    public int gravity(ServerLevel sl, List<? extends Player> players) {
        double r = ServerConfig.get(ServerConfig.KENJAKU_GRAVITY_RANGE, 10);
        int ticks = (int) Math.round(ServerConfig.get(ServerConfig.KENJAKU_GRAVITY_SECONDS, 2) * 20);
        int hit = 0;
        for (Player p : players) {
            if (!Kenjaku.atRisk(p) || p.distanceToSqr(this) > r * r) continue;
            float dmg = (float) ServerConfig.get(ServerConfig.KENJAKU_GRAVITY_DAMAGE, 3);
            if (dmg > 0) p.hurt(damageSources().mobAttack(this), dmg);   // (first, so its knockback doesn't undo the slam)
            p.stopFallFlying();
            p.setDeltaMovement(p.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -3, 0));
            p.hurtMarked = true;
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, ticks, 5, false, true));
            p.getPersistentData().putLong(Kenjaku.PINNED, sl.getGameTime() + ticks);
            sl.sendParticles(ParticleTypes.CRIT, p.getX(), p.getY() + 0.2, p.getZ(), 20, 0.5, 0.1, 0.5, 0.1);
            hit++;
        }
        sl.sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 0.3, getZ(), 1, 0, 0, 0, 0);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2f, 0.4f);
        return hit;
    }

    /** Maximum: Uzumaki: he swallows every copy he has out and starts the charge. */
    public int uzumakiStart(ServerLevel sl) {
        int n = 0;
        for (UUID id : copies) {
            Entity e = sl.getEntity(id);
            if (e == null || !e.isAlive()) continue;
            sl.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 1, e.getZ(), 30, 0.5, 1, 0.5, 0.05);
            e.discard();
            n++;
        }
        copies.clear();
        uzumakiCopies = n;
        uzumakiCharge = 20;
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.HOSTILE, 2f, 0.7f);
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(48)))
            p.displayClientMessage(Component.literal("Kenjaku: \"Maximum: Uzumaki.\"").withStyle(ChatFormatting.DARK_PURPLE), true);
        return n;
    }

    /** The beam: everything in a line toward where he's looking, 40 blocks out, damage by how many curses went in. */
    public float uzumakiDamage() {
        return (float) (ServerConfig.get(ServerConfig.KENJAKU_UZUMAKI_BASE, 5) + uzumakiCopies * ServerConfig.get(ServerConfig.KENJAKU_UZUMAKI_PER_COPY, 8));
    }

    void uzumakiFire(ServerLevel sl) {
        Vec3 from = getEyePosition();
        Vec3 dir = getTarget() != null ? getTarget().getEyePosition().subtract(from).normalize() : getLookAngle();
        float dmg = uzumakiDamage();
        for (int i = 1; i <= 40; i++) {
            Vec3 at = from.add(dir.scale(i));
            sl.sendParticles(i % 2 == 0 ? ParticleTypes.DRAGON_BREATH : ParticleTypes.SCULK_SOUL, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0.01);
        }
        for (LivingEntity v : victims(getBoundingBox().expandTowards(dir.scale(40)).inflate(1.5))) {
            Vec3 c = center(v), rel = c.subtract(from);
            double along = rel.dot(dir);
            if (along < 0 || along > 40 || rel.subtract(dir.scale(along)).length() > 1.6) continue;
            v.hurt(damageSources().mobAttack(this), dmg);
        }
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.5f, 0.6f);
        uzumakiCopies = 0;
    }

    @Override
    public void setTarget(LivingEntity target) {
        super.setTarget(disguised() ? null : target);   // disguised, he notices nobody
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && disguised() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            Player p = JoinProtection.ownerOf(source.getEntity() != null ? source.getEntity() : source.getDirectEntity());
            if (p != null) reveal(p);
            return false;   // nothing lands before the reveal
        }
        return super.hurt(source, amount);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sl)) return;
        if (disguised()) {
            if (bossBar != null && bossBar.isVisible()) bossBar.setVisible(false);
            getNavigation().stop();
            if (tickCount % 5 == 0) nearReveal(sl.players());
            return;
        }
        tickFight(sl, sl.getGameTime(), sl.players());
    }

    /** A player who comes close gives him away. */
    public void nearReveal(List<? extends Player> players) {
        double r = ServerConfig.get(ServerConfig.KENJAKU_REVEAL_RANGE, 6);
        for (Player p : players)
            if (Kenjaku.atRisk(p) && p.distanceToSqr(this) <= r * r) {
                reveal(p);
                return;
            }
    }

    /** One tick of the revealed fight; players passed in so the checks can use fake players. */
    public void tickFight(ServerLevel sl, long now, List<? extends Player> players) {
        if (!isAlive()) return;
        if (hunter && now % 20 == 0) {
            boolean night = Kenjaku.night(sl);
            boolean aggro = getTarget() instanceof Player p && Kenjaku.atRisk(p) && p.distanceToSqr(this) < 48 * 48;
            if (night || aggro || BossArena.inCombat(this, now)) calmSince = 0;
            else if (calmSince == 0) calmSince = now;
            else if (now - calmSince >= Math.round(ServerConfig.get(ServerConfig.KENJAKU_HUNT_LEAVE_MINUTES, 5) * 1200)) {
                leave(sl);
                return;
            }
        }
        if (!hunter && now % 20 == 0) {
            boolean anyone = false;
            for (Player p : players) if (Kenjaku.atRisk(p) && BossArena.inside(this, p.position())) anyone = true;
            if (anyone) emptySince = 0;
            else if (emptySince == 0) emptySince = now;
            else if (now - emptySince >= Math.round(ServerConfig.get(ServerConfig.BOSS_RETARGET_SECONDS, 6) * 20)) {
                reset();
                return;
            }
        }
        if (uzumakiCharge > 0) {   // charging: standing still, the swallowed curses spiralling in his hands
            getNavigation().stop();
            if (getTarget() != null) lookAt(getTarget(), 60, 60);
            Vec3 hand = position().add(getLookAngle().scale(0.8)).add(0, 1.3, 0);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, hand.x, hand.y, hand.z, 12, 0.3, 0.3, 0.3, 0.2);
            if (--uzumakiCharge == 0) uzumakiFire(sl);
            return;
        }
        if (emptySince == 0 && getTarget() != null && now >= gravityReady && getTarget().distanceToSqr(this) <= sq(ServerConfig.get(ServerConfig.KENJAKU_GRAVITY_RANGE, 10))) {
            gravity(sl, players);
            gravityReady = now + Math.round(ServerConfig.get(ServerConfig.KENJAKU_GRAVITY_COOLDOWN, 30) * 20);
        }
        if (emptySince == 0 && getTarget() != null && now >= uzumakiReady && getHealth() < getMaxHealth() * ServerConfig.get(ServerConfig.KENJAKU_UZUMAKI_HEALTH, 0.3)
                && copiesAlive(sl) > 0) {
            uzumakiStart(sl);
            uzumakiReady = now + Math.round(ServerConfig.get(ServerConfig.KENJAKU_UZUMAKI_COOLDOWN, 30) * 20);
            return;
        }
        if (emptySince == 0 && (!hunter || getTarget() != null) && now >= nextRelease && copiesAlive(sl) < ServerConfig.get(ServerConfig.KENJAKU_MAX_COPIES, 2)) {
            if (release(sl) != null) nextRelease = now + Math.round(ServerConfig.get(ServerConfig.KENJAKU_RELEASE_SECONDS, 20) * 20);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide) clearCopies();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel sl) {
            clearCopies();
            Kenjaku.forget(sl.getServer(), getUUID());
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("kj_disguised", disguised());
        skin().ifPresent(id -> tag.putUUID("kj_skin", id));
        tag.putString("kj_name", disguiseName);
        tag.putBoolean("kj_hunter", hunter);
        if (lastReleased != null) tag.putString("kj_last", lastReleased.id);
        ListTag l = new ListTag();
        for (UUID id : copies) l.add(NbtUtils.createUUID(id));
        tag.put("kj_copies", l);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("kj_skin")) entityData.set(SKIN, Optional.of(tag.getUUID("kj_skin")));
        if (tag.contains("kj_name")) disguiseName = tag.getString("kj_name");
        hunter = tag.getBoolean("kj_hunter");
        lastReleased = CurseType.byId(tag.getString("kj_last"));
        copies.clear();
        for (Tag t : tag.getList("kj_copies", Tag.TAG_INT_ARRAY)) copies.add(NbtUtils.loadUUID(t));
        if (!tag.contains("kj_disguised") || tag.getBoolean("kj_disguised")) disguise();
        else {
            entityData.set(DISGUISED, false);
            if (bossBar != null) bossBar.setVisible(true);
        }
    }
}
