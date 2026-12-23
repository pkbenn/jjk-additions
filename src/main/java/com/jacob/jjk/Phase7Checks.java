package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.*;
import com.jacob.jjk.protect.FairFight;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.world.Respawns;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

import static com.jacob.jjk.AdditionsChecks.LOG;
import static com.jacob.jjk.AdditionsChecks.check;
import static com.jacob.jjk.AdditionsChecks.fake;
import static com.jacob.jjk.AdditionsChecks.spawn;

/** JJK Additions Phase 7 checks. Part one runs at once; part two is live fights against a survival player over real ticks. */
final class Phase7Checks {
    /** The approved numbers: health, melee damage and grade index of each new curse. */
    private static final Map<CurseType, int[]> STATED = new java.util.LinkedHashMap<>();

    static {
        STATED.put(CurseType.NINE_TAILED_COURTESAN, new int[]{2000, 26, 4});
        STATED.put(CurseType.POX_MOTHER, new int[]{2100, 28, 4});
        STATED.put(CurseType.GASHADOKURO, new int[]{2400, 34, 4});
        STATED.put(CurseType.QUAKE_CATFISH, new int[]{2200, 30, 4});
        STATED.put(CurseType.FALLING_DARUMA, new int[]{500, 26, 3});
        STATED.put(CurseType.HOLLOW_WORM, new int[]{560, 28, 3});
        STATED.put(CurseType.SKY_RAY, new int[]{280, 18, 2});
        STATED.put(CurseType.ROC_WINGED_CURSE, new int[]{480, 24, 3});
        STATED.put(CurseType.RAINBOW_SERPENT, new int[]{560, 28, 3});
        STATED.put(CurseType.CLOTH_WRAITH, new int[]{280, 18, 2});
        STATED.put(CurseType.PACK_OX, new int[]{130, 12, 1});
        STATED.put(CurseType.HASSHAKU_SAMA, new int[]{520, 26, 3});
        STATED.put(CurseType.TENOME, new int[]{320, 20, 2});
        STATED.put(CurseType.KUNEKUNE, new int[]{480, 24, 3});
        STATED.put(CurseType.OKIKU, new int[]{280, 18, 2});
        STATED.put(CurseType.PAPER_LANTERN, new int[]{32, 4, 0});
        STATED.put(CurseType.GAKI, new int[]{128, 10, 1});
        STATED.put(CurseType.NURE_ONNA, new int[]{560, 26, 3});
        STATED.put(CurseType.OVERTIME_SALARYMAN, new int[]{300, 18, 2});
        STATED.put(CurseType.STORMWAKE_LEVIATHAN, new int[]{1500, 30, 4});
        STATED.put(CurseType.WAILER, new int[]{120, 10, 1});
        STATED.put(CurseType.MARROW_ARCHER, new int[]{112, 8, 1});
        STATED.put(CurseType.ROT_HOUND, new int[]{24, 4, 0});
        STATED.put(CurseType.HOLLOW_VILLAGER, new int[]{128, 10, 1});
        STATED.put(CurseType.WATCHER, new int[]{480, 28, 3});
        STATED.put(CurseType.UNDERTOW, new int[]{300, 18, 2});
        STATED.put(CurseType.BLACK_SHEEP, new int[]{32, 5, 0});
        STATED.put(CurseType.GORGER, new int[]{124, 10, 1});
        STATED.put(CurseType.BROOD_MOTHER, new int[]{300, 18, 2});
        STATED.put(CurseType.SLEEPLESS, new int[]{280, 18, 2});
        STATED.put(CurseType.FALLEN_IDOL, new int[]{560, 28, 3});
        STATED.put(CurseType.MOURNER, new int[]{480, 24, 3});
        STATED.put(CurseType.CALAMITY_BEAST, new int[]{1500, 36, 4});
    }

    // ---------------------------------------------------------------- a real survival player (fake ones can't be hurt or ride)

