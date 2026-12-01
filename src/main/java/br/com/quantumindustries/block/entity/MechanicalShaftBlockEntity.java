package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.MechanicalShaftBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class MechanicalShaftBlockEntity extends RotationalBlockEntity {
    public static final double INERTIA = .6, DRAG = .10;
    public MechanicalShaftBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.MECHANICAL_SHAFT_ENTITY.get(), pos, state); }
    @Override public Direction.Axis axle() { return getBlockState().getValue(BlockStateProperties.AXIS); }
    @Override public int mechanicalPortSize(Direction face) { return MechanicalShaftBlock.PORT_SIZE; }
    @Override public double kineticInertia() { return INERTIA; }
    @Override public double kineticDrag() { return DRAG; }
    public void tick() {
        if (level instanceof ServerLevel server) {
            applyKineticSnapshot(KineticNetworkManager.snapshot(server, worldPosition));
        }
    }
}
