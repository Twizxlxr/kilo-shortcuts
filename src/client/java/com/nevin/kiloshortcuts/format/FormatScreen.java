package com.nevin.kiloshortcuts.format;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;

/** Builds gradient text for /nick and chat. */
public class FormatScreen extends Screen {

	private static final int CHAT_LIMIT = 256;
	private static final int GAP = 2;
	private static final int ROW = 18;
	private static final int HEADER_HEIGHT = 16;
	private static final int PREVIEW_HEIGHT = 28;
	private static final int PRESET_HEIGHT = 12;
	private static final int TOGGLE_SIZE = 20;
	private static final int TOGGLES_WIDTH = (PartStyle.TextStyle.values().length + 1) * (TOGGLE_SIZE + GAP);
	private static final int SWATCHES_WIDTH = PartStyle.MAX_COLORS * (ROW + GAP);
	private static final int PLAIN_WIDTH = 36;

	private static final List<List<Integer>> PRESETS = List.of(
			List.of(0x00FFCC, 0x003153),
			List.of(0x55FFFF, 0x0000AA),
			List.of(0x00D4FF, 0x7B2FF7),
			List.of(0xFF5FA2, 0x8A2BE2),
			List.of(0xFFB6E1, 0xA0E7FF),
			List.of(0xFF512F, 0xF9D423),
			List.of(0xFFAA00, 0xFFFF55),
			List.of(0x1BB14F, 0xB2F830),
			List.of(0xFFFFFF, 0x6E7B8B),
			List.of(0xFF5555, 0xFFFF55, 0x55FF55, 0x55FFFF, 0x5555FF, 0xFF55FF, 0xFF5555));

	// Shared, so your text is still there when you come back.
	private static final TextFormat FORMAT = new TextFormat();
	private static int selectedColor;
	private static int characterPage;

	private int left;
	private int top;
	private int panelWidth;
	private int previewTop;
	private int middleTop;
	private int middleHeight;
	private int pickerWidth;

	private FlatTextBox textBox;
	private EditBox hexBox;
	private ColorPicker picker;
	private FlatButton setNick;
	private FlatButton toChat;
	private FlatButton copy;
	/** The style the controls are showing. */
	private PartStyle shownStyle;
	private int shownSwatches;

	// What's drawn every frame, worked out only when it changes.
	private Component header;
	private Component pageName;
	private Component preview;
	private int previewWidth;
	private int tagsLength;
	/** The part marked in the preview, and where the mark goes. Null if it has to be worked out again. */
	private TextFormat.Range marked;
	private int markFrom;
	private int markTo;

	public FormatScreen(Minecraft minecraft) {
		super(minecraft, minecraft.font, Component.translatable("kiloshortcuts.format.title"));
		if (FORMAT.text().isEmpty() && minecraft.player != null) {
			FORMAT.setText(minecraft.player.getGameProfile().name());
		}
	}

	@Override
	protected void init() {
		// Grows with the window, but stays compact on big ones.
		panelWidth = Math.min(420, width - 12);
		int panelHeight = Math.min(300, height - 8);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;

		addRenderableWidget(new FlatButton(left + panelWidth - HEADER_HEIGHT, top, HEADER_HEIGHT, HEADER_HEIGHT,
				Component.literal("x"), this::onClose));

		previewTop = top + HEADER_HEIGHT + GAP;
		int y = previewTop + PREVIEW_HEIGHT + GAP;
		addTextBox(y);
		shownStyle = activeStyle();
		selectedColor = Math.clamp(selectedColor, 0, Math.max(0, shownStyle.colors.size() - 1));
		addToggles(y);
		y += ROW + GAP;
		addColorRow(y);
		y += ROW + GAP;

		middleTop = y;
		middleHeight = top + panelHeight - ROW - PRESET_HEIGHT - 2 * GAP - y;
		pickerWidth = (panelWidth - GAP) * 45 / 100;
		picker = addRenderableWidget(new ColorPicker(left + 4, y + 4, pickerWidth - 8, middleHeight - 8, this::pickColor));
		picker.setColor(shownColor());
		addCharacters(left + pickerWidth + GAP, y, panelWidth - pickerWidth - GAP);

		addPresets(y + middleHeight + GAP);
		addActions(top + panelHeight - ROW);
		header = Component.literal("✎ ").append(title);
		pageName = Component.translatable("kiloshortcuts.format.page." + SpecialCharacters.PAGES.get(characterPage).name());
		update();
	}

	@Override
	protected void setInitialFocus() {
		setInitialFocus(textBox);
	}

