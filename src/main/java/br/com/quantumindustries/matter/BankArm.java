package br.com.quantumindustries.matter;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** A passive arm. Power, job progress and inventory have a single owner at the center. */
public final class BankArm extends BlockEntity {
    public BankArm(BlockPos pos, BlockState state) {
        super(ModBlocks.BANK_ARM_ENTITY.get(), pos, state);
    }
    public boolean assembling() { return getBlockState().is(ModBlocks.MATTER_ASSEMBLER.get()); }
    public AtomicBank center() {
        if (level == null || isRemoved()) return null;
        Direction front = getBlockState().getValue(HORIZONTAL_FACING);
        BlockPos pos = worldPosition.relative(assembling() ? front.getClockWise() : front.getCounterClockWise());
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof AtomicBank bank && !bank.isRemoved()
                && bank.front() == front ? bank : null;
    }
}
