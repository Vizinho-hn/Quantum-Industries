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
