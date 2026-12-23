package com.jacob.jjk.world;

import com.jacob.jjk.ExpansionChecks;
import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/** JJK Additions: plays each encounter through once, over real ticks, with one player standing in it. */
public final class EncounterChecks {
    private static final int STEP = 10, STEPS = 75;

    public static int plan(ServerLevel level, int t) {
        int i = 0;
        for (SiteKind k : SiteKind.values()) if (k.encounter()) {
            Run run = new Run(level, k, new BlockPos(400 + 160 * i, 150, 400), Rotation.values()[i % 4]);
            i++;
            run.force(true);   // now, long before it's needed: the test runs faster than chunks load
            ExpansionChecks.later(t, run::build);
            for (int s = 0; s < STEPS; s++) ExpansionChecks.later(t + 20 + s * STEP, run::step);
            ExpansionChecks.later(t + 20 + STEPS * STEP, run::finish);
            t += 25 + STEPS * STEP;
        }
        return t;
    }

    private static final class Run {
        final ServerLevel sl;
        final SiteKind kind;
        final BlockPos at;
        final Rotation turn;
        CurseSealBlockEntity ward;
        List<BlockPos> chests = new ArrayList<>(), spots = new ArrayList<>();
        final List<String> waves = new ArrayList<>(), problems = new ArrayList<>(), opened = new ArrayList<>();
        int known, age, quiet, phase, tools, stacks;
        boolean broke, barred, leashed, reopened, again;
        CurseEntity stray;

        Run(ServerLevel sl, SiteKind kind, BlockPos at, Rotation turn) {
            this.sl = sl;
            this.kind = kind;
            this.at = at;
            this.turn = turn;
        }

