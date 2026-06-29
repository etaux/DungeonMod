package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.menu.SpawnerConfigMenu;
import com.example.dungeonmod.network.SetSpawnerConfigPayload;
import com.example.dungeonmod.network.SpawnerMobPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Admin config GUI for a Dungeon Spawner.
 *  - Numeric fields: mobs/wave, number of waves (0=∞), interval (seconds), range.
 *  - A searchable, scrollable list of ALL registered entity types (incl. modded):
 *    click a mob to ADD it (or REMOVE it if already selected).
 *  - The currently selected mobs are shown at the bottom.
 */
public class SpawnerConfigScreen extends AbstractContainerScreen<SpawnerConfigMenu> {

    private EditBox perWaveBox, waveCountBox, intervalBox, rangeBox, searchBox;

    /** Full id list (sorted), built once from the registry. */
    private final List<String> allMobs = new ArrayList<>();
    /** Filtered ids matching the current search. */
    private final List<String> filtered = new ArrayList<>();

    private int scroll = 0;          // index of first visible row
    private static final int VISIBLE_ROWS = 8;
    private static final int ROW_H = 11;
    private static final int CONFIGURED_ROWS = 9;       // configured-mobs list rows
    private static final int CONFIGURED_TOP = 116;      // relative Y of the configured list
    private int absMouseX = -1, absMouseY = -1;         // absolute mouse (for hover==click)

    public SpawnerConfigScreen(SpawnerConfigMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 320;
        this.imageHeight = 232;
        buildMobList();
    }

