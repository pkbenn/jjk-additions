package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.network.TechniquePayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    static boolean rctHeld, chargeHeld;


    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!mc.isPaused()) {
            com.jacob.jjk.client.fx.ClientFx.tick();
            com.jacob.jjk.client.fx.Orbs.tick();
            com.jacob.jjk.client.fx.Ghosts.tick();
            com.jacob.jjk.client.fx.DebrisBlocks.tick();
            com.jacob.jjk.client.fx.GroundMarks.tick();
            com.jacob.jjk.client.fx.ChainFx.tick();
            com.jacob.jjk.client.fx.BoltFx.tick();
            com.jacob.jjk.client.fx.CrowFx.tick(mc.level);
            com.jacob.jjk.client.fx.OpenDomainFx.tick(mc.level);
            com.jacob.jjk.client.fx.RopeFx.tick();
            com.jacob.jjk.client.qte.UnravelQte.tick();
            GambleClient.tick();
            com.jacob.jjk.client.qte.ParryQte.tick();
            com.jacob.jjk.client.fx.PrisonFx.tick(mc.level);
            PrisonClient.tick();
            com.jacob.jjk.client.fx.ClientFx.toolHoldEffects();
            var mcg = net.minecraft.client.Minecraft.getInstance();
            if (mcg.player != null && mcg.level != null && mcg.player.tickCount % 4 == 0 && com.jacob.jjk.tool.ToolEvents.wearingGlasses(mcg.player)) {
                for (var c : mcg.level.getEntitiesOfClass(com.jacob.jjk.curse.CurseEntity.class, mcg.player.getBoundingBox().inflate(24))) {
                    if (!com.jacob.jjk.curse.CursedMob.hidden(c, ClientData.sixEyes)) com.jacob.jjk.client.fx.ClientFx.curseSight(c);
                }
            }
        }
        boolean rctDown = ClientSetup.RCT_KEY.isDown() && net.minecraft.client.Minecraft.getInstance().screen == null;
        if (rctDown != rctHeld) {   // hold to channel, release to stop
            rctHeld = rctDown;
            PacketDistributor.sendToServer(new TechniquePayload(rctDown ? 5 : 6));
        }
        // JJK Additions: Granite Blast and Split Blast fire when the key comes up (G = 1, B = 3)
        boolean chargeDown = ClientData.innate == com.jacob.jjk.sorcery.Innate.ENERGY_DISCHARGE.ordinal() && net.minecraft.client.Minecraft.getInstance().screen == null
                && (ClientSetup.TECHNIQUE_KEYS[1].isDown() || ClientSetup.TECHNIQUE_KEYS[3].isDown());
        boolean letGo = chargeHeld && !chargeDown;
        chargeHeld = chargeDown;
        while (ClientSetup.INFINITY_KEY.consumeClick())
            PacketDistributor.sendToServer(new com.jacob.jjk.network.ToolPayload(com.jacob.jjk.network.ToolPayload.INFINITY, 0, 0));
        while (ClientSetup.DODGE_KEY.consumeClick()) {
            var mcd = net.minecraft.client.Minecraft.getInstance();
            if (mcd.player == null || mcd.screen != null || StunClient.stunned() || !com.jacob.jjk.client.fx.DodgeFx.ready()) continue;
            var in = mcd.player.input;
            int f = in.forwardImpulse > 0.1f ? 1 : in.forwardImpulse < -0.1f ? -1 : 0;
            int l = in.leftImpulse > 0.1f ? 1 : in.leftImpulse < -0.1f ? -1 : 0;
            PacketDistributor.sendToServer(new com.jacob.jjk.network.ToolPayload(com.jacob.jjk.network.ToolPayload.DODGE, 0, (f + 1) * 3 + (l + 1)));
        }
        for (int i = 0; i < ClientSetup.TECHNIQUE_KEYS.length; i++) {
            while (ClientSetup.TECHNIQUE_KEYS[i].consumeClick()) {
                if (StunClient.stunned() && i != 4) continue;   // a domain can still answer a domain
                if (i == 2 && SpiritWheel.owns()) {
                    SpiritWheel.pressed++;   // a tap can come and go between two ticks: count it here
                    continue;
                }   // Cursed Spirit Manipulation's V is the release wheel (tap) or release-all (hold)
                PacketDistributor.sendToServer(new TechniquePayload(i));
                if (i == 1 || i == 3) letGo |= !chargeDown;
            }
        }
        if (letGo) PacketDistributor.sendToServer(new TechniquePayload(com.jacob.jjk.innate.EnergyDischarge.RELEASE));   // after the press, so a quick tap arrives in order
    }

    @SubscribeEvent
    public static void onRenderLevel(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            com.jacob.jjk.client.fx.Ghosts.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.GroundMarks.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.DebrisBlocks.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.ChainFx.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.CrowFx.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.RopeFx.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.PrisonFx.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
        if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            com.jacob.jjk.client.fx.BoltFx.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            com.jacob.jjk.client.fx.Orbs.render(event.getPoseStack(), event.getCamera(),
                    event.getPartialTick().getGameTimeDeltaPartialTick(false));
            AbsorbHint.render(event.getPoseStack(), event.getCamera(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
    }

    @SubscribeEvent
    public static void onFov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov event) {
        event.setFOV(com.jacob.jjk.client.fx.CameraKick.apply(event.getFOV()));
    }

    /** Left-click answers a parry prompt. Vanilla discards attack clicks while you're guarding, so catch the raw press. */
    @SubscribeEvent
    public static void onMouse(net.neoforged.neoforge.client.event.InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) return;
        if (mc.options.keyAttack.matchesMouse(event.getButton()) && (com.jacob.jjk.client.qte.ParryQte.onClick() || com.jacob.jjk.client.qte.UnravelQte.onClick() || GambleClient.onClick() || PrisonClient.onClick())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        com.jacob.jjk.client.last.WormLayer.clear();
        SenseClient.clear();
        ClientData.fingers = 0;
        ClientData.xp = 0;
        ClientData.sixEyes = false;
        ClientData.restriction = 0;
        com.jacob.jjk.client.fx.Orbs.clear();
        com.jacob.jjk.client.fx.Debris.clear();
        com.jacob.jjk.client.fx.Debris.drawing = false;
        com.jacob.jjk.client.fx.Deform.clear();
        com.jacob.jjk.client.fx.Ghosts.clear();
        com.jacob.jjk.client.fx.DebrisBlocks.clear();
        com.jacob.jjk.client.fx.GroundMarks.clear();
        com.jacob.jjk.client.fx.HandTracker.clear();
        com.jacob.jjk.client.fx.ChainFx.clear();
        com.jacob.jjk.client.fx.BoltFx.clear();
        com.jacob.jjk.client.fx.CrowFx.clear();
        com.jacob.jjk.client.fx.RopeFx.clear();
        com.jacob.jjk.client.fx.ClientFx.STATIC.clear();
        com.jacob.jjk.client.qte.UnravelQte.clear();
        GambleClient.clear();
        com.jacob.jjk.client.qte.ParryQte.clear();
        com.jacob.jjk.client.anim.PlayerLean.clear();
        PrisonClient.clear();
    }

    /** A curse's name and grade show through walls too, so they stop where its outline does. */
    @SubscribeEvent
    public static void curseLabel(net.neoforged.neoforge.client.event.RenderNameTagEvent event) {
        var me = net.minecraft.client.Minecraft.getInstance().player;
        if (me != null && event.getEntity() instanceof com.jacob.jjk.curse.CurseEntity c && c.distanceTo(me) > com.jacob.jjk.sorcery.CeSense.throughWalls())
            event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    private ClientEvents() {}
}
