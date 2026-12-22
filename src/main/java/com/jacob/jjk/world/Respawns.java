package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.curse.BossArena;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * JJK Additions respawns (server config "respawn").
 *
 * Boss: a Cursed Remnant (every Special Grade kill gives each fighter one, marked with that boss) used at another
 * Special Grade's ruins calls that boss back, for Seal Fragments (found only in site offerings, one site at a time, so
 * no farm makes them). The fragment count doubles every time that boss is called back in that world. Sukuna is called
 * back where he last fell, at the highest cost. Refused (nothing used up) while the boss is alive, its seal still holds
 * it, a fight is going on there, or the world is on Peaceful. No structure blocks are touched.
 *
 * Curses: a Curse Lure repopulates a site's ordinary curses; those give half XP.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Respawns {
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> REMNANT_OF =
            com.jacob.jjk.tool.Quality.COMPONENTS.registerComponentType("remnant_of", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredItem<Item> REMNANT = ModItems.ITEMS.register("cursed_remnant",
            () -> new Remnant(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant()));
    public static final DeferredItem<Item> SEAL_FRAGMENT = ModItems.ITEMS.register("seal_fragment",
            () -> new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<Item> CURSE_LURE = ModItems.ITEMS.register("curse_lure",
            () -> new Lure(new Item.Properties().stacksTo(16)));
    static final String LURED = "jjk_lured", CALLED_BACK = "jjk_called_back";

    /** Touch the class so the items and component are added to their registers in time. */
    public static void init() {}

    public static ItemStack remnant(CurseType of) {
        ItemStack s = new ItemStack(REMNANT.get());
        s.set(REMNANT_OF.get(), of.id);
        return s;
    }

    // ---------------------------------------------------------------- where a boss lived

    /** A boss to call back: which, the box it fights in, and the key its respawn count is kept under. */
    public record Target(CurseType type, AABB box, String key, boolean site) {}

    /** The cursed site at this spot, if any: its kind, variant and box. */
    record Site(SiteKind kind, int variant, AABB box, String key) {}

    static Site site(ServerLevel sl, BlockPos at) {
        var sm = sl.structureManager();
        for (var s : sm.getAllStructuresAt(at).keySet()) {
            var start = sm.getStructureAt(at, s);
            if (!start.isValid() || !start.getBoundingBox().isInside(at)) continue;
            for (var piece : start.getPieces())
                if (piece instanceof CursedSitePiece c)
                    return new Site(c.kind, c.variant, AABB.of(start.getBoundingBox()).inflate(2, 0, 2).expandTowards(0, 6, 0),
                            sl.dimension().location() + "@" + start.getChunkPos().toLong());
        }
        return null;
    }

    public static CurseType bossOf(SiteKind kind, int variant) {
        return switch (kind) {
            case WOMB -> CurseType.FINGER_BEARER;
            case CHAPEL -> CurseType.RIKA;
            case GATE -> CurseType.KENJAKU;
            case SANCTUM -> switch (variant) {
                case 0 -> CurseType.CINDER_DISASTER;
                case 1 -> CurseType.GROVE_DISASTER;
                case 2 -> CurseType.TIDE_DISASTER;
                default -> CurseType.FLESH_DISASTER;
            };
            default -> null;
        };
    }

    /** JJK Additions (Kenjaku's takeover): the box of a cleared boss site here, not his own gate, or null.
     *  Cleared: its seal is broken and no Special Grade is alive in it. */
    public static AABB clearedBossSite(ServerLevel sl, BlockPos at) {
        Site s = site(sl, at);
        if (s == null || s.kind == SiteKind.GATE || bossOf(s.kind, s.variant) == null || sealHolds(sl, s.box)) return null;
        return sl.getEntitiesOfClass(CurseEntity.class, s.box, c -> c.isAlive() && c.curseType().isSpecial()).isEmpty() ? s.box : null;
    }

    /** The boss whose home this is: a site's boss, or Sukuna near where he last fell. */
    public static Target target(ServerLevel sl, BlockPos at) {
        Site s = site(sl, at);
        if (s != null) {
            CurseType b = bossOf(s.kind, s.variant);
            return b == null ? null : new Target(b, s.box, s.key, true);
        }
        CompoundTag d = data(sl.getServer()).deaths.get(CurseType.SUKUNA.id);
        if (d != null && d.getString("dim").equals(sl.dimension().location().toString())) {
            Vec3 fell = new Vec3(d.getDouble("x"), d.getDouble("y"), d.getDouble("z"));
            if (fell.distanceTo(Vec3.atCenterOf(at)) <= 32)
                return new Target(CurseType.SUKUNA, new AABB(fell, fell).inflate(48, 24, 48), CurseType.SUKUNA.id, false);
        }
        return null;
    }

    static boolean top(CurseType t) {
        return t == CurseType.SUKUNA || t == CurseType.KENJAKU;
    }

    /** Fragments the next call-back of this boss costs: the base, doubled for every earlier one. */
    public static int cost(MinecraftServer server, Target t) {
        int base = ServerConfig.get(top(t.type) ? ServerConfig.TOP_BOSS_RESPAWN_FRAGMENTS : ServerConfig.BOSS_RESPAWN_FRAGMENTS, top(t.type) ? 4 : 1);
        int n = data(server).respawns.getOrDefault(t.key, 0);
        return base << Math.min(n, 20);
    }

    static boolean sealHolds(ServerLevel sl, AABB box) {
        for (int cx = (int) Math.floor(box.minX) >> 4; cx <= (int) Math.floor(box.maxX) >> 4; cx++)
            for (int cz = (int) Math.floor(box.minZ) >> 4; cz <= (int) Math.floor(box.maxZ) >> 4; cz++) {
                var ch = sl.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (var be : ch.getBlockEntities().values())
                    if (be instanceof CurseSealBlockEntity seal && !seal.woken() && box.contains(Vec3.atCenterOf(be.getBlockPos()))) return true;
            }
        return false;
    }

    /** Calls the boss back, or says why not (and uses nothing up). An admin skips every check and cost. */
    public static String respawn(ServerLevel sl, ServerPlayer p, ItemStack remnant, Target t, boolean admin) {
        if (t == null) return "No boss was ever sealed here. Use it in a Special Grade's ruins, or where Sukuna fell.";
        String name = t.type.displayName;
        int need = cost(sl.getServer(), t);
        if (!admin) {
            if (sl.getDifficulty() == Difficulty.PEACEFUL) return "Nothing answers on Peaceful.";
            String of = remnant.get(REMNANT_OF.get());
            if (of == null) return "This remnant has gone cold.";
            if (of.equals(t.type.id)) return "A remnant can't call back its own curse: use one from a different Special Grade.";
            if (t.site && sealHolds(sl, t.box)) return "Its seal still holds it: break the seal first.";
            for (CurseEntity c : sl.getEntitiesOfClass(CurseEntity.class, t.box, c -> c.isAlive() && !c.isServant())) {
                if (c.curseType() == t.type || c.curseType().isSpecial()) return name + " is still here.";
                if (c.getTarget() instanceof Player) return "A fight is still going on here.";
            }
            int have = count(p, SEAL_FRAGMENT.get());
            if (have < need) return "Calling back " + name + " takes " + need + " Seal Fragment" + (need == 1 ? "" : "s") + " (you have " + have + ").";
        }
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize().scale(6);
        Vec3 at = p.position().add(look);
        if (!t.box.contains(at)) at = p.position();
        Entity e = CurseSealBlockEntity.spawn(sl, t.type, at);
        if (e == null || sl.getEntity(e.getUUID()) == null) return name + " didn't answer (it couldn't be placed here). Nothing was used up.";
        e.getPersistentData().putBoolean(CALLED_BACK, true);
        if (e instanceof CurseEntity c && t.site) BossArena.setArena(c, t.box, c.position());
        if (!admin) {   // only once it's really back
            remnant.shrink(1);
            take(p, SEAL_FRAGMENT.get(), need);
            Data d = data(sl.getServer());
            d.respawns.merge(t.key, 1, Integer::sum);
            d.setDirty();
        }
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2f, 0.6f);
        for (ServerPlayer o : sl.getEntitiesOfClass(ServerPlayer.class, t.box.inflate(16)))
            com.jacob.jjk.sorcery.Sorcery.title(o, Component.literal("CALLED BACK").withStyle(ChatFormatting.DARK_RED),
                    Component.literal(name + " answers the remnant").withStyle(ChatFormatting.GRAY));
        return null;
    }

    static int count(Player p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(item)) n += s.getCount();
        return n;
    }

    static void take(Player p, Item item, int n) {
        for (ItemStack s : p.getInventory().items) {
            if (n <= 0) return;
            if (!s.is(item)) continue;
            int t = Math.min(n, s.getCount());
            s.shrink(t);
            n -= t;
        }
    }

    // ---------------------------------------------------------------- ordinary curses

    /** Repopulates a site's ordinary curses (never its boss), marked so they give half XP. */
    public static String lure(ServerLevel sl, ServerPlayer p) {
        Site s = site(sl, p.blockPosition());
        if (s == null) return "Nothing to lure here: use it inside a cursed site's ruins.";
        if (sl.getDifficulty() == Difficulty.PEACEFUL) return "Nothing answers on Peaceful.";
        if (sealHolds(sl, s.box)) return "Its seal still holds its curses: break the seal first.";
        if (!sl.getEntitiesOfClass(CurseEntity.class, s.box, c -> c.isAlive() && !c.isServant()).isEmpty()) return "Curses still haunt this place.";
        List<CurseType> roster = new ArrayList<>(CurseSealBlockEntity.roster(s.kind, s.variant, sl.random));
        if (bossOf(s.kind, s.variant) != null && !roster.isEmpty()) roster.remove(0);
        if (roster.isEmpty()) return "Nothing ordinary haunts this place.";
        for (int i = 0; i < roster.size(); i++) {
            double a = i * Math.PI * 2 / roster.size(), r = 5 + sl.random.nextDouble() * 3;
            Vec3 at = p.position().add(Math.cos(a) * r, 0, Math.sin(a) * r);
            if (!s.box.contains(at)) at = p.position();
            Entity e = CurseSealBlockEntity.spawn(sl, roster.get(i), at);
            if (e != null) e.getPersistentData().putBoolean(LURED, true);
        }
        sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.SEAL_BREAK.get(), SoundSource.HOSTILE, 2f, 0.8f);
        return null;
    }

    /** Kill XP for a curse: half for a lured one. */
    public static int xp(Entity curse, int xp) {
        return curse.getPersistentData().getBoolean(LURED) ? (int) Math.round(xp * ServerConfig.get(ServerConfig.LURE_XP_MULT, 0.5)) : xp;
    }

    /** Whether a dead Finger Bearer drops its finger: always for one out of its own seal, rarely for one called back. */
    public static boolean bearerFinger(Entity bearer, net.minecraft.util.RandomSource r) {
        return !calledBack(bearer) || calledFinger(r);
    }

    public static boolean calledBack(Entity boss) {
        return boss.getPersistentData().getBoolean(CALLED_BACK);
    }

    /** One roll for the finger of a boss a player called up. */
    public static boolean calledFinger(net.minecraft.util.RandomSource r) {
        return r.nextDouble() < ServerConfig.get(ServerConfig.CALLED_FINGER, 0.1);
    }

    // ---------------------------------------------------------------- items

    static final class Remnant extends Item {
        Remnant(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                String why = respawn(sl, sp, stack, target(sl, sp.blockPosition()), false);
                if (why != null) {
                    sp.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public Component getName(ItemStack stack) {
            String of = stack.get(REMNANT_OF.get());
            CurseType t = of == null ? null : CurseType.byId(of);
            return t == null ? super.getName(stack) : Component.translatable("item.jjk.cursed_remnant.of", t.displayName);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Use it in another Special Grade's ruins (or where Sukuna fell) to call that curse back.").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("Costs Seal Fragments, doubling every time that curse is called back.").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    static final class Lure extends Item {
        Lure(Properties p) {
            super(p);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                String why = lure(sl, sp);
                if (why != null) {
                    sp.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
                stack.consume(1, sp);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Use it in a cleared cursed site to draw its curses back (half XP).").withStyle(ChatFormatting.GRAY));
        }
    }

    // ---------------------------------------------------------------- saved per world

    static final class Data extends SavedData {
        final Map<String, Integer> respawns = new HashMap<>();
        final Map<String, CompoundTag> deaths = new HashMap<>();

        static Data load(CompoundTag tag, HolderLookup.Provider reg) {
            Data d = new Data();
            CompoundTag r = tag.getCompound("respawns");
            for (String k : r.getAllKeys()) d.respawns.put(k, r.getInt(k));
            CompoundTag de = tag.getCompound("deaths");
            for (String k : de.getAllKeys()) d.deaths.put(k, de.getCompound(k));
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider reg) {
            CompoundTag r = new CompoundTag();
            respawns.forEach(r::putInt);
            tag.put("respawns", r);
            CompoundTag de = new CompoundTag();
            deaths.forEach(de::put);
            tag.put("deaths", de);
            return tag;
        }
    }

    static Data data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), "jjk_respawns");
    }

    /** Where Sukuna last fell, so he can be called back there. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof CurseEntity c) || c.isServant() || !top(c.curseType()) || !(c.level() instanceof ServerLevel sl)) return;
        CompoundTag t = new CompoundTag();
        t.putString("dim", sl.dimension().location().toString());
        t.putDouble("x", c.getX());
        t.putDouble("y", c.getY());
        t.putDouble("z", c.getZ());
        Data d = data(sl.getServer());
        d.deaths.put(c.curseType().id, t);
        d.setDirty();
    }

    private Respawns() {}
}
