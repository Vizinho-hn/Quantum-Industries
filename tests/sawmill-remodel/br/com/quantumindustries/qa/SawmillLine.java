package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.MechanicalNetwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

record SawmillLine(ServerLevel level, BlockPos center, Direction front, Direction drive, int flow) {
    void build(Player player) {
        Direction travel = front.getOpposite();
        Direction beltFacing = flow > 0 ? travel : front;
        level.setBlockAndUpdate(center, ModBlocks.MECHANICAL_SAWMILL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        if (!saw().bindAutomation(player)) throw new AssertionError("Sawmill operator binding");
        for (var end : List.of(front, travel)) {
            var pos = center.relative(end);
            level.setBlockAndUpdate(pos, ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, beltFacing));
            if (!belt(end).bind(player)) throw new AssertionError("Conveyor operator binding");
            level.setBlockAndUpdate(center.relative(end, 2), Blocks.CHEST.defaultBlockState());
        }
        for (var machine : List.of(center, center.relative(front), center.relative(travel))) {
            level.setBlockAndUpdate(machine.relative(drive), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, drive.getAxis()));
            level.setBlockAndUpdate(machine.relative(drive, 2), ModBlocks.COMPACT_GEARBOX.get().defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        }
        level.setBlockAndUpdate(wheel(), ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, drive.getOpposite()));
        water(flow);
    }

    void water(int direction) {
        var tangent = drive.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.WEST;
        for (var side : List.of(tangent, tangent.getOpposite())) {
            var contact = wheel().relative(side);
            level.setBlockAndUpdate(contact.above(), Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(contact, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(wheel().above(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(wheel().below(), Blocks.STONE.defaultBlockState());
        if (direction != 0) {
            var contact = wheel().relative(direction > 0 ? tangent : tangent.getOpposite());
            level.setBlockAndUpdate(contact.above(), Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(contact, Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 8));
        }
        MechanicalNetwork.invalidate(level);
    }

    BlockPos wheel() { return center.relative(drive, 3); }

    MechanicalSawmillBlockEntity saw() {
        return (MechanicalSawmillBlockEntity) level.getBlockEntity(center);
    }

    MechanicalConveyorBlockEntity belt(Direction side) {
        return (MechanicalConveyorBlockEntity) level.getBlockEntity(center.relative(side));
    }

    ChestBlockEntity chest(Direction side) {
        return (ChestBlockEntity) level.getBlockEntity(center.relative(side, 2));
    }
}
