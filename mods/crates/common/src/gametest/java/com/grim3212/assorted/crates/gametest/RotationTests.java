package com.grim3212.assorted.crates.gametest;

import com.grim3212.assorted.crates.common.block.CrateBlock;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import com.grim3212.assorted.crates.common.inventory.crates.CrateSidedInv;
import com.grim3212.assorted.lib.test.TestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.grim3212.assorted.crates.gametest.CratesTestSupport.BLOCK;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.blockEntity;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.oakCrateQuadruple;

/** Floor and ceiling crates turned to face whoever reads them. */
final class RotationTests {

    private RotationTests() {
    }

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("turned_crate_takes_clicks_where_its_slots_are", RotationTests::turnedCrateTakesClicksWhereItsSlotsAre);
        out.accept("rotating_a_crate_turns_the_right_property", RotationTests::rotatingACrateTurnsTheRightProperty);
    }

    private static void turnedCrateTakesClicksWhereItsSlotsAre(GameTestHelper helper) {
        ServerPlayer player = TestSupport.survivalPlayer(helper);

        // Unturned, a floor crate reads from the south looking north and a ceiling crate the other way up.
        assertSlot(helper, player, Direction.UP, Direction.NORTH, 0.25D, 0.25D, 0);
        assertSlot(helper, player, Direction.UP, Direction.NORTH, 0.75D, 0.75D, 3);
        assertSlot(helper, player, Direction.DOWN, Direction.NORTH, 0.25D, 0.75D, 0);
        assertSlot(helper, player, Direction.DOWN, Direction.NORTH, 0.75D, 0.25D, 3);

        // Placed facing east, the top of the face is the east edge.
        assertSlot(helper, player, Direction.UP, Direction.EAST, 0.75D, 0.25D, 0);
        assertSlot(helper, player, Direction.UP, Direction.EAST, 0.75D, 0.75D, 1);
        assertSlot(helper, player, Direction.UP, Direction.EAST, 0.25D, 0.25D, 2);
        assertSlot(helper, player, Direction.DOWN, Direction.EAST, 0.25D, 0.25D, 0);
        assertSlot(helper, player, Direction.DOWN, Direction.EAST, 0.25D, 0.75D, 1);

        assertSlot(helper, player, Direction.UP, Direction.SOUTH, 0.75D, 0.75D, 0);
        assertSlot(helper, player, Direction.UP, Direction.WEST, 0.25D, 0.75D, 0);
        helper.succeed();
    }

    /** Clicks a floor or ceiling crate at a spot on its face and checks which slot took the item. */
    private static void assertSlot(GameTestHelper helper, ServerPlayer player, Direction facing, Direction rotation, double x, double z, int expected) {
        helper.setBlock(BLOCK, oakCrateQuadruple().defaultBlockState().setValue(CrateBlock.FACING, facing).setValue(CrateBlock.ROTATION, rotation));
        CrateBlockEntity crate = blockEntity(helper, BLOCK, CrateBlockEntity.class);
        CrateSidedInv inventory = crate.getItemStackStorageHandler();

        BlockPos pos = helper.absolutePos(BLOCK);
        Vec3 spot = new Vec3(pos.getX() + x, pos.getY() + (facing == Direction.UP ? 1.0D : 0.0D), pos.getZ() + z);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        crate.use(player, InteractionHand.MAIN_HAND, new BlockHitResult(spot, facing, pos, false));

        String what = "a crate facing " + facing + " turned " + rotation + " clicked at " + x + ", " + z;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            helper.assertValueEqual(inventory.getLargeItemStack(slot).getAmount(), slot == expected ? 1 : 0, "diamonds in slot " + slot + " of " + what);
        }

        // Emptied so replacing the block for the next case drops nothing.
        inventory.removeItem(expected, 1);
    }

    private static void rotatingACrateTurnsTheRightProperty(GameTestHelper helper) {
        BlockState floor = oakCrateQuadruple().defaultBlockState().setValue(CrateBlock.FACING, Direction.UP);
        BlockState turnedFloor = floor.rotate(Rotation.CLOCKWISE_90);
        helper.assertValueEqual(turnedFloor.getValue(CrateBlock.FACING), Direction.UP, "a turned floor crate's facing");
        helper.assertValueEqual(turnedFloor.getValue(CrateBlock.ROTATION), Direction.EAST, "a floor crate's rotation after a quarter turn");

        BlockState wall = oakCrateQuadruple().defaultBlockState();
        BlockState turnedWall = wall.rotate(Rotation.CLOCKWISE_90);
        helper.assertValueEqual(turnedWall.getValue(CrateBlock.FACING), Direction.EAST, "a wall crate's facing after a quarter turn");
        helper.assertValueEqual(turnedWall.getValue(CrateBlock.ROTATION), Direction.NORTH, "a turned wall crate's rotation");
        helper.succeed();
    }
}
