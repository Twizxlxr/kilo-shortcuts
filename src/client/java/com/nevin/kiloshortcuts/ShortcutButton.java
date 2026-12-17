package com.nevin.kiloshortcuts;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A square button with an item as its icon. */
public class ShortcutButton extends Button {

	public static final int SIZE = 20;

	private final ItemStack icon;

	public ShortcutButton(ShortcutConfig.Shortcut shortcut, OnPress onPress) {
		super(0, 0, SIZE, SIZE, Component.translatable(shortcut.name), onPress, DEFAULT_NARRATION);
		this.icon = iconFor(shortcut.icon);
		setTooltip(Tooltip.create(getMessage()));
	}

	private static ItemStack iconFor(String itemId) {
		Identifier id = Identifier.tryParse(itemId);
		return new ItemStack(id == null ? Items.BARRIER
				: BuiltInRegistries.ITEM.getOptional(id).orElse(Items.BARRIER));
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		extractDefaultSprite(graphics);
		graphics.fakeItem(icon, getX() + 2, getY() + 2);
	}
}
