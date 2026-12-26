package br.com.quantumindustries.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class EmergencyScramBlock extends Block {
    public static final MapCodec<EmergencyScramBlock> CODEC = simpleCodec(EmergencyScramBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public EmergencyScramBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server)) {
            return InteractionResult.SUCCESS;
        }
        BlockState next = state.cycle(POWERED);
        boolean triggered = next.getValue(POWERED);
        server.setBlock(pos, next, Block.UPDATE_ALL);
        server.playSound(null, pos,
                triggered ? SoundEvents.BELL_BLOCK : SoundEvents.STONE_BUTTON_CLICK_OFF,
                SoundSource.BLOCKS, triggered ? 0.8f : 0.6f, triggered ? 1.5f : 0.9f);
        server.updateNeighborsAt(pos, this);
        for (Direction direction : Direction.values()) {
            server.updateNeighborsAt(pos.relative(direction), this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }
}
