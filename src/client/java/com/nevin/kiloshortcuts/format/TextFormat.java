package com.nevin.kiloshortcuts.format;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Text where each part can have its own colours and styles, which can be written out as chat tags. */
public class TextFormat {

	private static final String SCRAMBLED_EDGE = "Tw";

	/** A range of characters, from inclusive, to exclusive. */
	public record Range(int from, int to) {
	}

	private String text = "";
	/** One entry per character. Characters in the same part share the same object. */
	private final List<PartStyle> characterStyles = new ArrayList<>();
	/** Used for the first characters typed into an empty text. */
	private PartStyle emptyStyle = new PartStyle();
	/** Adds scrambled characters on both sides. */
	public boolean scrambledEdges;

	public TextFormat() {
		emptyStyle.colors.addAll(List.of(0x00FFCC, 0x003153));
		emptyStyle.styles.add(PartStyle.TextStyle.BOLD);
	}

	public String text() {
		return text;
	}

	/** Changes the text. Unchanged characters keep their style, and new ones take the style of the one before. */
	public void setText(String newText) {
		int shorter = Math.min(text.length(), newText.length());
		int start = 0;
		while (start < shorter && text.charAt(start) == newText.charAt(start)) {
			start++;
		}
		int end = 0;
		while (end < shorter - start && text.charAt(text.length() - 1 - end) == newText.charAt(newText.length() - 1 - end)) {
			end++;
		}

		PartStyle added = styleAt(Math.max(0, start - 1));
		List<PartStyle> removed = characterStyles.subList(start, text.length() - end);
		removed.clear();
		characterStyles.addAll(start, Collections.nCopies(newText.length() - end - start, added));
		text = newText;
		if (text.isEmpty()) {
			emptyStyle = added;
		}
	}

	public PartStyle styleAt(int index) {
		return characterStyles.isEmpty() ? emptyStyle : characterStyles.get(Math.min(index, characterStyles.size() - 1));
	}

	/** The part containing a character. */
	public Range partAt(int index) {
		if (text.isEmpty()) {
			return new Range(0, 0);
		}
		int from = Math.min(index, text.length() - 1);
		int to = from + 1;
		PartStyle style = characterStyles.get(from);
		while (from > 0 && characterStyles.get(from - 1) == style) {
			from--;
		}
		while (to < text.length() && characterStyles.get(to) == style) {
			to++;
		}
		return new Range(from, to);
	}

	/** Makes a range into a part of its own if it isn't already, and returns its style for editing. */
	public PartStyle separate(Range range) {
		if (text.isEmpty()) {
			return emptyStyle;
		}
		if (partAt(range.from()).equals(range)) {
			return characterStyles.get(range.from());
		}
		PartStyle original = characterStyles.get(range.from());
		PartStyle style = original.copy();
		for (int i = range.from(); i < range.to(); i++) {
			characterStyles.set(i, style);
		}
		// What's left after the range would still count as one part with what's before it, so split it too.
		PartStyle rest = original.copy();
		for (int i = range.to(); i < text.length() && characterStyles.get(i) == original; i++) {
			characterStyles.set(i, rest);
		}
		return style;
	}

	/** The text with tags, for example {@code <bold><gradient:#00FFCC:#003153>Name</gradient></bold>}. */
	public String toTags() {
		if (text.isEmpty()) {
			return "";
		}
		StringBuilder result = new StringBuilder();
		String edge = scrambledEdges ? "<obfuscated>" + SCRAMBLED_EDGE + "</obfuscated>" : "";
		result.append(edge);
		int from = 0;
		while (from < text.length()) {
			PartStyle style = characterStyles.get(from);
			int to = partAt(from).to();
			while (to < text.length() && style.canMergeWith(characterStyles.get(to))) {
				to = partAt(to).to();
			}
			result.append(style.wrap(text.substring(from, to)));
			from = to;
		}
		return result.append(edge).toString();
	}

	/** Roughly what the server will show. */
	public Component toPreview() {
		return previewUntil(text.length(), true);
	}

	/** The start of the preview, up to a character. Used to find where that character is drawn. */
	Component previewUntil(int end, boolean rightEdge) {
		MutableComponent result = Component.empty();
		Component edge = Component.literal(SCRAMBLED_EDGE).withStyle(Style.EMPTY.withObfuscated(true));
		if (scrambledEdges && !text.isEmpty()) {
			result.append(edge);
		}
		for (int from = 0; from < end; ) {
			Range part = partAt(from);
			String partText = text.substring(part.from(), part.to());
			int length = partText.codePointCount(0, partText.length());
			int number = 0;
			for (int i = part.from(); i < Math.min(end, part.to()); number++) {
				int character = text.codePointAt(i);
				float position = length == 1 ? 0 : (float) number / (length - 1);
				result.append(Component.literal(Character.toString(character))
						.withStyle(characterStyles.get(i).styleAt(position)));
				i += Character.charCount(character);
			}
			from = part.to();
		}
		if (scrambledEdges && rightEdge && !text.isEmpty()) {
			result.append(edge);
		}
		return result;
	}
}
