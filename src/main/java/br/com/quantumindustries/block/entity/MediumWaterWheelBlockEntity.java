package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public final class MediumWaterWheelBlockEntity extends RimWaterWheelBlockEntity {
    public static final int CAPACITY = 36;
    public static final int RADIUS = 1;
    public static final double INERTIA = 14, DRY_DRAG = 1.4, WET_DRAG = 8;
    public MediumWaterWheelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MEDIUM_WATER_WHEEL_ENTITY.get(), pos, state, RADIUS, CAPACITY, INERTIA, DRY_DRAG, WET_DRAG);
    }
}
