package com.grim3212.assorted.bags.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.grim3212.assorted.bags.common.inventory.bag.BagSlot;
import com.grim3212.assorted.bags.common.inventory.enderbag.EnderBagSlot;
import com.grim3212.assorted.lib.core.inventory.locking.StorageUtil;
import com.grim3212.assorted.lib.core.storage.ender.EnderSavedData;
import com.grim3212.assorted.lib.util.NBTHelper;
import com.grim3212.assorted.bags.common.crafting.BagColoringRecipe;
import com.grim3212.assorted.bags.common.inventory.bag.BagItemHandler;
import com.grim3212.assorted.bags.common.inventory.enderbag.EnderBagContainer;
import com.grim3212.assorted.bags.common.item.BagItem;
import com.grim3212.assorted.bags.common.item.BagsItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.grim3212.assorted.lib.test.TestSupport.*;
import static com.grim3212.assorted.bags.gametest.BagsTestSupport.*;

/**
 * Bags and the ender bag: dye, contents across save/load, and the player's ender chest.
 */
final class BagTests {

    private BagTests() {
    }

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("bag_dyes_and_reads_back_colour", BagTests::bagDyesAndReadsBackColour);
        out.accept("bag_holds_items_across_save_load", BagTests::bagHoldsItemsAcrossSaveLoad);
        out.accept("ender_bag_opens_the_players_ender_chest", BagTests::enderBagOpensThePlayersEnderChest);
        out.accept("ender_bag_follows_its_lock", BagTests::enderBagFollowsItsLock);
        out.accept("inventory_essentials_sorts_its_slots", BagTests::inventoryEssentialsSortsItsSlots);
    }

    /**
     * A dye on each side of the bag paints both halves. Which half a dye lands on is decided by its
     * column relative to the bag's, and the colours are read back off the stack's CUSTOM_DATA -
     * bags lost their free form stack NBT in the port.
     */
    private static void bagDyesAndReadsBackColour(GameTestHelper helper) {
        ItemStack bag = new ItemStack(BagsItems.BAG.get());
        ItemStack red = new ItemStack(DyeItem.byColor(DyeColor.RED));
        ItemStack blue = new ItemStack(DyeItem.byColor(DyeColor.BLUE));

        CraftingInput input = CraftingInput.of(3, 1, List.of(red, bag, blue));
        BagColoringRecipe recipe = new BagColoringRecipe(CraftingBookCategory.MISC);
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "dye + bag + dye was not a bag colouring recipe");

        ItemStack dyed = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertValueEqual(NBTHelper.getInt(dyed, BagItem.TAG_SECONDARY_COLOR, -1), DyeColor.RED.getId(), "secondary colour from the dye left of the bag");
        helper.assertValueEqual(NBTHelper.getInt(dyed, BagItem.TAG_PRIMARY_COLOR, -1), DyeColor.BLUE.getId(), "primary colour from the dye right of the bag");

        // The name is derived from the primary colour, per stack.
        Component name = BagsItems.BAG.get().getName(dyed);
        helper.assertTrue(name.getContents() instanceof TranslatableContents contents && contents.getKey().endsWith("_blue"),
                "a dyed bag did not take its name from the primary colour");

        helper.assertValueEqual(NBTHelper.getInt(bag, BagItem.TAG_PRIMARY_COLOR, -1), -1, "an undyed bag carried a colour");
        helper.succeed();
    }

    /**
     * A bag holds items and keeps them across a save/load. Its contents are a
     * {@code DataComponents.CONTAINER} component now rather than free form stack NBT, so the round
     * trip goes through {@code ItemStack.CODEC} - the same path the stack takes to disk.
     */
    private static void bagHoldsItemsAcrossSaveLoad(GameTestHelper helper) {
        ItemStack bag = new ItemStack(BagsItems.BAG.get());

        // Exactly what BagItem#getStorageHandler builds for the stack.
        BagItemHandler handler = new BagItemHandler(bag, null);
        handler.load();
        helper.assertValueEqual(handler.getSlots(), 28, "a plain bag's slot count, lock slot included");

        int last = handler.getSlots() - 1;
        handler.setStackInSlot(1, new ItemStack(Items.DIAMOND, 5));
        handler.setStackInSlot(last, new ItemStack(Items.EMERALD, 2));

        ItemStack reloaded = saveAndLoad(helper, bag);
        helper.assertTrue(reloaded.is(BagsItems.BAG.get()), "a saved bag did not load back as a bag");

        BagItemHandler after = new BagItemHandler(reloaded, null);
        after.load();
        helper.assertTrue(after.getStackInSlot(1).is(Items.DIAMOND), "the bag lost its first item across a save/load");
        helper.assertValueEqual(after.getStackInSlot(1).getCount(), 5, "the bag's first stack size across a save/load");
        helper.assertTrue(after.getStackInSlot(last).is(Items.EMERALD), "the bag lost its last item across a save/load");
        helper.assertTrue(after.getStackInSlot(0).isEmpty(), "an unlocked bag came back with something in its lock slot");
        helper.succeed();
    }

    /**
     * An ender bag with no code on it opens the player's own vanilla ender chest, rather than one
     * of the mod's code keyed shared inventories. Checked on the container the menu resolves to,
     * which is the decision; the screen on top of it is a manual check.
     */
    private static void enderBagOpensThePlayersEnderChest(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(BagsItems.ENDER_BAG.get()));
        helper.assertFalse(StorageUtil.hasCode(player.getMainHandItem()), "a fresh ender bag already carried a code");

        PlayerEnderChestContainer ownChest = player.getEnderChestInventory();
        ownChest.setItem(0, new ItemStack(Items.DIAMOND, 3));

        EnderBagContainer menu = new EnderBagContainer(1, helper.getLevel(), player.blockPosition(), player.getInventory(), player);
        whenTestEnds(helper, () -> menu.removed(player));

        // One padlock slot, the 27 chest slots, then the player's own 36.
        helper.assertValueEqual(menu.slots.size(), 1 + 27 + 36, "the ender bag menu's slot count");
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.DIAMOND), "the ender bag did not show what was in the player's ender chest");
        helper.assertValueEqual(menu.getSlot(1).getItem().getCount(), 3, "the stack the ender bag showed from the player's ender chest");
        helper.succeed();
    }

    /**
     * Putting a lock in an open ender bag shows that code's shared inventory, and taking it out shows
     * the player's own ender chest again, without reopening the bag. Every chest slot shares one
     * container, which sorting mods need.
     */
    private static void enderBagFollowsItsLock(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, new ItemStack(BagsItems.ENDER_BAG.get()));
        player.getEnderChestInventory().setItem(0, new ItemStack(Items.DIAMOND, 3));
        EnderSavedData.get(helper.getLevel()).getInventory("ender_bag_follows_its_lock").setStackInSlot(0, new ItemStack(Items.EMERALD, 5));

        EnderBagContainer menu = new EnderBagContainer(1, helper.getLevel(), player.blockPosition(), player.getInventory(), player);
        whenTestEnds(helper, () -> menu.removed(player));
        helper.assertTrue(menu.getSlot(1).container == menu.getSlot(27).container, "two ender bag slots have different containers");
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.DIAMOND), "an unlocked ender bag did not show the player's ender chest");

        // Set straight in the slot, which skips the lock item check; only the code picks the inventory.
        menu.getSlot(0).set(StorageUtil.setCodeOnStack("ender_bag_follows_its_lock", new ItemStack(Items.STICK)));
        menu.broadcastChanges();
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.EMERALD), "a lock put in the open ender bag did not switch it to the code's inventory");

        menu.getSlot(0).set(ItemStack.EMPTY);
        menu.broadcastChanges();
        helper.assertTrue(menu.getSlot(1).getItem().is(Items.DIAMOND), "taking the lock out did not switch back to the player's ender chest");
        helper.succeed();
    }

    /**
     * Inventory Essentials only sorts slots whose class is exactly vanilla's, or one a mod names in
     * {@code inventoryessentials/extensions/*.json}. Bags and ender bags have slot classes of their own.
     * It matches by class name, so a renamed or moved slot class would quietly stop being sorted.
     */
    private static void inventoryEssentialsSortsItsSlots(GameTestHelper helper) {
        String path = "inventoryessentials/extensions/assortedbags.json";
        Set<String> named = new HashSet<>();
        try (InputStream in = BagSlot.class.getClassLoader().getResourceAsStream(path)) {
            helper.assertTrue(in != null, path + " is not in the mod");
            JsonElement root = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (JsonElement entry : root.getAsJsonObject().getAsJsonObject("sorting").getAsJsonArray("sortableSlots")) {
                named.add(entry.getAsJsonObject().get("slotClass").getAsString());
            }
        } catch (IOException e) {
            throw new IllegalStateException("could not read " + path, e);
        }

        helper.assertTrue(named.contains(BagSlot.class.getName()), "bag slots are not named as sortable");
        helper.assertTrue(named.contains(EnderBagSlot.class.getName()), "ender bag slots are not named as sortable");
        for (String name : named) {
            try {
                helper.assertTrue(Slot.class.isAssignableFrom(Class.forName(name)), name + " is not a slot");
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException(name + " is named as sortable but does not exist", e);
            }
        }

        helper.succeed();
    }
}
