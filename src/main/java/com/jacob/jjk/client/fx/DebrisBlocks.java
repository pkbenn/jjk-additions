package com.jacob.jjk.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side block chunks: real block models drawn as loose pieces. Nothing in the world changes.
 * UPLIFT pieces jut up out of the ground at an angle, hold, then sink back (Flash Step's wake).
 * THROWN pieces fly up, spin and fall, shrinking away as they land (Leap Strike's blast).
 */
public final class DebrisBlocks {
    private static final RandomSource R = RandomSource.create();

    private enum Mode { UPLIFT, THROWN, PULLED }

    private static final class Chunk {
        final BlockState state;
        final Mode mode;
        final float tiltX, tiltZ, spinX, spinZ, scale;
        final int maxLife;
        Vec3 pos, prevPos, vel, target;
        float rotX, rotZ, prevRotX, prevRotZ;
        int life, delay;

        Chunk(BlockState state, Mode mode, Vec3 pos, Vec3 vel, float tiltX, float tiltZ, float spinX, float spinZ, float scale, int maxLife, int delay) {
            this.state = state;
            this.mode = mode;
            this.pos = this.prevPos = pos;
            this.vel = vel;
            this.tiltX = tiltX;
            this.tiltZ = tiltZ;
            this.spinX = spinX;
            this.spinZ = spinZ;
            this.scale = scale;
            this.maxLife = maxLife;
            this.delay = delay;
        }
    }

    private static final List<Chunk> CHUNKS = new ArrayList<>();

    /** The solid block forming the ground at (x, z), searching a few blocks around y. */
    public static BlockPos groundAt(ClientLevel level, double x, double y, double z) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y) + 1, Mth.floor(z));
        for (int i = 0; i < 5; i++) {
            BlockState s = level.getBlockState(m);
            if (!s.isAir() && s.getRenderShape() == RenderShape.MODEL && s.isSolidRender(level, m) && level.getBlockState(m.above()).getCollisionShape(level, m.above()).isEmpty()) {
                return m.immutable();
            }
            m.move(0, -1, 0);
        }
        return null;
    }

    private static BlockState chunkState(ClientLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return s.isAir() || s.getRenderShape() != RenderShape.MODEL ? Blocks.DIRT.defaultBlockState() : s;
    }

    /** A slab of ground breaking upward at an angle, tilted away from dir. */
    public static void uplift(ClientLevel level, BlockPos ground, Vec3 dir, int delay) {
        if (ground == null) return;
        float tilt = 14 + R.nextFloat() * 22;
        Vec3 d = dir.lengthSqr() < 1e-4 ? new Vec3(R.nextFloat() - 0.5, 0, R.nextFloat() - 0.5).normalize() : dir.normalize();
        // tip the top of the slab away from dir (positive X tilt pitches the top toward -Z, etc.)
        float tiltX = (float) (-d.z * tilt) + (R.nextFloat() - 0.5f) * 8;
        float tiltZ = (float) (d.x * tilt) + (R.nextFloat() - 0.5f) * 8;
        Vec3 at = new Vec3(ground.getX() + 0.5 + (R.nextFloat() - 0.5) * 0.3, ground.getY(), ground.getZ() + 0.5 + (R.nextFloat() - 0.5) * 0.3);
        CHUNKS.add(new Chunk(chunkState(level, ground), Mode.UPLIFT, at, Vec3.ZERO, tiltX, tiltZ, 0, 0, 0.7f + R.nextFloat() * 0.3f, 34 + R.nextInt(10), delay));
    }

    /** A chunk of ground blown into the air. */
    public static void thrown(ClientLevel level, BlockPos from, BlockState state, Vec3 vel, int delay) {
        Vec3 at = new Vec3(from.getX() + 0.5, from.getY() + 0.6, from.getZ() + 0.5);
        CHUNKS.add(new Chunk(state != null ? state : chunkState(level, from), Mode.THROWN, at, vel, 0, 0,
                (R.nextFloat() - 0.5f) * 50, (R.nextFloat() - 0.5f) * 50, 0.35f + R.nextFloat() * 0.4f, 34 + R.nextInt(14), delay));
    }

    /** A chunk of ground torn loose and dragged, spiralling, into a point (Blue). */
    public static void pulled(ClientLevel level, BlockPos from, Vec3 into, int delay) {
        Vec3 at = new Vec3(from.getX() + 0.5, from.getY() + 0.8, from.getZ() + 0.5);
        Chunk c = new Chunk(chunkState(level, from), Mode.PULLED, at, new Vec3(0, 0.25, 0), 0, 0,
                (R.nextFloat() - 0.5f) * 40, (R.nextFloat() - 0.5f) * 40, 0.3f + R.nextFloat() * 0.35f, 60, delay);
        c.target = into;
        CHUNKS.add(c);
    }

    public static BlockState stateAt(ClientLevel level, BlockPos pos) {
        return chunkState(level, pos);
    }

    public static void tick() {
        for (int i = CHUNKS.size() - 1; i >= 0; i--) {
            Chunk c = CHUNKS.get(i);
            if (c.delay > 0) {
                c.delay--;
                continue;
            }
            c.prevPos = c.pos;
            c.prevRotX = c.rotX;
            c.prevRotZ = c.rotZ;
            if (c.mode == Mode.THROWN) {
                c.pos = c.pos.add(c.vel);
                c.vel = c.vel.multiply(0.97, 1, 0.97).add(0, -0.055, 0);
                c.rotX += c.spinX;
                c.rotZ += c.spinZ;
            } else if (c.mode == Mode.PULLED) {
                Vec3 to = c.target.subtract(c.pos);
                double d = to.length();
                if (d < 0.7) { CHUNKS.remove(i); continue; }   // swallowed
                Vec3 n = to.scale(1 / d);
                Vec3 swirl = new Vec3(-n.z, 0, n.x).scale(0.06);   // round and in
                c.vel = c.vel.scale(0.9).add(n.scale(0.05 + 0.25 / Math.max(1, d))).add(swirl);
                c.pos = c.pos.add(c.vel);
                c.rotX += c.spinX;
                c.rotZ += c.spinZ;
            }
            if (++c.life >= c.maxLife) CHUNKS.remove(i);
        }
    }

    public static void render(PoseStack ps, Camera camera, float pt) {
        if (CHUNKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var dispatcher = mc.getBlockRenderer();
        for (Chunk c : CHUNKS) {
            if (c.delay > 0) continue;
            float t = c.life + pt;
            Vec3 p = c.prevPos.lerp(c.pos, pt);
            float scale = c.scale, rise = 0, rx, rz;
            if (c.mode == Mode.UPLIFT) {
                // burst up fast, hold, sink back into the ground
                if (t < 3) rise = Mth.lerp(t / 3f, -0.95f, 0.3f);
                else if (t < c.maxLife * 0.55f) rise = 0.3f;
                else rise = Mth.lerp((t - c.maxLife * 0.55f) / (c.maxLife * 0.45f), 0.3f, -1.0f);
                rx = c.tiltX * Mth.clamp(t / 3f, 0, 1);
                rz = c.tiltZ * Mth.clamp(t / 3f, 0, 1);
            } else {
                rx = Mth.lerp(pt, c.prevRotX, c.rotX);
                rz = Mth.lerp(pt, c.prevRotZ, c.rotZ);
                float left = c.maxLife - t;
                if (left < 8) scale *= Math.max(0, left / 8f);
                if (c.mode == Mode.PULLED) scale *= (float) Math.min(1, p.distanceTo(c.target) / 1.6);   // crushed as it nears the core
            }
            if (scale <= 0.01f) continue;
            // light from the open air above the chunk (sampling inside the ground would render it black)
            BlockPos lightPos = BlockPos.containing(p.x, Math.max(p.y + 1.2, p.y + 0.5 + rise), p.z);
            int light = LevelRenderer.getLightColor(level, lightPos);
            int tint = mc.getBlockColors().getColor(c.state, level, lightPos.below(), 0);
            float r = tint == -1 ? 1 : ((tint >> 16) & 255) / 255f, g = tint == -1 ? 1 : ((tint >> 8) & 255) / 255f, b = tint == -1 ? 1 : (tint & 255) / 255f;
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y + rise, p.z - cam.z);
            ps.translate(0, scale * 0.5, 0);
            ps.mulPose(Axis.XP.rotationDegrees(rx));
            ps.mulPose(Axis.ZP.rotationDegrees(rz));
            ps.scale(scale, scale, scale);
            ps.translate(-0.5, -0.5, -0.5);
            dispatcher.getModelRenderer().renderModel(ps.last(), buffers.getBuffer(net.minecraft.client.renderer.ItemBlockRenderTypes.getRenderType(c.state, false)),
                    c.state, dispatcher.getBlockModel(c.state), r, g, b, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        buffers.endBatch();
    }

    public static void clear() {
        CHUNKS.clear();
    }

    private DebrisBlocks() {}
}
