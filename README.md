# Kilo Shortcuts

A small client-side Fabric mod that adds buttons above the survival inventory for KiloCraft perk commands, so you don't have to type them. It also has a text formatter for nicknames and chat.

| Button | Command |
| --- | --- |
| Ender Chest | `/ec` |
| Anvil | `/anvil` |
| Crafting Table | `/craft` |
| Name Tag | Opens the text formatter |

The command buttons only send the normal chat command. You still need a rank on the server that includes it.

Not affiliated with KiloCraft.

## Text formatter

Makes colored text for `/nick` and chat, with a live preview.

- Gradients with up to 8 colors, a color picker and presets
- Bold, italic, underlined, strikethrough and scrambled text
- Symbols, arrows, small caps and small numbers

Highlight a word to style only that part. With nothing highlighted, changes apply to the part the cursor is in. "Plain" removes all formatting from a part.

You can also open it with a key, set under Kilo Shortcuts in the controls menu.

## Install

Requires Minecraft 26.4, Fabric Loader 0.20.1 or newer, and Fabric API. Put the jar in your `mods` folder.
https://github.com/Twizxlxr/kilo-shortcuts/releases/download/v1.3.0/kiloshortcuts-1.3.0.jar

## Configure

Edit `config/kiloshortcuts.json` and restart the game.

- `servers`: where the buttons show up. Leave it empty (`[]`) to show them everywhere.
- `buttons`: each one has a `name` (tooltip), an `icon` (item id) and `commands` (without the slash). If several commands are listed, the first one the server supports is used.

For example, to add a button for a home called `farm`:

```json
{
  "name": "Farm",
  "icon": "minecraft:wheat",
  "commands": ["home farm"]
}
```

## Build

Needs JDK 25 or newer.

```
./gradlew build
```

The jar ends up in `build/libs`. `./gradlew runClientGameTest` starts the game and clicks through each button.

## License

MIT
