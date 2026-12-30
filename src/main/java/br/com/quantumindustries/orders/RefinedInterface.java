package br.com.quantumindustries.orders;

import com.refinedmods.refinedstorage.api.core.Action;
import com.refinedmods.refinedstorage.api.network.impl.node.iface.InterfaceNetworkNode;
import com.refinedmods.refinedstorage.api.network.storage.StorageNetworkComponent;
import com.refinedmods.refinedstorage.common.api.security.SecurityHelper;
import com.refinedmods.refinedstorage.common.api.storage.PlayerActor;
import com.refinedmods.refinedstorage.common.iface.InterfaceBlockEntity;
import com.refinedmods.refinedstorage.common.security.BuiltinPermission;
import com.refinedmods.refinedstorage.common.support.resource.ItemResource;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import static br.com.quantumindustries.orders.TerminalLink.State;

/** Optional RS integration. An Interface touching the rear socket or first data cable opts in. */
final class RefinedInterface {
    private record Connection(State state, StorageNetworkComponent storage) {}

    private static Connection find(ServerPlayer user, QuantumComputer desk, BuiltinPermission operation) {
        if (!(desk.getLevel() instanceof ServerLevel level) || !desk.workAllowed() || !desk.ownedBy(user.getUUID())
                || !desk.industrial().present(desk, level, user)) return new Connection(State.DISCONNECTED, null);
        var anchor = desk.meAnchor();
        if (anchor == null) return new Connection(State.DISCONNECTED, null);
        InterfaceBlockEntity port = null;
        for (var side : Direction.values()) {
            var pos = anchor.relative(side);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(user, pos) || !(level.getBlockEntity(pos) instanceof InterfaceBlockEntity candidate)
                    || candidate.isRemoved()) continue;
            if (port != null) return new Connection(State.AMBIGUOUS, null);
            port = candidate;
        }
        if (port == null) return new Connection(State.DISCONNECTED, null);
        for (var container : port.getContainerProvider().getContainers()) {
            if (container.isRemoved() || !(container.getNode() instanceof InterfaceNetworkNode node) || !node.isActive()) continue;
            var network = node.getNetwork();
            if (network == null || !SecurityHelper.isAllowed(user, BuiltinPermission.OPEN, network)
                    || !SecurityHelper.isAllowed(user, operation, network)) continue;
            var storage = network.getComponent(StorageNetworkComponent.class);
            if (storage != null) return new Connection(State.ONLINE, storage);
        }
        return new Connection(State.OFFLINE, null);
    }

    static TerminalLink.Refined read(ServerPlayer user, QuantumComputer desk) {
        var link = find(user, desk, BuiltinPermission.EXTRACT);
        if (link.storage == null) return new TerminalLink.Refined(link.state, false, Map.of());
        var items = new LinkedHashMap<Item, Long>();
        int scanned = 0;
        for (var entry : link.storage.getAll()) {
            if (++scanned > TerminalLink.LIMIT) break;
            if (entry.amount() > 0 && entry.resource() instanceof ItemResource key && key.item() != Items.AIR
                    && key.equals(new ItemResource(key.item()))) items.put(key.item(), entry.amount());
        }
        return new TerminalLink.Refined(State.ONLINE, scanned > TerminalLink.LIMIT, items);
    }

    static boolean canSupply(ServerPlayer user, QuantumComputer desk, CascadeReport.Option option) {
        var storage = find(user, desk, BuiltinPermission.EXTRACT).storage;
        if (storage == null) return false;
        var actor = new PlayerActor(user);
        for (var source : option.sources()) {
            if (source.refined() > 0 && storage.extract(new ItemResource(source.item()), source.refined(),
                    Action.SIMULATE, actor) != source.refined()) return false;
        }
        return true;
    }

    static int transfer(ServerPlayer user, QuantumComputer desk, Item item, int amount, boolean insert) {
        if (amount <= 0 || item == Items.AIR) return 0;
        var storage = find(user, desk, insert ? BuiltinPermission.INSERT : BuiltinPermission.EXTRACT).storage;
        if (storage == null) return 0;
        var key = new ItemResource(item);
        var actor = new PlayerActor(user);
        return (int) (insert ? storage.insert(key, amount, Action.EXECUTE, actor)
                : storage.extract(key, amount, Action.EXECUTE, actor));
    }
}
