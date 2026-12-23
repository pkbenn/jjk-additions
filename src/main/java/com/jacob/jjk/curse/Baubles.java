package com.jacob.jjk.curse;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Bauble (Curios) slots, read without depending on that mod: trophies work from there as they do from the inventory. */
public final class Baubles {
    private static boolean resolved;
    private static Method getInventory;   // CuriosApi.getCuriosInventory(LivingEntity) -> Optional<ICuriosItemHandler>

    /** Everything worn in bauble slots, or nothing without Curios. */
    public static List<ItemStack> worn(LivingEntity e) {
        List<ItemStack> out = new ArrayList<>();
        if (!resolved) {
            resolved = true;
            try {
                if (ModList.get() != null && ModList.get().isLoaded("curios"))
                    getInventory = Class.forName("top.theillusivec4.curios.api.CuriosApi").getMethod("getCuriosInventory", LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError ex) {
                org.slf4j.LoggerFactory.getLogger("JJK").warn("Curios is installed but its API wasn't found; trophies will only work from the inventory", ex);
            }
        }
        if (getInventory == null) return out;
        try {
            Object inv = ((Optional<?>) getInventory.invoke(null, e)).orElse(null);
            if (inv != null && inv.getClass().getMethod("getEquippedCurios").invoke(inv) instanceof net.neoforged.neoforge.items.IItemHandler h)
                for (int i = 0; i < h.getSlots(); i++) out.add(h.getStackInSlot(i));
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // unreadable this tick: the trophy just doesn't count from there
        }
        return out;
    }

    private Baubles() {}
}
