package com.grim3212.assorted.crates.common.inventory.crates;

import com.grim3212.assorted.lib.core.inventory.IItemStorageHandler;
import com.grim3212.assorted.lib.core.inventory.locking.LockedStorageHandler;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import com.grim3212.assorted.crates.common.block.blockentity.CrateControllerBlockEntity;
import com.grim3212.assorted.crates.common.block.blockentity.CrateControllerBlockEntity.NetworkSlot;
import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenCustomHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A crate controller as one inventory: one slot per slot of every crate it reaches. The slot count
 * moves as the network changes.
 */
public class CrateControllerInvWrapper implements IItemStorageHandler, LockedStorageHandler {
    protected final CrateControllerBlockEntity inv;

    // Whether each item has room where the network already keeps it, worked out once a tick
    private final Object2BooleanMap<ItemStack> homes = new Object2BooleanOpenCustomHashMap<>(ItemStackHashStrategy.INSTANCE);
    private long homesTick = -1L;
    // The key the answers were worked out for: a padlocked crate is only a home to an inserter it lets in
    private String homesCode = "";
    private boolean homesIgnoreLock;
    private ItemStack lastAsked = ItemStack.EMPTY;
    private boolean lastAnswer;

    public CrateControllerInvWrapper(CrateControllerBlockEntity inv) {
        this.inv = inv;
    }

    public CrateControllerBlockEntity getInv() {
        return inv;
    }

    @Override
    public int getSlots() {
        return this.inv.getNetworkSlots().size();
    }

    /** The crate slot a handler slot stands for; null once the network no longer reaches it. */
    private @Nullable Target target(int slot) {
        List<NetworkSlot> networkSlots = this.inv.getNetworkSlots();
        if (slot < 0 || slot >= networkSlots.size() || this.inv.getLevel() == null) {
            return null;
        }

        NetworkSlot networkSlot = networkSlots.get(slot);
        if (this.inv.getLevel().getBlockEntity(networkSlot.pos()) instanceof CrateBlockEntity crate) {
            return new Target(crate.getItemStackStorageHandler(), networkSlot.slot());
        }

        return null;
    }

    private record Target(CrateSidedInv crate, int slot) {
    }

    /** Whether a network slot is already this item's. See {@link CrateSidedInv#holds(int, ItemStack)}. */
    public boolean holds(int slot, ItemStack stack) {
        Target target = target(slot);
        return target != null && target.crate().holds(target.slot(), stack);
    }

    /**
     * Whether some slot already keeping the item would take more of it from this inserter. One pass
     * over the network per item per tick, however many slots the inserter then walks.
     */
    private boolean hasHome(ItemStack stack, String inLockCode, boolean ignoreLock) {
        Level level = this.inv.getLevel();
        if (level == null) {
            return false;
        }

        // With no code an insert goes in as anyone's, as it does in insertItem
        boolean ignore = ignoreLock && !inLockCode.isEmpty();
        if (level.getGameTime() != this.homesTick || ignore != this.homesIgnoreLock || !inLockCode.equals(this.homesCode)) {
            clearHomes();
            this.homesTick = level.getGameTime();
            this.homesCode = inLockCode;
            this.homesIgnoreLock = ignore;
        }

        // One inserter asks about the same stack slot after slot, so the last answer skips the hashing
        if (ItemStack.isSameItemSameComponents(this.lastAsked, stack)) {
            return this.lastAnswer;
        }

        ItemStack one = stack.copyWithCount(1);
        this.lastAsked = one;
        if (this.homes.containsKey(one)) {
            return this.lastAnswer = this.homes.getBoolean(one);
        }

        boolean found = false;
        for (NetworkSlot networkSlot : this.inv.getNetworkSlots()) {
            if (level.getBlockEntity(networkSlot.pos()) instanceof CrateBlockEntity crate) {
                CrateSidedInv crateInv = crate.getItemStackStorageHandler();
                if (crateInv.holds(networkSlot.slot(), one) && crateInv.insertItem(networkSlot.slot(), one, true, inLockCode, ignore).isEmpty()) {
                    found = true;
                    break;
                }
            }
        }

        this.homes.put(one, found);
        return this.lastAnswer = found;
    }

