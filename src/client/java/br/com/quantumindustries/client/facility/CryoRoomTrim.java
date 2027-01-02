package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CryoDoorBlock;
import br.com.quantumindustries.facility.CryoRoomScanner;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Exterior armour of a sealed free room. It is read from the loaded blocks around the room, so any outline works and
 * nothing extra is sent by the server. Measures are in pixels, relative to the console.
 */
final class CryoRoomTrim {
    private static final Identifier SHEET = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/cryo_wall_formed.png");
    private static final Identifier RAY = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/origin_ray.png");
    private static final int REFRESH = 40, FULL_BRIGHT = 0xF000F0;
    private static final int IDLE = 0xff1d6460, READY = 0xff63fff0, ALARM = 0xffffa23c, HOT = 700;
    private static final float SHEET_SIZE = 64, BLOCK = 16;
    /** Pieces laid over each other differ by a fraction of a pixel, which keeps their faces from flickering. */
    private static final float PYLON_OUT = 3, PYLON_IN = 9, BEZEL = 3, BEZEL_SIDE = 1.5f, BEZEL_LID = 1.7f;

    /** Area of the sheet for the long faces of a horizontal bar. */
    private record Skin(float left, float top, float right, float bottom) {}
    private static final Skin ARMOUR = new Skin(0, 32, 32, 48), STEP = new Skin(0, 48, 32, 56), LAMP = new Skin(0, 56, 32, 64);
    private static final Skin BRASS = new Skin(56, 56, 64, 60), COPPER = new Skin(56, 60, 64, 64);

    private final Map<Integer, CompiledBone> body;
    private final CompiledBone lamps;
    private final AABB bounds;
    private final BlockPos origin, min, max;
    private final Map<Long, int[]> columns;
    private final long made;

    private CryoRoomTrim(Map<Integer, CompiledBone> body, CompiledBone lamps, AABB bounds, BlockPos origin,
            BlockPos min, BlockPos max, Map<Long, int[]> columns, long made) {
        this.body = body;
        this.lamps = lamps;
        this.bounds = bounds;
        this.origin = origin;
        this.min = min;
        this.max = max;
        this.columns = columns;
        this.made = made;
    }

    AABB bounds() { return bounds; }

    /** Returns the cached trim while it is fresh. */
    static CryoRoomTrim of(CryoRoomTrim old, Cabinet room, Level level) {
        long now = level.getGameTime();
        if (old != null && now >= old.made && now - old.made < REFRESH && old.min.equals(room.roomMin()) && old.max.equals(room.roomMax()))
            return old;
        return new Survey(room, level).build(now);
    }

    static int tone(Cabinet room) {
        if (room.venting() || room.heat() > HOT) return ALARM;
        return room.ready() || room.running() ? READY : IDLE;
    }

