package com.villagercrates.util;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.HashMap;
import java.util.Map;

public final class JobBlockHelper {
    private static final Map<Block, Identifier> BLOCK_TO_PROFESSION = new HashMap<>();
    private static final Map<Identifier, Block> PROFESSION_TO_BLOCK = new HashMap<>();

    static {
        register(Blocks.FLETCHING_TABLE, VillagerProfession.FLETCHER.identifier());
        register(Blocks.LECTERN, VillagerProfession.LIBRARIAN.identifier());
        register(Blocks.COMPOSTER, VillagerProfession.FARMER.identifier());
        register(Blocks.BLAST_FURNACE, VillagerProfession.ARMORER.identifier());
        register(Blocks.SMOKER, VillagerProfession.BUTCHER.identifier());
        register(Blocks.CARTOGRAPHY_TABLE, VillagerProfession.CARTOGRAPHER.identifier());
        register(Blocks.BREWING_STAND, VillagerProfession.CLERIC.identifier());
        register(Blocks.CAULDRON, VillagerProfession.LEATHERWORKER.identifier());
        register(Blocks.LOOM, VillagerProfession.SHEPHERD.identifier());
        register(Blocks.STONECUTTER, VillagerProfession.MASON.identifier());
        register(Blocks.SMITHING_TABLE, VillagerProfession.TOOLSMITH.identifier());
        register(Blocks.GRINDSTONE, VillagerProfession.WEAPONSMITH.identifier());
        register(Blocks.BARREL, VillagerProfession.FISHERMAN.identifier());
    }

    private JobBlockHelper() {}

    private static void register(Block block, Identifier professionId) {
        if (professionId != null) {
            BLOCK_TO_PROFESSION.put(block, professionId);
            PROFESSION_TO_BLOCK.put(professionId, block);
        }
    }

    /**
     * Normalizes stateful/non-item job blocks (like Water/Lava/Powder Snow Cauldrons) to their canonical block item.
     */
    public static Block normalizeJobBlock(Block block) {
        if (block instanceof AbstractCauldronBlock) {
            return Blocks.CAULDRON;
        }
        return block;
    }

    public static boolean isJobBlock(Block block) {
        if (block == null) return false;
        Block normalized = normalizeJobBlock(block);
        if (BLOCK_TO_PROFESSION.containsKey(normalized)) return true;
        return getProfessionKeyForBlock(normalized) != VillagerProfession.NONE;
    }

    public static Identifier getProfessionIdForBlock(Block block) {
        ResourceKey<VillagerProfession> key = getProfessionKeyForBlock(block);
        return key != null ? key.identifier() : null;
    }

    public static ResourceKey<VillagerProfession> getProfessionKeyForBlock(Block block) {
        if (block == null) return VillagerProfession.NONE;
        Block normalized = normalizeJobBlock(block);
        Identifier id = BLOCK_TO_PROFESSION.get(normalized);
        if (id != null) {
            return ResourceKey.create(Registries.VILLAGER_PROFESSION, id);
        }

        // Dynamic fallback for modded professions and POI types
        try {
            var defaultState = normalized.defaultBlockState();
            for (var poiHolder : BuiltInRegistries.POINT_OF_INTEREST_TYPE.listElements().toList()) {
                if (poiHolder.value().is(defaultState)) {
                    for (var profHolder : BuiltInRegistries.VILLAGER_PROFESSION.listElements().toList()) {
                        if (profHolder.value().acquirableJobSite().test(poiHolder)) {
                            return profHolder.key();
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        return VillagerProfession.NONE;
    }

    public static Block getBlockForProfession(Identifier professionId) {
        return PROFESSION_TO_BLOCK.get(professionId);
    }

    public static Block getBlockFromId(String id) {
        if (id == null || id.isEmpty()) return null;
        Identifier rl = Identifier.tryParse(id);
        if (rl == null) return null;
        Block block = BuiltInRegistries.BLOCK.get(rl).map(Holder::value).orElse(null);
        return normalizeJobBlock(block);
    }

    public static String getBlockId(Block block) {
        if (block == null) return "";
        Block normalized = normalizeJobBlock(block);
        Identifier id = BuiltInRegistries.BLOCK.getKey(normalized);
        return id != null ? id.toString() : "";
    }
}
