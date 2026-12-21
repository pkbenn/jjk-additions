package com.jacob.jjk.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** On this client only: a sensed entity's outline takes the colour of what it is (curse, sorcerer, object, finger). */
@Mixin(Entity.class)
public class EntityTeamColorMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void jjk$senseColour(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide) return;
        int c = com.jacob.jjk.client.SenseClient.colour(self);
        if (c >= 0) cir.setReturnValue(c);
    }
}
