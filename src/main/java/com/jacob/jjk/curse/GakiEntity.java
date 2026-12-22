package com.jacob.jjk.curse;

import com.jacob.jjk.registry.ModSounds;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Grade 3 yokai (not from the series): a starving ghost of the Nether, all belly and ribs. Every hit eats something out of your hotbar. */
public class GakiEntity extends SkilledCurse {
    public GakiEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.GAKI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(128, 10, 0.33, 2, 32);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("lunge", 8, 70, 3, 8, ModSounds.TEKE_LUNGE, t -> {
            Vec3 to = t.position().subtract(position()).normalize();
            setDeltaMovement(to.x * 1.1, 0.35, to.z * 1.1);
        }));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer p) eat(p);
        return hit;
    }

    /** One piece of food off the hotbar, if there is any. Nothing else is ever taken. */
    public boolean eat(ServerPlayer p) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (!s.has(DataComponents.FOOD)) continue;
            s.shrink(1);
            heal((float) n("healPerBite"));
            playSound(SoundEvents.PLAYER_BURP, 1.2f, 0.6f);
            Sorcery.bar(p, "The Gaki ate your food!", ChatFormatting.GOLD);
            return true;
        }
        return false;
    }
}
