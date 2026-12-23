package com.jacob.jjk.innate;

import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import com.jacob.jjk.sorcery.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Cursed Speech: words charged with cursed energy that whoever hears them must obey. G picks a command, V speaks it,
 * B is always "Stop." Every word strains the throat, more so the stronger the listener: past 60 strain speaking tears it
 * (it costs health), and at 100 the voice gives out until it recovers. Throat Medicine soothes it.
 */
public final class CursedSpeech {
    /** "Die" kills anything but a boss outright at or below this share of its health. */
    public static final float DIE_EXECUTE = 0.6f;

    //                 shown          spoken            grade  strain  CE  cooldown  area
    public enum Command {
        STOP("Stop", "Stop.", 0, 8, 10, 40, true),
        BLAST_AWAY("Blast Away", "Blast away.", 0, 10, 12, 40, true),
        COME_HERE("Come Here", "Come here.", 1, 10, 12, 60, false),
        SLEEP("Sleep", "Sleep.", 1, 18, 18, 140, true),
        RUN_AWAY("Run Away", "Run away.", 1, 12, 14, 100, true),
        PLUMMET("Plummet", "Plummet.", 2, 16, 18, 100, false),
        CRUSH("Crush", "Crush.", 2, 22, 22, 120, false),
        GET_TWISTED("Get Twisted", "Get twisted.", 2, 25, 25, 140, false),
        EXPLODE("Explode", "Explode.", 3, 35, 35, 200, false),
        DIE("Die", "Die.", Grades.SPECIAL, 60, 60, 600, false);

        public final String displayName, spoken;
        public final int minGrade, cooldown;
        public final float strain, cost;
        public final boolean area;

        Command(String displayName, String spoken, int minGrade, float strain, float cost, int cooldown, boolean area) {
            this.displayName = displayName;
            this.spoken = spoken;
            this.minGrade = minGrade;
            this.strain = strain;
            this.cost = cost;
            this.cooldown = cooldown;
            this.area = area;
        }

        public static Command byId(int i) {
            Command[] all = values();
            return all[Math.floorMod(i, all.length)];
        }
    }

