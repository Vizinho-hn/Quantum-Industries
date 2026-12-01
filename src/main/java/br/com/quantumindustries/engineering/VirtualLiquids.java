package br.com.quantumindustries.engineering;

import br.com.quantumindustries.mechanical.HydraulicTorque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.FluidState;

/** Read-only block view for vanilla flow sampling without scheduling world ticks. */
record VirtualLiquids(Map<BlockPos, BlockState> blocks) implements BlockGetter {
    @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public int getHeight() { return IndustrialProject.MAX_SIDE; }
    @Override public int getMinY() { return 0; }

    List<HydraulicTorque.Sample> wheelContacts(BlockPos center, Direction.Axis axis, int radius) {
        var contacts = new ArrayList<HydraulicTorque.Sample>();
        Direction tangent = axis == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
        if (radius == 0) {
            for (var pos : List.of(center.above(), center.below(), center.relative(tangent), center.relative(tangent.getOpposite()))) {
                contact(center, pos, tangent, contacts);
            }
        } else {
            for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) {
                if (Math.max(Math.abs(x), Math.abs(y)) == radius) contact(center, center.relative(tangent, x).above(y), tangent, contacts);
            }
        }
        return contacts;
    }

    private void contact(BlockPos center, BlockPos pos, Direction tangent, List<HydraulicTorque.Sample> samples) {
        var fluid = getFluidState(pos);
        if (!fluid.is(FluidTags.WATER) || fluid.isSource()) return;
        var flow = fluid.getFlow(this, pos);
        boolean falling = fluid.hasProperty(FlowingFluid.FALLING) && fluid.getValue(FlowingFluid.FALLING);
        if (falling && pos.getY() != center.getY()
                && Math.abs(tangent.getStepX() * flow.x + tangent.getStepZ() * flow.z) < .01) {
            boolean positive = getFluidState(pos.relative(tangent)).is(FluidTags.WATER);
            boolean negative = getFluidState(pos.relative(tangent.getOpposite())).is(FluidTags.WATER);
            if (positive != negative) {
                var direction = positive ? tangent.getOpposite() : tangent;
                flow = flow.add(direction.getStepX(), 0, direction.getStepZ());
            }
        }
        var offset = pos.subtract(center);
        samples.add(new HydraulicTorque.Sample(offset.getX(), offset.getY(), offset.getZ(),
                flow.x, falling ? Math.min(flow.y, -1) : flow.y, flow.z));
    }
}
