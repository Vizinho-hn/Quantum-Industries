package br.com.quantumindustries.orders;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Both endpoints store this identity. Only the workstation holds the in-flight items. */
public record Commission(BlockPos controller, UUID serial) {
    public Commission { controller = controller.immutable(); }
    public static Commission issue(BlockPos controller) { return new Commission(controller, UUID.randomUUID()); }
    public void write(ValueOutput out) {
        out.putLong("desk_pos", controller.asLong());
        out.putString("dispatch", serial.toString());
    }
    public static Commission read(ValueInput in) {
        String id = in.getStringOr("dispatch", "");
        if (id.isBlank()) return null;
        try {
            return new Commission(BlockPos.of(in.getLongOr("desk_pos", 0)), UUID.fromString(id));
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
