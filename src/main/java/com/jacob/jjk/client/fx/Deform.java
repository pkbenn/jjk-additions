package com.jacob.jjk.client.fx;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.innate.CursedSpeech.Command;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Cursed Speech bends the bodies of whoever hears it: any mob or player (from any mod) is drawn wrenched, squashed,
 * knocked flat or crumpled for a moment. Purely visual: hitboxes and gameplay don't change. Works by wrapping the
 * entity's normal render in a transform (pushed in RenderLivingEvent.Pre, popped in .Post).
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class Deform {
    record Bend(Command cmd, float start, int ticks, Vec3 away) {}

    static final Map<Integer, Bend> BENDS = new HashMap<>();
    /** Entities whose render we pushed a transform for this frame, so .Post knows to pop it. */
    static final Set<Integer> PUSHED = new HashSet<>();

    static void add(int entityId, int param, Vec3 away) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        Command c = Command.byId(param % 16);
        int ticks = Math.max(1, param / 16);
        Vec3 a = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : away.normalize();
        BENDS.put(entityId, new Bend(c, level.getGameTime(), ticks, a));
    }

    /** Cursed Spirit Manipulation: a curse shrinking into an orb as it's taken in (grow = false), or growing out of a rift. */
    record Shrink(float start, int ticks, Vec3 toward, boolean grow) {}

    static final Map<Integer, Shrink> SHRINKS = new HashMap<>();

    static void shrink(int entityId, int ticks, Vec3 toward, boolean grow) {
        var level = Minecraft.getInstance().level;
        if (level != null) SHRINKS.put(entityId, new Shrink(level.getGameTime(), Math.max(1, ticks), toward, grow));
    }

    /** Idle Transfiguration: a body lumpily swelling and stretching out of shape, then (mostly) settling back. */
    record Warp(float start, int ticks, Vec3 away, long seed) {}

    static final Map<Integer, Warp> WARPS = new HashMap<>();

    static void warp(int entityId, int ticks, Vec3 away) {
        var level = Minecraft.getInstance().level;
        if (level != null) WARPS.put(entityId, new Warp(level.getGameTime(), Math.max(1, ticks), away, entityId * 31L + level.getGameTime()));
    }

    public static void clear() {
        WARPS.clear();
        SHRINKS.clear();
        BENDS.clear();
        PUSHED.clear();
    }

    /** Vanilla and most modded mobs, and players. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        begin(event.getEntity(), event.getPoseStack(), event.getPartialTick());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void post(RenderLivingEvent.Post<?, ?> event) {
        end(event.getEntity(), event.getPoseStack());
    }

    /** GeckoLib mobs (every curse and shikigami here) have their own renderer and their own events. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void preGeo(software.bernie.geckolib.event.GeoRenderEvent.Entity.Pre event) {
        if (event.getEntity() instanceof LivingEntity e) begin(e, event.getPoseStack(), event.getPartialTick());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void postGeo(software.bernie.geckolib.event.GeoRenderEvent.Entity.Post event) {
        if (event.getEntity() instanceof LivingEntity e) end(e, event.getPoseStack());
    }

    static void begin(LivingEntity e, PoseStack ps, float pt) {
        Shrink sh = SHRINKS.get(e.getId());
        if (sh != null) {
            var level = Minecraft.getInstance().level;
            float age = level == null ? 999 : level.getGameTime() + pt - sh.start();
            if (age > sh.ticks() + (sh.grow() ? 0 : 20)) SHRINKS.remove(e.getId());
            else if (age >= 0) {
                float f = Mth.clamp(age / sh.ticks(), 0, 1);
                ps.pushPose();
                PUSHED.add(e.getId());
                if (sh.grow()) {   // climbing out of the rift: tiny and spinning, unfolding to full size
                    float g = 1 - (1 - f) * (1 - f);
                    float s = 0.08f + 0.92f * g;
                    ps.mulPose(new Quaternionf().rotationY((1 - g) * 540 * Mth.DEG_TO_RAD));
                    ps.scale(s, s, s);
                } else {   // squeezed small, spun, and drawn toward the one taking it in
                    float g = f * f;
                    float s = Math.max(0.04f, 1 - 0.96f * g);
                    ps.translate(sh.toward().x * g * 0.9, sh.toward().y * g * 0.9 - 0.5 * g, sh.toward().z * g * 0.9);
                    ps.mulPose(new Quaternionf().rotationY(g * 900 * Mth.DEG_TO_RAD));
                    ps.scale(s, s * (1 - 0.3f * Mth.sin(f * Mth.PI)), s);
                }
                return;
            }
        }
        Warp w = WARPS.get(e.getId());
        if (w != null) {
            var level = Minecraft.getInstance().level;
            float age = level == null ? 999 : level.getGameTime() + pt - w.start();
            if (age > w.ticks()) WARPS.remove(e.getId());
            else if (age >= 0) {
                float f = age / w.ticks();
                float k = (float) Math.sin(Math.min(1, age / 3f) * Math.PI / 2) * (1 - f * f);   // fast in, slow settle
                float s1 = (float) Math.sin(age * 0.9 + w.seed() % 7), s2 = (float) Math.cos(age * 0.7 + w.seed() % 5);
                ps.pushPose();
                PUSHED.add(e.getId());
                ps.mulPose(new Quaternionf().rotationZ(s1 * 14 * k * Mth.DEG_TO_RAD));
                ps.mulPose(new Quaternionf().rotationX(s2 * 10 * k * Mth.DEG_TO_RAD));
                ps.scale(1 + 0.25f * k * s1, 1 - 0.18f * k * s2 + 0.1f * k, 1 + 0.25f * k * s2);
                return;
            }
        }
        Bend b = BENDS.get(e.getId());
        if (b == null) return;
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        float age = level.getGameTime() + pt - b.start();
        if (age < 0) return;
        if (age > b.ticks() + 8) {
            BENDS.remove(e.getId());
            return;
        }
        ps.pushPose();
        PUSHED.add(e.getId());
        apply(ps, b, e, age);
    }

    static void end(LivingEntity e, PoseStack ps) {
        if (PUSHED.remove(e.getId())) ps.popPose();
    }

    /** 0 -> 1 -> 0 over the bend's life: quick in, a hold, settle out. */
    static float envelope(float age, int ticks, float in, float out) {
        if (age < in) return Mth.clamp(age / in, 0, 1);
        if (age > ticks) return Mth.clamp(1 - (age - ticks) / out, 0, 1);
        return 1;
    }

    /** A rotation tilting the body toward / away from the speaker: positive = leaning away. */
    static void lean(PoseStack ps, Vec3 away, float degrees, float height) {
        Vector3f axis = new Vector3f((float) away.z, 0, (float) -away.x);   // horizontal, at right angles to the push
        if (axis.lengthSquared() < 1e-6f) return;
        ps.translate(0, height * 0.05f, 0);
        ps.mulPose(new Quaternionf().rotationAxis(degrees * Mth.DEG_TO_RAD, axis.normalize()));
    }

    static void apply(PoseStack ps, Bend b, LivingEntity e, float age) {
        float h = e.getBbHeight(), w = e.getBbWidth();
        int T = b.ticks();
        switch (b.cmd()) {
            case STOP -> {   // a hard shudder on the word, then perfectly rigid
                float k = Math.max(0, 1 - age / 8f);
                float j = Mth.sin(age * 9.5f) * k;
                ps.translate(j * 0.06f, 0, Mth.cos(age * 7.3f) * k * 0.04f);
                ps.mulPose(new Quaternionf().rotationZ(j * 6 * Mth.DEG_TO_RAD));
                float stiff = 1 + 0.04f * envelope(age, T, 1, 4);
                ps.scale(1 / stiff, stiff, 1 / stiff);
            }
            case BLAST_AWAY -> {   // bent back hard by the blast, then righting itself
                float f = envelope(age, 3, 1.5f, 9);
                lean(ps, b.away(), 38 * f, h);
            }
            case COME_HERE -> {   // dragged forward, toppling toward the speaker
                float f = envelope(age, 5, 2, 8);
                lean(ps, b.away(), -30 * f, h);
                ps.scale(1, 1 + 0.08f * f, 1);
            }
            case RUN_AWAY -> {   // a flinch: shrinking back, turning away
                float f = envelope(age, 3, 1.5f, 8);
                lean(ps, b.away(), 14 * f, h);
                ps.scale(1 - 0.1f * f, 1 - 0.12f * f, 1 - 0.1f * f);
            }
            case SLEEP -> {   // mobs topple onto their side and breathe slowly until it wears off
                if (e instanceof Player) {   // players already slump in their stunned pose: just sag a little
                    float f = envelope(age, T, 4, 6);
                    ps.scale(1, 1 - 0.06f * f, 1);
                    return;
                }
                float f = envelope(age, T, 6, 8);
                float ease = f * f * (3 - 2 * f);
                Vector3f axis = new Vector3f((float) b.away().z, 0, (float) -b.away().x);
                ps.translate(0, (w * 0.5f) * ease, 0);   // lie on the ground, not half sunk into it
                if (axis.lengthSquared() > 1e-6f) ps.mulPose(new Quaternionf().rotationAxis(88 * ease * Mth.DEG_TO_RAD, axis.normalize()));
                float breath = 1 + 0.03f * Mth.sin(age * 0.25f) * ease;
                ps.scale(breath, breath, breath);
            }
            case PLUMMET -> {   // stretched as it's yanked down, then a squash
                float s = age < 5 ? 1 + 0.35f * Mth.clamp(age / 2f, 0, 1) * (1 - age / 5f) : 1 - 0.3f * envelope(age - 5, 3, 1, 6);
                ps.scale(1 / Mth.sqrt(s), s, 1 / Mth.sqrt(s));
            }
            case CRUSH -> {   // flattened as if a weight came down on it, then springing back up past normal and settling
                float sy;
                if (age < 2) sy = 1 - 0.62f * age / 2f;
                else if (age < T - 6) sy = 0.38f + 0.03f * Mth.sin(age * 1.7f);
                else {
                    float t = (age - (T - 6)) / 10f;
                    sy = 1 + (0.38f - 1) * (float) Math.exp(-t * 5) * Mth.cos(t * 12);   // springs back with an overshoot
                }
                sy = Mth.clamp(sy, 0.3f, 1.25f);
                float sx = 1 / Mth.sqrt(sy);
                ps.scale(sx, sy, sx);
            }
            case GET_TWISTED -> {   // wrenched round on itself, the top turning further than the feet, then snapping back
                float turn;
                if (age < 3) turn = 220 * (age / 3f) * (age / 3f);
                else turn = 220 * (float) Math.exp(-(age - 3) * 0.32f) * Mth.cos((age - 3) * 0.9f);
                float f = envelope(age, T, 1, 6);
                ps.mulPose(new Quaternionf().rotationY(turn * Mth.DEG_TO_RAD));
                ps.mulPose(new Quaternionf().rotationZ(Mth.sin(age * 1.3f) * 12 * f * Mth.DEG_TO_RAD));
                float pinch = 1 - 0.18f * f * Math.min(1, Math.abs(turn) / 120f);
                ps.scale(pinch, 1 + (1 - pinch) * 0.6f, pinch);
            }
            case EXPLODE -> {   // swelling up an instant before it goes
                float f = envelope(age, 3, 3, 3);
                float s = 1 + 0.32f * f + 0.05f * Mth.sin(age * 8) * f;
                ps.scale(s, s * 0.95f, s);
            }
            case DIE -> {   // twisted, folded forward and crushed down: a body giving way
                float f = envelope(age, T, 4, 8);
                float turn = 300 * Math.min(1, age / 4f) * (age < T ? 1 : f);
                ps.mulPose(new Quaternionf().rotationY(turn * Mth.DEG_TO_RAD));
                lean(ps, b.away(), -40 * f, h);
                float sy = 1 - 0.45f * f;
                ps.scale(1 + 0.12f * f, sy, 1 + 0.12f * f);
                float shake = Mth.sin(age * 11) * 0.03f * f;
                ps.translate(shake, 0, -shake);
            }
        }
    }

    private Deform() {}
}
