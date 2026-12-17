package com.nevin.kiloshortcuts;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Settings stored in config/kiloshortcuts.json. */
public class ShortcutConfig {

	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("kiloshortcuts.json");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** Servers the buttons appear on, subdomains included. Empty means everywhere. */
	public List<String> servers = new ArrayList<>(List.of("50kilo.org", "kilocraft.org"));

	public List<Shortcut> buttons = new ArrayList<>(List.of(
			new Shortcut("kiloshortcuts.button.ender_chest", "minecraft:ender_chest", "ec", "enderchest"),
			new Shortcut("kiloshortcuts.button.anvil", "minecraft:anvil", "anvil"),
			new Shortcut("kiloshortcuts.button.crafting_table", "minecraft:crafting_table", "craft", "workbench")));

	public static class Shortcut {
		/** Tooltip: plain text or a translation key. */
		public String name;
		/** Item id drawn on the button. */
		public String icon;
		/** Commands without the slash. The first one the server knows is used. */
		public List<String> commands;

		public Shortcut() {
		}

		public Shortcut(String name, String icon, String... commands) {
			this.name = name;
			this.icon = icon;
			this.commands = new ArrayList<>(List.of(commands));
		}

		private boolean isValid() {
			return name != null && icon != null && commands != null && !commands.isEmpty()
					&& commands.stream().noneMatch(c -> c == null || c.isBlank());
		}
	}

	/** @param address the server address, or null in singleplayer */
	public boolean isEnabledOn(String address) {
		if (servers.isEmpty()) {
			return true;
		}
		if (address == null) {
			return false;
		}
		String host = address.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
		return servers.stream()
				.map(s -> s.toLowerCase(Locale.ROOT))
				.anyMatch(s -> host.equals(s) || host.endsWith("." + s));
	}

	public static ShortcutConfig load() {
		if (!Files.exists(PATH)) {
			ShortcutConfig fresh = new ShortcutConfig();
			fresh.save();
			return fresh;
		}
		try {
			ShortcutConfig loaded = GSON.fromJson(Files.readString(PATH), ShortcutConfig.class);
			if (loaded != null && loaded.servers != null && loaded.buttons != null) {
				loaded.servers.removeIf(s -> s == null || s.isBlank());
				loaded.buttons.removeIf(b -> b == null || !b.isValid());
				return loaded;
			}
			KiloShortcuts.LOGGER.warn("{} is incomplete, using defaults", PATH);
		} catch (Exception e) {
			// Leave the file alone so a typo doesn't wipe someone's edits.
			KiloShortcuts.LOGGER.warn("Could not read {}, using defaults", PATH, e);
		}
		return new ShortcutConfig();
	}

	private void save() {
		try {
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(this));
		} catch (IOException e) {
			KiloShortcuts.LOGGER.warn("Could not save {}", PATH, e);
		}
	}
}
