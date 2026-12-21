package com.jacob.jjk.shadows;

import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Ten Shadows technique, server side. Keys for a Ten Shadows sorcerer: G picks a shikigami, V summons it (or
 * dismisses it if it's out, or begins its taming ritual if it isn't tamed yet), B dismisses everything.
 *
 * Shikigami cost cursed energy to call and keep cursed energy flowing while they're out; at zero they all return
 * to the shadow. One destroyed in battle is gone for good, except that a fallen Divine Dog's power passes to its
 * sibling, which becomes Divine Dog: Totality. Rabbit Escape's swarm always comes back.
 */
public final class TenShadows {
    public static final int RITUAL_RANGE = 32, RITUAL_TICKS = 20 * 120, RITUAL_COST = 25;

    static final class Ritual {
        Shiki.Slot slot;
        /** Someone else got involved: nothing can be tamed now (Mahoraga's ritual keeps going regardless). */
        boolean voided;
        final List<ShikigamiEntity> wild = new ArrayList<>();
        int ticks;
    }

    static final class State {
        ServerPlayer p;
        final EnumMap<Shiki.Slot, List<ShikigamiEntity>> out = new EnumMap<>(Shiki.Slot.class);
        Ritual ritual;
        int keyCd;
    }

    static final Map<UUID, State> STATES = new HashMap<>();
    /** Mahoraga let loose after its summoner died or ran: it fights on until this game time, then sinks away. */
    static final Map<ShikigamiEntity, Long> RAMPAGE = new HashMap<>();
    public static final int RAMPAGE_TICKS = 20 * 30, MAHORAGA_DRAG_RANGE = 16, MAHORAGA_RITUAL_RANGE = 48;
    /** Entities held by the Toad's tongue, until this game time (a Prison Realm distraction). */
    static final Map<UUID, Long> ROOTED = new HashMap<>();

    public static void init() {
        // The Prison Realm needs its target distracted: being held by the Toad's tongue, or swarmed by rabbits, counts.
        com.jacob.jjk.prison.PrisonRealm.DISTRACTIONS.add(t -> ROOTED.getOrDefault(t.getUUID(), 0L) > t.level().getGameTime());
        com.jacob.jjk.prison.PrisonRealm.DISTRACTIONS.add(t -> t.level().getEntitiesOfClass(RabbitEscapeEntity.class, t.getBoundingBox().inflate(3),
                r -> r.isAlive() && !r.isWild() && r.owner() != t && r.getTarget() == t).size() >= 3);
    }

    static State state(ServerPlayer p) {
        State s = STATES.computeIfAbsent(p.getUUID(), k -> new State());
        s.p = p;
        return s;
    }

    static void rooted(LivingEntity e, int ticks) {
        ROOTED.put(e.getUUID(), e.level().getGameTime() + ticks);
    }

    /** Is this shikigami still one of its summoner's (out, or the subject of their ritual)? */
    static boolean tracked(ShikigamiEntity e) {
        if (RAMPAGE.containsKey(e)) return true;
        if (e.ownerId == null) return false;
        State s = STATES.get(e.ownerId);
        if (s == null) return false;
        if (s.ritual != null && s.ritual.wild.contains(e)) return true;
        for (List<ShikigamiEntity> l : s.out.values()) if (l.contains(e)) return true;
        return false;
    }

    // ================================================================ keys

    /** A technique key from a Ten Shadows sorcerer. 1 = G (pick), 2 = V (summon/dismiss), 3 = B (dismiss all). */
    public static void key(ServerPlayer p, SorcererData d, int id) {
        State s = state(p);
        if (s.keyCd > 0) return;
        s.keyCd = 5;
        switch (id) {
            case 1 -> {
                d.shikiSelected = Math.floorMod(d.shikiSelected + 1, Shiki.Slot.values().length);
                Shiki.Slot slot = Shiki.Slot.byId(d.shikiSelected);
                Sorcery.bar(p, "Shikigami: " + slot.displayName + " - " + status(d, slot), ChatFormatting.DARK_AQUA);
            }
            case 2 -> summonOrDismiss(p, d, s, Shiki.Slot.byId(d.shikiSelected));
            case 3 -> {
                if (s.out.isEmpty()) Sorcery.bar(p, "No shikigami out", ChatFormatting.GRAY);
                else {
                    dismissAll(p);
                    Sorcery.bar(p, "Your shikigami return to the shadow", ChatFormatting.DARK_AQUA);
                }
            }
            default -> {}
        }
        Sorcery.sync(p);
    }

