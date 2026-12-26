package br.com.quantumindustries.orders;

import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.production.PlantBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Only positions are cached. Identity, permissions and loaded state are checked again on use. */
final class WorkshopRadio {
    private static final int RANGE = MachineReceiver.RANGE, LIMIT = 64;
    private final List<BlockPos> candidates = new ArrayList<>();
    private long refreshAt = Long.MIN_VALUE;

    static boolean owned(BlockEntity device, UUID owner) {
        return device instanceof PlantBlockEntity plant && plant.ownedBy(owner)
                || device instanceof StorageRack rack && rack.ownedBy(owner)
                || device instanceof AtomicBank bank && bank.ownedBy(owner)
                || device instanceof Facility facility && facility.ownedBy(owner);
    }

    void connect(ServerLevel level, QuantumComputer desk, WorkshopNetwork network) {
        UUID owner = desk.operator();
        var user = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        BlockPos base = desk.getBlockPos();
        if (user == null || user.level() != level
                && !br.com.quantumindustries.facility.SuitTerminal.allows(user, desk) || !user.isAlive() || !user.mayBuild() || user.isSpectator()
                || !level.mayInteract(user, base)) return;
        if (level.getGameTime() >= refreshAt) {
            refreshAt = level.getGameTime() + 20;
            candidates.clear();
            var cabinet = desk.cabinet();
            int cx = base.getX() >> 4, cz = base.getZ() >> 4;
            for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (be == cabinet || be.isRemoved()) continue;
                    BlockPos pos = be.getBlockPos();
                    double distance = pos.distSqr(base);
                    if (distance > RANGE * RANGE || !level.getWorldBorder().isWithinBounds(pos)) continue;
                    if (owned(be, owner) || MachineReceiver.reachable(be, user, distance)) candidates.add(pos);
                }
            }
            candidates.sort(java.util.Comparator.comparingDouble((BlockPos p) -> p.distSqr(base))
                    .thenComparing(BlockPos::compareTo));
            if (candidates.size() > LIMIT) candidates.subList(LIMIT, candidates.size()).clear();
        }
        for (var pos : candidates) {
            if (network.reaches(pos) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                    || !level.mayInteract(user, pos)) continue;
            var be = level.getBlockEntity(pos);
            if (be != null && !be.isRemoved() && (owned(be, owner)
                    || MachineReceiver.reachable(be, user, pos.distSqr(base)))) network.addWireless(base, be);
        }
    }
}
