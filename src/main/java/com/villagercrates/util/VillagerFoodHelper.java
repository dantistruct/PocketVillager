package com.villagercrates.util;

import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class VillagerFoodHelper {
    // 3 loaves of bread creates 1 villager (12000 ticks / 3 = 4000 ticks per bread)
    public static final int BREAD_REQUIRED_PER_VILLAGER = 3;
    public static final int TICKS_PER_BREAD = VillagerCrateBlockEntity.SPAWNER_INTERVAL_TICKS / BREAD_REQUIRED_PER_VILLAGER; // 4000 ticks

    // 12 units of carrots, potatoes, or beetroots creates 1 villager (12000 ticks / 12 = 1000 ticks per crop)
    public static final int CROP_REQUIRED_PER_VILLAGER = 12;
    public static final int TICKS_PER_CROP = VillagerCrateBlockEntity.SPAWNER_INTERVAL_TICKS / CROP_REQUIRED_PER_VILLAGER; // 1000 ticks

    public static boolean isFoodFuel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.is(Items.BREAD)
                || stack.is(Items.CARROT)
                || stack.is(Items.POTATO)
                || stack.is(Items.BEETROOT);
    }

    public static int getTicksPerUnit(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.is(Items.BREAD)) {
            return TICKS_PER_BREAD;
        }
        if (stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT)) {
            return TICKS_PER_CROP;
        }
        return 0;
    }

    public static int getUnitsPerVillager(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        if (stack.is(Items.BREAD)) {
            return BREAD_REQUIRED_PER_VILLAGER;
        }
        if (stack.is(Items.CARROT) || stack.is(Items.POTATO) || stack.is(Items.BEETROOT)) {
            return CROP_REQUIRED_PER_VILLAGER;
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
