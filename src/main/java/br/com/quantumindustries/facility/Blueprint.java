package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** A server-authored list of actual blocks. X is right, Z goes away from the viewer, SOUTH is the front. */
public final class Blueprint {
    public enum Fault { OK, MISSING, OCCUPIED, TURN, UNLOADED, BORDER, ACCESS, PART }
    public record Cell(BlockPos pos, Block block, Direction face, boolean optional, int layer, int section) {
        public BlockState state() {
            var placed = block.defaultBlockState();
            if (face == null) return placed;
            return placed.setValue(block instanceof CryoHeatExchangerBlock ? CryoHeatExchangerBlock.FACING : HORIZONTAL_FACING, face);
        }
        public Fault test(Level level) {
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return Fault.BORDER;
            if (!level.hasChunkAt(pos)) return Fault.UNLOADED;
            var state = level.getBlockState(pos);
            if (state.isAir()) return block == Blocks.AIR || optional ? Fault.OK : Fault.MISSING;
            if (!state.is(block)) return Fault.OCCUPIED;
            if (face != null) {
                var prop = block instanceof CryoHeatExchangerBlock ? CryoHeatExchangerBlock.FACING : HORIZONTAL_FACING;
                if (state.getValue(prop) != face) return Fault.TURN;
            }
            return Fault.OK;
        }
    }

    public static final class Survey {
        private int matched, faults, fins, failed;
        private Map<Integer, EnumMap<HatchBlock.Type, ServiceHatch>> groups;

        public boolean intact(int section) { return (failed & 1 << section) == 0; }
        public ServiceHatch port(int section, HatchBlock.Type type) {
            var group = groups == null ? null : groups.get(section);
            return group == null ? null : group.get(type);
        }
        private void add(Cell cell, ServiceHatch hatch) {
            parts.computeIfAbsent(hatch.type(), key -> new ArrayList<>()).add(hatch);
            if (cell.section == 0) return;
            if (groups == null) groups = new LinkedHashMap<>();
            groups.computeIfAbsent(cell.section, k -> new EnumMap<>(HatchBlock.Type.class)).put(hatch.type(), hatch);
        }
        private Cell problem;
        private Fault fault = Fault.OK;
        private final Map<HatchBlock.Type, List<ServiceHatch>> parts = new EnumMap<>(HatchBlock.Type.class);
        private void fault(Cell cell, Fault why) {
            faults++;
            failed |= 1 << cell.section;
            if (problem == null) { problem = cell; fault = why; }
        }
        /** A sealed free-form room stands in for the whole plan. */
        static Survey sealed(int matched, int fins, List<ServiceHatch> hatches) {
            var report = new Survey();
            report.matched = matched;
            report.fins = fins;
            for (var hatch : hatches) report.parts.computeIfAbsent(hatch.type(), key -> new ArrayList<>()).add(hatch);
            return report;
        }
        /** A free-form room has no planned cell to point at. Its console reports the position itself. */
        static Survey unsealed() {
            var report = new Survey();
            report.faults = 1;
            return report;
        }
        public boolean ready() { return faults == 0; }
        public int matched() { return matched; }
        public int faults() { return faults; }
        public int fins() { return fins; }
        public Cell problem() { return problem; }
        public Fault fault() { return fault; }
        public List<ServiceHatch> all(HatchBlock.Type kind) { return parts.getOrDefault(kind, List.of()); }
        public ServiceHatch port(HatchBlock.Type kind) {
            var list = all(kind);
            return list.isEmpty() ? null : list.getFirst();
        }
    }

