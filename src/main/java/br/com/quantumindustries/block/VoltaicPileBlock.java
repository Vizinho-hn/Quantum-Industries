package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.VoltaicPileBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.VoltaicCharge;
import br.com.quantumindustries.item.VoltaicPileItem;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class VoltaicPileBlock extends BaseEntityBlock {
    public static final IntegerProperty CHARGE_STAGE = IntegerProperty.create("charge_stage", 0, 2);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 2.5, 16), Block.box(1, 2.5, 1, 15, 16, 15));

    public VoltaicPileBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(CHARGE_STAGE, 0));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(VoltaicPileBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VoltaicPileBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.VOLTAIC_PILE_ENTITY.get(), (l, p, s, b) -> b.tick());
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, CHARGE_STAGE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite())
                .setValue(CHARGE_STAGE, VoltaicCharge.stage(VoltaicPileItem.storedEnergy(context.getItemInHand())));
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof VoltaicPileBlockEntity pile) {
            pile.setStoredEnergy(VoltaicPileItem.storedEnergy(stack));
        }
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        var drops = super.getDrops(state, builder);
        int energy = builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof VoltaicPileBlockEntity pile
                ? pile.energy() : 0;
        return drops.stream().map(stack -> stack.is(asItem()) ? VoltaicPileItem.withEnergy(energy) : stack).toList();
    }

    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return VoltaicPileItem.withEnergy(level.getBlockEntity(pos) instanceof VoltaicPileBlockEntity pile ? pile.energy() : 0);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
