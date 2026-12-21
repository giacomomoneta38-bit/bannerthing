package com.example.utilitypack.client;

import com.example.utilitypack.net.Net;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Every party on the server. Ask to join one (or, for operators in force mode, just join it). */
public class PartyMenuScreen extends Screen {
    private static final int PER_PAGE = 5, ROW = 34;
    private final Net.PartyList list;
    private int page;

    public PartyMenuScreen(Net.PartyList list) {
        super(Component.literal(list.force() ? "Force join a party" : "Parties"));
        this.list = list;
    }

    private int top() {
        return height / 2 - (PER_PAGE * ROW) / 2 - 10;
    }

    @Override
    protected void init() {
        clearWidgets();
        int left = width / 2 - 160, y = top() + 18;
        int start = page * PER_PAGE;
        for (int i = start; i < Math.min(list.entries().size(), start + PER_PAGE); i++) {
            Net.PartyList.Entry e = list.entries().get(i);
            String label = list.force() ? (e.mine() ? "You're in it" : "Force join")
                    : e.mine() ? "Your party" : e.requested() ? "Requested" : "Ask to join";
            Button b = Button.builder(Component.literal(label), btn -> {
                Net.CHANNEL.sendToServer(new Net.PartyMenuAction(list.force(), e.name()));
                onClose();
            }).bounds(left + 320 - 86, y + 6, 82, 20).build();
            b.active = !e.mine() && (list.force() || !e.requested());
            addRenderableWidget(b);
            y += ROW;
        }
        int pages = Math.max(1, (list.entries().size() + PER_PAGE - 1) / PER_PAGE);
        int by = top() + 22 + PER_PAGE * ROW;
        Button prev = Button.builder(Component.literal("<"), b -> {
            page--;
            init();
        }).bounds(width / 2 - 60, by, 20, 20).build();
        prev.active = page > 0;
        Button next = Button.builder(Component.literal(">"), b -> {
            page++;
            init();
        }).bounds(width / 2 + 40, by, 20, 20).build();
        next.active = page < pages - 1;
        addRenderableWidget(prev);
        addRenderableWidget(next);
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose()).bounds(width / 2 - 40, by + 24, 80, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        renderBackground(g);
        int left = width / 2 - 160, y = top();
        g.drawCenteredString(font, title, width / 2, y, list.force() ? 0xFFFF6060 : 0xFFFFFFFF);
        y += 18;
        if (list.entries().isEmpty()) g.drawCenteredString(font, "No parties yet. Make one with /party create <name>.", width / 2, y + 30, 0xFFAAAAAA);
        int start = page * PER_PAGE;
        for (int i = start; i < Math.min(list.entries().size(), start + PER_PAGE); i++) {
            Net.PartyList.Entry e = list.entries().get(i);
            g.fill(left, y, left + 320, y + ROW - 2, 0xC0000000);
            int c = e.mine() ? 0xFF00C2FF : 0xFFFFFFFF;
            g.fill(left, y, left + 320, y + 1, c);
            g.fill(left, y + ROW - 3, left + 320, y + ROW - 2, c);
            g.fill(left, y, left + 1, y + ROW - 2, c);
            g.fill(left + 319, y, left + 320, y + ROW - 2, c);
            g.drawString(font, e.name(), left + 6, y + 5, 0xFFFFFFFF, true);
            String members = e.members();
            int maxW = 220;
            if (font.width(members) > maxW) members = font.plainSubstrByWidth(members, maxW - font.width("...")) + "...";
            g.drawString(font, "\u2605 " + e.leader() + "   " + members, left + 6, y + 18, 0xFFA0A0A0, false);
            y += ROW;
        }
        int pages = Math.max(1, (list.entries().size() + PER_PAGE - 1) / PER_PAGE);
        g.drawCenteredString(font, (page + 1) + " / " + pages, width / 2, top() + 28 + PER_PAGE * ROW, 0xFFCCCCCC);
        super.render(g, mx, my, partial);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
