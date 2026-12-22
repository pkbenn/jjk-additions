package com.jacob.jjk;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseScaling;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.JjkDamage;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!ENABLED || ++ticks != 40) return;
        MinecraftServer server = event.getServer();
        try {
            phase1(server.overworld());
            phase2(server.overworld());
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
        level.addFreshEntity(e);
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

    private AdditionsChecks() {}
}
