package com.grim3212.assorted.crates.common.events;

import com.grim3212.assorted.lib.core.inventory.locking.LockItems;
import com.grim3212.assorted.lib.core.inventory.locking.StorageAccessUtil;
import com.grim3212.assorted.lib.events.UseBlockEvent;
import com.grim3212.assorted.lib.platform.Services;
import com.grim3212.assorted.lib.core.storage.ICrateUpgrade;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import com.grim3212.assorted.crates.api.CratesTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public class CratesEvents {

    public static void init() {
        Services.EVENTS.registerEvent(UseBlockEvent.class, (final UseBlockEvent event) -> {
            InteractionResult result = useOnBlock(event.getPlayer(), event.getLevel(), event.getHand(), event.getHitResult());
            event.setResult(result);
        });
    }

    private static InteractionResult useOnBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }

        ItemStack stack = player.getItemInHand(hand);
        BlockPos pos = hitResult.getBlockPos();

        // By tag, so crates need not know the mod that adds level upgrades, and unlike other upgrades several fit
        boolean levelUpgrade = stack.is(CratesTags.Items.STORAGE_LEVEL_UPGRADES);
        boolean lock = LockItems.isLock(stack);
        if (!levelUpgrade && !lock && !(stack.getItem() instanceof ICrateUpgrade)) {
            return InteractionResult.PASS;
        }

        // A locked crate only takes upgrades from someone who could open it
        if (!(level.getBlockEntity(pos) instanceof CrateBlockEntity crate) || !StorageAccessUtil.canAccess(level, pos, player)) {
            return InteractionResult.PASS;
        }

        if (lock) {
            // The 0 slot is for Padlocks only
            return !crate.isLocked() && LockItems.isCodedLock(stack) ? install(level, crate, 0, stack) : InteractionResult.PASS;
        }

        int firstEmptySlot = firstEmptyUpgradeSlot(crate);
        if (firstEmptySlot <= 0) {
            return InteractionResult.PASS;
        }

        boolean alreadyExists = !levelUpgrade && crate.getItemStackStorageHandler().getEnhancements().stream().anyMatch(slotStack -> slotStack.getItem() == stack.getItem());
        return alreadyExists ? InteractionResult.PASS : install(level, crate, firstEmptySlot, stack);
    }

    /** The first free upgrade slot, or 0 - the padlock's own slot, never free to an upgrade - when there is none. */
    private static int firstEmptyUpgradeSlot(CrateBlockEntity crate) {
        NonNullList<ItemStack> enhancements = crate.getItemStackStorageHandler().getEnhancements();
        return enhancements.subList(1, enhancements.size()).indexOf(ItemStack.EMPTY) + 1;
    }

    /**
     * Only the server fits the upgrade, through the handler that sends the crate on to every client
     * that can see it. A client writing to its own copy instead is what made an upgrade show up for
     * the player who placed it and nobody else.
     */
    private static InteractionResult install(Level level, CrateBlockEntity crate, int slot, ItemStack stack) {
        if (!level.isClientSide()) {
            crate.getItemStackStorageHandler().setEnhancement(slot, stack.copyWithCount(1));
        }

        stack.shrink(1);
        return InteractionResult.SUCCESS;
    }
}
