package com.villagercrates.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jetbrains.annotations.Nullable;

public final class EntityNbtHelper {
    private EntityNbtHelper() {}

    /**
     * Strips world-positional, UUID, riding, leash, and transient combat/sleep tags
     * so captured entities never collide on UUID, suffocate, stay stuck sleeping, or duplicate passengers.
     */
    public static void sanitizeCapturedEntityTag(CompoundTag tag) {
        if (tag == null) return;
        tag.remove("UUID");
        tag.remove("Pos");
        tag.remove("Motion");
        tag.remove("Rotation");
        tag.remove("FallDistance");
        tag.remove("Fire");
        tag.remove("PortalCooldown");
        tag.remove("Passengers");
        tag.remove("leash");
        tag.remove("Leash");
        tag.remove("SleepingX");
        tag.remove("SleepingY");
        tag.remove("SleepingZ");
        tag.remove("HurtTime");
        tag.remove("HurtByTimestamp");
        tag.remove("DeathTime");
    }

    /**
     * Safely prepares a live Villager for capture (wakes from bed, drops lead, dismounts,
     * clears transient special price diffs) and serializes sanitized NBT.
     */
    public static CompoundTag captureAndDiscardVillager(Villager villager) {
        if (villager.isSleeping()) {
            villager.stopSleeping();
        }
        if (villager.isLeashed()) {
            villager.dropLeash();
        }
        if (villager.isPassenger()) {
            villager.stopRiding();
        }
        if (!villager.getPassengers().isEmpty()) {
            villager.ejectPassengers();
        }
        for (MerchantOffer offer : villager.getOffers()) {
            offer.resetSpecialPriceDiff();
        }

        TagValueOutput out = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING,
                villager.level().registryAccess()
        );
        villager.saveWithoutId(out);
        CompoundTag nbt = out.buildResult();
        sanitizeCapturedEntityTag(nbt);
        villager.discard();
        return nbt;
    }

    /**
     * Safely prepares a live IronGolem for capture (drops lead, dismounts) and serializes sanitized NBT.
     */
    public static CompoundTag captureAndDiscardGolem(IronGolem golem) {
        prepareMobForCapture(golem);
        TagValueOutput out = TagValueOutput.createWithContext(
                ProblemReporter.DISCARDING,
                golem.level().registryAccess()
        );
        golem.saveWithoutId(out);
        CompoundTag nbt = out.buildResult();
        sanitizeCapturedEntityTag(nbt);
        golem.discard();
        return nbt;
    }

    private static void prepareMobForCapture(Mob mob) {
        if (mob.isLeashed()) {
            mob.dropLeash();
        }
        if (mob.isPassenger()) {
            mob.stopRiding();
        }
        if (!mob.getPassengers().isEmpty()) {
            mob.ejectPassengers();
        }
    }

    public static Identifier getVillagerProfessionId(@Nullable CompoundTag villagerTag) {
        if (villagerTag == null || villagerTag.isEmpty()) {
            return VillagerProfession.NONE.identifier();
        }
        CompoundTag data = villagerTag.getCompoundOrEmpty("VillagerData");
        String raw = data.getStringOr("profession", "");
        if (raw.isEmpty()) {
            return VillagerProfession.NONE.identifier();
        }
        Identifier parsed = Identifier.tryParse(raw);
        return parsed != null ? parsed : VillagerProfession.NONE.identifier();
    }

    public static int getVillagerLevel(@Nullable CompoundTag villagerTag) {
        if (villagerTag == null || villagerTag.isEmpty()) {
            return 1;
        }
        CompoundTag data = villagerTag.getCompoundOrEmpty("VillagerData");
        return Math.max(1, data.getIntOr("level", 1));
    }

    public static int getVillagerXp(@Nullable CompoundTag villagerTag) {
        if (villagerTag == null || villagerTag.isEmpty()) {
            return 0;
        }
        return Math.max(0, villagerTag.getIntOr("Xp", 0));
    }

    /**
     * In vanilla Minecraft, a villager's profession is permanently locked once they have XP > 0 or Level > 1.
     */
    public static boolean isProfessionLocked(@Nullable CompoundTag villagerTag) {
        if (villagerTag == null || villagerTag.isEmpty()) {
            return false;
        }
        Identifier profId = getVillagerProfessionId(villagerTag);
        if (profId.equals(VillagerProfession.NONE.identifier())) {
            return false;
        }
        return getVillagerXp(villagerTag) > 0 || getVillagerLevel(villagerTag) > 1;
    }

    public static boolean isProfessionLocked(Villager villager) {
        Identifier profId = villager.getVillagerData().profession().unwrapKey()
                .map(ResourceKey::identifier)
                .orElse(VillagerProfession.NONE.identifier());
        if (profId.equals(VillagerProfession.NONE.identifier())) {
            return false;
        }
        return villager.getVillagerXp() > 0 || villager.getVillagerData().level() > 1;
    }

    /**
     * Checks whether a villager can be paired with a given job block without violating profession lock.
     */
    public static boolean isCompatibleWithJobBlock(@Nullable CompoundTag villagerTag, @Nullable String jobBlockId) {
        if (villagerTag == null || villagerTag.isEmpty() || jobBlockId == null || jobBlockId.isEmpty()) {
            return true;
        }
        if (!isProfessionLocked(villagerTag)) {
            return true;
        }
        Block jobBlock = JobBlockHelper.getBlockFromId(jobBlockId);
        if (jobBlock == null) {
            return true;
        }
        ResourceKey<VillagerProfession> blockProf = JobBlockHelper.getProfessionKeyForBlock(jobBlock);
        if (blockProf == null || blockProf == VillagerProfession.NONE) {
            return true;
        }
        Identifier villagerProf = getVillagerProfessionId(villagerTag);
        return villagerProf.equals(blockProf.identifier());
    }

    public static boolean isCompatibleWithJobBlock(Villager villager, @Nullable String jobBlockId) {
        if (jobBlockId == null || jobBlockId.isEmpty() || !isProfessionLocked(villager)) {
            return true;
        }
        Block jobBlock = JobBlockHelper.getBlockFromId(jobBlockId);
        if (jobBlock == null) {
            return true;
        }
        ResourceKey<VillagerProfession> blockProf = JobBlockHelper.getProfessionKeyForBlock(jobBlock);
        if (blockProf == null || blockProf == VillagerProfession.NONE) {
            return true;
        }
        Identifier villagerProf = villager.getVillagerData().profession().unwrapKey()
                .map(ResourceKey::identifier)
                .orElse(VillagerProfession.NONE.identifier());
        return villagerProf.equals(blockProf.identifier());
    }

    public static String formatProfessionName(@Nullable Identifier profId, String unemployedFallback) {
        if (profId == null || profId.equals(VillagerProfession.NONE.identifier()) || profId.getPath().isEmpty() || profId.getPath().equals("none")) {
            return unemployedFallback;
        }
        String[] parts = profId.getPath().split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) {
                sb.append(part.substring(1));
            }
        }
        return sb.isEmpty() ? unemployedFallback : sb.toString();
    }

    /**
     * Safely applies a single-item transformation to a held stack without duplicating across stacked items (count > 1).
     */
    public static void replaceSingleHeldItem(Player player, InteractionHand hand, ItemStack heldStack, ItemStack transformedSingle) {
        transformedSingle.setCount(1);
        if (heldStack.getCount() <= 1) {
            player.setItemInHand(hand, transformedSingle);
        } else {
            heldStack.shrink(1);
            player.setItemInHand(hand, heldStack);
            if (!player.getInventory().add(transformedSingle)) {
                Containers.dropItemStack(player.level(), player.getX(), player.getY(), player.getZ(), transformedSingle);
            }
        }
        syncInventory(player);
    }

    public static void syncInventory(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.containerMenu.broadcastChanges();
            sp.inventoryMenu.broadcastChanges();
        }
    }
}
