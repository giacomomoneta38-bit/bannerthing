# Custom Images (Forge 1.20.1)

Put any picture on a real Minecraft banner, painting or map. The server downloads the image once and
keeps its own copy, so dead links don't matter.

    /banner   <url> [fit|fill|stretch|gui]
    /painting <url> [WxH] [fit|fill|stretch|gui]       e.g. /painting https://.../cat.png 4x3
    /map      <url> [WxH] [fit|fill|stretch|gui] [nodither]   e.g. /map https://.../wall.png 3x2
    /banner list        stored banner images (click one to get another banner)
    /banner give <id>

- **fit** (default) shows the whole image with white around it; **fill** crops to cover; **stretch** squashes.
- **gui** opens an editor where you drag and zoom to choose what shows (see below).
- **/painting** gives a vanilla painting item that shows your image. Size is in blocks and must be a size that
  exists (1x1, 2x1, 1x2, 2x2, 4x2, 4x3, 4x4, ...). Leave it out and the size closest to your image's shape is used.
  It needs a free wall space of that size. Needs the mod on clients (vanilla clients see a normal painting).
- **/map** gives locked filled maps using Minecraft's map colours (dithered so photos look right; `nodither` turns
  that off). `3x2` makes 6 maps, handed over left to right then top to bottom, to put in item frames. Works on
  vanilla clients with no mod. Max grid is set by `maxMapGrid` (default 4).

Banner and painting images are stored in `<world>/banner_images/` (backed up with the world); `index.tsv` there records
who added what. Maps live in the world's normal map data.

## The editor (`gui`)
Add `gui` to `/banner`, `/painting` or `/map` to open the editor. The frame in the middle has the shape of the finished
picture, and the part of the image that will be cut off is shown dimmed. Hover any button or slider for a tooltip.

- **Presets:** Fit, Fill, Stretch.
- **Size & position:** drag the image, scroll to zoom (towards the mouse), or use the sliders. *Lock shape* off lets you set
  width and height separately.
- **Rotate & flip:** 90 degree turns and mirroring.
- **Background:** colour used for any space the image doesn't cover (and behind transparent images).
- **View:** thirds grid, dim/hide the cut-off part. **Reset all** undoes everything.
- **Keys:** arrows nudge (Shift = faster), + / - zoom, G grid, R reset, Enter create, Esc cancel.

Press **Create** and the server renders exactly what you see from the original full-size download.
The editor needs the mod on your client.

## Build
Needs JDK 17 and internet access to maven.minecraftforge.net.

    ./gradlew build            # jar ends up in build/libs/
    ./gradlew runClient        # test in a dev client
    ./gradlew runServer

## Install
Put the jar in `mods/` on the server **and** on every player's client. Players without the mod can
still join; they just see plain white banners.

## Config (`config/bannerimages-common.toml`)
- `permissionLevel` (default 2 = ops). Set to 0 to let everyone use /banner.
- `maxDownloadMb` (default 10)
- `maxMapGrid` (default 4)
- `allowPrivateAddresses` (default false: blocks links to localhost/LAN so players can't probe your network)

## How it works
- The image id (hash) is stored in the banner's `BlockEntityTag.ForgeData.BannerImage`, so it
  saves with the world, syncs to clients, and is copied onto the dropped item when broken
  (global loot modifier).
- Clients request unknown ids from the server over a mod channel and cache them as textures.
- The vanilla banner renderer is replaced by one that delegates to vanilla unless the banner has an image.

## Known limits
- The banner *item* (in hand / inventory) still looks like a plain white banner; the image shows once placed.
  The item's name and lore show the image id.
- Animated GIFs use the first frame. WebP isn't supported by Java's ImageIO.

## Beds (new in 1.4.0)
`/bed <url> [fit|fill|stretch|gui]` gives you a white bed whose blanket shows the image (the pillow is left alone).
`gui` opens the same editor as banners, with a bed-shaped frame (16 x 26, the blanket).
`/bed give <id>` makes a bed from an image already stored on the server (see `/banner list`).
Breaking the bed drops it with its image. Clients need the mod to see the image; others see a plain white bed.
