package com.villagercrates.menu;

import com.villagercrates.VillagerCrates;
import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import com.villagercrates.util.GolemFuelHelper;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class GolemSpawnerMenu extends AbstractContainerMenu {
    public static final int CONTAINER_SIZE = 9;
    public static final int DATA_COUNT = 7;
    public static final int FUEL_SLOT = 0;
    public static final int FIRST_OUTPUT_SLOT = 1;
    public static final int OUTPUT_SLOT_COUNT = 8;

    private final Container container;
    private final ContainerData data;

    public GolemSpawnerMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, new SimpleContainer(CONTAINER_SIZE), new SimpleContainerData(DATA_COUNT));
    }

    public GolemSpawnerMenu(int syncId, Inventory playerInventory, Container container, ContainerData data) {
        super(VillagerCrates.GOLEM_SPAWNER_MENU, syncId);
        checkContainerSize(container, CONTAINER_SIZE);
        checkContainerDataCount(data, DATA_COUNT);
        this.container = container;
        this.data = data;

        // Slot 0: Fuel Slot (Left side: x = 30, y = 43)
        this.addSlot(new Slot(container, FUEL_SLOT, 30, 43) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return GolemFuelHelper.isFuel(stack);
            }
        });

        // Slots 1..8: 4x2 Iron Output Grid (Right side: x = 98 + col * 18, y = 25 + row * 18)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 4; col++) {
                int slotIndex = FIRST_OUTPUT_SLOT + row * 4 + col;
                int x = 98 + col * 18;
                int y = 25 + row * 18;
                this.addSlot(new Slot(container, slotIndex, x, y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                });
            }
        }

        // Player Inventory (Slots 9..35) and Hotbar (Slots 36..44)
        this.addStandardInventorySlots(playerInventory, 8, 84);

        this.addDataSlots(data);
    }

    public boolean isForContainer(Container target) {
        return this.container == target;
    }

    public int getGolemTimer() {
        return this.data.get(0);
    }

    public int getMaxGolemTimer() {
        int max = this.data.get(1);
        return max > 0 ? max : VillagerCrateBlockEntity.SPAWNER_INTERVAL_TICKS_GOLEM;
    }

    public int getFuelTime() {
        return this.data.get(2);
    }

    public int getMaxFuelTime() {
        return this.data.get(3);
    }

    public int getIronOreCreated() {
        int lo = this.data.get(4) & 0xFFFF;
        int hi = this.data.get(5) & 0x7FFF;
        return (hi << 16) | lo;
    }

    public boolean isOutputFull() {
        return this.data.get(6) != 0;
    }

    public boolean isBurning() {
        return getFuelTime() > 0;
    }

    public float getFuelRatio() {
        int fuel = getFuelTime();
        int max = getMaxFuelTime();
        if (fuel <= 0 || max <= 0) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, (float) fuel / (float) max));
    }

    public int getActiveFuelBars() {
        return GolemFuelHelper.calculateActiveFuelBars(getFuelTime(), getMaxFuelTime());
    }

    public float getProductionProgress() {
        int timer = getGolemTimer();
        int max = getMaxGolemTimer();
        if (timer <= 0 || max <= 0) {
            return 0.0f;
        }
        return Math.max(0.0f, Math.min(1.0f, (float) timer / (float) max));
    }

    public int getRemainingProductionSeconds() {
        int remainingTicks = Math.max(0, getMaxGolemTimer() - getGolemTimer());
        return (int) Math.ceil(remainingTicks / 20.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            result = stackInSlot.copy();

            if (index < CONTAINER_SIZE) {
                // Moving from Golem Container (fuel or output slots) to Player Inventory
                if (!this.moveItemStackTo(stackInSlot, CONTAINER_SIZE, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Moving from Player Inventory into Golem Container
                if (GolemFuelHelper.isFuel(stackInSlot)) {
                    if (!this.moveItemStackTo(stackInSlot, FUEL_SLOT, FUEL_SLOT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index < CONTAINER_SIZE + 27) {
                    if (!this.moveItemStackTo(stackInSlot, CONTAINER_SIZE + 27, this.slots.size(), false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(stackInSlot, CONTAINER_SIZE, CONTAINER_SIZE + 27, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
