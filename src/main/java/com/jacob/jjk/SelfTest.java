package com.jacob.jjk;

import com.jacob.jjk.network.QtePayload;
import com.jacob.jjk.curse.*;
import com.jacob.jjk.sorcery.HeavenlyBody;
import com.jacob.jjk.sorcery.Restriction;
import net.minecraft.world.effect.MobEffects;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.PurpleScale;
import com.jacob.jjk.sorcery.Qte;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Technique;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Development-only test run, enabled with -Djjk.selftest=true and started with "/jjk selftest".
 * Drives a fake player through every technique and logs PASS/FAIL lines.
 */
public final class SelfTest {
    private static final Logger LOG = LoggerFactory.getLogger("JJK-SelfTest");
    public static final boolean ENABLED = Boolean.getBoolean("jjk.selftest");

    private static ServerLevel level;
    private static FakePlayer player;
    private static net.minecraft.world.entity.monster.Husk openNear, openFar, infHusk;
    private static com.jacob.jjk.shadows.MahoragaEntity infMaho;
    private static FakePlayer infCaster;

    private static com.jacob.jjk.domain.DomainType it() {
        return com.jacob.jjk.domain.DomainType.INFINITE_VOID;
    }
    private static int tick = -1;
    private static Zombie redTarget, fistTarget;
    private static Pig blueTarget;
    private static float fistHealthAfterHit;
    private static int pass, fail;

    private static final boolean STRESS = Boolean.getBoolean("jjk.stress");
    private static long lastNanos, castWall;
    private static double maxMs, sumMs;
    private static int samples, worstAt;

    /** Fires a full 10-second (mountain level) Hollow Purple down into real terrain and measures server tick times. */
    private static void stress() {
        long now = System.nanoTime();
        if (tick == 205 && false) {
            for (int cx = -3; cx <= 3; cx++) for (int cz = -2; cz <= 14; cz++) level.setChunkForced(cx, cz, true);
            return;
        }
        if (tick < 546) return;
        if (tick == 546) {
            player.moveTo(0.5, 140, 0.5, 0f, 30f); // aim down into the ground
            Sorcery.erasedBlocks = 0;
            castWall = System.nanoTime();
            Sorcery.castPurple(player, 200);
            lastNanos = now;
            return;
        }
        double ms = Sorcery.purpleNanos / 1e6;
        lastNanos = now;
        if (ms > maxMs) worstAt = tick - 546;
        maxMs = Math.max(maxMs, ms);
        sumMs += ms;
        samples++;
        if (tick == 546 + 260) {
            LOG.info("STRESS mountain Purple: Purple's own cost per tick avg {} ms, worst {} ms over {} ticks; {} blocks erased",
                    String.format("%.1f", sumMs / samples), String.format("%.1f", maxMs) + " (tick " + worstAt + " after the cast)", samples, Sorcery.erasedBlocks);
            LOG.info("STRESS wall time for those 260 ticks: {} s (13.0 s = no lag)", String.format("%.1f", (System.nanoTime() - castWall) / 1e9));
            LOG.info("SELFTEST DONE: {} passed, {} failed", pass, fail);
            tick = -1;
        }
    }