	private void addTextBox(int y) {
		FlatTextBox previous = textBox;
		textBox = new FlatTextBox(font, left, y, panelWidth - TOGGLES_WIDTH, ROW, Component.translatable("kiloshortcuts.format.text"));
		textBox.setMaxLength(CHAT_LIMIT);
		textBox.setValue(FORMAT.text());
		if (previous != null) {
			textBox.setCursorPosition(previous.getCursorPosition());
			textBox.setHighlightPos(previous.highlightStart());
		}
		textBox.setHint(Component.translatable("kiloshortcuts.format.text"));
		textBox.setResponder(value -> {
			FORMAT.setText(value);
			update();
		});
		addRenderableWidget(textBox);
	}

	private void addToggles(int y) {
		int x = left + panelWidth - TOGGLES_WIDTH + GAP;
		for (PartStyle.TextStyle style : PartStyle.TextStyle.values()) {
			addToggle(x, y, Component.literal(style.name().substring(0, 1)).withStyle(style.apply(Style.EMPTY)),
					Component.translatable("kiloshortcuts.format." + style.tag()), shownStyle.styles.contains(style), () -> {
						boolean on = !shownStyle.styles.contains(style);
						PartStyle part = editPart();
						if (on) {
							part.styles.add(style);
						} else {
							part.styles.remove(style);
						}
					});
			x += TOGGLE_SIZE + GAP;
		}
		addToggle(x, y, Component.literal("~A~"), Component.translatable("kiloshortcuts.format.edges"),
				FORMAT.scrambledEdges, () -> FORMAT.scrambledEdges = !FORMAT.scrambledEdges);
	}

	private void addToggle(int x, int y, Component label, Component hint, boolean on, Runnable toggle) {
		addRenderableWidget(new FlatButton(x, y, TOGGLE_SIZE, ROW, label, () -> {
			toggle.run();
			rebuildWidgets();
		}).withHint(hint).withSelected(on));
	}

	private void addColorRow(int y) {
		List<Integer> colors = shownStyle.colors;
		shownSwatches = colors.size();
		int x = left;
		for (int i = 0; i < colors.size(); i++) {
			int index = i;
			addRenderableWidget(new SwatchButton(x, y, ROW, ROW, Component.translatable("kiloshortcuts.format.color", i + 1),
					() -> index < shownStyle.colors.size() ? List.of(shownStyle.colors.get(index)) : List.of(), () -> selectedColor == index, button -> {
						selectedColor = index;
						rebuildWidgets();
					}));
			x += ROW + GAP;
		}

		x = left + SWATCHES_WIDTH;
		FlatButton add = addRenderableWidget(new FlatButton(x, y, ROW, ROW, Component.literal("+"), () -> {
			List<Integer> edited = editPart().colors;
			if (edited.isEmpty()) {
				edited.add(0xFFFFFF);
			} else {
				edited.add(selectedColor + 1, edited.get(selectedColor));
				selectedColor++;
			}
			rebuildWidgets();
		}).withHint(Component.translatable("kiloshortcuts.format.add_color")));
		add.active = colors.size() < PartStyle.MAX_COLORS;
		x += ROW + GAP;

		FlatButton remove = addRenderableWidget(new FlatButton(x, y, ROW, ROW, Component.literal("-"), () -> {
			editPart().colors.remove(selectedColor);
			rebuildWidgets();
		}).withHint(Component.translatable("kiloshortcuts.format.remove_color")));
		remove.active = !colors.isEmpty();
		x += ROW + GAP;

		FlatButton plain = addRenderableWidget(new FlatButton(x, y, PLAIN_WIDTH, ROW, Component.translatable("kiloshortcuts.format.plain"), () -> {
			editPart().clear();
			rebuildWidgets();
		}).withHint(Component.translatable("kiloshortcuts.format.plain.tooltip")));
		plain.active = !shownStyle.isPlain();
		x += PLAIN_WIDTH + GAP;

		hexBox = new FlatTextBox(font, x, y, left + panelWidth - x, ROW, Component.translatable("kiloshortcuts.format.hex"));
		hexBox.setMaxLength(7);
		hexBox.setValue(colors.isEmpty() ? "" : Colors.toHex(shownColor()));
		hexBox.setTextColor(Theme.TEXT);
		hexBox.setResponder(value -> {
			Integer color = Colors.parseHex(value);
			hexBox.setTextColor(color == null ? Theme.ERROR : Theme.TEXT);
			if (color != null) {
				picker.setColor(color);
				setSelectedColor(color);
			}
		});
		addRenderableWidget(hexBox);
	}

