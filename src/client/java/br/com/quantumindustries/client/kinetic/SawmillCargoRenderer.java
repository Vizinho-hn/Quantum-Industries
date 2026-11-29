package br.com.quantumindustries.client.kinetic;

import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.client.render.MechanicalConveyorRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

final class SawmillCargoRenderer {
    private static final float BELT_ITEM_SCALE = MechanicalConveyorRenderer.ITEM_SCALE;
    private static final double CUT_LINE = MechanicalSawmillBlockEntity.CUT_LINE;
    private static final double HALF_LOG = MechanicalSawmillBlockEntity.HALF_LOG_LENGTH;
    private final ItemModelResolver models;

    SawmillCargoRenderer(ItemModelResolver models) {
        this.models = models;
    }

    State extract(MechanicalSawmillBlockEntity saw, float partialTick, State state) {
        if (state == null) state = new State();
        state.log.clear();
        state.boards.clear();
        state.output.clear();
        state.travel = saw.visualProgress(partialTick);
        Direction front = saw.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        var inletBelt = alignedBelt(saw, front);
        var outletBelt = alignedBelt(saw, front.getOpposite());
        state.inlet = inletBelt == null ? .14 : 0;
        state.outlet = outletBelt == null ? .86 : 1;
        state.handoffInProgress = outletBelt != null && overlapsOutlet(outletBelt, front);
        ItemStack logs = saw.input();
        state.waitingLog = logs.getCount() > 1;
        resolve(state.log, logs, saw);
        resolve(state.boards, saw.visualRecipeResult(), saw);
        resolve(state.output, saw.output(), saw);
        return state;
    }

    private static MechanicalConveyorBlockEntity alignedBelt(MechanicalSawmillBlockEntity saw, Direction side) {
        var level = saw.getLevel();
        var pos = saw.getBlockPos().relative(side);
        if (level != null && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) instanceof MechanicalConveyorBlockEntity belt
                && belt.facing().getAxis() == side.getAxis()
                && MechanicalConveyorBlock.endInventory(pos, belt.getBlockState(), side.getOpposite()).equals(saw.getBlockPos()))
            return belt;
        return null;
    }

    private static boolean overlapsOutlet(MechanicalConveyorBlockEntity belt, Direction machineSide) {
        double distance = belt.facing() == machineSide ? 1 - belt.fraction() : belt.fraction();
        return distance < .26 && !belt.packet().isEmpty();
    }

    private void resolve(ItemStackRenderState state, ItemStack stack, MechanicalSawmillBlockEntity saw) {
        if (!stack.isEmpty())
            models.updateForTopItem(state, stack.copyWithCount(1), ItemDisplayContext.FIXED, saw.getLevel(), null, 0);
    }

    static final class State {
        private final ItemStackRenderState log = new ItemStackRenderState();
        private final ItemStackRenderState boards = new ItemStackRenderState();
        private final ItemStackRenderState output = new ItemStackRenderState();
        private double travel, inlet, outlet;
        private boolean handoffInProgress, waitingLog;

        void submit(PoseStack pose, SubmitNodeCollector collector, int light) {
            double position = inlet + (outlet - inlet) * travel;
            if (!handoffInProgress && (log.isEmpty() || position < outlet - .35)) {
                if (outlet == 1) piece(output, pose, collector, light, .5, outlet, 1, 1, 1, 0);
                else submitBoards(output, pose, collector, light, outlet, 1, 0);
            }

            if (log.isEmpty()) return;
            if (waitingLog && position > inlet + .34)
                piece(log, pose, collector, light, .5, inlet + .05, 1, 1, 1, 0);
            double logWidth = 1 + .55 * Math.clamp(travel / .08, 0, 1);
            if (boards.isEmpty() || position <= CUT_LINE - HALF_LOG || travel == 0) {
                piece(log, pose, collector, light, .5, position, logWidth, 1, logWidth, feedTilt(travel));
                return;
            }
            if (position >= .98) {
                piece(boards, pose, collector, light, .5, position, 1, 1, 1, 0);
                return;
            }

            // Keep the seam under the leading teeth as the two cut strips advance.
            double start = position - HALF_LOG, end = position + HALF_LOG;
            double split = Math.max(start, CUT_LINE);
            if (split > start) {
                piece(log, pose, collector, light, .5, (start + split) / 2, logWidth, 1,
                        logWidth * (split - start) / (2 * HALF_LOG), feedTilt(travel));
            }
            double boardLength = (end - split) / (2 * HALF_LOG);
            double exitBlend = Math.clamp((position - .92) / .06, 0, 1);
            submitBoards(boards, pose, collector, light, .5 * (split + end), boardLength, exitBlend);
        }

        private static void submitBoards(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector,
                int light, double position, double boardLength, double exitBlend) {
            double spacing = .105 - .105 * exitBlend;
            for (int side = -1; side <= 1; side += 2) {
                piece(item, pose, collector, light, .5 + side * spacing,
                        position, .61 + .39 * exitBlend, .60 + .40 * exitBlend,
                        boardLength * (1.55 - .55 * exitBlend), 0);
            }
        }
    }

    private static double feedTilt(double travel) {
        return Math.clamp(travel / (CUT_LINE - HALF_LOG), 0, 1) * 90;
    }

    private static double surface(double z) {
        // The outer drums meet the belt at Y=12. Three pairs of rollers lead down to the cut bed.
        double inset = Math.clamp(Math.min(z, 1 - z) / .25, 0, 1);
        return (MechanicalConveyorBlock.SURFACE_Y - inset * .75) / 16 + .003;
    }

    private static void piece(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector,
            int light, double x, double z, double width, double height, double length, double tilt) {
        if (item.isEmpty()) return;
        AABB bounds = item.getModelBoundingBox();
        var center = bounds.getCenter();
        double radians = Math.toRadians(tilt);
        // The tilted log stays seated on its lowest corner as it rolls off the flat belt.
        double halfHeight = (Math.cos(radians) * bounds.getYsize()
                + Math.sin(radians) * bounds.getZsize()) * .5;
        pose.pushPose();
        pose.translate(x, surface(z) + halfHeight * height * BELT_ITEM_SCALE, z);
        pose.scale((float) width * BELT_ITEM_SCALE, (float) height * BELT_ITEM_SCALE, (float) length * BELT_ITEM_SCALE);
        if (tilt != 0) pose.mulPose(Axis.XP.rotationDegrees((float) tilt));
        pose.translate(-center.x, -center.y, -center.z);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
