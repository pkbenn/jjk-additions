package com.jacob.jjk.client.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseEntity;
import com.jacob.jjk.curse.CurseType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/**
 * One renderer for every curse: the GeckoLib model, texture and animations named after the curse
 * (geo/entity/&lt;id&gt;.geo.json, textures/entity/&lt;id&gt;.png, animations/entity/&lt;id&gt;.animation.json),
 * a glow layer for eyes and cracks (&lt;id&gt;_glowmask.png), and a scale. The "head" bone follows the look direction.
 */
public class CurseGeoRenderer<T extends CurseEntity> extends GeoEntityRenderer<T> {
    public CurseGeoRenderer(EntityRendererProvider.Context ctx, CurseType type) {
        super(ctx, new DefaultedEntityGeoModel<T>(JJKMod.id(type.id), true));
        withScale(type.renderScale);
        this.shadowRadius = type.shadow;
        addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    /** Curses don't topple over when they die: they shrink and dissolve into smoke (see CurseEntity#tickDeath). */
    @Override
    protected float getDeathMaxRotation(T entity) {
        return 0;
    }

    /** JJK Additions: count the Courtesan's tails. Her copies are missing three. */
    @Override
    public void render(T entity, float yaw, float partialTick, PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        if (entity instanceof com.jacob.jjk.curse.NineTailedCourtesanEntity c)
            for (int i = 7; i <= 9; i++) getGeoModel().getBone("tail" + i).ifPresent(b -> b.setHidden(c.isCopy()));
        if (entity instanceof com.jacob.jjk.curse.QuicksilverAlchemistEntity q)   // the insect armour comes and goes
            for (String b : new String[]{"shell_torso", "shell_head", "shell_arm_l", "shell_arm_r", "shell_wings"}) getGeoModel().getBone(b).ifPresent(x -> x.setHidden(!q.armoured()));
        if (entity instanceof com.jacob.jjk.curse.RocWingedCurseEntity || entity instanceof com.jacob.jjk.curse.ClothWraithEntity) {   // their heads fill a rider's view
            var mc = net.minecraft.client.Minecraft.getInstance();
            boolean mine = mc.player != null && mc.player.getVehicle() == entity && mc.options.getCameraType().isFirstPerson();
            getGeoModel().getBone("head").ifPresent(b -> b.setHidden(mine));
        }
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    protected void applyRotations(T entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        super.applyRotations(entity, poseStack, ageInTicks, rotationYaw, partialTick, nativeScale);
        if (entity.deathTime > 0) {
            float k = Math.min(1f, (entity.deathTime + partialTick) / 14f);
            float wobble = (float) Math.sin((entity.deathTime + partialTick) * 2.2f) * 0.08f * (1 - k);
            poseStack.scale(1 + wobble + k * 0.15f, 1 - k * 0.85f, 1 + wobble + k * 0.15f);
        }
    }
}
