package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.network.FxPayload;
import com.jacob.jjk.sorcery.PurpleScale;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import team.lodestar.lodestone.handlers.ScreenshakeHandler;
import team.lodestar.lodestone.registry.common.particle.LodestoneParticleTypes;
import team.lodestar.lodestone.systems.easing.Easing;
import team.lodestar.lodestone.systems.particle.builder.WorldParticleBuilder;
import team.lodestar.lodestone.systems.particle.data.GenericParticleData;
import team.lodestar.lodestone.systems.particle.data.color.ColorParticleData;
import team.lodestar.lodestone.systems.particle.data.spin.SpinParticleData;
import team.lodestar.lodestone.systems.particle.render_types.LodestoneWorldParticleRenderType;
import team.lodestar.lodestone.systems.particle.world.behaviors.SparkParticleBehavior;
import team.lodestar.lodestone.systems.screenshake.ScreenshakeBuilder;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** All technique visuals, built from Lodestone particles. Runs on the client only. */
public final class ClientFx {
    // Palette
    static final Color WHITE = new Color(255, 255, 255);
    static final Color CE_BLUE = new Color(70, 120, 255);
    static final Color CE_DARK = new Color(15, 20, 90);
    static final Color BLUE_CORE = new Color(160, 225, 255);
    static final Color BLUE_DEEP = new Color(25, 70, 255);
    static final Color RED_HOT = new Color(255, 70, 45);
    static final Color RED_DEEP = new Color(150, 0, 15);
    static final Color PURPLE = new Color(180, 70, 255);
    static final Color PURPLE_DEEP = new Color(70, 0, 150);
    static final Color GOLD = new Color(255, 205, 70);
    static final Color CYAN = new Color(100, 240, 255);
    static final Color BLACK = new Color(4, 0, 6);
    static final Color LILAC = new Color(225, 175, 255);

    static final RandomSource R = RandomSource.create();
    private static final List<Active> ACTIVE = new ArrayList<>();
    private static final List<Active> PENDING = new ArrayList<>();

    /** A running effect. tick() returns true when finished. */
    interface Active {
        boolean tick(ClientLevel level);
    }

    public static void init() {
        Fx.clientHandler = ClientFx::handle;
    }

