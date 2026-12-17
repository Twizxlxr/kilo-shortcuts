package com.nevin.kiloshortcuts.format;

import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The colours and styles of one part of the text. */
public class PartStyle {

	public static final int MAX_COLORS = 8;

	public enum TextStyle {
		BOLD, ITALIC, UNDERLINED, STRIKETHROUGH, OBFUSCATED;

		String tag() {
			return name().toLowerCase(Locale.ROOT);
		}

		public Style apply(Style style) {
			return switch (this) {
				case BOLD -> style.withBold(true);
				case ITALIC -> style.withItalic(true);
				case UNDERLINED -> style.withUnderlined(true);
				case STRIKETHROUGH -> style.withStrikethrough(true);
				case OBFUSCATED -> style.withObfuscated(true);
			};
		}
	}

	/** None for the normal chat colour, one for a plain colour, more for a gradient. */
	public final List<Integer> colors = new ArrayList<>();
	public final Set<TextStyle> styles = EnumSet.noneOf(TextStyle.class);

	PartStyle copy() {
		PartStyle copy = new PartStyle();
		copy.colors.addAll(colors);
		copy.styles.addAll(styles);
		return copy;
	}

	public void clear() {
		colors.clear();
		styles.clear();
	}

	boolean isPlain() {
		return colors.isEmpty() && styles.isEmpty();
	}

	/** Whether two neighbouring parts can share tags. Gradients can't, as they would become one long gradient. */
	boolean canMergeWith(PartStyle other) {
		return colors.size() <= 1 && colors.equals(other.colors) && styles.equals(other.styles);
	}

	String wrap(String text) {
		StringBuilder open = new StringBuilder();
		StringBuilder close = new StringBuilder();
		for (TextStyle style : styles) {
			open.append('<').append(style.tag()).append('>');
			close.insert(0, "</" + style.tag() + ">");
		}
		if (!colors.isEmpty()) {
			String tag = colors.size() == 1 ? "color" : "gradient";
			open.append('<').append(tag);
			colors.forEach(color -> open.append(':').append(Colors.toHex(color)));
			open.append('>');
			close.insert(0, "</" + tag + ">");
		}
		return open + text.replace("\\", "\\\\").replace("<", "\\<") + close;
	}

	/** @param position from 0 (start of the part) to 1 (end of the part) */
	Style styleAt(float position) {
		Style style = Style.EMPTY;
		for (TextStyle textStyle : styles) {
			style = textStyle.apply(style);
		}
		return colors.isEmpty() ? style : style.withColor(Colors.gradient(colors, position));
	}
}
