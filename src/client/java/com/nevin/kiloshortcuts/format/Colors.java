package com.nevin.kiloshortcuts.format;

import java.util.List;
import java.util.Locale;

public final class Colors {

	private Colors() {
	}

	/** @param position from 0 (first colour) to 1 (last colour) */
	public static int gradient(List<Integer> colors, float position) {
		float scaled = position * (colors.size() - 1);
		int index = Math.min((int) scaled, colors.size() - 1);
		int from = colors.get(index);
		int to = colors.get(Math.min(index + 1, colors.size() - 1));
		float amount = scaled - index;
		return mix(from >> 16 & 255, to >> 16 & 255, amount) << 16
				| mix(from >> 8 & 255, to >> 8 & 255, amount) << 8
				| mix(from & 255, to & 255, amount);
	}

	private static int mix(int from, int to, float amount) {
		return Math.round(from + (to - from) * amount);
	}

	public static String toHex(int color) {
		return String.format(Locale.ROOT, "#%06X", color);
	}

	/** Reads "#00FFCC" or "00ffcc". Returns null if it isn't a complete colour. */
	public static Integer parseHex(String hex) {
		String digits = hex.strip().replaceFirst("^#", "");
		return digits.matches("[0-9a-fA-F]{6}") ? Integer.valueOf(digits, 16) : null;
	}
}
