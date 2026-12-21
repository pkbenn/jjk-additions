package com.jacob.jjk.armor;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

/**
 * Cursed armour: four sets made from what curses leave behind. Each piece blocks a share of jujutsu damage (techniques,
 * curses, shikigami, cursed tools), up to half of it in a full Calamity set, and every set makes its wearer pay for it:
 * <ul>
 *   <li>Chitin (Grade 4 curses): 12%, slower cursed energy regeneration.</li>
 *   <li>Sinew (Grade 3 curses): 24%, techniques cost more, slower regeneration.</li>
 *   <li>Ossuary (Grade 2 and 1 curses): 36%, heavy: slower, lower jumps, no dashing in three or more pieces; techniques cost a little more.</li>
 *   <li>Calamity (Special Grade cores on Ossuary): 50%, it corrupts the wearer over time, regeneration and costs both worse.</li>
 * </ul>
 * Pieces count by weight (helmet 15%, chestplate 40%, leggings 30%, boots 15%), so a mixed set gets a mix of both.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class CursedArmor {
    public enum Set {
        //       name        resist regenLoss costUp speedLoss jumpLoss corrupts  defense(boots,legs,chest,helm) tough kb  durability enchant
        CHITIN("chitin", 0.12f, 0.20f, 0f, 0f, 0f, false, new int[]{1, 4, 5, 2}, 0f, 0f, 15, 12),
        SINEW("sinew", 0.24f, 0.10f, 0.20f, 0f, 0f, false, new int[]{2, 5, 6, 2}, 0f, 0f, 22, 14),
        OSSUARY("ossuary", 0.36f, 0f, 0.10f, 0.20f, 0.30f, false, new int[]{3, 6, 8, 3}, 2f, 0.05f, 33, 10),
        CALAMITY("calamity", 0.50f, 0.25f, 0.15f, 0.10f, 0.10f, true, new int[]{3, 6, 8, 3}, 3f, 0.1f, 37, 15);

        public final String id;
        public final float resist, regenLoss, costUp, speedLoss, jumpLoss;
        public final boolean corrupts;
        final int[] defense;
        final float toughness, knockback;
        final int durability, enchant;
        DeferredHolder<ArmorMaterial, ArmorMaterial> material;
        final DeferredItem<?>[] pieces = new DeferredItem<?>[4];   // helmet, chestplate, leggings, boots

        Set(String id, float resist, float regenLoss, float costUp, float speedLoss, float jumpLoss, boolean corrupts, int[] defense,
            float toughness, float knockback, int durability, int enchant) {
            this.id = id; this.resist = resist; this.regenLoss = regenLoss; this.costUp = costUp; this.speedLoss = speedLoss;
            this.jumpLoss = jumpLoss; this.corrupts = corrupts; this.defense = defense; this.toughness = toughness;
            this.knockback = knockback; this.durability = durability; this.enchant = enchant;
        }

        public Item piece(ArmorItem.Type type) {
            return (Item) pieces[type.ordinal()].get();
        }
    }

    /** How much each slot counts toward the set's effects. */
    public static final float HELMET = 0.15f, CHEST = 0.40f, LEGS = 0.30f, BOOTS = 0.15f;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final float[] SHARE = {HELMET, CHEST, LEGS, BOOTS};
    /** Corruption from a full Calamity set: points per second while worn, lost per second while not. Thresholds below. */
    public static final float CORRUPT_RATE = 1f, CORRUPT_DECAY = 2f;
    public static final int HUNGER_AT = 30, WHISPER_AT = 60, WITHER_AT = 90;

    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, JJKMod.MODID);

    public static final DeferredItem<Item> CHITIN_SHARD = ModItems.ITEMS.register("curse_chitin", () -> new Lore(new Item.Properties(), "Dropped by Grade 4 curses"));
    public static final DeferredItem<Item> SINEW = ModItems.ITEMS.register("cursed_sinew", () -> new Lore(new Item.Properties(), "Dropped by Grade 3 curses"));
    public static final DeferredItem<Item> BONE = ModItems.ITEMS.register("curse_bone", () -> new Lore(new Item.Properties(), "Dropped by Grade 2 and Grade 1 curses"));
    public static final DeferredItem<Item> CORE = ModItems.ITEMS.register("calamity_core", () -> new Lore(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC).fireResistant(),
            "Dropped by Special Grade curses"));

    static {
        for (Set s : Set.values()) {
            s.material = MATERIALS.register(s.id, () -> new ArmorMaterial(
                    Util.make(new EnumMap<>(ArmorItem.Type.class), m -> {
                        m.put(ArmorItem.Type.BOOTS, s.defense[0]);
                        m.put(ArmorItem.Type.LEGGINGS, s.defense[1]);
                        m.put(ArmorItem.Type.CHESTPLATE, s.defense[2]);
                        m.put(ArmorItem.Type.HELMET, s.defense[3]);
                        m.put(ArmorItem.Type.BODY, s.defense[2]);
                    }),
                    s.enchant,
                    s == Set.OSSUARY || s == Set.CALAMITY ? SoundEvents.ARMOR_EQUIP_NETHERITE : SoundEvents.ARMOR_EQUIP_LEATHER,
                    () -> Ingredient.of(switch (s) {
                        case CHITIN -> CHITIN_SHARD.get();
                        case SINEW -> SINEW.get();
                        case OSSUARY -> BONE.get();
                        case CALAMITY -> CORE.get();
                    }),
                    List.of(new ArmorMaterial.Layer(JJKMod.id(s.id))),
                    s.toughness, s.knockback));
            ArmorItem.Type[] types = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
            String[] names = {"helmet", "chestplate", "leggings", "boots"};
            for (int i = 0; i < 4; i++) {
                ArmorItem.Type t = types[i];
                s.pieces[t.ordinal()] = ModItems.ITEMS.register(s.id + "_" + names[i], () -> {
                    Item.Properties props = new Item.Properties().durability(t.getDurability(s.durability));
                    if (s == Set.CALAMITY) props = props.fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC);
                    return new Piece(s, t, s.material, props);
                });
            }
        }
    }

    public static void register(IEventBus modBus) {
        MATERIALS.register(modBus);
    }

    /** A plain item with a grey line of lore. */
    public static final class Lore extends Item {
        private final String line;

        Lore(Properties p, String line) {
            super(p);
            this.line = line;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
        }
    }

    /** One piece; its tooltip spells out what the whole set gives and costs. */
    public static final class Piece extends ArmorItem {
        public final Set set;

        Piece(Set set, Type type, Holder<ArmorMaterial> material, Properties props) {
            super(material, type, props);
            this.set = set;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Full set: -" + pct(set.resist) + " jujutsu damage").withStyle(ChatFormatting.DARK_AQUA));
            if (set.regenLoss > 0) tip.add(Component.literal("-" + pct(set.regenLoss) + " cursed energy regeneration").withStyle(ChatFormatting.RED));
            if (set.costUp > 0) tip.add(Component.literal("+" + pct(set.costUp) + " technique cost").withStyle(ChatFormatting.RED));
            if (set.speedLoss > 0) tip.add(Component.literal("-" + pct(set.speedLoss) + " speed, -" + pct(set.jumpLoss) + " jump").withStyle(ChatFormatting.RED));
            if (set == Set.OSSUARY) tip.add(Component.literal("3+ pieces: too heavy to dash").withStyle(ChatFormatting.RED));
            if (set.corrupts) tip.add(Component.literal("Corrupts whoever wears it").withStyle(ChatFormatting.DARK_PURPLE));
            tip.add(Component.literal("(each piece gives its share: helmet 15%, chest 40%, legs 30%, boots 15%)").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static String pct(float f) {
        return Math.round(f * 100) + "%";
    }

    // ---------------------------------------------------------------- what the wearer gets and pays

    /** Sum of a per-set value over the worn pieces, each weighted by its slot share. */
    private interface Pick {
        float of(Set s);
    }

    private static float sum(LivingEntity e, Pick pick) {
        float v = 0;
        for (int i = 0; i < 4; i++) {
            if (e.getItemBySlot(SLOTS[i]).getItem() instanceof Piece piece) v += pick.of(piece.set) * SHARE[i];
        }
        return v;
    }

    /** Fraction of jujutsu damage blocked (0..0.5). */
    public static float resist(LivingEntity e) {
        return Math.min(0.5f, sum(e, s -> s.resist));
    }

    /** Multiplier on cursed energy regeneration (<= 1). */
    public static float regenMult(LivingEntity e) {
        return 1f - sum(e, s -> s.regenLoss);
    }

    /** Multiplier on every technique's cursed energy cost (>= 1). Works on either side: worn armour is synced. */
    public static float costMult(LivingEntity e) {
        return 1f + sum(e, s -> s.costUp);
    }

    /** Six Eyes and armour together: what a technique's listed cost is multiplied by. */
    public static float costMult(Player p, boolean sixEyes) {
        return (sixEyes ? 0.5f : 1f) * costMult(p);
    }

    /** Ossuary-heavy: three or more pieces' worth of a heavy set (Ossuary's dash ban). */
    public static boolean tooHeavy(LivingEntity e) {
        return sum(e, s -> s == Set.OSSUARY ? 1f : 0f) >= 0.69f;   // helmet+chest+legs = 0.85, chest+legs = 0.70
    }

    /** Called before a dash: false (with a message) if the armour is too heavy for it. */
    public static boolean canDash(ServerPlayer p) {
        if (!tooHeavy(p)) return true;
        p.displayClientMessage(Component.literal("Too heavy to dash in Ossuary armour").withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    private static final ResourceLocation SPEED_ID = JJKMod.id("cursed_armor_speed"), JUMP_ID = JJKMod.id("cursed_armor_jump");

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        set(p, Attributes.MOVEMENT_SPEED, SPEED_ID, -sum(p, s -> s.speedLoss));
        set(p, Attributes.JUMP_STRENGTH, JUMP_ID, -sum(p, s -> s.jumpLoss));
        if (p.tickCount % 20 == 0) corrupt(p);
    }

    private static void set(ServerPlayer p, Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, ResourceLocation id, float amount) {
        AttributeInstance inst = p.getAttribute(attr);
        if (inst == null) return;
        AttributeModifier cur = inst.getModifier(id);
        if (cur != null && Math.abs(cur.amount() - amount) < 1e-4) return;
        inst.removeModifier(id);
        if (amount != 0) inst.addTransientModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ---------------------------------------------------------------- Calamity corruption

    public static float corruption(Player p) {
        return p.getPersistentData().getFloat("jjk_corruption");
    }

    public static void setCorruption(Player p, float v) {
        p.getPersistentData().putFloat("jjk_corruption", Math.max(0, Math.min(100, v)));
    }

    /** Once a second: corruption rises with the Calamity pieces worn and fades without them; its stages bite. */
    public static void corrupt(ServerPlayer p) {
        float worn = sum(p, s -> s.corrupts ? 1f : 0f);
        float c = corruption(p);
        float next = worn > 0 ? c + CORRUPT_RATE * worn : c - CORRUPT_DECAY;
        setCorruption(p, next);
        next = corruption(p);
        if (next <= 0) return;
        int stage = next >= WITHER_AT ? 2 : next >= WHISPER_AT ? 1 : next >= HUNGER_AT ? 0 : -1;
        p.addEffect(new MobEffectInstance(ModEffects.CORRUPTION, 40, Math.max(0, stage), false, false, true));
        if (stage >= 0) p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER, 40, stage, false, false, false));
        if (stage >= 1 && p.getRandom().nextFloat() < 0.25f) {
            p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), com.jacob.jjk.registry.ModSounds.CORRUPTION_WHISPER.get(),
                    net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 0.85f + p.getRandom().nextFloat() * 0.2f);
            p.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.CONFUSION, 80, 0, false, false, false));
            if (worn > 0 && c < WHISPER_AT + 1)
                p.displayClientMessage(Component.literal("The Calamity armour whispers to you...").withStyle(ChatFormatting.DARK_PURPLE), true);
        }
        if (stage >= 2 && p.tickCount % 40 == 0) p.hurt(p.damageSources().wither(), 1.5f);
    }

    // ---------------------------------------------------------------- blocking jujutsu

    /** Is this damage jujutsu (a technique, a curse, a shikigami or puppet, a cursed tool)? */
    public static boolean isJujutsu(net.minecraft.world.damagesource.DamageSource s) {
        if (JjkDamage.isJjk(s)) return true;
        var attacker = s.getEntity();
        return attacker != null && "jjk".equals(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()).getNamespace());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent.Pre event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide || !isJujutsu(event.getSource())) return;
        float r = resist(e);
        if (r > 0) event.setNewDamage(event.getNewDamage() * (1 - r));
    }

    // ---------------------------------------------------------------- drops

    /** What a curse leaves behind for armour, by its grade. Special Grade curses always drop a core or two. */
    public static void curseDrops(CurseType type, LivingEntity victim) {
        var r = victim.getRandom();
        Level level = victim.level();
        ItemStack drop = switch (type.grade) {
            case 0 -> r.nextFloat() < 0.40f ? new ItemStack(CHITIN_SHARD.get(), 1 + r.nextInt(2)) : ItemStack.EMPTY;
            case 1 -> r.nextFloat() < 0.35f ? new ItemStack(SINEW.get(), 1 + r.nextInt(2)) : ItemStack.EMPTY;
            case 2 -> r.nextFloat() < 0.35f ? new ItemStack(BONE.get(), 1) : ItemStack.EMPTY;
            case 3 -> new ItemStack(BONE.get(), 1 + r.nextInt(2));
            default -> new ItemStack(CORE.get(), 1 + r.nextInt(2));
        };
        if (!drop.isEmpty()) level.addFreshEntity(new ItemEntity(level, victim.getX(), victim.getY() + 0.5, victim.getZ(), drop));
    }

    private CursedArmor() {}
}
