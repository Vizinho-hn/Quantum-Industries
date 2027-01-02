package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bounded flood fill behind a cabinet console. Any sealed shape is a room. The fill never crosses a shell block
 * and never loads a chunk. Edges and corners of the shell are free because heat only enters through faces.
 */
public final class CryoRoomScanner {
    public static final int MIN_INTERIOR = 27, MAX_INTERIOR = 4096;
    private static final int MAX_VESTIBULE = 6 * 6 * 4, SIGHT = 128;

    public enum Fault { NONE, NO_ROOM, TOO_SMALL, ROOM_TOO_LARGE, BREACH, UNLOADED, NO_CORE, AMBIGUOUS, PORTS, ACCESS }

    /** Heat is the ambient gain in hundredths of a cooling unit, before the climate is applied. */
    public record Room(BlockPos core, int volume, BlockPos min, BlockPos max, int heat, int fins,
            List<BlockPos> shell, List<BlockPos> doors, List<BlockPos> racks, List<BlockPos> exchangers,
            int misplaced, List<BlockPos> hatches, BlockPos socket, List<BlockPos> plates, Set<BlockPos> interior) {}

    /** Interior and doors of the sealed vestibule on one side of a door. Empty when there is none. */
    private record Vestibule(Set<BlockPos> inside, Set<BlockPos> doors) {
        static final Vestibule NONE = new Vestibule(Set.of(), Set.of());
    }

    /** Dedicated is true once the fill has touched a block that only a free room uses. */
    public record Result(Fault fault, BlockPos where, boolean dedicated, Room room) {
        public boolean sealed() { return fault == Fault.NONE; }
    }

    private CryoRoomScanner() {}

    public static boolean dedicated(BlockState state) {
        return state.is(ModBlocks.CRYO_WALL.get()) || state.is(ModBlocks.CRYO_GLASS.get())
                || state.is(ModBlocks.CRYO_DOOR.get()) || state.is(ModBlocks.CRYO_HEAT_EXCHANGER.get());
    }

    /**
     * Cryogenic walls are the structure and glass is optional. Invar frames and common glass belong to the ready-made
     * plans only. Memory racks also seal a wall. The fill decides separately whether they stand inside.
     */
    public static boolean shell(BlockState state) {
        return dedicated(state) || state.is(ModBlocks.CABINET_CONSOLE.get()) || state.getBlock() instanceof HatchBlock
                || state.is(ModBlocks.DATA_SOCKET.get()) || state.is(ModBlocks.COOLING_FIN.get())
                || state.is(ModBlocks.MEMORY_RACK.get());
    }

    private static int gain(BlockState state) {
        if (state.is(ModBlocks.CRYO_WALL.get()) || state.is(ModBlocks.CRYO_HEAT_EXCHANGER.get())) return 2;
        if (state.is(ModBlocks.CRYO_DOOR.get())) return 3;
        if (state.is(ModBlocks.CRYO_GLASS.get())) return 4;
        if (state.is(ModBlocks.COOLING_FIN.get()) || state.is(ModBlocks.MEMORY_RACK.get())) return 10;
        return 5;
    }

    /** Solid furniture is tolerated inside, but it does not insulate a wall. */
    private static boolean foreign(Level level, BlockPos pos, BlockState state) {
        return !state.is(ModBlocks.QUANTUM_COMPUTER.get()) && !state.is(ModBlocks.DATA_BUS.get())
                && state.isCollisionShapeFullBlock(level, pos);
    }

