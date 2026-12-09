package com.villagercrates.client;

import com.villagercrates.VillagerCrates;
import com.villagercrates.util.VillagerCrateHandbook;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public class VillagerCratesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(VillagerCrates.VILLAGER_CRATE_BLOCK_ENTITY, VillagerCrateRenderer::new);
        MenuScreens.register(VillagerCrates.GOLEM_SPAWNER_MENU, GolemSpawnerScreen::new);
        MenuScreens.register(VillagerCrates.VILLAGER_SPAWNER_MENU, VillagerSpawnerScreen::new);
        TradeCooldownHud.register();
        VillagerCrateHandbook.setClientOpenHandler(() ->
                Minecraft.getInstance().gui.setScreen(new VillagerCrateHandbookScreen()));
    }
}
