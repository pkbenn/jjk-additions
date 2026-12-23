package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.CursedMob;
import com.jacob.jjk.curse.CursedSwaps;
import com.jacob.jjk.curse.WailerEntity;
import com.jacob.jjk.sorcery.CeSense;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;

import static com.jacob.jjk.AdditionsChecks.check;
import static com.jacob.jjk.AdditionsChecks.spawn;

/** JJK Additions: the curses in ordinary mobs' bodies, run with the 0.61 checks. */
final class CursedMobChecks {
    static void run(ServerLevel level) {
        swaps(level);
        concealment(level);
        wailer(level);
    }

    /** How many of these spawns turned into their cursed version. Nothing is left behind. */
    static int swapped(ServerLevel level, EntityType<? extends Mob> type, MobSpawnType why, int times) {
        int n = 0;
        for (int i = 0; i < times; i++) {
            Mob m = type.create(level);
            m.moveTo(8.5, 201, 8.5, 0, 0);
            EventHooks.finalizeMobSpawn(m, level, level.getCurrentDifficultyAt(m.blockPosition()), why, null);
            var got = level.getEntitiesOfClass(CursedMob.class, new AABB(m.blockPosition()).inflate(1));
            if (m.isSpawnCancelled() != (got.size() == 1)) return -1;   // one for one, or something is wrong
            n += got.size();
            got.forEach(CursedMob::discard);
        }
        return n;
    }

    private static void swaps(ServerLevel level) {
        int natural = swapped(level, EntityType.CREEPER, MobSpawnType.NATURAL, 1000);
        int never = 0;
        for (MobSpawnType why : new MobSpawnType[]{MobSpawnType.SPAWNER, MobSpawnType.TRIAL_SPAWNER, MobSpawnType.BREEDING, MobSpawnType.SPAWN_EGG, MobSpawnType.COMMAND})
            never += Math.abs(swapped(level, EntityType.CREEPER, why, 200));
        double want = 1000 * CurseNumbers.get("cursedMobs.swapChance");
        check("creepers turn into Wailers one for one, at the configured share, and never from spawners, breeding or eggs",
                Math.abs(natural - want) < 50 && never == 0, natural + " of 1000 (wanted about " + want + "), others " + never);
        ServerPlayer p = ExpansionChecks.sorcerer(level, "gate", Innate.CURSED_SPIRIT_MANIPULATION, 1);
        BlockPos s = level.getSharedSpawnPos();
        boolean low = CursedSwaps.allowed(CurseType.TENOME, level, s.getX(), 201, s.getZ()), far = CursedSwaps.allowed(CurseType.TENOME, level, s.getX() + 1501, 201, s.getZ());
        boolean easy = CursedSwaps.allowed(CurseType.WAILER, level, s.getX(), 201, s.getZ());
        Phase7Checks.leave(p);
        p = ExpansionChecks.sorcerer(level, "gate2", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        boolean high = CursedSwaps.allowed(CurseType.TENOME, level, s.getX(), 201, s.getZ());
        Phase7Checks.leave(p);
        check("Grade 2 and up wait for a Grade 2 sorcerer or 1,500 blocks", !low && far && easy && high, "low " + low + ", far " + far + ", Grade 3 curse " + easy + ", high " + high);
    }

    static boolean felt(ServerPlayer p, CursedMob c) {
        for (int id : CeSense.compute(p, false).ids()) if (id == c.getId()) return true;
        return false;
    }

    private static void concealment(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "senser", Innate.CURSED_SPIRIT_MANIPULATION, 4);
        CursedMob c = Phase7Checks.curse(level, CurseType.WAILER, 6.5, 8.5);
        c.setCustomName(net.minecraft.network.chat.Component.literal("[Grade 3] Wailer"));   // (what the server add-on does to every curse)
        c.setCustomNameVisible(true);
        boolean hidden = c.concealed() && !c.hasCustomName() && !c.isCustomNameVisible() && !felt(p, c) && c.getName().getString().equals(EntityType.CREEPER.getDescription().getString());
        Sorcery.data(p).sixEyes = true;
        boolean eyes = felt(p, c);
        Sorcery.data(p).sixEyes = false;
        c.setTarget(p);
        boolean shown = !c.concealed() && felt(p, c) && c.isCustomNameVisible() && c.getName().getString().equals("[Grade 3] Wailer");
        c.setTarget(null);
        int wait = CurseNumbers.ticks("cursedMobs.concealSeconds");
        for (int i = 0; i < wait - 1; i++) c.tick();
        boolean still = !c.concealed();
        c.tick();
        boolean again = c.concealed();
        c.hurt(level.damageSources().playerAttack(p), 1);
        check("a cursed mob can't be felt or named until it goes for a player or one hits it, and hides again after 15 s", hidden && shown && still && again && !c.concealed(),
                "hidden " + hidden + ", shown " + shown + ", still shown " + still + ", hidden again " + again + ", hit " + !c.concealed());
        check("the Six Eyes see through it", eyes, "");
        var golem = spawn(level, EntityType.IRON_GOLEM, 9.5);
        var snow = spawn(level, EntityType.SNOW_GOLEM, 10.5);
        golem.setTarget(c);
        snow.setTarget(c);
        check("golems leave it alone, revealed or not", golem.getTarget() == null && snow.getTarget() == null, golem.getTarget() + " " + snow.getTarget());
        golem.discard();
        snow.discard();
        c.discard();
        Phase7Checks.leave(p);
    }

    private static void wailer(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "wailed", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        WailerEntity w = Phase7Checks.curse(level, CurseType.WAILER, 9.5, 8.5);
        w.setTarget(p);
        var box = new AABB(new BlockPos(9, 200, 8)).inflate(6);
        long before = BlockPos.betweenClosedStream(box).filter(b -> !level.getBlockState(b).isAir()).count();
        float hp = p.getHealth();
        w.burst();
        long after = BlockPos.betweenClosedStream(box).filter(b -> !level.getBlockState(b).isAir()).count();
        check("the Wailer's burst hurts, breaks nothing and uses it up", p.getHealth() < hp && before == after && w.isRemoved(), "health " + hp + " -> " + p.getHealth() + ", blocks " + before + " -> " + after);
        var d = Sorcery.data(p);
        float full = d.energy;
        for (int i = 0; i < 12; i++) WailerEntity.drain(level, w.position(), CurseNumbers.get("wailer.cloudRadius"), null);
        double share = (full - d.energy) / d.maxEnergy(), want = CurseNumbers.get("wailer.cloudDrain") * CurseNumbers.get("wailer.cloudSeconds");
        check("its cloud drinks cursed energy for as long as it hangs there", Math.abs(share - want) < 0.03, "took " + share + ", wanted " + want);
        level.getEntitiesOfClass(net.minecraft.world.entity.AreaEffectCloud.class, box).forEach(net.minecraft.world.entity.Entity::discard);
        Phase7Checks.leave(p);
    }

    private CursedMobChecks() {}
}
