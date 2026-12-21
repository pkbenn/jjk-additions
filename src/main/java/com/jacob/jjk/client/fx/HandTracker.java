package com.jacob.jjk.client.fx;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

import java.util.HashMap;
import java.util.Map;

/**
 * Where each player's hands really are, read off the model every frame after the body animation has posed it, so
 * effects that leave a hand (a palm thrust, a flick, a charge between the hands) start exactly there instead of at a
 * guessed point in front of the eyes. Draws nothing.
 */
public class HandTracker extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private record Hands(Vec3 right, Vec3 left, long nanos) {}

    private static final Map<Integer, Hands> LAST = new HashMap<>();
    private static final long FRESH_NS = 150_000_000L;

    public HandTracker(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || player.level() != mc.level) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 r = tip(ps, getParentModel().rightArm, cam, -1.5f / 16f);
        Vec3 l = tip(ps, getParentModel().leftArm, cam, 1.5f / 16f);
        // the same layer also runs for the paper doll in the inventory screen: those points are nowhere near the player
        Vec3 c = player.getPosition(partialTick).add(0, 1.0, 0);
        if (r.distanceToSqr(c) > 9 || l.distanceToSqr(c) > 9) return;
        LAST.put(player.getId(), new Hands(r, l, System.nanoTime()));
    }

    private static Vec3 tip(PoseStack ps, ModelPart arm, Vec3 cam, float xOff) {
        ps.pushPose();
        arm.translateAndRotate(ps);
        Vector4f v = new Vector4f(xOff, 10.5f / 16f, 0, 1).mul(ps.last().pose());
        ps.popPose();
        return cam.add(v.x(), v.y(), v.z());
    }

    private static Hands fresh(Entity e) {
        Hands h = LAST.get(e.getId());
        return h != null && System.nanoTime() - h.nanos < FRESH_NS ? h : null;
    }

    /** A hand's position: tracked if the player is being drawn, otherwise a good guess (first person, or off screen). */
    public static Vec3 hand(Entity e, boolean right, float pt) {
        Hands h = fresh(e);
        if (h != null) return right ? h.right : h.left;
        Vec3 look = e.getViewVector(pt);
        Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
        boolean fp = InnateMeshes.firstPerson(e);
        return e.getEyePosition(pt).add(look.scale(fp ? 0.9 : 0.55)).add(side.scale((right ? 1 : -1) * (fp ? 0.38 : 0.32))).add(0, fp ? -0.3 : -0.4, 0);
    }

    /** Between the two hands (charges held in both palms). */
    public static Vec3 palms(Entity e, float pt) {
        Hands h = fresh(e);
        if (h != null) return h.right.add(h.left).scale(0.5);
        Vec3 look = e.getViewVector(pt);
        return e.getEyePosition(pt).add(0, -0.4, 0).add(look.scale(InnateMeshes.firstPerson(e) ? 0.95 : 0.6));
    }

    public static boolean tracked(Entity e) {
        return fresh(e) != null;
    }

    public static void forget(int id) {
        LAST.remove(id);
    }

    public static void clear() {
        LAST.clear();
    }
}
