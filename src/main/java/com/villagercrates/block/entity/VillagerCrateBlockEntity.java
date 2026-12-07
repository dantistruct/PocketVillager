package com.villagercrates.block.entity;

import com.villagercrates.VillagerCrates;
import com.villagercrates.item.VillagerCrateItem;
import com.villagercrates.item.VillagerHoldingItem;
import com.villagercrates.menu.CrateMerchantMenu;
import com.villagercrates.menu.GolemSpawnerMenu;
import com.villagercrates.menu.VillagerSpawnerMenu;
import com.villagercrates.util.EntityNbtHelper;
import com.villagercrates.util.GolemFuelHelper;
import com.villagercrates.util.JobBlockHelper;
import com.villagercrates.util.RestockHelper;
import com.villagercrates.util.VillagerFoodHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;

public class VillagerCrateBlockEntity extends BlockEntity implements Merchant, WorldlyContainer, MenuProvider {
    public static final int SPAWNER_INTERVAL_TICKS = 12000; // 10 minutes (20 ticks/sec * 60 * 10)
    public static final int SPAWNER_INTERVAL_TICKS_GOLEM = 3600; // 3 minutes (20 ticks/sec * 60 * 3)
    public static final int GOLEM_IRON_PER_CYCLE = 5; // 5 Iron Ore every 3 minutes

    private static final int[] SLOTS_NONE = new int[0];
    private static final int[] SLOTS_INPUT = new int[]{0};
    private static final int[] SLOTS_OUTPUT_AND_BUCKET = new int[]{1, 2, 3, 4, 5, 6, 7, 8, 0};

    private boolean hasBed = true;
    private String jobBlockId = "";
    private CompoundTag villagerNbt = null;

    // Spawner Mode State
    private boolean isSpawner = false;
    private CompoundTag villagerNbt2 = null;
    private int spawnerTimer = 0;
    private int spawnerFuelTime = 0;
    private int spawnerMaxFuelTime = 0;
    private NonNullList<ItemStack> spawnerInventory = NonNullList.withSize(9, ItemStack.EMPTY);

    // Golem Mode State
    private boolean isGolemMode = false;
    private CompoundTag golemNbt = null;
    private int golemTimer = 0;
    private int golemFuelTime = 0;
    private int golemMaxFuelTime = 0;
    private int ironOreCreated = 0;
    private IronGolem clientGolem = null;

