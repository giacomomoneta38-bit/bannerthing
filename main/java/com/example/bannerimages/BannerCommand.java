package com.example.bannerimages;

import com.example.bannerimages.image.ImageDownloader;
import com.example.bannerimages.image.ImageException;
import com.example.bannerimages.image.ImageProcessor;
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

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * /banner &lt;url&gt; [fit|fill|stretch]   download an image, store it, give a banner
 * /banner give &lt;id&gt;                    get another banner of an already stored image
 * /banner list                         show stored images (click one to get it)
 */
public final class BannerCommand {
    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "BannerImages-Download");
        t.setDaemon(true);
        return t;
    });

    private BannerCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("banner")
                .requires(src -> src.hasPermission(BannerConfig.permissionLevel()))
                .then(Commands.literal("list").executes(BannerCommand::list))
                .then(Commands.literal("give")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                        ImageStore.list().stream().limit(50).toList(), b))
                                .executes(BannerCommand::give)))
                .then(Commands.argument("url", StringArgumentType.greedyString())
                        .executes(BannerCommand::upload)));
    }

    private static int upload(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!ImageStore.isReady()) throw error("Image storage isn't ready yet.");

        // "<url>" or "<url> <mode>"
        String raw = StringArgumentType.getString(ctx, "url").trim();
        ImageProcessor.Mode mode = ImageProcessor.Mode.FIT;
        int space = raw.lastIndexOf(' ');
        if (space > 0) {
            ImageProcessor.Mode parsed = ImageProcessor.Mode.parse(raw.substring(space + 1));
            if (parsed == null) throw error("Unknown mode '" + raw.substring(space + 1) + "'. Use fit, fill or stretch.");
            mode = parsed;
            raw = raw.substring(0, space).trim();
        }
        final String url = raw;
        final ImageProcessor.Mode finalMode = mode;
        final MinecraftServer server = ctx.getSource().getServer();
        final String uploader = player.getGameProfile().getName();

        ctx.getSource().sendSuccess(() -> Component.literal("Downloading image...").withStyle(ChatFormatting.GRAY), false);

        CompletableFuture.supplyAsync(() -> {
            try {
                byte[] data = ImageDownloader.download(url, BannerConfig.maxDownloadBytes(),
                        BannerConfig.allowPrivateAddresses());
                byte[] png = ImageProcessor.normalize(data, finalMode);
                return ImageStore.save(png, url, uploader);
            } catch (ImageException e) {
                throw new RuntimeException(e.getMessage(), e);
            } catch (IOException e) {
                BannerImages.LOGGER.error("Could not save banner image", e);
                throw new RuntimeException("The server couldn't save the image.", e);
            }
        }, WORKERS).whenComplete((id, err) -> server.execute(() -> {
            if (err != null) {
                Throwable cause = err.getCause() != null ? err.getCause() : err;
                if (!(cause instanceof RuntimeException) || cause.getMessage() == null) {
                    BannerImages.LOGGER.error("Unexpected banner failure", cause);
                }
                player.sendSystemMessage(Component.literal("Banner failed: "
                        + (cause.getMessage() == null ? "unexpected error" : cause.getMessage()))
                        .withStyle(ChatFormatting.RED));
                return;
            }
            BannerImages.LOGGER.info("{} saved banner image {} from {}", uploader, id, url);
            giveBanner(player, id);
            player.sendSystemMessage(Component.literal("Saved on the server as " + id.substring(0, 8)
                    + ". Banner added to your inventory.").withStyle(ChatFormatting.GREEN));
        }));
        return 1;
    }

    private static int give(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        String query = StringArgumentType.getString(ctx, "id");
        String id = ImageStore.resolve(query).orElseThrow(() ->
                error("No single stored image matches '" + query + "'. Try /banner list."));
        giveBanner(player, id);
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
        MutableComponent msg = Component.literal("Stored images (click to get one):").withStyle(ChatFormatting.GOLD);
        for (String id : ids.stream().limit(30).toList()) {
            msg.append("\n ").append(Component.literal(id.substring(0, 8)).withStyle(s -> s
                    .withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/banner give " + id))));
        }
        if (ids.size() > 30) msg.append("\n ... and " + (ids.size() - 30) + " more");
        ctx.getSource().sendSuccess(() -> msg, false);
        return ids.size();
    }

    private static void giveBanner(ServerPlayer player, String id) {
        ItemStack stack = BannerData.createItem(id);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }

    private static CommandSyntaxException error(String message) {
        return new SimpleCommandExceptionType(Component.literal(message)).create();
    }
}
