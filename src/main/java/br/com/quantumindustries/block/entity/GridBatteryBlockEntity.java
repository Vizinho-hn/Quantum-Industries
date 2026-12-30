package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.GridBatteryBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.EnergyPorts;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/** Graphene storage for reactor output. Touching batteries level their charge, so a cable on any of them fills all. */
public final class GridBatteryBlockEntity extends BlockEntity implements EnergyInspectable {
    public static final int CAPACITY = 2_000_000_000, RATE = 1_000_000;
    private static final Direction[] FORWARD = {Direction.UP, Direction.EAST, Direction.SOUTH};

    private final TransferBudget budget = new TransferBudget(RATE);
    private final SimpleEnergyHandler store = new SimpleEnergyHandler(CAPACITY, RATE, RATE);
    private final MachineEnergyPort port = new MachineEnergyPort(this, store, () -> true, () -> true, budget, this::setChanged);
    private int shown = -1;

    public GridBatteryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GRID_BATTERY_ENTITY.get(), pos, state);
    }

    public EnergyHandler energyPort() { return port; }
    @Override public int energy() { return (int) store.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int receiveEnergy(int amount) { return port.receiveNow(amount); }
    @Override public int extractEnergy(int amount) { return port.extractNow(amount); }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }

    public static Component status(int stored) {
        return Component.translatable("block.quantumindustries.grid_battery.status", Facility.grouped(stored),
                Facility.grouped(CAPACITY), stored * 100L / CAPACITY);
    }
    /** Zero only when empty, so the lowest lamp tells a drained battery from a nearly drained one. */
    public static int lamps(int stored) { return stored <= 0 ? 0 : (int) ((stored * 4L + CAPACITY - 1) / CAPACITY); }
    public int signal() { return energy() == 0 ? 0 : 1 + (int) (energy() * 14L / CAPACITY); }

    public void restore(int stored) {
        store.set(Math.clamp(stored, 0, CAPACITY));
        setChanged();
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        balance(server);
        discharge(server);
        if (server.getGameTime() % 20 == 0 && shown != energy()) {
            shown = energy();
            int lamps = lamps(shown);
            if (getBlockState().getValue(GridBatteryBlock.CHARGE) != lamps)
                server.setBlock(worldPosition, getBlockState().setValue(GridBatteryBlock.CHARGE, lamps),
                        Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void balance(ServerLevel server) {
        for (Direction side : FORWARD) {
            BlockPos next = worldPosition.relative(side);
            if (!server.hasChunkAt(next) || !(server.getBlockEntity(next) instanceof GridBatteryBlockEntity other)) continue;
            int half = (energy() - other.energy()) / 2;
            if (half == 0) continue;
            store.set(energy() - half);
            other.store.set(other.energy() + half);
            setChanged();
            other.setChanged();
        }
    }

    private int available(ServerLevel server) { return Math.min(energy(), budget.extractRemaining(server.getGameTime())); }

    private void discharge(ServerLevel server) {
        if (energy() <= 0) return;
        CableNetwork.transfer(server, worldPosition, this::energy, this::extractEnergy,
                budget.extractRemaining(server.getGameTime()), EnergyInspectable::acceptsBatteryDischarge);
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (available(server) <= 0) return;
            if (!server.hasChunkAt(next)
                    || !EnergyPorts.connects(getBlockState(), side)
                    || !MachineFaces.effective(this, MachineFaces.Medium.ENERGY, side).allowsOutput()
                    || !EnergyPorts.connects(server.getBlockState(next), side.getOpposite())) continue;
            var neighbor = server.getBlockEntity(next);
            if (neighbor instanceof EnergyInspectable target && target.acceptsBatteryDischarge()
                    && MachineFaces.effective(neighbor, MachineFaces.Medium.ENERGY, side.getOpposite()).allowsInput()) {
                int accepted = target.receiveEnergy(available(server));
                if (accepted > 0) extractEnergy(accepted);
            }
        }
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) br.com.quantumindustries.facility.HomeGrid.forget(server, pos);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = super.getUpdateTag(registries);
        tag.putInt("stored_fe", energy());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        store.set(Math.clamp(input.getIntOr("stored_fe", 0), 0, CAPACITY));
    }
    @Override public void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("stored_fe", energy());
    }
}
