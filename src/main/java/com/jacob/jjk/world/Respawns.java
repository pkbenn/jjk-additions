package com.jacob.jjk.world;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.curse.BossArena;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * JJK Additions respawns (server config "respawn").
 *
 * Boss: each Special Grade has its own Summoning Talisman (recipes talisman_*), a plain crafting-table item. Used in that
 * boss's own site it calls the boss back; Sukuna's is used on his altar (FingerAltarBlock). Refused, with nothing used
 * up, in the wrong place, while a Special Grade is alive there, its seal still holds it, a fight is going on there, or
 * the world is on Peaceful. No structure blocks are touched.
 *
 * Curses: a Curse Lure repopulates a site's ordinary curses; those give half XP.
 */
public final class Respawns {
    /** One talisman per Special Grade. */
    public static final Map<CurseType, DeferredItem<Item>> TALISMANS = new EnumMap<>(CurseType.class);

    static {
        for (CurseType t : CurseType.values())
            if (t.isBoss()) TALISMANS.put(t, ModItems.ITEMS.register("talisman_" + t.id, () -> new Talisman(t, new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant())));
    }

    public static final DeferredItem<Item> CURSE_LURE = ModItems.ITEMS.register("curse_lure",
            () -> new Lure(new Item.Properties().stacksTo(16)));
    static final String LURED = "jjk_lured", CALLED_BACK = "jjk_called_back";

    /** Touch the class so the items are added to their registers in time. */
    public static void init() {}

    /** Which boss a stack calls, or null. */
    public static CurseType calls(ItemStack s) {
        return s.getItem() instanceof Talisman t ? t.boss : null;
    }

    /** Where a boss's talisman is used. */
    static String home(CurseType t) {
        return switch (t) {
            case FINGER_BEARER -> "the Cursed Womb";
            case RIKA -> "the Ruined Chapel";
            case KENJAKU -> "the Sealed Gate";
            case SUKUNA -> "Sukuna's Altar (craft one and place it anywhere)";
            case FRAMEBOUND_HEIR -> "the Hatching Cocoon (crimson forest)";
            case QUICKSILVER_ALCHEMIST -> "the Floating Pavilion (outer End islands)";
            case CANNONEER -> "the Overworld (anywhere with room for him)";
            case POX_MOTHER, GASHADOKURO -> "the Nether (anywhere with room for it)";
            case NINE_TAILED_COURTESAN, QUAKE_CATFISH -> "the End (anywhere with room for it)";
            default -> "the " + t.displayName + "'s sanctum";
        };
    }

    // ---------------------------------------------------------------- where a boss lived

    /** A boss to call back, and the box it fights in. */
    public record Target(CurseType type, AABB box) {}

    /** The cursed site at this spot, if any. */
    record Site(SiteKind kind, int variant, AABB box) {}

    static Site site(ServerLevel sl, BlockPos at) {
        var sm = sl.structureManager();
        for (var s : sm.getAllStructuresAt(at).keySet()) {
            var start = sm.getStructureAt(at, s);
            if (!start.isValid() || !start.getBoundingBox().isInside(at)) continue;
            for (var piece : start.getPieces())
                if (piece instanceof CursedSitePiece c)
                    return new Site(c.kind, c.variant, AABB.of(start.getBoundingBox()).inflate(2, 0, 2).expandTowards(0, 6, 0));
        }
        return null;
    }

