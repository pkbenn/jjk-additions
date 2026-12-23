package com.jacob.jjk.world;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * The seal at the heart of a cursed site. When a player comes near it breaks and lets out what it held - a pack of
 * curses, and at the deeper sites a boss. It watches them; once every one is exorcised, the site's offering (its real
 * treasure) appears where the seal stood.
 */
public class CurseSealBlockEntity extends BlockEntity {
    SiteKind kind = SiteKind.SHRINE;
    int variant;
    boolean woken;
    final List<UUID> held = new ArrayList<>();
    int idle;
    /** JJK Additions: an encounter's progress, or null for the older kinds of site. */
    Encounter encounter;

    public CurseSealBlockEntity(BlockPos pos, BlockState state) {
        super(ModWorld.CURSE_SEAL.get(), pos, state);
    }

    public void setup(SiteKind kind, int variant) {
        this.kind = kind;
        this.variant = variant;
        encounter = kind.encounter() ? new Encounter() : null;
        setChanged();
    }

    public boolean woken() {
        return woken;
    }

    public List<UUID> held() {
        return held;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CurseSealBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || ++be.idle % 20 != 0) return;
        if (be.encounter != null) {
            be.encounter.tick(sl, be, sl.players());
            return;
        }
        if (!be.woken) {
            if (sl.random.nextInt(3) == 0)
                sl.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 1, 0.2, 0.3, 0.2, 0.01);
            be.ambience(sl, pos);
            AABB near = new AABB(pos).inflate(be.kind.wakeRadius);
            for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, near, p -> !p.isSpectator() && !p.isCreative() && !com.jacob.jjk.protect.JoinProtection.isProtected(p))) {
                be.wake(sl, p);
                return;
            }
            return;
        }
        // only call it exorcised once the entities round here are certainly loaded, three checks running
        if (be.cleared(sl) && be.entitiesLoaded(sl)) {
            if (++be.clearChecks >= 3) be.reveal(sl);
        } else be.clearChecks = 0;
    }

    int clearChecks;
    int ambienceIn;

    /** While it still holds its curses the site breathes: a drone and whispers now and then, and its own motes drifting
     *  in the air round anyone close. */
    void ambience(ServerLevel sl, BlockPos pos) {
        var near = sl.getEntitiesOfClass(ServerPlayer.class, new AABB(pos).inflate(kind.half + 12), p -> !p.isSpectator());
        if (near.isEmpty()) return;
        if (--ambienceIn <= 0) {
            ambienceIn = 8 + sl.random.nextInt(7);
            sl.playSound(null, pos, com.jacob.jjk.registry.ModSounds.SITE_AMBIENCE.get(), SoundSource.AMBIENT, 3.5f, 0.9f + sl.random.nextFloat() * 0.2f);
        }
        var mote = switch (kind) {
            case WOMB -> ParticleTypes.CRIMSON_SPORE;
            case CHAPEL -> ParticleTypes.CHERRY_LEAVES;
            case SANCTUM -> variant == 0 ? ParticleTypes.ASH : variant == 1 ? ParticleTypes.SPORE_BLOSSOM_AIR : variant == 2 ? ParticleTypes.UNDERWATER : ParticleTypes.CRIMSON_SPORE;
            default -> ParticleTypes.WHITE_ASH;
        };
        for (ServerPlayer p : near)
            sl.sendParticles(p, mote, false, p.getX(), p.getY() + 2, p.getZ(), 18, 7, 3, 7, 0.01);
    }

    boolean entitiesLoaded(ServerLevel sl) {
        int cx = worldPosition.getX() >> 4, cz = worldPosition.getZ() >> 4;
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++)
                if (!sl.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz))) return false;
        return true;
    }

    /** What each kind of site holds, and the boss (if any) for the variant. */
    List<CurseType> roster(ServerLevel sl) {
        return roster(kind, variant, sl.random);
    }

    static List<CurseType> roster(SiteKind kind, int variant, net.minecraft.util.RandomSource r) {
        List<CurseType> out = new ArrayList<>();
        switch (kind) {
            case SHRINE -> {
                CurseType[] pool = {CurseType.LURKER, CurseType.WEEPING_DOLL, CurseType.HUNDRED_EYE};
                for (int i = 0, n = 2 + r.nextInt(2); i < n; i++) out.add(pool[r.nextInt(pool.length)]);
                if (r.nextFloat() < 0.4f) out.add(CurseType.GLUTTON);
            }
            case SCHOOL -> {
                CurseType[] pool = {CurseType.GLUTTON, CurseType.TEKE_TEKE, CurseType.ROKUROKUBI};
                for (int i = 0, n = 3 + r.nextInt(2); i < n; i++) out.add(pool[r.nextInt(pool.length)]);
                out.add(r.nextBoolean() ? CurseType.KUCHISAKE_ONNA : CurseType.TSUCHIGUMO);
            }
            case WOMB -> {
                out.add(CurseType.FINGER_BEARER);
                out.add(CurseType.KUCHISAKE_ONNA);
                out.add(CurseType.TSUCHIGUMO);
            }
            case SANCTUM -> {
                out.add(switch (variant) {
                    case 0 -> CurseType.CINDER_DISASTER;
                    case 1 -> CurseType.GROVE_DISASTER;
                    case 2 -> CurseType.TIDE_DISASTER;
                    default -> CurseType.FLESH_DISASTER;
                });
                out.add(r.nextBoolean() ? CurseType.KUCHISAKE_ONNA : CurseType.TSUCHIGUMO);
                out.add(CurseType.ROKUROKUBI);
            }
            case CHAPEL -> out.add(CurseType.RIKA);   // she needs no company
            case GATE -> out.add(CurseType.KENJAKU);   // JJK Additions: he keeps his own company (stored)
            case COCOON -> out.add(CurseType.FRAMEBOUND_HEIR);
            case PAVILION -> out.add(CurseType.QUICKSILVER_ALCHEMIST);
            default -> {}   // (encounters: see Encounter)
        }
        return out;
    }

    void wake(ServerLevel sl, ServerPlayer by) {
        woken = true;
        List<CurseType> roster = roster(sl);
        Vec3 c = Vec3.atBottomCenterOf(worldPosition);
        CurseEntity head = null;   // JJK Additions: with no Special Grade here, the strongest one pays like a lesser boss
        for (int i = 0; i < roster.size(); i++) {
            CurseType t = roster.get(i);
            boolean boss = i == 0 && t.isSpecial();
            double a = i * Math.PI * 2 / roster.size() + sl.random.nextDouble() * 0.5, rad = roster.size() == 1 ? 0 : boss ? 2.5 : 4 + sl.random.nextDouble() * 2;
            Vec3 at = c.add(Math.cos(a) * rad, 0, Math.sin(a) * rad);
            Entity e = spawn(sl, t, at);
            if (e != null) held.add(e.getUUID());
            if (boss && e instanceof CurseEntity ce)   // JJK Additions: the site is its arena
                com.jacob.jjk.curse.BossArena.setArena(ce, arena(sl), e.position());
            if (e instanceof CurseEntity ce && (head == null || t.grade > head.curseType().grade)) head = ce;
        }
        if (head != null && !head.curseType().isSpecial()) head.getPersistentData().putBoolean(com.jacob.jjk.curse.BossRewards.SITE_HEAD, true);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.SEAL_BREAK.get(), SoundSource.HOSTILE, 3f, 1f);
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, c.x, c.y + 0.6, c.z, 40, 0.4, 0.6, 0.4, 0.08);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y + 0.6, c.z, 30, 1.0, 0.8, 1.0, 0.02);
        String what = switch (kind) {
            case SHRINE -> "The shrine's seal tears - its curses stir";
            case SCHOOL -> "The seal tears - the school's curses wake";
            case WOMB -> "The womb splits open - a Finger Bearer crawls out";
            case SANCTUM -> "A Special Grade curse breaks its seal";
            case CHAPEL -> "The ring's seal shatters - the Queen of Curses wakes";
            case GATE -> "The seal was already broken. Someone is here, reading";
            case COCOON -> "The cocoon splits. What steps out moves one frame at a time";
            case PAVILION -> "The mercury in the basin stands up and looks at you";
            default -> "";
        };
        for (ServerPlayer p : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(worldPosition).inflate(40), p -> true))
            Sorcery.title(p, Component.literal(kind != SiteKind.SHRINE && kind != SiteKind.SCHOOL && kind != SiteKind.GATE ? "SEAL BROKEN" : "").withStyle(ChatFormatting.DARK_RED),
                    Component.literal(what).withStyle(ChatFormatting.GRAY));
        setChanged();
    }

    /** JJK Additions: the site's own box (from the structure it's part of), a little wider; centred on the seal if it isn't in one. */
    public AABB arena(ServerLevel sl) {
        var sm = sl.structureManager();
        for (var s : sm.getAllStructuresAt(worldPosition).keySet()) {
            var start = sm.getStructureAt(worldPosition, s);
            if (start.isValid() && start.getBoundingBox().isInside(worldPosition)) return AABB.of(start.getBoundingBox()).inflate(2, 0, 2).expandTowards(0, 6, 0);
        }
        int r = kind.half * 2;
        return new AABB(worldPosition.getX() - r, worldPosition.getY() + kind.below, worldPosition.getZ() - r,
                worldPosition.getX() + r + 1, worldPosition.getY() + kind.above + kind.ground + 6, worldPosition.getZ() + r + 1);
    }

    static Entity spawn(ServerLevel sl, CurseType t, Vec3 at) {
        var holder = ModEntities.CURSES.get(t);
        if (holder == null) return null;
        EntityType<? extends CurseEntity> type = holder.get();
        CurseEntity e = type.create(sl);
        if (e == null) return null;
        BlockPos b = BlockPos.containing(at);
        for (int i = 0; i < 6 && !sl.getBlockState(b).getCollisionShape(sl, b).isEmpty(); i++) b = b.above();
        e.moveTo(at.x, b.getY(), at.z, sl.random.nextFloat() * 360, 0);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(b), MobSpawnType.STRUCTURE, null);
        e.setPersistenceRequired();
        sl.addFreshEntity(e);
        sl.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1, at.z, 20, 0.4, 0.8, 0.4, 0.05);
        return e;
    }

    /** All exorcised? (Anything it let out that's gone or dead counts.) */
    boolean cleared(ServerLevel sl) {
        for (UUID id : held) {
            Entity e = sl.getEntity(id);
            if (e != null && e.isAlive()) return false;
        }
        return true;
    }

    /** The offering: where the seal stood, a chest of what the site was hiding. */
    void reveal(ServerLevel sl) {
        BlockPos p = worldPosition;
        String table = kind.id + "_offering";
        sl.setBlock(p, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH), 3);
        RandomizableContainer.setBlockEntityLootTable(sl, sl.random, p, CursedSitePiece.Site.table(table));
        Vec3 c = Vec3.atCenterOf(p);
        sl.playSound(null, c.x, c.y, c.z, ModSounds.OFFERING.get(), SoundSource.BLOCKS, 2f, 1f);
        sl.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 0.3, c.z, 40, 0.3, 0.6, 0.3, 0.08);
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 0.5, c.z, 30, 0.4, 0.5, 0.4, 0.2);
        credit(sl, clearXp(kind), "The site is exorcised - its offering is revealed");
    }

    /** Pays everyone who helped clear it. */
    void credit(ServerLevel sl, int xp, String message) {
        BlockPos p = worldPosition;
        // XP goes to whoever exorcised at least one of its curses with jujutsu. If none of the kills are known (the
        // server restarted part-way), everyone who saw it through shares the credit.
        java.util.Set<UUID> earned = new java.util.HashSet<>();
        for (UUID id : held) {
            UUID by = com.jacob.jjk.sorcery.JjkDamage.exorcist(id);
            if (by != null) earned.add(by);
        }
        boolean known = !earned.isEmpty();
        for (ServerPlayer pl : sl.getEntitiesOfClass(ServerPlayer.class, new AABB(p).inflate(40), x -> !x.isSpectator())) {
            boolean pays = !known || earned.contains(pl.getUUID());
            com.jacob.jjk.quest.Milestones.grant(pl, com.jacob.jjk.quest.Milestones.SITE_CLEARED);
            if (pays) {
                Sorcery.addXp(pl, Sorcery.data(pl), xp);
                Sorcery.sync(pl);
            }
            Sorcery.bar(pl, message + (pays && xp > 0 ? "  +" + xp + " XP" : ""), ChatFormatting.GOLD);
        }
    }

    /** XP for clearing a site, on top of the curses themselves. */
    public static int clearXp(SiteKind kind) {
        return switch (kind) {
            case SHRINE -> 20;
            case SCHOOL -> 50;
            case WOMB -> 150;
            case SANCTUM -> 250;
            case CHAPEL -> 400;
            case GATE -> 300;
            case COCOON, PAVILION -> 280;
            case PIT, PLATFORM, PARADE -> 90;
            case DETENTION, COLONY -> 80;
            case WAREHOUSE -> 120;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putString("kind", kind.id);
        tag.putInt("variant", variant);
        tag.putBoolean("woken", woken);
        ListTag l = new ListTag();
        for (UUID id : held) l.add(NbtUtils.createUUID(id));
        tag.put("held", l);
        if (encounter != null) tag.put("encounter", encounter.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        kind = SiteKind.byId(tag.getString("kind"));
        variant = tag.getInt("variant");
        woken = tag.getBoolean("woken");
        held.clear();
        for (Tag t : tag.getList("held", Tag.TAG_INT_ARRAY)) held.add(NbtUtils.loadUUID(t));
        encounter = kind.encounter() ? Encounter.load(tag.getCompound("encounter")) : null;
    }

    /** Test hook. */
    public void wakeForTest(ServerLevel sl) {
        wake(sl, null);
    }

    public void tickForTest(ServerLevel sl) {
        if (woken && cleared(sl)) reveal(sl);
    }
}
