package com.jacob.jjk.sukuna;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.world.Terrain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Ryomen Sukuna, the King of Curses, in a body of his own. He comes two ways: called up by fingers offered at a
 * Finger Altar, or tearing himself out of a vessel who has eaten all twenty.
 *
 * He fights with Shrine. Dismantle is thrown at range; Cleave cuts anything that comes close, harder the tougher it
 * is; he blinks after anyone who backs off. Below 60% he draws Fuga, the flame arrow. Below 35% he opens Malevolent
 * Shrine: a domain with no barrier, standing in the world, where cuts rain on everything within 24 blocks for 15
 * seconds. A Simple Domain keeps them off you, and having no cursed energy at all means they can't find you.
 */
public class SukunaEntity extends CurseEntity {
    public static final int EMERGE_TICKS = 60, SIGN_TICKS = 40, SHRINE_TICKS = 300, SHRINE_RADIUS = 24;
    public static final float PHASE_2 = 0.6f, PHASE_3 = 0.35f;
    /** Fingers he takes back from a vessel who loses to him. */
    public static final int VESSEL_TOLL = 5;

    private int emerging = EMERGE_TICKS;
    private int dismantleCd = 30, cleaveCd = 0, dashCd = 60, fugaCd = 160, shrineCd = 0;
    private int fugaCharge;
    private int sign;
    private float signHurt;
    private int shrineLeft;
    private Vec3 shrineCenter;
    private int alone;
    private UUID vessel;
    private boolean ritual;

