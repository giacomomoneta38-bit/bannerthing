package com.example.bannerimages.net;

import com.example.bannerimages.BannerCommand;
import com.example.bannerimages.EditSessions;
import com.example.bannerimages.image.ImageProcessor;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Client -> server: the editor was closed, either with a crop to apply or cancelled. */
public final class ApplyEditPacket {
    private final String sessionId;
    private final boolean apply;
    private final float cx;
    private final float cy;
    private final float zx;
    private final float zy;

    public ApplyEditPacket(String sessionId, boolean apply, float cx, float cy, float zx, float zy) {
        this.sessionId = sessionId;
        this.apply = apply;
        this.cx = cx;
        this.cy = cy;
        this.zx = zx;
        this.zy = zy;
    }

    public static ApplyEditPacket cancel(String sessionId) {
        return new ApplyEditPacket(sessionId, false, 0.5F, 0.5F, 1F, 1F);
    }

    public static void encode(ApplyEditPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.sessionId, 64);
        buf.writeBoolean(msg.apply);
        buf.writeFloat(msg.cx);
        buf.writeFloat(msg.cy);
        buf.writeFloat(msg.zx);
        buf.writeFloat(msg.zy);
    }

    public static ApplyEditPacket decode(FriendlyByteBuf buf) {
        return new ApplyEditPacket(buf.readUtf(64), buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    public static void handle(ApplyEditPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) return;
            // A session only exists if this player ran /banner <url> gui, so it doubles as the permission check.
            EditSessions.Session session = EditSessions.take(player.getUUID(), msg.sessionId);
            if (!msg.apply) return;
            if (session == null) {
                player.sendSystemMessage(Component.literal("That editor session expired. Run /banner again.")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            BannerCommand.finishEdit(player, session, new ImageProcessor.Crop(msg.cx, msg.cy, msg.zx, msg.zy));
        });
        c.setPacketHandled(true);
    }
}