    public static final float TEAR_AT = 60, VOICE_GONE = 100, VOICE_BACK = 40;
    public static final double AREA_RANGE = 14, AREA_HALF_ANGLE = 40, AIM_RANGE = 24;
    /** Mobs told to run, and until when (game time). */
    static final Map<Mob, Long> FLEEING = new HashMap<>();
    static final Map<Mob, Vec3> FLEE_FROM = new HashMap<>();

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> {   // G: pick a command
                d.speechSelected = Math.floorMod(d.speechSelected + 1, Command.values().length);
                Command c = Command.byId(d.speechSelected);
                Sorcery.bar(p, "Command: \"" + c.spoken + "\"" + (d.grade() < c.minGrade ? "  (needs " + Grades.NAMES[c.minGrade] + ")" : ""),
                        ChatFormatting.LIGHT_PURPLE);
            }
            case 2 -> speak(p, d, Command.byId(d.speechSelected), 2);
            case 3 -> speak(p, d, Command.STOP, 3);
            default -> {}
        }
        Sorcery.sync(p);
    }

    /** How hard a listener is to command: stronger ones cost more strain (and resist a bit). */
    static float backlash(ServerPlayer p, SorcererData d, LivingEntity t) {
        float m = Math.max(1f, Math.min(3f, t.getMaxHealth() / Math.max(1f, p.getMaxHealth())));
        if (t instanceof CurseEntity c && c.curseType().isSpecial()) m += 1f;
        else if (t instanceof com.jacob.jjk.shadows.MahoragaEntity || t.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)) m += 1f;
        if (t instanceof ServerPlayer tp) m += Math.max(0, Sorcery.data(tp).grade() - d.grade()) * 0.5f;
        return m;
    }

    public static boolean speak(ServerPlayer p, SorcererData d, Command c, int slot) {
        if (d.voiceLost) {
            Sorcery.bar(p, "Your voice is gone. Rest it, or drink throat medicine.", ChatFormatting.DARK_RED);
            cough(p);
            return false;
        }
        if (d.grade() < c.minGrade) {
            Sorcery.bar(p, "\"" + c.spoken + "\" needs " + Grades.NAMES[c.minGrade], ChatFormatting.GRAY);
            return false;
        }
        if (d.innateCd[slot] > 0) {
            Sorcery.bar(p, String.format("Your throat needs %.1fs", d.innateCd[slot] / 20f), ChatFormatting.GRAY);
            return false;
        }
        float cost = c.cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes);
        if (d.energy < cost) {
            Sorcery.bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return false;
        }
        d.energy -= cost;
        d.innateCd[slot] = c.cooldown;

        List<LivingEntity> targets;
        if (c.area) targets = Aim.cone(p, AREA_RANGE, AREA_HALF_ANGLE);
        else {
            LivingEntity t = Aim.entity(p, AIM_RANGE, 1.2, LivingEntity.class, e -> true);
            targets = t == null ? List.of() : List.of(t);
        }
        float mult = 0.5f;   // a command nobody hears still costs something
        for (LivingEntity t : targets) mult = Math.max(mult, backlash(p, d, t));
        for (LivingEntity t : targets) apply(p, c, t, 1f / Math.max(1f, backlash(p, d, t)));

        // the voice itself: rings of sound from the mouth, everyone nearby hears the word
        ServerLevel sl = (ServerLevel) p.level();
        Fx.at(sl, FxType.SPEECH, p.getEyePosition().add(0, -0.15, 0), p.getLookAngle(), c.ordinal());
        Fx.on(p, FxType.CAST_ANIM, c.ordinal() >= Command.EXPLODE.ordinal() ? AnimIds.SPEECH_HEAVY : c.area ? AnimIds.SPEECH_AREA : AnimIds.SPEECH);
        sl.playSound(null, p.getX(), p.getEyeY(), p.getZ(), sound(c), SoundSource.PLAYERS, 2.2f, 0.95f + p.getRandom().nextFloat() * 0.1f);
        Component word = Component.literal(p.getName().getString() + ": “" + c.spoken + "”").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.ITALIC);
        for (ServerPlayer o : sl.players()) if (o.distanceToSqr(p) < 32 * 32) o.displayClientMessage(word, true);
        strain(p, d, c.strain * mult);
        return true;
    }

    static void strain(ServerPlayer p, SorcererData d, float amount) {
        float before = d.throat;
        d.throat += amount;
        float hurt = 0;
        if (d.throat > TEAR_AT) {   // it tears: speaking past this point costs blood
            hurt += Math.max(0.5f, (d.throat - Math.max(TEAR_AT, before)) * 0.12f + (d.throat - TEAR_AT) * 0.02f);
        }
        if (d.throat >= VOICE_GONE) {
            d.throat = VOICE_GONE;
            d.voiceLost = true;
            Sorcery.bar(p, "Your voice gives out", ChatFormatting.DARK_RED);
            hurt += 4;
        }
        if (hurt > 0) {   // one hit, so the hurt cooldown can't swallow part of it
            p.hurt(p.damageSources().generic(), hurt);
            cough(p);
        }
    }

    static void cough(ServerPlayer p) {
        Fx.on(p, FxType.COUGH);
        Fx.on(p, FxType.CAST_ANIM, AnimIds.COUGH);
        p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), ModSounds.COUGH.get(), SoundSource.PLAYERS, 1f, 1f);
    }

    static SoundEvent sound(Command c) {
        Supplier<SoundEvent> s = switch (c) {
            case STOP -> ModSounds.SPEECH_STOP;
            case BLAST_AWAY -> ModSounds.SPEECH_BLAST_AWAY;
            case COME_HERE -> ModSounds.SPEECH_COME_HERE;
            case SLEEP -> ModSounds.SPEECH_SLEEP;
            case RUN_AWAY -> ModSounds.SPEECH_RUN_AWAY;
            case PLUMMET -> ModSounds.SPEECH_PLUMMET;
            case CRUSH -> ModSounds.SPEECH_CRUSH;
            case GET_TWISTED -> ModSounds.SPEECH_GET_TWISTED;
            case EXPLODE -> ModSounds.SPEECH_EXPLODE;
            case DIE -> ModSounds.SPEECH_DIE;
        };
        return s.get();
    }

    /** How long each word visibly bends the listener's body (ticks). Sleep lasts as long as the sleep. */
    static int deformTicks(Command c, float eff) {
        return switch (c) {
            case STOP -> 10;
            case BLAST_AWAY, COME_HERE -> 12;
            case SLEEP -> Math.max(20, (int) (110 * eff));
            case RUN_AWAY -> 10;
            case PLUMMET -> 12;
            case CRUSH -> 18;
            case GET_TWISTED -> 18;
            case EXPLODE -> 8;
            case DIE -> 24;
        };
    }

    /** What each word does. eff (0..1) shortens control effects on listeners much stronger than the speaker. */
    static void apply(ServerPlayer p, Command c, LivingEntity t, float eff) {
        Vec3 away = t.position().subtract(p.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? p.getLookAngle().multiply(1, 0, 1).normalize() : away.normalize();
        Fx.onDir(t, FxType.DEFORM, away, c.ordinal() + 16 * deformTicks(c, eff));   // the body visibly obeys
        var dmg = com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p));
        float pow = com.jacob.jjk.sorcery.Grades.power(com.jacob.jjk.sorcery.Sorcery.data(p).grade());
        switch (c) {
            case STOP -> Stun.apply(t, Math.max(10, (int) (50 * eff)), p);
            case BLAST_AWAY -> {
                t.hurt(dmg, (3) * pow);
                push(t, away.scale(1.7 * eff + 0.4).add(0, 0.45, 0));
            }
            case COME_HERE -> {
                Vec3 to = p.position().subtract(t.position());
                double len = to.length();
                push(t, to.normalize().scale(Math.min(2.0, len * 0.2) * Math.max(0.5, eff)).add(0, 0.35, 0));
            }
            case SLEEP -> {
                if (t instanceof Player) {
                    Stun.apply(t, Math.max(10, (int) (30 * eff)), p);
                    t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, (int) (70 * eff) + 20, 0, false, true));
                    t.addEffect(new MobEffectInstance(MobEffects.DARKNESS, (int) (70 * eff) + 20, 0, false, false));
                } else {
                    Stun.apply(t, Math.max(20, (int) (110 * eff)), p);
                    if (t instanceof Mob m) m.setTarget(null);
                }
            }
            case RUN_AWAY -> {
                if (t instanceof PathfinderMob m && !(t instanceof Player)) {
                    m.setTarget(null);
                    FLEEING.put(m, t.level().getGameTime() + (long) (120 * eff) + 20);
                    FLEE_FROM.put(m, p.position());
                } else {
                    push(t, away.scale(1.3 * eff + 0.3).add(0, 0.3, 0));
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) (80 * eff) + 20, 1, false, true));
                }
            }
            case PLUMMET -> {
                if (t instanceof Player tp) tp.stopFallFlying();
                t.removeEffect(MobEffects.LEVITATION);
                t.removeEffect(MobEffects.SLOW_FALLING);
                t.setDeltaMovement(t.getDeltaMovement().multiply(0.2, 0, 0.2).add(0, -2.6, 0));
                t.hurtMarked = true;
                t.hurt(dmg, (4) * pow);
                com.jacob.jjk.curse.CurseTasks.later((ServerLevel) t.level(), 4, () -> {   // where it lands
                    com.jacob.jjk.world.Terrain.groundCrater((ServerLevel) t.level(), t.position(), 1.5, 1.0, p, com.jacob.jjk.world.Terrain.SOFT);
                    Fx.at((ServerLevel) t.level(), FxType.SLAM, t.position(), Vec3.ZERO, 2.5f);
                });
                if (t instanceof com.jacob.jjk.shadows.ShikigamiEntity s && s.getControllingPassenger() != null) s.ejectPassengers();
            }
            case CRUSH -> {
                for (LivingEntity v : t.level().getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(3.5, 1.5, 3.5), v -> Aim.valid(p, v))) {
                    v.hurt(dmg, (v == t ? 11 : 7) * pow);
                    if (v != t) Fx.onDir(v, FxType.DEFORM, Vec3.ZERO, Command.CRUSH.ordinal() + 16 * deformTicks(Command.CRUSH, eff));
                    v.setDeltaMovement(v.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, -1.2, 0));
                    v.hurtMarked = true;
                    v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (60 * eff) + 20, 2, false, true));
                }
                Fx.at((ServerLevel) t.level(), FxType.SLAM, t.position(), Vec3.ZERO, 3.5f);
                com.jacob.jjk.world.Terrain.groundCrater((ServerLevel) t.level(), t.position(), 2.2, 0.9, p, com.jacob.jjk.world.Terrain.SOFT);
            }
            case GET_TWISTED -> {
                t.hurt(dmg, (14) * pow);
                Stun.apply(t, Math.max(6, (int) (14 * eff)), p);
                Fx.at((ServerLevel) t.level(), FxType.TWIST, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getBbHeight());
            }
            case EXPLODE -> {
                Vec3 at = t.getBoundingBox().getCenter();
                t.hurt(dmg, (8) * pow);
                t.level().explode(p, com.jacob.jjk.sorcery.JjkDamage.tag(p.damageSources().explosion(p, p)), null, at.x, at.y, at.z, 2.6f, false, Level.ExplosionInteraction.NONE);
                com.jacob.jjk.world.Terrain.groundCrater((ServerLevel) t.level(), t.position(), 2.4, 1.6, p, com.jacob.jjk.world.Terrain.STONE);
            }
            case DIE -> {   // see DIE_EXECUTE
                boolean boss = t.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                        || t instanceof com.jacob.jjk.shadows.MahoragaEntity || (t instanceof CurseEntity ce && ce.curseType().isSpecial());
                // Executes anything but a boss at 60% health or less; otherwise it's a heavy hit.
                if (!boss && t.getHealth() <= t.getMaxHealth() * DIE_EXECUTE) t.hurt(dmg, Math.max(1000, t.getHealth() * 4));
                else t.hurt(dmg, (24 * Math.max(0.5f, eff)) * pow);
                Fx.at((ServerLevel) t.level(), FxType.TWIST, t.getBoundingBox().getCenter(), Vec3.ZERO, t.getBbHeight() * 1.5f);
            }
        }
        if (!(t instanceof Player) && c != Command.RUN_AWAY && t instanceof Mob m && m.getTarget() == null && t.isAlive() && c.ordinal() >= Command.BLAST_AWAY.ordinal())
            m.setTarget(p);   // a mob that's been hurt by the words turns on the speaker (except the ones told to run or sleep)
        if (c == Command.SLEEP && t instanceof Mob m) m.setTarget(null);
    }

    static void push(LivingEntity t, Vec3 v) {
        double kr = t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
        t.setDeltaMovement(v.scale(Math.max(0.15, 1 - kr * 0.8)));
        t.hurtMarked = true;
        t.fallDistance = 0;
    }

    /** Per player each tick: the throat recovers slowly (faster once the voice has gone), and a badly strained one coughs. */
    public static void tick(ServerPlayer p, SorcererData d) {
        if (d.throat > 0) d.throat = Math.max(0, d.throat - (d.voiceLost ? 0.04f : 0.025f));
        if (d.voiceLost && d.throat < VOICE_BACK) {
            d.voiceLost = false;
            Sorcery.bar(p, "Your voice is back", ChatFormatting.LIGHT_PURPLE);
        }
        if (d.throat > 70 && p.getRandom().nextInt(140) == 0) cough(p);
    }

    /** Throat medicine soothes the throat. */
    public static void soothe(SorcererData d) {
        d.throat = Math.max(0, d.throat - 60);
        if (d.throat < TEAR_AT) d.voiceLost = false;
    }

    /** Mobs told to run keep running from where they heard it. */
    public static void tickWorld(MinecraftServer server) {
        for (var it = FLEEING.entrySet().iterator(); it.hasNext(); ) {
            var en = it.next();
            Mob m = en.getKey();
            if (!m.isAlive() || m.level().getGameTime() > en.getValue()) {
                it.remove();
                FLEE_FROM.remove(m);
                continue;
            }
            m.setTarget(null);
            if (m.tickCount % 10 == 0 && m instanceof PathfinderMob pm) {
                Vec3 from = FLEE_FROM.getOrDefault(m, m.position());
                Vec3 dir = m.position().subtract(from).multiply(1, 0, 1);
                dir = dir.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : dir.normalize();
                Vec3 to = m.position().add(dir.scale(10));
                pm.getNavigation().moveTo(to.x, to.y, to.z, 1.6);
            }
        }
    }

    public static boolean fleeing(Mob m) {
        return FLEEING.containsKey(m);
    }

    public static void clear() {
        FLEEING.clear();
        FLEE_FROM.clear();
    }

    private CursedSpeech() {}
}
