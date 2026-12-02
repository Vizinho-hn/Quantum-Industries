package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.EnergyPorts;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CreativeEnergySourceBlockEntity extends BlockEntity implements EnergyInspectable {
    public static final int OUTPUT_PER_TICK = 256;
    private static final Direction[] SIDES = Direction.values();
    private int lastOutput;

    public CreativeEnergySourceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.CREATIVE_ENERGY_SOURCE_ENTITY.get(), pos, state);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        int remaining = OUTPUT_PER_TICK;
        int first = Math.floorMod(server.getGameTime(), SIDES.length);
        for (int i = 0; i < SIDES.length && remaining > 0; i++) {
            Direction side = SIDES[(first + i) % SIDES.length];
            BlockPos neighbor = worldPosition.relative(side);
            Direction input = side.getOpposite();
            if (server.hasChunkAt(neighbor)
                    && server.getBlockEntity(neighbor) instanceof EnergyInspectable target
                    && !(target instanceof CopperCableBlockEntity)
                    && EnergyPorts.connects(server.getBlockState(neighbor), input)
                    && ConfigurableConduit.modeAt(server, neighbor, input, MachineFaces.Medium.ENERGY).allowsInput()) {
                remaining -= target.receiveEnergy(remaining);
            }
        }
        // This source creates FE on demand, so it can honor the entire quoted cable debit.
        lastOutput = OUTPUT_PER_TICK - remaining;
        if (remaining > 0) {
            CableNetwork.transfer(server, worldPosition, () -> OUTPUT_PER_TICK, amount -> {
                lastOutput += amount;
                return amount;
            }, remaining);
        }
    }

    @Override public int energy() { return 0; }
    @Override public int capacity() { return 0; }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() {
        String key = "block.quantumindustries.creative_energy_source.";
        return lastOutput > 0
                ? Component.translatable(key + "output", lastOutput, OUTPUT_PER_TICK)
                : Component.translatable(key + "idle", OUTPUT_PER_TICK);
    }
}
