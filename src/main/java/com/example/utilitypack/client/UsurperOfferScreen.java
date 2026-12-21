package com.example.utilitypack.client;

import com.example.utilitypack.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The secret offer: become the Usurper. Only the chosen player ever sees this. */
public class UsurperOfferScreen extends Screen {
    private static final String[] LINES = {
            "You have been chosen.",
            "",
            "If you accept, you become the Usurper:",
            "the hidden antagonist of the Roaring.",
            "",
            "- Your goal is to wake the Fountain of Darkness.",
            "- Work alongside the others. Never let them know.",
            "- When the Fountain wakes, you will transform into its champion.",
            "- Once accepted, the role is yours until the Roaring ends.",
            "",
            "Nobody else will be told who accepted."};
    private boolean answered;

    public UsurperOfferScreen() {
        super(Component.literal("The Usurper"));
    }

    @Override
    protected void init() {
        int y = height / 2 + 70;
        addRenderableWidget(Button.builder(Component.literal("Accept").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), b -> answer(true))
                .bounds(width / 2 - 104, y, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Decline"), b -> answer(false))
                .bounds(width / 2 + 4, y, 100, 20).build());
    }

    private void answer(boolean yes) {
        answered = true;
        Net.CHANNEL.sendToServer(new Net.RoaringAnswer(yes));
        onClose();
    }

    @Override
    public void removed() {
        if (!answered) Net.CHANNEL.sendToServer(new Net.RoaringAnswer(false));
        super.removed();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        g.fill(0, 0, width, height, 0xF0080008);
        int top = height / 2 - 95;
        g.pose().pushPose();
        g.pose().translate(width / 2f, top, 0);
        g.pose().scale(2.5f, 2.5f, 1);
        g.drawCenteredString(font, Component.literal("THE USURPER").withStyle(ChatFormatting.BOLD), 0, 0, 0xFFB01030);
        g.pose().popPose();
        for (int i = 0; i < LINES.length; i++) {
            int col = i == 0 ? 0xFFE0E0E0 : LINES[i].startsWith("-") ? 0xFFB0A0B8 : 0xFF909090;
            g.drawCenteredString(font, LINES[i], width / 2, top + 36 + i * 11, col);
        }
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
