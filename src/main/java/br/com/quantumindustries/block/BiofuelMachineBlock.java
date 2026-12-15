package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public final class BiofuelMachineBlock extends BaseEntityBlock {
    public BiofuelMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(BiofuelMachineBlock::new); }

    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    public static Direction front(BlockState state) { return state.getValue(BlockStateProperties.HORIZONTAL_FACING); }
    public static Direction input(BlockState state) { return front(state).getClockWise(); }
    public static Direction output(BlockState state) { return front(state).getCounterClockWise(); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(front(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(front(state)));
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BiofuelMachineBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.BIOFUEL_MACHINE_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick());
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        boolean vat = state.is(ModBlocks.BIOMASS_VAT.get());
        boolean water = vat && hit.getDirection() == input(state) && stack.is(Items.WATER_BUCKET);
        boolean biomass = vat && BiofuelMachineBlockEntity.acceptsBiomass(stack);
        if (!water && !biomass) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (level instanceof ServerLevel server && player.mayBuild() && server.mayInteract(player, pos)
                && level.getBlockEntity(pos) instanceof BiofuelMachineBlockEntity machine) {
            if (water) FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection(), null);
            else if (player.hasInfiniteMaterials()) machine.insertBiomass(stack.copyWithCount(1));
            else machine.insertBiomass(stack);
            player.sendOverlayMessage(machine.fluidDetail());
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player.mayBuild() && server.mayInteract(player, pos)
                && level.getBlockEntity(pos) instanceof BiofuelMachineBlockEntity machine) {
            if (player.isShiftKeyDown() && !machine.generator()) {
                ItemStack taken = hit.getDirection() == Direction.UP ? machine.takeBiomass()
                        : hit.getDirection() == front(state) ? machine.takeResidue(64) : ItemStack.EMPTY;
                if (!taken.isEmpty()) player.getInventory().placeItemBackInInventory(taken);
            }
            player.sendOverlayMessage(machine.fluidDetail());
        }
        return InteractionResult.SUCCESS;
    }
}
