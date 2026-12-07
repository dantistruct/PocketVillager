package com.villagercrates.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.villagercrates.block.VillagerCrateBlock;
import com.villagercrates.block.entity.VillagerCrateBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class VillagerCrateRenderer implements BlockEntityRenderer<VillagerCrateBlockEntity, VillagerCrateRenderState> {
    private final EntityRenderDispatcher entityRenderer;

    public VillagerCrateRenderer(BlockEntityRendererProvider.Context context) {
        this.entityRenderer = context.entityRenderer();
    }

    @Override
    public VillagerCrateRenderState createRenderState() {
        return new VillagerCrateRenderState();
    }

    @Override
    public void extractRenderState(VillagerCrateBlockEntity be, VillagerCrateRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderState.extractBase(be, state, overlay);
        Minecraft mc = Minecraft.getInstance();
        ItemModelResolver resolver = mc.getItemModelResolver();

        state.isSpawner = be.isSpawner();
        state.spawnerFull = be.isSpawner() && be.isSpawnerOutputFull();
        state.spawnerTimer = be.getSpawnerTimer();
        state.spawnerFuelTime = be.getSpawnerFuelTime();
        state.spawnerMaxFuelTime = be.getSpawnerMaxFuelTime();
        state.spawnerActiveFuelBars = com.villagercrates.util.VillagerFoodHelper.calculateActiveFuelBars(state.spawnerFuelTime, state.spawnerMaxFuelTime);
        state.isGolemMode = be.isGolemMode();
        state.hasGolem = be.hasGolem();
        state.golemFull = be.isGolemMode() && be.hasGolem() && be.isGolemOutputFull();
        state.ironOreCreated = be.getIronOreCreated();
        state.golemTimer = be.getGolemTimer();
        state.golemFuelTime = be.getGolemFuelTime();
        state.golemMaxFuelTime = be.getGolemMaxFuelTime();
        state.activeFuelBars = com.villagercrates.util.GolemFuelHelper.calculateActiveFuelBars(state.golemFuelTime, state.golemMaxFuelTime);

        BlockState blockState = be.getBlockState();
        if (blockState.hasProperty(VillagerCrateBlock.FACING)) {
            state.facing = blockState.getValue(VillagerCrateBlock.FACING);
        } else {
            state.facing = Direction.NORTH;
        }

        if (state.isGolemMode) {
            state.hasBed = false;
            state.hasJobBlock = false;
            state.hasVillager = false;
            state.isSpawner = false;
            if (state.hasGolem && mc.level != null) {
                resolver.updateForTopItem(state.miniIronOreState, new ItemStack(Items.IRON_ORE), ItemDisplayContext.FIXED, mc.level, null, 0);
                BlockPos pos = be.getBlockPos();
                double gX = pos.getX() + 0.50;
                double gY = pos.getY() + 0.05;
                double gZ = pos.getZ() + 0.50;

                Player closestPlayer = mc.level.getNearestPlayer(gX, gY + 0.3, gZ, 32.0, false);
                if (closestPlayer == null) {
                    closestPlayer = mc.player;
                }

                float yawG = 0.0f;
                float pitchG = 0.0f;
                if (closestPlayer != null) {
                    double dx = closestPlayer.getX() - gX;
                    double dy = closestPlayer.getEyeY() - (gY + 0.5);
                    double dz = closestPlayer.getZ() - gZ;
                    double distXZ = Math.sqrt(dx * dx + dz * dz);
                    yawG = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                    pitchG = (float) (-(Math.atan2(dy, distXZ) * (180.0 / Math.PI)));
                    pitchG = Math.max(-45.0f, Math.min(45.0f, pitchG));
                }

                net.minecraft.world.entity.animal.golem.IronGolem clientGolem = be.getOrCreateClientGolem(mc.level);
                if (clientGolem != null) {
                    clientGolem.setYRot(yawG);
                    clientGolem.setYBodyRot(yawG);
                    clientGolem.setYHeadRot(yawG);
                    clientGolem.yRotO = yawG;
                    clientGolem.yBodyRotO = yawG;
                    clientGolem.yHeadRotO = yawG;
                    clientGolem.setXRot(pitchG);
                    clientGolem.xRotO = pitchG;
                    try {
                        state.golemEntityState = entityRenderer.extractEntity(clientGolem, partialTick);
                        if (state.golemEntityState instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState livingState) {
                            livingState.bodyRot = yawG;
                            livingState.yRot = 0.0f;
                            livingState.xRot = pitchG;
                        }
                    } catch (Exception e) {
                        state.golemEntityState = null;
                    }
                } else {
                    state.golemEntityState = null;
                }
            } else if (mc.level != null) {
                state.golemEntityState = null;
                resolver.updateForTopItem(state.cobbleState, new ItemStack(net.minecraft.world.level.block.Blocks.COBBLESTONE), ItemDisplayContext.FIXED, mc.level, null, 0);
            }
            return;
        }

        state.hasBed = be.hasBed() && !be.hasJobBlock();
        if (state.hasBed && mc.level != null) {
            resolver.updateForTopItem(state.bedState, new ItemStack(Items.BED.red()), ItemDisplayContext.FIXED, mc.level, null, 0);
        }

        state.hasJobBlock = be.hasJobBlock() && !state.isSpawner;
        if (state.hasJobBlock && mc.level != null) {
            Block jobBlock = be.getJobBlock();
            if (jobBlock != null) {
                resolver.updateForTopItem(state.jobState, new ItemStack(jobBlock), ItemDisplayContext.FIXED, mc.level, null, 0);
            }
        }

        state.hasVillager = be.hasVillager();
        if (state.hasVillager && mc.level != null) {
            state.villagerProf = be.getClientProfession();
            state.villagerType = be.getClientType();
            state.villagerLevel = be.getClientLevel();

            // Find nearest player (or fall back to local player)
            BlockPos pos = be.getBlockPos();
            double crateCenterX = pos.getX() + 0.5;
            double crateCenterY = pos.getY() + 0.3;
            double crateCenterZ = pos.getZ() + 0.5;

            Player closestPlayer = mc.level.getNearestPlayer(crateCenterX, crateCenterY, crateCenterZ, 32.0, false);
            if (closestPlayer == null) {
                closestPlayer = mc.player;
            }

            // Determine villager 1 world position
            double v1X, v1Y, v1Z;
            if (state.isSpawner) {
                v1X = pos.getX() + 0.22;
                v1Y = pos.getY() + 0.05;
                v1Z = pos.getZ() + 0.50;
            } else if (state.hasJobBlock) {
                v1X = pos.getX() + 0.35;
                v1Y = pos.getY() + 0.05;
                v1Z = pos.getZ() + 0.35;
            } else {
                // Alone with bed on right: villager on left
                v1X = pos.getX() + 0.30;
                v1Y = pos.getY() + 0.05;
                v1Z = pos.getZ() + 0.50;
            }

            float yaw1 = 0.0f;
            float pitch1 = 0.0f;
            if (closestPlayer != null) {
                double dx = closestPlayer.getX() - v1X;
                double dy = closestPlayer.getEyeY() - (v1Y + 0.25);
                double dz = closestPlayer.getZ() - v1Z;
                double distXZ = Math.sqrt(dx * dx + dz * dz);
                yaw1 = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                pitch1 = (float) (-(Math.atan2(dy, distXZ) * (180.0 / Math.PI)));
                pitch1 = Math.max(-45.0f, Math.min(45.0f, pitch1));
            }

            net.minecraft.world.entity.npc.villager.Villager clientVillager = be.getOrCreateClientVillager(mc.level);
            if (clientVillager != null) {
                clientVillager.setYRot(yaw1);
                clientVillager.setYBodyRot(yaw1);
                clientVillager.setYHeadRot(yaw1);
                clientVillager.yRotO = yaw1;
                clientVillager.yBodyRotO = yaw1;
                clientVillager.yHeadRotO = yaw1;
                clientVillager.setXRot(pitch1);
                clientVillager.xRotO = pitch1;
                try {
                    state.villagerEntityState = entityRenderer.extractEntity(clientVillager, partialTick);
                    if (state.villagerEntityState instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState livingState) {
                        livingState.bodyRot = yaw1;
                        livingState.yRot = 0.0f;
                        livingState.xRot = pitch1;
                    }
                } catch (Exception e) {
                    state.villagerEntityState = null;
                }
            } else {
                state.villagerEntityState = null;
            }

            if (state.isSpawner && be.hasVillager2()) {
                double v2X = pos.getX() + 0.78;
                double v2Y = pos.getY() + 0.05;
                double v2Z = pos.getZ() + 0.50;

                float yaw2 = 0.0f;
                float pitch2 = 0.0f;
                if (closestPlayer != null) {
                    double dx = closestPlayer.getX() - v2X;
                    double dy = closestPlayer.getEyeY() - (v2Y + 0.25);
                    double dz = closestPlayer.getZ() - v2Z;
                    double distXZ = Math.sqrt(dx * dx + dz * dz);
                    yaw2 = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0f;
                    pitch2 = (float) (-(Math.atan2(dy, distXZ) * (180.0 / Math.PI)));
                    pitch2 = Math.max(-45.0f, Math.min(45.0f, pitch2));
                }

                net.minecraft.world.entity.npc.villager.Villager clientVillager2 = be.getOrCreateClientVillager2(mc.level);
                if (clientVillager2 != null) {
                    clientVillager2.setYRot(yaw2);
                    clientVillager2.setYBodyRot(yaw2);
                    clientVillager2.setYHeadRot(yaw2);
                    clientVillager2.yRotO = yaw2;
                    clientVillager2.yBodyRotO = yaw2;
                    clientVillager2.yHeadRotO = yaw2;
                    clientVillager2.setXRot(pitch2);
                    clientVillager2.xRotO = pitch2;
                    try {
                        state.villagerEntityState2 = entityRenderer.extractEntity(clientVillager2, partialTick);
                        if (state.villagerEntityState2 instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState livingState2) {
                            livingState2.bodyRot = yaw2;
                            livingState2.yRot = 0.0f;
                            livingState2.xRot = pitch2;
                        }
                    } catch (Exception e) {
                        state.villagerEntityState2 = null;
                    }
                } else {
                    state.villagerEntityState2 = null;
                }
            } else {
                state.villagerEntityState2 = null;
            }
        } else {
            state.villagerEntityState = null;
            state.villagerEntityState2 = null;
        }
    }

    @Override
    public void submit(VillagerCrateRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        if (state.isGolemMode) {
            if (state.hasGolem) {
                if (state.golemEntityState != null) {
                    poseStack.pushPose();
                    poseStack.translate(0.50f, 0.05f, 0.50f);
                    poseStack.rotateDegrees(com.mojang.math.Axis.YP, -state.facing.toYRot());
                    poseStack.translate(0.0f, 0.0f, -0.04f);
                    poseStack.rotateDegrees(com.mojang.math.Axis.YP, state.facing.toYRot());
                    poseStack.scale(0.22f, 0.22f, 0.22f);
                    entityRenderer.submit(state.golemEntityState, cameraRenderState, 0, 0, 0, poseStack, submitNodeCollector);
                    poseStack.popPose();
                }
                renderGolemGauges(state, poseStack, submitNodeCollector);
                if (state.golemFull) {
                    renderSpawnerFullSymbol(state, poseStack, submitNodeCollector);
                }
            } else {
                poseStack.pushPose();
                poseStack.translate(0.50f, 0.25f, 0.50f);
                poseStack.scale(0.42f, 0.42f, 0.42f);
                state.cobbleState.submit(poseStack, submitNodeCollector, state.lightCoords, 0, 0);
                poseStack.popPose();
            }
            return;
        }

        if (state.isSpawner) {
            // Spawner mode: Flat bed in the center, flanked by Villager 1 on the left and Villager 2 on the right
            if (state.hasBed) {
                poseStack.pushPose();
                poseStack.translate(0.50f, 0.08f, 0.50f);
                poseStack.rotateDegrees(com.mojang.math.Axis.XP, 90.0f);
                poseStack.scale(0.38f, 0.38f, 0.38f);
                state.bedState.submit(poseStack, submitNodeCollector, state.lightCoords, 0, 0);
                poseStack.popPose();
            }

            if (state.villagerEntityState != null) {
                poseStack.pushPose();
                poseStack.translate(0.22f, 0.05f, 0.50f);
                poseStack.scale(0.30f, 0.30f, 0.30f);
                entityRenderer.submit(state.villagerEntityState, cameraRenderState, 0, 0, 0, poseStack, submitNodeCollector);
                poseStack.popPose();
            }

            if (state.villagerEntityState2 != null) {
                poseStack.pushPose();
                poseStack.translate(0.78f, 0.05f, 0.50f);
                poseStack.scale(0.30f, 0.30f, 0.30f);
                entityRenderer.submit(state.villagerEntityState2, cameraRenderState, 0, 0, 0, poseStack, submitNodeCollector);
                poseStack.popPose();
            }

            if (state.spawnerFull) {
                renderSpawnerFullSymbol(state, poseStack, submitNodeCollector);
            }
        } else {
            // Standard crate mode
            if (state.hasBed && !state.hasJobBlock) {
                poseStack.pushPose();
                if (state.hasVillager) {
                    // 1 Villager alone: Bed on the right, flat
                    poseStack.translate(0.68f, 0.08f, 0.50f);
                    poseStack.rotateDegrees(com.mojang.math.Axis.XP, 90.0f);
                    poseStack.scale(0.38f, 0.38f, 0.38f);
                } else {
                    // Empty crate: Bed in the center, flat
                    poseStack.translate(0.50f, 0.08f, 0.50f);
                    poseStack.rotateDegrees(com.mojang.math.Axis.XP, 90.0f);
                    poseStack.scale(0.45f, 0.45f, 0.45f);
                }
                state.bedState.submit(poseStack, submitNodeCollector, state.lightCoords, 0, 0);
                poseStack.popPose();
            }

            if (state.hasJobBlock) {
                poseStack.pushPose();
                if (state.hasVillager) {
                    poseStack.translate(0.70f, 0.20f, 0.70f);
                    poseStack.scale(0.35f, 0.35f, 0.35f);
                } else {
                    poseStack.translate(0.50f, 0.30f, 0.50f);
                    poseStack.scale(0.45f, 0.45f, 0.45f);
                }
                state.jobState.submit(poseStack, submitNodeCollector, state.lightCoords, 0, 0);
                poseStack.popPose();
            }

            if (state.hasVillager && state.villagerEntityState != null) {
                poseStack.pushPose();
                if (state.hasJobBlock) {
                    poseStack.translate(0.35f, 0.05f, 0.35f);
                    poseStack.scale(0.35f, 0.35f, 0.35f);
                } else {
                    // 1 Villager alone: Villager on the left
                    poseStack.translate(0.30f, 0.05f, 0.50f);
                    poseStack.scale(0.32f, 0.32f, 0.32f);
                }
                entityRenderer.submit(state.villagerEntityState, cameraRenderState, 0, 0, 0, poseStack, submitNodeCollector);
                poseStack.popPose();
            }
        }
    }

    private void renderGolemGauges(VillagerCrateRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;

        poseStack.pushPose();
        // Position at block center and orient so +Z is the block's front face
        poseStack.translate(0.5f, 0.5f, 0.5f);
        poseStack.rotateDegrees(com.mojang.math.Axis.YP, -state.facing.toYRot());

        float gaugeZ = 0.485f;
        float uiScale = 0.0075f;

        // =========================================================================
        // 1. LEFT GAUGE (-X = -0.32f): Burn Animation, Countdown Timer, & 10-Bar Fuel Counter
        // =========================================================================
        float fuelX = -0.32f;
        boolean isBurning = state.golemFuelTime > 0 && !state.golemFull;

        // --- LEFT SECTION A: Burn Animation at the top ---
        poseStack.pushPose();
        poseStack.translate(fuelX, 0.31f, gaugeZ);
        poseStack.scale(uiScale, -uiScale, uiScale);

        if (isBurning) {
            long now = System.currentTimeMillis();
            float sway = (float) Math.sin(now / 90.0) * 1.2f;
            float flicker = (float) ((now / 110L) % 3L);

            // Outer crimson/orange flame tongue
            submitNodeCollector.submitTextBackground(poseStack, -5.0f + sway * 0.4f, 1.0f + flicker, 5.0f + sway * 0.4f, 12.0f, 0xEEFF3B00, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            submitNodeCollector.submitTextBackground(poseStack, -3.5f + sway * 0.7f, -2.0f + flicker, 3.5f + sway * 0.7f, 10.0f, 0xFFFF6A00, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            // Mid golden flame
            submitNodeCollector.submitTextBackground(poseStack, -3.0f + sway * 0.5f, 3.0f + flicker * 0.6f, 3.0f + sway * 0.5f, 11.5f, 0xFFFFAA00, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            // Bright yellow-white core
            submitNodeCollector.submitTextBackground(poseStack, -1.8f, 6.0f, 1.8f, 11.5f, 0xFFFFF066, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        } else {
            // Unlit dark ember icon when out of fuel
            submitNodeCollector.submitTextBackground(poseStack, -4.0f, 6.0f, 4.0f, 12.0f, 0xDD2B1111, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            submitNodeCollector.submitTextBackground(poseStack, -2.5f, 3.0f, 2.5f, 8.0f, 0xDD3D1515, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        }
        poseStack.popPose();

        // --- LEFT SECTION B: 3-Minute Countdown Timer Badge ---
        poseStack.pushPose();
        poseStack.translate(fuelX, 0.16f, gaugeZ);
        poseStack.scale(uiScale * 0.85f, -uiScale * 0.85f, uiScale * 0.85f);

        int remTicks = Math.max(0, VillagerCrateBlockEntity.SPAWNER_INTERVAL_TICKS_GOLEM - state.golemTimer);
        int remSec = (int) Math.ceil(remTicks / 20.0);
        String timerStr = String.format("%d:%02d", remSec / 60, remSec % 60);
        int timerWidth = mc.font.width(timerStr);
        float tHalfW = timerWidth / 2.0f;
        float padX = 2.5f;
        float padY = 2.0f;

        submitNodeCollector.submitTextBackground(poseStack, -tHalfW - padX, -padY, tHalfW + padX, 8.0f + padY, 0xDD12151B, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -tHalfW - padX - 1, -padY - 1, tHalfW + padX + 1, -padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -tHalfW - padX - 1, 8.0f + padY, tHalfW + padX + 1, 8.0f + padY + 1, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -tHalfW - padX - 1, -padY, -tHalfW - padX, 8.0f + padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, tHalfW + padX, -padY, tHalfW + padX + 1, 8.0f + padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        int timerColor = isBurning ? 0xFFFF9F43 : 0xFFCC4444;
        FormattedCharSequence timerSeq = Component.literal(timerStr).getVisualOrderText();
        submitNodeCollector.submitText(poseStack, -tHalfW, 0.0f, timerSeq, true, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, timerColor, 0, 0);
        poseStack.popPose();

        // --- LEFT SECTION C: 10-Bar Sectioned Fuel Counter ---
        poseStack.pushPose();
        poseStack.translate(fuelX, 0.06f, gaugeZ);
        poseStack.scale(uiScale, -uiScale, uiScale);

        float meterW = 7.0f;
        float meterH = 48.0f;

        // Dark meter background
        submitNodeCollector.submitTextBackground(poseStack, -meterW, 0.0f, meterW, meterH, 0xEE101217, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        // Outer bezel / frame
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, -1.0f, meterW + 1, 0.0f, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, meterH, meterW + 1, meterH + 1, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, 0.0f, -meterW, meterH, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, meterW, 0.0f, meterW + 1, meterH, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        // 10 horizontal bars stacked from bottom (bar 0 = 0-10%) to top (bar 9 = 90-100%)
        // Each bar is 3.4 units tall with a 1.0 unit gap (10 * 3.4 + 9 * 1.0 = 43.0 inside 48.0 height)
        for (int b = 0; b < 10; b++) {
            int rowFromTop = 9 - b;
            float barTop = 2.5f + rowFromTop * 4.4f;
            float barBottom = barTop + 3.4f;

            // Active bar = bright vibrant red; spent 10% bar = very deep dark red
            int barColor = (b < state.activeFuelBars) ? 0xFFFF2222 : 0xFF3B0707;
            submitNodeCollector.submitTextBackground(poseStack, -5.0f, barTop, 5.0f, barBottom, barColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        }

        // "FUEL" indicator label at the base of the meter
        poseStack.pushPose();
        poseStack.translate(0.0f, 50.0f, 0.0f);
        poseStack.scale(0.65f, 0.65f, 0.65f);
        String fuelLabel = "FUEL";
        int fLblW = mc.font.width(fuelLabel);
        FormattedCharSequence fLblSeq = Component.literal(fuelLabel).getVisualOrderText();
        submitNodeCollector.submitText(poseStack, -fLblW / 2.0f, 0.0f, fLblSeq, false, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, 0xFFFF6B6B, 0, 0);
        poseStack.popPose();

        poseStack.popPose();

        // =========================================================================
        // 2. RIGHT GAUGE (+X = +0.32f): Miniature Iron Ore, Count Badge, & Ore Meter
        // =========================================================================
        float gaugeX = 0.32f;

        // --- RIGHT SECTION A: Miniature 3D Iron Ore block at the top ---
        poseStack.pushPose();
        poseStack.translate(gaugeX, 0.28f, 0.44f);
        poseStack.scale(0.12f, 0.12f, 0.12f);
        poseStack.rotateDegrees(com.mojang.math.Axis.YP, 25.0f);
        poseStack.rotateDegrees(com.mojang.math.Axis.XP, 15.0f);
        state.miniIronOreState.submit(poseStack, submitNodeCollector, 0xF000F0, 0, 0);
        poseStack.popPose();

        // --- RIGHT SECTION B: Number of Iron Ore Created Badge ---
        poseStack.pushPose();
        poseStack.translate(gaugeX, 0.16f, gaugeZ);
        poseStack.scale(uiScale, -uiScale, uiScale);

        String countStr = String.valueOf(state.ironOreCreated);
        int textWidth = mc.font.width(countStr);
        float halfW = textWidth / 2.0f;

        // Dark badge background
        submitNodeCollector.submitTextBackground(poseStack, -halfW - padX, -padY, halfW + padX, 8.0f + padY, 0xDD12151B, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        // Outer border for badge
        submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1, -padY - 1, halfW + padX + 1, -padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1, 8.0f + padY, halfW + padX + 1, 8.0f + padY + 1, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1, -padY, -halfW - padX, 8.0f + padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, halfW + padX, -padY, halfW + padX + 1, 8.0f + padY, 0xFF5A6678, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        // Digits: glowing amber/gold when > 0, sleek silver when 0
        int digitColor = state.ironOreCreated > 0 ? 0xFFFFD166 : 0xFFA0AAB5;
        FormattedCharSequence countSeq = Component.literal(countStr).getVisualOrderText();
        submitNodeCollector.submitText(poseStack, -halfW, 0.0f, countSeq, true, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, digitColor, 0, 0);
        poseStack.popPose();

        // --- RIGHT SECTION C: Vertical Fill Level Gauge ---
        poseStack.pushPose();
        poseStack.translate(gaugeX, 0.06f, gaugeZ);
        poseStack.scale(uiScale, -uiScale, uiScale);

        // Dark meter background
        submitNodeCollector.submitTextBackground(poseStack, -meterW, 0.0f, meterW, meterH, 0xEE101217, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        // Outer bezel / frame
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, -1.0f, meterW + 1, 0.0f, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, meterH, meterW + 1, meterH + 1, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, -meterW - 1, 0.0f, -meterW, meterH, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        submitNodeCollector.submitTextBackground(poseStack, meterW, 0.0f, meterW + 1, meterH, 0xFF4A5568, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

        // Fill ratio calculation (cycles every 64-item stack, full bar on multiple of 64)
        int inCurrentStack = state.ironOreCreated % 64;
        float fillRatio;
        if (state.ironOreCreated > 0 && inCurrentStack == 0) {
            fillRatio = 1.0f;
        } else {
            fillRatio = inCurrentStack / 64.0f;
        }
        fillRatio = Math.max(0.0f, Math.min(1.0f, fillRatio));

        // Fill rises from bottom (Y = 46) towards top (Y = 2)
        float innerH = 44.0f;
        float fillH = fillRatio * innerH;
        float fillTop = 46.0f - fillH;

        if (fillH > 0.5f) {
            int fillColor;
            if (fillRatio >= 1.0f) {
                fillColor = 0xFF55FF55; // Vibrant green on complete stack
            } else if (fillRatio >= 0.75f) {
                fillColor = 0xFF55FFFF; // Diamond cyan
            } else if (fillRatio >= 0.50f) {
                fillColor = 0xFF70C5D8; // Light iron-cyan
            } else {
                fillColor = 0xFFD8AF93; // Warm iron ore
            }
            submitNodeCollector.submitTextBackground(poseStack, -5.0f, fillTop, 5.0f, 46.0f, fillColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
        }

        // Tick marks at 25%, 50%, 75%
        submitNodeCollector.submitTextBackground(poseStack, -5.0f, 13.0f, 5.0f, 14.0f, 0x88FFFFFF, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0); // 75%
        submitNodeCollector.submitTextBackground(poseStack, -6.0f, 24.0f, 6.0f, 25.0f, 0xAAFFFFFF, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0); // 50%
        submitNodeCollector.submitTextBackground(poseStack, -5.0f, 35.0f, 5.0f, 36.0f, 0x88FFFFFF, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0); // 25%

        // "ORE" indicator label at the base of the meter
        poseStack.pushPose();
        poseStack.translate(0.0f, 50.0f, 0.0f);
        poseStack.scale(0.7f, 0.7f, 0.7f);
        String label = "ORE";
        int lblW = mc.font.width(label);
        FormattedCharSequence lblSeq = Component.literal(label).getVisualOrderText();
        submitNodeCollector.submitText(poseStack, -lblW / 2.0f, 0.0f, lblSeq, false, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, 0xFF8FA0B2, 0, 0);
        poseStack.popPose();

        poseStack.popPose();

        poseStack.popPose();
    }

    private void renderSpawnerFullSymbol(VillagerCrateRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.font == null) return;

        long now = System.currentTimeMillis();
        boolean pulseBright = ((now / 450L) % 2L) == 0L;
        int borderColor = pulseBright ? 0xFFFF3333 : 0xFFAA1111;
        int bgColor = 0xEE240606;
        int textColor = pulseBright ? 0xFFFF5555 : 0xFFFFAA00;

        String fullStr = "⚠ FULL";
        int textWidth = mc.font.width(fullStr);
        float halfW = textWidth / 2.0f;
        float padX = 4.0f;
        float padY = 2.5f;
        float uiScale = 0.0105f;
        float faceZ = 0.486f;

        // Render the FULL symbol badge on all 4 horizontal faces of the block asset
        for (int face = 0; face < 4; face++) {
            poseStack.pushPose();
            poseStack.translate(0.5f, 0.5f, 0.5f);
            poseStack.rotateDegrees(com.mojang.math.Axis.YP, face * 90.0f);
            poseStack.translate(0.0f, 0.25f, faceZ);
            poseStack.scale(uiScale, -uiScale, uiScale);

            // Dark crimson badge background
            submitNodeCollector.submitTextBackground(poseStack, -halfW - padX, -padY, halfW + padX, 8.0f + padY, bgColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            // Pulsing warning border
            submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1.0f, -padY - 1.0f, halfW + padX + 1.0f, -padY, borderColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1.0f, 8.0f + padY, halfW + padX + 1.0f, 8.0f + padY + 1.0f, borderColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            submitNodeCollector.submitTextBackground(poseStack, -halfW - padX - 1.0f, -padY, -halfW - padX, 8.0f + padY, borderColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);
            submitNodeCollector.submitTextBackground(poseStack, halfW + padX, -padY, halfW + padX + 1.0f, 8.0f + padY, borderColor, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0);

            FormattedCharSequence seq = Component.literal(fullStr).getVisualOrderText();
            submitNodeCollector.submitText(poseStack, -halfW, 0.0f, seq, true, Font.DisplayMode.POLYGON_OFFSET, 0xF000F0, textColor, 0, 0);

            poseStack.popPose();
        }
    }
}
