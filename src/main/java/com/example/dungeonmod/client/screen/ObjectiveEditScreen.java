package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.menu.ObjectiveEditMenu;
import com.example.dungeonmod.network.EditDungeonInfoPayload;
import com.example.dungeonmod.network.EditObjectivePayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Admin GUI to edit a dungeon's name/description and its objectives.
 *  - Left: dungeon name + description fields ("Enregistrer infos").
 *  - Middle: clickable list of objectives (click loads it into the edit fields).
 *  - Right/bottom: edit fields (id, desc, type, target, count) + Ajouter/Modifier/Supprimer.
 */
public class ObjectiveEditScreen extends AbstractContainerScreen<ObjectiveEditMenu> {

    private static final String[] TYPES = { "KILL_BOSS", "KILL_COUNT", "MANUAL" };

    private EditBox nameBox, descBox;
    private EditBox objIdBox, objDescBox, objTargetBox, objCountBox;
    private Button typeButton;
    private int typeIndex = 0;
    private int selectedRow = -1;

    public ObjectiveEditScreen(ObjectiveEditMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 320;
        this.imageHeight = 230;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        // --- Dungeon info (top) ---
        nameBox = new EditBox(this.font, left + 60, top + 18, 110, 16, Component.literal("name"));
        nameBox.setMaxLength(48);
        nameBox.setValue(menu.dungeonName);
        addRenderableWidget(nameBox);

        descBox = new EditBox(this.font, left + 60, top + 38, 180, 16, Component.literal("desc"));
        descBox.setMaxLength(200);
        descBox.setValue(menu.dungeonDesc);
        addRenderableWidget(descBox);

        addRenderableWidget(Button.builder(Component.literal("Enregistrer infos"), b -> saveInfo())
                .bounds(left + 246, top + 28, 64, 18).build());

        // --- Objective edit fields (bottom) ---
        int fy = top + 150;
        // id field + copy button right after it (no overlap).
        objIdBox = new EditBox(this.font, left + 30, fy, 64, 16, Component.literal("id"));
        objIdBox.setMaxLength(32);
        objIdBox.setHint(Component.literal("id"));
        addRenderableWidget(objIdBox);

        // Copy-id button (tooltip explains it), placed right after the id box.
        Button copyBtn = Button.builder(Component.literal("⧉"), b -> copyId())
                .bounds(left + 96, fy - 1, 18, 18)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                        Component.literal("Copier l'id de l'objectif")))
                .build();
        addRenderableWidget(copyBtn);

        objDescBox = new EditBox(this.font, left + 118, fy, 96, 16, Component.literal("desc"));
        objDescBox.setMaxLength(120);
        objDescBox.setHint(Component.literal("description"));
        addRenderableWidget(objDescBox);

        typeButton = Button.builder(typeLabel(typeIndex), b -> cycleType())
                .bounds(left + 218, fy - 1, 92, 18).build();
        addRenderableWidget(typeButton);

        int fy2 = fy + 22;
        objTargetBox = new EditBox(this.font, left + 30, fy2, 140, 16, Component.literal("target"));
        objTargetBox.setMaxLength(64);
        objTargetBox.setHint(Component.literal("minecraft:wither"));
        addRenderableWidget(objTargetBox);

        objCountBox = new EditBox(this.font, left + 176, fy2, 40, 16, Component.literal("count"));
        objCountBox.setMaxLength(5);
        objCountBox.setValue("1");
        addRenderableWidget(objCountBox);

        int by = fy + 44;
        addRenderableWidget(Button.builder(Component.literal("§aAjouter"), b -> send(EditObjectivePayload.ADD))
                .bounds(left + 30, by, 80, 18).build());
        addRenderableWidget(Button.builder(Component.literal("§eModifier"), b -> send(EditObjectivePayload.UPDATE))
                .bounds(left + 116, by, 80, 18).build());
        addRenderableWidget(Button.builder(Component.literal("§cSupprimer"), b -> send(EditObjectivePayload.DELETE))
                .bounds(left + 202, by, 80, 18).build());
    }

    private void copyId() {
        String id = objIdBox.getValue().trim();
        if (id.isEmpty()) return;
        net.minecraft.client.Minecraft.getInstance().keyboardHandler.setClipboard(id);
        if (net.minecraft.client.Minecraft.getInstance().player != null) {
            net.minecraft.client.Minecraft.getInstance().player.displayClientMessage(
                    Component.literal("§a[Donjon] Id copié : §f" + id), true);
        }
    }

    /** French, readable label for a type index (the enum value is still sent in the payload). */
    private Component typeLabel(int idx) {
        String fr = switch (TYPES[idx]) {
            case "KILL_BOSS" -> "Type : Tuer le boss";
            case "KILL_COUNT" -> "Type : Tuer un nombre";
            default -> "Type : Manuel";
        };
        return Component.literal(fr);
    }

    private void cycleType() {
        typeIndex = (typeIndex + 1) % TYPES.length;
        typeButton.setMessage(typeLabel(typeIndex));
    }

    private void saveInfo() {
        PacketDistributor.sendToServer(new EditDungeonInfoPayload(
                menu.getPos(), nameBox.getValue().trim(), descBox.getValue()));
    }

    private void send(int action) {
        String id = objIdBox.getValue().trim();
        if (id.isEmpty()) return;
        String target = objTargetBox.getValue().trim();
        if (!target.isEmpty() && !target.contains(":")) target = "minecraft:" + target;
        int count;
        try { count = Math.max(1, Integer.parseInt(objCountBox.getValue().trim())); }
        catch (NumberFormatException e) { count = 1; }
        PacketDistributor.sendToServer(new EditObjectivePayload(
                menu.getPos(), action, id, objDescBox.getValue(), TYPES[typeIndex], target, count));
        // The server reopens the screen to refresh; clear selection meanwhile.
        selectedRow = -1;
    }

    /* ---- objective list (clickable rows) ---- */
    private int listTop() { return (this.height - this.imageHeight) / 2 + 64; }
    private int rowHeight() { return 11; }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = (this.width - this.imageWidth) / 2;
        int lt = listTop();
        List<ObjectiveEditMenu.Row> rows = menu.rows;
        for (int i = 0; i < rows.size(); i++) {
            int y = lt + i * rowHeight();
            if (mouseX >= left + 14 && mouseX <= left + 306 && mouseY >= y && mouseY < y + rowHeight()) {
                loadRow(i);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void loadRow(int i) {
        if (i < 0 || i >= menu.rows.size()) return;
        selectedRow = i;
        ObjectiveEditMenu.Row r = menu.rows.get(i);
        objIdBox.setValue(r.id);
        objDescBox.setValue(r.desc);
        objTargetBox.setValue(r.target);
        objCountBox.setValue(String.valueOf(r.count));
        for (int t = 0; t < TYPES.length; t++) if (TYPES[t].equals(r.type)) typeIndex = t;
        typeButton.setMessage(typeLabel(typeIndex));
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        DungeonGuiStyle.panel(g, left, top, imageWidth, imageHeight, "§bÉditeur d'objectifs");
        // list background
        g.fill(left + 12, top + 62, left + 308, top + 144, 0xFF0d0a16);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.linked) {
            g.drawString(this.font, Component.literal("§cCe noyau n'est lié à aucun donjon."), 8, 22, 0xFFFFFF, false);
            return;
        }
        g.drawString(this.font, Component.literal("§7Nom :"), 8, 22, 0xAAAAAA, false);
        g.drawString(this.font, Component.literal("§7Desc :"), 8, 42, 0xAAAAAA, false);
        g.drawString(this.font, Component.literal("§eObjectifs (cliquez pour éditer) :"), 8, 54, 0xFFFFFF, false);

        // objective rows
        List<ObjectiveEditMenu.Row> rows = menu.rows;
        int ly = 64;
        for (int i = 0; i < rows.size(); i++) {
            ObjectiveEditMenu.Row r = rows.get(i);
            String sel = (i == selectedRow) ? "§f➤ " : "§7- ";
            String done = r.done ? " §a✔" : "";
            String line = sel + "§e" + r.id + " §7: §f" + trim(r.desc, 28)
                    + " §8(" + shortType(r.type) + ")" + done;
            g.drawString(this.font, Component.literal(line), 14, ly + i * 11, 0xFFFFFF, false);
        }
        if (rows.isEmpty()) {
            g.drawString(this.font, Component.literal("§8(aucun objectif)"), 14, ly, 0x888888, false);
        }

        g.drawString(this.font, Component.literal("§7Nouvel/édit objectif :"), 8, 138, 0xAAAAAA, false);
    }

    private static String shortType(String t) {
        return switch (t) {
            case "KILL_BOSS" -> "tuer boss";
            case "KILL_COUNT" -> "tuer nombre";
            default -> "manuel";
        };
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
