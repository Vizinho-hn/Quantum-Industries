package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.CombustionGeneratorMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;

public final class CombustionGeneratorBlock extends BaseEntityBlock {
    public CombustionGeneratorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.LIT, false));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(CombustionGeneratorBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof CombustionGeneratorBlockEntity generator) {
            generator.bind(player);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CombustionGeneratorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(),
                (world, pos, current, generator) -> generator.tick());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(BlockStateProperties.LIT)) return;
        Direction face = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (random.nextInt(4) == 0) {
            // Chimney exhaust smoke from the top-left exhaust stack
            Direction left = face.getCounterClockWise();
            double cx = pos.getX() + 0.5 + left.getStepX() * 0.24 - face.getStepX() * 0.08;
            double cz = pos.getZ() + 0.5 + left.getStepZ() * 0.24 - face.getStepZ() * 0.08;
            level.addParticle(ParticleTypes.SMOKE, cx, pos.getY() + 1.04, cz, 0.0, 0.025, 0.0);
        }
        if (random.nextInt(5) == 0) {
            // Ember flame glow from the front-left firebox grate
            Direction left = face.getCounterClockWise();
            double fx = pos.getX() + 0.5 + face.getStepX() * 0.52 + left.getStepX() * 0.16;
            double fz = pos.getZ() + 0.5 + face.getStepZ() * 0.52 + left.getStepZ() * 0.16;
            level.addParticle(ParticleTypes.FLAME, fx, pos.getY() + 0.34 + random.nextDouble() * 0.12, fz, 0.0, 0.008, 0.0);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.LAVA_BUCKET)) {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof CombustionGeneratorBlockEntity generator && generator.bind(serverPlayer)) {
                if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, hit.getDirection(), null)) {
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof CombustionGeneratorBlockEntity generator) {
            generator.bind(serverPlayer);
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (id, inventory, owner) -> new CombustionGeneratorMenu(id, inventory, pos),
                    Component.translatable(CombustionGeneratorBlockEntity.TITLE_KEY)), pos);
        }
        return InteractionResult.SUCCESS;
    }
}
