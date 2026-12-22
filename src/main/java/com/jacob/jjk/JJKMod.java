package com.jacob.jjk;

import com.jacob.jjk.network.ModNetwork;
import com.jacob.jjk.registry.ModAttachments;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.registry.ModLoot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

@Mod(JJKMod.MODID)
public class JJKMod {
    public static final String MODID = "jjk";

    public JJKMod(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        raiseHealthCap();
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.jacob.jjk.client.hud.HudConfig.SPEC);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, com.jacob.jjk.config.ServerConfig.SPEC);
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT)
            com.jacob.jjk.client.ClientSetup.configScreen(container);
        com.jacob.jjk.craft.ModCrafting.init();
        com.jacob.jjk.craft.Parts.init();
        com.jacob.jjk.craft.Crucible.init();
        com.jacob.jjk.curse.BossRewards.init();
        com.jacob.jjk.curse.KenjakusChoice.init();
        com.jacob.jjk.world.Respawns.init();   // JJK Additions: remnants, seal fragments, curse lures   // adds the workbench block and item to their registers
        com.jacob.jjk.sukuna.AltarEvents.init();
        if (net.neoforged.fml.ModList.get().isLoaded("ftbquests")) com.jacob.jjk.compat.ftbquests.FtbQuestsCompat.init();   // quest book + Sorcerer XP reward
        com.jacob.jjk.registry.ModBlocks.BLOCKS.register(modBus);
        com.jacob.jjk.craft.ModCrafting.register(modBus);
        com.jacob.jjk.craft.Crucible.register(modBus);
        com.jacob.jjk.armor.CursedArmor.register(modBus);   // before ITEMS: its class adds the armour items
        ModItems.ITEMS.register(modBus);
        com.jacob.jjk.registry.ModEffects.EFFECTS.register(modBus);
        com.jacob.jjk.registry.ModSounds.SOUNDS.register(modBus);
        ModEntities.ENTITIES.register(modBus);
        com.jacob.jjk.world.ModWorld.register(modBus);
        modBus.addListener(ModEntities::attributes);
        com.jacob.jjk.shadows.TenShadows.init();
        com.jacob.jjk.innate.BoogieWoogie.init();
        modBus.addListener(ModEntities::spawnPlacements);
        ModAttachments.ATTACHMENTS.register(modBus);
        ModLoot.LOOT_MODIFIERS.register(modBus);
        com.jacob.jjk.tool.Quality.COMPONENTS.register(modBus);   // JJK Additions: cursed weapon grade + quality
        modBus.addListener(ModNetwork::register);
        TABS.register(modBus);
        modBus.addListener(JJKMod::addToTabs);
    }

    /** The mod's own creative tab: everything in one place, in a sensible order (spawn eggs also go in the vanilla egg tab). */
    public static final net.neoforged.neoforge.registries.DeferredRegister<net.minecraft.world.item.CreativeModeTab> TABS =
            net.neoforged.neoforge.registries.DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, MODID);
    public static final net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.item.CreativeModeTab, net.minecraft.world.item.CreativeModeTab> TAB =
            TABS.register("main", () -> net.minecraft.world.item.CreativeModeTab.builder()
                    .title(net.minecraft.network.chat.Component.translatable("itemGroup.jjk"))
                    .icon(() -> new net.minecraft.world.item.ItemStack(ModItems.SUKUNA_FINGER.get()))
                    .displayItems((params, out) -> tabContents().forEach(out::accept))
                    .build());

    static java.util.List<net.minecraft.world.item.Item> tabContents() {
        var list = new java.util.ArrayList<net.minecraft.world.item.Item>();
        list.add(ModItems.SUKUNA_FINGER.get());
        // cursed tools, roughly by grade
        list.addAll(java.util.List.of(ModItems.SLAUGHTER_DEMON.get(), ModItems.NANAMI_BLADE.get(), ModItems.PLAYFUL_CLOUD.get(), ModItems.INVERTED_SPEAR.get(),
                ModItems.SPLIT_SOUL_KATANA.get(), ModItems.CHAIN.get(), ModItems.DRAGON_BONE.get(), ModItems.YUTA_KATANA.get(), ModItems.NOBARA_HAMMER.get(),
                ModItems.STRAW_DOLL.get(), ModItems.KASHIMO_STAFF.get(), ModItems.MEIMEI_AXE.get(), ModItems.BLACK_ROPE.get(), ModItems.KAMUTOKE.get()));
        // cursed objects
        list.addAll(java.util.List.of(ModItems.MAKI_GLASSES.get(), ModItems.GOJO_BLINDFOLD.get(), ModItems.PRISON_REALM.get(), ModItems.INVENTORY_CURSE.get(),
                ModItems.VEIL_TALISMAN.get(), ModItems.MOMO_BROOM.get(), ModItems.THROAT_MEDICINE.get(), ModItems.CONCEALMENT_BARRIER.get(), com.jacob.jjk.craft.ModCrafting.WORKBENCH_ITEM.get(), com.jacob.jjk.sukuna.AltarEvents.ALTAR_ITEM.get()));
        list.addAll(java.util.List.of(ModItems.EXECUTIONER_SWORD.get(), ModItems.RIKA_RING.get(), ModItems.KUSAKABE_KATANA.get(), ModItems.MIWA_KATANA.get(),
                ModItems.KAMO_BOW.get(), ModItems.MAI_REVOLVER.get(), ModItems.VIBRASLAP.get(), ModItems.DEATH_PAINTING_WOMB.get(),
                ModItems.CURSED_CORPSE.get(), ModItems.SPIRIT_ORB.get()));
        // armour, then what it's made from
        for (var set : com.jacob.jjk.armor.CursedArmor.Set.values())
            for (var t : new net.minecraft.world.item.ArmorItem.Type[]{net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                    net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS}) list.add(set.piece(t));
        list.addAll(java.util.List.of(com.jacob.jjk.armor.CursedArmor.CHITIN_SHARD.get(), com.jacob.jjk.armor.CursedArmor.SINEW.get(),
                com.jacob.jjk.armor.CursedArmor.BONE.get(), com.jacob.jjk.armor.CursedArmor.CORE.get()));
        list.add(com.jacob.jjk.craft.Crucible.ITEM.get());
        com.jacob.jjk.craft.Parts.all().forEach(p -> list.add(p.get()));
        list.add(ModItems.UNBOUND_SEAL.get());
        list.add(ModItems.REBIRTH_SEAL.get());
        list.addAll(com.jacob.jjk.curse.BossRewards.trophies());
        list.addAll(java.util.List.of(com.jacob.jjk.world.Respawns.REMNANT.get(), com.jacob.jjk.world.Respawns.SEAL_FRAGMENT.get(), com.jacob.jjk.world.Respawns.CURSE_LURE.get()));
        ModItems.EGGS.values().forEach(e -> list.add(e.get()));
        return list;
    }

    private static void addToTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            ModItems.EGGS.values().forEach(e -> event.accept(e.get()));
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    /** Vanilla caps max health at 1024; Rika and the Disasters (with curses' doubled health) go past it. */
    public static final double HEALTH_CAP = 1_000_000;   // JJK Additions: was 4096, which capped Sukuna at 4096 without AttributeFix

    private static void raiseHealthCap() {
        try {
            var attr = net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH.value();
            if (attr instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute r && r.getMaxValue() < HEALTH_CAP) {
                var f = net.minecraft.world.entity.ai.attributes.RangedAttribute.class.getDeclaredField("maxValue");
                f.setAccessible(true);
                f.setDouble(r, HEALTH_CAP);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("JJK").warn("Couldn't raise the max health cap; the biggest curses stop at 1024", e);
        }
    }
}
