package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.PressurizedGasTankBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PressurizedGasTankBlock extends BaseEntityBlock {
    public static final MapCodec<PressurizedGasTankBlock> CODEC = simpleCodec(PressurizedGasTankBlock::new);

    public PressurizedGasTankBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PressurizedGasTankBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PressurizedGasTankBlockEntity(pos, state);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof PressurizedGasTankBlockEntity tank ? tank.comparator() : 0;
    }
}
