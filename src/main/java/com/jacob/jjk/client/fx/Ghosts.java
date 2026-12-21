package com.jacob.jjk.client.fx;

import com.jacob.jjk.client.anim.PlayerLean;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Afterimages: translucent, glowing copies of a player's own model (with their skin), frozen in a pose and fading out.
 * Used for Flash Step's trail and Unshackled's speed.
 */
public final class Ghosts {
    /** Preset poses (radians, vanilla model conventions). */
    public enum Pose { DASH, CURRENT }

    private record Ghost(Vec3 pos, float yaw, float lean, ResourceLocation skin, boolean slim, PartPose[] pose,
                         int life, int maxLife, int rgb, float alpha) {}

    private static final List<Ghost> GHOSTS = new ArrayList<>();
    private static PlayerModel<AbstractClientPlayer> wide, slim;

    private static PlayerModel<AbstractClientPlayer> model(boolean isSlim) {
        if (wide == null) {
            var models = Minecraft.getInstance().getEntityModels();
            wide = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel<>(models.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        return isSlim ? slim : wide;
    }

    private static ModelPart[] parts(PlayerModel<?> m) {
        return new ModelPart[]{m.head, m.hat, m.body, m.jacket, m.rightArm, m.rightSleeve, m.leftArm, m.leftSleeve, m.rightLeg, m.rightPants, m.leftLeg, m.leftPants};
    }

    public static void spawn(AbstractClientPlayer p, Vec3 at, float yaw, Pose pose, float lean, int rgb, float alpha, int life) {
        PlayerSkin skin = p.getSkin();
        boolean isSlim = skin.model() == PlayerSkin.Model.SLIM;
        PlayerModel<AbstractClientPlayer> m = model(isSlim);
        ModelPart[] ps = parts(m);
        for (ModelPart part : ps) part.resetPose();
        if (pose == Pose.CURRENT) {
            float pt = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
            m.attackTime = 0;
            m.crouching = false;
            m.riding = false;
            m.young = false;
            m.setupAnim(p, p.walkAnimation.position(pt), p.walkAnimation.speed(pt), p.tickCount + pt, 0, p.getXRot());
        } else {
            m.head.xRot = -0.4f;
            m.rightArm.xRot = 1.0f;
            m.rightArm.zRot = 0.25f;
            m.leftArm.xRot = 1.0f;
            m.leftArm.zRot = -0.25f;
            m.rightLeg.xRot = -0.85f;
            m.leftLeg.xRot = 0.7f;
            m.hat.copyFrom(m.head);
            m.rightSleeve.copyFrom(m.rightArm);
            m.leftSleeve.copyFrom(m.leftArm);
            m.rightPants.copyFrom(m.rightLeg);
            m.leftPants.copyFrom(m.leftLeg);
            m.jacket.copyFrom(m.body);
        }
        PartPose[] saved = new PartPose[ps.length];
        for (int i = 0; i < ps.length; i++) saved[i] = ps[i].storePose();
        GHOSTS.add(new Ghost(at, yaw, lean, skin.texture(), isSlim, saved, 0, life, rgb, alpha));
    }

    public static void tick() {
        if (GHOSTS.isEmpty()) return;
        for (int i = GHOSTS.size() - 1; i >= 0; i--) {
            Ghost g = GHOSTS.get(i);
            if (g.life + 1 >= g.maxLife) GHOSTS.remove(i);
            else GHOSTS.set(i, new Ghost(g.pos, g.yaw, g.lean, g.skin, g.slim, g.pose, g.life + 1, g.maxLife, g.rgb, g.alpha));
        }
    }

    public static void render(PoseStack ps, Camera camera, float partialTick) {
        if (GHOSTS.isEmpty()) return;
        Vec3 cam = camera.getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        for (Ghost g : GHOSTS) {
            PlayerModel<AbstractClientPlayer> m = model(g.slim);
            ModelPart[] parts = parts(m);
            for (int i = 0; i < parts.length; i++) parts[i].loadPose(g.pose[i]);
            float k = 1f - Mth.clamp((g.life + partialTick) / g.maxLife, 0f, 1f);
            int a = (int) (255 * g.alpha * k);
            if (a <= 2) continue;
            int color = FastColor.ARGB32.color(a, (g.rgb >> 16) & 255, (g.rgb >> 8) & 255, g.rgb & 255);
            ps.pushPose();
            ps.translate(g.pos.x - cam.x, g.pos.y - cam.y, g.pos.z - cam.z);
            if (g.lean != 0) PlayerLean.apply(ps, g.yaw, g.lean);
            ps.mulPose(Axis.YP.rotationDegrees(180f - g.yaw));
            ps.scale(-1, -1, 1);
            ps.translate(0, -1.501, 0);
            m.renderToBuffer(ps, buffers.getBuffer(RenderType.entityTranslucentEmissive(g.skin)), 0xF000F0, OverlayTexture.NO_OVERLAY, color);
            ps.popPose();
        }
        buffers.endBatch();
    }

    public static void clear() {
        GHOSTS.clear();
    }

    private Ghosts() {}
}
