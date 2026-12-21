package com.jacob.jjk.client.anim;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Whole-body lean for the physical-art animations. The animation library's own whole-body rotation doesn't tilt
 * forward along the player's facing, so the lean is applied here: the whole player tips around the hips, toward
 * where they face (positive = forward). Limb poses still come from the animation files.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class PlayerLean {
    private record Curve(float[] t, float[] deg, boolean hold) {
        float at(float s) {
            if (s <= t[0]) return deg[0];
            for (int i = 1; i < t.length; i++) {
                if (s <= t[i]) {
                    float f = (s - t[i - 1]) / (t[i] - t[i - 1]);
                    f = f * f * (3 - 2 * f);
                    return Mth.lerp(f, deg[i - 1], deg[i]);
                }
            }
            return hold ? deg[deg.length - 1] : 0;
        }

        float length() {
            return t[t.length - 1];
        }
    }

    /** Whole-body spins around the vertical axis (degrees turned so far), for spinning attacks. */
    private static final Map<String, Curve> SPINS = Map.of(
            "cloud_spin", new Curve(new float[]{0, 0.06f, 0.75f, 0.85f}, new float[]{0, 0, 1080, 1080}, false),
            "axe_spin", new Curve(new float[]{0, 0.04f, 0.40f, 0.80f}, new float[]{0, 0, 360, 360}, false));

    private static final Map<String, Curve> CURVES = Map.of(
            "flash_step", new Curve(new float[]{0, 0.04f, 0.30f, 0.50f}, new float[]{0, 28, 24, 0}, false),
            "crush_charge", new Curve(new float[]{0, 0.12f, 0.45f, 0.65f}, new float[]{0, 8, 8, 0}, false),
            "crushing_blow", new Curve(new float[]{0, 0.07f, 0.35f, 0.62f}, new float[]{8, 16, 14, 0}, false),
            "leap_launch", new Curve(new float[]{0, 0.10f, 0.26f}, new float[]{0, 22, -10}, true),
            "leap_slam", new Curve(new float[]{0, 0.06f, 0.45f, 0.80f}, new float[]{-10, 36, 32, 0}, false),
            "unshackled", new Curve(new float[]{0, 0.25f, 0.52f, 1.0f, 1.3f}, new float[]{0, 26, -12, -10, 0}, false),
            "cloud_spin", new Curve(new float[]{0, 0.06f, 0.70f, 0.85f}, new float[]{0, 12, 12, 0}, false),
            "ratio_chop", new Curve(new float[]{0, 0.10f, 0.20f, 0.50f, 0.75f}, new float[]{0, -8, 22, 20, 0}, false),
            "spear_thrust", new Curve(new float[]{0, 0.06f, 0.14f, 0.30f, 0.45f}, new float[]{0, -4, 14, 12, 0}, false),
            "dagger_slash", new Curve(new float[]{0, 0.05f, 0.13f, 0.32f}, new float[]{0, 4, 10, 0}, false));

    /** Second table (Map.of only takes ten entries). */
    private static final Map<String, Curve> CURVES2 = Map.of(
            "quickdraw_stance", new Curve(new float[]{0, 0.15f, 2.8f, 3.0f}, new float[]{0, 14, 14, 0}, false),
            "quickdraw_cut", new Curve(new float[]{0, 0.05f, 0.4f, 0.6f}, new float[]{14, 26, 22, 0}, false),
            "chain_throw", new Curve(new float[]{0, 0.12f, 0.24f, 0.55f}, new float[]{0, -6, 12, 0}, false),
            "dragon_release", new Curve(new float[]{0, 0.1f, 0.22f, 0.42f, 0.6f}, new float[]{0, -10, 24, 22, 0}, false),
            "katana_charge", new Curve(new float[]{0, 0.3f, 3.8f, 4.0f}, new float[]{0, -4, -4, 0}, false),
            "katana_release", new Curve(new float[]{0, 0.06f, 0.4f, 0.6f}, new float[]{-4, 18, 16, 0}, false),
            "nail_throw", new Curve(new float[]{0, 0.06f, 0.14f, 0.4f}, new float[]{0, -4, 8, 0}, false),
            "hammer_strike", new Curve(new float[]{0, 0.08f, 0.16f, 0.5f}, new float[]{0, -6, 18, 0}, false),
            "dragon_parry", new Curve(new float[]{0, 0.04f, 0.1f, 0.3f, 0.5f}, new float[]{0, -6, 10, 8, 0}, false));

    private static final Map<String, Curve> CURVES3 = Map.of(
            "doll_strike_a", new Curve(new float[]{0, 0.06f, 0.12f, 0.3f}, new float[]{0, -4, 10, 0}, false),
            "doll_strike_b", new Curve(new float[]{0, 0.06f, 0.12f, 0.3f}, new float[]{0, -4, 10, 0}, false),
            "doll_finisher", new Curve(new float[]{0, 0.14f, 0.22f, 0.5f, 0.7f}, new float[]{0, -12, 22, 18, 0}, false),
            "staff_discharge", new Curve(new float[]{0, 0.08f, 0.16f, 0.42f, 0.6f}, new float[]{0, -6, 14, 12, 0}, false),
            "axe_spin", new Curve(new float[]{0, 0.06f, 0.6f, 0.8f}, new float[]{-6, 10, 8, 0}, false),
            "crow_call", new Curve(new float[]{0, 0.1f, 0.22f, 0.45f, 0.6f}, new float[]{0, -6, 8, 6, 0}, false),
            "rope_lash", new Curve(new float[]{0, 0.06f, 0.14f, 0.45f}, new float[]{0, -4, 10, 0}, false),
            "kamutoke_call", new Curve(new float[]{0, 0.08f, 0.5f, 0.7f}, new float[]{0, 14, 12, 0}, false),
            "rope_unravel", new Curve(new float[]{0, 0.07f, 0.15f, 0.5f}, new float[]{0, -6, -4, 0}, false));

    private record Active(Curve curve, Curve spin, long startTick) {}

    private static final Map<Integer, Active> ACTIVE = new HashMap<>();
    private static final Set<Integer> PUSHED = new HashSet<>();

    /** Start a lean curve (by animation name) on an entity; names without a curve clear any lean. */
    public static void play(Entity e, String name) {
        if (Minecraft.getInstance().level == null) return;
        Curve c = LeanData.LEAN.containsKey(name) ? gen(LeanData.LEAN.get(name))
                : CURVES.containsKey(name) ? CURVES.get(name) : CURVES2.containsKey(name) ? CURVES2.get(name) : CURVES3.get(name);
        Curve spin = LeanData.SPIN.containsKey(name) ? gen(LeanData.SPIN.get(name)) : LeanData.LEAN.containsKey(name) ? null : SPINS.get(name);
        if (c == null && spin != null) c = new Curve(new float[]{0, spin.length()}, new float[]{0, 0}, false);
        if (c == null) ACTIVE.remove(e.getId());
        else ACTIVE.put(e.getId(), new Active(c, spin, Minecraft.getInstance().level.getGameTime()));
    }

    private static Curve gen(float[][] tv) {
        return new Curve(tv[0], tv[1], false);
    }

    public static float spinAt(Entity e, float partialTick) {
        Active a = ACTIVE.get(e.getId());
        if (a == null || a.spin == null || Minecraft.getInstance().level == null) return 0;
        float s = (Minecraft.getInstance().level.getGameTime() - a.startTick + partialTick) / 20f;
        return s > a.spin.length() ? 0 : a.spin.at(s);
    }

    public static float leanAt(Entity e, float partialTick) {
        Active a = ACTIVE.get(e.getId());
        if (a == null || Minecraft.getInstance().level == null) return 0;
        float s = (Minecraft.getInstance().level.getGameTime() - a.startTick + partialTick) / 20f;
        if (s > a.curve.length() + (a.curve.hold ? 3f : 0f)) {  // held leans give up after 3s in case the follow-up never comes
            ACTIVE.remove(e.getId());
            return 0;
        }
        return a.curve.at(s);
    }

    /** Tip a pose stack forward around the hips, along the facing of an entity with this body yaw. */
    public static void apply(PoseStack ps, float bodyYaw, float deg) {
        float yaw = (float) Math.toRadians(bodyYaw);
        Vector3f right = new Vector3f(Mth.cos(yaw), 0, Mth.sin(yaw));
        ps.translate(0, 0.8, 0);
        ps.mulPose(new Quaternionf().fromAxisAngleRad(right, (float) Math.toRadians(deg)));
        ps.translate(0, -0.8, 0);
    }

    @SubscribeEvent
    public static void pre(RenderPlayerEvent.Pre event) {
        LivingEntity p = event.getEntity();
        float deg = leanAt(p, event.getPartialTick());
        float spin = spinAt(p, event.getPartialTick());
        if (deg == 0 && spin == 0) return;
        event.getPoseStack().pushPose();
        PUSHED.add(p.getId());
        if (spin != 0) event.getPoseStack().mulPose(com.mojang.math.Axis.YP.rotationDegrees(-spin));
        apply(event.getPoseStack(), Mth.rotLerp(event.getPartialTick(), p.yBodyRotO, p.yBodyRot) + spin, deg);
    }

    @SubscribeEvent
    public static void post(RenderPlayerEvent.Post event) {
        if (PUSHED.remove(event.getEntity().getId())) event.getPoseStack().popPose();
    }

    public static void clear() {
        ACTIVE.clear();
        PUSHED.clear();
    }

    private PlayerLean() {}
}
