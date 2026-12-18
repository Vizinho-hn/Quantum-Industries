package br.com.quantumindustries.facility;

import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** External plumbing is input-only. Only the controller may spend water on a successful pulse. */
final class WaterFeed {
    static final int CAPACITY = 16_000;
    private static final FluidResource WATER = FluidResource.of(Fluids.WATER);
    private final ServiceHatch source;
    private final FluidStacksResourceHandler tank;

    WaterFeed(ServiceHatch source, Runnable commit) {
        this.source = source;
        tank = new FluidStacksResourceHandler(1, CAPACITY) {
            @Override public boolean isValid(int slot, FluidResource resource) {
                return WATER.equals(resource) && super.isValid(slot, resource);
            }
            @Override protected void onContentsChanged(int slot, FluidStack stack) {
                if (source.getLevel() instanceof ServerLevel) commit.run();
            }
        };
    }
    int amount() { return tank.getAmountAsInt(0); }
    void save(ValueOutput out) { tank.serialize(out); }
    void load(ValueInput in) { tank.deserialize(in); }
    boolean consume(int amount) {
        if (source.isRemoved() || !(source.getLevel() instanceof ServerLevel) || amount <= 0 || amount > amount()) return false;
        try (var transaction = Transaction.openRoot()) {
            if (tank.extract(WATER, amount, transaction) != amount) return false;
            transaction.commit();
            return true;
        }
    }
    ResourceHandler<FluidResource> inlet(Direction face) {
        if (face != null && face != source.face()) return null;
        return new ResourceHandler<>() {
            @Override public int size() { return 1; }
            @Override public FluidResource getResource(int slot) { return tank.getResource(slot); }
            @Override public long getAmountAsLong(int slot) { return tank.getAmountAsLong(slot); }
            @Override public long getCapacityAsLong(int slot, FluidResource r) { return tank.getCapacityAsLong(slot, r); }
            @Override public boolean isValid(int slot, FluidResource r) {
                return !source.isRemoved() && (face == null || face == source.face()) && tank.isValid(slot, r);
            }
            @Override public int insert(int slot, FluidResource r, int n, TransactionContext tx) {
                return source.getLevel() instanceof ServerLevel && isValid(slot, r) ? tank.insert(slot, r, n, tx) : 0;
            }
            @Override public int extract(int slot, FluidResource r, int n, TransactionContext tx) { return 0; }
        };
    }
}
