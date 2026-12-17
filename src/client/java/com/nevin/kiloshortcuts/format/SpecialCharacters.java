package com.nevin.kiloshortcuts.format;

import java.util.List;

/** The characters offered in the formatter, in pages that fit a grid of {@link #COLUMNS} by {@link #ROWS}. */
record SpecialCharacters(String name, String characters) {

	static final int COLUMNS = 9;
	static final int ROWS = 4;

	static final List<SpecialCharacters> PAGES = List.of(
			new SpecialCharacters("symbols", "★☆✦✧✪✯✮❤♥♡♦♣♠♪♫☀☁☂☃☄❄⚡☠☮☯⚔⛏✔✘∞⚑⚓☘❀✿♛"),
			new SpecialCharacters("arrows", "→←↑↓↔➜➤➡«»‹›【】「」『』《》•·●○◆◇■□▲▼▶◀│═~≈"),
			new SpecialCharacters("small_caps", "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"),
			new SpecialCharacters("numbers", "⁰¹²³⁴⁵⁶⁷⁸⁹₀₁₂₃₄₅₆₇₈₉①②③④⑤⑥⑦⑧⑨⑩½¼¾×÷±"));

	List<String> list() {
		return characters.codePoints().mapToObj(Character::toString).toList();
	}
}
