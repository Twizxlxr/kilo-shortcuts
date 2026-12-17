package com.nevin.kiloshortcuts.format;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** A text box without textures. The widget covers only the text, with padding drawn around it. */
class FlatTextBox extends EditBox {

	private static final int PADDING = 5;
	private final int panelX;
	private final int panelY;
	private final int panelWidth;
	private final int panelHeight;
	private int highlightStart;

	FlatTextBox(Font font, int x, int y, int width, int height, Component name) {
		super(font, x + PADDING, y + (height - 8) / 2, width - 2 * PADDING, 9, name);
		this.panelX = x;
		this.panelY = y;
		this.panelWidth = width;
		this.panelHeight = height;
		setBordered(false);
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		boolean over = isMouseOver(graphics.mouseX(), graphics.mouseY());
		graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight,
				over || isFocused() ? Theme.PANEL_HOVERED : Theme.PANEL);
		if (isFocused()) {
			graphics.fill(panelX, panelY + panelHeight - 1, panelX + panelWidth, panelY + panelHeight, Theme.ACCENT);
		}
		super.extractWidgetRenderState(graphics);
	}

	@Override
	public void setHighlightPos(int position) {
		super.setHighlightPos(position);
		highlightStart = Math.clamp(position, 0, getValue().length());
	}

	/** The other end of the highlighted text, or the cursor position if nothing is highlighted. */
	int highlightStart() {
		return Math.min(highlightStart, getValue().length());
	}

	/** Includes the padding, so the whole box can be clicked. */
	@Override
	public boolean isMouseOver(double x, double y) {
		return isActive() && x >= panelX && x < panelX + panelWidth && y >= panelY && y < panelY + panelHeight;
	}
}
