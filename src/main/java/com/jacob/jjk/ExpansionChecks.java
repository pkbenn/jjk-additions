package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.BossRewards;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseScaling;
import com.jacob.jjk.curse.CurseType;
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
import java.util.TreeMap;

import static com.jacob.jjk.AdditionsChecks.LOG;
import static com.jacob.jjk.AdditionsChecks.check;
import static com.jacob.jjk.AdditionsChecks.spawn;

/** JJK Additions: checks for the 0.61 expansion, run with the others. */
final class ExpansionChecks {
    static void run(ServerLevel level) {
        shikigami(level);
        aggro(level);
        truce(level);
        rewards(level);
        discharge(level);
        beasts(level);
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
        int[][] approved = {{13, 36, 51}, {20, 54, 104}, {26, 71, 138}, {40, 107, 207}, {53, 143, 276}};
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
        float dealt = before - c.getHealth();
        check("a full Special Grade blast deals its 276, and never more than a tenth of Sukuna", dealt > 260 && dealt <= EnergyDischarge.cap(), "dealt " + dealt + ", cap " + EnergyDischarge.cap() + ", energy spent " + spent);
        d.innateCd[1] = 0;
        d.energy = 25;
        EnergyDischarge.key(p, d, 1);
        for (int i = 0; i < 100; i++) EnergyDischarge.tick(p, d);
        check("running dry fires the blast by itself", !EnergyDischarge.charging(p) && d.innateCd[1] > 0, "energy " + d.energy);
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

    private ExpansionChecks() {}
}
