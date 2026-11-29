package com.grim3212.assorted.crates.common.inventory.crates;

import it.unimi.dsi.fastutil.Hash;
import net.minecraft.world.item.ItemStack;

/** Keys a map by item and components, whatever the count. */
public class ItemStackHashStrategy implements Hash.Strategy<ItemStack> {

    public static final ItemStackHashStrategy INSTANCE = new ItemStackHashStrategy();

    @Override
    public int hashCode(ItemStack stack) {
        return stack == null ? 0 : ItemStack.hashItemAndComponents(stack);
    }

    @Override
    public boolean equals(ItemStack a, ItemStack b) {
        return a == b || (a != null && b != null && ItemStack.isSameItemSameComponents(a, b));
    }
}
