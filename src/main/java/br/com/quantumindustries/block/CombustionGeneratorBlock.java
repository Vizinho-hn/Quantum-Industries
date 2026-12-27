package br.com.quantumindustries.block;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.PortedMachine;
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

public final class CombustionGeneratorBlock extends BaseEntityBlock implements PortedMachine {
    public CombustionGeneratorBlock(Properties properties) {
        super(properties);
        var closed = stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.LIT, false);
        for (var port : PORTS.values()) closed = closed.setValue(port, false);
        registerDefaultState(closed);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(CombustionGeneratorBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT);
        PORTS.values().forEach(builder::add);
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
            generator.faces().close();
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
            // Exhaust rises between the two banks of cylinders.
            double cx = pos.getX() + 0.5 - face.getStepX() * 0.22;
            double cz = pos.getZ() + 0.5 - face.getStepZ() * 0.22;
            level.addParticle(ParticleTypes.SMOKE, cx, pos.getY() + 1.01, cz, 0.0, 0.025, 0.0);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        // The wrench works on the side it touches instead of opening the panel.
        if (stack.is(ModItems.CONFIGURATION_WRENCH.get())) return InteractionResult.PASS;
        if (stack.is(Items.LAVA_BUCKET)) {
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
            if (level.getBlockEntity(pos) instanceof CombustionGeneratorBlockEntity generator && generator.bind(serverPlayer)) {
                // By hand the lava goes in from any side, even the ones closed to pipes.
                if (FluidUtil.interactWithFluidHandler(player, hand, level, pos, null, null)) {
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
