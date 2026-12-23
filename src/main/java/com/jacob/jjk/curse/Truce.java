package com.jacob.jjk.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.config.CurseNumbers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** JJK Additions: iron golems and curses leave each other alone. A curse someone released still does what its master wants. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class Truce {
    /** Would this be a wild curse going for a golem? */
    static boolean between(Entity curse, Entity golem) {
        return golem instanceof IronGolem && curse instanceof CurseEntity c && !c.isServant() && CurseNumbers.get("golems.truce") > 0;
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        var to = event.getNewAboutToBeSetTarget();
        if (event.getEntity().level().isClientSide || to == null) return;
        if (between(event.getEntity(), to) || event.getEntity() instanceof IronGolem && to instanceof CurseEntity && CurseNumbers.get("golems.truce") > 0)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent event) {
        if (between(event.getSource().getEntity(), event.getEntity())) event.setCanceled(true);
    }

    private Truce() {}
}
