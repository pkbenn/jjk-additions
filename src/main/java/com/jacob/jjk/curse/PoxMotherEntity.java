package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Special Grade: a veiled plague-priestess of the Nether, with a coffin on her back. She shuts one of you inside and drops the gravestone. Beat the lid open in time and it only hits dirt. */
public class PoxMotherEntity extends SkilledCurse {
    public PoxMotherEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.POX_MOTHER;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(2100, 28, 0.27, 8, 64).add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected BossEvent.BossBarColor bossColor() {
        return BossEvent.BossBarColor.GREEN;
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("coffin", 24, 260, 0, 24, ModSounds.HAND_SIGN, this::coffin),
                new Skill("miasma", 16, 130, 0, 18, ModSounds.ROT, t -> miasma(floor(t.position()))));
    }

    private Vec3 mark;

    @Override
    protected void started(String anim, LivingEntity t) {
        mark = floor(t.position());
    }

    @Override
    protected void windUp(String anim, LivingEntity t, int left) {
        if (anim.equals("coffin") && left % 3 == 0) ring(mark, 2, ParticleTypes.SOUL);
    }

    /** Shuts whoever is still on the marked ground in a coffin. Walk out of the ring and it closes on nothing. */
    public void coffin(LivingEntity t) {
        playSound(ModSounds.SHUTTER_SLAM.get(), 2f, 0.6f);
        if (t.position().distanceTo(mark) > 2.4) return;
        Vec3 at = t.position();
        int ticks = seconds("coffinSeconds");
        List<Entity> boards = new ArrayList<>();
        if (!Snares.hold(this, t, "Shut in the coffin - beat it open before the stone falls!", ticks, true, false, 0,
                () -> open(boards, at), () -> {
                    open(boards, at);
                    Props.drop(sl(), Blocks.CHISELED_DEEPSLATE.defaultBlockState(), at, 7, 1.6f, 2.4f, 0.6f, 5, () -> {
                        dust(at, 1, 40);
                        sl().playSound(null, at.x, at.y, at.z, ModSounds.IMPACT_HEAVY.get(), SoundSource.HOSTILE, 2f, 0.7f);
                        if (t.isAlive()) hit(t, n("gravestoneDamage"));
                    });
                })) {
            hit(t, n("gravestoneDamage") * 0.5);
            return;
        }
        var wood = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        for (int i = 0; i < 4; i++) {   // four boards and a lid, with gaps to see out of
            double dx = i == 0 ? 0.62 : i == 1 ? -0.62 : 0, dz = i == 2 ? 0.62 : i == 3 ? -0.62 : 0;
            boards.add(Props.show(sl(), wood, at.add(dx, 0, dz), i < 2 ? 0.1f : 0.8f, 1.9f, i < 2 ? 0.8f : 0.1f, ticks + 5));
        }
        boards.add(Props.show(sl(), wood, at.add(0, 2.05, 0), 1.3f, 0.12f, 1.3f, ticks + 5));
    }

    private void open(List<Entity> boards, Vec3 at) {
        for (Entity b : boards) if (b != null) b.discard();
        sl().playSound(null, at.x, at.y, at.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 0.8f, 1.2f);
    }

    /** A cloud of sickness that hangs where you stood. */
    public void miasma(Vec3 at) {
        double r = n("miasmaRadius");
        for (int i = 0; i < 10; i++) CurseTasks.later(sl(), 10 + i * 10, () -> {
            if (!isAlive()) return;
            ring(at, r, ParticleTypes.WITCH);
            sl().sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, at.x, at.y + 1, at.z, 40, r * 0.5, 0.7, r * 0.5, 0);
            sl().sendParticles(ParticleTypes.CRIMSON_SPORE, at.x, at.y + 1, at.z, 40, r * 0.5, 0.7, r * 0.5, 0);
            for (LivingEntity e : victims(new AABB(at, at).inflate(r, 3, r))) {
                if (e.position().multiply(1, 0, 1).distanceTo(at.multiply(1, 0, 1)) > r) continue;
                hit(e, n("miasmaDamage"));
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), this);
            }
        });
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (Snares.holding(this) != null) getNavigation().stop();   // she stands and prays over it
    }
}
