package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.engineering.EngineeringScene;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector2d;
import org.joml.Vector3d;

/** Camera of a machine drawn inside a panel. It turns with the mouse and tells which side is under it. */
final class MachineView {
    private static final Vec3 MIDDLE = new Vec3(.5, .5, .5);
    private static final float SIZE = 44;
    /** Past the corners of the machine, with room for an icon inside the page. */
    private static final double NOTE = 47;
    private float yaw, pitch;
    private int x, y, width, height;

    void place(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    /** Three quarter view of the front. */
    void aim(Direction front) {
        yaw = -30 - (float) Math.toDegrees(Math.atan2(front.getStepX(), front.getStepZ()));
        pitch = 26;
    }

    void turn(double dx, double dy) {
        yaw += (float) dx * 1.5f;
        pitch = Math.clamp(pitch + (float) dy * 1.5f, -85, 85);
    }

    boolean contains(double mx, double my) { return mx >= x && mx < x + width && my >= y && my < y + height; }

    /** Over what was drawn before, and under what comes next. */
    void draw(GuiGraphicsExtractor g, BlockState machine) {
        g.nextStratum();
        g.submitPictureInPictureRenderState(new EngineeringScene(List.of(new EngineeringScene.Cell(BlockPos.ZERO, machine)),
                Map.of(), MIDDLE, yaw, pitch, x, y, width, height, SIZE));
        g.nextStratum();
    }

    /** Whether a block on this side stands beside the machine on the screen, neither before nor behind it. */
    boolean clear(Direction side) {
        var turned = rotate(side.getUnitVec3());
        return Math.hypot(turned.x, turned.y) > .75;
    }

    /** Pencil line from this side to a note beside the machine. Returns the middle of the note. */
    Vector2d note(GuiGraphicsExtractor g, Direction side, int color) {
        var turned = rotate(side.getUnitVec3());
        double scale = NOTE / Math.hypot(turned.x, turned.y);
        var note = new Vector2d(x + width / 2.0 + turned.x * scale, y + height / 2.0 + turned.y * scale);
        line(g, middle(side), note, color);
        return note;
    }

    boolean shows(Direction side) { return rotate(side.getUnitVec3()).z < -.12; }

    Vector2d middle(Direction side) { return point(MIDDLE.add(side.getUnitVec3().scale(.5))); }

    void outline(GuiGraphicsExtractor g, Direction side, int color) {
        var normal = side.getUnitVec3();
        var across = (side.getAxis().isVertical() ? Direction.EAST : Direction.UP).getUnitVec3();
        var along = normal.cross(across);
        var center = MIDDLE.add(normal.scale(.5));
        Vector2d[] corners = new Vector2d[4];
        for (int i = 0; i < 4; i++)
            corners[i] = point(center.add(across.scale(i < 2 ? .5 : -.5)).add(along.scale(i == 0 || i == 3 ? .5 : -.5)));
        for (int i = 0; i < 4; i++) line(g, corners[i], corners[(i + 1) % 4], color);
    }

    /** Side of the machine under the mouse, or null. */
    Direction pick(double mx, double my) {
        if (!contains(mx, my)) return null;
        double u = (mx - x - width / 2.0) / SIZE, v = (my - y - height / 2.0) / SIZE;
        var hit = AABB.clip(List.of(new AABB(0, 0, 0, 1, 1, 1)), MIDDLE.add(world(u, v, -8)), MIDDLE.add(world(u, v, 8)), BlockPos.ZERO);
        return hit == null ? null : hit.getDirection();
    }

    private Vector2d point(Vec3 position) {
        var turned = rotate(position.subtract(MIDDLE));
        return new Vector2d(x + width / 2.0 + turned.x * SIZE, y + height / 2.0 + turned.y * SIZE);
    }

    /** The viewer looks along positive z. */
    private Vector3d rotate(Vec3 v) {
        return new Vector3d(v.x(), v.y(), v.z()).rotateY(Math.toRadians(yaw)).rotateX(Math.toRadians(180 + pitch));
    }

    private Vec3 world(double u, double v, double depth) {
        var turned = new Vector3d(u, v, depth).rotateX(Math.toRadians(-180 - pitch)).rotateY(Math.toRadians(-yaw));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private static void line(GuiGraphicsExtractor g, Vector2d from, Vector2d to, int color) {
        double dx = to.x - from.x, dy = to.y - from.y;
        g.pose().pushMatrix();
        g.pose().translate((float) from.x, (float) from.y).rotate((float) Math.atan2(dy, dx));
        g.fill(0, 0, (int) Math.ceil(Math.hypot(dx, dy)), 1, color);
        g.pose().popMatrix();
    }
}
