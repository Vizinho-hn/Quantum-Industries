package br.com.quantumindustries.engineering;

import br.com.quantumindustries.core.ModBlocks;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class EngineeringTopology {
    private EngineeringTopology() {}

    public enum Part { WHEEL, SHAFT, SAW, BELT, DYNAMO }

    public static Map<BlockPos, BlockState> blocks(IndustrialProject project) {
        var result = new LinkedHashMap<BlockPos, BlockState>();
        for (var cell : project.elements()) EngineeringCatalog.resolve(cell).ifPresent(state -> result.put(cell.position(), state));
        return java.util.Collections.unmodifiableMap(result);
    }

    public static Part part(BlockState state) {
        if (state == null) return null;
        if (state.is(ModBlocks.PRIMITIVE_WATER_WHEEL.get())) return Part.WHEEL;
        if (state.is(ModBlocks.MECHANICAL_SHAFT_BLOCK.get())) return Part.SHAFT;
        if (state.is(ModBlocks.MANUAL_DYNAMO.get())) return Part.DYNAMO;
        if (state.is(ModBlocks.MECHANICAL_SAWMILL.get())) return Part.SAW;
        if (state.getBlock() instanceof br.com.quantumindustries.block.MechanicalConveyorBlock
                && !br.com.quantumindustries.block.MechanicalConveyorBlock.isRamp(state)) return Part.BELT;
        return null;
    }

    public static Direction.Axis axis(BlockState state, Part part) {
        return switch (part) {
            case WHEEL -> state.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
            case SHAFT -> state.getValue(BlockStateProperties.AXIS);
            case SAW, BELT, DYNAMO -> state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise().getAxis();
        };
    }

    public static boolean connects(BlockState state, Part part, Direction face) {
        if (part == Part.DYNAMO)
            return face == state.getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
        return axis(state, part) == face.getAxis();
    }

    public enum Network { MECHANICAL, POWER, ITEMS }

    public record Edge(BlockPos from, BlockPos to, Network network) {}

    public static java.util.List<Edge> diagram(IndustrialProject project) {
        var cells = blocks(project);
        var edges = new java.util.ArrayList<Edge>();
        for (var entry : cells.entrySet()) {
            var position = entry.getKey();
            var state = entry.getValue();
            var unit = part(state);
            for (var side : Direction.values()) {
                var neighbor = position.relative(side);
                if (position.compareTo(neighbor) >= 0) continue;
                var adjacent = cells.get(neighbor);
                if (adjacent == null) continue;
                if (mechanicalLink(state, adjacent, side)) edges.add(new Edge(position, neighbor, Network.MECHANICAL));
                if (electricalLink(state, adjacent, side)) edges.add(new Edge(position, neighbor, Network.POWER));
                if (transferLink(state, adjacent, side)) edges.add(new Edge(position, neighbor, Network.ITEMS));
            }
        }
        return java.util.List.copyOf(edges);
    }

    public static boolean mechanicalLink(BlockState first, BlockState second, Direction fromFirst) {
        var a = part(first);
        var b = part(second);
        if (a == null || b == null) return false;
        if (connects(first, a, fromFirst) && connects(second, b, fromFirst.getOpposite())) return true;
        return a == Part.BELT && b == Part.BELT && fromFirst.getAxis() != Direction.Axis.Y
                && axis(first, a) != fromFirst.getAxis() && axis(second, b) != fromFirst.getAxis();
    }

    public static boolean isCable(BlockState state) {
        return state.getBlock() instanceof br.com.quantumindustries.block.CopperCableBlock
                && !state.is(ModBlocks.INDUSTRIAL_CIRCUIT_SWITCH.get());
    }

    private static boolean electricalLink(BlockState first, BlockState second, Direction side) {
        boolean a = isCable(first), b = isCable(second);
        boolean sourceA = first.is(ModBlocks.MANUAL_DYNAMO.get()) || first.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        boolean sourceB = second.is(ModBlocks.MANUAL_DYNAMO.get()) || second.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        boolean targetA = first.is(ModBlocks.ELECTRIC_SAWMILL.get()) || first.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        boolean targetB = second.is(ModBlocks.ELECTRIC_SAWMILL.get()) || second.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        if (!(a && (b || sourceB || targetB) || b && (sourceA || targetA) || sourceA && targetB || sourceB && targetA)) return false;
        return br.com.quantumindustries.energy.EnergyPorts.connects(first, side)
                && br.com.quantumindustries.energy.EnergyPorts.connects(second, side.getOpposite());
    }

    private static boolean transferLink(BlockState first, BlockState second, Direction side) {
        var a = part(first);
        var b = part(second);
        if (side.getAxis() == Direction.Axis.Y || a != Part.BELT && b != Part.BELT) return false;
        if (a == Part.BELT && axis(first, a) == side.getAxis() || b == Part.BELT && axis(second, b) == side.getAxis()) return false;
        return a == Part.BELT && (b == Part.BELT || b == Part.SAW || singleChest(second))
                || b == Part.BELT && (a == Part.SAW || singleChest(first));
    }

    public static boolean singleChest(BlockState block) {
        return block.is(net.minecraft.world.level.block.Blocks.CHEST) && block.getValue(BlockStateProperties.CHEST_TYPE)
                == net.minecraft.world.level.block.state.properties.ChestType.SINGLE;
    }

    public static int misalignedShafts(IndustrialProject project) {
        var blocks = blocks(project);
        int warnings = 0;
        for (var entry : blocks.entrySet()) {
            var type = part(entry.getValue());
            if (type != Part.SHAFT) continue;
            var axle = axis(entry.getValue(), type);
            for (var face : Direction.values()) {
                if (face.getAxis() != axle) continue;
                var next = blocks.get(entry.getKey().relative(face));
                var neighbor = part(next);
                if (neighbor != null && axis(next, neighbor) != axle) warnings++;
            }
        }
        return warnings;
    }
}
