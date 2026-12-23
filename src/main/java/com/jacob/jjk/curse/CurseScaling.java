package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.ServerConfig;
import com.jacob.jjk.sorcery.Grades;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * JJK Additions difficulty: curse max health and curse damage multipliers (server config "difficulty").
 *
 * Health is one permanent modifier with a fixed id, replaced (never added again) every time a curse joins a level, so
 * chunk reloads and relogs can't stack it. Damage is scaled at the victim's side for every hit whose source entity is
 * a curse, which covers melee, the curses' own technique code, fireballs and curse domains alike.
 */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class CurseScaling {
    public static final ResourceLocation HEALTH_ID = JJKMod.id("difficulty_health");

    /** Max health a curse of this type should have, given its base (unmodified) max health. */
    public static double targetHealth(CurseType t, double base) {
        for (String entry : ServerConfig.get(ServerConfig.BOSS_HEALTH, java.util.List.of("sukuna=5000", "kenjaku=4200"))) {
            int eq = entry.indexOf('=');
            if (eq > 0 && CurseType.currentId(entry.substring(0, eq)).equals(t.id)) {
                try { return Double.parseDouble(entry.substring(eq + 1)); } catch (NumberFormatException ignored) {}
            }
        }
        double hp = base * ServerConfig.get(ServerConfig.CURSE_HEALTH_MULT, 2.0);
        return t.isSpecial() ? Math.max(ServerConfig.get(ServerConfig.SPECIAL_MIN_HEALTH, 1500.0), hp) : hp;
    }

    /** Sukuna's own maximum health in this world: the ceiling a few of the player's things are measured against. */
    public static double sukunaHealth() {
        return targetHealth(CurseType.SUKUNA, net.minecraft.world.entity.ai.attributes.DefaultAttributes
                .getSupplier(com.jacob.jjk.registry.ModEntities.CURSES.get(CurseType.SUKUNA).get()).getBaseValue(Attributes.MAX_HEALTH));
    }

    public static void apply(CurseEntity c) {
        AttributeInstance hp = c.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        boolean fresh = !hp.hasModifier(HEALTH_ID);
        float oldMax = c.getMaxHealth();
        double base = hp.getBaseValue();
        hp.removeModifier(HEALTH_ID);
        hp.addPermanentModifier(new AttributeModifier(HEALTH_ID, targetHealth(c.curseType(), base) * (Kenjaku.stored(c) ? ServerConfig.get(ServerConfig.KENJAKU_COPY_HEALTH, 0.5) : 1) - base, AttributeModifier.Operation.ADD_VALUE));
        if (fresh) c.setHealth(c.getMaxHealth());   // new (or pre-Additions) curse: spawn at full health
        else if (oldMax > 0 && oldMax != c.getMaxHealth()) c.setHealth(c.getHealth() * c.getMaxHealth() / oldMax);   // config changed: keep its share
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof CurseEntity c) apply(c);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIncoming(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof CurseEntity && !com.jacob.jjk.innate.EnergyDischarge.isBlast(event.getSource())) {   // (a Granite Blast's number is final)
            event.setAmount(event.getAmount() * (float) ServerConfig.get(ServerConfig.CURSE_DAMAGE_MULT, 2.0));
        }
    }

    /** Someone a Marrow Archer has marked takes more from every curse. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onMarked(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof CurseEntity && event.getEntity().hasEffect(com.jacob.jjk.registry.ModEffects.MARROW_MARK))
            event.setAmount(event.getAmount() * (float) (1 + com.jacob.jjk.config.CurseNumbers.get("marrow_archer.markBonus")));
    }

    /** Grade thresholds follow the config on both sides (server configs are synced to clients). */
    @EventBusSubscriber(modid = JJKMod.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class ConfigEvents {
        @SubscribeEvent
        public static void onLoad(ModConfigEvent.Loading event) {
            if (event.getConfig().getSpec() == ServerConfig.SPEC) Grades.refresh();
        }

        @SubscribeEvent
        public static void onReload(ModConfigEvent.Reloading event) {
            if (event.getConfig().getSpec() == ServerConfig.SPEC) Grades.refresh();
        }
    }

    private CurseScaling() {}
}