    private final ContainerData spawnerDataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> VillagerCrateBlockEntity.this.spawnerTimer;
                case 1 -> SPAWNER_INTERVAL_TICKS;
                case 2 -> VillagerCrateBlockEntity.this.spawnerFuelTime;
                case 3 -> VillagerCrateBlockEntity.this.spawnerMaxFuelTime;
                case 4 -> VillagerCrateBlockEntity.this.isSpawnerOutputFull() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> VillagerCrateBlockEntity.this.spawnerTimer = value;
                case 2 -> VillagerCrateBlockEntity.this.spawnerFuelTime = value;
                case 3 -> VillagerCrateBlockEntity.this.spawnerMaxFuelTime = value;
            }
        }

        @Override
        public int getCount() {
            return VillagerSpawnerMenu.DATA_COUNT;
        }
    };

    private final ContainerData golemDataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> VillagerCrateBlockEntity.this.golemTimer;
                case 1 -> SPAWNER_INTERVAL_TICKS_GOLEM;
                case 2 -> VillagerCrateBlockEntity.this.golemFuelTime;
                case 3 -> VillagerCrateBlockEntity.this.golemMaxFuelTime;
                case 4 -> VillagerCrateBlockEntity.this.ironOreCreated & 0xFFFF;
                case 5 -> (VillagerCrateBlockEntity.this.ironOreCreated >>> 16) & 0x7FFF;
                case 6 -> VillagerCrateBlockEntity.this.isGolemOutputFull() ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> VillagerCrateBlockEntity.this.golemTimer = value;
                case 2 -> VillagerCrateBlockEntity.this.golemFuelTime = value;
                case 3 -> VillagerCrateBlockEntity.this.golemMaxFuelTime = value;
                case 4 -> VillagerCrateBlockEntity.this.ironOreCreated =
                        (VillagerCrateBlockEntity.this.ironOreCreated & 0x7FFF0000) | (value & 0xFFFF);
                case 5 -> VillagerCrateBlockEntity.this.ironOreCreated =
                        ((value & 0x7FFF) << 16) | (VillagerCrateBlockEntity.this.ironOreCreated & 0xFFFF);
            }
        }

        @Override
        public int getCount() {
            return GolemSpawnerMenu.DATA_COUNT;
        }
    };

    private Villager tradingVillager = null;
    private Player currentTradingPlayer = null;
    private long lastRestockDayTime = -1;

    // Client caching fields for rendering
    private Identifier clientProfession = VillagerProfession.NONE.identifier();
    private Identifier clientType = VillagerType.PLAINS.identifier();
    private int clientLevel = 1;
    @Nullable
    private Component clientCustomName = null;

    private Identifier clientProfession2 = VillagerProfession.NONE.identifier();
    private Identifier clientType2 = VillagerType.PLAINS.identifier();
    private int clientLevel2 = 1;

    private Villager clientVillager = null;
    private Villager clientVillager2 = null;

    private static final Method UPDATE_TRADES_METHOD;
    private static final Method UPDATE_SPECIAL_PRICES_METHOD;
    private static final Method RESET_SPECIAL_PRICES_METHOD;

    static {
        Method updateTrades = null;
        Method updateSpecial = null;
        Method resetSpecial = null;
        try {
            updateTrades = Villager.class.getDeclaredMethod("updateTrades", ServerLevel.class);
            updateTrades.setAccessible(true);
        } catch (Exception e) {
            VillagerCrates.LOGGER.error("Failed to bind Villager.updateTrades(ServerLevel)", e);
        }
        try {
            updateSpecial = Villager.class.getDeclaredMethod("updateSpecialPrices", Player.class);
            updateSpecial.setAccessible(true);
        } catch (Exception e) {
            VillagerCrates.LOGGER.warn("Failed to bind Villager.updateSpecialPrices(Player)", e);
        }
        try {
            resetSpecial = Villager.class.getDeclaredMethod("resetSpecialPrices");
            resetSpecial.setAccessible(true);
        } catch (Exception e) {
            VillagerCrates.LOGGER.warn("Failed to bind Villager.resetSpecialPrices()", e);
        }
        UPDATE_TRADES_METHOD = updateTrades;
        UPDATE_SPECIAL_PRICES_METHOD = updateSpecial;
        RESET_SPECIAL_PRICES_METHOD = resetSpecial;
    }

    public VillagerCrateBlockEntity(BlockPos pos, BlockState state) {
        super(VillagerCrates.VILLAGER_CRATE_BLOCK_ENTITY, pos, state);
    }

    public boolean hasAnyContent() {
        return hasVillager() || hasVillager2() || hasJobBlock() || isGolemMode() || hasGolem() || !isEmpty();
    }

    public boolean hasBed() {
        return hasBed && !hasJobBlock() && !isGolemMode();
    }

    public void setHasBed(boolean hasBed) {
        this.hasBed = hasBed;
        setChanged();
        syncToClient();
    }

    public boolean hasJobBlock() {
        return jobBlockId != null && !jobBlockId.isEmpty() && !isSpawner() && !isGolemMode();
    }

    public String getJobBlockId() {
        return jobBlockId;
    }

    @Nullable
    public Block getJobBlock() {
        return JobBlockHelper.getBlockFromId(jobBlockId);
    }

    public void setJobBlockId(String jobBlockId) {
        String normalized = "";
        if (jobBlockId != null && !jobBlockId.isEmpty()) {
            Block b = JobBlockHelper.getBlockFromId(jobBlockId);
            normalized = b != null ? JobBlockHelper.getBlockId(b) : jobBlockId;
        }
        this.jobBlockId = normalized;
        if (!this.jobBlockId.isEmpty()) {
            this.hasBed = false;
        }
        if (hasVillager() && !this.jobBlockId.isEmpty() && !isGolemMode()) {
            applyJobBlockToVillager();
        }
        setChanged();
        syncToClient();
    }

    public boolean isGolemMode() {
        return isGolemMode;
    }

    public void setGolemMode(boolean golemMode) {
        this.isGolemMode = golemMode;
        if (golemMode) {
            this.hasBed = false;
            this.jobBlockId = "minecraft:cobblestone";
            this.isSpawner = false;
            this.villagerNbt = null;
            this.villagerNbt2 = null;
        }
        setChanged();
        syncToClient();
    }

    public boolean hasGolem() {
        return golemNbt != null && !golemNbt.isEmpty();
    }

    @Nullable
    public CompoundTag getGolemNbt() {
        return golemNbt != null ? golemNbt.copy() : null;
    }

    public void setGolemNbt(@Nullable CompoundTag nbt) {
        if (nbt != null && !nbt.isEmpty()) {
            CompoundTag copy = nbt.copy();
            EntityNbtHelper.sanitizeCapturedEntityTag(copy);
            this.golemNbt = copy;
            this.isGolemMode = true;
            this.hasBed = false;
            this.jobBlockId = "minecraft:cobblestone";
            this.isSpawner = false;
            this.villagerNbt = null;
            this.villagerNbt2 = null;
        } else {
            this.golemNbt = null;
        }
        this.clientGolem = null;
        setChanged();
        syncToClient();
    }

    public void extractGolemReset() {
        closeOpenSpawnerMenus();
        this.golemNbt = null;
        this.clientGolem = null;
        this.ironOreCreated = 0;
        this.golemTimer = 0;
        this.golemFuelTime = 0;
        this.golemMaxFuelTime = 0;
        setChanged();
        syncToClient();
    }

    @Nullable
    public IronGolem getOrCreateClientGolem(Level clientLevel) {
        if (!hasGolem()) return null;
        if (clientGolem == null && clientLevel != null) {
            clientGolem = new IronGolem(EntityTypes.IRON_GOLEM, clientLevel);
            clientGolem.setId(-3);
            if (golemNbt != null) {
                try {
                    ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, clientLevel.registryAccess(), golemNbt);
                    clientGolem.load(input);
                } catch (Exception ignored) {}
            }
            clientGolem.setId(-3);
        }
        return clientGolem;
    }

    public int getIronOreCreated() {
        return ironOreCreated;
    }

    public void setIronOreCreated(int count) {
        this.ironOreCreated = Math.max(0, count);
        setChanged();
        syncToClient();
    }

    public int getGolemTimer() {
        return golemTimer;
    }

    public void setGolemTimer(int golemTimer) {
        this.golemTimer = Math.max(0, golemTimer);
    }

    public int getGolemFuelTime() {
        return golemFuelTime;
    }

    public int getGolemMaxFuelTime() {
        return golemMaxFuelTime;
    }

    public void setGolemFuelState(int fuelTime, int maxFuelTime) {
        this.golemFuelTime = Math.max(0, fuelTime);
        this.golemMaxFuelTime = Math.max(0, maxFuelTime);
    }

    public boolean isSpawner() {
        return isSpawner && hasVillager() && hasVillager2() && !isGolemMode;
    }

    public int getSpawnerTimer() {
        return spawnerTimer;
    }

    public void setSpawnerTimer(int spawnerTimer) {
        this.spawnerTimer = Math.max(0, spawnerTimer);
    }

    public int getSpawnerFuelTime() {
        return spawnerFuelTime;
    }

    public int getSpawnerMaxFuelTime() {
        return spawnerMaxFuelTime;
    }

    public void setSpawnerFuelState(int fuelTime, int maxFuelTime) {
        this.spawnerFuelTime = Math.max(0, fuelTime);
        this.spawnerMaxFuelTime = Math.max(0, maxFuelTime);
    }

    public boolean isSpawnerOutputFull() {
        for (int i = 1; i < spawnerInventory.size(); i++) {
            if (spawnerInventory.get(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public int getAvailableGolemOutputSpace() {
        int space = 0;
        int maxStack = Items.IRON_ORE.getDefaultMaxStackSize();
        for (int i = 1; i < spawnerInventory.size(); i++) {
            ItemStack inv = spawnerInventory.get(i);
            if (inv.isEmpty()) {
                space += maxStack;
            } else if (inv.is(Items.IRON_ORE) && inv.getCount() < inv.getMaxStackSize()) {
                space += inv.getMaxStackSize() - inv.getCount();
            }
        }
        return space;
    }

    public boolean isGolemOutputFull() {
        return getAvailableGolemOutputSpace() <= 0;
    }

    public void setSpawner(boolean spawner) {
        this.isSpawner = spawner;
        if (spawner) {
            closeActiveTradingSession();
            this.jobBlockId = "";
            this.hasBed = true;
        }
        setChanged();
        syncToClient();
    }

    public boolean hasVillager() {
        return villagerNbt != null && !villagerNbt.isEmpty();
    }

    @Nullable
    public CompoundTag getVillagerNbt() {
        if (tradingVillager != null && level instanceof ServerLevel) {
            saveTradingVillagerToNbt();
        }
        return villagerNbt != null ? villagerNbt.copy() : null;
    }

    public void setVillagerNbt(@Nullable CompoundTag nbt) {
        if (nbt == null || nbt.isEmpty()) {
            closeActiveTradingSession();
            closeOpenSpawnerMenus();
            this.villagerNbt = null;
            this.villagerNbt2 = null;
            this.isSpawner = false;
            this.spawnerTimer = 0;
            this.spawnerFuelTime = 0;
            this.spawnerMaxFuelTime = 0;
        } else {
            CompoundTag copy = nbt.copy();
            EntityNbtHelper.sanitizeCapturedEntityTag(copy);
            this.villagerNbt = copy;
        }
        this.tradingVillager = null;
        this.clientVillager = null;
        if (this.villagerNbt != null && hasJobBlock()) {
            applyJobBlockToVillager();
        }
        updateClientCache();
        setChanged();
        syncToClient();
    }

    public boolean hasVillager2() {
        return villagerNbt2 != null && !villagerNbt2.isEmpty();
    }

    @Nullable
    public CompoundTag getVillagerNbt2() {
        return villagerNbt2 != null ? villagerNbt2.copy() : null;
    }

    public void setVillagerNbt2(@Nullable CompoundTag nbt) {
        if (nbt == null || nbt.isEmpty()) {
            closeOpenSpawnerMenus();
            this.villagerNbt2 = null;
            this.isSpawner = false;
            this.spawnerTimer = 0;
            this.spawnerFuelTime = 0;
            this.spawnerMaxFuelTime = 0;
        } else {
            closeActiveTradingSession();
            CompoundTag copy = nbt.copy();
            EntityNbtHelper.sanitizeCapturedEntityTag(copy);
            this.villagerNbt2 = copy;
            this.isSpawner = true;
            this.jobBlockId = "";
            this.hasBed = true;
        }
        this.clientVillager2 = null;
        updateClientCache();
        setChanged();
        syncToClient();
    }

    public boolean isActivelyTrading() {
        if (this.currentTradingPlayer == null) {
            return false;
        }
        if (!this.currentTradingPlayer.isAlive() || this.currentTradingPlayer.isRemoved()) {
            this.currentTradingPlayer = null;
            return false;
        }
        if (this.currentTradingPlayer instanceof ServerPlayer sp && sp.hasDisconnected()) {
            this.currentTradingPlayer = null;
            return false;
        }
        if (this.currentTradingPlayer.containerMenu instanceof MerchantMenu mm && mm.stillValid(this.currentTradingPlayer)) {
            return true;
        }
        this.currentTradingPlayer = null;
        return false;
    }

    public void closeActiveTradingSession() {
        Player trader = this.currentTradingPlayer;
        if (trader != null) {
            this.currentTradingPlayer = null;
            if (tradingVillager != null) {
                tradingVillager.setTradingPlayer(null);
                invokeResetSpecialPrices(tradingVillager);
                saveTradingVillagerToNbt();
            }
            if (trader instanceof ServerPlayer sp && sp.containerMenu instanceof MerchantMenu) {
                sp.closeContainer();
            }
        }
    }

    public void closeOpenSpawnerMenus() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        AABB nearbyBox = new AABB(worldPosition).inflate(16.0);
        for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, nearbyBox)) {
            if (sp.containerMenu instanceof GolemSpawnerMenu gm && gm.isForContainer(this)) {
                sp.closeContainer();
            } else if (sp.containerMenu instanceof VillagerSpawnerMenu vm && vm.isForContainer(this)) {
                sp.closeContainer();
            }
        }
    }

    private static void invokeUpdateSpecialPrices(Villager villager, Player player) {
        if (UPDATE_SPECIAL_PRICES_METHOD != null) {
            try {
                UPDATE_SPECIAL_PRICES_METHOD.invoke(villager, player);
            } catch (Exception ignored) {}
        }
    }

    private static void invokeResetSpecialPrices(Villager villager) {
        if (RESET_SPECIAL_PRICES_METHOD != null) {
            try {
                RESET_SPECIAL_PRICES_METHOD.invoke(villager);
            } catch (Exception ignored) {}
        } else {
            for (MerchantOffer offer : villager.getOffers()) {
                offer.resetSpecialPriceDiff();
            }
        }
    }

    public static void populateVillagerTrades(Villager villager, ServerLevel serverLevel) {
        if (villager == null || serverLevel == null || UPDATE_TRADES_METHOD == null) return;
        try {
            VillagerData data = villager.getVillagerData();
            Identifier profId = data.profession().unwrapKey().map(ResourceKey::identifier).orElse(VillagerProfession.NONE.identifier());
            if (profId.equals(VillagerProfession.NONE.identifier())) {
                return;
            }

            int targetLevel = Math.max(1, data.level());
            if (villager.getOffers().isEmpty()) {
                VillagerData originalData = data;
                for (int lvl = 1; lvl <= targetLevel; lvl++) {
                    villager.setVillagerData(originalData.withLevel(lvl));
                    UPDATE_TRADES_METHOD.invoke(villager, serverLevel);
                }
                villager.setVillagerData(originalData);
            }
        } catch (Exception e) {
            VillagerCrates.LOGGER.error("Failed to populate villager trades: ", e);
        }
    }

    private void applyJobBlockToVillager() {
        if (!hasVillager() || !hasJobBlock()) return;
        Block jobBlock = getJobBlock();
        if (jobBlock == null) return;

        ResourceKey<VillagerProfession> newProf = JobBlockHelper.getProfessionKeyForBlock(jobBlock);
        if (newProf == null || newProf == VillagerProfession.NONE) return;

        if (level instanceof ServerLevel serverLevel) {
            Villager villager = getOrCreateTradingVillager(serverLevel);
            if (villager != null) {
                if (EntityNbtHelper.isProfessionLocked(villager)) {
                    // Never overwrite a locked villager's profession or existing trade offers!
                    if (villager.getOffers().isEmpty()) {
                        populateVillagerTrades(villager, serverLevel);
                        saveTradingVillagerToNbt();
                        updateClientCache();
                    }
                    return;
                }

                VillagerData data = villager.getVillagerData();
                Identifier curProfId = data.profession().unwrapKey().map(ResourceKey::identifier).orElse(VillagerProfession.NONE.identifier());
                if (!curProfId.equals(newProf.identifier())) {
                    villager.setVillagerData(data.withProfession(serverLevel.registryAccess(), newProf).withLevel(1));
                    villager.overrideOffers(new MerchantOffers());
                    populateVillagerTrades(villager, serverLevel);
                    saveTradingVillagerToNbt();
                    updateClientCache();
                } else if (villager.getOffers().isEmpty()) {
                    populateVillagerTrades(villager, serverLevel);
                    saveTradingVillagerToNbt();
                    updateClientCache();
                }
            }
        } else if (villagerNbt != null) {
            VillagerCrateItem.applyJobBlockToVillagerTag(jobBlockId, villagerNbt);
            updateClientCache();
        }
    }

    @Nullable
    public Villager getOrCreateTradingVillager(ServerLevel serverLevel) {
        if (!hasVillager()) return null;
        if (tradingVillager == null) {
            tradingVillager = new Villager(EntityTypes.VILLAGER, serverLevel);
            if (villagerNbt != null) {
                ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, serverLevel.registryAccess(), villagerNbt);
                tradingVillager.load(input);
            }
        }
        tradingVillager.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        return tradingVillager;
    }

    private void saveTradingVillagerToNbt() {
        if (tradingVillager != null && level instanceof ServerLevel serverLevel) {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, serverLevel.registryAccess());
            tradingVillager.saveWithoutId(out);
            CompoundTag built = out.buildResult();
            EntityNbtHelper.sanitizeCapturedEntityTag(built);
            villagerNbt = built;
        }
    }

    public void openTradingScreen(Player player) {
        if (!(level instanceof ServerLevel serverLevel) || !hasVillager() || isSpawner() || isGolemMode()) return;
        Villager villager = getOrCreateTradingVillager(serverLevel);
        if (villager == null) return;

        if (hasJobBlock()) {
            applyJobBlockToVillager();
        }

        Identifier curProfId = villager.getVillagerData().profession().unwrapKey().map(ResourceKey::identifier).orElse(VillagerProfession.NONE.identifier());
        if (curProfId.equals(VillagerProfession.NONE.identifier())) {
            player.sendOverlayMessage(Component.translatable("message.villagercrates.unemployed_hint"));
            return;
        }

        if (villager.getOffers().isEmpty()) {
            populateVillagerTrades(villager, serverLevel);
            saveTradingVillagerToNbt();
        }

        if (isActivelyTrading() && this.currentTradingPlayer != player) {
            player.sendOverlayMessage(Component.translatable("message.villagercrates.trader_busy"));
            level.playSound(null, worldPosition, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0f, 1.0f);
            return;
        }

        this.currentTradingPlayer = player;
        villager.setTradingPlayer(player);
        villager.setPos(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5);
        invokeResetSpecialPrices(villager);
        invokeUpdateSpecialPrices(villager, player);

        player.openMenu(new SimpleMenuProvider(
                (syncId, playerInventory, p) -> new CrateMerchantMenu(syncId, playerInventory, this),
                getDisplayName()
        )).ifPresent(syncId -> {
            MerchantOffers offers = this.getOffers();
            if (!offers.isEmpty()) {
                player.sendMerchantOffers(
                        syncId,
                        offers,
                        Math.max(1, villager.getVillagerData().level()),
                        this.getVillagerXp(),
                        this.showProgressBar(),
                        this.canRestock()
                );
            }
        });
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VillagerCrateBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        // 1. Golem Spawner Mode: +5 Iron Ore every 3 minutes (3600 ticks), requires fuel in Slot 0
        if (be.isGolemMode() && be.hasGolem()) {
            int availableSpace = be.getAvailableGolemOutputSpace();
            boolean hasSpace = availableSpace > 0;
            boolean needsSync = false;
            int prevBars = GolemFuelHelper.calculateActiveFuelBars(be.golemFuelTime, be.golemMaxFuelTime);

            if (hasSpace) {
                // Burn active fuel only while output has space
                if (be.golemFuelTime > 0) {
                    be.golemFuelTime--;
                    if (be.golemFuelTime == 0) {
                        needsSync = true;
                    }
                }

                // Consume next fuel unit from Slot 0 when needed
                if (be.golemFuelTime <= 0) {
                    ItemStack fuelStack = be.spawnerInventory.get(0);
                    int burnTicks = GolemFuelHelper.getBurnTicks(serverLevel, be, fuelStack);
                    if (burnTicks > 0) {
                        be.golemFuelTime = burnTicks;
                        be.golemMaxFuelTime = burnTicks;
                        if (fuelStack.is(Items.LAVA_BUCKET)) {
                            if (fuelStack.getCount() == 1) {
                                be.spawnerInventory.set(0, new ItemStack(Items.BUCKET));
                            } else {
                                fuelStack.shrink(1);
                                Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, new ItemStack(Items.BUCKET));
                            }
                        } else {
                            fuelStack.shrink(1);
                            if (fuelStack.isEmpty()) {
                                be.spawnerInventory.set(0, ItemStack.EMPTY);
                            }
                        }
                        serverLevel.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6f, 1.0f);
                        be.setChanged();
                        needsSync = true;
                    }
                }

                int newBars = GolemFuelHelper.calculateActiveFuelBars(be.golemFuelTime, be.golemMaxFuelTime);
                if (newBars != prevBars) {
                    needsSync = true;
                }

                // Advance production timer while burning fuel
                if (be.golemFuelTime > 0) {
                    be.golemTimer++;

                    if (be.golemTimer % 40 == 0) {
                        serverLevel.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 2, 0.2, 0.1, 0.2, 0.01);
                        serverLevel.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5, 1, 0.15, 0.1, 0.15, 0.01);
                    }

                    if (be.golemTimer % 20 == 0) {
                        needsSync = true;
                    }

                    if (be.golemTimer >= SPAWNER_INTERVAL_TICKS_GOLEM) {
                        be.golemTimer = 0;
                        int toCreate = Math.min(GOLEM_IRON_PER_CYCLE, availableSpace);
                        int remaining = toCreate;

                        for (int i = 1; i < be.spawnerInventory.size() && remaining > 0; i++) {
                            ItemStack existing = be.spawnerInventory.get(i);
                            if (!existing.isEmpty() && existing.is(Items.IRON_ORE)) {
                                int canAdd = Math.min(remaining, existing.getMaxStackSize() - existing.getCount());
                                if (canAdd > 0) {
                                    existing.grow(canAdd);
                                    remaining -= canAdd;
                                }
                            }
                        }
                        for (int i = 1; i < be.spawnerInventory.size() && remaining > 0; i++) {
                            ItemStack existing = be.spawnerInventory.get(i);
                            if (existing.isEmpty()) {
                                int placeCount = Math.min(remaining, Items.IRON_ORE.getDefaultMaxStackSize());
                                be.spawnerInventory.set(i, new ItemStack(Items.IRON_ORE, placeCount));
                                remaining -= placeCount;
                            }
                        }

                        int actuallyInserted = toCreate - remaining;
                        if (actuallyInserted > 0) {
                            be.ironOreCreated += actuallyInserted;
                            be.setChanged();
                            needsSync = true;

                            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                            serverLevel.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 1.0f, 1.0f);
                        }
                    }
                }
            }

            if (needsSync) {
                be.setChanged();
                be.syncToClient();
            }
            return;
        }

        // 2. Villager Spawner Mode: +1 Villager every 10 minutes (12000 ticks), requires food in Slot 0
        if (be.isSpawner()) {
            boolean hasEmptySlot = !be.isSpawnerOutputFull();
            boolean needsSync = false;
            int prevBars = VillagerFoodHelper.calculateActiveFuelBars(be.spawnerFuelTime, be.spawnerMaxFuelTime);

            if (hasEmptySlot) {
                if (be.spawnerFuelTime > 0) {
                    be.spawnerFuelTime--;
                    if (be.spawnerFuelTime == 0) {
                        needsSync = true;
                    }
                }

                if (be.spawnerFuelTime <= 0) {
                    ItemStack foodStack = be.spawnerInventory.get(0);
                    int ticksPerUnit = VillagerFoodHelper.getTicksPerUnit(foodStack);
                    if (ticksPerUnit > 0) {
                        int unitsPerVillager = VillagerFoodHelper.getUnitsPerVillager(foodStack);
                        int ticksRemainingForVillager = Math.max(ticksPerUnit, SPAWNER_INTERVAL_TICKS - be.spawnerTimer);
                        int maxUnitsNeeded = Math.min(unitsPerVillager, (int) Math.ceil((double) ticksRemainingForVillager / ticksPerUnit));
                        int toConsume = Math.min(foodStack.getCount(), Math.max(1, maxUnitsNeeded));
                        int fuelGranted = toConsume * ticksPerUnit;

                        be.spawnerFuelTime = fuelGranted;
                        be.spawnerMaxFuelTime = fuelGranted;
                        foodStack.shrink(toConsume);
                        if (foodStack.isEmpty()) {
                            be.spawnerInventory.set(0, ItemStack.EMPTY);
                        }
                        serverLevel.playSound(null, pos, SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 0.7f, 1.0f);
                        be.setChanged();
                        needsSync = true;
                    }
                }

                int newBars = VillagerFoodHelper.calculateActiveFuelBars(be.spawnerFuelTime, be.spawnerMaxFuelTime);
                if (newBars != prevBars) {
                    needsSync = true;
                }

                if (be.spawnerFuelTime > 0) {
                    be.spawnerTimer++;

                    if (be.spawnerTimer % 80 == 0) {
                        serverLevel.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0.2, 0.2, 0.2, 0.0);
                    }

                    if (be.spawnerTimer % 20 == 0) {
                        needsSync = true;
                    }

                    if (be.spawnerTimer >= SPAWNER_INTERVAL_TICKS) {
                        be.spawnerTimer = 0;
                        for (int i = 1; i < be.spawnerInventory.size(); i++) {
                            if (be.spawnerInventory.get(i).isEmpty()) {
                                ItemStack spawnedVillager = new ItemStack(VillagerCrates.VILLAGER_HOLDING_ITEM);
                                CompoundTag vTag = VillagerHoldingItem.createDefaultVillagerTag();
                                VillagerHoldingItem.setVillager(spawnedVillager, vTag);

                                be.spawnerInventory.set(i, spawnedVillager);
                                be.setChanged();
                                needsSync = true;

                                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                                serverLevel.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 1.0f, 1.0f);
                                break;
                            }
                        }
                    }
                }
            }

            if (needsSync) {
                be.setChanged();
                be.syncToClient();
            }
            return;
        }

        // 3. Detect trading session end & sync updated XP, level, and trades
        if (be.tradingVillager != null && be.currentTradingPlayer != null) {
            if (be.tradingVillager.getTradingPlayer() == null || !be.isActivelyTrading()) {
                be.currentTradingPlayer = null;
                invokeResetSpecialPrices(be.tradingVillager);
                be.saveTradingVillagerToNbt();
                be.updateClientCache();
                be.setChanged();
                be.syncToClient();
            }
        }

        // 4. Standard trading crate restocking (twice per Minecraft day at dayTime 2000 & 8000)
        if (be.hasVillager() && be.hasJobBlock()) {
            long currentCycle = RestockHelper.getActiveRestockCycle(level.getOverworldClockTime());
            if (currentCycle >= 0 && currentCycle != be.lastRestockDayTime) {
                be.lastRestockDayTime = currentCycle;
                Villager villager = be.getOrCreateTradingVillager(serverLevel);
                if (villager != null) {
                    villager.restock();
                    be.saveTradingVillagerToNbt();
                    be.setChanged();
                    if (be.currentTradingPlayer instanceof ServerPlayer sp && sp.containerMenu instanceof MerchantMenu mm) {
                        invokeResetSpecialPrices(villager);
                        invokeUpdateSpecialPrices(villager, sp);
                        sp.sendMerchantOffers(
                                mm.containerId,
                                be.getOffers(),
                                Math.max(1, villager.getVillagerData().level()),
                                be.getVillagerXp(),
                                be.showProgressBar(),
                                be.canRestock()
                        );
                    }
                }
            }
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        closeActiveTradingSession();
        closeOpenSpawnerMenus();
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void setRemoved() {
        closeActiveTradingSession();
        super.setRemoved();
    }

    @Override
    public Component getDisplayName() {
        if (isGolemMode()) {
            return Component.translatable("container.villagercrates.golem_spawner");
        }
        if (isSpawner()) {
            return Component.translatable("container.villagercrates.spawner");
        }
        if (hasVillager()) {
            if (tradingVillager != null && tradingVillager.hasCustomName()) {
                Component custom = tradingVillager.getCustomName();
                if (custom != null) return custom;
            }
            if (clientCustomName != null) {
                return clientCustomName;
            }
        }
        return Component.translatable("block.villagercrates.villagercrate_block");
    }

    // --- WorldlyContainer & MenuProvider Implementation ---

    private boolean isActiveGolemContainer() {
        return isGolemMode() && hasGolem();
    }

    private boolean isActiveSpawnerContainer() {
        return isSpawner();
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
        if (isActiveGolemContainer()) {
            return new GolemSpawnerMenu(syncId, playerInventory, this, this.golemDataAccess);
        }
        if (isActiveSpawnerContainer()) {
            return new VillagerSpawnerMenu(syncId, playerInventory, this, this.spawnerDataAccess);
        }
        return null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (!isActiveGolemContainer() && !isActiveSpawnerContainer()) {
            return SLOTS_NONE;
        }
        return side == Direction.DOWN ? SLOTS_OUTPUT_AND_BUCKET : SLOTS_INPUT;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction dir) {
        return dir != Direction.DOWN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction dir) {
        if (!isActiveGolemContainer() && !isActiveSpawnerContainer()) {
            return false;
        }
        if (slot == 0) {
            // Only allow hoppers underneath to extract empty buckets left behind by Lava Buckets
            return dir == Direction.DOWN && stack.is(Items.BUCKET);
        }
        return slot >= 1 && slot < spawnerInventory.size();
    }

    @Override
    public int getContainerSize() {
        return spawnerInventory.size();
    }

    @Override
    public boolean isEmpty() {
        for (int i = 0; i < spawnerInventory.size(); i++) {
            if (!spawnerInventory.get(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot >= 0 && slot < spawnerInventory.size()) {
            return spawnerInventory.get(slot);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= spawnerInventory.size()) return ItemStack.EMPTY;
        ItemStack res = ContainerHelper.removeItem(spawnerInventory, slot, amount);
        if (!res.isEmpty()) {
            setChanged();
            syncToClient();
        }
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= spawnerInventory.size()) return ItemStack.EMPTY;
        ItemStack res = ContainerHelper.takeItem(spawnerInventory, slot);
        if (!res.isEmpty()) {
            setChanged();
            syncToClient();
        }
        return res;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < spawnerInventory.size()) {
            spawnerInventory.set(slot, stack);
            setChanged();
            syncToClient();
        }
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < spawnerInventory.size(); i++) {
            spawnerInventory.set(i, ItemStack.EMPTY);
        }
        setChanged();
        syncToClient();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (isActiveGolemContainer()) {
            return slot == 0 && GolemFuelHelper.isFuel(stack);
        }
        if (isActiveSpawnerContainer()) {
            return slot == 0 && VillagerFoodHelper.isFoodFuel(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItem(Container container, int slot, ItemStack stack) {
        if (!isActiveGolemContainer() && !isActiveSpawnerContainer()) {
            return false;
        }
        if (slot == 0) {
            return stack.is(Items.BUCKET);
        }
        return slot >= 1 && slot < spawnerInventory.size();
    }

    @Override
    public boolean stillValid(Player player) {
        if (!Container.stillValidBlockEntity(this, player)) {
            return false;
        }
        if (player.containerMenu instanceof MerchantMenu) {
            return this.currentTradingPlayer == player && hasVillager() && !isSpawner() && !isGolemMode();
        }
        if (player.containerMenu instanceof GolemSpawnerMenu) {
            return isActiveGolemContainer();
        }
        if (player.containerMenu instanceof VillagerSpawnerMenu) {
            return isActiveSpawnerContainer();
        }
        return true;
    }

    public void dropInventory(Level level, BlockPos pos) {
        boolean droppedAny = false;
        for (int i = 0; i < spawnerInventory.size(); i++) {
            ItemStack stack = spawnerInventory.get(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                spawnerInventory.set(i, ItemStack.EMPTY);
                droppedAny = true;
            }
        }
        if (droppedAny) {
            setChanged();
        }
    }

    // --- Merchant Implementation ---

    @Override
    public void setTradingPlayer(@Nullable Player player) {
        this.currentTradingPlayer = player;
        if (tradingVillager != null) {
            tradingVillager.setTradingPlayer(player);
            if (player == null) {
                invokeResetSpecialPrices(tradingVillager);
            }
        }
        if (player == null) {
            saveTradingVillagerToNbt();
            updateClientCache();
            setChanged();
            syncToClient();
        }
    }

    @Nullable
    @Override
    public Player getTradingPlayer() {
        return currentTradingPlayer;
    }

    @Override
    public MerchantOffers getOffers() {
        if (tradingVillager != null) {
            return tradingVillager.getOffers();
        }
        return new MerchantOffers();
    }

    @Override
    public void overrideOffers(MerchantOffers offers) {
        if (tradingVillager != null) {
            tradingVillager.overrideOffers(offers);
        }
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        if (tradingVillager != null) {
            tradingVillager.notifyTrade(offer);
            if (currentTradingPlayer != null) {
                invokeUpdateSpecialPrices(tradingVillager, currentTradingPlayer);
            }
            saveTradingVillagerToNbt();
            updateClientCache();
            setChanged();
            syncToClient();

            if (currentTradingPlayer instanceof ServerPlayer sp && sp.containerMenu instanceof MerchantMenu mm) {
                sp.sendMerchantOffers(
                        mm.containerId,
                        getOffers(),
                        Math.max(1, tradingVillager.getVillagerData().level()),
                        getVillagerXp(),
                        showProgressBar(),
                        canRestock()
                );
            }
        }
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {
        if (tradingVillager != null) {
            tradingVillager.notifyTradeUpdated(stack);
        }
    }

    @Override
    public int getVillagerXp() {
        return tradingVillager != null ? tradingVillager.getVillagerXp() : 0;
    }

    @Override
    public void overrideXp(int xp) {
        if (tradingVillager != null) {
            tradingVillager.overrideXp(xp);
            saveTradingVillagerToNbt();
            updateClientCache();
            setChanged();
        }
    }

    @Override
    public boolean showProgressBar() {
        return true;
    }

    @Override
    public boolean canRestock() {
        return true;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level == null || level.isClientSide();
    }

    private void syncToClient() {
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getChunkSource().blockChanged(worldPosition);
        }
    }

    private void updateClientCache() {
        if (villagerNbt != null) {
            clientProfession = EntityNbtHelper.getVillagerProfessionId(villagerNbt);
            CompoundTag data = villagerNbt.getCompoundOrEmpty("VillagerData");
            Identifier parsedType = Identifier.tryParse(data.getStringOr("type", ""));
            clientType = parsedType != null ? parsedType : VillagerType.PLAINS.identifier();
            clientLevel = EntityNbtHelper.getVillagerLevel(villagerNbt);
            if (villagerNbt.contains("CustomName") && level != null) {
                ValueInput in = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), villagerNbt);
                clientCustomName = in.read("CustomName", ComponentSerialization.CODEC).orElse(null);
            } else {
                clientCustomName = null;
            }
        } else {
            clientProfession = VillagerProfession.NONE.identifier();
            clientType = VillagerType.PLAINS.identifier();
            clientLevel = 1;
            clientCustomName = null;
        }

        if (villagerNbt2 != null) {
            clientProfession2 = EntityNbtHelper.getVillagerProfessionId(villagerNbt2);
            CompoundTag data2 = villagerNbt2.getCompoundOrEmpty("VillagerData");
            Identifier parsedType2 = Identifier.tryParse(data2.getStringOr("type", ""));
            clientType2 = parsedType2 != null ? parsedType2 : VillagerType.PLAINS.identifier();
            clientLevel2 = EntityNbtHelper.getVillagerLevel(villagerNbt2);
        } else {
            clientProfession2 = VillagerProfession.NONE.identifier();
            clientType2 = VillagerType.PLAINS.identifier();
            clientLevel2 = 1;
        }
    }

    public Identifier getClientProfession() {
        return clientProfession != null ? clientProfession : VillagerProfession.NONE.identifier();
    }

    public Identifier getClientType() {
        return clientType != null ? clientType : VillagerType.PLAINS.identifier();
    }

    public int getClientLevel() {
        return Math.max(1, clientLevel);
    }

    public Identifier getClientProfession2() {
        return clientProfession2 != null ? clientProfession2 : VillagerProfession.NONE.identifier();
    }

    public Identifier getClientType2() {
        return clientType2 != null ? clientType2 : VillagerType.PLAINS.identifier();
    }

    public int getClientLevel2() {
        return Math.max(1, clientLevel2);
    }

    @Nullable
    public Villager getOrCreateClientVillager(Level clientLevel) {
        if (!hasVillager()) return null;
        if (clientVillager == null && clientLevel != null) {
            clientVillager = new Villager(EntityTypes.VILLAGER, clientLevel);
            clientVillager.setId(-1);
            CompoundTag vTag = getVillagerNbt();
            if (vTag != null) {
                try {
                    ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, clientLevel.registryAccess(), vTag);
                    clientVillager.load(input);
                } catch (Exception ignored) {}
            }
            clientVillager.setId(-1);
        }
        return clientVillager;
    }

    @Nullable
    public Villager getOrCreateClientVillager2(Level clientLevel) {
        if (!hasVillager2()) return null;
        if (clientVillager2 == null && clientLevel != null) {
            clientVillager2 = new Villager(EntityTypes.VILLAGER, clientLevel);
            clientVillager2.setId(-2);
            CompoundTag vTag = getVillagerNbt2();
            if (vTag != null) {
                try {
                    ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, clientLevel.registryAccess(), vTag);
                    clientVillager2.load(input);
                } catch (Exception ignored) {}
            }
            clientVillager2.setId(-2);
        }
        return clientVillager2;
    }

    private void migrateLegacySpawnerInventory() {
        if (isGolemMode) {
            ItemStack slot0 = spawnerInventory.get(0);
            if (!slot0.isEmpty() && slot0.is(Items.IRON_ORE)) {
                ItemStack toMove = slot0.copy();
                spawnerInventory.set(0, ItemStack.EMPTY);
                for (int i = 1; i < spawnerInventory.size() && !toMove.isEmpty(); i++) {
                    ItemStack existing = spawnerInventory.get(i);
                    if (!existing.isEmpty() && existing.is(Items.IRON_ORE)) {
                        int canAdd = Math.min(toMove.getCount(), existing.getMaxStackSize() - existing.getCount());
                        if (canAdd > 0) {
                            existing.grow(canAdd);
                            toMove.shrink(canAdd);
                        }
                    }
                }
                for (int i = 1; i < spawnerInventory.size() && !toMove.isEmpty(); i++) {
                    if (spawnerInventory.get(i).isEmpty()) {
                        spawnerInventory.set(i, toMove.copy());
                        toMove.setCount(0);
                    }
                }
            }
        } else if (isSpawner) {
            for (int i = 0; i < spawnerInventory.size(); i++) {
                ItemStack s = spawnerInventory.get(i);
                if (!s.isEmpty() && s.getItem() instanceof VillagerCrateItem && VillagerCrateItem.hasVillager(s)
                        && !VillagerCrateItem.hasJobBlock(s) && !VillagerCrateItem.isSpawner(s) && !VillagerCrateItem.isGolemMode(s)) {
                    ItemStack holding = new ItemStack(VillagerCrates.VILLAGER_HOLDING_ITEM, s.getCount());
                    CompoundTag vTag = VillagerCrateItem.getVillager(s);
                    VillagerHoldingItem.setVillager(holding, vTag != null ? vTag : VillagerHoldingItem.createDefaultVillagerTag());
                    spawnerInventory.set(i, holding);
                }
            }
            ItemStack slot0 = spawnerInventory.get(0);
            if (!slot0.isEmpty() && !VillagerFoodHelper.isFoodFuel(slot0)) {
                ItemStack toMove = slot0.copy();
                spawnerInventory.set(0, ItemStack.EMPTY);
                for (int i = 1; i < spawnerInventory.size() && !toMove.isEmpty(); i++) {
                    if (spawnerInventory.get(i).isEmpty()) {
                        spawnerInventory.set(i, toMove.copy());
                        toMove.setCount(0);
                    }
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.hasBed = input.getBooleanOr("HasBed", true);
        this.jobBlockId = input.getStringOr("JobBlockId", "");
        this.isSpawner = input.getBooleanOr("IsSpawner", false);
        this.spawnerTimer = Math.max(0, input.getIntOr("SpawnerTimer", 0));
        this.spawnerFuelTime = Math.max(0, input.getIntOr("SpawnerFuelTime", 0));
        this.spawnerMaxFuelTime = Math.max(0, input.getIntOr("SpawnerMaxFuelTime", 0));
        this.isGolemMode = input.getBooleanOr("IsGolemMode", false);
        this.golemTimer = Math.max(0, input.getIntOr("GolemTimer", 0));
        this.golemFuelTime = Math.max(0, input.getIntOr("GolemFuelTime", 0));
        this.golemMaxFuelTime = Math.max(0, input.getIntOr("GolemMaxFuelTime", 0));
        this.ironOreCreated = Math.max(0, input.getIntOr("IronOreCreated", 0));
        this.villagerNbt = input.read("VillagerData", CompoundTag.CODEC).orElse(null);
        this.villagerNbt2 = input.read("VillagerData2", CompoundTag.CODEC).orElse(null);
        this.golemNbt = input.read("GolemData", CompoundTag.CODEC).orElse(null);
        if (this.villagerNbt != null) EntityNbtHelper.sanitizeCapturedEntityTag(this.villagerNbt);
        if (this.villagerNbt2 != null) EntityNbtHelper.sanitizeCapturedEntityTag(this.villagerNbt2);
        if (this.golemNbt != null) EntityNbtHelper.sanitizeCapturedEntityTag(this.golemNbt);

        // Enforce state invariants if corrupted NBT ever existed
        if (this.isSpawner && (this.villagerNbt == null || this.villagerNbt2 == null)) {
            this.isSpawner = false;
            if (this.villagerNbt == null && this.villagerNbt2 != null) {
                this.villagerNbt = this.villagerNbt2;
                this.villagerNbt2 = null;
            }
        }

        this.spawnerInventory = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, spawnerInventory);
        migrateLegacySpawnerInventory();

        this.tradingVillager = null;
        this.clientVillager = null;
        this.clientVillager2 = null;
        this.clientGolem = null;
        updateClientCache();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putBoolean("HasBed", hasBed && !hasJobBlock() && !isGolemMode);
        output.putString("JobBlockId", jobBlockId != null ? jobBlockId : "");
        output.putBoolean("IsSpawner", isSpawner());
        output.putInt("SpawnerTimer", spawnerTimer);
        output.putInt("SpawnerFuelTime", spawnerFuelTime);
        output.putInt("SpawnerMaxFuelTime", spawnerMaxFuelTime);
        output.putBoolean("IsGolemMode", isGolemMode);
        output.putInt("GolemTimer", golemTimer);
        output.putInt("GolemFuelTime", golemFuelTime);
        output.putInt("GolemMaxFuelTime", golemMaxFuelTime);
        output.putInt("IronOreCreated", ironOreCreated);

        CompoundTag vTag = getVillagerNbt();
        if (vTag != null) {
            output.storeNullable("VillagerData", CompoundTag.CODEC, vTag);
        }
        if (villagerNbt2 != null) {
            output.storeNullable("VillagerData2", CompoundTag.CODEC, villagerNbt2);
        }
        if (golemNbt != null) {
            output.storeNullable("GolemData", CompoundTag.CODEC, golemNbt);
        }
        ContainerHelper.saveAllItems(output, spawnerInventory);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        return out.buildResult();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
