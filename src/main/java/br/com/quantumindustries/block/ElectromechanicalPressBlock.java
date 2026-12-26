package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.PortedMachine;
import br.com.quantumindustries.material.FormingMaterials;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

public final class ElectromechanicalPressBlock extends BaseEntityBlock implements PortedMachine {
    public ElectromechanicalPressBlock(Properties properties) {
        super(properties);
        var closed = stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        for (var port : PORTS.values()) closed = closed.setValue(port, false);
        registerDefaultState(closed);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof ElectromechanicalPressBlockEntity machine) {
            machine.bindAutomation(player);
            machine.faces().close();
        }
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(ElectromechanicalPressBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ElectromechanicalPressBlockEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.ELECTROMECHANICAL_PRESS_ENTITY.get(), (l, p, s, b) -> b.tick());
    }

    /** The die works behind the front, so nothing connects there. */
    @Override public boolean sealed(BlockState state, Direction side) {
        return side == state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
        PORTS.values().forEach(builder::add);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        // The wrench works on the side it touches instead of opening the panel.
        if (stack.is(br.com.quantumindustries.ModItems.CONFIGURATION_WRENCH.get())) return InteractionResult.PASS;
        if (FormingMaterials.pressResult(stack).isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer operator)
                || !(server.getBlockEntity(pos) instanceof ElectromechanicalPressBlockEntity press)) {
            return InteractionResult.SUCCESS;
        }
        if (!press.bindAutomation(player)) return InteractionResult.SUCCESS;
        if (press.insertIngot(stack)) {
            server.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4f, 1.2f);
            operator.sendOverlayMessage(Component.translatable(
                    "block.quantumindustries.electromechanical_press.inserted", press.input().getCount()));
        } else {
            operator.sendOverlayMessage(Component.translatable("block.quantumindustries.electromechanical_press.busy"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer operator)
                || !(server.getBlockEntity(pos) instanceof ElectromechanicalPressBlockEntity press)) {
            return InteractionResult.SUCCESS;
        }
        if (!press.bindAutomation(player)) return InteractionResult.SUCCESS;
        if (!player.isShiftKeyDown()) {
            operator.openMenu(new net.minecraft.world.SimpleMenuProvider(
                    (id, inventory, viewer) -> new br.com.quantumindustries.menu.PressMenu(id, inventory, pos),
                    press.inspectTitle()), pos);
            return InteractionResult.SUCCESS;
        }
        ItemStack extracted = press.extractResult(player.isShiftKeyDown());
        if (!extracted.isEmpty()) {
            operator.getInventory().placeItemBackInInventory(extracted);
            server.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.35f, 1.1f);
            return InteractionResult.SUCCESS;
        }
        operator.sendOverlayMessage(press.inspectDetail());
        return InteractionResult.SUCCESS;
    }
}
