package com.grim3212.assorted.crates.gametest;

import com.grim3212.assorted.crates.api.LargeItemStack;
import com.grim3212.assorted.crates.common.block.CrateBlock;
import com.grim3212.assorted.crates.common.block.blockentity.CrateBlockEntity;
import com.grim3212.assorted.crates.common.item.CratesItems;
import com.grim3212.assorted.lib.core.inventory.locking.StorageUtil;
import com.grim3212.assorted.lib.test.TestSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.grim3212.assorted.crates.gametest.CratesTestSupport.BLOCK;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.CODE;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.blockEntity;
import static com.grim3212.assorted.crates.gametest.CratesTestSupport.oakCrate;

/** The clicks the site lists for a crate's face: right click puts in, left click takes one, and sneaking takes a stack. */
final class ClickTests {

    private ClickTests() {
    }

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("crate_clicks_put_in_and_take_out", ClickTests::crateClicksPutInAndTakeOut);
        out.accept("upgrade_click_fits_an_empty_crate", ClickTests::upgradeClickFitsAnEmptyCrate);
        out.accept("locked_crate_refuses_a_strangers_upgrade", ClickTests::lockedCrateRefusesAStrangersUpgrade);
        out.accept("filled_crate_is_never_broken_instantly", ClickTests::filledCrateIsNeverBrokenInstantly);
    }

    private static void crateClicksPutInAndTakeOut(GameTestHelper helper) {
        helper.setBlock(BLOCK, oakCrate());
        CrateBlockEntity crate = blockEntity(helper, BLOCK, CrateBlockEntity.class);
        // A crate faces north until placed by a player.
        BlockHitResult front = TestSupport.hitSide(helper.absolutePos(BLOCK), Direction.NORTH);
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(Items.DIAMOND, 10));

        crate.use(player, InteractionHand.MAIN_HAND, front);
        helper.assertValueEqual(crate.getItemStackStorageHandler().getLargeItemStack(0).getAmount(), 10, "diamonds in the crate after a right click");

        crate.attack(player, front);
        helper.assertValueEqual(TestSupport.countInInventory(player, Items.DIAMOND), 1, "diamonds a left click took back");

        player.setShiftKeyDown(true);
        crate.attack(player, front);
        helper.assertValueEqual(TestSupport.countInInventory(player, Items.DIAMOND), 10, "diamonds held after a sneaking left click took the rest");
        helper.succeed();
    }

    private static void upgradeClickFitsAnEmptyCrate(GameTestHelper helper) {
        helper.setBlock(BLOCK, oakCrate());
        CrateBlockEntity crate = blockEntity(helper, BLOCK, CrateBlockEntity.class);
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(CratesItems.VOID_UPGRADE.get()));

        TestSupport.rightClick(player, helper.getLevel(), player.getMainHandItem(), helper.absolutePos(BLOCK));
        helper.assertTrue(crate.getItemStackStorageHandler().hasVoidUpgrade(), "a right click did not fit the upgrade to an empty crate");
        helper.assertTrue(crate.getItemStackStorageHandler().areSlotsEmpty(), "the upgrade went in as the crate's contents");
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the fitted upgrade stayed in the player's hand");
        helper.succeed();
    }

    private static void lockedCrateRefusesAStrangersUpgrade(GameTestHelper helper) {
        helper.setBlock(BLOCK, oakCrate());
        CrateBlockEntity crate = blockEntity(helper, BLOCK, CrateBlockEntity.class);
        // Any coded stack locks a crate; the padlock itself is Assorted Locks' item, not this mod's.
        crate.getItemStackStorageHandler().setLockStack(StorageUtil.setCodeOnStack(CODE, new ItemStack(Items.STICK)));
        helper.assertTrue(crate.isLocked(), "the crate did not lock, so the key check is not under test");
        ServerPlayer player = TestSupport.survivalPlayer(helper, new ItemStack(CratesItems.GLOW_UPGRADE.get()));

        TestSupport.rightClick(player, helper.getLevel(), player.getMainHandItem(), helper.absolutePos(BLOCK));
        helper.assertFalse(crate.getItemStackStorageHandler().hasGlowUpgrade(), "a player without the key fitted an upgrade to a locked crate");
        helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "upgrades left in the hand of a player the lock turned away");
        helper.succeed();
    }

    private static void filledCrateIsNeverBrokenInstantly(GameTestHelper helper) {
        // Facing up, so a player looking straight down from above is at the front.
        helper.setBlock(BLOCK, oakCrate().defaultBlockState().setValue(CrateBlock.FACING, Direction.UP));
        CrateBlockEntity crate = blockEntity(helper, BLOCK, CrateBlockEntity.class);
        BlockPos pos = helper.absolutePos(BLOCK);
        BlockState front = helper.getLevel().getBlockState(pos);

        // Never joins the level, so the slot syncs below have nobody to reach.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getAttribute(Attributes.BLOCK_BREAK_SPEED).setBaseValue(1000.0D);
        TestSupport.hover(helper, player, Vec3.atCenterOf(BLOCK).add(0.0D, 2.0D, 0.0D), 90.0F);

        helper.assertTrue(front.getDestroyProgress(player, helper.getLevel(), pos) >= 1.0F, "the test player cannot break an empty crate in one hit, so the cap is not under test");

        crate.getItemStackStorageHandler().setItem(0, new LargeItemStack(new ItemStack(Items.DIAMOND), 3));
        helper.assertValueEqual(front.getDestroyProgress(player, helper.getLevel(), pos), CrateBlock.MAX_FILLED_DESTROY_PROGRESS, "break progress per tick on the front of a crate holding items");

        // The same look now lands on the crate's side.
        BlockState side = front.setValue(CrateBlock.FACING, Direction.NORTH);
        helper.assertTrue(side.getDestroyProgress(player, helper.getLevel(), pos) >= 1.0F, "a crate holding items was slowed from a side that takes nothing out");
        helper.succeed();
    }
}
