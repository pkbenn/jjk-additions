package com.jacob.jjk.shadows;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mahoraga: the strongest of the Ten Shadows. Every kind of harm that lands on it is studied: after a few hits of the
 * same kind it adapts (its plates ratchet into a new arrangement and one of the eight seals on its chest burns alight),
 * and that kind does less each time, until it does nothing at all. Adapting also mends it a little.
 *
 * Untamed, calling it begins a ritual nobody is meant to survive: anyone else nearby is dragged in, and once others are
 * involved it can no longer be tamed. It just fights everyone, and outlasts its summoner for a while if they fall.
 */
public class MahoragaEntity extends ShikigamiEntity {
    public static final int HITS_TO_ADAPT = 4, MAX_LEVEL = 4, SEALS = 8, ADAPT_TICKS = 30;
    /** Damage taken from a kind of harm it has adapted to this many times. */
    static final float[] RESIST = {1f, 0.6f, 0.3f, 0.1f, 0f};
    private static final EntityDataAccessor<Integer> SEALS_LIT = SynchedEntityData.defineId(MahoragaEntity.class, EntityDataSerializers.INT);

    final Map<String, Integer> hits = new HashMap<>(), levels = new HashMap<>();
    String adapting;
    int adaptIn = -1, slamCd = 60, slamIn = -1, leapCd = 40;
    /** Fights everyone around it: the ritual was voided, or its summoner is gone. */
    boolean rampage;

