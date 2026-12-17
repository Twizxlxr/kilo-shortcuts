package com.nevin.kiloshortcuts.test;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuConstructor;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

/** Stand-ins for the server's perk commands. */
public class TestCommands implements ModInitializer {

	/** What the last "/nick set" received. */
	static volatile String nick = "";

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> {
			dispatcher.register(menu("ec", (id, inventory, player) ->
					ChestMenu.threeRows(id, inventory, player.getEnderChestInventory())));
			dispatcher.register(menu("anvil", (id, inventory, player) -> new AnvilMenu(id, inventory)));
			dispatcher.register(Commands.literal("nick").then(Commands.literal("set")
					.then(Commands.argument("name", StringArgument.greedyString()).executes(c -> {
						nick = StringArgument.getString(c, "name");
						return 1;
					}))));
			// Deliberately not "craft", to check that the second name gets used.
			dispatcher.register(menu("workbench", (id, inventory, player) -> new CraftingMenu(id, inventory)));
		});
	}

	private static LiteralArgumentBuilder<CommandSourceStack> menu(String name, MenuConstructor menu) {
		return Commands.literal(name).executes(context -> {
			context.getSource().getPlayerOrException()
					.openMenu(new SimpleMenuProvider(menu, Component.literal(name)));
			return 1;
		});
	}
}
