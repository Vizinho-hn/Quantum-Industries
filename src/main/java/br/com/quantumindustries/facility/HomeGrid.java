package br.com.quantumindustries.facility;

import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Each player picks one battery as home. Their outlets in other dimensions send it what the local cables leave. */
public final class HomeGrid {
    private HomeGrid() {}

    /** Picks this battery, or lets it go when it was already the one. Returns true when it is now home. */
    public static boolean toggle(ServerPlayer user, GridBatteryBlockEntity battery) {
        var level = user.level();
        var ledger = RecoveryLedger.homes(level);
        var site = GlobalPos.of(level.dimension(), battery.getBlockPos());
        var old = ledger.current(user.getUUID());
        if (old != null) {
            ledger.revoke(old.owner(), old.site(), old.serial());
            var world = level.getServer().getLevel(old.site().dimension());
            if (world != null && !ledger.serves(old.site())) ChunkKeeper.pin(world, old.site().pos(), false);
            if (old.site().equals(site)) return false;
        }
        ledger.issue(user.getUUID(), site);
        ChunkKeeper.pin(level, site.pos(), true);
        return true;
    }

    /** The battery is gone, whoever had picked it. */
    public static void forget(ServerLevel level, BlockPos pos) {
        var ledger = RecoveryLedger.homes(level);
        var site = GlobalPos.of(level.dimension(), pos);
        if (!ledger.serves(site)) return;
        ledger.clear(site);
        ChunkKeeper.pin(level, pos, false);
    }

    static boolean linked(ServerLevel level, UUID owner) {
        var link = owner == null ? null : RecoveryLedger.homes(level).current(owner);
        return link != null && !link.site().dimension().equals(level.dimension());
    }

    static void send(ServerLevel level, UUID owner, ServiceHatch outlet, int limit) {
        if (limit <= 0 || !linked(level, owner)) return;
        var site = RecoveryLedger.homes(level).current(owner).site();
        var world = level.getServer().getLevel(site.dimension());
        if (world == null || !world.hasChunkAt(site.pos())
                || !(world.getBlockEntity(site.pos()) instanceof GridBatteryBlockEntity battery)) return;
        int accepted = battery.receiveEnergy(Math.min(limit, outlet.energy()));
        if (accepted > 0) outlet.extractEnergy(accepted);
    }
}
