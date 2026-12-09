package com.villagercrates;

import com.villagercrates.block.VillagerCrateBlock;
import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import com.villagercrates.item.VillagerCrateItem;
import com.villagercrates.item.VillagerHoldingItem;
import com.villagercrates.menu.GolemSpawnerMenu;
import com.villagercrates.menu.VillagerSpawnerMenu;
import com.villagercrates.util.VillagerCrateHandbook;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;

public class VillagerCrates implements ModInitializer {
    public static final String MOD_ID = "villagercrates";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final ResourceKey<Block> BLOCK_KEY = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MOD_ID, "villagercrate_block"));
    public static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "villagercrate_block"));

    public static final VillagerCrateBlock VILLAGER_CRATE_BLOCK = new VillagerCrateBlock(
            BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS)
                    .setId(BLOCK_KEY)
                    .strength(0.5f)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE)
                    .isValidSpawn((state, getter, pos, entityType) -> false)
                    .isRedstoneConductor((state, getter, pos) -> false)
                    .isSuffocating((state, getter, pos) -> false)
    );

    public static final Item VILLAGER_CRATE_ITEM = new VillagerCrateItem(
            VILLAGER_CRATE_BLOCK,
            new Item.Properties()
                    .setId(ITEM_KEY)
                    .stacksTo(1)
    );

    public static final ResourceKey<Item> VILLAGER_HOLDING_KEY = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(MOD_ID, "villager_holding"));
    public static final Item VILLAGER_HOLDING_ITEM = new VillagerHoldingItem(
            new Item.Properties()
                    .setId(VILLAGER_HOLDING_KEY)
                    .stacksTo(1)
    );

    public static final BlockEntityType<VillagerCrateBlockEntity> VILLAGER_CRATE_BLOCK_ENTITY =
            new BlockEntityType<>(VillagerCrateBlockEntity::new, Set.of(VILLAGER_CRATE_BLOCK));

    public static final MenuType<GolemSpawnerMenu> GOLEM_SPAWNER_MENU =
            new MenuType<>(GolemSpawnerMenu::new, FeatureFlags.VANILLA_SET);

    public static final MenuType<VillagerSpawnerMenu> VILLAGER_SPAWNER_MENU =
            new MenuType<>(VillagerSpawnerMenu::new, FeatureFlags.VANILLA_SET);

    public static final CreativeModeTab TAB = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 7)
            .title(Component.translatable("itemGroup.villagercrates"))
            .icon(() -> new ItemStack(VILLAGER_CRATE_ITEM))
            .displayItems((parameters, output) -> {
                output.accept(VILLAGER_CRATE_ITEM);
                output.accept(VILLAGER_HOLDING_ITEM);
                output.accept(VillagerCrateHandbook.createHandbook());
            })
            .build();

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, BLOCK_KEY, VILLAGER_CRATE_BLOCK);
        Registry.register(BuiltInRegistries.ITEM, ITEM_KEY, VILLAGER_CRATE_ITEM);
        Registry.register(BuiltInRegistries.ITEM, VILLAGER_HOLDING_KEY, VILLAGER_HOLDING_ITEM);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, Identifier.fromNamespaceAndPath(MOD_ID, "villagercrate_block"), VILLAGER_CRATE_BLOCK_ENTITY);
        Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MOD_ID, "golem_spawner"), GOLEM_SPAWNER_MENU);
        Registry.register(BuiltInRegistries.MENU, Identifier.fromNamespaceAndPath(MOD_ID, "villager_spawner"), VILLAGER_SPAWNER_MENU);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Identifier.fromNamespaceAndPath(MOD_ID, "tab"), TAB);

        // Single authoritative entity-capture hook (MC 26.3 Player.interactOn always passes a non-null hitResult)
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (player.isSpectator()) {
                return InteractionResult.PASS;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof VillagerCrateItem) {
                if (entity instanceof Villager villager && !villager.isBaby()) {
                    return VillagerCrateItem.captureVillager(stack, player, villager, hand)
                            ? InteractionResult.SUCCESS
                            : InteractionResult.CONSUME;
                }
                if (entity instanceof IronGolem golem) {
                    return VillagerCrateItem.captureGolem(stack, player, golem, hand)
                            ? InteractionResult.SUCCESS
                            : InteractionResult.CONSUME;
                }
            }
            return InteractionResult.PASS;
        });

        // Ensure Shift+Right-Click with an empty main hand ALWAYS extracts/picks up crates even if the player holds a shield/totem in offhand
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (player.isSpectator() || hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()) {
                return InteractionResult.PASS;
            }
            if (!player.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            BlockPos pos = hitResult.getBlockPos();
            if (level.getBlockState(pos).is(VILLAGER_CRATE_BLOCK)) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof VillagerCrateBlockEntity crateBe && !crateBe.isRemoved()) {
                    return VILLAGER_CRATE_BLOCK.handleSneakEmptyMainHand(level, pos, player, crateBe);
                }
            }
            return InteractionResult.PASS;
        });

        // Open custom 2-page open-book handbook screen when right-clicking VillagerCrate: Handbook
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (VillagerCrateHandbook.isHandbook(stack)) {
                if (level.isClientSide()) {
                    VillagerCrateHandbook.openClientScreen();
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        // Give "VillagerCrate: Handbook" on first spawn, and after death only when keepInventory is false
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                VillagerCrateHandbook.onPlayerJoin(handler.getPlayer()));

        ServerPlayerEvents.AFTER_RESPAWN.register(VillagerCrateHandbook::onPlayerRespawn);
    }
}
