package br.com.quantumindustries.facility;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Insulating panel. Panels of a sealed room lose their own frame and read as one continuous plate. */
public final class CryoWallBlock extends Block {
    /** Set by the cabinet while its room is sealed. */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public CryoWallBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FORMED); }
}
