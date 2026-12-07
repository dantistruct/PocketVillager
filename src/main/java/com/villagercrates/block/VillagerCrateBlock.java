package com.villagercrates.block;

import com.villagercrates.VillagerCrates;
import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import com.villagercrates.item.VillagerCrateItem;
import com.villagercrates.item.VillagerHoldingItem;
import com.villagercrates.util.EntityNbtHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

public class VillagerCrateBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty GOLEM = BooleanProperty.create("golem");
    private static final VoxelShape SHAPE = Shapes.block();

    public VillagerCrateBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(GOLEM, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, GOLEM);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        boolean isGolem = VillagerCrateItem.isGolemMode(context.getItemInHand());
        return this.defaultBlockState().setValue(FACING, facing).setValue(GOLEM, isGolem);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VillagerCrateBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, VillagerCrates.VILLAGER_CRATE_BLOCK_ENTITY, VillagerCrateBlockEntity::serverTick);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof VillagerCrateBlockEntity crateBe && (crateBe.isGolemMode() || crateBe.isSpawner())) {
            return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(be);
        }
        return 0;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        Containers.updateNeighboursAfterDestroy(state, level, pos);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof VillagerCrateBlockEntity crateBe) || crateBe.isRemoved()) {
            return InteractionResult.PASS;
        }

        return handleInteraction(stack, state, level, pos, player, hand, crateBe);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof VillagerCrateBlockEntity crateBe) || crateBe.isRemoved()) {
            return InteractionResult.PASS;
        }

        return handleInteraction(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, crateBe);
    }

    /**
     * Handles Shift + Right-Click with an empty main hand (also called from UseBlockCallback when offhand holds a shield/item).
     */
    public InteractionResult handleSneakEmptyMainHand(Level level, BlockPos pos, Player player, VillagerCrateBlockEntity crateBe) {
        if (crateBe.isRemoved() || !level.getBlockState(pos).is(this)) {
            return InteractionResult.PASS;
        }
        if (!player.mayBuild() || !level.mayInteract(player, pos)) {
            return InteractionResult.FAIL;
        }
        if (crateBe.isActivelyTrading()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.trader_busy"));
                level.playSound(null, pos, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1.0f, 1.0f);
            }
            return InteractionResult.CONSUME;
        }

        if (!level.isClientSide()) {
            // 1. Shift+Right Click on single-villager crate -> extract villager into VillagerHoldingItem (workstation crate remains!)
            if (crateBe.hasVillager() && !crateBe.isGolemMode() && !crateBe.isSpawner()) {
                CompoundTag villagerTag = crateBe.getVillagerNbt();
                crateBe.setVillagerNbt(null);
                ItemStack holdingStack = new ItemStack(VillagerCrates.VILLAGER_HOLDING_ITEM);
                VillagerHoldingItem.setVillager(holdingStack, villagerTag);

                if (player.getMainHandItem().isEmpty()) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, holdingStack);
                } else if (!player.getInventory().add(holdingStack)) {
                    popResource(level, pos, holdingStack);
                }

                EntityNbtHelper.syncInventory(player);
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
                level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
                player.sendOverlayMessage(Component.translatable("message.villagercrates.extracted_villager_holding"));
                return InteractionResult.SUCCESS;
            }

            // 2. Shift+Right Click on crate -> pick up the placed crate block into inventory!
            crateBe.closeActiveTradingSession();
            crateBe.closeOpenSpawnerMenus();
            crateBe.dropInventory(level, pos);
            ItemStack dropStack = createItemStackFromBlockEntity(crateBe);
            level.removeBlock(pos, false);

            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, dropStack);
            } else if (!player.getInventory().add(dropStack)) {
                popResource(level, pos, dropStack);
            }
            EntityNbtHelper.syncInventory(player);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        return InteractionResult.SUCCESS;
    }

    private InteractionResult handleInteraction(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, VillagerCrateBlockEntity crateBe) {
        if (crateBe.isRemoved() || !level.getBlockState(pos).is(this)) {
            return InteractionResult.PASS;
        }

        // 1. If holding a VillagerHoldingItem, attempt to deposit the villager directly
        if (stack.getItem() instanceof VillagerHoldingItem) {
            if (VillagerHoldingItem.tryDepositIntoCrate(stack, level, pos, player, hand, crateBe)) {
                return InteractionResult.SUCCESS;
            }
        }

        // 2. Sneaking (Shift + Right Click)
        if (player.isShiftKeyDown()) {
            return handleSneakEmptyMainHand(level, pos, player, crateBe);
        }

        // --- NOT Sneaking (Normal Right Click) ---

        // 3. If holding populated single-entity VillagerCrateItem and placed crate is empty -> deposit mob!
        if (stack.getItem() instanceof VillagerCrateItem && player.mayBuild() && level.mayInteract(player, pos)) {
            if (VillagerCrateItem.hasGolem(stack) && crateBe.isGolemMode() && !crateBe.hasGolem()) {
                if (!level.isClientSide()) {
                    CompoundTag golemTag = VillagerCrateItem.getGolem(stack);
                    int oreCount = VillagerCrateItem.getIronOreCreated(stack);
                    int gTimer = VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_TIMER);
                    int gFuel = VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_FUEL_TIME);
                    int gMaxFuel = VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_MAX_FUEL_TIME);

                    crateBe.setGolemNbt(golemTag);
                    crateBe.setIronOreCreated(oreCount);
                    crateBe.setGolemTimer(gTimer);
                    crateBe.setGolemFuelState(gFuel, gMaxFuel);

                    ItemStack emptied = stack.copyWithCount(1);
                    VillagerCrateItem.setGolem(emptied, null);
                    EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, emptied);

                    level.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0f, 1.0f);
                }
                return InteractionResult.SUCCESS;
            }

            // Deposit single villager from non-spawner crate into empty standard crate
            if (VillagerCrateItem.hasVillager(stack) && !VillagerCrateItem.isSpawner(stack)
                    && !crateBe.isGolemMode() && !crateBe.hasVillager() && !crateBe.isSpawner()) {
                CompoundTag incomingVillager = VillagerCrateItem.getVillager(stack);
                if (crateBe.hasJobBlock() && !EntityNbtHelper.isCompatibleWithJobBlock(incomingVillager, crateBe.getJobBlockId())) {
                    if (!level.isClientSide()) {
                        String profName = EntityNbtHelper.formatProfessionName(EntityNbtHelper.getVillagerProfessionId(incomingVillager), "Unemployed");
                        player.sendOverlayMessage(Component.translatable("message.villagercrates.profession_locked_mismatch", profName));
                    }
                    return InteractionResult.CONSUME;
                }
                if (!level.isClientSide()) {
                    crateBe.setVillagerNbt(incomingVillager);

                    ItemStack emptied = stack.copyWithCount(1);
                    VillagerCrateItem.setVillager(emptied, null);
                    EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, emptied);

                    level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
                    level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
                }
                return InteractionResult.SUCCESS;
            }
        }

        // 4. If crate has a Villager -> Open Trading Screen! (Regardless of held item or face clicked!)
        if (crateBe.hasVillager() && !crateBe.isSpawner() && !crateBe.isGolemMode()) {
            if (!level.isClientSide()) {
                crateBe.openTradingScreen(player);
            }
            return InteractionResult.SUCCESS;
        }

        // 5. Spawner Mode -> Open spawner inventory!
        if (crateBe.isSpawner()) {
            if (!level.isClientSide()) {
                player.openMenu(crateBe);
            }
            return InteractionResult.SUCCESS;
        }

        // 6. Golem Mode (NEVER fall through to Villager capture!)
        if (crateBe.isGolemMode()) {
            if (crateBe.hasGolem()) {
                if (!level.isClientSide()) {
                    player.openMenu(crateBe);
                }
                return InteractionResult.SUCCESS;
            }
            if (player.mayBuild() && level.mayInteract(player, pos)) {
                Vec3 center = Vec3.atCenterOf(pos);
                AABB searchBox = new AABB(pos).inflate(2.5);
                List<IronGolem> nearbyGolems = level.getEntitiesOfClass(
                        IronGolem.class,
                        searchBox,
                        g -> g.isAlive() && !g.isRemoved()
                );
                if (!nearbyGolems.isEmpty()) {
                    nearbyGolems.sort(Comparator.comparingDouble(g -> g.distanceToSqr(center)));
                    if (!level.isClientSide()) {
                        IronGolem targetGolem = nearbyGolems.getFirst();
                        CompoundTag golemTag = EntityNbtHelper.captureAndDiscardGolem(targetGolem);
                        crateBe.setGolemNbt(golemTag);
                        level.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.BLOCKS, 1.0f, 1.0f);
                        if (level instanceof ServerLevel serverLevel) {
                            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                        }
                        player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_golem"));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
            return InteractionResult.PASS;
        }

        // 7. Placed standard crate has no mob yet: check for nearby adult, non-trading, compatible villager within 2.5 blocks!
        if (player.mayBuild() && level.mayInteract(player, pos)) {
            Vec3 center = Vec3.atCenterOf(pos);
            AABB searchBox = new AABB(pos).inflate(2.5);
            String jobBlockId = crateBe.hasJobBlock() ? crateBe.getJobBlockId() : "";
            List<Villager> nearby = level.getEntitiesOfClass(
                    Villager.class,
                    searchBox,
                    v -> v.isAlive() && !v.isRemoved() && !v.isBaby() && !v.isTrading()
                            && EntityNbtHelper.isCompatibleWithJobBlock(v, jobBlockId)
            );
            if (!nearby.isEmpty()) {
                nearby.sort(Comparator.comparingDouble(v -> v.distanceToSqr(center)));
                if (!level.isClientSide()) {
                    Villager targetVillager = nearby.getFirst();
                    CompoundTag villagerTag = EntityNbtHelper.captureAndDiscardVillager(targetVillager);
                    crateBe.setVillagerNbt(villagerTag);
                    level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.BLOCKS, 1.0f, 1.0f);
                    if (level instanceof ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                    }
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_nearby_villager"));
                }
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide()) {
            return;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof VillagerCrateBlockEntity crateBe) {
            boolean isGolem = VillagerCrateItem.isGolemMode(stack);
            boolean isSpawner = VillagerCrateItem.isSpawner(stack);
            boolean hasJob = VillagerCrateItem.hasJobBlock(stack);

            Direction facing = state.hasProperty(FACING) ? state.getValue(FACING) : Direction.NORTH;
            if (isGolem) {
                crateBe.setGolemMode(true);
                crateBe.setGolemNbt(VillagerCrateItem.getGolem(stack));
                crateBe.setIronOreCreated(VillagerCrateItem.getIronOreCreated(stack));
                crateBe.setGolemTimer(VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_TIMER));
                crateBe.setGolemFuelState(
                        VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_FUEL_TIME),
                        VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_GOLEM_MAX_FUEL_TIME)
                );
                if (!state.getValue(GOLEM)) {
                    level.setBlock(pos, state.setValue(FACING, facing).setValue(GOLEM, true), Block.UPDATE_ALL);
                }
            } else if (isSpawner) {
                crateBe.setSpawner(true);
                crateBe.setVillagerNbt(VillagerCrateItem.getVillager(stack));
                crateBe.setVillagerNbt2(VillagerCrateItem.getVillager2(stack));
                crateBe.setSpawnerTimer(VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_SPAWNER_TIMER));
                crateBe.setSpawnerFuelState(
                        VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_SPAWNER_FUEL_TIME),
                        VillagerCrateItem.getIntStat(stack, VillagerCrateItem.TAG_SPAWNER_MAX_FUEL_TIME)
                );
                crateBe.setJobBlockId("");
                crateBe.setHasBed(true);
                if (state.getValue(GOLEM)) {
                    level.setBlock(pos, state.setValue(FACING, facing).setValue(GOLEM, false), Block.UPDATE_ALL);
                }
            } else {
                crateBe.setJobBlockId(VillagerCrateItem.getJobBlockId(stack));
                crateBe.setVillagerNbt(VillagerCrateItem.getVillager(stack));
                crateBe.setHasBed(!hasJob && VillagerCrateItem.hasBed(stack));
                if (state.getValue(GOLEM)) {
                    level.setBlock(pos, state.setValue(FACING, facing).setValue(GOLEM, false), Block.UPDATE_ALL);
                }
            }
            crateBe.setChanged();
        }
    }

    /**
     * Creative-mode preservation (mirroring vanilla ShulkerBoxBlock):
     * Survival, explosion, and /setblock destroy drops are handled once via getDrops() + BlockEntity.preRemoveSideEffects().
     * In Creative (player.preventsBlockDrops()), only drop if the crate actually contains data so empty crates don't litter/dupe.
     */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof VillagerCrateBlockEntity crateBe) {
            if (!level.isClientSide() && player.preventsBlockDrops() && crateBe.hasAnyContent()) {
                crateBe.closeActiveTradingSession();
                crateBe.closeOpenSpawnerMenus();
                ItemStack stack = createItemStackFromBlockEntity(crateBe);
                ItemEntity itemEntity = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                itemEntity.setDefaultPickUpDelay();
                level.addFreshEntity(itemEntity);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        BlockEntity be = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY);
        if (be instanceof VillagerCrateBlockEntity crateBe) {
            crateBe.closeActiveTradingSession();
            return List.of(createItemStackFromBlockEntity(crateBe));
        }
        return List.of(new ItemStack(this));
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        if (includeData && level.getBlockEntity(pos) instanceof VillagerCrateBlockEntity crateBe) {
            return createItemStackFromBlockEntity(crateBe);
        }
        return new ItemStack(this);
    }

    public static ItemStack createItemStackFromBlockEntity(VillagerCrateBlockEntity be) {
        ItemStack stack = new ItemStack(VillagerCrates.VILLAGER_CRATE_ITEM);
        if (be.isGolemMode()) {
            VillagerCrateItem.setGolemMode(stack, true);
            VillagerCrateItem.setGolem(stack, be.getGolemNbt());
            VillagerCrateItem.setIronOreCreated(stack, be.getIronOreCreated());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_GOLEM_TIMER, be.getGolemTimer());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_GOLEM_FUEL_TIME, be.getGolemFuelTime());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_GOLEM_MAX_FUEL_TIME, be.getGolemMaxFuelTime());
            VillagerCrateItem.setHasBed(stack, false);
            VillagerCrateItem.setJobBlockId(stack, "minecraft:cobblestone");
        } else if (be.isSpawner()) {
            VillagerCrateItem.setVillager(stack, be.getVillagerNbt());
            VillagerCrateItem.setVillager2(stack, be.getVillagerNbt2());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_SPAWNER_TIMER, be.getSpawnerTimer());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_SPAWNER_FUEL_TIME, be.getSpawnerFuelTime());
            VillagerCrateItem.setIntStat(stack, VillagerCrateItem.TAG_SPAWNER_MAX_FUEL_TIME, be.getSpawnerMaxFuelTime());
            VillagerCrateItem.setHasBed(stack, true);
            VillagerCrateItem.setJobBlockId(stack, "");
        } else {
            VillagerCrateItem.setHasBed(stack, be.hasBed());
            VillagerCrateItem.setJobBlockId(stack, be.getJobBlockId());
            VillagerCrateItem.setVillager(stack, be.getVillagerNbt());
        }
        VillagerCrateItem.updateCustomModelData(stack);
        return stack;
    }
}
