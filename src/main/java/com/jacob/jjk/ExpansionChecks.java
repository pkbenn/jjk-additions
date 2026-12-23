package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.BossRewards;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseScaling;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.QuicksilverAlchemistEntity;
import com.jacob.jjk.curse.RivalSorcererEntity;
import com.jacob.jjk.curse.Rivals;
import com.jacob.jjk.curse.SkilledCurse;
import com.jacob.jjk.innate.EnergyDischarge;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.shadows.Shiki;
import com.jacob.jjk.shadows.ShikigamiEntity;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static com.jacob.jjk.AdditionsChecks.LOG;
import static com.jacob.jjk.AdditionsChecks.check;
import static com.jacob.jjk.AdditionsChecks.spawn;

/** JJK Additions: checks for the 0.61 expansion, run with the others. */
public final class ExpansionChecks {
    static void run(ServerLevel level) {
        shikigami(level);
        aggro(level);
        truce(level);
        rewards(level);
        discharge(level);
        beasts(level);
        rivals(level);
        trophies(level);
        renamed(level);
        leviathan(level);
    }

    /** A world saved before the four curses were renamed: everything that held an old id still finds its curse. */
    private static void renamed(ServerLevel level) {
        List<String> wrong = new ArrayList<>();
        var data = new com.jacob.jjk.sorcery.SorcererData();
        CurseType.RENAMED.forEach((old, now) -> {
            var mob = new net.minecraft.nbt.CompoundTag();
            mob.putString("id", "jjk:" + old);
            var e = EntityType.create(mob, level).orElse(null);
            if (!(e instanceof CurseEntity c) || !c.curseType().id.equals(now)) wrong.add("saved mob " + old);
            for (String item : new String[]{old + "_spawn_egg", "talisman_" + old}) {
                var tag = new net.minecraft.nbt.CompoundTag();
                tag.putString("id", "jjk:" + item);
                tag.putInt("count", 1);
                if (net.minecraft.world.item.ItemStack.parseOptional(level.registryAccess(), tag).isEmpty()) wrong.add("saved item " + item);
            }
            data.spirits.add(old);
            data.bossesBeaten.add(old);
            data.exorcised.put(old, 3);
        });
        var back = new com.jacob.jjk.sorcery.SorcererData();
        back.deserializeNBT(level.registryAccess(), data.serializeNBT(level.registryAccess()));
        for (String now : CurseType.RENAMED.values())
            if (!back.spirits.contains(now) || !back.bossesBeaten.contains(now) || back.exorcised.getOrDefault(now, 0) != 3) wrong.add("player record " + now);
        check("worlds saved with the old curse names still load", wrong.isEmpty(), "lost: " + wrong);
    }

    /** Special Grade without anything of a boss, and its beam is half a Granite Blast. */
    private static void leviathan(ServerLevel level) {
        CurseType type = CurseType.STORMWAKE_LEVIATHAN;
        CurseEntity c = Phase7Checks.curse(level, type, 2.5, 0.5);
        boolean boss = type.isBoss() || BossRewards.isBoss(type) || com.jacob.jjk.world.Respawns.TALISMANS.containsKey(type) || com.jacob.jjk.curse.BossArena.special(c);
        check("the Stormwake Leviathan is Special Grade, last in the list, and no boss", !boss && type.isSpecial() && type.ordinal() == CurseType.values().length - 1, "");
        CurseEntity prey = Phase7Checks.curse(level, CurseType.CINDER_DISASTER, 12.5, 0.5);
        prey.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        ServerPlayer p = sorcerer(level, "leviathan", Innate.CURSED_SPIRIT_MANIPULATION, 4);
        c.serve(p);   // (wild curses don't hurt each other)
        float before = prey.getHealth();
        EnergyDischarge.shoot(c, c.getEyePosition(), prey.getBoundingBox().getCenter().subtract(c.getEyePosition()), 0.5, 0.35);
        for (int i = 0; i < 20; i++) EnergyDischarge.fly();
        float dealt = before - prey.getHealth();
        check("its beam does half of a full Granite Blast", Math.abs(dealt - 241.5) < 2, "dealt " + dealt);
        c.discard();
        prey.discard();
        Phase7Checks.leave(p);
    }

