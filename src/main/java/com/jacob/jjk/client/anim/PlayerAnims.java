package com.jacob.jjk.client.anim;

import com.jacob.jjk.JJKMod;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonConfiguration;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Player body animations (Player Animation Library). Animation files live in
 * assets/jjk/player_animations/*.json (GeckoLib/Blockbench format), so they can be replaced with ones made in Blockbench.
 */
public final class PlayerAnims {
    public static final ResourceLocation LAYER = JJKMod.id("techniques");
    /** Hit reactions sit under the technique layer, so a cast always shows over a flinch. */
    public static final ResourceLocation REACT_LAYER = JJKMod.id("reactions");
    public static final ResourceLocation HOLLOW_PURPLE = JJKMod.id("hollow_purple");
    public static final ResourceLocation RED = JJKMod.id("red");
    public static final ResourceLocation BLUE = JJKMod.id("blue");
    public static final ResourceLocation PURPLE_ARMS_OUT = JJKMod.id("purple_arms_out");
    public static final ResourceLocation PURPLE_CHARGE = JJKMod.id("purple_charge");
    public static final ResourceLocation PURPLE_RELEASE = JJKMod.id("purple_release");

    /** Animations by the index the CAST_ANIM effect sends. */
    public static final String[] BY_INDEX = {"hollow_purple", "red", "blue", "flash_step", "crush_charge", "crushing_blow", "leap_launch", "leap_slam", "unshackled",
            "cloud_spin", "ratio_chop", "spear_thrust", "dagger_slash",
            "quickdraw_stance", "quickdraw_cut", "chain_throw", "dragon_release", "katana_charge", "katana_release", "nail_throw", "hammer_strike", "dragon_parry", "doll_strike_a", "doll_strike_b", "doll_finisher",
            "staff_discharge", "axe_windup", "axe_spin", "crow_call", "rope_lash", "kamutoke_raise", "kamutoke_call", "rope_unravel", "ratio_ready",
            "stunned", "gate_open", "gate_seal", "break_seal", "reinforce",
            "worm_open", "veil_raise", "blindfold_tie", "broom_ride", "medicine_drink", "glasses_on", "finger_eat", "shadow_sign", "nue_hang", "speech", "cough", "clap", "blood_compress", "blood_fire", "supernova", "red_scale", "speech_area", "speech_heavy", "spirit_absorb", "spirit_release", "uzumaki", "uzumaki_fire", "soul_touch", "soul_heal", "body_repel", "proj_dash", "proj_frame", "ember_flick", "eruption",
            "flame_wave", "meteor", "frost_wave", "ice_spikes", "encase", "domain_sign", "domain_open", "simple_domain", "rct_self", "rct_out", "rough_punch", "shutter_call", "ball_rush", "jackpot",
            "blade_a", "blade_b", "blade_c", "dagger_a", "dagger_b", "dagger_c", "staff_a", "staff_b", "staff_c",
            "heavy_a", "heavy_b", "heavy_c", "spear_a", "spear_b", "spear_c", "hammer_a", "hammer_b", "rope_a", "fist_charge", "fist_strike", "black_flash",
            "judgement", "ring_raise", "revolver_fire", "revolver_reload",
            "dodge_back", "dodge_forward", "dodge_left", "dodge_right"};
    public static final int STUNNED = 34, GATE_OPEN = 35, GATE_SEAL = 36, BREAK_SEAL = 37, REINFORCE = 38;

    public static ResourceLocation byIndex(int i) {
        return JJKMod.id(BY_INDEX[i >= 0 && i < BY_INDEX.length ? i : 0]);
    }

    /** What each player was last told to play (so a periodic re-sync doesn't restart a held stance). */
    private static final java.util.Map<Integer, Integer> LAST = new java.util.HashMap<>();

    /** Re-sync from the server: start the stance only if this client isn't already showing it (e.g. it just came into view). */
    public static void ensureIndex(Entity e, int i) {
        Integer cur = LAST.get(e.getId());
        if (cur == null || cur != i) playIndex(e, i);
    }

