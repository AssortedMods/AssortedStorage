package com.grim3212.assorted.crates.gametest;

import com.grim3212.assorted.crates.api.LargeItemStack;
import com.grim3212.assorted.crates.common.block.CratesBlocks;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import com.grim3212.assorted.crates.common.block.blockentity.CrateControllerBlockEntity;
import com.grim3212.assorted.crates.common.inventory.crates.CrateControllerInvWrapper;
import com.grim3212.assorted.crates.common.inventory.crates.CrateSidedInv;
import com.grim3212.assorted.lib.core.inventory.locking.StorageUtil;
import com.grim3212.assorted.lib.test.TestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.grim3212.assorted.crates.gametest.CratesTestSupport.CODE;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.blockEntity;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.oakCrate;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.oakCrateQuadruple;

/** Where a controller puts what it is given: with the crate already holding that item, before an empty slot. */
final class ControllerTests {

    private static final BlockPos CONTROLLER = new BlockPos(3, 1, 4);
    private static final BlockPos NEAR = CONTROLLER.east();
    private static final BlockPos FAR = NEAR.east();

    private ControllerTests() {
    }

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("controller_automation_fills_the_crate_holding_the_item", ControllerTests::automationFillsTheCrateHoldingTheItem);
        out.accept("controller_click_fills_the_crate_holding_the_item", ControllerTests::clickFillsTheCrateHoldingTheItem);
        out.accept("controller_overflows_into_an_empty_slot", ControllerTests::overflowsIntoAnEmptySlot);
        out.accept("controller_click_tops_up_then_overflows", ControllerTests::clickTopsUpThenOverflows);
        out.accept("controller_slot_locked_to_an_item_is_its_home", ControllerTests::slotLockedToAnItemIsItsHome);
        out.accept("controller_padlocked_crate_is_a_home_to_a_matching_key", ControllerTests::padlockedCrateIsAHomeToAMatchingKey);
        out.accept("controller_item_in_several_crates_fills_the_nearest_with_room", ControllerTests::itemInSeveralCratesFillsTheNearestWithRoom);
        out.accept("controller_fills_a_whole_crate_before_the_next", ControllerTests::fillsAWholeCrateBeforeTheNext);
    }

    /** A controller, an empty crate beside it and a crate of diamonds past that. */
    private static CrateControllerBlockEntity network(GameTestHelper helper, int diamondsInFar) {
        helper.setBlock(CONTROLLER, CratesBlocks.CRATE_CONTROLLER.get());
        helper.setBlock(NEAR, oakCrate());
        helper.setBlock(FAR, oakCrate());
        crate(helper, FAR).setItem(0, new LargeItemStack(new ItemStack(Items.DIAMOND), diamondsInFar));

        CrateControllerBlockEntity controller = blockEntity(helper, CONTROLLER, CrateControllerBlockEntity.class);
        controller.tick();
        return controller;
    }

    private static CrateSidedInv crate(GameTestHelper helper, BlockPos rel) {
        return blockEntity(helper, rel, CrateBlockEntity.class).getItemStackStorageHandler();
    }

    /** Offers a stack to each slot in turn, as a hopper or pipe does. */
    private static ItemStack walkSlots(CrateControllerInvWrapper network, ItemStack stack) {
        for (int slot = 0; slot < network.getSlots() && !stack.isEmpty(); slot++) {
            stack = network.insertItem(slot, stack, false);
        }

        return stack;
    }

    private static void automationFillsTheCrateHoldingTheItem(GameTestHelper helper) {
        CrateControllerInvWrapper network = network(helper, 5).getItemStackStorageHandler();

        helper.assertTrue(walkSlots(network, new ItemStack(Items.DIAMOND)).isEmpty(), "the network took nothing");
        helper.assertTrue(crate(helper, NEAR).areSlotsEmpty(), "the diamond started a second pile in the nearer empty crate");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), 6, "diamonds in the crate that already held them");

        // Something the network holds nowhere still takes the first empty slot.
        helper.assertTrue(walkSlots(network, new ItemStack(Items.EMERALD)).isEmpty(), "the network refused an item it had an empty slot for");
        helper.assertTrue(crate(helper, NEAR).getLargeItemStack(0).getStack().is(Items.EMERALD), "the new item did not take the nearest empty slot");
        helper.succeed();
    }

    private static void clickFillsTheCrateHoldingTheItem(GameTestHelper helper) {
        CrateControllerBlockEntity controller = network(helper, 5);
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(Items.DIAMOND, 10));

        controller.use(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(crate(helper, NEAR).areSlotsEmpty(), "the diamonds started a second pile in the nearer empty crate");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), 15, "diamonds in the crate that already held them");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the stored diamonds stayed in the player's hand");
        helper.succeed();
    }

    private static void overflowsIntoAnEmptySlot(GameTestHelper helper) {
        int full = 64 * 32;
        CrateControllerInvWrapper network = network(helper, full).getItemStackStorageHandler();

        helper.assertTrue(walkSlots(network, new ItemStack(Items.DIAMOND)).isEmpty(), "a full crate stopped the network taking more of its item");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), full, "diamonds in the crate that was already full");
        helper.assertValueEqual(crate(helper, NEAR).getLargeItemStack(0).getAmount(), 1, "diamonds that overflowed into the empty crate");
        helper.succeed();
    }

    private static void slotLockedToAnItemIsItsHome(GameTestHelper helper) {
        CrateControllerInvWrapper network = network(helper, 0).getItemStackStorageHandler();
        // Locked to sand and run empty, behind a crate with nothing in it.
        crate(helper, FAR).setItem(0, new LargeItemStack(new ItemStack(Items.SAND), 0, 0, true));

        helper.assertTrue(walkSlots(network, new ItemStack(Items.SAND)).isEmpty(), "the network took no sand");
        helper.assertTrue(crate(helper, NEAR).areSlotsEmpty(), "sand went to an empty crate past the slot locked to it");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), 1, "sand in the slot locked to sand");

        helper.assertTrue(walkSlots(network, new ItemStack(Items.COBBLESTONE)).isEmpty(), "the network took no cobblestone");
        helper.assertTrue(crate(helper, NEAR).getLargeItemStack(0).getStack().is(Items.COBBLESTONE), "cobblestone did not take the empty crate");
        helper.assertTrue(crate(helper, FAR).getLargeItemStack(0).getStack().is(Items.SAND), "the slot locked to sand took something else");
        helper.succeed();
    }

    private static void padlockedCrateIsAHomeToAMatchingKey(GameTestHelper helper) {
        CrateControllerInvWrapper network = network(helper, 5).getItemStackStorageHandler();
        // Any coded stack locks a crate; the padlock itself is Assorted Locks' item, not this mod's.
        crate(helper, FAR).setLockStack(StorageUtil.setCodeOnStack(CODE, new ItemStack(Items.STICK)));

        // As a locked hopper with the crate's code inserts.
        ItemStack keyed = new ItemStack(Items.DIAMOND);
        for (int slot = 0; slot < network.getSlots() && !keyed.isEmpty(); slot++) {
            keyed = network.insertItem(slot, keyed, false, CODE, false);
        }
        helper.assertTrue(keyed.isEmpty(), "the network took nothing from an inserter with the crate's code");
        helper.assertTrue(crate(helper, NEAR).areSlotsEmpty(), "a keyed diamond started a second pile instead of reaching the padlocked crate");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), 6, "diamonds in the padlocked crate after a keyed insert");

        // A plain hopper cannot reach that crate, so its diamond takes the empty one.
        helper.assertTrue(walkSlots(network, new ItemStack(Items.DIAMOND)).isEmpty(), "a padlocked crate stopped the network taking its item from anyone else");
        helper.assertValueEqual(crate(helper, NEAR).getLargeItemStack(0).getAmount(), 1, "diamonds an unkeyed insert put in the empty crate");
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), 6, "diamonds in the padlocked crate after an unkeyed insert");
        helper.succeed();
    }

    /** Sand in three crates, the nearest of them full, with an empty crate before the other two. */
    private static void itemInSeveralCratesFillsTheNearestWithRoom(GameTestHelper helper) {
        int full = 64 * 32;
        BlockPos fullPos = CONTROLLER.east();
        BlockPos emptyPos = fullPos.east();
        BlockPos secondPos = emptyPos.south();
        BlockPos thirdPos = secondPos.south();

        helper.setBlock(CONTROLLER, CratesBlocks.CRATE_CONTROLLER.get());
        for (BlockPos pos : new BlockPos[]{fullPos, emptyPos, secondPos, thirdPos}) {
            helper.setBlock(pos, oakCrate());
        }
        crate(helper, fullPos).setItem(0, new LargeItemStack(new ItemStack(Items.SAND), full));
        crate(helper, secondPos).setItem(0, new LargeItemStack(new ItemStack(Items.SAND), full - 4));
        crate(helper, thirdPos).setItem(0, new LargeItemStack(new ItemStack(Items.SAND), 1));

        CrateControllerBlockEntity controller = blockEntity(helper, CONTROLLER, CrateControllerBlockEntity.class);
        controller.tick();
        CrateControllerInvWrapper network = controller.getItemStackStorageHandler();

        helper.assertTrue(walkSlots(network, new ItemStack(Items.SAND)).isEmpty(), "the network took no sand");
        helper.assertValueEqual(crate(helper, secondPos).getLargeItemStack(0).getAmount(), full - 3, "sand in the nearest crate with room");
        helper.assertTrue(crate(helper, emptyPos).areSlotsEmpty(), "sand took the empty crate while two sand crates had room");

        // A click fills the second crate's last three, then carries on to the third.
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(Items.SAND, 10));
        controller.use(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(crate(helper, secondPos).getLargeItemStack(0).getAmount(), full, "sand in the second crate after the click");
        helper.assertValueEqual(crate(helper, thirdPos).getLargeItemStack(0).getAmount(), 8, "sand in the third crate after the click");
        helper.assertTrue(crate(helper, emptyPos).areSlotsEmpty(), "the click put sand in the empty crate while a sand crate had room");

        // Only once all three are full does sand open a new pile.
        crate(helper, thirdPos).setItem(0, new LargeItemStack(new ItemStack(Items.SAND), full));
        helper.assertTrue(walkSlots(network, new ItemStack(Items.SAND)).isEmpty(), "three full sand crates stopped the network taking sand");
        helper.assertValueEqual(crate(helper, emptyPos).getLargeItemStack(0).getAmount(), 1, "sand that overflowed into the empty crate");
        helper.assertValueEqual(crate(helper, fullPos).getLargeItemStack(0).getAmount(), full, "sand in the nearest crate, full throughout");
        helper.succeed();
    }

    /** Two empty four slot crates: new items take every slot of the nearer one before the other. */
    private static void fillsAWholeCrateBeforeTheNext(GameTestHelper helper) {
        helper.setBlock(CONTROLLER, CratesBlocks.CRATE_CONTROLLER.get());
        helper.setBlock(NEAR, oakCrateQuadruple());
        helper.setBlock(FAR, oakCrateQuadruple());
        CrateControllerBlockEntity controller = blockEntity(helper, CONTROLLER, CrateControllerBlockEntity.class);
        controller.tick();
        CrateControllerInvWrapper network = controller.getItemStackStorageHandler();

        for (ItemStack stack : new ItemStack[]{new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD), new ItemStack(Items.SAND)}) {
            helper.assertTrue(walkSlots(network, stack).isEmpty(), "the network refused an item it had an empty slot for");
        }
        helper.assertTrue(crate(helper, FAR).areSlotsEmpty(), "an item went to the far crate while the near one had empty slots");

        // A click follows the same order, and the sixth item is the first to reach the far crate.
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(Items.COBBLESTONE, 10));
        controller.use(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(crate(helper, NEAR).getLargeItemStack(3).getAmount(), 10, "cobblestone in the near crate's last slot");
        helper.assertTrue(crate(helper, FAR).areSlotsEmpty(), "the click went to the far crate while the near one had an empty slot");

        helper.assertTrue(walkSlots(network, new ItemStack(Items.GRAVEL)).isEmpty(), "the network refused an item with the near crate full");
        helper.assertTrue(crate(helper, FAR).getLargeItemStack(0).getStack().is(Items.GRAVEL), "the far crate's first slot did not take the next item");
        helper.succeed();
    }

    private static void clickTopsUpThenOverflows(GameTestHelper helper) {
        int full = 64 * 32;
        CrateControllerBlockEntity controller = network(helper, full - 4);
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(Items.DIAMOND, 10));

        // The empty crate comes first in the network, so the leftovers have to go back to it.
        controller.use(player, InteractionHand.MAIN_HAND);
        helper.assertValueEqual(crate(helper, FAR).getLargeItemStack(0).getAmount(), full, "diamonds in the crate that had room for four");
        helper.assertValueEqual(crate(helper, NEAR).getLargeItemStack(0).getAmount(), 6, "diamonds that overflowed into the empty crate");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the stored diamonds stayed in the player's hand");
        helper.succeed();
    }
}
