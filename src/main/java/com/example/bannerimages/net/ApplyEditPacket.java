package com.example.bannerimages.net;

import com.example.bannerimages.EditSessions;
import com.example.bannerimages.ImageCommands;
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
    private final int rot;
    private final boolean flipX;
    private final boolean flipY;
    private final int bg;
    private final boolean pillow;
    private final boolean lock;

    public ApplyEditPacket(String sessionId, boolean apply, float cx, float cy, float zx, float zy,
                           int rot, boolean flipX, boolean flipY, int bg) {
        this(sessionId, apply, cx, cy, zx, zy, rot, flipX, flipY, bg, false, false);
    }

    public ApplyEditPacket(String sessionId, boolean apply, float cx, float cy, float zx, float zy,
                           int rot, boolean flipX, boolean flipY, int bg, boolean pillow, boolean lock) {
        this.pillow = pillow;
        this.lock = lock;
        this.sessionId = sessionId;
        this.apply = apply;
        this.cx = cx;
        this.cy = cy;
        this.zx = zx;
        this.zy = zy;
        this.rot = rot;
        this.flipX = flipX;
        this.flipY = flipY;
        this.bg = bg;
    }

    public static ApplyEditPacket cancel(String sessionId) {
        return new ApplyEditPacket(sessionId, false, 0.5F, 0.5F, 1F, 1F, 0, false, false, 0xFFFFFF);
    }

    public static void encode(ApplyEditPacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.sessionId, 64);
        buf.writeBoolean(msg.apply);
        buf.writeFloat(msg.cx);
        buf.writeFloat(msg.cy);
        buf.writeFloat(msg.zx);
        buf.writeFloat(msg.zy);
        buf.writeByte(msg.rot);
        buf.writeBoolean(msg.flipX);
        buf.writeBoolean(msg.flipY);
        buf.writeInt(msg.bg);
        buf.writeBoolean(msg.pillow);
        buf.writeBoolean(msg.lock);
    }

    public static ApplyEditPacket decode(FriendlyByteBuf buf) {
        return new ApplyEditPacket(buf.readUtf(64), buf.readBoolean(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                buf.readByte(), buf.readBoolean(), buf.readBoolean(), buf.readInt(), buf.readBoolean(), buf.readBoolean());
    }

    public static void handle(ApplyEditPacket msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) return;
            // A session only exists if this player ran the command with "gui", so it doubles as the permission check.
            EditSessions.Session session = EditSessions.take(player.getUUID(), msg.sessionId);
            if (!msg.apply) return;
            if (session == null) {
                player.sendSystemMessage(Component.literal("That editor session expired. Run the command again.")
                        .withStyle(ChatFormatting.RED));
                return;
            }
            ImageCommands.finishEdit(player, session, new ImageProcessor.Crop(
                    msg.cx, msg.cy, msg.zx, msg.zy, msg.rot, msg.flipX, msg.flipY, msg.bg), msg.pillow, msg.lock);
        });
        c.setPacketHandled(true);
    }
}
