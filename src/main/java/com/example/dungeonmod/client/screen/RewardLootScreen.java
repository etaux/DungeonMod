package com.example.dungeonmod.client.screen;

import com.example.dungeonmod.blockentity.RewardChestBlockEntity;
import com.example.dungeonmod.menu.RewardLootMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Player-facing loot view of a reward chest (27 slots + inventory). */
public class RewardLootScreen extends AbstractContainerScreen<RewardLootMenu> {

    public RewardLootScreen(RewardLootMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = 176;
        this.imageHeight = 168;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int left = (this.width - this.imageWidth) / 2;
        int top = (this.height - this.imageHeight) / 2;
        g.fill(left, top, left + imageWidth, top + imageHeight, 0xF02e2410);
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                slot(g, left + 8 + col * 18, top + 18 + row * 18);
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++)
                slot(g, left + 8 + col * 18, top + 86 + row * 18);
        for (int col = 0; col < 9; col++)
            slot(g, left + 8 + col * 18, top + 144);
    }

    private void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8b8b8b);
        g.fill(x, y, x + 16, y + 16, 0xFF373737);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(this.font, Component.literal("§6Récompenses"), 8, 6, 0xFFFFFF, false);
        g.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xCCCCCC, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g, mouseX, mouseY, partialTick);
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
    }
}
