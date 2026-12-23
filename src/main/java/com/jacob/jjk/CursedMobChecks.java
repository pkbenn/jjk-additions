package com.jacob.jjk;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.curse.*;
import com.jacob.jjk.registry.ModEffects;
import com.jacob.jjk.sorcery.CeSense;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.JjkDamage;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.EventHooks;

import java.util.ArrayList;
import java.util.List;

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
        sheep(level);
        gorger(level);
        brood(level);
        idol(level);
        mourner(level);
        beast(level);
        rewards(level);
        surprise(level);
        quietBiomes(level);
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
        HollowVillagerEntity h = CursedSwaps.hollow(level, v, true);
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
        Villager kept = spawn(level, EntityType.VILLAGER, 9.5);
        CursedSwaps.hollow(level, kept, false).discard();
        check("in a village that's already there it's one more, and no villager goes", kept.isAlive() && !kept.isRemoved(), "");
        kept.discard();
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

    private static void sheep(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "shearer", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        BlackSheepEntity b = Phase7Checks.curse(level, CurseType.BLACK_SHEEP, 12.5, 8.5);
        Sheep far = spawn(level, EntityType.SHEEP, 30.5), near = spawn(level, EntityType.SHEEP, 9.5);
        far.hurt(level.damageSources().playerAttack(p), 1);
        boolean calm = b.concealed() && b.disguised() && !b.isPreventingPlayerRest(p);
        near.hurt(level.damageSources().playerAttack(p), 1);
        check("a Black Sheep sits still until someone hurts a sheep within 8 blocks", calm && !b.concealed() && b.getTarget() == p, "calm " + calm + ", then " + b.getTarget());
        b.discard();
        far.discard();
        near.discard();
        int flocks = 0, late = 0;
        for (int i = 0; i < 600; i++) {
            Sheep s = EntityType.SHEEP.create(level);
            s.moveTo(8.5, 201, 8.5, 0, 0);
            var group = EventHooks.finalizeMobSpawn(s, level, level.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.NATURAL, null);
            if (s.isSpawnCancelled()) flocks++;
            Sheep next = EntityType.SHEEP.create(level);
            next.moveTo(8.5, 201, 8.5, 0, 0);
            EventHooks.finalizeMobSpawn(next, level, level.getCurrentDifficultyAt(s.blockPosition()), MobSpawnType.NATURAL, group);
            if (next.isSpawnCancelled()) late++;
        }
        level.getEntitiesOfClass(BlackSheepEntity.class, new AABB(8, 200, 8, 9, 203, 9).inflate(2)).forEach(BlackSheepEntity::discard);
        check("at most one Black Sheep a flock", flocks > 5 && flocks < 65 && late == 0, flocks + " of 600 flocks, " + late + " second ones");
        Phase7Checks.leave(p);
    }

    private static ItemEntity drop(ServerLevel level, GorgerEntity g, ItemStack s) {
        ItemEntity i = new ItemEntity(level, g.getX() + 2, g.getY() + 0.5, g.getZ(), s);
        level.addFreshEntity(i);
        return i;
    }

    /** Everything lying around there, counted and picked up. */
    private static int lying(ServerLevel level, AABB box) {
        int n = 0;
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, box)) {
            if (i.getItem().is(Items.DIAMOND) || i.getItem().is(Items.NETHERITE_INGOT)) n += i.getItem().getCount();
            i.discard();
        }
        return n;
    }

    private static void gorger(ServerLevel level) {
        GorgerEntity g = Phase7Checks.curse(level, CurseType.GORGER, 12.5, 8.5);
        AABB box = g.getBoundingBox().inflate(12);
        lying(level, box);
        drop(level, g, new ItemStack(Items.DIAMOND, 7));
        drop(level, g, new ItemStack(Items.NETHERITE_INGOT, 3));
        g.eat();
        boolean ate = g.stomach().size() == 2 && lying(level, box) == 0 && g.isPersistenceRequired();
        // saved and loaded: nothing lost
        CompoundTag tag = new CompoundTag();
        g.saveWithoutId(tag);
        GorgerEntity back = (GorgerEntity) g.getType().create(level);
        back.load(tag);
        boolean saved = back.stomach().stream().mapToInt(ItemStack::getCount).sum() == 10;
        int killed = 0, early = 0;
        String health = "";
        List<GorgerEntity> left = new ArrayList<>(List.of(g));
        while (!left.isEmpty() && killed < 40) {
            GorgerEntity next = left.get(0);
            health += (int) next.getMaxHealth() + " ";
            next.setHealth(0);
            next.remove(net.minecraft.world.entity.Entity.RemovalReason.KILLED);
            killed++;
            left = level.getEntitiesOfClass(GorgerEntity.class, box);
            left.forEach(x -> x.setNoAi(true));
            if (!left.isEmpty()) early += lying(level, box);
        }
        int all = lying(level, box);
        check("a Gorger keeps what it eats through saving and splitting, and its last piece drops it all", ate && saved && killed >= 7 && early == 0 && all == 10,
                "ate " + ate + ", saved " + saved + ", pieces killed " + killed + " (health " + health.trim() + "), dropped early " + early + ", at the end " + all);
        g = Phase7Checks.curse(level, CurseType.GORGER, 12.5, 8.5);
        drop(level, g, new ItemStack(Items.DIAMOND, 5));
        g.eat();
        g.discard();
        all = lying(level, box);
        check("and leaves it behind if it goes any other way", all == 5, all + " of 5");
    }

    private static void brood(ServerLevel level) {
        for (int x = 8; x < 17; x++) for (int z = 4; z < 13; z++) level.setBlock(new BlockPos(x, 209, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        ServerPlayer p = ExpansionChecks.sorcerer(level, "caver", Innate.CURSED_SPIRIT_MANIPULATION, 2);
        BroodMotherEntity b = Phase7Checks.curse(level, CurseType.BROOD_MOTHER, 12.5, 8.5);
        boolean up = b.climb(level) && b.hanging() && b.getY() > 207 && b.getY() + b.getBbHeight() <= 209;
        face(p, 12.5, 201, 9.5, 0);
        boolean under = b.below(p);
        face(p, 12.5, 201, 13.5, 0);
        boolean away = b.below(p);
        b.use("web", p);
        check("a Brood Mother waits on the ceiling for someone to walk under it", up && under && !away, "up " + up + " at " + b.getY() + ", under it " + under + ", five blocks off " + away);
        check("its web stops techniques", p.hasEffect(ModEffects.WEBBED) && !Sorcery.canAct(p, Sorcery.data(p)), "");
        b.discard();
        Phase7Checks.leave(p);
        for (int x = 8; x < 17; x++) for (int z = 4; z < 13; z++) level.removeBlock(new BlockPos(x, 209, z), false);
    }

    private static void idol(ServerLevel level) {
        ServerPlayer p = ExpansionChecks.sorcerer(level, "slammed", Innate.CURSED_SPIRIT_MANIPULATION, 4);
        FallenIdolEntity f = Phase7Checks.curse(level, CurseType.FALLEN_IDOL, 12.5, 8.5);
        double r = CurseNumbers.get("fallen_idol.slamBlocks");
        face(p, f.getX() + r - 0.5, 201, f.getZ(), 0);
        float full = p.getHealth();
        f.use("slam", p);
        boolean in = p.getHealth() < full;
        p.setHealth(full);
        p.invulnerableTime = 0;
        face(p, f.getX() + r + 1, 201, f.getZ(), 0);
        f.use("slam", p);
        boolean out = p.getHealth() == full;
        f.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        f.knockback(3, 1, 0);
        check("a Fallen Idol's slam reaches " + r + " blocks and no further, and nothing knocks it back", in && out && f.getDeltaMovement().horizontalDistance() < 0.001,
                "inside " + in + ", outside unhurt " + out + ", moved " + f.getDeltaMovement());
        boolean stood = CursedSwaps.settle(level, f, new BlockPos(20, 201, 8), 6);
        check("it finds open ground to stand on", stood && f.getY() == 201 && level.noCollision(f), "at " + f.blockPosition());
        check("no Fallen Idol where there's no village", CursedSwaps.idol(level, new BlockPos(8, 201, 8)) == null, "");
        f.discard();
        Phase7Checks.leave(p);
    }

    private static void mourner(ServerLevel level) {
        MournerEntity m = Phase7Checks.curse(level, CurseType.MOURNER, 12.5, 8.5);
        CurseEntity near = Phase7Checks.curse(level, CurseType.TENOME, 20.5, 8.5), far = Phase7Checks.curse(level, CurseType.TENOME, 34.5, 8.5), boss = Phase7Checks.curse(level, CurseType.POX_MOTHER, 20.5, 5.5);
        for (CurseEntity c : List.of(m, near, far, boss)) c.setHealth(c.getMaxHealth() / 2);
        m.cry();
        float got = near.getHealth() / near.getMaxHealth() - 0.5f;
        check("a Mourner's cry heals the curses within 16 blocks, not itself and not a boss", Math.abs(got - CurseNumbers.get("mourner.cryHeal")) < 0.01
                && far.getHealth() == far.getMaxHealth() / 2 && boss.getHealth() == boss.getMaxHealth() / 2 && m.getHealth() == m.getMaxHealth() / 2, "healed " + got);
        for (CurseEntity c : List.of(m, near, far, boss)) c.discard();
        int ghasts = swapped(level, EntityType.GHAST, MobSpawnType.NATURAL, 200);   // (nobody here is Grade 2 and this is near spawn)
        check("ghasts stay ghasts until someone is ready for a Mourner", ghasts == 0, ghasts + " of 200");
    }

    private static void beast(ServerLevel level) {
        CalamityBeastEntity b = Phase7Checks.curse(level, CurseType.CALAMITY_BEAST, 12.5, 8.5);
        b.setNoAi(false);
        var place = List.of(net.minecraft.world.level.block.Blocks.OAK_LEAVES, net.minecraft.world.level.block.Blocks.WHEAT, net.minecraft.world.level.block.Blocks.OAK_PLANKS, net.minecraft.world.level.block.Blocks.GLASS);
        level.setBlock(new BlockPos(14, 200, 8), net.minecraft.world.level.block.Blocks.FARMLAND.defaultBlockState(), 3);
        for (int i = 0; i < 4; i++) level.setBlock(new BlockPos(i == 1 ? 14 : 13, i == 1 ? 201 : 202, i == 1 ? 8 : 6 + i), place.get(i).defaultBlockState(), 2);
        b.trample(b.getBoundingBox().inflate(3));
        String left = "";
        for (int i = 0; i < 4; i++) left += level.getBlockState(new BlockPos(i == 1 ? 14 : 13, i == 1 ? 201 : 202, i == 1 ? 8 : 6 + i)).isAir() ? "-" : "x";
        check("a Calamity Beast breaks leaves and crops, not planks, glass or the ground", left.equals("--xx") && level.getBlockState(new BlockPos(14, 200, 8)).is(net.minecraft.world.level.block.Blocks.FARMLAND), left);
        level.removeBlock(new BlockPos(13, 202, 8), false);
        level.removeBlock(new BlockPos(13, 202, 9), false);
        level.setBlock(new BlockPos(14, 200, 8), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        level.getEntitiesOfClass(ItemEntity.class, b.getBoundingBox().inflate(8)).forEach(ItemEntity::discard);
        b.discard();
        long day = level.getDayTime();
        level.setDayTime(14000);
        CalamityBeastEntity night = CalamityBeastEntity.arrive(level, new BlockPos(20, 201, 8));
        boolean second = CalamityBeastEntity.arrive(level, new BlockPos(20, 201, 8)) == null;
        boolean stays = night != null && night.isPersistenceRequired();
        if (night != null) {
            night.setNoAi(true);
            night.tickCount = 1;   // (it looks at the clock once a second)
            night.tick();
            stays &= !night.isRemoved();
            level.setDayTime(24000 + 1000);
            night.tickCount = 1;   // (it looks at the clock once a second)
            night.tick();
        }
        check("one at a time, there all night, gone at dawn", second && stays && night.isRemoved(), "second refused " + second + ", stayed " + stays);
        level.setDayTime(day);
        check("it is no boss: no bar, no arena, no talisman", !CurseType.CALAMITY_BEAST.isBoss() && !BossRewards.isBoss(CurseType.CALAMITY_BEAST) && !BossArena.special(b), "");
        BlockPos at = CalamityBeastEntity.plains(level.getServer().overworld(), level.random), spawn = level.getServer().overworld().getSharedSpawnPos();
        double out = at == null ? 0 : Math.hypot(at.getX() - spawn.getX(), at.getZ() - spawn.getZ());
        check("its plains are at least 1,500 blocks out", at == null || out >= CurseNumbers.get("calamity_beast.spawnBlocks"), at == null ? "no plains in this world" : (int) out + " blocks");
    }

    private static int cores(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(com.jacob.jjk.armor.CursedArmor.CORE.get())) n += s.getCount();
        return n;
    }

    private static int items(ServerPlayer p) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    private static void rewards(ServerLevel level) {
        List<String> open = new ArrayList<>();
        for (CurseType t : CurseType.values()) if (t.isSpecial() != com.jacob.jjk.registry.ModEntities.type(t).is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) open.add(t.id);
        check("every Special Grade, and nothing else of ours, is on the boss list other mods read (goop won't digest them)", open.isEmpty(), open.toString());
        ServerPlayer p = AdditionsChecks.fake(level, "rematch");
        CurseEntity b = Phase7Checks.curse(level, CurseType.POX_MOTHER, 20.5, 8.5);
        BossRewards.testRewards = true;
        BossRewards.reward(CurseType.POX_MOTHER, b, p);
        int wild = cores(p), full = com.jacob.jjk.world.Respawns.xp(b, 100);
        com.jacob.jjk.world.Respawns.markCalled(b);
        boolean neverEmpty = true;
        for (int i = 0; i < 5; i++) {
            int had = items(p);
            BossRewards.reward(CurseType.POX_MOTHER, b, p);
            neverEmpty &= items(p) > had;
        }
        check("a rematch always pays a tool or a rare", neverEmpty, "");
        int after = cores(p), half = com.jacob.jjk.world.Respawns.xp(b, 100);
        int none = com.jacob.jjk.sorcery.JjkDamage.scaled(b, 100);
        com.jacob.jjk.sorcery.JjkDamage.record(b, com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(p)), b.getMaxHealth() * 0.25f);
        int quarter = com.jacob.jjk.sorcery.JjkDamage.scaled(b, 100);
        com.jacob.jjk.sorcery.JjkDamage.record(b, com.jacob.jjk.sorcery.JjkDamage.tag(level.damageSources().playerAttack(p)), b.getMaxHealth() * 0.5f);
        check("XP follows the share of its health jujutsu took: none, half at a quarter, all from half up", none == 0 && quarter == 50 && com.jacob.jjk.sorcery.JjkDamage.scaled(b, 100) == 100,
                none + " " + quarter + " " + com.jacob.jjk.sorcery.JjkDamage.scaled(b, 100));
        BossRewards.testRewards = false;
        check("a boss found in the world pays 2 or 3 cores, a called-back one none and three quarters of the XP", wild >= 2 && wild <= 3 && after == wild && full == 100 && half == 75,
                "cores " + wild + " then " + after + ", XP " + full + " then " + half);
        long now = level.getGameTime();
        b.seal(100);
        b.seal(100);
        check("a Special Grade's technique is sealed for half as long, then not again for 10 seconds", b.techniqueSealed() && b.sealableAgainAt() == now + 50 + 200, (b.sealableAgainAt() - now) + "");
        b.discard();
    }

    private static void surprise(ServerLevel level) {
        ServerPlayer p = AdditionsChecks.fake(level, "surprised");
        boolean first = Surprise.due(p);
        Surprise.came(p);
        boolean again = Surprise.due(p);
        CompoundTag kept = p.getPersistentData().getCompound(net.minecraft.world.entity.player.Player.PERSISTED_NBT_TAG);
        long now = level.getServer().overworld().getGameTime();
        kept.putLong("slap_last_surprise", now - 24000);
        boolean later = Surprise.due(p);
        kept.putLong("slap_last_surprise", now + 50);
        check("one surprise visitor per player every 20 minutes", first && !again && later && Surprise.due(p), "first " + first + ", right after " + again + ", 20 minutes on " + later);
    }

    /** Where nothing (or next to nothing) else spawns, curses would be all there is. */
    private static void quietBiomes(ServerLevel level) {
        var biomes = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        String found = "";
        int plains = 0;
        for (var key : List.of(net.minecraft.world.level.biome.Biomes.MUSHROOM_FIELDS, net.minecraft.world.level.biome.Biomes.DEEP_DARK, net.minecraft.world.level.biome.Biomes.WARPED_FOREST,
                net.minecraft.world.level.biome.Biomes.SOUL_SAND_VALLEY, net.minecraft.world.level.biome.Biomes.PLAINS))
            for (var s : biomes.getOrThrow(key).getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.MONSTER).unwrap())
                if (EntityType.getKey(s.type).getNamespace().equals(JJKMod.MODID)) {
                    if (key == net.minecraft.world.level.biome.Biomes.PLAINS) plains++;
                    else found += key.location().getPath() + ":" + EntityType.getKey(s.type).getPath() + " ";
                }
        check("no curses of our own in the Deep Dark, on mushroom islands, or in the warped forest and soul sand valley; plenty on the plains", found.isEmpty() && plains > 15, plains + " kinds on the plains; " + found);
    }

    private CursedMobChecks() {}
}
