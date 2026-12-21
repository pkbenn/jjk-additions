package com.jacob.jjk.craft;

import com.jacob.jjk.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * Crafting parts: what curse remains are worked into before they become tools and armour. Some are made at the Cursed
 * Workbench; the rest have to be finished in the Cursed Crucible with cursed energy (see Crucible).
 *
 *   Grade 4 remains: chitin plate, cursed twine, ward paper
 *   Grade 3 remains: sinew cord, bound grip, raw cursed steel -> (crucible) cursed steel ingot
 *   Grade 2/1 remains: ossified plate, bone frame -> (crucible) tempered bone frame
 *   Special Grade remains: unsealed core -> (crucible) sealed calamity core
 */
public final class Parts {
    public static final DeferredItem<Item> CHITIN_PLATE = part("chitin_plate", "Curse chitin pressed into a plate", Rarity.COMMON);
    public static final DeferredItem<Item> CURSED_TWINE = part("cursed_twine", "String bound with curse chitin", Rarity.COMMON);
    public static final DeferredItem<Item> WARD_PAPER = part("ward_paper", "Paper that holds a seal", Rarity.COMMON);
    public static final DeferredItem<Item> SINEW_CORD = part("sinew_cord", "Twisted cursed sinew", Rarity.COMMON);
    public static final DeferredItem<Item> BOUND_GRIP = part("bound_grip", "A handle that cursed energy flows through", Rarity.COMMON);
    public static final DeferredItem<Item> RAW_CURSED_STEEL = part("raw_cursed_steel", "Finish it in a Cursed Crucible", Rarity.COMMON);
    public static final DeferredItem<Item> CURSED_STEEL = part("cursed_steel_ingot", "Steel that remembers cursed energy", Rarity.UNCOMMON);
    public static final DeferredItem<Item> OSSIFIED_PLATE = part("ossified_plate", "Curse bone set over cursed steel", Rarity.UNCOMMON);
    public static final DeferredItem<Item> BONE_FRAME = part("bone_frame", "Finish it in a Cursed Crucible (Grade 2)", Rarity.UNCOMMON);
    public static final DeferredItem<Item> TEMPERED_FRAME = part("tempered_bone_frame", "The spine of a Grade 1 tool", Rarity.RARE);
    public static final DeferredItem<Item> UNSEALED_CORE = part("unsealed_core", "Seal it in a Cursed Crucible (Special Grade)", Rarity.RARE);
    public static final DeferredItem<Item> SEALED_CORE = part("sealed_calamity_core", "A disaster's power, held still", Rarity.EPIC);

    static DeferredItem<Item> part(String id, String line, Rarity rarity) {
        return ModItems.ITEMS.register(id, () -> new Part(new Item.Properties().rarity(rarity), line));
    }

    /** Every part, for the creative tab. */
    public static List<DeferredItem<Item>> all() {
        return List.of(CHITIN_PLATE, CURSED_TWINE, WARD_PAPER, SINEW_CORD, BOUND_GRIP, RAW_CURSED_STEEL, CURSED_STEEL,
                OSSIFIED_PLATE, BONE_FRAME, TEMPERED_FRAME, UNSEALED_CORE, SEALED_CORE);
    }

    /** Touch the class so the parts are added to the item register before it's sealed. */
    public static void init() {}

    static final class Part extends Item {
        final String line;

        Part(Properties p, String line) {
            super(p);
            this.line = line;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
    }

    private Parts() {}
}
