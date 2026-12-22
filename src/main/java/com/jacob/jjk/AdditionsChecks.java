package com.jacob.jjk;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseScaling;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.protect.JoinProtection;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * JJK Additions phase checks for CI: run the dedicated server with -Djjk.additionstest=true (gradle runChecks). It
 * logs one PASS/FAIL line per check, a final "ADDITIONS CHECKS DONE: n passed, m failed" line, then stops the server.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class AdditionsChecks {
    public static final boolean ENABLED = Boolean.getBoolean("jjk.additionstest");
    private static final Logger LOG = LoggerFactory.getLogger("JJK-Additions");
    private static int ticks, pass, fail;

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST, receiveCanceled = true)
    public static void onJoinSeen(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (ENABLED && event.isCanceled() && event.getEntity() instanceof CurseEntity) LOG.info("TABLE join of {} was cancelled", event.getEntity());
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!ENABLED) return;
        MinecraftServer server = event.getServer();
        if (++ticks == 1)   // load the test area well before the checks: the world's spawn (always loaded) is wherever the seed put it
            for (int cx = -3; cx <= 2; cx++)
                for (int cz = -2; cz <= 1; cz++) server.overworld().setChunkForced(cx, cz, true);
        if (ticks != 40) return;
        try {
            phase1(server.overworld());
            phase2(server.overworld());
            phase3(server.overworld());
            phase4(server.overworld());
            phase5(server.overworld());
            phase6(server.overworld());
        } catch (Exception e) {
            LOG.error("FAIL exception", e);
            fail++;
        }
        LOG.info("ADDITIONS CHECKS DONE: {} passed, {} failed", pass, fail);
        server.halt(false);
    }

    static void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        LOG.info("{} {} - {}", ok ? "PASS" : "FAIL", name, detail);
    }

    static <T extends Entity> T spawn(ServerLevel level, EntityType<T> type, double x) {
        T e = type.create(level);
        e.moveTo(x, 201, 0.5, 0, 0);
        if (e instanceof Mob m) m.setNoAi(true);
        if (!level.addFreshEntity(e)) LOG.info("TABLE spawn of {} refused (difficulty {}, uuid known {})", type.getDescriptionId(), level.getDifficulty(), level.getEntity(e.getUUID()) != null);
        return e;
    }

    static void phase1(ServerLevel level) {
        level.setChunkForced(0, 0, true);
        level.setChunkForced(1, 0, true);
        for (int x = 0; x < 32; x++) for (int z = 0; z < 16; z++) level.setBlock(new BlockPos(x, 200, z), Blocks.STONE.defaultBlockState(), 3);

        // XP table before and after
        LOG.info("TABLE grade XP before (Jacob): {}", Arrays.toString(Grades.BASE_XP_REQUIRED));
        LOG.info("TABLE grade XP after (x{}): {}", com.jacob.jjk.config.ServerConfig.GRADE_XP_MULT.get(), Arrays.toString(Grades.XP_REQUIRED));
        boolean tripled = true;
        for (int i = 0; i < Grades.XP_REQUIRED.length; i++) tripled &= Grades.XP_REQUIRED[i] == Grades.BASE_XP_REQUIRED[i] * 3;
        check("grade XP is 3x at every grade", tripled, Arrays.toString(Grades.XP_REQUIRED));
        check("kill XP multiplier defaults to 1.0", Grades.killXp(45) == 45, "Kuchisake-onna 45 -> " + Grades.killXp(45));

        // Every curse: final max health, and special grades at >= 1500 and full health on spawn
        double x = 1.5;
        for (CurseType t : CurseType.values()) {
            CurseEntity c = spawn(level, ModEntities.type(t), x);
            x += 1.5;
            double base = c.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
            LOG.info("TABLE {} ({}): base {} -> max {} (health {})", t.displayName, t.gradeName(), (int) base, (int) c.getMaxHealth(), (int) c.getHealth());
            if (t.isSpecial()) {
                check(t.displayName + " max health >= 1500 and full on spawn", c.getMaxHealth() >= 1500 && c.getHealth() == c.getMaxHealth(),
                        (int) c.getHealth() + "/" + (int) c.getMaxHealth());
            } else {
                check(t.displayName + " max health is 2x", Math.abs(c.getMaxHealth() - base * 2) < 0.01, (int) base + " -> " + (int) c.getMaxHealth());
            }
            if (t == CurseType.SUKUNA) check("Sukuna override 5000", c.getMaxHealth() == 5000f, "" + c.getMaxHealth());
            c.discard();
        }

        // Unload and reload three times: still exactly 2x, one modifier, wounds kept
        Entity c = spawn(level, ModEntities.type(CurseType.GLUTTON), 20.5);
        ((CurseEntity) c).setHealth(100f);
        for (int i = 1; i <= 3; i++) {
            CompoundTag tag = new CompoundTag();
            c.save(tag);
            c.discard();
            c = EntityType.create(tag, level).orElseThrow();
            c.setUUID(UUID.randomUUID());
            level.addFreshEntity(c);
            CurseEntity g = (CurseEntity) c;
            AttributeInstance hp = g.getAttribute(Attributes.MAX_HEALTH);
            long mods = hp.getModifiers().stream().filter(m -> m.id().equals(CurseScaling.HEALTH_ID)).count();
            check("Glutton reload " + i + ": exactly 2x, one modifier, health kept", g.getMaxHealth() == 320f && mods == 1 && g.getHealth() == 100f,
                    "max " + g.getMaxHealth() + ", modifiers " + mods + ", health " + g.getHealth());
        }
        c.discard();

        // One melee hit and one technique hit each deal 2x. The pig also takes JJK's own outsider resistance (a third of
        // a curse's hit), so compare the same hit at curseDamageMultiplier 1.0 and at 2.0.
        var mult = com.jacob.jjk.config.ServerConfig.CURSE_DAMAGE_MULT;
        double configured = mult.get();
        float[] melee = new float[2], tech = new float[2];
        for (int i = 0; i < 2; i++) {
            mult.set(i == 0 ? 1.0 : 2.0);
            CurseEntity glutton = spawn(level, ModEntities.type(CurseType.GLUTTON), 24.5);
            Pig pig = spawn(level, EntityType.PIG, 25.5);
            pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            pig.setHealth(1000);
            glutton.doHurtTarget(pig);
            melee[i] = 1000 - pig.getHealth();
            pig.invulnerableTime = 0;
            pig.setHealth(1000);
            pig.hurt(JjkDamage.technique(glutton, glutton), 5f);
            tech[i] = 1000 - pig.getHealth();
            glutton.discard();
            pig.discard();
        }
        mult.set(configured);
        check("curse melee deals 2x", melee[0] > 0 && Math.abs(melee[1] / melee[0] - 2f) < 0.01, "at 1.0: " + melee[0] + ", at 2.0: " + melee[1]);
        check("curse technique deals 2x", tech[0] > 0 && Math.abs(tech[1] / tech[0] - 2f) < 0.01, "at 1.0: " + tech[0] + ", at 2.0: " + tech[1]);
    }

    static final String[] VANILLA_CHESTS = {"ancient_city", "stronghold_corridor", "stronghold_library", "bastion_treasure", "end_city_treasure",
            "woodland_mansion", "trial_chambers/reward_ominous_rare", "desert_pyramid", "jungle_temple", "simple_dungeon", "nether_bridge", "buried_treasure",
            "shipwreck_treasure", "pillager_outpost"};
    static final String[] JJK_CHESTS = {"shrine_cache", "shrine_offering", "school_cache", "school_offering", "womb_cache", "womb_offering",
            "sanctum_cache", "sanctum_offering", "chapel_cache", "chapel_offering"};

    /** Rolls n chests cycling through the tables (seeded per chest, so before and after see the same tables' own rolls). */
    static java.util.TreeMap<String, Integer> roll(ServerLevel level, String ns, String[] tables, int n) {
        java.util.TreeMap<String, Integer> counts = new java.util.TreeMap<>();
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.ZERO)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        for (int i = 0; i < n; i++) {
            var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(ns, "chests/" + tables[i % tables.length]));
            for (net.minecraft.world.item.ItemStack s : level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params, 9000L + i)) {
                if (!s.is(com.jacob.jjk.tool.Quality.CURSED_OBJECTS)) continue;
                String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
                var q = s.get(com.jacob.jjk.tool.Quality.QUALITY.get());
                if (q != null) name += " [" + Grades.NAMES[q.grade()] + "]";
                else if (com.jacob.jjk.tool.Quality.gradeable(s)) name += " [UNGRADED]";
                counts.merge(name, s.getCount(), Integer::sum);
            }
        }
        return counts;
    }

    static int total(java.util.Map<String, Integer> m, String prefix) {
        return m.entrySet().stream().filter(e -> e.getKey().startsWith(prefix)).mapToInt(java.util.Map.Entry::getValue).sum();
    }

    static void phase2(ServerLevel level) {
        float ce = com.jacob.jjk.sorcery.Grades.maxEnergy(0, 1) - com.jacob.jjk.sorcery.Grades.maxEnergy(0, 0);
        check("each finger doubled: +2 HP, +1 melee, +40 CE, 40 XP",
                com.jacob.jjk.sorcery.Sorcery.fingerHealth() == 2 && com.jacob.jjk.sorcery.Sorcery.fingerDamage() == 1 && ce == 40
                        && com.jacob.jjk.config.ServerConfig.FINGER_XP.get() == 40,
                "hp " + com.jacob.jjk.sorcery.Sorcery.fingerHealth() + ", melee " + com.jacob.jjk.sorcery.Sorcery.fingerDamage() + ", ce " + ce);
        var cfg = com.jacob.jjk.config.ServerConfig.class;
        var rate = com.jacob.jjk.config.ServerConfig.CURSED_ITEM_RATE;
        var finger = com.jacob.jjk.config.ServerConfig.FINGER_OTHER_CHEST_RATE;
        double r0 = rate.get(), f0 = finger.get();
        // "before" = JJK's own rates (both cuts off)
        rate.set(1.0); finger.set(1.0);
        var vBefore = roll(level, "minecraft", VANILLA_CHESTS, 200);
        var jBefore = roll(level, "jjk", JJK_CHESTS, 200);
        var vBig0 = roll(level, "minecraft", VANILLA_CHESTS, 4000);
        rate.set(r0); finger.set(f0);
        var vAfter = roll(level, "minecraft", VANILLA_CHESTS, 200);
        var jAfter = roll(level, "jjk", JJK_CHESTS, 200);
        var vBig1 = roll(level, "minecraft", VANILLA_CHESTS, 4000);
        LOG.info("TABLE 200 vanilla chests BEFORE: {}", vBefore);
        LOG.info("TABLE 200 vanilla chests AFTER:  {}", vAfter);
        LOG.info("TABLE 200 JJK chests BEFORE: {}", jBefore);
        LOG.info("TABLE 200 JJK chests AFTER:  {}", jAfter);
        int fb = total(vBig0, "sukuna_finger"), fa = total(vBig1, "sukuna_finger");
        int tb = vBig0.values().stream().mapToInt(Integer::intValue).sum() - fb, ta = vBig1.values().stream().mapToInt(Integer::intValue).sum() - fa;
        check("vanilla-chest fingers cut to ~10% (4000 chests)", fb > 50 && Math.abs((double) fa / fb - f0) < 0.05, fb + " -> " + fa);
        check("vanilla-chest cursed tools cut to ~half (4000 chests)", tb > 50 && Math.abs((double) ta / tb - r0) < 0.12, tb + " -> " + ta);
        check("JJK-chest fingers unchanged (same seeds)", total(jBefore, "sukuna_finger") == total(jAfter, "sukuna_finger"),
                total(jBefore, "sukuna_finger") + " -> " + total(jAfter, "sukuna_finger"));
        int jtb = jBefore.values().stream().mapToInt(Integer::intValue).sum() - total(jBefore, "sukuna_finger");
        int jta = jAfter.values().stream().mapToInt(Integer::intValue).sum() - total(jAfter, "sukuna_finger");
        check("JJK-chest cursed tools cut", jta < jtb, jtb + " -> " + jta);
        boolean noneUngraded = vAfter.keySet().stream().noneMatch(k -> k.contains("UNGRADED")) && jAfter.keySet().stream().noneMatch(k -> k.contains("UNGRADED"));
        check("every cursed weapon from a chest carries a grade", noneUngraded, "");
        // grades come out of the weight tables: 2000 boss relics never roll below the boss minimum
        var r = level.getRandom();
        int[] boss = new int[5];
        for (int i = 0; i < 2000; i++) {
            var s = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get());
            com.jacob.jjk.tool.Quality.grade(s, com.jacob.jjk.config.ServerConfig.grades(com.jacob.jjk.config.ServerConfig.Q_BOSS), 2, r);
            boss[s.get(com.jacob.jjk.tool.Quality.QUALITY.get()).grade()]++;
        }
        check("boss relics never below Grade 2", boss[0] == 0 && boss[1] == 0, Arrays.toString(boss));
        // damage lands inside the grade's range
        var spear = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get());
        double base = spear.getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .modifiers().get(0).modifier().amount() + 1;
        com.jacob.jjk.tool.Quality.grade(spear, new double[]{1, 0, 0, 0, 0}, 0, r);
        double dmg = spear.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).modifiers().get(0).modifier().amount() + 1;
        check("a Grade 4 roll lands in 0.60-0.75 of the listed damage", dmg >= base * 0.6 - 0.001 && dmg <= base * 0.75 + 0.001,
                "listed " + base + " -> " + String.format("%.2f", dmg) + " (roll " + spear.get(com.jacob.jjk.tool.Quality.QUALITY.get()).roll() + ")");
        // crafted weapons: Grade 4 to Grade 1 at random, never Special
        int[] craft = new int[5];
        for (int i = 0; i < 2000; i++) {
            var s = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get());
            com.jacob.jjk.tool.Quality.grade(s, com.jacob.jjk.config.ServerConfig.grades(com.jacob.jjk.config.ServerConfig.Q_CRAFT), 0, r);
            craft[s.get(com.jacob.jjk.tool.Quality.QUALITY.get()).grade()]++;
        }
        check("crafted weapons roll Grade 4-1, never Special", craft[4] == 0 && craft[0] > 400 && craft[3] > 400, Arrays.toString(craft));
        var fake = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var held = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get());
        fake.getInventory().items.set(0, held);
        com.jacob.jjk.tool.Quality.gradeInventory(fake);
        check("an ungraded weapon in an inventory gets a crafted grade", held.has(com.jacob.jjk.tool.Quality.QUALITY.get()) && held.get(com.jacob.jjk.tool.Quality.QUALITY.get()).grade() < 4, String.valueOf(held.get(com.jacob.jjk.tool.Quality.QUALITY.get())));
        fake.getInventory().items.set(0, net.minecraft.world.item.ItemStack.EMPTY);
        var sp = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get());
        com.jacob.jjk.tool.Quality.grade(sp, new double[]{0, 0, 0, 0, 1}, 0, r);
        double sd = sp.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS).modifiers().get(0).modifier().amount() + 1;
        check("a Special Grade roll lands in 1.50-1.80 of the listed damage", sd >= base * 1.5 - 0.001 && sd <= base * 1.8 + 0.001, "listed " + base + " -> " + String.format("%.2f", sd));
        java.util.List<String> graded = new java.util.ArrayList<>();
        for (var h : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(com.jacob.jjk.tool.Quality.CURSED_OBJECTS))
            if (com.jacob.jjk.tool.Quality.gradeable(new net.minecraft.world.item.ItemStack(h))) graded.add(h.unwrapKey().get().location().getPath());
        LOG.info("TABLE weapons that get a grade: {}", graded);
    }

    static net.neoforged.neoforge.common.util.FakePlayer fake(ServerLevel level, String name) {
        var p = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), name));
        p.moveTo(10.5, 201, 8.5, 0, 0);
        return p;
    }

    static void phase3(ServerLevel level) {
        long now = level.getServer().getTickCount();
        var p = fake(level, "jp_loader");

        JoinProtection.login(p, now);
        check("protected right after login", JoinProtection.isProtected(p, now), "");
        JoinProtection.tick(p, now + 299);
        boolean at299 = JoinProtection.isProtected(p, now + 299);
        JoinProtection.tick(p, now + 300);
        check("a client that never says it loaded loses protection at 15 s", at299 && !JoinProtection.isProtected(p, now + 300),
                "14.95 s: " + at299 + ", 15 s: " + JoinProtection.isProtected(p, now + 300));
        JoinProtection.login(p, now);
        JoinProtection.loaded(p, now + 40);
        check("loaded at 2 s: protection ends 1 s later", JoinProtection.isProtected(p, now + 59) && !JoinProtection.isProtected(p, now + 60), "");
        JoinProtection.login(p, now);
        p.moveTo(12.0, 201, 8.5, 0, 0);
        JoinProtection.tick(p, now + 1);
        check("moving more than a block sideways ends it", !JoinProtection.isProtected(p, now + 1), "");
        p.moveTo(10.5, 201, 8.5, 0, 0);

        // A protected player deals nothing, directly or through a summon, and curses won't target them
        JoinProtection.login(p, now);
        Pig pig = spawn(level, EntityType.PIG, 12.5);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        pig.setHealth(1000);
        CurseEntity servant = spawn(level, ModEntities.type(CurseType.GLUTTON), 14.5);
        servant.serve(p);
        CurseEntity wild = spawn(level, ModEntities.type(CurseType.LURKER), 16.5);
        pig.hurt(level.damageSources().playerAttack(p), 5);
        pig.invulnerableTime = 0;
        pig.hurt(level.damageSources().mobAttack(servant), 5);
        pig.invulnerableTime = 0;
        float dealt = 1000 - pig.getHealth();
        wild.setTarget(p);
        boolean aggro = wild.getTarget() == p;
        check("a protected player deals 0 damage (hand and summon)", dealt == 0, "dealt " + dealt);
        check("a protected player draws no aggro", !aggro, "target " + wild.getTarget());
        check("a protected player takes no damage, but the void still hurts",
                JoinProtection.blocks(p, level.damageSources().mobAttack(wild)) && !JoinProtection.blocks(p, level.damageSources().fellOutOfWorld()), "");
        JoinProtection.end(p);
        pig.hurt(level.damageSources().playerAttack(p), 5);
        pig.invulnerableTime = 0;
        pig.hurt(level.damageSources().mobAttack(servant), 5);
        wild.setTarget(p);
        check("...and once it ends they deal damage and draw aggro again", pig.getHealth() < 1000 && wild.getTarget() == p,
                "dealt " + (1000 - pig.getHealth()) + ", target " + wild.getTarget());
        pig.discard();
        servant.discard();
        wild.discard();

        // Logging out mid-boss-fight: no protection on the rejoin
        var q = fake(level, "jp_relog");
        CurseEntity boss = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 18.5);
        boss.invulnerableTime = 0;
        boss.hurt(level.damageSources().playerAttack(q), 4);
        check("hitting a Special Grade combat-tags the player", JoinProtection.isTagged(q), "boss hp " + boss.getHealth() + "/" + boss.getMaxHealth());
        JoinProtection.logout(q);
        JoinProtection.login(q, now);
        check("logging out mid-boss-fight and rejoining gives no protection", !JoinProtection.isProtected(q, now), "");
        boss.discard();
        var r = fake(level, "jp_calm");
        JoinProtection.logout(r);
        JoinProtection.login(r, now);
        check("...while an untagged rejoin is protected", JoinProtection.isProtected(r, now), "");
        JoinProtection.end(r);

        // Sure-hit: on at 5 s and not before; skipped for a player still under join protection
        Pig victim = spawn(level, EntityType.PIG, 20.5);
        int delay = com.jacob.jjk.domain.Domains.sureHitTicks();
        check("domain sure-hit starts at 5 s and not before", delay == 100
                        && !com.jacob.jjk.domain.Domains.sureHitOn(delay - 1, victim) && com.jacob.jjk.domain.Domains.sureHitOn(delay, victim),
                "delay " + delay + " ticks");
        // a curse's domain (no mastery) lasts 25 s: JJK's 20 s plus the delay paid back
        CurseEntity caster = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 22.5);
        try {
            com.jacob.jjk.domain.Domains.expand(caster, com.jacob.jjk.domain.DomainType.values()[0], false);
            var made = com.jacob.jjk.domain.Domains.owned(caster);
            check("a domain lasts 25 s", made != null && made.duration == 500, made == null ? "no domain" : made.duration + " ticks");
        } catch (Exception e) {
            check("a domain lasts 25 s", false, e.toString());
        }
        caster.discard();
        victim.discard();
        JoinProtection.login(p, level.getServer().getTickCount());
        boolean skipped = !com.jacob.jjk.domain.Domains.sureHitOn(400, p);
        JoinProtection.end(p);
        check("a player who joins inside an active domain isn't hit until their protection ends",
                skipped && com.jacob.jjk.domain.Domains.sureHitOn(400, p), "");
    }

    static float hp(LivingEntity e) {
        return e.getHealth();
    }

    static void phase4(ServerLevel level) {
        long now = level.getGameTime();
        var arena = new net.minecraft.world.phys.AABB(16, 190, 0, 28, 215, 16);
        CurseEntity boss = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 22.5);
        check("a Special Grade gets a leash where it appears", com.jacob.jjk.curse.BossArena.natural(boss), "");
        com.jacob.jjk.curse.BossArena.setArena(boss, arena, boss.position());
        var p = fake(level, "arena_in");
        p.moveTo(24.5, 201, 8.5, 0, 0);
        var q = fake(level, "arena_out");
        q.moveTo(30.5, 201, 8.5, 0, 0);
        List<net.minecraft.server.level.ServerPlayer> players = List.of(p, q);

        // regen: never while a player is inside, nor for 30 s after the last hit or the last player inside; then 1% a second
        boss.setHealth(boss.getMaxHealth() / 2);
        boss.invulnerableTime = 0;
        boss.hurt(level.damageSources().playerAttack(p), 4);
        float h0 = hp(boss);
        com.jacob.jjk.curse.BossArena.tick(boss, now + 40 * 20, players);            // p still inside, long after the hit
        float hIn = hp(boss);
        com.jacob.jjk.curse.BossArena.tick(boss, now + 69 * 20, List.of(q));         // p left at 40 s: 29 s later
        float h29 = hp(boss);
        com.jacob.jjk.curse.BossArena.tick(boss, now + 70 * 20, List.of(q));         // 30 s later
        float h30 = hp(boss);
        check("no regen while a player is inside the arena, or for 30 s after; then 1% a second", hIn == h0 && h29 == h0
                        && Math.abs(h30 - h0 - boss.getMaxHealth() * 0.01f) < 0.01f,
                h0 + " -> inside at 40 s: " + hIn + " -> 29 s after leaving: " + h29 + " -> 30 s: " + h30);

        // an iron golem's hits don't hold it in combat
        CurseEntity b2 = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 18.5);
        com.jacob.jjk.curse.BossArena.setArena(b2, arena, b2.position());
        b2.setHealth(b2.getMaxHealth() / 2);
        var golem = spawn(level, EntityType.IRON_GOLEM, 19.5);
        b2.invulnerableTime = 0;
        b2.hurt(level.damageSources().mobAttack(golem), 6);
        float g0 = hp(b2);
        com.jacob.jjk.curse.BossArena.tick(b2, level.getGameTime(), List.of());   // nobody inside: only the golem
        check("an iron golem fighting the boss does not stop regen", !com.jacob.jjk.curse.BossArena.inCombat(b2, level.getGameTime()) && hp(b2) > g0,
                g0 + " -> " + hp(b2));
        golem.discard();
        b2.discard();

        // arrows from outside the box do nothing; from inside they land
        var arrow = EntityType.ARROW.create(level);
        arrow.setOwner(q);
        boss.invulnerableTime = 0;
        float a0 = hp(boss);
        boss.hurt(level.damageSources().arrow(arrow, q), 8);
        float outside = a0 - hp(boss);
        arrow.setOwner(p);
        boss.invulnerableTime = 0;
        float a1 = hp(boss);
        boss.hurt(level.damageSources().arrow(arrow, p), 8);
        float inside = a1 - hp(boss);
        check("arrows from outside the arena do 0 (from inside they hit)", outside == 0 && inside > 0, "outside " + outside + ", inside " + inside);
        check("damage from outside doesn't make you a participant", !com.jacob.jjk.sorcery.JjkDamage.dealt(boss).containsKey(q.getUUID()), "");

        // hazards
        float z0 = hp(boss);
        for (var src : List.of(level.damageSources().lava(), level.damageSources().inWall(), level.damageSources().fall(), level.damageSources().drown(),
                level.damageSources().cactus(), level.damageSources().onFire())) {
            boss.invulnerableTime = 0;
            boss.hurt(src, 10);
        }
        check("lava, suffocation, fall, drowning, cactus and fire do nothing to a Special Grade", hp(boss) == z0, z0 + " -> " + hp(boss));
        var boat = EntityType.BOAT.create(level);
        boat.moveTo(22.5, 201, 12.5);
        level.addFreshEntity(boat);
        boss.startRiding(boat, true);
        check("a Special Grade can't be put in a boat", boss.getVehicle() == null, "");
        boat.discard();
        check("Special Grades have high knockback resistance", boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.8,
                "" + boss.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));

        // knocked out of its arena: it comes back
        boss.teleportTo(30.5, 201, 4.5);
        com.jacob.jjk.curse.BossArena.tick(boss, level.getGameTime(), players);
        check("a boss knocked out of its arena returns", com.jacob.jjk.curse.BossArena.inside(boss, boss.position()), "at " + boss.blockPosition());

        // a player up a 3-block pillar it can't reach gets pulled down after 6 s
        for (int y = 201; y <= 203; y++) level.setBlock(new BlockPos(26, y, 8), Blocks.STONE.defaultBlockState(), 3);
        p.moveTo(26.5, 204, 8.5, 0, 0);
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        boss.setTarget(null);
        long t0 = level.getGameTime() + 1000;
        com.jacob.jjk.curse.BossArena.tick(boss, t0 - 20, players);   // picks its target (the player on the pillar)
        com.jacob.jjk.curse.BossArena.tick(boss, t0, players);
        boolean early = p.getDeltaMovement().lengthSqr() > 0;
        com.jacob.jjk.curse.BossArena.tick(boss, t0 + 6 * 20, players);
        var v = p.getDeltaMovement();
        check("a 3-block pillar gives no free damage: after 6 s the boss pulls its target in", !early && v.x < 0 && v.y > 0, "pull " + v);
        for (int y = 201; y <= 203; y++) level.setBlock(new BlockPos(26, y, 8), Blocks.AIR.defaultBlockState(), 3);
        boss.discard();

        // two players fight a curse: both get its XP, and both get a trophy from a boss
        var sa = fake(level, "share_a");
        var sb = fake(level, "share_b");
        var old = com.jacob.jjk.curse.BossRewards.testPlayers;
        com.jacob.jjk.curse.BossRewards.testPlayers = id -> id.equals(sa.getUUID()) ? sa : id.equals(sb.getUUID()) ? sb : null;
        for (CurseType t : new CurseType[]{CurseType.TSUCHIGUMO, CurseType.FINGER_BEARER}) {
            CurseEntity c = spawn(level, ModEntities.type(t), 22.5);
            int xa = com.jacob.jjk.sorcery.Sorcery.data(sa).xp, xb = com.jacob.jjk.sorcery.Sorcery.data(sb).xp;
            c.invulnerableTime = 0;
            c.hurt(JjkDamage.tag(JjkDamage.technique(sa, sa)), c.getMaxHealth() * 0.4f);
            for (int i = 0; i < 20 && c.isAlive(); i++) {
                c.invulnerableTime = 0;
                c.hurt(JjkDamage.tag(JjkDamage.technique(sb, sb)), c.getMaxHealth());
            }
            int ga = com.jacob.jjk.sorcery.Sorcery.data(sa).xp - xa, gb = com.jacob.jjk.sorcery.Sorcery.data(sb).xp - xb;
            check("two players exorcise a " + t.displayName + ": both get its XP", !c.isAlive() && ga > 0 && ga == gb, "helper +" + ga + ", killer +" + gb);
            c.discard();
        }
        int ta = 0, tb = 0;
        for (var stack : sa.getInventory().items) if (stack.is(com.jacob.jjk.curse.BossRewards.BEARERS_SHACKLE.get())) ta++;
        for (var stack : sb.getInventory().items) if (stack.is(com.jacob.jjk.curse.BossRewards.BEARERS_SHACKLE.get())) tb++;
        check("...and each of them gets their own boss trophy", ta == 1 && tb == 1, "helper " + ta + ", killer " + tb);
        com.jacob.jjk.curse.BossRewards.testPlayers = old;

        // each Special Grade gives its signature reward once per participant
        java.util.List<String> got = new java.util.ArrayList<>();
        boolean once = true;
        for (CurseType t : CurseType.values()) {
            if (!com.jacob.jjk.curse.BossRewards.isBoss(t) || t == CurseType.KENJAKU) continue;   // (Kenjaku gives a Choice every kill: checked in phase 6)
            var fighter = fake(level, "reward_" + t.id);
            CurseEntity b = spawn(level, ModEntities.type(t), 22.5);
            com.jacob.jjk.curse.BossRewards.reward(t, b, fighter);
            com.jacob.jjk.curse.BossRewards.reward(t, b, fighter);
            int trophies = 0;
            for (var stack : fighter.getInventory().items)
                if (stack.getItem() instanceof com.jacob.jjk.curse.BossRewards.Trophy) trophies += stack.getCount();
            once &= trophies == 1;
            got.add(t.displayName + "=" + trophies);
            b.discard();
        }
        check("each Special Grade's signature reward drops once per participant (two kills each)", once, got.toString());
    }

    static int frags(net.minecraft.world.entity.player.Player p) {
        int n = 0;
        for (var st : p.getInventory().items) if (st.is(com.jacob.jjk.world.Respawns.SEAL_FRAGMENT.get())) n += st.getCount();
        return n;
    }

    static void phase5(ServerLevel level) {
        var arena = new net.minecraft.world.phys.AABB(16, 190, 0, 28, 215, 16);
        var t = new com.jacob.jjk.world.Respawns.Target(CurseType.FINGER_BEARER, arena, "check:" + UUID.randomUUID(), true);
        var p = fake(level, "respawner");
        p.moveTo(22.5, 201, 8.5, 0, 0);
        var key = com.jacob.jjk.world.Respawns.remnant(CurseType.CINDER_DISASTER);
        key.setCount(3);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(com.jacob.jjk.world.Respawns.SEAL_FRAGMENT.get(), 10));

        CurseEntity alive = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 22.5);
        String why = com.jacob.jjk.world.Respawns.respawn(level, p, key, t, false);
        check("the key is not used up while the boss is alive", why != null && key.getCount() == 3 && frags(p) == 10,
                why + " [alive=" + alive.isAlive() + " removed=" + alive.getRemovalReason() + " at " + alive.blockPosition() + " found="
                        + level.getEntitiesOfClass(CurseEntity.class, arena, c -> true).size() + " byId=" + (level.getEntity(alive.getUUID()) != null) + "]");
        alive.discard();

        var own = com.jacob.jjk.world.Respawns.remnant(CurseType.FINGER_BEARER);
        why = com.jacob.jjk.world.Respawns.respawn(level, p, own, t, false);
        check("a boss's own remnant can't call it back", why != null && own.getCount() == 1 && frags(p) == 10, why);

        var diff = level.getDifficulty();
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL, true);
        why = com.jacob.jjk.world.Respawns.respawn(level, p, key, t, false);
        level.getServer().setDifficulty(diff, true);
        check("refused on Peaceful, nothing used up", why != null && key.getCount() == 3 && frags(p) == 10, why);

        why = com.jacob.jjk.world.Respawns.respawn(level, p, key, t, false);
        var back = level.getEntitiesOfClass(CurseEntity.class, arena, c -> c.curseType() == CurseType.FINGER_BEARER && c.isAlive());
        int first = 10 - frags(p);
        check("the boss comes back, with its arena", why == null && back.size() == 1 && !com.jacob.jjk.curse.BossArena.natural(back.get(0)), why + ", found " + back.size());
        CurseEntity sealed = spawn(level, ModEntities.type(CurseType.FINGER_BEARER), 18.5);
        int fromSeal = 0, fromRemnant = 0;
        for (int i = 0; i < 2000; i++) {
            if (com.jacob.jjk.world.Respawns.bearerFinger(sealed, level.random)) fromSeal++;
            if (!back.isEmpty() && com.jacob.jjk.world.Respawns.bearerFinger(back.get(0), level.random)) fromRemnant++;
        }
        check("a called-back Finger Bearer drops a finger about 10% of the time, a sealed one always", fromSeal == 2000 && fromRemnant > 130 && fromRemnant < 270,
                "sealed " + fromSeal + "/2000, called back " + fromRemnant + "/2000");
        sealed.discard();
        var fighter = fake(level, "respawn_fighter");
        for (CurseEntity b : back) {
            com.jacob.jjk.curse.BossRewards.reward(CurseType.FINGER_BEARER, b, fighter);
            b.discard();
        }
        why = com.jacob.jjk.world.Respawns.respawn(level, p, key, t, false);
        int second = 10 - first - frags(p);
        check("the second call-back costs double", why == null && first == 1 && second == 2 && key.getCount() == 1, "first " + first + ", second " + second + (why == null ? "" : " - " + why));
        back = level.getEntitiesOfClass(CurseEntity.class, arena, c -> c.curseType() == CurseType.FINGER_BEARER && c.isAlive());
        for (CurseEntity b : back) {
            com.jacob.jjk.curse.BossRewards.reward(CurseType.FINGER_BEARER, b, fighter);
            b.discard();
        }
        int trophies = 0, remnants = 0;
        for (var st : fighter.getInventory().items) {
            if (st.is(com.jacob.jjk.curse.BossRewards.BEARERS_SHACKLE.get())) trophies += st.getCount();
            if (st.is(com.jacob.jjk.world.Respawns.REMNANT.get())) remnants += st.getCount();
        }
        check("a repeat kill of a called-back boss gives no second signature reward", trophies == 1 && remnants == 2, "trophies " + trophies + ", remnants " + remnants);
        check("Sukuna costs the most (4, then 8...)",
                com.jacob.jjk.world.Respawns.cost(level.getServer(), new com.jacob.jjk.world.Respawns.Target(CurseType.SUKUNA, arena, "check:sk" + UUID.randomUUID(), false)) == 4, "");

        var home = new java.util.HashSet<CurseType>();
        for (var k : com.jacob.jjk.world.SiteKind.values()) for (int v = 0; v < 4; v++) home.add(com.jacob.jjk.world.Respawns.bossOf(k, v));
        home.add(CurseType.SUKUNA);   // (where he last fell)
        var lost = java.util.Arrays.stream(CurseType.values()).filter(c -> c.isSpecial() && !home.contains(c)).toList();
        check("every Special Grade has a place it can be called back", lost.isEmpty(), "missing: " + lost);

        var altar = new net.minecraft.core.BlockPos(22, 201, 5);
        var was = level.getBlockState(altar);
        level.setBlock(altar, com.jacob.jjk.sukuna.AltarEvents.ALTAR.get().defaultBlockState(), 3);
        var priest = fake(level, "altar");
        java.util.function.ToIntFunction<net.minecraft.world.item.ItemStack> offer = s -> {
            priest.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
            level.getBlockState(altar).useItemOn(s, level, priest, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(altar), net.minecraft.core.Direction.UP, altar, false));
            return level.getBlockState(altar).getValue(com.jacob.jjk.sukuna.FingerAltarBlock.FINGERS);
        };
        int fingerStep = offer.applyAsInt(new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.SUKUNA_FINGER.get(), 5));
        var few = com.jacob.jjk.sukuna.FingerAltarBlock.offering(0);
        few.shrink(1);
        int fewStep = offer.applyAsInt(few);
        for (int i = 0; i < 4; i++) offer.applyAsInt(com.jacob.jjk.sukuna.FingerAltarBlock.offering(i));
        int ownStep = offer.applyAsInt(com.jacob.jjk.world.Respawns.remnant(CurseType.SUKUNA));
        check("Sukuna's altar refuses fingers, too few materials and his own remnant", fingerStep == 0 && fewStep == 0 && few.getCount() == 15 && ownStep == 4,
                "after fingers " + fingerStep + ", after 15 chitin " + fewStep + ", after his own remnant " + ownStep);
        offer.applyAsInt(com.jacob.jjk.world.Respawns.remnant(CurseType.CINDER_DISASTER));
        check("the altar's offerings (chitin, sinew, bone, cores, another boss's remnant) start the ritual",
                level.getBlockState(altar).getValue(com.jacob.jjk.sukuna.FingerAltarBlock.BURNING) && priest.getMainHandItem().isEmpty(), "");
        level.setBlock(altar, was, 3);   // (broken mid-ritual: nothing comes)

        CurseEntity lured = spawn(level, ModEntities.type(CurseType.GLUTTON), 20.5);
        lured.getPersistentData().putBoolean("jjk_lured", true);
        check("curses brought back by a Curse Lure give 50% XP", com.jacob.jjk.world.Respawns.xp(lured, 20) == 10 && com.jacob.jjk.world.Respawns.xp(p, 20) == 20, "");
        lured.discard();
    }

    static List<CurseEntity> copiesOf(ServerLevel level, Entity k) {
        return level.getEntitiesOfClass(CurseEntity.class, new net.minecraft.world.phys.AABB(k.blockPosition()).inflate(64),
                c -> c.isAlive() && com.jacob.jjk.curse.Kenjaku.stored(c) && k.getUUID().equals(c.getPersistentData().getUUID(com.jacob.jjk.curse.Kenjaku.STORED_TAG)));
    }

    static com.jacob.jjk.curse.KenjakuEntity kenjaku(ServerLevel level, double x, net.minecraft.world.phys.AABB arena) {
        com.jacob.jjk.curse.KenjakuEntity k = spawn(level, ModEntities.type(CurseType.KENJAKU), x);
        com.jacob.jjk.curse.BossArena.setArena(k, arena, k.position());
        return k;
    }

    static void phase6(ServerLevel level) {
        var arena = new net.minecraft.world.phys.AABB(-40, 190, -20, 40, 215, 20);
        var p = fake(level, "kenjaku_fighter");
        p.moveTo(30.5, 201, 0.5, 0, 0);
        List<net.minecraft.server.level.ServerPlayer> players = List.of(p);

        // health and reward: second only to Sukuna
        var k = kenjaku(level, 0.5, arena);
        CurseEntity sukuna = spawn(level, ModEntities.type(CurseType.SUKUNA), -10.5);
        check("Kenjaku has 4200 health, Sukuna more", k.getMaxHealth() == 4200 && sukuna.getMaxHealth() > k.getMaxHealth(), k.getMaxHealth() + " vs Sukuna " + sukuna.getMaxHealth());
        sukuna.discard();
        var dk = new com.jacob.jjk.sorcery.SorcererData();
        dk.bossesBeaten.add(CurseType.KENJAKU.id);
        var ds = new com.jacob.jjk.sorcery.SorcererData();
        ds.bossesBeaten.add(CurseType.SUKUNA.id);
        int hk = com.jacob.jjk.curse.BossRewards.bonusHealth(dk), hs = com.jacob.jjk.curse.BossRewards.bonusHealth(ds);
        int ek = com.jacob.jjk.curse.BossRewards.bonusEnergy(dk), es = com.jacob.jjk.curse.BossRewards.bonusEnergy(ds);
        check("Sukuna's reward stays higher (boon health and energy, kill XP)", hk > 0 && hk < hs && ek < es && CurseType.KENJAKU.xp < CurseType.SUKUNA.xp,
                "Kenjaku +" + hk + " hp +" + ek + " ce " + CurseType.KENJAKU.xp + " xp; Sukuna +" + hs + " hp +" + es + " ce " + CurseType.SUKUNA.xp + " xp");
        check("calling Kenjaku back costs the top rate", com.jacob.jjk.world.Respawns.cost(level.getServer(),
                new com.jacob.jjk.world.Respawns.Target(CurseType.KENJAKU, arena, "check:kj" + UUID.randomUUID(), true)) == 4, "");

        // disguised: no damage at all; anything but a player's hit leaves him be, a player's hit or a player close by reveals him
        float h0 = hp(k);
        k.invulnerableTime = 0;
        k.hurt(level.damageSources().magic(), 50);
        boolean stillHidden = k.disguised();
        k.invulnerableTime = 0;
        k.hurt(level.damageSources().playerAttack(p), 50);
        check("he can't be damaged before the reveal", hp(k) == h0 && stillHidden, h0 + " -> " + hp(k));
        check("a player's hit reveals him", !k.disguised(), "");
        var k2 = kenjaku(level, -30.5, arena);
        k2.nearReveal(players);   // p is 61 blocks off
        boolean far = k2.disguised();
        p.moveTo(-26.5, 201, 0.5, 0, 0);
        k2.nearReveal(players);
        check("a player within 6 blocks reveals him (not from far off)", far && !k2.disguised(), "");
        k2.discard();
        p.moveTo(30.5, 201, 0.5, 0, 0);

        // releases: never more than 2 out, never the same twice running
        long t0 = (level.getGameTime() / 20 + 1) * 20;
        int max = 0, released = 0;
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        List<CurseType> order = new java.util.ArrayList<>();
        for (long t = t0; t < t0 + 120 * 20; t++) {
            k.tickFight(level, t, players);
            var out = copiesOf(level, k);
            for (CurseEntity c : out) if (seen.add(c.getUUID())) { released++; order.add(c.curseType()); }
            max = Math.max(max, out.size());
            p.setHealth(p.getMaxHealth());
        }
        boolean repeats = false;
        for (int i = 1; i < order.size(); i++) if (order.get(i) == order.get(i - 1)) repeats = true;
        check("never more than 2 stored disasters out at once", released >= 2 && max <= 2, "released " + released + ", most at once " + max + " " + order);
        check("never the same disaster twice in a row", !repeats, order.toString());

        // a copy: half the real boss's health, no signature reward, half XP
        var copy = copiesOf(level, k).get(0);
        CurseEntity real = spawn(level, ModEntities.type(copy.curseType()), -20.5);
        check("a stored copy has 50% of the real boss's health", Math.abs(copy.getMaxHealth() - real.getMaxHealth() * 0.5f) < 0.5f, copy.getMaxHealth() + " vs " + real.getMaxHealth());
        real.discard();
        check("a stored copy gives half XP", com.jacob.jjk.world.Respawns.xp(copy, 100) == 50, "");
        int remnants0 = 0;
        for (var st : p.getInventory().items) if (st.is(com.jacob.jjk.world.Respawns.REMNANT.get())) remnants0 += st.getCount();
        copy.invulnerableTime = 0;
        copy.hurt(level.damageSources().playerAttack(p), 1_000_000);
        int remnants1 = 0, hearts = 0;
        for (var st : p.getInventory().items) {
            if (st.is(com.jacob.jjk.world.Respawns.REMNANT.get())) remnants1 += st.getCount();
            if (com.jacob.jjk.curse.BossRewards.trophies().contains(st.getItem())) hearts++;
        }
        check("killing a stored copy gives no signature reward (no trophy, no remnant)", !copy.isAlive() && remnants1 == remnants0 && hearts == 0, "dead " + !copy.isAlive() + ", remnants " + remnants0 + " -> " + remnants1 + ", trophies " + hearts);

        // killing them the moment they appear doesn't speed him up: 20 s between releases
        List<Long> at = new java.util.ArrayList<>();
        long t1 = (t0 + 120 * 20) / 20 * 20 + 20;
        for (long t = t1; t < t1 + 90 * 20; t++) {
            k.tickFight(level, t, players);
            for (CurseEntity c : copiesOf(level, k)) {
                if (seen.add(c.getUUID())) at.add(t);
                c.discard();
            }
            p.setHealth(p.getMaxHealth());
        }
        long gap = Long.MAX_VALUE;
        for (int i = 1; i < at.size(); i++) gap = Math.min(gap, at.get(i) - at.get(i - 1));
        check("killing them quickly does not beat the 20 s cooldown", at.size() >= 3 && gap >= 400, at.size() + " releases, shortest gap " + gap + " ticks");

        // Gravity and Maximum: Uzumaki
        p.moveTo(4.5, 201, 0.5, 0, 0);
        int pinned = k.gravity(level, players);
        check("Gravity pins a player in range to the ground", pinned >= 1 && p.getDeltaMovement().y < -1 && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "pinned " + pinned + ", dy " + p.getDeltaMovement().y);
        p.setHealth(p.getMaxHealth());
        for (long t = t1 + 90 * 20; copiesOf(level, k).size() < 2 && t < t1 + 200 * 20; t++) k.tickFight(level, t, players);
        int n = k.uzumakiStart(level);
        check("Uzumaki swallows his copies and hits harder for each", n == 2 && copiesOf(level, k).isEmpty() && k.uzumakiDamage() == 5 + 2 * 8, "swallowed " + n + ", damage " + k.uzumakiDamage());

        // summons vanish when he dies, and when he resets (and he disguises again)
        for (long t = t1 + 300 * 20; copiesOf(level, k).isEmpty() && t < t1 + 400 * 20; t++) k.tickFight(level, t, players);
        int before = copiesOf(level, k).size();
        long tr = (t1 + 400 * 20) / 20 * 20;
        for (long t = tr; t <= tr + 8 * 20; t += 20) k.tickFight(level, t, List.of());
        check("with nobody in his arena he resets: copies gone, disguised again", before >= 1 && copiesOf(level, k).isEmpty() && k.disguised(), "copies before " + before);
        k.reveal(p);
        for (long t = tr + 400; copiesOf(level, k).isEmpty() && t < tr + 400 + 60 * 20; t++) k.tickFight(level, t, players);
        int before2 = copiesOf(level, k).size();
        k.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
        check("his copies vanish when he dies", before2 >= 1 && !k.isAlive() && copiesOf(level, k).isEmpty(), "copies before " + before2);
        k.discard();

        // Kenjaku's Choice: every kill, each fighter, three domains (never your own); picking one swaps your domain and uses it up
        var chooser = fake(level, "kenjaku_chooser");
        var cd = com.jacob.jjk.sorcery.Sorcery.data(chooser);
        cd.innate = com.jacob.jjk.sorcery.Innate.LIMITLESS;
        cd.domainChoice = "";
        var kc = kenjaku(level, 12.5, arena);
        com.jacob.jjk.curse.BossRewards.testRewards = true;
        com.jacob.jjk.curse.BossRewards.reward(CurseType.KENJAKU, kc, chooser);
        com.jacob.jjk.curse.BossRewards.reward(CurseType.KENJAKU, kc, chooser);
        com.jacob.jjk.curse.BossRewards.testRewards = false;
        kc.discard();
        List<net.minecraft.world.item.ItemStack> choices = new java.util.ArrayList<>();
        for (var st : chooser.getInventory().items) if (st.is(com.jacob.jjk.curse.KenjakusChoice.ITEM.get())) choices.add(st);
        var first = choices.isEmpty() ? List.<String>of() : choices.get(0).get(com.jacob.jjk.curse.KenjakusChoice.CHOICES.get());
        check("each Kenjaku kill gives a Choice of three different domains, never your own", choices.size() == 2 && first.size() == 3
                && new java.util.HashSet<>(first).size() == 3 && !first.contains("INFINITE_VOID"), choices.size() + " choices, first " + first);
        String pickId = first.isEmpty() ? "" : first.get(0);
        String why = com.jacob.jjk.curse.KenjakusChoice.pick(chooser, pickId);
        int left = 0;
        for (var st : chooser.getInventory().items) if (st.is(com.jacob.jjk.curse.KenjakusChoice.ITEM.get())) left++;
        check("picking one makes it your domain and uses that Choice up", why == null && com.jacob.jjk.domain.DomainType.of(cd) == com.jacob.jjk.domain.DomainType.byName(pickId) && left == 1,
                (why == null ? "" : why + " ") + "domain " + com.jacob.jjk.domain.DomainType.of(cd) + ", choices left " + left);
        check("a domain that isn't on any Choice you carry can't be picked", com.jacob.jjk.curse.KenjakusChoice.pick(chooser, "NOT_A_DOMAIN") != null
                && com.jacob.jjk.curse.KenjakusChoice.pick(fake(level, "kenjaku_nochoice"), pickId) != null, "");
        cd.domainChoice = "";

        // the night hunt: Grade 2+, only one Kenjaku at a time, leaves after sunrise once calm for 5 minutes
        Sorcery_xp(p, 100000);
        var other = kenjaku(level, -35.5, arena);
        var none = com.jacob.jjk.curse.Kenjaku.hunt(level, players, level.random, 1.0);
        check("no hunt (or takeover) while another Kenjaku is alive", none == null && com.jacob.jjk.curse.Kenjaku.takeover(level, players, level.random, 1.0) == null, "");
        other.discard();
        var low = fake(level, "kenjaku_grade4");
        check("Grade 3 and 4 players are never hunted", com.jacob.jjk.curse.Kenjaku.hunt(level, List.of(low), level.random, 1.0) == null, "");
        var hunter = com.jacob.jjk.curse.Kenjaku.hunt(level, players, level.random, 1.0);
        check("a Grade 2+ player can be hunted at night: he comes revealed, after them", hunter != null && !hunter.disguised() && hunter.hunter && hunter.getTarget() == p,
                "spawned " + (hunter != null) + ", alive count " + com.jacob.jjk.curse.Kenjaku.aliveCount(level.getServer()) + ", grade " + com.jacob.jjk.sorcery.Sorcery.data(p).grade()
                        + (hunter == null ? "" : ", disguised " + hunter.disguised() + ", target " + hunter.getTarget()));
        if (hunter != null) {
            long day = level.getDayTime();
            level.setDayTime(1000);
            hunter.setTarget(null);
            hunter.setNoAi(true);
            long th = (level.getGameTime() / 20 + 1) * 20;
            for (long t = th; t <= th + 4 * 60 * 20; t += 20) hunter.tickFight(level, t, List.of());
            boolean stayed = hunter.isAlive() && !hunter.isRemoved();
            for (long t = th + 4 * 60 * 20; t <= th + 5 * 60 * 20 + 40; t += 20) hunter.tickFight(level, t, List.of());
            check("after sunrise he leaves once he's gone 5 real minutes without a fight", stayed && hunter.isRemoved(), "after 4 min: " + stayed + ", after 5: removed " + hunter.isRemoved());
            level.setDayTime(day);
            hunter.discard();
        }

        // the Sealed Gate exists
        check("the Sealed Gate's structure and template load", level.getServer().getStructureManager().get(JJKMod.id("gate")).isPresent()
                && level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).containsKey(JJKMod.id("cursed_gate")), "");
    }

    static void Sorcery_xp(net.minecraft.world.entity.player.Player p, int xp) {
        com.jacob.jjk.sorcery.Sorcery.data(p).xp = xp;
    }

    private AdditionsChecks() {}
}
