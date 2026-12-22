package com.jacob.jjk.client.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.KenjakuEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * JJK Additions: Kenjaku as a player. He wears the skin of the online player he copied (Geto's when it can't be found),
 * stitches across the forehead always; revealed, the top of his skull hinges open at the back over the brain.
 */
public class KenjakuRenderer extends HumanoidMobRenderer<KenjakuEntity, PlayerModel<KenjakuEntity>> {
    public static final ResourceLocation GETO = JJKMod.id("textures/entity/kenjaku/geto.png");
    static final ResourceLocation STITCH = JJKMod.id("textures/entity/kenjaku/stitch.png");
    static final ResourceLocation BRAIN = JJKMod.id("textures/entity/kenjaku/brain.png");

    final PlayerModel<KenjakuEntity> wide, slim;

    public KenjakuRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
        wide = model;
        slim = new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        addLayer(new Head(this));
    }

    /** The copied player's skin, if this client knows them. */
    static PlayerSkin skin(KenjakuEntity e) {
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null || e.skin().isEmpty()) return null;
        PlayerInfo info = conn.getPlayerInfo(e.skin().get());
        return info == null ? null : info.getSkin();
    }

    @Override
    public void render(KenjakuEntity e, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        PlayerSkin s = skin(e);
        model = s != null && s.model() == PlayerSkin.Model.SLIM ? slim : wide;
        super.render(e, yaw, partial, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(KenjakuEntity e) {
        PlayerSkin s = skin(e);
        return s != null ? s.texture() : GETO;
    }

    /** The stitches (a cut-out overlay on the whole model: the scar on the skin, raised thread on the outer layer) and the open skull. */
    static final class Head extends RenderLayer<KenjakuEntity, PlayerModel<KenjakuEntity>> {
        final ModelPart cap, brain;

        Head(RenderLayerParent<KenjakuEntity, PlayerModel<KenjakuEntity>> parent) {
            super(parent);
            MeshDefinition m = new MeshDefinition();
            // the skull cap: the head's top two rows, hinged at the back of the crown and swung up
            m.getRoot().addOrReplaceChild("cap", CubeListBuilder.create()
                    .texOffs(0, 0).addBox(-4, -2, -8, 8, 2, 8)
                    .texOffs(32, 0).addBox(-4, -2, -8, 8, 2, 8, new CubeDeformation(0.5f)),
                    PartPose.offsetAndRotation(0, -8.5f, 4.5f, -1.05f, 0, 0));
            cap = LayerDefinition.create(m, 64, 64).bakeRoot().getChild("cap");
            MeshDefinition b = new MeshDefinition();
            b.getRoot().addOrReplaceChild("brain", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, -9.6f, -4.5f, 9, 2, 9, new CubeDeformation(0.1f)), PartPose.ZERO);
            brain = LayerDefinition.create(b, 64, 32).bakeRoot().getChild("brain");
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, KenjakuEntity e, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            int overlay = LivingEntityRenderer.getOverlayCoords(e, 0);
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(STITCH)), light, overlay);
            if (e.disguised()) return;
            ps.pushPose();
            getParentModel().head.translateAndRotate(ps);
            brain.render(ps, buf.getBuffer(RenderType.entityCutoutNoCull(BRAIN)), light, overlay);
            cap.render(ps, buf.getBuffer(RenderType.entityTranslucent(getTextureLocation(e))), light, overlay);
            ps.popPose();
        }
    }
}
