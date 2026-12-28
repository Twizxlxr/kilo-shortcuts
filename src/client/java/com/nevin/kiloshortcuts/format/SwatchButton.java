package com.nevin.kiloshortcuts.format;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** A button showing a colour or gradient. */
class SwatchButton extends Button implements Hinted {

	private final Supplier<List<Integer>> colors;
	private final BooleanSupplier selected;

	SwatchButton(int x, int y, int width, int height, Component name, Supplier<List<Integer>> colors,
			BooleanSupplier selected, OnPress onPress) {
		super(x, y, width, height, name, onPress, DEFAULT_NARRATION);
		this.colors = colors;
		this.selected = selected;
	}

	@Override
	public Component hint() {
		return getMessage();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics) {
		if (selected.getAsBoolean() || isHovered() || isFocused()) {
			graphics.fill(getX(), getY(), getRight(), getBottom(), selected.getAsBoolean() ? Theme.ACCENT : Theme.TEXT_DIM);
		}
		List<Integer> current = colors.get();
		if (current.isEmpty()) {
			return;
		}
		int left = getX() + 1;
		int inner = getWidth() - 2;
		int steps = Math.max(1, current.size() - 1);
		for (int i = 0; i < steps; i++) {
			Theme.fillSideways(graphics, left + i * inner / steps, getY() + 1, left + (i + 1) * inner / steps, getBottom() - 1,
					0xFF000000 | current.get(i), 0xFF000000 | current.get(Math.min(i + 1, current.size() - 1)));
		}
	}
}
