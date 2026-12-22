# Trickshot

A small Forge 1.20.1 mod for bows and crossbows.

Install it on the **server**, and on the client of anyone who wants it. Players without it can still
join and play normally: Trickshot adds no items, blocks or sounds, so nothing else needs it.

## What it does
- **Trajectory preview**: while you draw a bow (or hold a loaded crossbow), a dotted line shows exactly
  where the arrow will go. It turns red and boxes the mob or player it would hit, or marks the block it lands on.
- **Shot styles** (V to switch, Alt + scroll to set strength 1-5): Straight, Left hook, Right hook,
  Drop shot (floats, then dives), Flat shot (faster, flatter, a little less damage). Curves need the
  server to have Trickshot; the preview always shows the real path.
- **Power meter** under the crosshair, with a perfect-release window just after full draw:
  let go there for a chime and +30% damage.
- **Score** (only you see it): hits, accuracy, streak, best streak and your longest hit, with a ding
  that gets higher the farther the shot.

## Keys and commands
- V: next shot style
- B: preview on/off
- Alt + scroll with a bow in hand: curve strength
- `/trickshot reset`, `/trickshot score`, `/trickshot preview` (client-side, anyone can use them)