        void force(boolean on) {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) sl.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, on);
        }

        void build() {
            var tpl = sl.getServer().getStructureManager().get(JJKMod.id(kind.id)).orElseThrow();
            var size = tpl.getSize();
            if (size.getX() != kind.half * 2 + 1 || size.getY() - 1 - kind.ground > kind.above) problems.add("size " + size);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) sl.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2), o = at.offset(-pivot.getX(), -kind.ground, -pivot.getZ());
            tpl.placeInWorld(sl, o, o, new StructurePlaceSettings().setRotation(turn).setRotationPivot(pivot).setKnownShape(false), sl.random, 2);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-kind.half, -kind.ground, -kind.half), at.offset(kind.half, size.getY(), kind.half))) {
                if (sl.getBlockEntity(p) instanceof CurseSealBlockEntity s) ward = s;
                if (sl.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c && Encounter.locked(c)) chests.add(p.immutable());
                if (sl.getBlockState(p).is(net.minecraft.world.level.block.Blocks.LIGHT) && sl.getBlockState(p).getValue(net.minecraft.world.level.block.LightBlock.LEVEL) == 2) spots.add(p.immutable());
            }
            ServerPlayer me = ExpansionChecks.fighter();
            me.removeAllEffects();
            me.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100000, 4));
            stand(Vec3.atBottomCenterOf(at.offset(0, 40, 0)));
        }

        void stand(Vec3 v) {
            ServerPlayer me = ExpansionChecks.fighter();
            me.teleportTo(v.x, v.y, v.z);
            me.setDeltaMovement(Vec3.ZERO);
            me.resetFallDistance();
            me.setHealth(me.getMaxHealth());
        }

        List<CurseEntity> alive(int wave) {
            return ward.encounter.held.entrySet().stream().filter(e -> wave < 0 || e.getValue() == wave).map(e -> sl.getEntity(e.getKey()))
                    .filter(e -> e instanceof CurseEntity c && c.isAlive()).map(e -> (CurseEntity) e).collect(Collectors.toList());
        }

        long shut() {
            return chests.stream().filter(c -> Encounter.locked(sl.getBlockEntity(c))).count();
        }

        void step() {
            if (ward == null || phase > 2) return;
            Encounter e = ward.encounter;
            List<Encounter.Wave> plan = Encounter.waves(kind);
            age++;
            int out = Integer.bitCount(e.out);
            if (phase == 1) {   // the lure
                if (out > 0) {
                    again = alive(-1).size() == plan.get(0).grades().length && alive(-1).stream().allMatch(c -> Respawns.xp(c, 100) == 50) && shut() == 0;
                    alive(-1).forEach(CurseEntity::discard);
                    phase = 3;
                }
                return;
            }
            // well inside, or right by the second wave's place once the first is known not to have woken it
            boolean near = out < plan.size() && plan.get(out).when() == Encounter.When.NEAR && quiet > 3 && !spots.isEmpty();
            stand(near ? Vec3.atBottomCenterOf(spots.get(0)) : post());
            if (e.done) {
                if (kind == SiteKind.PIT && !again && phase == 0) {
                    count();
                    e.rearm(ward);
                    phase = 1;
                } else {
                    count();
                    phase = 3;
                }
                return;
            }
            if (out > known) {
                for (int w = known; w < out; w++) {
                    int fw = w;
                    List<CurseEntity> now = alive(w);
                    waves.add(plan.get(w).when() + " " + now.stream().map(c -> "G" + (4 - c.curseType().grade)).sorted().toList());
                    int[] got = now.stream().mapToInt(c -> c.curseType().grade).sorted().toArray(), want = Arrays.stream(plan.get(w).grades()).sorted().toArray();
                    if (!Arrays.equals(got, want)) problems.add("wave " + fw + " " + Arrays.toString(got));
                    if (plan.get(w).when() == Encounter.When.HALF && alive(w - 1).size() != 4) problems.add("came with " + alive(w - 1).size() + " left");
                }
                known = out;
                quiet = 0;
                if (kind != SiteKind.PARADE && shut() != chests.size()) problems.add("a chest opened early");
                if (known == 1) lockChecks();
                return;
            }
            quiet++;
            if (known == 0) return;   // it hasn't noticed me yet
            if (kind == SiteKind.COLONY && !dome(e)) return;
            boolean half = out < plan.size() && plan.get(out).when() == Encounter.When.HALF;
            if (quiet == 2) {
                List<CurseEntity> now = alive(-1);
                if (plan.size() > out && plan.get(out).when() == Encounter.When.NEAR) return;   // leave them up: the second wave must come by itself
                for (int i = 0; i < (half ? 4 : now.size()); i++) now.get(i).discard();
                opened.add(shut() + " locked");
            }
        }

        /** Inside, but out of reach of any wave that waits to be walked up to. */
        Vec3 post() {
            return Vec3.atBottomCenterOf(ward.getBlockPos()).add(kind == SiteKind.DETENTION ? 9 : 0, 0.1, kind == SiteKind.DETENTION ? 3 : 1.6);
        }

        /** Locked means locked: it doesn't open, and breaking it gives nothing. */
        void lockChecks() {
            ServerPlayer me = ExpansionChecks.fighter();
            BlockPos c = chests.get(chests.size() - 1);
            stand(Vec3.atBottomCenterOf(c.above()));
            me.gameMode.useItemOn(me, sl, me.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(c), Direction.UP, c, false));
            barred = me.containerMenu == me.inventoryMenu;
            me.closeContainer();
            stand(post());
            if (kind != SiteKind.WAREHOUSE) return;
            me.gameMode.destroyBlock(c);
            broke = sl.getBlockState(c).isAir() && sl.getEntitiesOfClass(ItemEntity.class, new AABB(c).inflate(3)).isEmpty();
            chests.remove(c);
        }

        /** The dome: shut while someone's in, open once they're gone, shut again when they come back; and nothing gets out. */
        boolean dome(Encounter e) {
            if (quiet == 1) {
                if (!e.shut || anyDoor(true)) problems.add("the dome stayed open");
                stray = alive(-1).get(0);
                stray.teleportTo(at.getX() + 60, at.getY() + 5, at.getZ());
            }
            if (quiet == 5) {
                leashed = stray.distanceToSqr(Vec3.atCenterOf(at)) < 20 * 20;
            }
            if (quiet >= 5 && quiet < 16) stand(Vec3.atBottomCenterOf(at.offset(0, 40, 0)));
            if (quiet == 15) reopened = !e.shut && anyDoor(true);
            if (quiet == 20) {
                if (!e.shut) problems.add("the dome didn't close again");
                alive(-1).forEach(CurseEntity::discard);
            }
            return false;
        }

        boolean anyDoor(boolean open) {
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-kind.half, 0, -kind.half), at.offset(kind.half, 6, kind.half))) {
                var s = sl.getBlockState(p);
                if (s.is(ModBlocks.COLONY_BARRIER.get()) && s.getValue(ColonyBarrierBlock.OPEN) == open) return true;
            }
            return false;
        }

        void count() {
            for (BlockPos p : chests) if (sl.getBlockEntity(p) instanceof RandomizableContainerBlockEntity c)
                for (int i = 0; i < c.getContainerSize(); i++) {
                    var s = c.getItem(i);
                    if (!s.isEmpty()) stacks++;
                    if (s.has(com.jacob.jjk.tool.Quality.QUALITY.get())) tools++;
                }
        }

        void finish() {
            boolean ok = ward != null && known == Encounter.waves(kind).size() && (phase == 3) && shut() == 0 && stacks >= chests.size() * 3 && barred && problems.isEmpty()
                    && (kind != SiteKind.WAREHOUSE || broke) && (kind != SiteKind.COLONY || leashed && reopened && !ward.encounter.shut) && (kind != SiteKind.PIT || again);
            ExpansionChecks.verdict("encounter " + kind.id + " plays through: waves, locks, leash, loot", ok, waves + ", chests " + chests.size() + " (" + opened + ", then " + (ward == null ? "no ward" : shut())
                    + " locked), " + stacks + " stacks, " + tools + " graded tools, barred " + barred + ", broke " + broke + ", leashed " + leashed + ", reopened " + reopened + ", lured " + again + ", problems " + problems);
            if (ward != null) alive(-1).forEach(CurseEntity::discard);
            force(false);
        }
    }

    private EncounterChecks() {}
}