    public static final class Builder {
        private final BlockPos base;
        private final Direction front;
        private final Map<BlockPos, Cell> cells = new LinkedHashMap<>();
        private final int width, depth, height, shift;
        private int section;
        /** Section zero is always the common structure. Other sections can be surveyed independently. */
        public void section(int index) {
            if (index < 0 || index > 30) throw new IllegalArgumentException("Section index");
            section = index;
        }
        public Builder(BlockPos base, Direction front, int size, int height) {
            this(base, front, size, size, height, 0);
        }
        public Builder(BlockPos base, Direction front, int width, int depth, int height, int shift) {
            this.base = base.immutable();
            this.front = front;
            this.width = width;
            this.depth = depth;
            this.height = height;
            this.shift = shift;
        }
        public BlockPos at(int x, int y, int z) {
            return base.relative(front.getCounterClockWise(), x).above(y).relative(front.getOpposite(), z);
        }
        public Direction turn(Direction local) {
            return switch (local) {
                case SOUTH -> front;
                case NORTH -> front.getOpposite();
                case EAST -> front.getCounterClockWise();
                case WEST -> front.getClockWise();
                default -> throw new IllegalArgumentException("Port must be horizontal");
            };
        }
        public void add(int x, int y, int z, Block block) { add(x, y, z, block, null, false); }
        public void add(int x, int y, int z, Block block, Direction local) { add(x, y, z, block, local, false); }
        public void extra(int x, int y, int z, Block block) { add(x, y, z, block, null, true); }
        public void extra(int x, int y, int z, Block block, Direction local) { add(x, y, z, block, local, true); }
        public void air(int x, int y, int z) { add(x, y, z, Blocks.AIR); }
        private void add(int x, int y, int z, Block block, Direction local, boolean optional) {
            if (x < -width / 2 || x > width / 2 || z + shift < 0 || z + shift >= depth || y < 0 || y >= height)
                throw new IllegalArgumentException("Outside plan " + x + "," + y + "," + z);
            var p = at(x, y, z);
            var cell = new Cell(p, block, local == null ? null : turn(local), optional, y, section);
            if (base.equals(p) || cells.putIfAbsent(p, cell) != null) throw new IllegalArgumentException("Duplicate " + p);
        }
        public boolean free(int x, int y, int z) {
            BlockPos p = at(x, y, z);
            return !base.equals(p) && !cells.containsKey(p);
        }
        public Blueprint build() { return new Blueprint(this); }
    }

    private final BlockPos base;
    private final List<Cell> cells;
    private final Map<Block, Integer> bill;
    private final int sizeX, sizeZ, height, required, sockets;
    private Blueprint(Builder builder) {
        base = builder.base;
        sizeX = builder.width;
        sizeZ = builder.depth;
        height = builder.height;
        cells = builder.cells.values().stream().sorted(Comparator.comparingInt(Cell::layer)).toList();
        var materials = new LinkedHashMap<Block, Integer>();
        int total = 0, upgrades = 0;
        for (Cell cell : cells) {
            if (cell.block == Blocks.AIR) continue;
            if (cell.optional) { upgrades++; continue; }
            total++;
            materials.merge(cell.block, 1, Integer::sum);
        }
        bill = Collections.unmodifiableMap(materials);
        required = total;
        sockets = upgrades;
    }
    public int width() { return sizeX; }
    public int depth() { return sizeZ; }
    public int height() { return height; }
    public int required() { return required; }
    public int sockets() { return sockets; }
    public Map<Block, Integer> materials() { return bill; }
    public List<Cell> cells() { return cells; }

    public Survey scan(ServerLevel level, UUID owner) {
        var report = new Survey();
        for (Cell cell : cells) {
            Fault fault = cell.test(level);
            if (fault != Fault.OK) { report.fault(cell, fault); continue; }
            if (cell.block == Blocks.AIR || cell.optional && level.isEmptyBlock(cell.pos)) continue;
            if (cell.block instanceof HatchBlock) {
                if (!(level.getBlockEntity(cell.pos) instanceof ServiceHatch hatch) || hatch.isRemoved()) {
                    report.fault(cell, Fault.PART);
                    continue;
                }
                if (!hatch.accessible(owner)) {
                    report.fault(cell, Fault.ACCESS);
                    continue;
                }
                if (cell.section != 0 && !level.isPositionEntityTicking(cell.pos)) {
                    report.fault(cell, Fault.UNLOADED);
                    continue;
                }
                report.add(cell, hatch);
            }
            if (cell.block == ModBlocks.COOLING_FIN.get()) report.fins++;
            if (!cell.optional) report.matched++;
        }
        return report;
    }

