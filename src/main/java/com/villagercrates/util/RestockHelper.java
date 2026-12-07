package com.villagercrates.util;

/**
 * Shared deterministic restock schedule used by both server-side VillagerCrateBlockEntity
 * and client-side MerchantScreen cooldown display.
 *
 * Villagers restock twice per Minecraft day during work hours:
 * - Morning restock: dayTime 2000 (08:00)
 * - Afternoon restock: dayTime 8000 (14:00)
 */
public final class RestockHelper {
    public static final long DAY_LENGTH = 24000L;
    public static final long MORNING_RESTOCK_TICK = 2000L;
    public static final long AFTERNOON_RESTOCK_TICK = 8000L;
    public static final long WORKDAY_END_TICK = 9000L;

    private RestockHelper() {}

    /**
     * Returns a monotonically increasing cycle ID that advances at dayTime 2000 and 8000 each day.
     * Returns -1 outside active work hours (before 2000 or after 9000).
     */
    public static long getActiveRestockCycle(long overworldClockTime) {
        long day = Math.floorDiv(overworldClockTime, DAY_LENGTH);
        long dayTime = Math.floorMod(overworldClockTime, DAY_LENGTH);
        if (dayTime >= AFTERNOON_RESTOCK_TICK && dayTime <= WORKDAY_END_TICK) {
            return day * 2L + 1L;
        }
        if (dayTime >= MORNING_RESTOCK_TICK && dayTime < AFTERNOON_RESTOCK_TICK) {
            return day * 2L;
        }
        return -1L;
    }

    /**
     * Returns the exact number of ticks remaining until the next restock window begins.
     */
    public static long getTicksUntilNextRestock(long overworldClockTime) {
        long dayTime = Math.floorMod(overworldClockTime, DAY_LENGTH);
        if (dayTime < MORNING_RESTOCK_TICK) {
            return MORNING_RESTOCK_TICK - dayTime;
        }
        if (dayTime < AFTERNOON_RESTOCK_TICK) {
            return AFTERNOON_RESTOCK_TICK - dayTime;
        }
        return (DAY_LENGTH - dayTime) + MORNING_RESTOCK_TICK;
    }

    /**
     * Returns the total duration (in ticks) of the current restock wait window (used for progress bar).
     */
    public static long getCurrentWaitWindowTicks(long overworldClockTime) {
        long dayTime = Math.floorMod(overworldClockTime, DAY_LENGTH);
        if (dayTime < MORNING_RESTOCK_TICK || dayTime >= AFTERNOON_RESTOCK_TICK) {
            return (DAY_LENGTH - AFTERNOON_RESTOCK_TICK) + MORNING_RESTOCK_TICK; // 18000 ticks
        }
        return AFTERNOON_RESTOCK_TICK - MORNING_RESTOCK_TICK; // 6000 ticks
    }

    public static String formatTime(long ticks) {
        int totalSec = (int) Math.ceil(Math.max(0L, ticks) / 20.0);
        int mins = totalSec / 60;
        int secs = totalSec % 60;
        return String.format("%d:%02d", mins, secs);
    }
}
