package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.network.PartyKickPayload;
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
 * Party kick-vote GUI:
 *  - pick a target (searchable online-player list),
 *  - choose a reason (AFK / Troll) — required,
 *  - start the vote; or cast YES/NO on an ongoing vote.
 * The server validates party membership and the unanimity rule.
 */
public class PartyKickScreen extends Screen {

    private final Screen parent;
    private EditBox searchBox;
    private final List<String> all = new ArrayList<>();
    private final List<String> filtered = new ArrayList<>();
    private int scroll = 0;
    private static final int ROWS = 7;
    private static final int ROW_H = 14;

    private String selected = "";
    private String reason = ""; // "afk" or "troll"

    private int left, top;
    private final int w = 240, h = 220;

    public PartyKickScreen(Screen parent) {
        super(Component.literal("Vote d'exclusion"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        left = (this.width - w) / 2;
        top = (this.height - h) / 2;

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
        searchBox.setHint(Component.literal("rechercher la cible..."));
        searchBox.setResponder(this::applyFilter);
        addRenderableWidget(searchBox);

        // Reason buttons.
        addRenderableWidget(Button.builder(Component.literal("Raison : AFK"), b -> { reason = "afk"; })
                .bounds(left + 10, top + h - 74, 105, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Raison : Troll"), b -> { reason = "troll"; })
                .bounds(left + 125, top + h - 74, 105, 18).build());

        // Start vote.
        addRenderableWidget(Button.builder(Component.literal("§cLancer le vote"), b -> startVote())
                .bounds(left + 10, top + h - 52, 220, 18).build());

        // Cast vote on an ongoing one.
        addRenderableWidget(Button.builder(Component.literal("§aVoter OUI"), b -> cast(true))
                .bounds(left + 10, top + h - 30, 105, 18).build());
        addRenderableWidget(Button.builder(Component.literal("§cVoter NON"), b -> cast(false))
                .bounds(left + 125, top + h - 30, 105, 18).build());

        applyFilter("");
        setInitialFocus(searchBox);
    }

    private void applyFilter(String q) {
        filtered.clear();
        String needle = q.toLowerCase(Locale.ROOT).trim();
        for (String n : all) if (needle.isEmpty() || n.toLowerCase(Locale.ROOT).contains(needle)) filtered.add(n);
        scroll = 0;
    }

    private void startVote() {
        if (selected.isEmpty()) return;
        if (reason.isEmpty()) return; // reason mandatory
        PacketDistributor.sendToServer(new PartyKickPayload(PartyKickPayload.START, selected, reason));
        onClose();
    }

    private void cast(boolean yes) {
        PacketDistributor.sendToServer(new PartyKickPayload(
                yes ? PartyKickPayload.YES : PartyKickPayload.NO, "", ""));
        onClose();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int max = Math.max(0, filtered.size() - ROWS);
        scroll = Math.max(0, Math.min(max, scroll + (sy > 0 ? -1 : 1)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int lt = top + 48;
        for (int i = 0; i < ROWS; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            int y = lt + i * ROW_H;
            if (mx >= left + 10 && mx <= left + w - 10 && my >= y && my < y + ROW_H) {
                selected = filtered.get(idx);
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
        DungeonGuiStyle.panel(g, left, top, w, h, "§cVote d'exclusion");
        super.render(g, mouseX, mouseY, pt);

        int lt = top + 48;
        for (int i = 0; i < ROWS; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            int y = lt + i * ROW_H;
            String n = filtered.get(idx);
            boolean sel = n.equals(selected);
            g.drawString(this.font, Component.literal((sel ? "§a➤ " : "§7• ") + n),
                    left + 12, y + 2, sel ? 0x55FF55 : 0xCCCCCC, false);
        }
        g.drawString(this.font, Component.literal("§7Cible : §f" + (selected.isEmpty() ? "—" : selected)
                        + "   §7Raison : §f" + (reason.isEmpty() ? "—" : reason)),
                left + 10, top + h - 90, 0xAAAAAA, false);
    }

    @Override
    public void onClose() { Minecraft.getInstance().setScreen(parent); }

    @Override
    public boolean isPauseScreen() { return false; }
}
