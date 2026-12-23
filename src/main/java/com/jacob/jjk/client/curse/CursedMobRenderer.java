package com.jacob.jjk.client.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.CursedMob;
import com.jacob.jjk.curse.WailerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;

/**
 * JJK Additions: draws a cursed mob by handing an ordinary one, never added to the world, to that mob's own renderer.
 * So the body, its animations and any resource pack stay the game's; a layer on top adds our skin, its glow and a few
 * extra pieces on the head.
 */
public class CursedMobRenderer<T extends CursedMob> extends EntityRenderer<T> {
    /** The one being drawn right now: the layer sits on the ordinary renderer and leaves ordinary mobs alone. */
    private static CursedMob drawing;

    public CursedMobRenderer(EntityRendererProvider.Context ctx, CurseType type) {
        super(ctx);
        shadowRadius = type.shadow;
    }

    static ResourceLocation skin(CurseType t) {
        return JJKMod.id("textures/entity/" + t.id + ".png");
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return skin(e.curseType());
    }

    @Override
    public void render(T e, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.shape == null || e.shape.level() != e.level()) e.shape = shape(e);
        if (e.shape != null) {
            follow(e, e.shape);
            drawing = e;
            try {
                entityRenderDispatcher.getRenderer(e.shape).render(e.shape, yaw, partial, ps, buf, light);
            } finally {
                drawing = null;
            }
        }
        super.render(e, yaw, partial, ps, buf, light);   // (its own name tag, if someone gave it one)
    }

    private static LivingEntity shape(CursedMob e) {
        if (e instanceof WailerEntity w) return new Creeper(EntityType.CREEPER, e.level()) {
            @Override
            public float getSwelling(float partial) {
                return w.swelling(partial);
            }
        };
        return e.base().create(e.level());
    }

    private static void follow(CursedMob e, LivingEntity s) {
        s.setId(e.getId());   // so a sensed one is outlined, and anything that bends or shakes it by id still does
        s.setPos(e.position());
        s.xo = e.xo;
        s.yo = e.yo;
        s.zo = e.zo;
        s.xOld = e.xOld;
        s.yOld = e.yOld;
        s.zOld = e.zOld;
        s.setYRot(e.getYRot());
        s.yRotO = e.yRotO;
        s.setXRot(e.getXRot());
        s.xRotO = e.xRotO;
        s.yBodyRot = e.yBodyRot;
        s.yBodyRotO = e.yBodyRotO;
        s.yHeadRot = e.yHeadRot;
        s.yHeadRotO = e.yHeadRotO;
        s.setDeltaMovement(e.getDeltaMovement());
        s.setOnGround(e.onGround());
        s.setInvisible(e.isInvisible());
        s.hurtTime = e.hurtTime;
        s.deathTime = e.deathTime;
        s.attackAnim = e.attackAnim;
        s.oAttackAnim = e.oAttackAnim;
        if (e.tickCount - s.tickCount > 20 || e.tickCount < s.tickCount) s.tickCount = e.tickCount - 1;
        while (s.tickCount < e.tickCount) {
            s.tickCount++;
            s.walkAnimation.update(e.walkAnimation.speed(), 1);
        }
    }

    // ---------------------------------------------------------------- what's cursed about it

    /** Our skin over the ordinary one, whatever glows, and the extra pieces, which follow the head. */
    static class Skin<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        private final CurseType type;
        private final ModelPart extra;

        Skin(RenderLayerParent<T, M> parent, CurseType type, LayerDefinition extra) {
            super(parent);
            this.type = type;
            this.extra = extra.bakeRoot();
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (drawing == null || drawing.shape != e || drawing.curseType() != type || e.isInvisible()) return;
            float flash = drawing instanceof WailerEntity w && (int) (w.swelling(partial) * 10) % 2 == 1 ? 0.6f : 0;
            int overlay = OverlayTexture.pack(OverlayTexture.u(flash), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
            draw(ps, buf.getBuffer(RenderType.entityCutoutNoCull(skin(type))), light, overlay);
            draw(ps, buf.getBuffer(RenderType.eyes(JJKMod.id("textures/entity/" + type.id + "_glow.png"))), light, OverlayTexture.NO_OVERLAY);
        }

        private void draw(PoseStack ps, VertexConsumer to, int light, int overlay) {
            getParentModel().renderToBuffer(ps, to, light, overlay, -1);
            ps.pushPose();
            ((HierarchicalModel<?>) getParentModel()).root().getChild("head").translateAndRotate(ps);
            extra.render(ps, to, light, overlay);
            ps.popPose();
        }
    }

    /** The Wailer: a jaw hanging off its hinge, and long hair. It uses the creeper sheet's empty corners. */
    static LayerDefinition wailer() {
        MeshDefinition m = new MeshDefinition();
        var r = m.getRoot();
        r.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(40, 16).addBox(-3, 0, -4, 6, 5, 4), PartPose.offsetAndRotation(0, -1, -0.5f, 0.12f, 0, 0));
        r.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(32, 0).addBox(-4.5f, 0, 0, 9, 14, 1), PartPose.offsetAndRotation(0, -8.3f, 3.6f, 0.06f, 0, 0));
        r.addOrReplaceChild("right_lock", CubeListBuilder.create().texOffs(53, 0).addBox(-1, 0, -1.5f, 1, 11, 4), PartPose.offsetAndRotation(-3.7f, -8.3f, 0, 0, 0, 0.05f));
        r.addOrReplaceChild("left_lock", CubeListBuilder.create().texOffs(53, 0).mirror().addBox(0, 0, -1.5f, 1, 11, 4), PartPose.offsetAndRotation(3.7f, -8.3f, 0, 0, 0, -0.05f));
        return LayerDefinition.create(m, 64, 32);
    }

    /** Hang the layer on the ordinary mob's renderer. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void hang(EntityRenderer<?> on, CurseType type, LayerDefinition extra) {
        if (on instanceof LivingEntityRenderer r) r.addLayer(new Skin(r, type, extra));
    }
}
