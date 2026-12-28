package com.grim3212.assorted.chests.gametest;

import com.grim3212.assorted.chests.Constants;
import com.grim3212.assorted.lib.test.ClientChecks;
import com.grim3212.assorted.lib.core.inventory.locking.StorageUtil;
import com.grim3212.assorted.lib.platform.Services;
import com.grim3212.assorted.lib.core.storage.StorageMaterial;
import com.grim3212.assorted.chests.common.block.ChestsBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.grim3212.assorted.lib.core.inventory.IItemStorageHandler;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * What only a client can check: tooltips as Fabric builds them and menus arriving through Fabric's
 * packet path. Run with {@code ./gradlew :fabric:runClientGameTest}; it exits non-zero on a failure.
 */
public class ChestsClientGameTests implements FabricClientGameTest {

    @Override
    public void runTest(ClientGameTestContext context) {
        // Inside a world: an ItemStack cannot be made on the title screen, because an item's default
        // components are only bound once a world's registries have loaded.
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            ClientChecks.assertDrawsRight(context, Constants.MOD_ID);
            tooltipsShowStorageInfo(context);
            menusOpenOnTheClient(context, world);
            inventoryEssentialsSortsLikeVanilla(context, world);
        }
    }

    private static void tooltipsShowStorageInfo(ClientGameTestContext context) {
        context.runOnClient(client -> {
            List<String> chest = tooltipKeys(client, StorageUtil.setCodeOnStack("1234", new ItemStack(ChestsBlocks.CHESTS.get(StorageMaterial.GOLD).get())));
            check(chest.contains("assortedlib.info.combo") && chest.contains("assortedlib.info.storage_level"), "a locked chest's tooltip is " + chest);
        });
    }

    /**
     * The server opens each menu for the client's own player, and the client builds the same menu
     * from what arrives, material and all.
     */
    private static void menusOpenOnTheClient(ClientGameTestContext context, TestSingleplayerContext world) {
        List<Block> blocks = List.of(ChestsBlocks.CHESTS.get(StorageMaterial.GOLD).get(), ChestsBlocks.CHESTS.get(StorageMaterial.STONE).get());

        for (int i = 0; i < blocks.size(); i++) {
            Block block = blocks.get(i);
            int offset = i * 2;
            BlockPos pos = world.getServer().computeOnServer(server -> {
                ServerPlayer player = player(server);
                BlockPos at = player.blockPosition().offset(2, 0, offset - 4);
                player.level().setBlockAndUpdate(at, block.defaultBlockState());
                return at;
            });
            context.waitFor(client -> client.level != null && client.level.getBlockState(pos).is(block));

            Opened opened = world.getServer().computeOnServer(server -> {
                ServerPlayer player = player(server);
                ServerLevel level = player.level();
                MenuProvider provider = level.getBlockState(pos).getMenuProvider(level, pos);
                Services.PLATFORM.openMenu(player, provider);
                AbstractContainerMenu menu = player.containerMenu;
                return new Opened(menu.containerId, menu.getClass(), menu.slots.size());
            });
            context.waitFor(client -> client.player.containerMenu.containerId == opened.containerId());
            context.runOnClient(client -> {
                AbstractContainerMenu menu = client.player.containerMenu;
                String name = block.getName().getString();
        int slots = scattered().size();
                check(menu.getClass() == opened.type(), name + " opened a " + menu.getClass().getSimpleName() + " on the client, not a " + opened.type().getSimpleName());
                check(menu.slots.size() == opened.slots(), name + " has " + menu.slots.size() + " slots on the client and " + opened.slots() + " on the server");
            });

            world.getServer().runOnServer(server -> player(server).closeContainer());
            context.waitFor(client -> client.player.containerMenu == client.player.inventoryMenu);
        }
    }

    /**
     * The real Inventory Essentials, middle-clicking a chest full of out of order stacks. It sorts by
     * clicking slots, so the chest has to answer those clicks as a vanilla chest does: the same
     * stacks sorted in a vanilla chest are the answer to match.
     */
    private static void inventoryEssentialsSortsLikeVanilla(ClientGameTestContext context, TestSingleplayerContext world) {
        // Creative would make the middle click a clone.
        world.getServer().runOnServer(server -> player(server).setGameMode(GameType.SURVIVAL));

        List<String> vanilla = sortWithMiddleClick(context, world, Blocks.CHEST, 0);
        List<String> ours = sortWithMiddleClick(context, world, ChestsBlocks.CHESTS.get(StorageMaterial.GOLD).get(), 2);
        List<String> unsorted = scattered().stream().map(ChestsClientGameTests::describe).toList();

        check(!vanilla.equals(unsorted), "Inventory Essentials did not sort the vanilla chest, so there is nothing to compare with: " + vanilla);
        check(ours.equals(vanilla), "Inventory Essentials sorted a gold chest into " + ours + " and a vanilla chest into " + vanilla);
    }

    /** One stack per slot from the first slot on, empty ones included, larger stacks before smaller ones that sort ahead of them. */
    private static List<ItemStack> scattered() {
        return List.of(
            new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 5), new ItemStack(Items.DIAMOND_SWORD),
            new ItemStack(Items.OAK_PLANKS, 32), new ItemStack(Items.STONE, 64), new ItemStack(Items.TORCH),
            new ItemStack(Items.ENDER_PEARL, 16), new ItemStack(Items.IRON_INGOT, 3), ItemStack.EMPTY,
            ItemStack.EMPTY, new ItemStack(Items.DIRT, 20), ItemStack.EMPTY,
            new ItemStack(Items.REDSTONE, 40), ItemStack.EMPTY, new ItemStack(Items.OAK_PLANKS, 64),
            ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.APPLE, 7),
            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
            ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.COBBLESTONE, 10),
            ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(Items.GLASS, 2));
    }

    /** Fills the block's first slots with {@link #scattered}, middle-clicks its first slot, and returns what the server then holds there. */
    private static List<String> sortWithMiddleClick(ClientGameTestContext context, TestSingleplayerContext world, Block block, int offset) {
        String name = block.getName().getString();
        int slots = scattered().size();
        BlockPos pos = world.getServer().computeOnServer(server -> {
            ServerPlayer player = player(server);
            BlockPos at = player.blockPosition().offset(-2, 0, offset - 4);
            player.level().setBlockAndUpdate(at, block.defaultBlockState());
            IItemStorageHandler handler = handler(player.level(), at);
            List<ItemStack> stacks = scattered();
            for (int i = 0; i < slots; i++) {
                handler.insertItem(i, stacks.get(i), false);
            }
            return at;
        });
        int containerId = world.getServer().computeOnServer(server -> {
            ServerPlayer player = player(server);
            ServerLevel level = player.level();
            Services.PLATFORM.openMenu(player, level.getBlockState(pos).getMenuProvider(level, pos));
            return player.containerMenu.containerId;
        });
        context.waitFor(client -> client.player.containerMenu.containerId == containerId
                && client.gui.screen() instanceof AbstractContainerScreen<?>
                && client.player.containerMenu.getSlot(0).hasItem());
        context.waitTicks(2);

        double[] cursor = context.computeOnClient(client -> {
            AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) client.gui.screen();
            Slot slot = screen.getMenu().getSlot(0);
            double scale = client.getWindow().getGuiScale();
            return new double[]{(screenInt(screen, "leftPos") + slot.x + 8) * scale, (screenInt(screen, "topPos") + slot.y + 8) * scale};
        });
        context.getInput().setCursorPos(cursor[0], cursor[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(2);
        context.waitTicks(20);

        List<String> onClient = context.computeOnClient(client -> {
            check(client.player.containerMenu.getCarried().isEmpty(), "sorting a " + name + " left " + client.player.containerMenu.getCarried() + " on the cursor");
            List<String> seen = new ArrayList<>();
            for (int i = 0; i < slots; i++) {
                seen.add(describe(client.player.containerMenu.getSlot(i).getItem()));
            }
            return seen;
        });
        List<String> onServer = world.getServer().computeOnServer(server -> {
            IItemStorageHandler handler = handler(player(server).level(), pos);
            List<String> held = new ArrayList<>();
            for (int i = 0; i < slots; i++) {
                held.add(describe(handler.getStackInSlot(i)));
            }
            return held;
        });
        check(onClient.equals(onServer), "after sorting, a " + name + " shows " + onClient + " on the client and holds " + onServer + " on the server");

        world.getServer().runOnServer(server -> player(server).closeContainer());
        context.waitFor(client -> client.player.containerMenu == client.player.inventoryMenu);
        return onServer;
    }

    private static IItemStorageHandler handler(ServerLevel level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        return Services.INVENTORY.getItemStorageHandler(blockEntity, Direction.UP).orElseThrow();
    }

    private static String describe(ItemStack stack) {
        return stack.isEmpty() ? "-" : stack.getCount() + " " + stack.getItem();
    }

    private static int screenInt(AbstractContainerScreen<?> screen, String name) {
        try {
            Field field = AbstractContainerScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            return field.getInt(screen);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private record Opened(int containerId, Class<?> type, int slots) {
    }

    private static ServerPlayer player(MinecraftServer server) {
        return server.getPlayerList().getPlayers().getFirst();
    }

    private static List<String> tooltipKeys(Minecraft client, ItemStack stack) {
        return stack.getTooltipLines(Item.TooltipContext.of(client.level), client.player, TooltipFlag.NORMAL).stream()
                .map(line -> line.getContents() instanceof TranslatableContents translatable ? translatable.getKey() : line.getString())
                .toList();
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new AssertionError(message);
        }
    }
}
