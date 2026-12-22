# Trickshot

A small Forge 1.20.1 mod for bows and crossbows.

Install it on the **server**, and on the client of anyone who wants it. Players without it can still
join and play normally: Trickshot adds no items, blocks or sounds, so nothing else needs it.

## What it does
- **Trajectory preview**: while you draw a bow (or hold a loaded crossbow), a dotted line shows exactly
  where the arrow will go, curves and all. It boxes the mob or player it would hit (red, or gold when
  homing), or marks the block it lands on.
- **Trickshot menu** (V):
  - Curve: none, left, right, up, down, spiral or zigzag
  - Curve strength 0-10 (10 bends hard enough to loop back)
  - Curve starts after 0-40 blocks
  - Range: a normal arc, or dead straight with no drop for 10-150 blocks, then it falls
  - Shot power 50-250% (damage goes with speed)
  - Homing: the arrow chases what you aimed at (or the closest thing in front of you) at full speed
  - Ricochet 1-10: flies dead straight, bounces off that many walls, then dives for your target, and keeps
    bouncing and chasing until it hits (up to a minute)
  Alt + scroll with a bow in hand changes curve strength. Everything except a normal shot needs the
  server to have Trickshot; other players see your arrows curve even without the mod.
- **Power meter** under the crosshair, with a perfect-release window just after full draw:
  let go there for a chime and +30% damage.
- **Score** (only you see it): hits, accuracy, streak, best streak and your longest hit, with a ding
  that gets higher the farther the shot.

## Keys and commands
- V: Trickshot menu
- B: preview on/off
- Alt + scroll with a bow in hand: curve strength
- `/trickshot reset`, `/trickshot score`, `/trickshot preview` (client-side, anyone can use them)
