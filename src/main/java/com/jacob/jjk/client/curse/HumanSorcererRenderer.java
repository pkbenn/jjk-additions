package com.jacob.jjk.client.curse;

import com.jacob.jjk.curse.HumanSorcerer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** JJK Additions: rival sorcerers and the Cannoneer, on the player model with skins of their own. Both arms come up while they cast. */
public class HumanSorcererRenderer extends HumanoidMobRenderer<HumanSorcerer, PlayerModel<HumanSorcerer>> {
    public HumanSorcererRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
    }

    @Override
    public void render(HumanSorcerer e, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        model.rightArmPose = e.casting() ? HumanoidModel.ArmPose.BOW_AND_ARROW : HumanoidModel.ArmPose.EMPTY;
        model.leftArmPose = e.getOffhandItem().isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
        super.render(e, yaw, partial, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(HumanSorcerer e) {
        return e.skin();
    }
}
