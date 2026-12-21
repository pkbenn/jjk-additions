package com.jacob.jjk.mixin;

import com.jacob.jjk.client.cine.CineClient;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a cutscene place the camera: after vanilla sets it up, CineClient may move and turn it (and detach it, so the player's own body shows). */
@Mixin(Camera.class)
public abstract class CameraCinematicMixin {
    @Shadow private boolean detached;

    @Shadow protected abstract void setPosition(Vec3 pos);

    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void jjk$cutscene(BlockGetter level, Entity entity, boolean detachedIn, boolean mirrored, float partialTick, CallbackInfo ci) {
        Camera self = (Camera) (Object) this;
        CineClient.Shot s = CineClient.shot(self.getPosition(), self.getYRot(), self.getXRot(), partialTick);
        if (s == null) return;
        detached = s.detached();
        setPosition(s.pos());
        setRotation(s.yaw(), s.pitch());
    }
}
