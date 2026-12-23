package com.jacob.jjk.curse;

import com.jacob.jjk.config.CurseNumbers;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/** Grade 2 yokai (not from the series): a faceless office worker who never went home. He haunts company towers, and everything he hits you with rearranges your hotbar. */
public class OvertimeSalarymanEntity extends SkilledCurse {
    public OvertimeSalarymanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    public CurseType curseType() {
        return CurseType.OVERTIME_SALARYMAN;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return attrs(300, 18, 0.3, 2, 32);
    }

    @Override
    protected List<Skill> skills() {
        return List.of(new Skill("memo", 14, 70, 3, 12, () -> SoundEvents.BOOK_PAGE_TURN, t -> {
            line(position().add(0, 1.5, 0), aimed(t).add(0, 1, 0), ParticleTypes.WHITE_ASH, 0.2);
            if (!sidestepped(t) && hit(t, n("memoDamage")) && t instanceof ServerPlayer p) shuffle(p);
        }));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof ServerPlayer p) shuffle(p);
        return hit;
    }

    /** Swaps two hotbar slots. Nothing is ever lost. */
    public void shuffle(ServerPlayer p) {
        int a = random.nextInt(9), b = (a + 1 + random.nextInt(8)) % 9;
        var inv = p.getInventory();
        ItemStack s = inv.getItem(a);
        inv.setItem(a, inv.getItem(b));
        inv.setItem(b, s);
        Sorcery.bar(p, "Your desk has been reorganised.", ChatFormatting.GRAY);
    }

    /** Is this player inside one of Middle Management's towers (when that mod is here at all)? */
    static boolean inTower(ServerLevel sl, Player p) {
        var s = sl.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("middlemanagement", "office_tower"));
        return s != null && sl.structureManager().getStructureWithPieceAt(p.blockPosition(), s).isValid();
    }

    static void haunt(ServerLevel sl) {
        if (!Kenjaku.night(sl)) return;
        for (ServerPlayer p : sl.players())
            if (Kenjaku.atRisk(p) && Surprise.due(p) && inTower(sl, p) && com.jacob.jjk.registry.ModEntities.gradeAllows(CurseType.OVERTIME_SALARYMAN, Sorcery.data(p).grade())
                    && sl.random.nextDouble() < CurseNumbers.get("overtime_salaryman.towerChance")
                    && sl.getEntitiesOfClass(OvertimeSalarymanEntity.class, p.getBoundingBox().inflate(48)).isEmpty())
                if (WildBosses.appear(sl, p, CurseType.OVERTIME_SALARYMAN, 8) != null) Surprise.came(p);
    }
}