    /** Forgets what {@link #hasHome(ItemStack, String, boolean)} worked out, as anything moving items through the network must. */
    public void clearHomes() {
        this.homes.clear();
        this.lastAsked = ItemStack.EMPTY;
    }

    @Override
    @NotNull
    public ItemStack getStackInSlot(int slot) {
        Target target = target(slot);
        return target == null ? ItemStack.EMPTY : target.crate().getStackInSlot(target.slot());
    }

    @Override
    @NotNull
    public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        return this.insertItem(slot, stack, simulate, "", false);
    }

    @Override
    @NotNull
    public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate, String inLockCode, boolean ignoreLock) {
        if (stack.isEmpty())
            return ItemStack.EMPTY;

        if (!codeMatches(inLockCode) && !ignoreLock)
            return stack;

        Target target = target(slot);
        if (target == null)
            return stack;

        // An empty slot is refused while the item has room where the network already keeps it
        if (target.crate().getSlotContents().get(target.slot()).isEmpty() && !target.crate().holds(target.slot(), stack) && hasHome(stack, inLockCode, ignoreLock))
            return stack;

        ItemStack remainder = inLockCode.isEmpty()
                ? target.crate().insertItem(target.slot(), stack, simulate)
                : target.crate().insertItem(target.slot(), stack, simulate, inLockCode, ignoreLock);

        if (!simulate && remainder.getCount() != stack.getCount())
            clearHomes();

        return remainder;
    }

    @Override
    @NotNull
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return this.extractItem(slot, amount, simulate, "", false);
    }

    @Override
    @NotNull
    public ItemStack extractItem(int slot, int amount, boolean simulate, String inLockCode, boolean ignoreLock) {
        if (amount == 0 || (!codeMatches(inLockCode) && !ignoreLock))
            return ItemStack.EMPTY;

        Target target = target(slot);
        if (target == null)
            return ItemStack.EMPTY;

        ItemStack extracted = inLockCode.isEmpty()
                ? target.crate().extractItem(target.slot(), amount, simulate)
                : target.crate().extractItem(target.slot(), amount, simulate, inLockCode, ignoreLock);

        if (!simulate && !extracted.isEmpty())
            clearHomes();

        return extracted;
    }

    private boolean codeMatches(String s) {
        return !this.inv.isLocked() || this.inv.getLockCode().equals(s);
    }

    @Override
    public int getSlotLimit(int slot) {
        Target target = target(slot);
        return target == null ? 0 : target.crate().getSlotLimit(target.slot());
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        Target target = target(slot);
        return target != null && target.crate().isItemValid(target.slot(), stack);
    }

    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        Target target = target(slot);
        if (target != null) {
            target.crate().setStackInSlot(target.slot(), stack);
            clearHomes();
        }
    }

    /** Delegated to the crate, so a rollback through a controller is lossless too. */
    @Override
    @NotNull
    public Runnable captureSlot(int slot) {
        Target target = target(slot);
        if (target == null) {
            return () -> {
            };
        }

        Runnable restore = target.crate().captureSlot(target.slot());
        return () -> {
            restore.run();
            clearHomes();
        };
    }

    @Override
    public void onContentsChanged(int slot) {
        inv.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockPos cratePos = this.inv.getBlockPos();
        if (this.inv.getLevel().getBlockEntity(cratePos) != this.inv) {
            return false;
        } else {
            return !(player.distanceToSqr((double) cratePos.getX() + 0.5D, (double) cratePos.getY() + 0.5D, (double) cratePos.getZ() + 0.5D) > 64.0D);
        }
    }
}
