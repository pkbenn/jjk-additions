package com.jacob.jjk.sorcery;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.fx.Fx;
import com.jacob.jjk.fx.FxType;
import com.jacob.jjk.network.SyncPayload;
import com.jacob.jjk.registry.ModAttachments;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** All server-side sorcery logic: techniques, progression, Sukuna takeover. */
public final class Sorcery {
    public static final DustParticleOptions CURSED = new DustParticleOptions(new Vector3f(0.15f, 0.3f, 1.0f), 1.2f);
    public static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.2f, 0.55f, 1.0f), 1.6f);
    public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1.0f, 0.1f, 0.1f), 1.8f);
    public static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.6f, 0.1f, 1.0f), 2.5f);
    public static final DustParticleOptions BLACK = new DustParticleOptions(new Vector3f(0.05f, 0.0f, 0.05f), 2.0f);

    private static final ResourceLocation DAMAGE_MOD = JJKMod.id("sorcerer_damage");
    private static final ResourceLocation HEALTH_MOD = JJKMod.id("sorcerer_health");

    /** Total blocks erased by Hollow Purple (for the stress test). */
    public static long erasedBlocks;
    public static long purpleNanos;

    private static final List<BlueEffect> BLUES = new ArrayList<>();
    private static final List<PurpleEffect> PURPLES = new ArrayList<>();
    private static final List<PurpleBlast> BLASTS = new ArrayList<>();
    /** Blocks the detonation looks at per tick: a full mountain-level crater (~1.2M blocks) opens over about 2 seconds. */
    public static final int BLAST_BUDGET = 24000;
    private static final List<DelayedHit> DELAYED_HITS = new ArrayList<>();

    public static SorcererData data(Player player) {
        return player.getData(ModAttachments.SORCERER);
    }

    // ---------------------------------------------------------------- progression

    public static void addXp(ServerPlayer p, SorcererData d, int amount) {
        int before = d.grade();
        d.xp += amount;
        int after = d.grade();
        if (after > before) {
            title(p, Component.literal(Grades.NAMES[after] + " Sorcerer").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Your cursed energy grows.").withStyle(ChatFormatting.AQUA));
            playSound(p, com.jacob.jjk.registry.ModSounds.LEVEL_UP.get(), 1f, 1f);
            Fx.on(p, FxType.GRADE_UP);
            if (d.restriction == Restriction.PHYSICAL) {
                for (PhysicalArt a : PhysicalArt.values()) {
                    if (a.minGrade == after) p.sendSystemMessage(Component.literal("New art unlocked: " + a.displayName).withStyle(ChatFormatting.GOLD));
                }
            } else for (Technique t : Technique.values()) {
                if (t.minGrade == after && !t.needsSixEyes) {
                    p.sendSystemMessage(Component.literal("New technique unlocked: " + t.displayName).withStyle(ChatFormatting.LIGHT_PURPLE));
                }
            }
            if (d.restriction != Restriction.NONE) {
                // restricted bodies never awaken the Six Eyes
            } else if (after == Grades.SPECIAL && !d.sixEyes) {
                awakenSixEyes(p, d);
            } else if (after == Grades.SPECIAL) {
                p.sendSystemMessage(Component.literal("New technique unlocked: Hollow Purple").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            applyAttributes(p, d);
        }
    }

    public static void awakenSixEyes(ServerPlayer p, SorcererData d) {
        d.sixEyes = true;
        title(p, Component.literal("Six Eyes Awakened").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("Techniques cost half. You can read every living thing.").withStyle(ChatFormatting.WHITE));
        playSound(p, com.jacob.jjk.registry.ModSounds.SIX_EYES.get(), 1.2f, 1f);
        Fx.on(p, FxType.SIX_EYES);
        if (d.grade() == Grades.SPECIAL) {
            p.sendSystemMessage(Component.literal("New technique unlocked: Hollow Purple").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Fingers and grade raise melee damage and max health. Saved with the player so health survives relogs. */
    public static void applyAttributes(ServerPlayer p, SorcererData d) {
        AttributeInstance dmg = p.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.removeModifier(DAMAGE_MOD);
            dmg.addPermanentModifier(new AttributeModifier(DAMAGE_MOD, d.fingers * fingerDamage() + d.grade() * 0.5 + HeavenlyBody.bonusDamage(d), AttributeModifier.Operation.ADD_VALUE));
        }
        AttributeInstance hp = p.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(HEALTH_MOD);
            hp.addPermanentModifier(new AttributeModifier(HEALTH_MOD, d.fingers * fingerHealth() + d.grade() * (double) Grades.HEALTH_PER_GRADE + HeavenlyBody.bonusHealth(d) + com.jacob.jjk.curse.BossRewards.bonusHealth(d), AttributeModifier.Operation.ADD_VALUE));
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        HeavenlyBody.applyAttributes(p, d);
        d.energy = Math.min(d.energy, d.maxEnergy());
    }

    /** A finger is power (CE, health, damage), not a shortcut through the grades: 20 of them are worth about 400 XP. */
    public static final int FINGER_XP = 20;
    // JJK Additions: per-finger bonuses come from the server config (doubled by default).
    public static double fingerHealth() { return com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_HEALTH, 2); }
    public static double fingerDamage() { return com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_DAMAGE, 1); }
    /** One charged Divergent Fist in ten becomes a Black Flash. */
    public static final float BLACK_FLASH_CHANCE = 0.10f;

    public static void eatFinger(ServerPlayer p, SorcererData d) {
        d.fingers++;
        applyAttributes(p, d);
        addXp(p, d, (int) Math.round(com.jacob.jjk.config.ServerConfig.get(com.jacob.jjk.config.ServerConfig.FINGER_XP, 40)));
        d.energy = d.maxEnergy();
        playSound(p, com.jacob.jjk.registry.ModSounds.FINGER_EAT.get(), 1f, 1f);
        Fx.on(p, FxType.FINGER_EAT);
        p.sendSystemMessage(Component.literal("You consumed Sukuna's Finger (" + d.fingers + "/20).").withStyle(ChatFormatting.DARK_RED));
        if (d.fingers >= com.jacob.jjk.item.SukunaFingerItem.MAX_FINGERS) {
            com.jacob.jjk.sukuna.SukunaEntity.fromVessel(p);   // all twenty: he doesn't need your body any more
        } else {
            float takeoverChance = 0.05f + d.fingers * 0.015f;
            if (p.getRandom().nextFloat() < takeoverChance) startTakeover(p, d);
        }
        sync(p);
    }

    public static void startTakeover(ServerPlayer p, SorcererData d) {
        com.jacob.jjk.sukuna.Takeover.start(p, d);
    }

    // ---------------------------------------------------------------- techniques

    /** Free to work an innate technique right now (no stun, sentence, takeover, sign, burnout or cutscene in the way)? Quietly, no messages. */
    public static boolean canAct(ServerPlayer p, SorcererData d) {
        return !p.isSpectator() && p.isAlive() && !com.jacob.jjk.cine.Cinematics.inCutscene(p) && !com.jacob.jjk.tool.BatchFour.confiscated(p)
                && d.takeoverTicks <= 0 && d.qteTechnique < 0 && !Stun.isStunned(p) && !p.hasEffect(com.jacob.jjk.registry.ModEffects.WEBBED) && d.restriction != Restriction.PHYSICAL
                && !com.jacob.jjk.domain.Domains.burntOut(p, d) && !com.jacob.jjk.domain.Domains.casting(p)
                && !(p.getVehicle() instanceof com.jacob.jjk.puppet.MechEntity);
    }

    public static void tryUse(ServerPlayer p, int id) {
        if (com.jacob.jjk.cine.Cinematics.inCutscene(p)) return;
        if (id != 6 && com.jacob.jjk.tool.BatchFour.confiscated(p)) {   // Higuruma's sentence: no technique, no domain, no RCT
            bar(p, "Your cursed technique is confiscated (" + (com.jacob.jjk.tool.BatchFour.confiscatedFor(p) + 19) / 20 + "s)", ChatFormatting.DARK_RED);
            return;
        }
        if (id == 5) {   // H held: Reverse Cursed Technique
            Rct.start(p);
            return;
        }
        if (id == 6) {   // H released
            Rct.stop(p, null);
            return;
        }
        if (id == com.jacob.jjk.innate.EnergyDischarge.RELEASE) {   // JJK Additions: G or B let go
            com.jacob.jjk.innate.EnergyDischarge.release(p);
            return;
        }
        if (Rct.active(p)) Rct.stop(p, null);   // can't channel and cast at once
        if (p.getVehicle() instanceof com.jacob.jjk.puppet.MechEntity mech && id >= 0 && id <= 4) {   // piloting: the keys work the mech
            if (id <= 3) mech.pilotKey(p, id);
            return;
        }
        if (p.hasEffect(com.jacob.jjk.registry.ModEffects.WEBBED)) {   // JJK Additions: no hands, no signs (healing still works)
            bar(p, "Your hands are webbed (" + (p.getEffect(com.jacob.jjk.registry.ModEffects.WEBBED).getDuration() + 19) / 20 + "s)", ChatFormatting.GRAY);
            return;
        }
        if (id == 4) {   // X: Domain Expansion, or Simple Domain
            if (!p.isSpectator() && !com.jacob.jjk.prison.PrisonRealm.onTechniqueKey(p) && data(p).takeoverTicks <= 0 && data(p).qteTechnique < 0)
                com.jacob.jjk.domain.Domains.key(p);
            return;
        }
        Technique t = Technique.byId(id);
        if (t == null || p.isSpectator()) return;
        if (com.jacob.jjk.prison.PrisonRealm.onTechniqueKey(p)) return;   // in the Prison Realm the keys fight the seal
        SorcererData d = data(p);

        if (d.takeoverTicks > 0) {
            bar(p, "Sukuna won't let you.", ChatFormatting.DARK_RED);
            return;
        }
        if (d.qteTechnique >= 0) return; // already casting something
        if (Stun.isStunned(p)) {
            bar(p, "You're stunned", ChatFormatting.YELLOW);
            return;
        }
        if (t != Technique.DIVERGENT_FIST && d.restriction != Restriction.PHYSICAL && com.jacob.jjk.domain.Domains.burntOut(p, d)) return;
        if (com.jacob.jjk.domain.Domains.casting(p)) return;   // both hands are busy with the sign
        if (d.restriction == Restriction.PHYSICAL) {
            HeavenlyBody.use(p, d, id); // no cursed energy: the keys are physical arts instead
            return;
        }
        if (d.innate != Innate.LIMITLESS && t != Technique.DIVERGENT_FIST) {   // G / V / B belong to the innate technique
            switch (d.innate) {
                case TEN_SHADOWS -> com.jacob.jjk.shadows.TenShadows.key(p, d, id);
                case CURSED_SPEECH -> com.jacob.jjk.innate.CursedSpeech.key(p, d, id);
                case BOOGIE_WOOGIE -> com.jacob.jjk.innate.BoogieWoogie.key(p, d, id);
                case BLOOD_MANIPULATION -> com.jacob.jjk.innate.BloodManipulation.key(p, d, id);
                case CURSED_SPIRIT_MANIPULATION -> com.jacob.jjk.innate.SpiritManipulation.key(p, d, id);
                case IDLE_TRANSFIGURATION -> com.jacob.jjk.innate.IdleTransfiguration.key(p, d, id);
                case PROJECTION_SORCERY -> com.jacob.jjk.innate.ProjectionSorcery.key(p, d, id);
                case DISASTER_FLAMES -> com.jacob.jjk.innate.DisasterFlames.key(p, d, id);
                case ICE_FORMATION -> com.jacob.jjk.innate.IceFormation.key(p, d, id);
                case IDLE_DEATH_GAMBLE -> com.jacob.jjk.innate.IdleDeathGamble.key(p, d, id);
                case PUPPET_MANIPULATION -> com.jacob.jjk.innate.PuppetManipulation.key(p, d, id);
                case AUSPICIOUS_BEASTS -> com.jacob.jjk.innate.AuspiciousBeasts.key(p, d, id);
                case ENERGY_DISCHARGE -> com.jacob.jjk.innate.EnergyDischarge.key(p, d, id);
                default -> {}
            }
            return;
        }
        if (d.grade() < t.minGrade) {
            bar(p, t.displayName + " requires " + Grades.NAMES[t.minGrade], ChatFormatting.GRAY);
            return;
        }
        if (t.needsSixEyes && !d.sixEyes) {
            bar(p, t.displayName + " requires the Six Eyes", ChatFormatting.GRAY);
            return;
        }
        int cd = d.cooldowns[t.ordinal()];
        if (cd > 0) {
            bar(p, String.format("%s ready in %.1fs", t.displayName, cd / 20f), ChatFormatting.GRAY);
            return;
        }
        float cost = (t.cost * com.jacob.jjk.armor.CursedArmor.costMult(p, d.sixEyes));
        if (d.energy < cost) {
            bar(p, "Not enough cursed energy", ChatFormatting.BLUE);
            return;
        }

        if (t != Technique.DIVERGENT_FIST) {
            // Blue, Red and Hollow Purple only go off if the quick-time event is passed.
            Qte.begin(p, d, t);
            sync(p);
            return;
        }
        d.energy -= cost;
        d.cooldowns[t.ordinal()] = t.cooldown;
        chargeFist(p, d);
        sync(p);
    }

    private static void chargeFist(ServerPlayer p, SorcererData d) {
        d.fistCharged = true;
        d.fistTimer = 100;
        Fx.on(p, FxType.FIST_AURA);
        Fx.on(p, FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.FIST_CHARGE);
        playSound(p, com.jacob.jjk.registry.ModSounds.FIST_CHARGE.get(), 1f, 1f);
        bar(p, "Cursed energy flows into your fist...", ChatFormatting.BLUE);
    }

    /** Divergent Fist: cursed energy added to the hit, and the delayed second impact (both + per grade). */
    public static final float FIST_BONUS = 2, FIST_BONUS_PER_GRADE = 1, FIST_DELAYED = 1, FIST_DELAYED_PER_GRADE = 1;

    /** Called from the damage event when a charged player lands a melee hit. Returns the new damage. */
    public static float onFistHit(ServerPlayer p, SorcererData d, LivingEntity target, float amount) {
        d.fistCharged = false;
        d.fistTimer = 0;
        ServerLevel level = (ServerLevel) p.level();
        int grade = d.grade();
        // Only the cursed energy grows with grade (and against mobs, with the PvE multiplier): the weapon underneath
        // hits for what it is. Scaling the whole hit made a fist with a good sword the strongest move in the mod.
        float bonus = FIST_BONUS + grade * FIST_BONUS_PER_GRADE;
        float delayed = FIST_DELAYED + grade * FIST_DELAYED_PER_GRADE;
        if (!(target instanceof net.minecraft.world.entity.player.Player)) bonus *= Grades.pve(grade);

        boolean blackFlash = d.forceBlackFlash || p.getRandom().nextFloat() < BLACK_FLASH_CHANCE;
        d.forceBlackFlash = false;
        if (blackFlash) {
            amount = amount + bonus * 2.5f;
            Fx.on(p, FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.BLACK_FLASH);
            com.jacob.jjk.cine.Cinematics.impact(level, target.position().add(0, target.getBbHeight() / 2, 0), 1f);
            com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.BLACK_FLASH);
            Fx.at(level, FxType.BLACK_FLASH, target.position().add(0, target.getBbHeight() / 2, 0), p.getLookAngle(), 0);
            com.jacob.jjk.world.Terrain.groundCrater(level, target.position(), 1.6, 1.0, p, com.jacob.jjk.world.Terrain.SOFT);
            playSound(p, com.jacob.jjk.registry.ModSounds.BLACK_FLASH.get(), 1.6f, 1f);
            title(p, Component.empty(), Component.literal("BLACK FLASH").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            d.energy = Math.min(d.maxEnergy(), d.energy + 30);
            if (target instanceof net.minecraft.world.entity.monster.Enemy) addXp(p, d, 10);   // not for punching villagers, pets or friends
        } else {
            amount += bonus;
            playSound(p, com.jacob.jjk.registry.ModSounds.DIVERGENT_HIT.get(), 1f, 0.95f + p.getRandom().nextFloat() * 0.1f);
            if (!com.jacob.jjk.tool.ToolSwings.isWeapon(p.getMainHandItem())) Fx.on(p, FxType.CAST_ANIM, com.jacob.jjk.fx.AnimIds.FIST_STRIKE);
            Fx.at(level, FxType.FIST_HIT, target.position().add(0, target.getBbHeight() / 2, 0), p.getLookAngle(), 0);
        }
        // The "divergent" part: a second, delayed impact of cursed energy.
        DELAYED_HITS.add(new DelayedHit(level, target, p.getUUID(), blackFlash ? delayed * 2 : delayed, 8));
        sync(p);
        return amount;
    }

    /** How far out Blue can be placed, and how far it reaches from there. */
    public static final double BLUE_RANGE = 30, BLUE_PULL = 10;
    /** How far Red's blast travels. */
    public static final double RED_RANGE = 40;

    /** A perfect QTE makes Blue last longer and pull harder. */
    public static void castBlue(ServerPlayer p, SorcererData d, boolean perfect) {
        HitResult hit = p.pick(BLUE_RANGE, 1f, false);
        Vec3 pos = hit.getType() == HitResult.Type.MISS
                ? p.getEyePosition().add(p.getLookAngle().scale(BLUE_RANGE))
                : hit.getLocation().add(p.getLookAngle().scale(-1));
        int duration = perfect ? 90 : 60;
        BLUES.add(new BlueEffect((ServerLevel) p.level(), pos, p.getUUID(), duration, (1 + 0.5f * d.grade()) * (perfect ? 1.5f : 1f)));
        Fx.at((ServerLevel) p.level(), FxType.BLUE, pos, Vec3.ZERO, duration);
        com.jacob.jjk.domain.Domains.impact((ServerLevel) p.level(), pos, 3, perfect ? 22 : 15, p);
        Fx.on(p, FxType.CAST_ANIM, 2);
        playSound(p, com.jacob.jjk.registry.ModSounds.BLUE_CAST.get(), 1.2f, 1f);
    }

    /** A perfect QTE makes Red hit 50% harder. */
    public static void castRed(ServerPlayer p, SorcererData d, boolean perfect) {
        ServerLevel level = (ServerLevel) p.level();
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        double range = RED_RANGE;
        BlockHitResult clip = level.clip(new ClipContext(eye, eye.add(look.scale(range)),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double len = clip.getType() == HitResult.Type.MISS ? range : clip.getLocation().distanceTo(eye);
        Vec3 end = eye.add(look.scale(len));
        Fx.at(level, FxType.RED, eye.add(0, -0.15, 0), look, (float) len);
        if (clip.getType() == HitResult.Type.BLOCK) com.jacob.jjk.world.Terrain.crater(level, clip.getLocation(), perfect ? 2.8 : 2.2, perfect ? 2.0 : 1.6, p, com.jacob.jjk.world.Terrain.STONE);
        com.jacob.jjk.domain.Domains.impact(level, end, 2.5, perfect ? 50 : 35, p);
        Fx.on(p, FxType.CAST_ANIM, 1);
        level.playSound(null, end.x, end.y, end.z, com.jacob.jjk.registry.ModSounds.RED_BLAST.get(), SoundSource.PLAYERS, 1.6f, 1f);

        float damage = (8 + d.grade() * 3) * (perfect ? 1.5f : 1f);
        DamageSource src = com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p));
        AABB box = new AABB(eye, end).inflate(2.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != p && e.isAlive())) {
            Vec3 c = e.position().add(0, e.getBbHeight() / 2, 0);
            double t = Mth.clamp(c.subtract(eye).dot(look), 0, len);
            if (c.distanceTo(eye.add(look.scale(t))) > 2.5) continue;
            e.hurt(src, damage);
            e.setDeltaMovement(look.scale(3.6).add(0, 0.6, 0));
            e.hurtMarked = true;
        }
    }

    /** Hollow Purple travels PURPLE_STEPS * PURPLE_STEP blocks per tick (1.5). Size and range come from PurpleScale. */
    public static final int PURPLE_STEPS = 3;
    public static final double PURPLE_STEP = 0.5;

    public static void castPurple(ServerPlayer p, int chargeTicks) {
        PURPLES.add(new PurpleEffect((ServerLevel) p.level(), p, chargeTicks));
    }

    // ---------------------------------------------------------------- ticking

    /** Per-player, server side, every tick. */
    public static void tickPlayer(ServerPlayer p) {
        SorcererData d = data(p);
        for (int i = 0; i < d.cooldowns.length; i++) {
            if (d.cooldowns[i] > 0) d.cooldowns[i]--;
        }
        if (d.restriction == Restriction.PHYSICAL) HeavenlyBody.tick(p, d);
        CeSense.tick(p);
        if (d.fever > 0 || d.jackpotTicks > 0) com.jacob.jjk.innate.IdleDeathGamble.tick(p, d);
        for (int i = 0; i < d.innateCd.length; i++) if (d.innateCd[i] > 0) d.innateCd[i]--;
        com.jacob.jjk.innate.CursedSpeech.tick(p, d);
        com.jacob.jjk.innate.BoogieWoogie.tick(p, d);
        com.jacob.jjk.innate.BloodManipulation.tick(p, d);
        com.jacob.jjk.innate.SpiritManipulation.tick(p, d);
        com.jacob.jjk.innate.AuspiciousBeasts.tick(p);
        com.jacob.jjk.innate.EnergyDischarge.tick(p, d);
        com.jacob.jjk.innate.ProjectionSorcery.tick(p, d);
        float max = d.maxEnergy();
        if (d.energy < max && !com.jacob.jjk.innate.EnergyDischarge.charging(p)) {
            float mult = d.restriction == Restriction.CURSED ? 2f : 1f;
            if (d.sixEyes && com.jacob.jjk.tool.last.GojoBlindfoldItem.wearing(p)) mult *= 1.5f;   // the blindfold filters out the noise
            d.energy = Math.min(max, d.energy + Grades.regenPerSecond(d.grade(), d.sixEyes) * mult * com.jacob.jjk.armor.CursedArmor.regenMult(p) / 20f);
        }
        if (d.fistCharged) {
            if (--d.fistTimer <= 0) {
                d.fistCharged = false;
            } else if (p.tickCount % 3 == 0) {
                Fx.on(p, FxType.FIST_AURA);
            }
        }
        com.jacob.jjk.quest.Milestones.tick(p, d);
        Infinity.tick(p, d);
        if (d.takeoverTicks > 0) tickTakeover(p, d);
        else com.jacob.jjk.sukuna.Takeover.clean(p);   // (a takeover cut short from outside mustn't leave the body held)
        Qte.tick(p, d);
        if (p.tickCount % 5 == 0) sync(p);
    }

    private static void tickTakeover(ServerPlayer p, SorcererData d) {
        com.jacob.jjk.sukuna.Takeover.tick(p, d);
    }

    /** Global effects (Blue, Purple, delayed hits), once per server tick. */
    public static void tickServer() {
        for (Iterator<BlueEffect> it = BLUES.iterator(); it.hasNext(); ) {
            if (it.next().tick()) it.remove();
        }
        long t0 = System.nanoTime();
        for (Iterator<PurpleEffect> it = PURPLES.iterator(); it.hasNext(); ) {
            if (it.next().tick()) it.remove();
        }
        for (Iterator<PurpleBlast> it = BLASTS.iterator(); it.hasNext(); ) {
            if (it.next().tick()) it.remove();
        }
        purpleNanos = System.nanoTime() - t0;
        for (Iterator<DelayedHit> it = DELAYED_HITS.iterator(); it.hasNext(); ) {
            if (it.next().tick()) it.remove();
        }
    }

    public static void clearEffects() {
        BLUES.clear();
        PURPLES.clear();
        BLASTS.clear();
        DELAYED_HITS.clear();
    }

    private static DamageSource sourceFor(ServerLevel level, UUID owner) {
        Player p = level.getPlayerByUUID(owner);
        return p != null ? com.jacob.jjk.sorcery.JjkDamage.tag(com.jacob.jjk.sorcery.JjkDamage.technique(p, p)) : level.damageSources().magic();
    }

    private static final class BlueEffect {
        final ServerLevel level;
        final Vec3 pos;
        final UUID owner;
        final int duration;
        final float damage;
        int age;

        BlueEffect(ServerLevel level, Vec3 pos, UUID owner, int duration, float damage) {
            this.level = level; this.pos = pos; this.owner = owner; this.duration = duration; this.damage = damage;
        }

        boolean tick() {
            age++;
            if (age % 10 == 1) level.playSound(null, pos.x, pos.y, pos.z, com.jacob.jjk.registry.ModSounds.BLUE_LOOP.get(), SoundSource.PLAYERS, 0.9f, 1f);

            DamageSource src = age % 10 == 0 ? sourceFor(level, owner) : null;
            for (Entity e : level.getEntities((Entity) null, new AABB(pos, pos).inflate(BLUE_PULL),
                    e -> !e.getUUID().equals(owner) && !e.isSpectator() && (e instanceof LivingEntity || e instanceof ItemEntity))) {
                Vec3 center = e.position().add(0, e.getBbHeight() / 2, 0);
                Vec3 toward = pos.subtract(center);
                double dist = toward.length();
                if (dist < 0.6) {
                    e.setDeltaMovement(e.getDeltaMovement().scale(0.2));
                } else {
                    e.setDeltaMovement(toward.normalize().scale(Math.min(0.9, 0.15 + dist * 0.07)));
                }
                e.hurtMarked = true;
                e.fallDistance = 0;
                if (src != null && dist < 3 && e instanceof LivingEntity le) le.hurt(src, damage);
            }
            return age >= duration;
        }
    }

    /**
     * Hollow Purple in flight. Its radius comes from the charge time (a house at 0s, a mountain at 10s).
     * Erasing is done incrementally: the full sphere once at launch, then only the thin slab the sphere's
     * front sweeps into on each half-block step, so even a 30-block sphere stays affordable.
     */
    private static final class PurpleEffect {
        final ServerLevel level;
        final ServerPlayer owner;
        final Set<UUID> alreadyHit = new HashSet<>();
        final float radius, range, damage;
        final int chargeTicks;
        final Vec3 dir;
        final double[] diskX, diskY, diskZ, diskH; // cross-section sample points and how far ahead the sphere's front is there
        final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        Vec3 pos;
        double traveled;
        boolean launched, struckBarrier;

        PurpleEffect(ServerLevel level, ServerPlayer owner, int chargeTicks) {
            this.level = level;
            this.owner = owner;
            this.chargeTicks = chargeTicks;
            this.radius = PurpleScale.radius(chargeTicks);
            this.range = PurpleScale.range(radius);
            this.damage = PurpleScale.damage(chargeTicks);
            this.dir = owner.getLookAngle().normalize();
            this.pos = owner.getEyePosition().add(dir.scale(radius + 1.5));
            this.safeDistance = Math.max(0, PurpleScale.blastRadius(radius) + 4 - 2 * radius - 1.5);

            Vec3 ref = Math.abs(dir.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
            Vec3 u = dir.cross(ref).normalize(), v = dir.cross(u).normalize();
            List<double[]> pts = new ArrayList<>();
            double spacing = 0.5;
            for (double a = -radius; a <= radius; a += spacing) {
                for (double b = -radius; b <= radius; b += spacing) {
                    double rho2 = a * a + b * b;
                    if (rho2 > radius * radius) continue;
                    pts.add(new double[]{u.x * a + v.x * b, u.y * a + v.y * b, u.z * a + v.z * b, Math.sqrt(radius * radius - rho2)});
                }
            }
            diskX = new double[pts.size()]; diskY = new double[pts.size()]; diskZ = new double[pts.size()]; diskH = new double[pts.size()];
            for (int i = 0; i < pts.size(); i++) {
                double[] q = pts.get(i);
                diskX[i] = q[0]; diskY[i] = q[1]; diskZ[i] = q[2]; diskH[i] = q[3];
            }
        }

        boolean tick() {
            boolean grief = true;   // Terrain decides: config, protection, healing
            DamageSource src = com.jacob.jjk.sorcery.JjkDamage.tagPurple(com.jacob.jjk.sorcery.JjkDamage.purple(owner, owner));
            if (!launched) {
                launched = true;
                Fx.at(level, FxType.PURPLE_FIRE, pos, dir, radius, 128 + range);
                level.playSound(null, owner.getX(), owner.getY(), owner.getZ(), com.jacob.jjk.registry.ModSounds.PURPLE_LAUNCH.get(), SoundSource.PLAYERS,
                        2f + radius / 10f, Math.max(0.7f, 1f - radius / 80f));
                title(owner, Component.literal("Hollow Technique: Purple").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD),
                        Component.literal(PurpleScale.tier(chargeTicks) + " level").withStyle(ChatFormatting.LIGHT_PURPLE));
                if (grief) eraseSphere(pos);
                hitEntities(src);
            }
            boolean burst = false;
            for (int step = 0; step < PURPLE_STEPS && traveled < range && !burst; step++) {
                pos = pos.add(dir.scale(PURPLE_STEP));
                traveled += PURPLE_STEP;
                if (!struckBarrier) struckBarrier = com.jacob.jjk.domain.Domains.impact(level, pos, radius, 70 + radius * 4, owner);
                // Once its leading edge meets terrain (clear of the caster), it bores in a little further and bursts
                // inside, so the crater takes the heart out of whatever it hit rather than just its face.
                if (contact < 0 && traveled >= safeDistance && solidAt(pos.add(dir.scale(radius + 0.5)))) contact = traveled;
                burst = contact >= 0 && traveled >= contact + radius + PurpleScale.blastRadius(radius) * 0.3;
                if (grief) eraseFront();
                hitEntities(src);
            }
            if (burst || traveled >= range) {
                float blast = PurpleScale.blastRadius(radius);
                level.playSound(null, pos.x, pos.y, pos.z, com.jacob.jjk.registry.ModSounds.PURPLE_IMPACT.get(), SoundSource.PLAYERS, 4f + blast / 6f, 0.7f);
                Fx.at(level, FxType.PURPLE_BLAST, pos, dir, blast, 160 + blast * 2);
                com.jacob.jjk.cine.Cinematics.impact(level, pos, 1f);
                BLASTS.add(new PurpleBlast(level, owner, pos, blast, damage, alreadyHit, grief));
                return true;
            }
            return false;
        }

        /** How far it must travel before it may burst, so the caster is outside the crater; where it met terrain. */
        double safeDistance, contact = -1;

        private boolean solidAt(Vec3 at) {
            m.set(Mth.floor(at.x), Mth.floor(at.y), Mth.floor(at.z));
            if (!level.isLoaded(m)) return false;
            BlockState s = level.getBlockState(m);
            return !s.isAir() && s.getFluidState().isEmpty() && s.isSolid();
        }

        private void hitEntities(DamageSource src) {
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos, pos).inflate(radius + 1),
                    e -> e != owner && e.isAlive() && !alreadyHit.contains(e.getUUID()))) {
                if (e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(pos) > radius + e.getBbWidth()) continue;
                alreadyHit.add(e.getUUID());
                e.invulnerableTime = 0;
                e.hurt(src, damage);
            }
        }

        private void eraseSphere(Vec3 c) {
            int r = (int) Math.ceil(radius);
            double r2 = radius * radius;
            for (int dx = -r; dx <= r; dx++) for (int dy = -r; dy <= r; dy++) for (int dz = -r; dz <= r; dz++) {
                if (dx * dx + dy * dy + dz * dz > r2) continue;
                erase(c.x + dx, c.y + dy, c.z + dz);
            }
        }

        /** The new slab the sphere's leading surface moved into this step. */
        private void eraseFront() {
            for (int i = 0; i < diskH.length; i++) {
                double fx = pos.x + diskX[i] + dir.x * diskH[i];
                double fy = pos.y + diskY[i] + dir.y * diskH[i];
                double fz = pos.z + diskZ[i] + dir.z * diskH[i];
                erase(fx, fy, fz);
                erase(fx - dir.x * 0.5, fy - dir.y * 0.5, fz - dir.z * 0.5);
            }
        }

        private void erase(double x, double y, double z) {
            m.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
            if (!level.isLoaded(m)) return;
            if (level.getBlockState(m).isAir()) return;
            if (com.jacob.jjk.world.Terrain.breakAt(level, m, owner, com.jacob.jjk.world.Terrain.ANY, true)) erasedBlocks++;
        }
    }

    /**
     * Hollow Purple's detonation: an erasing sphere that opens outward shell by shell from where it burst, a fixed
     * number of blocks each tick, and hits everything inside as the front reaches it (full damage near the centre,
     * half at the edge).
     */
    private static final class PurpleBlast {
        final ServerLevel level;
        final ServerPlayer owner;
        final Vec3 c;
        final float radius, damage;
        final Set<UUID> hit;
        final boolean grief;
        final BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        final int cx, cy, cz;
        int shell, dx, dy;   // where the sweep is up to
        boolean started;

        PurpleBlast(ServerLevel level, ServerPlayer owner, Vec3 c, float radius, float damage, Set<UUID> hit, boolean grief) {
            this.level = level; this.owner = owner; this.c = c; this.radius = radius; this.damage = damage; this.hit = hit; this.grief = grief;
            cx = Mth.floor(c.x); cy = Mth.floor(c.y); cz = Mth.floor(c.z);
        }

        boolean tick() {
            int last = (int) Math.floor(radius);
            if (!started) { started = true; dx = -1; dy = -1; }
            if (grief) {
                // A resumable cursor over shell -> dx -> dy; each (dx, dy) column erases the z's that lie in this shell.
                int budget = BLAST_BUDGET;
                while (shell <= last && budget > 0) {
                    int lim = shell + 1;
                    int d2 = dx * dx + dy * dy;
                    int lo2 = shell * shell - d2, hi2 = (shell + 1) * (shell + 1) - d2;
                    budget--;
                    if (hi2 > 0) {
                        int zLo = lo2 <= 0 ? 0 : (int) Math.ceil(Math.sqrt(lo2));
                        for (int z = zLo; z * z < hi2 && d2 + z * z <= radius * radius; z++) {
                            erase(cx + dx, cy + dy, cz + z);
                            if (z != 0) erase(cx + dx, cy + dy, cz - z);
                            budget -= 2;
                        }
                    }
                    if (++dy > lim) { dy = -lim; dx++; }
                    if (dx > lim) { shell++; dx = -(shell + 1); dy = -(shell + 1); }
                }
            } else {
                shell = Math.min(last + 1, shell + 2);   // no griefing: the front still sweeps out, just without erasing
            }
            hitEntities(Math.min(radius, shell + 1));
            return shell > last;
        }

        private void hitEntities(float reach) {
            DamageSource src = com.jacob.jjk.sorcery.JjkDamage.tagPurple(com.jacob.jjk.sorcery.JjkDamage.purple(owner, owner));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(reach + 1),
                    e -> e != owner && e.isAlive() && !hit.contains(e.getUUID()))) {
                double d = e.position().add(0, e.getBbHeight() / 2, 0).distanceTo(c);
                if (d > reach + e.getBbWidth()) continue;
                hit.add(e.getUUID());
                e.invulnerableTime = 0;
                e.hurt(src, damage * (float) (1 - 0.5 * Mth.clamp(d / radius, 0, 1)));
                Vec3 push = e.position().subtract(c).normalize().scale(2.5);
                e.push(push.x, push.y * 0.5 + 0.6, push.z);
                e.hurtMarked = true;
            }
        }

        private void erase(int x, int y, int z) {
            m.set(x, y, z);
            if (!level.isLoaded(m)) return;
            if (level.getBlockState(m).isAir()) return;
            if (com.jacob.jjk.world.Terrain.breakAt(level, m, owner, com.jacob.jjk.world.Terrain.ANY, true)) erasedBlocks++;
        }
    }

    private static final class DelayedHit {
        final ServerLevel level;
        final LivingEntity target;
        final UUID owner;
        final float damage;
        int ticks;

        DelayedHit(ServerLevel level, LivingEntity target, UUID owner, float damage, int ticks) {
            this.level = level; this.target = target; this.owner = owner; this.damage = damage; this.ticks = ticks;
        }

        boolean tick() {
            if (--ticks > 0) return false;
            if (target.isAlive()) {
                target.invulnerableTime = 0;
                target.hurt(sourceFor(level, owner), damage);
                Fx.at(level, FxType.DELAYED_HIT, target.position().add(0, target.getBbHeight() / 2, 0));
                level.playSound(null, target.getX(), target.getY(), target.getZ(), com.jacob.jjk.registry.ModSounds.DELAYED_HIT.get(), SoundSource.PLAYERS, 1.1f, 1f);
            }
            return true;
        }
    }

    // ---------------------------------------------------------------- helpers

    public static void sync(ServerPlayer p) {
        PacketDistributor.sendToPlayer(p, SyncPayload.from(data(p), p.server.overworld().getGameTime()));
    }

    public static void bar(ServerPlayer p, String text, ChatFormatting color) {
        p.displayClientMessage(Component.literal(text).withStyle(color), true);
    }

    public static void title(ServerPlayer p, Component title, Component subtitle) {
        p.connection.send(new ClientboundSetTitlesAnimationPacket(5, 40, 10));
        p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
        p.connection.send(new ClientboundSetTitleTextPacket(title));
    }

    public static void playSound(ServerPlayer p, SoundEvent sound, float volume, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private Sorcery() {}
}
