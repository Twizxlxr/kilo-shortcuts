package com.nevin.kiloshortcuts.format;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A button without textures. */
class FlatButton extends Button implements Hinted {

	private Component hint;
	private boolean selected;

	FlatButton(int x, int y, int width, int height, Component label, Runnable action) {
		super(x, y, width, height, label, button -> action.run(), DEFAULT_NARRATION);
	}

	FlatButton withHint(Component hint) {
		this.hint = hint;
		return this;
	}

	FlatButton withSelected(boolean selected) {
		this.selected = selected;
		return this;
	}

	@Override
	public Component hint() {
		return hint;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics) {
		boolean highlighted = active && (isHovered() || isFocused());
		graphics.fill(getX(), getY(), getRight(), getBottom(),
				!active ? Theme.PANEL_DISABLED : highlighted ? Theme.PANEL_HOVERED : Theme.PANEL);
		if (active && (selected || highlighted)) {
			graphics.fill(getX(), getBottom() - 1, getRight(), getBottom(), selected ? Theme.ACCENT : Theme.TEXT_DIM);
		}
		Font font = Minecraft.getInstance().font;
		int color = !active ? Theme.TEXT_DISABLED : selected ? Theme.ACCENT : Theme.TEXT;
		graphics.text(font, getMessage(), getX() + (getWidth() - font.width(getMessage()) + 1) / 2,
				getY() + (getHeight() - 8) / 2, color);
	}
}
