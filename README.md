# Utility Pack (Forge 1.20.1, server-side)

Put the jar in the server's `mods` folder. Players do not install anything.
For the custom looks, point the server at the resource pack (see below).

## Features
- **Tree chopper** - hold sneak and mine a log; the tree comes down after the time it would take to mine every log, and a sapling is replanted.
- **Auto Smelt enchantment** - normal enchantment (enchanting table, books, loot, villagers, anvil) for pickaxe/axe/shovel/hoe. Ores drop smelted, with furnace XP. Not compatible with Silk Touch.
- **/sandy module** - see below.

## Resource pack (textures, item models, enchantment name)
In `server.properties`:

```
resource-pack=https://raw.githubusercontent.com/giacomomoneta38-bit/bannerthing/utilitypack/UtilityPack-Resources.zip
resource-pack-sha1=<sha1 printed by resourcepack/build.py - currently in SHA1.txt>
require-resource-pack=true
```

Rebuild the pack after editing anything in `resourcepack/`: `python3 resourcepack/build.py` (needs Pillow), then update the sha1.
Without the pack everything still works, but items look like their vanilla base (carved pumpkin / echo shard) and the enchantment shows its raw name.

## /sandy
| Command | Who | What |
|---|---|---|
| `/sandy give [player] [grade 1-5]` | op (level 2) | the implant. **The only way to get one.** |
| `/sandy syringe [player] [count]` | op | syringes (also craftable) |
| `/sandy toggle` | anyone | switch the implant on/off |
| `/sandy status` | anyone | grade, trigger, heat |
| `/sandy trigger <swap\|sneak\|command>` | anyone | pick how *you* switch it on |

Triggers: `swap` = F key, `sneak` = double-tap sneak, `command` = only `/sandy toggle`. Server default is in `config/utilitypack-common.toml`.

Wear the implant in the **head slot**. It is rendered on the back (resource pack).

**Suspicious Syringe**: shaped recipe, middle column top to bottom: diamond, glass, obsidian. No advancement, so it never appears in the recipe book. Right-click: 5 seconds of overdrive, then a short comedown.

## Notes
- The implant is a carved pumpkin with a tag: don't put it in a crafting grid (jack o'lantern recipe) and it can't be placed as a block. Wearing it also stops endermen getting angry.
- The pack blanks the pumpkin screen overlay for all carved pumpkins.