    void submit(PoseStack pose, SubmitNodeCollector collector, int tone) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(SHEET), (pass, out) ->
                body.forEach((light, bone) -> QksCompiledModel.submitBone(bone, pass, out, light)));
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(SHEET),
                (pass, out) -> QksCompiledModel.submitBone(lamps, pass, out, FULL_BRIGHT, tone));
    }

    private static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    boolean submerged(double x, double y, double z, int bathLevel) {
        if (bathLevel <= 0) return false;
        int bx = net.minecraft.util.Mth.floor(x), bz = net.minecraft.util.Mth.floor(z);
        var span = columns.get(key(bx, bz));
        if (span == null) return false;
        double surface = span[0] + (span[1] + 1 - span[0] - .12) * Math.clamp(bathLevel / 1000.0, 0.0, 1.0);
        return y >= span[0] && y <= surface;
    }

    /** Translucent liquid nitrogen volume filling the main chamber only (airlock vestibule stays dry). */
    void submitBath(PoseStack pose, SubmitNodeCollector collector, int bathLevel, int heat, float time) {
        if (bathLevel <= 0 || columns.isEmpty()) return;
        double fill = Math.clamp(bathLevel / 1000.0, 0.0, 1.0);
        boolean hot = heat >= HOT;
        int topColor = (96 << 24) | (hot ? 0xffa852 : 0x52e4ff);
        int wallColor = (48 << 24) | (hot ? 0xd97d3b : 0x2fa6db);
        int rimRgb = hot ? 0xffb45c : 0x63edff;
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (pass, out) -> {
            var mesh = new BeamMesh(pass, out);
            int bubbleIndex = 0;
            for (var entry : columns.entrySet()) {
                long k = entry.getKey();
                int x = (int) (k >> 32), z = (int) k;
                var span = entry.getValue();
                float lx = x - origin.getX(), lz = z - origin.getZ();
                float y0 = span[0] - origin.getY() + .01f;
                float top = (float) (span[0] - origin.getY() + (span[1] + 1 - span[0] - .12) * fill);
                if (top <= y0) continue;
                liquidQuad(pass, out, lx, top, lz, lx + 1, top, lz, lx + 1, top, lz + 1, lx, top, lz + 1, 0, 1, 0, topColor);
                for (var side : Direction.Plane.HORIZONTAL) {
                    int nx = x + side.getStepX(), nz = z + side.getStepZ();
                    var near = columns.get(key(nx, nz));
                    if (near != null && near[0] <= span[0] && near[1] >= span[1]) continue;
                    float inset = .02f;
                    float x0 = lx + (side == Direction.EAST ? 1 - inset : side == Direction.WEST ? inset : 0);
                    float x1 = lx + (side == Direction.EAST ? 1 - inset : side == Direction.WEST ? inset : 1);
                    float z0 = lz + (side == Direction.SOUTH ? 1 - inset : side == Direction.NORTH ? inset : 0);
                    float z1 = lz + (side == Direction.SOUTH ? 1 - inset : side == Direction.NORTH ? inset : 1);
                    if (side.getAxis() == Direction.Axis.Z) {
                        liquidQuad(pass, out, x0, y0, z0, x1, y0, z0, x1, top, z0, x0, top, z0,
                                0, 0, side.getStepZ(), wallColor);
                        mesh.beam(new net.minecraft.world.phys.Vec3(x0, top, z0),
                                new net.minecraft.world.phys.Vec3(x1, top, z0), .016, rimRgb, 215);
                    } else {
                        liquidQuad(pass, out, x0, y0, z0, x0, y0, z1, x0, top, z1, x0, top, z0,
                                side.getStepX(), 0, 0, wallColor);
                        mesh.beam(new net.minecraft.world.phys.Vec3(x0, top, z0),
                                new net.minecraft.world.phys.Vec3(x0, top, z1), .016, rimRgb, 215);
                    }
                }
                if (bubbleIndex++ % 2 == 0) {
                    double phase = (time * (.007 + (bubbleIndex % 3) * .002) + bubbleIndex * .38197) % 1.0;
                    double bx = lx + .2 + .6 * ((.17 + bubbleIndex * .61803) % 1.0);
                    double bz = lz + .2 + .6 * ((.41 + bubbleIndex * .31415) % 1.0);
                    mesh.sparkle(new net.minecraft.world.phys.Vec3(bx, y0 + (top - y0) * phase, bz),
                            .032 * Math.sin(Math.PI * phase), rimRgb);
                }
            }
        });
    }

    private static void liquidQuad(PoseStack.Pose pass, com.mojang.blaze3d.vertex.VertexConsumer out,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz, int color) {
        // Double-sided so the bath reads from outside through cryo_glass and from inside while submerged.
        out.addVertex(pass, x0, y0, z0).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, nx, ny, nz);
        out.addVertex(pass, x1, y1, z1).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, nx, ny, nz);
        out.addVertex(pass, x2, y2, z2).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, nx, ny, nz);
        out.addVertex(pass, x3, y3, z3).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, nx, ny, nz);
        out.addVertex(pass, x3, y3, z3).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, -nx, -ny, -nz);
        out.addVertex(pass, x2, y2, z2).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, -nx, -ny, -nz);
        out.addVertex(pass, x1, y1, z1).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, -nx, -ny, -nz);
        out.addVertex(pass, x0, y0, z0).setColor(color).setUv(.5f, .5f).setOverlay(655360).setLight(FULL_BRIGHT).setNormal(pass, -nx, -ny, -nz);
    }

    private static final class Mesh {
        private float[] data = new float[1024];
        private int size;
        private void vertex(float x, float y, float z, float u, float v, Direction face) {
            if (size + QksCompiledModel.FLOATS_PER_VERTEX > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
            for (float value : new float[]{x / BLOCK, y / BLOCK, z / BLOCK, u / SHEET_SIZE, v / SHEET_SIZE,
                    face.getStepX(), face.getStepY(), face.getStepZ()}) data[size++] = value;
        }
        private CompiledBone bone(String name) {
            return new CompiledBone(name, null, 0, 0, 0, 0, 0, 0, java.util.Arrays.copyOf(data, size));
        }
    }

    private static final class Survey {
        private final Level level;
        private final Cabinet room;
        private final BlockPos origin;
        private final Set<BlockPos> inside = new HashSet<>(), shell = new HashSet<>();
        private final Map<Long, int[]> columns = new HashMap<>();
        private final Map<Integer, Mesh> body = new HashMap<>();
        private final Mesh lamps = new Mesh();
        private float[] low = {0, 0, 0}, high = {BLOCK, BLOCK, BLOCK};

        private Survey(Cabinet room, Level level) {
            this.room = room;
            this.level = level;
            origin = room.getBlockPos();
        }

        private CryoRoomTrim build(long now) {
            fill();
            for (var pos : shell) {
                var state = level.getBlockState(pos);
                boolean wall = state.is(ModBlocks.CRYO_WALL.get()), glass = state.is(ModBlocks.CRYO_GLASS.get());
                if (!wall && !glass) continue;
                for (var face : Direction.values()) {
                    if (!exposed(pos, face)) continue;
                    if (glass) bezel(pos, face);
                    if (face.getAxis().isVertical()) continue;
                    if (exposed(pos, Direction.UP)) crown(pos, face);
                    if (pos.getY() <= origin.getY() + room.roomMin().getY() && !exposed(pos.below(), face)) plinth(pos, face);
                }
                if (wall) for (var x : List.of(Direction.EAST, Direction.WEST)) for (var z : List.of(Direction.NORTH, Direction.SOUTH))
                    if (exposed(pos, x) && exposed(pos, z)) pylon(pos, x, z);
            }
            var bones = new HashMap<Integer, CompiledBone>();
            body.forEach((light, mesh) -> bones.put(light, mesh.bone("trim")));
            var box = new AABB(low[0] / BLOCK, low[1] / BLOCK, low[2] / BLOCK, high[0] / BLOCK, high[1] / BLOCK, high[2] / BLOCK);
            return new CryoRoomTrim(bones, lamps.bone("lamps"), box.move(origin), origin, room.roomMin(), room.roomMax(), columns, now);
        }

        /** The same fill as the server, limited to the bounds that it already reported. */
        private void fill() {
            var bounds = net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(
                    origin.offset(room.roomMin()), origin.offset(room.roomMax()));
            var open = new ArrayDeque<BlockPos>();
            inside.add(room.computerPos());
            open.add(room.computerPos());
            while (!open.isEmpty()) {
                var pos = open.remove();
                for (var side : Direction.values()) {
                    var next = pos.relative(side);
                    if (!bounds.isInside(next) || inside.contains(next) || !level.hasChunkAt(next)
                            || CryoRoomScanner.shell(level.getBlockState(next))) continue;
                    inside.add(next);
                    open.add(next);
                }
            }
            // Snapshot main chamber columns before adding the dry airlock vestibule.
            for (var pos : inside) {
                var span = columns.computeIfAbsent(key(pos.getX(), pos.getZ()), k -> new int[]{pos.getY(), pos.getY()});
                span[0] = Math.min(span[0], pos.getY());
                span[1] = Math.max(span[1], pos.getY());
            }
            inside.addAll(CryoRoomScanner.furniture(level, inside));
            line();
            var doors = new LinkedHashSet<BlockPos>();
            for (var pos : shell) {
                var state = level.getBlockState(pos);
                if (state.is(ModBlocks.CRYO_DOOR.get())) doors.add(CryoDoorBlock.base(pos, state));
            }
            for (var door : doors) inside.addAll(CryoRoomScanner.antechamber(level, door));
            line();
        }
        private void line() {
            shell.clear();
            for (var pos : CryoRoomScanner.casing(inside))
                if (level.hasChunkAt(pos) && CryoRoomScanner.shell(level.getBlockState(pos))) shell.add(pos);
        }

        private boolean exposed(BlockPos pos, Direction face) {
            var next = pos.relative(face);
            return shell.contains(pos) && !shell.contains(next) && !inside.contains(next) && level.hasChunkAt(next)
                    && !level.getBlockState(next).isCollisionShapeFullBlock(level, next);
        }
        private boolean glass(BlockPos pos, Direction face) {
            return level.getBlockState(pos).is(ModBlocks.CRYO_GLASS.get()) && exposed(pos, face);
        }

        private void plinth(BlockPos pos, Direction face) {
            bar(pos, face, 0, 6, 0, 4, ARMOUR);
            bar(pos, face, 6, 7, 0, 3.3f, COPPER);
            bar(pos, face, 7, 10, 0, 2.5f, STEP);
        }

        private void crown(BlockPos pos, Direction face) {
            bar(pos, face, 8, 10, 0, 2, STEP);
            bar(pos, face, 10, 11, 0, 3.3f, BRASS);
            bar(pos, face, 11, 20, 5, 4, ARMOUR);
            bar(pos, face, 13.5f, 15.5f, 0, 4.3f, LAMP);
        }

        private void pylon(BlockPos pos, Direction x, Direction z) {
            float x0 = x == Direction.EAST ? BLOCK - PYLON_IN : -PYLON_OUT, z0 = z == Direction.SOUTH ? BLOCK - PYLON_IN : -PYLON_OUT;
            float width = PYLON_IN + PYLON_OUT;
            var mesh = mesh(pos.relative(x));
            for (var side : Direction.values())
                quad(mesh, pos, x0, 0, z0, x0 + width, BLOCK, z0 + width, side,
                        side.getAxis().isVertical() ? new float[]{56, 48, 64, 56} : new float[]{32, 32, 56, 64});
        }

        /** Each window side that meets a wall gets a raised strip on that wall. */
        private void bezel(BlockPos pos, Direction face) {
            for (var side : Direction.values()) {
                if (side.getAxis() == face.getAxis()) continue;
                var near = pos.relative(side);
                if (glass(near, face) || !exposed(near, face) || !level.getBlockState(near).is(ModBlocks.CRYO_WALL.get())) continue;
                // One direction of each pair runs through the corners of the window.
                var run = face.getAxis().isVertical() ? Direction.Axis.X : face.getClockWise().getAxis();
                boolean lid = side.getAxis() != run;
                float[] from = {0, 0, 0}, to = {BLOCK, BLOCK, BLOCK};
                int depth = face.getAxis().ordinal(), across = side.getAxis().ordinal(), along = run.ordinal();
                boolean out = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                float height = lid ? BEZEL_LID : BEZEL_SIDE;
                from[depth] = out ? BLOCK : -height;
                to[depth] = out ? BLOCK + height : 0;
                boolean up = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                from[across] = up ? BLOCK : -BEZEL;
                to[across] = up ? BLOCK + BEZEL : 0;
                if (lid) {
                    if (!glass(pos.relative(Direction.get(Direction.AxisDirection.NEGATIVE, run)), face)) from[along] -= BEZEL;
                    if (!glass(pos.relative(Direction.get(Direction.AxisDirection.POSITIVE, run)), face)) to[along] += BEZEL;
                }
                var mesh = mesh(pos.relative(face));
                for (var skin : Direction.values())
                    quad(mesh, pos, from[0], from[1], from[2], to[0], to[1], to[2], skin, new float[]{0, 49, 32, 54});
            }
        }

        /**
         * A bar along one block of an outer edge. At a corner the north and south bars run through and the east and west
         * bars stop short, so the two never share the same space.
         */
        private void bar(BlockPos pos, Direction face, float y0, float y1, float in, float out, Skin skin) {
            boolean through = face.getAxis() == Direction.Axis.Z;
            var forward = through ? Direction.EAST : Direction.SOUTH;
            float a0 = -end(pos, face, forward.getOpposite(), through, in, out), a1 = BLOCK + end(pos, face, forward, through, in, out);
            boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            float o0 = positive ? BLOCK - in : -out, o1 = positive ? BLOCK + out : in;
            var mesh = skin == LAMP ? lamps : mesh(pos.relative(face));
            for (var side : Direction.values()) {
                if (side == face.getOpposite() && in == 0) continue;
                boolean lid = side.getAxis().isVertical();
                var area = lid && skin == ARMOUR ? STEP : skin;
                float length = Math.min(area.right - area.left, 2 * (side.getAxis() == forward.getAxis() ? in + out : a1 - a0));
                var uv = new float[]{area.left, area.top, area.left + length, area.bottom};
                if (through) quad(mesh, pos, a0, y0, o0, a1, y1, o1, side, uv);
                else quad(mesh, pos, o0, y0, a0, o1, y1, a1, side, uv);
            }
        }
        private float end(BlockPos pos, Direction face, Direction way, boolean through, float in, float out) {
            if (shell.contains(pos.relative(way).relative(face))) return through ? in : -out;
            return exposed(pos, way) ? through ? out : -in : 0;
        }

        private Mesh mesh(BlockPos lit) { return body.computeIfAbsent(LevelRenderer.getLightCoords(level, lit), light -> new Mesh()); }

        private void quad(Mesh mesh, BlockPos pos, float x0, float y0, float z0, float x1, float y1, float z1, Direction side, float[] uv) {
            float x = BLOCK * (pos.getX() - origin.getX()), y = BLOCK * (pos.getY() - origin.getY()), z = BLOCK * (pos.getZ() - origin.getZ());
            float[] from = {x + x0, y + y0, z + z0}, to = {x + x1, y + y1, z + z1};
            for (int i = 0; i < 3; i++) {
                low[i] = Math.min(low[i], from[i]);
                high[i] = Math.max(high[i], to[i]);
            }
            int depth = side.getAxis().ordinal();
            // The long side of a horizontal face carries the length of the texture.
            int across = depth == 0 || depth == 1 && z1 - z0 > x1 - x0 ? 2 : 0, up = depth == 1 ? 2 - across : 1;
            float[] at = new float[3];
            at[depth] = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? to[depth] : from[depth];
            for (int i = 0; i < 4; i++) {
                boolean right = i == 1 || i == 2, bottom = i >= 2;
                at[across] = right ? to[across] : from[across];
                at[up] = bottom ? from[up] : to[up];
                mesh.vertex(at[0], at[1], at[2], right ? uv[2] : uv[0], bottom ? uv[3] : uv[1], side);
            }
        }
    }
}
