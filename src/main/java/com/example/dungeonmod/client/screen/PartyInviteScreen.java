package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.network.PartyInvitePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Client-side invite picker: lists online players (from the client's player tab list)
 * with a search box; clicking a name invites them to the player's party.
 */
public class PartyInviteScreen extends Screen {

    private final Screen parent;
    private EditBox searchBox;
    private final List<String> all = new ArrayList<>();
    private final List<String> filtered = new ArrayList<>();
    private int scroll = 0;
    private static final int ROWS = 9;
    private static final int ROW_H = 14;

    private int left, top;
    private final int w = 220, h = 200;

    public PartyInviteScreen(Screen parent) {
        super(Component.literal("Inviter un joueur"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (this.width - w) / 2;
        top = (this.height - h) / 2;

        // Build the online-player list from the client connection (excludes self).
        all.clear();
        Minecraft mc = Minecraft.getInstance();
        String self = mc.player != null ? mc.player.getGameProfile().getName() : "";
        if (mc.getConnection() != null) {
            for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
                String n = info.getProfile().getName();
                if (n != null && !n.equalsIgnoreCase(self)) all.add(n);
            }
        }
        all.sort(String.CASE_INSENSITIVE_ORDER);

        searchBox = new EditBox(this.font, left + 10, top + 24, w - 20, 18, Component.literal("search"));
        searchBox.setHint(Component.literal("rechercher un joueur..."));
        searchBox.setResponder(s -> applyFilter(s));
        addRenderableWidget(searchBox);

        addRenderableWidget(Button.builder(Component.literal("▲"), b -> scroll(-1))
                .bounds(left + w - 30, top + 48, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> scroll(1))
                .bounds(left + w - 30, top + h - 50, 20, 16).build());
        addRenderableWidget(Button.builder(Component.literal("Fermer"), b -> onClose())
                .bounds(left + 10, top + h - 26, w - 20, 18).build());

        applyFilter("");
        setInitialFocus(searchBox);
    }

    private void applyFilter(String q) {
        filtered.clear();
        String needle = q.toLowerCase(Locale.ROOT).trim();
        for (String n : all) if (needle.isEmpty() || n.toLowerCase(Locale.ROOT).contains(needle)) filtered.add(n);
        scroll = 0;
    }

    private void scroll(int d) {
        int max = Math.max(0, filtered.size() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll + d));
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll(sy > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int lt = top + 50;
        for (int i = 0; i < ROWS; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            int y = lt + i * ROW_H;
            if (mx >= left + 10 && mx <= left + w - 34 && my >= y && my < y + ROW_H) {
                String name = filtered.get(idx);
                PacketDistributor.sendToServer(new PartyInvitePayload(name));
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float pt) {
        // Override to nothing → no vanilla blur / dark pause-menu overlay.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
        // Draw our opaque panel first, then the widgets (super.render won't blur now).
        DungeonGuiStyle.panel(g, left, top, w, h, "§dInviter un joueur");
        super.render(g, mouseX, mouseY, pt);

        int lt = top + 50;
        if (filtered.isEmpty()) {
            g.drawString(this.font, Component.literal("§8(aucun joueur)"), left + 12, lt, 0x888888, false);
        } else {
            for (int i = 0; i < ROWS; i++) {
                int idx = scroll + i;
                if (idx >= filtered.size()) break;
                int y = lt + i * ROW_H;
                boolean hover = mouseX >= left + 10 && mouseX <= left + w - 34 && mouseY >= y && mouseY < y + ROW_H;
                g.drawString(this.font, Component.literal((hover ? "§a➤ " : "§7• ") + filtered.get(idx)),
                        left + 12, y + 2, hover ? 0x55FF55 : 0xCCCCCC, false);
            }
        }
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
