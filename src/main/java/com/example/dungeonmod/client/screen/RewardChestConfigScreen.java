package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.menu.RewardChestConfigMenu;
import com.example.dungeonmod.network.SetDropChancePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Config screen for the reward chest's loot template (27 slots).
 *  - Place items in the grid.
 *  - Hover a slot and SCROLL to fine-tune its % (Shift = ×10 step).
 *  - Or type a precise value (0.01–100) in the field and click "Appliquer" to set the
 *    last-hovered slot.
 *  - Each occupied slot shows its % overlay, and the tooltip shows the exact chance.
 */
public class RewardChestConfigScreen extends AbstractContainerScreen<RewardChestConfigMenu> {

    private EditBox percentBox;
    private EditBox objectiveBox;
    private EditBox presetBox;
    private Button lockButton;
    private Button auraButton;
    private int selectedSlot = -1; // last hovered template slot
    private int presetScroll = 0;
    private static final int PRESET_ROWS = 4;
    private static final int PRESET_LIST_TOP = 188; // relative Y of the preset list

    // Layout: left column = template slots (top) + player inventory (bottom).
    // Right column (x >= RIGHT_X) = all config controls, so nothing overlaps the slots.
    private static final int RIGHT_X = 178;

    public RewardChestConfigScreen(RewardChestConfigMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 322;
        this.imageHeight = 240;
        this.inventoryLabelY = -1000; // hide default label (we draw our own)
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        int rx = left + RIGHT_X;
        int rw = 136; // right column width

        int y = top + 18;
        // Aura cycle.
        auraButton = Button.builder(auraLabel(menu.getAuraType()), b -> cycleAura())
                .bounds(rx, y, rw, 18).build();
        addRenderableWidget(auraButton);
        y += 24;

        // Drop chance for the selected slot.
        percentBox = new EditBox(this.font, rx, y, 56, 18, Component.literal("%"));
        percentBox.setMaxLength(7);
        percentBox.setValue("100");
        addRenderableWidget(percentBox);
        addRenderableWidget(Button.builder(Component.literal("Appliquer %"), b -> applyPercent())
                .bounds(rx + 60, y, rw - 60, 18).build());
        y += 24;

        // Objective id(s).
        objectiveBox = new EditBox(this.font, rx, y, rw, 18, Component.literal("objectif"));
        objectiveBox.setMaxLength(120);
        objectiveBox.setValue(menu.getObjectiveId());
        objectiveBox.setHint(Component.literal("id(s) ex: boss,phase1"));
        addRenderableWidget(objectiveBox);
        y += 20;
        addRenderableWidget(Button.builder(Component.literal("Lier l'objectif"), b -> applyObjective())
                .bounds(rx, y, rw, 18).build());
        y += 24;

        // Lock toggle.
        lockButton = Button.builder(lockLabel(menu.isLockedByObjective()), b -> toggleLock())
                .bounds(rx, y, rw, 18).build();
        addRenderableWidget(lockButton);
        y += 24;

        // Presets.
        presetBox = new EditBox(this.font, rx, y, rw, 18, Component.literal("preset"));
        presetBox.setMaxLength(32);
        presetBox.setHint(Component.literal("nom du preset"));
        addRenderableWidget(presetBox);
        y += 20;
        addRenderableWidget(Button.builder(Component.literal("Sauver"), b -> preset(0))
                .bounds(rx, y, 44, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Charger"), b -> preset(1))
                .bounds(rx + 46, y, 46, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Suppr."), b -> preset(2))
                .bounds(rx + 94, y, rw - 94, 18).build());
    }

    private Component auraLabel(int aura) {
        return Component.literal(switch (aura) {
            case 2 -> "Aura : §6Dorée (boss)";
            case 1 -> "Aura : §7Argentée";
            default -> "Aura : §8Aucune";
        });
    }

    private void cycleAura() {
        int next = (menu.getAuraType() + 1) % 3;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.example.dungeonmod.network.SetChestAuraPayload(menu.getPos(), next));
        auraButton.setMessage(auraLabel(next)); // optimistic
    }

    private void preset(int action) {
        String name = presetBox.getValue().trim();
        if (name.isEmpty()) return;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.example.dungeonmod.network.ChestPresetPayload(menu.getPos(), action, name));
    }

