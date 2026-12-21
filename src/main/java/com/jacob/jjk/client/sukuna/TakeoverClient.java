package com.jacob.jjk.client.sukuna;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.client.ClientData;
import com.jacob.jjk.network.ToolPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

/**
 * The vessel's side of a takeover: Sukuna turns your head toward whoever he's going for, you fight him by mashing
 * jump (a meter shows how far you've got), and his markings spread across your skin where everyone can see them.
 */
@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class TakeoverClient {
    static int lookAt = -1;
    static float resist;
    static boolean jumpWas;
    static long pulseAt;
    /** Players with his marks showing (entity id -> client game time they fade). */
    public static final Map<Integer, Long> MARKED = new HashMap<>();

    private TakeoverClient() {}

    public static void look(int id) {
        lookAt = id;
    }

    public static void resist(float f) {
        if (f < 0) {
            resist = 0;
            lookAt = -1;
            return;
        }
        resist = f;
        pulseAt = System.currentTimeMillis();
    }

    public static void mark(Entity e) {
        if (e.level() != null) MARKED.put(e.getId(), e.level().getGameTime() + 10);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        if (mc.level.getGameTime() % 40 == 0) MARKED.values().removeIf(t -> t < mc.level.getGameTime());
        if (ClientData.takeoverTicks <= 0) {
            jumpWas = false;
            return;
        }
        // he looks where he means to strike
        Entity t = lookAt >= 0 ? mc.level.getEntity(lookAt) : null;
        if (t != null) {
            Vec3 d = t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(mc.player.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z)), pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
            mc.player.setYRot(mc.player.getYRot() + Mth.wrapDegrees(yaw - mc.player.getYRot()) * 0.35f);
            mc.player.setXRot(mc.player.getXRot() + (pitch - mc.player.getXRot()) * 0.35f);
        }
        // and you fight him for it
        boolean jump = mc.options.keyJump.isDown();
        if (jump && !jumpWas && mc.screen == null) PacketDistributor.sendToServer(new ToolPayload(ToolPayload.RESIST, 0, 1));
        jumpWas = jump;
    }

    /** The struggle meter, under the crosshair. */
    public static void renderHud(GuiGraphics g, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || ClientData.takeoverTicks <= 0) return;
        int w = g.guiWidth(), h = g.guiHeight();
        long ms = System.currentTimeMillis();
        int edge = (int) (70 + 40 * Mth.sin(ms / 220f));   // the edges of your sight going red
        g.fillGradient(0, 0, w, 36, (edge << 24) | 0x600008, 0x00600008);
        g.fillGradient(0, h - 36, w, h, 0x00600008, (edge << 24) | 0x600008);
        String key = mc.options.keyJump.getTranslatedKeyMessage().getString();
        String msg = "FIGHT HIM - mash [" + key + "]";
        int y = h / 2 + 22;
        g.drawCenteredString(mc.font, msg, w / 2, y, (ms / 250) % 2 == 0 ? 0xFFFF5050 : 0xFFC02020);
        int bw = 140, x0 = w / 2 - bw / 2;
        float pulse = Math.max(0, 1 - (ms - pulseAt) / 200f);
        g.fill(x0 - 1, y + 11, x0 + bw + 1, y + 17, 0xC0000000);
        g.fill(x0, y + 12, x0 + (int) (bw * resist), y + 16, 0xFF000000 | (int) (0xD0 + 0x2F * pulse) << 16 | (int) (0x50 + 0x80 * pulse) << 8 | 0x40);
    }

    /** His markings over the vessel's skin, while he has it. */
    public static class MarksLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        static final ResourceLocation TEX = JJKMod.id("textures/entity/sukuna_marks.png");

        public MarksLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limb, float limbAmt, float pt, float age, float yaw, float pitch) {
            Long until = MARKED.get(p.getId());
            if (until == null || p.level().getGameTime() > until || p.isInvisible()) return;
            ps.pushPose();
            ps.scale(1.012f, 1.012f, 1.012f);   // just over the skin
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucentEmissive(TEX)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            ps.popPose();
        }
    }
}
