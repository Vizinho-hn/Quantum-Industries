package br.com.quantumindustries.facility;

import java.util.Comparator;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/**
 * Read-only view of a linked Matrioshka. Every read and debit checks the published address and its owner on the
 * server, so callers never touch the brain itself. Nothing here trusts a position supplied by an item or a client.
 */
public record OrbitalPowerSnapshot(UUID link, boolean online, boolean resonant, int sectors, int lanes, long flux, int nitrogen) {
    /** Background consumers stop at the reserve, which stays available for rescues and jumps. */
    public static final long FLUX_CAPACITY = 1_000_000, FLUX_RESERVE = 100_000;
    public static final OrbitalPowerSnapshot OFFLINE = new OrbitalPowerSnapshot(null, false, false, 0, 0, 0, 0);

    public static boolean linked(ServerLevel level, UUID link, UUID owner) {
        return link != null && owner != null && OrbitalLinks.get(level).matches(link, owner);
    }
    /** Waking renews a short ticket on the End array. Ask for it only while there is work to do. */
    public static OrbitalPowerSnapshot read(ServerLevel level, UUID link, UUID owner, boolean wake) {
        var brain = brain(level, link, owner, wake);
        return brain == null ? OFFLINE : brain.power();
    }
    /** For suits, which carry no plan. Prefers a resonant array, then the largest reserve. */
    public static OrbitalPowerSnapshot best(ServerLevel level, UUID owner) {
        if (owner == null) return OFFLINE;
        return OrbitalLinks.get(level).owned(owner).stream().map(link -> read(level, link, owner, false))
                .filter(OrbitalPowerSnapshot::online)
                .max(Comparator.comparing(OrbitalPowerSnapshot::resonant).thenComparingLong(OrbitalPowerSnapshot::flux))
                .orElse(OFFLINE);
    }
    /** All or nothing. */
    public static boolean drawFlux(ServerLevel level, UUID link, UUID owner, long amount) {
        var brain = brain(level, link, owner, false);
        return brain != null && brain.drawFlux(amount);
    }
    /** Pays one node with FE and nitrogen from its own sector in the End. All or nothing. */
    public static boolean pulse(ServerLevel level, UUID link, UUID owner) {
        var brain = brain(level, link, owner, false);
        return brain != null && brain.pulse();
    }
    private static MatrioshkaBrain brain(ServerLevel level, UUID link, UUID owner, boolean wake) {
        return linked(level, link, owner) ? OrbitalLinks.get(level).resolve(level, link, owner, wake) : null;
    }
}
