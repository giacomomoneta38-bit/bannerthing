#!/usr/bin/env python3
"""Builds UtilityPack-Resources.zip (the server resource pack) from the files in this folder's generated/ tree.

Run:  python3 resourcepack/build.py     (needs Pillow)
"""
import hashlib, json, os, random, zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "..", "UtilityPack-Resources.zip")
CMD_IMPLANT, CMD_SYRINGE = 7001, 7002

files = {}  # path in zip -> bytes

def png(img):
    import io
    b = io.BytesIO(); img.save(b, "PNG"); return b.getvalue()

def js(obj):
    return (json.dumps(obj, indent=2) + "\n").encode()

# ---------------------------------------------------------------- pack.mcmeta
files["pack.mcmeta"] = js({"pack": {"pack_format": 15, "description": "Utility Pack textures"}})

# ---------------------------------------------------------------- syringe (user's art, background removed)
files["assets/utilitypack/textures/item/suspicious_syringe.png"] = png(
    Image.open(os.path.join(HERE, "suspicious_syringe_source.png")).convert("RGBA"))
files["assets/utilitypack/models/item/suspicious_syringe.json"] = js({
    "parent": "minecraft:item/generated",
    "textures": {"layer0": "utilitypack:item/suspicious_syringe"}})
files["assets/minecraft/models/item/echo_shard.json"] = js({
    "parent": "minecraft:item/generated",
    "textures": {"layer0": "minecraft:item/echo_shard"},
    "overrides": [{"predicate": {"custom_model_data": CMD_SYRINGE},
                   "model": "utilitypack:item/suspicious_syringe"}]})

# ---------------------------------------------------------------- implant texture (16x16, four 8x8 regions)
rnd = random.Random(7)
tex = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
def fill(x0, y0, base, jitter, glow=None):
    for y in range(8):
        for x in range(8):
            j = rnd.randint(-jitter, jitter)
            c = tuple(max(0, min(255, v + j)) for v in base)
            tex.putpixel((x0 + x, y0 + y), c + (255,))
    if glow:  # bright centre
        for y in range(2, 6):
            for x in range(2, 6):
                tex.putpixel((x0 + x, y0 + y), glow + (255,))
fill(0, 0, (46, 50, 62), 8)                      # A: dark metal
fill(8, 0, (0, 200, 220), 14, (150, 255, 255))   # B: cyan glow
fill(0, 8, (200, 20, 150), 14, (255, 140, 230))  # C: magenta glow
fill(8, 8, (110, 116, 130), 10)                  # D: light metal plate
files["assets/utilitypack/textures/item/sandevistan.png"] = png(tex)

A, B, C, D = [0, 0, 8, 8], [8, 0, 16, 8], [0, 8, 8, 16], [8, 8, 16, 16]
def faces(uv):
    return {f: {"uv": uv, "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}

elements = []
elements.append({"from": [7.25, 0, 7.25], "to": [8.75, 16, 8.75], "faces": faces(B)})  # glowing core rod
for i in range(5):                                                                         # vertebrae
    y0 = 1 + i * 3
    elements.append({"from": [5.5, y0, 6.5], "to": [10.5, y0 + 2, 9.5], "faces": faces(A)})
    elements.append({"from": [7, y0 + 0.5, 9.5], "to": [9, y0 + 1.5, 9.7], "faces": faces(B)})  # light on the back
elements.append({"from": [4.5, 14.5, 6], "to": [11.5, 16, 10], "faces": faces(D)})        # top plate
elements.append({"from": [10.5, 4, 7.5], "to": [13.5, 13, 8.5],                           # right fin
                 "rotation": {"origin": [10.5, 8, 8], "axis": "y", "angle": 22.5}, "faces": faces(C)})
elements.append({"from": [2.5, 4, 7.5], "to": [5.5, 13, 8.5],                             # left fin
                 "rotation": {"origin": [5.5, 8, 8], "axis": "y", "angle": -22.5}, "faces": faces(C)})

# 'head' is the important one: it slides the rig down from the head to the upper spine and back
# behind the torso. Tweak translation (y = height, z = distance behind) if it looks off in game.
files["assets/utilitypack/models/item/sandevistan.json"] = js({
    "textures": {"0": "utilitypack:item/sandevistan", "particle": "utilitypack:item/sandevistan"},
    "elements": elements,
    "display": {
        "head": {"rotation": [0, 0, 0], "translation": [0, -14.4, 7.2], "scale": [1, 1, 1]},
        "gui": {"rotation": [25, 200, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 1], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_lefthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 1], "scale": [0.5, 0.5, 0.5]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "firstperson_lefthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    }})
files["assets/minecraft/models/item/carved_pumpkin.json"] = js({
    "parent": "minecraft:block/carved_pumpkin",
    "overrides": [{"predicate": {"custom_model_data": CMD_IMPLANT},
                   "model": "utilitypack:item/sandevistan"}]})

# the implant is a carved pumpkin underneath: hide the pumpkin screen overlay
files["assets/minecraft/textures/misc/pumpkinblur.png"] = png(Image.new("RGBA", (256, 256), (0, 0, 0, 0)))

# ---------------------------------------------------------------- names
files["assets/utilitypack/lang/en_us.json"] = js({"enchantment.utilitypack.auto_smelt": "Auto Smelt"})

# ---------------------------------------------------------------- zip (fixed timestamps so the sha1 is stable)
with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
    for name in sorted(files):
        zi = zipfile.ZipInfo(name, date_time=(2024, 1, 1, 0, 0, 0))
        zi.compress_type = zipfile.ZIP_DEFLATED
        z.writestr(zi, files[name])
sha = hashlib.sha1(open(OUT, "rb").read()).hexdigest()
print("wrote", os.path.normpath(OUT)); print("sha1", sha)