    static ServerPlayer sorcerer(ServerLevel level, String name, Innate innate, int grade) {
        ServerPlayer p = Phase7Checks.player(level, name);   // (a fake one can't be hurt)
        p.moveTo(10.5, 201, 8.5, 0, 0);
        var d = Sorcery.data(p);
        d.innate = innate;
        d.xp = Grades.XP_REQUIRED[grade];
        d.energy = d.maxEnergy();
        return p;
    }

    static ShikigamiEntity shiki(ServerLevel level, ServerPlayer p, Shiki kind, boolean wild) {
        ShikigamiEntity e = (ShikigamiEntity) ModEntities.SHIKI.get(kind).get().create(level);
        e.moveTo(p.getX() + 1, p.getY(), p.getZ(), 0, 0);
        e.bind(p, wild);
        return e;
    }

    private static void shikigami(ServerLevel level) {
        ServerPlayer p = sorcerer(level, "shadows", Innate.TEN_SHADOWS, 0);
        double sukuna = CurseScaling.sukunaHealth();
        List<String> wrong = new ArrayList<>();
        double[] scale = {1, 1.5, 2, 3, 4};
        for (int g = 0; g < 5; g++) {
            Sorcery.data(p).xp = Grades.XP_REQUIRED[g];
            float dog = shiki(level, p, Shiki.DOG_WHITE, false).getMaxHealth(), maho = shiki(level, p, Shiki.MAHORAGA, false).getMaxHealth();
            LOG.info("TABLE shikigami at {}: dog {}, Nue {}, Toad {}, Totality {}, Mahoraga {} (Sukuna {})", Grades.NAMES[g], dog, shiki(level, p, Shiki.NUE, false).getMaxHealth(),
                    shiki(level, p, Shiki.TOAD, false).getMaxHealth(), shiki(level, p, Shiki.TOTALITY, false).getMaxHealth(), maho, sukuna);
            if (Math.abs(dog - 48 * scale[g]) > 0.1 || Math.abs(maho - sukuna * 0.9 * scale[g] / 4) > 1 || maho >= sukuna) wrong.add(Grades.NAMES[g] + " " + dog + "/" + maho);
        }
        check("shikigami health follows the summoner's grade, and Mahoraga stays under Sukuna", wrong.isEmpty(), "wrong: " + wrong);
        check("a taming ritual is as hard as before", shiki(level, p, Shiki.MAHORAGA, true).getMaxHealth() == 450, "");
        Phase7Checks.leave(p);
    }

    private static CurseEntity servant(ServerLevel level, ServerPlayer p, double x) {
        CurseEntity c = Phase7Checks.curse(level, CurseType.GLUTTON, x, 8.5);
        c.serve(p);
        com.jacob.jjk.innate.SpiritManipulation.adopt(p, c);
        return c;
    }

    private static void aggro(ServerLevel level) {
        ServerPlayer p = sorcerer(level, "aggro", Innate.CURSED_SPIRIT_MANIPULATION, 4);
        CurseEntity a = servant(level, p, 6.5), b = servant(level, p, 9.5);
        var zombie = spawn(level, EntityType.ZOMBIE, 12.5);
        a.hurt(level.damageSources().mobAttack(zombie), 3);
        boolean both = a.getTarget() == zombie && b.getTarget() == zombie;
        a.setTarget(null);
        b.setTarget(null);
        a.hurt(level.damageSources().playerAttack(p), 3);
        a.hurt(level.damageSources().mobAttack(b), 3);
        check("hurting one summon turns all of them on the attacker, never on the owner or each other", both && a.getTarget() == null && b.getTarget() == null, a.getTarget() + " " + b.getTarget());
        zombie.discard();
        com.jacob.jjk.innate.SpiritManipulation.recallAll(p, false);
        Phase7Checks.leave(p);
    }

