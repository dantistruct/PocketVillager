package com.villagercrates.client;

import com.villagercrates.util.RestockHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders a live Restock Cooldown Timer (time + ticks) directly on the MerchantScreen
 * whenever any trade offer is on cooldown (out of stock).
 */
public final class TradeCooldownHud {
    private static final int MERCHANT_IMAGE_WIDTH = 276;
    private static final int MERCHANT_IMAGE_HEIGHT = 166;

    private TradeCooldownHud() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof MerchantScreen merchantScreen) {
                ScreenEvents.afterExtract(screen).register((s, graphics, mouseX, mouseY, tickDelta) ->
                        renderRestockCooldown(merchantScreen, graphics, mouseX, mouseY));
            }
        });
    }

    private static void renderRestockCooldown(MerchantScreen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.font == null) {
            return;
        }

        MerchantOffers offers = screen.getMenu().getOffers();
        if (offers.isEmpty()) {
            return;
        }

        int outOfStockCount = 0;
        for (MerchantOffer offer : offers) {
            if (offer.isOutOfStock()) {
                outOfStockCount++;
            }
        }
        if (outOfStockCount == 0) {
            return;
        }

        Font font = mc.font;
        long clockTime = mc.level.getOverworldClockTime();
        long ticksLeft = RestockHelper.getTicksUntilNextRestock(clockTime);
        long windowTicks = Math.max(1L, RestockHelper.getCurrentWaitWindowTicks(clockTime));
        float progress = Math.max(0.0f, Math.min(1.0f, 1.0f - ((float) ticksLeft / (float) windowTicks)));

        String timeStr = RestockHelper.formatTime(ticksLeft);
        String headerText = "Restock: " + timeStr + " (" + ticksLeft + "t)";
        String subText = outOfStockCount == 1 ? "1 trade on cooldown" : outOfStockCount + " trades on cooldown";

        int leftPos = (screen.width - MERCHANT_IMAGE_WIDTH) / 2;
        int topPos = (screen.height - MERCHANT_IMAGE_HEIGHT) / 2;

        // Place sleek cooldown banner neatly above the right-hand trade panel
        int textW = Math.max(font.width(headerText), font.width(subText));
        int panelW = Math.max(142, textW + 14);
        int panelH = 29;
        int panelX = leftPos + MERCHANT_IMAGE_WIDTH - panelW;
        int panelY = Math.max(4, topPos - panelH - 4);

        // Dark charcoal Minecraft-styled panel with crisp gold/amber border
        graphics.fill(panelX - 1, panelY - 1, panelX + panelW + 1, panelY + panelH + 1, 0xFF5A6678);
        graphics.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xEE14171F);
        // Subtle top accent strip
        graphics.fill(panelX, panelY, panelX + panelW, panelY + 1, 0xFFFFB300);

        // Countdown text (time + ticks)
        graphics.text(font, headerText, panelX + 7, panelY + 4, 0xFFFFD166, true);
        // Sub-label (how many items/trades are on cooldown)
        graphics.text(font, subText, panelX + 7, panelY + 14, 0xFFFF6B6B, false);

        // Progress bar along the bottom of the badge
        int barX = panelX + 6;
        int barY = panelY + panelH - 5;
        int barW = panelW - 12;
        graphics.fill(barX, barY, barX + barW, barY + 3, 0xFF262B36);
        int fillW = Math.round(progress * barW);
        if (fillW > 0) {
            int barColor = ticksLeft <= 400 ? 0xFF55FF55 : 0xFFFFB300;
            graphics.fill(barX, barY, barX + fillW, barY + 3, barColor);
        }

        // Hover tooltip on the cooldown badge or over the trade arrow area
        boolean hoverBadge = mouseX >= panelX && mouseX <= panelX + panelW && mouseY >= panelY && mouseY <= panelY + panelH;
        boolean hoverTradeArrow = mouseX >= leftPos + 186 && mouseX <= leftPos + 214 && mouseY >= topPos + 35 && mouseY <= topPos + 57;

        if (hoverBadge || hoverTradeArrow) {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal("Trader Restock Cooldown").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            lines.add(Component.literal("Time Remaining: " + timeStr + " (" + ticksLeft + " ticks)").withStyle(ChatFormatting.YELLOW));
            lines.add(Component.literal("Locked Trades: " + outOfStockCount + " / " + offers.size()).withStyle(ChatFormatting.RED));
            lines.add(Component.literal("Restocks twice daily at 08:00 (2000t) & 14:00 (8000t)").withStyle(ChatFormatting.GRAY));
            lines.add(Component.literal("Sleeping advances time toward morning restock.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            graphics.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }
}
