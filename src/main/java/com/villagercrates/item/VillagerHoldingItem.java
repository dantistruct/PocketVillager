package com.villagercrates.item;

import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import com.villagercrates.util.EntityNbtHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class VillagerHoldingItem extends Item {
    public static final String TAG_VILLAGER = "VillagerData";

    public VillagerHoldingItem(Properties properties) {
        super(properties);
    }

    public static boolean hasVillager(ItemStack stack) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return !tag.getCompoundOrEmpty(TAG_VILLAGER).isEmpty();
    }

    @Nullable
    public static CompoundTag getVillager(ItemStack stack) {
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag().getCompoundOrEmpty(TAG_VILLAGER);
        return tag.isEmpty() ? null : tag;
    }

    public static CompoundTag createDefaultVillagerTag() {
        CompoundTag vTag = new CompoundTag();
        CompoundTag data = new CompoundTag();
        data.putString("profession", "minecraft:none");
        data.putString("type", "minecraft:plains");
        data.putInt("level", 1);
        vTag.put("VillagerData", data);
        vTag.putInt("Xp", 0);
        return vTag;
    }

    public static CompoundTag getOrCreateVillagerTag(ItemStack stack) {
        CompoundTag tag = getVillager(stack);
        CompoundTag result = (tag != null && !tag.isEmpty()) ? tag.copy() : createDefaultVillagerTag();
        EntityNbtHelper.sanitizeCapturedEntityTag(result);
        return result;
    }

    public static void setVillager(ItemStack stack, @Nullable CompoundTag villagerTag) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (villagerTag == null) {
                tag.remove(TAG_VILLAGER);
            } else {
                CompoundTag copy = villagerTag.copy();
                EntityNbtHelper.sanitizeCapturedEntityTag(copy);
                tag.put(TAG_VILLAGER, copy);
            }
        });
        updateCustomModelData(stack);
    }

    public static void updateCustomModelData(ItemStack stack) {
        CompoundTag vTag = getVillager(stack);
        if (vTag != null) {
            Identifier profId = EntityNbtHelper.getVillagerProfessionId(vTag);
            if (profId != null && !profId.getPath().isEmpty() && !profId.getPath().equals("none")) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("holding_" + profId.getPath()), List.of()));
                return;
            }
        }
        stack.remove(DataComponents.CUSTOM_MODEL_DATA);
    }

    private static void consumeOneVillagerItem(ItemStack stack, @Nullable Player player, InteractionHand hand, boolean hadSpecificVillager) {
        boolean keepInfiniteBlank = player != null && player.hasInfiniteMaterials() && !hadSpecificVillager;
        if (!keepInfiniteBlank) {
            stack.shrink(1);
        }
        if (player instanceof ServerPlayer sp) {
            sp.setItemInHand(hand, stack.isEmpty() ? ItemStack.EMPTY : stack);
            EntityNbtHelper.syncInventory(sp);
        }
    }

    /**
     * Attempts to deposit the held villager into the given crate.
     * Returns true if deposited OR if a specific rejection message was already sent to the player.
     */
    public static boolean tryDepositIntoCrate(ItemStack stack, Level level, BlockPos pos, @Nullable Player player, InteractionHand hand, VillagerCrateBlockEntity crateBe) {
        if (crateBe.isRemoved()) {
            return false;
        }
        if (player != null && (!player.mayBuild() || !level.mayInteract(player, pos))) {
            return false;
        }
        if (crateBe.isGolemMode() || crateBe.isSpawner()) {
            return false;
        }
        if (crateBe.isActivelyTrading()) {
            if (!level.isClientSide() && player != null) {
                player.sendOverlayMessage(Component.translatable("message.villagercrates.trader_busy"));
            }
            return true;
        }

        boolean hadSpecific = hasVillager(stack);
        CompoundTag villagerTag = getOrCreateVillagerTag(stack);

        // Case 1: Empty villager crate or empty workstation crate
        if (!crateBe.hasVillager()) {
            if (crateBe.hasJobBlock() && !EntityNbtHelper.isCompatibleWithJobBlock(villagerTag, crateBe.getJobBlockId())) {
                if (!level.isClientSide() && player != null) {
                    String profName = EntityNbtHelper.formatProfessionName(EntityNbtHelper.getVillagerProfessionId(villagerTag), "Unemployed");
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.profession_locked_mismatch", profName));
                }
                return true;
            }
            if (!level.isClientSide()) {
                crateBe.setVillagerNbt(villagerTag);
                consumeOneVillagerItem(stack, player, hand, hadSpecific);
                level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundSource.PLAYERS, 1.0f, 1.0f);
                level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.deposited_villager"));
                }
            }
            return true;
        }

        // Case 2: Crate with 1 villager and no job block -> becomes Villager Spawner Crate
        if (!crateBe.hasJobBlock() && !crateBe.hasVillager2()) {
            if (!level.isClientSide()) {
                crateBe.setVillagerNbt2(villagerTag);
                consumeOneVillagerItem(stack, player, hand, hadSpecific);
                level.playSound(null, pos, SoundEvents.VILLAGER_CELEBRATE, SoundSource.PLAYERS, 1.0f, 1.0f);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                }
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.captured_villager_spawner"));
                }
            }
            return true;
        }

        return false;
    }

    @Override
    public Component getName(ItemStack stack) {
        CompoundTag tag = getVillager(stack);
        if (tag != null) {
            Identifier profId = EntityNbtHelper.getVillagerProfessionId(tag);
            String formatted = EntityNbtHelper.formatProfessionName(profId, "");
            if (!formatted.isEmpty()) {
                return Component.literal(formatted + " Villager").withStyle(ChatFormatting.GOLD);
            }
        }
        return Component.translatable("item.villagercrates.villager_holding").withStyle(ChatFormatting.GOLD);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        CompoundTag tag = getVillager(stack);
        if (tag != null) {
            Identifier profId = EntityNbtHelper.getVillagerProfessionId(tag);
            int vLevel = EntityNbtHelper.getVillagerLevel(tag);
            String profName = EntityNbtHelper.formatProfessionName(profId, "Unemployed");
            tooltip.accept(Component.literal("Profession: " + profName + " (Level " + vLevel + ")").withStyle(ChatFormatting.YELLOW));
            CompoundTag offersTag = tag.getCompoundOrEmpty("Offers");
            int tradeCount = offersTag.getListOrEmpty("Recipes").size();
            if (tradeCount > 0) {
                tooltip.accept(Component.literal("Trades: " + tradeCount + " available").withStyle(ChatFormatting.AQUA));
            }
        }
        tooltip.accept(Component.translatable("tooltip.villagercrates.villager_holding_tip").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();

        // 1. Check if right-clicking a placed crate
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof VillagerCrateBlockEntity crateBe) {
            if (tryDepositIntoCrate(stack, level, pos, player, context.getHand(), crateBe)) {
                return InteractionResult.SUCCESS;
            }
            if (!level.isClientSide() && player != null) {
                if (crateBe.isGolemMode()) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.golem_mode_only"));
                } else if (crateBe.isSpawner()) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.spawner_full"));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.crate_full"));
                }
            }
            return InteractionResult.CONSUME;
        }

        // 2. Right-clicking ground or any other block -> spawn villager into the world!
        BlockState clickedState = level.getBlockState(pos);
        BlockPos placePos = clickedState.getCollisionShape(level, pos).isEmpty() ? pos : pos.relative(context.getClickedFace());
        if (context.getClickedFace() == Direction.DOWN && level.getBlockState(placePos.below()).getCollisionShape(level, placePos.below()).isEmpty()) {
            // Villagers are ~1.95 blocks tall; step down 1 block when clicking underside of a ceiling so head doesn't suffocate
            placePos = placePos.below();
        }

        if (player != null && (!player.mayBuild() || !level.mayInteract(player, placePos))) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide() && level instanceof ServerLevel serverLevel) {
            boolean hadSpecific = hasVillager(stack);
            CompoundTag villagerTag = getOrCreateVillagerTag(stack);
            Villager villager = new Villager(EntityTypes.VILLAGER, serverLevel);
            if (!villagerTag.isEmpty()) {
                ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, serverLevel.registryAccess(), villagerTag);
                villager.load(input);
            }
            float yaw = player != null ? Mth.wrapDegrees(player.getYRot() + 180.0f) : 0.0f;
            villager.setPos(placePos.getX() + 0.5, placePos.getY(), placePos.getZ() + 0.5);
            villager.setYRot(yaw);
            villager.setYHeadRot(yaw);
            villager.setYBodyRot(yaw);

            if (!serverLevel.noCollision(villager)) {
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.no_space_villager"));
                }
                return InteractionResult.FAIL;
            }

            if (serverLevel.addFreshEntity(villager)) {
                serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER, placePos.getX() + 0.5, placePos.getY() + 1.0, placePos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.0);
                level.playSound(null, placePos, SoundEvents.VILLAGER_YES, SoundSource.PLAYERS, 1.0f, 1.0f);
                consumeOneVillagerItem(stack, player, context.getHand(), hadSpecific);
                if (player != null) {
                    player.sendOverlayMessage(Component.translatable("message.villagercrates.placed_villager"));
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
