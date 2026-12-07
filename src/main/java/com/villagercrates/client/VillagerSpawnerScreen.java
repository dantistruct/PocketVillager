package com.villagercrates.client;

import com.villagercrates.menu.VillagerSpawnerMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;

public class VillagerSpawnerScreen extends AbstractContainerScreen<VillagerSpawnerMenu> {
    private static final Identifier CONTAINER_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier LIT_PROGRESS_SPRITE = Identifier.withDefaultNamespace("container/furnace/lit_progress");

    // Color constants for the 10-bar sectioned fuel counter
    private static final int BAR_ACTIVE_BRIGHT_RED = 0xFFFF2222;
    private static final int BAR_ACTIVE_HIGHLIGHT = 0xFFFF5E5E;
    private static final int BAR_SPENT_DEEP_DARK_RED = 0xFF3B0707;
    private static final int BAR_SPENT_SHADOW = 0xFF280404;

    public VillagerSpawnerScreen(VillagerSpawnerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 8;
        this.titleLabelY = 6;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;

        // 1. Base container frame (top 71px and bottom 96px from generic_54.png)
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, x, y, 0.0f, 0.0f, this.imageWidth, 71, 256, 256);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, x, y + 70, 0.0f, 126.0f, this.imageWidth, 96, 256, 256);

        // Cover default chest slots in the top region (x+7..x+169, y+17..y+70) with clean vanilla panel gray (#C6C6C6)
        graphics.fill(x + 7, y + 17, x + 169, y + 70, 0xFFC6C6C6);

        // 2. Blit 18x18 slot frames from generic_54.png (source UV 7, 17)
        // Food Fuel Slot at (30, 43) -> frame at (29, 42)
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, x + 29, y + 42, 7.0f, 17.0f, 18, 18, 256, 256);
        if (this.menu.isBurning()) {
            graphics.fill(x + 28, y + 41, x + 48, y + 42, 0xAAFF4500);
            graphics.fill(x + 28, y + 60, x + 48, y + 61, 0xAAFF4500);
            graphics.fill(x + 28, y + 42, x + 29, y + 60, 0xAAFF4500);
            graphics.fill(x + 47, y + 42, x + 48, y + 60, 0xAAFF4500);
        }

        // 4x2 Villager Output Slots at (98 + col*18, 25 + row*18) -> frames at (97 + col*18, 24 + row*18)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                int sx = x + 97 + col * 18;
                int sy = y + 24 + row * 18;
                graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND, sx, sy, 7.0f, 17.0f, 18, 18, 256, 256);
            }
        }

        // 3. Render 10-Bar Sectioned Fuel Counter (Left side: x + 10, y + 19, width 14, height 43)
        renderTenBarFuelCounter(graphics, x + 10, y + 19);

        // 4. Render Burn / Breeding Animation above Food Slot (x + 31, y + 24, 14x14)
        renderBurnAnimation(graphics, x + 31, y + 24);

        // 5. Render Center Timer Badge & Production Progress Bar (x + 51..93, y + 21..60)
        renderTimerAndProgress(graphics, x + 51, y + 21);
    }

    private void renderTenBarFuelCounter(GuiGraphicsExtractor graphics, int gx, int gy) {
        int width = 14;
        int height = 43;

        // Outer recessed bezel
        graphics.fill(gx - 1, gy - 1, gx + width + 1, gy + height + 1, 0xFF373737);
        graphics.fill(gx, gy, gx + width + 1, gy + height + 1, 0xFFFFFFFF);
        graphics.fill(gx, gy, gx + width, gy + height, 0xFF12141A);

        int activeBars = this.menu.getActiveFuelBars();

        // 10 horizontal bars stacked from bottom (bar 0 = 0-10%) to top (bar 9 = 90-100%)
        for (int b = 0; b < 10; b++) {
            int rowFromTop = 9 - b;
            int barTop = gy + 2 + rowFromTop * 4;
            int barBottom = barTop + 3;
            int barLeft = gx + 2;
            int barRight = gx + width - 2;

            if (b < activeBars) {
                graphics.fill(barLeft, barTop, barRight, barBottom, BAR_ACTIVE_BRIGHT_RED);
                graphics.fill(barLeft, barTop, barRight, barTop + 1, BAR_ACTIVE_HIGHLIGHT);
            } else {
                graphics.fill(barLeft, barTop, barRight, barBottom, BAR_SPENT_DEEP_DARK_RED);
                graphics.fill(barLeft, barBottom - 1, barRight, barBottom, BAR_SPENT_SHADOW);
            }
        }
    }

    private void renderBurnAnimation(GuiGraphicsExtractor graphics, int fx, int fy) {
        graphics.fill(fx - 1, fy - 1, fx + 15, fy + 15, 0xFF22252E);
        graphics.fill(fx, fy, fx + 14, fy + 14, 0xFF14161C);

        if (this.menu.isBurning()) {
            float fuelRatio = this.menu.getFuelRatio();
            long now = System.currentTimeMillis();
            int flicker = (int) ((now / 120L) % 3L) - 1;
            int litHeight = Mth.clamp(Mth.ceil(fuelRatio * 13.0f) + 1 + flicker, 2, 14);

            try {
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        LIT_PROGRESS_SPRITE,
                        14,
                        14,
                        0,
                        14 - litHeight,
                        fx,
                        fy + 14 - litHeight,
                        14,
                        litHeight
                );
            } catch (Exception ignored) {
                int topY = fy + 14 - litHeight;
                graphics.fill(fx + 2, topY, fx + 12, fy + 13, 0xFFFF4500);
                graphics.fill(fx + 4, topY + 2, fx + 10, fy + 13, 0xFFFF9900);
                graphics.fill(fx + 5, Math.min(fy + 11, topY + 4), fx + 9, fy + 13, 0xFFFFEE55);
            }
        } else {
            graphics.fill(fx + 5, fy + 10, fx + 9, fy + 13, 0xFF3A1515);
            graphics.fill(fx + 6, fy + 7, fx + 8, fy + 10, 0xFF2D1010);
        }
    }

    private void renderTimerAndProgress(GuiGraphicsExtractor graphics, int px, int py) {
        int panelW = 42;
        boolean burning = this.menu.isBurning();
        boolean full = this.menu.isOutputFull();

        // 1. Countdown Timer Badge (top: py .. py + 13)
        graphics.fill(px - 1, py - 1, px + panelW + 1, py + 13, 0xFF4A5568);
        graphics.fill(px, py, px + panelW, py + 12, 0xFF12151B);

        if (full) {
            graphics.centeredText(this.font, "FULL", px + panelW / 2, py + 2, 0xFFFF4444);
        } else {
            int remSec = this.menu.getRemainingProductionSeconds();
            int mins = remSec / 60;
            int secs = remSec % 60;
            String timerStr = String.format("%d:%02d", mins, secs);
            int timerColor = burning ? 0xFFFFD166 : 0xFFCC4444;
            graphics.centeredText(this.font, timerStr, px + panelW / 2, py + 2, timerColor);
        }

        // 2. Production Progress Bar towards +1 Villager (middle: py + 16 .. py + 24)
        int barY = py + 16;
        int barH = 7;
        graphics.fill(px - 1, barY - 1, px + panelW + 1, barY + barH + 1, 0xFF3A4252);
        graphics.fill(px, barY, px + panelW, barY + barH, 0xFF161920);

        float prodRatio = full ? 1.0f : this.menu.getProductionProgress();
        int fillW = Math.round(prodRatio * (panelW - 2));
        if (fillW > 0) {
            int barColor = full ? 0xFFFF4444 : (burning ? 0xFF4ADE80 : 0xFF64748B);
            graphics.fill(px + 1, barY + 1, px + 1 + fillW, barY + barH - 1, barColor);
        }

        // 3. Bottom status label
        int activeBars = this.menu.getActiveFuelBars();
        String statusText;
        int statusColor;
        if (full) {
            statusText = "8/8 FULL";
            statusColor = 0xFFFF4444;
        } else if (burning) {
            statusText = (activeBars * 10) + "% FUEL";
            statusColor = 0xFFFF5555;
        } else {
            statusText = "NO FOOD";
            statusColor = 0xFF882222;
        }
        graphics.centeredText(this.font, statusText, px + panelW / 2, py + 27, statusColor);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);

        // Tooltip for 10-bar Fuel Counter or empty Food Slot
        if (this.isHovering(10, 19, 14, 43, mouseX, mouseY)
                || (this.isHovering(30, 43, 16, 16, mouseX, mouseY) && !this.menu.getSlot(0).hasItem())) {
            List<Component> lines = new ArrayList<>();
            int activeBars = this.menu.getActiveFuelBars();
            int fuelSec = (int) Math.ceil(this.menu.getFuelTime() / 20.0);
            lines.add(Component.literal("Food Fuel: " + (activeBars * 10) + "% (" + activeBars + "/10 Bars)").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            if (this.menu.isBurning()) {
                lines.add(Component.literal("Fuel Time Left: " + formatSeconds(fuelSec)).withStyle(ChatFormatting.GOLD));
            }
            lines.add(Component.literal("Valid Food Sources:").withStyle(ChatFormatting.YELLOW));
            lines.add(Component.literal("• 3 Bread = 1 Villager").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("• 12 Carrots, Potatoes, or Beetroots = 1 Villager").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Each bar = 10% fuel (Dark Red = Spent)").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        } else if (this.isHovering(51, 21, 42, 36, mouseX, mouseY)) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("Villager Spawner: +1 Villager / 10:00").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            if (this.menu.isOutputFull()) {
                lines.add(Component.literal("Storage Full (8/8 Villagers)! Remove villagers to resume.").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            } else {
                lines.add(Component.literal("Next Villager In: " + formatSeconds(this.menu.getRemainingProductionSeconds())).withStyle(ChatFormatting.YELLOW));
                if (!this.menu.isBurning()) {
                    lines.add(Component.literal("Paused — Needs Food (Bread, Carrot, Potato, or Beetroot)!").withStyle(ChatFormatting.RED));
                }
            }
            graphics.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
        }
    }

    private static String formatSeconds(int totalSec) {
        int m = totalSec / 60;
        int s = totalSec % 60;
        return String.format("%d:%02d", m, s);
    }
}
