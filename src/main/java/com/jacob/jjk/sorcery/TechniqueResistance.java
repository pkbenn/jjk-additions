package com.jacob.jjk.sorcery;

import com.jacob.jjk.puppet.PuppetEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Mobs from outside jujutsu (vanilla's, other mods') shrug off most of a cursed technique: they take a third.
 * Cursed weapons and cursed objects still hit them in full, and so does a Heavenly Restriction body's strength.
 * Players and this mod's own beings (curses, shikigami, Sukuna...) take everything as before.
 * Applied in ServerEvents.onPveScale, the last word on damage (Lodestone recomputes magic hits before that).
 */
public final class TechniqueResistance {
    public static final float SCALE = 1f / 3f;

    private TechniqueResistance() {}

    /** Whether this hit on this victim gets cut to a third. */
    public static boolean resists(LivingEntity victim, DamageSource s) {
        if (victim instanceof Player) return false;
        if ("jjk".equals(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).getNamespace())) return false;
        if (!JjkDamage.isTechnique(s) || JjkDamage.isWeapon(s) || HeavenlyBody.artHit) return false;
        if (s.getDirectEntity() instanceof PuppetEntity pu && pu.isCorpse()) return false;   // Yaga's corpse is a cursed object
        return true;
    }

}