	private int shownColor() {
		return shownStyle.colors.isEmpty() ? 0xFFFFFF : shownStyle.colors.get(selectedColor);
	}

	/** Called by the picker. */
	private void pickColor(int color) {
		// Goes through the hex box, which passes it on.
		hexBox.setValue(Colors.toHex(color));
	}

	private void setSelectedColor(int color) {
		PartStyle part = editPart();
		if (part.colors.isEmpty()) {
			part.colors.add(color);
		} else {
			part.colors.set(selectedColor, color);
		}
		shownStyle = part;
		update();
	}

	/** The highlighted text, or the part the cursor is in. */
	private TextFormat.Range activeRange() {
		int cursor = textBox.getCursorPosition();
		int other = textBox.highlightStart();
		return cursor == other ? FORMAT.partAt(Math.max(0, cursor - 1))
				: new TextFormat.Range(Math.min(cursor, other), Math.max(cursor, other));
	}

	/** The active part, split off from the rest if needed so that only it changes. */
	private PartStyle editPart() {
		PartStyle part = FORMAT.separate(activeRange());
		selectedColor = Math.clamp(selectedColor, 0, Math.max(0, part.colors.size() - 1));
		return part;
	}

	private PartStyle activeStyle() {
		return FORMAT.styleAt(activeRange().from());
	}

	@Override
	public void tick() {
		super.tick();
		// Show the style of the part that was just selected, but don't interrupt a drag.
		PartStyle active = activeStyle();
		if (!isDragging() && (active != shownStyle || active.colors.size() != shownSwatches)) {
			rebuildWidgets();
		}
	}

	private void addCharacters(int x, int y, int areaWidth) {
		addRenderableWidget(new FlatButton(x, y, HEADER_HEIGHT, HEADER_HEIGHT, Component.literal("<"), () -> turnPage(-1)));
		addRenderableWidget(new FlatButton(x + areaWidth - HEADER_HEIGHT, y, HEADER_HEIGHT, HEADER_HEIGHT,
				Component.literal(">"), () -> turnPage(1)));

		int gridTop = y + HEADER_HEIGHT + 1;
		int gridHeight = middleHeight - HEADER_HEIGHT - 1;
		int columns = SpecialCharacters.COLUMNS;
		int rows = SpecialCharacters.ROWS;
		List<String> characters = SpecialCharacters.PAGES.get(characterPage).list();
		for (int i = 0; i < characters.size(); i++) {
			String character = characters.get(i);
			int column = i % columns;
			int row = i / columns;
			// Edges are worked out from the total, so leftover pixels are spread evenly.
			int cellLeft = x + column * (areaWidth + 1) / columns;
			int cellRight = x + (column + 1) * (areaWidth + 1) / columns - 1;
			int cellTop = gridTop + row * (gridHeight + 1) / rows;
			int cellBottom = gridTop + (row + 1) * (gridHeight + 1) / rows - 1;
			addRenderableWidget(new FlatButton(cellLeft, cellTop, cellRight - cellLeft, cellBottom - cellTop,
					Component.literal(character), () -> {
						textBox.insertText(character);
						setFocused(textBox);
					}));
		}
	}

	private void turnPage(int direction) {
		characterPage = Math.floorMod(characterPage + direction, SpecialCharacters.PAGES.size());
		rebuildWidgets();
	}

	private void addPresets(int y) {
		for (int i = 0; i < PRESETS.size(); i++) {
			List<Integer> preset = PRESETS.get(i);
			int from = left + i * (panelWidth + GAP) / PRESETS.size();
			int to = left + (i + 1) * (panelWidth + GAP) / PRESETS.size() - GAP;
			addRenderableWidget(new SwatchButton(from, y, to - from, PRESET_HEIGHT, Component.translatable("kiloshortcuts.format.preset"),
					() -> preset, () -> shownStyle.colors.equals(preset), button -> {
						PartStyle part = editPart();
						part.colors.clear();
						part.colors.addAll(preset);
						selectedColor = 0;
						rebuildWidgets();
					}));
		}
	}

	private void addActions(int y) {
		setNick = addAction(0, y, "set_nick", () -> runCommand("nick set " + FORMAT.toTags())).withSelected(true);
		addAction(1, y, "clear_nick", () -> runCommand("nick clear"))
				.withHint(Component.translatable("kiloshortcuts.format.clear_nick.tooltip"));
		toChat = addAction(2, y, "to_chat", () -> minecraft.gui.setScreen(new ChatScreen(FORMAT.toTags(), false)));
		copy = addAction(3, y, "copy", () -> minecraft.keyboardHandler.setClipboard(FORMAT.toTags()));
	}

