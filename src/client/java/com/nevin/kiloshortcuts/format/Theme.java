package com.nevin.kiloshortcuts.format;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Colours of the flat look used by the formatter. */
final class Theme {

	static final int ACCENT = 0xFF94E4D3;
	static final int TEXT = 0xFFFFFFFF;
	static final int TEXT_DIM = 0xFFA8B5B2;
	static final int TEXT_DISABLED = 0xFF6F7876;
	static final int ERROR = 0xFFFF6B6B;

	static final int PANEL = 0x90000000;
	static final int PANEL_HOVERED = 0xD8000000;
	static final int PANEL_DISABLED = 0x50000000;
	static final int TOOLTIP = 0xF0101414;

	private Theme() {
	}

	static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.fill(x, y, x + width, y + height, PANEL);
	}
}
