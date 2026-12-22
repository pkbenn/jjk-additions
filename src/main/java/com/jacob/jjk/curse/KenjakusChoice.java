package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.domain.DomainType;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

/**
 * JJK Additions: Kenjaku's Choice, from every Kenjaku kill (one per fighter). It holds three domains rolled for whoever
 * got it (never the one they cast now; the curses' domains are in the draw). Use it, click one in chat, and that is your
 * Domain Expansion from now on. Used up on picking; a new three means beating him again.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class KenjakusChoice extends Item {
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> CHOICES =
            com.jacob.jjk.tool.Quality.COMPONENTS.registerComponentType("domain_choices",
                    b -> b.persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())));
    public static final DeferredItem<Item> ITEM = ModItems.ITEMS.register("kenjakus_choice",
            () -> new KenjakusChoice(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    /** Touch the class so the item and component are added to their registers in time. */
    public static void init() {}

    KenjakusChoice(Properties p) {
        super(p);
    }

    /** Three different domains, none of them the one this sorcerer casts now. */
    public static List<String> roll(SorcererData d, RandomSource r) {
        List<DomainType> pool = new ArrayList<>(List.of(DomainType.values()));
        pool.remove(DomainType.of(d));
        List<String> out = new ArrayList<>();
        while (out.size() < 3 && !pool.isEmpty()) out.add(pool.remove(r.nextInt(pool.size())).name());
        return out;
    }

    public static ItemStack forPlayer(ServerPlayer p) {
        ItemStack s = new ItemStack(ITEM.get());
        s.set(CHOICES.get(), roll(Sorcery.data(p), p.getRandom()));
        return s;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer p)) return InteractionResultHolder.success(s);
        if (s.get(CHOICES.get()) == null) s.set(CHOICES.get(), roll(Sorcery.data(p), p.getRandom()));   // (one from the creative tab)
        MutableComponent line = Component.literal("Kenjaku's Choice - pick your Domain Expansion: ").withStyle(ChatFormatting.DARK_PURPLE);
        for (String id : s.get(CHOICES.get())) {
            DomainType t = DomainType.byName(id);
            if (t == null) continue;
            line.append(Component.literal("[" + t.displayName + "]").withStyle(st -> st.withColor(t.accent).withBold(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/kenjakuschoice " + id))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal("Replace your domain with " + t.displayName + " (uses up the Choice)")))));
            line.append(" ");
        }
        DomainType now = DomainType.of(Sorcery.data(p));
        p.sendSystemMessage(line);
        p.sendSystemMessage(Component.literal("Your domain now: " + (now == null ? "none (Simple Domain)" : now.displayName) + ". Close chat to keep it.").withStyle(ChatFormatting.GRAY));
        return InteractionResultHolder.success(s);
    }

    /** Swap to one of the three on a Choice this player carries; that Choice is used up. Null on success, else why not. */
    public static String pick(ServerPlayer p, String id) {
        DomainType t = DomainType.byName(id);
        if (t == null) return "No such domain.";
        for (ItemStack s : p.getInventory().items) {
            List<String> c = s.is(ITEM.get()) ? s.get(CHOICES.get()) : null;
            if (c == null || !c.contains(id)) continue;
            SorcererData d = Sorcery.data(p);
            d.domainChoice = id;
            s.shrink(1);
            Sorcery.sync(p);
            Sorcery.title(p, Component.literal(t.displayName).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                    Component.literal("Your Domain Expansion now").withStyle(ChatFormatting.GRAY));
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1f, 0.6f);
            return null;
        }
        return "You need a Kenjaku's Choice offering that domain.";
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("kenjakuschoice")
                .then(Commands.argument("domain", StringArgumentType.word()).executes(ctx -> {
                    String why = pick(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "domain"));
                    if (why != null) ctx.getSource().sendFailure(Component.literal(why));
                    return why == null ? 1 : 0;
                })));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.literal("Use: swap your Domain Expansion for one of these").withStyle(ChatFormatting.GOLD));
        List<String> c = stack.get(CHOICES.get());
        if (c == null) tip.add(Component.literal("(three domains, rolled when first used)").withStyle(ChatFormatting.GRAY));
        else for (String id : c) {
            DomainType t = DomainType.byName(id);
            if (t != null) tip.add(Component.literal("- " + t.displayName).withStyle(st -> st.withColor(t.accent)));
        }
    }
}
