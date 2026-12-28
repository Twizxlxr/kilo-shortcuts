package com.nevin.kiloshortcuts.format;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/** A square for picking saturation and brightness, with a hue bar beside it. */
class ColorPicker extends AbstractWidget {

	private static final int BAR_WIDTH = 12;
	private static final int GAP = 4;

	private final IntConsumer onChange;
	private final int squareWidth;
	// Kept separately from the colour so that going through grey or black doesn't lose the hue.
	private float hue;
	private float saturation;
	private float brightness;
	private boolean draggingHue;

	ColorPicker(int x, int y, int width, int height, IntConsumer onChange) {
		super(x, y, width, height, Component.translatable("kiloshortcuts.format.picker"));
		this.onChange = onChange;
		this.squareWidth = width - BAR_WIDTH - GAP;
	}

	void setColor(int color) {
		if (color == color()) {
			return;
		}
		float red = (color >> 16 & 255) / 255f;
		float green = (color >> 8 & 255) / 255f;
		float blue = (color & 255) / 255f;
		float max = Math.max(red, Math.max(green, blue));
		float range = max - Math.min(red, Math.min(green, blue));
		brightness = max;
		saturation = max == 0 ? 0 : range / max;
		if (range > 0) {
			float sector = max == red ? (green - blue) / range
					: max == green ? 2 + (blue - red) / range
					: 4 + (red - green) / range;
			hue = Mth.positiveModulo(sector / 6, 1);
		}
	}

	private int color() {
		return toRgb(hue, saturation, brightness);
	}

	private static int toRgb(float hue, float saturation, float brightness) {
		return channel(5, hue, saturation, brightness) << 16
				| channel(3, hue, saturation, brightness) << 8
				| channel(1, hue, saturation, brightness);
	}

	private static int channel(int offset, float hue, float saturation, float brightness) {
		float k = (offset + hue * 6) % 6;
		float value = brightness - brightness * saturation * Math.clamp(Math.min(k, 4 - k), 0f, 1f);
		return Math.round(value * 255);
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int left = getX();
		int top = getY();
		int bottom = getBottom();
		// White to the full colour going right, then darkened to black going down.
		Theme.fillSideways(graphics, left, top, left + squareWidth, bottom, 0xFFFFFFFF, 0xFF000000 | toRgb(hue, 1, 1));
		graphics.fillGradient(left, top, left + squareWidth, bottom, 0x00000000, 0xFF000000);
		int barLeft = left + squareWidth + GAP;
		// Hues blend evenly between these six.
		for (int i = 0; i < 6; i++) {
			graphics.fillGradient(barLeft, top + i * getHeight() / 6, barLeft + BAR_WIDTH, top + (i + 1) * getHeight() / 6,
					0xFF000000 | toRgb(i / 6f, 1, 1), 0xFF000000 | toRgb((i + 1) / 6f, 1, 1));
		}

		int markerX = left + Math.round(saturation * (squareWidth - 1));
		int markerY = top + Math.round((1 - brightness) * (getHeight() - 1));
		graphics.outline(markerX - 3, markerY - 3, 7, 7, 0xFF000000);
		graphics.outline(markerX - 2, markerY - 2, 5, 5, 0xFFFFFFFF);
		int hueY = top + Math.round(hue * (getHeight() - 1));
		graphics.outline(barLeft - 1, hueY - 2, BAR_WIDTH + 2, 5, 0xFF000000);
		graphics.outline(barLeft, hueY - 1, BAR_WIDTH, 3, 0xFFFFFFFF);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		draggingHue = event.x() >= getX() + squareWidth + GAP / 2.0;
		pick(event);
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		pick(event);
	}

	private void pick(MouseButtonEvent event) {
		float y = (float) Math.clamp((event.y() - getY()) / (getHeight() - 1), 0.0, 1.0);
		if (draggingHue) {
			hue = Math.min(y, 0.999f);
		} else {
			saturation = (float) Math.clamp((event.x() - getX()) / (squareWidth - 1), 0.0, 1.0);
			brightness = 1 - y;
		}
		onChange.accept(color());
	}

	@Override
	public void playDownSound(SoundManager sounds) {
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		defaultButtonNarrationText(output);
	}
}
