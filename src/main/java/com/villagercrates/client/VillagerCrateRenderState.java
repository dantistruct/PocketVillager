package com.villagercrates.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

public class VillagerCrateRenderState extends BlockEntityRenderState {
    public boolean hasBed;
    public ItemStackRenderState bedState = new ItemStackRenderState();

    public boolean hasJobBlock;
    public ItemStackRenderState jobState = new ItemStackRenderState();

    public boolean hasVillager;
    public Identifier villagerProf;
    public Identifier villagerType;
    public int villagerLevel;
    public EntityRenderState villagerEntityState;

    public boolean isSpawner;
    public boolean spawnerFull;
    public int spawnerTimer;
    public int spawnerFuelTime;
    public int spawnerMaxFuelTime;
    public int spawnerActiveFuelBars;
    public EntityRenderState villagerEntityState2;

    public boolean isGolemMode;
    public boolean hasGolem;
    public boolean golemFull;
    public int ironOreCreated;
    public int golemTimer;
    public int golemFuelTime;
    public int golemMaxFuelTime;
    public int activeFuelBars;
    public Direction facing = Direction.NORTH;
    public ItemStackRenderState cobbleState = new ItemStackRenderState();
    public ItemStackRenderState miniIronOreState = new ItemStackRenderState();
    public EntityRenderState golemEntityState;
}
