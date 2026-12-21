# Utility Pack (Forge 1.20.1)

Install the jar on the **server and every client** (it has client visuals, a keybind and mixins).

## Features
- **Tree chopper**: sneak + mine a log. The tree falls after the time it takes to mine every log, and a sapling is replanted.
- **Auto Smelt** enchantment (tools): ores drop smelted, with furnace XP. Not with Silk Touch.
- **Parry** enchantment (swords, I-III, `/enchant` only: never from tables, loot, villagers or the creative menu): right-click opens a 0.25 / 0.35 / 0.45 s window. A projectile that hits you in it does nothing to you. It flies back at 2x the speed it hit you with, gently homing on the shooter. You also get 0.5 s of immunity after a parry.
- **Sandevistan** (`/sandy give [player] [grade 1-5]`, the only way to get one): wear it in the head slot and it shows on your back. Press **R** ("Quick Action" in Controls) to toggle; it does nothing silently if you aren't wearing one.
  - Everything within the radius (mobs, arrows, items, TNT, particles) really runs slower. You move at normal speed.
  - Other players in the field are slowed through movement and attack speed (config).
  - Visuals: green screen grade, RGB split, motion smear, vignette, rainbow echoes of you (seen by everyone) and a glowing spine.
  - Heat meter; overheating locks it out.
- **Suspicious Syringe**: crafted as diamond / glass / obsidian, top to bottom in one column. The recipe never shows in the recipe book. Gives 5 s of Sandevistan, then a comedown.
- **Jarona** (`/jarona [player]`): a random JARONA! voice, a white flash, 0.3 s wind-up, then a rush through everything in the way, leaving pastel-rainbow echoes.
  - Each target takes 25 % of max health, ignoring armor without damaging it, plus heavy knockback. You have i-frames until 0.25 s after the rush.
  - **Finisher:** a hit that would kill, or lands on someone at half health or less, turns the screen black for the user and that victim only. Every sound cuts out, the finisher sfx plays, and the victim dies 0.3 s after it ends.
  - **Omega Flowery:** sneak and hold right-click for 5 s. You rise, transform with the rainbow aura, shout "Omega [you]!!!", and the theme plays (Omega lasts as long as the theme). As Omega:
    - Tap: Jarona deals 33 % + 3 hearts.
    - Hold 2 s: **Last Jarona**. The victim gets a counter prompt (jump key), the screen fades to white, Deltarune-style dialogue plays, and the victim dies.
- **Healing Staff** (`/give @s utilitypack:healing_staff`): right-click a player within 10 blocks to heal them for 25 % of max health + 3 hearts, with green sparkles, a heal number and the heal sound.

Config: `config/utilitypack-common.toml`.
- **Final Ride** (`/give @s utilitypack:final_ride`): plays the song while time stops for everyone else. Each punch lands once per target and is held: 50 % of max health + 15, plus heavy knockback when it ends. Afterwards the screen goes black for everyone with the subtitles, the user dies, and time comes back.
- **/holomessage `<targets> <from> <message>`**: a Cyberpunk-style holo popup with a sound, e.g. `/holomessage @a "Jackie Welles" Choom, where you at?`

All commands are operator-only.