    private static void truce(ServerLevel level) {
        var golem = spawn(level, EntityType.IRON_GOLEM, 6.5);
        CurseEntity c = Phase7Checks.curse(level, CurseType.GLUTTON, 9.5, 8.5);
        golem.setTarget(c);
        c.setTarget(golem);
        float before = golem.getHealth();
        golem.hurt(level.damageSources().mobAttack(c), 10);
        check("iron golems and curses ignore each other", golem.getTarget() == null && c.getTarget() == null && golem.getHealth() == before && !c.victims(c.getBoundingBox().inflate(8)).contains(golem),
                "golem -> " + golem.getTarget() + ", curse -> " + c.getTarget() + ", health " + golem.getHealth());
        golem.discard();
        c.discard();
    }

    private static void rewards(ServerLevel level) {
        var rolls = new TreeMap<String, Integer>();
        boolean banned = false;
        for (int i = 0; i < 5000; i++) {
            var s = BossRewards.rare("bossRare", level.random);
            banned |= s.isEmpty() || s.is(ModItems.REBIRTH_SEAL.get()) || s.is(ModItems.PRISON_REALM.get()) || s.is(ModItems.SUKUNA_FINGER.get());
            rolls.merge(s.getHoverName().getString(), 1, Integer::sum);
        }
        LOG.info("TABLE 5000 rare boss items: {}", rolls);
        check("the rare pool is the six approved items", !banned && rolls.size() == 6, rolls.toString());
        check("the Unbound Rebirth Seal is a separate roll under a finger's, never guaranteed", CurseNumbers.get("bossLoot.rebirthSealChance") < 0.01 && CurseNumbers.get("bossLoot.rebirthSealChance") > 0, "");
    }

