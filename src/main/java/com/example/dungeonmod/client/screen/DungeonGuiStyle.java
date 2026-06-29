package com.example.dungeonmod.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * Shared drawing helpers for DungeonMod GUIs, for a consistent, nicer look.
 * Everything uses solid/gradient fills (no external textures) so it renders fine
 * in any environment.
 */
public final class DungeonGuiStyle {
    private DungeonGuiStyle() {}

    // Palette (ARGB).
    public static final int BG        = 0xFF1A1326; // deep purple panel (opaque)
    public static final int BG_HEADER = 0xFF2A1E40; // header bar
    public static final int BORDER    = 0xFF8A6CE0; // light purple border
    public static final int BORDER_DK = 0xFF3A2A5E; // dark inner border
    public static final int SLOT_BG   = 0xFF373042;
    public static final int SLOT_EDGE = 0xFF8B8B8B;

    /** Draw a framed panel with a header bar + title. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, String title) {
        // Body.
        g.fill(x, y, x + w, y + h, BG);
        // Header bar.
        g.fill(x, y, x + w, y + 14, BG_HEADER);
        // Outer border.
        drawBorder(g, x, y, w, h, BORDER);
        // Inner subtle border.
        drawBorder(g, x + 1, y + 1, w - 2, h - 2, BORDER_DK);
        // Title.
        if (title != null) {
            g.drawString(Minecraft.getInstance().font, Component.literal(title), x + 7, y + 3, 0xFFFFFF, true);
        }
    }

    /** Draw a 1px rectangle border. */
    public static void drawBorder(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);                 // top
        g.fill(x, y + h - 1, x + w, y + h, color);         // bottom
        g.fill(x, y, x + 1, y + h, color);                 // left
        g.fill(x + w - 1, y, x + w, y + h, color);         // right
    }

    /** Draw a vanilla-ish inventory slot background. */
    public static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, SLOT_EDGE);
        g.fill(x, y, x + 16, y + 16, SLOT_BG);
    }

    /** A simple scroll thumb track on the right edge of a list area. */
    public static void scrollbar(GuiGraphics g, int x, int top, int height, int total, int visible, int scroll) {
        g.fill(x, top, x + 4, top + height, 0x40000000);
        if (total <= visible) return;
        int thumbH = Math.max(8, height * visible / total);
        int maxScroll = total - visible;
        int thumbY = top + (height - thumbH) * Math.min(scroll, maxScroll) / Math.max(1, maxScroll);
        g.fill(x, thumbY, x + 4, thumbY + thumbH, BORDER);
    }
}
