package com.jacob.jjk.client;

import com.jacob.jjk.JJKMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import com.jacob.jjk.client.fx.ClientFx;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = JJKMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    public static final String CATEGORY = "key.categories.jjk";

    /** Index matches Technique.ordinal(). Rebindable in Options > Controls. */
    /** Hold to channel Reverse Cursed Technique. */
    public static final KeyMapping RCT_KEY = new KeyMapping("key.jjk.rct", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    /** Dodge in the direction of the movement keys held (backwards if none). */
    public static final KeyMapping DODGE_KEY = new KeyMapping("key.jjk.dodge", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);
    public static final KeyMapping INFINITY_KEY = new KeyMapping("key.jjk.infinity", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    public static final KeyMapping[] TECHNIQUE_KEYS = {
            new KeyMapping("key.jjk.divergent_fist", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, CATEGORY),
            new KeyMapping("key.jjk.blue", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY),
            new KeyMapping("key.jjk.red", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY),
            new KeyMapping("key.jjk.hollow_purple", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY),
            new KeyMapping("key.jjk.domain", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY),
    };

    /** The Inventory Curse coils around players who carry it. */
    @SubscribeEvent
    public static void addLayers(net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers event) {
        for (net.minecraft.client.resources.PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r)
                r.addLayer(new com.jacob.jjk.client.last.WormLayer(r));
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer rs)
                rs.addLayer(new com.jacob.jjk.client.sukuna.TakeoverClient.MarksLayer(rs));
            if (event.getSkin(skin) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r2)
                r2.addLayer(new com.jacob.jjk.client.fx.HandTracker(r2));
        }
    }

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        ClientFx.init();
        com.jacob.jjk.client.anim.PlayerAnims.init();
        com.jacob.jjk.client.qte.QteClient.init();
        com.jacob.jjk.network.RerollPayload.clientHandler = com.jacob.jjk.client.RerollScreen::open;
        // A body without any cursed energy can't see curses unless they're close (Maki's glasses fix that).
        com.jacob.jjk.curse.CurseEntity.clientHidden = c -> {
            var pl = net.minecraft.client.Minecraft.getInstance().player;
            return pl != null && !(c instanceof com.jacob.jjk.curse.HumanSorcerer) && !(c instanceof com.jacob.jjk.curse.CursedMob) && ClientData.restriction == com.jacob.jjk.sorcery.Restriction.PHYSICAL.ordinal()   // (people, and an ordinary mob's body, are plain to see)
                    && !com.jacob.jjk.tool.ToolEvents.wearingGlasses(pl)
                    && c.distanceToSqr(pl) > com.jacob.jjk.sorcery.HeavenlyBody.SEE_CURSES_RANGE * com.jacob.jjk.sorcery.HeavenlyBody.SEE_CURSES_RANGE;
        };
        // Maki's glasses: curses within 24 blocks show through walls.
        com.jacob.jjk.curse.CurseEntity.clientGlow = c -> {
            var pl = net.minecraft.client.Minecraft.getInstance().player;
            return pl != null && c.isAlive() && !com.jacob.jjk.curse.CursedMob.hidden(c, ClientData.sixEyes) && com.jacob.jjk.tool.ToolEvents.wearingGlasses(pl) && c.distanceToSqr(pl) < 24 * 24;
        };
        com.jacob.jjk.tool.NanamiBladeItem.clientOpenRatio = com.jacob.jjk.client.qte.RatioScreen::open;
        com.jacob.jjk.client.last.LastClient.init();
        com.jacob.jjk.tool.last.BroomEntity.clientTrail = ClientFx::broomTrail;
        // The cube's look: eye shut when empty, open with a prisoner, cracking as they fight it.
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(com.jacob.jjk.registry.ModItems.PRISON_REALM.get(), JJKMod.id("state"),
                (stack, level, entity, seed) -> {
                    var tag = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                    if (!tag.contains("kind")) return 0f;
                    return 0.25f + 0.25f * Math.min(3, tag.getInt("progress"));
                }));
    }

    /** The Bird Strike crows aren't items: their models are loaded on their own. */
    @SubscribeEvent
    public static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        event.register(com.jacob.jjk.client.fx.CrowFx.UP);
        event.register(com.jacob.jjk.client.fx.CrowFx.DOWN);
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : TECHNIQUE_KEYS) event.register(key);
        event.register(RCT_KEY);
        event.register(DODGE_KEY);
        event.register(INFINITY_KEY);
    }

    /** Cursed Workbench recipes have no recipe-book tab (the book only shows crafting-table recipes). */
    @SubscribeEvent
    public static void recipeBook(net.neoforged.neoforge.client.event.RegisterRecipeBookCategoriesEvent event) {
        event.registerRecipeCategoryFinder(com.jacob.jjk.craft.ModCrafting.TYPE.get(), r -> net.minecraft.client.RecipeBookCategories.UNKNOWN);
    }

    @SubscribeEvent
    public static void registerHud(RegisterGuiLayersEvent event) {
        event.registerAboveAll(JJKMod.id("mech_cockpit"), com.jacob.jjk.client.puppet.CockpitHud::render);
        event.registerAboveAll(JJKMod.id("sorcerer_hud"), SorcererHud::render);
        event.registerAboveAll(JJKMod.id("tool_hud"), ToolHud::render);
        event.registerAboveAll(JJKMod.id("dodge_hud"), com.jacob.jjk.client.fx.DodgeFx::renderHud);
        event.registerAboveAll(JJKMod.id("takeover_hud"), com.jacob.jjk.client.sukuna.TakeoverClient::renderHud);
        event.registerAboveAll(JJKMod.id("domain_hud"), ClientDomain::render);
    }

    private ClientSetup() {}

    /** Mods > Jujutsu Sorcery > Config: the HUD settings, editable in game. */
    public static void configScreen(net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
    }
}