    /** Caller authorizes the console. Recheck each destination, the actual stack and protection events separately. */
    public int build(ServerPlayer user, int layer, boolean optional, int limit) {
        var level = user.level();
        if (!user.mayBuild() || user.isSpectator() || user.distanceToSqr(base.getCenter()) > 64
                || !level.hasChunkAt(base) || !level.mayInteract(user, base)
                || !(level.getBlockEntity(base) instanceof Facility core) || core.plan() != this || !core.canUse(user)) return 0;
        var inv = user.getInventory();
        int made = 0;
        for (Cell cell : cells) {
            if (made >= limit || !core.canUse(user) || core.plan() != this) break;
            if (cell.layer != layer || cell.optional != optional || cell.block == Blocks.AIR) continue;
            int slot = user.isCreative() ? -1 : inv.findSlotMatchingItem(new ItemStack(cell.block));
            if (place(user, core, cell, inv, slot, user.isCreative())) made++;
        }
        if (made > 0) {
            inv.setChanged();
            level.playSound(null, base, net.minecraft.sounds.SoundEvents.COPPER_PLACE,
                    net.minecraft.sounds.SoundSource.BLOCKS, .8f, 1.2f);
        }
        return made;
    }

    /** Both building modes pay only for a successful placement. A protection hook may change any of these objects. */
    boolean place(ServerPlayer user, Facility core, Cell cell, Container source, int slot, boolean creative) {
        ServerLevel level = user.level();
        BlockPos pos = cell.pos;
        if (core.plan() != this || cell.block == Blocks.AIR || !level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos) || !level.isEmptyBlock(pos)) return false;
        boolean door = cell.block instanceof CryoDoorBlock;
        if (door && (!level.isInWorldBounds(pos.above()) || !level.isEmptyBlock(pos.above()))) return false;
        var cost = new ItemStack(cell.block);
        if (cost.isEmpty() || !level.mayInteract(user, pos) || !user.mayUseItemAt(pos, Direction.UP, cost)
                || !available(user, core, source, slot, cost, creative)) return false;
        var state = door ? cell.state() : Block.updateFromNeighbourShapes(cell.state(), level, pos);
        if (!state.is(cell.block) || !level.isUnobstructed(state, pos, CollisionContext.empty())
                || (!door && !state.canSurvive(level, pos))) return false;
        var old = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_CLIENTS)) return false;
        if (door) {
            var upper = state.setValue(CryoDoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER);
            level.setBlock(pos.above(), upper, Block.UPDATE_CLIENTS);
        }
        if (EventHooks.onBlockPlace(user, old, Direction.UP) || cell.test(level) != Fault.OK
                || !level.getBlockState(pos).is(cell.block) || !available(user, core, source, slot, cost, creative)) {
            if (door && level.getBlockState(pos.above()).is(cell.block))
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
            old.restore();
            return false;
        }
        if (!creative) {
            source.removeItem(slot, 1);
            source.setChanged();
        }
        if (!door) cell.block.setPlacedBy(level, pos, state, user, cost);
        level.updateNeighborsAt(pos, cell.block);
        if (door) level.updateNeighborsAt(pos.above(), cell.block);
        return true;
    }

    private boolean available(ServerPlayer user, Facility core, Container source, int slot, ItemStack cost, boolean creative) {
        if (core.isRemoved() || core.plan() != this || core.getLevel() != user.level()) return false;
        if (source == user.getInventory()) {
            if (!core.canUse(user)) return false;
        } else if (!core.crew().authorized(user, source, creative)) return false;
        return creative ? user.isCreative() : slot >= 0 && slot < source.getContainerSize()
                && ItemStack.isSameItemSameComponents(cost, source.getItem(slot));
    }
}
