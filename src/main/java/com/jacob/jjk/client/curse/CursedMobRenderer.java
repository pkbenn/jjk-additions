package com.jacob.jjk.client.curse;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.curse.BroodMotherEntity;
import com.jacob.jjk.curse.CalamityBeastEntity;
import com.jacob.jjk.curse.CurseType;
import com.jacob.jjk.curse.CursedMob;
import com.jacob.jjk.curse.FallenIdolEntity;
import com.jacob.jjk.curse.GorgerEntity;
import com.jacob.jjk.curse.HollowVillagerEntity;
import com.jacob.jjk.curse.MournerEntity;
import com.jacob.jjk.curse.WailerEntity;
import com.jacob.jjk.curse.WatcherEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.DrownedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.model.SlimeModel;
import net.minecraft.client.model.geom.ModelLayers;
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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * JJK Additions: draws a cursed mob by handing an ordinary one, never added to the world, to that mob's own renderer.
 * So the body, its animations and any resource pack stay the game's; a layer on top adds our marks and their
 * glow.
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
                ps.pushPose();
                if (e instanceof BroodMotherEntity b && b.hanging()) {   // feet on the ceiling
                    ps.translate(0, e.getBbHeight(), 0);
                    ps.mulPose(Axis.ZP.rotationDegrees(180));
                }
                entityRenderDispatcher.getRenderer(e.shape).render(e.shape, yaw, partial, ps, buf, light);
                ps.popPose();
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
        if (e instanceof WatcherEntity w) return new EnderMan(EntityType.ENDERMAN, e.level()) {
            @Override
            public boolean isCreepy() {
                return !w.concealed();
            }
        };
        if (e instanceof FallenIdolEntity f) return new IronGolem(EntityType.IRON_GOLEM, e.level()) {
            @Override
            public int getAttackAnimationTick() {
                return f.swing();
            }
        };
        if (e instanceof CalamityBeastEntity b) return new Ravager(EntityType.RAVAGER, e.level()) {
            @Override
            public int getAttackTick() {
                return b.biteTick();
            }

            @Override
            public int getRoarTick() {
                return b.roarTick();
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
        if (s instanceof Slime j && e instanceof GorgerEntity g) {
            if (j.getSize() != g.size()) j.setSize(g.size(), false);
            if (j.onGround() != e.onGround()) j.targetSquish = e.onGround() ? -0.5f : 1;   // a slime's own wobble
        }
        s.setOnGround(e.onGround());
        s.setInvisible(e.isInvisible());
        s.hurtTime = e.hurtTime;
        s.deathTime = e.deathTime;
        s.attackAnim = e.attackAnim;
        s.oAttackAnim = e.oAttackAnim;
        s.setPose(e.getPose());
        for (EquipmentSlot slot : EquipmentSlot.values()) s.setItemSlot(slot, e.getItemBySlot(slot));
        if (s instanceof Mob m) m.setAggressive(e.isAggressive());
        if (s instanceof Wolf w) w.setRemainingPersistentAngerTime(e.concealed() ? 0 : 1);   // (an angry wolf's face and tail)
        if (s instanceof Ghast g && e instanceof MournerEntity m) g.setCharging(m.crying());   // (its other face)
        if (s instanceof Villager v && e instanceof HollowVillagerEntity h) v.setVillagerData(h.look());
        if (e.tickCount - s.tickCount > 20 || e.tickCount < s.tickCount) s.tickCount = e.tickCount - 1;
        while (s.tickCount < e.tickCount) {
            s.tickCount++;
            s.walkAnimation.update(e.walkAnimation.speed(), 1);
            if (s instanceof Slime j) {
                j.oSquish = j.squish;
                j.squish += (j.targetSquish - j.squish) * 0.5f;
                j.targetSquish *= 0.6f;
            }
        }
    }

    // ---------------------------------------------------------------- what's cursed about it

    /** Our marks over the ordinary skin, and whatever glows once it's revealed. */
    static class Skin<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
        private final CurseType type;
        private final String texture;
        /** A drowned's second skin, a slime's jelly, a sheep's wool: the marks go on that one. */
        private final EntityModel<T> outer;

        Skin(RenderLayerParent<T, M> parent, CurseType type, String texture, EntityModel<T> outer) {
            super(parent);
            this.type = type;
            this.texture = "textures/entity/" + texture;
            this.outer = outer;
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmount, float partial, float age, float headYaw, float headPitch) {
            if (drawing == null || drawing.shape != e || drawing.curseType() != type || e.isInvisible() || drawing.disguised() && drawing.concealed()) return;
            EntityModel<T> on = outer == null ? getParentModel() : outer;
            if (outer != null) {
                getParentModel().copyPropertiesTo(outer);
                outer.prepareMobModel(e, limb, limbAmount, partial);
                outer.setupAnim(e, limb, limbAmount, age, headYaw, headPitch);
            }
            float flash = drawing instanceof WailerEntity w && (int) (w.swelling(partial) * 10) % 2 == 1 ? 0.6f : 0;
            int overlay = OverlayTexture.pack(OverlayTexture.u(flash), OverlayTexture.v(e.hurtTime > 0 || e.deathTime > 0));
            on.renderToBuffer(ps, buf.getBuffer(RenderType.entityTranslucent(JJKMod.id(texture + ".png"))), light, overlay, -1);
            if (!drawing.concealed()) on.renderToBuffer(ps, buf.getBuffer(RenderType.eyes(JJKMod.id(texture + "_glow.png"))), light, OverlayTexture.NO_OVERLAY, -1);
        }
    }

    /** Hang the marks on the ordinary mobs' renderers. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void hang(EntityRenderersEvent.AddLayers event) {
        var models = event.getEntityModels();
        for (var b : CursedMob.BODIES.entrySet()) {
            CurseType t = b.getKey();
            if (!(event.getRenderer((EntityType) b.getValue()) instanceof LivingEntityRenderer r)) continue;
            r.addLayer(new Skin(r, t, t.id, t == CurseType.UNDERTOW ? new DrownedModel<>(models.bakeLayer(ModelLayers.DROWNED_OUTER_LAYER))
                    : t == CurseType.GORGER ? new SlimeModel<>(models.bakeLayer(ModelLayers.SLIME_OUTER)) : null));
            if (t == CurseType.BLACK_SHEEP) r.addLayer(new Skin(r, t, t.id + "_fur", new SheepFurModel<>(models.bakeLayer(ModelLayers.SHEEP_FUR))));
        }
    }
}
