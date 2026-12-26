package br.com.quantumindustries.facility;

import br.com.quantumindustries.QuantumIndustries;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

/** Saved tickets owned by a console. They return with the world and leave when the console stops or breaks. */
public final class ChunkKeeper {
    public static final int RADIUS = 2;
    private static final TicketController TICKETS =
            new TicketController(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "computing"));
    private ChunkKeeper() {}

    public static void register(RegisterTicketControllersEvent event) { event.register(TICKETS); }

    /** One chunk only, for a block that has to answer from another dimension. */
    static void pin(ServerLevel level, BlockPos pos, boolean on) {
        var chunk = ChunkPos.containing(pos);
        TICKETS.forceChunk(level, pos, chunk.x(), chunk.z(), on, false);
    }

    static void hold(ServerLevel level, BlockPos console, boolean on) {
        var center = ChunkPos.containing(console);
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++)
            TICKETS.forceChunk(level, console, center.x() + x, center.z() + z, on, false);
    }
}
