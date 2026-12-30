package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.block.entity.MachinePartBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The water enters at the back and leaves through the front. Three by three blocks, or a single one in older worlds. */
public final class HydroTurbineBlock extends BaseEntityBlock implements Footprint {
    public HydroTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(FORMED, false).setValue(PART, MIDDLE));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(HydroTurbineBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return Footprint.machine(state) ? RenderShape.MODEL : RenderShape.INVISIBLE; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(HORIZONTAL_FACING, FORMED, PART); }
    /** Fits the end of a penstock with its back. Without one, the outlet looks at the player and the rest goes away from them. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var pos = context.getClickedPos();
        var front = context.getHorizontalDirection().getOpposite();
        var middle = pos.relative(front.getOpposite());
        for (var side : Direction.Plane.HORIZONTAL)
            if (context.getLevel().getBlockState(pos.relative(side)).getBlock() instanceof PenstockBlock) {
                front = side.getOpposite();
                middle = pos.relative(front);
            }
        var state = defaultBlockState().setValue(HORIZONTAL_FACING, front).setValue(FORMED, true);
        if (MultiCell.fits(context, state, Footprint.around(middle))) return cell(state, middle, pos);
        MultiCell.noRoom(context, "3x3");
        return null;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) build(level, pos, state);
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos other, BlockState neighbor, RandomSource random) {
        return broken(pos, state, other, neighbor) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, direction, other, neighbor, random);
    }
    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        destroy(level, pos, state, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return Footprint.machine(state) ? new HydroTurbineBlockEntity(pos, state) : new MachinePartBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlocks.HYDRO_TURBINE_ENTITY.get(), (world, pos, current, turbine) -> {
            if (world.isClientSide()) turbine.spin();
            else turbine.tick();
        });
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return open(level, machinePos(pos, state), player);
    }
    static InteractionResult open(Level level, BlockPos pos, Player player) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof HydroTurbineBlockEntity turbine)
            user.openMenu(new SimpleMenuProvider((id, inventory, unused) -> new HydroMenu(id, inventory, pos), turbine.statusTitle()), pos);
        return InteractionResult.SUCCESS;
    }
}