    public static void start(ServerLevel lvl) {
        level = lvl;
        tick = 0;
        pass = fail = 0;
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) pass++; else fail++;
        LOG.info("{} {} - {}", ok ? "PASS" : "FAIL", name, detail);
    }

    private static boolean testAreaLoaded() {
        for (int cx = -1; cx <= 1; cx++)
            for (int cz = -1; cz <= 3; cz++)
                if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx, cz))) return false;
        return true;
    }

    private static void platform() {
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 40; z++) {
            level.setBlock(new BlockPos(x, 199, z), Blocks.STONE.defaultBlockState(), 3);
            for (int y = 200; y <= 206; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private static <T extends net.minecraft.world.entity.Mob> T spawn(EntityType<T> type, double z) {
        T e = type.create(level);
        e.moveTo(0.5, 200, z, 0, 0);
        e.setNoAi(true);
        level.addFreshEntity(e);
        return e;
    }

    /** Called every server tick. */
    public static void tick() {
        if (tick < 0) return;
        if (tick == 1 && !testAreaLoaded()) return;   // wait for the test area's entities to load (fresh worlds take a moment)
        try {
            step();
        } catch (Exception ex) {
            LOG.error("FAIL exception at tick " + tick, ex);
            fail++;
            tick = 9999;
        }
        if (tick >= 0) tick++;
        if (tick > 3250 && !STRESS) {
            LOG.info("SELFTEST DONE: {} passed, {} failed", pass, fail);
            tick = -1;
        }
        if (STRESS && tick >= 465) stress();
    }

    private static void step() {
        if (player != null && (tick < 830 || (tick > 2780 && tick < 2830))) Sorcery.tickPlayer(player);
        SorcererData d = player == null ? null : Sorcery.data(player);
        switch (tick) {
            case 0 -> {
                // keep the test area loaded and ticking whatever the world's spawn point is
                for (int cx = -1; cx <= 1; cx++) for (int cz = -1; cz <= 3; cz++) level.setChunkForced(cx, cz, true);
                if (STRESS) for (int cx = -3; cx <= 3; cx++) for (int cz = -2; cz <= 14; cz++) level.setChunkForced(cx, cz, true);
                platform();
                player = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000c0de"), "jjk_tester"));
                player.moveTo(0.5, 200, 0.5, 0f, 0f); // yaw 0 = facing +Z
                player.setYHeadRot(0f);
                d = Sorcery.data(player);
                d.xp = 0; d.fingers = 0; d.sixEyes = false;

                check("grade starts at Grade 4", d.grade() == 0, "grade=" + d.grade());
                check("Blue locked at Grade 4", d.grade() < Technique.BLUE.minGrade, "");
                Sorcery.addXp(player, d, Grades.XP_REQUIRED[Grades.SPECIAL]);
                check("enough XP -> Special Grade", d.grade() == Grades.SPECIAL, "grade=" + Grades.NAMES[d.grade()]);
                check("Six Eyes awakens at Special Grade", d.sixEyes, "sixEyes=" + d.sixEyes);

                float hpBefore = player.getMaxHealth();
                Sorcery.eatFinger(player, d);
                check("eating a finger counts", d.fingers == 1, "fingers=" + d.fingers);
                check("finger raises max health", player.getMaxHealth() > hpBefore, hpBefore + " -> " + player.getMaxHealth());
                check("energy full after finger", d.energy == d.maxEnergy(), d.energy + "/" + d.maxEnergy());
                d.takeoverTicks = 0; // in case the random takeover fired

                // Loot modifiers: fingers are rare in early chests (4%) and likelier in the dangerous late ones (12%)
                int hits = fingerHits(level, "chests/simple_dungeon"), deep = fingerHits(level, "chests/stronghold_corridor");
                check("fingers are rare in dungeon chests", hits >= 5 && hits <= 32, hits + "/400 chests");
                check("fingers are likelier in stronghold chests", deep >= 25 && deep <= 75, deep + "/400 chests");
                check("Hollow Purple: instant = house size", Math.abs(PurpleScale.radius(0) - 3.5f) < 0.01f, "radius " + PurpleScale.radius(0));
                check("Hollow Purple: 10s = mountain size", Math.abs(PurpleScale.radius(200) - 30f) < 0.01f && PurpleScale.range(30f) >= 220f,
                        "radius " + PurpleScale.radius(200) + ", range " + PurpleScale.range(30f));
            }
            case 5 -> {
                redTarget = spawn(EntityType.ZOMBIE, 7.5);
                redFar = spawn(EntityType.ZOMBIE, 30.5);
            }
            case 10 -> {
                d.energy = d.maxEnergy();
                float before = redTarget.getHealth();
                Sorcery.tryUse(player, Technique.RED.ordinal());
                check("Red waits for its QTE", d.qteTechnique == Technique.RED.ordinal() && d.energy == d.maxEnergy(), "qte=" + d.qteTechnique);
                Qte.onClient(player, Technique.RED.ordinal(), QtePayload.RESULT, 1);
                check("Red costs energy (halved by Six Eyes)", d.maxEnergy() - d.energy == Technique.RED.cost / 2f, "spent " + (d.maxEnergy() - d.energy));
                check("Red damages target", !redTarget.isAlive() || redTarget.getHealth() < before, before + " -> " + redTarget.getHealth());
                check("Red launches target forward", redTarget.getDeltaMovement().z > 1.0, "vel=" + redTarget.getDeltaMovement());
                check("Red reaches 30 blocks out", redFar.getHealth() < redFar.getMaxHealth(), "far zombie hp " + redFar.getHealth());
                redFar.discard();
                check("Red goes on cooldown", d.cooldowns[Technique.RED.ordinal()] > 0, "cd=" + d.cooldowns[Technique.RED.ordinal()]);
                float e = d.energy;
                Sorcery.tryUse(player, Technique.RED.ordinal());
                check("Red blocked during cooldown", d.energy == e, "");
                redTarget.discard();
            }
            case 12 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, Technique.BLUE.ordinal());
                Qte.onClient(player, Technique.BLUE.ordinal(), QtePayload.RESULT, 0);
                check("failed QTE fizzles (half cost, short cooldown, no Blue)", d.maxEnergy() - d.energy == Technique.BLUE.cost / 4f
                        && d.cooldowns[Technique.BLUE.ordinal()] == 40 && d.qteTechnique == -1, "spent " + (d.maxEnergy() - d.energy));
                d.cooldowns[Technique.BLUE.ordinal()] = 0;
            }
            case 15 -> {
                blueTarget = spawn(EntityType.PIG, 24.5);
                blueTarget.setNoAi(false);
            }
            case 16 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, Technique.BLUE.ordinal()); // Blue point lands 30 blocks ahead (~z=30.5)
                Qte.onClient(player, Technique.BLUE.ordinal(), QtePayload.RESULT, 1);
            }
            case 50 -> {
                double z = blueTarget.getZ();
                check("Blue reaches 30 blocks out and pulls entities toward its center", Math.abs(z - 30.5) < 2.5, "pig z: 24.5 -> " + String.format("%.2f", z));
                blueTarget.discard();
            }
            case 80 -> {
                for (int y = 199; y <= 204; y++) for (int x = -3; x <= 3; x++)
                    level.setBlock(new BlockPos(x, y, 15), Blocks.STONE.defaultBlockState(), 3);
                fistTarget = spawn(EntityType.ZOMBIE, 25.5); // behind the wall
            }
            case 81 -> {
                d.energy = d.maxEnergy();
                d.cooldowns[Technique.HOLLOW_PURPLE.ordinal()] = 0;
                Sorcery.tryUse(player, Technique.HOLLOW_PURPLE.ordinal());
                Qte.onClient(player, Technique.HOLLOW_PURPLE.ordinal(), QtePayload.STAGE, 1);
                Qte.onClient(player, Technique.HOLLOW_PURPLE.ordinal(), QtePayload.STAGE, 2);
                Qte.onClient(player, Technique.HOLLOW_PURPLE.ordinal(), QtePayload.STAGE, 3);
                check("Hollow Purple charges after its QTE stages", d.charging, "charging=" + d.charging);
            }
            case 87 -> {
                int charged = d.chargeTicks;
                Qte.onClient(player, Technique.HOLLOW_PURPLE.ordinal(), QtePayload.RELEASE, 0);
                check("Hollow Purple fires on release", d.cooldowns[Technique.HOLLOW_PURPLE.ordinal()] > 0 && !d.charging, "charged " + charged + " ticks");
            }
            case 140 -> {
                boolean hole = level.getBlockState(new BlockPos(0, 201, 15)).isAir();
                check("Hollow Purple erases blocks", hole, "wall at (0,201,15) is " + level.getBlockState(new BlockPos(0, 201, 15)));
                check("Hollow Purple kills/damages through the path", !fistTarget.isAlive() || fistTarget.getHealth() < 20, "zombie hp=" + fistTarget.getHealth());
                fistTarget.discard();
                fistTarget = spawn(EntityType.ZOMBIE, 2.0);
            }
            case 145 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, Technique.DIVERGENT_FIST.ordinal());
                check("Divergent Fist charges", d.fistCharged, "");
                fistTarget.invulnerableTime = 0;
                LOG.info("fist pre-attack: hp={} alive={} onFire={} charged={} strength={}", fistTarget.getHealth(), fistTarget.isAlive(), fistTarget.isOnFire(), d.fistCharged, player.getAttackStrengthScale(0.5f));
                player.attack(fistTarget);
                LOG.info("fist post-attack: hp={} charged={}", fistTarget.getHealth(), d.fistCharged);
                fistHealthAfterHit = fistTarget.getHealth();
                check("Divergent Fist hit adds damage", 20 - fistHealthAfterHit >= 5 || !fistTarget.isAlive(), "zombie hp=" + fistHealthAfterHit);
                check("charge consumed by hit", !d.fistCharged, "");
            }
            case 158 -> {
                check("delayed second impact lands", !fistTarget.isAlive() || fistTarget.getHealth() < fistHealthAfterHit,
                        fistHealthAfterHit + " -> " + fistTarget.getHealth());
                fistTarget.discard();
                {   // the weapon underneath isn't grade-scaled any more, only the cursed energy is
                    var dummy = EntityType.ZOMBIE.create(level);
                    int g = d.grade();
                    float ce = (Sorcery.FIST_BONUS + g * Sorcery.FIST_BONUS_PER_GRADE) * Grades.pve(g);
                    d.fistCharged = true;
                    float got = Sorcery.onFistHit(player, d, dummy, 8);
                    check("Divergent Fist: an 8-damage weapon + grade-scaled cursed energy (weapon not multiplied)",
                            Math.abs(got - (8 + ce)) < 0.01f || Math.abs(got - (8 + ce * 2.5f)) < 0.01f, "got " + got + ", expected " + (8 + ce));
                    d.fistCharged = false;
                }
            }
            case 159 -> {
                Zombie z = spawn(EntityType.ZOMBIE, 3.0);
                int xp = d.xp;
                z.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 1000);
                check("killing a curse gives XP", d.xp > xp, xp + " -> " + d.xp);
                d.energy = 0;
            }
            case 170 -> {
                check("cursed energy regenerates", d.energy > 0, "energy after 25 ticks=" + String.format("%.1f", d.energy));
                Sorcery.startTakeover(player, d);
                Zombie z = spawn(EntityType.ZOMBIE, 2.5);
                fistTarget = z;
            }
            case 172 -> {
                float e = d.energy;
                Sorcery.tryUse(player, Technique.DIVERGENT_FIST.ordinal());
                check("techniques blocked during Sukuna takeover", !d.fistCharged && d.energy == e, "");
            }
            case 195 -> {
                check("Sukuna's Dismantle hits nearby mobs", !fistTarget.isAlive() || fistTarget.getHealth() < 20, "zombie hp=" + fistTarget.getHealth());
                fistTarget.discard();
            }
            case 220 -> {
                d.takeoverTicks = 0;
                arena();
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-20, 190, -10, 20, 215, 64))) e.discard();
                for (CurseType t : CurseType.values()) {
                    var e = (CurseEntity) ModEntities.type(t).create(level);
                    e.moveTo(-10 + 10 * (t.ordinal() % 3), 200, 6 + 10 * (t.ordinal() / 3), 0, 0);
                    e.setNoAi(true);
                    level.addFreshEntity(e);
                    curses.add(e);
                }
                check("all " + CurseType.values().length + " curses spawn", curses.size() == CurseType.values().length && curses.stream().allMatch(e -> e.isAlive()),
                        curses.stream().map(e -> e.curseType().displayName + "=" + (int) e.getMaxHealth() + "hp").toList().toString());
            }
            case 222 -> {
                CurseEntity lurker = curse(CurseType.LURKER);
                lurker.invulnerableTime = 0;
                lurker.hurt(level.damageSources().generic(), 10);
                float afterMundane = lurker.getHealth();
                lurker.invulnerableTime = 0;
                lurker.hurt(com.jacob.jjk.sorcery.JjkDamage.tagMelee(level.damageSources().playerAttack(player)), 10);
                float afterCursed = lurker.getHealth();
                check("curses shrug off damage without cursed energy", Math.abs((lurker.getMaxHealth() - afterMundane) - 3.5f) < 0.01f, "generic 10 -> " + (lurker.getMaxHealth() - afterMundane));
                check("a sorcerer's attack hurts curses fully", Math.abs((afterMundane - afterCursed) - 10f) < 0.6f, "player 10 -> " + (afterMundane - afterCursed));
            }
            case 224 -> {
                int xp = d.xp;
                int tally = d.exorcised.getOrDefault("fly_head", 0);
                curse(CurseType.FLY_HEAD).hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 1000);
                check("exorcising a Fly Head gives 3 XP", d.xp - xp == 3, xp + " -> " + d.xp);
                check("exorcisms are tallied by curse type", d.exorcised.getOrDefault("fly_head", 0) == tally + 1, "fly_head=" + d.exorcised.get("fly_head"));
                int xp2 = d.xp;
                curse(CurseType.KUCHISAKE_ONNA).hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 1000);
                check("exorcising Kuchisake-onna gives 45 XP", d.xp - xp2 == 45, xp2 + " -> " + d.xp);
                int xp3 = d.xp;
                curse(CurseType.CINDER_DISASTER).hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 100000);
                check("exorcising a special-grade disaster gives 220 XP", d.xp - xp3 == 220, xp3 + " -> " + d.xp);
            }
            case 226 -> {
                CurseEntity fb = curse(CurseType.FINGER_BEARER);
                fb.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 10000);
                long fingers = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, fb.getBoundingBox().inflate(4),
                        it -> it.getItem().is(ModItems.SUKUNA_FINGER.get())).size();
                check("Finger Bearer always drops Sukuna's Finger", fingers >= 1, fingers + " finger(s)");
            }
            case 245 -> {
                check("exorcised curses dissolve instead of leaving a body", !curse(CurseType.FLY_HEAD).isAddedToLevel() || curse(CurseType.FLY_HEAD).isRemoved(), "");
                for (var e : curses) e.discard();
                curses.clear();
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(-20, 190, -10, 20, 215, 64))) e.discard();
                // From here on the fake player stays out of the curses' way so they target what the tests give them.
                player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
                player.teleportTo(0, 230, -40);
                // Glutton slam and Finger Bearer beam (with AI)
                var glutton = add(CurseType.GLUTTON, 9, 4, 0, false);
                slamVictim = pig(9, 6.5);
                glutton.setTarget(slamVictim);
                var fb = add(CurseType.FINGER_BEARER, 9, 40, 180, false);
                beamVictim = pig(9, 28);
                fb.setTarget(beamVictim);
                // Gnawing Grub burrow (AI)
                grub = (GnawingGrubEntity) add(CurseType.GNAWING_GRUB, -12, 2, 0, false);
                grubVictim = pig(-5, 2);
                grub.setTarget(grubVictim);
                grub.startBurrow();
                // Weeping Doll wail
                var doll = (WeepingDollEntity) add(CurseType.WEEPING_DOLL, -12, 10, 0, true);
                dollVictim = pig(-9.5, 10);
                doll.wail();
                // Hundred-Eye gaze
                var eye = (HundredEyeEntity) add(CurseType.HUNDRED_EYE, -12, 18, 0, true);
                eyeVictim = pig(-4, 18);
                eye.gaze(eyeVictim);
                // Teke Teke dash (AI)
                teke = (TekeTekeEntity) add(CurseType.TEKE_TEKE, -13, 26, 0, false);
                tekeVictim = pig(-5, 26);
                teke.setTarget(tekeVictim);
                teke.startDash();
                // Rokurokubi neck lash: reaches 5 blocks, not 9
                var roku = (RokurokubiEntity) add(CurseType.ROKUROKUBI, -12, 34, 0, true);
                rokuNear = pig(-7, 34);
                rokuFar = pig(-3, 34);
                roku.lashHit(rokuNear);
                roku.lashHit(rokuFar);
                // Tsuchigumo web
                var spider = (TsuchigumoEntity) add(CurseType.TSUCHIGUMO, -12, 42, 0, true);
                webVictim = pig(-5, 42);
                spider.shootWeb(webVictim);
                webPos = webVictim.blockPosition();
                // Cinder Disaster eruption
                var cinder = (CinderDisasterEntity) add(CurseType.CINDER_DISASTER, -13, 50, 0, true);
                cinderVictim = pig(-4, 50);
                cinder.erupt(cinderVictim);
                // Grove Disaster roots and spores
                var grove = (GroveDisasterEntity) add(CurseType.GROVE_DISASTER, -13, 58, 0, true);
                rootVictim = pig(-4, 58);
                grove.rootLine(rootVictim);
                sporeVictim = pig(5, 58);
                grove.sporeBloom(sporeVictim);
                // Tide Disaster fish swarm and surge
                var tide = (TideDisasterEntity) add(CurseType.TIDE_DISASTER, 2, 18, 0, true);
                swarmVictim = pig(11, 18);
                tide.fishSwarm(swarmVictim);
                surgeVictim = pig(5, 18);
                surgeStart = surgeVictim.position();
                tide.surge();
                // Flesh Disaster blade arc, transfiguration, regeneration
                flesh = (FleshDisasterEntity) add(CurseType.FLESH_DISASTER, 11, 47, 0, true);
                slashFront = pig(11, 50);
                slashBehind = pig(11, 44);
                flesh.slash();
                pig(15, 47);
                int lurkersBefore = level.getEntitiesOfClass(LurkerEntity.class, flesh.getBoundingBox().inflate(14)).size();
                int made = flesh.transfigure(level);
                int lurkersAfter = level.getEntitiesOfClass(LurkerEntity.class, flesh.getBoundingBox().inflate(14)).size();
                check("Flesh Disaster warps creatures into Lurkers", made == 2 && lurkersAfter - lurkersBefore == 2, made + " made");
                flesh.setNoAi(false);
                flesh.setHealth(100);
                check("Doll's wail slows and weakens", dollVictim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && dollVictim.hasEffect(MobEffects.WEAKNESS), "");
                check("Hundred-Eye's gaze hurts and marks", eyeVictim.hasEffect(MobEffects.GLOWING) && (eyeVictim.getHealth() < 10 || !eyeVictim.isAlive()), "pig hp=" + eyeVictim.getHealth());
                check("Rokurokubi's neck lash reaches 5 blocks but not 9", rokuNear.getHealth() < 10 && rokuFar.getHealth() == 10, rokuNear.getHealth() + " / " + rokuFar.getHealth());
                check("Tsuchigumo's web slows and spins a cobweb", webVictim.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && level.getBlockState(webPos).is(Blocks.COBWEB), "");
                check("Tide Disaster's surge hurts and throws back", surgeVictim.getHealth() < 10 || !surgeVictim.isAlive(), "pig hp=" + surgeVictim.getHealth());
                check("Flesh Disaster's blade hits in front, not behind", (slashFront.getHealth() < 10 || !slashFront.isAlive()) && slashBehind.getHealth() == 10,
                        slashFront.getHealth() + " / " + slashBehind.getHealth());
                check("Grove Disaster's spores leave a poison cloud", !level.getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class, sporeVictim.getBoundingBox().inflate(3)).isEmpty(), "");
            }
            case 253 -> check("Teke Teke lunges", teke.isDashing() || tekeVictim.getHealth() < 10, "");
            case 285 -> {
                check("Gnawing Grub burrows and bursts up under its prey", grub.distanceTo(grubVictim) < 2.5 && grubVictim.getHealth() < 10 && !grub.isInvisible(),
                        "dist=" + String.format("%.1f", grub.distanceTo(grubVictim)) + " pig hp=" + grubVictim.getHealth());
                check("Teke Teke's lunge hits", !tekeVictim.isRemoved() && tekeVictim.getHealth() < 10, "pig hp=" + tekeVictim.getHealth());
                check("Cinder Disaster's eruption burns what's above it", !cinderVictim.isAlive() || cinderVictim.getHealth() < 10, "pig hp=" + cinderVictim.getHealth());
                check("Grove Disaster's root line hits at range", !rootVictim.isAlive() || rootVictim.getHealth() < 10, "pig hp=" + rootVictim.getHealth());
                check("Tide Disaster's fish swarm chases down its target", !swarmVictim.isAlive() || swarmVictim.getHealth() < 10, "pig hp=" + swarmVictim.getHealth());
            }
            case 340 -> check("Tsuchigumo's web melts away after a few seconds", !level.getBlockState(webPos).is(Blocks.COBWEB), "");
            case 360 -> check("Flesh Disaster regenerates when left alone", flesh.getHealth() > 110, "hp 100 -> " + flesh.getHealth());
            case 420 -> {
                check("Glutton's ground slam hurts what's near it", !slamVictim.isAlive() || slamVictim.getHealth() < 10, "pig hp=" + slamVictim.getHealth());
                check("Finger Bearer's beam hits from range", !beamVictim.isAlive() || beamVictim.getHealth() < 10, "pig hp=" + beamVictim.getHealth());
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-20, 190, -10, 20, 215, 64))) e.discard();
            }
            case 430 -> {
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                player.moveTo(0.5, 200, 6.5, 0, 0);
                HeavenlyBody.grant(player, d, Restriction.PHYSICAL);
                check("Heavenly Restriction (body) has no cursed energy", d.maxEnergy() == 0 && d.energy == 0, "max=" + d.maxEnergy());
                double dmg = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                double spd = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                check("the restricted body is far stronger and faster", dmg >= 11 && spd > 0.1 * 1.25, String.format("damage %.1f, speed %.3f", dmg, spd));
                d.cooldowns[1] = 0;
                Sorcery.tryUse(player, 1);
                check("technique keys become physical arts (Crushing Blow)", d.blowCharged && d.qteTechnique == -1, "");
                var pigA = pig(0.5, 9);
                float out = HeavenlyBody.onMeleeHit(player, d, pig(0.5, 4), 4);
                check("Crushing Blow hits 2.5x as hard", out == 10f && !d.blowCharged, "4 -> " + out);
                double z0 = player.getZ();
                var dest = HeavenlyBody.flashStep(player, d); // (the fake test player ignores teleports, so check where it would land)
                check("Flash Step dashes forward and cuts through what's in the way", dest.z - z0 >= 5 && (pigA.getHealth() < 10 || !pigA.isAlive()),
                        String.format("dash %.1f blocks, pig hp %.0f", dest.z - z0, pigA.getHealth()));
                player.moveTo(dest.x, dest.y, dest.z, 0, 0);
                var far = add(CurseType.LURKER, 0.5, player.getZ() + 14, 180, true);
                var near = add(CurseType.LURKER, player.getX(), player.getZ() + 1, 180, true);
                var mid = add(CurseType.LURKER, player.getX() + 3, player.getZ() + 1, 180, true);
                check("curses only sense a body without cursed energy when it's right next to them",
                        !HeavenlyBody.visibleToCurse(far, player) && !HeavenlyBody.visibleToCurse(mid, player) && HeavenlyBody.visibleToCurse(near, player), "");
                mid.discard();
                var pigB = pig(player.getX() + 2, player.getZ());
                var under = BlockPos.containing(player.getX(), player.getY() - 0.5, player.getZ());
                HeavenlyBody.leapSlam(player, d);
                check("Leap Strike leaves a crater", level.getBlockState(under).isAir(), "");
                check("Leap Strike's landing slams everything around", pigB.getHealth() < 10 || !pigB.isAlive(), "pig hp=" + pigB.getHealth());
                double base = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                HeavenlyBody.setUnshackled(player, true);
                double fast = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                HeavenlyBody.setUnshackled(player, false);
                check("Unshackled is 2.5x faster", Math.abs(fast / base - 2.5) < 0.01, String.format("%.3f -> %.3f", base, fast));
                float normalMax = Grades.maxEnergy(d.grade(), d.fingers);
                double hpBefore = player.getMaxHealth();
                HeavenlyBody.grant(player, d, Restriction.CURSED);
                check("Heavenly Restriction (cursed energy) trades body for a huge reserve", d.maxEnergy() == normalMax * 2.5f && player.getMaxHealth() < hpBefore,
                        "energy " + d.maxEnergy() + ", max hp " + hpBefore + " -> " + player.getMaxHealth());
                HeavenlyBody.grant(player, d, Restriction.NONE);
                far.discard();
                near.discard();
            }
            case 440 -> {
                // Cursed tools
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                player.moveTo(0.5, 200, 30.5, 0, 0);
                HeavenlyBody.grant(player, d, Restriction.PHYSICAL);
                var lurk = add(CurseType.LURKER, 0.5, 32, 180, true);
                player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
                lurk.invulnerableTime = 0;
                lurk.hurt(level.damageSources().playerAttack(player), 10);
                float bare = 30 - lurk.getHealth();
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.SLAUGHTER_DEMON.get()));
                float before = lurk.getHealth();
                lurk.invulnerableTime = 0;
                lurk.hurt(level.damageSources().playerAttack(player), 10);
                float dagger = before - lurk.getHealth();
                check("a restricted body can't hurt curses barehanded, but can with a cursed tool", bare < 4 && dagger > 13,
                        "bare 10 -> " + bare + ", Slaughter Demon 10 -> " + dagger);
                check("Slaughter Demon's cuts keep bleeding", com.jacob.jjk.tool.ToolEvents.isBleeding(lurk), "");
                var spearTarget = add(CurseType.WEEPING_DOLL, 3.5, 32, 180, true);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.INVERTED_SPEAR.get()));
                spearTarget.hurt(level.damageSources().playerAttack(player), 1);
                check("Inverted Spear of Heaven seals a curse's techniques", spearTarget.isSealed(), "");
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.PLAYFUL_CLOUD.get()));
                var cloudPig = pig(-2.5, 31);
                double str = com.jacob.jjk.tool.ToolEvents.strength(player);
                cloudPig.hurt(level.damageSources().playerAttack(player), 1);
                check("Playful Cloud hits as hard as its wielder is strong", str > 8 && !cloudPig.isAlive(), String.format("strength bonus %.1f", str));
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.NANAMI_BLADE.get()));
                var ratioA = add(CurseType.FINGER_BEARER, -3, 26, 0, true);   // tough enough to survive a perfect Ratio
                var ratioB = add(CurseType.FINGER_BEARER, 4, 26, 0, true);
                player.moveTo(0.5, 200, 26.5, 0, 0);
                float a0 = ratioA.getHealth();
                com.jacob.jjk.tool.ToolEvents.ratio(player, ratioA.getId(), 2);
                float perfect = a0 - ratioA.getHealth();
                player.getCooldowns().removeCooldown(ModItems.NANAMI_BLADE.get());
                float b0 = ratioB.getHealth();
                com.jacob.jjk.tool.ToolEvents.ratio(player, ratioB.getId(), 0);
                float miss = b0 - ratioB.getHealth();
                check("Ratio: hitting the 7:3 point does 3x a plain hit", miss > 0 && Math.abs(perfect / miss - 3f) < 0.01f, perfect + " vs " + miss);
                check("Ratio has a cooldown", player.getCooldowns().isOnCooldown(ModItems.NANAMI_BLADE.get()), "");
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(ModItems.MAKI_GLASSES.get()));
                check("Maki's glasses go on the head", com.jacob.jjk.tool.ToolEvents.wearingGlasses(player), "");
                int drops = 0;
                var fb = curseProbe == null ? (curseProbe = add(CurseType.CINDER_DISASTER, 10, 50, 0, true)) : curseProbe;
                for (int i = 0; i < 2000; i++) com.jacob.jjk.tool.ToolEvents.curseDrops(CurseType.CINDER_DISASTER, fb);
                drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, fb.getBoundingBox().inflate(3)).size();
                check("special-grade curses drop cursed tools now and then", drops > 600 && drops < 1100, drops + " drops in 2000 kills");
                for (var it : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, fb.getBoundingBox().inflate(3))) it.discard();
                fb.discard();
                lurk.discard();
                spearTarget.discard();
                ratioA.discard();
                ratioB.discard();
                player.moveTo(0.5, 200, 40.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.PLAYFUL_CLOUD.get()));
                whirlPig = pig(2.5, 41);
                com.jacob.jjk.tool.ToolEvents.whirlwind(player);
            }
            case 460 -> {
                check("Playful Cloud's whirlwind hits everything around you", !whirlPig.isAlive() || whirlPig.getHealth() < 10, "pig hp=" + whirlPig.getHealth());
                HeavenlyBody.grant(player, d, Restriction.NONE);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            }
            case 470 -> {
                // Cursed tools, batch 2
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var T = com.jacob.jjk.tool.ToolEvents.class;
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                player.moveTo(0.5, 200, 2.5, 0, 0);
                d.energy = d.maxEnergy();
                // Split Soul Katana: no armor, no regeneration
                var soulT = add(CurseType.LURKER, 0.5, 4, 180, true);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.SPLIT_SOUL_KATANA.get()));
                soulT.hurt(level.damageSources().playerAttack(player), 10);
                check("Split Soul Katana ignores armor and wounds the soul", Math.abs((soulT.getMaxHealth() - soulT.getHealth()) - 10f) < 0.01f && soulT.isSoulWounded(), "10 -> " + (soulT.getMaxHealth() - soulT.getHealth()));
                soulT.discard();
                var qdPig = pig(0.5, 6);
                com.jacob.jjk.tool.ToolEvents.quickDraw(player, com.jacob.jjk.tool.BatchTwoItems.SplitSoulKatana.RING_TICKS);
                check("Quick Draw: releasing as the ring closes is a perfect cut", com.jacob.jjk.tool.ToolEvents.lastQuickDrawQuality == 2 && !qdPig.isAlive(), "");
                com.jacob.jjk.tool.ToolEvents.quickDraw(player, 2);
                check("Quick Draw: releasing early is a weak cut", com.jacob.jjk.tool.ToolEvents.lastQuickDrawQuality == 0, "");
                // Chain
                player.moveTo(0.5, 200, 2.5, 0, 7);  // aim down at the pig
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.CHAIN.get()));
                chainPig = pig(0.5, 12);
                chainPig.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
                chainPig.setHealth(100);
                Object hooked = com.jacob.jjk.tool.ToolEvents.chainThrow(player, false);
                check("the chain hooks a mob 10 blocks away", hooked == chainPig, String.valueOf(hooked));
                chainCurse = add(CurseType.WEEPING_DOLL, 6.5, 12, 180, true);
                player.moveTo(6.5, 200, 2.5, 0, 0);
                com.jacob.jjk.tool.ToolEvents.chainThrow(player, true);
                // Dragon-Bone
                player.moveTo(-8.5, 200, 2.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.DRAGON_BONE.get()));
                com.jacob.jjk.tool.ToolEvents.charge(player, 30);
                var dbT = add(CurseType.GLUTTON, -8.5, 5, 180, true);
                var dbSide = pig(-6.5, 5);
                float h0 = dbT.getHealth();
                dbT.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 5);
                check("Dragon-Bone releases its stored force on the next hit", h0 - dbT.getHealth() > 30 && d.dragonCharge == 0 && dbSide.getHealth() < 10,
                        "hit for " + (h0 - dbT.getHealth()) + ", bystander hp " + dbSide.getHealth());
                dbT.discard();
                // Dragon-Bone perfect parry
                var parA = add(CurseType.LURKER, -8.5, 4.5, 180, true);
                d.dragonCharge = 0;
                com.jacob.jjk.tool.ToolEvents.openParry(player, parA, 10f);
                boolean parried = com.jacob.jjk.tool.ToolEvents.parry(player, parA.getId(), 2);
                check("a perfect parry stores the blocked force again and stuns the attacker",
                        parried && Math.abs(d.dragonCharge - 10f) < 0.01f && com.jacob.jjk.sorcery.Stun.isStunned(parA), "stored " + d.dragonCharge);
                check("each block can be parried only once", !com.jacob.jjk.tool.ToolEvents.parry(player, parA.getId(), 2), "");
                com.jacob.jjk.tool.ToolEvents.openParry(player, parA, 10f);
                com.jacob.jjk.tool.ToolEvents.parry(player, parA.getId(), 1);
                check("a good parry stores half again", Math.abs(d.dragonCharge - 15f) < 0.01f, "stored " + d.dragonCharge);
                d.dragonCharge = 0;
                parA.discard();
                // Yuta's Katana
                player.moveTo(-8.5, 200, 20.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.YUTA_KATANA.get()));
                float e0 = d.energy;
                boolean fired = com.jacob.jjk.tool.ToolEvents.ceSlash(player, com.jacob.jjk.tool.BatchTwoItems.YutaKatana.FULL_CHARGE);
                check("Yuta's Katana fires a slash for cursed energy", fired && Math.abs((e0 - d.energy) - 40) < 0.01f, "energy " + e0 + " -> " + d.energy);
                slashPig = pig(-8.5, 30);
                // Hammer & Nails
                player.moveTo(8.5, 200, 20.5, 0, 12);  // aim down at the crawling Teke Teke
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.NOBARA_HAMMER.get()));
                nailT = add(CurseType.TEKE_TEKE, 8.5, 26, 180, true);
                com.jacob.jjk.tool.ToolEvents.throwNails(player);
                int nails = com.jacob.jjk.tool.ToolEvents.nailsIn(nailT);
                float n0 = nailT.getHealth();
                int res = com.jacob.jjk.tool.ToolEvents.resonance(player);
                int beats = com.jacob.jjk.tool.ToolEvents.resonanceBeats(player);
                check("Resonance starts a rhythm with one beat per nail (3 to 6)", res == 1 && beats == Math.max(3, Math.min(6, nails)) && com.jacob.jjk.tool.ToolEvents.nailsIn(nailT) == 0,
                        res + " target(s), " + beats + " beats for " + nails + " nail(s)");
                for (int b = 0; b < beats; b++) com.jacob.jjk.tool.ToolEvents.resonanceBeat(player, b, 2);
                float base = 3 + 3f * nails, flawless = n0 - nailT.getHealth();
                check("a flawless rhythm hits much harder than the plain blow", flawless > base * 1.5f && com.jacob.jjk.tool.ToolEvents.resonanceBeats(player) == 0,
                        "base " + base + ", dealt " + flawless);
                nailT.setHealth(nailT.getMaxHealth());
                com.jacob.jjk.tool.ToolEvents.throwNails(player);
                int nails2 = com.jacob.jjk.tool.ToolEvents.nailsIn(nailT);
                float m0 = nailT.getHealth();
                com.jacob.jjk.tool.ToolEvents.resonance(player);
                int beats2 = com.jacob.jjk.tool.ToolEvents.resonanceBeats(player);
                for (int b = 0; b < beats2; b++) com.jacob.jjk.tool.ToolEvents.resonanceBeat(player, b, 0);
                float missed = m0 - nailT.getHealth();
                check("a missed rhythm barely lands", missed > 0 && missed < (3 + 3f * nails2) * 0.5f * Grades.pve(Sorcery.data(player).grade()), "base " + (3 + 3f * nails2) + ", dealt " + missed);
                var recipe = level.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("jjk", "straw_doll"));
                check("straw dolls can be crafted", recipe.isPresent(), "");
            }
            case 480 -> {
                double dragged = Math.hypot(chainPig.getX() - 0.5, chainPig.getZ() - 12);
                check("a hooked mob is hurt and reeled all the way in", chainPig.getHealth() < 100 && dragged > 6, "pig hp=" + chainPig.getHealth() + ", dragged " + String.format("%.1f", dragged));
                check("Chain + Inverted Spear seals a curse at range", chainCurse.isSealed(), "");
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.YUTA_KATANA.get()));
                com.jacob.jjk.tool.ToolSwings.clear();
                long t0 = 1_000_000;
                int[] cuts = {com.jacob.jjk.tool.ToolSwings.swingAt(player, t0), com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 8),
                        com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 16), com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 24),
                        com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 26), com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 80)};
                int B = com.jacob.jjk.fx.AnimIds.BLADE;
                check("weapon swings chain into a three-cut combo, loop, ignore spam and reset after a pause",
                        java.util.Arrays.equals(cuts, new int[]{B, B + 1, B + 2, B, -1, B}), java.util.Arrays.toString(cuts));
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.DRAGON_BONE.get()));
                check("heavy weapons use the heavy combo", com.jacob.jjk.tool.ToolSwings.swingAt(player, t0 + 200) == com.jacob.jjk.fx.AnimIds.HEAVY, "");
                com.jacob.jjk.tool.ToolSwings.clear();
                check("the cursed energy slash flies and cuts", !slashPig.isAlive() || slashPig.getHealth() < 10, "pig hp=" + slashPig.getHealth());
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-20, 190, -10, 20, 215, 64))) e.discard();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            }
            case 490 -> {
                // Cursed tools, batch 3
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var BT = com.jacob.jjk.tool.BatchThree.class;
                // Kashimo's Staff
                player.moveTo(-10.5, 200, 2.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.KASHIMO_STAFF.get()));
                d.staticCharge = 0;
                kA = pig(-10.5, 6); kB = pig(-8.5, 10); kC = pig(-11.5, 14);
                for (int i = 0; i < 6; i++) { kA.invulnerableTime = 0; kA.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 0.2f); }
                check("Kashimo's Staff: every hit builds static, up to 5", d.staticCharge == 5, "static " + d.staticCharge);
                kA.setHealth(10);
                int hops = com.jacob.jjk.tool.BatchThree.discharge(player);
                check("Discharge chains from target to target", hops == 3 && d.staticCharge == 0, hops + " hops");
                // Mei Mei's Battle Axe
                player.moveTo(10.5, 200, 2.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.MEIMEI_AXE.get()));
                pig(12.5, 2.5); pig(8.5, 2.5); pig(10.5, 4.5);
                var farPig = pig(10.5, 9.5);
                int cut = com.jacob.jjk.tool.BatchThree.cleave(player, 30);
                check("a full cleave hits everything around you, and nothing past its reach", cut == 3, cut + " hit");
                farPig.discard();   // clear the crows' line of flight
                crowT = add(CurseType.LURKER, 10.5, 16, 180, true);
                player.moveTo(10.5, 200, 2.5, 0, 3);
                crowHp0 = crowT.getHealth();
                check("Bird Strike finds a target in sight", com.jacob.jjk.tool.BatchThree.birdStrike(player), "");
                // Black Rope
                player.moveTo(0.5, 200, 30.5, 0, 5);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.BLACK_ROPE.get()));
                ropeT = add(CurseType.HUNDRED_EYE, 0.5, 34.5, 180, true);
                check("the Black Rope's lash catches a curse 4 blocks away", com.jacob.jjk.tool.BatchThree.lash(player) == ropeT, "");
                var unravT = add(CurseType.GLUTTON, 6.5, 34.5, 180, true);
                com.jacob.jjk.tool.BatchThree.openUnravel(player, unravT, 16);
                check("Unravel ignores an answer about the wrong curse", !com.jacob.jjk.tool.BatchThree.unravel(player, ropeT.getId(), 2), "");
                com.jacob.jjk.tool.BatchThree.openUnravel(player, unravT, 16);
                float u0 = unravT.getHealth();
                boolean un = com.jacob.jjk.tool.BatchThree.unravel(player, unravT.getId(), 2);
                check("a perfect Unravel seals the curse and backlashes on it", un && unravT.isSealed() && unravT.getHealth() < u0, "hp " + u0 + " -> " + unravT.getHealth());
                check("an Unravel can only be answered once", !com.jacob.jjk.tool.BatchThree.unravel(player, unravT.getId(), 2), "");
                com.jacob.jjk.tool.BatchThree.openUnravel(player, unravT, 5);
                check("wind-ups too fast to react to get no Unravel prompt", !com.jacob.jjk.tool.BatchThree.unravel(player, unravT.getId(), 1), "");
                // Kamutoke
                check("Kamutoke: release timing grades as perfect / good / weak / fizzle",
                        com.jacob.jjk.tool.BatchThree.kamutokeQuality(50) == 2 && com.jacob.jjk.tool.BatchThree.kamutokeQuality(54) == 1
                                && com.jacob.jjk.tool.BatchThree.kamutokeQuality(40) == 0 && com.jacob.jjk.tool.BatchThree.kamutokeQuality(12) == -1, "");
                player.moveTo(-10.5, 200, 40.5, 0, 50);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.KAMUTOKE.get()));
                kamA = pig(-10.5, 42.5); kamB = pig(-8.5, 43.5);
                int strikes = com.jacob.jjk.tool.BatchThree.call(player, 50);
                check("releasing on the third thunderclap calls three strikes", strikes == 3 && player.getCooldowns().isOnCooldown(ModItems.KAMUTOKE.get()), strikes + " strikes");
            }
            case 515 -> {
                check("the discharge hurt every link in the chain", hurtOrDead(kA) && hurtOrDead(kB) && hurtOrDead(kC),
                        "hp " + kA.getHealth() + ", " + kB.getHealth() + ", " + kC.getHealth());
                check("Bird Strike: two pecks and a burst land", !crowT.isAlive() || crowHp0 - crowT.getHealth() >= 19, "dealt " + (crowHp0 - crowT.getHealth()));
                check("the lash disrupts the curse's abilities", ropeT.isSealed(), "");
                check("Kamutoke's strikes hurt everything near the mark", hurtOrDead(kamA) && hurtOrDead(kamB), "hp " + kamA.getHealth() + ", " + kamB.getHealth());
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-20, 190, -10, 20, 215, 64))) e.discard();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            }
            // ---------------------------------------------------------------- stuns
            case 520 -> {
                player.setPos(0.5, 200, 0.5);
                stunPig = pig(3, 3);
                check("a stun lands", com.jacob.jjk.sorcery.Stun.apply(stunPig, 30, player) == 30 && com.jacob.jjk.sorcery.Stun.isStunned(stunPig), "");
                check("an already stunned target can't be stunned again", com.jacob.jjk.sorcery.Stun.apply(stunPig, 30, player) == 0, "");
                var zomb = EntityType.ZOMBIE.create(level);
                zomb.moveTo(5, 200, 3, 0, 0);
                zomb.setNoAi(true);
                level.addFreshEntity(zomb);
                com.jacob.jjk.sorcery.Stun.apply(zomb, 40, player);
                var hitPig = pig(6, 3);
                hitPig.hurt(level.damageSources().mobAttack(zomb), 4);
                check("a stunned mob's melee does nothing", hitPig.getHealth() == hitPig.getMaxHealth(), "hp " + hitPig.getHealth());
                stunCurse = add(CurseType.GLUTTON, -6, 3, 0, true);
                com.jacob.jjk.sorcery.Stun.apply(stunCurse, 40, player);
                check("a stunned curse can't use abilities, but its technique isn't sealed", stunCurse.isSealed() && !stunCurse.techniqueSealed(), "");
                com.jacob.jjk.sorcery.Qte.begin(player, d, com.jacob.jjk.sorcery.Technique.BLUE);
                com.jacob.jjk.sorcery.Stun.apply(player, 40, null);
                check("a stun knocks a sorcerer out of their QTE", d.qteTechnique < 0, "qte " + d.qteTechnique);
                check("a stunned player can't move", player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) == 0
                        && player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH) == 0, "");
                zomb.discard();
                hitPig.discard();
                stunCurse.discard();
                player.removeEffect(com.jacob.jjk.registry.ModEffects.STUNNED);   // the test player never ticks, so its stun wouldn't wear off
            }
            case 555 -> check("right after a stun wears off, the target resists another", com.jacob.jjk.sorcery.Stun.apply(stunPig, 30, player) == 0
                    && !com.jacob.jjk.sorcery.Stun.isStunned(stunPig), "");
            case 640 -> {
                check("a second stun soon after only lasts half as long", com.jacob.jjk.sorcery.Stun.apply(stunPig, 30, player) == 15, "");
                stunPig.discard();
            }
            // ---------------------------------------------------------------- Prison Realm
            case 565 -> {
                var prison = level.getServer().getLevel(com.jacob.jjk.prison.PrisonRealm.DIM);
                check("the Prison Realm dimension exists", prison != null, "");
                if (prison != null) {
                    com.jacob.jjk.prison.PrisonCell.build(prison, 40);
                    BlockPos c = com.jacob.jjk.prison.PrisonCell.center(40);
                    int eyes = 0, veins = 0;
                    for (BlockPos b : BlockPos.betweenClosed(c.offset(-10, -6, -10), c.offset(10, 8, 10))) {
                        var st = prison.getBlockState(b);
                        if (st.is(com.jacob.jjk.registry.ModBlocks.EYE.get())) eyes++;
                        if (st.is(com.jacob.jjk.registry.ModBlocks.VEIN.get())) veins++;
                    }
                    BlockPos feet = BlockPos.containing(com.jacob.jjk.prison.PrisonCell.spawn(40));
                    check("a cell grows: eyes and veins in the walls, room to stand on a floor",
                            eyes >= 10 && veins >= 30 && prison.getBlockState(feet).isAir() && prison.getBlockState(feet.above()).isAir() && !prison.getBlockState(feet.below()).isAir(),
                            eyes + " eyes, " + veins + " vein blocks");
                }
                player.moveTo(0.5, 200, 0.5, 0, 0);   // facing south (+z)
                cube = new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.PRISON_REALM.get());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cube);
                sealT = add(CurseType.GLUTTON, 0.5, 3.5, 180, true);
                sealT.seal(200);   // its technique is sealed: that's a distraction
                com.jacob.jjk.prison.PrisonRealm.tryOpenGate(player, cube);
                check("the gate opens on someone within 4 blocks", com.jacob.jjk.prison.PrisonRealm.gateOpen(player), "");
            }
            case 645 -> {
                check("3s of distraction seals them: the curse is gone and the cube holds it", !sealT.isAlive() && com.jacob.jjk.prison.PrisonRealm.occupied(cube),
                        "alive " + sealT.isAlive());
                var tag = cube.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                check("below Special Grade, it's let out after 5 minutes", !tag.getBoolean("special") && tag.getLong("releaseAt") - level.getGameTime() > 5800, "");
                com.jacob.jjk.prison.PrisonRealm.open(player, cube);
                check("opening the cube lets it out", !com.jacob.jjk.prison.PrisonRealm.occupied(cube)
                        && !level.getEntitiesOfClass(com.jacob.jjk.curse.GluttonEntity.class, player.getBoundingBox().inflate(6)).isEmpty(), "");
                for (var g : level.getEntitiesOfClass(com.jacob.jjk.curse.GluttonEntity.class, player.getBoundingBox().inflate(8))) g.discard();
                player.getCooldowns().removeCooldown(com.jacob.jjk.registry.ModItems.PRISON_REALM.get());
                sealPig = pig(0.5, 3.5);   // never distracted
                com.jacob.jjk.prison.PrisonRealm.tryOpenGate(player, cube);
            }
            case 660 -> {
                var prison = level.getServer().getLevel(com.jacob.jjk.prison.PrisonRealm.DIM);
                var visitor = pig(8, -4);
                var moved = visitor.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(prison, com.jacob.jjk.prison.PrisonCell.spawn(40),
                        net.minecraft.world.phys.Vec3.ZERO, 0, 0, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
                check("nothing gets into the Prison Realm from outside", moved == null && visitor.level() == level, "");
                visitor.discard();
                BlockPos c = com.jacob.jjk.prison.PrisonCell.center(40);
                BlockPos wall = c.offset(0, com.jacob.jjk.prison.PrisonCell.Y - c.getY() - 4, 0);
                while (prison.getBlockState(wall).isAir()) wall = wall.below();
                var before = prison.getBlockState(wall);
                prison.explode(null, wall.getX() + 0.5, wall.getY() + 1, wall.getZ() + 0.5, 8f, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
                check("explosions can't open the walls", prison.getBlockState(wall) == before && !before.isAir(), before.toString());
                BlockPos f0 = BlockPos.containing(com.jacob.jjk.prison.PrisonCell.spawn(40)).offset(-1, 0, 0);   // a real 4x5 obsidian frame
                java.util.List<BlockPos> frame = new java.util.ArrayList<>();
                for (int fx = 0; fx < 4; fx++) for (int fy = 0; fy < 5; fy++)
                    if (fx == 0 || fx == 3 || fy == 0 || fy == 4) frame.add(f0.offset(fx, fy, 0));
                for (BlockPos fb : frame) prison.setBlock(fb, Blocks.OBSIDIAN.defaultBlockState(), 3);
                var shape = net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(prison, f0.offset(1, 1, 0), net.minecraft.core.Direction.Axis.X);
                boolean lit = net.neoforged.neoforge.event.EventHooks.onTrySpawnPortal(prison, f0.offset(1, 1, 0), shape).isPresent();
                check("no portal can be lit in the realm (the frame is valid, the lighting is refused)", shape.isPresent() && !lit, "frame valid " + shape.isPresent());
                for (BlockPos fb : frame) prison.setBlock(fb, Blocks.AIR.defaultBlockState(), 3);
            }
            // ---------------------------------------------------------------- the last five
            case 700 -> {
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var worm = new net.minecraft.world.item.ItemStack(ModItems.INVENTORY_CURSE.get());
                player.getInventory().selected = 0;
                player.setItemInHand(hand, worm);
                var menu = new com.jacob.jjk.tool.last.InventoryCurseItem.WormMenu(1, player.getInventory(), worm, hand);
                menu.getSlot(0).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND, 5));
                menu.broadcastChanges();
                var held = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
                worm.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY).nonEmptyItems().forEach(held::add);
                check("the Inventory Curse keeps what you put in it", held.size() == 1 && held.get(0).is(net.minecraft.world.item.Items.DIAMOND) && held.get(0).getCount() == 5, held.toString());
                check("nothing nests: a worm can't go inside a worm", !menu.getSlot(1).mayPlace(new net.minecraft.world.item.ItemStack(ModItems.INVENTORY_CURSE.get())), "");
                check("the worm's own slot is locked while it's open", menu.lockedSlotForTest() >= 0 && !menu.getSlot(menu.lockedSlotForTest()).mayPickup(player), "slot " + menu.lockedSlotForTest());
                var reopened = new com.jacob.jjk.tool.last.InventoryCurseItem.WormMenu(2, player.getInventory(), worm, hand);
                check("...and it's all still there when you open it again", reopened.getSlot(0).getItem().is(net.minecraft.world.item.Items.DIAMOND), "");
                player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
                check("the menu dies the moment the worm leaves your hand", !reopened.stillValid(player), "");
                // Veil
                veil = ModEntities.VEIL.get().create(level);
                veil.setRadius(5);
                veil.moveTo(10.5, 200, 55.5);
                level.addFreshEntity(veil);
                veilCurse = add(CurseType.GLUTTON, 10.5, 57.5, 0, true);
                veilPig = pig(10.5, 64);
                // blindfold: regen with the Six Eyes
                d.sixEyes = true;
                d.energy = 0;
                Sorcery.tickPlayer(player);
                float plain = d.energy;
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(ModItems.GOJO_BLINDFOLD.get()));
                d.energy = 0;
                Sorcery.tickPlayer(player);
                check("Gojo's blindfold: cursed energy comes back 50% faster with the Six Eyes", plain > 0 && Math.abs(d.energy / plain - 1.5f) < 0.01f, plain + " -> " + d.energy);
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.item.ItemStack.EMPTY);
                // throat medicine
                d.energy = 0;
                java.util.Arrays.fill(d.cooldowns, 200);
                com.jacob.jjk.tool.last.ThroatMedicineItem.drink(player);
                check("throat medicine: half your cursed energy back, techniques ready, then a cooldown",
                        Math.abs(d.energy - d.maxEnergy() * 0.5f) < 0.01f && java.util.Arrays.stream(d.cooldowns).allMatch(c -> c == 0)
                                && player.getCooldowns().isOnCooldown(ModItems.THROAT_MEDICINE.get()), "energy " + d.energy);
                // the broom needs a real rider (the test player can't ride anything): checked with two clients instead
                player.getInventory().clearContent();
            }
            case 745 -> {   // the curtain is down: try to walk the curse out and the pig in
                veilCurse.teleportTo(10.5, 200, 64.5);
                veilPig.teleportTo(10.5, 200, 56.5);
            }
            case 748 -> {
                check("a curse can't leave a veil", veilCurse.position().distanceTo(veil.position()) < veil.radius(), String.format("%.1f from centre", veilCurse.position().distanceTo(veil.position())));
                check("an ordinary mob can't get in", veilPig.position().distanceTo(veil.position()) > veil.radius(), String.format("%.1f from centre", veilPig.position().distanceTo(veil.position())));
                veil.discard();
                veilCurse.discard();
                veilPig.discard();
            }
            case 650 -> check("an undistracted target isn't sealed", sealPig.isAlive() && !com.jacob.jjk.prison.PrisonRealm.occupied(cube), "");
            case 810 -> {
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, cube);   // (the worm test emptied the inventory)
                check("the gate gives up after 8 seconds and the cube needs a rest",
                        !com.jacob.jjk.prison.PrisonRealm.gateOpen(player) && player.getCooldowns().isOnCooldown(com.jacob.jjk.registry.ModItems.PRISON_REALM.get()), "");
                // a Special Grade curse inside, two cracks in: the next one breaks it out
                var pigTag = new net.minecraft.nbt.CompoundTag();
                sealPig.saveAsPassenger(pigTag);
                sealPig.discard();
                var tag = new net.minecraft.nbt.CompoundTag();
                tag.putUUID("cube", java.util.UUID.randomUUID());
                tag.putString("kind", "mob");
                tag.putString("name", "Pig");
                tag.putBoolean("special", true);
                tag.putLong("releaseAt", -1);
                tag.putInt("progress", 2);
                tag.putLong("nextBreakAt", 0);
                tag.put("entity", pigTag);
                cube.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag.copy()));
                com.jacob.jjk.prison.PrisonRealm.tryReinforce(player, cube);
                com.jacob.jjk.prison.PrisonRealm.reinforce(player, 2);
                var after = cube.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                check("reinforcing the seal undoes a crack", after.getInt("progress") == 1, "progress " + after.getInt("progress"));
                tag.putInt("progress", 2);
                cube.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                com.jacob.jjk.prison.PrisonRealm.cubeTick(level, cube, player, player.position());
                var broke = cube.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                check("a Special Grade breaks out on the third crack, and the cube is spent",
                        !broke.contains("kind") && broke.getLong("drainedUntil") > level.getGameTime()
                                && !level.getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, player.getBoundingBox().inflate(4)).isEmpty(), "");
                for (var pg : level.getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, player.getBoundingBox().inflate(8))) pg.discard();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
            }
            // ============================================================ Ten Shadows
            case 815 -> {
                var rr = net.minecraft.util.RandomSource.create(7);
                int lim = 0;
                for (int i = 0; i < 1000; i++) if (com.jacob.jjk.sorcery.Innate.roll(rr) == com.jacob.jjk.sorcery.Innate.LIMITLESS) lim++;
                check("innate roll: Limitless is rare (about 1 in 20)", lim > 25 && lim < 80, lim + "/1000");
                var old = new SorcererData();
                var oldTag = d.serializeNBT(level.registryAccess());
                oldTag.remove("innate");
                oldTag.remove("rolledInnate");
                old.deserializeNBT(level.registryAccess(), oldTag);
                check("a save from before techniques were rolled keeps Limitless", old.innate == com.jacob.jjk.sorcery.Innate.LIMITLESS && old.rolledInnate, "");
                player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(30), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.TEN_SHADOWS);
                check("a new Ten Shadows user starts with the Divine Dogs tamed",
                        d.tamed(com.jacob.jjk.shadows.Shiki.DOG_WHITE) && d.tamed(com.jacob.jjk.shadows.Shiki.DOG_BLACK) && !d.tamed(com.jacob.jjk.shadows.Shiki.NUE), "");
                d.shikiSelected = 0;
                d.energy = d.maxEnergy();
                tsEnergy = d.energy;
                Sorcery.tryUse(player, 2);   // V
                var out = com.jacob.jjk.shadows.TenShadows.out(player);
                check("V summons the Divine Dogs: white and black", out.size() == 2 && out.stream().anyMatch(x -> x.kind() == com.jacob.jjk.shadows.Shiki.DOG_WHITE)
                        && out.stream().anyMatch(x -> x.kind() == com.jacob.jjk.shadows.Shiki.DOG_BLACK), "out " + out.size());
                check("summoning costs cursed energy", d.energy < tsEnergy, tsEnergy + " -> " + d.energy);
                var dog = out.get(0);
                check("a summoner can't hurt their own shikigami", !dog.hurt(player.damageSources().playerAttack(player), 5) && dog.getHealth() == dog.getMaxHealth(), "");
            }
            case 822 -> {
                var out = com.jacob.jjk.shadows.TenShadows.out(player);
                var white = out.stream().filter(x -> x.kind() == com.jacob.jjk.shadows.Shiki.DOG_WHITE).findFirst().orElse(null);
                var pigK = spawn(EntityType.PIG, 6);
                if (white != null) white.hurt(level.damageSources().mobAttack(pigK), 1000);
                pigK.discard();
                var after = com.jacob.jjk.shadows.TenShadows.out(player);
                check("a destroyed Divine Dog passes its power on: the survivor becomes Totality",
                        d.lost(com.jacob.jjk.shadows.Shiki.DOG_WHITE) && d.tamed(com.jacob.jjk.shadows.Shiki.TOTALITY)
                                && after.size() == 1 && after.get(0).kind() == com.jacob.jjk.shadows.Shiki.TOTALITY, "out " + after.stream().map(x -> x.kind().id).toList());
                check("Divine Dogs now calls Totality", com.jacob.jjk.shadows.TenShadows.kinds(d, com.jacob.jjk.shadows.Shiki.Slot.DIVINE_DOGS)
                        .equals(java.util.List.of(com.jacob.jjk.shadows.Shiki.TOTALITY)), "");
            }
            case 830 -> {
                tsTotality = com.jacob.jjk.shadows.TenShadows.out(player).get(0);
                Sorcery.tryUse(player, 3);   // B
            }
            case 836 -> {
                check("B dismisses everything back into the shadow", com.jacob.jjk.shadows.TenShadows.out(player).isEmpty() && tsTotality.isRemoved(), "");
                d.shikiSelected = 1;   // Nue: not tamed yet
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                var wild = com.jacob.jjk.shadows.TenShadows.ritual(player);
                check("an untamed shikigami starts a taming ritual against its summoner",
                        wild.size() == 1 && wild.get(0).isWild() && wild.get(0).getTarget() == player, "wild " + wild.size());
                var pigV = spawn(EntityType.PIG, 10);
                if (!wild.isEmpty()) wild.get(0).hurt(level.damageSources().mobAttack(pigV), 4);
                pigV.discard();
                check("someone else stepping in voids the ritual", com.jacob.jjk.shadows.TenShadows.ritual(player).isEmpty() && !d.tamed(com.jacob.jjk.shadows.Shiki.NUE), "");
            }
            case 842 -> {
                d.energy = d.maxEnergy();
                int xp0 = d.xp;
                Sorcery.tryUse(player, 2);
                var wild = com.jacob.jjk.shadows.TenShadows.ritual(player);
                if (!wild.isEmpty()) wild.get(0).hurt(player.damageSources().playerAttack(player), 1000);
                check("defeating it yourself tames it", d.tamed(com.jacob.jjk.shadows.Shiki.NUE) && com.jacob.jjk.shadows.TenShadows.ritual(player).isEmpty() && d.xp > xp0, "xp " + xp0 + " -> " + d.xp);
            }
            case 848 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                var out = com.jacob.jjk.shadows.TenShadows.out(player);
                check("the tamed Nue answers and flies", out.size() == 1 && out.get(0) instanceof com.jacob.jjk.shadows.NueEntity && out.get(0).isNoGravity(), "");
                if (!out.isEmpty()) {
                    tsNue = out.get(0);
                    tsNuePig = spawn(EntityType.PIG, 9);
                    tsNuePig.setNoAi(true);
                    tsNue.setTarget(tsNuePig);
                }
            }
            case 856 -> {
                // the Toad, tamed, and a target out of reach for anything but its tongue
                d.shikiTamed |= com.jacob.jjk.shadows.Shiki.TOAD.bit();
                d.shikiSelected = 2;
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                tsToad = (com.jacob.jjk.shadows.ToadEntity) com.jacob.jjk.shadows.TenShadows.out(player).stream()
                        .filter(x -> x instanceof com.jacob.jjk.shadows.ToadEntity).findFirst().orElse(null);
                check("the Toad answers", tsToad != null, "");
                tsTonguePig = spawn(EntityType.PIG, 0);
                tsTonguePig.setNoAi(false);
                sturdy(tsTonguePig);   // (a mob without AI never moves, so it couldn't be pulled)
                tsTonguePig.moveTo(-4.5, 200, 10.5, 0, 0);
                if (tsToad != null) {
                    tsToad.moveTo(0.5, 200, 3.5, 0, 0);
                    tsToad.setTarget(tsTonguePig);
                }
            }
            case 890 -> {   // the tongue lands about 24 ticks after the Toad is called; the root lasts 30
                double dd = tsTonguePig.distanceTo(tsToad);
                check("the Toad's tongue pulls its target in and roots it",
                        tsTonguePig.getHealth() < tsTonguePig.getMaxHealth() && dd < 6 && tsTonguePig.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                        "pig hp " + tsTonguePig.getHealth() + ", " + String.format("%.1f", dd) + " blocks from the Toad");
                check("rooted by the tongue counts as distracted for the Prison Realm", com.jacob.jjk.prison.PrisonRealm.distracted(tsTonguePig), "");
            }
            case 915 -> {
                check("Nue dives and strikes its target with lightning",
                        tsNuePig.getHealth() < tsNuePig.getMaxHealth() || tsNuePig.isDeadOrDying(),
                        "pig hp " + tsNuePig.getHealth());
                tsNuePig.discard();
                tsTonguePig.discard();
                // Rabbit Escape: a crowd that draws attention
                d.shikiTamed |= com.jacob.jjk.shadows.Shiki.RABBITS.bit();
                d.shikiSelected = 3;
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                long n = com.jacob.jjk.shadows.TenShadows.out(player).stream().filter(x -> x instanceof com.jacob.jjk.shadows.RabbitEscapeEntity).count();
                check("Rabbit Escape calls a swarm of six", n == 6, "rabbits " + n);
                tsHusk = spawn(EntityType.HUSK, 5);
                tsHusk.setTarget(player);
            }
            case 935 -> {
                check("rabbits draw a monster off their summoner", tsHusk.getTarget() instanceof com.jacob.jjk.shadows.RabbitEscapeEntity,
                        "husk target " + tsHusk.getTarget());
                // one rabbit falls: no harm done
                var rab = com.jacob.jjk.shadows.TenShadows.out(player).stream().filter(x -> x instanceof com.jacob.jjk.shadows.RabbitEscapeEntity).findFirst().orElse(null);
                if (rab != null) rab.hurt(level.damageSources().mobAttack(tsHusk), 100);
                check("a fallen rabbit isn't lost for good", !d.lost(com.jacob.jjk.shadows.Shiki.RABBITS), "");
                // the Toad saves its summoner when they're nearly down with an enemy on them
                tsToad.moveTo(0.5, 200, 8.5, 0, 0);
                player.setHealth(4);
                player.setLastHurtByMob(tsHusk);
                tsEnergy = d.energy;
            }
            case 945 -> {
                Vec3 v = player.getDeltaMovement();
                check("the Toad yanks its badly hurt summoner clear", v.z > 0.3, "player velocity " + v);
                player.setHealth(player.getMaxHealth());
                player.setDeltaMovement(Vec3.ZERO);
            }
            case 958 -> {
                check("keeping shikigami out drains cursed energy", d.energy < tsEnergy, tsEnergy + " -> " + d.energy);
                d.energy = 0.5f;
            }
            case 985 -> {
                check("out of cursed energy, every shikigami returns to the shadow", com.jacob.jjk.shadows.TenShadows.out(player).isEmpty(), "");
                tsHusk.discard();
                d.shikiLost |= com.jacob.jjk.shadows.Shiki.NUE.bit();
                d.shikiSelected = 1;
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                check("a destroyed shikigami can't be called again", com.jacob.jjk.shadows.TenShadows.out(player).isEmpty() && com.jacob.jjk.shadows.TenShadows.ritual(player).isEmpty(), "");
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
                check("switching back to Limitless", d.innate == com.jacob.jjk.sorcery.Innate.LIMITLESS, "");
            }
            // ============================================================ Mahoraga
            case 990 -> {
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(40), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.TEN_SHADOWS);
                player.setInvulnerable(true);   // (the FakePlayer can't fight back, and Mahoraga hits hard)
                d.shikiSelected = 4;
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                var w = com.jacob.jjk.shadows.TenShadows.ritual(player);
                check("calling an untamed Mahoraga alone starts its ritual", w.size() == 1 && w.get(0) instanceof com.jacob.jjk.shadows.MahoragaEntity
                        && !com.jacob.jjk.shadows.TenShadows.ritualVoided(player), "");
                if (!w.isEmpty()) {
                    maho = (com.jacob.jjk.shadows.MahoragaEntity) w.get(0);
                    float h0 = maho.getHealth();
                    maho.hurt(player.damageSources().playerAttack(player), 12);
                    mahoFirst = h0 - maho.getHealth();
                    for (int i = 0; i < 3; i++) {
                        maho.invulnerableTime = 0;
                        maho.hurt(player.damageSources().playerAttack(player), 12);
                    }
                }
            }
            case 1025 -> {
                check("after four hits of the same kind Mahoraga adapts: a seal lights", maho.sealsLit() == 1
                        && maho.adaptation(player.damageSources().playerAttack(player)) == 1, "seals " + maho.sealsLit());
                maho.invulnerableTime = 0;
                float h0 = maho.getHealth();
                maho.hurt(player.damageSources().playerAttack(player), 12);
                float second = h0 - maho.getHealth();
                check("an adapted kind of harm does less", second < mahoFirst * 0.8f && second > 0, mahoFirst + " -> " + second);
                maho.invulnerableTime = 0;
                float h1 = maho.getHealth();
                maho.hurt(player.damageSources().magic(), 12);
                check("other kinds of harm still land in full", h1 - maho.getHealth() > second, "magic " + (h1 - maho.getHealth()));
                var pigM = spawn(EntityType.PIG, 12);
                maho.invulnerableTime = 0;
                maho.hurt(level.damageSources().mobAttack(pigM), 5);
                pigM.discard();
                check("someone else joining voids the taming, but Mahoraga keeps fighting (and turns on everyone)",
                        com.jacob.jjk.shadows.TenShadows.ritualVoided(player) && com.jacob.jjk.shadows.TenShadows.ritual(player).size() == 1 && maho.isRampaging(), "");
                com.jacob.jjk.shadows.TenShadows.clear(player, null);
            }
            case 1030 -> {
                check("a released Mahoraga sinks away", maho.isRemoved(), "");
                mahoHusk = spawn(EntityType.HUSK, 7);
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                check("its ritual drags in anyone nearby: void from the start", com.jacob.jjk.shadows.TenShadows.ritualVoided(player)
                        && com.jacob.jjk.shadows.TenShadows.ritual(player).stream().anyMatch(x -> x instanceof com.jacob.jjk.shadows.MahoragaEntity m && m.isRampaging()), "");
                var w = com.jacob.jjk.shadows.TenShadows.ritual(player);
                if (!w.isEmpty()) {
                    w.get(0).invulnerableTime = 0;
                    w.get(0).hurt(player.damageSources().playerAttack(player), 100000);
                }
                check("defeating it after others joined tames nothing", !d.tamed(com.jacob.jjk.shadows.Shiki.MAHORAGA) && com.jacob.jjk.shadows.TenShadows.ritual(player).isEmpty(), "");
                mahoHusk.discard();
            }
            case 1040 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                var w = com.jacob.jjk.shadows.TenShadows.ritual(player);
                if (!w.isEmpty()) w.get(0).hurt(player.damageSources().playerAttack(player), 100000);
                check("beating Mahoraga alone tames it", d.tamed(com.jacob.jjk.shadows.Shiki.MAHORAGA), "");
                d.shikiTamed &= ~com.jacob.jjk.shadows.Shiki.MAHORAGA.bit();
            }
            case 1050 -> {
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                var w = com.jacob.jjk.shadows.TenShadows.ritual(player);
                maho = w.isEmpty() ? null : (com.jacob.jjk.shadows.MahoragaEntity) w.get(0);
                com.jacob.jjk.shadows.TenShadows.clear(player, "The ritual failed.", true);   // as if its summoner fell
                check("if its summoner falls, Mahoraga rampages on", maho != null && maho.isRampaging() && com.jacob.jjk.shadows.TenShadows.isTracked(maho), "");
            }
            case 1070 -> {
                check("...and is still out there a second later", maho != null && !maho.isRemoved(), "");
                if (maho != null) maho.hurt(player.damageSources().playerAttack(player), 100000);
            }
            case 1075 -> {
                check("destroying a rampaging Mahoraga ends it", maho == null || !com.jacob.jjk.shadows.TenShadows.isTracked(maho), "");
                player.setInvulnerable(false);
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
            }
            // ============================================================ Cursed Speech
            case 1080 -> {
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(40), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.CURSED_SPEECH);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                player.setHealth(player.getMaxHealth());
                d.energy = d.maxEnergy();
                d.throat = 0;
                d.voiceLost = false;
                var Cmd = com.jacob.jjk.innate.CursedSpeech.Command.class;
                var pig = spawn(EntityType.PIG, 5);
                boolean spoke = com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.STOP, 2);
                check("\"Stop.\" stuns what hears it", spoke && pig.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                float t0 = d.throat;
                check("every word strains the throat", t0 > 0, "throat " + t0);
                java.util.Arrays.fill(d.innateCd, 0);
                var pig2 = spawn(EntityType.PIG, 4);
                pig.discard();
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.BLAST_AWAY, 2);
                check("\"Blast away.\" throws it back", pig2.getDeltaMovement().z > 0.8, "v " + pig2.getDeltaMovement());
                java.util.Arrays.fill(d.innateCd, 0);
                float h = pig2.getHealth();
                pig2.invulnerableTime = 0;
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.GET_TWISTED, 2);
                check("\"Get twisted.\" does heavy damage", pig2.isDeadOrDying() || h - pig2.getHealth() >= 8, h + " -> " + pig2.getHealth());
                pig2.discard();
                // a much stronger listener costs far more strain
                java.util.Arrays.fill(d.innateCd, 0);
                var small = spawn(EntityType.PIG, 5);
                float a0 = d.throat;
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.STOP, 3);
                float small1 = d.throat - a0;
                small.discard();
                java.util.Arrays.fill(d.innateCd, 0);
                var golem = spawn(EntityType.IRON_GOLEM, 5);
                float b0 = d.throat;
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.STOP, 3);
                float big = d.throat - b0;
                golem.discard();
                check("commanding something much stronger strains the throat more", big > small1 * 1.5f, small1 + " vs " + big);
                // "Run away." sends mobs off
                java.util.Arrays.fill(d.innateCd, 0);
                var z = spawn(EntityType.HUSK, 5);
                z.setNoAi(false);
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.RUN_AWAY, 2);
                check("\"Run away.\" makes a monster flee", com.jacob.jjk.innate.CursedSpeech.fleeing(z), "");
                z.discard();
                // "Die." finishes the weakened
                java.util.Arrays.fill(d.innateCd, 0);
                var weak = spawn(EntityType.PIG, 5);
                weak.setHealth(3);
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.DIE, 2);
                check("\"Die.\" kills what's already badly hurt", weak.isDeadOrDying(), "hp " + weak.getHealth());
                // pushing the throat too far
                java.util.Arrays.fill(d.innateCd, 0);
                d.throat = 95;
                player.invulnerableTime = 0;   // (the FakePlayer never ticks its hurt cooldown down)
                float hp = player.getHealth();
                var p3 = spawn(EntityType.PIG, 5);
                com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.STOP, 3);
                p3.discard();
                check("past its limit the voice gives out", d.voiceLost, "");   // (the tearing damage is checked in game: a FakePlayer can't be hurt)
                java.util.Arrays.fill(d.innateCd, 0);
                check("with no voice there's no speaking", !com.jacob.jjk.innate.CursedSpeech.speak(player, d, com.jacob.jjk.innate.CursedSpeech.Command.STOP, 3), "");
                com.jacob.jjk.tool.last.ThroatMedicineItem.drink(player);
                check("throat medicine brings the voice back", !d.voiceLost && d.throat < 60, "throat " + d.throat);
                player.setHealth(player.getMaxHealth());
            }
            // ============================================================ Boogie Woogie
            case 1090 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.BOOGIE_WOOGIE);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                bwPig = spawn(EntityType.PIG, 6.5);
                Sorcery.tryUse(player, 2);   // V: clap
                check("a clap swaps you with what you're looking at", Math.abs(player.getZ() - 6.5) < 0.6 && Math.abs(bwPig.getZ() - 0.5) < 0.6,
                        "you z=" + player.getZ() + ", pig z=" + bwPig.getZ());
                check("being swapped counts as a Prison Realm distraction", com.jacob.jjk.prison.PrisonRealm.distracted(bwPig), "");
            }
            case 1100 -> {
                java.util.Arrays.fill(d.innateCd, 0);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                bwPig.moveTo(0.5, 200, 10.5, 0, 0);
                Sorcery.tryUse(player, 1);   // G: mark it
                check("G marks what you're looking at", d.boogieMark == bwPig, "");
                java.util.Arrays.fill(d.innateCd, 0);
                player.moveTo(0.5, 200, 0.5, 180f, 0f);   // looking the other way, at nothing
                bwOther = spawn(EntityType.SHEEP, -7.5);
                player.setXRot(80);   // at the floor
                Sorcery.tryUse(player, 3);   // B: the mark swaps with me
                check("B with nothing in sight swaps the mark with you", Math.abs(player.getZ() - 10.5) < 0.6 && Math.abs(bwPig.getZ() - 0.5) < 0.6,
                        "you z=" + player.getZ() + ", pig z=" + bwPig.getZ());
                java.util.Arrays.fill(d.innateCd, 0);
                player.moveTo(0.5, 200, 10.5, 180f, 0f);   // looking back down the line: the sheep behind the pig
                bwPig.moveTo(3.5, 200, 4.5, 0, 0);
                Sorcery.tryUse(player, 3);   // B: the mark swaps with the sheep
                check("B swaps the mark with what you're looking at", Math.abs(bwPig.getZ() + 7.5) < 0.6 && Math.abs(bwOther.getZ() - 4.5) < 0.6,
                        "pig z=" + bwPig.getZ() + ", sheep z=" + bwOther.getZ());
                java.util.Arrays.fill(d.innateCd, 0);
                player.setXRot(-80);
                float e0 = d.energy;
                double pz = player.getZ();
                Sorcery.tryUse(player, 2);
                check("a clap at nothing is a free feint", d.energy == e0 && player.getZ() == pz && d.innateCd[2] > 0, "");
                bwPig.discard();
                bwOther.discard();
            }
            // ============================================================ Blood Manipulation
            case 1110 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.BLOOD_MANIPULATION);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                player.setHealth(player.getMaxHealth());
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                float hp = player.getHealth();
                Sorcery.tryUse(player, 1);
                check("Piercing Blood costs blood and starts compressing", d.bloodCharge > 0 && player.getHealth() < hp, "hp " + hp + " -> " + player.getHealth());
                d.bloodCharge = 0;
                bloodPigs.clear();
                for (int i = 0; i < 4; i++) bloodPigs.add(spawn(EntityType.HUSK, 3 + i * 2));
                var hits = com.jacob.jjk.innate.BloodManipulation.pierce(player);
                check("the beam punches through three at most", hits.size() == 3 && hits.stream().allMatch(x -> x.hasEffect(com.jacob.jjk.registry.ModEffects.BLEEDING)),
                        "hits " + hits.size());
                bleedHp = bloodPigs.get(0).getHealth();
                for (var pg : bloodPigs.subList(1, 4)) pg.discard();
                var ring = new java.util.ArrayList<net.minecraft.world.entity.LivingEntity>();
                for (int i = 0; i < 3; i++) {
                    var s2 = EntityType.SHEEP.create(level);
                    s2.moveTo(0.5 + 4 * Math.cos(i * 2.1), 200, 0.5 + 4 * Math.sin(i * 2.1), 0, 0);
                    s2.setNoAi(true);
                    level.addFreshEntity(s2);
                    ring.add(s2);
                }
                var nova = com.jacob.jjk.innate.BloodManipulation.supernova(player);
                check("Supernova hits everything around", nova.containsAll(ring), "hit " + nova.size());
                for (var r2 : ring) r2.discard();
                java.util.Arrays.fill(d.innateCd, 0);
                Sorcery.tryUse(player, 3);
                check("Flowing Red Scale makes you faster and stronger for a while", d.redScale > 0
                        && player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED) && player.hasEffect(net.minecraft.world.effect.MobEffects.DAMAGE_BOOST), "");
                java.util.Arrays.fill(d.innateCd, 0);
                d.redScale = 0;
                player.setHealth(3);
                Sorcery.tryUse(player, 1);
                check("with too little blood left it refuses", d.bloodCharge == 0 && player.getHealth() == 3, "");
                player.setHealth(player.getMaxHealth());
            }
            case 1135 -> {
                check("cuts keep bleeding", bloodPigs.get(0).isDeadOrDying() || bloodPigs.get(0).getHealth() < bleedHp, bleedHp + " -> " + bloodPigs.get(0).getHealth());
                bloodPigs.get(0).discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
            }
            // ============================================================ Cursed Spirit Manipulation
            case 1145 -> {
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(40), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                player.setInvulnerable(true);
                d.spirits.clear();
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                csmCurse = spawn(com.jacob.jjk.registry.ModEntities.type(CurseType.GLUTTON), 5);
                Sorcery.tryUse(player, 1);
                check("a healthy curse can't be absorbed", d.absorbing == null, "");
                csmCurse.setHealth(csmCurse.getMaxHealth() * 0.2f);
                Sorcery.tryUse(player, 1);
                check("a beaten-down curse starts being absorbed", d.absorbing == csmCurse, "");
                for (int i = 0; i < com.jacob.jjk.innate.SpiritManipulation.ABSORB_TICKS; i++) com.jacob.jjk.innate.SpiritManipulation.tick(player, d);
                check("it's taken in whole and stored", d.spirits.contains("glutton") && csmCurse.isRemoved(), "stored " + d.spirits);
                int xp0 = d.xp;
                d.xp = Grades.XP_REQUIRED[1];   // Grade 3 for a moment
                var big = spawn(com.jacob.jjk.registry.ModEntities.type(CurseType.CINDER_DISASTER), 9);
                big.setHealth(1);
                check("a curse above your grade can't be taken in", com.jacob.jjk.innate.SpiritManipulation.absorbProblem(player, d, big) != null, "");
                big.discard();
                d.xp = xp0;
                // release it: it fights for you now
                Sorcery.tryUse(player, 2);
                var out = com.jacob.jjk.innate.SpiritManipulation.out(player);
                check("V releases it as your servant", out.size() == 1 && out.get(0).isServant() && out.get(0).master() == player && d.spirits.isEmpty(), "out " + out.size());
                if (!out.isEmpty()) {
                    csmServant = out.get(0);
                    check("your own blows pass through your servant", !csmServant.hurt(player.damageSources().playerAttack(player), 5), "");
                    csmHusk = spawn(EntityType.HUSK, 9);
                    csmHusk.setNoAi(false);
                    csmHusk.setTarget(player);
                }
            }
            case 1175 -> {
                check("your servant turns on what's after you", csmServant != null && csmServant.getTarget() == csmHusk, "target " + (csmServant == null ? null : csmServant.getTarget()));
                check("and never on you", csmServant != null && csmServant.getTarget() != player, "");
                if (csmServant != null) csmServant.hurt(level.damageSources().mobAttack(csmHusk), 100000);
            }
            case 1180 -> {
                check("a servant that's destroyed is gone for good", com.jacob.jjk.innate.SpiritManipulation.out(player).isEmpty() && d.spirits.isEmpty(), "");
                csmHusk.discard();
                d.spirits.add("fly_head");
                d.spiritSel = 0;
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                Sorcery.tryUse(player, 3);
                check("B calls released curses back in", com.jacob.jjk.innate.SpiritManipulation.out(player).isEmpty() && d.spirits.contains("fly_head"), "stored " + d.spirits);
                // Maximum: Uzumaki
                d.spirits.clear();
                for (int i = 0; i < 5; i++) d.spirits.add("fly_head");
                d.spirits.add("cinder_disaster");
                d.energy = d.maxEnergy();
                csmHusk = spawn(EntityType.HUSK, 10);
                Sorcery.tryUse(player, 3);
                check("with nothing out, B at Special Grade begins Maximum: Uzumaki", d.uzumaki > 0, "");
                for (int i = 0; i < com.jacob.jjk.innate.SpiritManipulation.UZUMAKI_TICKS; i++) com.jacob.jjk.innate.SpiritManipulation.tick(player, d);
                check("Uzumaki tears through what's in front", csmHusk.isDeadOrDying() || csmHusk.getHealth() < csmHusk.getMaxHealth(), "husk hp " + csmHusk.getHealth());
                check("it uses up every lesser curse, keeping the Special Grade one", d.spirits.equals(java.util.List.of("cinder_disaster")), "stored " + d.spirits);
                csmHusk.discard();
                // how many can be held, by grade
                check("curses held: 10 / 15 / 20 / 25 / 35 by grade", com.jacob.jjk.innate.SpiritManipulation.capacity(0) == 10 && com.jacob.jjk.innate.SpiritManipulation.capacity(1) == 15
                        && com.jacob.jjk.innate.SpiritManipulation.capacity(2) == 20 && com.jacob.jjk.innate.SpiritManipulation.capacity(3) == 25
                        && com.jacob.jjk.innate.SpiritManipulation.capacity(4) == 35, "");
                // the release wheel lets out the kind you point at
                d.spirits.clear();
                d.spirits.addAll(java.util.List.of("fly_head", "fly_head", "glutton", "lurker"));
                d.spiritSel = 0;
                d.energy = d.maxEnergy();
                com.jacob.jjk.innate.SpiritManipulation.releaseType(player, com.jacob.jjk.curse.CurseType.GLUTTON.ordinal());
                var wheelOut = com.jacob.jjk.innate.SpiritManipulation.out(player);
                check("the release wheel lets out the curse you pick", wheelOut.size() == 1 && wheelOut.get(0).curseType() == com.jacob.jjk.curse.CurseType.GLUTTON
                        && !d.spirits.contains("glutton") && d.spirits.size() == 3, "out " + wheelOut.size() + " stored " + d.spirits);
                com.jacob.jjk.innate.SpiritManipulation.recallAll(player, false);
                // hold V: everything at once
                d.spirits.clear();
                for (int i = 0; i < 12; i++) d.spirits.add(i % 2 == 0 ? "fly_head" : "lurker");
                d.energy = d.maxEnergy();
                com.jacob.jjk.innate.SpiritManipulation.mass(player, 1);
                check("holding V starts channelling", com.jacob.jjk.innate.SpiritManipulation.charging(player), "");
                com.jacob.jjk.innate.SpiritManipulation.mass(player, 2);
                check("finishing early releases nothing yet (the server keeps the time)", com.jacob.jjk.innate.SpiritManipulation.out(player).isEmpty() && d.spirits.size() == 12, "");
                com.jacob.jjk.innate.SpiritManipulation.mass(player, 1);
                com.jacob.jjk.innate.SpiritManipulation.CHARGING.put(player.getUUID(), level.getGameTime() - com.jacob.jjk.innate.SpiritManipulation.MASS_TICKS);
                com.jacob.jjk.innate.SpiritManipulation.mass(player, 2);
                check("after ten seconds every curse comes out at once (past the usual limit)", com.jacob.jjk.innate.SpiritManipulation.out(player).size() == 12 && d.spirits.isEmpty(),
                        "out " + com.jacob.jjk.innate.SpiritManipulation.out(player).size() + " stored " + d.spirits.size());
                check("all of them serve you", com.jacob.jjk.innate.SpiritManipulation.out(player).stream().allMatch(c -> c.isServant() && c.master() == player), "");
                float rampCe = d.energy;
                for (int i = 0; i < 40; i++) com.jacob.jjk.innate.SpiritManipulation.tick(player, d);
                check("the rampage costs nothing to keep out", d.energy >= rampCe && com.jacob.jjk.innate.SpiritManipulation.out(player).size() == 12, rampCe + " -> " + d.energy);
                com.jacob.jjk.innate.SpiritManipulation.RAMPAGE_UNTIL.put(player.getUUID(), level.getGameTime());
                com.jacob.jjk.innate.SpiritManipulation.tick(player, d);
                check("and when it's over they all sink back in", com.jacob.jjk.innate.SpiritManipulation.out(player).isEmpty() && d.spirits.size() == 12, "stored " + d.spirits.size());
                d.spirits.clear();
                for (int i = 0; i < 12; i++) d.spirits.add(i % 2 == 0 ? "fly_head" : "lurker");
                d.energy = d.maxEnergy();
                com.jacob.jjk.innate.SpiritManipulation.releaseAll(player, d);
                com.jacob.jjk.innate.SpiritManipulation.recallAll(player, false);
                check("and B calls them all back", d.spirits.size() == 12 && com.jacob.jjk.innate.SpiritManipulation.out(player).isEmpty(), "stored " + d.spirits.size());
                d.energy = 40;
                com.jacob.jjk.innate.SpiritManipulation.releaseAll(player, d);
                int poorOut = com.jacob.jjk.innate.SpiritManipulation.out(player).size();
                check("with little cursed energy only what it pays for comes out (half price each)", poorOut > 0 && poorOut < 12 && d.spirits.size() == 12 - poorOut, "out " + poorOut);
                com.jacob.jjk.innate.SpiritManipulation.recallAll(player, false);
                player.setInvulnerable(false);
                d.spirits.clear();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
            }
            // ============================================================ Idle Transfiguration
            case 1235 -> {
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(40), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.IDLE_TRANSFIGURATION);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                var h = spawn(EntityType.HUSK, 2.5);
                float hp = h.getHealth();
                Sorcery.tryUse(player, 1);
                check("Soul Touch hurts and transfigures what you touch", h.getHealth() < hp && h.hasEffect(com.jacob.jjk.registry.ModEffects.TRANSFIGURED), "hp " + hp + " -> " + h.getHealth());
                h.setHealth(h.getMaxHealth() * 0.4f);
                h.invulnerableTime = 0;
                com.jacob.jjk.innate.IdleTransfiguration.soulHit(player, h, 1, 2);
                check("a weakened, fully transfigured mob is reshaped and dies", h.isDeadOrDying(), "hp " + h.getHealth());
                java.util.List<net.minecraft.world.entity.LivingEntity> ring = new java.util.ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    var pg = EntityType.PIG.create(level);
                    pg.moveTo(0.5 + 2.5 * Math.cos(i * 2.1), 200, 0.5 + 2.5 * Math.sin(i * 2.1), 0, 0);
                    pg.setNoAi(true);
                    level.addFreshEntity(pg);
                    ring.add(pg);
                }
                var hit = com.jacob.jjk.innate.IdleTransfiguration.repel(player, d);
                check("Body Repel hits everything around you", hit.containsAll(ring), "hit " + hit.size());
                for (var r : ring) r.discard();
                player.setHealth(10);
                d.energy = d.maxEnergy();
                Sorcery.tryUse(player, 2);
                check("reshaping your own soul heals you", player.getHealth() > 10, "hp " + player.getHealth());
                player.setHealth(player.getMaxHealth());
            }
            // ============================================================ Projection Sorcery
            case 1245 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.PROJECTION_SORCERY);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                var pg = spawn(EntityType.PIG, 2.0);
                sturdy(pg);
                Sorcery.tryUse(player, 2);
                check("V starts a planned dash", com.jacob.jjk.innate.ProjectionSorcery.dashing(player), "");
                for (int i = 0; i < 6; i++) com.jacob.jjk.innate.ProjectionSorcery.tick(player, d);
                check("anything touched mid-dash is frozen in a frame", pg.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                for (int i = 0; i < 4; i++) com.jacob.jjk.innate.ProjectionSorcery.tick(player, d);
                Sorcery.tryUse(player, 2);
                check("pressing again on the beat chains a second dash", com.jacob.jjk.innate.ProjectionSorcery.chain(player) == 2, "chain " + com.jacob.jjk.innate.ProjectionSorcery.chain(player));
                for (int i = 0; i < 6; i++) com.jacob.jjk.innate.ProjectionSorcery.tick(player, d);
                Sorcery.tryUse(player, 2);
                check("pressing off the beat freezes you instead", com.jacob.jjk.innate.ProjectionSorcery.chain(player) == 0 && player.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                player.removeEffect(com.jacob.jjk.registry.ModEffects.STUNNED);
                pg.discard();
                java.util.Arrays.fill(d.innateCd, 0);
                Sorcery.tryUse(player, 1);
                var pg2 = spawn(EntityType.PIG, 2.0);
                com.jacob.jjk.innate.ProjectionSorcery.onMelee(player, pg2);
                check("a frame-touch freezes the next thing you hit", pg2.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                pg2.discard();
                for (int i = 0; i < 20; i++) com.jacob.jjk.innate.ProjectionSorcery.tick(player, d);
            }
            // ============================================================ Disaster Flames
            case 1260 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.DISASTER_FLAMES);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                flHusk = spawn(EntityType.HUSK, 6.5);
                flHp = flHusk.getHealth();
                com.jacob.jjk.innate.DisasterFlames.eruption(player, flHusk.position());
                flPig = spawn(EntityType.PIG, 3.0);
                var wave = com.jacob.jjk.innate.DisasterFlames.flameWave(player);
                check("Flame Wave burns what's in front of you", wave.contains(flPig) && flPig.isOnFire(), "");
                flPig.discard();
                flSheep = spawn(EntityType.SHEEP, 14.5);
                flSheepHp = flSheep.getHealth();
                com.jacob.jjk.innate.DisasterFlames.meteor(player, flSheep.position());
            }
            case 1280 -> {
                check("the ground erupts under the target", flHusk.getHealth() < flHp && flHusk.isOnFire(), "hp " + flHp + " -> " + flHusk.getHealth());
                flHusk.discard();
                java.util.Arrays.fill(d.innateCd, 0);
                flHusk = spawn(EntityType.HUSK, 8.5);
                flHp = flHusk.getHealth();
                Sorcery.tryUse(player, 1);
            }
            case 1305 -> {
                check("Ember Insects hunt down their target", flHusk.getHealth() < flHp, "hp " + flHp + " -> " + flHusk.getHealth());
                check("Maximum: Meteor lands on its target", flSheep.isDeadOrDying() || flSheep.getHealth() < flSheepHp, "hp " + flSheep.getHealth());
                flHusk.discard();
                flSheep.discard();
                // ============================================================ Ice Formation
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.ICE_FORMATION);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                java.util.Arrays.fill(d.innateCd, 0);
                var pg = spawn(EntityType.PIG, 4.0);
                var hit = com.jacob.jjk.innate.IceFormation.frost(player, d);
                check("Frost Calm slows and frosts what's in front", hit.contains(pg) && pg.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN) && pg.getTicksFrozen() > 0, "");
                pg.discard();
                flHusk = spawn(EntityType.HUSK, 5.5);
                flHp = flHusk.getHealth();
                com.jacob.jjk.innate.IceFormation.spikes(player);
                java.util.Arrays.fill(d.innateCd, 0);
            }
            case 1315 -> {
                check("ice spikes burst up under what's in the line", flHusk.getHealth() < flHp, "hp " + flHp + " -> " + flHusk.getHealth());
                flHusk.discard();
                flSheep = spawn(EntityType.SHEEP, 9.5);   // (after the spikes, which would have killed it)
                Sorcery.tryUse(player, 3);
                check("Encase locks the target in ice", flSheep.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                flSheep.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
            }
            // ================================================================ Domain Expansion
            case 1330 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.DISASTER_FLAMES);
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                d.energy = d.maxEnergy();
                d.domainReadyAt = 0;
                d.burnoutUntil = 0;
                player.setHealth(player.getMaxHealth());
                Sorcery.tryUse(player, 4);
                check("Domain Expansion refuses at full health (a last resort)", !com.jacob.jjk.domain.Domains.casting(player), "");
                player.setHealth(player.getMaxHealth() * 0.4f);
                Sorcery.tryUse(player, 4);
                check("below half health the hand sign starts", com.jacob.jjk.domain.Domains.casting(player), "");
                com.jacob.jjk.domain.Domains.onHurt(player, 5);
                check("a solid hit breaks the hand sign", !com.jacob.jjk.domain.Domains.casting(player) && d.domainReadyAt > level.getGameTime(), "");
                d.domainReadyAt = 0;
                d.energy = d.maxEnergy();
                dmHusk = spawn(EntityType.HUSK, 5.5);
                dmHp = dmHusk.getHealth();
                dmPig = spawn(EntityType.PIG, 32);
                Sorcery.tryUse(player, 4);
            }
            case 1355 -> check("Disaster Flames domain is still forming", com.jacob.jjk.domain.Domains.casting(player), "");
            case 1380 -> {
                var a = com.jacob.jjk.domain.Domains.owned(player);
                check("the domain opens after the sign", a != null && !com.jacob.jjk.domain.Domains.casting(player), "");
                check("it took 70% of the caster's cursed energy", d.energy <= d.maxEnergy() * 0.31f, "energy " + d.energy);
            }
            case 1405 -> {
                var a = com.jacob.jjk.domain.Domains.owned(player);
                var arena = level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM);
                check("the barrier closes and the domain takes hold", a != null && a.inside, "");
                var h = arena == null ? null : arena.getEntity(dmHusk.getUUID());
                check("the husk inside the barrier is pulled in with them", h != null && h.isAlive(), "");
                check("the pig outside the barrier is left behind", dmPig.level() == level && !dmPig.isRemoved(), "");
                int walls = 0;
                if (a != null) for (var b : a.shell) if (level.getBlockState(b).is(com.jacob.jjk.registry.ModBlocks.DOMAIN_BARRIER.get())) walls++;
                dmShell = a == null ? java.util.List.of() : new java.util.ArrayList<>(a.shell);
                check("a barrier dome stands in the world where it was cast", walls > 200, walls + " blocks");
            }
            case 1460 -> {
                var arena = level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM);
                var h = arena == null ? null : arena.getEntity(dmHusk.getUUID());
                check("the volcano's sure-hit burns the husk", h instanceof net.minecraft.world.entity.LivingEntity l && (l.getHealth() < dmHp || !l.isAlive()), h instanceof net.minecraft.world.entity.LivingEntity l ? "hp " + l.getHealth() : "gone");
                check("the caster is untouched by their own fire", player.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE), "");
                var a = com.jacob.jjk.domain.Domains.owned(player);
                if (a != null) {
                    float before = a.barrier;
                    boolean hitOut = com.jacob.jjk.domain.Domains.impact(level, a.center.add(com.jacob.jjk.domain.Domains.SHELL + 1.5, 1, 0), 2, 30, null);
                    check("a technique landing just outside the barrier damages it", hitOut && Math.abs(before - 30 - a.barrier) < 0.01f, before + " -> " + a.barrier);
                    float mid = a.barrier;
                    boolean hitIn = com.jacob.jjk.domain.Domains.impact(level, a.center.add(2, 1, 0), 6, 30, null);
                    check("but nothing from deep inside the dome reaches it", !hitIn && a.barrier == mid, "");
                    boolean far = com.jacob.jjk.domain.Domains.impact(level, a.center.add(40, 1, 0), 3, 30, null);
                    check("and a blast far away misses it", !far && a.barrier == mid, "");
                    com.jacob.jjk.domain.Domains.hitBarrier(a, null, a.shell.get(0), 10000);
                }
            }
            case 1465 -> {
                check("breaking the barrier from outside collapses the domain", com.jacob.jjk.domain.Domains.owned(player) == null, "");
                check("the arena is built in the domain's own space", level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM).getBlockState(com.jacob.jjk.domain.DomainArena.center(com.jacob.jjk.domain.DomainType.COFFIN_OF_THE_IRON_MOUNTAIN, 0).below()).isSolid(), "");
                var h = level.getEntity(dmHusk.getUUID());
                check("the husk comes back out too", h != null && h.level() == level, "");
                if (h != null) h.discard();
                int walls = 0;
                for (var b : dmShell) if (level.getBlockState(b).is(com.jacob.jjk.registry.ModBlocks.DOMAIN_BARRIER.get())) walls++;
                check("the barrier is taken down", walls == 0 && !dmShell.isEmpty(), walls + " left");
                check("the caster's technique is burnt out", d.burnoutUntil > level.getGameTime(), "");
                check("and the domain needs minutes to recover", d.domainReadyAt > level.getGameTime() + 4000, "");
                dmPig.discard();
                // ---------------------------------------------------------------- Simple Domain
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.BOOGIE_WOOGIE);
                d.energy = d.maxEnergy();
                d.simpleReadyAt = 0;
                Sorcery.tryUse(player, 4);
                check("a technique with no domain raises a Simple Domain instead", com.jacob.jjk.domain.SimpleDomain.active(player), "");
                check("a Simple Domain keeps sure-hits off you", com.jacob.jjk.domain.DomainEffects.immune(player), "");
                dmZombie = spawn(EntityType.ZOMBIE, 2.2);
                dmHp = dmZombie.getHealth();
            }
            case 1480 -> {
                check("anything hostile stepping inside it is cut down", dmZombie.getHealth() < dmHp, "hp " + dmHp + " -> " + dmZombie.getHealth());
                dmZombie.discard();
                float before = d.energy;
                Sorcery.tryUse(player, 4);
                check("pressing again drops it", !com.jacob.jjk.domain.SimpleDomain.active(player) && d.simpleReadyAt > level.getGameTime(), "");
                check("holding it cost cursed energy", before < d.maxEnergy(), "");
                // ---------------------------------------------------------------- Infinite Void
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
                d.burnoutUntil = 0;
                d.domainReadyAt = 0;
                d.energy = d.maxEnergy();
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                dmHusk = spawn(EntityType.HUSK, 6.5);
                com.jacob.jjk.domain.Domains.forceExpand(player);
            }
            case 1530 -> {
                var arena = level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM);
                var h = arena == null ? null : arena.getEntity(dmHusk.getUUID());
                check("the Infinite Void freezes everyone caught in it", h instanceof net.minecraft.world.entity.LivingEntity l && l.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                check("but not its caster", !player.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                player.setHealth(0);   // (the test player can't take damage; this is the same as going down)
            }
            case 1540 -> {
                check("the domain collapses when its caster goes down", com.jacob.jjk.domain.Domains.owned(player) == null, "");
                var h = level.getEntity(dmHusk.getUUID());
                check("and lets its prisoners go", h != null && !(h instanceof net.minecraft.world.entity.LivingEntity l && l.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED)), "");
                if (h != null) h.discard();
                player.setHealth(player.getMaxHealth());
                d.burnoutUntil = 0;
                d.domainReadyAt = 0;
            }
            // ================================================================ Reverse Cursed Technique
            case 1550 -> {
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
                d.rctAwakened = false;
                d.energy = d.maxEnergy();
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                player.setHealth(player.getMaxHealth());
                com.jacob.jjk.sorcery.Rct.start(player);
                check("Reverse Cursed Technique can't be used before it's understood", !com.jacob.jjk.sorcery.Rct.active(player), "");
                var foe = spawn(EntityType.ZOMBIE, 30);
                player.setHealth(player.getMaxHealth() * 0.5f);
                check("half health isn't death's door", !com.jacob.jjk.sorcery.Rct.canAwaken(player, d, foe), "");
                player.setHealth(player.getMaxHealth() * 0.15f);
                check("no awakening without someone to fight", !com.jacob.jjk.sorcery.Rct.canAwaken(player, d, null), "");
                d.energy = d.maxEnergy() * 0.1f;
                check("no awakening with nothing left in the tank", !com.jacob.jjk.sorcery.Rct.canAwaken(player, d, foe), "");
                d.energy = d.maxEnergy();
                check("at death's door, in a fight, with energy left, it can click", com.jacob.jjk.sorcery.Rct.canAwaken(player, d, foe), "");
                float hp = player.getHealth();
                com.jacob.jjk.sorcery.Rct.awaken(player, d);
                check("awakening it is permanent and gives a first spark of healing", d.rctAwakened && player.getHealth() > hp, "");
                foe.discard();
                player.setHealth(player.getMaxHealth() * 0.3f);
                rctHp = player.getHealth();
                rctCe = d.energy;
                d.burnoutUntil = level.getGameTime() + 400;
                rctBurn = d.burnoutUntil;
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jacob.jjk.registry.ModEffects.BLEEDING, 200, 0));
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.jacob.jjk.registry.ModEffects.TRANSFIGURED, 200, 0));
                com.jacob.jjk.sorcery.Rct.start(player);
                check("once understood, it channels", com.jacob.jjk.sorcery.Rct.active(player), "");
            }
            case 1570 -> {
                float healed = player.getHealth() - rctHp, spent = rctCe - d.energy;
                float rate = com.jacob.jjk.sorcery.Rct.rate(d.grade(), d.sixEyes);
                check("it heals at its rate", healed > rate * 0.8f && healed < rate * 1.2f, "healed " + healed + " in 1s, rate " + rate);
                check("for twice the energy (half with the Six Eyes)", spent >= healed * (d.sixEyes ? 1 : 2) * 0.9f, "spent " + spent + " for " + healed);
                check("it mends a burnt-out technique three times as fast", rctBurn - d.burnoutUntil >= 38, "burnout cut by " + (rctBurn - d.burnoutUntil));
                check("it closes bleeding wounds", !player.hasEffect(com.jacob.jjk.registry.ModEffects.BLEEDING), "");
                check("but it can't mend the soul", player.hasEffect(com.jacob.jjk.registry.ModEffects.TRANSFIGURED), "");
                check("channelling slows you", player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "");
                Sorcery.tryUse(player, 0);
                check("using a technique breaks the channel", !com.jacob.jjk.sorcery.Rct.active(player), "");
                player.removeEffect(com.jacob.jjk.registry.ModEffects.TRANSFIGURED);
                d.burnoutUntil = 0;
                d.cooldowns[0] = 0;
                // a Special Grade puts it out: into a curse, it burns
                @SuppressWarnings("unchecked")
                var ct = (EntityType<? extends CurseEntity>) com.jacob.jjk.registry.ModEntities.CURSES.get(com.jacob.jjk.curse.CurseType.LURKER).get();
                rctCurse = ct.create(level);
                rctCurse.moveTo(0.5, 200, 3.5, 180, 0);
                rctCurse.setNoAi(true);
                level.addFreshEntity(rctCurse);
                sturdy(rctCurse);   // so it survives long enough to see the output
                rctCurseHp = rctCurse.getHealth();
                player.moveTo(0.5, 200, 0.5, 0f, 10f);
                d.energy = d.maxEnergy();
                com.jacob.jjk.sorcery.Rct.start(player);
            }
            case 1600 -> {
                check("put out into a curse, positive energy burns it", rctCurse.getHealth() < rctCurseHp || !rctCurse.isAlive(), "hp " + rctCurseHp + " -> " + rctCurse.getHealth());
                check("and it's shown as output", com.jacob.jjk.sorcery.Rct.outputting(player), "");
                Sorcery.tryUse(player, 6);
                check("letting go of the key stops it", !com.jacob.jjk.sorcery.Rct.active(player), "");
                rctCurse.discard();
                player.setHealth(player.getMaxHealth());
            }
            // ================================================================ Cursed sites
            case 1555 -> {   // load the build sites' chunks (and their entities) a few ticks ahead
                for (int ox : new int[]{64, 128, 192, 256})
                    for (int cx = (ox - 28) >> 4; cx <= (ox + 28) >> 4; cx++)
                        for (int cz = (64 - 28) >> 4; cz <= (64 + 28) >> 4; cz++) level.setChunkForced(cx, cz, true);
                for (int cx = (64 - 28) >> 4; cx <= (64 + 28) >> 4; cx++)
                    for (int cz = (160 - 28) >> 4; cz <= (160 + 28) >> 4; cz++) level.setChunkForced(cx, cz, true);
            }
            case 1610 -> {
                var structures = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
                for (String k : new String[]{"shrine", "school", "womb", "sanctum"})
                    check("the cursed " + k + " is registered as a structure", structures.containsKey(JJKMod.id("cursed_" + k)), "");
                var tables = level.getServer().reloadableRegistries();
                for (String t : new String[]{"shrine_cache", "shrine_offering", "school_cache", "school_offering", "womb_cache", "womb_offering", "sanctum_cache", "sanctum_offering"}) {
                    var lt = tables.getLootTable(com.jacob.jjk.world.CursedSitePiece.Site.table(t));
                    check("loot table " + t + " loads", lt != net.minecraft.world.level.storage.loot.LootTable.EMPTY, "");
                }
                var tm = level.getServer().getStructureManager();
                for (String t : new String[]{"shrine", "school", "womb", "sanctum_0", "sanctum_1", "sanctum_2", "sanctum_3"})
                    check("the " + t + " template loads", tm.get(JJKMod.id(t)).isPresent(), "");
                {   // a site turned a quarter still has its seal, and nothing of it is lost to the turn
                    BlockPos o = new BlockPos(64, 199, 160);
                    var piece = new com.jacob.jjk.world.CursedSitePiece(com.jacob.jjk.world.SiteKind.SHRINE, o, 7L, 1, 0);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, piece.getBoundingBox(), new net.minecraft.world.level.ChunkPos(o), o);
                    int seals = 0;
                    for (BlockPos q : BlockPos.betweenClosed(o.offset(-45, -4, -45), o.offset(45, 24, 45)))
                        if (level.getBlockEntity(q) instanceof com.jacob.jjk.world.CurseSealBlockEntity) seals++;
                    check("a turned shrine keeps its one seal", seals == 1, seals + " seals");
                }
                Object[][] sites = {{com.jacob.jjk.world.SiteKind.SHRINE, new BlockPos(64, 199, 64), new int[]{0, 3, 6}},
                        {com.jacob.jjk.world.SiteKind.SCHOOL, new BlockPos(164, 199, 64), new int[]{0, 2, -1}},
                        {com.jacob.jjk.world.SiteKind.WOMB, new BlockPos(264, 236, 64), new int[]{0, -35, 0}},
                        {com.jacob.jjk.world.SiteKind.SANCTUM, new BlockPos(364, 199, 64), new int[]{0, 3, 0}}};
                for (Object[] site : sites) {
                    var kind = (com.jacob.jjk.world.SiteKind) site[0];
                    BlockPos o = (BlockPos) site[1];
                    int[] sp = (int[]) site[2];
                    var piece = new com.jacob.jjk.world.CursedSitePiece(kind, o, 12345L + kind.ordinal(), 0, 0);
                    piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, piece.getBoundingBox(), new net.minecraft.world.level.ChunkPos(o), o);
                    BlockPos sealAt = o.offset(sp[0], sp[1], sp[2]);
                    for (BlockPos q : BlockPos.betweenClosed(o.offset(-45, -45, -45), o.offset(45, 30, 45)))
                        if (level.getBlockEntity(q) instanceof com.jacob.jjk.world.CurseSealBlockEntity) { sealAt = q.immutable(); break; }
                    var be = level.getBlockEntity(sealAt);
                    check("the " + kind.id + " is built with its seal at the heart", be instanceof com.jacob.jjk.world.CurseSealBlockEntity, level.getBlockState(sealAt).toString());
                    if (be instanceof com.jacob.jjk.world.CurseSealBlockEntity seal) {
                        seal.wakeForTest(level);
                        java.util.List<net.minecraft.world.entity.Entity> out = new java.util.ArrayList<>();
                        for (var id : seal.held()) { var e = level.getEntity(id); if (e != null) out.add(e); }
                        check("waking the " + kind.id + "'s seal lets its curses out", seal.woken() && out.size() >= 2 && out.stream().allMatch(e -> e instanceof CurseEntity), out.size() + " out");
                        if (kind == com.jacob.jjk.world.SiteKind.WOMB)
                            check("the womb holds a Finger Bearer", out.stream().anyMatch(e -> e instanceof com.jacob.jjk.curse.FingerBearerEntity), "");
                        if (kind == com.jacob.jjk.world.SiteKind.SANCTUM)
                            check("the sanctum holds its Disaster", out.stream().anyMatch(e -> e instanceof com.jacob.jjk.curse.CinderDisasterEntity), "");
                        seal.tickForTest(level);
                        check("no offering while its curses live", level.getBlockState(sealAt).getBlock() != net.minecraft.world.level.block.Blocks.CHEST, "");
                        out.forEach(net.minecraft.world.entity.Entity::discard);
                        seal.tickForTest(level);
                        check("once they're exorcised, the " + kind.id + "'s offering appears", level.getBlockState(sealAt).is(net.minecraft.world.level.block.Blocks.CHEST), "");
                    }
                }
            }
            // ================================================================ cursed energy sensing
            case 1690 -> {
                int[] want = {8, 16, 32, 64, 128};
                int[] xps = Grades.XP_REQUIRED;
                boolean ranges = true;
                for (int g = 0; g < 5; g++) {
                    d.xp = xps[g];
                    ranges &= com.jacob.jjk.sorcery.CeSense.range(d) == want[g];
                }
                check("sensing range doubles each grade, 8 to 128 blocks", ranges, "");
                d.restriction = com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                check("a body-restricted player can't sense", com.jacob.jjk.sorcery.CeSense.range(d) == 0, "");
                d.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                // grade 4 (8 blocks): a curse 6 away is felt, one 12 away isn't
                d.xp = 0;
                player.moveTo(20.5, 200, 10.5, 0, 0);
                senseNear = add(CurseType.LURKER, 20.5, 16.5, 0, true);
                senseFar = add(CurseType.LURKER, 20.5, 22.5, 0, true);
            }
            case 1692 -> {
                var got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("a Grade 4 senses a curse 6 blocks away", has(got, senseNear.getId(), com.jacob.jjk.sorcery.CeSense.CURSE), "");
                check("but not one 12 blocks away", !has(got, senseFar.getId(), -1), "");
                d.xp = Grades.XP_REQUIRED[1];
                check("at Grade 3 (16 blocks) it does", has(com.jacob.jjk.sorcery.CeSense.compute(player, true), senseFar.getId(), com.jacob.jjk.sorcery.CeSense.CURSE), "");
                senseNear.discard();
                senseFar.discard();
                // objects: a cursed tool on the ground, a zombie holding one, a zombie holding a stick, a finger in a chest
                d.xp = Grades.XP_REQUIRED[Grades.SPECIAL];
                senseItem = new net.minecraft.world.entity.item.ItemEntity(level, 24.5, 200, 12.5, new net.minecraft.world.item.ItemStack(ModItems.SLAUGHTER_DEMON.get()));
                senseItem.setNoGravity(true);
                level.addFreshEntity(senseItem);
                senseArmed = EntityType.ZOMBIE.create(level);
                senseArmed.moveTo(16.5, 200, 12.5, 0, 0);
                senseArmed.setNoAi(true);
                senseArmed.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(ModItems.KAMUTOKE.get()));
                level.addFreshEntity(senseArmed);
                senseStick = EntityType.ZOMBIE.create(level);
                senseStick.moveTo(16.5, 200, 8.5, 0, 0);
                senseStick.setNoAi(true);
                senseStick.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK));
                level.addFreshEntity(senseStick);
                level.setBlock(new BlockPos(26, 200, 14), Blocks.CHEST.defaultBlockState(), 3);
                level.setBlock(new BlockPos(30, 200, 14), Blocks.CHEST.defaultBlockState(), 3);
                ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(new BlockPos(26, 200, 14))).setItem(4, new net.minecraft.world.item.ItemStack(ModItems.SUKUNA_FINGER.get()));
                ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(new BlockPos(30, 200, 14))).setItem(4, new net.minecraft.world.item.ItemStack(ModItems.SPLIT_SOUL_KATANA.get()));
                tester2 = FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000c0df"), "jjk_tester2"));
                tester2.moveTo(20.5, 200, 6.5, 0, 0);
                level.addFreshEntity(tester2);
            }
            case 1694 -> {
                var got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("a cursed tool lying on the ground is sensed", has(got, senseItem.getId(), com.jacob.jjk.sorcery.CeSense.OBJECT), "");
                check("so is one in a mob's hand", has(got, senseArmed.getId(), com.jacob.jjk.sorcery.CeSense.OBJECT), "");
                check("an ordinary mob isn't", !has(got, senseStick.getId(), -1), "");
                check("a Sukuna Finger in a chest is sensed", hasBlock(got, new BlockPos(26, 200, 14)), "");
                check("a cursed tool in a chest isn't", !hasBlock(got, new BlockPos(30, 200, 14)), "");
                var d2 = Sorcery.data(tester2);
                d2.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                check("a sorcerer with cursed energy is sensed", com.jacob.jjk.sorcery.CeSense.kindOf(tester2) == com.jacob.jjk.sorcery.CeSense.PLAYER, "");
                d2.restriction = com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                check("a body-restricted player isn't", com.jacob.jjk.sorcery.CeSense.kindOf(tester2) == -1, "");
                tester2.getInventory().setItem(20, new net.minecraft.world.item.ItemStack(ModItems.SUKUNA_FINGER.get()));
                check("unless they carry a Sukuna Finger anywhere", com.jacob.jjk.sorcery.CeSense.kindOf(tester2) == com.jacob.jjk.sorcery.CeSense.FINGER, "");
                var worm = new net.minecraft.world.item.ItemStack(ModItems.INVENTORY_CURSE.get());
                worm.set(net.minecraft.core.component.DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(
                        java.util.List.of(new net.minecraft.world.item.ItemStack(ModItems.SUKUNA_FINGER.get()), new net.minecraft.world.item.ItemStack(ModItems.KAMUTOKE.get()))));
                tester2.getInventory().setItem(20, worm);
                check("a finger or tool swallowed by the Inventory Curse gives off nothing", com.jacob.jjk.sorcery.CeSense.kindOf(tester2) == -1, "");
                tester2.getInventory().setItem(21, new net.minecraft.world.item.ItemStack(ModItems.SLAUGHTER_DEMON.get()));
                check("a cursed tool anywhere in their pack gives them away", com.jacob.jjk.sorcery.CeSense.kindOf(tester2) == com.jacob.jjk.sorcery.CeSense.OBJECT, "");
                // ...but only from half range: a Grade 2 (32 blocks) feels them at 12 blocks, not at 20
                d.xp = Grades.XP_REQUIRED[2];
                tester2.moveTo(20.5, 200, 22.5, 0, 0);
                boolean near = has(com.jacob.jjk.sorcery.CeSense.compute(player, true), tester2.getId(), com.jacob.jjk.sorcery.CeSense.OBJECT);
                tester2.moveTo(20.5, 200, 30.5, 0, 0);
                boolean far = has(com.jacob.jjk.sorcery.CeSense.compute(player, true), tester2.getId(), -1);
                check("a restricted player carrying a cursed tool is felt at half range", near && !far, "12 blocks " + near + ", 20 blocks " + far);
                d.xp = Grades.XP_REQUIRED[Grades.SPECIAL];
                tester2.getInventory().setItem(20, net.minecraft.world.item.ItemStack.EMPTY);
                tester2.getInventory().setItem(21, net.minecraft.world.item.ItemStack.EMPTY);
                d2.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                senseItem.discard();
                senseArmed.discard();
                senseStick.discard();
                level.setBlock(new BlockPos(30, 200, 14), Blocks.AIR.defaultBlockState(), 3);
            }
            // ================================================================ Concealment Barrier
            case 1696 -> {
                // barrier at (26, 201, 18); the finger chest is at (26, 200, 14), a curse at (22, 200, 18).
                // The owner (tester2) stands by it; the senser (player) watches from 30 blocks away.
                senseNear = add(CurseType.LURKER, 22.5, 18.5, 0, true);
                com.jacob.jjk.world.Concealment.EXTRA_PLAYERS.put(tester2.getUUID(), tester2);
                tester2.moveTo(26.5, 200, 22.5, 0, 0);
                player.moveTo(26.5, 200, 48.5, 0, 0);
                check("before any barrier, the base is sensed from outside",
                        has(com.jacob.jjk.sorcery.CeSense.compute(player, true), senseNear.getId(), com.jacob.jjk.sorcery.CeSense.CURSE), "");
                BlockPos b = new BlockPos(26, 201, 18);
                level.setBlock(b, com.jacob.jjk.registry.ModBlocks.CONCEALMENT_BARRIER.get().defaultBlockState(), 3);
                ((com.jacob.jjk.world.ConcealmentBarrierBlockEntity) level.getBlockEntity(b)).setOwner(tester2);
                com.jacob.jjk.world.Concealment.refresh(level.getServer());
                var d2 = Sorcery.data(tester2);
                float full = Grades.maxEnergy(d2.grade(), d2.fingers);
                check("with its owner inside, the barrier is active (and lit)", com.jacob.jjk.world.Concealment.isActive(level.dimension(), b)
                        && level.getBlockState(b).getValue(com.jacob.jjk.world.ConcealmentBarrierBlock.LIT), "");
                check("and its owner's max cursed energy is 20% lower", d2.concealing && Math.abs(d2.maxEnergy() - full * 0.8f) < 0.01f, d2.maxEnergy() + " of " + full);
                var got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("an active barrier hides the curse from outside", !has(got, senseNear.getId(), -1), "");
                check("and the finger in the chest", !hasBlock(got, new BlockPos(26, 200, 14)), "");
                player.moveTo(26.5, 200, 36.5, 0, 0);
                got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("someone inside the barrier senses normally", has(got, senseNear.getId(), com.jacob.jjk.sorcery.CeSense.CURSE) && hasBlock(got, new BlockPos(26, 200, 14)), "");
                player.moveTo(26.5, 200, 48.5, 0, 0);
                // the owner walks off: dormant
                tester2.moveTo(26.5, 200, 50.5, 0, 0);
                com.jacob.jjk.world.Concealment.refresh(level.getServer());
                got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("with its owner gone, it goes dormant and their cursed energy is whole again",
                        !com.jacob.jjk.world.Concealment.isActive(level.dimension(), b) && !d2.concealing && Math.abs(d2.maxEnergy() - full) < 0.01f, "");
                check("a dormant barrier lets the curse be sensed", has(got, senseNear.getId(), com.jacob.jjk.sorcery.CeSense.CURSE), "");
                check("but still hides the finger stored by it", !hasBlock(got, new BlockPos(26, 200, 14)), "");
                // one active barrier per player
                tester2.moveTo(26.5, 200, 22.5, 0, 0);
                BlockPos b2 = new BlockPos(28, 201, 22);
                level.setBlock(b2, com.jacob.jjk.registry.ModBlocks.CONCEALMENT_BARRIER.get().defaultBlockState(), 3);
                ((com.jacob.jjk.world.ConcealmentBarrierBlockEntity) level.getBlockEntity(b2)).setOwner(tester2);
                com.jacob.jjk.world.Concealment.refresh(level.getServer());
                check("a player has one active barrier at a time",
                        com.jacob.jjk.world.Concealment.isActive(level.dimension(), b) != com.jacob.jjk.world.Concealment.isActive(level.dimension(), b2), "");
                level.setBlock(b2, Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(b, Blocks.AIR.defaultBlockState(), 3);
                got = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("breaking the barrier ends it at once", !d2.concealing && has(got, senseNear.getId(), com.jacob.jjk.sorcery.CeSense.CURSE)
                        && hasBlock(got, new BlockPos(26, 200, 14)), "");
                senseNear.discard();
                level.setBlock(new BlockPos(26, 200, 14), Blocks.AIR.defaultBlockState(), 3);
                com.jacob.jjk.world.Concealment.EXTRA_PLAYERS.remove(tester2.getUUID());
                tester2.discard();
            }
            // ================================================================ effect durations
            case 1700 -> {
                effPig = pig(20.5, 30.5);
                sturdy(effPig);   // (jujutsu damage-over-time is multiplied against mobs: see Grades.PVE)
                com.jacob.jjk.registry.ModEffects.bleed(effPig, player);
                var bl = effPig.getEffect(com.jacob.jjk.registry.ModEffects.BLEEDING);
                check("Bleeding lasts 5s", bl != null && bl.getDuration() == 100 && bl.getAmplifier() == 0, bl == null ? "none" : bl.getDuration() + "t");
                effPig2 = pig(16.5, 30.5);
                sturdy(effPig2);
                for (int i = 0; i < 4; i++) com.jacob.jjk.registry.ModEffects.transfigure(effPig2, player, 1);
                var tf = effPig2.getEffect(com.jacob.jjk.registry.ModEffects.TRANSFIGURED);
                check("Transfigured stacks to three at most, for 6s", tf != null && tf.getAmplifier() == 2 && tf.getDuration() == 120, tf == null ? "none" : tf.getAmplifier() + "/" + tf.getDuration());
                stunPig = pig(12.5, 30.5);
                com.jacob.jjk.sorcery.Stun.apply(stunPig, 20, player);
            }
            case 1741 -> {
                float pv = Grades.pve(Sorcery.data(player).grade()) * com.jacob.jjk.sorcery.TechniqueResistance.SCALE;   // a pig: a third of a technique
                float lost = (200 - effPig.getHealth()) / pv;
                check("Bleeding does 1 a second (hits at 0, 1 and 2s)", Math.abs(lost - 3f) < 0.02f, lost + " in 2s (before the x" + pv + " against mobs)");
                com.jacob.jjk.registry.ModEffects.bleed(effPig, player);
                var bl = effPig.getEffect(com.jacob.jjk.registry.ModEffects.BLEEDING);
                check("a new cut resets Bleeding without stacking", bl != null && bl.getDuration() == 100 && bl.getAmplifier() == 0, "");
                float tlost = (200 - effPig2.getHealth()) / pv;
                check("Transfigured does 0.5 a second per stack (1.5 at three, hits at 0, 1 and 2s)", Math.abs(tlost - 4.5f) < 0.02f, tlost + " in 2s (before the multiplier)");
                com.jacob.jjk.registry.ModEffects.transfigure(effPig2, player, 1);
                var tf = effPig2.getEffect(com.jacob.jjk.registry.ModEffects.TRANSFIGURED);
                check("each new stack restarts Transfigured's 6s", tf != null && tf.getDuration() == 120, tf == null ? "none" : "" + tf.getDuration());
                effPig.discard();
                effPig2.discard();
            }
            case 1750 -> check("a stun leaves 2s of immunity", com.jacob.jjk.sorcery.Stun.apply(stunPig, 20, player) == 0, "");   // 30 ticks after it ended
            case 1762 -> {
                check("after 2s it can be stunned again", com.jacob.jjk.sorcery.Stun.apply(stunPig, 20, player) > 0, "");   // 42 ticks after
                stunPig.discard();
            }
            // ================================================================ Idle Death Gamble (Hakari)
            case 1800 -> {
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, player.getBoundingBox().inflate(40), e -> e != player)) e.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.IDLE_DEATH_GAMBLE);
                d.xp = Grades.XP_REQUIRED[Grades.SPECIAL];
                player.moveTo(0.5, 200, 0.5, 0f, 0f);
                player.setYHeadRot(0f);
                d.energy = d.maxEnergy();
                d.fever = 0;
                d.jackpotTicks = 0;
                java.util.Arrays.fill(d.innateCd, 0);
                gamblePig = spawn(EntityType.HUSK, 2.5);
                float hp = gamblePig.getHealth();
                Sorcery.tryUse(player, 1);
                check("Rough Energy hits what's in reach and builds Fever", gamblePig.getHealth() < hp && d.fever == com.jacob.jjk.innate.IdleDeathGamble.FEVER_ROUGH,
                        "hp " + hp + " -> " + gamblePig.getHealth() + ", fever " + d.fever);
                gamblePig.discard();
                gamblePig = spawn(EntityType.HUSK, 8.5);
                sturdy(gamblePig);
                gambleHp = gamblePig.getHealth();
                Sorcery.tryUse(player, 2);
            }
            case 1810 -> {
                check("the shutters slam on the target and pin it", gamblePig.getHealth() < gambleHp && com.jacob.jjk.sorcery.Stun.isStunned(gamblePig), "hp " + gamblePig.getHealth());
                check("and build more Fever", d.fever >= com.jacob.jjk.innate.IdleDeathGamble.FEVER_ROUGH + com.jacob.jjk.innate.IdleDeathGamble.FEVER_SHUTTER - 0.5f, "fever " + d.fever);
                gamblePig.discard();
                var z = spawn(EntityType.ZOMBIE, 4.5);
                float before = d.fever;
                int hits = com.jacob.jjk.innate.IdleDeathGamble.balls(player, d);
                check("Ball Rush sprays steel balls that find a body", hits >= 2 && d.fever > before, hits + " hits");
                z.discard();
                check("a reach is likelier with Fever (30% cold, 70% at full)", Math.abs(com.jacob.jjk.innate.IdleDeathGamble.reachChance(0) - 0.30f) < 1e-4
                        && Math.abs(com.jacob.jjk.innate.IdleDeathGamble.reachChance(100) - 0.70f) < 1e-4, "");
                check("a rainbow reach always pays; a missed ball halves the odds", com.jacob.jjk.innate.IdleDeathGamble.jackpotChance(3, 0) == 1f
                        && Math.abs(com.jacob.jjk.innate.IdleDeathGamble.jackpotChance(0, 0) - 0.03f) < 1e-4
                        && Math.abs(com.jacob.jjk.innate.IdleDeathGamble.jackpotChance(2, 2) - 0.455f) < 1e-4, "");
                // the domain, rigged to pay out
                com.jacob.jjk.innate.IdleDeathGamble.rng = () -> 0.0;
                d.domainReadyAt = 0;
                d.burnoutUntil = 0;
                d.energy = d.maxEnergy();
                d.fever = 60;
                player.setHealth(player.getMaxHealth());
                Sorcery.tryUse(player, 4);
                check("Idle Death Gamble can be cast at full health", com.jacob.jjk.domain.Domains.casting(player), "");
            }
            case 1855 -> {
                var a = com.jacob.jjk.domain.Domains.owned(player);
                check("the gamble costs 35% of the caster's energy", a != null && Math.abs(d.energy - d.maxEnergy() * 0.65f) < 2f, "energy " + d.energy + " of " + d.maxEnergy());
            }
            case 1895 -> check("the Fever goes into the machine when the reels start", d.fever == 0, "fever " + d.fever);
            case 2000 -> {
                check("a jackpot ends the domain", com.jacob.jjk.domain.Domains.owned(player) == null, "");
                check("and pays out: the jackpot runs", d.jackpotTicks > 0, "ticks " + d.jackpotTicks);
                check("with no burnout, and the gamble back in 60s", d.burnoutUntil <= level.getGameTime() && d.domainReadyAt - level.getGameTime() <= 1200, "");
                d.energy = 0;
                player.setHealth(10);
                for (int i = 0; i < 10; i++) com.jacob.jjk.innate.IdleDeathGamble.tick(player, d);
                check("during the jackpot cursed energy never runs out", d.energy == d.maxEnergy(), "energy " + d.energy);
                check("and the body heals itself", player.getHealth() > 10, "hp " + player.getHealth());
                player.setHealth(player.getMaxHealth());
                d.jackpotTicks = 0;
                // now rigged to come up empty
                com.jacob.jjk.innate.IdleDeathGamble.rng = () -> 0.999;
                d.domainReadyAt = 0;
                d.burnoutUntil = 0;
                d.energy = d.maxEnergy();
                d.fever = 0;
                Sorcery.tryUse(player, 4);
            }
            case 2350 -> {
                check("with no jackpot the domain runs its three spins and closes", com.jacob.jjk.domain.Domains.owned(player) == null, "");
                check("no jackpot: a little Fever is left over", d.fever >= com.jacob.jjk.innate.IdleDeathGamble.FEVER_LEFTOVER - 0.5f && d.jackpotTicks == 0, "fever " + d.fever);
                check("and the technique is burnt out briefly", d.burnoutUntil > level.getGameTime(), "");
                com.jacob.jjk.innate.IdleDeathGamble.rng = Math::random;
                d.burnoutUntil = 0;
                d.domainReadyAt = 0;
            }
            case 2355 -> {   // balance rules
                check("Special Grade takes 2600 XP", Grades.XP_REQUIRED[Grades.SPECIAL] == 2600, "");
                check("a full Hollow Purple bursts in a mountain-sized crater", PurpleScale.blastRadius(PurpleScale.radius(200)) >= 60f, "radius " + PurpleScale.blastRadius(PurpleScale.radius(200)));
                check("an instant Hollow Purple only takes out a house", PurpleScale.blastRadius(PurpleScale.radius(0)) < 10f, "radius " + PurpleScale.blastRadius(PurpleScale.radius(0)));
                check("Die executes at 60% health", Math.abs(com.jacob.jjk.innate.CursedSpeech.DIE_EXECUTE - 0.6f) < 1e-4, "");
                // techniques hit mobs harder with grade; a cursed tool's plain swing doesn't; players aren't affected
                var live = Sorcery.data(player);   // (the live data: the test's own handle can be stale by now)
                int xpKeep = live.xp;
                live.xp = Grades.XP_REQUIRED[Grades.SPECIAL];
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                var dummy = add(CurseType.FINGER_BEARER, player.getX() + 4, player.getZ() + 4, 0, true);
                float h0 = dummy.getHealth();
                dummy.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 10);
                check("a Special Grade's technique hits a mob 3.5x as hard", Math.abs((h0 - dummy.getHealth()) - 35f) < 0.6f, "10 -> " + (h0 - dummy.getHealth()));
                dummy.invulnerableTime = 0;
                float h1 = dummy.getHealth();
                dummy.hurt(com.jacob.jjk.sorcery.JjkDamage.tagMelee(level.damageSources().indirectMagic(player, player)), 10);
                check("but a plain cursed-tool swing isn't multiplied", Math.abs((h1 - dummy.getHealth()) - 10f) < 0.6f, "10 -> " + (h1 - dummy.getHealth()));
                // Mahoraga lives through Hollow Purple: half its health at most, never the last of it
                var maho2 = (net.minecraft.world.entity.LivingEntity) ModEntities.SHIKI.get(com.jacob.jjk.shadows.Shiki.MAHORAGA).get().create(level);
                maho2.moveTo(player.getX() - 6, 200, player.getZ() + 6, 0, 0);
                maho2.setNoGravity(true);
                level.addFreshEntity(maho2);
                if (maho2 instanceof net.minecraft.world.entity.Mob mm) mm.setNoAi(true);
                float m0 = maho2.getHealth();
                maho2.hurt(com.jacob.jjk.sorcery.JjkDamage.tagPurple(level.damageSources().indirectMagic(player, player)), 300);
                check("one Hollow Purple takes at most half of Mahoraga's health", maho2.isAlive() && Math.abs((m0 - maho2.getHealth()) - m0 * 0.5f) < 0.6f,
                        m0 + " -> " + maho2.getHealth());
                for (int i = 0; i < 3; i++) {
                    maho2.invulnerableTime = 0;
                    maho2.hurt(com.jacob.jjk.sorcery.JjkDamage.tagPurple(level.damageSources().indirectMagic(player, player)), 300);
                }
                check("and no number of them can finish it", maho2.isAlive() && maho2.getHealth() >= 1f, "hp " + maho2.getHealth());
                maho2.invulnerableTime = 0;
                maho2.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 50);
                check("but another technique can", !maho2.isAlive(), "hp " + maho2.getHealth());
                maho2.discard();
                var fb2 = add(CurseType.FINGER_BEARER, player.getX() + 6, player.getZ() + 6, 0, true);
                fb2.hurt(com.jacob.jjk.sorcery.JjkDamage.tagPurple(level.damageSources().indirectMagic(player, player)), fb2.getMaxHealth());
                check("other bosses don't withstand it", !fb2.isAlive(), "hp " + fb2.getHealth());
                fb2.discard();
                dummy.discard();
                live.xp = xpKeep;
                double netherite = 8;
                for (var it : new net.minecraft.world.item.Item[]{ModItems.SLAUGHTER_DEMON.get(), ModItems.INVERTED_SPEAR.get(), ModItems.PLAYFUL_CLOUD.get(), ModItems.NANAMI_BLADE.get(),
                        ModItems.SPLIT_SOUL_KATANA.get(), ModItems.CHAIN.get(), ModItems.DRAGON_BONE.get(), ModItems.YUTA_KATANA.get(), ModItems.NOBARA_HAMMER.get(),
                        ModItems.KASHIMO_STAFF.get(), ModItems.MEIMEI_AXE.get(), ModItems.BLACK_ROPE.get(), ModItems.KAMUTOKE.get()}) {
                    double[] dmg = {1};
                    new net.minecraft.world.item.ItemStack(it).getAttributeModifiers().forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attr, mod) -> {
                        if (attr.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) dmg[0] += mod.amount();
                    });
                    check(it.getDescriptionId().replace("item.jjk.", "") + " hits at least as hard as a netherite sword", dmg[0] >= netherite - 1e-6 || it == ModItems.SLAUGHTER_DEMON.get(), "damage " + dmg[0]);
                }
                check("technique power scales x0.7 -> x1.5 with grade", Math.abs(Grades.power(0) - 0.7f) < 1e-4 && Math.abs(Grades.power(Grades.SPECIAL) - 1.5f) < 1e-4,
                        Grades.power(0) + " .. " + Grades.power(Grades.SPECIAL));
                int xp0 = d.xp;
                d.xp = 0;
                var at = player.blockPosition();
                check("a Grade 4 sorcerer meets Grade 4 and 3 curses", com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.FLY_HEAD, 0)
                        && com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.LURKER, 0), "");
                check("but not Grade 1 or Special Grade curses", !com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.KUCHISAKE_ONNA, 0)
                        && !com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.FINGER_BEARER, 0), "");
                check("spawners aren't limited by grade", com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.FINGER_BEARER, level, at, net.minecraft.world.entity.MobSpawnType.SPAWNER), "");
                d.xp = Grades.XP_REQUIRED[3];
                check("a Grade 1 meets the Special Grades", com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.FINGER_BEARER, 3), "");
                d.xp = xp0;
                check("deeper sites are worth more XP", com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.SHRINE)
                        < com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.SCHOOL)
                        && com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.SCHOOL)
                        < com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.WOMB), "");
                Sorcery.data(player).fistCharged = false;   // (a charged fist could Black Flash for a bonus 10 XP)
                Zombie z = spawn(EntityType.ZOMBIE, 3.0);
                int before = d.xp;
                z.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 1000);
                check("an ordinary zombie is worth 1 XP", d.xp - before == 1, before + " -> " + d.xp);
                // XP only for kills made mostly with jujutsu
                Zombie z2 = spawn(EntityType.ZOMBIE, 3.0);
                before = d.xp;
                z2.hurt(level.damageSources().playerAttack(player), 1000);   // a plain sword blow
                check("a mundane kill gives no XP", d.xp == before, before + " -> " + d.xp);
                CurseEntity c3 = add(CurseType.LURKER, player.getX() + 3, player.getZ(), 0, true);
                before = d.xp;
                c3.hurt(level.damageSources().playerAttack(player), 20);
                c3.invulnerableTime = 0;
                c3.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 1000);
                check("finishing with a technique counts once it's most of the damage", d.xp - before == CurseType.LURKER.xp, before + " -> " + d.xp);
                CurseEntity c4 = add(CurseType.LURKER, player.getX() - 3, player.getZ(), 0, true);
                before = d.xp;
                c4.hurt(level.damageSources().playerAttack(player), 25);
                c4.invulnerableTime = 0;
                c4.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 2);
                c4.invulnerableTime = 0;
                c4.hurt(level.damageSources().playerAttack(player), 1000);
                check("but a mostly-mundane kill doesn't", d.xp == before, before + " -> " + d.xp);
            }
            case 2365 -> {   // ============================================================ Rika
                var live = Sorcery.data(player);
                live.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                rika = (com.jacob.jjk.curse.RikaEntity) add(CurseType.RIKA, player.getX() + 8, player.getZ() + 8, 180, true);
                check("Rika has 900 (x2) health and a boss bar", rika.getMaxHealth() == (float) (900 * CurseEntity.HP_SCALE), "hp " + rika.getMaxHealth());
                check("Rika withstands Hollow Purple", rika.getType().is(com.jacob.jjk.sorcery.JjkDamage.WITHSTANDS_PURPLE), "");
                check("Rika never spawns naturally", !level.getServer().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME).stream().anyMatch(b ->
                        b.getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.MONSTER).unwrap().stream().anyMatch(sd -> sd.type == rika.getType())), "");
                // Copy: she takes the technique of whoever hits her with one
                var keep = live.innate;
                live.innate = com.jacob.jjk.sorcery.Innate.ICE_FORMATION;
                rika.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 5);
                check("Rika copies the technique she's hit with", rika.copied() == com.jacob.jjk.sorcery.Innate.ICE_FORMATION, "copied " + rika.copied());
                rika.invulnerableTime = 0;
                live.innate = com.jacob.jjk.sorcery.Innate.LIMITLESS;
                rika.hurt(com.jacob.jjk.sorcery.JjkDamage.tagMelee(level.damageSources().playerAttack(player)), 5);
                check("a plain weapon swing shows her nothing to copy", rika.copied() == com.jacob.jjk.sorcery.Innate.ICE_FORMATION, "copied " + rika.copied());
                rika.invulnerableTime = 0;
                rika.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(player, player)), 5);
                check("she only holds the latest one", rika.copied() == com.jacob.jjk.sorcery.Innate.LIMITLESS, "copied " + rika.copied());
                live.restriction = com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                live.innate = com.jacob.jjk.sorcery.Innate.BLOOD_MANIPULATION;
                rika.copyFrom(player);
                check("a Heavenly-Restricted body has nothing to copy", rika.copied() == com.jacob.jjk.sorcery.Innate.LIMITLESS, "copied " + rika.copied());
                live.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                live.innate = keep;
                // every copied technique works: cast each at a sturdy target
                rikaTargets.clear();
                int i = 0;
                for (var t : com.jacob.jjk.sorcery.Innate.values()) {
                    var pg = net.minecraft.world.entity.EntityType.HUSK.create(level);
                    pg.moveTo(rika.getX() + 4 + (i % 4) * 7, 200, rika.getZ() + 10 + (i / 4) * 8, 0, 0);
                    pg.setNoAi(true);
                    level.addFreshEntity(pg);
                    sturdy(pg);
                    var caster = (com.jacob.jjk.curse.RikaEntity) add(CurseType.RIKA, pg.getX() - 6, pg.getZ(), -90, true);
                    caster.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, pg.getEyePosition());
                    caster.setYRot(-90);
                    Vec3 before = pg.position();
                    com.jacob.jjk.curse.RikaCopy.cast(caster, level, t, pg);
                    rikaTargets.add(new Object[]{t, pg, caster, before});
                    i++;
                }
                // the grab
                var held = spawn(EntityType.HUSK, -8.0);
                sturdy(held);
                held.moveTo(rika.getX(), 200, rika.getZ() - 2.5, 0, 0);
                rika.grab(level, held);
                check("her grab seizes what's in reach", rika.holding() == held, "");
                rika.release(true);
                check("and throws it", rika.holding() == null && held.getDeltaMovement().length() > 1, "speed " + held.getDeltaMovement().length());
                held.discard();
                // full manifestation at half health
                rika.invulnerableTime = 0;
                rika.hurt(com.jacob.jjk.sorcery.JjkDamage.tagMelee(level.damageSources().playerAttack(player)), rika.getMaxHealth() * 0.5f + 50);
                check("at half health she manifests fully: bigger", rika.manifested() && rika.getScale() > 1.3f, "scale " + rika.getScale() + " hp " + rika.getHealth());
                // her site
                check("the Ruined Chapel is worth the most XP of any site", com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.CHAPEL)
                        > com.jacob.jjk.world.CurseSealBlockEntity.clearXp(com.jacob.jjk.world.SiteKind.SANCTUM), "");
                check("the Ruined Chapel has its template", level.getStructureManager().get(com.jacob.jjk.JJKMod.id("chapel")).isPresent(), "");
            }
            case 2395 -> {
                for (Object[] o : rikaTargets) {
                    var t = (com.jacob.jjk.sorcery.Innate) o[0];
                    var pg = (net.minecraft.world.entity.LivingEntity) o[1];
                    var caster = (com.jacob.jjk.curse.RikaEntity) o[2];
                    Vec3 was = (Vec3) o[3];
                    boolean worked = !pg.isAlive() || pg.getHealth() < pg.getMaxHealth() || com.jacob.jjk.sorcery.Stun.isStunned(pg)
                            || pg.position().distanceTo(was) > 1.5 || pg.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                            || (t == com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION && !level.getEntitiesOfClass(com.jacob.jjk.curse.CurseEntity.class, caster.getBoundingBox().inflate(6), c -> c != caster).isEmpty());
                    check("Rika's copied " + t.displayName + " lands", worked, "hp " + pg.getHealth() + ", moved " + String.format("%.1f", pg.position().distanceTo(was)));
                }
                for (Object[] o : rikaTargets) { ((net.minecraft.world.entity.Entity) o[1]).discard(); ((net.minecraft.world.entity.Entity) o[2]).discard(); }
                for (var c : level.getEntitiesOfClass(com.jacob.jjk.curse.CurseEntity.class, new net.minecraft.world.phys.AABB(-200, 150, -200, 200, 260, 200), c -> c.curseType() == CurseType.FLY_HEAD || c.curseType() == CurseType.LURKER)) c.discard();
                if (rika != null) rika.discard();
            }
            case 2400 -> {   // ============================================================ Puppet Manipulation
                var pd = Sorcery.data(player);
                puppetKeep = new Object[]{pd.innate, pd.restriction, pd.xp, pd.sixEyes};
                pd.sixEyes = false;
                pd.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                boolean anyCursed = false, anyBody = false;
                var rr = net.minecraft.util.RandomSource.create(5);
                for (int i = 0; i < 3000; i++) {
                    var r = HeavenlyBody.roll(rr);
                    anyCursed |= r == com.jacob.jjk.sorcery.Restriction.CURSED;
                    anyBody |= r == com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                }
                check("the Cursed Energy restriction is never rolled on its own any more", !anyCursed && anyBody, "");
                pd.setInnate(com.jacob.jjk.sorcery.Innate.PUPPET_MANIPULATION);
                HeavenlyBody.bindToInnate(player, pd);
                check("Puppet Manipulation comes with the Cursed Energy restriction", pd.restriction == com.jacob.jjk.sorcery.Restriction.CURSED, "" + pd.restriction);
                check("...and its frail body and vast reserve", pd.maxEnergy() == Grades.maxEnergy(pd.grade(), pd.fingers) * 2.5f, "");
                pd.setInnate(com.jacob.jjk.sorcery.Innate.ICE_FORMATION);
                HeavenlyBody.bindToInnate(player, pd);
                check("changing technique takes the restriction away again", pd.restriction == com.jacob.jjk.sorcery.Restriction.NONE, "" + pd.restriction);
                pd.setInnate(com.jacob.jjk.sorcery.Innate.PUPPET_MANIPULATION);
                HeavenlyBody.bindToInnate(player, pd);
                var pm = com.jacob.jjk.innate.PuppetManipulation.class;
                check("puppets: one at Grade 4, two at Grade 2, three at Special Grade",
                        com.jacob.jjk.innate.PuppetManipulation.cap(0) == 1 && com.jacob.jjk.innate.PuppetManipulation.cap(2) == 2 && com.jacob.jjk.innate.PuppetManipulation.cap(4) == 3, "");
                player.moveTo(60.5, 200, 0.5, 0, 0);
                for (int x = 52; x <= 70; x++) for (int z = -6; z <= 30; z++) {
                    level.setBlock(new BlockPos(x, 199, z), Blocks.STONE.defaultBlockState(), 3);
                    for (int y = 200; y <= 210; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
                pd.xp = 0;
                pd.energy = pd.maxEnergy();
                java.util.Arrays.fill(pd.innateCd, 0);
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 1);
                check("G deploys a battle puppet", com.jacob.jjk.innate.PuppetManipulation.out(player).size() == 1, "");
                pd.innateCd[1] = 0;
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 1);
                check("at the limit, G recalls them", com.jacob.jjk.innate.PuppetManipulation.out(player).isEmpty(), "" + com.jacob.jjk.innate.PuppetManipulation.out(player).size());
                float e0 = pd.energy;
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 2);
                check("the Cursed Cannon needs Grade 2", pd.innateCd[2] == 0 && pd.energy == e0, "");
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 3);
                check("the mech needs Special Grade", com.jacob.jjk.innate.PuppetManipulation.mech(player) == null && !player.isPassenger(), "");
                pd.xp = Grades.XP_REQUIRED[Grades.SPECIAL];
                Sorcery.applyAttributes(player, pd);
                pd.energy = pd.maxEnergy();
                for (int i = 0; i < 3; i++) {
                    pd.innateCd[1] = 0;
                    com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 1);
                }
                var pups = com.jacob.jjk.innate.PuppetManipulation.out(player);
                check("a Special Grade keeps three out", pups.size() == 3, "" + pups.size());
                check("a puppet's kills are its puppeteer's", com.jacob.jjk.sorcery.JjkDamage.credit(pups.get(0)) == player, "");
                check("puppets don't hurt their puppeteer", !pups.get(0).hurt(level.damageSources().playerAttack(player), 5) || pups.get(0).getHealth() == pups.get(0).getMaxHealth(), "");
                // the cannon: a sturdy target down range; one puppet set on a second target
                puppetA = net.minecraft.world.entity.EntityType.HUSK.create(level);
                puppetA.moveTo(60.5, 200, 16.5, 0, 0);
                puppetA.setNoAi(true);
                level.addFreshEntity(puppetA);
                sturdy(puppetA);
                puppetB = net.minecraft.world.entity.EntityType.HUSK.create(level);
                puppetB.moveTo(pups.get(0).getX() + 1.5, 200, pups.get(0).getZ(), 0, 0);
                puppetB.setNoAi(true);
                level.addFreshEntity(puppetB);
                sturdy(puppetB);
                pups.get(0).setTarget(puppetB);
                pd.innateCd[2] = 0;
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 2);
                check("V charges the Cursed Cannon", pd.innateCd[2] > 0, "");
            }
            case 2440 -> {
                check("the Cursed Cannon hits down range", puppetA.getHealth() < puppetA.getMaxHealth(), "hp " + puppetA.getHealth());
                check("a puppet fights what it's set on", puppetB.getHealth() < puppetB.getMaxHealth(), "hp " + puppetB.getHealth());
                var pd = Sorcery.data(player);
                com.jacob.jjk.innate.PuppetManipulation.recallAll(player);
                check("sneak or full: recalled puppets are gone", level.getEntitiesOfClass(com.jacob.jjk.puppet.PuppetEntity.class, player.getBoundingBox().inflate(40)).stream().noneMatch(net.minecraft.world.entity.Entity::isAlive), "");
                pd.energy = pd.maxEnergy();
                java.util.Arrays.fill(pd.innateCd, 0);
                com.jacob.jjk.innate.PuppetManipulation.key(player, pd, 3);
                testMech = com.jacob.jjk.innate.PuppetManipulation.mech(player);
                check("B at Special Grade builds the mech", testMech != null && testMech.pilotId() != null && testMech.pilotId().equals(player.getUUID()), "");
                forceRide(player, testMech);   // (a FakePlayer refuses to ride anything; climbing in is checked in game)
                check("...and the pilot sits in it", player.getVehicle() == testMech && testMech.getControllingPassenger() == player, "");
                puppetA.setHealth(puppetA.getMaxHealth());
                puppetA.moveTo(60.5, 200, 5.0, 0, 0);
            }
            case 2485 -> {   // assembled
                var pd = Sorcery.data(player);
                check("the mech is at full strength", testMech.getMaxHealth() == 400f && testMech.isAlive(), "");
                check("the mech's hits are its pilot's", com.jacob.jjk.sorcery.JjkDamage.credit(testMech) == player, "");
                var zomb = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                var ev = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(zomb), 20f));
                float mechHp = testMech.getHealth();
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(ev);
                check("inside the mech the pilot can't be touched", ev.isCanceled(), "");
                check("...the blow lands on the mech instead", testMech.getHealth() < mechHp, mechHp + " -> " + testMech.getHealth());
                pd.energy = 300;
                puppetE = pd.energy;
                testMech.pilotKey(player, 1);
            }
            case 2496 -> {
                check("Hammer Fist smashes what's in front", puppetA.getHealth() < puppetA.getMaxHealth(), "hp " + puppetA.getHealth());
                var pd = Sorcery.data(player);
                check("the mech runs on its pilot's cursed energy", pd.energy < puppetE, puppetE + " -> " + pd.energy);
                testMech.pilotKey(player, 3);
                check("B ejects: the mech powers down", testMech.ending() && !player.isPassenger(), "");
                check("...and goes on cooldown", pd.innateCd[3] == com.jacob.jjk.innate.PuppetManipulation.MECH_CD_DISMISSED, "" + pd.innateCd[3]);
                pd.innateCd[3] = 0;
                pd.energy = pd.maxEnergy();
                var m2 = com.jacob.jjk.innate.PuppetManipulation.summonMech((net.minecraft.server.level.ServerPlayer) player);
                forceRide(player, m2);
                var zomb = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
                m2.hurt(level.damageSources().mobAttack(zomb), 10000f);
                check("a wrecked mech throws its pilot clear", m2.ending() && !player.isPassenger(), "");
                check("...and takes longer to rebuild", pd.innateCd[3] == com.jacob.jjk.innate.PuppetManipulation.MECH_CD_WRECKED, "" + pd.innateCd[3]);
                // put everything back
                pd.setInnate((com.jacob.jjk.sorcery.Innate) puppetKeep[0]);
                pd.restriction = (com.jacob.jjk.sorcery.Restriction) puppetKeep[1];
                pd.xp = (int) puppetKeep[2];
                pd.sixEyes = (boolean) puppetKeep[3];
                Sorcery.applyAttributes(player, pd);
                java.util.Arrays.fill(pd.innateCd, 0);
                puppetA.discard();
                puppetB.discard();
            }
            case 2498 -> {   // ============================================================ health per grade, cursed armour
                var pd = Sorcery.data(player);
                Sorcery.applyAttributes(player, pd);
                float expect = 20 + Grades.HEALTH_PER_GRADE * pd.grade() + pd.fingers * (float) com.jacob.jjk.sorcery.Sorcery.fingerHealth() + (float) com.jacob.jjk.sorcery.HeavenlyBody.bonusHealth(pd);
                check("max health: 20 + 3.5 hearts per grade (+ fingers)", Math.abs(player.getMaxHealth() - expect) < 0.01f, player.getMaxHealth() + " vs " + expect);
                var A = com.jacob.jjk.armor.CursedArmor.class;
                var EQ = new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                        net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET};
                var TY = new net.minecraft.world.item.ArmorItem.Type[]{net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE,
                        net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS};
                java.util.function.Consumer<com.jacob.jjk.armor.CursedArmor.Set> wear = set -> {
                    for (int i = 0; i < 4; i++) player.setItemSlot(EQ[i], set == null ? net.minecraft.world.item.ItemStack.EMPTY : new net.minecraft.world.item.ItemStack(set.piece(TY[i])));
                };
                // (a FakePlayer can't be hurt, so the damage itself is measured on a dummy wearing the same armour)
                var zomb = EntityType.ZOMBIE.create(level);
                var dummy = EntityType.ZOMBIE.create(level);
                dummy.moveTo(player.getX() + 3, player.getY(), player.getZ());
                dummy.setNoAi(true);
                dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                level.addFreshEntity(dummy);
                java.util.function.Supplier<Float> hit = () -> {
                    for (int i = 0; i < 4; i++) dummy.setItemSlot(EQ[i], player.getItemBySlot(EQ[i]).copy());
                    dummy.removeAllEffects();
                    dummy.setHealth(200);
                    dummy.invulnerableTime = 0;
                    dummy.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().indirectMagic(zomb, zomb)), 10f);
                    return 200 - dummy.getHealth();
                };
                wear.accept(null);
                float bare = hit.get();
                wear.accept(com.jacob.jjk.armor.CursedArmor.Set.CALAMITY);
                float cal = hit.get();
                check("full Calamity takes half of a jujutsu hit", bare > 9.9f * com.jacob.jjk.sorcery.TechniqueResistance.SCALE && Math.abs(cal - bare * 0.5f) < 0.05f, bare + " bare, " + cal + " in Calamity");
                wear.accept(com.jacob.jjk.armor.CursedArmor.Set.CHITIN);
                float chit = hit.get();
                check("full Chitin takes 12% off", Math.abs(chit - bare * 0.88f) < 0.05f, "" + chit);
                check("Chitin slows cursed energy regeneration by 20%", Math.abs(com.jacob.jjk.armor.CursedArmor.regenMult(player) - 0.8f) < 1e-4, "");
                player.setItemSlot(EQ[0], net.minecraft.world.item.ItemStack.EMPTY);
                player.setItemSlot(EQ[2], net.minecraft.world.item.ItemStack.EMPTY);
                player.setItemSlot(EQ[3], net.minecraft.world.item.ItemStack.EMPTY);
                check("a lone chestplate gives its 40% share", Math.abs(com.jacob.jjk.armor.CursedArmor.resist(player) - 0.12f * 0.4f) < 1e-4, "" + com.jacob.jjk.armor.CursedArmor.resist(player));
                wear.accept(com.jacob.jjk.armor.CursedArmor.Set.SINEW);
                check("Sinew: techniques cost 20% more", Math.abs(com.jacob.jjk.armor.CursedArmor.costMult(player, false) - 1.2f) < 1e-4
                        && Math.abs(com.jacob.jjk.armor.CursedArmor.costMult(player, true) - 0.6f) < 1e-4, "");
                pd.energy = 100;
                pd.innateCd[1] = 0;
                wear.accept(com.jacob.jjk.armor.CursedArmor.Set.OSSUARY);
                check("Ossuary is too heavy to dash", com.jacob.jjk.armor.CursedArmor.tooHeavy(player) && !com.jacob.jjk.armor.CursedArmor.canDash((net.minecraft.server.level.ServerPlayer) player), "");
                player.setItemSlot(EQ[0], net.minecraft.world.item.ItemStack.EMPTY);
                player.setItemSlot(EQ[1], net.minecraft.world.item.ItemStack.EMPTY);
                check("...but two light pieces aren't", !com.jacob.jjk.armor.CursedArmor.tooHeavy(player), "");
                wear.accept(com.jacob.jjk.armor.CursedArmor.Set.CALAMITY);
                com.jacob.jjk.armor.CursedArmor.setCorruption(player, 0);
                for (int i = 0; i < 31; i++) com.jacob.jjk.armor.CursedArmor.corrupt((net.minecraft.server.level.ServerPlayer) player);
                check("Calamity corrupts its wearer: hungry after 30 s", com.jacob.jjk.armor.CursedArmor.corruption(player) >= 30
                        && player.hasEffect(com.jacob.jjk.registry.ModEffects.CORRUPTION) && player.hasEffect(net.minecraft.world.effect.MobEffects.HUNGER), "" + com.jacob.jjk.armor.CursedArmor.corruption(player));
                wear.accept(null);
                for (int i = 0; i < 20; i++) com.jacob.jjk.armor.CursedArmor.corrupt((net.minecraft.server.level.ServerPlayer) player);
                check("...and it fades once the armour comes off", com.jacob.jjk.armor.CursedArmor.corruption(player) == 0, "" + com.jacob.jjk.armor.CursedArmor.corruption(player));
                var rec = level.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("jjk", "calamity_chestplate"));
                check("armour recipes load (Calamity = Ossuary piece + a sealed core + netherite)", rec.isPresent(), "");
                int before = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(50)).size();
                var boss = EntityType.ZOMBIE.create(level);
                boss.moveTo(player.getX(), player.getY(), player.getZ());
                com.jacob.jjk.armor.CursedArmor.curseDrops(com.jacob.jjk.curse.CurseType.FLESH_DISASTER, boss);
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(50), ie -> ie.getItem().is(com.jacob.jjk.armor.CursedArmor.CORE.get()));
                check("Special Grade curses always drop Calamity Cores", !drops.isEmpty(), "");
                drops.forEach(net.minecraft.world.entity.Entity::discard);
                dummy.discard();
                player.removeAllEffects();
                player.setHealth(player.getMaxHealth());
            }
            case 2499 -> {   // ============================================================ terrain: break, protect, heal
                com.jacob.jjk.world.Terrain.healAll(level);
                BlockPos c = new BlockPos(30, 199, 30);
                for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = -3; y <= 0; y++)
                    level.setBlock(c.offset(x, y, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 2);
                level.setBlock(c.offset(1, 0, 0), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(), 2);
                level.setBlock(c.offset(-1, 0, 0), net.minecraft.world.level.block.Blocks.OBSIDIAN.defaultBlockState(), 2);
                int broke = com.jacob.jjk.world.Terrain.crater(level, Vec3.atCenterOf(c), 3, 2, player, com.jacob.jjk.world.Terrain.STONE);
                check("a crater breaks the ground", broke > 20 && level.getBlockState(c).isAir(), broke + " blocks");
                check("...but never chests (block entities) or obsidian", level.getBlockState(c.offset(1, 0, 0)).is(net.minecraft.world.level.block.Blocks.CHEST)
                        && level.getBlockState(c.offset(-1, 0, 0)).is(net.minecraft.world.level.block.Blocks.OBSIDIAN), "");
                var td = com.jacob.jjk.world.Terrain.data(level);
                check("every broken block is remembered to heal", td.pending() == broke, td.pending() + " pending vs " + broke);
                var copy = com.jacob.jjk.world.Terrain.Data.load(td.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess()), level.registryAccess());
                check("...and survives a save and reload", copy.pending() == broke, copy.pending() + " after reload");
                int healed = com.jacob.jjk.world.Terrain.healAll(level);
                check("...and it all heals back", healed == broke && level.getBlockState(c).is(net.minecraft.world.level.block.Blocks.STONE) && td.pending() == 0, healed + " healed");
                // a protected spot: a cancelled break event (what a claim mod does) stops the blast
                net.neoforged.bus.api.IEventBus bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
                java.util.function.Consumer<net.neoforged.neoforge.event.level.BlockEvent.BreakEvent> claim = ev -> {
                    if (ev.getPos().closerThan(c, 6)) ev.setCanceled(true);
                };
                bus.addListener(claim);
                int prot = com.jacob.jjk.world.Terrain.crater(level, Vec3.atCenterOf(c), 3, 2, player, com.jacob.jjk.world.Terrain.STONE);
                bus.unregister(claim);
                check("claimed land is safe: a cancelled break event stops the crater", prot == 0 && level.getBlockState(c).is(net.minecraft.world.level.block.Blocks.STONE), prot + " broke");
                com.jacob.jjk.config.ServerConfig.TERRAIN_BREAKS.set(false);
                int off = com.jacob.jjk.world.Terrain.crater(level, Vec3.atCenterOf(c), 3, 2, player, com.jacob.jjk.world.Terrain.STONE);
                com.jacob.jjk.config.ServerConfig.TERRAIN_BREAKS.set(true);
                check("with techniquesBreakBlocks off, nothing breaks", off == 0 && level.getBlockState(c).is(net.minecraft.world.level.block.Blocks.STONE), off + " broke");
                {   // techniques carry the mod's own damage type: their own death message, armour bypass, still jujutsu for curses
                    var src = com.jacob.jjk.sorcery.JjkDamage.technique(player, player);
                    var msg = src.getLocalizedDeathMessage(EntityType.ZOMBIE.create(level));
                    check("technique kills have their own death message", msg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc
                            && tc.getKey().startsWith("death.attack.jjk.technique") && src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR), msg.getString());
                    var pmsg = com.jacob.jjk.sorcery.JjkDamage.purple(player, player).getLocalizedDeathMessage(EntityType.ZOMBIE.create(level));
                    check("...and Hollow Purple its own", pmsg.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc2 && tc2.getKey().startsWith("death.attack.jjk.hollow_purple"), pmsg.getString());
                }
                int midAir = com.jacob.jjk.world.Terrain.groundCrater(level, Vec3.atCenterOf(c).add(0, 8, 0), 2, 1, player, com.jacob.jjk.world.Terrain.STONE);
                int landed = com.jacob.jjk.world.Terrain.groundCrater(level, Vec3.atCenterOf(c).add(0, 1.5, 0), 2, 1, player, com.jacob.jjk.world.Terrain.STONE);
                check("a hit near the ground craters it; one high in the air doesn't", midAir == 0 && landed > 5, midAir + " / " + landed);
                com.jacob.jjk.world.Terrain.healAll(level);
                for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) for (int y = -3; y <= 0; y++)
                    level.setBlock(c.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            }
            case 2501 -> {   // ============================================================ cursed objects, batch four
                arena();
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-30, 190, -20, 30, 220, 70))) e.discard();
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                var B4 = com.jacob.jjk.tool.BatchFour.class;
                com.jacob.jjk.tool.BatchFour.clear();
                d.energy = d.maxEnergy();
                player.setHealth(player.getMaxHealth());
                // Executioner's Sword: Confiscation
                player.moveTo(0.5, 200, 0.5, 0, 0);
                b4Zombie = zombie(0.5, 6);
                b4Curse = add(CurseType.LURKER, 4.5, 6, 180, true);
                com.jacob.jjk.tool.BatchFour.confiscate(player, b4Zombie);
                com.jacob.jjk.tool.BatchFour.confiscate(player, b4Curse);
                check("Confiscation takes a target's technique (curses are sealed)", com.jacob.jjk.tool.BatchFour.confiscated(b4Zombie) && b4Curse.isSealed(), "");
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.EXECUTIONER_SWORD.get()));
                var free = zombie(-4.5, 6);
                float z0 = b4Zombie.getHealth(), f0 = free.getHealth();
                b4Zombie.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 3);
                free.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 3);
                float dz = z0 - b4Zombie.getHealth(), df = f0 - free.getHealth();
                check("the Executioner's Sword cuts the confiscated twice as hard", df > 0 && Math.abs(dz - 2 * df) < 0.6, df + " vs " + dz);
                free.discard();
                com.jacob.jjk.tool.BatchFour.confiscate(player, player);
                float ce = d.energy;
                Sorcery.tryUse(player, 1);
                check("a confiscated sorcerer can't cast", d.qteTechnique < 0 && d.energy == ce, "qte=" + d.qteTechnique);
                com.jacob.jjk.tool.BatchFour.clear();
                // Mai's Revolver: five rounds, then Construction through a line of targets
                player.moveTo(10.5, 200, 0.5, 0, 0);
                var gun = new net.minecraft.world.item.ItemStack(ModItems.MAI_REVOLVER.get());
                player.setItemInHand(hand, gun);
                var r1 = zombie(10.5, 8);
                var r2 = zombie(10.5, 11);
                for (var r : new net.minecraft.world.entity.LivingEntity[]{r1, r2}) {
                    r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
                    r.setHealth(200);
                }
                for (int i = 0; i < 5; i++) com.jacob.jjk.tool.BatchFour.fire(player, gun, com.jacob.jjk.tool.BatchFour.MaiRevolver.loaded(gun));
                check("five plain rounds stop in the first body", com.jacob.jjk.tool.BatchFour.MaiRevolver.loaded(gun) == 1 && r1.getHealth() < r1.getMaxHealth() && r2.getHealth() == r2.getMaxHealth(),
                        "loaded " + com.jacob.jjk.tool.BatchFour.MaiRevolver.loaded(gun) + ", hp " + r1.getHealth() + " / " + r2.getHealth());
                float ceBefore = d.energy;
                com.jacob.jjk.tool.BatchFour.fire(player, gun, 1);
                check("the sixth round is Construction: costs energy and goes through", d.energy < ceBefore && r2.getHealth() < r2.getMaxHealth(), "hp2 " + r2.getHealth());
                r1.discard(); r2.discard();
                // Todo's Vibraslap: swap, and the feint
                player.moveTo(-10.5, 200, 0.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.VIBRASLAP.get()));
                var sw = zombie(-10.5, 9);
                player.getCooldowns().removeCooldown(ModItems.VIBRASLAP.get());
                ModItems.VIBRASLAP.get().use(level, player, hand);
                check("the Vibraslap trades places with what you look at", Math.abs(player.getZ() - 9) < 0.6 && Math.abs(sw.getZ() - 0.5) < 0.6, "player z " + player.getZ());
                check("a feint makes nearby enemies hesitate", com.jacob.jjk.tool.BatchFour.feint(player) >= 1, "");
                sw.discard();
                // Cursed Spirit Orb: roll up a beaten curse, then let it out to fight for you
                player.moveTo(0.5, 200, 20.5, 0, 0);
                var orb = new net.minecraft.world.item.ItemStack(ModItems.SPIRIT_ORB.get());
                player.setItemInHand(hand, orb);
                var grub = add(CurseType.GNAWING_GRUB, 0.5, 22.5, 180, true);
                check("a healthy curse won't roll up", !com.jacob.jjk.tool.BatchFour.captureOrb(player, player.getMainHandItem(), hand) && grub.isAlive(), "");
                grub.setHealth(grub.getMaxHealth() * 0.2f);
                boolean got = com.jacob.jjk.tool.BatchFour.captureOrb(player, player.getMainHandItem(), hand);
                check("a beaten curse rolls into the orb", got && !grub.isAlive() && "gnawing_grub".equals(com.jacob.jjk.tool.BatchFour.SpiritOrb.held(player.getMainHandItem())), "");
                boolean out = com.jacob.jjk.tool.BatchFour.releaseOrb(player, player.getMainHandItem());
                var servants = level.getEntitiesOfClass(CurseEntity.class, player.getBoundingBox().inflate(6), CurseEntity::isServant);
                check("a full orb releases a servant", out && !servants.isEmpty(), servants.size() + " servants");
                servants.forEach(net.minecraft.world.entity.Entity::discard);
                // Yaga's Cursed Corpse
                b4Corpse = com.jacob.jjk.tool.BatchFour.wakeCorpse(player);
                check("the cursed corpse wakes beside you", b4Corpse != null && b4Corpse.isAlive(), "");
                // Death Painting Womb: Rot
                player.moveTo(-10.5, 200, 20.5, 0, 0);
                player.setItemInHand(hand, net.minecraft.world.item.ItemStack.EMPTY);
                com.jacob.jjk.tool.BatchFour.consumeWomb(player);
                check("a Death Painting Womb grants Rot", com.jacob.jjk.tool.BatchFour.rotActive(player), "");
                b4Rot = pig(-10.5, 22.5);
                b4Rot.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(player)), 0.5f);
                b4RotHp = b4Rot.getHealth();
                // Kamo's Bow, Rika's Ring: they land a little later
                player.moveTo(0.5, 200, 30.5, 0, 0);
                player.setHealth(player.getMaxHealth());
                b4Bow = zombie(0.5, 40);
                b4Arrows = com.jacob.jjk.tool.BatchFour.bloodArrows(player, 2);
                b4Rika = zombie(8.5, 40);
                b4Rika.setHealth(b4Rika.getMaxHealth());
                d.energy = d.maxEnergy();
                com.jacob.jjk.tool.BatchFour.rikaArm(player, b4Rika);
                // Miwa's Katana: an arrow crossing the circle is cut down
                player.moveTo(-10.5, 200, 40.5, 0, 0);
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.MIWA_KATANA.get()));
                ModItems.MIWA_KATANA.get().use(level, player, hand);
                b4Arrow = EntityType.ARROW.create(level);
                b4Arrow.moveTo(-10.5, 201, 42.0, 0, 0);
                b4Arrow.setNoGravity(true);
                level.addFreshEntity(b4Arrow);
            }
            case 2506 -> {
                check("Miwa's Simple Domain cuts down a projectile in the circle", b4Arrow.isRemoved(), "");
                player.stopUsingItem();
                // Kusakabe's Katana: Batto
                var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
                player.moveTo(-10.5, 200, 55.5, 0, 0);   // well clear of the other targets: the stance cuts whatever steps in first
                player.setItemInHand(hand, new net.minecraft.world.item.ItemStack(ModItems.KUSAKABE_KATANA.get()));
                ModItems.KUSAKABE_KATANA.get().use(level, player, hand);
                b4Batto = zombie(-10.5, 58.5);
                b4BattoHp = b4Batto.getHealth();
            }
            case 2545 -> {
                check("Batto cuts down the first enemy in the circle, and ends", b4Batto.getHealth() < b4BattoHp && !player.isUsingItem(), "hp " + b4BattoHp + " -> " + b4Batto.getHealth());
                check("Kamo's arrows of blood find their target", b4Arrows >= 2 && b4Bow.getHealth() < b4Bow.getMaxHealth(), b4Arrows + " arrows, hp " + b4Bow.getHealth());
                check("Rika's arm crushes the target", b4Rika.getHealth() < b4Rika.getMaxHealth() - 10 || !b4Rika.isAlive(), "hp " + b4Rika.getHealth());
                check("Rot keeps eating at what it touched", !b4Rot.isAlive() || b4Rot.getHealth() < b4RotHp - 0.5f, b4RotHp + " -> " + b4Rot.getHealth());
                check("the cursed corpse is still fighting (it lasts 40s)", b4Corpse.isAlive(), "");
                for (String r : new String[]{"vibraslap", "mai_revolver", "kamo_bow", "miwa_katana", "cursed_spirit_orb", "cursed_corpse"})
                    check("recipe: " + r, level.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("jjk", r)).isPresent(), "");
                for (String r : new String[]{"executioner_sword", "rika_ring", "kusakabe_katana", "death_painting_womb"})
                    check("loot only, no recipe: " + r, level.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("jjk", r)).isEmpty(), "");
                player.stopUsingItem();
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                com.jacob.jjk.tool.BatchFour.clear();
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(-30, 190, -20, 30, 220, 70))) e.discard();
            }
            case 2550 -> {   // ============================================================ the dodge
                com.jacob.jjk.sorcery.Dodge.clear();
                player.setOnGround(true);
                player.setDeltaMovement(Vec3.ZERO);
                Vec3 fwd = Vec3.directionFromRotation(0, player.getYRot());
                boolean back = com.jacob.jjk.sorcery.Dodge.dodge(player, 1);   // nothing but "back" held
                Vec3 vb = player.getDeltaMovement();
                check("dodge: hops backwards", back && vb.dot(fwd) < -0.5 && vb.y > 0, "ok " + back + " v " + vb);
                check("dodge: frames where attacks miss", com.jacob.jjk.sorcery.Dodge.evading(player), "");
                check("dodge: can't be spammed", !com.jacob.jjk.sorcery.Dodge.dodge(player, 5) && com.jacob.jjk.sorcery.Dodge.cooldown(player) > 0, "cd " + com.jacob.jjk.sorcery.Dodge.cooldown(player));
                var husk = new net.minecraft.world.entity.monster.Husk(net.minecraft.world.entity.EntityType.HUSK, level);
                check("dodge: slips a melee hit", com.jacob.jjk.sorcery.Dodge.dodgeable(player, level.damageSources().mobAttack(husk)), "");
                check("dodge: doesn't slip a fall", !com.jacob.jjk.sorcery.Dodge.dodgeable(player, level.damageSources().fall()), "");
                com.jacob.jjk.sorcery.Dodge.clear();
                player.setOnGround(true);
                player.setDeltaMovement(Vec3.ZERO);
                Vec3 leftV = new Vec3(fwd.z, 0, -fwd.x);
                boolean side = com.jacob.jjk.sorcery.Dodge.dodge(player, 5);   // left
                check("dodge: side-steps left", side && player.getDeltaMovement().dot(leftV) > 0.5, "v " + player.getDeltaMovement());
                com.jacob.jjk.sorcery.Dodge.clear();
                player.setDeltaMovement(Vec3.ZERO);
            }
            case 2553 -> {   // ============================================================ techniques vs mobs from outside jujutsu
                var a = spawn(EntityType.HUSK, 40.0);
                var b = spawn(EntityType.HUSK, 43.0);
                sturdy(a);
                sturdy(b);
                a.invulnerableTime = 0;
                b.invulnerableTime = 0;
                a.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(player, player)), 9);
                b.hurt(com.jacob.jjk.sorcery.JjkDamage.tagWeapon(com.jacob.jjk.sorcery.JjkDamage.technique(player, player)), 9);
                float la = a.getMaxHealth() - a.getHealth(), lb = b.getMaxHealth() - b.getHealth();
                check("a vanilla mob takes a third of a cursed technique", lb > 0 && Math.abs(la / lb - 1f / 3f) < 0.02f, "technique " + la + " vs weapon " + lb);
                check("a cursed weapon's ability hits it in full", lb > la * 2.5f, "");
                CurseEntity c = (CurseEntity) ModEntities.type(CurseType.LURKER).create(level);
                check("a curse still takes techniques in full", !com.jacob.jjk.sorcery.TechniqueResistance.resists(c,
                        com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(player, player))), "");
                check("a plain sword swing isn't cut down", !com.jacob.jjk.sorcery.TechniqueResistance.resists(a, level.damageSources().playerAttack(player)), "");
                check("curses have doubled health (Lurker 60)", c.getMaxHealth() == (float) (30 * CurseEntity.HP_SCALE), "hp " + c.getMaxHealth());
                c.discard();
                a.discard();
                b.discard();
            }
            case 2556 -> {   // ============================================================ the Cursed Workbench
                var rm = level.getServer().getRecipeManager();
                int cursed = rm.getAllRecipesFor(com.jacob.jjk.craft.ModCrafting.TYPE.get()).size();
                check("every cursed recipe loads (48)", cursed == 48, cursed + " loaded");
                check("and the four Crucible infusions", rm.getAllRecipesFor(com.jacob.jjk.craft.Crucible.TYPE.get()).size() == 4, "");
                BlockPos wb = new BlockPos(-14, 200, 60);
                level.setBlock(wb, com.jacob.jjk.craft.ModCrafting.WORKBENCH.get().defaultBlockState(), 3);
                player.moveTo(-14.5, 201, 58.5, 0, 0);
                player.getInventory().clearContent();
                var menu = new com.jacob.jjk.craft.CursedWorkbenchMenu(1, player.getInventory(), net.minecraft.world.inventory.ContainerLevelAccess.create(level, wb));
                // Slaughter Demon: ["  X", " X ", "G  "] (cursed steel, a bound grip) in the grid (slots 1..9, row by row)
                menu.getSlot(3).set(new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.CURSED_STEEL.get(), 2));
                menu.getSlot(5).set(new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.CURSED_STEEL.get(), 2));
                menu.getSlot(7).set(new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.BOUND_GRIP.get(), 2));
                menu.slotsChanged(menu.getSlot(1).container);
                var made = menu.getSlot(0).getItem();
                check("the workbench makes a cursed tool", made.is(ModItems.SLAUGHTER_DEMON.get()), made.toString());
                var grid = ((net.minecraft.world.inventory.CraftingContainer) menu.getSlot(1).container).asCraftInput();
                check("a crafting table can't make it", rm.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level).isEmpty(), "");
                menu.getSlot(0).onTake(player, made.copy());
                check("taking it uses one of each ingredient, and gives nothing back", menu.getSlot(3).getItem().getCount() == 1
                        && menu.getSlot(5).getItem().getCount() == 1 && menu.getSlot(7).getItem().getCount() == 1, menu.getSlot(3).getItem() + " " + menu.getSlot(5).getItem() + " " + menu.getSlot(7).getItem());
                for (int i = 1; i <= 9; i++) menu.getSlot(i).set(net.minecraft.world.item.ItemStack.EMPTY);
                menu.getSlot(1).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
                menu.getSlot(4).set(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_PLANKS));
                menu.slotsChanged(menu.getSlot(1).container);
                check("it still does ordinary crafting", menu.getSlot(0).getItem().is(net.minecraft.world.item.Items.STICK), menu.getSlot(0).getItem().toString());
                check("the workbench itself is made at a crafting table", rm.byKey(ResourceLocation.fromNamespaceAndPath("jjk", "cursed_workbench"))
                        .map(h -> h.value().getType() == net.minecraft.world.item.crafting.RecipeType.CRAFTING).orElse(false), "");
                for (String r : new String[]{"inverted_spear_of_heaven", "playful_cloud", "split_soul_katana", "chain_of_a_thousand_miles", "kamutoke", "prison_realm", "inventory_curse"})
                    check("Special Grade stays loot only: " + r, rm.byKey(ResourceLocation.fromNamespaceAndPath("jjk", r)).isEmpty(), "");
                for (int i = 1; i <= 9; i++) menu.getSlot(i).set(net.minecraft.world.item.ItemStack.EMPTY);
                level.setBlock(wb, Blocks.AIR.defaultBlockState(), 3);
                player.getInventory().clearContent();
                // ---------------------------------------------------------------- the Cursed Crucible
                BlockPos cr = new BlockPos(-12, 200, 60);
                level.setBlock(cr, com.jacob.jjk.craft.Crucible.BLOCK.get().defaultBlockState(), 3);
                var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(cr), net.minecraft.core.Direction.UP, cr, false);
                var cbe = (com.jacob.jjk.craft.CrucibleBlockEntity) level.getBlockEntity(cr);
                var crs = level.getBlockState(cr);
                int xpWas = d.xp;
                d.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Grades.SPECIAL];
                d.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                d.energy = d.maxEnergy();
                var raw = new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.RAW_CURSED_STEEL.get(), 2);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, raw);
                crs.useItemOn(raw, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check("the crucible takes one item to infuse", cbe.held.is(com.jacob.jjk.craft.Parts.RAW_CURSED_STEEL.get()) && cbe.held.getCount() == 1 && raw.getCount() == 1, cbe.held + " / " + raw);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                float e0 = d.energy;
                int uses = 0;
                while (uses < 100 && !cbe.held.is(com.jacob.jjk.craft.Parts.CURSED_STEEL.get())) { crs.useWithoutItem(level, player, hit); uses++; }
                check("holding right-click pours your cursed energy in until it's done", cbe.held.is(com.jacob.jjk.craft.Parts.CURSED_STEEL.get()), uses + " uses, " + cbe.held);
                check("cursed steel takes 150 of it", Math.abs((e0 - d.energy) - 150) < 0.5f, (e0 - d.energy) + "");
                crs.useWithoutItem(level, player, hit);
                check("a finished item comes out with an empty hand", cbe.held.isEmpty() && player.getInventory().contains(new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.CURSED_STEEL.get())), "");
                check("finishing an infusion reaches its quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "infusion"), "");
                // grade gate, and feeding it curse remains instead
                var frame = new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.BONE_FRAME.get());
                crs.useItemOn(frame, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                d.xp = 0;
                d.energy = d.maxEnergy();
                crs.useWithoutItem(level, player, hit);
                check("a Grade 4 can't hold a Grade 2 infusion steady", cbe.progress == 0, cbe.progress + "");
                d.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[2];
                d.restriction = com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                crs.useWithoutItem(level, player, hit);
                check("a body with no cursed energy can't pour any", cbe.progress == 0, cbe.progress + "");
                var bones = new net.minecraft.world.item.ItemStack(com.jacob.jjk.armor.CursedArmor.BONE.get(), 8);
                for (int i = 0; i < 8 && cbe.held.is(com.jacob.jjk.craft.Parts.BONE_FRAME.get()); i++) crs.useItemOn(bones, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                check("but it can feed the crucible curse remains instead (5 bones for a frame)", cbe.held.is(com.jacob.jjk.craft.Parts.TEMPERED_FRAME.get()) && bones.getCount() == 3, cbe.held + ", " + bones.getCount() + " bones left");
                d.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                // sneak to take an unfinished one back out
                cbe.held = net.minecraft.world.item.ItemStack.EMPTY;
                var unsealed = new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.UNSEALED_CORE.get());
                crs.useItemOn(unsealed, level, player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                player.setShiftKeyDown(true);
                crs.useWithoutItem(level, player, hit);
                player.setShiftKeyDown(false);
                check("sneaking takes an unfinished item back out", cbe.held.isEmpty() && player.getInventory().contains(new net.minecraft.world.item.ItemStack(com.jacob.jjk.craft.Parts.UNSEALED_CORE.get())), "");
                d.xp = xpWas;
                level.setBlock(cr, Blocks.AIR.defaultBlockState(), 3);
                player.getInventory().clearContent();
                for (var ie : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(cr).inflate(3))) ie.discard();
            }
            case 2600 -> {   // ============================================================ the curses' domains
                check("the Disasters, the Finger Bearer and Rika each have a domain",
                        com.jacob.jjk.domain.CurseDomains.of(CurseType.CINDER_DISASTER) == com.jacob.jjk.domain.DomainType.COFFIN_OF_THE_IRON_MOUNTAIN
                        && com.jacob.jjk.domain.CurseDomains.of(CurseType.FLESH_DISASTER) == com.jacob.jjk.domain.DomainType.SELF_EMBODIMENT_OF_PERFECTION
                        && com.jacob.jjk.domain.CurseDomains.of(CurseType.TIDE_DISASTER) == com.jacob.jjk.domain.DomainType.HORIZON_OF_THE_CAPTIVATING_SKANDHA
                        && com.jacob.jjk.domain.CurseDomains.of(CurseType.GROVE_DISASTER) != null && com.jacob.jjk.domain.CurseDomains.of(CurseType.FINGER_BEARER) != null
                        && com.jacob.jjk.domain.CurseDomains.of(CurseType.RIKA) != null && com.jacob.jjk.domain.CurseDomains.of(CurseType.LURKER) == null, "");
                check("no player can learn a curse's domain", com.jacob.jjk.domain.DomainType.HORIZON_OF_THE_CAPTIVATING_SKANDHA.innate == null, "");
                // a hand sign broken by a heavy enough blow
                var grove = add(CurseType.GROVE_DISASTER, -60.5, 30.5, 0, true);
                com.jacob.jjk.domain.Domains.castCurse(grove, com.jacob.jjk.domain.DomainType.CANOPY_OF_TEN_THOUSAND_ROOTS);
                check("a curse forms its hand sign", com.jacob.jjk.domain.Domains.casting(grove), "");
                com.jacob.jjk.domain.Domains.onHurt(grove, 6);
                check("a small hit doesn't break a Disaster's sign", com.jacob.jjk.domain.Domains.casting(grove), "");
                grove.invulnerableTime = 0;
                grove.hurt(player.damageSources().playerAttack(player), grove.getMaxHealth() * 0.12f);   // a real blow, through the damage events
                check("a heavy one does", !com.jacob.jjk.domain.Domains.casting(grove), "hp " + grove.getHealth() + "/" + grove.getMaxHealth());
                check("and the player who broke it gets the quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "curse_sign_broken"), "");
                grove.discard();
                // the Tide Disaster opens its domain on a husk
                cdCurse = add(CurseType.TIDE_DISASTER, -60.5, 60.5, 0, true);
                cdCurse.setHealth(cdCurse.getMaxHealth() * 0.4f);
                cdHusk = spawn(EntityType.HUSK, 0);
                sturdy(cdHusk);
                cdHusk.moveTo(-60.5, 200, 65.5, 0, 0);
                cdHusk.setNoAi(true);
                cdHp = cdHusk.getHealth();
                com.jacob.jjk.domain.Domains.castCurse(cdCurse, com.jacob.jjk.domain.DomainType.HORIZON_OF_THE_CAPTIVATING_SKANDHA);
            }
            case 2610 -> check("it holds still while it signs", com.jacob.jjk.domain.Domains.casting(cdCurse) && cdCurse.isNoAi(), "");
            case 2665 -> {
                var a = com.jacob.jjk.domain.Domains.owned(cdCurse);
                var arena = level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM);
                check("the Tide Disaster's domain closes over them", a != null && a.inside, "");
                var c = arena == null ? null : arena.getEntity(cdCurse.getUUID());
                check("the curse is taken into its own domain", c instanceof CurseEntity ce && ce.isAlive(), "");
                var h = arena == null ? null : arena.getEntity(cdHusk.getUUID());
                check("and so is the husk", h != null && h.isAlive(), "");
            }
            case 2730 -> {
                var arena = level.getServer().getLevel(com.jacob.jjk.domain.Domains.DIM);
                var h = arena == null ? null : arena.getEntity(cdHusk.getUUID());
                check("the swarm's sure-hit tears into the husk", h instanceof net.minecraft.world.entity.LivingEntity l && l.getHealth() < cdHp,
                        h instanceof net.minecraft.world.entity.LivingEntity l ? "hp " + l.getHealth() : "gone");
                if (arena != null && arena.getEntity(cdCurse.getUUID()) instanceof CurseEntity ce) ce.kill();
            }
            case 2740 -> {
                check("the domain collapses when the curse goes down", com.jacob.jjk.domain.Domains.owned(cdCurse) == null, "");
                var h = level.getEntity(cdHusk.getUUID());
                check("and puts the husk back where it was", h != null && h.level() == level, "");
                if (h != null) h.discard();
            }
            case 2780 -> {   // ============================================================ Sukuna: the takeover
                for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(15, 180, 190, 65, 230, 240))) e.discard();
                for (int x = 20; x <= 60; x++)   // ground for him to stand on (he has AI, so he'd fall)
                    for (int z = 195; z <= 235; z++) level.setBlock(new BlockPos(x, 199, z), Blocks.STONE.defaultBlockState(), 2);
                player.moveTo(40.5, 200, 220.5, 0, 0);
                skHusk = spawn(EntityType.HUSK, 0);
                sturdy(skHusk);
                skHusk.moveTo(40.5, 200, 223.5, 0, 0);
                skHusk.setNoAi(true);
                skHp = skHusk.getHealth();
                com.jacob.jjk.sukuna.Takeover.start(player, d);
                var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                check("Sukuna takes the body: it can't walk", d.takeoverTicks == com.jacob.jjk.sukuna.Takeover.TICKS && speed.getValue() < 1e-6, "speed " + speed.getValue());
            }
            case 2830 -> {
                check("he cuts down whoever is nearest with the vessel's body", skHusk.getHealth() < skHp, skHp + " -> " + skHusk.getHealth());
                for (int i = 0; i < 70 && d.takeoverTicks > 0; i++) com.jacob.jjk.sukuna.Takeover.resist(player, 1);
                var speed = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
                check("fighting him back ends it early, and the body moves again", d.takeoverTicks == 0 && speed.getValue() > 0.05, "ticks " + d.takeoverTicks + " speed " + speed.getValue());
                skHusk.discard();
                // ---------------------------------------------------------------- the boss, called at an altar
                BlockPos altar = new BlockPos(40, 200, 210);
                level.setBlock(altar, com.jacob.jjk.sukuna.AltarEvents.ALTAR.get().defaultBlockState(), 3);
                for (int i = 0; i < com.jacob.jjk.sukuna.AltarEvents.OFFERING; i++) {
                    player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(ModItems.SUKUNA_FINGER.get()));
                    level.getBlockState(altar).useItemOn(player.getMainHandItem(), level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                            new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(altar), net.minecraft.core.Direction.UP, altar, false));
                }
                check("five fingers on the altar start the ritual", level.getBlockState(altar).getValue(com.jacob.jjk.sukuna.FingerAltarBlock.BURNING), "");
            }
            case 2940 -> {
                var list = level.getEntitiesOfClass(com.jacob.jjk.sukuna.SukunaEntity.class, new net.minecraft.world.phys.AABB(15, 180, 190, 65, 230, 240));
                check("and Sukuna takes form on it", list.size() == 1, list.size() + " found");
                BlockPos altar = new BlockPos(40, 200, 210);
                check("the altar is spent", !level.getBlockState(altar).getValue(com.jacob.jjk.sukuna.FingerAltarBlock.BURNING)
                        && level.getBlockState(altar).getValue(com.jacob.jjk.sukuna.FingerAltarBlock.FINGERS) == 0, "");
                if (!list.isEmpty()) {
                    skBoss = list.get(0);
                    check("he can't be hurt while he's still arriving", skBoss.emerging() && !skBoss.hurt(level.damageSources().playerAttack(player), 50), "");
                    check("Hollow Purple can't finish him", skBoss.getType().is(com.jacob.jjk.sorcery.JjkDamage.WITHSTANDS_PURPLE), "");
                    skBoss.skipEmerge();
                    skBoss.setHealth(skBoss.getMaxHealth() * 0.3f);
                    skHusk = spawn(EntityType.HUSK, 0);
                    sturdy(skHusk);
                    skHusk.moveTo(skBoss.getX() + 6, skBoss.getY(), skBoss.getZ(), 0, 0);
                    skHusk.setNoAi(true);
                    skHp = skHusk.getHealth();
                    skBoss.setTarget(skHusk);
                }
                level.setBlock(altar, Blocks.AIR.defaultBlockState(), 3);
            }
            case 2960 -> {
                if (skBoss != null) check("at a third of his health he forms the sign for his domain", skBoss.signing() || skBoss.shrineOpen(),
                        "phase " + skBoss.phase() + " target " + skBoss.getTarget() + " at " + skBoss.blockPosition() + " husk " + skHusk.blockPosition());
            }
            case 2995 -> {
                if (skBoss != null) {
                    check("Malevolent Shrine opens, with no barrier", skBoss.shrineOpen(), "");
                    check("and its cuts land on everything in reach", skHusk.getHealth() < skHp || !skHusk.isAlive(), skHp + " -> " + skHusk.getHealth());
                    skBoss.kill();
                    for (var it : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, skBoss.getBoundingBox().inflate(8))) it.discard();
                    skBoss.discard();
                }
                skHusk.discard();
                // ---------------------------------------------------------------- the twentieth finger
                d.fingers = 19;
                Sorcery.eatFinger(player, d);
                var torn = level.getEntitiesOfClass(com.jacob.jjk.sukuna.SukunaEntity.class, player.getBoundingBox().inflate(16), x -> player.getUUID().equals(x.vessel()));
                var all = level.getEntitiesOfClass(com.jacob.jjk.sukuna.SukunaEntity.class, new net.minecraft.world.phys.AABB(-300, -64, -300, 300, 320, 300));
                check("the twentieth finger tears him out of the vessel", torn.size() == 1 && d.takeoverTicks == 0,
                        torn.size() + " found; player at " + player.blockPosition() + "; all " + all.stream().map(x -> x.blockPosition() + " v=" + x.vessel()).toList());
                com.jacob.jjk.sukuna.SukunaEntity.onVesselDied(player);
                check("a vessel who loses to him gives five fingers back", d.fingers == 15, d.fingers + " fingers");
                check("and he leaves", torn.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved), "");
                d.fingers = 0;
                Sorcery.applyAttributes(player, d);
            }
            case 2998 -> {
                // ---------------------------------------------------------------- the quest book's milestones
                int missing = 0;
                for (String k : com.jacob.jjk.quest.Milestones.ALL)
                    if (level.getServer().getAdvancements().get(com.jacob.jjk.quest.Milestones.id(k)) == null) missing++;
                check("every quest milestone has its hidden advancement", missing == 0, missing + " missing");
                d.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Grades.SPECIAL];
                d.fingers = 5;
                com.jacob.jjk.quest.Milestones.check(player, d);
                boolean five = com.jacob.jjk.quest.Milestones.requested(player, "finger_5") && !com.jacob.jjk.quest.Milestones.requested(player, "finger_10");
                java.util.Map<String, Integer> exWas = new java.util.HashMap<>(d.exorcised);
                d.exorcised.put("fly_head", 160);
                d.fingers = 20;
                com.jacob.jjk.quest.Milestones.check(player, d);
                d.exorcised.clear();
                d.exorcised.putAll(exWas);
                check("exorcism counts and finger counts all reach their milestones",
                        java.util.stream.Stream.of("exorcise_10", "exorcise_50", "exorcise_150", "finger_10", "finger_15", "finger_20").allMatch(k -> com.jacob.jjk.quest.Milestones.requested(player, k)), "");
                // a perfect dodge, through the real damage event
                com.jacob.jjk.sorcery.Dodge.clear();
                player.setOnGround(true);
                com.jacob.jjk.sorcery.Dodge.dodge(player, 1);
                var bfHusk = spawn(EntityType.HUSK, 0);
                sturdy(bfHusk);
                bfHusk.setNoAi(true);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(bfHusk), 3f)));
                check("a perfect dodge reaches its quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "perfect_dodge"), "");
                com.jacob.jjk.sorcery.Dodge.clear();
                // Black Flash: one Divergent Fist hit in ten
                for (int i = 0; i < 300 && !com.jacob.jjk.quest.Milestones.requested(player, "black_flash"); i++) {
                    bfHusk.setHealth(bfHusk.getMaxHealth());
                    Sorcery.onFistHit(player, d, bfHusk, 1);
                }
                check("a Black Flash reaches its quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "black_flash"), "");
                bfHusk.discard();
                check("grade and finger milestones are granted from the player's state", five, "");
                check("grade milestones are granted from the player's state",
                        com.jacob.jjk.quest.Milestones.requested(player, "special_grade") && com.jacob.jjk.quest.Milestones.requested(player, "grade_3"), "");
                check("the altar ritual grants its milestone", com.jacob.jjk.quest.Milestones.REQUESTED.stream().anyMatch(x -> x.endsWith(":altar_ritual")), "");
                d.fingers = 0;
                java.util.List<String> files = new java.util.ArrayList<>();
                try (var in = SelfTest.class.getResourceAsStream("/jjk_quests/index.txt")) {
                    if (in != null) new java.io.BufferedReader(new java.io.InputStreamReader(in)).lines().filter(x -> !x.isBlank()).forEach(files::add);
                } catch (java.io.IOException ignored) {}
                long present = files.stream().filter(f -> SelfTest.class.getResource("/jjk_quests/" + f) != null).count();
                check("the quest book's chapter files ship in the jar", files.size() == 7 && present == files.size(), present + "/" + files.size());
            }
            case 3005 -> {   // ============================================================ domain mastery and the clash fix
                check("mastery levels: 0, 40, 100, 180, 280, 400 points", com.jacob.jjk.domain.DomainMastery.level(39) == 0 && com.jacob.jjk.domain.DomainMastery.level(40) == 1
                        && com.jacob.jjk.domain.DomainMastery.level(399) == 4 && com.jacob.jjk.domain.DomainMastery.level(400) == 5, "");
                var it = com.jacob.jjk.domain.DomainType.INFINITE_VOID;
                check("a Perfected domain: cheaper, quicker back, longer, tougher",
                        Math.abs(com.jacob.jjk.domain.DomainMastery.cost(it, 5, false) - it.cost * 0.75f) < 1e-4
                                && com.jacob.jjk.domain.DomainMastery.cooldown(it, 5) == Math.round(it.cooldown * 0.7f)
                                && com.jacob.jjk.domain.DomainMastery.duration(it, 5, false) == Math.round(it.duration * 1.5f)
                                && Math.abs(com.jacob.jjk.domain.DomainMastery.barrier(5) - 1.5f) < 1e-4, "");
                d.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Grades.SPECIAL];
                d.energy = d.maxEnergy();
                player.setHealth(player.getMaxHealth());
                d.domainMastery = 0;
                float lo = 999, hi = 0;
                for (int i = 0; i < 200; i++) { float r = com.jacob.jjk.domain.Domains.refinement(player); lo = Math.min(lo, r); hi = Math.max(hi, r); }
                check("a fresh Special Grade at full health and energy brings 60-75 to a clash", lo >= 60 && hi <= 75, lo + ".." + hi);
                d.domainMastery = 400;
                float lo5 = 999;
                for (int i = 0; i < 200; i++) lo5 = Math.min(lo5, com.jacob.jjk.domain.Domains.refinement(player));
                check("a Perfected one brings 15 more", lo5 >= 75, "min " + lo5);
                // opening a domain earns mastery
                d.domainMastery = 0;
                d.innate = com.jacob.jjk.sorcery.Innate.LIMITLESS;
                com.jacob.jjk.domain.Domains.forceExpand(player);
                check("opening a domain earns 10 mastery", d.domainMastery == com.jacob.jjk.domain.DomainMastery.OPENED, d.domainMastery + "");
                var opened = com.jacob.jjk.domain.Domains.owned(player);
                check("mastery lengthens it and toughens its barrier (none yet at Unrefined)", opened != null && opened.duration == it.duration, opened == null ? "none" : opened.duration + "");
                if (opened != null) opened.ticks = 100000;   // let it close
            }
            case 3010 -> {
                check("a domain opening would show its caster the cutscene", com.jacob.jjk.cine.Cinematics.LAST_VIEWERS.contains(player.getUUID()), "");
                // the hold that keeps a cutscene fair
                var bystander = spawn(EntityType.HUSK, 0);
                sturdy(bystander);
                bystander.setNoAi(true);
                bystander.moveTo(player.getX() + 2, 200, player.getZ(), 0, 0);
                com.jacob.jjk.cine.Cinematics.holdForTest(player, 40);
                check("someone in a cutscene is held", com.jacob.jjk.cine.Cinematics.inCutscene(player)
                        && player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() == 0, "");
                var inHit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(bystander), 5f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(inHit);
                check("nothing can hurt them while it plays", inHit.isCanceled(), "");
                var outHit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(bystander,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(player.damageSources().playerAttack(player), 5f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(outHit);
                check("and they can't hurt anyone", outHit.isCanceled(), "");
                float ce = d.energy;
                Sorcery.tryUse(player, 1);
                check("or use a technique", d.energy == ce, ce + " -> " + d.energy);
                com.jacob.jjk.cine.Cinematics.releaseForTest(player);
                check("released, they move again", !com.jacob.jjk.cine.Cinematics.inCutscene(player)
                        && player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() > 0, "");
                bystander.discard();
                check("(the barrier domain closed)", com.jacob.jjk.domain.Domains.owned(player) == null, "");
                // a Perfected domain without a barrier: nobody is moved, everything in reach is under its sure-hit
                d.domainMastery = 400;
                d.burnoutUntil = 0;
                openNear = spawn(EntityType.HUSK, 0);
                sturdy(openNear);
                openNear.moveTo(player.getX() + 8, 200, player.getZ(), 0, 0);
                openNear.setNoAi(true);
                openFar = spawn(EntityType.HUSK, 0);
                sturdy(openFar);
                openFar.moveTo(player.getX(), 200, player.getZ() - 32, 0, 0);
                openFar.setNoAi(true);
                com.jacob.jjk.domain.Domains.forceOpen(player);
                var a = com.jacob.jjk.domain.Domains.owned(player);
                check("a Perfected domain opens without a barrier", a != null && a.open && a.shell.isEmpty() && !a.inside, a == null ? "none" : "open " + a.open + " shell " + a.shell.size());
                check("wider, and half as long as a Perfected barrier domain", a != null && a.radius > com.jacob.jjk.domain.Domains.RADIUS * 1.8
                        && a.duration == com.jacob.jjk.domain.DomainMastery.duration(it(), 5, true), a == null ? "" : a.radius + " / " + a.duration);
                check("opening it without a barrier reaches its quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "open_domain"), "");
            }
            case 3050 -> {
                check("nobody is taken anywhere: the husk is still in the overworld", openNear.level() == level && openNear.isAlive(), "");
                check("the sure-hit reaches it in the real world", openNear.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                check("but not past the edge", !openFar.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED), "");
                var a = com.jacob.jjk.domain.Domains.owned(player);
                if (a != null) a.ticks = a.duration;   // time's up
            }
            case 3055 -> {
                check("it closes when its time is up, and the caster burns out", com.jacob.jjk.domain.Domains.owned(player) == null && d.burnoutUntil > level.getGameTime(), "");
                check("and lets go of everyone it held", !openNear.hasEffect(com.jacob.jjk.registry.ModEffects.STUNNED) || openNear.getEffect(com.jacob.jjk.registry.ModEffects.STUNNED).getDuration() < 40, "");
                openNear.discard();
                openFar.discard();
                d.burnoutUntil = 0;
                d.domainMastery = 0;
            }
            case 3070 -> {   // ============================================================ Infinity
                d.innate = com.jacob.jjk.sorcery.Innate.LIMITLESS;
                d.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                d.sixEyes = false;
                d.infinity = false;
                d.infinityReadyAt = 0;
                int xpWas = d.xp;
                d.xp = 0;
                d.energy = d.maxEnergy();
                com.jacob.jjk.sorcery.Infinity.toggle(player);
                check("without the Six Eyes, Infinity needs Grade 2", !d.infinity, "");
                d.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Infinity.MIN_GRADE_BLIND];
                d.energy = d.maxEnergy();
                com.jacob.jjk.sorcery.Infinity.toggle(player);
                check("at Grade 2 it can be raised without them", d.infinity, "");
                player.tickCount = 20;
                float b0 = d.energy;
                com.jacob.jjk.sorcery.Infinity.tick(player, d);
                check("but without the Six Eyes it drains 20 a second", Math.abs((b0 - d.energy) - com.jacob.jjk.sorcery.Infinity.UPKEEP_BLIND) < 0.01f, b0 + " -> " + d.energy);
                int secs = 0;
                while (d.infinity && secs < 120) { player.tickCount += 20; com.jacob.jjk.sorcery.Infinity.tick(player, d); d.energy = Math.min(d.maxEnergy(), d.energy + com.jacob.jjk.sorcery.Grades.regenPerSecond(d.grade(), false)); secs++; }
                check("so a Grade 2 can only hold it for seconds (with its regen)", !d.infinity && secs >= 8 && secs <= 25, secs + "s");
                d.xp = xpWas;
                d.infinityReadyAt = 0;
                d.sixEyes = true;
                d.energy = d.maxEnergy();
                com.jacob.jjk.sorcery.Infinity.toggle(player);
                check("with them, the key raises it", d.infinity, "");
                infHusk = spawn(EntityType.HUSK, 0);
                sturdy(infHusk);
                infHusk.setNoAi(true);
                infHusk.moveTo(player.getX() + 1.5, 200, player.getZ(), 0, 0);
                float e0 = d.energy;
                var ev = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infHusk), 6f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(ev);
                check("a blow stops short of the body", ev.isCanceled(), "");
                check("and costs cursed energy for what it stopped", Math.abs((e0 - d.energy) - 6f * com.jacob.jjk.sorcery.Infinity.COST_PER_DAMAGE) < 0.01f, e0 + " -> " + d.energy);
                var fall = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().fall(), 3f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(fall);
                check("the ground still hurts (only attacks are stopped)", !fall.isCanceled(), "");
                player.tickCount = 20;
                float e1 = d.energy;
                com.jacob.jjk.sorcery.Infinity.tick(player, d);
                check("holding it drains energy every second", Math.abs((e1 - d.energy) - com.jacob.jjk.sorcery.Infinity.UPKEEP) < 0.01f, e1 + " -> " + d.energy);
                // an arrow hangs in the air
                var arrow = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, level);
                arrow.moveTo(player.getX() + 2, player.getY() + 1, player.getZ());
                arrow.setOwner(infHusk);
                arrow.setDeltaMovement(-1.5, 0, 0);
                level.addFreshEntity(arrow);
                com.jacob.jjk.sorcery.Infinity.tick(player, d);
                check("a projectile coming at you stops in the air", arrow.getDeltaMovement().length() < 0.1, arrow.getDeltaMovement().length() + "");
                arrow.discard();
                // overwhelmed
                d.energy = d.maxEnergy();
                for (int i = 0; i < 8 && d.infinity; i++)
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infHusk), player.getMaxHealth() * 0.2f)));
                check("too much stopped too fast shatters it", !d.infinity && d.infinityReadyAt > level.getServer().overworld().getGameTime(), "");
                com.jacob.jjk.sorcery.Infinity.toggle(player);
                check("and it can't be raised again for a while", !d.infinity, "");
                // the Inverted Spear of Heaven
                d.infinityReadyAt = 0;
                d.energy = d.maxEnergy();
                com.jacob.jjk.sorcery.Infinity.toggle(player);
                infHusk.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.INVERTED_SPEAR.get()));
                var spear = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infHusk), 4f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(spear);
                check("the Inverted Spear of Heaven cuts through, and Infinity drops", !spear.isCanceled() && !d.infinity && d.infinityReadyAt > 0, "");
                infHusk.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
                check("raising it reaches its quest milestone", com.jacob.jjk.quest.Milestones.requested(player, "infinity"), "");
                // a Black Flash breaks through: another sorcerer's charged Divergent Fist
                d.infinityReadyAt = 0;
                d.energy = d.maxEnergy();
                var bf = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000bf01"), "jjk_flash"));
                bf.moveTo(player.getX() - 1.5, 200, player.getZ(), 0, 0);
                SorcererData bd = Sorcery.data(bf);
                boolean through = false;
                for (int i = 0; i < 400 && !through; i++) {
                    if (!d.infinity) { d.infinityReadyAt = 0; d.energy = d.maxEnergy(); com.jacob.jjk.sorcery.Infinity.toggle(player); com.jacob.jjk.sorcery.Infinity.clear(); }
                    bd.fistCharged = true;
                    var hit = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().playerAttack(bf), 1f));
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(hit);
                    through = !hit.isCanceled();
                    if (through) check("a Black Flash breaks Infinity and lands as a Black Flash", !d.infinity && com.jacob.jjk.quest.Milestones.requested(bf, "black_flash"), "");
                    d.energy = d.maxEnergy();
                }
                check("(a Black Flash got through in 400 tries)", through, "");
                bd.forceBlackFlash = false;
                bd.fistCharged = false;
                // Mahoraga adapts
                d.infinityReadyAt = 0;
                d.energy = d.maxEnergy();
                if (!d.infinity) com.jacob.jjk.sorcery.Infinity.toggle(player);
                // (a summoned Mahoraga: the other sorcerer calls it, as Ten Shadows, so it stays in the world)
                com.jacob.jjk.shadows.TenShadows.setInnate(bf, com.jacob.jjk.sorcery.Innate.TEN_SHADOWS);
                bd.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Grades.SPECIAL];
                bd.shikiSelected = 4;
                bd.energy = bd.maxEnergy();
                Sorcery.tryUse(bf, 2);
                var rit = com.jacob.jjk.shadows.TenShadows.ritual(bf);
                infMaho = rit.isEmpty() || !(rit.get(0) instanceof com.jacob.jjk.shadows.MahoragaEntity mm) ? null : mm;
                check("(Mahoraga called for the Infinity test)", infMaho != null, rit.size() + "");
                if (infMaho != null) {
                    infMaho.moveTo(player.getX(), 200, player.getZ() + 4, 0, 0);
                    infMaho.setNoAi(true);
                }
                int stopped = 0;
                for (int i = 0; infMaho != null && i < com.jacob.jjk.shadows.MahoragaEntity.HITS_TO_ADAPT; i++) {
                    com.jacob.jjk.sorcery.Infinity.clear();   // (not testing overwhelm here)
                    var mh = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infMaho), 1f));
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(mh);
                    if (mh.isCanceled()) stopped++;
                }
                check("Infinity stops Mahoraga at first", stopped == com.jacob.jjk.shadows.MahoragaEntity.HITS_TO_ADAPT && d.infinity, stopped + " stopped");
            }
            case 3110 -> {
                check("Mahoraga adapts to Infinity", infMaho != null && infMaho.adaptedToInfinity(), "");
                d.energy = d.maxEnergy();
                if (infMaho != null) {
                    var mh = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                            new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infMaho), 1f));
                    net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(mh);
                    check("and then its blows land", !mh.isCanceled() && !d.infinity, "");
                }
                if (infMaho != null) infMaho.discard();
                // a domain's sure-hit: an open domain whose caster has the player in reach
                d.infinityReadyAt = 0;
                d.energy = d.maxEnergy();
                if (!d.infinity) com.jacob.jjk.sorcery.Infinity.toggle(player);
                infCaster = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000d0e1"), "jjk_domain"));
                infCaster.moveTo(player.getX() + 3, 200, player.getZ(), 0, 0);
                SorcererData cd = Sorcery.data(infCaster);
                cd.innate = com.jacob.jjk.sorcery.Innate.IDLE_TRANSFIGURATION;
                cd.xp = com.jacob.jjk.sorcery.Grades.XP_REQUIRED[com.jacob.jjk.sorcery.Grades.SPECIAL];
                cd.domainMastery = 400;
                com.jacob.jjk.domain.Domains.forceOpen(infCaster);
            }
            case 3140 -> {
                var sure = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().playerAttack(infCaster), 2f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(sure);
                check("a domain's sure-hit isn't stopped by Infinity", !sure.isCanceled() && d.infinity, "");
                var other = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(level.damageSources().mobAttack(infHusk), 2f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(other);
                check("but everyone else's attacks still are", other.isCanceled(), "");
                var a = com.jacob.jjk.domain.Domains.owned(infCaster);
                if (a != null) a.ticks = a.duration;
                infHusk.discard();
                d.infinity = false;
                d.innate = com.jacob.jjk.sorcery.Innate.LIMITLESS;
                java.util.List<String> never = new java.util.ArrayList<>();
                for (String k : com.jacob.jjk.quest.Milestones.ALL)
                    // these four need a real player (one in the world's entity lists, or taken into the domain dimension): QuestBookTest covers them
                    if (!java.util.Set.of("domain_clash", "survived_curse_domain", "site_cleared", "sukuna_defeated").contains(k)
                            && com.jacob.jjk.quest.Milestones.REQUESTED.stream().noneMatch(x -> x.endsWith(":" + k))) never.add(k);
                check("every quest milestone is reached by real play somewhere in this test", never.isEmpty(), "never: " + never);
            }
            case 3127 -> {   // ============================================================ summons: outlines, riding, the absorb marker
                player.getInventory().clearContent();
                // a released curse is outlined as a summon; a curse you could absorb is marked
                var servant = (com.jacob.jjk.curse.CurseEntity) ModEntities.<com.jacob.jjk.curse.CurseEntity>type(com.jacob.jjk.curse.CurseType.FLY_HEAD).create(level);
                servant.moveTo(player.getX() + 2, player.getY(), player.getZ(), 0, 0);
                level.addFreshEntity(servant);
                servant.serve(player);
                check("a released curse has its own outline (a summon, not a curse)", com.jacob.jjk.sorcery.CeSense.kindOf(servant) == com.jacob.jjk.sorcery.CeSense.SUMMON, "");
                check("and the client is told it serves someone", servant.isServantClient(), "");
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.CURSED_SPIRIT_MANIPULATION);
                d.spirits.clear();
                var weak = spawn(EntityType.HUSK, 0);
                weak.discard();
                var lurk = (com.jacob.jjk.curse.CurseEntity) ModEntities.<com.jacob.jjk.curse.CurseEntity>type(com.jacob.jjk.curse.CurseType.LURKER).create(level);
                lurk.moveTo(player.getX() - 3, player.getY(), player.getZ(), 0, 0);
                lurk.setNoAi(true);
                level.addFreshEntity(lurk);
                var sensed = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("a healthy curse isn't marked absorbable", has(sensed, lurk.getId(), com.jacob.jjk.sorcery.CeSense.CURSE), "");
                lurk.setHealth(lurk.getMaxHealth() * 0.3f);
                sensed = com.jacob.jjk.sorcery.CeSense.compute(player, true);
                check("a weakened one is marked: it can be absorbed now", has(sensed, lurk.getId(), com.jacob.jjk.sorcery.CeSense.ABSORBABLE), "");
                lurk.discard();
                // riding a flying servant (fresh players: a player who just got off something can't get on again for a moment)
                var rider = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-0000000041d1"), "jjk_rider"));
                var stranger = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-0000000041d2"), "jjk_rider2"));
                for (var fp : java.util.List.of(rider, stranger)) {
                    fp.getInventory().clearContent();
                    fp.moveTo(player.getX() + 1, player.getY(), player.getZ(), 0, 0);
                }
                // (fake players can't actually ride anything, so the rules are checked rather than the mounting)
                servant.serve(rider);
                check("its master can ride a flying curse they released", servant.canBeRiddenBy(rider), "");
                check("but nobody else can", !servant.canBeRiddenBy(stranger), "");
                servant.discard();
                var ground = (com.jacob.jjk.curse.CurseEntity) ModEntities.<com.jacob.jjk.curse.CurseEntity>type(com.jacob.jjk.curse.CurseType.GLUTTON).create(level);
                ground.moveTo(player.getX() - 2, player.getY(), player.getZ(), 0, 0);
                level.addFreshEntity(ground);
                ground.serve(stranger);
                check("a curse that walks can't be ridden", !ground.canBeRiddenBy(stranger), "");
                ground.discard();
                var hundred = (com.jacob.jjk.curse.CurseEntity) ModEntities.<com.jacob.jjk.curse.CurseEntity>type(com.jacob.jjk.curse.CurseType.HUNDRED_EYE).create(level);
                hundred.moveTo(player.getX() - 2, player.getY(), player.getZ(), 0, 0);
                level.addFreshEntity(hundred);
                check("a wild flying curse can't be ridden", !hundred.canBeRiddenBy(rider), "");
                hundred.serve(rider);
                check("the Hundred-Eye can, once it serves you", hundred.canBeRiddenBy(rider), "");
                hundred.discard();
                // Nue carries more than one
                var nueRider = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-0000000041d3"), "jjk_rider3"));
                var nueFriend = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-0000000041d4"), "jjk_rider4"));
                var nue = (com.jacob.jjk.shadows.NueEntity) com.jacob.jjk.registry.ModEntities.SHIKI.get(com.jacob.jjk.shadows.Shiki.NUE).get().create(level);
                nue.moveTo(player.getX(), player.getY() + 3, player.getZ(), 0, 0);
                nue.bind(nueRider, false);
                level.addFreshEntity(nue);
                check("nobody can grab onto a Nue its summoner isn't flying", !nue.canGrab(nueFriend, false), "");
                check("with the summoner aboard, someone else can grab on", nue.canGrab(nueFriend, true), "");
                check("the summoner doesn't count as grabbing on", !nue.canGrab(nueRider, true), "");
                check("up to three hang from it", com.jacob.jjk.shadows.NueEntity.MAX_RIDERS == 3, "");
                nue.discard();
                com.jacob.jjk.shadows.TenShadows.setInnate(player, com.jacob.jjk.sorcery.Innate.LIMITLESS);
            }
            case 3125 -> {   // ============================================================ Rebirth Seal (technique reroll)
                var rb = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000b057"), "jjk_reborn"));
                rb.getInventory().clearContent();
                SorcererData rd = Sorcery.data(rb);
                rd.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                rd.sixEyes = true;
                rd.setInnate(com.jacob.jjk.sorcery.Innate.TEN_SHADOWS);
                rd.xp = Grades.XP_REQUIRED[3] + 50;
                rd.domainMastery = 120;
                rd.shikiTamed = 5;
                rd.rerollChoices.clear();
                com.jacob.jjk.sorcery.Reroll.open(rb);
                var offer = new java.util.ArrayList<>(rd.rerollChoices);
                check("a Rebirth Seal offers three different techniques", offer.size() == 3 && new java.util.HashSet<>(offer).size() == 3, offer.toString());
                check("never the one you have, and no frail-bodied puppets for the Six Eyes",
                        !offer.contains(com.jacob.jjk.sorcery.Innate.TEN_SHADOWS.ordinal()) && !offer.contains(com.jacob.jjk.sorcery.Innate.PUPPET_MANIPULATION.ordinal()), offer.toString());
                com.jacob.jjk.sorcery.Reroll.open(rb);
                check("the offer stays the same until you take one", rd.rerollChoices.equals(offer), rd.rerollChoices.toString());
                int outside = -1;
                for (var i : com.jacob.jjk.sorcery.Innate.values()) if (!offer.contains(i.ordinal())) outside = i.ordinal();
                check("a technique that wasn't offered can't be taken", !com.jacob.jjk.sorcery.Reroll.pick(rb, outside), "");
                check("and nothing happens without a seal", !com.jacob.jjk.sorcery.Reroll.pick(rb, offer.get(0)) && rd.innate == com.jacob.jjk.sorcery.Innate.TEN_SHADOWS, "");
                rb.getInventory().add(new net.minecraft.world.item.ItemStack(com.jacob.jjk.registry.ModItems.REBIRTH_SEAL.get()));
                boolean took = com.jacob.jjk.sorcery.Reroll.pick(rb, offer.get(0));
                check("taking one rewrites the technique", took && rd.innate.ordinal() == offer.get(0), rd.innate.name());
                check("and costs a grade, the seal and the old technique's progress", rd.grade() == 2 && rd.xp == Grades.XP_REQUIRED[2]
                        && rd.domainMastery == 0 && rd.shikiTamed == 0 && rd.rerollChoices.isEmpty()
                        && rb.getInventory().countItem(com.jacob.jjk.registry.ModItems.REBIRTH_SEAL.get()) == 0,
                        "grade " + rd.grade() + " mastery " + rd.domainMastery + " shiki " + rd.shikiTamed + " left " + rd.rerollChoices);
                check("Six Eyes stays", rd.sixEyes, "");
                com.jacob.jjk.sorcery.Reroll.open(rb);
                check("the next seal draws a fresh three", rd.rerollChoices.size() == 3 && !rd.rerollChoices.contains(rd.innate.ordinal()), rd.rerollChoices.toString());
                rd.rerollChoices.clear();
                rd.restriction = com.jacob.jjk.sorcery.Restriction.PHYSICAL;
                com.jacob.jjk.sorcery.Reroll.open(rb);
                check("a body with no cursed energy has nothing to reroll", rd.rerollChoices.isEmpty(), "");
                rd.restriction = com.jacob.jjk.sorcery.Restriction.NONE;
                // the odds follow the first-join roll
                rd.setInnate(com.jacob.jjk.sorcery.Innate.ICE_FORMATION);
                rd.sixEyes = false;
                int limitless = 0, speech = 0;
                for (int n = 0; n < 3000; n++) {
                    var h = com.jacob.jjk.sorcery.Reroll.draw(rd, level.random);
                    if (h.contains(com.jacob.jjk.sorcery.Innate.LIMITLESS)) limitless++;
                    if (h.contains(com.jacob.jjk.sorcery.Innate.CURSED_SPEECH)) speech++;
                }
                check("rare techniques stay rare in the offer", limitless < speech, "Limitless in " + limitless + " of 3000 hands, Cursed Speech in " + speech);
            }
            case 3180 -> {   // ============================================================ boss rewards
                player.getInventory().clearContent();
                var helper = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000b055"), "jjk_helper"));
                var idler = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new GameProfile(UUID.fromString("0000a1b2-0000-0000-0000-00000000b056"), "jjk_idler"));
                helper.getInventory().clearContent();
                idler.getInventory().clearContent();
                SorcererData hd = Sorcery.data(helper);
                d.bossesBeaten.clear();
                hd.bossesBeaten.clear();
                Sorcery.data(idler).bossesBeaten.clear();
                Sorcery.applyAttributes(player, d);
                com.jacob.jjk.curse.BossRewards.testRewards = true;
                com.jacob.jjk.curse.BossRewards.testPlayers = id -> id.equals(helper.getUUID()) ? helper : id.equals(idler.getUUID()) ? idler : null;
                float hp0 = player.getMaxHealth(), ce0 = d.maxEnergy();
                var cinder = add(CurseType.CINDER_DISASTER, player.getX() + 3, player.getZ(), 0, true);
                java.util.function.BiConsumer<net.minecraft.world.entity.player.Player, Float> hit = (who, amt) -> {
                    cinder.invulnerableTime = 0;
                    cinder.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(who, who)), amt);
                };
                hit.accept(helper, cinder.getMaxHealth() * 0.10f);
                hit.accept(idler, 1f);
                for (int i = 0; i < 60 && cinder.isAlive(); i++) hit.accept(player, cinder.getMaxHealth());
                check("(the Cinder Disaster went down)", !cinder.isAlive(), "hp " + cinder.getHealth());
                var heart = new net.minecraft.world.item.ItemStack(com.jacob.jjk.curse.BossRewards.CINDER_HEART.get());
                check("the killer gets the boss's trophy", player.getInventory().contains(heart), "");
                check("so does everyone else who really fought it", helper.getInventory().contains(heart), "");
                check("but not someone who only scratched it", !idler.getInventory().contains(heart) && !Sorcery.data(idler).bossesBeaten.contains("cinder_disaster"), "");
                check("each fighter gets their own calamity cores", player.getInventory().countItem(com.jacob.jjk.armor.CursedArmor.CORE.get()) >= 2
                        && helper.getInventory().countItem(com.jacob.jjk.armor.CursedArmor.CORE.get()) >= 2, "");
                check("and a relic on the first kill", java.util.stream.Stream.of(ModItems.PLAYFUL_CLOUD, ModItems.INVERTED_SPEAR, ModItems.KAMUTOKE, ModItems.SPLIT_SOUL_KATANA,
                        ModItems.CHAIN, ModItems.EXECUTIONER_SWORD, ModItems.KUSAKABE_KATANA, ModItems.DEATH_PAINTING_WOMB).anyMatch(r -> player.getInventory().countItem(r.get()) > 0), "");
                check("a first kill is a permanent boon: +2 max health, +10 max cursed energy", Math.abs(player.getMaxHealth() - hp0 - 2) < 0.01f && Math.abs(d.maxEnergy() - ce0 - 10) < 0.01f,
                        hp0 + " -> " + player.getMaxHealth() + ", " + ce0 + " -> " + d.maxEnergy());
                var cinder2 = add(CurseType.CINDER_DISASTER, player.getX() + 3, player.getZ(), 0, true);
                for (int i = 0; i < 60 && cinder2.isAlive(); i++) { cinder2.invulnerableTime = 0; cinder2.hurt(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(player, player)), cinder2.getMaxHealth()); }
                com.jacob.jjk.curse.BossRewards.testRewards = false;
                check("a repeat kill: no second trophy, no second boon", player.getInventory().countItem(com.jacob.jjk.curse.BossRewards.CINDER_HEART.get()) == 1
                        && Math.abs(player.getMaxHealth() - hp0 - 2) < 0.01f, "");
                check("but more cores", player.getInventory().countItem(com.jacob.jjk.armor.CursedArmor.CORE.get()) >= 4, "");
                for (var ie : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player.getBoundingBox().inflate(12))) ie.discard();
                // trophy powers
                player.getInventory().clearContent();
                player.getInventory().add(new net.minecraft.world.item.ItemStack(com.jacob.jjk.curse.BossRewards.FLESH_EFFIGY.get()));
                var tech = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(helper, helper)), 10f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(tech);
                check("Flesh Effigy: techniques do 15% less", Math.abs(tech.getAmount() - 8.5f) < 0.01f, tech.getAmount() + "");
                helper.getInventory().add(new net.minecraft.world.item.ItemStack(com.jacob.jjk.curse.BossRewards.SHRINE_FANG.get()));
                player.getInventory().clearContent();
                var tech2 = new net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent(player,
                        new net.neoforged.neoforge.common.damagesource.DamageContainer(com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(helper, helper)), 10f));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(tech2);
                check("Shrine Fang: your techniques hit 15% harder", Math.abs(tech2.getAmount() - 11.5f) < 0.01f, tech2.getAmount() + "");
                player.getInventory().add(new net.minecraft.world.item.ItemStack(com.jacob.jjk.curse.BossRewards.PROMISE_RIBBON.get()));
                player.getPersistentData().remove("jjk_ribbon_ready");
                var death = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player, player.damageSources().mobAttack(cinder));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(death);
                check("Promise Ribbon: a killing blow leaves you standing", death.isCanceled() && player.getHealth() > 0, "");
                var death2 = new net.neoforged.neoforge.event.entity.living.LivingDeathEvent(player, player.damageSources().mobAttack(cinder));
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(death2);
                check("...once every ten minutes", !death2.isCanceled(), "");
                player.getInventory().clearContent();
                helper.getInventory().clearContent();
                d.bossesBeaten.clear();
                Sorcery.applyAttributes(player, d);
            }
            case 1670 -> {   // they really generate, and they're very rare (spacing in chunks between attempts)
                var sets = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
                int[][] want = {{96}, {144}, {192}, {256}, {320}};
                String[] keys = {"shrine", "school", "womb", "sanctum", "chapel"};
                for (int i = 0; i < keys.length; i++) {
                    var set = sets.get(JJKMod.id("cursed_" + keys[i]));
                    int spacing = set != null && set.placement() instanceof net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement r ? r.spacing() : -1;
                    check("cursed " + keys[i] + "s are very rare (one try every " + want[i][0] + " chunks)", spacing == want[i][0], "spacing " + spacing);
                }
                // and the nearest shrine really is out there (a far search: they're rare now)
                var pos = level.getChunkSource().getGenerator().findNearestMapStructure(level,
                        net.minecraft.core.HolderSet.direct(level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getHolderOrThrow(
                                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE, JJKMod.id("cursed_shrine")))),
                        new BlockPos(0, 64, 0), 400, false);
                check("a cursed shrine still generates (nearest " + (pos == null ? "none" : (int) Math.sqrt(pos.getFirst().distSqr(BlockPos.ZERO)) + " blocks") + " away)", pos != null, "");
            }
            default -> {}
        }
    }

    private static net.minecraft.world.entity.monster.Husk flHusk, dmHusk;
    private static net.minecraft.world.entity.animal.Pig dmPig;
    private static net.minecraft.world.entity.monster.Zombie dmZombie;
    private static float dmHp, rctHp, rctCe, rctCurseHp;
    private static long rctBurn;
    private static CurseEntity rctCurse;
    private static java.util.List<BlockPos> dmShell = java.util.List.of();
    private static net.minecraft.world.entity.animal.Pig flPig;
    private static net.minecraft.world.entity.animal.Sheep flSheep;
    private static float flHp, flSheepHp;
    private static CurseEntity csmCurse;
    private static CurseEntity csmServant;
    private static net.minecraft.world.entity.monster.Husk csmHusk;
    private static net.minecraft.world.entity.animal.Pig bwPig;
    private static net.minecraft.world.entity.animal.Sheep bwOther;
    private static final java.util.List<net.minecraft.world.entity.monster.Husk> bloodPigs = new java.util.ArrayList<>();
    private static float bleedHp;
    private static CurseEntity senseNear, senseFar;
    private static net.minecraft.world.entity.item.ItemEntity senseItem;
    private static net.minecraft.world.entity.monster.Zombie senseArmed, senseStick;
    private static FakePlayer tester2;
    private static Object[] puppetKeep;

    /** Seats a rider without asking it (FakePlayer.startRiding always refuses). */
    private static void forceRide(net.minecraft.world.entity.Entity rider, net.minecraft.world.entity.Entity vehicle) {
        try {
            var vf = net.minecraft.world.entity.Entity.class.getDeclaredField("vehicle");
            vf.setAccessible(true);
            vf.set(rider, vehicle);
            var pf = net.minecraft.world.entity.Entity.class.getDeclaredField("passengers");
            pf.setAccessible(true);
            pf.set(vehicle, com.google.common.collect.ImmutableList.of(rider));
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }
    private static net.minecraft.world.entity.monster.Husk puppetA, puppetB;
    private static com.jacob.jjk.puppet.MechEntity testMech;
    private static float puppetE;
    private static net.minecraft.world.entity.monster.Husk gamblePig;
    private static float gambleHp;
    private static net.minecraft.world.entity.animal.Pig effPig, effPig2;
    private static com.jacob.jjk.curse.RikaEntity rika;
    private static final java.util.List<Object[]> rikaTargets = new java.util.ArrayList<>();

    private static boolean has(com.jacob.jjk.network.SensePayload p, int id, int kind) {
        for (int i = 0; i < p.ids().length; i++) if (p.ids()[i] == id && (kind < 0 || p.kinds()[i] == kind)) return true;
        return false;
    }

    private static boolean hasBlock(com.jacob.jjk.network.SensePayload p, BlockPos b) {
        for (long l : p.blocks()) if (l == b.asLong()) return true;
        return false;
    }
    private static com.jacob.jjk.shadows.MahoragaEntity maho;
    private static float mahoFirst;
    private static net.minecraft.world.entity.monster.Husk mahoHusk;
    private static float tsEnergy;
    private static com.jacob.jjk.shadows.ShikigamiEntity tsTotality, tsNue;
    private static com.jacob.jjk.shadows.ToadEntity tsToad;
    private static net.minecraft.world.entity.animal.Pig tsNuePig, tsTonguePig;
    private static net.minecraft.world.entity.monster.Husk tsHusk;

    private static final java.util.List<CurseEntity> curses = new java.util.ArrayList<>();
    private static net.minecraft.world.entity.animal.Pig slamVictim, beamVictim, grubVictim, dollVictim, eyeVictim, tekeVictim, rokuNear, rokuFar, webVictim,
            cinderVictim, rootVictim, sporeVictim, swarmVictim, surgeVictim, slashFront, slashBehind;
    private static GnawingGrubEntity grub;
    private static net.minecraft.world.entity.animal.Pig whirlPig, chainPig, slashPig;
    private static net.minecraft.world.entity.LivingEntity redFar;
    private static CurseEntity chainCurse, nailT, crowT, ropeT;
    private static net.minecraft.world.entity.animal.Pig kA, kB, kC, kamA, kamB;
    private static float crowHp0;
    private static net.minecraft.world.entity.animal.Pig stunPig, sealPig;
    private static CurseEntity stunCurse, sealT;
    private static net.minecraft.world.item.ItemStack cube;
    private static com.jacob.jjk.tool.last.VeilEntity veil;
    private static CurseEntity veilCurse;
    private static net.minecraft.world.entity.animal.Pig veilPig;

    /** A target that survives a Special Grade's hits, for tests about what happens to it rather than whether it dies. */
    private static void sturdy(net.minecraft.world.entity.LivingEntity e) {
        e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        e.setHealth(200);
    }

    private static int fingerHits(ServerLevel level, String table) {
        LootTable t = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.withDefaultNamespace(table)));
        int hits = 0;
        for (int i = 0; i < 400; i++) {
            LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
            for (ItemStack s : t.getRandomItems(params)) if (s.is(ModItems.SUKUNA_FINGER.get())) { hits++; break; }
        }
        return hits;
    }

    private static boolean hurtOrDead(net.minecraft.world.entity.LivingEntity e) {
        return !e.isAlive() || e.getHealth() < e.getMaxHealth();
    }
    private static CurseEntity curseProbe;
    private static TekeTekeEntity teke;
    private static FleshDisasterEntity flesh;
    private static BlockPos webPos;
    private static net.minecraft.world.phys.Vec3 surgeStart;

    private static CurseEntity curse(CurseType t) {
        return curses.stream().filter(e -> e.curseType() == t).findFirst().orElseThrow();
    }

    private static CurseEntity add(CurseType t, double x, double z, float yaw, boolean noAi) {
        CurseEntity e = ModEntities.type(t).create(level);
        e.moveTo(x, 200, z, yaw, 0);
        e.setYHeadRot(yaw);
        e.setYBodyRot(yaw);
        e.setNoAi(noAi);
        level.addFreshEntity(e);
        return e;
    }

    private static net.minecraft.world.entity.monster.Husk b4Zombie, b4Bow, b4Rika, b4Batto;
    private static CurseEntity cdCurse;
    private static net.minecraft.world.entity.monster.Husk skHusk;
    private static float skHp;
    private static com.jacob.jjk.sukuna.SukunaEntity skBoss;
    private static net.minecraft.world.entity.monster.Husk cdHusk;
    private static float cdHp;
    private static CurseEntity b4Curse;
    private static com.jacob.jjk.puppet.PuppetEntity b4Corpse;
    private static net.minecraft.world.entity.animal.Pig b4Rot;
    private static net.minecraft.world.entity.projectile.Arrow b4Arrow;
    private static float b4RotHp, b4BattoHp;
    private static int b4Arrows;

    private static net.minecraft.world.entity.monster.Husk zombie(double x, double z) {   // a husk: doesn't burn in the sun
        var e = EntityType.HUSK.create(level);
        e.moveTo(x, 200, z, 180, 0);
        e.setNoAi(true);
        e.setPersistenceRequired();
        level.addFreshEntity(e);
        return e;
    }

    private static net.minecraft.world.entity.animal.Pig pig(double x, double z) {
        var p = EntityType.PIG.create(level);
        p.moveTo(x, 200, z, 0, 0);
        p.setNoAi(true);
        level.addFreshEntity(p);
        return p;
    }

    /** A bigger flat stone floor for the curse tests. */
    private static void arena() {
        for (int x = -16; x <= 16; x++) for (int z = -6; z <= 62; z++) {
            level.setBlock(new BlockPos(x, 199, z), Blocks.STONE.defaultBlockState(), 3);
            for (int y = 200; y <= 210; y++) level.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private SelfTest() {}
}