    /** Play an animation by CAST_ANIM index, with its whole-body lean if it has one. */
    public static void playIndex(Entity e, int i) {
        LAST.put(e.getId(), i);
        play(e, byIndex(i));
        PlayerLean.play(e, BY_INDEX[i >= 0 && i < BY_INDEX.length ? i : 0]);
    }

    /** A flinch from being hit (light or heavy). First person keeps the normal view: the hurt camera shake says it. */
    public static void react(Entity entity, boolean heavy) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (PlayerAnimationAccess.getPlayerAnimationLayer(player, REACT_LAYER) instanceof PlayerAnimationController controller)
            controller.triggerAnimation(JJKMod.id(heavy ? "flinch_heavy" : "flinch_light"));
    }

    public static void init() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(REACT_LAYER, 900, player -> {
            PlayerAnimationController controller = new PlayerAnimationController(player, (c, data, setter) -> PlayState.STOP);
            controller.setFirstPersonMode(FirstPersonMode.VANILLA);
            return controller;
        });
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, 1000, player -> {
            PlayerAnimationController controller = new PlayerAnimationController(player, (c, data, setter) -> PlayState.STOP);
            // Show the animated arms in first person too, so you see your own hands cast it.
            controller.setFirstPersonMode(FirstPersonMode.THIRD_PERSON_MODEL);
            controller.setFirstPersonConfiguration(new FirstPersonConfiguration()
                    .setShowLeftArm(true).setShowRightArm(true).setShowLeftItem(false).setShowRightItem(false));
            return controller;
        });
    }

    public static void play(Entity entity, ResourceLocation animation) {
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (PlayerAnimationAccess.getPlayerAnimationLayer(player, LAYER) instanceof PlayerAnimationController controller) {
            String name = animation.getPath();
            // Long weapon stances keep the normal first-person view (your own raised arms would cover the screen);
            // weapon swings show your arms with the weapon still in hand; casts show bare hands.
            boolean stance = name.equals("quickdraw_stance") || name.equals("katana_charge") || name.equals("axe_windup") || name.equals("kamutoke_raise") || name.equals("ratio_ready")
                    || name.equals("stunned") || name.equals("gate_open") || name.equals("break_seal") || name.equals("reinforce") || name.equals("broom_ride")
                    || name.equals("medicine_drink") || name.equals("finger_eat") || name.equals("blindfold_tie") || name.equals("glasses_on") || name.equals("nue_hang")
                    || name.equals("speech") || name.equals("speech_area") || name.equals("speech_heavy") || name.equals("spirit_absorb") || name.equals("soul_heal") || name.equals("meteor") || name.equals("eruption") || name.equals("cough") || name.equals("red_scale") || name.equals("simple_domain") || name.equals("rct_self") || name.equals("rct_out");
            int idx = java.util.Arrays.asList(BY_INDEX).indexOf(name);
            boolean weapon = idx >= 9 && idx < com.jacob.jjk.fx.AnimIds.SHADOW_SIGN || idx >= com.jacob.jjk.fx.AnimIds.MELEE_FIRST;   // the newer casts are bare-handed
            controller.setFirstPersonMode(stance ? FirstPersonMode.VANILLA : FirstPersonMode.THIRD_PERSON_MODEL);
            controller.setFirstPersonConfiguration(new FirstPersonConfiguration()
                    .setShowLeftArm(true).setShowRightArm(true).setShowLeftItem(weapon).setShowRightItem(weapon));
            controller.triggerAnimation(animation);
        }
    }

    /** Stop only if this animation is still the one playing (a newer one isn't cut short). */
    public static void stopIf(Entity entity, int index) {
        Integer cur = LAST.get(entity.getId());
        if (cur != null && cur == index) stop(entity);
    }

    public static void stop(Entity entity) {
        LAST.remove(entity.getId());
        if (!(entity instanceof AbstractClientPlayer player)) return;
        if (PlayerAnimationAccess.getPlayerAnimationLayer(player, LAYER) instanceof PlayerAnimationController controller) {
            controller.stopTriggeredAnimation();
        }
    }

    private PlayerAnims() {}
}