    public static Result scan(Level level, BlockPos console, Direction front, UUID owner) {
        var start = console.relative(front.getOpposite());
        // The ready-made plans put the console at floor level, so their first open block is one step higher.
        if (level.hasChunkAt(start) && blocked(level, start)) start = start.above();
        if (!level.hasChunkAt(start)) return fail(Fault.UNLOADED, start, false);
        if (blocked(level, start)) return fail(Fault.NO_ROOM, start, false);
        var inside = new LinkedHashSet<BlockPos>();
        var shell = new LinkedHashSet<BlockPos>();
        var solids = new LinkedHashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        boolean dedicated = false;
        BlockPos core = null;
        inside.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            var pos = open.remove();
            if (level.getBlockState(pos).is(ModBlocks.QUANTUM_COMPUTER.get())) {
                if (core != null) return fail(Fault.AMBIGUOUS, pos, dedicated);
                core = pos;
            }
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (inside.contains(next) || shell.contains(next) || solids.contains(next)) continue;
                if (!level.isInWorldBounds(next)) return fail(Fault.BREACH, next, dedicated);
                if (!level.hasChunkAt(next)) return fail(Fault.UNLOADED, next, dedicated);
                var state = level.getBlockState(next);
                if (shell(state)) {
                    shell.add(next);
                    dedicated |= dedicated(state);
                    continue;
                }
                if (foreign(level, next, state)) { solids.add(next); continue; }
                if (inside.size() >= MAX_INTERIOR)
                    return escaped(level, next) ? fail(Fault.BREACH, gap(level, inside), dedicated)
                            : fail(Fault.ROOM_TOO_LARGE, next, dedicated);
                inside.add(next);
                open.add(next);
            }
        }
        for (var pos : solids) if (!enclosed(level, pos, inside, solids)) return fail(Fault.BREACH, pos, dedicated);
        var racks = new ArrayList<BlockPos>();
        int volume = inside.size() + solids.size(), heat = 0;
        for (var pos : shell) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.MEMORY_RACK.get())) {
                racks.add(pos);
                // A rack standing inside is cold on every side. Only a rack used as a wall lets heat in.
                if (enclosed(level, pos, inside, solids)) { volume++; continue; }
            }
            heat += gain(state);
        }
        if (volume < MIN_INTERIOR) return fail(Fault.TOO_SMALL, start, dedicated);
        if (volume > MAX_INTERIOR) return fail(Fault.ROOM_TOO_LARGE, start, dedicated);
        if (core == null) return fail(Fault.NO_CORE, start, dedicated);
        return inspect(level, owner, core, volume, heat, inside, solids, shell, racks, dedicated);
    }

    private static Result inspect(Level level, UUID owner, BlockPos core, int volume, int heat, Set<BlockPos> inside,
            Set<BlockPos> solids, Set<BlockPos> shell, List<BlockPos> racks, boolean dedicated) {
        var doors = new LinkedHashSet<BlockPos>();
        var exchangers = new ArrayList<BlockPos>();
        var hatches = new ArrayList<BlockPos>();
        BlockPos socket = null;
        int fins = 0, misplaced = 0;
        boolean power = false, cold = false;
        for (var pos : shell) {
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.COOLING_FIN.get())) fins++;
            else if (state.is(ModBlocks.CRYO_HEAT_EXCHANGER.get())) {
                // The coil has to touch the room and the fan has to blow out of it.
                var out = state.getValue(CryoHeatExchangerBlock.FACING);
                if (inside.contains(pos.relative(out.getOpposite())) && !inside.contains(pos.relative(out))) exchangers.add(pos);
                else misplaced++;
            } else if (state.is(ModBlocks.CRYO_DOOR.get())) doors.add(CryoDoorBlock.base(pos, state));
            else if (state.is(ModBlocks.DATA_SOCKET.get())) {
                if (socket == null) socket = pos;
            } else if (level.getBlockEntity(pos) instanceof ServiceHatch hatch && !hatch.isRemoved()) {
                if (!hatch.accessible(owner)) return fail(Fault.ACCESS, pos, dedicated);
                if (inside.contains(pos.relative(hatch.face()))) continue;
                power |= hatch.type() == HatchBlock.Type.FE_INLET;
                cold |= hatch.type() == HatchBlock.Type.CRYOGENIC_INLET;
                hatches.add(pos);
            }
        }
        if (!power || !cold) return fail(Fault.PORTS, core, dedicated);
        int x = core.getX(), y = core.getY(), z = core.getZ(), farX = x, farY = y, farZ = z;
        for (var pos : inside) {
            x = Math.min(x, pos.getX());
            y = Math.min(y, pos.getY());
            z = Math.min(z, pos.getZ());
            farX = Math.max(farX, pos.getX());
            farY = Math.max(farY, pos.getY());
            farZ = Math.max(farZ, pos.getZ());
        }
        return new Result(Fault.NONE, null, dedicated, new Room(core, volume, new BlockPos(x, y, z),
                new BlockPos(farX, farY, farZ), heat, fins, List.copyOf(shell), List.copyOf(doors), List.copyOf(racks),
                List.copyOf(exchangers), misplaced, List.copyOf(hatches), socket, plates(level, inside, solids, doors),
                Set.copyOf(inside)));
    }

    /** Walls around the interior and its vestibules, with the edges and corners that the fill itself ignores. */
    private static List<BlockPos> plates(Level level, Set<BlockPos> inside, Set<BlockPos> solids, Set<BlockPos> doors) {
        var found = new LinkedHashSet<BlockPos>();
        var cells = new LinkedHashSet<>(inside);
        cells.addAll(solids);
        for (var door : doors) cells.addAll(antechamber(level, door));
        cells.addAll(furniture(level, cells));
        for (var pos : casing(cells))
            if (level.hasChunkAt(pos) && level.getBlockState(pos).is(ModBlocks.CRYO_WALL.get())) found.add(pos);
        return List.copyOf(found);
    }

    /** Racks standing in the room. The wall behind them belongs to the room too, although the fill never reaches it. */
    public static Set<BlockPos> furniture(Level level, Set<BlockPos> cells) {
        var found = new LinkedHashSet<BlockPos>();
        for (var pos : cells) for (var side : Direction.values()) {
            var next = pos.relative(side);
            if (!cells.contains(next) && !found.contains(next) && level.hasChunkAt(next)
                    && level.getBlockState(next).is(ModBlocks.MEMORY_RACK.get()) && enclosed(level, next, cells, Set.of())) found.add(next);
        }
        return found;
    }

    /** Every position touching these cells by a face, an edge or a corner. */
    public static Set<BlockPos> casing(Set<BlockPos> cells) {
        var found = new LinkedHashSet<BlockPos>();
        for (var pos : cells) {
            boolean surface = false;
            for (var side : Direction.values()) surface |= !cells.contains(pos.relative(side));
            if (!surface) continue;
            for (var near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)))
                if (!cells.contains(near)) found.add(near.immutable());
        }
        return found;
    }

    /** Interior of the sealed vestibule next to a door, or an empty set. */
    public static Set<BlockPos> antechamber(Level level, BlockPos door) {
        var state = level.getBlockState(door);
        if (!state.is(ModBlocks.CRYO_DOOR.get())) return Set.of();
        var front = state.getValue(CryoDoorBlock.FACING);
        var cells = new LinkedHashSet<>(vestibule(level, door.relative(front)).inside());
        cells.addAll(vestibule(level, door.relative(front.getOpposite())).inside());
        return cells;
    }

    /** Cheap steady state check. It reads the remembered positions only and never walks the interior. */
    public static Result verify(Level level, Room room, UUID owner) {
        for (var pos : room.shell()) {
            if (!level.hasChunkAt(pos)) return fail(Fault.UNLOADED, pos, true);
            if (!shell(level.getBlockState(pos))) return fail(Fault.BREACH, pos, true);
        }
        for (var pos : room.hatches()) {
            if (!(level.getBlockEntity(pos) instanceof ServiceHatch hatch) || hatch.isRemoved()) return fail(Fault.PORTS, pos, true);
            if (!hatch.accessible(owner)) return fail(Fault.ACCESS, pos, true);
        }
        if (!level.hasChunkAt(room.core())) return fail(Fault.UNLOADED, room.core(), true);
        if (!level.getBlockState(room.core()).is(ModBlocks.QUANTUM_COMPUTER.get())) return fail(Fault.NO_CORE, room.core(), true);
        return new Result(Fault.NONE, null, true, room);
    }

    /** The other doors of a sealed vestibule touching this door. A chamber with a computer is never a vestibule. */
    public static List<BlockPos> partners(Level level, BlockPos door) {
        var state = level.getBlockState(door);
        if (!state.is(ModBlocks.CRYO_DOOR.get())) return List.of();
        var front = state.getValue(CryoDoorBlock.FACING);
        var found = new LinkedHashSet<BlockPos>();
        for (var side : List.of(front, front.getOpposite())) found.addAll(vestibule(level, door.relative(side)).doors());
        found.remove(door);
        return List.copyOf(found);
    }

    private static Vestibule vestibule(Level level, BlockPos start) {
        if (!level.hasChunkAt(start) || blocked(level, start)) return Vestibule.NONE;
        var inside = new LinkedHashSet<BlockPos>();
        var doors = new LinkedHashSet<BlockPos>();
        var open = new ArrayDeque<BlockPos>();
        inside.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            var pos = open.remove();
            if (level.getBlockState(pos).is(ModBlocks.QUANTUM_COMPUTER.get())) return Vestibule.NONE;
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (inside.contains(next)) continue;
                if (!level.isInWorldBounds(next) || !level.hasChunkAt(next)) return Vestibule.NONE;
                var state = level.getBlockState(next);
                if (state.is(ModBlocks.CRYO_DOOR.get())) doors.add(CryoDoorBlock.base(next, state));
                if (shell(state)) continue;
                if (foreign(level, next, state) || inside.size() >= MAX_VESTIBULE) return Vestibule.NONE;
                inside.add(next);
                open.add(next);
            }
        }
        return new Vestibule(inside, doors);
    }

    private static boolean blocked(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return shell(state) || foreign(level, pos, state);
    }

    private static boolean enclosed(Level level, BlockPos part, Set<BlockPos> inside, Set<BlockPos> solids) {
        for (var side : Direction.values()) {
            var pos = part.relative(side);
            if (!inside.contains(pos) && !solids.contains(pos) && !framed(level, pos)) return false;
        }
        return true;
    }

    /** From a block inside a sealed room every straight line ends at the shell. */
    private static boolean escaped(Level level, BlockPos from) {
        for (var side : Direction.values()) {
            boolean hit = false;
            for (int i = 1; i <= SIGHT && !hit; i++) {
                var pos = from.relative(side, i);
                if (!level.isInWorldBounds(pos) || !level.hasChunkAt(pos)) break;
                hit = shell(level.getBlockState(pos));
            }
            if (!hit) return true;
        }
        return false;
    }

    /** First opening framed by the shell on two sides and at the top or bottom. Falls back to the farthest block. */
    private static BlockPos gap(Level level, Set<BlockPos> inside) {
        BlockPos last = null;
        for (var pos : inside) {
            last = pos;
            for (var axis : Direction.Axis.values()) {
                if (!inside.contains(pos.relative(axis, 1)) || !inside.contains(pos.relative(axis, -1))) continue;
                int pairs = 0, edges = 0;
                for (var other : Direction.Axis.values()) {
                    if (other == axis) continue;
                    boolean low = framed(level, pos.relative(other, -1)), high = framed(level, pos.relative(other, 1));
                    if (low && high) pairs++;
                    if (low || high) edges++;
                }
                if (pairs > 0 && edges == 2) return pos;
            }
        }
        return last;
    }
    private static boolean framed(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && shell(level.getBlockState(pos));
    }

    private static Result fail(Fault fault, BlockPos where, boolean dedicated) {
        return new Result(fault, where.immutable(), dedicated, null);
    }
}
