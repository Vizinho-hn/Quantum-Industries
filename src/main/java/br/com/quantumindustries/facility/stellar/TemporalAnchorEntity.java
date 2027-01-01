package br.com.quantumindustries.facility.stellar;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class TemporalAnchorEntity extends BlockEntity {
    public TemporalAnchorEntity(BlockPos pos, BlockState state) { super(ModBlocks.TEMPORAL_ANCHOR_ENTITY.get(), pos, state); }
}
