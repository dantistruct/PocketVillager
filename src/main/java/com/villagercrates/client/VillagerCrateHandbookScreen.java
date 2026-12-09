package com.villagercrates.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.villagercrates.VillagerCrates;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Custom 2-page open-book GUI for "VillagerCrate: Handbook" rendered in 100%
 * authentic 1:1 in-game Minecraft pixel art and native Minecraft font.
 */
public class VillagerCrateHandbookScreen extends Screen {
    private static final int BOOK_WIDTH = 312;
    private static final int BOOK_HEIGHT = 204;
    private static final int PAGE_WIDTH = 126;
    private static final int LEFT_PAGE_OFFSET_X = 20;
    private static final int RIGHT_PAGE_OFFSET_X = 166;
    private static final int PAGE_TOP_OFFSET_Y = 14;
    private static final int TOTAL_SPREADS = 4;

    private static final int COLOR_HEADING = 0xFF4F267A;
    private static final int COLOR_SUBHEAD = 0xFF1B662B;
    private static final int COLOR_BODY = 0xFF2B2118;
    private static final int COLOR_MUTED = 0xFF6B5942;
    private static final int COLOR_DIVIDER = 0xFFC49A36;

    private static final Identifier TEX_OPEN_BOOK = tex("open_book.png");
    private static final Identifier TEX_LOGO = tex("logo.png");
    private static final Identifier TEX_CRAFTING_TABLE = Identifier.withDefaultNamespace("textures/gui/container/crafting_table.png");
    private static final Identifier TEX_MOUSE_LEFT = tex("icon_mouse_left.png");
    private static final Identifier TEX_MOUSE_RIGHT = tex("icon_mouse_right.png");
    private static final Identifier TEX_MOUSE_MIDDLE = tex("icon_mouse_middle.png");
    private static final Identifier TEX_AUTO_BREEDER = tex("automation_breeder.png");
    private static final Identifier TEX_AUTO_GOLEM = tex("automation_golem.png");

    private static final ItemStack GLASS_STACK = new ItemStack(Items.GLASS);
    private static final ItemStack CRATE_STACK = new ItemStack(VillagerCrates.VILLAGER_CRATE_ITEM);
    private static final ItemStack VILLAGER_OUTPUT_STACK = new ItemStack(VillagerCrates.VILLAGER_HOLDING_ITEM);
    private static final ItemStack COMPARATOR_STACK = new ItemStack(Items.COMPARATOR);

    private static final ItemStack[] BED_CYCLE = {
            new ItemStack(Items.BED.red()),
            new ItemStack(Items.BED.blue()),
            new ItemStack(Items.BED.white()),
            new ItemStack(Items.BED.lime()),
            new ItemStack(Items.BED.yellow()),
            new ItemStack(Items.BED.purple()),
            new ItemStack(Items.BED.cyan()),
            new ItemStack(Items.BED.orange())
    };

    private static final ItemStack[] FOOD_CYCLE = {
            new ItemStack(Items.BREAD),
            new ItemStack(Items.CARROT),
            new ItemStack(Items.POTATO),
            new ItemStack(Items.BEETROOT)
    };

    private static final ItemStack[] FUEL_CYCLE = {
            new ItemStack(Items.COAL),
            new ItemStack(Items.CHARCOAL),
            new ItemStack(Items.BLAZE_ROD),
            new ItemStack(Items.LAVA_BUCKET)
    };

    private static final ItemStack[] GOLEM_OUT_CYCLE = {
            new ItemStack(Items.IRON_ORE),
            new ItemStack(Items.BUCKET)
    };

    private static final List<TocDefinition> TOC_ITEMS = List.of(
            new TocDefinition("Crafting Recipe", 3, 1),
            new TocDefinition("Capturing Mobs", 4, 1),
            new TocDefinition("Trading & Moving", 5, 2),
            new TocDefinition("Spawner Crates", 6, 2),
            new TocDefinition("Breeder Automation", 7, 3),
            new TocDefinition("Golem Automation", 8, 3)
    );

    private int spread = 0;
    private int leftPos;
    private int topPos;

    private PageButton prevButton;
    private PageButton nextButton;
    private Button contentsButton;

    private final List<ControlHitbox> controlHitboxes = new ArrayList<>();
    private final List<TocHitbox> tocHitboxes = new ArrayList<>();
    private final List<TooltipHitbox> tooltipHitboxes = new ArrayList<>();

