package br.com.quantumindustries.item;

import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.block.PeristalticPumpBlock;
import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.ConnectionTarget;
import br.com.quantumindustries.logistics.MachineFaces;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class ConfigurationWrenchItem extends Item {
    private static final String CONVEYOR_X = "selected_conveyor_x";
    private static final String CONVEYOR_Y = "selected_conveyor_y";
    private static final String CONVEYOR_Z = "selected_conveyor_z";
    private static final String CONVEYOR_DIM = "selected_conveyor_dimension";

    public ConfigurationWrenchItem(Properties properties) { super(properties); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!level.hasChunkAt(pos)) return InteractionResult.FAIL;
        var player = context.getPlayer();
        if (player == null || !player.mayBuild() || player.distanceToSqr(pos.getCenter()) > 64
                || !level.mayInteract(player, pos)) return InteractionResult.FAIL;

        if (level.getBlockEntity(pos) instanceof ConfigurableConduit conduit
                && !(level.getBlockState(pos).getBlock() instanceof br.com.quantumindustries.block.IndustrialCircuitSwitchBlock)) {
            if (level instanceof ServerLevel && player instanceof ServerPlayer operator) {
                var side = ConnectionTarget.face(pos, context.getClickLocation(), context.getClickedFace());
                var mode = player.isShiftKeyDown() ? ConnectionMode.AUTO : conduit.connectionMode(side).next();
                conduit.connectionModes().set(side, mode);
                conduit.connectionChanged();
                operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.connection.changed",
                        Component.translatable("gui.quantumindustries.connection.face." + side.getName()), mode.label()));
            }
            return InteractionResult.SUCCESS;
        }

        if (level.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.MechanicalPulleyBlockEntity pulley
                && pulley.partnerPos() != null) {
            if (level instanceof ServerLevel && pulley.unlink(true) && player instanceof ServerPlayer operator) operator.sendOverlayMessage(Component.translatable("message.quantumindustries.belt.unlinked"));
            return InteractionResult.SUCCESS;
        }

        BlockState state = level.getBlockState(pos);
        if (MachineFaces.hidesPorts(state) && !player.isShiftKeyDown()
                && level.getBlockEntity(pos) instanceof MachineFaces.Owner owner) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
                var side = context.getClickedFace();
                if (br.com.quantumindustries.logistics.PortedMachine.sealed(state, side)) {
                    operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.connection.sealed"));
                    return InteractionResult.SUCCESS;
                }
                var mode = MachineFaces.turn(server, (net.minecraft.world.level.block.entity.BlockEntity) owner, side);
                operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.connection.changed",
                        Component.translatable("gui.quantumindustries.connection.face." + side.getName()), mode.label()));
            }
            return InteractionResult.SUCCESS;
        }
        boolean upper = state.getBlock() instanceof SteamHeadBlock;
        if (upper) {
            pos = pos.below();
            if (player.distanceToSqr(pos.getCenter()) > 64 || !level.mayInteract(player, pos)
                    || !SteamHeadBlock.hasHead(level, pos)) return InteractionResult.FAIL;
            state = level.getBlockState(pos);
        }
        if (player.isShiftKeyDown() && (upper || context.getClickedFace() == net.minecraft.core.Direction.UP)
                && state.getBlock() instanceof IndustrialConversionBlock machine && machine.kind().steam()) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
                boolean raise = !SteamHeadBlock.hasHead(level, pos);
                boolean changed = SteamHeadBlock.setExtended(server, pos, operator, raise);
                operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.steam."
                        + (!changed ? "blocked" : raise ? "raised" : "folded")));
            }
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && IndustrialConversionBlock.governed(state)) {
            if (level instanceof ServerLevel && player instanceof ServerPlayer operator)
                br.com.quantumindustries.orders.RotationGovernor.remove(operator, pos);
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof MechanicalConveyorBlock) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
                return handleConveyorClick(server, operator, context.getItemInHand(), pos, state);
            }
            return InteractionResult.SUCCESS;
        }
        if (state.hasProperty(br.com.quantumindustries.block.JawCrusherBlock.FORMED)
                && state.getValue(br.com.quantumindustries.block.JawCrusherBlock.FORMED)) return InteractionResult.PASS;
        if (state.getBlock() instanceof MultiCell block && block.cells(block.machinePos(pos, state), state).size() > 1) {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer operator)) return InteractionResult.SUCCESS;
            BlockState turned = block.turn(server, pos, state, player.isShiftKeyDown());
            if (turned == null) return InteractionResult.PASS;
            operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.rotated", rotationLabel(turned)));
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof PeristalticPumpBlock
                && (state.getValue(PeristalticPumpBlock.FORMED) || state.getValue(PeristalticPumpBlock.MOTOR))) {
            if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer operator)) return InteractionResult.SUCCESS;
            BlockState turned = PeristalticPumpBlock.turn(server, pos, state, player.isShiftKeyDown());
            if (turned == null) return InteractionResult.PASS;
            operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.rotated", rotationLabel(turned)));
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof br.com.quantumindustries.production.MiningWinchBlockEntity winch
                && player instanceof ServerPlayer user && !winch.canRotate(user)) {
            user.sendOverlayMessage(Component.translatable("message.quantumindustries.mine.locked"));
            return InteractionResult.SUCCESS;
        }
        if (state.getBlock() instanceof br.com.quantumindustries.production.LiftGuideBlock
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.production.FreightLiftBlockEntity lift
                && !lift.canRotate()) {
            if (player instanceof ServerPlayer user)
                user.sendOverlayMessage(Component.translatable("message.quantumindustries.workshop.remove_guides"));
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof br.com.quantumindustries.production.WorkshopFeederBlockEntity feeder
                && feeder.occupied()) {
            if (player instanceof ServerPlayer user)
                user.sendOverlayMessage(Component.translatable("message.quantumindustries.workshop.busy"));
            return InteractionResult.SUCCESS;
        }
        if (!isRotatableModBlock(state)) return InteractionResult.PASS;
        BlockState rotated = rotateState(state, player.isShiftKeyDown());
        if (rotated == null || rotated == state) return InteractionResult.PASS;

        if (level instanceof ServerLevel server && player instanceof ServerPlayer operator) {
            server.setBlock(pos, rotated, Block.UPDATE_ALL);
            MachineFaces.turned(server, pos);
            if (server.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.CompactGearboxBlockEntity
                    || server.getBlockEntity(pos) instanceof br.com.quantumindustries.production.MiningWinchBlockEntity)
                br.com.quantumindustries.mechanical.MechanicalNetwork.invalidate(server);
            operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.rotated",
                    rotationLabel(rotated)));
        }
        return InteractionResult.SUCCESS;
    }

    private static boolean isRotatableModBlock(BlockState state) {
        if (!"quantumindustries".equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace())) {
            return false;
        }
        if (state.hasProperty(BlockStateProperties.BED_PART)
                || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return false;
        }
        return state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                || state.hasProperty(BlockStateProperties.FACING)
                || state.hasProperty(BlockStateProperties.AXIS);
    }

    private static InteractionResult handleConveyorClick(ServerLevel server, ServerPlayer operator,
            ItemStack stack, BlockPos pos, BlockState state) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (operator.isShiftKeyDown()) {
            clearSelectedConveyor(stack, data);
            if (MechanicalConveyorBlock.isRamp(state)) {
                BlockState flat = MechanicalConveyorBlock.withJoins(server, pos, state.setValue(MechanicalConveyorBlock.RAMP, false));
                server.setBlock(pos, flat, Block.UPDATE_ALL);
                operator.sendOverlayMessage(Component.translatable("message.quantumindustries.conveyor.unlinked_ramp"));
                return InteractionResult.SUCCESS;
            }
            BlockState rotated = MechanicalConveyorBlock.withJoins(server, pos, rotateState(state, true));
            server.setBlock(pos, rotated, Block.UPDATE_ALL);
            operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.rotated", rotationLabel(rotated)));
            return InteractionResult.SUCCESS;
        }

        String dimension = server.dimension().identifier().toString();
        if (data.contains(CONVEYOR_X) && dimension.equals(data.getStringOr(CONVEYOR_DIM, ""))) {
            BlockPos firstPos = new BlockPos(data.getIntOr(CONVEYOR_X, 0), data.getIntOr(CONVEYOR_Y, 0), data.getIntOr(CONVEYOR_Z, 0));
            if (firstPos.equals(pos)) {
                clearSelectedConveyor(stack, data);
                BlockState rotated = MechanicalConveyorBlock.withJoins(server, pos, rotateState(state, false));
                server.setBlock(pos, rotated, Block.UPDATE_ALL);
                operator.sendOverlayMessage(Component.translatable("gui.quantumindustries.wrench.rotated", rotationLabel(rotated)));
                return InteractionResult.SUCCESS;
            }
            int dx = Math.abs(firstPos.getX() - pos.getX());
            int dy = Math.abs(firstPos.getY() - pos.getY());
            int dz = Math.abs(firstPos.getZ() - pos.getZ());
            if (dx + dz == 1 && dy == 1 && server.hasChunkAt(firstPos)
                    && server.getBlockState(firstPos).getBlock() instanceof MechanicalConveyorBlock) {
                BlockPos higherPos = firstPos.getY() > pos.getY() ? firstPos : pos;
                BlockPos lowerPos = higherPos.equals(firstPos) ? pos : firstPos;
                Direction upDir = Direction.getApproximateNearest(
                        higherPos.getX() - lowerPos.getX(), 0, higherPos.getZ() - lowerPos.getZ());
                BlockState higherState = server.getBlockState(higherPos)
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, upDir)
                        .setValue(MechanicalConveyorBlock.RAMP, true);
                BlockState lowerState = server.getBlockState(lowerPos);
                if (lowerState.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis() != upDir.getAxis()) {
                    lowerState = lowerState.setValue(BlockStateProperties.HORIZONTAL_FACING, upDir);
                }
                server.setBlock(higherPos, MechanicalConveyorBlock.withJoins(server, higherPos, higherState), Block.UPDATE_ALL);
                server.setBlock(lowerPos, MechanicalConveyorBlock.withJoins(server, lowerPos, lowerState), Block.UPDATE_ALL);
                clearSelectedConveyor(stack, data);
                operator.sendOverlayMessage(Component.translatable("message.quantumindustries.conveyor.linked_ramp"));
                return InteractionResult.SUCCESS;
            }
        }

        data.putInt(CONVEYOR_X, pos.getX());
        data.putInt(CONVEYOR_Y, pos.getY());
        data.putInt(CONVEYOR_Z, pos.getZ());
        data.putString(CONVEYOR_DIM, dimension);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        operator.sendOverlayMessage(Component.translatable("message.quantumindustries.conveyor.select_first"));
        return InteractionResult.SUCCESS;
    }

    private static void clearSelectedConveyor(ItemStack stack, net.minecraft.nbt.CompoundTag data) {
        if (!data.contains(CONVEYOR_X)) return;
        data.remove(CONVEYOR_X);
        data.remove(CONVEYOR_Y);
        data.remove(CONVEYOR_Z);
        data.remove(CONVEYOR_DIM);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    private static BlockState rotateState(BlockState state, boolean reverse) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            Direction current = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                    reverse ? current.getCounterClockWise() : current.getClockWise());
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction[] dirs = Direction.values();
            int idx = state.getValue(BlockStateProperties.FACING).ordinal();
            int next = (idx + (reverse ? dirs.length - 1 : 1)) % dirs.length;
            return state.setValue(BlockStateProperties.FACING, dirs[next]);
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            Direction.Axis[] axes = Direction.Axis.values();
            int idx = state.getValue(BlockStateProperties.AXIS).ordinal();
            int next = (idx + (reverse ? axes.length - 1 : 1)) % axes.length;
            return state.setValue(BlockStateProperties.AXIS, axes[next]);
        }
        return null;
    }

    private static Component rotationLabel(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return Component.translatable("gui.quantumindustries.connection.face."
                    + state.getValue(BlockStateProperties.HORIZONTAL_FACING).getName());
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return Component.translatable("gui.quantumindustries.connection.face."
                    + state.getValue(BlockStateProperties.FACING).getName());
        }
        return Component.literal(state.getValue(BlockStateProperties.AXIS).getName().toUpperCase(java.util.Locale.ROOT));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.quantumindustries.configuration_wrench.use"));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.configuration_wrench.reset"));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.configuration_wrench.rotate"));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.configuration_wrench.steam"));
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
