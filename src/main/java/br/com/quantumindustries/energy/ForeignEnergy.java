package br.com.quantumindustries.energy;

import br.com.quantumindustries.block.entity.EnergyInspectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Lets the cables feed a machine or battery of another mod through the standard energy capability. */
public final class ForeignEnergy implements EnergyInspectable {
    private final EnergyHandler handler;
    private final Component name;

    private ForeignEnergy(EnergyHandler handler, Component name) {
        this.handler = handler;
        this.name = name;
    }

    private static EnergyHandler handler(Level level, BlockPos pos, Direction face) {
        var state = level.getBlockState(pos);
        if (!state.hasBlockEntity() || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("quantumindustries")) return null;
        return level.getCapability(Capabilities.Energy.BLOCK, pos, face);
    }
    public static boolean connects(Level level, BlockPos pos, Direction face) { return handler(level, pos, face) != null; }

    static ForeignEnergy at(ServerLevel level, BlockPos pos, BlockPos cable) {
        var face = Direction.getNearest(cable.getX() - pos.getX(), cable.getY() - pos.getY(), cable.getZ() - pos.getZ(), Direction.UP);
        var found = handler(level, pos, face);
        return found == null ? null : new ForeignEnergy(found, level.getBlockState(pos).getBlock().getName());
    }

    long stored() { return Math.max(0, handler.getAmountAsLong()); }
    long total() { return Math.max(0, handler.getCapacityAsLong()); }
    private static int clamp(long value) { return (int) Math.clamp(value, 0, Integer.MAX_VALUE); }
    /** The free room is what matters here. Very large batteries exceed an int, so it is measured before clamping. */
    @Override public int energy() { return capacity() - clamp(handler.getCapacityAsLong() - handler.getAmountAsLong()); }
    @Override public int capacity() { return clamp(handler.getCapacityAsLong()); }
    @Override public Component inspectTitle() { return name; }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public int receiveEnergy(int amount) {
        if (amount <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int received = handler.insert(amount, tx);
            if (received > 0) tx.commit();
            return received;
        }
    }
}
