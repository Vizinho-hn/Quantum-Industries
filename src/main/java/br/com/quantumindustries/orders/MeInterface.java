package br.com.quantumindustries.orders;

import appeng.api.config.Actionable;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.parts.PartHelper;
import appeng.parts.networking.CablePart;
import java.util.ArrayList;
import appeng.api.networking.pathing.IPathingService;
import appeng.api.networking.pathing.ControllerState;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import java.util.Map;
import java.util.Set;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageHelper;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

import static br.com.quantumindustries.orders.TerminalLink.State;

/** Only loaded with AE2 present. An active, dedicated full-block ME Interface is the opt-in boundary. */
final class MeInterface {
    private static final Identifier PORT = Identifier.fromNamespaceAndPath("ae2", "interface");
    private record Connection(State state, IGridNode node, BlockPos pos) {}
    record Endpoint(MeCapacity path, MeCapacity socket, IGridNode port, boolean ready) {
        void publish(MeCpuPool pool, int count) { pool.publish(port, count); }
    }

    static void repath(MeCapacity capacity) {
        if (capacity instanceof IPathingService service) service.repath();
        else if (capacity instanceof IGridNode node && node.getOwner() instanceof CablePart part
                && part.getGridNode() == node) node.getGrid().getPathingService().repath();
    }

    static void disassembleIdle(MeCapacity socket) {
        if (!((Object) socket instanceof CraftingCPUCluster cluster) || cluster.isDestroyed()
                || cluster.isBusy() || !cluster.craftingLogic.getInventory().list.isEmpty()) return;
        var blocks = cluster.getBlockEntities();
        if (!blocks.hasNext()) return;
        var unit = blocks.next();
        if (blocks.hasNext() || unit.isRemoved() || unit.getCluster() != cluster
                || !unit.getPersistentData().getBooleanOr(MeCapacity.SOCKET, false)) return;
        unit.getPersistentData().remove(MeCapacity.SOCKET);
        unit.setChanged();
        unit.disconnect(true);
    }

    private static IGridNode cable(ServerPlayer user, ServerLevel level, IGrid grid, BlockPos pos) {
        if (pos == null || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.mayInteract(user, pos) || !(PartHelper.getPart(level,pos,null) instanceof CablePart part)) return null;
        var node = part.getGridNode();
        return node != null && node.getGrid() == grid && node.getLevel() == level
                && !node.hasFlag(appeng.api.networking.GridFlags.DENSE_CAPACITY) ? node : null;
    }

    static boolean cycle(ServerPlayer user, QuantumComputer desk, int step) {
        var link = find(user, desk);
        if (link.node == null) return false;
        var level = (ServerLevel) desk.getLevel();
        var grid = link.node.getGrid();
        var current = desk.industrial().target();
        var positions = new ArrayList<BlockPos>();
        int visited = 0;
        if (grid.getPathingService().getControllerState() == ControllerState.CONTROLLER_ONLINE) {
            for (var node : grid.getNodes()) {
                if (++visited > TerminalLink.LIMIT || positions.size() >= 64) break;
                if (node.getLevel() != level || !(node.getOwner() instanceof CablePart part)) continue;
                var pos = part.getBlockEntity().getBlockPos();
                if (cable(user,level,grid,pos) == node) positions.add(pos);
            }
        }
        if (positions.isEmpty() && current == null) return false;
        positions.sort(BlockPos::compareTo);
        int next = Math.floorMod(positions.indexOf(current) + 1 + step, positions.size() + 1);
        desk.industrial().target(desk, next == 0 ? null : positions.get(next - 1));
        return true;
    }