    public MahoragaEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attrs() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 16).add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.ARMOR, 10)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 48).add(Attributes.STEP_HEIGHT, 1.6);
    }

    @Override
    public Shiki kind() {
        return Shiki.MAHORAGA;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(SEALS_LIT, 0);
    }

    /** How many of the eight seals on its chest are lit (one per adaptation). */
    public int sealsLit() {
        return entityData.get(SEALS_LIT);
    }

    @Override
    protected int riseTicks() {
        return 32;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("slam", "adapt", "roar");
    }

    @Override
    protected void addAttackGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
    }

    @Override
    protected double followDistance() {
        return 6;
    }

    // ---------------------------------------------------------------- adaptation

    /** What counts as "the same kind of harm": the damage type, and what delivered it if that wasn't the attacker itself. */
    static String harmKind(DamageSource src) {
        String k = src.type().msgId();
        Entity direct = src.getDirectEntity();
        if (direct != null && direct != src.getEntity()) k += ":" + EntityType.getKey(direct.getType()).getPath();
        return k;
    }

    public int adaptation(DamageSource src) {
        return levels.getOrDefault(harmKind(src), 0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        String k = harmKind(source);
        int lv = levels.getOrDefault(k, 0);
        if (lv >= MAX_LEVEL) {   // fully adapted: it doesn't even flinch
            super.hurt(source, 0);   // (still lets the ritual notice who struck it)
            if (level() instanceof ServerLevel sl) Fx.at(sl, FxType.ADAPT, position().add(0, 2.4, 0), Vec3.ZERO, 0);
            return false;
        }
        boolean landed = super.hurt(source, amount * RESIST[lv]);
        if (landed && adapting == null) {
            int n = hits.merge(k, 1, Integer::sum);
            if (n >= HITS_TO_ADAPT) {
                adapting = k;
                adaptIn = ADAPT_TICKS;
                playAction("adapt");
            }
        }
        return landed;
    }

    /** Infinity stopped one of its blows: like any harm, enough of them and it adapts. */
    public void struggleWithInfinity() {
        if (adapting != null || adaptedToInfinity()) return;
        int n = hits.merge("infinity", 1, Integer::sum);
        if (n >= HITS_TO_ADAPT) {
            adapting = "infinity";
            adaptIn = ADAPT_TICKS;
            playAction("adapt");
        }
    }

    public boolean adaptedToInfinity() {
        return levels.getOrDefault("infinity", 0) > 0;
    }

    void finishAdapting() {
        String k = adapting;
        adapting = null;
        hits.put(k, 0);
        int lv = levels.merge(k, 1, Integer::sum);
        entityData.set(SEALS_LIT, Math.min(SEALS, sealsLit() + 1));
        heal(getMaxHealth() * 0.08f);
        playSound(ModSounds.MAHORAGA_ADAPT.get(), 2.2f, 1f);
        if (level() instanceof ServerLevel sl) {
            Fx.at(sl, FxType.ADAPT, position().add(0, 2.4, 0), Vec3.ZERO, Math.min(SEALS, sealsLit()));
            String what = describe(k);
            Component msg = Component.literal("Mahoraga adapts to " + what + (lv >= MAX_LEVEL ? ". It no longer works at all." : "."))
                    .withStyle(ChatFormatting.GOLD);
            for (ServerPlayer p : sl.players()) if (p.distanceToSqr(this) < 40 * 40) p.displayClientMessage(msg, true);
        }
    }

    static String describe(String k) {
        String[] parts = k.split(":");
        String base = switch (parts[0]) {
            case "player" -> "your blows";
            case "infinity" -> "Infinity";
            case "mob" -> "claws and fists";
            case "indirectMagic", "magic", "jjk.technique", "jjk.hollow_purple" -> "cursed techniques";
            case "explosion", "explosion.player" -> "explosions";
            case "arrow", "trident", "thrown" -> "projectiles";
            case "inFire", "onFire", "lava" -> "fire";
            case "lightningBolt" -> "lightning";
            default -> parts[0];
        };
        return parts.length > 1 ? base + " (" + parts[1].replace('_', ' ') + ")" : base;
    }

    // ---------------------------------------------------------------- fighting

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        if (adaptIn > 0 && --adaptIn == 0) finishAdapting();
        if (slamCd > 0) slamCd--;
        if (leapCd > 0) leapCd--;
        if (rampage && tickCount % 10 == 0) pickRampageTarget();
        LivingEntity t = getTarget();
        if (slamIn > 0 && --slamIn == 0) slam();
        if (t == null || !usable(t) || slamIn > 0 || adaptIn > 0) return;
        double d = distanceToSqr(t);
        if (slamCd <= 0 && (d < 20 || victims(5.5).size() >= 2)) {   // both fists into the ground
            playAction("slam");
            slamIn = 17;
            slamCd = 110;
            getNavigation().stop();
        } else if (leapCd <= 0 && onGround() && d > 100 && d < 900) {   // closes distance in one bound
            Vec3 to = t.position().subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z).normalize();
            setDeltaMovement(flat.scale(Math.min(1.6, Math.sqrt(d) * 0.09)).add(0, 0.75, 0));
            hasImpulse = true;
            leapCd = 90;
            if (random.nextInt(3) == 0) {
                playAction("roar");
                playSound(ModSounds.MAHORAGA_ROAR.get(), 2.5f, 1f);
            }
        }
    }

    List<LivingEntity> victims(double r) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 2, r),
                e -> e != this && e.isAlive() && !friendly(e) && usable(e) && (wild || rampage || !(e instanceof Player p && p == owner)));
    }

    /** JJK Additions: just under Sukuna at Special Grade, gradeScale's fraction of that below it. */
    @Override
    protected double baseHealth(double base, double scale) {
        double share = com.jacob.jjk.config.CurseNumbers.get("shikigami.mahoragaShare") * scale / com.jacob.jjk.config.CurseNumbers.gradeScale(4);
        return com.jacob.jjk.curse.CurseScaling.sukunaHealth() * Math.min(0.99, share);
    }

    void slam() {
        if (!(level() instanceof ServerLevel sl)) return;
        Vec3 c = position().add(getLookAngle().multiply(1, 0, 1).normalize().scale(1.5));
        Fx.at(sl, FxType.SLAM, c, Vec3.ZERO, 5.5f);
        com.jacob.jjk.world.Terrain.groundCrater(sl, c, 3.2, 1.4, this, com.jacob.jjk.world.Terrain.STONE);
        com.jacob.jjk.domain.Domains.impact(sl, c, 5.5, 45, null);
        playSound(ModSounds.MAHORAGA_SLAM.get(), 3f, 1f);
        for (LivingEntity e : victims(5.5)) {
            if (!wild && !rampage && (e == owner || e instanceof ShikigamiEntity s && s.owner == owner)) continue;
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize();
            if (e.hurt(damageSources().mobAttack(this), (float) (14 * (wild ? 1 : com.jacob.jjk.config.CurseNumbers.get("shikigami.damage"))))) {
                e.setDeltaMovement(away.scale(0.9).add(0, 0.6, 0));
                e.hurtMarked = true;
                if (!wild && owner != null) e.setLastHurtByPlayer(owner);
            }
        }
    }

    /** Rampaging: whoever is closest (its summoner included), sticking with a target it already has if it's still near. */
    void pickRampageTarget() {
        LivingEntity cur = getTarget();
        if (cur != null && cur.isAlive() && usable(cur) && cur.distanceToSqr(this) < 24 * 24) return;
        LivingEntity best = null;
        double bd = 32 * 32;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(32),
                e -> e != this && e.isAlive() && usable(e) && !(e instanceof MahoragaEntity) && (e instanceof Player || e instanceof Enemy || e instanceof ShikigamiEntity))) {
            double dd = e.distanceToSqr(this);
            if (dd < bd) {
                bd = dd;
                best = e;
            }
        }
        setTarget(best);
    }

    public boolean isRampaging() {
        return rampage;
    }

    void startRampage() {
        rampage = true;
        pickRampageTarget();
    }

    @Override
    public boolean friendly(Entity e) {
        if (rampage) return false;
        return super.friendly(e);
    }

    @Override
    protected void wildRetarget() {
        if (!rampage) super.wildRetarget();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) playSound(ModSounds.MAHORAGA_STEP.get(), 1.5f, 0.6f);
        return hit;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(ModSounds.MAHORAGA_STEP.get(), 0.9f, 0.9f + random.nextFloat() * 0.2f);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return ModSounds.MAHORAGA_STEP.get();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.MAHORAGA_ROAR.get();
    }
}
