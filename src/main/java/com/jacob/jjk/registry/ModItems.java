package com.jacob.jjk.registry;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.item.SukunaFingerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(JJKMod.MODID);

    public static final DeferredItem<Item> SUKUNA_FINGER = ITEMS.register("sukuna_finger",
            () -> new SukunaFingerItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(20).fireResistant()));

    /** Technique reroll: made at the Cursed Workbench, then bound in the Crucible (see Reroll). */
    public static final DeferredItem<Item> UNBOUND_SEAL = ITEMS.register("unbound_rebirth_seal",
            () -> new com.jacob.jjk.item.RebirthSealItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant(), false));
    public static final DeferredItem<Item> REBIRTH_SEAL = ITEMS.register("rebirth_seal",
            () -> new com.jacob.jjk.item.RebirthSealItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant(), true));

    // Spawn eggs (creative / testing)
    // Cursed tools
    public static final DeferredItem<Item> SLAUGHTER_DEMON = ITEMS.register("slaughter_demon", () -> new com.jacob.jjk.tool.CursedToolItem(
            new Item.Properties().rarity(Rarity.RARE), 7, 2.4, "Grade 3", "Fast. +50% damage against curses,", "and its cuts keep bleeding cursed energy."));
    public static final DeferredItem<Item> INVERTED_SPEAR = ITEMS.register("inverted_spear_of_heaven", () -> new com.jacob.jjk.tool.CursedToolItem(
            new Item.Properties().rarity(Rarity.EPIC), 14, 1.6, "Special Grade", "Hits nullify techniques: curses lose their", "abilities for 6s, sorcerers lose their cast."));
    public static final DeferredItem<Item> PLAYFUL_CLOUD = ITEMS.register("playful_cloud", () -> new com.jacob.jjk.tool.PlayfulCloudItem(
            new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> NANAMI_BLADE = ITEMS.register("nanami_blunt_blade", () -> new com.jacob.jjk.tool.NanamiBladeItem(
            new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> MAKI_GLASSES = ITEMS.register("maki_glasses", () -> new com.jacob.jjk.tool.MakiGlassesItem(
            new Item.Properties().rarity(Rarity.RARE)));

    public static final DeferredItem<Item> SPLIT_SOUL_KATANA = ITEMS.register("split_soul_katana", () -> new com.jacob.jjk.tool.BatchTwoItems.SplitSoulKatana(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> CHAIN = ITEMS.register("chain_of_a_thousand_miles", () -> new com.jacob.jjk.tool.BatchTwoItems.Chain(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> DRAGON_BONE = ITEMS.register("dragon_bone", () -> new com.jacob.jjk.tool.BatchTwoItems.DragonBone(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> YUTA_KATANA = ITEMS.register("yuta_katana", () -> new com.jacob.jjk.tool.BatchTwoItems.YutaKatana(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> NOBARA_HAMMER = ITEMS.register("nobara_hammer", () -> new com.jacob.jjk.tool.BatchTwoItems.Hammer(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> KASHIMO_STAFF = ITEMS.register("kashimo_staff", () -> new com.jacob.jjk.tool.BatchThree.KashimoStaff(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> MEIMEI_AXE = ITEMS.register("meimei_axe", () -> new com.jacob.jjk.tool.BatchThree.MeiMeiAxe(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> BLACK_ROPE = ITEMS.register("black_rope", () -> new com.jacob.jjk.tool.BatchThree.BlackRope(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> KAMUTOKE = ITEMS.register("kamutoke", () -> new com.jacob.jjk.tool.BatchThree.Kamutoke(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> PRISON_REALM = ITEMS.register("prison_realm", () -> new com.jacob.jjk.prison.PrisonCubeItem(new Item.Properties().rarity(Rarity.EPIC).stacksTo(1).fireResistant()));
    public static final DeferredItem<Item> INVENTORY_CURSE = ITEMS.register("inventory_curse", () -> new com.jacob.jjk.tool.last.InventoryCurseItem(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> VEIL_TALISMAN = ITEMS.register("veil_talisman", () -> new com.jacob.jjk.tool.last.VeilTalismanItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> GOJO_BLINDFOLD = ITEMS.register("gojo_blindfold", () -> new com.jacob.jjk.tool.last.GojoBlindfoldItem(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> MOMO_BROOM = ITEMS.register("momo_broom", () -> new com.jacob.jjk.tool.last.MomoBroomItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> THROAT_MEDICINE = ITEMS.register("throat_medicine", () -> new com.jacob.jjk.tool.last.ThroatMedicineItem(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CONCEALMENT_BARRIER = ITEMS.registerSimpleBlockItem("concealment_barrier", ModBlocks.CONCEALMENT_BARRIER, new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> EXECUTIONER_SWORD = ITEMS.register("executioner_sword", () -> new com.jacob.jjk.tool.BatchFour.ExecutionerSword(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> RIKA_RING = ITEMS.register("rika_ring", () -> new com.jacob.jjk.tool.BatchFour.RikaRing(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<Item> KAMO_BOW = ITEMS.register("kamo_bow", () -> new com.jacob.jjk.tool.BatchFour.KamoBow(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> MAI_REVOLVER = ITEMS.register("mai_revolver", () -> new com.jacob.jjk.tool.BatchFour.MaiRevolver(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> MIWA_KATANA = ITEMS.register("miwa_katana", () -> new com.jacob.jjk.tool.BatchFour.MiwaKatana(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> KUSAKABE_KATANA = ITEMS.register("kusakabe_katana", () -> new com.jacob.jjk.tool.BatchFour.KusakabeKatana(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> VIBRASLAP = ITEMS.register("vibraslap", () -> new com.jacob.jjk.tool.BatchFour.Vibraslap(new Item.Properties().rarity(Rarity.RARE)));
    public static final DeferredItem<Item> DEATH_PAINTING_WOMB = ITEMS.register("death_painting_womb", () -> new com.jacob.jjk.tool.BatchFour.DeathPaintingWomb(new Item.Properties().rarity(Rarity.EPIC)));
    public static final DeferredItem<Item> CURSED_CORPSE = ITEMS.register("cursed_corpse", () -> new com.jacob.jjk.tool.BatchFour.CursedCorpse(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SPIRIT_ORB = ITEMS.register("cursed_spirit_orb", () -> new com.jacob.jjk.tool.BatchFour.SpiritOrb(new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> STRAW_DOLL = ITEMS.register("straw_doll", () -> new com.jacob.jjk.tool.BatchTwoItems.StrawDoll(new Item.Properties()));

    /** A spawn egg for every curse, coloured from its CurseType. */
    public static final java.util.Map<com.jacob.jjk.curse.CurseType, DeferredItem<Item>> EGGS = new java.util.EnumMap<>(com.jacob.jjk.curse.CurseType.class);

    static {
        for (var t : com.jacob.jjk.curse.CurseType.values()) {
            EGGS.put(t, ITEMS.register(t.id + "_spawn_egg", () -> new DeferredSpawnEggItem(ModEntities.CURSES.get(t), t.eggPrimary, t.eggSecondary, new Item.Properties())));
        }
        com.jacob.jjk.curse.CurseType.RENAMED.forEach((old, now) -> {
            for (String s : new String[]{"%s_spawn_egg", "talisman_%s"}) ITEMS.addAlias(JJKMod.id(s.formatted(old)), JJKMod.id(s.formatted(now)));
        });
    }

    private ModItems() {}
}
