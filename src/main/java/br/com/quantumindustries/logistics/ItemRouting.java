package br.com.quantumindustries.logistics;

import br.com.quantumindustries.production.ProductionPort;

import br.com.quantumindustries.block.entity.BellowsAlloyKilnBlockEntity;
import br.com.quantumindustries.block.entity.BellowsBrazierBlockEntity;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.JawCrusherBlock;
import br.com.quantumindustries.block.entity.JawCrusherBlockEntity;
import br.com.quantumindustries.block.entity.ManualGrainMillBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalSawmillBlockEntity;
import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.PneumaticTubeBlockEntity;
import br.com.quantumindustries.block.entity.SettlingVatBlockEntity;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-only inventory bridge. A packet is removed from its origin exactly once. */
public final class ItemRouting {
    private ItemRouting() {}

    public static BlockEntity endpointEntity(BlockGetter level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) return entity;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof JawCrusherBlock ? JawCrusherBlock.machineAt(level, pos, state) : null;
    }

    public static boolean isEndpoint(BlockGetter level, BlockPos pos) {
        return isEndpoint(endpointEntity(level, pos));
    }

    private static boolean isEndpoint(BlockEntity entity) {
        return entity instanceof ProductionPort || entity instanceof MechanicalConveyorBlockEntity || entity instanceof ElectricSawmillBlockEntity || entity instanceof PneumaticTubeBlockEntity
                || entity instanceof GravitationalSorterBlockEntity
                || entity instanceof ElectromechanicalPressBlockEntity
                || entity instanceof JawCrusherBlockEntity
                || entity instanceof WireDrawingBenchBlockEntity
                || entity instanceof ElectricAlloySmelterBlockEntity
                || entity instanceof ElectricFurnaceBlockEntity
                || entity instanceof BellowsAlloyKilnBlockEntity
                || entity instanceof BellowsBrazierBlockEntity
                || entity instanceof MechanicalSawmillBlockEntity
                || entity instanceof ManualGrainMillBlockEntity
                || entity instanceof SteamBoilerBlockEntity
                || entity instanceof CombustionGeneratorBlockEntity
                || entity instanceof ThermalGeneratorBlockEntity
                || entity instanceof BiofuelMachineBlockEntity machine && !machine.generator()
                || entity instanceof SettlingVatBlockEntity
                || entity instanceof Container;
    }

    public static boolean canExtractFrom(BlockGetter level, BlockPos pos, Direction face) {
        var state = level.getBlockState(pos);
        var endpoint = endpointEntity(level, pos);
        return MachineFaces.effective(endpoint, MachineFaces.Medium.ITEMS, face).allowsOutput()
                && (!(state.getBlock() instanceof JawCrusherBlock) || JawCrusherBlock.isOutputPort(state, face));
    }

    private static ItemStack previewStack(ItemStack stack, int maximum) {
        return stack.isEmpty() ? ItemStack.EMPTY
                : stack.copyWithCount(Math.min(maximum, stack.getCount()));
    }

    private static boolean insertLoop(ItemStack packet, Predicate<ItemStack> inserter) {
        int before = packet.getCount();
        while (!packet.isEmpty() && inserter.test(packet)) {}
        return packet.getCount() != before;
    }

    public static ItemStack preview(ServerLevel level, BlockPos pos, int maximum) {
        if (!level.hasChunkAt(pos) || maximum <= 0) return ItemStack.EMPTY;
        BlockEntity blockEntity = endpointEntity(level, pos);
        if (blockEntity instanceof br.com.quantumindustries.orders.WorkCell cell && cell.reservedForDesk())
            return ItemStack.EMPTY;
        if (blockEntity instanceof ProductionPort machine) return previewStack(machine.product(), maximum);
        if (blockEntity instanceof ElectricSawmillBlockEntity saw) return previewStack(saw.previewOutput(), maximum);
        if (blockEntity instanceof MechanicalSawmillBlockEntity saw) return previewStack(saw.output(), maximum);
        if (blockEntity instanceof ElectromechanicalPressBlockEntity press) {
            return previewStack(press.output(), maximum);
        }
        if (blockEntity instanceof JawCrusherBlockEntity crusher) {
            return JawCrusherBlock.isOutputPort(level.getBlockState(pos), null)
                    ? previewStack(crusher.output(), maximum) : ItemStack.EMPTY;
        }
        if (blockEntity instanceof WireDrawingBenchBlockEntity wireBench) {
            return previewStack(wireBench.output(), maximum);
        }
        if (blockEntity instanceof ElectricFurnaceBlockEntity furnace) return previewStack(furnace.output(), maximum);
        if (blockEntity instanceof ElectricAlloySmelterBlockEntity smelter) {
            return previewStack(smelter.output(), maximum);
        }
        if (blockEntity instanceof BellowsAlloyKilnBlockEntity kiln) {
            return previewStack(kiln.output(), maximum);
        }
        if (blockEntity instanceof BellowsBrazierBlockEntity brazier) {
            return previewStack(brazier.output(), maximum);
        }
        if (blockEntity instanceof ManualGrainMillBlockEntity mill) {
            return previewStack(mill.output(), maximum);
        }
        if (blockEntity instanceof BiofuelMachineBlockEntity vat) return previewStack(vat.residue(), maximum);
        if (blockEntity instanceof SettlingVatBlockEntity vat) {
            return previewStack(vat.outputPreview(), maximum);
        }
        if (blockEntity instanceof ThermalGeneratorBlockEntity generator) return generator.bucketPreview(maximum);
        if (blockEntity instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                // Extract the furnace product, not its fuel or unprocessed ingredients.
                if (blockEntity instanceof AbstractFurnaceBlockEntity && i != 2) continue;
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty()) return previewStack(stack, maximum);
            }
        }
        return ItemStack.EMPTY;
    }

    /** Select a source slot only after checking the destination, without removing rejected items. */
    public static ItemStack extractMatching(ServerLevel level, BlockPos pos, int maximum, Predicate<ItemStack> accepted) {
        if (!level.hasChunkAt(pos) || maximum <= 0) return ItemStack.EMPTY;
        var entity = endpointEntity(level, pos);
        if (entity instanceof ProductionPort machine) return machine.takeMatching(maximum, accepted);
        if (entity instanceof ElectricSawmillBlockEntity sawmill) return sawmill.extractMatchingOutput(maximum, accepted);
        if (entity instanceof Container container) {
            ItemStack lastRejected = ItemStack.EMPTY;
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (entity instanceof AbstractFurnaceBlockEntity && i != 2) continue;
                ItemStack candidate = previewStack(container.getItem(i), maximum);
                if (candidate.isEmpty() || ItemStack.matches(candidate, lastRejected)) continue;
                if (!accepted.test(candidate)) {
                    lastRejected = candidate;
                    continue;
                }
                ItemStack taken = container.removeItem(i, candidate.getCount());
                container.setChanged();
                return taken;
            }
            return ItemStack.EMPTY;
        }
        ItemStack candidate = preview(level, pos, maximum);
        return !candidate.isEmpty() && accepted.test(candidate) ? extract(level, pos, maximum) : ItemStack.EMPTY;
    }

    private static final Direction[] SIDES = Direction.values();
    private static final int MAX_TUBES = 256;

    public enum Blockage { NONE, NO_EXIT, REJECTED, OCCUPIED, LIMIT }

    /** A line with its outlet closed can still stage one packet per tube. */
    public record Route(Direction next, Blockage blockage) {
        private static final Route WAIT = new Route(null, Blockage.NO_EXIT);
        private static final Route REJECTED = new Route(null, Blockage.REJECTED);
        private static final Route LIMIT = new Route(null, Blockage.LIMIT);
        public boolean rejected() { return blockage == Blockage.REJECTED; }
    }

    public static boolean hasAcceptingRoute(ServerLevel level, BlockPos start, Direction inlet, ItemStack candidate) {
        return route(level, start, inlet, candidate, 0).next() != null;
    }

    /** One BFS per routing decision. Prefer the closest accepting endpoint, rotating equal-length exits. */
    public static Route route(ServerLevel level, BlockPos start, Direction inlet, ItemStack candidate, int cursor) {
        if (candidate.isEmpty() || !level.hasChunkAt(start)
                || !(level.getBlockEntity(start) instanceof PneumaticTubeBlockEntity first)) return Route.WAIT;
        record Step(PneumaticTubeBlockEntity tube, Direction inlet, Direction exit, boolean occupied) {}
        var queue = new java.util.ArrayDeque<Step>();
        var seen = new java.util.HashSet<BlockPos>();
        queue.add(new Step(first, inlet, null, false));
        seen.add(start);
        boolean foundEndpoint = false;
        boolean truncated = false;
        Direction staging = null;
        Direction waiting = null;
        while (!queue.isEmpty()) {
            var step = queue.removeFirst();
            var tube = step.tube();
            boolean deadEnd = true;
            for (int i = 0; i < SIDES.length; i++) {
                Direction side = SIDES[Math.floorMod(cursor + i, SIDES.length)];
                if (side == step.inlet() || !tube.connectionMode(side).allowsOutput()) continue;
                BlockPos next = tube.getBlockPos().relative(side);
                if (!level.hasChunkAt(next)) continue;
                Direction from = side.getOpposite();
                Direction exit = step.exit() == null ? side : step.exit();
                var target = endpointEntity(level, next);
                if (target instanceof PneumaticTubeBlockEntity neighbor) {
                    if (!neighbor.connectionMode(from).allowsInput()) continue;
                    deadEnd = false;
                    if (seen.contains(next)) continue;
                    if (seen.size() >= MAX_TUBES) {
                        truncated = true;
                        continue;
                    }
                    seen.add(next);
                    // Occupancy is temporary. Do not send a packet around a loop to bypass its own queue.
                    boolean occupied = step.occupied() || (step.exit() == null && !neighbor.packet().isEmpty());
                    queue.addLast(new Step(neighbor, from, exit, occupied));
                } else if (target != null && isEndpoint(target)) {
                    foundEndpoint = true;
                    if (MachineFaces.effective(target, MachineFaces.Medium.ITEMS, from).allowsInput()
                            && accepts(level, next, target, from, candidate)) {
                        if (!step.occupied()) return new Route(exit, Blockage.NONE);
                        if (waiting == null) waiting = exit;
                    }
                }
            }
            if (deadEnd && staging == null) staging = step.exit();
        }
        if (waiting != null) return new Route(waiting, Blockage.OCCUPIED);
        if (truncated) return Route.LIMIT;
        if (foundEndpoint) return Route.REJECTED;
        return staging == null ? Route.WAIT : new Route(staging, Blockage.NONE);
    }

    private static boolean accepts(ServerLevel level, BlockPos pos, BlockEntity target, Direction from, ItemStack stack) {
        if (target instanceof ProductionPort machine) return machine.canSupply(stack);
        if (target instanceof SteamBoilerBlockEntity boiler) return boiler.canInsertFuel(stack, from);
        if (target instanceof CombustionGeneratorBlockEntity generator) return generator.canInsertFuel(stack);
        if (target instanceof ThermalGeneratorBlockEntity generator) return generator.acceptsFuel(stack);
        if (target instanceof ElectricAlloySmelterBlockEntity smelter) return smelter.canInsertIngredient(stack);
        if (target instanceof ElectricFurnaceBlockEntity furnace) return furnace.canInsert(stack);
        if (target instanceof ElectricSawmillBlockEntity saw) return saw.canInsert(stack);
        if (target instanceof MechanicalSawmillBlockEntity saw) return saw.canInsertAutomated(stack);
        if (target instanceof ElectromechanicalPressBlockEntity press) return press.canInsert(stack);
        if (target instanceof JawCrusherBlockEntity crusher)
            return JawCrusherBlock.isInputPort(level.getBlockState(pos), from) && crusher.canInsert(stack);
        if (target instanceof WireDrawingBenchBlockEntity bench) return bench.canInsert(stack);
        if (target instanceof BellowsAlloyKilnBlockEntity kiln) return kiln.canInsert(stack);
        if (target instanceof BellowsBrazierBlockEntity brazier) return brazier.canInsert(stack);
        if (target instanceof ManualGrainMillBlockEntity mill) return mill.canInsert(stack);
        if (target instanceof BiofuelMachineBlockEntity vat) return vat.canInsertBiomass(stack, from);
        if (target instanceof SettlingVatBlockEntity vat) return vat.canInsert(stack);
        if (target instanceof GravitationalSorterBlockEntity sorter) return sorter.canInsert();
        if (target instanceof MechanicalConveyorBlockEntity belt) return belt.canAccept(stack, from);
        if (target instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (room(container, i, stack) > 0) return true;
            }
        }
        return false;
    }

    private static int room(Container container, int index, ItemStack stack) {
        if (!container.canPlaceItem(index, stack)) return 0;
        ItemStack slot = container.getItem(index);
        if (!slot.isEmpty() && !ItemStack.isSameItemSameComponents(slot, stack)) return 0;
        return Math.min(container.getMaxStackSize(), stack.getMaxStackSize()) - slot.getCount();
    }

    /** Return rejected in-flight material to a reachable pull inventory; never drop or delete it. */
    public static boolean returnToSource(ServerLevel level, BlockPos start, Direction inlet, ItemStack packet) {
        if (!level.hasChunkAt(start)) return false;
        record Step(BlockPos pos, Direction side) {}
        var queue = new java.util.ArrayDeque<Step>();
        var seen = new java.util.HashSet<BlockPos>();
        queue.add(new Step(start, inlet));
        while (!queue.isEmpty() && seen.size() < MAX_TUBES) {
            var step = queue.removeFirst();
            if (!seen.add(step.pos()) || !(level.getBlockEntity(step.pos()) instanceof PneumaticTubeBlockEntity tube)) continue;
            for (Direction side : Direction.values()) {
                if (step.side() != null && side != step.side()) continue;
                if (!tube.connectionMode(side).allowsInput()) continue;
                BlockPos next = step.pos().relative(side);
                if (!level.hasChunkAt(next)) continue;
                var target = endpointEntity(level, next);
                if (target instanceof PneumaticTubeBlockEntity previous) {
                    if (previous.connectionMode(side.getOpposite()).allowsOutput()) queue.add(new Step(next, null));
                } else if (tube.connectionMode(side) == ConnectionMode.PULL && target instanceof Container
                        && !(target instanceof AbstractFurnaceBlockEntity)) {
                    if (insert(level, next, packet, side.getOpposite())) return true;
                }
            }
        }
        return false;
    }

    /** A source callback may have changed the tube after the preflight. Keep any unreturnable remainder. */
    public static void restoreExtraction(ServerLevel level, BlockPos source, Direction side, BlockPos outlet,
                                         ItemStack remainder) {
        insert(level, source, remainder, side);
        if (!remainder.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, outlet, remainder);
    }

    public static ItemStack extract(ServerLevel level, BlockPos pos, int maximum) {
        if (!level.hasChunkAt(pos) || maximum <= 0) return ItemStack.EMPTY;
        BlockEntity blockEntity = endpointEntity(level, pos);
        if (blockEntity instanceof ProductionPort machine) return machine.takeProduct(maximum);
        if (blockEntity instanceof ElectricSawmillBlockEntity saw) return saw.extractOutput(maximum);
        if (blockEntity instanceof MechanicalSawmillBlockEntity saw) return saw.extractOutput(maximum);
        if (blockEntity instanceof ElectromechanicalPressBlockEntity press) return press.extractOutput(maximum);
        if (blockEntity instanceof JawCrusherBlockEntity crusher) return JawCrusherBlock.isOutputPort(level.getBlockState(pos), null)
                ? crusher.extractOutput(maximum) : ItemStack.EMPTY;
        if (blockEntity instanceof WireDrawingBenchBlockEntity wireBench) return wireBench.extractOutput(maximum);
        if (blockEntity instanceof ElectricFurnaceBlockEntity furnace) return furnace.extractOutput(maximum);
        if (blockEntity instanceof ElectricAlloySmelterBlockEntity smelter) return smelter.extractOutput(maximum);
        if (blockEntity instanceof BellowsAlloyKilnBlockEntity kiln) return kiln.extractOutput(maximum);
        if (blockEntity instanceof BellowsBrazierBlockEntity brazier) return brazier.extractOutput(maximum);
        if (blockEntity instanceof ManualGrainMillBlockEntity mill) return mill.extractOutput(maximum);
        if (blockEntity instanceof BiofuelMachineBlockEntity vat) return vat.takeResidue(maximum);
        if (blockEntity instanceof SettlingVatBlockEntity vat) return vat.extractOutput(maximum);
        if (blockEntity instanceof ThermalGeneratorBlockEntity generator) return generator.extractBucket(maximum);
        if (blockEntity instanceof Container container) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                if (blockEntity instanceof AbstractFurnaceBlockEntity && i != 2) continue;
                ItemStack stack = container.getItem(i);
                if (!stack.isEmpty()) {
                    ItemStack result = container.removeItem(i, Math.min(maximum, stack.getCount()));
                    container.setChanged();
                    return result;
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * Mutates the passed packet to the remainder. Machine outputs and vanilla
     * containers never generate copies when a destination rejects part of it.
     */
    public static boolean insert(ServerLevel level, BlockPos pos, ItemStack packet, Direction from) {
        if (packet.isEmpty() || !level.hasChunkAt(pos)) return false;
        BlockEntity entity = endpointEntity(level, pos);
        if(!MachineFaces.effective(entity,MachineFaces.Medium.ITEMS,from).allowsInput())return false;
        if (entity instanceof ProductionPort machine) return machine.supply(packet);
        if (entity instanceof MechanicalConveyorBlockEntity conveyor) return conveyor.accept(packet, from);
        if (entity instanceof PneumaticTubeBlockEntity tube) return tube.accept(packet, from);
        if (entity instanceof GravitationalSorterBlockEntity sorter) return sorter.accept(packet, from);
        if (entity instanceof ElectricSawmillBlockEntity saw) return insertLoop(packet, saw::insert);
        if (entity instanceof MechanicalSawmillBlockEntity saw) return insertLoop(packet, saw::insertAutomated);
        if (entity instanceof ElectromechanicalPressBlockEntity press) return insertLoop(packet, press::insertIngot);
        if (entity instanceof JawCrusherBlockEntity crusher) return JawCrusherBlock.isInputPort(level.getBlockState(pos), from)
                && insertLoop(packet, crusher::insert);
        if (entity instanceof WireDrawingBenchBlockEntity wireBench) return insertLoop(packet, wireBench::insert);
        if (entity instanceof ElectricFurnaceBlockEntity furnace) return insertLoop(packet, furnace::insert);
        if (entity instanceof ElectricAlloySmelterBlockEntity smelter) return insertLoop(packet, smelter::insertIngredient);
        if (entity instanceof BellowsAlloyKilnBlockEntity kiln) return insertLoop(packet, kiln::insert);
        if (entity instanceof BellowsBrazierBlockEntity brazier) return insertLoop(packet, brazier::insert);
        if (entity instanceof ManualGrainMillBlockEntity mill) return insertLoop(packet, mill::insert);
        if (entity instanceof BiofuelMachineBlockEntity vat)
            return vat.canInsertBiomass(packet, from) && vat.insertBiomass(packet);
        if (entity instanceof SettlingVatBlockEntity vat) return insertLoop(packet, vat::addIngredient);
        if (entity instanceof SteamBoilerBlockEntity boiler)
            return insertLoop(packet, stack -> boiler.canInsertFuel(stack, from) && boiler.addFuel(stack));
        if (entity instanceof CombustionGeneratorBlockEntity generator)
            return insertLoop(packet, generator::insertFuel);
        if (entity instanceof ThermalGeneratorBlockEntity generator)
            return insertLoop(packet, stack -> generator.acceptsFuel(stack) && generator.insertFuel(stack));
        if (entity instanceof Container container) {
            int before = packet.getCount();
            for (int i = 0; i < container.getContainerSize() && !packet.isEmpty(); i++) {
                int transfer = Math.min(room(container, i, packet), packet.getCount());
                ItemStack slot = container.getItem(i);
                if (transfer <= 0) continue;
                if (slot.isEmpty()) container.setItem(i, packet.copyWithCount(transfer));
                else slot.grow(transfer);
                packet.shrink(transfer);
                container.setChanged();
            }
            return packet.getCount() < before;
        }
        return false;
    }
}