    public SukunaEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 300;
        setPersistenceRequired();
    }

    @Override
    public CurseType curseType() {
        return CurseType.SUKUNA;
    }

    @Override
    protected List<String> abilityAnims() {
        return List.of("dismantle", "cleave", "fuga", "shrine", "emerge");
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.RED;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900 * CurseEntity.HP_SCALE)
                .add(Attributes.ATTACK_DAMAGE, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ARMOR, 14)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 48)
                .add(Attributes.STEP_HEIGHT, 1.2);
    }

    @Override
    protected void registerGoals() {
        addBaseGoals();
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.15, true));
    }

    // ---------------------------------------------------------------- arrival

    /** A vessel who has just eaten the twentieth finger: he tears himself out of them. */
    public static SukunaEntity fromVessel(ServerPlayer p) {
        SukunaEntity s = spawn(p.serverLevel(), p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(4)));
        if (s == null) return null;
        s.vessel = p.getUUID();
        s.setTarget(p);
        p.setHealth(Math.max(1, p.getHealth() * 0.5f));
        Sorcery.title(p, Component.literal("THE KING OF CURSES").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                Component.literal("All twenty fingers. He tears himself out of you.").withStyle(ChatFormatting.RED));
        Fx.on(p, FxType.TAKEOVER_START);
        return s;
    }

    /** Called up at an altar. */
    public static SukunaEntity fromRitual(ServerLevel level, Vec3 at) {
        SukunaEntity s = spawn(level, at);
        if (s != null) s.ritual = true;
        return s;
    }

    static SukunaEntity spawn(ServerLevel level, Vec3 at) {
        SukunaEntity s = ModEntities.<SukunaEntity>type(CurseType.SUKUNA).create(level);
        if (s == null) return null;
        BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(at));
        double y = Math.abs(top.getY() - at.y) < 6 ? top.getY() : at.y;
        s.moveTo(at.x, y, at.z, level.random.nextFloat() * 360, 0);
        level.addFreshEntity(s);
        s.playAction("emerge");
        Fx.at(level, FxType.SUKUNA_EMERGE, s.position(), Vec3.ZERO, EMERGE_TICKS);
        level.playSound(null, at.x, at.y, at.z, ModSounds.SUKUNA_EMERGE.get(), SoundSource.HOSTILE, 4f, 1f);
        for (ServerPlayer o : level.getPlayers(o -> o.distanceToSqr(at) < 96 * 96))
            Sorcery.title(o, Component.literal("Ryomen Sukuna").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("The King of Curses has a body of his own").withStyle(ChatFormatting.GRAY));
        return s;
    }

    // ---------------------------------------------------------------- the fight

    float hp() {
        return getHealth() / getMaxHealth();
    }

    public int phase() {
        return hp() > PHASE_2 ? 1 : hp() > PHASE_3 ? 2 : 3;
    }

    public boolean shrineOpen() {
        return shrineLeft > 0;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (emerging > 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;   // not here yet
        boolean hit = super.hurt(source, amount);
        if (hit && sign > 0 && (signHurt += amount) >= getMaxHealth() * 0.03f) breakSign();
        return hit;
    }

    void breakSign() {
        sign = 0;
        shrineCd = 600;
        Fx.onDir(this, FxType.DOMAIN_CAST, new Vec3(0, 0, 0), -1);
        level().playSound(null, getX(), getY(), getZ(), ModSounds.BARRIER_HIT.get(), SoundSource.HOSTILE, 2f, 0.6f);
        for (ServerPlayer o : ((ServerLevel) level()).getPlayers(o -> o.distanceTo(this) < 32))
            Sorcery.bar(o, "Sukuna's hand sign is broken!", ChatFormatting.GOLD);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel sl)) return;
        if (emerging > 0) {
            emerging--;
            getNavigation().stop();
            return;
        }
        if (shrineLeft > 0) tickShrine(sl);
        if (dismantleCd > 0) dismantleCd--;
        if (cleaveCd > 0) cleaveCd--;
        if (dashCd > 0) dashCd--;
        if (fugaCd > 0) fugaCd--;
        if (shrineCd > 0) shrineCd--;
        leaveIfAlone(sl);
        if (isSealed()) {
            fugaCharge = 0;
            return;
        }
        LivingEntity t = getTarget();
        if (sign > 0) {   // forming the sign: still, and open to being broken
            getNavigation().stop();
            if (t != null) lookAt(t, 30, 30);
            if (--sign == 0) openShrine(sl);
            return;
        }
        if (t == null || !t.isAlive()) return;
        if (fugaCharge > 0) {   // drawing the bow
            getNavigation().stop();
            lookAt(t, 30, 30);
            if (--fugaCharge == 0) fireFuga(sl, t);
            return;
        }
        double dist = distanceTo(t);
        boolean sees = hasLineOfSight(t);
        if (phase() == 3 && shrineCd <= 0 && shrineLeft <= 0 && dist < SHRINE_RADIUS) {
            sign = SIGN_TICKS;
            signHurt = 0;
            playAction("shrine");
            Fx.onDir(this, FxType.DOMAIN_CAST, new Vec3(0, 0, 0), SIGN_TICKS);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.DOMAIN_CAST.get(), SoundSource.HOSTILE, 3f, 0.7f);
            for (ServerPlayer o : sl.getPlayers(o -> o.distanceTo(this) < 40))
                Sorcery.bar(o, "Sukuna forms a hand sign - break it, or get a Simple Domain up!", ChatFormatting.DARK_RED);
            return;
        }
        if (phase() >= 2 && fugaCd <= 0 && dist > 6 && dist < 30 && sees) {
            fugaCharge = 30;
            fugaCd = 360 + random.nextInt(120);
            playAction("fuga");
            telegraph(t, 30);
            Fx.on(this, FxType.FUGA_CHARGE, 30);
            sl.playSound(null, getX(), getY(), getZ(), ModSounds.FUGA_CHARGE.get(), SoundSource.HOSTILE, 2.5f, 1f);
            return;
        }
        if (dist > 12 && dashCd <= 0) {
            Shrine.flashStep(this, t, 3);
            dashCd = 70 + random.nextInt(40);
            dismantleCd = Math.min(dismantleCd, 6);
        }
        if (dist <= 4.5 && cleaveCd <= 0) {
            playAction("cleave");
            cleaveCd = 34;
            CurseTasks.later(sl, 6, () -> {
                if (isAlive() && t.isAlive() && t.distanceTo(this) <= 5) Shrine.cleave(this, t, 14, 0.06f);
            });
        } else if (dist > 3 && dist < 28 && sees && dismantleCd <= 0) {
            playAction("dismantle");
            telegraph(t, 6);
            dismantleCd = (phase() == 3 ? 22 : 36) + random.nextInt(14);
            CurseTasks.later(sl, 6, () -> {
                if (isAlive() && t.isAlive()) Shrine.dismantle(this, t, phase() == 3 ? 12 : 10);
            });
        }
    }

    void fireFuga(ServerLevel sl, LivingEntity t) {
        Vec3 from = getEyePosition();
        Vec3 aim = t.position().add(t.getDeltaMovement().multiply(6, 0, 6));   // leads a running target a little
        double len = aim.distanceTo(from);
        int flight = Math.max(4, (int) (len / 1.8));
        Fx.at(sl, FxType.FUGA_ARROW, from, aim.subtract(from), flight);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.FUGA_RELEASE.get(), SoundSource.HOSTILE, 3f, 1f);
        CurseTasks.later(sl, flight, () -> {
            float r = 4.5f;
            Fx.at(sl, FxType.FUGA_BURST, aim, Vec3.ZERO, r);
            com.jacob.jjk.cine.Cinematics.impact(sl, aim, 0.9f);
            sl.playSound(null, aim.x, aim.y, aim.z, ModSounds.FUGA_BURST.get(), SoundSource.HOSTILE, 4f, 1f);
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(aim, aim).inflate(r), e -> e != this && e.isAlive())) {
                double d = e.position().distanceTo(aim);
                if (d > r) continue;
                e.invulnerableTime = 0;
                e.hurt(JjkDamage.tag(JjkDamage.technique(this, this)), (float) (26 * (1 - d / (r * 1.4))));
                e.igniteForSeconds(6);
                e.setDeltaMovement(e.position().subtract(aim).normalize().scale(1.2).add(0, 0.5, 0));
                e.hurtMarked = true;
            }
            Terrain.crater(sl, aim, 3.0, 1.6, this, Terrain.SOFT);
        });
    }

    void openShrine(ServerLevel sl) {
        shrineLeft = SHRINE_TICKS;
        shrineCenter = position();
        shrineCd = 1800;
        Fx.at(sl, FxType.MALEVOLENT_SHRINE, shrineCenter, new Vec3(SHRINE_RADIUS, 0, 0), SHRINE_TICKS, 160);
        com.jacob.jjk.cine.Cinematics.impact(sl, shrineCenter, 1f);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.SHRINE_OPEN.get(), SoundSource.HOSTILE, 6f, 1f);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.SUKUNA_LAUGH.get(), SoundSource.HOSTILE, 3f, 0.9f);
        for (ServerPlayer o : sl.getPlayers(o -> o.position().distanceTo(shrineCenter) < SHRINE_RADIUS + 16))
            Sorcery.title(o, Component.literal("Domain Expansion").withStyle(ChatFormatting.DARK_RED),
                    Component.literal("Malevolent Shrine").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
    }

    /** The shrine stands: everything in reach is cut, over and over. The ground too. */
    void tickShrine(ServerLevel sl) {
        int age = SHRINE_TICKS - shrineLeft--;
        if (age < 10) return;   // it settles first
        float r = SHRINE_RADIUS;
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(shrineCenter, shrineCenter).inflate(r, 12, r),
                e -> e != this && e.isAlive() && e.position().distanceTo(shrineCenter) <= r && Shrine.exposed(e))) {
            int phase = Math.floorMod(e.getUUID().hashCode(), 8);
            if ((age + phase) % 8 == 0) {
                e.invulnerableTime = 0;
                if (e.hurt(JjkDamage.tag(JjkDamage.technique(this, this)), 2.5f))
                    Fx.at(sl, FxType.DISMANTLE, e.position().add(0, e.getBbHeight() / 2, 0), Vec3.ZERO, e.getBbHeight());
            }
            if ((age + phase * 5) % 40 == 0) Shrine.cleave(this, e, 4, 0.03f);
        }
        if (age % 3 == 0) for (int i = 0; i < 2; i++) {   // the ground is sliced too (it heals later)
            double a = random.nextDouble() * Math.PI * 2, d = 3 + random.nextDouble() * (r - 3);
            BlockPos b = sl.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(shrineCenter.add(Math.cos(a) * d, 0, Math.sin(a) * d))).below();
            Terrain.breakAt(sl, b, this, Terrain.STONE, false);
        }
        if (age % 12 == 0) {
            double a = random.nextDouble() * Math.PI * 2, d = random.nextDouble() * r;
            sl.playSound(null, shrineCenter.x + Math.cos(a) * d, shrineCenter.y, shrineCenter.z + Math.sin(a) * d, ModSounds.SHRINE_RAIN.get(), SoundSource.HOSTILE, 1.6f, 1f);
        }
    }

    /** Nobody to fight for a minute: he goes elsewhere (and an altar's offering goes with him). */
    void leaveIfAlone(ServerLevel sl) {
        if (tickCount % 20 != 0) return;
        boolean anyone = !sl.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < 64 * 64).isEmpty();
        alone = anyone ? 0 : alone + 1;
        if (alone >= 60) depart(sl, "Sukuna loses interest and is gone.");
    }

    void depart(ServerLevel sl, String why) {
        Fx.at(sl, FxType.SUKUNA_EMERGE, position(), Vec3.ZERO, -1);
        sl.playSound(null, getX(), getY(), getZ(), ModSounds.SUKUNA_LAUGH.get(), SoundSource.HOSTILE, 3f, 0.85f);
        for (ServerPlayer o : sl.getPlayers(o -> o.distanceToSqr(this) < 128 * 128)) Sorcery.bar(o, why, ChatFormatting.DARK_RED);
        discard();
    }

    /** A vessel went down fighting him: he takes some of himself back, and leaves laughing. */
    public static void onVesselDied(ServerPlayer p) {
        for (SukunaEntity s : p.serverLevel().getEntitiesOfClass(SukunaEntity.class, p.getBoundingBox().inflate(128), s -> p.getUUID().equals(s.vessel))) {
            SorcererData d = Sorcery.data(p);
            d.fingers = Math.max(0, d.fingers - VESSEL_TOLL);
            Sorcery.applyAttributes(p, d);
            p.sendSystemMessage(Component.literal("Sukuna takes " + VESSEL_TOLL + " of his fingers back from you (" + d.fingers + "/20).").withStyle(ChatFormatting.DARK_RED));
            s.depart(p.serverLevel(), "Sukuna laughs, and is gone.");
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel sl)) return;
        shrineLeft = 0;
        com.jacob.jjk.quest.Milestones.grantNear(sl, position(), 48, com.jacob.jjk.quest.Milestones.SUKUNA_DEFEATED);
        // JJK Additions: called up (altar or remnant) he rarely leaves one; torn out of a vessel he leaves 1-2.
        int fingers = !ritual && !com.jacob.jjk.world.Respawns.calledBack(this) ? 1 + random.nextInt(2) : com.jacob.jjk.world.Respawns.calledFinger(random) ? 1 : 0;
        for (int i = 0; i < fingers; i++)
            sl.addFreshEntity(new ItemEntity(sl, getX(), getY() + 1, getZ(), new ItemStack(ModItems.SUKUNA_FINGER.get())));
        if (vessel != null && sl.getServer().getPlayerList().getPlayer(vessel) instanceof ServerPlayer p)
            Sorcery.title(p, Component.literal("You won").withStyle(ChatFormatting.GOLD), Component.literal("The fingers are yours. For now.").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (vessel != null) tag.putUUID("vessel", vessel);
        tag.putBoolean("ritual", ritual);
        tag.putInt("shrineCd", shrineCd);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        vessel = tag.hasUUID("vessel") ? tag.getUUID("vessel") : null;
        ritual = tag.getBoolean("ritual");
        shrineCd = tag.getInt("shrineCd");
        emerging = 0;
    }

    // ---------------------------------------------------------------- test hooks
    public boolean emerging() {
        return emerging > 0;
    }

    public void skipEmerge() {
        emerging = 0;
    }

    public boolean signing() {
        return sign > 0;
    }

    public UUID vessel() {
        return vessel;
    }
}
