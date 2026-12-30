package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.MultiCell;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A block of a large machine. It has nothing of its own: cables and readings reach the machine through it. */
public final class MachinePartBlockEntity extends BlockEntity implements EnergyInspectable {
    public MachinePartBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.MACHINE_PART_ENTITY.get(), pos, state); }

    /** The block to read when a player looks at this one. */
    public static BlockPos target(Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof MultiCell block ? block.machinePos(pos, state) : pos;
    }
    public BlockEntity machine() {
        if (level == null) return null;
        var pos = target(level, worldPosition);
        return pos.equals(worldPosition) || !level.hasChunkAt(pos) ? null : level.getBlockEntity(pos);
    }
    private EnergyInspectable store() { return machine() instanceof EnergyInspectable store ? store : null; }

    @Override public int energy() { var store = store(); return store == null ? 0 : store.energy(); }
    @Override public int capacity() { var store = store(); return store == null ? 0 : store.capacity(); }
    @Override public int receiveEnergy(int amount) { var store = store(); return store == null ? 0 : store.receiveEnergy(amount); }
    @Override public int extractEnergy(int amount) { var store = store(); return store == null ? 0 : store.extractEnergy(amount); }
    @Override public boolean acceptsBatteryDischarge() { var store = store(); return store != null && store.acceptsBatteryDischarge(); }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() { var store = store(); return store == null ? null : store.inspectDetail(); }
}
