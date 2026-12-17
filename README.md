# Kilo Shortcuts

A small client-side Fabric mod that adds buttons above the survival inventory for KiloCraft perk commands, so you don't have to type them.

| Button | Command |
| --- | --- |
| Ender Chest | `/ec` |
| Anvil | `/anvil` |
| Crafting Table | `/craft` |

The buttons only send the normal chat command. You still need a rank on the server that includes it.

Not affiliated with KiloCraft.

## Install

Requires Minecraft 26.4, Fabric Loader 0.20.1 or newer, and Fabric API. Put the jar in your `mods` folder.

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