    public static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            ACTIVE.clear();
            PENDING.clear();
            return;
        }
        ACTIVE.addAll(PENDING);
        PENDING.clear();
        ACTIVE.removeIf(a -> a.tick(level));
    }

    static void later(int ticks, Runnable r) {
        int[] left = {ticks};
        PENDING.add(level -> {
            if (--left[0] > 0) return false;
            r.run();
            return true;
        });
    }

    public static void handle(FxPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        FxType type = FxType.byId(p.fx());
        if (level == null || type == null) return;
        Vec3 pos = p.pos();
        Vec3 dir = p.dir();
        Entity e = p.entityId() >= 0 ? level.getEntity(p.entityId()) : null;
        GroundMarks.onFx(type, pos, dir, p.param(), e);

        switch (type) {
            case FIST_AURA -> { if (e != null) fistAura(level, e); }
            case FIST_HIT -> fistHit(level, pos, dir);
            case DELAYED_HIT -> delayedHit(level, pos);
            case BLACK_FLASH -> blackFlash(level, pos);
            case BLUE -> PENDING.add(new BlueFx(pos, (int) p.param()));
            case RED -> red(level, pos, dir, p.param());
            case PURPLE_WINDUP -> {
                if (e != null) {
                    PENDING.add(new PurpleWindupFx(e.getId(), (int) p.param()));
                    com.jacob.jjk.client.anim.PlayerAnims.play(e, com.jacob.jjk.client.anim.PlayerAnims.HOLLOW_PURPLE);
                }
            }
            case PURPLE_FIRE -> PENDING.add(new PurpleFx(pos, dir, p.param()));
            case RIKA_COPY -> { if (e != null) PENDING.add(new RikaFx(e, 0)); }
            case RIKA_MANIFEST -> { if (e != null) PENDING.add(new RikaFx(e, 1)); }
            case RIKA_SCREAM -> PENDING.add(new RikaScreamFx(pos, p.param()));
            case PURPLE_BLAST -> {
                PurpleFx.burstNear(pos);
                PENDING.add(new PurpleBlastFx(pos, p.param()));
            }
            case TAKEOVER_START -> { if (e != null) { takeoverStart(level, e); com.jacob.jjk.client.sukuna.TakeoverClient.mark(e); } }
            case TAKEOVER_AURA -> { if (e != null) { takeoverAura(level, e); com.jacob.jjk.client.sukuna.TakeoverClient.mark(e); } }
            case DISMANTLE -> dismantle(level, pos, p.param());
            case FINGER_EAT -> { if (e != null) fingerEat(level, e); }
            case GRADE_UP -> { if (e != null) gradeUp(level, e); }
            case SIX_EYES -> { if (e != null) sixEyes(level, e); }
            case PURPLE_STAGE -> { if (e != null) purpleStage(e, (int) p.param()); }
            case PURPLE_END -> { if (e != null) purpleEnd(level, e, (int) p.param()); }
            case FIZZLE -> { if (e != null) fizzle(level, e); }
            case CURSE_BEAM -> curseBeam(level, pos, dir, p.param());
            case CURSE_DEATH -> curseDeath(level, pos, p.param());
            case ERUPTION -> eruption(level, pos, p.param());
            case GAZE_BEAM -> gazeBeam(level, pos, dir, p.param());
            case WEB_SHOT -> webShot(level, pos, dir, p.param());
            case BLADE_SLASH -> bladeSlash(level, pos, dir, p.param());
            case ROOT_SPIKE -> rootSpike(level, pos);
            case CAST_ANIM -> {
                if (e == null) break;
                if (p.param() < 0) com.jacob.jjk.client.anim.PlayerAnims.stop(e);   // cancelled: stand back down
                else {
                    com.jacob.jjk.client.anim.PlayerAnims.playIndex(e, (int) p.param());
                    CastWindups.play(e, (int) p.param());
                }
            }
            case FLASH_STEP -> flashStep(level, pos, dir, p.param(), e);
            case CRUSH_CHARGE -> { if (e != null) crushCharge(level, e); }
            case CRUSH_HIT -> crushHit(level, pos, dir);
            case LEAP_LAUNCH -> leapLaunch(level, pos);
            case LEAP_SLAM -> leapSlam(level, pos, p.param());
            case UNSHACKLED_START -> { if (e != null) unshackledStart(level, e); }
            case UNSHACKLED_AURA -> { if (e != null) unshackledAura(level, e); }
            case TOOL_SLASH -> toolSlash(level, pos, dir, (int) p.param());
            case BLEED -> bleed(level, pos, p.param());
            case NULLIFY -> nullify(level, pos, dir, p.param() > 0);
            case SEALED -> { if (e != null) sealed(level, e); }
            case CLOUD_SPIN -> { if (e != null) cloudSpin(level, e, p.param()); }
            case RATIO_HIT -> ratioHit(level, pos, dir, (int) p.param());
            case SOUL_CUT -> soulCut(level, pos, dir, p.param());
            case QUICKDRAW -> quickDraw(level, pos, dir, p.param() % 100, (int) (p.param() / 100), e);
            case CHAIN -> chain(level, pos, dir, (int) p.param(), e);
            case DRAGON_BLOCK -> { if (e != null) dragonBlock(level, e, p.param()); }
            case DRAGON_CHARGED -> { if (e != null) dragonCharged(level, e, p.param()); }
            case DRAGON_RELEASE -> dragonRelease(level, pos, dir, p.param());
            case CE_CRESCENT -> PENDING.add(new Crescent(pos, dir.normalize(), p.param() % 100, p.param() >= 100));
            case NAIL_THROW -> nailThrow(level, pos, dir, p.param());
            case NAIL_MARK -> { if (e != null) nailMark(level, e, (int) p.param()); }
            case RESONANCE -> resonance(level, pos, (int) p.param());
            case PARRY_PROMPT -> { if (e == Minecraft.getInstance().player) com.jacob.jjk.client.qte.ParryQte.open((int) p.param()); }
            case PARRY -> { if (e != null) parryBurst(level, e, (int) p.param()); }
            case STAGGER -> { if (e != null) PENDING.add(new Stagger(e.getId(), (int) p.param(), new int[]{0})); }
            case STATIC_CHARGE -> { if (e != null) staticCharge(level, e, (int) p.param()); }
            case STATIC_HIT -> staticHit(level, pos, dir, (int) p.param());
            case BOLT -> bolt(level, pos, pos.add(dir), (int) p.param());
            case DISCHARGE -> { if (e != null) discharge(level, e, (int) p.param()); }
            case AXE_CLEAVE -> { if (e != null) axeCleave(level, e, p.param()); }
            case CROW -> CrowFx.add(level, p.entityId(), pos, (int) p.param(), (int) dir.x, (int) dir.y);
            case CROW_BURST -> crowBurst(level, pos);
            case ROPE_LASH -> RopeFx.add(e, pos.add(dir), p.param() > 0);
            case UNRAVEL_PROMPT -> com.jacob.jjk.client.qte.UnravelQte.open(p.entityId(), (int) p.param());
            case UNRAVEL -> unravel(level, pos, dir, (int) p.param());
            case KAMUTOKE_STRIKE -> kamutokeStrike(level, pos, (int) p.param());
            case KAMUTOKE_FIZZLE -> { if (e != null) kamutokeFizzle(level, e); }
            case RATIO_AIM -> ratioAim((int) dir.x, e, p.param() > 0);
            case QTE_FOCUS -> { if (e != null) qteFocus(e, (int) p.param()); }
            case STUN -> { if (e != null) stun(level, e, (int) p.param()); }
            case STUN_RESIST -> { if (e != null) stunResist(level, e); }
            case GATE_OPEN, GATE_PROGRESS, GATE_CLOSE, SEAL, PRISON_RELEASE, CUBE_SHAKE, CELL_QUAKE, REINFORCE, SEAL_PROMPT, REINFORCE_PROMPT, PRISON_STATUS ->
                    PrisonFx.handle(level, type, pos, dir, p.param(), e);
            case WORM -> {
                if (e != null) worm(level, e, p.param() > 0);
                if (e != null && p.param() > 0) com.jacob.jjk.client.last.WormLayer.OPENED.put(e.getId(), level.getGameTime());
                if (e != null && p.param() <= 0) com.jacob.jjk.client.last.WormLayer.CLOSED.put(e.getId(), level.getGameTime());
            }
            case WORM_WEAR -> {
                if (p.param() > 0) com.jacob.jjk.client.last.WormLayer.WEARERS.add(p.entityId());
                else com.jacob.jjk.client.last.WormLayer.WEARERS.remove(p.entityId());
            }
            case VEIL_DROP -> veilDrop(level, pos, p.param());
            case BROOM_MOUNT -> { if (e != null) broomMount(level, e); }
            case MEDICINE -> { if (e != null) medicine(level, e); }
            case SHADOW_SUMMON, SHADOW_DISMISS, TONGUE, RITUAL, TOTALITY, SHIKI_LOST, ADAPT, SLAM -> ShadowFx.handle(level, type, pos, dir, p.param(), e);
            case DEFORM -> Deform.add(p.entityId(), (int) p.param(), dir);
            case SOUL_TOUCH, SOUL_HEAL, BODY_REPEL, RESHAPE, PROJ_DASH, PROJ_TRAIL, PROJ_MARK, FRAME, EMBER_INSECT, EMBER_POP, ERUPTION_WARN,
                 MAGMA_ERUPTION, FLAME_WAVE, METEOR, METEOR_IMPACT, FROST_WAVE, ICE_SPIKE, ENCASE -> ElementFx.handle(level, type, pos, dir, p.param(), e);
            case SPIRIT_ABSORB, SPIRIT_SWALLOW, SPIRIT_RELEASE, SPIRIT_EMERGE, UZUMAKI_CHARGE, UZUMAKI_FIRE -> SpiritFx.handle(level, type, pos, dir, p.param(), e);
            case SNAP -> {
                if (e != null && e != Minecraft.getInstance().player) e.moveTo(pos.x, pos.y, pos.z, e.getYRot(), e.getXRot());
            }
            case SPEECH, COUGH, TWIST, CLAP, SWAP, BOOGIE_MARK, BLOOD_CHARGE, BLOOD_BEAM, GRANITE_BEAM, SUPERNOVA_ORBS, SUPERNOVA_BURST, RED_SCALE ->
                    InnateFx.handle(level, type, pos, dir, p.param(), e);
            case DOMAIN_CAST, DOMAIN_CLOSE, DOMAIN_SHATTER, DOMAIN_ENTER, DOMAIN_CLASH, BARRIER_HIT, VOID_OVERLOAD, SHADOW_GRAB, SIMPLE_DOMAIN, SIMPLE_CUT, DOMAIN_TREMOR, DOMAIN_STANDING ->
                    DomainFx.handle(level, type, pos, dir, p.param(), e);
            case RCT, RCT_AWAKEN -> RctFx.handle(level, type, dir, p.param(), e);
            case CONFISCATE, RIKA_ARM, BLOOD_ARROW, REVOLVER_SHOT, STANCE_CIRCLE, VIBRASLAP, ROT_AURA, ROT ->
                    BatchFourFx.handle(level, type, pos, dir, p.param(), e);
            case ROUGH_HIT, SHUTTER, BALL_RUSH, JACKPOT_BURST, JACKPOT_AURA, GAMBLE_REELS, GAMBLE_QTE, GAMBLE_RESULT ->
                    GambleFx.handle(level, type, pos, dir, p.param(), e);
            case PUPPET_DEPLOY, PUPPET_SHOT, PUPPET_BREAK, CANNON_CHARGE, CANNON_BEAM, MECH_ASSEMBLE, MECH_PUNCH, MECH_STOMP, MECH_STEP, MECH_WRECK ->
                    PuppetFx.handle(level, type, pos, dir, p.param(), e);
            case DODGE, DODGE_PERFECT -> DodgeFx.handle(level, type, pos, dir, p.param(), e);
            case DOMAIN_SWARM, DOMAIN_ROOTS, DOMAIN_MAW, DOMAIN_EMBRACE -> CurseDomainScene.handle(level, type, pos, dir, p.param(), e);
            case INFINITY_TOGGLE, INFINITY_BLOCK -> InfinityFx.handle(level, type, pos, dir, p.param(), e);
            case CUTSCENE_DOMAIN -> com.jacob.jjk.client.cine.CineClient.startDomain((int) dir.x, (int) dir.y, dir.z > 0.5, p.param() > 0.5f);
            case IMPACT_FRAME -> com.jacob.jjk.client.cine.CineClient.impact(pos, p.param());
            case DOMAIN_FIELD -> OpenDomainFx.field(level, pos, (float) dir.x, (int) dir.y, (int) p.param());
            case SHRINE_SLASH, SHRINE_CLEAVE, FUGA_CHARGE, FUGA_ARROW, FUGA_BURST, MALEVOLENT_SHRINE, SUKUNA_EMERGE, ALTAR_RITUAL ->
                    SukunaFx.handle(level, type, pos, dir, p.param(), e);
            case TAKEOVER_LOOK -> com.jacob.jjk.client.sukuna.TakeoverClient.look((int) dir.x);
            case TAKEOVER_RESIST -> com.jacob.jjk.client.sukuna.TakeoverClient.resist(p.param());
            case HIT_REACT -> { if (e != null) com.jacob.jjk.client.anim.PlayerAnims.react(e, p.param() >= 1); }
            case CRATER -> ImpactFx.crater(level, pos, p.param(), Math.max(0.5, dir.x), (float) dir.y);
            case STANCE_SYNC -> { if (e != null) com.jacob.jjk.client.anim.PlayerAnims.ensureIndex(e, (int) p.param()); }
            case RESONANCE_QTE -> {
                Minecraft mc = Minecraft.getInstance();
                if (e == mc.player && mc.screen == null) mc.setScreen(new com.jacob.jjk.client.qte.ResonanceScreen((int) p.param()));
            }
        }        ImpactFx.augment(level, type, pos, dir, p.param());   // the shared impact layer on every hit
    }

    // ================================================================ particle building blocks

    /** Soft additive glow. */
    static WorldParticleBuilder glow(Color from, Color to, float scale, float endScale, int life, float alpha) {
        return WorldParticleBuilder.create(LodestoneParticleTypes.WISP_PARTICLE)
                .setScaleData(GenericParticleData.create(scale, endScale).setEasing(Easing.QUAD_OUT).build())
                .setTransparencyData(GenericParticleData.create(alpha, 0f).setEasing(Easing.QUAD_IN).build())
                .setColorData(ColorParticleData.create(from, to).setCoefficient(1.3f).build())
                .setLifetime(life)
                .enableNoClip()
                .enableForcedSpawn()
                .setFullBrightLighting();
    }

    /** Black, non-additive smoke/void (additive black would be invisible). */
    static WorldParticleBuilder dark(float scale, float endScale, int life, float alpha) {
        return WorldParticleBuilder.create(LodestoneParticleTypes.WISP_PARTICLE)
                .setRenderType(LodestoneWorldParticleRenderType.LUMITRANSPARENT)
                .setScaleData(GenericParticleData.create(scale, endScale).setEasing(Easing.QUAD_OUT).build())
                .setTransparencyData(GenericParticleData.create(alpha, 0f).setEasing(Easing.CUBIC_IN).build())
                .setColorData(ColorParticleData.create(BLACK, BLACK).build())
                .setLifetime(life)
                .enableNoClip()
                .enableForcedSpawn();
    }

    /** Colored but non-additive: keeps its color against a bright daytime sky. */
    static WorldParticleBuilder solid(Color from, Color to, float scale, float endScale, int life, float alpha) {
        return WorldParticleBuilder.create(LodestoneParticleTypes.WISP_PARTICLE)
                .setRenderType(LodestoneWorldParticleRenderType.LUMITRANSPARENT)
                .setScaleData(GenericParticleData.create(scale, endScale).setEasing(Easing.QUAD_OUT).build())
                .setTransparencyData(GenericParticleData.create(alpha, 0f).setEasing(Easing.CUBIC_IN).build())
                .setColorData(ColorParticleData.create(from, to).setCoefficient(1.3f).build())
                .setLifetime(life)
                .enableNoClip()
                .enableForcedSpawn()
                .setFullBrightLighting();
    }

    /** Stretched streak that points along its motion (or a forced direction). */
    static WorldParticleBuilder spark(Color from, Color to, float length, float width, int life) {
        return WorldParticleBuilder.create(LodestoneParticleTypes.SPARK_PARTICLE)
                .setBehavior(SparkParticleBehavior.sparkBehavior())
                .setLengthData(GenericParticleData.create(length, length * 0.2f).setEasing(Easing.QUAD_OUT).build())
                .setScaleData(GenericParticleData.create(width, 0f).setEasing(Easing.QUAD_IN).build())
                .setTransparencyData(GenericParticleData.create(1f, 0f).setEasing(Easing.QUAD_IN).build())
                .setColorData(ColorParticleData.create(from, to).setCoefficient(1.5f).build())
                .setLifetime(life)
                .enableNoClip()
                .enableForcedSpawn()
                .setFullBrightLighting();
    }

    /** Spinning star/twinkle. */
    static WorldParticleBuilder star(Color from, Color to, float scale, int life) {
        return WorldParticleBuilder.create(LodestoneParticleTypes.STAR_PARTICLE)
                .setScaleData(GenericParticleData.create(scale, 0f).setEasing(Easing.SINE_IN).build())
                .setTransparencyData(GenericParticleData.create(1f, 0f).setEasing(Easing.QUAD_IN).build())
                .setColorData(ColorParticleData.create(from, to).build())
                .setSpinData(SpinParticleData.create(0.25f, 0f).build())
                .setLifetime(life)
                .enableNoClip()
                .enableForcedSpawn()
                .setFullBrightLighting();
    }

    static void shake(Vec3 at, float strength, int duration, float radius) {
        ScreenshakeHandler.addScreenshake(ScreenshakeBuilder.create()
                .setDuration(duration)
                .setStrength(strength, 0f)
                .setEasing(Easing.QUAD_OUT)
                .placedAt(at, radius)
                .build());
    }

    static Vec3 randDir() {
        Vec3 v;
        do {
            v = new Vec3(R.nextGaussian(), R.nextGaussian(), R.nextGaussian());
        } while (v.lengthSqr() < 1e-4);
        return v.normalize();
    }

    static double rand(double min, double max) {
        return min + R.nextDouble() * (max - min);
    }

    /** {forward, side, up} orthonormal basis around a direction. */
    static Vec3[] basis(Vec3 dir) {
        Vec3 d = dir.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : dir.normalize();
        Vec3 ref = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = d.cross(ref).normalize();
        Vec3 v = d.cross(u).normalize();
        return new Vec3[]{d, u, v};
    }

    static Vec3 ring(Vec3[] b, double angle, double radius) {
        return b[1].scale(Math.cos(angle) * radius).add(b[2].scale(Math.sin(angle) * radius));
    }

    static Vec3 right(Entity e) {
        float yaw = e.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
    }

    static Vec3 center(Entity e) {
        return e.position().add(0, e.getBbHeight() * 0.5, 0);
    }

    // ================================================================ Divergent Fist / Black Flash

    static void fistAura(ClientLevel level, Entity e) {
        Vec3 hand = e.position().add(0, e.getBbHeight() * 0.55, 0)
                .add(e.getLookAngle().scale(0.45)).add(right(e).scale(0.38));
        for (int i = 0; i < 5; i++) {
            solid(CE_BLUE, CE_DARK, (float) rand(0.35, 0.6), 0f, 10 + R.nextInt(8), 0.85f)
                    .setRandomOffset(0.18)
                    .setMotion(rand(-0.015, 0.015), rand(0.04, 0.08), rand(-0.015, 0.015))
                    .spawn(level, hand.x, hand.y, hand.z);
        }
        for (int i = 0; i < 2; i++) {
            glow(BLUE_CORE, CE_BLUE, 0.4f, 0f, 9, 0.7f).setRandomOffset(0.12).setMotion(0, 0.05, 0).spawn(level, hand.x, hand.y, hand.z);
        }
        dark(0.35f, 0.6f, 14, 0.5f).setRandomOffset(0.15).setMotion(0, 0.05, 0).spawn(level, hand.x, hand.y, hand.z);
        spark(BLUE_CORE, CE_BLUE, 0.45f, 0.08f, 7).setMotion(randDir().scale(0.15)).spawn(level, hand.x, hand.y, hand.z);
    }

    static void fistHit(ClientLevel level, Vec3 pos, Vec3 dir) {
        glow(WHITE, CE_BLUE, 1.0f, 0f, 5, 0.8f).spawn(level, pos.x, pos.y, pos.z);
        solid(CE_BLUE, CE_DARK, 1.4f, 0.2f, 8, 0.7f).spawn(level, pos.x, pos.y, pos.z);
        Vec3[] b = basis(dir);
        for (int i = 0; i < 16; i++) {
            Vec3 out = ring(b, i * Math.PI * 2 / 16, 1).add(b[0].scale(0.3));
            spark(WHITE, CE_BLUE, 0.9f, 0.12f, 8).setMotion(out.scale(0.45)).spawn(level, pos.x, pos.y, pos.z);
        }
        for (int i = 0; i < 8; i++) {
            dark(0.45f, 0.9f, 16, 0.6f).setMotion(randDir().scale(0.08)).spawn(level, pos.x, pos.y, pos.z);
        }
        shake(pos, 0.25f, 6, 10);
    }

    static void delayedHit(ClientLevel level, Vec3 pos) {
        glow(WHITE, BLUE_DEEP, 1.3f, 0f, 6, 0.8f).spawn(level, pos.x, pos.y, pos.z);
        solid(BLUE_DEEP, CE_DARK, 2.2f, 0.4f, 10, 0.75f).spawn(level, pos.x, pos.y, pos.z);
        for (Vec3[] b : new Vec3[][]{basis(new Vec3(0, 1, 0)), basis(randDir())}) {
            for (int i = 0; i < 24; i++) {
                Vec3 out = ring(b, i * Math.PI * 2 / 24, 1);
                solid(BLUE_CORE, BLUE_DEEP, 0.35f, 0f, 10, 0.9f).setMotion(out.scale(0.4)).spawn(level, pos.x, pos.y, pos.z);
            }
        }
        for (int i = 0; i < 28; i++) {
            spark(WHITE, CE_BLUE, 1.2f, 0.11f, 10).setMotion(randDir().scale(rand(0.4, 0.7))).spawn(level, pos.x, pos.y, pos.z);
        }
        for (int i = 0; i < 10; i++) {
            dark(0.6f, 1.3f, 20, 0.6f).setMotion(randDir().scale(0.1)).spawn(level, pos.x, pos.y, pos.z);
        }
        shake(pos, 0.4f, 8, 12);
    }

    static void blackFlash(ClientLevel level, Vec3 pos) {
        dark(2.4f, 0.4f, 10, 0.95f).spawn(level, pos.x, pos.y, pos.z);
        solid(RED_HOT, RED_DEEP, 1.8f, 0f, 10, 0.8f).spawn(level, pos.x, pos.y, pos.z);
        glow(RED_HOT, RED_DEEP, 1.4f, 0f, 8, 0.7f).spawn(level, pos.x, pos.y, pos.z);
        // Black lightning: jagged bolts drawn as connected black streaks with a red glow behind.
        for (int bolt = 0; bolt < 9; bolt++) {
            boltLine(level, pos, randDir(), rand(2.5, 5.5), 0.13f, true);
        }
        for (int i = 0; i < 40; i++) {
            spark(RED_HOT, RED_DEEP, 1.6f, 0.13f, 12).setMotion(randDir().scale(rand(0.6, 1.1))).spawn(level, pos.x, pos.y, pos.z);
        }
        shake(pos, 0.9f, 14, 16);
    }

    /** One jagged lightning bolt made of short connected streaks; may fork once. */
    static void boltLine(ClientLevel level, Vec3 from, Vec3 dir, double length, float width, boolean canFork) {
        Vec3 d = dir;
        Vec3 p = from;
        int life = 12 + R.nextInt(5);
        for (double s = 0; s < length; s += 0.35) {
            d = d.add(randDir().scale(0.55)).normalize();
            Vec3 mid = p.add(d.scale(0.175));
            WorldParticleBuilder.create(LodestoneParticleTypes.SPARK_PARTICLE)
                    .setBehavior(SparkParticleBehavior.sparkBehavior().setForcedDirection(d))
                    .setRenderType(LodestoneWorldParticleRenderType.LUMITRANSPARENT)
                    .setLengthData(GenericParticleData.create(0.5f).build())
                    .setScaleData(GenericParticleData.create(width, width * 0.5f).build())
                    .setTransparencyData(GenericParticleData.create(1f, 0f).setEasing(Easing.EXPO_IN).build())
                    .setColorData(ColorParticleData.create(RED_DEEP, BLACK).setCoefficient(4f).build())
                    .setLifetime(life).enableNoClip().enableForcedSpawn()
                    .spawn(level, mid.x, mid.y, mid.z);
            spark(RED_HOT, RED_DEEP, 0.55f, width * 2.4f, life - 2)
                    .setBehavior(SparkParticleBehavior.sparkBehavior().setForcedDirection(d))
                    .setLengthData(GenericParticleData.create(0.55f).build())
                    .spawn(level, mid.x, mid.y, mid.z);
            p = p.add(d.scale(0.35));
            if (canFork && R.nextInt(7) == 0) {
                boltLine(level, p, d.add(randDir()).normalize(), length * 0.4, width * 0.7f, false);
            }
        }
    }

    // ================================================================ Blue

    static final class BlueFx implements Active {
        final Vec3 c;
        final int duration;
        final Vec3[] ringA = basis(new Vec3(1, 0.35, 0.2));
        final Vec3[] ringB = basis(new Vec3(-0.3, 1, 0.6));
        int age;

        boolean done;

        BlueFx(Vec3 c, int duration) {
            this.c = c;
            this.duration = Math.max(10, duration);
            Orbs.add(this::draw);
        }

        /** Infinity's attraction: a dark core wrapped in layers of swirling blue, with two tilted rings orbiting it. */
        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            if (done) return false;
            float a = age + pt;
            float grow = Math.min(1f, a / 6f);
            float end = Math.min(1f, Math.max(0f, (duration - a) / 5f)); // collapses at the end
            float k = grow * end;
            float pulse = 1f + 0.07f * Mth.sin(a * 0.9f);
            // dark-blue body, black and bright streaks churning in opposite directions, white heart, halo
            Orbs.darkSphere(ps, cam, c, 1.0f * k * pulse, BLUE_DEEP, 0.95f, Orbs.BODY, time * 0.2f, time * 0.1f);
            Orbs.darkSphere(ps, cam, c, 1.02f * k * pulse, CE_DARK, 0.95f, Orbs.SWIRL, time * 0.5f, -time * 0.6f);
            Orbs.sphere(ps, cam, c, 1.05f * k * pulse, BLUE_CORE, 0.85f, Orbs.SWIRL, -time * 0.7f, time * 0.9f);
            Orbs.sphere(ps, cam, c, 0.4f * k, WHITE, 0.55f, Orbs.CLOUD, time, time);
            Orbs.halo(ps, cam, c, 1.08f * k, CE_BLUE, 0.22f, 4);
            Orbs.ring(ps, cam, c, ringA[0], 2.1f * k, 0.06f, BLUE_CORE, 0.95f, time * 3f, time);
            Orbs.ring(ps, cam, c, ringB[0], 2.55f * k, 0.05f, CE_BLUE, 0.9f, -time * 2.4f, -time);
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            age++;
            float pulse = 1f + 0.12f * Mth.sin(age * 0.7f);
            float grow = Math.min(1f, age / 6f);
            glow(BLUE_DEEP, CE_DARK, 3.6f * grow, 3.2f, 2, 0.08f).spawn(level, c.x, c.y, c.z); // soft light around the sphere

            // the ground itself is torn up and dragged in, spiralling
            if (age % 3 == 0 && age < duration - 6) {
                double a = R.nextDouble() * Math.PI * 2, rr = 2 + R.nextDouble() * 6;
                net.minecraft.core.BlockPos g = DebrisBlocks.groundAt(level, c.x + Math.cos(a) * rr, c.y, c.z + Math.sin(a) * rr);
                if (g == null) g = DebrisBlocks.groundAt(level, c.x + Math.cos(a) * rr, c.y - 4, c.z + Math.sin(a) * rr);
                if (g != null && c.y - g.getY() < 10) DebrisBlocks.pulled(level, g, c, 0);
            }
            // Everything gets dragged in: streaks fly toward the core from all directions.
            for (int i = 0; i < 6; i++) {
                Vec3 p = c.add(randDir().scale(rand(3.5, 6)));
                spark(BLUE_CORE, BLUE_DEEP, 1.1f, 0.1f, 10).setMotion(c.subtract(p).scale(0.1)).spawn(level, p.x, p.y, p.z);
            }
            for (int i = 0; i < 3; i++) {
                Vec3 p = c.add(randDir().scale(rand(2.5, 4.5)));
                solid(CE_BLUE, BLUE_DEEP, 0.25f, 0.05f, 10, 0.9f).setMotion(c.subtract(p).scale(0.1)).spawn(level, p.x, p.y, p.z);
            }
            // Two tilted orbit rings.
            for (int k = 0; k < 6; k++) {
                double a = age * 0.4 + k * Math.PI / 3;
                Vec3 p1 = c.add(ring(ringA, a, 1.9 * grow));
                Vec3 p2 = c.add(ring(ringB, -a * 1.2, 2.5 * grow));
                solid(BLUE_CORE, BLUE_DEEP, 0.3f, 0f, 8, 0.95f).spawn(level, p1.x, p1.y, p1.z);
                star(WHITE, BLUE_CORE, 0.3f, 7).spawn(level, p2.x, p2.y, p2.z);
            }
            if (age == 1) shake(c, 0.45f, 14, 16);
            if (age % 10 == 0) shake(c, 0.12f, 6, 10);

            if (age >= duration) {
                solid(BLUE_CORE, BLUE_DEEP, 3f, 0f, 7, 0.8f).spawn(level, c.x, c.y, c.z);
                glow(WHITE, BLUE_CORE, 1.5f, 0f, 5, 0.7f).spawn(level, c.x, c.y, c.z);
                for (int i = 0; i < 30; i++) {
                    spark(WHITE, BLUE_DEEP, 1f, 0.11f, 9).setMotion(randDir().scale(rand(0.3, 0.6))).spawn(level, c.x, c.y, c.z);
                }
                shake(c, 0.3f, 8, 12);
                done = true;
                return true;
            }
            return false;
        }
    }

    // ================================================================ Red

    /** Reversal: Red as a solid ball: born at the fingertip, flies down the beam, bursts into an expanding shell. */
    static final class RedOrb implements Active {
        static final double SPEED = 6;
        final Vec3 muzzle, dir, end;
        final double flight;   // ticks until it hits
        final Vec3[] b;
        int age;

        RedOrb(Vec3 start, Vec3 dir, double length) {
            this.dir = dir.normalize();
            this.muzzle = start.add(this.dir.scale(2.5));
            this.end = start.add(this.dir.scale(length));
            this.flight = Math.max(0.5, (length - 2.5) / SPEED);
            this.b = basis(this.dir);
            Orbs.add(this::draw);
        }

        @Override
        public boolean tick(ClientLevel level) {
            return ++age > flight + 14;
        }

        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            float a = age + pt;
            if (a > flight + 14) return false;
            // Fingertip: a flash and two shockwave rings pushing outward along the beam.
            if (a < 8) {
                float f = 1f - a / 8f;
                Orbs.darkSphere(ps, cam, muzzle, 0.3f * f, RED_HOT, 0.9f * f, Orbs.BODY, time, time);
                Orbs.sphere(ps, cam, muzzle, 0.31f * f, WHITE, 0.5f * f, Orbs.SWIRL, -time * 1.5f, time);
                Orbs.halo(ps, cam, muzzle, 0.32f * f, RED_HOT, 0.2f * f, 2);
                Orbs.ring(ps, cam, muzzle.add(dir.scale(a * 0.25)), dir, 0.25f + a * 0.1f, 0.04f, RED_HOT, 0.9f * f, time * 4, time);
            }
            // The ball in flight.
            if (a < flight) {
                Vec3 p = muzzle.add(dir.scale(Math.min(a * SPEED, end.subtract(muzzle).length())));
                Orbs.darkSphere(ps, cam, p, 0.42f, RED_HOT, 0.95f, Orbs.BODY, time * 0.8f, 0);
                Orbs.darkSphere(ps, cam, p, 0.43f, RED_DEEP, 0.9f, Orbs.SWIRL, -time * 1.2f, time * 1.1f);
                Orbs.sphere(ps, cam, p, 0.45f, RED_HOT, 0.8f, Orbs.SWIRL, time * 1.4f, -time * 0.8f);
                Orbs.sphere(ps, cam, p, 0.18f, WHITE, 0.8f, Orbs.CLOUD, time, 0);
                Orbs.halo(ps, cam, p, 0.48f, RED_HOT, 0.3f, 3);
                Orbs.ring(ps, cam, p, dir, 0.75f, 0.04f, RED_HOT, 0.85f, time * 6, time * 2);
            } else {
                // Impact: an expanding shell of red and a flat shockwave ring.
                float e = a - (float) flight;
                float f = Math.max(0f, 1f - e / 14f);
                Orbs.darkSphere(ps, cam, end, 0.6f + e * 0.42f, RED_HOT, 0.8f * f, Orbs.SWIRL, time, -time);
                Orbs.darkSphere(ps, cam, end, 0.45f + e * 0.3f, RED_DEEP, 0.75f * f * f, Orbs.BODY, -time, time);
                Orbs.sphere(ps, cam, end, 0.3f + e * 0.2f, WHITE, 0.6f * f * f, Orbs.CLOUD, -time, time);
                Orbs.halo(ps, cam, end, 0.65f + e * 0.42f, RED_HOT, 0.25f * f, 3);
                Orbs.ring(ps, cam, end, new Vec3(0, 1, 0), 0.8f + e * 0.6f, 0.08f * f + 0.02f, RED_HOT, 0.9f * f, time, time);
            }
            return true;
        }
    }

    static void red(ClientLevel level, Vec3 start, Vec3 dir, float length) {
        PENDING.add(new RedOrb(start, dir, length));
        Vec3 d = dir.normalize();
        Vec3[] b = basis(d);
        // Muzzle sits a few blocks out so it doesn't blind the caster.
        Vec3 muzzle = start.add(d.scale(2.5));
        solid(RED_HOT, RED_DEEP, 1.0f, 0f, 6, 0.85f).spawn(level, muzzle.x, muzzle.y, muzzle.z);
        glow(WHITE, RED_HOT, 0.5f, 0f, 5, 0.7f).spawn(level, muzzle.x, muzzle.y, muzzle.z);
        for (int i = 0; i < 18; i++) {
            Vec3 out = ring(b, i * Math.PI * 2 / 18, 1);
            spark(WHITE, RED_HOT, 0.9f, 0.11f, 7).setMotion(out.scale(0.5)).spawn(level, muzzle.x, muzzle.y, muzzle.z);
        }

        // The beam travels outward (about 6 blocks per tick): each 6-block chunk appears one tick later.
        for (int chunk = 0; chunk * 6 + 2.5 <= length; chunk++) {
            final double from = 2.5 + chunk * 6, to = Math.min(length, from + 6);
            Runnable draw = () -> {
                ClientLevel lvl = Minecraft.getInstance().level;
                if (lvl == null) return;
                for (double s = from; s <= to; s += 0.3) {
                    Vec3 p = start.add(d.scale(s));
                    solid(RED_HOT, RED_DEEP, 0.6f, 0f, 12, 0.9f).spawn(lvl, p.x, p.y, p.z);
                    glow(RED_HOT, RED_DEEP, 0.45f, 0f, 9, 0.6f).spawn(lvl, p.x, p.y, p.z);
                    if (((int) (s * 10)) % 9 == 0) {
                        spark(WHITE, RED_HOT, 1.8f, 0.13f, 7).setMotion(d.scale(0.9)).spawn(lvl, p.x, p.y, p.z);
                    }
                }
            };
            if (chunk == 0) draw.run(); else later(chunk, draw);
        }
        shake(start, 0.3f, 8, 8);

        Vec3 end = start.add(d.scale(length));
        later(Math.max(1, (int) (length / 6)), () -> {
            ClientLevel lvl = Minecraft.getInstance().level;
            if (lvl == null) return;
            WorldParticleBuilder fireball = solid(RED_HOT, RED_DEEP, 2.5f, 0f, 18, 0.9f);
            fireball.setScaleData(GenericParticleData.create(2.5f, 5f, 0f).setEasing(Easing.QUAD_OUT, Easing.QUAD_IN).build());
            fireball.spawn(lvl, end.x, end.y, end.z);
            solid(WHITE, RED_HOT, 2.4f, 0f, 10, 0.9f).spawn(lvl, end.x, end.y, end.z);
            glow(WHITE, RED_HOT, 2.0f, 0f, 6, 0.7f).spawn(lvl, end.x, end.y, end.z);
            for (int i = 0; i < 50; i++) {
                spark(WHITE, RED_HOT, 1.9f, 0.15f, 12).setMotion(randDir().scale(rand(0.5, 1.2))).spawn(lvl, end.x, end.y, end.z);
            }
            Vec3[] flat = basis(new Vec3(0, 1, 0));
            for (int i = 0; i < 40; i++) {
                Vec3 out = ring(flat, i * Math.PI * 2 / 40, 1);
                solid(RED_HOT, RED_DEEP, 0.6f, 0f, 12, 0.9f).setMotion(out.scale(0.65)).spawn(lvl, end.x, end.y, end.z);
            }
            for (int i = 0; i < 8; i++) {
                dark(0.5f, 1.4f, 26, 0.35f).setLifeDelay(4).setMotion(randDir().scale(0.12).add(0, 0.04, 0)).spawn(lvl, end.x, end.y, end.z);
            }
            shake(end, 0.8f, 14, 20);
        });
    }

    // ================================================================ Hollow Purple

    static final class PurpleWindupFx implements Active {
        final int entityId;
        final int duration;
        int age;

        boolean drawing;

        PurpleWindupFx(int entityId, int duration) {
            this.entityId = entityId;
            this.duration = Math.max(1, duration);
        }

        /** Blue in one hand, Red in the other, pulled together into a growing Purple. */
        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            ClientLevel level = Minecraft.getInstance().level;
            Entity e = level == null ? null : level.getEntity(entityId);
            double sec = (age + pt) / 20.0;
            if (e == null || !e.isAlive() || age >= duration) return false;
            Minecraft mc = Minecraft.getInstance();
            float k = (e == mc.player && mc.options.getCameraType().isFirstPerson()) ? 0.55f : 1f;
            float yaw = e.getViewYRot(pt) * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vec3 chest = e.getPosition(pt).add(0, e.getBbHeight() * 0.72, 0).add(forward.scale(handForward(sec)));
            double spread = handSpread(sec);
            Vec3 blue = chest.subtract(side.scale(spread));
            Vec3 red = chest.add(side.scale(spread));
            float merge = (float) Math.max(0, Math.min(1, (sec - 0.6) / 0.35));
            float hands = 1f - merge * 0.85f;

            // Sit just in front of the palms so the arm model doesn't hide them.
            blue = blue.add(forward.scale(0.25));
            red = red.add(forward.scale(0.25));
            Orbs.darkSphere(ps, cam, blue, 0.3f * k * hands, BLUE_DEEP, 0.95f, Orbs.BODY, time, 0);
            Orbs.sphere(ps, cam, blue, 0.31f * k * hands, BLUE_CORE, 0.85f, Orbs.SWIRL, -time * 1.4f, time);
            Orbs.halo(ps, cam, blue, 0.32f * k * hands, CE_BLUE, 0.3f, 3);
            Orbs.darkSphere(ps, cam, red, 0.3f * k * hands, RED_HOT, 0.95f, Orbs.BODY, time, 0);
            Orbs.sphere(ps, cam, red, 0.31f * k * hands, WHITE, 0.55f, Orbs.SWIRL, -time * 1.4f, time);
            Orbs.halo(ps, cam, red, 0.32f * k * hands, RED_HOT, 0.3f, 3);
            chest = chest.add(forward.scale(0.25));
            if (merge > 0) {
                Orbs.darkSphere(ps, cam, chest, 0.45f * k * merge, PURPLE, 0.95f, Orbs.BODY, time, 0);
                Orbs.darkSphere(ps, cam, chest, 0.46f * k * merge, PURPLE_DEEP, 0.9f, Orbs.SWIRL, -time * 1.5f, time);
                Orbs.sphere(ps, cam, chest, 0.48f * k * merge, WHITE, 0.45f, Orbs.SWIRL, time * 1.8f, -time);
                Orbs.halo(ps, cam, chest, 0.5f * k * merge, PURPLE, 0.3f, 3);
                Orbs.ring(ps, cam, chest, forward.add(side.scale(0.8)).add(0, 0.5, 0), 0.75f * k * merge, 0.02f, RED_HOT, 0.8f, time * 5, time);
                Orbs.ring(ps, cam, chest, forward.subtract(side.scale(0.8)).add(0, 0.5, 0), 0.82f * k * merge, 0.02f, BLUE_CORE, 0.8f, -time * 5, -time);
            }
            return true;
        }

        /** Where the hands are during the cast animation (matches assets/jjk/player_animations/hollow_purple.json). */
        static double handSpread(double sec) {
            if (sec < 0.25) return Mth.lerp(sec / 0.25, 0.4, 0.95);
            if (sec < 0.6) {
                double k = (sec - 0.25) / 0.35;
                return Mth.lerp(k * k * (3 - 2 * k), 0.95, 0.05);
            }
            return 0.05;
        }

        static double handForward(double sec) {
            if (sec < 0.25) return 0.3;
            if (sec < 0.6) return Mth.lerp((sec - 0.25) / 0.35, 0.3, 0.65);
            if (sec < 0.85) return 0.65;
            return Mth.lerp(Math.min(1, (sec - 0.85) / 0.15), 0.65, 0.5); // drawn back just before release
        }

        @Override
        public boolean tick(ClientLevel level) {
            Entity e = level.getEntity(entityId);
            if (e == null || !e.isAlive()) return true;
            age++;
            double sec = age / 20.0;
            float t = Math.min(1f, age / (float) duration);
            float yaw = e.getYRot() * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 side = right(e);
            Vec3 chest = e.position().add(0, e.getBbHeight() * 0.72, 0).add(forward.scale(handForward(sec)));
            double spread = handSpread(sec);
            Vec3 blue = chest.subtract(side.scale(spread));
            Vec3 red = chest.add(side.scale(spread));
            Vec3 c = chest;
            // In your own first-person view the orbs are right under the camera, so draw them smaller.
            Minecraft mc = Minecraft.getInstance();
            float fpScale = (e == mc.player && mc.options.getCameraType().isFirstPerson()) ? 0.55f : 1f;

            if (!drawing) {
                drawing = true;
                Orbs.add(this::draw);
            }
            for (int i = 0; i < 2; i++) {
                Vec3 pb = blue.add(randDir().scale(0.8));
                spark(BLUE_CORE, BLUE_DEEP, 0.35f, 0.05f, 6).setMotion(blue.subtract(pb).scale(0.16)).spawn(level, pb.x, pb.y, pb.z);
                Vec3 pr = red.add(randDir().scale(0.8));
                spark(RED_HOT, RED_DEEP, 0.35f, 0.05f, 6).setMotion(red.subtract(pr).scale(0.16)).spawn(level, pr.x, pr.y, pr.z);
            }
            if (sec > 0.6) {
                float s = (float) Math.min(1, (sec - 0.6) / 0.35);
                glow(PURPLE, PURPLE_DEEP, 1.4f * s * fpScale, 1.2f * s * fpScale, 2, 0.25f).spawn(level, c.x, c.y, c.z);
            }
            // Energy spiralling around the caster.
            Vec3 body = center(e);
            for (int k = 0; k < 3; k++) {
                double a = age * 0.5 + k * Math.PI * 2 / 3;
                Vec3 p = body.add(Math.cos(a) * 1.4, Math.sin(age * 0.25 + k) * 0.8, Math.sin(a) * 1.4);
                solid(PURPLE, PURPLE_DEEP, 0.3f, 0f, 10, 0.9f).spawn(level, p.x, p.y, p.z);
            }
            if (age % 4 == 0) shake(c, 0.1f + 0.35f * t, 6, 10);
            return age >= duration;
        }
    }

    /**
     * Hollow Purple bursting: a white flash, then a violet sphere that swells to the crater's size as the server erases
     * it shell by shell, a shockwave ring racing out along the ground, and a long rumble.
     */
    static final Color RIKA_PINK = new Color(255, 95, 180), RIKA_ROSE = new Color(255, 190, 215), RIKA_DEEP = new Color(110, 10, 70);

    /**
     * Rika's copy (kind 0): a rose ring tightens around her and the technique's light is drawn into her mask. Her full
     * manifestation (kind 1): a column of pink light, a burst of dark cursed energy and a long tremor.
     */
    static final class RikaFx implements Active {
        final net.minecraft.world.entity.Entity e;
        final int kind;
        int age;

        RikaFx(net.minecraft.world.entity.Entity e, int kind) {
            this.e = e;
            this.kind = kind;
            Orbs.add(this::draw);
        }

        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            float t = age + pt, life = kind == 0 ? 30 : 50;
            if (t > life || e.isRemoved()) return false;
            float f = 1 - t / life;
            Vec3 c = e.getPosition(pt).add(0, e.getBbHeight() * 0.55, 0);
            float w = e.getBbWidth();
            if (kind == 0) {
                float r = w * (2.8f - 1.9f * Mth.clamp(t / 20f, 0, 1));
                Orbs.ring(ps, cam, c, new Vec3(0, 1, 0), r, 0.12f + w * 0.03f, RIKA_PINK, 0.9f * f, time * 6, 0);
                Orbs.ring(ps, cam, c.add(0, 0.3, 0), new Vec3(0.3, 1, 0).normalize(), r * 0.85f, 0.06f, WHITE, 0.7f * f, -time * 8, 0);
                Orbs.halo(ps, cam, e.getPosition(pt).add(0, e.getBbHeight() * 0.85, 0), 0.9f + w * 0.3f, RIKA_ROSE, 0.35f * f, 3);
            } else {
                float r = w * (1.2f + t * 0.06f);
                Orbs.sphere(ps, cam, c, r, RIKA_PINK, 0.35f * f, Orbs.SWIRL, time, -time);
                Orbs.darkSphere(ps, cam, c, r * 0.8f, RIKA_DEEP, 0.4f * f, Orbs.BODY, -time * 0.5f, time * 0.3f);
                for (int i = 0; i < 3; i++)
                    Orbs.ring(ps, cam, e.getPosition(pt).add(0, 0.2 + i * 0.6, 0), new Vec3(0, 1, 0), w * (1.5f + t * 0.12f + i), 0.2f, RIKA_ROSE, 0.7f * f, time * (4 + i), 0);
            }
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (age == 0) {
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.55, 0);
                if (kind == 0) {
                    for (int i = 0; i < 40; i++) {   // light pulled inward: she takes it in
                        Vec3 d = randDir();
                        Vec3 at = c.add(d.scale(4));
                        spark(WHITE, RIKA_PINK, 0.8f, 0.08f, 10).setMotion(d.scale(-0.38)).spawn(level, at.x, at.y, at.z);
                    }
                } else {
                    glow(WHITE, RIKA_PINK, 6f, 9f, 16, 0.8f).spawn(level, c.x, c.y, c.z);
                    for (int i = 0; i < 90; i++)
                        spark(WHITE, RIKA_PINK, 2.4f, 0.14f, 20 + R.nextInt(12)).setMotion(randDir().scale(rand(0.5, 1.3))).spawn(level, c.x, c.y, c.z);
                    for (int i = 0; i < 30; i++)
                        dark(1.2f, 3.5f, 40, 0.6f).setMotion(randDir().scale(0.2).add(0, 0.1, 0)).spawn(level, c.x, c.y, c.z);
                    shake(c, 2.2f, 50, 60);
                }
            }
            if (kind == 1 && age < 40 && age % 2 == 0) {   // the pillar of light
                Vec3 b = e.position();
                for (int i = 0; i < 6; i++)
                    glow(RIKA_ROSE, RIKA_PINK, 0.8f, 0.2f, 18, 0.7f).setMotion(new Vec3(0, rand(0.6, 1.2), 0)).spawn(level, b.x + rand(-0.6, 0.6), b.y, b.z + rand(-0.6, 0.6));
            }
            return ++age > (kind == 0 ? 30 : 50);
        }
    }

    /** Rika's scream: rings of force racing outward and a ripple of pink light. */
    static final class RikaScreamFx implements Active {
        final Vec3 c;
        final float radius;
        int age;

        RikaScreamFx(Vec3 c, float radius) {
            this.c = c;
            this.radius = Math.max(4, radius);
            Orbs.add(this::draw);
        }

        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            float t = age + pt;
            if (t > 18) return false;
            for (int i = 0; i < 3; i++) {
                float k = Mth.clamp((t - i * 3) / 12f, 0, 1);
                if (k <= 0) continue;
                float f = 1 - k;
                Orbs.ring(ps, cam, c, new Vec3(0, 1, 0), radius * k, 0.25f, i == 0 ? WHITE : RIKA_PINK, 0.8f * f, 0, 0);
                Orbs.sphere(ps, cam, c, radius * k * 0.9f, RIKA_ROSE, 0.12f * f, Orbs.SWIRL, time, time);
            }
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (age == 0) shake(c, 1.4f, 16, radius * 2.5f);
            return ++age > 18;
        }
    }

    static final class PurpleBlastFx implements Active {
        final Vec3 c;
        final float radius, grow;   // grow = ticks for the sphere to reach full size (about the server's pace)
        int age;

        PurpleBlastFx(Vec3 c, float radius) {
            this.c = c;
            this.radius = Math.max(4f, radius);
            this.grow = Math.max(8f, (float) (4.2 * Math.pow(this.radius, 3) / com.jacob.jjk.sorcery.Sorcery.BLAST_BUDGET) + 6f);
            Orbs.add(this::draw);
        }

        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            float t = age + pt;
            float life = grow + 30;
            if (t > life) return false;
            float g = Mth.clamp(t / grow, 0f, 1f);
            float ease = 1f - (1f - g) * (1f - g);
            float r = radius * (0.08f + 0.92f * ease);
            float fade = t < grow ? 1f : 1f - (t - grow) / 30f;
            float flash = Math.max(0f, 1f - t / 6f);
            Orbs.sphere(ps, cam, c, radius * 0.25f * (1 + t * 0.15f), WHITE, 0.9f * flash, Orbs.CLOUD, time, -time);
            Orbs.darkSphere(ps, cam, c, r, PURPLE_DEEP, 0.55f * fade, Orbs.SWIRL, time * 0.2f, -time * 0.15f);
            Orbs.sphere(ps, cam, c, r * 1.02f, PURPLE, 0.45f * fade, Orbs.SWIRL, -time * 0.3f, time * 0.25f);
            Orbs.sphere(ps, cam, c, r * 1.05f, LILAC, 0.25f * fade, Orbs.BODY, time * 0.4f, time * 0.1f);
            Orbs.halo(ps, cam, c, r * 1.08f, PURPLE, 0.3f * fade, 6);
            float wave = radius * (0.2f + 1.3f * Mth.clamp(t / (grow * 0.8f), 0f, 1f));
            float wf = Math.max(0f, 1f - t / (grow + 12));
            Orbs.ring(ps, cam, c, new Vec3(0, 1, 0), wave, radius * 0.05f, LILAC, 0.8f * wf, time * 2, 0);
            Orbs.ring(ps, cam, c, new Vec3(0, 1, 0), wave * 0.85f, radius * 0.03f, WHITE, 0.6f * wf, -time * 3, 0);
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (age == 0) {
                float k = radius / 4f;
                glow(WHITE, PURPLE, radius * 0.9f, radius * 1.4f, 14, 0.8f).spawn(level, c.x, c.y, c.z);
                for (int i = 0; i < 160; i++)
                    spark(WHITE, PURPLE, 2.2f * k, 0.15f * k, 18 + R.nextInt(14)).setMotion(randDir().scale(rand(0.5, 1.4) * k)).spawn(level, c.x, c.y, c.z);
                shake(c, Math.min(4f, 1.2f + radius / 18f), (int) grow + 40, radius * 5f);
            }
            if (age < grow && age % 2 == 0) {
                float r = radius * Mth.clamp(age / grow, 0.1f, 1f);
                for (int i = 0; i < 24; i++) {
                    Vec3 d = randDir();
                    Vec3 at = c.add(d.scale(r));
                    solid(PURPLE, PURPLE_DEEP, radius * 0.06f + 1f, 0f, 20, 0.6f).setMotion(d.scale(0.3)).spawn(level, at.x, at.y, at.z);
                    dark(radius * 0.05f + 1f, radius * 0.12f + 2f, 50, 0.45f).setMotion(d.scale(0.15).add(0, 0.12, 0)).spawn(level, at.x, at.y, at.z);
                }
            }
            return ++age > grow + 30;
        }
    }

    static final class PurpleFx implements Active {
        final Vec3 dir;
        final Vec3[] b;
        final float radius, range, k; // k = visual scale relative to the smallest (house-level) Purple
        Vec3 pos;
        double traveled;
        boolean started;

        Vec3 prevPos;
        int endAge = -1;
        final Vec3 tiltA, tiltB;

        /** The server says it burst here: stop the flying sphere where it is (the blast takes over). */
        static final List<PurpleFx> LIVE = new ArrayList<>();

        static void burstNear(Vec3 at) {
            PurpleFx best = null;
            double bd = Double.MAX_VALUE;
            for (PurpleFx f : LIVE) {
                double d = f.pos.distanceToSqr(at);
                if (f.endAge < 0 && d < bd) { bd = d; best = f; }
            }
            if (best != null) { best.pos = at; best.prevPos = at; best.endAge = 0; }
        }

        PurpleFx(Vec3 start, Vec3 dir, float radius) {
            LIVE.add(this);
            this.pos = start;
            this.prevPos = start;
            this.dir = dir.normalize();
            this.b = basis(this.dir);
            this.radius = Math.max(PurpleScale.MIN_RADIUS, radius);
            this.range = PurpleScale.range(this.radius);
            this.k = this.radius / 2.2f;
            this.tiltA = this.dir.add(b[1].scale(0.45)).normalize();
            this.tiltB = this.dir.subtract(b[1].scale(0.45)).normalize();
            Orbs.add(this::draw);
        }

        /** Hollow Purple: white-hot core inside a churning violet sphere, red and blue rings still orbiting it. */
        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            if (endAge >= 0) {
                float e = endAge + pt;
                if (e > 16) return false;
                float f = 1f - e / 16f;
                Orbs.darkSphere(ps, cam, pos, (2.2f + e * 0.6f) * k, PURPLE, 0.85f * f, Orbs.SWIRL, time, -time);
                Orbs.darkSphere(ps, cam, pos, (1.8f + e * 0.45f) * k, PURPLE_DEEP, 0.7f * f * f, Orbs.BODY, -time, time);
                Orbs.sphere(ps, cam, pos, (1.0f + e * 0.3f) * k, WHITE, 0.6f * f * f, Orbs.CLOUD, -time, time);
                Orbs.halo(ps, cam, pos, (2.3f + e * 0.6f) * k, PURPLE, 0.25f * f, 4);
                return true;
            }
            Vec3 p = prevPos.lerp(pos, pt);
            float grow = (float) Math.min(1.0, (traveled + pt) / 3.0);
            float pulse = 1f + 0.05f * Mth.sin(time * 18f);
            float r = 2.0f * k * grow;
            float spin = time / (float) Math.sqrt(k); // big spheres churn slower
            Orbs.darkSphere(ps, cam, p, r * pulse, PURPLE, 0.95f, Orbs.BODY, spin * 0.3f, spin * 0.15f);
            Orbs.darkSphere(ps, cam, p, r * 1.015f * pulse, PURPLE_DEEP, 0.95f, Orbs.SWIRL, spin * 0.6f, -spin * 0.7f);
            Orbs.sphere(ps, cam, p, r * 1.03f * pulse, LILAC, 0.4f, Orbs.SWIRL, -spin * 0.9f, spin * 1.1f);
            Orbs.sphere(ps, cam, p, r * 1.04f * pulse, PURPLE, 0.5f, Orbs.SWIRL, spin * 1.2f, spin * 0.5f);
            Orbs.sphere(ps, cam, p, 0.8f * k * grow, WHITE, 0.5f, Orbs.CLOUD, spin, spin);
            Orbs.halo(ps, cam, p, r * 1.05f, PURPLE, 0.22f, 5);
            Orbs.ring(ps, cam, p, tiltA, 2.9f * k * grow, 0.07f * k, RED_HOT, 0.9f, spin * 7, 0);
            Orbs.ring(ps, cam, p, tiltB, 2.9f * k * grow, 0.07f * k, BLUE_CORE, 0.9f, -spin * 7, 0);
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (!started) {
                started = true;
                solid(PURPLE, PURPLE_DEEP, 3f * k, 0f, 8, 0.8f).spawn(level, pos.x, pos.y, pos.z);
                for (int i = 0; i < 24; i++) {
                    Vec3 out = ring(b, i * Math.PI * 2 / 24, 1);
                    spark(WHITE, PURPLE, 1.6f * k, 0.16f * k, 9).setMotion(out.scale(0.7 * k)).spawn(level, pos.x, pos.y, pos.z);
                }
                shake(pos, Math.min(2.5f, 0.8f + radius / 15f), 30 + (int) radius * 2, 30 + radius * 6);
            }
            if (endAge >= 0) {
                boolean done = ++endAge > 16;
                if (done) LIVE.remove(this);
                return done;
            }
            prevPos = pos;
            for (int step = 0; step < Sorcery.PURPLE_STEPS && traveled < range; step++) {
                pos = pos.add(dir.scale(Sorcery.PURPLE_STEP));
                traveled += Sorcery.PURPLE_STEP;
                solid(PURPLE, PURPLE_DEEP, 1.7f * k, 0f, 22, 0.5f).spawn(level, pos.x, pos.y, pos.z);
                double a = traveled * 1.6 / Math.sqrt(k);
                Vec3 r = pos.add(ring(b, a, 2.3 * k));
                Vec3 bl = pos.add(ring(b, a + Math.PI, 2.3 * k));
                solid(RED_HOT, RED_DEEP, 0.45f * k, 0f, 16, 0.95f).spawn(level, r.x, r.y, r.z);
                solid(BLUE_CORE, BLUE_DEEP, 0.45f * k, 0f, 16, 0.95f).spawn(level, bl.x, bl.y, bl.z);
                for (int i = 0; i < 2; i++) {
                    Vec3 out = ring(b, R.nextDouble() * Math.PI * 2, 1);
                    spark(WHITE, PURPLE, 1.3f * k, 0.13f * k, 10).setMotion(out.scale(rand(0.3, 0.6) * k)).spawn(level, pos.x, pos.y, pos.z);
                }
            }
            glow(PURPLE, PURPLE_DEEP, 7f * k, 6.5f * k, 2, 0.12f).spawn(level, pos.x, pos.y, pos.z); // light cast around the sphere
            if (radius > 8 && traveled % 3 < 1.5) shake(pos, 0.25f + radius / 60f, 6, radius * 4); // the ground rumbles as it passes

            if (traveled >= range) {
                solid(PURPLE, PURPLE_DEEP, 8f * k, 1f, 14, 0.85f).spawn(level, pos.x, pos.y, pos.z);
                glow(WHITE, PURPLE, 3f * k, 0f, 8, 0.7f).spawn(level, pos.x, pos.y, pos.z);
                for (int i = 0; i < 80; i++) {
                    spark(WHITE, PURPLE, 2.6f * k, 0.18f * k, 14).setMotion(randDir().scale(rand(0.6, 1.5) * k)).spawn(level, pos.x, pos.y, pos.z);
                }
                for (int i = 0; i < 20; i++) {
                    dark(1.2f * k, 3f * k, 30, 0.6f).setMotion(randDir().scale(0.12 * k)).spawn(level, pos.x, pos.y, pos.z);
                }
                shake(pos, Math.min(2f, 0.9f + radius / 20f), 22, 32 + radius * 4);
                endAge = 0;
                return false;
            }
            return false;
        }
    }

    // ================================================================ Hollow Purple cast (the QTE stages, seen by everyone)

    static final java.util.Map<Integer, PurpleCastFx> CASTS = new java.util.HashMap<>();

    /** Blue in the left hand (stage 1), Red in the right (stage 2), merged and growing while charging (stage 3). */
    static final class PurpleCastFx implements Active {
        final int entityId;
        int stage, stageAge, chargeAge;
        boolean ended;

        PurpleCastFx(int entityId) {
            this.entityId = entityId;
            Orbs.add(this::draw);
        }

        void setStage(int s) {
            stage = s;
            stageAge = 0;
        }

        float chargeFrac() {
            return Math.min(1f, chargeAge / (float) PurpleScale.MAX_CHARGE);
        }

        Vec3[] hands(Entity e, float pt) {
            float yaw = e.getViewYRot(pt) * Mth.DEG_TO_RAD;
            Vec3 forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            Vec3 side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
            float a = stageAge + pt;
            double spread, fwd;
            if (stage < 3) {
                spread = Mth.lerp(Math.min(1, a / 5f), 0.4, 0.95);
                fwd = 0.3;
            } else {
                double t = Math.min(1, a / 10f);
                spread = Mth.lerp(t * t * (3 - 2 * t), 0.95, 0.05);
                fwd = Mth.lerp(t, 0.3, 0.6);
            }
            Vec3 chest = e.getPosition(pt).add(0, e.getBbHeight() * 0.72, 0).add(forward.scale(fwd + 0.25));
            return new Vec3[]{chest.subtract(side.scale(spread)), chest.add(side.scale(spread)), chest, forward, side};
        }

        boolean draw(com.mojang.blaze3d.vertex.PoseStack ps, Vec3 cam, float pt, float time) {
            if (ended) return false;
            ClientLevel level = Minecraft.getInstance().level;
            Entity e = level == null ? null : level.getEntity(entityId);
            if (e == null || !e.isAlive()) return false;
            Minecraft mc = Minecraft.getInstance();
            float k = (e == mc.player && mc.options.getCameraType().isFirstPerson()) ? 0.55f : 1f;
            Vec3[] h = hands(e, pt);
            float merge = stage < 3 ? 0f : Math.min(1f, (stageAge + pt) / 10f);
            float handSize = (1f - merge * 0.85f) * k;
            float appear = Math.min(1f, (stageAge + pt) / 4f);
            // Blue in the left hand
            float bs = stage == 1 ? appear : 1f;
            Orbs.darkSphere(ps, cam, h[0], 0.3f * handSize * bs, BLUE_DEEP, 0.95f, Orbs.BODY, time, 0);
            Orbs.sphere(ps, cam, h[0], 0.31f * handSize * bs, BLUE_CORE, 0.85f, Orbs.SWIRL, -time * 1.4f, time);
            Orbs.halo(ps, cam, h[0], 0.32f * handSize * bs, CE_BLUE, 0.3f, 3);
            if (stage >= 2) {
                float rs = stage == 2 ? appear : 1f;
                Orbs.darkSphere(ps, cam, h[1], 0.3f * handSize * rs, RED_HOT, 0.95f, Orbs.BODY, time, 0);
                Orbs.sphere(ps, cam, h[1], 0.31f * handSize * rs, WHITE, 0.55f, Orbs.SWIRL, -time * 1.4f, time);
                Orbs.halo(ps, cam, h[1], 0.32f * handSize * rs, RED_HOT, 0.3f, 3);
            }
            if (merge > 0) {
                // Grows with the charge: about 2x bigger at a full 10 seconds, with a shudder as it gets unstable.
                float c = chargeFrac();
                float shudder = 1f + c * 0.06f * Mth.sin(time * 40f);
                float r = (0.45f + 0.55f * c) * k * merge * shudder;
                Orbs.darkSphere(ps, cam, h[2], r, PURPLE, 0.95f, Orbs.BODY, time, 0);
                Orbs.darkSphere(ps, cam, h[2], r * 1.02f, PURPLE_DEEP, 0.9f, Orbs.SWIRL, -time * 1.5f, time);
                Orbs.sphere(ps, cam, h[2], r * 1.06f, LILAC, 0.45f, Orbs.SWIRL, time * 1.8f, -time);
                Orbs.halo(ps, cam, h[2], r * 1.1f, PURPLE, 0.3f + 0.2f * c, 3);
                Vec3 f = h[3], s = h[4];
                Orbs.ring(ps, cam, h[2], f.add(s.scale(0.8)).add(0, 0.5, 0), r * 1.7f, 0.02f + 0.02f * c, RED_HOT, 0.8f, time * (5 + 10 * c), 0);
                Orbs.ring(ps, cam, h[2], f.subtract(s.scale(0.8)).add(0, 0.5, 0), r * 1.85f, 0.02f + 0.02f * c, BLUE_CORE, 0.8f, -time * (5 + 10 * c), 0);
            }
            return true;
        }

        @Override
        public boolean tick(ClientLevel level) {
            if (ended) return true;
            Entity e = level.getEntity(entityId);
            if (e == null || !e.isAlive()) {
                ended = true;
                CASTS.remove(entityId);
                return true;
            }
            stageAge++;
            if (stage == 3) chargeAge++;
            Vec3[] h = hands(e, 1f);
            for (int i = 0; i < 2; i++) {
                Vec3 pb = h[0].add(randDir().scale(0.8));
                spark(BLUE_CORE, BLUE_DEEP, 0.35f, 0.05f, 6).setMotion(h[0].subtract(pb).scale(0.16)).spawn(level, pb.x, pb.y, pb.z);
                if (stage >= 2) {
                    Vec3 pr = h[1].add(randDir().scale(0.8));
                    spark(RED_HOT, RED_DEEP, 0.35f, 0.05f, 6).setMotion(h[1].subtract(pr).scale(0.16)).spawn(level, pr.x, pr.y, pr.z);
                }
            }
            if (stage == 3) {
                float c = chargeFrac();
                // The longer it charges, the more the world reacts: energy pulled in from further away, harder shaking.
                int pulls = 2 + (int) (c * 8);
                for (int i = 0; i < pulls; i++) {
                    Vec3 p = h[2].add(randDir().scale(rand(1.5, 2.5 + c * 8)));
                    spark(LILAC, PURPLE, 0.8f + c, 0.07f, 10).setMotion(h[2].subtract(p).scale(0.1)).spawn(level, p.x, p.y, p.z);
                }
                Vec3 body = center(e);
                for (int kk = 0; kk < 3; kk++) {
                    double a = stageAge * 0.5 + kk * Math.PI * 2 / 3;
                    double rr = 1.4 + c * 1.5;
                    Vec3 p = body.add(Math.cos(a) * rr, Math.sin(stageAge * 0.25 + kk) * 0.8, Math.sin(a) * rr);
                    solid(PURPLE, PURPLE_DEEP, 0.3f, 0f, 10, 0.9f).spawn(level, p.x, p.y, p.z);
                }
                if (stageAge % 4 == 0) shake(h[2], 0.08f + 0.5f * c, 6, 10 + c * 30);
                if (c > 0.5f && R.nextInt(6) == 0) boltLine(level, h[2], randDir(), rand(1, 1 + c * 3), 0.06f, false);
            }
            return false;
        }
    }

    static void purpleStage(Entity e, int stage) {
        PurpleCastFx fx = CASTS.get(e.getId());
        if (fx == null || fx.ended) {
            fx = new PurpleCastFx(e.getId());
            CASTS.put(e.getId(), fx);
            PENDING.add(fx);
        }
        fx.setStage(stage);
        if (stage == 1) com.jacob.jjk.client.anim.PlayerAnims.play(e, com.jacob.jjk.client.anim.PlayerAnims.PURPLE_ARMS_OUT);
        if (stage == 3) com.jacob.jjk.client.anim.PlayerAnims.play(e, com.jacob.jjk.client.anim.PlayerAnims.PURPLE_CHARGE);
    }

    static void purpleEnd(ClientLevel level, Entity e, int how) {
        PurpleCastFx fx = CASTS.remove(e.getId());
        Vec3 at = fx != null && !fx.ended ? fx.hands(e, 1f)[2] : center(e).add(e.getLookAngle());
        if (fx != null) fx.ended = true;
        if (how == 1) {
            com.jacob.jjk.client.anim.PlayerAnims.play(e, com.jacob.jjk.client.anim.PlayerAnims.PURPLE_RELEASE);
        } else {
            com.jacob.jjk.client.anim.PlayerAnims.stop(e);
            if (how == 2) { // collapse: it blows up in your hands
                solid(PURPLE, PURPLE_DEEP, 3f, 0f, 10, 0.9f).spawn(level, at.x, at.y, at.z);
                for (int i = 0; i < 40; i++) {
                    spark(WHITE, PURPLE, 1.4f, 0.12f, 12).setMotion(randDir().scale(rand(0.4, 0.9))).spawn(level, at.x, at.y, at.z);
                }
                for (int bolt = 0; bolt < 5; bolt++) boltLine(level, at, randDir(), rand(1.5, 3), 0.08f, false);
                shake(at, 0.8f, 14, 12);
            }
        }
    }

    /** A curse's cursed energy: a black-violet beam with a sickly glow. */
    static void curseBeam(ClientLevel level, Vec3 start, Vec3 dir, float length) {
        Vec3 d = dir.normalize();
        Color sick = new Color(120, 30, 90);
        for (double s = 1; s <= length; s += 0.3) {
            Vec3 p = start.add(d.scale(s));
            dark(0.7f, 0.1f, 14, 0.85f).spawn(level, p.x, p.y, p.z);
            solid(sick, BLACK, 0.45f, 0f, 12, 0.8f).spawn(level, p.x, p.y, p.z);
            if (R.nextInt(4) == 0) spark(sick, BLACK, 1.2f, 0.1f, 8).setMotion(d.scale(0.8)).spawn(level, p.x, p.y, p.z);
        }
        Vec3 end = start.add(d.scale(length));
        dark(2.5f, 0.5f, 14, 0.9f).spawn(level, end.x, end.y, end.z);
        for (int i = 0; i < 25; i++) {
            spark(sick, BLACK, 1.4f, 0.12f, 12).setMotion(randDir().scale(rand(0.4, 0.8))).spawn(level, end.x, end.y, end.z);
        }
        shake(end, 0.5f, 10, 16);
    }

    /** Curses don't leave corpses: they come apart into cursed smoke. */
    static void curseDeath(ClientLevel level, Vec3 c, float size) {
        Color sick = new Color(110, 40, 140);
        int n = (int) (14 * size + 6);
        for (int i = 0; i < n; i++) {
            Vec3 o = randDir().multiply(size * 0.6, size, size * 0.6).scale(rand(0.2, 1.0));
            dark((float) (rand(0.4, 0.9) * size), 0f, 26 + R.nextInt(14), 0.8f).setMotion(o.scale(0.03).add(0, 0.04, 0)).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
        }
        for (int i = 0; i < n; i++) {
            spark(sick, BLACK, 0.6f * size, 0.06f, 12).setMotion(randDir().scale(rand(0.15, 0.35) * size)).spawn(level, c.x, c.y, c.z);
            if (i % 2 == 0) glow(sick, BLACK, 0.3f * size, 0f, 20, 0.6f).setMotion(randDir().scale(0.05).add(0, 0.06, 0)).spawn(level, c.x, c.y, c.z);
        }
    }

    static void eruption(ClientLevel level, Vec3 p, float radius) {
        Color hot = new Color(255, 150, 40), core = new Color(255, 236, 160);
        for (int i = 0; i < 24; i++) {
            double h = rand(0, 5);
            Vec3 o = randDir().multiply(radius * 0.5, 0, radius * 0.5);
            glow(core, hot, (float) rand(0.6, 1.2), 0f, 14 + R.nextInt(8), 0.9f).setMotion(0, 0.35 + R.nextDouble() * 0.3, 0).spawn(level, p.x + o.x, p.y + h * 0.2, p.z + o.z);
            solid(hot, new Color(90, 20, 0), (float) rand(0.3, 0.6), 0f, 16, 0.9f).setMotion(o.scale(0.05).add(0, 0.5 + R.nextDouble() * 0.4, 0)).spawn(level, p.x, p.y + 0.2, p.z);
        }
        for (int i = 0; i < 14; i++) {
            dark((float) rand(0.8, 1.6), 0.3f, 40, 0.7f).setMotion(randDir().scale(0.03).add(0, 0.12, 0)).spawn(level, p.x, p.y + rand(1, 4), p.z);
            spark(core, hot, 1.4f, 0.12f, 10).setMotion(randDir().add(0, 1.4, 0).normalize().scale(rand(0.5, 0.9))).spawn(level, p.x, p.y + 0.3, p.z);
        }
        shake(p, 0.6f, 12, 18);
    }

    static void gazeBeam(ClientLevel level, Vec3 start, Vec3 dir, float length) {
        Vec3 d = dir.normalize();
        for (double s = 0.6; s <= length; s += 0.25) {
            Vec3 p = start.add(d.scale(s));
            glow(LILAC, PURPLE_DEEP, 0.35f, 0.05f, 10, 0.8f).spawn(level, p.x, p.y, p.z);
        }
        Vec3 end = start.add(d.scale(length));
        for (int i = 0; i < 10; i++) star(LILAC, PURPLE, 0.5f, 10).setMotion(randDir().scale(0.1)).spawn(level, end.x, end.y, end.z);
    }

    static void webShot(ClientLevel level, Vec3 start, Vec3 dir, float length) {
        Vec3 d = dir.normalize();
        Color silk = new Color(235, 235, 228);
        for (double s = 0.6; s <= length; s += 0.3) {
            Vec3 p = start.add(d.scale(s));
            solid(silk, silk, 0.18f, 0.1f, 16, 0.9f).spawn(level, p.x, p.y, p.z);
        }
        Vec3 end = start.add(d.scale(length));
        for (int i = 0; i < 12; i++) solid(silk, silk, 0.25f, 0f, 20, 0.9f).setMotion(randDir().scale(0.12)).spawn(level, end.x, end.y, end.z);
    }

    static void bladeSlash(ClientLevel level, Vec3 c, Vec3 dir, float radius) {
        Color teal = new Color(70, 240, 220);
        Vec3 f = dir.multiply(1, 0, 1).normalize();
        double base = Math.atan2(f.z, f.x);
        for (int i = 0; i <= 26; i++) {
            double a = base - 1.0 + 2.0 * i / 26;
            Vec3 o = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 p = c.add(o.scale(radius * 0.85));
            spark(WHITE, teal, 1.0f, 0.1f, 8).setMotion(new Vec3(-o.z, 0, o.x).scale(0.4)).spawn(level, p.x, p.y, p.z);
            glow(teal, BLACK, 0.4f, 0f, 10, 0.7f).spawn(level, p.x, p.y, p.z);
        }
    }

    static void rootSpike(ClientLevel level, Vec3 p) {
        Color bark = new Color(90, 66, 44), leaf = new Color(110, 160, 70);
        for (int i = 0; i < 8; i++) {
            solid(bark, bark, (float) rand(0.2, 0.35), 0f, 18, 1f).setMotion(randDir().scale(0.05).add(0, 0.3, 0)).spawn(level, p.x, p.y + 0.2, p.z);
        }
        for (int i = 0; i < 4; i++) solid(leaf, leaf, 0.2f, 0f, 24, 1f).setMotion(randDir().scale(0.08).add(0, 0.15, 0)).spawn(level, p.x, p.y + 1, p.z);
    }

    // ================================================================ Heavenly Restriction: physical arts

    static final Color PALE = new Color(216, 236, 255);

    /** Shared with the server's crater so the flying chunks match the hole. */
    static final class HeavenlyBodyFx {
        static final double CRATER_RADIUS = com.jacob.jjk.sorcery.HeavenlyBody.CRATER_RADIUS;
    }
    static final Color EMBER = new Color(255, 90, 60);

    /** Colour of the ground under a point, for dust that matches the terrain. */
    static Color groundColor(ClientLevel level, Vec3 p) {
        net.minecraft.core.BlockPos b = net.minecraft.core.BlockPos.containing(p.x, p.y - 0.3, p.z);
        var st = level.getBlockState(b);
        if (st.isAir()) st = level.getBlockState(b = b.below());
        int c = st.getMapColor(level, b).col;
        return new Color(c == 0 ? 0x8A7A66 : c);
    }

    static Color darker(Color c, float k) {
        return new Color((int) (c.getRed() * k), (int) (c.getGreen() * k), (int) (c.getBlue() * k));
    }

    static void flashStep(ClientLevel level, Vec3 start, Vec3 dir, float dist, Entity e) {
        Vec3 f = dir.multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(-f.z, 0, f.x);
        float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z));
        // afterimages: copies of you left along the path, the oldest fading first
        if (e instanceof net.minecraft.client.player.AbstractClientPlayer p) {
            for (int k = 0; k < 4; k++) {
                Ghosts.spawn(p, start.add(f.scale(dist * k / 4.0)), yaw, Ghosts.Pose.DASH, 24, 0xD8ECFF, 0.7f - k * 0.08f, 10 + k * 4);
            }
        }
        Color dust = groundColor(level, start);
        for (int i = 0; i < 20; i++) {  // the ground kicks up where you pushed off
            double a = i * Math.PI * 2 / 20;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            solid(dust, darker(dust, 0.6f), (float) rand(0.3, 0.6), 0f, 18, 0.9f).setMotion(out.scale(0.16).subtract(f.scale(0.08)).add(0, 0.03, 0))
                    .spawn(level, start.x + out.x * 0.3, start.y + 0.1, start.z + out.z * 0.3);
        }
        for (int i = 0; i < 6; i++) dark(0.6f, 1.3f, 24, 0.35f).setMotion(f.scale(-0.05).add(randDir().scale(0.02))).spawn(level, start.x, start.y + 0.4, start.z);
        for (int i = 0; i < 28; i++) {  // speed lines
            double s = rand(0, dist), h = rand(0.15, 1.85);
            Vec3 at = start.add(f.scale(s)).add(side.scale(rand(-0.55, 0.55))).add(0, h, 0);
            spark(WHITE, new Color(150, 200, 255), (float) rand(1.5, 3.0), 0.06f, 6 + R.nextInt(4)).setMotion(f.scale(0.9)).spawn(level, at.x, at.y, at.z);
        }
        for (double s = 0; s < dist; s += 0.45) {
            Vec3 at = start.add(f.scale(s));
            glow(PALE, BLACK, 0.55f, 0f, 8, 0.3f).spawn(level, at.x, at.y + 1.0, at.z);
        }
        // the ground tears up in your wake: slabs of the real blocks jut out of the path, chasing you, then sink back
        for (double s = 0.3; s < dist; s += 0.9) {
            int delay = (int) (s / Math.max(1, dist) * 4);
            for (int lane = -1; lane <= 1; lane++) {
                if (R.nextFloat() > (lane == 0 ? 0.85f : 0.5f)) continue;
                Vec3 at = start.add(f.scale(s + rand(-0.2, 0.2))).add(side.scale(lane * 1.0 + rand(-0.2, 0.2)));
                net.minecraft.core.BlockPos g = DebrisBlocks.groundAt(level, at.x, start.y - 1, at.z);
                DebrisBlocks.uplift(level, g, f.add(side.scale(lane * 0.8)), delay);
            }
        }
        Vec3 end = start.add(f.scale(dist));
        for (int i = 0; i < 12; i++) {  // skid at the end
            solid(dust, darker(dust, 0.6f), (float) rand(0.3, 0.5), 0f, 16, 0.9f)
                    .setMotion(f.scale(rand(0.05, 0.2)).add(side.scale(rand(-0.12, 0.12))).add(0, 0.05, 0)).spawn(level, end.x, end.y + 0.1, end.z);
        }
        shake(start, 0.15f, 5, 8);
    }

    static Vec3 fist(Entity e) {
        Vec3 f = Vec3.directionFromRotation(0, e instanceof LivingEntity le ? le.yBodyRot : e.getYRot());
        return e.position().add(0, 1.0, 0).add(right(e).scale(0.38)).add(f.scale(-0.15));
    }

    static void crushCharge(ClientLevel level, Entity e) {
        for (int k = 0; k < 6; k++) {
            int kk = k;
            later(k * 2 + 1, () -> {
                if (!e.isAlive()) return;
                Vec3 c = fist(e);
                for (int i = 0; i < 8; i++) {  // sparks drawn into the fist
                    Vec3 o = randDir().scale(rand(0.8, 1.3));
                    spark(WHITE, GOLD, 0.7f, 0.07f, 6).setMotion(o.scale(-0.17)).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
                }
                glow(GOLD, new Color(200, 110, 20), 0.5f + kk * 0.08f, 0f, 6, 0.7f).spawn(level, c.x, c.y, c.z);
                if (kk == 5) star(WHITE, GOLD, 0.9f, 8).spawn(level, c.x, c.y, c.z);
            });
        }
    }

    static void crushHit(ClientLevel level, Vec3 pos, Vec3 dir) {
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3[] b = basis(d);
        glow(WHITE, GOLD, 2.6f, 0f, 6, 0.9f).spawn(level, pos.x, pos.y, pos.z);
        solid(WHITE, new Color(255, 225, 170), 1.5f, 0f, 5, 0.8f).spawn(level, pos.x, pos.y, pos.z);
        for (int r = 1; r <= 2; r++) {  // two shockwave rings around the line of the punch
            int rr = r;
            later(r == 1 ? 0 : 2, () -> {
                for (int i = 0; i < 30; i++) {
                    Vec3 out = ring(b, i * Math.PI * 2 / 30, 1);
                    spark(WHITE, GOLD, 1.1f * rr, 0.15f / rr, 8 + rr * 2).setMotion(out.scale(0.45 * rr).add(d.scale(0.3))).spawn(level, pos.x, pos.y, pos.z);
                }
            });
        }
        for (int i = 0; i < 26; i++) {  // the force carries on through the target
            Vec3 v = d.add(randDir().scale(0.45)).normalize().scale(rand(0.6, 1.3));
            spark(WHITE, new Color(255, 190, 90), (float) rand(1.0, 2.2), 0.1f, 8).setMotion(v).spawn(level, pos.x, pos.y, pos.z);
        }
        Color dust = groundColor(level, pos.subtract(0, 0.8, 0));
        for (int i = 0; i < 16; i++) {
            solid(dust, darker(dust, 0.5f), (float) rand(0.3, 0.6), 0f, 20, 0.8f).setMotion(d.scale(rand(0.1, 0.35)).add(randDir().scale(0.08))).spawn(level, pos.x, pos.y - 0.6, pos.z);
        }
        for (int i = 0; i < 6; i++) dark(0.6f, 1.4f, 20, 0.45f).setMotion(d.scale(0.1).add(randDir().scale(0.04))).spawn(level, pos.x, pos.y, pos.z);
        shake(pos, 0.7f, 10, 16);
    }

    static void leapLaunch(ClientLevel level, Vec3 pos) {
        Color dust = groundColor(level, pos);
        for (int i = 0; i < 26; i++) {
            double a = i * Math.PI * 2 / 26;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            solid(dust, darker(dust, 0.6f), (float) rand(0.4, 0.7), 0f, 20, 0.9f).setMotion(out.scale(rand(0.15, 0.3)).add(0, 0.03, 0))
                    .spawn(level, pos.x + out.x * 0.4, pos.y + 0.1, pos.z + out.z * 0.4);
        }
        for (int i = 0; i < 12; i++) {
            spark(WHITE, new Color(200, 220, 255), (float) rand(1.5, 2.6), 0.07f, 7).setMotion(0, rand(0.6, 1.0), 0)
                    .spawn(level, pos.x + rand(-0.6, 0.6), pos.y + 0.2, pos.z + rand(-0.6, 0.6));
        }
        shake(pos, 0.2f, 5, 10);
    }

    static void leapSlam(ClientLevel level, Vec3 pos, float radius) {
        Color dust = groundColor(level, pos);
        // chunks of the ground blown into the air (sampled now, before the crater arrives from the server)...
        int cx = net.minecraft.util.Mth.floor(pos.x), cz = net.minecraft.util.Mth.floor(pos.z);
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            net.minecraft.core.BlockPos g = DebrisBlocks.groundAt(level, cx + dx + 0.5, pos.y - 1, cz + dz + 0.5);
            if (g == null) continue;
            Vec3 out = d < 0.1 ? Vec3.ZERO : new Vec3(dx / d, 0, dz / d);
            if (d <= HeavenlyBodyFx.CRATER_RADIUS + 0.4) {
                var state = DebrisBlocks.stateAt(level, g);
                for (int k = 0; k < (d < 0.8 ? 2 : 1); k++) {
                    DebrisBlocks.thrown(level, g, state, out.scale(rand(0.06, 0.24)).add(rand(-0.05, 0.05), rand(0.4, 0.8), rand(-0.05, 0.05)), R.nextInt(2));
                }
            } else if (d <= radius + 0.6 && R.nextFloat() < 0.7f) {
                DebrisBlocks.uplift(level, g, out.scale(-1), 1 + (int) (d - 2));  // ...and the rim heaves up, tilted outward
            }
        }
        Color bright = new Color(Math.min(255, dust.getRed() + 70), Math.min(255, dust.getGreen() + 70), Math.min(255, dust.getBlue() + 70));
        glow(WHITE, GOLD, 3f, 0f, 6, 0.8f).spawn(level, pos.x, pos.y + 0.3, pos.z);
        for (int w = 0; w < 2; w++) {  // two shockwaves rolling out along the ground
            int ww = w;
            later(w * 3, () -> {
                for (int i = 0; i < 44; i++) {
                    double a = i * Math.PI * 2 / 44;
                    Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                    spark(WHITE, bright, 1.4f, 0.14f, 10).setMotion(out.scale(0.55 + 0.25 * ww)).spawn(level, pos.x + out.x * 0.5, pos.y + 0.15, pos.z + out.z * 0.5);
                    solid(dust, darker(dust, 0.6f), 0.7f, 0.1f, 22, 0.85f).setMotion(out.scale(0.32 + 0.2 * ww).add(0, 0.02, 0))
                            .spawn(level, pos.x + out.x * 0.6, pos.y + 0.1, pos.z + out.z * 0.6);
                }
            });
        }
        for (int l = 0; l < 9; l++) {  // cracks running out from the impact
            double a = l * Math.PI * 2 / 9 + rand(-0.2, 0.2);
            double x = pos.x, z = pos.z;
            for (double s = 0.4; s < radius + 0.5; s += 0.28) {
                a += rand(-0.25, 0.25);
                x += Math.cos(a) * 0.28;
                z += Math.sin(a) * 0.28;
                dark((float) (0.32 - s * 0.04), 0.2f, 50, 0.85f).spawn(level, x, pos.y + 0.05, z);
            }
        }
        for (int i = 0; i < 28; i++) {  // chunks of ground thrown up
            var b = solid(darker(dust, 0.75f), dust, (float) rand(0.15, 0.3), 0.1f, 28, 1f);
            b.setGravity(1.0f);
            Vec3 o = randDir().multiply(1, 0, 1).normalize();
            b.setMotion(o.scale(rand(0.05, 0.25)).add(0, rand(0.35, 0.7), 0)).spawn(level, pos.x + o.x * rand(0.3, radius), pos.y + 0.2, pos.z + o.z * rand(0.3, radius));
        }
        for (int i = 0; i < 16; i++) {  // low dust hugging the ground, rolling outward
            Vec3 o = randDir().multiply(1, 0, 1).normalize();
            double r = rand(0.5, radius);
            solid(dust, darker(dust, 0.7f), (float) rand(0.35, 0.6), 0.9f, 34, 0.28f).setMotion(o.scale(0.05).add(0, 0.01, 0)).spawn(level, pos.x + o.x * r, pos.y + 0.25, pos.z + o.z * r);
        }
        shake(pos, 0.9f, 14, 20);
    }

    static void unshackledStart(ClientLevel level, Entity e) {
        Vec3 c = center(e);
        glow(WHITE, EMBER, 3.5f, 0f, 8, 0.8f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            spark(WHITE, new Color(255, 120, 90), 2f, 0.16f, 10).setMotion(out.scale(0.8)).spawn(level, c.x, e.getY() + 0.3, c.z);
        }
        for (int i = 0; i < 22; i++) {
            glow(WHITE, new Color(255, 200, 180), (float) rand(0.6, 1.0), 0f, 18, 0.7f).setMotion(0, rand(0.3, 0.6), 0)
                    .spawn(level, e.getX() + rand(-0.4, 0.4), e.getY() + rand(0, 1), e.getZ() + rand(-0.4, 0.4));
        }
        for (int i = 0; i < 18; i++) {  // embers thrown off by the burst
            Vec3 v = randDir().scale(rand(0.2, 0.45));
            solid(new Color(255, 150, 110), new Color(120, 20, 10), (float) rand(0.12, 0.22), 0f, 18, 0.9f).setMotion(v).spawn(level, c.x, c.y, c.z);
        }
        for (int i = 0; i < 6; i++) dark(0.35f, 0.7f, 18, 0.35f).setMotion(randDir().scale(0.1)).spawn(level, c.x, c.y - 0.5, c.z);
        shake(c, 0.8f, 16, 20);
    }

    static void unshackledAura(ClientLevel level, Entity e) {
        for (int i = 0; i < 3; i++) {  // heat shimmering off the body
            glow(new Color(255, 245, 235), EMBER, (float) rand(0.25, 0.45), 0f, 14, 0.45f).setMotion(0, rand(0.04, 0.09), 0)
                    .spawn(level, e.getX() + rand(-0.35, 0.35), e.getY() + rand(0, 1.8), e.getZ() + rand(-0.35, 0.35));
        }
        if (R.nextInt(2) == 0) {
            spark(WHITE, EMBER, 0.8f, 0.06f, 6).setMotion(randDir().scale(0.2)).spawn(level, e.getX() + rand(-0.4, 0.4), e.getY() + rand(0.4, 1.6), e.getZ() + rand(-0.4, 0.4));
        }
        double moved = Math.hypot(e.getX() - e.xo, e.getZ() - e.zo);
        if (moved > 0.15 && e instanceof net.minecraft.client.player.AbstractClientPlayer p) {  // fast enough to leave afterimages
            Ghosts.spawn(p, p.position(), p.yBodyRot, Ghosts.Pose.CURRENT, 0, 0xFFE6DA, 0.35f, 6);
        }
    }

    // ================================================================ cursed tools

    static final Color CRIMSON = new Color(220, 40, 40);
    static final Color VIOLET = new Color(170, 90, 255);

    /** A crescent of light along the swing. kind 0 = Slaughter Demon (thin, violet), 1 = Playful Cloud (heavy, crimson). */
    static void toolSlash(ClientLevel level, Vec3 pos, Vec3 dir, int kind) {
        Vec3 f = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = new Vec3(-f.z, 0, f.x);
        Vec3 tiltUp = new Vec3(0, 1, 0).scale(kind == 0 ? 0.45 : -0.25);
        Color a = kind == 1 ? new Color(255, 210, 120) : WHITE, b = kind == 0 ? VIOLET : kind == 1 ? CRIMSON : new Color(140, 60, 255);
        double r = kind == 0 ? 1.0 : 1.4;
        int n = kind == 0 ? 18 : 24;
        for (int i = 0; i <= n; i++) {
            double t = -1.2 + 2.4 * i / n;
            Vec3 o = side.scale(Math.sin(t) * r).add(f.scale(-Math.cos(t) * r * 0.6)).add(tiltUp.scale(Math.sin(t)));
            Vec3 tangent = side.scale(Math.cos(t)).add(f.scale(Math.sin(t) * 0.6)).normalize();
            spark(a, b, kind == 0 ? 0.6f : 0.9f, kind == 0 ? 0.07f : 0.12f, 6).setMotion(tangent.scale(0.25)).spawn(level, pos.x + o.x, pos.y + o.y, pos.z + o.z);
            if (i % 3 == 0) glow(b, BLACK, kind == 0 ? 0.3f : 0.45f, 0f, 6, 0.6f).spawn(level, pos.x + o.x, pos.y + o.y, pos.z + o.z);
        }
        if (kind == 1) {
            glow(new Color(255, 200, 120), CRIMSON, 0.8f, 0f, 4, 0.6f).spawn(level, pos.x, pos.y, pos.z);
            for (int i = 0; i < 10; i++) spark(WHITE, GOLD, 0.8f, 0.1f, 7).setMotion(f.add(randDir().scale(0.5)).normalize().scale(0.6)).spawn(level, pos.x, pos.y, pos.z);
            shake(pos, 0.25f, 5, 10);
        }
    }

    static void bleed(ClientLevel level, Vec3 c, float height) {
        for (int i = 0; i < 4; i++) {
            var b = solid(new Color(160, 20, 40), new Color(50, 0, 30), (float) rand(0.08, 0.16), 0f, 18, 0.95f);
            b.setGravity(0.6f);
            b.setMotion(randDir().multiply(0.03, 0, 0.03)).spawn(level, c.x + rand(-0.3, 0.3), c.y + rand(-0.2, height * 0.3), c.z + rand(-0.3, 0.3));
        }
        for (int i = 0; i < 2; i++) spark(VIOLET, BLACK, 0.4f, 0.04f, 6).setMotion(randDir().scale(0.12)).spawn(level, c.x, c.y, c.z);
    }

    /** The spear cutting a technique apart: glassy shards and fragments of the severed cursed energy. */
    static void nullify(ClientLevel level, Vec3 c, Vec3 dir, boolean cut) {
        Color pale = new Color(200, 230, 255);
        glow(WHITE, pale, cut ? 1.0f : 0.6f, 0f, 4, 0.7f).spawn(level, c.x, c.y, c.z);
        int n = cut ? 26 : 10;
        for (int i = 0; i < n; i++) spark(WHITE, pale, (float) rand(0.4, 1.0), 0.06f, 9).setMotion(randDir().scale(rand(0.2, 0.5))).spawn(level, c.x, c.y, c.z);
        if (!cut) return;
        for (int i = 0; i < 18; i++) {  // fragments of the cut technique, dark and drifting apart
            solid(new Color(40, 20, 60), BLACK, (float) rand(0.12, 0.22), 0f, 24, 0.9f).setMotion(randDir().scale(rand(0.08, 0.2))).spawn(level, c.x, c.y, c.z);
        }
        Vec3[] b = basis(dir.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : dir);
        for (int i = 0; i < 24; i++) {
            Vec3 o = ring(b, i * Math.PI * 2 / 24, 1);
            star(WHITE, pale, 0.35f, 10).setMotion(o.scale(0.3)).spawn(level, c.x, c.y, c.z);
        }
        shake(c, 0.35f, 8, 12);
    }

    /** A curse with its techniques sealed: a slow ring of pale seals turning around it. */
    static void sealed(ClientLevel level, Entity e) {
        double t = (level.getGameTime() % 40) / 40.0 * Math.PI * 2;
        double r = Math.max(0.6, e.getBbWidth() * 0.8), y = e.getY() + e.getBbHeight() * 0.55;
        for (int k = 0; k < 4; k++) {
            double a = t + k * Math.PI / 2;
            solid(new Color(235, 225, 190), new Color(150, 130, 90), 0.18f, 0.1f, 10, 0.95f).spawn(level, e.getX() + Math.cos(a) * r, y, e.getZ() + Math.sin(a) * r);
        }
        spark(new Color(200, 230, 255), BLACK, 0.5f, 0.05f, 6).setMotion(randDir().scale(0.08)).spawn(level, e.getX(), y, e.getZ());
    }

    /** One revolution of Playful Cloud's whirlwind: the staff's arc sweeping all the way around you. */
    static void cloudSpin(ClientLevel level, Entity e, float radius) {
        double base = R.nextDouble() * Math.PI * 2;
        double y = e.getY() + 1.0;
        for (int i = 0; i < 36; i++) {
            double a = base + i * Math.PI * 2 / 36;
            double r = radius * (0.65 + 0.35 * i / 36);
            Vec3 at = new Vec3(e.getX() + Math.cos(a) * r, y + Math.sin(a * 2) * 0.15, e.getZ() + Math.sin(a) * r);
            Vec3 tangent = new Vec3(-Math.sin(a), 0, Math.cos(a));
            spark(new Color(255, 200, 120), CRIMSON, 1.0f, 0.12f, 7).setMotion(tangent.scale(0.5)).spawn(level, at.x, at.y, at.z);
            if (i % 4 == 0) glow(CRIMSON, BLACK, 0.45f, 0f, 7, 0.6f).spawn(level, at.x, at.y, at.z);
        }
        Color dust = groundColor(level, e.position());
        for (int i = 0; i < 14; i++) {
            double a = R.nextDouble() * Math.PI * 2;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            solid(dust, darker(dust, 0.6f), (float) rand(0.25, 0.45), 0f, 14, 0.8f).setMotion(out.scale(0.2).add(0, 0.02, 0))
                    .spawn(level, e.getX() + out.x * 0.6, e.getY() + 0.1, e.getZ() + out.z * 0.6);
        }
    }

    /** Ratio landing. quality 2: the 7:3 line splits across the target in gold; 1: a solid crit; 0: a dull hit. */
    static void ratioHit(ClientLevel level, Vec3 p, Vec3 dir, int quality) {
        Vec3 f = dir.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.multiply(1, 0, 1).normalize();
        Vec3 side = new Vec3(-f.z, 0, f.x);
        if (quality == 0) {
            dark(0.4f, 0.8f, 14, 0.4f).spawn(level, p.x, p.y, p.z);
            for (int i = 0; i < 6; i++) spark(GRAY_C, BLACK, 0.4f, 0.05f, 6).setMotion(randDir().scale(0.15)).spawn(level, p.x, p.y, p.z);
            return;
        }
        Color line = quality == 2 ? GOLD : WHITE;
        double half = quality == 2 ? 2.2 : 1.2;
        for (double s = -half; s <= half; s += 0.08) {  // the cut line through the 7:3 point
            Vec3 at = p.add(side.scale(s));
            spark(WHITE, line, 0.5f, 0.12f, quality == 2 ? 12 : 7).setMotion(side.scale(Math.signum(s) * 0.15)).spawn(level, at.x, at.y, at.z);
        }
        glow(WHITE, line, quality == 2 ? 1.5f : 0.9f, 0f, 5, 0.75f).spawn(level, p.x, p.y, p.z);
        int n = quality == 2 ? 30 : 12;
        for (int i = 0; i < n; i++) spark(WHITE, line, (float) rand(0.8, 1.8), 0.1f, 9).setMotion(f.add(randDir().scale(0.6)).normalize().scale(rand(0.4, 0.9))).spawn(level, p.x, p.y, p.z);
        if (quality == 2) {
            for (int i = 0; i < 16; i++) solid(GOLD, new Color(120, 70, 10), (float) rand(0.12, 0.2), 0f, 22, 0.9f).setMotion(randDir().scale(rand(0.1, 0.3))).spawn(level, p.x, p.y, p.z);
            later(2, () -> {
                for (double s = -half * 1.4; s <= half * 1.4; s += 0.15) {
                    Vec3 at = p.add(side.scale(s));
                    glow(GOLD, BLACK, 0.35f, 0f, 10, 0.7f).spawn(level, at.x, at.y, at.z);
                }
            });
            shake(p, 0.8f, 10, 14);
        } else {
            shake(p, 0.3f, 6, 10);
        }
    }

    static final Color GRAY_C = new Color(170, 170, 170);

    /** Ratio QTE overlay: the target divided into tenths, with the 7:3 point marked in gold. */
    public static void ratioMarks(Entity t) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        double r = Math.max(0.45, t.getBbWidth() * 0.75), h = t.getBbHeight();
        for (int k = 1; k <= 9; k++) {
            boolean gold = k == 7;
            int dots = gold ? 18 : 8;
            double phase = (level.getGameTime() % 20) / 20.0 * Math.PI * 2 / dots;
            for (int i = 0; i < dots; i++) {
                double a = phase + i * Math.PI * 2 / dots;
                double x = t.getX() + Math.cos(a) * r, y = t.getY() + h * k / 10.0, z = t.getZ() + Math.sin(a) * r;
                if (gold) glow(GOLD, new Color(255, 120, 20), 0.22f, 0.1f, 3, 0.95f).spawn(level, x, y, z);
                else solid(new Color(220, 220, 230), GRAY_C, 0.07f, 0.05f, 3, 0.7f).spawn(level, x, y, z);
            }
        }
    }

    /** Maki's glasses: curses nearby give off visible cursed energy. */
    public static void curseSight(Entity e) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (int i = 0; i < 2; i++) {
            glow(VIOLET, new Color(40, 0, 80), (float) rand(0.2, 0.4), 0f, 16, 0.5f).setMotion(0, rand(0.02, 0.05), 0)
                    .spawn(level, e.getX() + rand(-0.5, 0.5) * e.getBbWidth(), e.getY() + rand(0, e.getBbHeight()), e.getZ() + rand(-0.5, 0.5) * e.getBbWidth());
        }
    }

    // ================================================================ cursed tools, batch 2

    static final Color SOUL = new Color(150, 230, 255);
    static final Color EMBER_GOLD = new Color(255, 170, 60);

    /** Split Soul: the target's soul knocked loose. A pale copy of its shape drifts out the back of the cut. */
    static void soulCut(ClientLevel level, Vec3 c, Vec3 dir, float height) {
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        double h = Math.max(0.6, height), w = Math.max(0.35, h * 0.28);
        for (int i = 0; i < 60; i++) {  // a cloud in the shape of the body, offset backward
            double y = rand(-h / 2, h / 2), s = rand(-w, w) * (1 - Math.abs(y) / h * 0.6);
            Vec3 at = c.add(side.scale(s)).add(0, y, 0).add(d.scale(0.3));
            glow(SOUL, new Color(60, 100, 200), 0.18f, 0f, 16 + R.nextInt(8), 0.5f).setMotion(d.scale(rand(0.04, 0.09)).add(0, 0.015, 0)).spawn(level, at.x, at.y, at.z);
        }
        for (double s = -1.1; s <= 1.1; s += 0.07) {  // the diagonal cut
            Vec3 at = c.add(side.scale(s)).add(0, s * 0.55, 0);
            spark(WHITE, SOUL, 0.35f, 0.08f, 7).setMotion(side.scale(0.08)).spawn(level, at.x, at.y, at.z);
        }
        glow(WHITE, SOUL, 0.8f, 0f, 4, 0.7f).spawn(level, c.x, c.y, c.z);
    }

    static void quickDraw(ClientLevel level, Vec3 start, Vec3 dir, float dist, int quality, Entity e) {
        Vec3 f = dir.multiply(1, 0, 1).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-f.x, f.z));
        if (e instanceof net.minecraft.client.player.AbstractClientPlayer p) {
            for (int k = 0; k < 3; k++) Ghosts.spawn(p, start.add(f.scale(dist * k / 3.0)), yaw, Ghosts.Pose.DASH, 20, 0x9FE6FF, 0.6f - k * 0.1f, 10 + k * 4);
        }
        // one long bright line along the cut, then it splits a beat later
        for (double s = 0; s <= dist; s += 0.12) {
            Vec3 at = start.add(f.scale(s)).add(0, 1.0, 0);
            spark(WHITE, SOUL, 0.5f, quality == 2 ? 0.14f : 0.09f, 5).setMotion(f.scale(0.3)).spawn(level, at.x, at.y, at.z);
        }
        later(3, () -> {
            for (double s = 0; s <= dist; s += 0.3) {
                Vec3 at = start.add(f.scale(s)).add(0, 1.0, 0);
                Vec3 v = new Vec3(-f.z, 0, f.x).scale(R.nextBoolean() ? 0.12 : -0.12).add(0, rand(-0.05, 0.05), 0);
                spark(SOUL, BLACK, 0.6f, 0.06f, 8).setMotion(v).spawn(level, at.x, at.y, at.z);
            }
            if (quality == 2) {
                Vec3 end = start.add(f.scale(dist));
                glow(WHITE, SOUL, 1.4f, 0f, 6, 0.8f).spawn(level, end.x, end.y + 1, end.z);
                shake(end, 0.5f, 8, 12);
            }
        });
        shake(start, 0.2f, 4, 8);
    }

    static void chain(ClientLevel level, Vec3 from, Vec3 d, int kind, Entity thrower) {
        Vec3 end = from.add(d);
        ChainFx.add(level, thrower, end, kind);
        later(3, () -> {
            for (int i = 0; i < 10; i++) spark(WHITE, GRAY_C, 0.5f, 0.06f, 6).setMotion(randDir().scale(0.2)).spawn(level, end.x, end.y, end.z);
            if (kind == 0) {
                Color dust = groundColor(level, end);
                for (int i = 0; i < 8; i++) solid(dust, darker(dust, 0.6f), 0.25f, 0f, 14, 0.9f).setMotion(randDir().scale(0.1)).spawn(level, end.x, end.y, end.z);
            }
        });
    }

    /** Where a held blade is, roughly: up and forward from the right hand. */
    static Vec3 bladeAt(Entity e, double along) {
        Vec3 f = Vec3.directionFromRotation(0, e instanceof LivingEntity le ? le.yBodyRot : e.getYRot());
        return e.position().add(0, 0.95 + along * 0.45, 0).add(right(e).scale(0.38)).add(f.scale(0.3 + along * 0.55));
    }

    static void dragonBlock(ClientLevel level, Entity e, float charge) {
        Vec3 f = Vec3.directionFromRotation(0, e instanceof LivingEntity le ? le.yBodyRot : e.getYRot());
        Vec3 c = e.position().add(0, 1.1, 0).add(f.scale(0.7));
        glow(WHITE, EMBER_GOLD, 0.9f + charge / 60f, 0f, 5, 0.8f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 14; i++) spark(WHITE, EMBER_GOLD, 0.7f, 0.08f, 7).setMotion(f.scale(0.2).add(randDir().scale(0.3))).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 8; i++) {  // the absorbed force being drawn into the blade
            Vec3 o = randDir().scale(1.2);
            Vec3 b = bladeAt(e, R.nextDouble());
            glow(EMBER_GOLD, new Color(200, 80, 0), 0.25f, 0f, 8, 0.8f).setMotion(b.subtract(c.add(o)).scale(0.12)).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
        }
    }

    static void dragonCharged(ClientLevel level, Entity e, float charge) {
        int n = 1 + (int) (charge / 12);
        for (int i = 0; i < n; i++) {
            Vec3 b = bladeAt(e, R.nextDouble());
            glow(EMBER_GOLD, new Color(255, 60, 0), (float) rand(0.12, 0.22) + charge / 300f, 0f, 8, 0.8f).setMotion(0, 0.02, 0).spawn(level, b.x, b.y, b.z);
        }
    }

    /** All the stored force let go at once: a ring of shockwave, scaled by how much was stored. */
    static void dragonRelease(ClientLevel level, Vec3 c, Vec3 dir, float charge) {
        float k = Math.min(1f, charge / 60f);
        glow(WHITE, EMBER_GOLD, 1.2f + 1.5f * k, 0f, 6, 0.85f).spawn(level, c.x, c.y, c.z);
        int n = 24 + (int) (24 * k);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            spark(WHITE, EMBER_GOLD, 1.2f + k, 0.14f, 9).setMotion(out.scale(0.5 + 0.5 * k)).spawn(level, c.x, c.y - 0.3, c.z);
        }
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : dir.normalize();
        for (int i = 0; i < 16 + 20 * k; i++) {
            spark(WHITE, new Color(255, 120, 30), (float) rand(1, 2.2), 0.12f, 9).setMotion(d.add(randDir().scale(0.5)).normalize().scale(rand(0.5, 1.1))).spawn(level, c.x, c.y, c.z);
        }
        Color dust = groundColor(level, c.subtract(0, 0.8, 0));
        for (int i = 0; i < 12; i++) {
            Vec3 o = randDir().multiply(1, 0, 1).normalize();
            solid(dust, darker(dust, 0.6f), 0.4f, 0.1f, 18, 0.8f).setMotion(o.scale(0.25).add(0, 0.04, 0)).spawn(level, c.x, c.y - 0.8, c.z);
        }
        shake(c, 0.3f + 0.7f * k, 8 + (int) (8 * k), 16);
    }

    /** Yuta's flying slash: a wide crescent of cursed energy crossing the distance at 1.25 blocks a tick. */
    record Crescent(Vec3 start, Vec3 dir, float length, boolean full, int[] age) implements Active {
        Crescent(Vec3 start, Vec3 dir, float length, boolean full) {
            this(start, dir, length, full, new int[]{0});
        }

        @Override
        public boolean tick(ClientLevel level) {
            int a = age[0]++;
            double s = Math.min(length, 1.5 + a * 1.25);   // starts ahead of the camera
            Vec3 c = start.add(dir.scale(s));
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
            if (side.lengthSqr() < 1e-4) side = new Vec3(1, 0, 0);
            Vec3 up = side.cross(dir).normalize();
            // Fade in by distance from the camera so the caster's own crescent doesn't fill their screen as it leaves.
            double camD = c.distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
            float near = (float) Mth.clamp((camD - 1.5) / 3.0, 0.12, 1.0);
            double r = (full ? 1.9 : 1.4) * (0.5 + 0.5 * near);
            Color inner = full ? new Color(255, 230, 255) : WHITE, outer = new Color(140, 60, 255);
            Color deep = new Color(70, 10, 150);
            int n = full ? 36 : 28;
            for (int i = 0; i <= n; i++) {
                double t = -1.25 + 2.5 * i / n;
                double taper = Math.cos(t * 1.1);               // thick in the middle, thin at the tips
                Vec3 o = side.scale(Math.sin(t) * r).add(dir.scale(-Math.cos(t) * r * 0.45)).add(up.scale(Math.sin(t) * 0.25));
                Vec3 at = c.add(o);
                // Opaque violet body so it reads in daylight, white-hot core on top, a short fading trail behind.
                solid(outer, deep, (float) (0.42 * taper + 0.08) * (full ? 1.25f : 1f) * near, 0.05f, 5, 0.95f).spawn(level, at.x, at.y, at.z);
                spark(inner, outer, 0.9f, (float) (0.2 * taper + 0.04) * (full ? 1.2f : 1f) * near, 3).setMotion(dir.scale(0.3)).spawn(level, at.x, at.y, at.z);
                if (i % 2 == 0 && near > 0.6f) {
                    Vec3 tr = at.subtract(dir.scale(0.7));
                    solid(outer, deep, (float) (0.25 * taper + 0.04), 0f, 7, 0.55f).spawn(level, tr.x, tr.y, tr.z);
                }
            }
            if (a % 2 == 0 && near > 0.6f) glow(outer, BLACK, (float) r * 0.9f, 0f, 6, 0.35f).spawn(level, c.x, c.y, c.z);
            if (s >= length) {
                glow(WHITE, outer, 1.4f, 0f, 6, 0.8f).spawn(level, c.x, c.y, c.z);
                for (int i = 0; i < 16; i++) spark(WHITE, outer, 1f, 0.1f, 8).setMotion(randDir().scale(0.4)).spawn(level, c.x, c.y, c.z);
                return true;
            }
            return false;
        }
    }

    static void nailThrow(ClientLevel level, Vec3 start, Vec3 dir, float length) {
        Vec3 d = dir.normalize();
        for (double s = 0.6; s < length; s += 0.5) {
            Vec3 at = start.add(d.scale(s));
            spark(WHITE, new Color(255, 120, 120), 0.5f, 0.05f, 3 + (int) (s / 4)).setMotion(d.scale(0.5)).spawn(level, at.x, at.y, at.z);
        }
        Vec3 end = start.add(d.scale(length));
        for (int i = 0; i < 5; i++) spark(WHITE, GRAY_C, 0.35f, 0.05f, 5).setMotion(randDir().scale(0.15)).spawn(level, end.x, end.y, end.z);
    }

    static void nailMark(ClientLevel level, Entity e, int count) {
        for (int i = 0; i < count; i++) {
            double x = e.getX() + rand(-0.4, 0.4) * e.getBbWidth(), y = e.getY() + rand(0.2, 0.9) * e.getBbHeight(), z = e.getZ() + rand(-0.4, 0.4) * e.getBbWidth();
            star(new Color(255, 120, 120), new Color(120, 0, 20), 0.18f, 10).spawn(level, x, y, z);
        }
    }

    /** Resonance: the blow lands through every nail at once. A dark red pulse from inside the target. */
    static void resonance(ClientLevel level, Vec3 c, int code) {
        int quality = code / 100, nails = code % 100;   // quality: 0 miss, 1 good, 2 perfect, 3 flawless finisher
        if (quality == 0) {  // a miss: the blow barely carries
            for (int i = 0; i < 6; i++) solid(new Color(150, 40, 50), new Color(40, 0, 10), 0.18f, 0f, 8, 0.7f).setMotion(randDir().scale(0.12)).spawn(level, c.x, c.y, c.z);
            return;
        }
        if (quality == 1) {  // a good beat: a smaller pulse
            glow(new Color(255, 150, 150), new Color(230, 25, 40), 1.0f + nails * 0.2f, 0f, 6, 0.8f).spawn(level, c.x, c.y, c.z);
            for (int i = 0; i < 16; i++) spark(new Color(255, 170, 170), new Color(120, 0, 20), 0.7f, 0.08f, 6).setMotion(randDir().scale(0.35)).spawn(level, c.x, c.y, c.z);
            shake(c, 0.15f, 5, 12);
            return;
        }
        Color red = new Color(230, 25, 40), hot = new Color(255, 200, 200), dark = new Color(70, 0, 15);
        int n = Math.max(1, nails) + (quality >= 3 ? 4 : 0);
        // 1. white-red flash from inside the target
        glow(hot, red, 1.6f + n * 0.35f, 0f, 8, 0.95f).spawn(level, c.x, c.y, c.z);
        glow(red, dark, 2.6f + n * 0.4f, 0f, 14, 0.45f).spawn(level, c.x, c.y, c.z);
        // 2. a thorn of red light bursts out where each nail sits
        for (int k = 0; k < n + 2; k++) {
            Vec3 d = randDir();
            double len = 1.4 + R.nextDouble() * 1.2 + n * 0.2;
            for (double t = 0.2; t < len; t += 0.12) {
                Vec3 at = c.add(d.scale(t));
                float w = (float) (0.32 * (1 - t / len) + 0.04);
                solid(red, dark, w, 0f, 9, 0.95f).spawn(level, at.x, at.y, at.z);
                if (t < len * 0.6) spark(hot, red, 0.9f, w * 0.5f, 5).spawn(level, at.x, at.y, at.z);
            }
        }
        // 3. two crimson shockwave rings
        for (int w = 0; w < 2; w++) {
            int ww = w;
            later(w * 3, () -> {
                int pts = 48;
                for (int i = 0; i < pts; i++) {
                    double a = Math.PI * 2 * i / pts;
                    Vec3 o = new Vec3(Math.cos(a), (ww == 0 ? 0 : 0.35 * Math.sin(a * 2)), Math.sin(a));
                    solid(red, dark, 0.3f, 0.05f, 10, 0.9f).setMotion(o.scale(0.5 + 0.15 * ww)).spawn(level, c.x, c.y, c.z);
                    if (i % 2 == 0) spark(hot, red, 1f, 0.12f, 7).setMotion(o.scale(0.6 + 0.15 * ww)).spawn(level, c.x, c.y, c.z);
                }
            });
        }
        // 4. dark bloom that lingers
        for (int i = 0; i < 8 + n * 3; i++) dark(0.5f, 1.0f, 20, 0.55f).setMotion(randDir().scale(0.1)).spawn(level, c.x, c.y, c.z);
        shake(c, 0.4f + n * 0.1f, 10, 16);
    }

    /**
     * Dragon-Bone parry: a gold clash where the blade turned the blow. quality 0 = mistimed clank, 1 = good, 2 = perfect.
     * Seen from 1.3 blocks by the parrier, so the core flare stays small and gold (no white-out); rays, rings and the
     * HUD edge-glow carry the impact.
     */
    static void parryBurst(ClientLevel level, Entity e, int quality) {
        Minecraft mc = Minecraft.getInstance();
        boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
        Vec3 look = e.getLookAngle();
        Vec3 flat = new Vec3(-look.z, 0, look.x);
        Vec3 side = flat.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 up = side.cross(look).normalize();
        // where the blade meets the blow: out front and off to the sword side
        Vec3 at = e.getEyePosition().add(look.scale(self ? 1.8 : 1.2)).add(side.scale(-0.35)).add(0, -0.3, 0);
        Color gold = new Color(255, 190, 60), pale = new Color(255, 225, 140), ember = new Color(150, 60, 0);
        if (quality <= 0) {  // clank: a few dull sparks off the blade
            for (int i = 0; i < 8; i++) spark(GRAY_C, new Color(60, 60, 60), 0.35f, 0.04f, 5).setMotion(randDir().scale(0.18)).spawn(level, at.x, at.y, at.z);
            return;
        }
        boolean perfect = quality >= 2;
        float k = self ? 0.7f : 1f;   // the parrier sees it close up: scale it back
        glow(pale, gold, (perfect ? 0.9f : 0.6f) * k, 0f, perfect ? 5 : 4, 0.55f).spawn(level, at.x, at.y, at.z);
        int rays = perfect ? 22 : 10;
        for (int i = 0; i < rays; i++) {  // a starburst flat to the blade, longer along the deflection
            double ang = Math.PI * 2 * i / rays + R.nextDouble() * 0.2;
            Vec3 d = side.scale(Math.cos(ang) * 1.3).add(up.scale(Math.sin(ang))).normalize();
            spark(pale, gold, (perfect ? 1.2f : 0.8f) * k, (perfect ? 0.09f : 0.06f) * k, perfect ? 7 : 5)
                    .setMotion(d.scale(perfect ? 0.65 : 0.4)).spawn(level, at.x, at.y, at.z);
        }
        // hot metal: embers kicked off toward the deflection side, falling
        for (int i = 0; i < (perfect ? 14 : 6); i++) {
            Vec3 d = side.scale(-0.4 - R.nextDouble() * 0.5).add(up.scale(R.nextDouble() * 0.5)).add(look.scale(0.2));
            var b = solid(gold, ember, 0.08f, 0f, 12 + R.nextInt(8), 1f);
            b.setGravity(0.6f);
            b.setMotion(d.scale(0.4)).spawn(level, at.x, at.y, at.z);
        }
        if (perfect) {
            for (int w = 0; w < 2; w++) {  // two gold shockwave rings in the blade's plane
                int ww = w;
                later(w * 2, () -> {
                    for (int i = 0; i < 40; i++) {
                        double ang = Math.PI * 2 * i / 40;
                        Vec3 d = side.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                        solid(gold, ember, 0.16f * k, 0.03f, 8, 0.85f).setMotion(d.scale(0.4 + 0.2 * ww)).spawn(level, at.x, at.y, at.z);
                    }
                });
            }
            shake(at, 0.45f, 7, 10);
            if (e == mc.player) CameraKick.kick(0.07f, 260);
        } else {
            shake(at, 0.18f, 4, 8);
            if (e == mc.player) CameraKick.kick(0.03f, 180);
        }
    }

    /** A staggered mob: three dazed stars circle its head. */
    // ================================================================ the last five

    static final Color WORM_PINK = new Color(196, 150, 180), WORM_DEEP = new Color(90, 30, 60);

    /** The storage curse coils out of the body and opens wide (or swallows and slides back in). */
    static void worm(ClientLevel level, Entity e, boolean open) {
        Vec3 c = firstPersonSelf(e) ? e.getEyePosition().add(e.getLookAngle().scale(1.0)).add(0, -0.5, 0) : e.getEyePosition().add(e.getLookAngle().scale(0.45)).add(0, -0.55, 0);
        for (int i = 0; i < (open ? 22 : 12); i++) {
            double a = i * 0.6;
            Vec3 o = new Vec3(Math.cos(a) * 0.3, i * 0.02 - 0.1, Math.sin(a) * 0.3);
            solid(WORM_PINK, WORM_DEEP, 0.16f, 0f, open ? 14 : 8, 1f).setMotion(o.scale(open ? 0.1 : -0.12)).spawn(level, c.x + o.x, c.y + o.y, c.z + o.z);
        }
        if (open) for (int i = 0; i < 6; i++) solid(new Color(160, 40, 60), WORM_DEEP, 0.08f, 0f, 12, 1f).setMotion(randDir().scale(0.06).add(0, -0.05, 0)).spawn(level, c.x, c.y, c.z);
    }

    /** A veil starting to fall: ink pours out of the top of the sky above the user. */
    static void veilDrop(ClientLevel level, Vec3 pos, float radius) {
        for (int i = 0; i < 40; i++) {
            double a = R.nextDouble() * Math.PI * 2, rr = Math.sqrt(R.nextDouble()) * radius * 0.4;
            dark(0.6f, 1.2f, 30, 0.85f).setMotion(0, -0.25, 0).spawn(level, pos.x + Math.cos(a) * rr, pos.y + radius, pos.z + Math.sin(a) * rr);
        }
        for (int i = 0; i < 48; i++) {   // a ring of dust where the curtain will touch down
            double a = i * Math.PI * 2 / 48;
            int d = 30 + R.nextInt(10);
            Vec3 at = pos.add(Math.cos(a) * radius, 0.2, Math.sin(a) * radius);
            later(d, () -> dark(0.5f, 0.9f, 20, 0.7f).setMotion(Math.cos(a) * 0.05, 0.03, Math.sin(a) * 0.05).spawn(level, at.x, at.y, at.z));
        }
        shake(pos, 0.3f, 30, radius * 1.5f);
    }

    static void broomMount(ClientLevel level, Entity e) {
        Color straw = new Color(226, 196, 110);
        for (int i = 0; i < 18; i++) solid(straw, new Color(150, 110, 50), 0.1f, 0f, 16, 1f).setMotion(randDir().scale(0.15).add(0, 0.05, 0)).spawn(level, e.getX(), e.getY() + 0.3, e.getZ());
        glow(new Color(255, 190, 220), new Color(140, 80, 200), 0.8f, 0f, 8, 0.6f).spawn(level, e.getX(), e.getY() + 0.4, e.getZ());
    }

    /** A flying broom leaves a trail of loose straw and a faint pink-violet shimmer, seen by everyone. */
    public static void broomTrail(com.jacob.jjk.tool.last.BroomEntity b) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || b.getDeltaMovement().lengthSqr() < 0.004) return;
        float yaw = b.getYRot() * Mth.DEG_TO_RAD;
        Vec3 back = new Vec3(Mth.sin(yaw), 0, -Mth.cos(yaw)).scale(1.1);
        Vec3 at = b.position().add(back).add(0, 0.25, 0);
        if (b.tickCount % 2 == 0) glow(new Color(255, 180, 220), new Color(120, 70, 200), 0.25f, 0f, 14, 0.5f).spawn(level, at.x, at.y, at.z);
        if (R.nextFloat() < 0.3f) solid(new Color(226, 196, 110), new Color(150, 110, 50), 0.06f, 0f, 24, 1f).setMotion(randDir().scale(0.03).add(0, -0.02, 0)).spawn(level, at.x, at.y, at.z);
    }

    /** Throat medicine: a cool mint glow settles at the throat. */
    static void medicine(ClientLevel level, Entity e) {
        Vec3 c = e.getEyePosition().add(0, -0.35, 0);
        if (firstPersonSelf(e)) c = c.add(e.getLookAngle().scale(0.8));
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14;
            glow(new Color(170, 255, 230), new Color(60, 180, 200), 0.18f, 0f, 16, 0.6f).setMotion(-Math.cos(a) * 0.03, 0.01, -Math.sin(a) * 0.03)
                    .spawn(level, c.x + Math.cos(a) * 0.5, c.y, c.z + Math.sin(a) * 0.5);
        }
    }

    /** Stunned: dazed stars circle the head, a dull flash, and players slump where they stand. */
    static void stun(ClientLevel level, Entity e, int ticks) {
        PENDING.add(new Stagger(e.getId(), ticks, new int[]{0}));
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.75, 0);
        if (!firstPersonSelf(e)) {
            glow(new Color(255, 245, 190), new Color(255, 190, 60), 0.9f, 0f, 6, 0.6f).spawn(level, c.x, c.y, c.z);
            for (int i = 0; i < 10; i++) {
                double a = i * Math.PI * 2 / 10;
                spark(WHITE, new Color(255, 220, 90), 0.25f, 0.03f, 6).setMotion(Math.cos(a) * 0.18, 0.05, Math.sin(a) * 0.18).spawn(level, c.x, c.y, c.z);
            }
        }
        if (e instanceof net.minecraft.world.entity.player.Player) {
            com.jacob.jjk.client.anim.PlayerAnims.playIndex(e, com.jacob.jjk.client.anim.PlayerAnims.STUNNED);
            int id = e.getId();
            later(ticks, () -> {
                Entity en = level.getEntity(id);
                if (en != null) com.jacob.jjk.client.anim.PlayerAnims.stopIf(en, com.jacob.jjk.client.anim.PlayerAnims.STUNNED);
            });
        }
    }

    static void stunResist(ClientLevel level, Entity e) {
        Vec3 c = e.position().add(0, e.getBbHeight() * 0.6, 0);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2 / 12;
            spark(WHITE, new Color(190, 200, 210), 0.22f, 0.02f, 5).setMotion(Math.cos(a) * 0.25, 0, Math.sin(a) * 0.25).spawn(level, c.x, c.y, c.z);
        }
    }

    record Stagger(int entityId, int ticks, int[] age) implements Active {
        @Override
        public boolean tick(ClientLevel level) {
            int a = age[0]++;
            Entity e = level.getEntity(entityId);
            if (e == null || !e.isAlive() || a >= ticks) return true;
            double y = e.getY() + e.getBbHeight() + 0.25, r = e.getBbWidth() * 0.5 + 0.2;
            for (int k = 0; k < 3; k++) {
                double ang = a * 0.45 + k * Math.PI * 2 / 3;
                star(new Color(255, 240, 150), new Color(255, 170, 40), 0.16f, 4)
                        .spawn(level, e.getX() + Math.cos(ang) * r, y + Math.sin(a * 0.3 + k) * 0.06, e.getZ() + Math.sin(ang) * r);
            }
            return false;
        }
    }

    /** Every client tick: effects for tools being held ready (Yuta's charging blade, the quick-draw stance). */
    public static void toolHoldEffects() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        batchThreeHold(level);
        for (var pl : level.players()) {
            if (!pl.isUsingItem()) continue;
            int t = pl.getTicksUsingItem();
            if (pl.getUseItem().is(com.jacob.jjk.registry.ModItems.YUTA_KATANA.get())) {
                int n = Math.min(4, 1 + t / 10);
                for (int i = 0; i < n; i++) {  // cursed energy coiling up the blade
                    double a = (t * 0.7 + i * Math.PI * 2 / n);
                    Vec3 b = pl.position().add(0, 2.0 + Math.sin(a) * 0.15, 0).add(right(pl).scale(0.25 + Math.cos(a) * 0.25));
                    glow(new Color(200, 140, 255), new Color(60, 0, 120), 0.18f + Math.min(t, 40) / 200f, 0f, 8, 0.7f).setMotion(0, 0.03, 0).spawn(level, b.x, b.y, b.z);
                }
                if (t >= com.jacob.jjk.tool.BatchTwoItems.YutaKatana.FULL_CHARGE && t % 4 == 0) {
                    Vec3 b = pl.position().add(0, 2.1, 0);
                    spark(WHITE, new Color(170, 90, 255), 0.6f, 0.06f, 6).setMotion(randDir().scale(0.2)).spawn(level, b.x, b.y, b.z);
                }
            } else if (pl.getUseItem().is(com.jacob.jjk.registry.ModItems.SPLIT_SOUL_KATANA.get()) && t % 2 == 0) {
                Vec3 hip = pl.position().add(0, 0.85, 0).add(right(pl).scale(-0.3));
                glow(SOUL, BLACK, 0.15f, 0f, 10, 0.5f).setMotion(0, 0.02, 0).spawn(level, hip.x + rand(-0.1, 0.1), hip.y, hip.z + rand(-0.1, 0.1));
            }
        }
    }

    static void fizzle(ClientLevel level, Entity e) {
        Vec3 at = center(e).add(e.getLookAngle().scale(0.7));
        for (int i = 0; i < 10; i++) {
            dark(0.25f, 0.6f, 20, 0.5f).setMotion(randDir().scale(0.04).add(0, 0.03, 0)).spawn(level, at.x, at.y, at.z);
        }
        for (int i = 0; i < 8; i++) {
            spark(CE_BLUE, CE_DARK, 0.4f, 0.05f, 8).setMotion(randDir().scale(0.2)).spawn(level, at.x, at.y, at.z);
        }
    }

    // ================================================================ Sukuna

    static void takeoverStart(ClientLevel level, Entity e) {
        Vec3 c = center(e);
        solid(RED_HOT, RED_DEEP, 2.4f, 0f, 12, 0.8f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 26; i++) {
            Vec3 p = c.add(rand(-1.2, 1.2), rand(-1, 1), rand(-1.2, 1.2));
            dark((float) rand(0.3, 0.55), 1.0f, 22 + R.nextInt(10), 0.45f).setMotion(randDir().scale(0.05).add(0, 0.07, 0)).spawn(level, p.x, p.y, p.z);
        }
        for (int i = 0; i < 16; i++) {
            Vec3 p = c.add(rand(-0.8, 0.8), rand(-1, 1), rand(-0.8, 0.8));
            solid(RED_HOT, RED_DEEP, 0.35f, 0f, 18, 0.9f).setMotion(0, rand(0.05, 0.12), 0).spawn(level, p.x, p.y, p.z);
        }
        for (int i = 0; i < 30; i++) {
            spark(RED_HOT, RED_DEEP, 1.4f, 0.12f, 12).setMotion(randDir().scale(rand(0.4, 0.8))).spawn(level, c.x, c.y, c.z);
        }
        for (int bolt = 0; bolt < 4; bolt++) boltLine(level, c, randDir(), rand(2, 3.5), 0.1f, false);
        shake(c, 0.6f, 16, 14);
    }

    static void takeoverAura(ClientLevel level, Entity e) {
        for (int i = 0; i < 4; i++) {
            Vec3 p = e.position().add(rand(-0.45, 0.45), rand(0, e.getBbHeight()), rand(-0.45, 0.45));
            dark((float) rand(0.35, 0.55), 0.9f, 20, 0.6f).setMotion(0, rand(0.04, 0.08), 0).spawn(level, p.x, p.y, p.z);
        }
        Vec3 p = e.position().add(rand(-0.5, 0.5), rand(0.2, e.getBbHeight()), rand(-0.5, 0.5));
        glow(RED_HOT, RED_DEEP, 0.3f, 0f, 14, 0.9f).setMotion(0, 0.05, 0).spawn(level, p.x, p.y, p.z);
    }

    /** Invisible slashes: thin white cuts crossing the target. */
    static void dismantle(ClientLevel level, Vec3 pos, float height) {
        for (int i = 0; i < 3; i++) {
            Vec3 d = randDir();
            Vec3 at = pos.add(rand(-0.3, 0.3), rand(-height * 0.3, height * 0.3), rand(-0.3, 0.3));
            WorldParticleBuilder.create(LodestoneParticleTypes.SPARK_PARTICLE)
                    .setBehavior(SparkParticleBehavior.sparkBehavior().setForcedDirection(d))
                    .setLengthData(GenericParticleData.create(3.2f, 2.2f).build())
                    .setScaleData(GenericParticleData.create(0.12f, 0f).setEasing(Easing.QUAD_IN).build())
                    .setTransparencyData(GenericParticleData.create(1f, 0f).setEasing(Easing.QUAD_IN).build())
                    .setColorData(ColorParticleData.create(WHITE, RED_HOT).build())
                    .setLifetime(5)
                    .enableNoClip().enableForcedSpawn().setFullBrightLighting()
                    .spawn(level, at.x, at.y, at.z);
        }
        for (int i = 0; i < 6; i++) {
            glow(RED_HOT, RED_DEEP, 0.3f, 0f, 12, 0.8f).setMotion(randDir().scale(0.12)).spawn(level, pos.x, pos.y, pos.z);
        }
    }

    static void fingerEat(ClientLevel level, Entity e) {
        Vec3 c = center(e);
        for (int i = 0; i < 48; i++) {
            double a = i * 0.45;
            double r = 2.8 - i * 0.04;
            Vec3 p = c.add(Math.cos(a) * r, -1 + i * 0.05, Math.sin(a) * r);
            solid(RED_HOT, RED_DEEP, 0.55f, 0.1f, 20, 0.95f).setMotion(c.subtract(p).scale(1 / 20.0)).spawn(level, p.x, p.y, p.z);
            if (i % 3 == 0) dark(0.5f, 0.1f, 20, 0.5f).setMotion(c.subtract(p).scale(1 / 20.0)).spawn(level, p.x, p.y, p.z);
        }
        later(18, () -> {
            ClientLevel lvl = Minecraft.getInstance().level;
            if (lvl == null) return;
            dark(2.0f, 0f, 10, 0.6f).spawn(lvl, c.x, c.y, c.z);
            for (int bolt = 0; bolt < 5; bolt++) boltLine(lvl, c, randDir(), rand(1.5, 3), 0.1f, false);
            solid(RED_HOT, RED_DEEP, 2.0f, 0f, 10, 0.8f).spawn(lvl, c.x, c.y, c.z);
            shake(c, 0.5f, 12, 10);
        });
    }

    static void gradeUp(ClientLevel level, Entity e) {
        Vec3 f = e.position();
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI * 2 / 40;
            Vec3 p = f.add(Math.cos(a) * 1.1, 0.1, Math.sin(a) * 1.1);
            star(WHITE, GOLD, 0.25f, 20 + R.nextInt(15)).setMotion(0, rand(0.12, 0.3), 0).spawn(level, p.x, p.y, p.z);
        }
        glow(GOLD, GOLD, 2.5f, 0f, 14, 0.6f).spawn(level, f.x, f.y + 1, f.z);
    }

    static void sixEyes(ClientLevel level, Entity e) {
        Vec3 h = e.getEyePosition();
        glow(WHITE, CYAN, 1.2f, 0f, 12, 0.7f).spawn(level, h.x, h.y, h.z);
        for (int i = 0; i < 30; i++) {
            star(WHITE, CYAN, 0.25f, 25).setMotion(randDir().scale(rand(0.05, 0.15))).spawn(level, h.x, h.y, h.z);
        }
        Vec3[] flat = basis(new Vec3(0, 1, 0));
        for (int i = 0; i < 32; i++) {
            Vec3 out = ring(flat, i * Math.PI * 2 / 32, 1);
            glow(CYAN, BLUE_DEEP, 0.4f, 0f, 14, 0.9f).setMotion(out.scale(0.3)).spawn(level, h.x, h.y, h.z);
        }
    }

    private ClientFx() {}

    // ================================================================ batch three: Kashimo, Mei Mei, Black Rope, Kamutoke

    static final Color CYAN_DEEP = new Color(30, 90, 220);
    public static final java.util.Map<Integer, Integer> STATIC = new java.util.HashMap<>();

    public static int staticOf(Entity e) {
        return e == null ? 0 : STATIC.getOrDefault(e.getId(), 0);
    }

    static Vec3 handPos(Entity e) {
        if (HandTracker.tracked(e)) return HandTracker.hand(e, true, 1f);
        return e.getEyePosition().add(e.getLookAngle().scale(0.6)).add(right(e).scale(0.35)).add(0, -0.35, 0);
    }

    /** Is this the local player, seen from their own eyes? Effects "at the hand" would then sit on the camera. */
    static boolean firstPersonSelf(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        return e == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    /** Where a held weapon's tip appears on screen in first person: well in front of the camera, lower right. */
    static Vec3 fpTip(Entity e) {
        Vec3 look = e.getLookAngle();
        Vec3 up = right(e).cross(look).normalize().scale(-1);
        return e.getEyePosition().add(look.scale(1.4)).add(right(e).scale(0.55)).add(up.scale(0.25));
    }

    static void staticCharge(ClientLevel level, Entity e, int n) {
        int prev = STATIC.getOrDefault(e.getId(), 0);
        if (n <= 0) STATIC.remove(e.getId());
        else STATIC.put(e.getId(), n);
        if (n > prev) {
            Vec3 h = firstPersonSelf(e) ? fpTip(e) : handPos(e).add(0, 0.5, 0);
            for (int i = 0; i < 4 + n * 2; i++) spark(WHITE, CYAN, 0.35f, 0.04f, 5).setMotion(randDir().scale(0.15)).spawn(level, h.x, h.y, h.z);
            for (int i = 0; i < 1 + n / 2; i++) BoltFx.add(h, h.add(randDir().scale(0.5 + n * 0.1)), 2);
        }
    }

    static void staticHit(ClientLevel level, Vec3 pos, Vec3 dir, int n) {
        glow(CYAN, CYAN_DEEP, 0.5f + n * 0.1f, 0f, 4, 0.6f).spawn(level, pos.x, pos.y, pos.z);
        for (int i = 0; i < 6 + n * 3; i++) spark(WHITE, CYAN, 0.5f, 0.05f, 5).setMotion(randDir().scale(0.25).add(dir.scale(0.1))).spawn(level, pos.x, pos.y, pos.z);
        for (int i = 0; i < 1 + n / 2; i++) BoltFx.add(pos, pos.add(randDir().scale(0.8 + rand(0, 0.6))), 2);
    }

    /** A thrown bolt, plus solid sparks along its path so it still reads against a bright sky. */
    static void bolt(ClientLevel level, Vec3 a, Vec3 b, int kind) {
        BoltFx.add(a, b, kind);
        double len = a.distanceTo(b);
        for (double t = 0; t < len; t += 0.35) {
            Vec3 at = a.add(b.subtract(a).scale(t / len)).add(randDir().scale(0.12));
            solid(CYAN, CYAN_DEEP, 0.09f, 0f, 5, 0.9f).spawn(level, at.x, at.y, at.z);
        }
        glow(CYAN, CYAN_DEEP, 0.7f, 0f, 5, 0.5f).spawn(level, b.x, b.y, b.z);
        for (int i = 0; i < 10; i++) spark(WHITE, CYAN, 0.6f, 0.06f, 6).setMotion(randDir().scale(0.3)).spawn(level, b.x, b.y, b.z);
    }

    static void discharge(ClientLevel level, Entity e, int targets) {
        Minecraft mc = Minecraft.getInstance();
        boolean self = e == mc.player && mc.options.getCameraType().isFirstPerson();
        // seen from your own eyes the flash sits further out and smaller: never a white-out over the screen
        Vec3 h = self ? e.getEyePosition().add(e.getLookAngle().scale(2.0)) : handPos(e).add(0, 0.3, 0);
        glow(CYAN, CYAN_DEEP, self ? 0.45f : 1.0f, 0f, 5, self ? 0.4f : 0.6f).spawn(level, h.x, h.y, h.z);
        for (int i = 0; i < 24; i++) spark(WHITE, CYAN, 0.8f, 0.07f, 7).setMotion(randDir().scale(0.4)).spawn(level, h.x, h.y, h.z);
        if (!self) {
            Vec3 c = center(e);
            for (int i = 0; i < 5; i++) BoltFx.add(c.add(randDir().scale(0.3)), c.add(randDir().scale(1.2)), 2, 4);   // the body crackles too
        }
        if (e == Minecraft.getInstance().player) CameraKick.kick(0.03f, 180);
        shake(h, 0.3f, 6, 10);
    }

    static void axeCleave(ClientLevel level, Entity e, float param) {
        boolean full = param >= 100;
        float r = param % 100;
        Vec3 c = e.position();
        float yaw0 = (e.getYRot() + 90) * Mth.DEG_TO_RAD;
        Color steel = new Color(225, 230, 240), dim = new Color(110, 115, 130);
        for (int k = 0; k < 6; k++) {   // the blade's path sweeps all the way round over six ticks
            int kk = k;
            later(k, () -> {
                for (int j = 0; j < 8; j++) {
                    double a = yaw0 - (kk * 8 + j) / 48.0 * Math.PI * 2;
                    Vec3 dirA = new Vec3(Math.cos(a), 0, Math.sin(a));
                    Vec3 tang = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(-1);
                    for (double rr = r * 0.45; rr <= r; rr += 0.45) {
                        Vec3 at = c.add(dirA.scale(rr)).add(0, 1.0 + (rr / r) * 0.15, 0);
                        solid(steel, dim, (float) (0.10 + 0.12 * rr / r), 0.02f, 5, 0.85f).setMotion(tang.scale(0.25)).spawn(level, at.x, at.y, at.z);
                    }
                    Vec3 tip = c.add(dirA.scale(r)).add(0, 1.15, 0);
                    spark(WHITE, steel, 0.7f, 0.07f, 4).setMotion(tang.scale(0.5)).spawn(level, tip.x, tip.y, tip.z);
                }
            });
        }
        // dust thrown out along the ground
        Color dust = groundColor(level, c);
        for (int i = 0; i < 40; i++) {
            double a = R.nextDouble() * Math.PI * 2;
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 at = c.add(d.scale(rand(0.6, r))).add(0, 0.1, 0);
            solid(dust, darker(dust, 0.6f), 0.25f, 0.05f, 16, 0.9f).setMotion(d.scale(0.12).add(0, 0.04, 0)).spawn(level, at.x, at.y, at.z);
        }
        if (full) {   // a full wind-up cracks the ground in a ring
            for (int i = 0; i < 10; i++) {
                double a = i / 10.0 * Math.PI * 2;
                Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 at = c.add(d.scale(r * 0.7));
                DebrisBlocks.uplift(level, DebrisBlocks.groundAt(level, at.x, c.y + 0.5, at.z), d, i % 3);
            }
        }
        if (e == Minecraft.getInstance().player) CameraKick.kick(full ? 0.05f : 0.03f, 220);
        shake(c, full ? 0.5f : 0.3f, 8, 12);
    }

    static void crowBurst(ClientLevel level, Vec3 c) {
        glow(new Color(200, 40, 40), new Color(40, 0, 0), 1.2f, 0f, 6, 0.5f).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 26; i++) dark(0.4f, 0.9f, 20, 0.7f).setMotion(randDir().scale(0.15)).spawn(level, c.x, c.y, c.z);
        for (int i = 0; i < 30; i++) {   // feathers
            var b = solid(new Color(36, 36, 48), new Color(10, 10, 16), 0.09f, 0.04f, 30 + R.nextInt(15), 1f);
            b.setGravity(0.15f);
            b.setMotion(randDir().scale(0.3).add(0, 0.12, 0)).spawn(level, c.x, c.y, c.z);
        }
        for (int i = 0; i < 14; i++) spark(new Color(255, 120, 100), new Color(140, 0, 0), 0.6f, 0.06f, 6).setMotion(randDir().scale(0.4)).spawn(level, c.x, c.y, c.z);
        shake(c, 0.35f, 6, 10);
    }

    static void unravel(ClientLevel level, Vec3 c, Vec3 dir, int q) {
        int threads = q == 0 ? 6 : 16;
        Color thread = new Color(24, 18, 24), crimson = new Color(200, 30, 50);
        for (int k = 0; k < threads; k++) {   // black threads spiral out of it as the technique comes apart
            Vec3 d = randDir();
            Vec3 axis = randDir();
            double len = rand(0.8, q == 2 ? 2.4 : 1.5);
            for (double t = 0; t < len; t += 0.08) {
                Vec3 off = d.scale(t).add(axis.cross(d).normalize().scale(Math.sin(t * 7) * 0.15));
                Vec3 at = c.add(off);
                solid(thread, thread, 0.05f, 0.02f, 10 + (int) (t * 6), 1f).setMotion(d.scale(0.02)).spawn(level, at.x, at.y, at.z);
            }
            spark(new Color(255, 120, 130), crimson, 0.5f, 0.05f, 6).setMotion(d.scale(0.3)).spawn(level, c.x, c.y, c.z);
        }
        if (q >= 1) {
            for (int i = 0; i < 36; i++) {
                double a = i / 36.0 * Math.PI * 2;
                Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
                solid(crimson, new Color(40, 0, 10), 0.14f, 0.02f, 8, 0.9f).setMotion(d.scale(q == 2 ? 0.45 : 0.3)).spawn(level, c.x, c.y, c.z);
            }
            if (q == 2) glow(new Color(255, 80, 90), crimson, 1.2f, 0f, 5, 0.45f).spawn(level, c.x, c.y, c.z);
            shake(c, q == 2 ? 0.4f : 0.2f, 6, 10);
        }
    }

    static void kamutokeStrike(ClientLevel level, Vec3 at, int param) {
        int q = param % 10;
        boolean crater = param >= 10;
        Vec3 top = at.add(rand(-2, 2), 9, rand(-2, 2));   // out of the storm cloud, which hangs low enough to see
        BoltFx.add(top, at, 1, q == 2 ? 9 : 7);
        BoltFx.add(top.add(rand(-1, 1), 0, rand(-1, 1)), at.add(rand(-0.5, 0.5), 0, rand(-0.5, 0.5)), 1, 4);
        // a gold flare at the ground, kept small (the bolt carries the brightness); the shock ring and dirt carry the impact
        glow(new Color(255, 240, 200), GOLD, 1.4f, 0f, 5, 0.55f).spawn(level, at.x, at.y + 0.3, at.z);
        for (int i = 0; i < 48; i++) {
            double a = i / 48.0 * Math.PI * 2;
            Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
            solid(GOLD, EMBER, 0.2f, 0.03f, 10, 0.9f).setMotion(d.scale(0.55)).spawn(level, at.x, at.y + 0.2, at.z);
        }
        Color dust = groundColor(level, at);
        for (int i = 0; i < 30; i++) {
            var b = solid(dust, darker(dust, 0.55f), (float) rand(0.15, 0.3), 0.05f, 24, 1f);
            b.setGravity(1f);
            Vec3 d = randDir().multiply(1, 0, 1).normalize();
            b.setMotion(d.scale(rand(0.1, 0.3)).add(0, rand(0.3, 0.6), 0)).spawn(level, at.x, at.y + 0.2, at.z);
        }
        for (int i = 0; i < 26; i++) spark(new Color(255, 250, 220), GOLD, 1f, 0.07f, 8).setMotion(randDir().scale(0.5).add(0, 0.3, 0)).spawn(level, at.x, at.y + 0.3, at.z);
        Color smoke = new Color(90, 88, 92), smokeEnd = new Color(50, 48, 52);
        for (int i = 0; i < 10; i++) solid(smoke, smokeEnd, (float) rand(0.25, 0.4), 0.7f, 30, 0.45f)   // scorch smoke: grey wisps, not a black wall
                .setMotion(randDir().scale(0.02).add(0, 0.05, 0)).spawn(level, at.x + rand(-0.8, 0.8), at.y + 0.3, at.z + rand(-0.8, 0.8));
        if (crater) {
            for (int i = 0; i < 10; i++) {
                double a = i / 10.0 * Math.PI * 2;
                Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
                Vec3 p = at.add(d.scale(2.2));
                DebrisBlocks.uplift(level, DebrisBlocks.groundAt(level, p.x, at.y + 0.5, p.z), d, i % 3);
            }
        }
        shake(at, q == 2 ? 0.9f : 0.6f, 12, 28);
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.distanceToSqr(at) < 40 * 40) CameraKick.kick(q == 2 ? 0.05f : 0.03f, 260);
    }

    static void kamutokeFizzle(ClientLevel level, Entity e) {
        Vec3 h = e.getEyePosition().add(0, 0.9, 0).add(right(e).scale(0.3));
        for (int i = 0; i < 12; i++) dark(0.3f, 0.8f, 24, 0.4f).setMotion(randDir().scale(0.04).add(0, 0.05, 0)).spawn(level, h.x, h.y, h.z);
        for (int i = 0; i < 6; i++) spark(GOLD, EMBER, 0.3f, 0.03f, 5).setMotion(randDir().scale(0.15)).spawn(level, h.x, h.y, h.z);
    }

    /** Every client tick: Kashimo's crawling static, Mei Mei's wind-up, Kamutoke's gathering storm. */
    static void batchThreeHold(ClientLevel level) {
        Minecraft mc = Minecraft.getInstance();
        for (var pl : level.players()) {
            int st = staticOf(pl);
            if (st > 0 && pl.getMainHandItem().is(com.jacob.jjk.registry.ModItems.KASHIMO_STAFF.get()) && R.nextInt(10) < st) {
                boolean fp = firstPersonSelf(pl);
                Vec3 h = fp ? fpTip(pl) : handPos(pl).add(0, 0.45, 0);
                BoltFx.add(h, h.add(randDir().scale((fp ? 0.15 : 0.35) + st * (fp ? 0.03 : 0.08))), 2);
            }
            if (!pl.isUsingItem()) continue;
            int t = pl.getTicksUsingItem();
            if (pl.getUseItem().is(com.jacob.jjk.registry.ModItems.MEIMEI_AXE.get())) {
                float k = Math.min(1, t / 30f);
                Color dust = groundColor(level, pl.position());
                for (int i = 0; i < 2; i++) {   // dust starts to swirl round your feet as the axe winds back
                    double a = t * (0.25 + 0.3 * k) + i * Math.PI;
                    Vec3 d = new Vec3(Math.cos(a), 0, Math.sin(a));
                    Vec3 at = pl.position().add(d.scale(1.0 + k)).add(0, 0.1, 0);
                    solid(dust, darker(dust, 0.6f), 0.18f, 0.04f, 10, 0.8f).setMotion(new Vec3(-d.z, 0.02, d.x).scale(0.15 + 0.2 * k)).spawn(level, at.x, at.y, at.z);
                }
                if (t == 30) {   // fully wound: a glint along the blade
                    Vec3 h = handPos(pl).add(right(pl).scale(0.6)).add(0, 0.6, 0);
                    for (int i = 0; i < 10; i++) spark(WHITE, new Color(200, 210, 230), 0.4f, 0.05f, 5).setMotion(randDir().scale(0.15)).spawn(level, h.x, h.y, h.z);
                }
            } else if (pl.getUseItem().is(com.jacob.jjk.registry.ModItems.KAMUTOKE.get())) {
                if (!firstPersonSelf(pl)) {   // crackle around the raised Kamutoke (others see it; your own view stays clear)
                    Vec3 h = pl.getEyePosition().add(0, 0.9, 0).add(right(pl).scale(0.3));
                    if (t % 3 == 0) BoltFx.add(h, h.add(randDir().scale(0.5)), 2);
                }
                storm(level, pl, t);   // everyone sees the storm gather over where the holder is looking
            }
        }
    }

    static void storm(ClientLevel level, net.minecraft.world.entity.player.Player p, int t) {
        Vec3 at = clientAim(p, com.jacob.jjk.tool.BatchThree.Kamutoke.RANGE);
        double cy = at.y + 7;   // low enough to stay in view while you aim at the ground
        float k = Math.min(1, t / 20f);
        for (int i = 0; i < 4; i++) {   // the clouds gather and turn
            double a = R.nextDouble() * Math.PI * 2, r = 1 + R.nextDouble() * 5 * k + 1;
            Vec3 c = new Vec3(at.x + Math.cos(a) * r, cy + rand(-0.8, 0.8), at.z + Math.sin(a) * r);
            Vec3 swirl = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(0.06);
            dark((float) (1.2 + R.nextFloat()), 1.8f, 30, 0.35f * k).setMotion(swirl).spawn(level, c.x, c.y, c.z);
        }
        for (int i = 0; i < 3; i++) {   // the marked ground
            double a = t * 0.15 + i * Math.PI * 2 / 3;
            spark(GOLD, EMBER, 0.6f, 0.1f, 5).spawn(level, at.x + Math.cos(a) * 3, at.y + 0.15, at.z + Math.sin(a) * 3);
        }
        if (t % 4 == 0) for (int i = 0; i < 24; i++) {
            double a = i / 24.0 * Math.PI * 2;
            solid(GOLD, EMBER, 0.14f, 0f, 6, 0.8f).spawn(level, at.x + Math.cos(a) * 3, at.y + 0.1, at.z + Math.sin(a) * 3);
        }
        int[] pulses = com.jacob.jjk.tool.BatchThree.Kamutoke.PULSES;
        for (int i = 0; i < 3; i++) {
            if (t != pulses[i]) continue;
            Vec3 c1 = new Vec3(at.x + rand(-3, 3), cy, at.z + rand(-3, 3));
            BoltFx.add(c1, c1.add(rand(-4, 4), rand(-1.5, 0.5), rand(-4, 4)), 1, 4);
            glow(new Color(255, 230, 160), EMBER, 3f + i, 0f, 6, 0.2f + 0.08f * i).spawn(level, c1.x, c1.y, c1.z);
            if (p == Minecraft.getInstance().player) p.playSound(com.jacob.jjk.registry.ModSounds.THUNDER_PULSE.get(), 0.6f + i * 0.3f, 1.1f - i * 0.1f);
            else level.playLocalSound(c1.x, c1.y, c1.z, com.jacob.jjk.registry.ModSounds.THUNDER_PULSE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f + i * 0.4f, 1.1f - i * 0.1f, false);
            // the clap also answers on the marked ground (in view even when the cloud isn't): a flash ring and a static arc
            for (int j = 0; j < 40; j++) {
                double ang = j / 40.0 * Math.PI * 2;
                Vec3 d = new Vec3(Math.cos(ang), 0, Math.sin(ang));
                spark(new Color(255, 245, 200), GOLD, 0.5f + 0.2f * i, 0.08f + 0.02f * i, 6).setMotion(d.scale(0.15 + 0.05 * i))
                        .spawn(level, at.x + d.x * 3, at.y + 0.15, at.z + d.z * 3);
            }
            Vec3 g0 = at.add(rand(-2, 2), 0.1, rand(-2, 2));
            BoltFx.add(g0, g0.add(rand(-1, 1), 1.2 + i * 0.6, rand(-1, 1)), 2, 4);
            if (i == 2) shake(p.position(), 0.25f, 5, 6);
        }
    }

    /** Client-side copy of the server's aim: entity under the crosshair, else the ground where you look. */
    static Vec3 clientAim(net.minecraft.world.entity.player.Player p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), far = eye.add(look.scale(range));
        var bh = p.level().clip(new net.minecraft.world.level.ClipContext(eye, far, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        Vec3 end = bh.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? far : bh.getLocation();
        var eh = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(), p, eye, end, p.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.5),
                en -> en instanceof net.minecraft.world.entity.LivingEntity && en.isAlive() && en != p, 0.5f);
        if (eh != null) return eh.getEntity().position();
        net.minecraft.core.BlockPos.MutableBlockPos bp = net.minecraft.core.BlockPos.containing(end.x, end.y + 0.5, end.z).mutable();
        for (int i = 0; i < 24 && p.level().getBlockState(bp.below()).getCollisionShape(p.level(), bp.below()).isEmpty(); i++) bp.move(0, -1, 0);
        return new Vec3(end.x, bp.getY(), end.z);
    }

    // ================================================================ seen by everyone, not just the caster

    private static final java.util.Map<Integer, int[]> RATIO_AIMS = new java.util.HashMap<>();   // caster -> {target, ticks left}

    /** Someone else is lining up Nanami's Ratio: show the 7:3 lines on their target (the caster's own screen draws them already). */
    static void ratioAim(int casterId, Entity target, boolean on) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getId() == casterId) return;
        if (!on || target == null) {
            RATIO_AIMS.remove(casterId);
            return;
        }
        boolean fresh = !RATIO_AIMS.containsKey(casterId);
        RATIO_AIMS.put(casterId, new int[]{target.getId(), 56});
        if (fresh) PENDING.add(lvl -> {
            int[] a = RATIO_AIMS.get(casterId);
            if (a == null) return true;
            Entity t = lvl.getEntity(a[0]);
            if (t == null || !t.isAlive() || --a[1] <= 0) {
                RATIO_AIMS.remove(casterId);
                return true;
            }
            ratioMarks(t);
            return false;
        });
    }

    private static final java.util.Map<Integer, Integer> FOCUS = new java.util.HashMap<>();   // sorcerer -> technique

    /** A sorcerer working a technique QTE: cursed energy gathers round their hands, in the technique's colour. */
    static void qteFocus(Entity e, int technique) {
        if (technique < 0) {
            FOCUS.remove(e.getId());
            return;
        }
        boolean fresh = !FOCUS.containsKey(e.getId());
        FOCUS.put(e.getId(), technique);
        if (!fresh) return;
        int id = e.getId();
        int[] age = {0};
        PENDING.add(lvl -> {
            Integer tech = FOCUS.get(id);
            Entity en = lvl.getEntity(id);
            if (tech == null || en == null || !en.isAlive() || ++age[0] > 400) {
                FOCUS.remove(id);
                return true;
            }
            var t = com.jacob.jjk.sorcery.Technique.byId(tech);
            String name = t == null ? "" : t.name();
            Color c = name.contains("RED") ? new Color(255, 70, 60) : name.contains("PURPLE") ? PURPLE : name.contains("BLUE") ? new Color(80, 150, 255) : CYAN;
            Color deep = darker(c, 0.35f);
            Vec3 look = en.getLookAngle();
            Vec3 hands = en.getEyePosition().add(look.scale(0.55)).add(0, -0.45, 0);
            if (firstPersonSelf(en)) hands = en.getEyePosition().add(look.scale(1.6)).add(0, -0.55, 0);   // keep it off your own lens
            for (int k = 0; k < 2; k++) {   // energy spiralling into the hands
                double a = age[0] * 0.35 + k * Math.PI;
                Vec3 off = new Vec3(Math.cos(a) * 0.45, Math.sin(age[0] * 0.2 + k) * 0.25, Math.sin(a) * 0.45);
                Vec3 from = hands.add(off);
                spark(WHITE, c, 0.3f, 0.04f, 5).setMotion(off.scale(-0.12)).spawn(lvl, from.x, from.y, from.z);
            }
            if (age[0] % 3 == 0) glow(c, deep, 0.3f, 0.05f, 6, 0.5f).spawn(lvl, hands.x, hands.y, hands.z);
            if (age[0] % 10 == 0) for (int i = 0; i < 20; i++) {   // a faint ring at the feet
                double a = i / 20.0 * Math.PI * 2;
                solid(c, deep, 0.08f, 0f, 10, 0.6f).setMotion(new Vec3(Math.cos(a), 0, Math.sin(a)).scale(0.06)).spawn(lvl, en.getX() + Math.cos(a) * 0.6, en.getY() + 0.05, en.getZ() + Math.sin(a) * 0.6);
            }
            return false;
        });
    }
}
