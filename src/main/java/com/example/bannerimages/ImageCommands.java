package com.example.bannerimages;

import com.example.bannerimages.image.ImageDownloader;
import com.example.bannerimages.image.ImageException;
import com.example.bannerimages.image.ImageProcessor;
import com.example.bannerimages.net.BannerNetwork;
import com.example.bannerimages.net.OpenEditorPacket;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * /banner   &lt;url&gt; [fit|fill|stretch|gui]
 * /painting &lt;url&gt; [WxH] [fit|fill|stretch|gui]
 * /map      &lt;url&gt; [WxH] [fit|fill|stretch|gui] [nodither]
 * /banner list, /banner give &lt;id&gt;
 */
public final class ImageCommands {
    private static final Pattern SIZE = Pattern.compile("^(\\d{1,2})[x\u00d7](\\d{1,2})$");

    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "BannerImages-Worker");
        t.setDaemon(true);
        return t;
    });

    /** Finishes the delivery on the server thread. */
    private interface Delivery {
        void deliver(ServerPlayer player);
    }

    /** Work done off the server thread. */
    private interface Job {
        Delivery run() throws ImageException, IOException;
    }

    /** Everything typed after the URL. */
    private record Options(String url, ImageProcessor.Mode mode, boolean gui, boolean dither, int w, int h,
                           boolean pillow, boolean lock) {}

    private ImageCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("banner")
                .requires(src -> src.hasPermission(BannerConfig.permissionLevel()))
                .then(Commands.literal("list").executes(ImageCommands::list))
                .then(Commands.literal("give")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        ImageStore.list().stream().limit(50).toList(), b))
                                .executes(ImageCommands::give)))
                .then(Commands.argument("url", StringArgumentType.greedyString())
                        .executes(ctx -> start(ctx, ProductRequest.Kind.BANNER))));
        dispatcher.register(Commands.literal("bed")
                .requires(src -> src.hasPermission(BannerConfig.permissionLevel()))
                .then(Commands.literal("give")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        ImageStore.list().stream().limit(50).toList(), b))
                                .executes(ImageCommands::giveBed)))
                .then(Commands.argument("url", StringArgumentType.greedyString())
                        .executes(ctx -> start(ctx, ProductRequest.Kind.BED))));
        dispatcher.register(Commands.literal("painting")
                .requires(src -> src.hasPermission(BannerConfig.permissionLevel()))
                .then(Commands.argument("url", StringArgumentType.greedyString())
                        .executes(ctx -> start(ctx, ProductRequest.Kind.PAINTING))));
        dispatcher.register(Commands.literal("map")
                .requires(src -> src.hasPermission(BannerConfig.permissionLevel()))
                .then(Commands.argument("url", StringArgumentType.greedyString())
                        .executes(ctx -> start(ctx, ProductRequest.Kind.MAP))));
    }

    // ------------------------------------------------------------------ parsing

    private static Options parse(String raw, ProductRequest.Kind kind) throws CommandSyntaxException {
        String[] tokens = raw.trim().split("\\s+");
        ImageProcessor.Mode mode = ImageProcessor.Mode.FIT;
        boolean gui = false;
        boolean dither = true;
        boolean pillow = false;
        boolean lock = false;
        int w = 0;
        int h = 0;
        for (int i = 1; i < tokens.length; i++) {
            String t = tokens[i].toLowerCase(Locale.ROOT);
            Matcher size = SIZE.matcher(t);
            if (t.equals("gui")) {
                gui = true;
            } else if (t.equals("pillow")) {
                if (kind != ProductRequest.Kind.BED) throw error("'pillow' only applies to /bed.");
                pillow = true;
            } else if (t.equals("lock")) {
                if (kind != ProductRequest.Kind.BED) throw error("'lock' only applies to /bed.");
                lock = true;
                pillow = true; // locking to the blanket only means something when the pillow is covered
            } else if (t.equals("nodither")) {
                if (kind != ProductRequest.Kind.MAP) throw error("'nodither' only applies to /map.");
                dither = false;
            } else if (size.matches()) {
                if (kind == ProductRequest.Kind.BANNER) throw error("Banners have a fixed shape, so there's no size option.");
                if (kind == ProductRequest.Kind.BED) throw error("Beds have a fixed shape, so there's no size option.");
                w = Integer.parseInt(size.group(1));
                h = Integer.parseInt(size.group(2));
            } else if (ImageProcessor.Mode.parse(t) != null) {
                mode = ImageProcessor.Mode.parse(t);
            } else {
                throw error("Unknown option '" + tokens[i] + "'.");
            }
        }

        if (kind == ProductRequest.Kind.MAP) {
            if (w == 0) {
                w = 1;
                h = 1;
            }
            int max = BannerConfig.maxMapGrid();
            if (w < 1 || h < 1 || w > max || h > max) throw error("Map grids can be up to " + max + "x" + max + ".");
        } else if (kind == ProductRequest.Kind.PAINTING && w != 0) {
            if (PaintingData.find(w, h).isEmpty()) {
                throw error("There's no " + w + "x" + h + " painting. Sizes: " + PaintingData.describeSizes() + ".");
            }
        }
        return new Options(tokens[0], mode, gui, dither, w, h, pillow, lock);
    }

    // ------------------------------------------------------------------ flow

    private static int start(CommandContext<CommandSourceStack> ctx, ProductRequest.Kind kind) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!ImageStore.isReady()) throw error("Image storage isn't ready yet.");
        Options o = parse(StringArgumentType.getString(ctx, "url"), kind);
        if (o.gui() && !BannerNetwork.CHANNEL.isRemotePresent(player.connection.connection)) {
            throw error("The editor needs the Banner Images mod installed on your client.");
        }

        final MinecraftServer server = ctx.getSource().getServer();
        final String uploader = player.getGameProfile().getName();
        final ProductRequest base = kind == ProductRequest.Kind.BANNER ? ProductRequest.banner()
                : kind == ProductRequest.Kind.BED ? ProductRequest.bed(o.pillow(), o.lock())
                : new ProductRequest(kind, o.w(), o.h(), o.dither());

        ctx.getSource().sendSuccess(() -> Component.literal("Downloading image...").withStyle(ChatFormatting.GRAY), false);

        if (o.gui()) {
            CompletableFuture.supplyAsync(() -> {
                try {
                    byte[] data = ImageDownloader.download(o.url(), BannerConfig.maxDownloadBytes(),
                            BannerConfig.allowPrivateAddresses());
                    return new Fetched(data, resolve(base, data), ImageProcessor.preview(data));
                } catch (ImageException e) {
                    throw new RuntimeException(e.getMessage(), e);
                }
            }, WORKERS).whenComplete((f, err) -> server.execute(() -> {
                if (err != null) {
                    reportFailure(player, err);
                    return;
                }
                String sessionId = EditSessions.open(player.getUUID(), f.source(), o.url(), f.request());
                ImageProcessor.Target t = f.request().target();
                ProductRequest r = f.request();
                String title = switch (r.kind()) {
                    case BANNER -> "Banner";
                    case BED -> "Bed";
                    case PAINTING -> "Painting " + r.w() + "x" + r.h() + " blocks";
                    case MAP -> r.w() * r.h() == 1 ? "Map" : "Maps " + r.w() + "x" + r.h();
                };
                BannerNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                        new OpenEditorPacket(sessionId, f.preview(), t.w(), t.h(), title,
                                r.kind() == ProductRequest.Kind.BED, r.pillow(), r.lock()));
            }));
        } else {
            runJob(player, o.url(), () -> {
                byte[] data = ImageDownloader.download(o.url(), BannerConfig.maxDownloadBytes(),
                        BannerConfig.allowPrivateAddresses());
                return produce(resolve(base, data), data, o.mode(), null, o.url(), uploader);
            });
        }
        return 1;
    }

    private record Fetched(byte[] source, ProductRequest request, byte[] preview) {}

    /** Called when the player presses Done in the editor. */
    public static void finishEdit(ServerPlayer player, EditSessions.Session session, ImageProcessor.Crop crop,
                                  boolean pillow, boolean lock) {
        player.sendSystemMessage(Component.literal("Rendering...").withStyle(ChatFormatting.GRAY));
        String uploader = player.getGameProfile().getName();
        ProductRequest req = session.request().kind() == ProductRequest.Kind.BED
                ? ProductRequest.bed(pillow, lock) : session.request();
        runJob(player, session.url(), () ->
                produce(req, session.source(), null, crop, session.url(), uploader));
    }

    /** Paintings without a size pick the one whose shape best matches the image. */
    private static ProductRequest resolve(ProductRequest req, byte[] data) throws ImageException {
        if (req.kind() == ProductRequest.Kind.PAINTING && req.w() == 0) {
            int[] d = ImageProcessor.dimensions(data);
            PaintingData.Size size = PaintingData.auto(d[0], d[1]);
            return new ProductRequest(ProductRequest.Kind.PAINTING, size.w(), size.h(), true);
        }
        return req;
    }

    /** Renders the picture and prepares how to hand it over. Runs on a worker thread. */
    private static Delivery produce(ProductRequest req, byte[] source, ImageProcessor.Mode mode,
                                    ImageProcessor.Crop crop, String url, String uploader)
            throws ImageException, IOException {
        ImageProcessor.Target target = req.target();

        if (req.kind() == ProductRequest.Kind.MAP) {
            BufferedImage canvas = crop != null
                    ? ImageProcessor.renderCanvas(source, crop, target)
                    : ImageProcessor.renderCanvas(source, mode, target);
            byte[][] tiles = MapMaker.quantize(canvas, req.dither());
            return player -> {
                int n = MapMaker.give(player, tiles, req.w(), req.h());
                BannerImages.LOGGER.info("{} made {} map(s) from {}", uploader, n, url);
                player.sendSystemMessage(Component.literal(n == 1
                        ? "Map added to your inventory."
                        : n + " maps added to your inventory, left to right then top to bottom. "
                        + "Put them in item frames to build the picture.").withStyle(ChatFormatting.GREEN));
            };
        }

        byte[] png = crop != null
                ? ImageProcessor.normalize(source, crop, target, req.frame())
                : ImageProcessor.normalize(source, mode, target, req.frame());
        String id = ImageStore.save(png, url, uploader);

        if (req.kind() == ProductRequest.Kind.PAINTING) {
            PaintingData.Size size = PaintingData.find(req.w(), req.h())
                    .orElseThrow(() -> new ImageException("There's no " + req.w() + "x" + req.h() + " painting."));
            return player -> {
                BannerImages.LOGGER.info("{} saved painting image {} from {}", uploader, id, url);
                give(player, PaintingData.createItem(id, size.variant()));
                player.sendSystemMessage(Component.literal("Painting added to your inventory. It needs a free "
                        + size.w() + "x" + size.h() + " wall space.").withStyle(ChatFormatting.GREEN));
            };
        }

        if (req.kind() == ProductRequest.Kind.BED) {
            return player -> {
                BannerImages.LOGGER.info("{} saved bed image {} from {}", uploader, id, url);
                give(player, BedData.createItem(id));
                player.sendSystemMessage(Component.literal("Saved on the server as " + id.substring(0, 8)
                        + ". Bed added to your inventory.").withStyle(ChatFormatting.GREEN));
            };
        }

        return player -> {
            BannerImages.LOGGER.info("{} saved banner image {} from {}", uploader, id, url);
            give(player, BannerData.createItem(id));
            player.sendSystemMessage(Component.literal("Saved on the server as " + id.substring(0, 8)
                    + ". Banner added to your inventory.").withStyle(ChatFormatting.GREEN));
        };
    }

    /** Runs the job off the server thread, then delivers on the server thread. */
    private static void runJob(ServerPlayer player, String url, Job job) {
        final MinecraftServer server = player.getServer();
        CompletableFuture.supplyAsync(() -> {
            try {
                return job.run();
            } catch (ImageException e) {
                throw new RuntimeException(e.getMessage(), e);
            } catch (IOException e) {
                BannerImages.LOGGER.error("Could not save image", e);
                throw new RuntimeException("The server couldn't save the image.", e);
            }
        }, WORKERS).whenComplete((delivery, err) -> server.execute(() -> {
            if (err != null) {
                reportFailure(player, err);
                return;
            }
            delivery.deliver(player);
        }));
    }

    private static void reportFailure(ServerPlayer player, Throwable err) {
        Throwable cause = err.getCause() != null ? err.getCause() : err;
        if (!(cause instanceof RuntimeException) || cause.getMessage() == null) {
            BannerImages.LOGGER.error("Unexpected failure", cause);
        }
        player.sendSystemMessage(Component.literal("Failed: "
                + (cause.getMessage() == null ? "unexpected error" : cause.getMessage()))
                .withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------------ banner list / give

    private static int giveBed(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String query = StringArgumentType.getString(ctx, "id");
        String id = ImageStore.resolve(query).orElseThrow(() ->
                error("No single stored image matches '" + query + "'. Try /banner list."));
        give(player, BedData.createItem(id));
        ctx.getSource().sendSuccess(() -> Component.literal("Gave you a bed for image " + id.substring(0, 8))
                .withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String query = StringArgumentType.getString(ctx, "id");
        String id = ImageStore.resolve(query).orElseThrow(() ->
                error("No single stored image matches '" + query + "'. Try /banner list."));
        give(player, BannerData.createItem(id));
        ctx.getSource().sendSuccess(() -> Component.literal("Gave you a banner for image " + id.substring(0, 8))
                .withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        List<String> ids = ImageStore.list();
        if (ids.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("No banner images stored yet. Use /banner <url>."), false);
            return 0;
        }
        MutableComponent msg = Component.literal("Stored images (click to get a banner):").withStyle(ChatFormatting.GOLD);
        for (String id : ids.stream().limit(30).toList()) {
            msg.append("\n ").append(Component.literal(id.substring(0, 8)).withStyle(s -> s
                    .withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/banner give " + id))));
        }
        if (ids.size() > 30) msg.append("\n ... and " + (ids.size() - 30) + " more");
        ctx.getSource().sendSuccess(() -> msg, false);
        return ids.size();
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }
}
