package br.com.quantumindustries.client.engineering;

import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public record EngineeringScene(List<Cell> cells, Map<BlockPos, Float> angles, Vec3 focus, float yaw, float pitch,
        int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea, ScreenRectangle bounds)
        implements PictureInPictureRenderState {

    public EngineeringScene(List<Cell> cells, Map<BlockPos, Float> angles, Vec3 focus, float yaw, float pitch,
            int x, int y, int w, int h, float scale) {
        this(cells, angles, focus, yaw, pitch, x, y, x + w, y + h, scale, new ScreenRectangle(x, y, w, h),
                new ScreenRectangle(x, y, w, h));
    }

    /** A ghost is drawn see-through, after everything else. */
    public record Cell(BlockPos position, BlockState block, boolean ghost) {
        public Cell(BlockPos position, BlockState block) { this(position, block, false); }
    }
}