    private void applyObjective() {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.example.dungeonmod.network.SetChestObjectivePayload(
                        menu.getPos(), objectiveBox.getValue().trim()));
    }

    private Component lockLabel(boolean locked) {
        return Component.literal(locked
                ? "Verrouillage : §aACTIVÉ §r(objectif)"
                : "Verrouillage : §cDÉSACTIVÉ");
    }

    private void toggleLock() {
        boolean newState = !menu.isLockedByObjective();
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new com.example.dungeonmod.network.ToggleChestLockPayload(menu.getPos(), newState));
        // Optimistic UI update; the server confirms and syncs the BE.
        lockButton.setMessage(lockLabel(newState));
    }

    private void applyPercent() {
        if (selectedSlot < 0) return;
        double val;
        try { val = Double.parseDouble(percentBox.getValue().trim().replace(',', '.')); }
        catch (NumberFormatException e) { return; }
        val = Math.max(0.0, Math.min(100.0, val));
        PacketDistributor.sendToServer(new SetDropChancePayload(menu.getPos(), selectedSlot, val));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Scroll the preset list when hovering the right column.
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        if (mouseX >= left + RIGHT_X && mouseX <= left + imageWidth - 6
                && mouseY >= top + PRESET_LIST_TOP && mouseY <= top + PRESET_LIST_TOP + PRESET_ROWS * 11) {
            int max = Math.max(0, menu.presetNames.size() - PRESET_ROWS);
            presetScroll = Math.max(0, Math.min(max, presetScroll + (scrollY > 0 ? -1 : 1)));
            return true;
        }
        Slot hovered = findSlot(mouseX, mouseY);
        if (hovered != null && hovered.index < RewardChestBlockEntity.SLOTS && hovered.hasItem()) {
            double step = hasShiftDown() ? 10.0 : 1.0;
            double cur = menu.getDropChance(hovered.index);
            double next = Math.max(0.0, Math.min(100.0, cur + (scrollY > 0 ? step : -step)));
            PacketDistributor.sendToServer(new SetDropChancePayload(menu.getPos(), hovered.index, next));
            selectedSlot = hovered.index;
            percentBox.setValue(fmt(next));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Preset list rows (right column) → click fills the name field.
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        int rx = left + RIGHT_X;
        int lt = top + PRESET_LIST_TOP;
        java.util.List<String> names = menu.presetNames;
        for (int i = 0; i < PRESET_ROWS; i++) {
            int idx = presetScroll + i;
            if (idx >= names.size()) break;
            int y = lt + i * 11;
            if (mouseX >= rx && mouseX <= rx + 130 && mouseY >= y && mouseY < y + 11) {
                presetBox.setValue(names.get(idx));
                return true;
            }
        }
        Slot hovered = findSlot(mouseX, mouseY);
        if (hovered != null && hovered.index < RewardChestBlockEntity.SLOTS) {
            selectedSlot = hovered.index;
            percentBox.setValue(fmt(menu.getDropChance(hovered.index)));
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @org.jetbrains.annotations.Nullable
    private Slot findSlot(double mouseX, double mouseY) {
        for (Slot s : this.menu.slots) {
            if (this.isHovering(s.x, s.y, 16, 16, mouseX, mouseY) && s.isActive()) return s;
        }
        return null;
    }

    private static String fmt(double v) {
        return (v == Math.floor(v)) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100.0) / 100.0);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        DungeonGuiStyle.panel(g, left, top, imageWidth, imageHeight, "§dCoffre de Récompense — Config");

        // Template slots (top-left).
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                drawSlotBg(g, left + 8 + col * 18, top + 18 + row * 18);
        // Player inventory (bottom-left).
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                drawSlotBg(g, left + 8 + col * 18, top + 130 + row * 18);
        for (int col = 0; col < 9; col++)
            drawSlotBg(g, left + 8 + col * 18, top + 188);

        // Right column separator + subtle background.
        int rx = left + RIGHT_X - 6;
        g.fill(rx, top + 14, left + imageWidth - 6, top + imageHeight - 6, 0x40000000);
        g.fill(rx, top + 14, rx + 1, top + imageHeight - 6, 0x40FFFFFF);
    }

    private void drawSlotBg(GuiGraphics g, int x, int y) {
        DungeonGuiStyle.slot(g, x, y);
    }

    /** mouseX/mouseY here are GUI-relative (as passed to renderLabels). */
    private boolean isMouseOverPresetRow(int mouseX, int mouseY, int row) {
        int y = PRESET_LIST_TOP + row * 11;
        return mouseX >= RIGHT_X && mouseX <= imageWidth - 6 && mouseY >= y && mouseY < y + 11;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        // (title drawn by the panel) — small hints in the left column.
        g.drawString(this.font, Component.literal("§7Molette sur une case = régler le %"), 8, 74, 0xAAAAAA, false);
        if (selectedSlot >= 0) {
            g.drawString(this.font, Component.literal("§eCase " + selectedSlot + " sélectionnée"),
                    8, 84, 0xFFFF66, false);
        }

        // Right column: presets header + clickable list (relative coords).
        int rx = RIGHT_X;
        int listTop = PRESET_LIST_TOP;
        g.drawString(this.font, Component.literal("§ePresets sauvegardés :"), rx, listTop - 11, 0xFFFFFF, false);
        java.util.List<String> names = menu.presetNames;
        if (names.isEmpty()) {
            g.drawString(this.font, Component.literal("§8(aucun)"), rx, listTop, 0x888888, false);
        } else {
            for (int i = 0; i < PRESET_ROWS; i++) {
                int idx = presetScroll + i;
                if (idx >= names.size()) break;
                String n = names.get(idx);
                int rowY = listTop + i * 11;
                boolean hover = isMouseOverPresetRow(mouseX, mouseY, i);
                String shown = n.length() > 20 ? n.substring(0, 19) + "…" : n;
                g.drawString(this.font, Component.literal((hover ? "§a➤ " : "§7• ") + shown),
                        rx, rowY, hover ? 0x55FF55 : 0xCCCCCC, false);
            }
            // scrollbar (screen-space → convert via offsets handled in render via relative coords)
        }

        // Draw the % overlay on each occupied template slot.
        for (int i = 0; i < RewardChestBlockEntity.SLOTS; i++) {
            Slot s = this.menu.slots.get(i);
            if (!s.hasItem()) continue;
            double c = menu.getDropChance(i);
            String txt = shortPct(c);
            int color = c >= 100 ? 0x55FF55 : (c <= 0 ? 0xFF5555 : 0xFFFF55);
            // bottom-right corner of the slot, small
            g.pose().pushPose();
            g.pose().translate(s.x + 16 - this.font.width(txt) * 0.5f, s.y + 10, 200);
            g.pose().scale(0.5f, 0.5f, 1f);
            g.drawString(this.font, txt, 0, 0, color, true);
            g.pose().popPose();
        }
    }

    private static String shortPct(double c) {
        if (c == Math.floor(c)) return ((long) c) + "%";
        return (Math.round(c * 100.0) / 100.0) + "%";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);

        // Tooltip: when hovering a template slot with an item, show its exact %.
        Slot hovered = findSlot(mouseX, mouseY);
        if (hovered != null && hovered.index < RewardChestBlockEntity.SLOTS && hovered.hasItem()) {
            double c = menu.getDropChance(hovered.index);
            List<Component> lines = List.of(
                    hovered.getItem().getHoverName().copy(),
                    Component.literal("§7Chance de drop : §f" + shortPct(c)),
                    Component.literal("§8Molette pour ajuster (Shift ×10)"));
            g.renderComponentTooltip(this.font, lines, mouseX, mouseY);
        } else {
            this.renderTooltip(g, mouseX, mouseY);
        }
    }
}
