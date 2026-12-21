package com.jacob.jjk.craft;

import com.jacob.jjk.JJKMod;
import com.jacob.jjk.armor.CursedArmor;
import com.jacob.jjk.registry.ModBlocks;
import com.jacob.jjk.registry.ModItems;
import com.jacob.jjk.sorcery.Grades;
import com.jacob.jjk.sorcery.Restriction;
import com.jacob.jjk.sorcery.SorcererData;
import com.jacob.jjk.sorcery.Sorcery;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3f;

import java.util.Optional;

/**
 * The Cursed Crucible: where parts are finished with cursed energy.
 *
 * Right-click it with an item that has an infusion recipe to set it in (one at a time). Then hold right-click on it with
 * an empty hand: your cursed energy pours in, POUR per use (about 40 a second while held). Your grade has to be at least
 * the recipe's, or you can't hold the energy steady. Progress stays in the crucible, so the big infusions (more than a
 * whole bar of energy) are done over several sittings. A body with no cursed energy (or anyone short of it) can feed it
 * curse remains instead: right-click with chitin, sinew, bone or a calamity core while something is infusing. Sneak and
 * right-click with an empty hand to take the item back out (an unfinished one keeps its progress only while it stays in).
 */
public final class Crucible {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, JJKMod.MODID);
    public static final DeferredRegister<RecipeType<?>> TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, JJKMod.MODID);
    public static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, JJKMod.MODID);

    public static final DeferredBlock<CrucibleBlock> BLOCK = ModBlocks.BLOCKS.register("cursed_crucible",
            () -> new CrucibleBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.5f, 9f).sound(SoundType.DEEPSLATE)
                    .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> s.getValue(CrucibleBlock.LIT) ? 7 : 1)));
    public static final DeferredItem<BlockItem> ITEM = ModItems.ITEMS.registerSimpleBlockItem("cursed_crucible", BLOCK, new Item.Properties());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrucibleBlockEntity>> BE =
            BLOCK_ENTITIES.register("cursed_crucible", () -> BlockEntityType.Builder.of(CrucibleBlockEntity::new, BLOCK.get()).build(null));
    public static final DeferredHolder<RecipeType<?>, RecipeType<InfusionRecipe>> TYPE =
            TYPES.register("infusion", () -> RecipeType.simple(JJKMod.id("infusion")));
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, InfusionRecipe.Serializer> SERIALIZER =
            SERIALIZERS.register("infusion", InfusionRecipe.Serializer::new);

    /** Energy poured per use while the button is held (uses repeat every 4 ticks: about 40 a second). */
    public static final int POUR = 8;

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        BLOCK_ENTITIES.register(bus);
        TYPES.register(bus);
        SERIALIZERS.register(bus);
    }

    /** Touch the class so the block and item are added to their registers before those are sealed. */
    public static void init() {}

    public static Optional<RecipeHolder<InfusionRecipe>> recipe(Level level, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return level.getRecipeManager().getRecipeFor(TYPE.get(), new SingleRecipeInput(stack), level);
    }

    /** Cursed energy in curse remains, when they're fed to the crucible. 0 = not fuel. */
    public static int fuel(ItemStack s) {
        if (s.is(CursedArmor.CHITIN_SHARD.get())) return 15;
        if (s.is(CursedArmor.SINEW.get())) return 35;
        if (s.is(CursedArmor.BONE.get())) return 90;
        if (s.is(CursedArmor.CORE.get())) return 450;
        if (s.is(ModItems.SPIRIT_ORB.get())) return 60;
        return 0;
    }

    /** One use with an empty hand: pour this player's energy in. Returns what happened, for the action bar. */
    static void pour(ServerPlayer p, CrucibleBlockEntity be) {
        ServerLevel level = p.serverLevel();
        var r = recipe(level, be.held).orElse(null);
        if (r == null) return;
        InfusionRecipe rec = r.value();
        SorcererData d = Sorcery.data(p);
        if (d.grade() < rec.minGrade()) {
            Sorcery.bar(p, "Too much to hold steady - this needs " + Grades.NAMES[rec.minGrade()], ChatFormatting.RED);
            return;
        }
        if (d.restriction == Restriction.PHYSICAL) {
            Sorcery.bar(p, "You have no cursed energy to give it - feed it curse remains", ChatFormatting.GRAY);
            return;
        }
        float give = Math.min(POUR, Math.min(d.energy, rec.energy() - be.progress));
        if (give < 1) {
            Sorcery.bar(p, "Your cursed energy is spent - rest, or feed it curse remains", ChatFormatting.BLUE);
            return;
        }
        d.energy -= give;
        be.progress += give;
        if (p.tickCount % 8 == 0) Sorcery.sync(p);
        progressed(level, be, rec, p);
    }

    /** Fed curse remains instead of a sorcerer's own energy. */
    static boolean feed(ServerPlayer p, CrucibleBlockEntity be, ItemStack fuelStack) {
        ServerLevel level = p.serverLevel();
        var r = recipe(level, be.held).orElse(null);
        int f = fuel(fuelStack);
        if (r == null || f <= 0) return false;
        InfusionRecipe rec = r.value();
        if (Sorcery.data(p).grade() < rec.minGrade()) {
            Sorcery.bar(p, "Too much to hold steady - this needs " + Grades.NAMES[rec.minGrade()], ChatFormatting.RED);
            return true;
        }
        if (!p.getAbilities().instabuild) fuelStack.shrink(1);
        be.progress = Math.min(rec.energy(), be.progress + f);
        level.playSound(null, be.getBlockPos(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 1f, 0.7f);
        progressed(level, be, rec, p);
        return true;
    }

    static void progressed(ServerLevel level, CrucibleBlockEntity be, InfusionRecipe rec, ServerPlayer p) {
        BlockPos pos = be.getBlockPos();
        Vec3 top = Vec3.atCenterOf(pos).add(0, 0.6, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(0.55f, 0.2f, 0.9f), 1.1f), top.x, top.y, top.z, 4, 0.25, 0.15, 0.25, 0.01);
        if (be.progress >= rec.energy()) {
            ItemStack out = rec.result().copy();
            be.held = out;
            be.progress = 0;
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, top.x, top.y + 0.2, top.z, 30, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1.2f, 0.8f);
            Sorcery.bar(p, "It's done: " + out.getHoverName().getString(), ChatFormatting.LIGHT_PURPLE);
            com.jacob.jjk.quest.Milestones.grant(p, com.jacob.jjk.quest.Milestones.INFUSION);
        } else {
            if (level.getGameTime() % 6 == 0) level.playSound(null, pos, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.5f, 0.6f + be.progress / rec.energy());
            Sorcery.bar(p, String.format("Infusing %s: %d / %d cursed energy", be.held.getHoverName().getString(), Math.round(be.progress), rec.energy()), ChatFormatting.DARK_PURPLE);
        }
        be.changed();
    }

    private Crucible() {}
}
