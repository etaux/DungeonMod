package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.menu.DungeonConfigMenu;
import com.example.dungeonmod.network.SetDungeonConfigPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Admin per-dungeon configuration screen.
 *  - Auto-reset cooldown (hours): starts when the LAST member leaves the dungeon.
 *    -1 = use server default, 0 = reset immediately when empty.
 *  - Relock reward chests on reset: tri-state (Défaut / Oui / Non).
 *  - Max run duration (seconds): hard cap. -1 = default, 0 = no cap.
 */
public class DungeonConfigScreen extends AbstractContainerScreen<DungeonConfigMenu> {

    private EditBox cooldownBox;
    private EditBox maxRunBox;
    private EditBox maxGroupBox;
    private Button relockButton;
    private int relockState; // -1 default, 0 off, 1 on

    public DungeonConfigScreen(DungeonConfigMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 300;
        this.imageHeight = 204;
    }

    @Override
    protected void init() {
        super.init();
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;

        cooldownBox = new EditBox(this.font, left + 200, top + 40, 80, 16, Component.literal("cd"));
        cooldownBox.setMaxLength(6);
        cooldownBox.setValue(String.valueOf(menu.cooldownHours)); // -1 = default
        addRenderableWidget(cooldownBox);

        relockState = menu.relockOverride;
        relockButton = Button.builder(relockLabel(), b -> cycleRelock())
                .bounds(left + 200, top + 64, 80, 18).build();
        addRenderableWidget(relockButton);

        maxRunBox = new EditBox(this.font, left + 200, top + 90, 80, 16, Component.literal("max"));
        maxRunBox.setMaxLength(7);
        maxRunBox.setValue(String.valueOf(menu.maxRunSeconds)); // -1 = default
        addRenderableWidget(maxRunBox);

        maxGroupBox = new EditBox(this.font, left + 200, top + 116, 80, 16, Component.literal("grp"));
        maxGroupBox.setMaxLength(4);
        maxGroupBox.setValue(String.valueOf(menu.maxGroupSize)); // -1 = default
        addRenderableWidget(maxGroupBox);

        addRenderableWidget(Button.builder(Component.literal("§aEnregistrer la configuration"), b -> save())
                .bounds(left + 20, top + 176, 260, 20).build());
    }

    private Component relockLabel() {
        String s = switch (relockState) {
            case 0 -> "§cNon";
            case 1 -> "§aOui";
            default -> "§7Défaut";
        };
        return Component.literal(s);
    }

    private void cycleRelock() {
        // cycle -1 -> 1 -> 0 -> -1
        relockState = switch (relockState) {
            case -1 -> 1;
            case 1 -> 0;
            default -> -1;
        };
        relockButton.setMessage(relockLabel());
    }

    private void save() {
        int cd = parseInt(cooldownBox.getValue(), -1);
        int max = parseInt(maxRunBox.getValue(), -1);
        int grp = parseInt(maxGroupBox.getValue(), -1);
        if (cd < -1) cd = -1;
        if (max < -1) max = -1;
        if (grp < -1) grp = -1;
        // 'instanced' is always true now (the on-site mode was removed).
        PacketDistributor.sendToServer(new SetDungeonConfigPayload(
                menu.getPos(), cd, relockState, max, grp, true));
    }

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return def; }
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        DungeonGuiStyle.panel(g, left, top, imageWidth, imageHeight, "§dConfiguration du donjon");
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, Component.literal("§7Donjon : §f" + menu.dungeonName), 8, 18, 0xFFFFFF, false);
        if (!menu.linked) {
            g.drawString(this.font, Component.literal("§cCe noyau n'est lié à aucun donjon."), 8, 24, 0xFFFFFF, false);
            return;
        }

        g.drawString(this.font, Component.literal("§fCooldown de reset (h)  §8(-1=défaut, 0=immédiat)"), 8, 30, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§7→ effectif : §f" + menu.effCooldownHours + "h"), 8, 42, 0xAAAAAA, false);

        g.drawString(this.font, Component.literal("§fReverrouiller coffres au reset"), 8, 56, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§7→ effectif : §f" + (menu.effRelock ? "Oui" : "Non")), 8, 68, 0xAAAAAA, false);

        g.drawString(this.font, Component.literal("§fDurée max run (s)  §8(-1=déf, 0=aucune)"), 8, 82, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§7→ effectif : §f"
                + (menu.effMaxRunSeconds <= 0 ? "aucune" : menu.effMaxRunSeconds + "s")), 8, 94, 0xAAAAAA, false);

        g.drawString(this.font, Component.literal("§fMax joueurs/groupe  §8(-1=déf, 0=illimité)"), 8, 108, 0xFFFFFF, false);
        g.drawString(this.font, Component.literal("§7→ effectif : §f"
                + (menu.effMaxGroupSize <= 0 ? "illimité" : String.valueOf(menu.effMaxGroupSize))), 8, 120, 0xAAAAAA, false);

        g.drawString(this.font, Component.literal(
                "§8Cooldown : PAUSE si un participant revient (reprend ensuite)."), 8, 144, 0x888888, false);
        g.drawString(this.font, Component.literal(
                "§8Donjon instancié : chaque groupe a sa propre copie."), 8, 154, 0x888888, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
