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
- **Healing Staff** (crafted: diamond / glistering melon / diamond over two sticks): right-click a player within 10 blocks to heal them, with green sparkles, a heal number and the heal sound.
  - Tier 1: 25 % + 3 hearts, 10 s cooldown.
  - Greater: 35 % + 2 hearts, 15 s cooldown. Crafted from the staff, 4 diamond blocks, 2 emerald blocks and 2 golden apples.
  - Supreme: 50 % + 3 hearts, 20 s cooldown. Crafted from the Greater staff, 5 netherite ingots, 2 enchanted golden apples, a totem and a nether star.
- **Rain Boots** (1.5 % of chests): while rain falls on you, tap jump in mid-air to hop off the raindrops (35 % higher than before). No fall damage in the rain.
- **Bully** [admin]: 3-heart punches through armor, 75 % damage reduction while held, door kicks (`/bully gui` sets the eye glow).
  - Right-click: toggle the ambience; below 2 hearts: ENRAGED for 60 s.
  - Sneak + hold 5 s: RAGE for the length of the rage theme.
- **Genius** [admin]: right-click toggles the theme; sneak + hold 3 s plays theme 2.
- **Salesman** [admin]: right-click shoots yellow shots. Sneak + hold 3 s plays the theme; do it again during the theme for [BIG] mode ([BIG SHOT]s).
- **Red Scarf** (crafted: 5 red wool, 2 pink wool, 1 string): wear it in the head slot (it shows around your neck). Healing is boosted 33 %, both what you receive and what your Healing Staff gives. Sneak + right-click with an empty hand: Scarf Whip, an 8-block lash.
- **/juggernaut** [op]: a GUI to turn a player into a boss.
  - Their health bar (icon + long bar) shows at the top for everyone. Options: name, colour, health, music (every mod song + the vanilla discs, with a preview), loop, and whether it ends on death.
  - Icon: none, their face, or an image from a link, cropped in the icon editor.
- **/evilmessage `<targets> <text>`** [op]: a Deltarune-style message (dark haze, big white letters typed slowly) with its sound.
- **Boss music** (off by default; `/bossmusic on|off` [op]): a song plays while you're near the Ender Dragon or a Wither. Change the songs with `/bossmusic <dragon|wither> <song|none>`.
- **Ambience Block** (creative / commands only): right-click (operators only) to pick a song, a radius (1-100) and a volume. Everyone inside the radius hears it, with fades in and out.
- **/howcute `<player> <player>`** [op]: the two players, and anyone within 30 blocks of either, get a pink screen frame, floating hearts and "BEST FRIENDS <3" with both names while the song plays. The pair get heart particles.
- **Music disc: "Raise Up Your Bat!"** (creative tab / `/give @s utilitypack:music_disc_raise_up_your_bat`). Also in the Juggernaut / Ambience song list.
- **Combat staffs** (crafted, blaze-rod shafts; 400 uses, repair with a blaze rod in an anvil):
  - **Voidcaller** (ender pearls, eye of ender, crying obsidian): instant Void Bolt, 12 blocks, 3 hearts, 12 s cooldown.
  - **Soulbinder** (echo shards, soul lantern, bone block): hold 1.25 s, then a 12-block soul shockwave hits hostiles for 4 hearts, Slowness I for 2 s and knockback. 40 s cooldown.
  - **Seeker** (amethyst, spyglass, gold): hold your crosshair on a target for 3 s to lock on, then right-click to fire 5 slow-turning homing missiles (1.5 hearts each, 15 s life, walls kill them). 20 s cooldown.
  - **Tempest** (copper blocks, lightning rod, diamond): chain lightning, 16 blocks, jumps to 2 more hostiles, 2.5 / 2 / 1.5 hearts. 14 s cooldown; misses are free.
  - **Frostbite** (packed/blue ice, prismarine crystals): 3 ice shards in a fan, 1.5 hearts + Slowness II for 3 s each. 8 s cooldown.
- **Cyberware** [admin] (right-click the chip to install; `/cyberware list|remove <player> <part|all>`):
  - **Mantis Blades** (Quick Action 2 = G): blades out of your forearms. Bare-hand slashes do 3.5 hearts with a sweep and Bleed. Empty-hand right-click pounces, and the landing slams everything around you for 4 hearts (5 s cooldown). Walk into walls to climb, sneak to hang.
  - **Optical Camo** (Quick Action 3 = H): nearly invisible for 8 s with a faint shimmer, and mobs lose you. Attacking or getting hit breaks it. 30 s cooldown.
  - **Kiroshi Optics** (Quick Action 4 = Z): a scan pulse that outlines everything within 40 blocks through walls with name, health and distance, for 10 s. 20 s cooldown.
  - **Reinforced Tendons** (passive): double jump, and crouch 1 s then jump for a super jump (about 6 blocks). Softer landings.
  - **Projectile Launch System** (Quick Action 5 = B): an arm micro-missile that explodes on impact with no block damage. 12 s cooldown.
- **Amethyst Armor** (amethyst blocks, standard armor shapes; the chestplate has an amethyst shard in the middle): 17 armor and 1 toughness, between iron and diamond. Crystal clusters on the shoulders and a crystal crown. **Sonic Shockwave** (full set): land a fall that would hurt while sneaking and a sonic boom bursts out. It scales from half a heart over 3 blocks up to 8 hearts over 16 blocks, and you take half the fall damage.
- **X-Ray Goggles** (iron, redstone block, tinted glass, eye of ender): worn on the head, you see living things through walls (48 blocks) with a night-vision overlay. Battery: 30 s of use, then a full 3 min recharge. 500 durability, 1 per second of use.
- Creative tab "Utility Pack" has every item.

Config: `config/utilitypack-common.toml`.
- **Final Ride** (`/give @s utilitypack:final_ride`): plays the song while time stops for everyone else. Each punch lands once per target and is held: 50 % of max health + 15, plus heavy knockback when it ends. Afterwards the screen goes black for everyone with the subtitles, the user dies, and time comes back.
- **/holomessage `<targets> <from> <message>`**: a Cyberpunk-style holo popup with a sound, e.g. `/holomessage @a "Jackie Welles" Choom, where you at?`

All commands are operator-only.

## Legendary swords (command / creative only)
- **Dawnwalker**: Dawn builds while held. Right-click Sunrise wave, sneak + right-click Daybreak, **V** at 100 for Solstice.
- **Nightfall**: Entropy builds on hits. Right-click Eclipse, sneak + right-click Eventide, **V** at 100 for Eternal Night.
- **Chronos**: slows projectiles near you, faster swings, **V** at 100 freezes enemies within 10 blocks for 4 s.
- Dawnwalker vs Nightfall: resonance within 12 blocks; answer a blocked strike within 1.5 s to start the duel. The winner gets Heart / Crown / Essence and THE LAST SOVEREIGN.

## Lore structures (rare, generate on their own)
Fallen Kingdom (plains/savanna/meadow), Forgotten Settlement (forests), Deepworks (mine, with the Sovereign Altar at the bottom),
Celestial Citadel (floating at y≈150, vault + guardians), The Witness (very rare; its statue points to the Witness's Rest 700-1100 blocks away).

## The Underthrone
Right-click the Sovereign Altar holding Dawnwalker or Nightfall (everyone within 6 blocks comes along). Kaelor, the First Sovereign,
only takes damage from those two swords, and his Aegis alternates which one he resists. The altar at the entrance takes you home.

## Mimic Knight
Every 7 Minecraft days one appears for a random survival player (one at a time). `/mimic summon <player>` to test.