    static ServerPlayer player(ServerLevel level, String name) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), name), false);
        ServerPlayer p = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection c = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(c);
        NetworkRegistry.configureMockConnection(c);
        level.getServer().getPlayerList().placeNewPlayer(c, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        try {
            var f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(p, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        com.jacob.jjk.protect.JoinProtection.end(p);
        Sorcery.data(p).restriction = com.jacob.jjk.sorcery.Restriction.NONE;   // (a body without cursed energy is hard for curses to notice)
        return p;
    }

    static void leave(ServerPlayer p) {
        p.getServer().getPlayerList().remove(p);
    }

    static float hp(LivingEntity e) {
        return e.getHealth();
    }

    @SuppressWarnings("unchecked")
    static <T extends CurseEntity> T curse(ServerLevel level, CurseType t, double x, double z) {
        T c = (T) ModEntities.CURSES.get(t).get().create(level);
        c.moveTo(x, 201, z, 0, 0);
        c.setNoAi(true);
        level.addFreshEntity(c);
        return c;
    }

    // ---------------------------------------------------------------- part one

    static void now(ServerLevel level) {
        for (int x = 0; x < 48; x++) for (int z = 0; z < 16; z++) level.setBlock(new BlockPos(x, 200, z), Blocks.STONE.defaultBlockState(), 3);
        List<String> wrong = new ArrayList<>();
        for (var e : STATED.entrySet()) {
            CurseEntity c = curse(level, e.getKey(), 8.5, 8.5);
            int[] s = e.getValue();
            double melee = c.getAttributeValue(Attributes.ATTACK_DAMAGE) * 2;
            LOG.info("TABLE new: {} ({}): {} health, {} melee, moves {}", e.getKey().displayName, e.getKey().gradeName(), (int) c.getMaxHealth(), (int) melee, ((SkilledCurse) c).skillNames());
            if (c.getMaxHealth() != s[0] || hp(c) != s[0] || Math.round(melee) != s[1] || e.getKey().grade != s[2]) wrong.add(e.getKey().id + " " + c.getMaxHealth() + "/" + melee);
            c.discard();
        }
        check("all 33 new curses spawn at their stated grade, health and damage", wrong.isEmpty() && STATED.size() == 33, "wrong: " + wrong);

        // nothing takes more than 60% of anyone's health in a second
        var low = fake(level, "burst");
        float max = low.getMaxHealth();
        float a = FairFight.allow(low, 500, 1000), b = FairFight.allow(low, 500, 1010), c = FairFight.allow(low, 500, 1021);
        check("one second of curse hits can't take more than 60% of a player's health", Math.abs(a - max * 0.6f) < 0.01 && b == 0 && Math.abs(c - max * 0.6f) < 0.01,
                "500 damage at once -> " + a + " of " + max + ", again in the same second -> " + b + ", a second later -> " + c);

        // a boss never drags anyone over a drop
        check("a boss's pull is refused over a drop and allowed over floor", !BossArena.safePull(level, new Vec3(8.5, 201, 40.5), new Vec3(8.5, 201, 14.5))
                && BossArena.safePull(level, new Vec3(2.5, 201, 8.5), new Vec3(20.5, 201, 8.5)), "");

        copies(level);
        okiku(level);
        quirks(level);
        roaming(level);
        sites(level);
    }

    private static void copies(ServerLevel level) {
        NineTailedCourtesanEntity lady = curse(level, CurseType.NINE_TAILED_COURTESAN, 12.5, 8.5);
        var p = fake(level, "copies");
        var copies = List.copyOf(lady.split());
        boolean marked = copies.size() == 3 && copies.stream().allMatch(NineTailedCourtesanEntity::isCopy) && !lady.isCopy();
        var pig = spawn(level, net.minecraft.world.entity.EntityType.PIG, 12.5);
        float before = hp(pig), h = hp(lady);
        for (var e : copies) e.doHurtTarget(pig);
        boolean harmless = hp(pig) == before;
        for (var e : copies) e.hurt(level.damageSources().playerAttack(p), 1);
        check("her copies are marked, harmless, gone in one hit, and never cost her health", marked && harmless && copies.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved)
                && !lady.isRemoved() && hp(lady) == h, copies.size() + " copies");
        pig.discard();
        lady.discard();
    }

    private static void okiku(ServerLevel level) {
        OkikuEntity o = curse(level, CurseType.OKIKU, 12.5, 8.5);
        var p = fake(level, "okiku");
        for (int i = 0; i < 7; i++) o.countOn();
        int seven = o.count();
        o.hurt(level.damageSources().playerAttack(p), 1);
        int still = o.count();
        o.invulnerableTime = 0;
        o.hurt(JjkDamage.tag(JjkDamage.technique(p, p)), 5);
        check("any technique hit resets Okiku's count (a weak tap doesn't)", seven == 7 && still == 7 && o.count() == 0, seven + " -> " + still + " -> " + o.count());
        o.discard();
    }

    private static void quirks(ServerLevel level) {
        var p = fake(level, "quirks");
        p.moveTo(14.5, 201, 8.5, 0, 0);
        p.setOnGround(true);
        TenomeEntity t = curse(level, CurseType.TENOME, 8.5, 8.5);
        p.setSprinting(true);
        boolean loud = t.hears(p);
        p.setSprinting(false);
        p.setShiftKeyDown(true);
        check("Tenome hears a sprinting player and not a sneaking one", loud && !t.hears(p), "");
        p.setShiftKeyDown(false);
        t.discard();

        boolean cold = HasshakuSamaEntity.warded(p);
        level.setBlock(new BlockPos(16, 201, 8), Blocks.SOUL_LANTERN.defaultBlockState(), 3);
        check("a soul lantern keeps Hasshaku-sama away", !cold && HasshakuSamaEntity.warded(p), "");
        level.setBlock(new BlockPos(16, 201, 8), Blocks.AIR.defaultBlockState(), 3);
        HasshakuSamaEntity h = curse(level, CurseType.HASSHAKU_SAMA, 8.5, 8.5);
        h.mark(p);
        int nights = 1;
        for (int i = 0; i < 6; i++) {
            var again = HasshakuSamaEntity.nightfall(level, p);
            if (again != null) {
                nights++;
                again.discard();
            }
        }
        check("she comes on three nights and then stops", nights == 3, nights + " nights");
        h.discard();

        GakiEntity g = curse(level, CurseType.GAKI, 8.5, 8.5);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        p.getInventory().setItem(4, new ItemStack(Items.BREAD, 5));
        boolean ate = g.eat(p);
        check("a Gaki eats one piece of food and nothing else", ate && p.getInventory().getItem(4).getCount() == 4 && p.getInventory().getItem(0).getCount() == 3, "");
        g.discard();
        OvertimeSalarymanEntity s = curse(level, CurseType.OVERTIME_SALARYMAN, 8.5, 8.5);
        for (int i = 0; i < 50; i++) s.shuffle(p);
        check("the Salaryman rearranges a hotbar and never loses anything", p.getInventory().countItem(Items.BREAD) == 4 && p.getInventory().countItem(Items.DIAMOND) == 3, "");
        s.discard();
        KunekuneEntity k = curse(level, CurseType.KUNEKUNE, 14.5, 28.5);
        p.setYRot(0);
        p.setXRot(-2);
        p.setYHeadRot(0);
        boolean seen = k.watchedBy(p);
        for (int i = 0; i < 5; i++) k.stare(p, true);
        boolean early = p.hasEffect(com.jacob.jjk.registry.ModEffects.REVERSED);
        k.stare(p, false);
        for (int i = 0; i < 5; i++) k.stare(p, true);
        boolean lookedAway = !p.hasEffect(com.jacob.jjk.registry.ModEffects.REVERSED);
        k.stare(p, true);
        check("only 3 seconds of unbroken staring at the Kunekune reverses you", seen && !early && lookedAway && p.hasEffect(com.jacob.jjk.registry.ModEffects.REVERSED), "seen " + seen);
        p.removeAllEffects();
        k.discard();
    }

    private static void roaming(ServerLevel level) {
        var server = level.getServer();
        check("the Nether and the End each have two roaming bosses of their own; the Overworld can get them all, and the Cannoneer",
                WildBosses.of(Level.NETHER).size() == 2 && WildBosses.of(Level.END).size() == 2 && WildBosses.of(Level.OVERWORLD).size() == 5, "");
        var low = fake(level, "wild_low");
        var high = fake(level, "wild_high");
        high.moveTo(4.5, 201, 8.5, 0, 0);
        low.moveTo(4.5, 201, 8.5, 0, 0);
        AdditionsChecks.Sorcery_xp(high, com.jacob.jjk.sorcery.Grades.XP_REQUIRED[3]);
        boolean none = WildBosses.roll(level, List.of(low), level.random, 1) == null;
        CurseEntity came = null;
        for (int i = 0; i < 40 && came == null; i++) came = WildBosses.roll(level, List.of(high), level.random, 1);   // (the platform is small: big ones may not fit)
        check("a roaming boss comes for a Grade 1 player with no arena anywhere near, never for a Grade 4", none && came != null && came.curseType().isSpecial() && came.getTarget() == high
                && BossArena.natural(came), came == null ? "none came" : came.curseType().displayName + " at " + came.blockPosition());
        boolean second = WildBosses.roll(level, List.of(high), level.random, 1) == null;
        check("never a second one while the first is near", second, "");
        if (came != null) came.discard();

        ChunkPos here = high.chunkPosition();
        long day = level.getDayTime();
        level.setDayTime(14000);
        WildBosses.died(level, here, 499);
        CurseEntity soon = WildBosses.rise(level, List.of(high));
        WildBosses.died(level, here, 1);
        CurseEntity giant = null;
        for (int i = 0; i < 60 && giant == null; i++) giant = WildBosses.rise(level, List.of(high));
        check("a Gashadokuro rises where 500 mobs died, not at 499", soon == null && giant != null && giant.curseType() == CurseType.GASHADOKURO, "");
        if (giant != null) giant.discard();
        level.setDayTime(day);

        List<String> bad = new ArrayList<>();
        for (CurseType t : CurseType.values()) {
            var home = WildBosses.home(t);
            if (home == null) continue;
            ServerLevel there = server.getLevel(home);
            var target = Respawns.target(there, new BlockPos(2000, 70, 2000), t);
            if (target == null || target.type() != t || Respawns.target(home == Level.OVERWORLD ? server.getLevel(Level.NETHER) : level, new BlockPos(0, 200, 0), t) != null) bad.add(t.id);
        }
        check("each roaming boss's talisman works anywhere in its home dimension and nowhere else", bad.isEmpty(), "wrong: " + bad);
    }

    /** Every boss site can generate in the Nether and the End: find real spots, and build one of each. */
    private static void sites(ServerLevel level) {
        for (var dim : List.of(Level.NETHER, Level.END)) {
            ServerLevel sl = level.getServer().getLevel(dim);
            String pre = dim == Level.NETHER ? "nether_" : "end_";
            for (String kind : dim == Level.NETHER ? List.of("sanctum", "womb", "chapel", "gate", "cocoon", "pit", "detention", "platform")
                    : List.of("sanctum", "womb", "chapel", "gate", "pavilion", "parade", "colony", "warehouse")) {
                var s = sl.registryAccess().registryOrThrow(Registries.STRUCTURE).get(JJKMod.id(pre + kind));
                if (s == null) {
                    check("site " + pre + kind + " loads", false, "");
                    continue;
                }
                var gen = sl.getChunkSource().getGenerator();
                net.minecraft.world.level.levelgen.structure.StructureStart start = null;
                int fit = 0;
                for (int i = 0; i < 150; i++) {
                    var st = s.generate(sl.registryAccess(), gen, gen.getBiomeSource(), sl.getChunkSource().randomState(), sl.getStructureManager(), sl.getSeed(),
                            new ChunkPos(100 + (i % 15) * 9, 100 + (i / 15) * 9), 0, sl, h -> true);
                    if (!st.isValid()) continue;
                    fit++;
                    if (start == null) start = st;
                }
                String detail = fit + " of 150 random spots fit";
                boolean built = start != null;
                if (built && !kind.equals("womb")) {
                    var box = start.getBoundingBox();
                    var from = new ChunkPos(box.minX() >> 4, box.minZ() >> 4);
                    var to = new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4);
                    ChunkPos.rangeClosed(from, to).forEach(cp -> sl.getChunk(cp.x, cp.z));
                    Map<BlockPos, BlockState> was = new HashMap<>();
                    BlockPos.betweenClosedStream(box).forEach(b -> was.put(b.immutable(), sl.getBlockState(b)));
                    final var st = start;
                    ChunkPos.rangeClosed(from, to).forEach(cp -> st.placeInChunk(sl, sl.structureManager(), gen, sl.getRandom(),
                            new net.minecraft.world.level.levelgen.structure.BoundingBox(cp.getMinBlockX(), sl.getMinBuildHeight(), cp.getMinBlockZ(), cp.getMaxBlockX(), sl.getMaxBuildHeight(), cp.getMaxBlockZ()), cp));
                    int changed = 0;
                    boolean seal = false;
                    for (var e : was.entrySet()) {
                        var n = sl.getBlockState(e.getKey());
                        if (n != e.getValue()) changed++;
                        seal |= n.getBlock() instanceof com.jacob.jjk.world.CurseSealBlock;
                    }
                    built = changed > 200 && seal;
                    detail += ", built one at " + box.getCenter() + ": " + changed + " blocks, seal " + seal;
                }
                check("site " + pre + kind + " can generate", built, detail);
            }
        }
    }

    // ---------------------------------------------------------------- part two: live, over real ticks

    private static final TreeMap<Integer, List<Runnable>> PLAN = new TreeMap<>();
    private static int clock;

    static void at(int tick, Runnable r) {
        PLAN.computeIfAbsent(tick, k -> new ArrayList<>()).add(r);
    }

    /** One tick of the plan; true when it's finished. */
    static boolean live() {
        clock++;
        while (!PLAN.isEmpty() && PLAN.firstKey() <= clock) for (Runnable r : PLAN.pollFirstEntry().getValue()) {
            try {
                r.run();
            } catch (Exception e) {
                LOG.error("FAIL exception in the live checks", e);
                check("live checks ran without an exception", false, e.toString());
            }
        }
        return PLAN.isEmpty();
    }

    static ServerPlayer me;
    static CurseEntity foe;
    static float low;
    static boolean held;
    static int heldFor;

    static void plan(ServerLevel level) {
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());   // a stray Fly Head's bite would count as the move under test
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);   // the worst case: hits on players are half as big again
        level.getServer().tickRateManager().requestGameToSprint(20000);
        // a little base round the fight: if any move broke, placed or lit a block, this would show it
        for (int y = 201; y < 230; y++) for (int x = 0; x < 32; x++) for (int z = 0; z < 16; z++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        for (int z = 1; z < 15; z += 2) {
            level.setBlock(new BlockPos(26, 201, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            level.setBlock(new BlockPos(26, 202, z), Blocks.GLASS.defaultBlockState(), 3);
            level.setBlock(new BlockPos(5, 201, z), Blocks.WHITE_WOOL.defaultBlockState(), 3);
            level.setBlock(new BlockPos(5, 202, z), Blocks.TORCH.defaultBlockState(), 3);
        }
        Map<BlockPos, BlockState> base = new HashMap<>();
        BlockPos.betweenClosedStream(-4, 198, -4, 36, 230, 20).forEach(b -> base.put(b.immutable(), level.getBlockState(b)));

        me = player(level, "live_fighter");
        me.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        List<String> dud = new ArrayList<>(), stuck = new ArrayList<>(), escapes = new ArrayList<>(), landed = new ArrayList<>();
        int t = clock + 5;
        for (CurseType type : STATED.keySet()) {
            List<String> skills = new ArrayList<>();
            CurseEntity probe = (CurseEntity) ModEntities.CURSES.get(type).get().create(level);
            if (probe instanceof SkilledCurse s) skills.addAll(s.skillNames());
            skills.removeAll(List.of("emerge", "land", "cry"));
            for (String skill : skills) {
                boolean count = type == CurseType.OKIKU;
                boolean close = type == CurseType.TENOME || type == CurseType.NURE_ONNA || skill.equals("swallow");   // these only reach two or three blocks
                boolean leap = type == CurseType.GAKI || type == CurseType.HOLLOW_VILLAGER;   // its lunge hurts by carrying its bite to you, so the bite stays on
                at(t, () -> {
                    home(level);
                    foe = (CurseEntity) ModEntities.CURSES.get(type).get().create(level);
                    foe.moveTo(close ? 14.5 : 16.5, type == CurseType.SKY_RAY || type == CurseType.ROC_WINGED_CURSE || type == CurseType.SLEEPLESS ? 203 : 201, 8.5, 90, 0);
                    if (!leap) foe.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);   // only the move itself counts here
                    foe.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
                    level.addFreshEntity(foe);
                    foe.setTarget(me);
                    low = hp(me);
                    held = false;
                    heldFor = 0;
                });
                at(t + (leap ? 25 : 2), () -> {   // (a biter only starts biting once it stands on the ground)
                    foe.setTarget(me);
                    if (count) for (int i = 0; i < 9; i++) ((OkikuEntity) foe).countOn();
                    else ((SkilledCurse) foe).use(skill, me);
                });
                for (int i = 3; i < 100; i++) at(t + i, () -> {
                    low = Math.min(low, hp(me));
                    if (!Snares.held(me)) return;
                    held = true;
                    heldFor++;
                    if (heldFor == 30 || heldFor == 44 || heldFor == 58) Snares.beat(me, (heldFor - 30) / 14, 1);   // one player, three beats, nobody helping
                });
                at(t + 100, () -> {
                    boolean out = !Snares.held(me);
                    if (held) (out ? escapes : stuck).add(type.id + "." + skill + " " + heldFor + " ticks");
                    String what = type.id + "." + skill + (held ? " (held)" : " " + String.format("%.1f", 400 - low));
                    (low < 400 || held ? landed : dud).add(what);
                    foe.discard();
                });
                t += 104;
            }
        }
        t = ExpansionChecks.plan(level, t);
        at(t, () -> {
            LOG.info("TABLE new moves landed on a player standing still (damage out of 400 health, no armour): {}", landed);
            check("every new curse's every move lands on a player who stands still", dud.isEmpty(), "missed: " + dud);
            check("a player alone gets out of every hold with three beats", stuck.isEmpty() && escapes.size() >= 7, "escaped: " + escapes + ", stuck: " + stuck);
            int changed = 0;
            String first = "";
            for (var e : base.entrySet()) if (level.getBlockState(e.getKey()) != e.getValue()) {
                if (changed++ == 0) first = e.getKey() + " " + e.getValue() + " -> " + level.getBlockState(e.getKey());
            }
            check("no new curse changed a single block of the base they fought in", changed == 0, base.size() + " blocks checked, " + changed + " changed " + first);
        });
        t += 5;

        // the coffin, if you never answer: it ends by itself, and a healthy player lives
        at(t, () -> {
            home(level);
            me.getAttribute(Attributes.MAX_HEALTH).setBaseValue(41);   // a bare Grade 1
            me.setHealth(me.getMaxHealth());
            foe = curse(level, CurseType.POX_MOTHER, 14.5, 8.5);
            foe.setTarget(me);
            ((SkilledCurse) foe).use("coffin", me);
            held = Snares.held(me);
        });
        at(t + 230, () -> {
            check("the coffin opens by itself even if you never answer it, and a healthy Grade 1 lives", held && !Snares.held(me) && me.isAlive(), "health left " + hp(me) + "/" + me.getMaxHealth());
            foe.discard();
        });
        t += 235;

        mounts(level, t);
        t += 68;

        // a boss that came for someone doesn't wait on their grave
        at(t, () -> {
            home(level);
            foe = curse(level, CurseType.POX_MOTHER, 14.5, 8.5);
            foe.getPersistentData().putBoolean("jjk_visitor", true);
            me.setHealth(1);
            me.invulnerableTime = 0;
            me.hurt(JjkDamage.technique(foe, foe), 50);
        });
        at(t + 110, () -> {
            check("a visiting boss leaves after it kills the player it came for", !me.isAlive() && foe.isRemoved(), "player alive " + me.isAlive() + ", boss gone " + foe.isRemoved());
            foe.discard();
            leave(me);
        });
    }

    static void home(ServerLevel level) {
        me.stopRiding();
        Snares.release(me);
        clearGrace();
        me.removeAllEffects();
        me.clearFire();
        me.invulnerableTime = 0;
        me.teleportTo(12.5, 201, 8.5);
        me.setOnGround(true);
        me.setHealth(me.getMaxHealth());
        me.getInventory().clearContent();
        for (var e : level.getEntitiesOfClass(CurseEntity.class, me.getBoundingBox().inflate(60))) e.discard();
    }

    private static void clearGrace() {
        try {
            var f = Snares.class.getDeclaredField("GRACE");
            f.setAccessible(true);
            ((Map<?, ?>) f.get(null)).clear();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object field(Object of, String name) {
        try {
            var f = of.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(of);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Each mount: master up first, a friend on the free seat, steered by the client's own movement packets, and off again. */
    private static void mounts(ServerLevel level, int t) {
        List<String> bad = new ArrayList<>(), good = new ArrayList<>();
        ServerPlayer[] friend = new ServerPlayer[1];
        at(t, () -> friend[0] = player(level, "live_friend"));
        int i = 1;
        for (CurseType type : List.of(CurseType.PACK_OX, CurseType.SKY_RAY, CurseType.ROC_WINGED_CURSE, CurseType.RAINBOW_SERPENT, CurseType.CLOTH_WRAITH, CurseType.STORMWAKE_LEVIATHAN)) {
            at(t + i++ * 8, () -> {
                home(level);
                friend[0].teleportTo(13.5, 201, 8.5);
                CurseEntity m = curse(level, type, 15.5, 8.5);
                m.setNoAi(false);
                boolean stranger = m.canBeRiddenBy(me);   // wild: nobody may
                m.serve(me);
                boolean notFirst = m.canBeRiddenBy(friend[0]);
                boolean up = m.canBeRiddenBy(me) && me.startRiding(m);
                boolean two = m.canBeRiddenBy(friend[0]) && friend[0].startRiding(m);
                // steering: the rider's client sends where the mount went; the server must accept it as sent
                me.connection.handleAcceptTeleportPacket(new net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket((int) field(me.connection, "awaitingTeleport")));   // a real client answers a teleport at once
                me.connection.resetPosition();
                me.connection.tick();
                String why = "root " + (me.getRootVehicle() == m) + " driver " + (m.getControllingPassenger() == me) + " tracked " + (field(me.connection, "lastVehicle") == m)
                        + " teleport pending " + (field(me.connection, "awaitingPositionFromClient") != null) + " room " + level.noCollision(m, m.getBoundingBox().deflate(0.0625))
                        + " room ahead " + level.noCollision(m, m.getBoundingBox().move(0.5, 0, 0).deflate(0.0625)) + " alive " + me.isAlive();
                CurseEntity ghost = (CurseEntity) ModEntities.CURSES.get(type).get().create(level);
                double x = m.getX(), y = m.getY();
                for (int k = 1; k <= 6; k++) {
                    ghost.moveTo(x + k * 0.5, y, 8.5, -90, 0);
                    me.connection.handleMoveVehicle(new ServerboundMoveVehiclePacket(ghost));
                }
                double moved = m.getX() - x;
                me.stopRiding();
                boolean off = m.getPassengers().isEmpty();   // the driver's gone: nobody else keeps the curse
                boolean ok = !stranger && !notFirst && up && two == m.seats() > 1 && Math.abs(moved - 3) < 0.1 && off;
                (ok ? good : bad).add(type.id + " (seats " + m.seats() + ", moved " + String.format("%.2f", moved) + (ok ? "" : ", stranger " + stranger + " first " + notFirst + " up " + up + " two " + two + " off " + off + " " + why) + ")");
                m.discard();
            });
        }
        at(t + 63, () -> {
            check("each mount can be mounted, shared, steered without rubber-banding, and dismounted", bad.isEmpty() && good.size() == 6, "ok: " + good + ", wrong: " + bad);
            leave(friend[0]);
        });
    }

    private Phase7Checks() {}
}
