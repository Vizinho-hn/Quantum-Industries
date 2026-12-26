package br.com.quantumindustries.facility;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** Validate the persistent directory independently of the visible authorization indicator. */
public final class OrbitalLinkChecks {
    private OrbitalLinkChecks() {}

    public static void verify(ServerLevel end, MatrioshkaBrain brain, UUID owner) {
        ServerLevel origin = end.getServer().overworld();
        var links = OrbitalLinks.get(origin);
        UUID key = brain.linkKey();
        if (key == null || links.resolve(origin, key, owner, false) != brain)
            throw new AssertionError("End link missing from world data");
        if (links.resolve(origin, key, UUID.randomUUID(), false) != null)
            throw new AssertionError("Another player resolved the End link");
        if (brain.remoteCapacity() != 0 || brain.dispatchRemote(() -> {
            throw new AssertionError("Reserved chip yielded a remote job");
        })) throw new AssertionError("Local production must have priority");
    }

    /** Drops or restores the console's own chunk tickets, so a scene can put one sector to sleep. */
    public static void hold(ServerLevel level, MatrioshkaBrain brain, boolean on) {
        ChunkKeeper.hold(level, brain.getBlockPos(), on);
    }
}