    public static CurseType bossOf(SiteKind kind, int variant) {
        return switch (kind) {
            case WOMB -> CurseType.FINGER_BEARER;
            case CHAPEL -> CurseType.RIKA;
            case GATE -> CurseType.KENJAKU;
            case COCOON -> CurseType.FRAMEBOUND_HEIR;
            case PAVILION -> CurseType.QUICKSILVER_ALCHEMIST;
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
        return sl.getEntitiesOfClass(CurseEntity.class, s.box, c -> c.isAlive() && c.curseType().isBoss()).isEmpty() ? s.box : null;
    }

    /** The boss whose site this is, or null. */
    public static Target target(ServerLevel sl, BlockPos at) {
        Site s = site(sl, at);
        CurseType b = s == null ? null : bossOf(s.kind, s.variant);
        return b == null ? null : new Target(b, s.box);
    }

    /** JJK Additions: a boss with no site of its own answers anywhere in its home dimension, and fights within its leash of there. */
    public static Target target(ServerLevel sl, BlockPos at, CurseType calls) {
        var home = com.jacob.jjk.curse.WildBosses.home(calls);
        if (home == null) return target(sl, at);
        return sl.dimension() == home ? new Target(calls, new AABB(at).inflate(40, 20, 40)) : null;
    }

    static boolean sealHolds(ServerLevel sl, AABB box) {
        CurseSealBlockEntity s = seal(sl, box);
        return s != null && !s.woken();
    }

    /** The seal (or ward) standing in this box, or null. */
    static CurseSealBlockEntity seal(ServerLevel sl, AABB box) {
        for (int cx = (int) Math.floor(box.minX) >> 4; cx <= (int) Math.floor(box.maxX) >> 4; cx++)
            for (int cz = (int) Math.floor(box.minZ) >> 4; cz <= (int) Math.floor(box.maxZ) >> 4; cz++) {
                var ch = sl.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (var be : ch.getBlockEntities().values())
                    if (be instanceof CurseSealBlockEntity seal && box.contains(Vec3.atCenterOf(be.getBlockPos()))) return seal;
            }
        return null;
    }

    /** Calls the boss back, or says why not (and uses nothing up). An admin skips every check. */
    public static String respawn(ServerLevel sl, ServerPlayer p, ItemStack talisman, Target t, boolean admin) {
        if (admin) {
            if (t == null) return "This isn't a boss's site.";
        } else {
            CurseType calls = calls(talisman);
            if (t == null || t.type != calls) return "Use it " + (calls == CurseType.SUKUNA ? "on " : "in ") + home(calls) + ".";
            if (sl.getDifficulty() == Difficulty.PEACEFUL) return "Nothing answers on Peaceful.";
            if (sealHolds(sl, t.box)) return "Its seal still holds it: break the seal first.";
            for (CurseEntity c : sl.getEntitiesOfClass(CurseEntity.class, t.box, c -> c.isAlive() && !c.isServant())) {
                if (c.curseType().isBoss()) return c.curseType().displayName + " is still here.";
                if (c.getTarget() instanceof Player) return "A fight is still going on here.";
            }
        }
        String name = t.type.displayName;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize().scale(6);
        Vec3 at = p.position().add(look);
        if (!t.box.contains(at)) at = p.position();
        Entity e = CurseSealBlockEntity.spawn(sl, t.type, at);
        if (e == null || sl.getEntity(e.getUUID()) == null) return name + " didn't answer (it couldn't be placed here). Nothing was used up.";
        markCalled(e);
        if (e instanceof CurseEntity c) {
            if (com.jacob.jjk.curse.WildBosses.home(t.type) != null) BossArena.setLeash(c, c.position());
            else BossArena.setArena(c, t.box, c.position());
        }
        if (!admin) talisman.shrink(1);   // only once it's really back
        sl.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2f, 0.6f);
        for (ServerPlayer o : sl.getEntitiesOfClass(ServerPlayer.class, t.box.inflate(16)))
            com.jacob.jjk.sorcery.Sorcery.title(o, Component.literal("CALLED BACK").withStyle(ChatFormatting.DARK_RED),
                    Component.literal(name + " answers the talisman").withStyle(ChatFormatting.GRAY));
        return null;
    }

    // ---------------------------------------------------------------- ordinary curses

    /** Repopulates a site's ordinary curses (never its boss), marked so they give half XP. */
    public static String lure(ServerLevel sl, ServerPlayer p) {
        Site s = site(sl, p.blockPosition());
        if (s == null) return "Nothing to lure here: use it inside a cursed site's ruins.";
        if (sl.getDifficulty() == Difficulty.PEACEFUL) return "Nothing answers on Peaceful.";
        if (sealHolds(sl, s.box)) return "Its seal still holds its curses: break the seal first.";
        if (!sl.getEntitiesOfClass(CurseEntity.class, s.box, c -> c.isAlive() && !c.isServant()).isEmpty()) return "Curses still haunt this place.";
        if (s.kind.encounter()) {   // the ward raises them itself, wave by wave
            CurseSealBlockEntity ward = seal(sl, s.box);
            if (ward == null) return "Its ward is gone.";
            if (!ward.encounter.done) return "Curses still haunt this place.";
            ward.encounter.rearm(ward);
            sl.playSound(null, p.getX(), p.getY(), p.getZ(), com.jacob.jjk.registry.ModSounds.SEAL_BREAK.get(), SoundSource.HOSTILE, 2f, 0.8f);
            return null;
        }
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

    static void markLured(Entity e) {
        e.getPersistentData().putBoolean(LURED, true);
    }

    /** Players brought it here themselves: half XP, no cores, modest loot. */
    public static void markCalled(Entity boss) {
        boss.getPersistentData().putBoolean(CALLED_BACK, true);
    }

    /** Kill XP for a curse: half for one that was lured or called back. */
    public static int xp(Entity curse, int xp) {
        if (calledBack(curse)) return (int) Math.round(xp * com.jacob.jjk.config.CurseNumbers.get("bossLoot.rematchXp"));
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

    static final class Talisman extends Item {
        final CurseType boss;

        Talisman(CurseType boss, Properties p) {
            super(p);
            this.boss = boss;
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
                String why = respawn(sl, sp, stack, target(sl, sp.blockPosition(), boss), false);
                if (why != null) {
                    sp.displayClientMessage(Component.literal(why).withStyle(ChatFormatting.RED), true);
                    return InteractionResultHolder.fail(stack);
                }
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.literal("Use it " + (boss == CurseType.SUKUNA ? "on " : "in ") + home(boss) + " to call it back.").withStyle(ChatFormatting.GRAY));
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

    private Respawns() {}
}
