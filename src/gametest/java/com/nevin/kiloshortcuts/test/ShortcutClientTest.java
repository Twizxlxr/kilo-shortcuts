package com.nevin.kiloshortcuts.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.kiloshortcuts.KiloShortcuts;
import com.nevin.kiloshortcuts.ShortcutButton;
import com.nevin.kiloshortcuts.ShortcutConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;

import java.util.List;

public class ShortcutClientTest implements FabricClientGameTest {

	@Override
	public void runTest(ClientGameTestContext context) {
		checkServerMatching();

		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("give @a diamond 5");
			context.waitTicks(20);

			// Default config: hidden anywhere that isn't KiloCraft.
			openInventory(context);
			check(buttonCount(context) == 0, "buttons should be hidden in singleplayer by default");
			closeScreen(context);

			KiloShortcuts.config.servers.clear();
			openInventory(context);
			check(buttonCount(context) == 3, "expected three buttons");
			context.takeScreenshot("inventory");

			// The buttons must follow the inventory when the recipe book moves it.
			int before = context.computeOnClient(mc -> button(mc, 0).getX());
			click(context, context.computeOnClient(mc -> Screens.getWidgets(mc.gui.screen()).stream()
					.filter(ImageButton.class::isInstance).findFirst().orElseThrow()));
			context.waitTicks(5);
			context.takeScreenshot("inventory-recipe-book");
			int after = context.computeOnClient(mc -> button(mc, 0).getX());
			check(before != after, "buttons did not follow the inventory");
			closeScreen(context);

			clickShortcut(context, 0, ContainerScreen.class);
			clickShortcut(context, 2, CraftingScreen.class);

			checkLooseItemsBlockButtons(context, world);
			clickShortcut(context, 1, AnvilScreen.class);

			checkNothingMoves(context, world);
			toggleRecipeBook(context);
			checkNothingMoves(context, world);
			checkTakingFromEnderChest(context, world);
			context.takeScreenshot("finished");
		}
	}

	/** Buttons must do nothing, and lose nothing, with an item on the cursor or in the 2x2 grid. */
	private static void checkLooseItemsBlockButtons(ClientGameTestContext context, TestSingleplayerContext world) {
		openInventory(context);
		for (int gridSlot : new int[]{-1, 1}) {
			context.runOnClient(mc -> {
				if (gridSlot == -1) {
					mc.gameMode.handleContainerInput(0, 36, 0, ContainerInput.PICKUP, mc.player);
				} else {
					mc.gameMode.handleContainerInput(0, gridSlot, 0, ContainerInput.PICKUP, mc.player);
				}
			});
			context.waitTicks(5);
			click(context, context.computeOnClient(mc -> button(mc, 1)));
			context.waitTicks(5);
			context.takeScreenshot("greyed-out");
			check(context.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen), "button should be greyed out");
		}
		closeScreen(context);
		check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
				.getInventory().countItem(Items.DIAMOND)) == 5, "lost the loose item");
	}

	/** With every slot full, no button may move or drop anything. */
	private static void checkNothingMoves(ClientGameTestContext context, TestSingleplayerContext world) {
		for (int slot = 0; slot < 36; slot++) {
			String name = slot < 9 ? "hotbar." + slot : "inventory." + (slot - 9);
			String item = slot == 9 ? "water_bucket" : "stick " + (slot + 1);
			world.getServer().runCommand("item replace entity @a " + name + " with " + item);
		}
		context.waitTicks(5);
		List<String> before = serverInventory(world);

		List<Class<? extends Screen>> screens = List.of(ContainerScreen.class, AnvilScreen.class, CraftingScreen.class);
		for (int index = 0; index < screens.size(); index++) {
			for (boolean slowRelease : new boolean[]{false, true}) {
				openInventory(context);
				if (slowRelease) {
					int i = index;
					pointAt(context, context.computeOnClient(mc -> button(mc, i)));
					context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
					context.waitForScreen(screens.get(index));
					context.waitTicks(3);
					context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
				} else {
					int i = index;
					click(context, context.computeOnClient(mc -> button(mc, i)));
					context.waitForScreen(screens.get(index));
				}
				context.waitTicks(5);
				closeScreen(context);
				List<String> after = serverInventory(world);
				check(before.equals(after), "button " + index + " changed the inventory:\n" + before + "\n" + after);
			}
		}

		// Right-clicking a button does nothing, and must not count as clicking outside the inventory.
		openInventory(context);
		pointAt(context, context.computeOnClient(mc -> button(mc, 0)));
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		context.waitTicks(5);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen), "right click closed the inventory");
		closeScreen(context);
		check(before.equals(serverInventory(world)), "right click changed the inventory");
	}

	/** Takes an axe out of the ender chest and makes sure the server agrees it was taken. */
	private static void checkTakingFromEnderChest(ClientGameTestContext context, TestSingleplayerContext world) {
		world.getServer().runCommand("clear @a");
		for (int attempt = 0; attempt < 20; attempt++) {
			world.getServer().runCommand("clear @a");
			world.getServer().runCommand("item replace entity @a enderchest.0 with diamond_axe");
			context.waitTicks(3 + attempt % 3);
			openInventory(context);
			click(context, context.computeOnClient(mc -> button(mc, 0)));
			context.waitForScreen(ContainerScreen.class);
			context.waitTicks(3);
			int clientMenu = context.computeOnClient(mc -> mc.player.containerMenu.containerId);
			int serverMenu = world.getServer().computeOnServer(server ->
					server.getPlayerList().getPlayers().getFirst().containerMenu.containerId);
			check(clientMenu == serverMenu, "attempt " + attempt + ": client has menu " + clientMenu
					+ " open but the server has " + serverMenu);
			context.runOnClient(mc -> mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, 0, 0,
					ContainerInput.QUICK_MOVE, mc.player));
			context.waitTicks(3);
			closeScreen(context);
			check(world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
					.getInventory().countItem(Items.DIAMOND_AXE)) == 1, "the server does not think the axe was taken");
		}
	}

	private static List<String> serverInventory(TestSingleplayerContext world) {
		return world.getServer().computeOnServer(server -> server.getPlayerList().getPlayers().getFirst()
				.getInventory().getNonEquipmentItems().stream().map(Object::toString).toList());
	}

	/** Moves the inventory, which changes the slot in the middle of the screen. */
	private static void toggleRecipeBook(ClientGameTestContext context) {
		openInventory(context);
		int before = context.computeOnClient(mc -> button(mc, 0).getX());
		click(context, context.computeOnClient(mc -> Screens.getWidgets(mc.gui.screen()).stream()
				.filter(ImageButton.class::isInstance).findFirst().orElseThrow()));
		context.waitTicks(5);
		check(before != context.computeOnClient(mc -> button(mc, 0).getX()), "recipe book did not toggle");
		closeScreen(context);
	}

	private static void checkServerMatching() {
		ShortcutConfig config = new ShortcutConfig();
		check(config.isEnabledOn("50kilo.org"), "50kilo.org");
		check(config.isEnabledOn("Play.KiloCraft.org:25565"), "subdomain and port");
		check(!config.isEnabledOn("notkilocraft.org"), "lookalike domain");
		check(!config.isEnabledOn(null), "singleplayer");
	}

	private static void clickShortcut(ClientGameTestContext context, int index, Class<? extends Screen> expected) {
		openInventory(context);
		click(context, context.computeOnClient(mc -> button(mc, index)));
		context.waitForScreen(expected);
		closeScreen(context);
	}

	private static void openInventory(ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keyInventory);
		context.waitForScreen(InventoryScreen.class);
		context.waitTicks(3);
	}

	private static void closeScreen(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.player.closeContainer());
		context.waitForScreen(null);
		context.waitTicks(3);
	}

	private static void click(ClientGameTestContext context, AbstractWidget widget) {
		pointAt(context, widget);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void pointAt(ClientGameTestContext context, AbstractWidget widget) {
		double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		context.getInput().setCursorPos((widget.getX() + widget.getWidth() / 2.0) * scale,
				(widget.getY() + widget.getHeight() / 2.0) * scale);
		context.waitTick();
	}

	private static int buttonCount(ClientGameTestContext context) {
		return context.computeOnClient(mc -> buttons(mc).size());
	}

	private static AbstractWidget button(Minecraft mc, int index) {
		return buttons(mc).get(index);
	}

	private static List<AbstractWidget> buttons(Minecraft mc) {
		return Screens.getWidgets(mc.gui.screen()).stream().filter(ShortcutButton.class::isInstance).toList();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