    static Endpoint endpoint(ServerPlayer user, QuantumComputer desk, boolean wantCpu, BlockPos target) {
        var link = find(user, desk);
        if (link.node == null || !link.node.isPowered()) return null;
        var level = (ServerLevel) desk.getLevel();
        var grid = link.node.getGrid();
        var path = grid.getPathingService() instanceof MeCapacity capacity ? capacity : null;
        if (target != null) {
            var node = cable(user,level,grid,target);
            path = path != null && path.qiAvailable()
                    && grid.getPathingService().getControllerState() == ControllerState.CONTROLLER_ONLINE
                    && node instanceof MeCapacity capacity ? capacity : null;
        }
        boolean online = link.node.isActive() && grid.getCraftingService() instanceof MeCpuPool.Registry;
        var virtual = new Endpoint(path, null, link.node, online);
        if (!wantCpu) return virtual;
        // Resume jobs from already marked first-generation sockets. Never create a physical unit.
        for (var side : Direction.values()) {
            var pos = link.pos.relative(side);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !(level.getBlockEntity(pos) instanceof CraftingBlockEntity unit)
                    || !BuiltInRegistries.BLOCK.getKey(unit.getBlockState().getBlock()).toString().equals("ae2:crafting_unit")
                    || !level.mayInteract(user, pos)) continue;
            var cluster = unit.getCluster();
            if (cluster == null || !((Object) cluster instanceof MeCapacity socket)
                    || !cluster.getBoundsMin().equals(pos) || !cluster.getBoundsMax().equals(pos)
                    || !unit.getPersistentData().getBooleanOr(MeCapacity.SOCKET, false)) continue;
            var node = cluster.getNode();
            return new Endpoint(path, socket, link.node, node != null && node.isActive() && node.getGrid() == grid && link.node.isActive());
        }
        return virtual;
    }

    static void machines(ServerPlayer user, QuantumComputer desk, ServerLevel level, Set<BlockPos> wanted,
                         Map<BlockPos, MachineBoosts.Target> devices) {
        var link = find(user, desk);
        if (link.state != State.ONLINE) return;
        var grid = link.node.getGrid();
        if (wanted == null) {
            // getActiveMachines materializes the entire set, even if we need only a few endpoints.
            int remaining = 256;
            for (var node : grid.getMachineNodes(PatternProviderBlockEntity.class)) {
                if (--remaining < 0 || devices.size() >= MachineBoosts.VISIBLE) break;
                if (!node.isActive() || !(node.getOwner() instanceof PatternProviderBlockEntity provider)
                        || !accessible(user, level, provider)) continue;
                for (var side : provider.getTargets())
                    MachineBoosts.collect(devices, user, level, provider.getBlockPos().relative(side));
            }
        } else {
            for (var pos : wanted) {
                if (!level.hasChunkAt(pos)) continue;
                for (var side : Direction.values()) {
                    var adjacent = pos.relative(side);
                    if (level.hasChunkAt(adjacent) && level.getBlockEntity(adjacent) instanceof PatternProviderBlockEntity provider
                            && provider.getMainNode().isActive() && provider.getMainNode().getGrid() == grid
                            && accessible(user, level, provider)
                            && provider.getTargets().contains(side.getOpposite())) {
                        MachineBoosts.collect(devices, user, level, pos);
                        break;
                    }
                }
            }
        }
    }

    private static boolean accessible(ServerPlayer user, ServerLevel level, PatternProviderBlockEntity provider) {
        var pos = provider.getBlockPos();
        return provider.getLevel() == level && !provider.isRemoved() && level.hasChunkAt(pos)
                && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(user, pos);
    }

    private static Connection find(ServerPlayer user, QuantumComputer desk) {
        if (!(desk.getLevel() instanceof ServerLevel level) || !desk.workAllowed())
            return new Connection(State.DISCONNECTED, null, null);
        var anchor = desk.meAnchor();
        if (anchor == null) return new Connection(State.DISCONNECTED, null, null);
        Connection found = null;
        for (var side : Direction.values()) {
            var pos = anchor.relative(side);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !PORT.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))
                    || !level.mayInteract(user, pos)) continue;
            if (found != null) return new Connection(State.AMBIGUOUS, null, null);
            var host = GridHelper.getNodeHost(level, pos);
            var node = host == null ? null : host.getGridNode(side.getOpposite());
            found = node != null && node.isActive()
                    ? new Connection(State.ONLINE, node, pos) : new Connection(State.OFFLINE, node, pos);
        }
        return found == null ? new Connection(State.DISCONNECTED, null, null) : found;
    }

    static TerminalLink read(int id, ServerPlayer user, QuantumComputer desk) {
        var link = find(user, desk);
        if (link.state != State.ONLINE) return TerminalLink.empty(id, link.state);
        var grid = link.node.getGrid();
        var items = new LinkedHashMap<Item, Long>();
        boolean partial = false;
        int scanned = 0;
        for (var entry : grid.getStorageService().getCachedInventory()) {
            if (++scanned > TerminalLink.LIMIT) { partial = true; break; }
            if (entry.getLongValue() > 0 && entry.getKey() instanceof AEItemKey key
                    && key.equals(AEItemKey.of(key.getItem()))) items.put(key.getItem(), entry.getLongValue());
        }
        var cpus = grid.getCraftingService().getCpus();
        int busy = 0;
        long bytes = 0;
        for (var cpu : cpus) {
            if (cpu.isBusy()) busy++;
            bytes += cpu.getAvailableStorage();
        }
        var routing = grid.getPathingService();
        int limit = routing.getControllerState() == ControllerState.NO_CONTROLLER
                ? routing.getChannelMode().getAdHocNetworkChannels() : 0;
        var target = desk.industrial().target();
        var cable = cable(user,(ServerLevel) desk.getLevel(),grid,target);
        var route = new TerminalLink.Route(routing.getControllerState() == ControllerState.CONTROLLER_ONLINE,
                target, cable == null ? 0 : cable.getUsedChannels(), cable == null ? 0 : cable.getMaxChannels());
        return new TerminalLink(id, link.state, routing.getUsedChannels(), limit, cpus.size(), busy, bytes, partial, items, route);
    }

    static int insert(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        var link = find(user, desk);
        if (link.state != State.ONLINE || count <= 0) return 0;
        var grid = link.node.getGrid();
        return (int) StorageHelper.poweredInsert(grid.getEnergyService(), grid.getStorageService().getInventory(),
                AEItemKey.of(item), count, IActionSource.ofPlayer(user));
    }

    /** Check the live cell with the same identity, energy and extraction rules as the eventual transfer. */
    static boolean canSupply(ServerPlayer user, QuantumComputer desk, CascadeReport.Option option) {
        var link = find(user, desk);
        if (link.state != State.ONLINE) return false;
        var grid = link.node.getGrid();
        var inventory = grid.getStorageService().getInventory();
        var action = IActionSource.ofPlayer(user);
        for (var source : option.sources()) {
            if (source.me() > 0 && StorageHelper.poweredExtraction(grid.getEnergyService(), inventory,
                    AEItemKey.of(source.item()), source.me(), action, Actionable.SIMULATE) < source.me()) return false;
        }
        return true;
    }

    static int extract(ServerPlayer user, QuantumComputer desk, Item item, int count) {
        var link = find(user, desk);
        if (link.state != State.ONLINE || count <= 0) return 0;
        var grid = link.node.getGrid();
        return (int) StorageHelper.poweredExtraction(grid.getEnergyService(), grid.getStorageService().getInventory(),
                AEItemKey.of(item), count, IActionSource.ofPlayer(user));
    }
}
