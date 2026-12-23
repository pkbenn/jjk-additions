package com.jacob.jjk.curse;

import com.jacob.jjk.domain.Domains;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Special Grade: what hatched from the cocoon in the crimson forest. It cuts time into frames: when the frame closes,
 * whoever moves is stuck in it for a second. Its domain (Time Cell Moon Palace) makes the frames come faster.
 */
public class FrameboundHeirEntity extends SkilledCurse {
    /** How long a frame stays shut, in ticks, and how far you can drift in it without counting as moving. */
    static final int FRAME = 12;
    static final double DRIFT = 0.3;
    private int frame;

    public FrameboundHeirEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.FRAMEBOUND_HEIR;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2200, 28, 0.34, 6, 64);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.WHITE;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("frame", 26, 150, 0, 20, ModSounds.REEL_RATTLE, t -> close()),
                new Skill("dash", 14, 70, 4, 22, ModSounds.HAND_SIGN, this::dash),
                new Skill("flurry", 10, 60, 0, 4.5, ModSounds.SWING_HEAVY, t -> {
                    for (int i = 0; i < 3; i++) CurseTasks.later(sl(), 1 + i * 6, () -> {
                        if (!isAlive()) return;
                        Vec3 to = t.position().subtract(position()).multiply(1, 0, 1), at = position().add(to.normalize().scale(1.8));
                        hitRound(at, 2.4, 2.5, n("flurryDamage"), 0);
                        sl().sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 1.3, at.z, 3, 0.7, 0.4, 0.7, 0);
                        playSound(ModSounds.SWING_LIGHT.get(), 1.2f, 0.8f);
                    });
                }));
    }

    @Override
    protected double pace() {
        return level().dimension() == Domains.DIM || Domains.owned(this) != null ? n("domainPace") : 1;
    }

    @Override
    protected boolean busy() {
        return frame > 0 || super.busy();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        return frame <= 0 && super.doHurtTarget(target);   // it doesn't shove anyone who is holding still
    }

    @Override
    protected void started(String anim, LivingEntity t) {
        if (anim.equals("frame")) for (ServerPlayer p : near()) Sorcery.title(p, Component.empty(), Component.literal("HOLD STILL").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
    }

    private List<ServerPlayer> near() {
        double r = n("frameRadius");
        return sl().getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(r), p -> validTarget(p) && p.distanceToSqr(this) <= r * r);
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (anim.equals("frame")) {
            getNavigation().stop();
            if (left % 6 == 0) {   // the shutter counts down round everyone it can reach
                for (ServerPlayer p : near()) ring(p.position(), 0.4 + left * 0.08, ParticleTypes.END_ROD);
                playSound(ModSounds.GATE_TICK.get(), 1.6f, 1.6f - left * 0.02f);
            }
        } else if (anim.equals("dash") && t != null && left % 4 == 0) line(position().add(0, 1, 0), beyond(t.position()).add(0, 1, 0), ParticleTypes.CRIT, 0.8);
    }

    /** The frame closes: whoever moves in the next half second is caught. */
    private void close() {
        frame = FRAME;
        playSound(ModSounds.SHUTTER_SLAM.get(), 2f, 1.3f);
        Map<ServerPlayer, Vec3> still = new HashMap<>();
        Set<ServerPlayer> caught = new HashSet<>();
        for (ServerPlayer p : near()) {
            still.put(p, p.position());
            Fx.on(p, FxType.FRAME, 6);
        }
        for (int i = 1; i <= FRAME; i++) CurseTasks.later(sl(), i, () -> {
            if (!isAlive()) return;
            still.forEach((p, at) -> {
                if (caught.contains(p) || p.level() != level() || !validTarget(p) || p.position().subtract(at).horizontalDistance() < DRIFT && Math.abs(p.getY() - at.y) < 0.6) return;
                caught.add(p);
                Stun.apply(p, seconds("frozenSeconds"), this);
                Fx.on(p, FxType.FRAME, seconds("frozenSeconds"));
                hit(p, n("frameDamage"));
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.FRAME_FREEZE.get(), SoundSource.HOSTILE, 1.4f, 1f);
            });
        });
    }

    private Vec3 beyond(Vec3 at) {
        Vec3 d = at.subtract(position()).multiply(1, 0, 1);
        return at.add(d.lengthSqr() < 0.01 ? Vec3.ZERO : d.normalize().scale(3));
    }

    /** Twenty-four poses drawn in one breath: straight through where they stood. */
    private void dash(LivingEntity t) {
        Vec3 from = position(), to = beyond(aimed(t));
        Vec3 land = floor(to.add(0, 1.2, 0));
        Fx.onDir(this, FxType.PROJ_DASH, to.subtract(from), 6);
        playSound(ModSounds.PROJ_DASH.get(), 1.6f, 0.8f);
        AABB path = new AABB(from, to).inflate(2, 2.5, 2);
        for (LivingEntity e : victims(path)) {
            Vec3 a = from.add(0, 1, 0), b = to.add(0, 1, 0);
            if (e.getBoundingBox().inflate(0.9).clip(a, b).isPresent()) hit(e, n("dashDamage"));
        }
        if (Math.abs(land.y - from.y) < 5 && BossArena.inside(this, land)) jumpTo(land);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (frame > 0) {
            frame--;
            getNavigation().stop();
        }
    }
}
