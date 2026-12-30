package br.com.quantumindustries.hydro;

import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ConversionPower;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import net.minecraft.core.BlockPos;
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
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Stores and delivers the FE made by the turbine below, or feeds it while it pumps. */
public final class HydroGeneratorBlockEntity extends BlockEntity implements EnergyInspectable {
    public static final int CAPACITY = 204_800, TRANSFER = 4096;
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, TRANSFER, TRANSFER);
    private final TransferBudget budget = new TransferBudget(TRANSFER);
    private final MachineEnergyPort port = new MachineEnergyPort(this, battery, this::pumping, () -> !pumping(), budget, this::setChanged);
    private int sent;
    private float speed, shown, turns;
    private long spun = Long.MIN_VALUE;

    public HydroGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HYDRO_GENERATOR_ENTITY.get(), pos, state);
    }

    public MachineEnergyPort energyPort() { return port; }
    private boolean pumping() {
        return level != null && level.getBlockEntity(worldPosition.below()) instanceof HydroTurbineBlockEntity turbine && turbine.pumping();
    }
    boolean spend(int amount) {
        if (amount <= 0) return true;
        try (var tx = Transaction.openRoot()) {
            if (battery.extract(amount, tx) != amount) return false;
            tx.commit();
        }
        setChanged();
        return true;
    }
    public int room() { return CAPACITY - energy(); }
    void spin(float value) {
        speed = value;
        spun = level.getGameTime();
    }
    void deposit(int amount) {
        if (amount <= 0) return;
        try (var tx = Transaction.openRoot()) {
            battery.insert(amount, tx);
            tx.commit();
        }
        setChanged();
    }
    /** The turbine may be broken or unloaded, so the rotor stops by itself. */
    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (server.getGameTime() - spun > 1) speed = 0;
        sent = 0;
        if (!pumping()) for (var outlet : HydroGeneratorBlock.outlets(worldPosition, getBlockState()))
            sent += ConversionPower.distributeMeasured(server, outlet, this::energy, this::extractEnergy, budget);
        if (server.getGameTime() % HydroTurbineBlockEntity.SYNC == 0)
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    public int sent() { return sent; }
    public void spin() {
        shown += (speed - shown) * .08f;
        turns = (turns + shown) % 360;
    }
    public float angle(float partial) { return turns + shown * partial; }

    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int receiveEnergy(int amount) { return port.receiveNow(amount); }
    @Override public boolean acceptsBatteryDischarge() { return pumping(); }
    @Override public int extractEnergy(int amount) { return port.extractNow(amount); }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() {
        return HydroTurbineBlockEntity.text("generator", Facility.grouped(energy()), Facility.grouped(CAPACITY), Facility.grouped(sent));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("energy", energy());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        battery.set(Math.clamp(in.getIntOr("energy", 0), 0, CAPACITY));
        speed = in.getFloatOr("speed", 0);
        sent = in.getIntOr("sent", 0);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = saveWithoutMetadata(registry);
        tag.putFloat("speed", speed);
        tag.putInt("sent", sent);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
