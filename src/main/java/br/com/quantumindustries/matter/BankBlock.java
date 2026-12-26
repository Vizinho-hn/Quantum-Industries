package br.com.quantumindustries.matter;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.BankMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class BankBlock extends BaseEntityBlock {
    public BankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(BankBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.is(ModBlocks.ATOMIC_BANK.get()) ? new AtomicBank(pos, state) : new BankArm(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.ATOMIC_BANK_ENTITY.get(),
                (world, pos, current, machine) -> machine.tick());
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof AtomicBank bank)
            bank.assignOperator(user);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level,
            BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user) {
            var entity = level.getBlockEntity(pos);
            var bank = entity instanceof AtomicBank core ? core : entity instanceof BankArm arm ? arm.center() : null;
            if (bank == null) {
                user.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        "gui.quantumindustries.bank.layout"));
            } else if (bank.reservedForDesk()) {
                user.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.quantumindustries.cpu.reserved"));
            } else if (bank.canUse(user)) {
                user.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
                        new BankMenu(id, inventory, bank.getBlockPos()), bank.statusTitle()), bank.getBlockPos());
            }
        }
        return InteractionResult.SUCCESS;
    }
}
