package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/** Rear copper terminal, with the same tick budget for direct transfers and capabilities. */
public abstract class PoweredMachine extends BlockEntity implements EnergyInspectable, MachineStatusInspectable {
    private final SimpleEnergyHandler store;
    private final MachineEnergyPort terminal;
    private final int maxEnergy;
    private final int maxReceive;
    private boolean dirty;

    protected PoweredMachine(BlockEntityType<?> type, BlockPos pos, BlockState state, int capacity, int rate) {
        super(type, pos, state);
        maxEnergy = capacity;
        maxReceive = rate;
        store = new SimpleEnergyHandler(capacity, rate, 0);
        terminal = new MachineEnergyPort(this, store, () -> true, () -> false, new TransferBudget(rate),
                this::capacity, this::receiveRateLimit, this::changed);
    }

    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    public EnergyHandler terminal(Direction face) { return face == null || face == front().getOpposite() ? terminal : null; }
    @Override public int energy() { return (int) store.getAmountAsLong(); }
    @Override public int capacity() { return maxEnergy; }
    protected int receiveRateLimit() { return maxReceive; }
    public int receiveRate() { return receiveRateLimit(); }
    @Override public int receiveEnergy(int amount) { return terminal.receiveNow(amount); }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return statusTitle(); }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() { return statusDetail(); }

    protected final boolean spend(int amount) {
        if (!(level instanceof ServerLevel) || amount < 0 || amount > energy()) return false;
        store.set(energy() - amount);
        changed();
        return true;
    }

    protected final void changed() {
        setChanged();
        dirty = true;
    }

    /** Coalesce electrical updates. State transitions and slot changes are immediately visible. */
    protected final void update(boolean force) {
        if (level instanceof ServerLevel server && (force || dirty && (server.getGameTime() + worldPosition.asLong()) % 5 == 0)) {
            dirty = false;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) CableNetwork.invalidate(server);
    }
    @Override public void setRemoved() {
        if (level instanceof ServerLevel server) CableNetwork.invalidate(server);
        super.setRemoved();
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("stored_fe", energy());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        store.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, maxEnergy));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) { return saveCustomOnly(registry); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
