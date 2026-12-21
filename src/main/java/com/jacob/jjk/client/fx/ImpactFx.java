package com.jacob.jjk.client.fx;

import com.jacob.jjk.fx.FxType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Ground impacts shared by every technique: the real blocks of a crater thrown out spinning, a skirt of dust rolling
 * out along the ground, grit, and a shake that falls off with distance. Driven by Terrain.crater on the server, which
 * sends this before the blocks vanish, so the pieces are the blocks that were actually there.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = com.jacob.jjk.JJKMod.MODID, value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ImpactFx {
    static final Random R = new Random();

    /** Most real block pieces one crater throws (they're cheap but not free). */
    static final int MAX_PIECES = 64;

    public static void crater(ClientLevel level, Vec3 c, double r, double depth, float maxHardness) {
        List<BlockPos> cand = new ArrayList<>();
        int ir = Mth.ceil(r), id = Mth.ceil(depth);
        BlockPos base = BlockPos.containing(c);
        for (int dy = -id; dy <= id; dy++)
            for (int dx = -ir; dx <= ir; dx++)
                for (int dz = -ir; dz <= ir; dz++) {
                    if ((dx * dx + dz * dz) / (r * r) + (dy * dy) / (depth * depth) > 1.0) continue;
                    BlockPos p = base.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || s.getRenderShape() != RenderShape.MODEL || s.hasBlockEntity() || !s.getFluidState().isEmpty()) continue;
                    float h = s.getDestroySpeed(level, p);
                    if (h < 0 || h > maxHardness) continue;
                    cand.add(p);
                }
        Collections.shuffle(cand, R);
        int n = Math.min(cand.size(), Math.min(MAX_PIECES, (int) (8 + r * r * 2.2)));
        for (int i = 0; i < n; i++) {
            BlockPos p = cand.get(i);
            Vec3 out = new Vec3(p.getX() + 0.5 - c.x, 0, p.getZ() + 0.5 - c.z);
            out = out.lengthSqr() < 0.01 ? new Vec3(R.nextGaussian(), 0, R.nextGaussian()).normalize() : out.normalize();
            double speed = 0.18 + R.nextDouble() * 0.32 + r * 0.02;
            Vec3 vel = out.scale(speed).add(0, 0.45 + R.nextDouble() * 0.55 + r * 0.03, 0);
            DebrisBlocks.thrown(level, p, level.getBlockState(p), vel, R.nextInt(3));
        }
        // the sound of the ground giving way: a few of the blocks' own break sounds, spread out
        for (int i = 0; i < Math.min(3, n); i++) {
            BlockPos p = cand.get(i);
            BlockState s = level.getBlockState(p);
            level.playLocalSound(p, s.getSoundType().getBreakSound(), SoundSource.BLOCKS, 1.0f, 0.6f + R.nextFloat() * 0.3f, false);
        }
        Color dust = cand.isEmpty() ? new Color(120, 110, 100) : ClientFx.groundColor(level, Vec3.atCenterOf(cand.get(0)));
        dustSkirt(level, c, r, dust);
        Debris.burst(c.add(0, 0.3, 0), (int) (10 + r * 4), Debris.Kind.ROCK, 0.25f + (float) r * 0.04f, 0.5f, 0.18f);
        ClientFx.shake(c, Math.min(1.1f, 0.25f + (float) r * 0.07f), 10 + (int) r * 2, 18 + (float) r * 4);
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dist = cam.distanceTo(c);
        if (dist < r * 4 + 8) CameraKick.kick((float) Math.min(0.06, 0.012 + r * 0.006) * (float) (1 - dist / (r * 4 + 8)), 260);
    }

    /** A low ring of dust rolling outward from the impact, and a column of it hanging in the air. */
    static void dustSkirt(ClientLevel level, Vec3 c, double r, Color dust) {
        Color dark = ClientFx.darker(dust, 0.6f);
        int n = (int) (16 + r * 8);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n + R.nextDouble() * 0.2;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            Vec3 at = c.add(out.scale(r * 0.6)).add(0, 0.2, 0);
            ClientFx.solid(dust, dark, (float) (0.6 + r * 0.12 + R.nextDouble() * 0.5), (float) (1.2 + r * 0.2), 26 + R.nextInt(18), 0.55f)
                    .setMotion(out.scale(0.12 + r * 0.025 + R.nextDouble() * 0.08).add(0, 0.015, 0))
                    .spawn(level, at.x, at.y, at.z);
        }
        for (int i = 0; i < 6 + r * 2; i++) {
            ClientFx.solid(dust, dark, (float) (0.8 + r * 0.15), (float) (1.6 + r * 0.25), 40 + R.nextInt(20), 0.4f)
                    .setMotion((R.nextDouble() - 0.5) * 0.06, 0.05 + R.nextDouble() * 0.08, (R.nextDouble() - 0.5) * 0.06)
                    .spawn(level, c.x + (R.nextDouble() - 0.5) * r, c.y + 0.4, c.z + (R.nextDouble() - 0.5) * r);
        }
    }

    // ---------------------------------------------------------------- every technique's hit, a little harder

    public enum Tier { LIGHT, MEDIUM, HEAVY, MASSIVE }

    private record Hit(Vec3 at, Tier tier, Color color, boolean ground) {}

    static final Color RED_C = new Color(255, 60, 50), MAGMA = new Color(255, 120, 30), ICE = new Color(150, 220, 255), BLOOD = new Color(170, 10, 20),
            CE = new Color(90, 140, 255), GOLD = new Color(255, 200, 90), WHITE = new Color(240, 240, 255), DARK = new Color(60, 10, 30),
            PURPLE = new Color(190, 90, 255), CYAN = new Color(90, 230, 255), STEEL = new Color(200, 200, 210);

    /** Where and how hard each impact effect lands; null for effects that aren't a hit. */
    private static Hit hitFor(FxType type, Vec3 pos, Vec3 dir, float param) {
        Vec3 beamEnd = dir.lengthSqr() < 1e-6 ? pos : pos.add(dir.normalize().scale(param));
        Vec3 vecEnd = pos.add(dir);   // effects whose dir is the whole beam
        return switch (type) {
            case FIST_HIT -> new Hit(pos, Tier.MEDIUM, CE, false);
            case DELAYED_HIT, DISMANTLE, SOUL_CUT, STATIC_HIT, ROUGH_HIT, EMBER_POP -> new Hit(pos, Tier.LIGHT, type == FxType.EMBER_POP ? MAGMA : type == FxType.STATIC_HIT ? CYAN : type == FxType.DISMANTLE ? RED_C : CE, false);
            case TOOL_SLASH -> new Hit(pos, Tier.LIGHT, STEEL, false);
            case BLACK_FLASH -> new Hit(pos, Tier.HEAVY, DARK, false);
            case CRUSH_HIT -> new Hit(pos, Tier.HEAVY, GOLD, false);
            case RATIO_HIT -> new Hit(pos, param >= 2 ? Tier.HEAVY : Tier.MEDIUM, GOLD, false);
            case DRAGON_RELEASE -> new Hit(pos, param > 30 ? Tier.HEAVY : Tier.MEDIUM, GOLD, true);
            case TWIST -> new Hit(pos, Tier.MEDIUM, PURPLE, false);
            case MECH_PUNCH -> new Hit(pos, Tier.HEAVY, STEEL, true);
            case MECH_STOMP -> new Hit(pos, Tier.HEAVY, STEEL, true);
            case ERUPTION, MAGMA_ERUPTION -> new Hit(pos, Tier.MEDIUM, MAGMA, true);
            case METEOR_IMPACT -> new Hit(pos, Tier.MASSIVE, MAGMA, true);
            case KAMUTOKE_STRIKE -> new Hit(pos, param >= 10 ? Tier.MASSIVE : Tier.HEAVY, CYAN, true);
            case SLAM -> new Hit(pos, param >= 4 ? Tier.HEAVY : Tier.MEDIUM, STEEL, true);
            case ROOT_SPIKE, ICE_SPIKE -> new Hit(pos, Tier.LIGHT, type == FxType.ICE_SPIKE ? ICE : new Color(120, 90, 50), true);
            case SHUTTER -> new Hit(pos, Tier.MEDIUM, STEEL, true);
            case SUPERNOVA_BURST -> new Hit(pos, Tier.MEDIUM, BLOOD, true);
            case BLADE_SLASH -> new Hit(pos, Tier.MEDIUM, BLOOD, true);
            case RED -> new Hit(beamEnd, Tier.HEAVY, RED_C, true);
            case CURSE_BEAM -> new Hit(beamEnd, Tier.MEDIUM, PURPLE, true);
            case GAZE_BEAM, PUPPET_SHOT -> new Hit(beamEnd, Tier.LIGHT, type == FxType.GAZE_BEAM ? PURPLE : CE, false);
            case CE_CRESCENT -> new Hit(pos.add(dir.normalize().scale(param % 100)), param >= 100 ? Tier.MEDIUM : Tier.LIGHT, CE, true);
            case CANNON_BEAM -> new Hit(pos.add(dir.normalize().scale(param >= 1000 ? param - 1000 : param)), param >= 1000 ? Tier.HEAVY : Tier.MEDIUM, CE, true);
            case BLOOD_BEAM -> new Hit(vecEnd, Tier.MEDIUM, BLOOD, true);
            case UZUMAKI_FIRE -> new Hit(vecEnd, Tier.HEAVY, DARK, true);
            case BOLT -> param == 2 ? null : new Hit(vecEnd, Tier.MEDIUM, CYAN, true);
            default -> null;
        };
    }

    /** Called for every effect the server sends: if it's a hit, add the shared impact on top of its own look. */
    public static void augment(ClientLevel level, FxType type, Vec3 pos, Vec3 dir, float param) {
        Hit h = hitFor(type, pos, dir, param);
        if (h == null) return;
        Vec3 at = h.at;
        int t = h.tier.ordinal();
        // sparks of the technique's colour, flung out from the point of contact
        for (int i = 0; i < 6 + t * 8; i++)
            ClientFx.spark(Color.WHITE, h.color, 0.5f + t * 0.35f, 0.07f + t * 0.02f, 6 + t * 2)
                    .setMotion(ClientFx.randDir().scale(0.25 + t * 0.18)).spawn(level, at.x, at.y, at.z);
        ClientFx.glow(Color.WHITE, h.color, 0.6f + t * 0.6f, 0f, 4 + t, 0.8f).spawn(level, at.x, at.y, at.z);
        // the ground answers when the hit lands on or near it
        BlockPos ground = DebrisBlocks.groundAt(level, at.x, at.y + 0.5, at.z);
        boolean onGround = ground != null && at.y - (ground.getY() + 1) < 2.6;
        if (onGround && t >= 1) {
            Vec3 g = new Vec3(at.x, ground.getY() + 1.02, at.z);
            double ring = 1.5 + t * 1.4;
            shockRing(level, g, ring, h.color);
            dustSkirt(level, g, ring * 0.5, ClientFx.groundColor(level, Vec3.atCenterOf(ground)));
            int pieces = t == 1 ? 5 : t == 2 ? 12 : 24;
            for (int i = 0; i < pieces; i++) {
                double a = R.nextDouble() * Math.PI * 2, rr = R.nextDouble() * ring * 0.8;
                BlockPos from = DebrisBlocks.groundAt(level, at.x + Math.cos(a) * rr, at.y + 0.5, at.z + Math.sin(a) * rr);
                if (from == null) continue;
                Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
                DebrisBlocks.thrown(level, from, null, out.scale(0.12 + R.nextDouble() * 0.2 + t * 0.05).add(0, 0.35 + R.nextDouble() * 0.35 + t * 0.1, 0), R.nextInt(3));
            }
            if (t >= 2) for (int i = 0; i < 6 + t * 2; i++) {   // slabs of ground tipping up in a ring
                double a = i * Math.PI * 2 / (6 + t * 2);
                BlockPos from = DebrisBlocks.groundAt(level, at.x + Math.cos(a) * ring * 0.7, at.y + 0.5, at.z + Math.sin(a) * ring * 0.7);
                DebrisBlocks.uplift(level, from, new Vec3(Math.cos(a), 0, Math.sin(a)).scale(-1), i % 3);
            }
        } else if (t >= 1) {
            Debris.burst(at, 4 + t * 4, Debris.Kind.SHARD, 0.2f + t * 0.08f, 0.3f, 0.12f);   // mid-air: shards instead
        }
        // shake and an impact frame for the people close enough to feel it
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double dist = cam.distanceTo(at);
        if (t >= 1) ClientFx.shake(at, 0.12f + t * 0.22f, 6 + t * 3, 10 + t * 8);
        if (t >= 2) level.playLocalSound(at.x, at.y, at.z, (t >= 3 ? com.jacob.jjk.registry.ModSounds.IMPACT_MASSIVE : com.jacob.jjk.registry.ModSounds.IMPACT_HEAVY).get(),
                SoundSource.PLAYERS, t >= 3 ? 2.6f : 1.6f, 0.9f + R.nextFloat() * 0.2f, false);
        if (t >= 2 && dist < 14 + t * 8) {
            float k = (float) (1 - dist / (14 + t * 8));
            CameraKick.kick((0.02f + t * 0.012f) * k, 200);
            flash(h.color, (0.18f + 0.08f * t) * k, t >= 3 ? 220 : 130);
        }
    }

    /** A thin bright ring racing out along the ground. */
    static void shockRing(ClientLevel level, Vec3 c, double r, Color col) {
        int n = (int) (14 + r * 6);
        for (int i = 0; i < n; i++) {
            double a = i * Math.PI * 2 / n;
            Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a));
            ClientFx.glow(Color.WHITE, col, 0.35f, 0.1f, 9, 0.7f).setMotion(out.scale(r / 9.0)).spawn(level, c.x, c.y + 0.05, c.z);
            ClientFx.solid(new Color(200, 190, 175), new Color(120, 110, 100), 0.3f, 0.8f, 14, 0.5f)
                    .setMotion(out.scale(r / 14.0).add(0, 0.01, 0)).spawn(level, c.x, c.y + 0.1, c.z);
        }
    }

    // ---------------------------------------------------------------- impact frame: a single bright frame on a big hit

    private static long flashStart = -1, flashMs;
    private static float flashAlpha;
    private static Color flashColor = Color.WHITE;

    public static void flash(Color c, float alpha, long ms) {
        long now = System.currentTimeMillis();
        if (flashStart >= 0 && now - flashStart < flashMs && alpha < currentFlash(now)) return;
        flashStart = now;
        flashMs = ms;
        flashAlpha = Math.min(0.45f, alpha);
        flashColor = c;
    }

    static float currentFlash(long now) {
        if (flashStart < 0) return 0;
        float f = (now - flashStart) / (float) flashMs;
        return f >= 1 ? 0 : flashAlpha * (1 - f) * (1 - f);
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void renderFlash(net.neoforged.neoforge.client.event.RenderGuiEvent.Post event) {
        float a = currentFlash(System.currentTimeMillis());
        if (a <= 0.005f) return;
        var g = event.getGuiGraphics();
        // mostly white with a tint of the technique, the way a real impact frame blows out
        int r = (flashColor.getRed() + 255 * 2) / 3, gr = (flashColor.getGreen() + 255 * 2) / 3, b = (flashColor.getBlue() + 255 * 2) / 3;
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((int) (a * 255) << 24) | (r << 16) | (gr << 8) | b);
    }

    private ImpactFx() {}
}