    /** What the HUD and the G key say about a slot. */
    public static String status(SorcererData d, Shiki.Slot slot) {
        if (gone(d, slot)) return "destroyed";
        if (tamed(d, slot)) return "tamed";
        if (d.grade() < slot.minGrade) return "needs " + Grades.NAMES[slot.minGrade];
        return slot == Shiki.Slot.MAHORAGA ? "untamed: its ritual drags in everyone nearby" : "untamed: taming ritual";
    }

    /** Which shikigami a slot calls right now. Divine Dogs: the pair (whichever survive), or Totality. */
    public static List<Shiki> kinds(SorcererData d, Shiki.Slot slot) {
        List<Shiki> k = new ArrayList<>();
        switch (slot) {
            case DIVINE_DOGS -> {
                if (d.tamed(Shiki.TOTALITY)) {
                    if (!d.lost(Shiki.TOTALITY)) k.add(Shiki.TOTALITY);
                } else {
                    if (d.tamed(Shiki.DOG_WHITE) && !d.lost(Shiki.DOG_WHITE)) k.add(Shiki.DOG_WHITE);
                    if (d.tamed(Shiki.DOG_BLACK) && !d.lost(Shiki.DOG_BLACK)) k.add(Shiki.DOG_BLACK);
                }
            }
            case NUE -> k.add(Shiki.NUE);
            case TOAD -> k.add(Shiki.TOAD);
            case RABBITS -> {
                for (int i = 0; i < RabbitEscapeEntity.SWARM; i++) k.add(Shiki.RABBITS);
            }
            case MAHORAGA -> k.add(Shiki.MAHORAGA);
        }
        return k;
    }

    static Shiki main(Shiki.Slot slot) {
        return switch (slot) {
            case DIVINE_DOGS -> Shiki.DOG_WHITE;
            case NUE -> Shiki.NUE;
            case TOAD -> Shiki.TOAD;
            case RABBITS -> Shiki.RABBITS;
            case MAHORAGA -> Shiki.MAHORAGA;
        };
    }

    public static boolean tamed(SorcererData d, Shiki.Slot slot) {
        return slot == Shiki.Slot.DIVINE_DOGS || d.tamed(main(slot));
    }

    public static boolean gone(SorcererData d, Shiki.Slot slot) {
        if (slot == Shiki.Slot.DIVINE_DOGS) return kinds(d, slot).isEmpty();
        return d.lost(main(slot));
    }

    static float summonCost(Shiki.Slot slot, List<Shiki> kinds) {
        return switch (slot) {
            case DIVINE_DOGS -> kinds.contains(Shiki.TOTALITY) ? 20 : 10;
            case NUE -> 20;
            case TOAD, RABBITS -> 15;
            case MAHORAGA -> 60;
        };
    }

