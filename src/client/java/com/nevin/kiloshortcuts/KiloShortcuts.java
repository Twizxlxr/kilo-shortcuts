package com.nevin.kiloshortcuts;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.kiloshortcuts.format.FormatScreen;
import com.nevin.kiloshortcuts.mixin.AbstractContainerScreenAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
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

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("kiloshortcuts", "keys"));
		KeyMapping openFormatter = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.kiloshortcuts.formatter",
				InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			while (openFormatter.consumeClick()) {
				if (minecraft.player != null && minecraft.gui.screen() == null) {
					minecraft.gui.setScreen(new FormatScreen(minecraft));
				}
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
			buttons.add(new ShortcutButton(shortcut.name, shortcut.icon, button -> run(minecraft, shortcut)));
		}
		buttons.add(new ShortcutButton("kiloshortcuts.button.formatter", "minecraft:name_tag", button -> {
			minecraft.player.closeContainer();
			minecraft.gui.setScreen(new FormatScreen(minecraft));
		}));
		Screens.getWidgets(screen).addAll(buttons);

		layout(screen, buttons);
		// The inventory slides sideways when the recipe book opens, so follow it.
		ScreenEvents.beforeExtract(screen).register((s, graphics) -> layout(screen, buttons));
		// Don't let the inventory handle clicks on our buttons. It would see a click outside its panel and,
		// since closing it recentres the cursor, throw the item in whichever slot is mid-screen.
		ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
			for (ShortcutButton button : buttons) {
				if (button.contains(event.x(), event.y())) {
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
		boolean ready = !hasLooseItems(screen.getMenu());
		for (ShortcutButton button : buttons) {
			button.setPosition(x, y);
			button.setReady(ready);
			x += ShortcutButton.SIZE + GAP;
		}
	}

	/** Items on the cursor or in the 2x2 grid would be left behind, as the server isn't told the inventory closed. */
	private static boolean hasLooseItems(InventoryMenu menu) {
		return !menu.getCarried().isEmpty() || menu.getInputGridSlots().stream().anyMatch(Slot::hasItem);
	}

	private static void run(Minecraft minecraft, ShortcutConfig.Shortcut shortcut) {
		if (minecraft.player == null) {
			return;
		}
		// Only close our side. A close packet would race the command: 26.4 servers queue the two separately
		// and can handle the close last, shutting the menu the command just opened and leaving ghost items.
		minecraft.player.clientSideCloseContainer();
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
