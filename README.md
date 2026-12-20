# Banner Images (Forge 1.20.1)

Put any picture on a real Minecraft banner:

    /banner https://example.com/cat.png            (fit: whole image, white cloth around it)
    /banner https://example.com/cat.png fill       (crop to cover the whole banner)
    /banner https://example.com/cat.png stretch    (squash to the banner shape)
    /banner https://example.com/cat.png gui        (opens an editor: drag and zoom to choose the part that shows)
    /banner list                                   (stored images, click one to get a banner)
    /banner give <id>                              (another banner of a stored image)

The server downloads the image once, converts it to a 256x512 PNG and keeps it in
`<world>/banner_images/`. After that the link is never contacted again, so dead links don't
matter, and the images are backed up with the world. `index.tsv` there records who added what.

## The editor (`gui`)
`/banner <url> gui` opens a screen with a banner-shaped frame. Drag the image to move it, scroll to
zoom (centred on the mouse). Fit / Fill / Stretch / Center are quick presets. Turn **Lock shape** off to
resize width and height separately (Shift+scroll = width, Ctrl+scroll = height). Press **Done** and the
server renders exactly that crop from the original full-size download. Needs the mod on your client.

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
