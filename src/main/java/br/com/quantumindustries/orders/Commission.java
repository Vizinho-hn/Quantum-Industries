package br.com.quantumindustries.orders;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Both endpoints store this identity. Only the workstation holds the in-flight items. */
public record Commission(BlockPos controller, UUID serial, int parallel) {
    public static final int WIDTH = 16, SPEED = 16, GROUP_LOAD = 1 + WIDTH / 8;
    public Commission {
        controller = controller.immutable();
        parallel = Math.clamp(parallel, 0, WIDTH);
    }
    // Zero preserves legacy commissions and ordinary machine speed.
    public int batches() { return Math.max(1, parallel); }
    public int ticks(int normal) { return parallel == 0 ? normal : accelerated(normal); }
    static int accelerated(int normal) { return Math.ceilDiv(normal, SPEED); }
    int load(int normal) { return parallel == 0 ? normal : 1 + Math.ceilDiv(parallel, 8); }
    public static Commission issue(BlockPos controller, int parallel) {
        return new Commission(controller, UUID.randomUUID(), parallel);
    }
    public void write(ValueOutput out) {
        out.putLong("desk_pos", controller.asLong());
        out.putString("dispatch", serial.toString());
        if (parallel > 0) out.putInt("parallel", parallel);
    }
    public static Commission read(ValueInput in) {
        String id = in.getStringOr("dispatch", "");
        if (id.isBlank()) return null;
        try {
            return new Commission(BlockPos.of(in.getLongOr("desk_pos", 0)), UUID.fromString(id), in.getIntOr("parallel", 0));
        } catch (IllegalArgumentException malformed) { return null; }
    }
    public boolean paused(ServerLevel level) {
        return !level.hasChunkAt(controller)
                || !(level.getBlockEntity(controller) instanceof QuantumComputer computer) || !computer.workAllowed();
    }
    public boolean orphaned(ServerLevel level, BlockPos endpoint) {
        if (!level.hasChunkAt(controller)) return false;
        return !(level.getBlockEntity(controller) instanceof QuantumComputer computer && computer.owns(this, endpoint));
    }
}
