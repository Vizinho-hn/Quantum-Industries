package br.com.quantumindustries.facility.stellar;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/** Turns the surplus flux of a resonant Matrioshka into atoms for its owner's banks. */
public final class StellarSynthesizer {
    private StellarSynthesizer() {}
    /** Atoms credited to this owner over the last second. */
    public static int rate(ServerLevel level, UUID owner) { return 0; }
}
