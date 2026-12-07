package com.villagercrates.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class GolemFuelHelper {
    // Longest standard fuel item of the bunch (Coal Block = 16000 ticks)
    public static final int LONGEST_SOLID_FUEL_TICKS = 16000;
    // Lava Bucket is double the longest burn time item of the bunch (32000 ticks = 26m 40s)
    public static final int LAVA_BUCKET_BURN_TICKS = LONGEST_SOLID_FUEL_TICKS * 2;

    public static boolean isFuel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            return true;
        }
        if (getFallbackBurnTicks(stack) > 0) {
            return true;
        }
        return stack.has(DataComponents.COOKING_FUEL);
    }

    public static int getBurnTicks(@Nullable Level level, @Nullable BlockEntity be, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }

        // Lava bucket: if it does not have a burn time (or to guarantee double of the longest item of the bunch)
        if (stack.is(Items.LAVA_BUCKET)) {
            int vanillaBurn = getVanillaCookingFuelTicks(level, be, stack);
            if (vanillaBurn <= 0 || vanillaBurn < LAVA_BUCKET_BURN_TICKS) {
                return LAVA_BUCKET_BURN_TICKS;
            }
            return vanillaBurn;
        }

        int vanillaBurn = getVanillaCookingFuelTicks(level, be, stack);
        if (vanillaBurn > 0) {
            return vanillaBurn;
        }

        return getFallbackBurnTicks(stack);
    }

    private static int getVanillaCookingFuelTicks(@Nullable Level level, @Nullable BlockEntity be, ItemStack stack) {
        if (!stack.has(DataComponents.COOKING_FUEL)) {
            return 0;
        }
        if (level instanceof ServerLevel serverLevel && be instanceof Container container) {
            try {
                LootParams params = new LootParams.Builder(serverLevel)
                        .withParameter(LootContextParams.BLOCK_STATE, be.getBlockState())
                        .withParameter(LootContextParams.BLOCK_ENTITY, be)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(be.getBlockPos()))
                        .withParameter(LootContextParams.CONTAINER, container)
                        .create(LootContextParamSets.CONTAINER_PROCESS);
                LootContext context = new LootContext.Builder(params).create(Optional.empty());
                int resolved = ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
                if (resolved > 0) {
                    return resolved;
                }
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public static int getFallbackBurnTicks(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return 0;
        Item item = stack.getItem();

        if (stack.is(Items.LAVA_BUCKET)) return LAVA_BUCKET_BURN_TICKS;
        if (stack.is(Items.COAL_BLOCK)) return 16000;
        if (stack.is(Items.DRIED_KELP_BLOCK)) return 4000;
        if (stack.is(Items.BLAZE_ROD)) return 2400;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) return 1600;

        if (stack.is(ItemTags.BOATS) || stack.is(ItemTags.CHEST_BOATS)) return 1200;
        if (stack.is(ItemTags.BANNERS)) return 300;
        if (stack.is(ItemTags.LOGS_THAT_BURN) || stack.is(ItemTags.PLANKS)
                || stack.is(ItemTags.WOODEN_STAIRS) || stack.is(ItemTags.WOODEN_TRAPDOORS)
                || stack.is(ItemTags.WOODEN_FENCES) || stack.is(ItemTags.FENCE_GATES)
                || stack.is(ItemTags.WOODEN_PRESSURE_PLATES)) {
            return 300;
        }
        if (stack.is(ItemTags.WOODEN_SLABS)) return 150;
        if (stack.is(ItemTags.WOODEN_DOORS) || stack.is(ItemTags.SIGNS) || stack.is(ItemTags.HANGING_SIGNS)) return 200;
        if (stack.is(ItemTags.WOODEN_BUTTONS) || stack.is(ItemTags.SAPLINGS) || stack.is(ItemTags.WOOL)) return 100;
        if (stack.is(ItemTags.WOOL_CARPETS)) return 67;

        if (stack.is(Items.STICK) || stack.is(Items.BOWL) || stack.is(Items.AZALEA) || stack.is(Items.FLOWERING_AZALEA)) {
            return 100;
        }
        if (stack.is(Items.BAMBOO) || stack.is(Items.SCAFFOLDING)) {
            return 50;
        }

        if (item instanceof BlockItem blockItem) {
            Block b = blockItem.getBlock();
            if (b == Blocks.CRAFTING_TABLE || b == Blocks.CARTOGRAPHY_TABLE || b == Blocks.FLETCHING_TABLE
                    || b == Blocks.SMITHING_TABLE || b == Blocks.LOOM || b == Blocks.BOOKSHELF
                    || b == Blocks.CHISELED_BOOKSHELF || b == Blocks.LECTERN || b == Blocks.COMPOSTER
                    || b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST || b == Blocks.BARREL
                    || b == Blocks.DAYLIGHT_DETECTOR || b == Blocks.JUKEBOX || b == Blocks.NOTE_BLOCK
                    || b == Blocks.MANGROVE_ROOTS) {
                return 300;
            }
        }

        if (stack.has(DataComponents.COOKING_FUEL)) {
            return 300;
        }

        return 0;
    }

    public static int calculateActiveFuelBars(int fuelTime, int maxFuelTime) {
        if (fuelTime <= 0 || maxFuelTime <= 0) {
            return 0;
        }
        int bars = (int) Math.ceil((double) fuelTime * 10.0 / (double) maxFuelTime);
        return Math.min(10, Math.max(1, bars));
    }
}
