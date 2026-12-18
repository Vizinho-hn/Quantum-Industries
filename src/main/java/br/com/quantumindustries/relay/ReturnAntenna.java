package br.com.quantumindustries.relay;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class ReturnAntenna extends BlockEntity {
    public ReturnAntenna(BlockPos pos, BlockState state) {
        super(ModBlocks.RETURN_ANTENNA_ENTITY.get(), pos, state);
    }
    public ReturnStation base() {
        return level != null && level.getBlockEntity(worldPosition.below()) instanceof ReturnStation station
                && station.front() == getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                ? station : null;
    }
}
