package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Holds no data. It only lets the client draw the moving fan. */
public final class CryoHeatExchanger extends BlockEntity {
    public CryoHeatExchanger(BlockPos pos, BlockState state) { super(ModBlocks.CRYO_HEAT_EXCHANGER_ENTITY.get(), pos, state); }
}
