package com.jacob.jjk.innate;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseTasks;
import com.jacob.jjk.fx.AnimIds;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.puppet.MechEntity;
import com.jacob.jjk.puppet.PuppetEntity;
import com.jacob.jjk.registry.ModEntities;
import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Innate;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Puppet Manipulation: cursed energy poured into bodies built to hold it, worked from a distance. It always comes with
 * the Cursed Energy Heavenly Restriction: a frail body, and a sea of cursed energy to run the puppets on.
 * G: deploy a battle puppet (one at Grade 4, two at Grade 2, three at Special Grade); at the limit, or sneaking, G
 *    recalls them all. Puppets cost cursed energy to keep out.
 * V (Grade 2): Cursed Cannon: plant your feet, charge, fire a long beam; your puppets fire with you.
 * B (Special Grade): the giant mech. You climb in and pilot it; your keys become its weapons.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class PuppetManipulation {
    public static final float DEPLOY_COST = 15, UPKEEP_PER_PUPPET = 1.5f, CANNON_COST = 35, MECH_COST = 150;
    public static final int CANNON_CHARGE = 20, CANNON_CD = 160, MECH_CD_DISMISSED = 20 * 120, MECH_CD_WRECKED = 20 * 300;
    public static final double CANNON_RANGE = 40;

    static final Map<UUID, List<PuppetEntity>> OUT = new HashMap<>();
    static final Map<UUID, MechEntity> MECH = new HashMap<>();

    /** How many puppets a puppeteer can keep out at their grade. */
    public static int cap(int grade) {
        return grade >= Grades.SPECIAL ? 3 : grade >= 2 ? 2 : 1;
    }

    public static List<PuppetEntity> out(ServerPlayer p) {
        List<PuppetEntity> l = OUT.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        l.removeIf(e -> e.isRemoved() || !e.isAlive());
        return l;
    }

    public static MechEntity mech(ServerPlayer p) {
        MechEntity m = MECH.get(p.getUUID());
        if (m != null && (m.isRemoved() || m.ending())) {
            MECH.remove(p.getUUID());
            return null;
        }
        return m;
    }

    public static boolean tracked(PuppetEntity e) {
        ServerPlayer o = e.owner();
        return o != null && OUT.getOrDefault(o.getUUID(), List.of()).contains(e);
    }

    public static void key(ServerPlayer p, SorcererData d, int id) {
        switch (id) {
            case 1 -> puppets(p, d);
            case 2 -> cannon(p, d);
            case 3 -> mechKey(p, d);
            default -> {}
        }
        Sorcery.sync(p);
    }

    // ---------------------------------------------------------------- G: puppets

    static void puppets(ServerPlayer p, SorcererData d) {
        List<PuppetEntity> l = out(p);
        if (!l.isEmpty() && (p.isShiftKeyDown() || l.size() >= cap(d.grade()))) {
            recallAll(p);
            Sorcery.bar(p, "Puppets recalled", ChatFormatting.GRAY);
            return;
        }
        if (!Tech.ready(p, d, 1, DEPLOY_COST, 20, 0, "Deploy Puppet")) return;
        deploy(p, d);
    }

    public static PuppetEntity deploy(ServerPlayer p, SorcererData d) {
        ServerLevel sl = (ServerLevel) p.level();
        PuppetEntity e = (PuppetEntity) ModEntities.PUPPET.get().create(sl);
        if (e == null) return null;
        int n = out(p).size();
        double a = Math.toRadians(p.getYRot() + 90 + (n % 2 == 0 ? 0 : 180)) ;
        Vec3 side = new Vec3(-Math.sin(a), 0, Math.cos(a)).scale(1.6 + n * 0.4);
        Vec3 at = p.position().add(side).add(p.getLookAngle().multiply(1, 0, 1).scale(1.2));
        e.moveTo(at.x, p.getY(), at.z, p.getYRot(), 0);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.MOB_SUMMONED, null);
        e.bind(p, d.grade());
        out(p).add(e);
        sl.addFreshEntity(e);
        Fx.at(sl, FxType.PUPPET_DEPLOY, e.position(), Vec3.ZERO, 1);
        Tech.sound(e, ModSounds.PUPPET_DEPLOY.get(), 1.2f, 1f);
        Tech.anim(p, AnimIds.SPIRIT_RELEASE);
        return e;
    }

    public static void recallAll(ServerPlayer p) {
        List<PuppetEntity> l = OUT.remove(p.getUUID());
        if (l != null) for (PuppetEntity e : l) e.recall();
    }

    // ---------------------------------------------------------------- V: the cannon

    static void cannon(ServerPlayer p, SorcererData d) {
        if (!Tech.ready(p, d, 2, CANNON_COST, CANNON_CD, 2, "Cursed Cannon")) return;
        ServerLevel sl = (ServerLevel) p.level();
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, CANNON_CHARGE + 4, 3, false, false));
        Fx.on(p, FxType.CANNON_CHARGE, CANNON_CHARGE);
        Tech.anim(p, AnimIds.BLOOD_COMPRESS);
        Tech.sound(p, ModSounds.CANNON_CHARGE.get(), 1.4f, 1f);
        for (PuppetEntity e : out(p)) Fx.on(e, FxType.CANNON_CHARGE, CANNON_CHARGE);
        CurseTasks.later(sl, CANNON_CHARGE, () -> {
            if (!p.isAlive()) return;
            Tech.anim(p, AnimIds.BLOOD_FIRE);
            Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.8)).add(0, -0.25, 0);
            Vec3 end = MechEntity.fireBeam(sl, p, p, from, p.getLookAngle(), CANNON_RANGE, 1.1, 15 * Grades.power(d.grade()), 2.0, false);
            Tech.sound(p, ModSounds.CANNON_FIRE.get(), 2.2f, 1f);
            if (end.distanceTo(from) < CANNON_RANGE - 0.5) com.jacob.jjk.world.Terrain.crater(sl, end, 1.7, 1.2, p, com.jacob.jjk.world.Terrain.STONE);
            for (PuppetEntity e : out(p)) {   // the puppets fire with their puppeteer, at the same point
                if (e.distanceTo(p) > 28) continue;
                Vec3 f = e.position().add(0, e.getBbHeight() * 0.62, 0);
                MechEntity.fireBeam(sl, e, p, f, end.subtract(f), f.distanceTo(end) + 1, 0.7, 7 * Grades.power(d.grade()), 0, false);
            }
        });
    }

    // ---------------------------------------------------------------- B: the mech

    static void mechKey(ServerPlayer p, SorcererData d) {
        MechEntity m = mech(p);
        if (m != null) {   // it's out but they've climbed down: back in
            if (p.getVehicle() != m && p.distanceTo(m) < 8) p.startRiding(m, true);
            return;
        }
        if (d.grade() < Grades.SPECIAL) {
            Sorcery.bar(p, "Cursed Mech needs " + Grades.NAMES[Grades.SPECIAL], ChatFormatting.GRAY);
            return;
        }
        if (p.isPassenger()) {
            Sorcery.bar(p, "Get down first", ChatFormatting.GRAY);
            return;
        }
        if (!Tech.ready(p, d, 3, MECH_COST, 40, Grades.SPECIAL, "Cursed Mech")) return;
        summonMech(p);
    }

    public static MechEntity summonMech(ServerPlayer p) {
        ServerLevel sl = (ServerLevel) p.level();
        MechEntity m = (MechEntity) ModEntities.MECH.get().create(sl);
        if (m == null) return null;
        m.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
        sl.addFreshEntity(m);
        m.bind(p);
        MECH.put(p.getUUID(), m);
        Fx.on(m, FxType.MECH_ASSEMBLE, MechEntity.ASSEMBLE_TICKS);
        sl.playSound(null, p.getX(), p.getY() + 2, p.getZ(), ModSounds.MECH_ASSEMBLE.get(), net.minecraft.sounds.SoundSource.PLAYERS, 3f, 1f);
        Tech.anim(p, AnimIds.SPIRIT_RELEASE);
        return m;
    }

    /** Called by the mech as it ends: the cooldown, longer if it was wrecked. */
    public static void onMechEnded(ServerPlayer p, MechEntity m, boolean wrecked) {
        if (MECH.get(p.getUUID()) == m) MECH.remove(p.getUUID());
        Sorcery.data(p).innateCd[3] = wrecked ? MECH_CD_WRECKED : MECH_CD_DISMISSED;
        Sorcery.sync(p);
    }

    public static void endMech(ServerPlayer p) {
        MechEntity m = MECH.remove(p.getUUID());
        if (m != null && !m.isRemoved()) m.end(false);
    }

    /** Changing technique, logging out, dying: puppets and mech go. */
    public static void clear(ServerPlayer p) {
        recallAll(p);
        endMech(p);
    }

    public static void clearAll() {
        OUT.clear();
        MECH.clear();
    }

    // ---------------------------------------------------------------- upkeep and the pilot's protection

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        List<PuppetEntity> l = OUT.get(p.getUUID());
        if (l == null || l.isEmpty()) return;
        SorcererData d = Sorcery.data(p);
        // Yaga's cursed corpses (the Cursed Corpse item) run on their own core: no technique needed, no upkeep
        List<PuppetEntity> own = out(p).stream().filter(e -> !e.isCorpse()).toList();
        if (own.isEmpty()) return;
        if (d.innate != Innate.PUPPET_MANIPULATION) {
            own.forEach(PuppetEntity::recall);
            l.removeAll(own);
            return;
        }
        float cost = UPKEEP_PER_PUPPET * own.size();
        if (d.energy < cost) {
            own.forEach(PuppetEntity::recall);
            l.removeAll(own);
            Sorcery.bar(p, "Out of cursed energy: your puppets fall still", ChatFormatting.BLUE);
            return;
        }
        d.energy -= cost;
    }

    /** Inside the mech, nothing touches the pilot: the blow lands on the mech instead. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPilotHurt(LivingIncomingDamageEvent event) {
        LivingEntity v = event.getEntity();
        if (!(v instanceof ServerPlayer p) || !(p.getVehicle() instanceof MechEntity m)) return;
        var src = event.getSource();
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        if (src.getEntity() != m && src.getEntity() != p && !m.ending()) m.hurt(src, event.getAmount());
    }

    @SubscribeEvent
    public static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent
    public static void onDimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent
    public static void onDeath(net.neoforged.neoforge.event.entity.living.LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) clear(p);
    }

    @SubscribeEvent
    public static void onStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        clearAll();
    }

    private PuppetManipulation() {}
}
