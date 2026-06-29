package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.menu.DungeonCoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * GUI for the Dungeon Core. Players see a big "Start / Enter" button; admins also
 * get configuration buttons (link, entrance, add reward chest, cycle objective, reset).
 */
public class DungeonCoreScreen extends AbstractContainerScreen<DungeonCoreMenu> {

    private net.minecraft.client.gui.components.Button deleteButton;
    private boolean deleteArmed = false;
    private int scrollY = 0;       // content scroll offset (>=0)
    private int maxScroll = 0;     // computed in init()
    private int contentHeight = 0; // natural content height

    public DungeonCoreScreen(DungeonCoreMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 240;
        this.contentHeight = menu.viewerIsAdmin ? 322 : 182;
        this.imageHeight = this.contentHeight;
    }

    private String deleteLabel() {
        return deleteArmed ? "§4§lCONFIRMER la suppression" : "§cSupprimer ce donjon";
    }

    @Override
    protected void init() {
        // Fit the panel to the window; enable scrolling if content is taller.
        int margin = 12;
        this.imageHeight = Math.min(this.contentHeight, this.height - margin);
        this.maxScroll = Math.max(0, this.contentHeight - this.imageHeight);
        if (this.scrollY > this.maxScroll) this.scrollY = this.maxScroll;
        super.init();
        // Shift the layout origin up by scrollY so widgets AND labels (both relative to
        // leftPos/topPos) scroll together. The panel frame is drawn at the fixed viewport.
        this.topPos = (this.height - this.imageHeight) / 2 - scrollY;
        int left = this.leftPos;
        int top = this.topPos;

        // Player: start / enter the run (solo or with the player's party).
        addRenderableWidget(Button.builder(Component.literal("▶ Entrer / Lancer (solo ou groupe)"),
                        b -> press(DungeonCoreMenu.BTN_START))
                .bounds(left + 20, top + 70, 200, 22).build());

        // Party (group) controls — available to everyone, under the party line at y≈96.
        int py = top + 108;
        addRenderableWidget(Button.builder(Component.literal("Créer groupe"), b -> press(DungeonCoreMenu.BTN_PARTY_CREATE))
                .bounds(left + 20, py, 64, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Accepter"), b -> press(DungeonCoreMenu.BTN_PARTY_ACCEPT))
                .bounds(left + 88, py, 64, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Quitter"), b -> press(DungeonCoreMenu.BTN_PARTY_LEAVE))
                .bounds(left + 156, py, 64, 18).build());

        // Second party row: invite (opens the player picker) + kick-vote.
        int py2 = py + 20;
        addRenderableWidget(Button.builder(Component.literal("§bInviter…"),
                        b -> net.minecraft.client.Minecraft.getInstance().setScreen(
                                new PartyInviteScreen(this)))
                .bounds(left + 20, py2, 98, 18).build());
        addRenderableWidget(Button.builder(Component.literal("§cExclure (vote)…"),
                        b -> net.minecraft.client.Minecraft.getInstance().setScreen(
                                new PartyKickScreen(this)))
                .bounds(left + 122, py2, 98, 18).build());

        if (menu.viewerIsAdmin) {
            int y = top + 158;
            addRenderableWidget(btn("Lier la sélection (donjon)", left + 20, y, DungeonCoreMenu.BTN_LINK)); y += 22;
            addRenderableWidget(btn("§bGérer objectifs / nom / description", left + 20, y, DungeonCoreMenu.BTN_EDIT_OBJECTIVES)); y += 22;
            addRenderableWidget(btn("§dConfiguration (cooldown, reset…)", left + 20, y, DungeonCoreMenu.BTN_CONFIG)); y += 22;
            addRenderableWidget(btn("§eRéinitialiser TOUS les runs", left + 20, y, DungeonCoreMenu.BTN_RESET)); y += 22;
            addRenderableWidget(Button.builder(Component.literal("§eRéinitialiser un joueur…"),
                            b -> net.minecraft.client.Minecraft.getInstance().setScreen(new ResetPlayerScreen(this)))
                    .bounds(left + 20, y, 200, 20).build()); y += 22;
            // Delete needs a confirm: first click arms, second click confirms.
            deleteButton = Button.builder(Component.literal(deleteLabel()), b -> onDeleteClick())
                    .bounds(left + 20, y, 200, 20).build();
            addRenderableWidget(deleteButton);
        }
    }

    private Button btn(String label, int x, int y, int id) {
        return Button.builder(Component.literal(label), b -> press(id))
                .bounds(x, y, 200, 20).build();
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }

    private void onDeleteClick() {
        if (!deleteArmed) {
            deleteArmed = true;
            deleteButton.setMessage(Component.literal(deleteLabel()));
            return;
        }
        press(DungeonCoreMenu.BTN_DELETE);
        if (minecraft != null) minecraft.player.closeContainer();
    }

    private int viewportTop() { return (this.height - this.imageHeight) / 2; }

    /* Live values pushed by the server (real-time), falling back to the open snapshot. */
    private String liveParty() {
        return com.example.dungeonmod.client.LiveInfo.hasData
                ? com.example.dungeonmod.client.LiveInfo.partyText : menu.partyText;
    }
    private String liveCooldown() {
        return com.example.dungeonmod.client.LiveInfo.hasData
                ? com.example.dungeonmod.client.LiveInfo.cooldownText : menu.cooldownText;
    }
    private String liveStatus() {
        return com.example.dungeonmod.client.LiveInfo.hasData
                ? com.example.dungeonmod.client.LiveInfo.statusText : menu.statusText;
    }

    @Override
    public void removed() {
        com.example.dungeonmod.client.LiveInfo.clear();
        super.removed();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = this.leftPos;
        int top = viewportTop();
        DungeonGuiStyle.panel(g, left, top, imageWidth, imageHeight, "§5Noyau de Donjon");
        if (maxScroll > 0) {
            DungeonGuiStyle.scrollbar(g, left + imageWidth - 6, top + 15, imageHeight - 20,
                    contentHeight, imageHeight, scrollY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        if (menu.linked) {
            g.drawString(this.font, Component.literal("§7Donjon : §f" + menu.dungeonName), 8, 24, 0xAAAAAA, false);
            g.drawString(this.font, Component.literal("§7Statut : §f" + liveStatus()), 8, 34, 0xAAAAAA, false);
            g.drawString(this.font, Component.literal("§7Objectif : §f" + menu.objectiveText), 8, 44, 0xAAAAAA, false);
            g.drawString(this.font, Component.literal("§7Coffres récompense : §f" + menu.rewardChestCount), 8, 54, 0xAAAAAA, false);
            // Cooldown shown only once everyone has left the dungeon (cooldown started).
            String cd = liveCooldown();
            if (cd != null && !cd.isEmpty()) {
                g.drawString(this.font, Component.literal("§7Cooldown : " + cd), 8, 64, 0xAAAAAA, false);
            }
        } else {
            g.drawString(this.font, Component.literal("§cNon lié à un donjon."), 8, 24, 0xFFFFFF, false);
            if (menu.viewerIsAdmin) {
                g.drawString(this.font, Component.literal("§7Sélectionnez 2 coins (baguette) puis « Lier »."), 8, 36, 0xAAAAAA, false);
            }
        }
        // Party (group) line, just above the party buttons.
        g.drawString(this.font, Component.literal("§dGroupe : §r" + liveParty()), 8, 98, 0xFFFFFF, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        // Clip everything (panel bg + widgets + labels) to the fixed viewport while scrolling.
        int vt = viewportTop();
        g.enableScissor(this.leftPos, vt, this.leftPos + imageWidth, vt + imageHeight);
        super.render(g, mouseX, mouseY, partialTick);
        g.disableScissor();
        this.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (maxScroll > 0) {
            int ns = scrollY - (int) Math.signum(sy) * 14;
            ns = Math.max(0, Math.min(maxScroll, ns));
            if (ns != scrollY) {
                scrollY = ns;
                this.rebuildWidgets(); // re-run init() with the new scrollY
                return true;
            }
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }
}
