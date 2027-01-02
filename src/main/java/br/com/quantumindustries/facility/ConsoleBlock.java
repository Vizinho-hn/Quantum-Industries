package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.FacilityMenu;
import com.mojang.serialization.MapCodec;
import br.com.quantumindustries.ModItems;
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

public final class ConsoleBlock extends BaseEntityBlock {
    public enum Type {
        CALIBRATION_CHAMBER, CABINET_CONSOLE, DISPATCH_YARD, CORE_REACTOR, CRYSTAL_REACTOR, SORPTION_COLUMN, FUSION_PLANT, ISOTOPE_CASCADE, PRECISION_LINE, RECONSTRUCTION_CHAMBER, MATRIOSHKA_BRAIN, FISSION_PLANT, POSITRON_TRAP, SYNCHROTRON, GEOTHERMAL_PLANT
    }
    private final Type type;
    public Type type() { return type; }
    public ConsoleBlock(Properties properties, Type type) {
        super(properties);
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(p -> new ConsoleBlock(p, type)); }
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
        return Facility.create(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.FACILITY_ENTITY.get(),
                (world, pos, current, core) -> core.tick());
    }
    @Override public void setPlacedBy(Level world, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(world, pos, state, placer, stack);
        if (placer instanceof ServerPlayer player && world.getBlockEntity(pos) instanceof Facility core)
            core.bind(player);
    }
    @Override protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack held, BlockState state,
            Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof Cabinet rack && java.util.Arrays.stream(CabinetModule.values()).anyMatch(slot -> held.is(slot.item()))) {
            if (player instanceof ServerPlayer user) rack.installModule(user, held);
            return InteractionResult.SUCCESS;
        }
        if (held.is(ModItems.WIRELESS_MODULE.get()) && level.getBlockEntity(pos) instanceof Cabinet rack) {
            if (player instanceof ServerPlayer user) rack.installRadio(user, held);
            return InteractionResult.SUCCESS;
        }
        if ((held.is(ModItems.HELIUM3_CYLINDER.get()) || held.is(ModItems.HELIUM4_CYLINDER.get()))
                && level.getBlockEntity(pos) instanceof Cabinet rack) {
            if (player instanceof ServerPlayer user) rack.fillHelium(user, held);
            return InteractionResult.SUCCESS;
        }
        if (held.is(ModItems.ORBITAL_PLAN.get()) && level.getBlockEntity(pos) instanceof Cabinet rack) {
            if (player instanceof ServerPlayer operator) rack.connectOrbit(operator, held);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof br.com.quantumindustries.relay.OrbitalPlanItem
                && level.getBlockEntity(pos) instanceof MatrioshkaBrain brain) {
            if (player instanceof ServerPlayer operator) brain.importPlan(operator, held);
            return InteractionResult.SUCCESS;
        }
        if (held.getItem() instanceof SetupRecorder tool && level.getBlockEntity(pos) instanceof OperatingCurve.Instrument)
            return tool.useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
        return super.useItemOn(held, state, level, pos, player, hand, hit);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof Facility core) {
            if (core instanceof Cabinet rack && user.isShiftKeyDown() && hit.getDirection() == Direction.UP
                    && rack.removeModule(user, hit)) return InteractionResult.SUCCESS;
            if (core instanceof Cabinet rack && user.isShiftKeyDown() && hit.getDirection() != Direction.UP
                    && user.getMainHandItem().isEmpty()
                    && rack.removeRadio(user)) return InteractionResult.SUCCESS;
            if (core.bind(user)) user.openMenu(new SimpleMenuProvider((id, inv, viewer) -> new FacilityMenu(id, inv, pos),
                    core.statusTitle()), pos);
            else user.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.quantumindustries.cpu.private"));
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof Facility core ? core.comparator() : 0;
    }
}
