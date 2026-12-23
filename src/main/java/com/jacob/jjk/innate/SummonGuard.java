package com.jacob.jjk.innate;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.shadows.ShikigamiEntity;
import com.jacob.jjk.shadows.TenShadows;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** JJK Additions: hurt one of a sorcerer's shikigami or released curses and all of them turn on you, even if the sorcerer was never touched. */
@EventBusSubscriber(modid = JJKMod.MODID)
public final class SummonGuard {
    static ServerPlayer owner(Entity e) {
        if (e instanceof ShikigamiEntity s) return s.isWild() ? null : s.owner();
        return e instanceof CurseEntity c ? c.master() : null;
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide || event.getNewDamage() <= 0) return;
        ServerPlayer o = owner(event.getEntity());
        if (o == null || !(event.getSource().getEntity() instanceof LivingEntity by) || by == o || owner(by) == o || !SpiritGoals.usable(by)) return;
        for (ShikigamiEntity s : TenShadows.out(o)) if (s.level() == by.level() && s.canAttack(by)) s.setTarget(by);
        for (CurseEntity c : SpiritManipulation.out(o)) if (c.level() == by.level() && c.canAttack(by)) c.setTarget(by);
    }

    private SummonGuard() {}
}