    static void summonOrDismiss(ServerPlayer p, SorcererData d, State s, Shiki.Slot slot) {
        if (s.ritual != null) {
            Sorcery.bar(p, "You're in the middle of a taming ritual", ChatFormatting.GRAY);
            return;
        }
        if (s.out.containsKey(slot)) {
            for (ShikigamiEntity e : s.out.remove(slot)) e.release();
            Sorcery.playSound(p, ModSounds.SHADOW_DISMISS.get(), 0.8f, 1f);
            return;
        }
        if (gone(d, slot)) {
            Sorcery.bar(p, slot.displayName + " was destroyed. It can't be summoned again.", ChatFormatting.DARK_GRAY);
            return;
        }
        if (!tamed(d, slot)) {
            beginRitual(p, d, s, slot);
            return;
        }
        List<Shiki> kinds = kinds(d, slot);
        float cost = summonCost(slot, kinds) * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        d.energy -= cost;
        List<ShikigamiEntity> spawned = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            ShikigamiEntity e = spawn(p, kinds.get(i), false, i, kinds.size());
            if (e != null) spawned.add(e);
        }
        if (spawned.isEmpty()) return;
        s.out.put(slot, spawned);
        handSign(p);
        if (kinds.contains(Shiki.TOTALITY)) {
            spawned.get(0).playAction("howl");
            spawned.get(0).playSound(ModSounds.TOTALITY_HOWL.get(), 1.5f, 1f);
        }
    }

    static void handSign(ServerPlayer p) {
        Fx.on(p, FxType.CAST_ANIM, AnimIds.SHADOW_SIGN);
        Sorcery.playSound(p, ModSounds.HAND_SIGN.get(), 1f, 1f);
    }

    /** Bring one shikigami up out of the summoner's shadow, just in front of them (fanned out when there are several). */
    static ShikigamiEntity spawn(ServerPlayer p, Shiki kind, boolean wild, int index, int count) {
        if (!(p.level() instanceof ServerLevel sl)) return null;
        var type = ModEntities.SHIKI.get(kind).get();
        ShikigamiEntity e = (ShikigamiEntity) type.create(sl);
        if (e == null) return null;
        float yaw = p.getYRot() + (count > 1 ? (index - (count - 1) / 2f) * (count > 2 ? 35 : 50) : 0);
        double r = wild ? 4.5 : 2.0;
        Vec3 dir = Vec3.directionFromRotation(0, yaw);
        Vec3 at = p.position().add(dir.scale(r)).add(0, kind == Shiki.NUE ? 1.5 : 0, 0);
        e.moveTo(at.x, at.y, at.z, yaw + (wild ? 180 : 0), 0);
        if (!sl.noCollision(e)) e.moveTo(p.getX(), p.getY() + (kind == Shiki.NUE ? 2 : 0), p.getZ(), yaw, 0);
        e.yHeadRot = e.yBodyRot = e.getYRot();
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        e.bind(p, wild);
        sl.addFreshEntity(e);
        // the pool opens on the ground under it (Nue rises out of it into the air)
        Vec3 pool = kind == Shiki.NUE ? new Vec3(e.getX(), p.getY(), e.getZ()) : e.position();
        Fx.at(sl, FxType.SHADOW_SUMMON, pool, Vec3.ZERO, e.getBbWidth() + (kind == Shiki.TOTALITY ? 1 : 0));
        if (index == 0) sl.playSound(null, e.getX(), e.getY(), e.getZ(), ModSounds.SHADOW_SUMMON.get(), net.minecraft.sounds.SoundSource.PLAYERS, 1.2f, 1f);
        return e;
    }

    public static void dismissAll(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        for (List<ShikigamiEntity> l : s.out.values()) for (ShikigamiEntity e : l) e.release();
        if (!s.out.isEmpty()) Sorcery.playSound(p, ModSounds.SHADOW_DISMISS.get(), 0.8f, 1f);
        s.out.clear();
    }

    // ================================================================ taming rituals

    static void beginRitual(ServerPlayer p, SorcererData d, State s, Shiki.Slot slot) {
        if (d.grade() < slot.minGrade) {
            Sorcery.bar(p, slot.displayName + "'s ritual needs " + Grades.NAMES[slot.minGrade], ChatFormatting.GRAY);
            return;
        }
        float cost = (slot == Shiki.Slot.MAHORAGA ? 60 : RITUAL_COST) * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }
        d.energy -= cost;
        dismissAll(p);   // a ritual is faced alone
        Ritual r = new Ritual();
        r.slot = slot;
        List<Shiki> kinds = kinds(d, slot);
        for (int i = 0; i < kinds.size(); i++) {
            ShikigamiEntity e = spawn(p, kinds.get(i), true, i, kinds.size());
            if (e != null) r.wild.add(e);
        }
        if (r.wild.isEmpty()) return;
        s.ritual = r;
        handSign(p);
        Fx.on(p, FxType.RITUAL, 1);
        Sorcery.playSound(p, ModSounds.RITUAL_START.get(), 1.2f, 1f);
        if (slot == Shiki.Slot.MAHORAGA) {
            MahoragaEntity m = (MahoragaEntity) r.wild.get(0);
            m.playAction("roar");
            m.playSound(ModSounds.MAHORAGA_ROAR.get(), 3f, 1f);
            // everyone close by is dragged into the ritual with you, and then nobody can tame it
            List<LivingEntity> caught = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(MAHORAGA_DRAG_RANGE),
                    e -> e != p && e != m && e.isAlive() && ShikigamiEntity.usable(e)
                            && (e instanceof net.minecraft.world.entity.player.Player || e instanceof net.minecraft.world.entity.monster.Enemy));
            if (!caught.isEmpty()) {
                r.voided = true;
                m.startRampage();
                Component msg = Component.literal("Mahoraga's ritual drags in everyone nearby. It can't be tamed now. It will fight until it's destroyed.")
                        .withStyle(ChatFormatting.DARK_RED);
                p.sendSystemMessage(msg);
                for (LivingEntity e : caught) if (e instanceof ServerPlayer sp) sp.sendSystemMessage(msg);
                return;
            }
        }
        p.sendSystemMessage(Component.literal("Taming ritual: defeat " + slot.displayName + " alone. If anyone else steps in, the ritual is void.")
                .withStyle(ChatFormatting.DARK_PURPLE));
    }

    /**
     * Someone else hit the ritual's shikigami. Most simply vanish (returns false: the hit doesn't land). Mahoraga doesn't:
     * the ritual is void, so it can't be tamed, and it turns on everyone (returns true: the hit lands).
     */
    static boolean voidRitual(ServerPlayer owner, Entity by) {
        if (owner == null) return false;
        State s = STATES.get(owner.getUUID());
        if (s == null || s.ritual == null) return RAMPAGE.keySet().stream().anyMatch(m -> m.owner == owner);
        if (s.ritual.slot == Shiki.Slot.MAHORAGA) {
            if (!s.ritual.voided) {
                s.ritual.voided = true;
                for (ShikigamiEntity w : s.ritual.wild) if (w instanceof MahoragaEntity m) m.startRampage();
                Sorcery.bar(owner, "Others joined the ritual. Mahoraga can't be tamed now", ChatFormatting.DARK_RED);
                Sorcery.playSound(owner, ModSounds.RITUAL_VOID.get(), 1f, 1f);
            }
            return true;
        }
        endRitual(owner, s, "Someone interfered. The ritual is void.", ChatFormatting.GRAY);
        Sorcery.playSound(owner, ModSounds.RITUAL_VOID.get(), 1f, 1f);
        return false;
    }

    static void endRitual(ServerPlayer p, State s, String why, ChatFormatting color) {
        endRitual(p, s, why, color, false);
    }

    /** letLoose: the summoner died or ran from Mahoraga, which doesn't simply go away: it rampages a while longer. */
    static void endRitual(ServerPlayer p, State s, String why, ChatFormatting color, boolean letLoose) {
        Ritual r = s.ritual;
        s.ritual = null;
        if (r != null) for (ShikigamiEntity e : r.wild) {
            if (letLoose && e instanceof MahoragaEntity m && m.isAlive()) {
                RAMPAGE.put(m, m.level().getGameTime() + RAMPAGE_TICKS);
                m.startRampage();
            } else e.release();
        }
        Fx.on(p, FxType.RITUAL, 0);
        if (why != null) Sorcery.bar(p, why, color);
    }

    static void tame(ServerPlayer p, State s) {
        Ritual r = s.ritual;
        s.ritual = null;
        SorcererData d = Sorcery.data(p);
        Shiki k = main(r.slot);
        d.shikiTamed |= k.bit();
        Fx.on(p, FxType.RITUAL, 2);
        Sorcery.playSound(p, ModSounds.RITUAL_TAMED.get(), 1.2f, 1f);
        Sorcery.addXp(p, d, k == Shiki.MAHORAGA ? 300 : 25);
        p.sendSystemMessage(Component.literal("You tamed " + r.slot.displayName + ". It answers your shadow now.").withStyle(ChatFormatting.LIGHT_PURPLE));
        Sorcery.sync(p);
    }

    // ================================================================ destruction

    static void onDestroyed(ShikigamiEntity e) {
        if (RAMPAGE.remove(e) != null) return;   // a rampage ending: nothing to tame, nothing lost
        ServerPlayer p = e.owner;
        if (p == null || e.released) return;
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (e.wild) {
            if (s.ritual == null || !s.ritual.wild.remove(e)) return;
            if (s.ritual.wild.stream().noneMatch(ShikigamiEntity::isAlive)) {
                if (s.ritual.voided) {
                    s.ritual = null;
                    Fx.on(p, FxType.RITUAL, 0);
                    p.sendSystemMessage(Component.literal(e.kind().displayName + " is exorcised. The ritual ends with nobody tamed.").withStyle(ChatFormatting.GRAY));
                } else tame(p, s);
            }
            return;
        }
        Shiki.Slot slot = null;
        for (var en : s.out.entrySet()) if (en.getValue().remove(e)) slot = en.getKey();
        if (slot == null) return;
        if (s.out.get(slot).isEmpty()) s.out.remove(slot);
        if (!e.kind().losable) {   // Rabbit Escape: the swarm comes back next time
            Sorcery.sync(p);
            return;
        }
        SorcererData d = Sorcery.data(p);
        Shiki k = e.kind();
        d.shikiLost |= k.bit();
        if (p.level() instanceof ServerLevel sl) Fx.at(sl, FxType.SHIKI_LOST, e.position(), Vec3.ZERO, e.getBbHeight());
        Sorcery.playSound(p, ModSounds.SHIKI_DESTROYED.get(), 1f, 1f);
        if (k == Shiki.DOG_WHITE || k == Shiki.DOG_BLACK) {
            Shiki other = k == Shiki.DOG_WHITE ? Shiki.DOG_BLACK : Shiki.DOG_WHITE;
            if (d.tamed(other) && !d.lost(other) && !d.tamed(Shiki.TOTALITY)) {
                inherit(p, s, d, k, other);
                Sorcery.sync(p);
                return;
            }
        }
        String gone = k == Shiki.TOTALITY ? "Divine Dog: Totality is destroyed. The Divine Dogs are gone for good."
                : k.displayName + " is destroyed. It can never be summoned again.";
        p.sendSystemMessage(Component.literal(gone).withStyle(ChatFormatting.DARK_RED));
        Sorcery.sync(p);
    }

    /** A Divine Dog falls: its sibling takes on its power and becomes Totality, right where it stands if it's out. */
    static void inherit(ServerPlayer p, State s, SorcererData d, Shiki fallen, Shiki survivor) {
        d.shikiLost |= survivor.bit();
        d.shikiTamed |= Shiki.TOTALITY.bit();
        p.sendSystemMessage(Component.literal(fallen.displayName + " is destroyed. Its power passes to its sibling: Divine Dog: Totality.")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        List<ShikigamiEntity> dogs = s.out.get(Shiki.Slot.DIVINE_DOGS);
        if (dogs == null) return;
        ShikigamiEntity sib = null;
        for (ShikigamiEntity x : dogs) if (x.kind() == survivor && x.isAlive()) sib = x;
        if (sib == null || !(p.level() instanceof ServerLevel sl)) return;
        Vec3 at = sib.position();
        LivingEntity tgt = sib.getTarget();
        dogs.remove(sib);
        sib.release();
        var type = ModEntities.SHIKI.get(Shiki.TOTALITY).get();
        ShikigamiEntity t = (ShikigamiEntity) type.create(sl);
        if (t == null) return;
        t.moveTo(at.x, at.y, at.z, sib.getYRot(), 0);
        t.finalizeSpawn(sl, sl.getCurrentDifficultyAt(t.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        t.bind(p, false);
        sl.addFreshEntity(t);
        dogs.add(t);
        s.out.put(Shiki.Slot.DIVINE_DOGS, dogs);
        if (tgt != null) t.setTarget(tgt);
        Fx.at(sl, FxType.TOTALITY, at, Vec3.ZERO, 1);
        t.playAction("howl");
        sl.playSound(null, at.x, at.y, at.z, ModSounds.TOTALITY_HOWL.get(), net.minecraft.sounds.SoundSource.PLAYERS, 2f, 1f);
    }

    // ================================================================ upkeep and bookkeeping

    public static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        if (now % 100 == 0) ROOTED.values().removeIf(t -> t < now);
        for (var it = RAMPAGE.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            if (en.getKey().isRemoved()) it.remove();
            else if (en.getKey().level().getGameTime() > en.getValue()) {
                it.remove();
                en.getKey().release();
            }
        }
        for (var it = STATES.values().iterator(); it.hasNext(); ) {
            State s = it.next();
            ServerPlayer p = s.p;
            if (s.keyCd > 0) s.keyCd--;
            if (p == null) {
                it.remove();
                continue;
            }
            boolean changed = false;
            // tidy away the fallen and the stray
            for (var en = s.out.entrySet().iterator(); en.hasNext(); ) {
                var e = en.next();
                int before = e.getValue().size();
                e.getValue().removeIf(x -> {
                    if (x.isRemoved() || !x.isAlive()) return x.isRemoved();
                    if (x.level() != p.level() || x.distanceToSqr(p) > 64 * 64) {
                        x.release();
                        return true;
                    }
                    return false;
                });
                if (e.getValue().isEmpty()) en.remove();
                if (e.getValue().size() != before) changed = true;
            }
            if (s.ritual != null) {
                Ritual r = s.ritual;
                r.ticks++;
                r.wild.removeIf(Entity::isRemoved);
                boolean maho = r.slot == Shiki.Slot.MAHORAGA;
                int range = maho ? MAHORAGA_RITUAL_RANGE : RITUAL_RANGE;
                boolean fled = r.wild.stream().allMatch(x -> x.level() != p.level() || x.distanceToSqr(p) > range * range);
                if (!p.isAlive()) endRitual(p, s, "The ritual failed.", ChatFormatting.DARK_RED, true);
                else if (r.wild.isEmpty()) endRitual(p, s, null, ChatFormatting.GRAY);
                else if (fled) endRitual(p, s, maho ? "You ran from Mahoraga. It's still out there." : "You left the ritual. It's over.", ChatFormatting.GRAY, maho);
                else if (!maho && r.ticks > RITUAL_TICKS) endRitual(p, s, "The shikigami sinks back into the shadow. The ritual is over.", ChatFormatting.GRAY);
                changed = true;
            }
            // cursed energy keeps them here
            if (!s.out.isEmpty() && now % 20 == 0) {
                SorcererData d = Sorcery.data(p);
                float drain = 0;
                for (var en : s.out.entrySet()) {
                    if (en.getKey() == Shiki.Slot.RABBITS) drain += Shiki.RABBITS.upkeep;
                    else for (ShikigamiEntity x : en.getValue()) drain += x.kind().upkeep;
                }
                if (d.sixEyes) drain *= 0.5f;
                d.energy = Math.max(0, d.energy - drain);
                if (d.energy <= 0) {
                    dismissAll(p);
                    Sorcery.bar(p, "Out of cursed energy: your shikigami return to the shadow", ChatFormatting.BLUE);
                }
                changed = true;
            }
            int bits = outBits(s);
            SorcererData d = Sorcery.data(p);
            if (bits != d.shikiOut) {
                d.shikiOut = bits;
                changed = true;
            }
            if (changed && now % 20 == 0) Sorcery.sync(p);
            if (s.out.isEmpty() && s.ritual == null && s.keyCd <= 0) it.remove();
        }
    }

    static int outBits(State s) {
        int b = 0;
        for (Shiki.Slot slot : s.out.keySet()) b |= 1 << slot.ordinal();
        if (s.ritual != null) b |= 1 << (8 + s.ritual.slot.ordinal());
        if (s.ritual != null && s.ritual.voided) b |= 1 << 16;
        return b;
    }

    /** Everything the player has out, for the self test and commands. */
    public static List<ShikigamiEntity> out(ServerPlayer p) {
        List<ShikigamiEntity> l = new ArrayList<>();
        State s = STATES.get(p.getUUID());
        if (s != null) for (List<ShikigamiEntity> x : s.out.values()) l.addAll(x);
        return l;
    }

    public static boolean ritualVoided(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.ritual != null && s.ritual.voided;
    }

    public static boolean isTracked(ShikigamiEntity e) {
        return tracked(e);
    }

    public static List<ShikigamiEntity> ritual(ServerPlayer p) {
        State s = STATES.get(p.getUUID());
        return s == null || s.ritual == null ? List.of() : List.copyOf(s.ritual.wild);
    }

    /** Logout, death, a new dimension, a new technique: everything returns to the shadow and any ritual ends. */
    public static void clear(ServerPlayer p, String ritualWhy) {
        clear(p, ritualWhy, false);
    }

    /** letLoose: the summoner died, logged out or left: a Mahoraga ritual doesn't end that easily. */
    public static void clear(ServerPlayer p, String ritualWhy, boolean letLoose) {
        State s = STATES.get(p.getUUID());
        if (s == null) return;
        if (s.ritual != null) endRitual(p, s, ritualWhy, ChatFormatting.DARK_RED, letLoose);
        dismissAll(p);
        Sorcery.data(p).shikiOut = 0;
        STATES.remove(p.getUUID());
    }

    public static void clearAll() {
        STATES.clear();
        RAMPAGE.clear();
        ROOTED.clear();
    }

    /** Switch a sorcerer's innate technique (command / first join). */
    public static void setInnate(ServerPlayer p, Innate i) {
        clear(p, null);
        Sorcery.data(p).setInnate(i);
    }

    private TenShadows() {}
}