	private FlatButton addAction(int column, int y, String name, Runnable action) {
		int from = left + column * (panelWidth + GAP) / 4;
		int to = left + (column + 1) * (panelWidth + GAP) / 4 - GAP;
		return addRenderableWidget(new FlatButton(from, y, to - from, ROW,
				Component.translatable("kiloshortcuts.format." + name), action));
	}

	private void runCommand(String command) {
		if (minecraft.player != null) {
			minecraft.player.connection.sendCommand(command);
		}
		onClose();
	}

	/** Call after any change to the text or its styles. Enables only the buttons that would work with it. */
	private void update() {
		if (copy == null) {
			return;
		}
		preview = FORMAT.toPreview();
		previewWidth = Math.max(1, font.width(preview));
		tagsLength = FORMAT.toTags().length();
		marked = null;
		boolean empty = FORMAT.text().isBlank();
		boolean spaces = FORMAT.text().contains(" ");
		boolean tooLong = tagsLength > CHAT_LIMIT;
		setNick.active = !empty && !spaces;
		setNick.withHint(spaces ? Component.translatable("kiloshortcuts.format.no_spaces") : null);
		toChat.active = !empty && !tooLong;
		toChat.withHint(tooLong ? Component.translatable("kiloshortcuts.format.too_long") : null);
		copy.active = !empty;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		// Panels behind the widgets.
		Theme.panel(graphics, left, top, panelWidth - HEADER_HEIGHT - GAP, HEADER_HEIGHT);
		Theme.panel(graphics, left, previewTop, panelWidth, PREVIEW_HEIGHT);
		Theme.panel(graphics, left, middleTop - ROW - GAP, SWATCHES_WIDTH - GAP, ROW);
		Theme.panel(graphics, left, middleTop, pickerWidth, middleHeight);
		int charactersLeft = left + pickerWidth + GAP;
		int charactersWidth = panelWidth - pickerWidth - GAP;
		Theme.panel(graphics, charactersLeft + HEADER_HEIGHT + 1, middleTop, charactersWidth - 2 * HEADER_HEIGHT - 2, HEADER_HEIGHT);

		super.extractRenderState(graphics);

		graphics.text(font, header, left + 5, top + 4, Theme.ACCENT);
		graphics.centeredText(font, pageName, charactersLeft + charactersWidth / 2, middleTop + 4, Theme.ACCENT);
		String counter = tagsLength + "/" + CHAT_LIMIT;
		graphics.text(font, counter, left + panelWidth - HEADER_HEIGHT - GAP - 5 - font.width(counter), top + 4,
				tagsLength > CHAT_LIMIT ? Theme.ERROR : Theme.TEXT_DIM);
		drawPreview(graphics);
		drawHint(graphics);
	}

	private void drawPreview(GuiGraphicsExtractor graphics) {
		float scale = Math.min(2, (panelWidth - 12f) / previewWidth);
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + panelWidth / 2f, previewTop + PREVIEW_HEIGHT / 2f);
		graphics.pose().scale(scale, scale);
		graphics.text(font, preview, -previewWidth / 2, -4, Theme.TEXT);
		// Mark the part being edited, unless that's all of it.
		TextFormat.Range active = activeRange();
		if (active.to() - active.from() < FORMAT.text().length()) {
			if (!active.equals(marked)) {
				marked = active;
				markFrom = font.width(FORMAT.previewUntil(active.from(), false));
				markTo = font.width(FORMAT.previewUntil(active.to(), false));
			}
			graphics.fill(markFrom - previewWidth / 2, 6, markTo - previewWidth / 2, 7, Theme.ACCENT);
		}
		graphics.pose().popMatrix();
	}

	/** A flat replacement for the normal tooltip. */
	private void drawHint(GuiGraphicsExtractor graphics) {
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		for (GuiEventListener widget : children()) {
			// Not isMouseOver, as that is false for disabled buttons, and those need explaining the most.
			if (widget instanceof Hinted hinted && hinted.hint() != null
					&& widget.getRectangle().containsPoint(mouseX, mouseY)) {
				int boxWidth = font.width(hinted.hint()) + 8;
				int x = Math.clamp(mouseX + 8, 2, Math.max(2, width - boxWidth - 2));
				int y = mouseY >= 20 ? mouseY - 18 : mouseY + 12;
				graphics.nextStratum();
				graphics.fill(x, y, x + boxWidth, y + 14, Theme.TOOLTIP);
				graphics.fill(x, y, x + 1, y + 14, Theme.ACCENT);
				graphics.text(font, hinted.hint(), x + 5, y + 3, Theme.TEXT);
				return;
			}
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
