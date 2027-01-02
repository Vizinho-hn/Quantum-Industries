package br.com.quantumindustries.orders;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Both endpoints store this identity. Only the workstation holds the in-flight items. */
public record Commission(BlockPos controller, UUID serial, int parallel, int speed) {
    public static final int WIDTH = 16, SPEED = 16, OVERCLOCK_WIDTH = 64, OVERCLOCK_SPEED = 64,
            BASE_WIDTH = WIDTH, BASE_SPEED = SPEED, GROUP_LOAD = 1 + WIDTH / 8;
    public Commission(BlockPos controller, UUID serial, int parallel) { this(controller, serial, parallel, BASE_SPEED); }
    public Commission {
        controller = controller.immutable();
        parallel = Math.clamp(parallel, 0, OVERCLOCK_WIDTH);
        speed = speed >= OVERCLOCK_SPEED && parallel > 0 ? OVERCLOCK_SPEED : BASE_SPEED;
    }
    // Zero preserves legacy commissions and ordinary machine speed.
    public int batches() { return Math.max(1, parallel); }
    public int ticks(int normal) { return parallel == 0 ? normal : Math.ceilDiv(normal, speed); }
    static int accelerated(int normal) { return Math.ceilDiv(normal, SPEED); }
    public static int groupLoad(int width) { return 1 + Math.clamp(width, WIDTH, OVERCLOCK_WIDTH) / 8; }
    int load(int normal) { return parallel == 0 ? normal : 1 + Math.ceilDiv(parallel, 8); }
    public static Commission issue(BlockPos controller, int parallel) {
        return issue(controller, parallel, BASE_SPEED);
    }
    public static Commission issue(BlockPos controller, int parallel, int speed) {
        return new Commission(controller, UUID.randomUUID(), parallel, speed);
    }
    public void write(ValueOutput out) {
        out.putLong("desk_pos", controller.asLong());
        out.putString("dispatch", serial.toString());
        if (parallel > 0) out.putInt("parallel", parallel);
        if (parallel > 0 && speed > BASE_SPEED) out.putInt("parallel_speed", speed);
    }
    public static Commission read(ValueInput in) {
        String id = in.getStringOr("dispatch", "");
        if (id.isBlank()) return null;
        try {
            return new Commission(BlockPos.of(in.getLongOr("desk_pos", 0)), UUID.fromString(id),
                    in.getIntOr("parallel", 0), in.getIntOr("parallel_speed", BASE_SPEED));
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
