package com.villagercrates.item;

import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import com.villagercrates.util.EntityNbtHelper;
import com.villagercrates.util.JobBlockHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class VillagerCrateItem extends BlockItem {
    public static final String TAG_HAS_BED = "HasBed";
    public static final String TAG_JOB_BLOCK = "JobBlockId";
    public static final String TAG_VILLAGER = "VillagerData";
    public static final String TAG_VILLAGER_2 = "VillagerData2";
    public static final String TAG_IS_SPAWNER = "IsSpawner";
    public static final String TAG_IS_GOLEM_MODE = "IsGolemMode";
    public static final String TAG_GOLEM = "GolemData";
    public static final String TAG_IRON_ORE_CREATED = "IronOreCreated";

    public static final String TAG_SPAWNER_TIMER = "SpawnerTimer";
    public static final String TAG_SPAWNER_FUEL_TIME = "SpawnerFuelTime";
    public static final String TAG_SPAWNER_MAX_FUEL_TIME = "SpawnerMaxFuelTime";
    public static final String TAG_GOLEM_TIMER = "GolemTimer";
    public static final String TAG_GOLEM_FUEL_TIME = "GolemFuelTime";
    public static final String TAG_GOLEM_MAX_FUEL_TIME = "GolemMaxFuelTime";

    public VillagerCrateItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static CompoundTag readCustomTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    public static int getIronOreCreated(ItemStack stack) {
        return Math.max(0, readCustomTag(stack).getIntOr(TAG_IRON_ORE_CREATED, 0));
    }

    public static void setIronOreCreated(ItemStack stack, int count) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (count > 0) {
                tag.putInt(TAG_IRON_ORE_CREATED, count);
            } else {
                tag.remove(TAG_IRON_ORE_CREATED);
            }
        });
    }

    public static int getIntStat(ItemStack stack, String key) {
        return Math.max(0, readCustomTag(stack).getIntOr(key, 0));
    }

    public static void setIntStat(ItemStack stack, String key, int value) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (value > 0) {
                tag.putInt(key, value);
            } else {
                tag.remove(key);
            }
        });
    }

    public static boolean hasBed(ItemStack stack) {
        if (hasJobBlock(stack) || isGolemMode(stack)) {
            return false;
        }
        return readCustomTag(stack).getBooleanOr(TAG_HAS_BED, true);
    }

    public static void setHasBed(ItemStack stack, boolean hasBed) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(TAG_HAS_BED, hasBed));
    }

    public static boolean hasJobBlock(ItemStack stack) {
        if (isGolemMode(stack) || isSpawner(stack)) {
            return false;
        }
        String id = readCustomTag(stack).getStringOr(TAG_JOB_BLOCK, "");
        return !id.isEmpty();
    }

    public static String getJobBlockId(ItemStack stack) {
        if (isGolemMode(stack)) {
            return "minecraft:cobblestone";
        }
        if (isSpawner(stack)) {
            return "";
        }
        return readCustomTag(stack).getStringOr(TAG_JOB_BLOCK, "");
    }

    public static void setJobBlockId(ItemStack stack, String jobBlockId) {
        String normalizedId = "";
        if (jobBlockId != null && !jobBlockId.isEmpty()) {
            Block b = JobBlockHelper.getBlockFromId(jobBlockId);
            normalizedId = b != null ? JobBlockHelper.getBlockId(b) : jobBlockId;
        }
        final String finalId = normalizedId;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString(TAG_JOB_BLOCK, finalId);
            if (!finalId.isEmpty()) {
                tag.putBoolean(TAG_HAS_BED, false);
                if (tag.contains(TAG_VILLAGER)) {
                    CompoundTag villagerTag = tag.getCompoundOrEmpty(TAG_VILLAGER);
                    applyJobBlockToVillagerTag(finalId, villagerTag);
                    tag.put(TAG_VILLAGER, villagerTag);
                }
            }
        });
        updateCustomModelData(stack);
    }

    public static boolean isSpawner(ItemStack stack) {
        CompoundTag tag = readCustomTag(stack);
        boolean hasV1 = !tag.getCompoundOrEmpty(TAG_VILLAGER).isEmpty();
        boolean hasV2 = !tag.getCompoundOrEmpty(TAG_VILLAGER_2).isEmpty();
        return hasV1 && hasV2;
    }

    public static boolean isGolemMode(ItemStack stack) {
        CompoundTag tag = readCustomTag(stack);
        return tag.getBooleanOr(TAG_IS_GOLEM_MODE, false) || !tag.getCompoundOrEmpty(TAG_GOLEM).isEmpty();
    }

    public static void setGolemMode(ItemStack stack, boolean isGolemMode) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(TAG_IS_GOLEM_MODE, isGolemMode);
            if (isGolemMode) {
                tag.putBoolean(TAG_HAS_BED, false);
                tag.putString(TAG_JOB_BLOCK, "minecraft:cobblestone");
                tag.remove(TAG_VILLAGER);
                tag.remove(TAG_VILLAGER_2);
                tag.putBoolean(TAG_IS_SPAWNER, false);
            }
        });
        updateCustomModelData(stack);
    }

    public static boolean hasGolem(ItemStack stack) {
        return !readCustomTag(stack).getCompoundOrEmpty(TAG_GOLEM).isEmpty();
    }

    @Nullable
    public static CompoundTag getGolem(ItemStack stack) {
        CompoundTag tag = readCustomTag(stack).getCompoundOrEmpty(TAG_GOLEM);
        if (tag.isEmpty()) return null;
        EntityNbtHelper.sanitizeCapturedEntityTag(tag);
        return tag;
    }

    public static void setGolem(ItemStack stack, @Nullable CompoundTag golemTag) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (golemTag == null) {
                tag.remove(TAG_GOLEM);
                tag.remove(TAG_IRON_ORE_CREATED);
                tag.remove(TAG_GOLEM_TIMER);
                tag.remove(TAG_GOLEM_FUEL_TIME);
                tag.remove(TAG_GOLEM_MAX_FUEL_TIME);
            } else {
                CompoundTag copy = golemTag.copy();
                EntityNbtHelper.sanitizeCapturedEntityTag(copy);
                tag.put(TAG_GOLEM, copy);
                tag.putBoolean(TAG_IS_GOLEM_MODE, true);
                tag.putBoolean(TAG_HAS_BED, false);
                tag.putString(TAG_JOB_BLOCK, "minecraft:cobblestone");
            }
        });
        updateCustomModelData(stack);
    }

    public static void updateCustomModelData(ItemStack stack) {
        if (hasGolem(stack)) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("golem"), List.of()));
        } else if (isGolemMode(stack)) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("cobblestone"), List.of()));
        } else if (isSpawner(stack)) {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("spawner"), List.of()));
        } else if (hasVillager(stack)) {
            Identifier profId = EntityNbtHelper.getVillagerProfessionId(getVillager(stack));
            String profPath = (profId != null && !profId.getPath().isEmpty() && !profId.getPath().equals("none"))
                    ? "villager_" + profId.getPath()
                    : "villager";
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(profPath), List.of()));
        } else {
            stack.remove(DataComponents.CUSTOM_MODEL_DATA);
        }
    }

    public static boolean hasVillager(ItemStack stack) {
        return !readCustomTag(stack).getCompoundOrEmpty(TAG_VILLAGER).isEmpty();
    }

    @Nullable
    public static CompoundTag getVillager(ItemStack stack) {
        CompoundTag v = readCustomTag(stack).getCompoundOrEmpty(TAG_VILLAGER);
        if (v.isEmpty()) return null;
        EntityNbtHelper.sanitizeCapturedEntityTag(v);
        return v;
    }

    public static void setVillager(ItemStack stack, @Nullable CompoundTag villagerNbt) {
        CompoundTag toWrite = villagerNbt != null ? villagerNbt.copy() : null;
        if (toWrite != null) {
            EntityNbtHelper.sanitizeCapturedEntityTag(toWrite);
            if (hasJobBlock(stack) && !isGolemMode(stack)) {
                applyJobBlockToVillagerTag(getJobBlockId(stack), toWrite);
            }
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (toWrite == null) {
                tag.remove(TAG_VILLAGER);
                tag.remove(TAG_VILLAGER_2);
                tag.putBoolean(TAG_IS_SPAWNER, false);
                tag.remove(TAG_SPAWNER_TIMER);
                tag.remove(TAG_SPAWNER_FUEL_TIME);
                tag.remove(TAG_SPAWNER_MAX_FUEL_TIME);
            } else {
                tag.put(TAG_VILLAGER, toWrite);
            }
        });
        updateCustomModelData(stack);
    }

    public static boolean hasVillager2(ItemStack stack) {
        return !readCustomTag(stack).getCompoundOrEmpty(TAG_VILLAGER_2).isEmpty();
    }

    @Nullable
    public static CompoundTag getVillager2(ItemStack stack) {
        CompoundTag v = readCustomTag(stack).getCompoundOrEmpty(TAG_VILLAGER_2);
        if (v.isEmpty()) return null;
        EntityNbtHelper.sanitizeCapturedEntityTag(v);
        return v;
    }

    public static void setVillager2(ItemStack stack, @Nullable CompoundTag villagerNbt) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (villagerNbt == null) {
                tag.remove(TAG_VILLAGER_2);
                tag.putBoolean(TAG_IS_SPAWNER, false);
                tag.remove(TAG_SPAWNER_TIMER);
                tag.remove(TAG_SPAWNER_FUEL_TIME);
                tag.remove(TAG_SPAWNER_MAX_FUEL_TIME);
            } else {
                CompoundTag copy = villagerNbt.copy();
                EntityNbtHelper.sanitizeCapturedEntityTag(copy);
                tag.put(TAG_VILLAGER_2, copy);
                tag.putBoolean(TAG_IS_SPAWNER, true);
                tag.putString(TAG_JOB_BLOCK, "");
            }
        });
        updateCustomModelData(stack);
    }

    public static boolean isCompletelyEmptyStandardCrate(ItemStack stack) {
        return !isGolemMode(stack) && !isSpawner(stack) && !hasVillager(stack) && !hasJobBlock(stack);
    }

    public static boolean captureVillager(ItemStack stack, Player player, Villager villager, InteractionHand hand) {
        if (!villager.isAlive() || villager.isRemoved() || villager.isBaby()) {
            return false;
        }
        Level level = player.level();

        if (isGolemMode(stack)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.golem_mode_only"));
            }
            return false;
        }

        if (villager.isTrading()) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.trader_busy"));
            }
            return false;
        }

        if (!hasVillager(stack)) {
            if (hasJobBlock(stack) && !EntityNbtHelper.isCompatibleWithJobBlock(villager, getJobBlockId(stack))) {
                if (!level.isClientSide()) {
                    Identifier vProf = villager.getVillagerData().profession().unwrapKey()
                            .map(ResourceKey::identifier)
                            .orElse(VillagerProfession.NONE.identifier());
                    String profName = EntityNbtHelper.formatProfessionName(vProf, "Unemployed");
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.profession_locked_mismatch", profName));
                }
                return false;
            }

            if (level.isClientSide()) {
                return true;
            }

            double vx = villager.getX();
            double vy = villager.getY();
            double vz = villager.getZ();

            CompoundTag nbt = EntityNbtHelper.captureAndDiscardVillager(villager);
            ItemStack modified = stack.copyWithCount(1);
            setVillager(modified, nbt);
            EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);

            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0f, 1.0f);
            player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_villager"));
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, vx, vy + 1.0, vz, 10, 0.3, 0.3, 0.3, 0.0);
            }
            return true;
        }

        if (!hasJobBlock(stack) && !hasVillager2(stack)) {
            if (level.isClientSide()) {
                return true;
            }

            double vx = villager.getX();
            double vy = villager.getY();
            double vz = villager.getZ();

            CompoundTag nbt = EntityNbtHelper.captureAndDiscardVillager(villager);
            ItemStack modified = stack.copyWithCount(1);
            setVillager2(modified, nbt);
            EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);

            level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.PLAYERS, 1.0f, 1.0f);
            player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_villager_spawner"));
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HEART, vx, vy + 1.0, vz, 10, 0.3, 0.3, 0.3, 0.0);
            }
            return true;
        }

        if (!level.isClientSide()) {
            if (isSpawner(stack)) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.spawner_full"));
            } else {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.crate_full"));
            }
        }
        return false;
    }

    public static boolean captureGolem(ItemStack stack, Player player, IronGolem golem, InteractionHand hand) {
        if (!golem.isAlive() || golem.isRemoved()) {
            return false;
        }
        Level level = player.level();

        if (!isGolemMode(stack)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.need_golem_crate"));
            }
            return false;
        }

        if (hasGolem(stack)) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.golem_crate_full"));
            }
            return false;
        }

        if (level.isClientSide()) {
            return true;
        }

        double gx = golem.getX();
        double gy = golem.getY();
        double gz = golem.getZ();

        CompoundTag nbt = EntityNbtHelper.captureAndDiscardGolem(golem);
        ItemStack modified = stack.copyWithCount(1);
        setGolem(modified, nbt);
        EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);

        level.playSound(null, player.blockPosition(), SoundEvents.IRON_GOLEM_REPAIR, SoundSource.PLAYERS, 1.0f, 1.0f);
        player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_golem"));
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, gx, gy + 1.0, gz, 10, 0.3, 0.3, 0.3, 0.0);
        }
        return true;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return hasVillager(stack) || hasJobBlock(stack) || isSpawner(stack) || hasGolem(stack) || isGolemMode(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        if (hasGolem(stack)) {
            return Component.translatable("item.villagercrates.golemcrate_with_golem").withStyle(ChatFormatting.AQUA);
        }
        if (isGolemMode(stack)) {
            return Component.translatable("item.villagercrates.golemcrate_empty").withStyle(ChatFormatting.GRAY);
        }
        if (isSpawner(stack)) {
            return Component.translatable("item.villagercrates.villagercrate_spawner").withStyle(ChatFormatting.GOLD);
        }
        if (hasVillager(stack)) {
            CompoundTag vTag = getVillager(stack);
            Identifier profId = EntityNbtHelper.getVillagerProfessionId(vTag);
            String profName = EntityNbtHelper.formatProfessionName(profId, "Villager");
            return Component.translatable("item.villagercrates.villagercrate_with_villager", profName).withStyle(ChatFormatting.GOLD);
        }
        if (hasJobBlock(stack)) {
            Block jobBlock = JobBlockHelper.getBlockFromId(getJobBlockId(stack));
            Component jobName = jobBlock != null ? jobBlock.getName() : Component.literal(getJobBlockId(stack));
            return Component.translatable("item.villagercrates.villagercrate_with_job", jobName).withStyle(ChatFormatting.GREEN);
        }
        return super.getName(stack);
    }

    public static void applyJobBlockToVillagerTag(String jobBlockId, CompoundTag villagerTag) {
        if (jobBlockId == null || jobBlockId.isEmpty() || villagerTag == null) return;
        if (EntityNbtHelper.isProfessionLocked(villagerTag)) {
            // Never alter a locked villager's profession or existing trade offers!
            return;
        }
        Block jobBlock = JobBlockHelper.getBlockFromId(jobBlockId);
        if (jobBlock == null) return;

        ResourceKey<VillagerProfession> newProf = JobBlockHelper.getProfessionKeyForBlock(jobBlock);
        if (newProf == null || newProf == VillagerProfession.NONE) return;

        Identifier currentProfId = EntityNbtHelper.getVillagerProfessionId(villagerTag);
        if (!currentProfId.equals(newProf.identifier())) {
            CompoundTag dataTag = villagerTag.getCompoundOrEmpty("VillagerData");
            dataTag.putString("profession", newProf.identifier().toString());
            if (!dataTag.contains("level")) {
                dataTag.putInt("level", 1);
            }
            villagerTag.put("VillagerData", dataTag);
            // Clear stale novice offers from any previous profession so fresh offers roll for newProf
            villagerTag.remove("Offers");
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        InteractionHand hand = context.getHand();

        if (player != null && player.isShiftKeyDown()) {
            if (!player.mayBuild() || !level.mayInteract(player, pos)) {
                return InteractionResult.FAIL;
            }

            // 1. Clicking an existing placed Villager Crate while sneaking with an empty Golem/Villager Crate -> extract!
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof VillagerCrateBlockEntity crateBe && !crateBe.isRemoved()) {
                // Extract Iron Golem into held empty Golem Crate
                if (crateBe.isGolemMode() && crateBe.hasGolem() && isGolemMode(stack) && !hasGolem(stack)) {
                    if (!level.isClientSide()) {
                        CompoundTag golemTag = crateBe.getGolemNbt();
                        int oreCount = crateBe.getIronOreCreated();
                        int gTimer = crateBe.getGolemTimer();
                        int gFuel = crateBe.getGolemFuelTime();
                        int gMaxFuel = crateBe.getGolemMaxFuelTime();

                        crateBe.extractGolemReset();

                        ItemStack modified = stack.copyWithCount(1);
                        setGolem(modified, golemTag);
                        setIronOreCreated(modified, oreCount);
                        setIntStat(modified, TAG_GOLEM_TIMER, gTimer);
                        setIntStat(modified, TAG_GOLEM_FUEL_TIME, gFuel);
                        setIntStat(modified, TAG_GOLEM_MAX_FUEL_TIME, gMaxFuel);
                        updateCustomModelData(modified);

                        EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);
                        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
                        level.playSound(null, pos, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 1.0f, 1.0f);
                        player.sendOverlayMessage(Component.translatable("message.villagercrates.extracted_golem"));
                    }
                    return InteractionResult.SUCCESS;
                }

                // Extract single Villager into held empty Villager Crate (leaving workstation crate in world)
                if (crateBe.hasVillager() && !crateBe.isGolemMode() && !crateBe.isSpawner() && isCompletelyEmptyStandardCrate(stack)) {
                    if (crateBe.isActivelyTrading()) {
                        if (!level.isClientSide()) {
                            player.sendOverlayMessage(Component.translatable("message.villagercrates.trader_busy"));
                        }
                        return InteractionResult.CONSUME;
                    }
                    if (!level.isClientSide()) {
                        CompoundTag villagerTag = crateBe.getVillagerNbt();
                        crateBe.setVillagerNbt(null);

                        ItemStack modified = stack.copyWithCount(1);
                        setVillager(modified, villagerTag);
                        updateCustomModelData(modified);

                        EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);
                        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
                        level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
                        player.sendOverlayMessage(Component.translatable("message.villagercrates.extracted_villager"));
                    }
                    return InteractionResult.SUCCESS;
                }

                // Otherwise (e.g., holding a populated crate while sneaking), allow normal block placement adjacent to this crate!
                return super.useOn(context);
            }

            BlockState targetState = level.getBlockState(pos);
            Block targetBlock = targetState.getBlock();
            if (targetState.getDestroySpeed(level, pos) < 0.0f) {
                return super.useOn(context);
            }

            // 2. Cobblestone collection -> activates Golem Mode!
            if (targetBlock == Blocks.COBBLESTONE || targetBlock == Blocks.MOSSY_COBBLESTONE) {
                if (isCompletelyEmptyStandardCrate(stack)) {
                    if (!level.isClientSide()) {
                        ItemStack modified = stack.copyWithCount(1);
                        setGolemMode(modified, true);
                        setHasBed(modified, false);
                        updateCustomModelData(modified);

                        level.removeBlock(pos, false);
                        EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);
                        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 1.0f, 1.0f);
                        player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_cobblestone"));
                    }
                    return InteractionResult.SUCCESS;
                }
            }

            // 3. Workstation / Job Block collection
            if (JobBlockHelper.isJobBlock(targetBlock)) {
                if (!hasJobBlock(stack) && !isSpawner(stack) && !isGolemMode(stack)) {
                    String blockId = JobBlockHelper.getBlockId(targetBlock);
                    CompoundTag existingVillager = getVillager(stack);
                    if (existingVillager != null && !EntityNbtHelper.isCompatibleWithJobBlock(existingVillager, blockId)) {
                        if (!level.isClientSide()) {
                            String profName = EntityNbtHelper.formatProfessionName(EntityNbtHelper.getVillagerProfessionId(existingVillager), "Unemployed");
                            player.sendOverlayMessage(Component.translatable("message.villagercrates.profession_locked_mismatch", profName));
                        }
                        return InteractionResult.CONSUME;
                    }

                    if (!level.isClientSide()) {
                        Block canonicalBlock = JobBlockHelper.normalizeJobBlock(targetBlock);
                        ItemStack modified = stack.copyWithCount(1);
                        setJobBlockId(modified, blockId);
                        setHasBed(modified, false);
                        updateCustomModelData(modified);

                        level.removeBlock(pos, false);
                        EntityNbtHelper.replaceSingleHeldItem(player, hand, stack, modified);
                        level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
                        player.sendOverlayMessage(
                                Component.translatable("message.villagercrates.captured_job_block", canonicalBlock.getName())
                        );
                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }

        return super.useOn(context);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag isAdvanced) {
        super.appendHoverText(stack, context, display, tooltip, isAdvanced);

        if (hasGolem(stack)) {
            tooltip.accept(Component.translatable("item.villagercrates.golemcrate_with_golem").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tooltip.accept(Component.translatable("tooltip.villagercrates.golem").withStyle(ChatFormatting.WHITE));
            int created = getIronOreCreated(stack);
            if (created > 0) {
                tooltip.accept(Component.translatable("tooltip.villagercrates.iron_ore_created", created).withStyle(ChatFormatting.GOLD));
            }
            tooltip.accept(Component.translatable("tooltip.villagercrates.golem_spawner_desc").withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC));
        } else if (isGolemMode(stack)) {
            tooltip.accept(Component.translatable("tooltip.villagercrates.golem_mode").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD));
            tooltip.accept(Component.translatable("tooltip.villagercrates.instructions").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        } else if (isSpawner(stack)) {
            tooltip.accept(Component.translatable("tooltip.villagercrates.spawner").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltip.accept(Component.translatable("tooltip.villagercrates.spawner_desc").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        } else {
            if (hasBed(stack) && !hasJobBlock(stack)) {
                tooltip.accept(Component.translatable("tooltip.villagercrates.bed").withStyle(ChatFormatting.BLUE));
            }

            if (hasJobBlock(stack)) {
                Block jobBlock = JobBlockHelper.getBlockFromId(getJobBlockId(stack));
                Component jobName = jobBlock != null ? jobBlock.getName() : Component.literal(getJobBlockId(stack));
                tooltip.accept(Component.translatable("tooltip.villagercrates.job_block", jobName).withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.accept(Component.translatable("tooltip.villagercrates.no_job_block").withStyle(ChatFormatting.DARK_GRAY));
            }

            if (hasVillager(stack)) {
                CompoundTag vTag = getVillager(stack);
                Identifier profId = EntityNbtHelper.getVillagerProfessionId(vTag);
                String profName = EntityNbtHelper.formatProfessionName(profId, "None");
                int vLevel = EntityNbtHelper.getVillagerLevel(vTag);
                tooltip.accept(Component.translatable("tooltip.villagercrates.villager", profName, vLevel).withStyle(ChatFormatting.GOLD));
            } else {
                tooltip.accept(Component.translatable("tooltip.villagercrates.no_villager").withStyle(ChatFormatting.DARK_GRAY));
            }
            tooltip.accept(Component.translatable("tooltip.villagercrates.instructions").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }
    }
}
