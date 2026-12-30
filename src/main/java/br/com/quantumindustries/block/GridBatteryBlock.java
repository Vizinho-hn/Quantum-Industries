package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.facility.HomeGrid;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public final class GridBatteryBlock extends BaseEntityBlock {
    public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 4);
    private static final String STORED = "stored_fe";

    public GridBatteryBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CHARGE, 0).setValue(HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return simpleCodec(GridBatteryBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(CHARGE, HORIZONTAL_FACING); }
    /** The drawers look at the player. Cables fit every other side. */
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel server && old.is(this) && old.getValue(HORIZONTAL_FACING) != state.getValue(HORIZONTAL_FACING)) {
            CableNetwork.invalidate(server);
            server.invalidateCapabilities(pos);
        }
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new GridBatteryBlockEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlocks.GRID_BATTERY_ENTITY.get(), (l, p, s, battery) -> battery.tick());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer user && level.getBlockEntity(pos) instanceof GridBatteryBlockEntity battery) {
            if (!user.isShiftKeyDown() || !user.mayBuild() || !user.level().mayInteract(user, pos))
                user.sendOverlayMessage(GridBatteryBlockEntity.status(battery.energy()));
            else user.sendOverlayMessage(Component.translatable("block.quantumindustries.grid_battery."
                    + (HomeGrid.toggle(user, battery) ? "home" : "not_home")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override protected boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof GridBatteryBlockEntity battery ? battery.signal() : 0;
    }

    /** The charge travels with the item. An empty battery stays plain, so it still stacks. */
    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        var drops = super.getDrops(state, builder);
        if (builder.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof GridBatteryBlockEntity battery && battery.energy() > 0)
            for (var stack : drops) if (stack.is(asItem())) {
                var tag = new CompoundTag();
                tag.putInt(STORED, battery.energy());
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                stack.set(DataComponents.LORE, new ItemLore(List.of(GridBatteryBlockEntity.status(battery.energy()))));
                stack.set(DataComponents.MAX_STACK_SIZE, 1);
            }
        return drops;
    }
    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof GridBatteryBlockEntity battery)
            battery.restore(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr(STORED, 0));
    }
}
