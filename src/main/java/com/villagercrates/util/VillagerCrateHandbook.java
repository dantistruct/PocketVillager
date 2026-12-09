package com.villagercrates.util;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.List;

/**
 * Creates and distributes the in-game "VillagerCrate: Handbook" guide book.
 * Uses Minecraft's native KeybindContents (Component.keybind) so every control
 * automatically reflects the player's current keyboard or controller bindings.
 */
public final class VillagerCrateHandbook {
    public static final String BOOK_TITLE = "VillagerCrate: Handbook";
    public static final String BOOK_AUTHOR = "Villager Crates";
    public static final String PLAYER_RECEIVED_TAG = "villagercrates_handbook_given";
    public static final String ITEM_MARKER_KEY = "VillagerCrateHandbook";

    private static volatile Runnable clientOpenHandler = () -> {};

    private VillagerCrateHandbook() {}

    public static void setClientOpenHandler(Runnable handler) {
        clientOpenHandler = handler != null ? handler : () -> {};
    }

    public static void openClientScreen() {
        clientOpenHandler.run();
    }

    private static MutableComponent key(String keybind) {
        return Component.literal("[").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)
                .append(Component.keybind(keybind).withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD))
                .append(Component.literal("]").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD));
    }

    private static MutableComponent heading(String text) {
        return Component.literal(text + "\n").withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD);
    }

    private static MutableComponent label(String text) {
        return Component.literal(text).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD);
    }

    private static MutableComponent body(String text) {
        return Component.literal(text).withStyle(ChatFormatting.BLACK);
    }

    private static MutableComponent note(String text) {
        return Component.literal(text).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC);
    }

    public static ItemStack createHandbook() {
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);

        // Page 1: Welcome (lectern fallback)
        Component page1 = Component.empty()
                .append(heading("VillagerCrate:\nHandbook"))
                .append(body("Welcome to VillagerCrates, where you can have your villagers easily stored and ready to trade!"));

        // Page 2: Capturing Workstations & Villagers
        Component page2 = Component.empty()
                .append(heading("Capturing Mobs"))
                .append(label("Workstation:\n"))
                .append(body("Hold empty crate & press "))
                .append(key("key.sneak")).append(body(" + ")).append(key("key.use"))
                .append(body(" on any job block.\n\n"))
                .append(label("Villager:\n"))
                .append(body("Hold crate & press "))
                .append(key("key.sneak")).append(body(" + ")).append(key("key.use"))
                .append(body(" (or ")).append(key("key.use"))
                .append(body(") on an adult villager."));

        // Page 3: Placing & Trading
        Component page3 = Component.empty()
                .append(heading("In-World Trading"))
                .append(label("Place Crate:\n"))
                .append(body("Press ")).append(key("key.use"))
                .append(body(" on the ground. Hold ")).append(key("key.sneak"))
                .append(body(" to place beside another crate.\n\n"))
                .append(label("Trade:\n"))
                .append(body("Press ")).append(key("key.use"))
                .append(body(" on any face of a placed Villager Crate.\n\n"))
                .append(note("Locked trades show a live restock countdown at the top of the trade window."));

        // Page 4: Extracting & Moving Villagers
        Component page4 = Component.empty()
                .append(heading("Moving Villagers"))
                .append(label("Extract Villager:\n"))
                .append(body("With an empty main hand, press "))
                .append(key("key.sneak")).append(body(" + ")).append(key("key.use"))
                .append(body(" on a placed crate.\n\n"))
                .append(label("Release / Deposit:\n"))
                .append(body("Press ")).append(key("key.use"))
                .append(body(" on ground or an empty crate.\n\n"))
                .append(label("Drop / Break:\n"))
                .append(key("key.drop")).append(body(" drops item. "))
                .append(key("key.attack")).append(body(" breaks crate losslessly."));

        // Page 5: Villager Spawner Crates
        Component page5 = Component.empty()
                .append(heading("Villager Spawner"))
                .append(body("Capture ")).append(label("2 Villagers"))
                .append(body(" into a Bed Crate (no workstation) using "))
                .append(key("key.sneak")).append(body(" + ")).append(key("key.use"))
                .append(body(".\n\nPlace it and press ")).append(key("key.use"))
                .append(body(" to open storage.\n\n"))
                .append(label("Food Fuel:\n"))
                .append(body("3 Bread or 12 Carrots, Potatoes, or Beetroots = 1 Villager / 10 min."));

        // Page 6: Iron Golem Spawner Crates
        Component page6 = Component.empty()
                .append(heading("Golem Spawner"))
                .append(label("1. Reinforce:\n"))
                .append(body("Press ")).append(key("key.sneak")).append(body(" + ")).append(key("key.use"))
                .append(body(" on Cobblestone with an empty crate.\n\n"))
                .append(label("2. Capture Golem:\n"))
                .append(body("Press ")).append(key("key.use"))
                .append(body(" on an Iron Golem.\n\n"))
                .append(body("Add furnace fuel to generate 5 Iron Ore every 3 minutes!"));

        // Page 7: Automation & Tips
        Component page7 = Component.empty()
                .append(heading("Automation"))
                .append(label("Hoppers:\n"))
                .append(body("Top & sides insert fuel or food into Slot 0.\n\nBottom hoppers pull Iron Ore, empty Buckets, or bred Villagers.\n\n"))
                .append(label("Comparators:\n"))
                .append(body("Read spawner storage fill levels.\n\n"))
                .append(note("Mining or explosions preserve villagers, golems, and fuel!"));

        List<Filterable<Component>> pages = List.of(
                Filterable.passThrough(page1),
                Filterable.passThrough(page2),
                Filterable.passThrough(page3),
                Filterable.passThrough(page4),
                Filterable.passThrough(page5),
                Filterable.passThrough(page6),
                Filterable.passThrough(page7)
        );

        book.set(
                DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(BOOK_TITLE), BOOK_AUTHOR, 0, pages, true)
        );
        book.set(DataComponents.CUSTOM_NAME, Component.literal(BOOK_TITLE).withStyle(ChatFormatting.GOLD));
        CustomData.update(DataComponents.CUSTOM_DATA, book, tag -> tag.putBoolean(ITEM_MARKER_KEY, true));

        return book;
    }

    public static boolean isHandbook(ItemStack stack) {
        if (stack.isEmpty() || !stack.is(Items.WRITTEN_BOOK)) {
            return false;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getBooleanOr(ITEM_MARKER_KEY, false);
    }

    public static boolean hasHandbookInInventory(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (isHandbook(player.getInventory().getItem(i))) {
                return true;
            }
        }
        return false;
    }

    public static void giveHandbookToPlayer(ServerPlayer player) {
        ItemStack handbook = createHandbook();
        if (!player.getInventory().add(handbook)) {
            Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), handbook);
        }
        EntityNbtHelper.syncInventory(player);
    }

    /**
     * Gives the handbook to any player joining for the very first time.
     */
    public static void onPlayerJoin(ServerPlayer player) {
        if (!player.entityTags().contains(PLAYER_RECEIVED_TAG)) {
            player.addTag(PLAYER_RECEIVED_TAG);
            if (!hasHandbookInInventory(player)) {
                giveHandbookToPlayer(player);
            }
        }
    }

    /**
     * Preserves first-join marker across respawn, and re-gives the handbook after death
     * ONLY when keepInventory is disabled (players lose their loot on death).
     */
    public static void onPlayerRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
        if (oldPlayer.entityTags().contains(PLAYER_RECEIVED_TAG)) {
            newPlayer.addTag(PLAYER_RECEIVED_TAG);
        }
        if (alive) {
            return; // Returning from End portal, not a death respawn
        }
        if (newPlayer.level() instanceof ServerLevel serverLevel) {
            boolean keepInventory = serverLevel.getGameRules().get(GameRules.KEEP_INVENTORY);
            if (!keepInventory && !hasHandbookInInventory(newPlayer)) {
                giveHandbookToPlayer(newPlayer);
            }
        }
    }
}
