package com.jacob.jjk.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets the mod outline entities through walls on this client only: whatever this player senses the cursed energy of. */
@Mixin(Minecraft.class)
public class MinecraftGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void jjk$senseSight(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (com.jacob.jjk.client.SenseClient.sees(entity)) cir.setReturnValue(true);
    }
}
