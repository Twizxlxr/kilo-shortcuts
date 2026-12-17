package com.nevin.kiloshortcuts.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.nevin.kiloshortcuts.KiloShortcuts;
import com.nevin.kiloshortcuts.ShortcutButton;
import com.nevin.kiloshortcuts.ShortcutConfig;
import com.nevin.kiloshortcuts.format.Colors;
import com.nevin.kiloshortcuts.format.FormatScreen;
import com.nevin.kiloshortcuts.format.PartStyle;
import com.nevin.kiloshortcuts.format.TextFormat;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.ChatScreen;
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
		checkTags();
		checkParts();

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
			check(buttonCount(context) == 4, "expected four buttons");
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
			checkFormatter(context);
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

	private static void checkTags() {
		TextFormat format = new TextFormat();
		format.setText("Twizxlxr");
		checkEquals("<bold><gradient:#00FFCC:#003153>Twizxlxr</gradient></bold>", format.toTags());
		format.scrambledEdges = true;
		format.styleAt(0).styles.add(PartStyle.TextStyle.UNDERLINED);
		checkEquals("<obfuscated>Tw</obfuscated><bold><underlined><gradient:#00FFCC:#003153>Twizxlxr</gradient></underlined></bold>"
				+ "<obfuscated>Tw</obfuscated>", format.toTags());
		format.scrambledEdges = false;
		format.styleAt(0).styles.clear();
		format.styleAt(0).colors.removeLast();
		format.setText("a<b");
		checkEquals("<color:#00FFCC>a\\<b</color>", format.toTags());

		checkEquals(0x808080, Colors.gradient(List.of(0x000000, 0xFFFFFF), 0.5f));
		checkEquals(0xFF0000, Colors.gradient(List.of(0xFF0000, 0x00FF00, 0x0000FF), 0));
		checkEquals(0x00FF00, Colors.gradient(List.of(0xFF0000, 0x00FF00, 0x0000FF), 0.5f));
		checkEquals(0x0000FF, Colors.gradient(List.of(0xFF0000, 0x00FF00, 0x0000FF), 1));
		checkEquals(0x00FFCC, Colors.parseHex("00ffcc"));
		checkEquals(null, Colors.parseHex("#00ff"));
	}

	/** Different words of a message can look different. */
	private static void checkParts() {
		TextFormat format = new TextFormat();
		format.setText("hello big world");
		format.separate(new TextFormat.Range(0, 15)).colors.clear();
		format.styleAt(0).styles.clear();
		checkEquals("hello big world", format.toTags());

		format.separate(new TextFormat.Range(6, 9)).colors.add(0xFF0000);
		checkEquals("hello <color:#FF0000>big</color> world", format.toTags());
		format.separate(new TextFormat.Range(10, 15)).colors.addAll(List.of(0x00FF00, 0x0000FF));
		checkEquals("hello <color:#FF0000>big</color> <gradient:#00FF00:#0000FF>world</gradient>", format.toTags());

		// Editing a part again changes it in place, and typing keeps the styles where they were.
		format.separate(format.partAt(7)).styles.add(PartStyle.TextStyle.BOLD);
		format.setText("hello bigger world");
		checkEquals("hello <bold><color:#FF0000>bigger</color></bold> <gradient:#00FF00:#0000FF>world</gradient>", format.toTags());
		format.setText("well hello bigger world");
		checkEquals("well hello <bold><color:#FF0000>bigger</color></bold> <gradient:#00FF00:#0000FF>world</gradient>", format.toTags());
		format.setText("well hello world");
		checkEquals("well hello <gradient:#00FF00:#0000FF>world</gradient>", format.toTags());

		// Splitting a gradient gives each piece its own.
		format.separate(new TextFormat.Range(13, 14)).clear();
		checkEquals("well hello <gradient:#00FF00:#0000FF>wo</gradient>r<gradient:#00FF00:#0000FF>ld</gradient>", format.toTags());
		// One range over several parts.
		format.separate(new TextFormat.Range(0, 16)).clear();
		checkEquals("well hello world", format.toTags());
		format.setText("");
		checkEquals("", format.toTags());
	}

	private static void checkFormatter(ClientGameTestContext context) {
		openInventory(context);
		click(context, context.computeOnClient(mc -> button(mc, 3)));
		context.waitForScreen(FormatScreen.class);
		context.runOnClient(mc -> editBox(mc, 0).setValue("Twizxlxr"));
		context.waitTicks(5);
		context.takeScreenshot("formatter");

		clickText(context, "★");
		checkEquals("Twizxlxr★", context.computeOnClient(mc -> editBox(mc, 0).getValue()));

		// A space is fine in chat but not in a nickname.
		context.runOnClient(mc -> editBox(mc, 0).setValue("two words"));
		check(!context.computeOnClient(mc -> withText(mc, "Set Nick").active), "nicknames can't contain spaces");
		check(context.computeOnClient(mc -> withText(mc, "Put in Chat").active), "chat can contain spaces");
		pointAt(context, context.computeOnClient(mc -> withText(mc, "Set Nick")));
		context.waitTicks(2);
		context.takeScreenshot("formatter-hint");

		// Pick a colour with the mouse: the middle of the square is half saturation and half brightness.
		context.runOnClient(mc -> editBox(mc, 0).setValue("Twizxlxr"));
		AbstractWidget picker = context.computeOnClient(mc -> withText(mc, "Color picker"));
		pointAt(context, picker.getX() + (picker.getWidth() - 16) / 2.0, picker.getY() + picker.getHeight() / 2.0);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		int picked = Colors.parseHex(context.computeOnClient(mc -> editBox(mc, 1).getValue()));
		for (int shift : new int[]{0, 8, 16}) {
			check(Math.abs((picked >> shift & 255) - (0x408073 >> shift & 255)) <= 4, "picker gave " + Colors.toHex(picked));
		}
		context.runOnClient(mc -> editBox(mc, 1).setValue("#00FFCC"));

		clickText(context, "+");
		clickText(context, "Scrambled edges", "~A~");
		context.waitTicks(2);
		context.takeScreenshot("formatter-more");
		clickText(context, "-");
		clickText(context, "Scrambled edges", "~A~");

		clickText(context, "Put in Chat");
		context.waitForScreen(ChatScreen.class);
		context.takeScreenshot("formatter-chat");
		context.runOnClient(mc -> mc.gui.setScreen(new FormatScreen(mc)));
		context.waitTicks(2);
		clickText(context, "Set Nick");
		context.waitTicks(10);
		checkEquals("<bold><gradient:#00FFCC:#003153>Twizxlxr</gradient></bold>", TestCommands.nick);
		check(context.computeOnClient(mc -> mc.gui.screen() == null), "formatter should close after setting the nickname");

		checkMessageParts(context);

		// The layout must fit every window size, down to the smallest one the game supports.
		// Uses fake sizes, as resizing the real window can crash the graphics driver.
		context.runOnClient(mc -> {
			FormatScreen screen = new FormatScreen(mc);
			mc.gui.setScreen(screen);
			for (int[] size : new int[][]{{320, 240}, {427, 240}, {640, 360}, {960, 585}, {1920, 1080}}) {
				screen.resize(size[0], size[1]);
				List<AbstractWidget> widgets = Screens.getWidgets(screen);
				for (AbstractWidget widget : widgets) {
					String name = widget.getMessage().getString() + " at " + size[0] + "x" + size[1];
					check(widget.getX() >= 0 && widget.getY() >= 0 && widget.getRight() <= size[0]
							&& widget.getBottom() <= size[1], name + " is off screen");
					check(widget.getWidth() > 8 && widget.getHeight() > 8, name + " is too small");
					for (AbstractWidget other : widgets) {
						check(widget == other || !widget.getRectangle().overlaps(other.getRectangle()),
								name + " overlaps " + other.getMessage().getString());
					}
				}
			}
			mc.options.guiScale().set(1);
			mc.resizeGui();
		});
		context.waitTicks(5);
		context.takeScreenshot("formatter-large");
		context.runOnClient(mc -> {
			mc.gui.setScreen(null);
			mc.options.guiScale().set(2);
			mc.resizeGui();
		});
		context.waitTicks(5);
	}

	/** Styles single words of a chat message by highlighting them. */
	private static void checkMessageParts(ClientGameTestContext context) {
		context.runOnClient(mc -> mc.gui.setScreen(new FormatScreen(mc)));
		context.waitTicks(2);
		context.runOnClient(mc -> editBox(mc, 0).setValue("sell my red and fancy stuff"));
		clickText(context, "Plain");

		highlight(context, 8, 11);
		clickText(context, "+");
		context.runOnClient(mc -> editBox(mc, 1).setValue("#FF5555"));
		context.waitTicks(3);

		// Dragging over the words with the mouse, from a part with one colour to one without.
		highlight(context, 16, 21);
		AbstractWidget preset = context.computeOnClient(mc -> Screens.getWidgets(mc.gui.screen()).stream()
				.filter(w -> w.getMessage().getString().equals("Preset gradient")).skip(5).findFirst().orElseThrow());
		click(context, preset);
		context.waitTicks(3);
		clickText(context, "B");
		context.takeScreenshot("formatter-message");

		// Moving between parts shows that part's colour.
		highlight(context, 9, 9);
		checkEquals("#FF5555", context.computeOnClient(mc -> editBox(mc, 1).getValue()));
		highlight(context, 2, 2);
		checkEquals("", context.computeOnClient(mc -> editBox(mc, 1).getValue()));

		// Keep highlighting with the mouse button down across parts with different numbers of colours.
		AbstractWidget box = context.computeOnClient(mc -> editBox(mc, 0));
		pointAt(context, box.getX() + 1, box.getY() + 4);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		for (int x = 1; x < 150; x += 12) {
			pointAt(context, box.getX() + x, box.getY() + 4);
		}
		pointAt(context, box.getX() + 1, box.getY() + 4);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(3);

		clickText(context, "Put in Chat");
		context.waitForScreen(ChatScreen.class);
		checkEquals("sell my <color:#FF5555>red</color> and <bold><gradient:#FF512F:#F9D423>fancy</gradient></bold> stuff",
				context.computeOnClient(mc -> editBox(mc, 0).getValue()));
		context.runOnClient(mc -> mc.gui.setScreen(null));
		context.waitTicks(2);
	}

	private static void highlight(ClientGameTestContext context, int from, int to) {
		context.runOnClient(mc -> {
			editBox(mc, 0).moveCursorTo(from, false);
			editBox(mc, 0).moveCursorTo(to, true);
		});
		context.waitTicks(3);
	}

	private static EditBox editBox(Minecraft mc, int index) {
		return Screens.getWidgets(mc.gui.screen()).stream().filter(EditBox.class::isInstance)
				.map(EditBox.class::cast).skip(index).findFirst().orElseThrow();
	}

	private static AbstractWidget withText(Minecraft mc, String... texts) {
		return Screens.getWidgets(mc.gui.screen()).stream()
				.filter(w -> List.of(texts).contains(w.getMessage().getString())).findFirst().orElseThrow();
	}

	private static void clickText(ClientGameTestContext context, String... texts) {
		click(context, context.computeOnClient(mc -> withText(mc, texts)));
		context.waitTicks(2);
	}

	private static void checkEquals(Object expected, Object actual) {
		check(java.util.Objects.equals(expected, actual), "expected " + expected + " but got " + actual);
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
		pointAt(context, widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0);
	}

	private static void pointAt(ClientGameTestContext context, double x, double y) {
		double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		context.getInput().setCursorPos(x * scale, y * scale);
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
