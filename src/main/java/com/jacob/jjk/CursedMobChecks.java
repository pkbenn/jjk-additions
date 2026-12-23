package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.CursedMob;
import com.jacob.jjk.curse.CursedSwaps;
import com.jacob.jjk.curse.HollowVillagerEntity;
import com.jacob.jjk.curse.MarrowArcherEntity;
import com.jacob.jjk.curse.RotHoundEntity;
import com.jacob.jjk.curse.Snares;
import com.jacob.jjk.curse.UndertowEntity;
import com.jacob.jjk.curse.WailerEntity;
import com.jacob.jjk.curse.WatcherEntity;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.sorcery.CeSense;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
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
        archer(level);
        hounds(level);
        villager(level);
        watcher(level);
        undertow(level);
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
                Math.abs(natural - want) < 30 && never == 0, natural + " of 1000 (wanted about " + want + "), others " + never);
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
        c.setPos(p.getX() + CurseNumbers.get("sensing.creatureBlocks") - 2, 201, p.getZ());
        boolean near = felt(p, c);
        c.setPos(p.getX() + CurseNumbers.get("sensing.creatureBlocks") + 2, 201, p.getZ());
        check("no creature is felt past the limit, whatever your grade", near && !felt(p, c), "2 blocks inside " + near + ", 2 past " + felt(p, c));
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

    private static void archer(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "marked", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        MarrowArcherEntity a = Phase7Checks.curse(level, CurseType.MARROW_ARCHER, 9.5, 8.5);
        a.finalizeSpawn(level, level.getCurrentDifficultyAt(a.blockPosition()), MobSpawnType.NATURAL, null);
        var arrow = ProjectileUtil.getMobArrow(a, new ItemStack(Items.ARROW), 1, a.getMainHandItem());
        double before = hurt(p, a);
        p.invulnerableTime = 0;
        p.setHealth(p.getMaxHealth());
        p.hurt(level.damageSources().arrow(arrow, a), 1);
        boolean marked = p.hasEffect(ModEffects.MARROW_MARK);
        double after = hurt(p, a);
        check("a Marrow Archer has a bow, its arrows mark you, and every curse then hits a quarter harder", a.getMainHandItem().is(Items.BOW) && marked && Math.abs(after / before - 1 - CurseNumbers.get("marrow_archer.markBonus")) < 0.02,
                "bow " + a.getMainHandItem() + ", marked " + marked + ", a hit " + before + " -> " + after);
        a.discard();
        Phase7Checks.leave(p);
    }

    /** What a small hit from this curse takes off someone. */
    private static double hurt(ServerPlayer p, CursedMob by) {
        p.invulnerableTime = 0;
        p.setHealth(p.getMaxHealth());
        p.hurt(JjkDamage.technique(by, by), 1);
        return p.getMaxHealth() - p.getHealth();
    }

    private static void hounds(ServerLevel level) {
        boolean sized = true;
        String sizes = "";
        for (int i = 0; i < 12; i++) {
            RotHoundEntity lead = Phase7Checks.curse(level, CurseType.ROT_HOUND, 20.5, 8.5);
            lead.finalizeSpawn(level, level.getCurrentDifficultyAt(lead.blockPosition()), MobSpawnType.NATURAL, null);
            var pack = level.getEntitiesOfClass(RotHoundEntity.class, lead.getBoundingBox().inflate(12));
            sized &= pack.size() >= CurseNumbers.get("rot_hound.packMin") && pack.size() <= CurseNumbers.get("rot_hound.packMax");
            sizes += pack.size() + " ";
            if (i == 11) {
                pack.forEach(RotHoundEntity::howl);
                long fast = pack.stream().filter(h -> h.hasEffect(MobEffects.MOVEMENT_SPEED) && h.hasEffect(MobEffects.DAMAGE_BOOST)).count();
                check("one hound of a pack howls and all the others get Speed and Strength", fast == pack.size() - 1, fast + " of " + pack.size());
            }
            pack.forEach(RotHoundEntity::discard);
        }
        check("Rot Hounds come in packs of 3 to 5", sized, sizes);
    }

    static void face(ServerPlayer p, double x, double y, double z, float yaw) {
        p.moveTo(x, y, z, yaw, 0);
        p.setYHeadRot(yaw);   // (a server player looks where its head points)
    }

    private static void villager(ServerLevel level) {
        Villager v = spawn(level, EntityType.VILLAGER, 9.5);
        HollowVillagerEntity h = CursedSwaps.hollow(level, v);
        h.setNoAi(true);
        boolean plain = v.isRemoved() && h.concealed() && h.disguised() && h.isPersistenceRequired() && h.getName().getString().equals(EntityType.VILLAGER.getDescription().getString());
        ServerPlayer p = ExpansionChecks.sorcerer(level, "trader", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        face(p, h.getX() - 3, h.getY(), h.getZ(), -90);   // looking at it
        boolean facing = h.backTurned(p);
        face(p, h.getX() - 3, h.getY(), h.getZ(), 90);
        boolean away = h.backTurned(p);
        face(p, h.getX() - 9, h.getY(), h.getZ(), 90);
        boolean far = h.backTurned(p);
        h.interact(p, InteractionHand.MAIN_HAND);
        check("a Hollow Villager passes for one until you turn your back up close or ask to trade", plain && !facing && away && !far && !h.concealed() && h.getTarget() == p,
                "plain " + plain + ", facing " + facing + ", back turned " + away + ", from afar " + far + ", revealed by trading " + !h.concealed());
        var villages = CursedSwaps.Villages.of(level);
        long key = level.getRandom().nextLong();
        check("one to a village, ever", villages.take(key) && !villages.take(key), "");
        h.discard();
        Phase7Checks.leave(p);
    }

    private static void watcher(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "watched", Innate.CURSED_SPIRIT_MANIPULATION, 4);
        WatcherEntity w = Phase7Checks.curse(level, CurseType.WATCHER, 24.5, 8.5);
        face(p, 16.5, 201, 8.5, -90);   // looking at it
        w.reveal();
        boolean seen = w.watched(), blow = w.doHurtTarget(p);
        face(p, 16.5, 201, 8.5, 90);
        boolean unseen = !w.watched(), jumped = w.blinkBehind(p), behind = w.getX() > p.getX() + 1 && w.distanceTo(p) < 3.5, waits = !w.doHurtTarget(p);
        check("a Watcher can't touch you while you look at it, jumps behind you when you don't, and gives you a moment", seen && !blow && unseen && jumped && behind && waits,
                "seen " + seen + ", hit while seen " + blow + ", unseen " + unseen + ", jumped " + jumped + " behind " + behind + ", waits " + waits);
        w.discard();
        Phase7Checks.leave(p);
        boolean nether = CursedSwaps.allowed(CurseType.WATCHER, level.getServer().getLevel(Level.NETHER), 9000, 80, 9000), end = CursedSwaps.allowed(CurseType.WATCHER, level.getServer().getLevel(Level.END), 9000, 80, 9000);
        check("Watchers: the End any time, never the Nether", end && !nether, "End " + end + ", Nether " + nether);
    }

    private static void undertow(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "drowning", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        UndertowEntity u = Phase7Checks.curse(level, CurseType.UNDERTOW, 9.5, 8.5);
        boolean held = u.grab(p) && Snares.held(p);
        u.hurt(level.damageSources().playerAttack(p), 1);
        boolean still = Snares.held(p);
        u.invulnerableTime = 0;
        u.hurt(JjkDamage.technique(p, p), 20);
        check("an Undertow's grab ends once you've done " + CurseNumbers.get("undertow.breakDamage") + " damage to it", held && still && !Snares.held(p), "held " + held + ", after a scratch " + still + ", after a real hit " + Snares.held(p));
        u.discard();
        Phase7Checks.leave(p);
    }

    private CursedMobChecks() {}
}