    private static void discharge(ServerLevel level) {
        int[][] approved = {{23, 62, 89}, {35, 94, 181}, {46, 125, 242}, {69, 187, 362}, {92, 250, 483}};
        boolean ok = true;
        for (int g = 0; g < 5; g++) {
            float[] got = {EnergyDischarge.damage(g, 10, 0), EnergyDischarge.damage(g, 70, 0.5f), g == 0 ? EnergyDischarge.damage(g, 100, 0.75f) : EnergyDischarge.damage(g, 130, 1)};
            LOG.info("TABLE Granite Blast at {}: tap {}, half {}, full {}", Grades.NAMES[g], got[0], got[1], got[2]);
            for (int i = 0; i < 3; i++) ok &= Math.abs(got[i] - approved[g][i]) <= 1;
        }
        check("the Granite Blast formula gives the approved table", ok, "");

        // what really lands on a mob, with no grade bonus on top
        ServerPlayer p = sorcerer(level, "blast", Innate.ENERGY_DISCHARGE, 4);
        p.moveTo(2.5, 201, 0.5, -90, 0);   // looking +x, along the row the mobs stand on
        p.setYHeadRot(-90);
        CurseEntity c = Phase7Checks.curse(level, CurseType.CINDER_DISASTER, 9.5, 0.5);
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
        float before = c.getHealth();
        var d = Sorcery.data(p);
        EnergyDischarge.key(p, d, 1);
        for (int i = 0; i < 250; i++) EnergyDischarge.tick(p, d);
        float spent = d.maxEnergy() - d.energy;
        EnergyDischarge.release(p);
        EnergyDischarge.fly();
        boolean travels = c.getHealth() == before;
        for (int i = 0; i < 20; i++) EnergyDischarge.fly();
        float dealt = before - c.getHealth();
        check("the Granite Blast takes time to arrive", travels, "");
        check("a full Special Grade blast deals its 483, and never more than a tenth of Sukuna", dealt > 460 && dealt <= EnergyDischarge.cap(), "dealt " + dealt + ", cap " + EnergyDischarge.cap() + ", energy spent " + spent);
        d.innateCd[1] = 0;
        d.energy = 25;
        EnergyDischarge.key(p, d, 1);
        for (int i = 0; i < 100; i++) EnergyDischarge.tick(p, d);
        check("running dry fires the blast by itself", !EnergyDischarge.charging(p) && d.innateCd[1] > 0, "energy " + d.energy);
        for (int i = 0; i < 20; i++) EnergyDischarge.fly();

        // whoever steps out of its way is safe, and the wall behind them stays whole
        var wall = net.minecraft.core.BlockPos.containing(p.getEyePosition().add(p.getLookAngle().scale(12)));
        var was = level.getBlockState(wall);
        level.setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState());
        d.innateCd[1] = 0;
        d.energy = 25;
        c.invulnerableTime = 0;
        before = c.getHealth();
        EnergyDischarge.key(p, d, 1);
        EnergyDischarge.release(p);
        EnergyDischarge.fly();
        c.setPos(c.getX(), c.getY(), c.getZ() + 4);
        for (int i = 0; i < 20; i++) EnergyDischarge.fly();
        check("the Granite Blast misses who steps aside and breaks no block", c.getHealth() == before && level.getBlockState(wall).is(net.minecraft.world.level.block.Blocks.DIRT), "lost " + (before - c.getHealth()));
        level.setBlockAndUpdate(wall, was);
        c.discard();
        Phase7Checks.leave(p);
    }

    private static void beasts(ServerLevel level) {
        ServerPlayer p = sorcerer(level, "beasts", Innate.AUSPICIOUS_BEASTS, 4);
        p.moveTo(2.5, 201, 0.5, -90, 0);
        p.setYHeadRot(-90);
        var d = Sorcery.data(p);
        CurseEntity c = Phase7Checks.curse(level, CurseType.CINDER_DISASTER, 9.5, 0.5);
        float h0 = c.getHealth();
        com.jacob.jjk.innate.AuspiciousBeasts.key(p, d, 1);
        for (int i = 0; i < 40; i++) com.jacob.jjk.innate.AuspiciousBeasts.tick(p);
        float h1 = c.getHealth();
        c.invulnerableTime = 0;
        com.jacob.jjk.innate.AuspiciousBeasts.key(p, d, 3);
        for (int i = 0; i < 20; i++) com.jacob.jjk.innate.AuspiciousBeasts.tick(p);
        float h2 = c.getHealth();
        check("Kaichi finds its prey and Ryu goes through it", h1 < h0 && h2 < h1, "Kaichi " + (h0 - h1) + ", Ryu " + (h1 - h2));
        c.discard();
        p.setShiftKeyDown(true);
        com.jacob.jjk.innate.AuspiciousBeasts.key(p, d, 2);
        p.setShiftKeyDown(false);
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        float full = p.getHealth();
        p.hurt(level.damageSources().generic(), 8);
        float took = full - p.getHealth(), mid = p.getHealth();
        for (int i = 0; i < 201; i++) com.jacob.jjk.innate.AuspiciousBeasts.tick(p);
        check("Kirin halves a hit, then some of it comes back", took > 3 && took < 5 && p.getHealth() < mid && p.isAlive(), "took " + took + " of 8, then " + (mid - p.getHealth()));
        Phase7Checks.leave(p);
    }

    private static void rivals(ServerLevel level) {
        ServerPlayer p = sorcerer(level, "rivalled", Innate.TEN_SHADOWS, 0);
        List<String> wrong = new ArrayList<>();
        var seen = new TreeMap<String, Integer>();
        for (int g = 0; g < 5; g++) {
            Sorcery.data(p).xp = Grades.XP_REQUIRED[g];
            for (int i = 0; i < 60; i++) {
                var r = (RivalSorcererEntity) ModEntities.CURSES.get(CurseType.RIVAL_SORCERER).get().create(level);
                r.moveTo(12.5, 201, 8.5, 0, 0);
                r.finalizeSpawn(level, level.getCurrentDifficultyAt(r.blockPosition()), net.minecraft.world.entity.MobSpawnType.EVENT, null);
                if (r.grade() > Math.min(g, 3)) wrong.add(Grades.NAMES[g] + " met " + r.grade());
                var s = r.loot();
                if (s.isEmpty() || s.is(ModItems.SUKUNA_FINGER.get()) || s.is(ModItems.REBIRTH_SEAL.get()) || s.is(ModItems.PRISON_REALM.get())) wrong.add("drops " + s);
                seen.merge(s.getHoverName().getString(), 1, Integer::sum);
            }
        }
        LOG.info("TABLE what 300 rivals would drop: {}", seen);
        check("rivals never outrank the player or pass Grade 1, and drop one thing that isn't ultra-rare", wrong.isEmpty(), "wrong: " + wrong);
        Sorcery.data(p).xp = Grades.XP_REQUIRED[4];
        RivalSorcererEntity came = null;
        int tries = 0;
        while (came == null && tries++ < 60) came = Rivals.come(p);
        check("one can turn up near a player", came != null && level.getEntity(came.getUUID()) != null, tries + " tries");
        if (came != null) {
            came.moveTo(p.getX() + 20, p.getY(), p.getZ());
            boolean keeps = !came.loses(p);
            came.setTarget(p);
            came.moveTo(p.getX() + 40, p.getY(), p.getZ());
            check("a rival loses whoever gets 32 blocks away", keeps && came.loses(p) && came.getTarget() == null, "");
            came.discard();
        }
        boolean up = Rivals.outdoors(p);
        p.moveTo(p.getX(), -55, p.getZ());
        check("rivals only come to players on the surface", up && !Rivals.outdoors(p) && Rivals.come(p) == null, "outdoors up there " + up);
        Phase7Checks.leave(p);
    }

    private static void trophies(ServerLevel level) {
        ServerPlayer p = sorcerer(level, "trophies", Innate.TEN_SHADOWS, 4);
        float bare = BossRewards.shielded(p, 30, 1000);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(BossRewards.LIVING_METAL.get()));
        float first = BossRewards.shielded(p, 30, 1000), second = BossRewards.shielded(p, 30, 1100), later = BossRewards.shielded(p, 30, 1000 + 400);
        check("the Sphere of Living Metal swallows part of one hit every 20 seconds", bare == 30 && first == 20 && second == 30 && later == 20, first + " " + second + " " + later);
        p.getInventory().clearContent();
        p.getInventory().add(new net.minecraft.world.item.ItemStack(BossRewards.COCOON_HUSK.get()));
        float all = p.getHealth();
        float light = BossRewards.shielded(p, 1, 5000), deadly = BossRewards.shielded(p, all, 5001), during = BossRewards.shielded(p, 10, 5050), after = BossRewards.shielded(p, all, 5100);
        check("the Shed Cocoon Husk closes on a deadly hit for 3 seconds, then needs 2 minutes", light == 1 && Math.abs(deadly - all * 0.2f) < 0.01 && Math.abs(during - 2) < 0.01 && after == all,
                light + " " + deadly + " " + during + " " + after);
        Phase7Checks.leave(p);
    }

    // ---------------------------------------------------------------- over real ticks, in the middle of Phase 7's plan

    private static CurseEntity foe(ServerLevel level, CurseType type, double x) {
        CurseEntity f = (CurseEntity) ModEntities.CURSES.get(type).get().create(level);
        f.moveTo(x, 201, 8.5, 90, 0);
        f.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(0);
        f.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
        level.addFreshEntity(f);
        return f;
    }

    static int plan(ServerLevel level, int t) {
        List<String> landed = new ArrayList<>(), dud = new ArrayList<>(), casts = new ArrayList<>(), empty = new ArrayList<>();
        for (String move : List.of("CANNONEER.blast", "CANNONEER.quick", "CANNONEER.split", "FRAMEBOUND_HEIR.dash", "FRAMEBOUND_HEIR.flurry",
                "QUICKSILVER_ALCHEMIST.blades", "QUICKSILVER_ALCHEMIST.spikes", "QUICKSILVER_ALCHEMIST.horn")) {
            String[] m = move.split("[.]");
            Phase7Checks.at(t, () -> {
                Phase7Checks.home(level);
                Phase7Checks.foe = foe(level, CurseType.valueOf(m[0]), 15.5);
                Phase7Checks.low = 400;
            });
            Phase7Checks.at(t + 2, () -> {
                Phase7Checks.foe.setTarget(Phase7Checks.me);
                ((SkilledCurse) Phase7Checks.foe).use(m[1], Phase7Checks.me);
            });
            watch(t + 3, 60);
            Phase7Checks.at(t + 63, () -> {
                (Phase7Checks.low < 400 ? landed : dud).add(move.toLowerCase() + String.format(" %.1f", 400 - Phase7Checks.low));
                Phase7Checks.foe.discard();
            });
            t += 66;
        }
        boolean[] hindered = new boolean[1];
        for (Innate innate : Innate.values()) {
            for (int i = 3; i < 20; i++) Phase7Checks.at(t + i, () -> hindered[0] |= com.jacob.jjk.sorcery.Stun.isStunned(Phase7Checks.me));
            Phase7Checks.at(t, () -> {
                hindered[0] = false;
                Phase7Checks.home(level);
                var r = (RivalSorcererEntity) foe(level, CurseType.RIVAL_SORCERER, 14.5);
                r.setup(3, innate);
                r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(0);
                Phase7Checks.foe = r;
                Phase7Checks.low = 400;
            });
            Phase7Checks.at(t + 2, () -> {
                Phase7Checks.foe.setTarget(Phase7Checks.me);
                ((SkilledCurse) Phase7Checks.foe).use("technique", Phase7Checks.me);
            });
            watch(t + 3, 60);
            Phase7Checks.at(t + 63, () -> {
                // Cursed Speech only stops you, and Boogie Woogie only swaps you
                boolean worked = Phase7Checks.low < 400 || hindered[0] || Phase7Checks.me.distanceToSqr(12.5, 201, 8.5) > 1;
                (worked ? casts : empty).add(innate.name().toLowerCase() + String.format(" %.1f", 400 - Phase7Checks.low));
                Phase7Checks.foe.discard();
            });
            t += 66;
        }
        for (var arm : Map.of("lunge", ModItems.MIWA_KATANA, "shot", ModItems.MAI_REVOLVER).entrySet()) {
            Phase7Checks.at(t, () -> {
                Phase7Checks.home(level);
                var r = (RivalSorcererEntity) foe(level, CurseType.RIVAL_SORCERER, 16.5);
                r.setup(3, Innate.CURSED_SPEECH);
                r.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new net.minecraft.world.item.ItemStack(arm.getValue().get()));
                r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(0);
                r.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(0);
                Phase7Checks.foe = r;
                Phase7Checks.low = 400;
            });
            Phase7Checks.at(t + 2, () -> {
                Phase7Checks.foe.setTarget(Phase7Checks.me);
                ((SkilledCurse) Phase7Checks.foe).use(arm.getKey(), Phase7Checks.me);
            });
            watch(t + 3, 10);
            Phase7Checks.at(t + 13, () -> {
                (Phase7Checks.low < 400 ? landed : dud).add("rival." + arm.getKey() + String.format(" %.1f", 400 - Phase7Checks.low));
                Phase7Checks.foe.discard();
            });
            t += 16;
        }
        Phase7Checks.at(t, () -> {
            LOG.info("TABLE 0.61 boss moves on a player standing still (Hard, no armour): {}", landed);
            LOG.info("TABLE a Grade 1 rival's techniques, one cast each (Hard, no armour): {}", casts);
            check("every new boss move lands on a player who stands still", dud.isEmpty(), "missed: " + dud);
            check("rivals can use every technique in the mod", empty.isEmpty(), "did nothing: " + empty);
        });

        // the frame: still is safe, moving is not
        float[] kept = new float[1];
        for (boolean moves : new boolean[]{false, true}) {
            Phase7Checks.at(t += 5, () -> {
                Phase7Checks.home(level);
                Phase7Checks.foe = foe(level, CurseType.FRAMEBOUND_HEIR, 16.5);
                Phase7Checks.low = 400;
            });
            Phase7Checks.at(t + 2, () -> {
                Phase7Checks.foe.setTarget(Phase7Checks.me);
                ((SkilledCurse) Phase7Checks.foe).use("frame", Phase7Checks.me);
            });
            if (moves) Phase7Checks.at(t + 7, () -> Phase7Checks.me.teleportTo(12.5, 201, 9.5));
            watch(t + 3, 30);
            Phase7Checks.at(t + 34, () -> {
                if (!moves) kept[0] = Phase7Checks.low;
                else check("the frame spares whoever stands still and catches whoever moves", kept[0] == 400 && Phase7Checks.low < 400, "still " + kept[0] + ", moved " + Phase7Checks.low);
                Phase7Checks.foe.discard();
            });
            t += 36;
        }

        // the Perfect Sphere: a player walking round her (never sprinting) is never touched; one who stands still is gone
        Phase7Checks.at(t += 5, () -> {
            Phase7Checks.home(level);
            Phase7Checks.me.teleportTo(10.5, 201, 8.5);
            Phase7Checks.foe = foe(level, CurseType.QUICKSILVER_ALCHEMIST, 16.5);
            Phase7Checks.low = 400;
        });
        int s = t + 2;
        Phase7Checks.at(s, () -> {
            Phase7Checks.foe.setTarget(Phase7Checks.me);
            ((SkilledCurse) Phase7Checks.foe).use("sphere", Phase7Checks.me);
        });
        for (int i = 1; i < 245; i++) {
            double a = Math.PI + i * 0.21 / 6;
            Phase7Checks.at(s + i, () -> Phase7Checks.me.teleportTo(16.5 + Math.cos(a) * 6, 201, 8.5 + Math.sin(a) * 6));
        }
        watch(s + 1, 250);
        ServerPlayer[] idler = new ServerPlayer[1];
        Phase7Checks.at(s + 252, () -> {
            check("a player walking round her for the whole Perfect Sphere is never touched", Phase7Checks.low == 400 && ((QuicksilverAlchemistEntity) Phase7Checks.foe).orb() == null, "health " + Phase7Checks.low);
            Phase7Checks.home(level);
            Phase7Checks.me.teleportTo(30.5, 201, 2.5);
            idler[0] = Phase7Checks.player(level, "idler");
            idler[0].teleportTo(12.5, 201, 8.5);
            Phase7Checks.foe = foe(level, CurseType.QUICKSILVER_ALCHEMIST, 16.5);
            Phase7Checks.foe.setTarget(idler[0]);
            ((SkilledCurse) Phase7Checks.foe).use("sphere", idler[0]);
        });
        Phase7Checks.at(s + 340, () -> {
            check("it kills whoever lets it touch them", !idler[0].isAlive(), "health " + idler[0].getHealth());
            Phase7Checks.foe.discard();
            Phase7Checks.leave(idler[0]);
        });
        return com.jacob.jjk.world.EncounterChecks.plan(level, s + 345);
    }

    private static void watch(int from, int ticks) {
        for (int i = 0; i < ticks; i++) Phase7Checks.at(from + i, () -> Phase7Checks.low = Math.min(Phase7Checks.low, Phase7Checks.hp(Phase7Checks.me)));
    }

    /** For checks that live in other packages. */
    public static void later(int tick, Runnable r) {
        Phase7Checks.at(tick, r);
    }

    public static ServerPlayer fighter() {
        return Phase7Checks.me;
    }

    public static void verdict(String what, boolean ok, String detail) {
        check(what, ok, detail);
    }

    private ExpansionChecks() {}
}
