package com.nevin.kiloshortcuts;

import com.nevin.kiloshortcuts.mixin.AbstractContainerScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public class KiloShortcuts implements ClientModInitializer {

	public static final Logger LOGGER = LoggerFactory.getLogger("kiloshortcuts");
	private static final int GAP = 2;

	public static ShortcutConfig config;

	@Override
	public void onInitializeClient() {
		config = ShortcutConfig.load();

		ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
			if (screen instanceof InventoryScreen inventory && isEnabled(minecraft)) {
				addButtons(minecraft, inventory);
			}
		});
	}

	private static boolean isEnabled(Minecraft minecraft) {
		ServerData server = minecraft.getCurrentServer();
		return config.isEnabledOn(server == null ? null : server.ip);
	}

	private static void addButtons(Minecraft minecraft, InventoryScreen screen) {
		List<ShortcutButton> buttons = new ArrayList<>();
		for (ShortcutConfig.Shortcut shortcut : config.buttons) {
			buttons.add(new ShortcutButton(shortcut, button -> run(minecraft, shortcut)));
		}
		Screens.getWidgets(screen).addAll(buttons);

		layout(screen, buttons);
		// The inventory slides sideways when the recipe book opens, so follow it.
		ScreenEvents.beforeExtract(screen).register((s, graphics) -> layout(screen, buttons));
		// Don't let the inventory handle clicks on our buttons. It would see a click outside its panel and,
		// since closing it recentres the cursor, throw the item in whichever slot is mid-screen.
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
			for (ShortcutButton button : buttons) {
				if (button.isMouseOver(event.x(), event.y())) {
					button.mouseClicked(event, false);
					return false;
				}
			}
			return true;
		});
	}

	/** Lines the buttons up along the top edge of the inventory. */
	private static void layout(InventoryScreen screen, List<ShortcutButton> buttons) {
		AbstractContainerScreenAccessor position = (AbstractContainerScreenAccessor) screen;
		int x = position.kiloshortcuts$getLeftPos();
		int y = position.kiloshortcuts$getTopPos() - ShortcutButton.SIZE - GAP;
		for (ShortcutButton button : buttons) {
			button.setPosition(x, y);
			x += ShortcutButton.SIZE + GAP;
		}
	}

	private static void run(Minecraft minecraft, ShortcutConfig.Shortcut shortcut) {
		if (minecraft.player == null) {
			return;
		}
		// Close the inventory first so the server returns any item on the cursor or in the 2x2 grid.
		minecraft.player.closeContainer();
		ClientPacketListener connection = minecraft.player.connection;
		connection.sendCommand(pickCommand(connection, shortcut.commands));
	}

	/** Returns the first command the server has told us about, or the first one listed if none match. */
	private static String pickCommand(ClientPacketListener connection, List<String> commands) {
		for (String command : commands) {
			if (!connection.commandSuggestions().parse(command, connection.getSuggestionsProvider()).parseResults()
					.getContext().getNodes().isEmpty()) {
				return command;
			}
		}
		return commands.getFirst();
	}
}
