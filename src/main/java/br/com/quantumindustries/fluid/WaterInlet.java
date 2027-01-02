package br.com.quantumindustries.fluid;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** Input-only view of a machine's water tank. Pipes cannot drain it, and a cached handler dies with its machine. */
public record WaterInlet(BlockEntity machine, ResourceHandler<FluidResource> tank) implements ResourceHandler<FluidResource> {
    @Override public int size() { return tank.size(); }
    @Override public FluidResource getResource(int slot) { return tank.getResource(slot); }
    @Override public long getAmountAsLong(int slot) { return tank.getAmountAsLong(slot); }
    @Override public long getCapacityAsLong(int slot, FluidResource resource) { return tank.getCapacityAsLong(slot, resource); }
    @Override public boolean isValid(int slot, FluidResource resource) {
        return !machine.isRemoved() && tank.isValid(slot, resource);
    }
    @Override public int insert(int slot, FluidResource resource, int amount, TransactionContext tx) {
        return machine.getLevel() instanceof ServerLevel && isValid(slot, resource)
                ? tank.insert(slot, resource, amount, tx) : 0;
    }
    @Override public int extract(int slot, FluidResource resource, int amount, TransactionContext tx) { return 0; }
}