    public VillagerCrateHandbookScreen() {
        super(Component.literal("VillagerCrate: Handbook"));
    }

    private static Identifier tex(String fileName) {
        return Identifier.fromNamespaceAndPath(VillagerCrates.MOD_ID, "textures/gui/handbook/" + fileName);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - BOOK_WIDTH) / 2;
        this.topPos = (this.height - BOOK_HEIGHT) / 2;

        this.prevButton = this.addRenderableWidget(
                new PageButton(this.leftPos + 18, this.topPos + 178, false, btn -> setSpread(this.spread - 1), true)
        );
        this.nextButton = this.addRenderableWidget(
                new PageButton(this.leftPos + 271, this.topPos + 178, true, btn -> setSpread(this.spread + 1), true)
        );
        this.contentsButton = this.addRenderableWidget(
                Button.builder(Component.literal("Contents"), btn -> setSpread(0))
                        .bounds(this.leftPos + 128, this.topPos + 178, 56, 14)
                        .build()
        );
        this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                        .bounds(this.width / 2 - 50, Math.min(this.height - 22, this.topPos + BOOK_HEIGHT + 6), 100, 20)
                        .build()
        );

        updateNavigationButtons();
    }

    private void setSpread(int target) {
        int clamped = Math.max(0, Math.min(TOTAL_SPREADS - 1, target));
        if (clamped != this.spread) {
            this.spread = clamped;
            updateNavigationButtons();
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
        }
    }

    private void updateNavigationButtons() {
        if (this.prevButton != null) {
            this.prevButton.visible = this.spread > 0;
        }
        if (this.nextButton != null) {
            this.nextButton.visible = this.spread < TOTAL_SPREADS - 1;
        }
        if (this.contentsButton != null) {
            this.contentsButton.visible = this.spread > 0;
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_PAGEDOWN) {
            if (this.spread < TOTAL_SPREADS - 1) {
                setSpread(this.spread + 1);
                return true;
            }
        } else if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_PAGEUP) {
            if (this.spread > 0) {
                setSpread(this.spread - 1);
                return true;
            }
        } else if (key == InputConstants.KEY_HOME && this.spread != 0) {
            setSpread(0);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();
            for (TocHitbox toc : this.tocHitboxes) {
                if (mx >= toc.x && mouseInRange(mx, toc.x, toc.w) && mouseInRange(my, toc.y, toc.h)) {
                    setSpread(toc.targetSpread);
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static boolean mouseInRange(double pos, int start, int size) {
        return pos >= start && pos < start + size;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        // 1:1 authentic vanilla book texture blit (312x204)
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEX_OPEN_BOOK,
                this.leftPos,
                this.topPos,
                0.0f,
                0.0f,
                BOOK_WIDTH,
                BOOK_HEIGHT,
                BOOK_WIDTH,
                BOOK_HEIGHT,
                BOOK_WIDTH,
                BOOK_HEIGHT
        );
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.controlHitboxes.clear();
        this.tocHitboxes.clear();
        this.tooltipHitboxes.clear();

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int lx = this.leftPos + LEFT_PAGE_OFFSET_X;
        int rx = this.leftPos + RIGHT_PAGE_OFFSET_X;
        int py = this.topPos + PAGE_TOP_OFFSET_Y;

        switch (this.spread) {
            case 0 -> {
                renderIntroPage(graphics, lx, py);
                renderTocPage(graphics, rx, py, mouseX, mouseY);
            }
            case 1 -> {
                renderCraftingPage(graphics, lx, py);
                renderCapturingPage(graphics, rx, py);
            }
            case 2 -> {
                renderTradingMovingPage(graphics, lx, py);
                renderSpawnerCratesPage(graphics, rx, py);
            }
            case 3 -> {
                renderBreederAutomationPage(graphics, lx, py);
                renderGolemAutomationPage(graphics, rx, py);
            }
            default -> {
                renderIntroPage(graphics, lx, py);
                renderTocPage(graphics, rx, py, mouseX, mouseY);
            }
        }

        // Page numbers in bottom margin
        int leftNum = this.spread * 2 + 1;
        int rightNum = this.spread * 2 + 2;
        graphics.centeredText(this.font, String.valueOf(leftNum), lx + PAGE_WIDTH / 2, this.topPos + 183, COLOR_MUTED);
        graphics.centeredText(this.font, String.valueOf(rightNum), rx + PAGE_WIDTH / 2, this.topPos + 183, COLOR_MUTED);

        renderHoverTooltips(graphics, mouseX, mouseY);
    }

    private void renderHoverTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        for (TooltipHitbox box : this.tooltipHitboxes) {
            if (mouseX >= box.x && mouseX < box.x + box.w && mouseY >= box.y && mouseY < box.y + box.h) {
                if (box.customLines != null) {
                    graphics.setComponentTooltipForNextFrame(this.font, box.customLines, mouseX, mouseY);
                } else if (box.stack != null) {
                    graphics.setTooltipForNextFrame(this.font, box.stack, mouseX, mouseY);
                }
                return;
            }
        }

        for (ControlHitbox box : this.controlHitboxes) {
            if (mouseX >= box.x && mouseX < box.x + box.w && mouseY >= box.y && mouseY < box.y + box.h) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(box.tooltip), mouseX, mouseY);
                return;
            }
        }
    }

    private void drawPageHeading(GuiGraphicsExtractor graphics, String title, int x, int y) {
        graphics.text(this.font, Component.literal(title).withStyle(ChatFormatting.BOLD), x, y, COLOR_HEADING, false);
        graphics.fill(x, y + 10, x + PAGE_WIDTH, y + 11, COLOR_DIVIDER);
    }

    // -------------------------------------------------------------------------
    // Spread 0: Page 1 (Intro) & Page 2 (Table of Contents)
    // -------------------------------------------------------------------------

    private void renderIntroPage(GuiGraphicsExtractor graphics, int x, int y) {
        // 1:1 native 64x64 pixel-art mod logo
        int logoSize = 64;
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEX_LOGO,
                x + (PAGE_WIDTH - logoSize) / 2,
                y + 2,
                0.0f,
                0.0f,
                logoSize,
                logoSize,
                64,
                64,
                64,
                64
        );

        Component titleComp = Component.literal("VillagerCrates").withStyle(ChatFormatting.BOLD);
        int titleW = this.font.width(titleComp);
        graphics.text(this.font, titleComp, x + (PAGE_WIDTH - titleW) / 2, y + 70, COLOR_HEADING, false);
        graphics.fill(x + 15, y + 81, x + PAGE_WIDTH - 15, y + 82, COLOR_DIVIDER);

        Component welcome = Component.literal(
                "Welcome to VillagerCrates, where you can have your villagers easily stored and ready to trade!"
        );
        graphics.textWithWordWrap(this.font, welcome, x + 2, y + 88, PAGE_WIDTH - 4, COLOR_BODY, false);

        Component sub = Component.literal("Official Handbook").withStyle(ChatFormatting.ITALIC);
        int subW = this.font.width(sub);
        graphics.text(this.font, sub, x + (PAGE_WIDTH - subW) / 2, y + 150, COLOR_MUTED, false);
    }

    private void renderTocPage(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
        drawPageHeading(graphics, "Table of Contents", x, y);

        int rowY = y + 17;
        int rowHeight = 14;
        for (TocDefinition item : TOC_ITEMS) {
            boolean hovered = mouseX >= x - 2 && mouseX <= x + PAGE_WIDTH + 2
                    && mouseY >= rowY - 1 && mouseY < rowY + rowHeight - 1;
            if (hovered) {
                graphics.fill(x - 2, rowY - 1, x + PAGE_WIDTH + 2, rowY + rowHeight - 2, 0x33B8860B);
            }
            int textColor = hovered ? COLOR_HEADING : COLOR_BODY;
            String pageStr = String.valueOf(item.pageNumber);
            int numW = this.font.width(pageStr);
            graphics.text(this.font, item.label, x + 2, rowY + 2, textColor, false);
            graphics.text(this.font, pageStr, x + PAGE_WIDTH - numW - 2, rowY + 2, hovered ? COLOR_HEADING : COLOR_MUTED, false);

            int labelEnd = x + 4 + this.font.width(item.label);
            int numStart = x + PAGE_WIDTH - numW - 5;
            for (int dx = labelEnd + 2; dx < numStart; dx += 4) {
                graphics.fill(dx, rowY + 8, dx + 1, rowY + 9, 0x668C7756);
            }

            this.tocHitboxes.add(new TocHitbox(x - 2, rowY - 1, PAGE_WIDTH + 4, rowHeight - 1, item.targetSpread));
            rowY += rowHeight;
        }

        int legendY = y + 107;
        graphics.fill(x, legendY, x + PAGE_WIDTH, legendY + 1, COLOR_DIVIDER);
        graphics.text(this.font, Component.literal("Controls").withStyle(ChatFormatting.BOLD), x, legendY + 4, COLOR_SUBHEAD, false);

        drawFlow(graphics, x, legendY + 17, PAGE_WIDTH, List.of(
                ctrl("key.use", "Use"),
                txt(" Use   "),
                ctrl("key.attack", "Mine"),
                txt(" Mine")
        ));
        drawFlow(graphics, x, legendY + 35, PAGE_WIDTH, List.of(
                ctrl("key.sneak", "Sneak"),
                txt(" Sneak  "),
                ctrl("key.drop", "Drop"),
                txt(" Drop")
        ));
    }

    // -------------------------------------------------------------------------
    // Spread 1: Page 3 (Crafting Recipe) & Page 4 (Capturing Mobs)
    // -------------------------------------------------------------------------

    private void renderCraftingPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Crafting Recipe", x, y);

        Component subtitle = Component.literal("Villager Crate").withStyle(ChatFormatting.BOLD);
        int subW = this.font.width(subtitle);
        graphics.text(this.font, subtitle, x + (PAGE_WIDTH - subW) / 2, y + 15, COLOR_SUBHEAD, false);

        // 1:1 vanilla crafting_table.png region (u=24..150, v=12..74 -> 126x62)
        int gridW = 126;
        int gridH = 62;
        int gx = x + (PAGE_WIDTH - gridW) / 2;
        int gy = y + 28;

        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEX_CRAFTING_TABLE,
                gx,
                gy,
                24.0f,
                12.0f,
                gridW,
                gridH,
                gridW,
                gridH,
                256,
                256
        );
        // Vanilla 1px panel bevel frame around cropped crafting_table.png region
        graphics.fill(gx - 1, gy - 1, gx + gridW, gy, 0xFFFFFFFF);
        graphics.fill(gx - 1, gy, gx, gy + gridH, 0xFFFFFFFF);
        graphics.fill(gx, gy + gridH, gx + gridW + 1, gy + gridH + 1, 0xFF555555);
        graphics.fill(gx + gridW, gy, gx + gridW + 1, gy + gridH, 0xFF555555);
        graphics.fill(gx + gridW, gy - 1, gx + gridW + 1, gy, 0xFFC6C6C6);
        graphics.fill(gx - 1, gy + gridH, gx, gy + gridH + 1, 0xFFC6C6C6);

        // Exact vanilla slot offsets relative to u=24, v=12:
        // Corners (0,0), (0,2), (2,0), (2,2) -> Glass
        drawItemWithTooltip(graphics, gx + 6, gy + 5, GLASS_STACK, null);
        drawItemWithTooltip(graphics, gx + 42, gy + 5, GLASS_STACK, null);
        drawItemWithTooltip(graphics, gx + 6, gy + 41, GLASS_STACK, null);
        drawItemWithTooltip(graphics, gx + 42, gy + 41, GLASS_STACK, null);

        // Center (1,1) -> Cycling Beds + '#' tag badge
        int bedIdx = (int) ((System.currentTimeMillis() / 1200L) % BED_CYCLE.length);
        ItemStack bedStack = BED_CYCLE[bedIdx];
        int bedX = gx + 24;
        int bedY = gy + 23;
        drawItemWithTooltip(graphics, bedX, bedY, bedStack, List.of(
                bedStack.getHoverName().copy().withStyle(ChatFormatting.WHITE),
                Component.literal("Any Bed (#minecraft:beds)").withStyle(ChatFormatting.GOLD)
        ));

        // Output slot -> Villager Crate
        drawItemWithTooltip(graphics, gx + 100, gy + 23, CRATE_STACK, null);

        // Render '#' tag badge on a higher stratum so it overlays the 3D bed cleanly
        graphics.nextStratum();
        drawTagHashBadge(graphics, bedX + 9, bedY);

        Component desc = Component.literal(
                "Craft a Villager Crate using any bed color. Holds 1 Villager and 1 Workstation."
        );
        graphics.textWithWordWrap(this.font, desc, x, y + 100, PAGE_WIDTH, COLOR_BODY, false);
    }

    private void drawItemWithTooltip(GuiGraphicsExtractor graphics, int sx, int sy, ItemStack stack, List<Component> customTooltip) {
        graphics.item(stack, sx, sy);
        this.tooltipHitboxes.add(new TooltipHitbox(sx, sy, 16, 16, stack, customTooltip));
    }

    private void drawTagHashBadge(GuiGraphicsExtractor graphics, int bx, int by) {
        graphics.fill(bx + 1, by + 2, bx + 7, by + 3, 0xFF222222);
        graphics.fill(bx + 1, by + 5, bx + 7, by + 6, 0xFF222222);
        graphics.fill(bx + 2, by + 1, bx + 3, by + 7, 0xFF222222);
        graphics.fill(bx + 5, by + 1, bx + 6, by + 7, 0xFF222222);

        graphics.fill(bx, by + 1, bx + 6, by + 2, 0xFFFFFFFF);
        graphics.fill(bx, by + 4, bx + 6, by + 5, 0xFFFFFFFF);
        graphics.fill(bx + 1, by, bx + 2, by + 6, 0xFFFFFFFF);
        graphics.fill(bx + 4, by, bx + 5, by + 6, 0xFFFFFFFF);
    }

    private void renderCapturingPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Capturing Mobs", x, y);

        int cy = y + 16;
        cy = drawSectionLabel(graphics, "Workstation:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                txt("Hold empty crate & press "),
                ctrl("key.sneak", "Sneak"),
                txt(" + "),
                ctrl("key.use", "Use"),
                txt(" on any job block.")
        ));

        cy += 6;
        cy = drawSectionLabel(graphics, "Villager:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                txt("Hold crate & press "),
                ctrl("key.sneak", "Sneak"),
                txt(" + "),
                ctrl("key.use", "Use"),
                txt(" (or "),
                ctrl("key.use", "Use"),
                txt(") on an adult villager.")
        ));

        cy += 6;
        graphics.textWithWordWrap(
                this.font,
                Component.literal("Supports vanilla & modded workstations.").withStyle(ChatFormatting.ITALIC),
                x,
                cy,
                PAGE_WIDTH,
                COLOR_MUTED,
                false
        );
    }

    // -------------------------------------------------------------------------
    // Spread 2: Page 5 (Trading & Moving) & Page 6 (Spawner Crates)
    // -------------------------------------------------------------------------

    private void renderTradingMovingPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Trading & Moving", x, y);

        int cy = y + 16;
        cy = drawSectionLabel(graphics, "Place & Trade:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                ctrl("key.use", "Use"),
                txt(" places crate or opens trades. Hold "),
                ctrl("key.sneak", "Sneak"),
                txt(" to place beside crates.")
        ));

        cy += 5;
        cy = drawSectionLabel(graphics, "Extract & Release:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                txt("Empty hand + "),
                ctrl("key.sneak", "Sneak"),
                txt(" + "),
                ctrl("key.use", "Use"),
                txt(" picks up villager. "),
                ctrl("key.use", "Use"),
                txt(" releases it.")
        ));

        cy += 5;
        cy = drawSectionLabel(graphics, "Drop / Mine:", x, cy);
        drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                ctrl("key.drop", "Drop"),
                txt(" drops item. "),
                ctrl("key.attack", "Attack / Mine"),
                txt(" mines crate losslessly.")
        ));
    }

    private void renderSpawnerCratesPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Spawner Crates", x, y);

        int cy = y + 16;
        cy = drawSectionLabel(graphics, "Villager Spawner:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                txt("Capture 2 Villagers in a Bed Crate with "),
                ctrl("key.sneak", "Sneak"),
                txt(" + "),
                ctrl("key.use", "Use"),
                txt(". Open via "),
                ctrl("key.use", "Use"),
                txt(". 3 Bread or 12 crops = 1 Villager / 10m.")
        ));

        cy += 5;
        cy = drawSectionLabel(graphics, "Golem Spawner:", x, cy);
        cy = drawFlow(graphics, x, cy, PAGE_WIDTH, List.of(
                txt("1. "),
                ctrl("key.sneak", "Sneak"),
                txt(" + "),
                ctrl("key.use", "Use"),
                txt(" Cobblestone with empty crate.")
        ));
        drawFlow(graphics, x, cy + 2, PAGE_WIDTH, List.of(
                txt("2. "),
                ctrl("key.use", "Use"),
                txt(" an Iron Golem. Fuel = 5 Iron Ore / 3m.")
        ));
    }

    // -------------------------------------------------------------------------
    // Spread 3: Page 7 (Breeder Automation) & Page 8 (Golem Automation)
    // -------------------------------------------------------------------------

    private void renderBreederAutomationPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Breeder Automation", x, y);

        int imgY = y + 16;
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEX_AUTO_BREEDER,
                x,
                imgY,
                0.0f,
                0.0f,
                126,
                86,
                126,
                86,
                126,
                86
        );

        // Live in-game Minecraft ItemStack overlays beside input/output arrows & comparator
        int foodIdx = (int) ((System.currentTimeMillis() / 1200L) % FOOD_CYCLE.length);
        drawItemWithTooltip(graphics, x + 4, imgY + 7, FOOD_CYCLE[foodIdx], List.of(
                Component.literal("Food Input (Slot 0)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("3 Bread or 12 Carrots/Potatoes/Beetroots").withStyle(ChatFormatting.GRAY)
        ));
        drawItemWithTooltip(graphics, x + 4, imgY + 57, VILLAGER_OUTPUT_STACK, List.of(
                Component.literal("Bred Villager Output").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                Component.literal("Pulled by bottom hopper into chest").withStyle(ChatFormatting.GRAY)
        ));
        drawItemWithTooltip(graphics, x + 102, imgY + 10, COMPARATOR_STACK, List.of(
                Component.literal("Redstone Comparator").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal("Reads spawner storage fill level").withStyle(ChatFormatting.GRAY)
        ));
        this.tooltipHitboxes.add(new TooltipHitbox(x + 86, imgY + 26, 32, 20, COMPARATOR_STACK, List.of(
                Component.literal("Redstone Comparator").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal("Reads spawner storage fill level").withStyle(ChatFormatting.GRAY)
        )));

        int ty = imgY + 91;
        ty = drawLabeledLine(graphics, "Top/Sides:", "Hoppers feed Slot 0.", x, ty);
        ty = drawLabeledLine(graphics, "Bottom:", "Pulls bred Villagers.", x, ty);
        drawLabeledLine(graphics, "Comparator:", "Reads fill level.", x, ty);
    }

    private void renderGolemAutomationPage(GuiGraphicsExtractor graphics, int x, int y) {
        drawPageHeading(graphics, "Golem Automation", x, y);

        int imgY = y + 16;
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                TEX_AUTO_GOLEM,
                x,
                imgY,
                0.0f,
                0.0f,
                126,
                86,
                126,
                86,
                126,
                86
        );

        int fuelIdx = (int) ((System.currentTimeMillis() / 1200L) % FUEL_CYCLE.length);
        int outIdx = (int) ((System.currentTimeMillis() / 1400L) % GOLEM_OUT_CYCLE.length);
        drawItemWithTooltip(graphics, x + 4, imgY + 7, FUEL_CYCLE[fuelIdx], List.of(
                Component.literal("Fuel Input (Slot 0)").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                Component.literal("Accepts any furnace fuel").withStyle(ChatFormatting.GRAY)
        ));
        drawItemWithTooltip(graphics, x + 4, imgY + 57, GOLEM_OUT_CYCLE[outIdx], List.of(
                Component.literal("Golem Output").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("5 Iron Ore / 3m + empty Buckets").withStyle(ChatFormatting.GRAY)
        ));
        drawItemWithTooltip(graphics, x + 102, imgY + 10, COMPARATOR_STACK, List.of(
                Component.literal("Redstone Comparator").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal("Reads spawner storage fill level").withStyle(ChatFormatting.GRAY)
        ));
        this.tooltipHitboxes.add(new TooltipHitbox(x + 86, imgY + 26, 32, 20, COMPARATOR_STACK, List.of(
                Component.literal("Redstone Comparator").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                Component.literal("Reads spawner storage fill level").withStyle(ChatFormatting.GRAY)
        )));

        int ty = imgY + 91;
        ty = drawLabeledLine(graphics, "Top/Sides:", "Hoppers feed fuel.", x, ty);
        ty = drawLabeledLine(graphics, "Bottom:", "Pulls Ore & Buckets.", x, ty);
        graphics.textWithWordWrap(
                this.font,
                Component.literal("Mining & blasts keep mobs and fuel safe!").withStyle(ChatFormatting.ITALIC),
                x,
                ty + 2,
                PAGE_WIDTH,
                COLOR_MUTED,
                false
        );
    }

    private int drawSectionLabel(GuiGraphicsExtractor graphics, String label, int x, int y) {
        graphics.text(this.font, Component.literal(label).withStyle(ChatFormatting.BOLD), x, y, COLOR_SUBHEAD, false);
        return y + 11;
    }

    private int drawLabeledLine(GuiGraphicsExtractor graphics, String label, String rest, int x, int y) {
        int w = this.font.width(Component.literal(label + " ").withStyle(ChatFormatting.BOLD));
        graphics.text(this.font, Component.literal(label).withStyle(ChatFormatting.BOLD), x, y, COLOR_SUBHEAD, false);
        int avail = PAGE_WIDTH - w;
        if (this.font.width(rest) <= avail) {
            graphics.text(this.font, rest, x + w, y, COLOR_BODY, false);
            return y + 11;
        }
        graphics.textWithWordWrap(this.font, Component.literal(rest), x, y + 10, PAGE_WIDTH, COLOR_BODY, false);
        return y + 21;
    }

    // -------------------------------------------------------------------------
    // Inline Text + Visual Control Icon Flow Engine
    // -------------------------------------------------------------------------

    private FlowToken txt(String text) {
        return new FlowToken(text, null, null);
    }

    private FlowToken ctrl(String keybindId, String actionLabel) {
        return new FlowToken(null, keybindId, actionLabel);
    }

    private int drawFlow(GuiGraphicsExtractor graphics, int startX, int startY, int maxWidth, List<FlowToken> tokens) {
        List<RenderPiece> pieces = new ArrayList<>();
        for (FlowToken token : tokens) {
            if (token.keybindId != null) {
                ControlVisual visual = resolveControlVisual(token.keybindId, token.actionLabel);
                pieces.add(new RenderPiece(null, visual, visual.width));
            } else if (token.text != null) {
                splitWordsPreservingSpaces(token.text, pieces);
            }
        }

        List<List<RenderPiece>> lines = new ArrayList<>();
        List<RenderPiece> currentLine = new ArrayList<>();
        int currentW = 0;

        for (RenderPiece piece : pieces) {
            boolean isWhitespaceOnly = piece.word != null && piece.word.isBlank();
            if (currentLine.isEmpty() && isWhitespaceOnly) {
                continue;
            }
            if (!currentLine.isEmpty() && currentW + piece.width > maxWidth) {
                trimTrailingBlank(currentLine);
                lines.add(currentLine);
                currentLine = new ArrayList<>();
                currentW = 0;
                if (isWhitespaceOnly) {
                    continue;
                }
            }
            currentLine.add(piece);
            currentW += piece.width;
        }
        if (!currentLine.isEmpty()) {
            trimTrailingBlank(currentLine);
            lines.add(currentLine);
        }

        int cy = startY;
        for (List<RenderPiece> line : lines) {
            boolean hasIcon = line.stream().anyMatch(p -> p.visual != null);
            int lineHeight = hasIcon ? 16 : 10;
            int textOffsetY = hasIcon ? 3 : 0;
            int cx = startX;

            for (RenderPiece piece : line) {
                if (piece.word != null) {
                    graphics.text(this.font, piece.word, cx, cy + textOffsetY, COLOR_BODY, false);
                } else if (piece.visual != null) {
                    drawControlVisual(graphics, piece.visual, cx, cy);
                }
                cx += piece.width;
            }
            cy += lineHeight;
        }
        return cy;
    }

    private void splitWordsPreservingSpaces(String text, List<RenderPiece> out) {
        int i = 0;
        int n = text.length();
        while (i < n) {
            boolean space = text.charAt(i) == ' ';
            int j = i + 1;
            while (j < n && (text.charAt(j) == ' ') == space) {
                j++;
            }
            String chunk = text.substring(i, j);
            out.add(new RenderPiece(chunk, null, this.font.width(chunk)));
            i = j;
        }
    }

    private static void trimTrailingBlank(List<RenderPiece> line) {
        while (!line.isEmpty()) {
            RenderPiece last = line.get(line.size() - 1);
            if (last.word != null && last.word.isBlank()) {
                line.remove(line.size() - 1);
            } else {
                break;
            }
        }
    }

    private ControlVisual resolveControlVisual(String keybindId, String actionLabel) {
        KeyMapping mapping = KeyMapping.get(keybindId);
        String saveStr = mapping != null ? mapping.saveString() : "";
        String humanName = mapping != null ? mapping.getTranslatedKeyMessage().getString() : keybindId;

        if ("key.mouse.left".equals(saveStr)) {
            return new ControlVisual(ControlKind.MOUSE_LEFT, null, 11, 15,
                    Component.literal("Left Click (" + actionLabel + ")").withStyle(ChatFormatting.GOLD));
        }
        if ("key.mouse.right".equals(saveStr)) {
            return new ControlVisual(ControlKind.MOUSE_RIGHT, null, 11, 15,
                    Component.literal("Right Click (" + actionLabel + ")").withStyle(ChatFormatting.GOLD));
        }
        if ("key.mouse.middle".equals(saveStr)) {
            return new ControlVisual(ControlKind.MOUSE_MIDDLE, null, 11, 15,
                    Component.literal("Middle Click (" + actionLabel + ")").withStyle(ChatFormatting.GOLD));
        }

        String shortLabel = shortenKeyLabel(saveStr, humanName);
        int keyW = Math.max(14, this.font.width(shortLabel) + 8);
        return new ControlVisual(ControlKind.KEYCAP, shortLabel, keyW, 13,
                Component.literal(humanName + " (" + actionLabel + ")").withStyle(ChatFormatting.AQUA));
    }

    private static String shortenKeyLabel(String saveStr, String humanName) {
        if ("key.keyboard.left.shift".equals(saveStr)) return "L-Shift";
        if ("key.keyboard.right.shift".equals(saveStr)) return "R-Shift";
        if ("key.keyboard.left.control".equals(saveStr)) return "L-Ctrl";
        if ("key.keyboard.right.control".equals(saveStr)) return "R-Ctrl";
        if ("key.keyboard.left.alt".equals(saveStr)) return "L-Alt";
        if ("key.keyboard.right.alt".equals(saveStr)) return "R-Alt";
        if ("key.keyboard.space".equals(saveStr)) return "Space";
        if (humanName == null || humanName.isBlank()) return "?";
        if (humanName.length() == 1) return humanName.toUpperCase(Locale.ROOT);
        if (humanName.length() <= 7) return humanName;
        return humanName.substring(0, 6);
    }

    private void drawControlVisual(GuiGraphicsExtractor graphics, ControlVisual visual, int x, int y) {
        switch (visual.kind) {
            case MOUSE_LEFT -> graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_MOUSE_LEFT, x, y, 0.0f, 0.0f, 11, 15, 11, 15, 11, 15);
            case MOUSE_RIGHT -> graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_MOUSE_RIGHT, x, y, 0.0f, 0.0f, 11, 15, 11, 15, 11, 15);
            case MOUSE_MIDDLE -> graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_MOUSE_MIDDLE, x, y, 0.0f, 0.0f, 11, 15, 11, 15, 11, 15);
            case KEYCAP -> {
                int ky = y + 1;
                int w = visual.width;
                int h = visual.height;
                // 1:1 Minecraft pixel-art beveled keycap (1px corner-clipped outline + native font)
                graphics.fill(x + 1, ky, x + w - 1, ky + h, 0xFF373737);
                graphics.fill(x, ky + 1, x + w, ky + h - 1, 0xFF373737);
                graphics.fill(x + 1, ky + 1, x + w - 1, ky + h - 1, 0xFF9E9E9E);
                graphics.fill(x + 1, ky + 1, x + w - 1, ky + h - 3, 0xFFE6E6E6);
                graphics.fill(x + 1, ky + 1, x + w - 1, ky + 2, 0xFFFFFFFF);
                int tw = this.font.width(visual.label);
                graphics.text(this.font, visual.label, x + (w - tw) / 2, ky + 2, 0xFF1E1E1E, false);
            }
        }
        int hitY = visual.kind == ControlKind.KEYCAP ? y + 1 : y;
        this.controlHitboxes.add(new ControlHitbox(x, hitY, visual.width, visual.height, visual.tooltip));
    }

    private enum ControlKind {
        MOUSE_LEFT,
        MOUSE_RIGHT,
        MOUSE_MIDDLE,
        KEYCAP
    }

    private record TocDefinition(String label, int pageNumber, int targetSpread) {}

    private record TocHitbox(int x, int y, int w, int h, int targetSpread) {}

    private record TooltipHitbox(int x, int y, int w, int h, ItemStack stack, List<Component> customLines) {}

    private record ControlHitbox(int x, int y, int w, int h, Component tooltip) {}

    private record FlowToken(String text, String keybindId, String actionLabel) {}

    private record ControlVisual(ControlKind kind, String label, int width, int height, Component tooltip) {}

    private record RenderPiece(String word, ControlVisual visual, int width) {}
}