    private void buildMobList() {
        allMobs.clear();
        // EasyNPC "world" presets first (prefixed "npc:"), sent by the server.
        for (String preset : menu.npcPresets) {
            allMobs.add(com.example.dungeonmod.integration.EasyNpcIntegration.entryFor(preset));
        }
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            // Only spawnable living mobs (skip MISC like items/projectiles).
            if (type.getCategory() == MobCategory.MISC) continue;
            var key = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (key != null) allMobs.add(key.toString());
        }
        allMobs.sort(String.CASE_INSENSITIVE_ORDER);
        applyFilter("");
    }

    private void applyFilter(String q) {
        filtered.clear();
        String needle = q.toLowerCase(Locale.ROOT).trim();
        for (String id : allMobs) {
            if (needle.isEmpty() || id.toLowerCase(Locale.ROOT).contains(needle)) filtered.add(id);
        }
        scroll = 0;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        perWaveBox  = field(left + 120, top + 22, String.valueOf(menu.getMobsPerWave()));
        waveCountBox = field(left + 120, top + 40, String.valueOf(menu.getWaveCount()));
        intervalBox = field(left + 120, top + 58, fmt(menu.getWaveIntervalTicks() / 20.0));
        rangeBox    = field(left + 120, top + 76, fmt(menu.getSpawnRange()));

        addRenderableWidget(Button.builder(Component.literal("Appliquer réglages"), b -> applyConfig())
                .bounds(left + 200, top + 40, 110, 18).build());

        // Search box for the mob list (right column).
        searchBox = new EditBox(this.font, left + 168, top + 98, 142, 16, Component.literal("search"));
        searchBox.setHint(Component.literal("rechercher un mob..."));
        searchBox.setResponder(this::applyFilter);
        addRenderableWidget(searchBox);

        // Scroll buttons.
        addRenderableWidget(Button.builder(Component.literal("▲"), b -> scrollBy(-1))
                .bounds(left + 296, top + 118, 14, 14).build());
        addRenderableWidget(Button.builder(Component.literal("▼"), b -> scrollBy(VISIBLE_ROWS))
                .bounds(left + 296, top + 210, 14, 14).build());
    }

    private EditBox field(int x, int y, String value) {
        EditBox e = new EditBox(this.font, x, y, 60, 16, Component.literal("v"));
        e.setMaxLength(8);
        e.setValue(value);
        addRenderableWidget(e);
        return e;
    }

    private void scrollBy(int delta) {
        int max = Math.max(0, filtered.size() - VISIBLE_ROWS);
        scroll = Math.max(0, Math.min(max, scroll + delta));
    }

    private void applyConfig() {
        int perWave = parseInt(perWaveBox.getValue(), 3);
        int waves = parseInt(waveCountBox.getValue(), 5);
        double seconds = parseDouble(intervalBox.getValue(), 10.0);
        double range = parseDouble(rangeBox.getValue(), 4.0);
        int intervalTicks = Math.max(20, (int) Math.round(seconds * 20.0));
        PacketDistributor.sendToServer(new SetSpawnerConfigPayload(
                menu.getPos(), perWave, waves, intervalTicks, range));
    }

    /** Click a list row → toggle that mob (add if absent, remove if present). */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        int lt = top + 118;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            int y = lt + i * ROW_H;
            if (mouseX >= left + 168 && mouseX <= left + 292 && mouseY >= y && mouseY < y + ROW_H) {
                String id = filtered.get(idx);
                boolean selected = menu.getMobs().contains(id);
                PacketDistributor.sendToServer(new SpawnerMobPayload(menu.getPos(), id, !selected));
                return true;
            }
        }

        // Configured-mobs list (left/bottom): click a row → copy its id to clipboard.
        List<String> mobs = menu.getMobs();
        int ct = top + CONFIGURED_TOP;
        for (int i = 0; i < Math.min(CONFIGURED_ROWS, mobs.size()); i++) {
            int y = ct + i * 11;
            if (mouseX >= left + 8 && mouseX <= left + 150 && mouseY >= y && mouseY < y + 10) {
                String id = mobs.get(i);
                net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(id);
                if (this.minecraft != null && this.minecraft.player != null) {
                    this.minecraft.player.displayClientMessage(
                            net.minecraft.network.chat.Component.literal("§a[Donjon] Id copié : §f" + id), true);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Uses absolute mouse coords so hover matches the click hitbox exactly. */
    private boolean isOverConfiguredRow(int ignoredX, int ignoredY, int row) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        int y = top + CONFIGURED_TOP + row * 11;
        return absMouseX >= left + 8 && absMouseX <= left + 150 && absMouseY >= y && absMouseY < y + 10;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        // Scroll the list when hovering it.
        if (mouseX >= left + 168 && mouseX <= left + 310 && mouseY >= top + 118 && mouseY <= top + 224) {
            scrollBy(scrollY > 0 ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
    }
    private static double parseDouble(String s, double def) {
        try { return Double.parseDouble(s.trim().replace(',', '.')); } catch (NumberFormatException e) { return def; }
    }
    private static String fmt(double v) {
        return (v == Math.floor(v)) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100.0) / 100.0);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        DungeonGuiStyle.panel(g, left, top, imageWidth, imageHeight, "§dSpawner de Donjon");
        // list background
        g.fill(left + 166, top + 116, left + 294, top + 116 + VISIBLE_ROWS * ROW_H + 2, 0xFF0d0a16);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {

        String link = menu.isLinked() ? "§alié" : "§cnon lié (baguette)";
        g.drawString(this.font, Component.literal("§7État : " + link), 200, 7, 0xAAAAAA, false);

        g.drawString(this.font, Component.literal("§fMobs par vague :"), 8, 26, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§fVagues §7(0=∞) :"), 8, 44, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§fIntervalle (sec) :"), 8, 62, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§fRayon de spawn :"), 8, 80, 0xFFFFFF, false);

        g.drawString(this.font, Component.literal("§eMobs & §dNPC §e(clic = ajouter/retirer) :"), 166, 88, 0xFFFFFF, false);

        // List rows.
        int lt = 118;
        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= filtered.size()) break;
            String id = filtered.get(idx);
            boolean selected = menu.getMobs().contains(id);
            boolean npc = com.example.dungeonmod.integration.EasyNpcIntegration.isNpcEntry(id);
            String prefix = selected ? "§a✔ " : (npc ? "§d★ " : "§7• ");
            // For NPC entries, show "NPC: <name>" instead of the raw "npc:<name>".
            String label = npc ? "NPC: " + com.example.dungeonmod.integration.EasyNpcIntegration.presetNameOf(id) : id;
            String shown = label.length() > 26 ? label.substring(0, 25) + "…" : label;
            g.drawString(this.font, Component.literal(prefix + shown), 170, lt + i * ROW_H,
                    selected ? 0x55FF55 : (npc ? 0xFF88FF : 0xCCCCCC), false);
        }

        // Selected mobs summary (left/bottom).
        g.drawString(this.font, Component.literal("§eMobs configurés §8(clic = copier l'id) :"), 8, 104, 0xFFFFFF, false);
        List<String> mobs = menu.getMobs();
        int my = 116;
        if (mobs.isEmpty()) {
            g.drawString(this.font, Component.literal("§8(aucun)"), 8, my, 0x888888, false);
        } else {
            int shown = 0;
            for (String m : mobs) {
                if (shown >= CONFIGURED_ROWS) { g.drawString(this.font, Component.literal("§8…"), 8, my + shown * 11, 0x888888, false); break; }
                String s = m.length() > 22 ? m.substring(0, 21) + "…" : m;
                boolean hover = isOverConfiguredRow(mouseX, mouseY, shown);
                g.drawString(this.font, Component.literal((hover ? "§a➤ " : "§7") + s),
                        8, my + shown * 11, hover ? 0x55FF55 : 0xAAAAAA, false);
                shown++;
            }
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.absMouseX = mouseX; // store absolute mouse for hover checks that must match clicks
        this.absMouseY = mouseY;
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
