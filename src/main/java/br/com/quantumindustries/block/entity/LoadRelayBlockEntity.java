package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.energy.ConversionPower;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

/** FE pass-through with 10% low-battery cutoff and 80% redstone alarm. */
public final class LoadRelayBlockEntity extends BlockEntity implements EnergyInspectable {
    private static final int CAPACITY = 96;
    public static final int TRANSFER = 48;
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, TRANSFER, TRANSFER);
    private boolean enabled = true;
    private long switchedAt = -10;
    private float initialLift;
    private final TransferBudget transferBudget = new TransferBudget(TRANSFER);
    private final MachineEnergyPort energyPort =
        new MachineEnergyPort(this, battery, () -> true, this::canSupply, transferBudget, this::changed);

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    public LoadRelayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.LOAD_RELAY_ENTITY.get(), pos, state);
    }
    public boolean outputPaused() { return !enabled; }
    /** The spring opens the bridge on low charge. Redstone has its own independent flag. */
    public float contactLift(float partial) {
        float target = enabled ? 0 : 1;
        if (level == null) return target;
        float t = Math.clamp((level.getGameTime() - switchedAt + partial) / 5, 0f, 1f);
        return initialLift + (target - initialLift) * t * t * (3 - 2 * t);
    }

    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return Component.translatable("block.quantumindustries.load_relay"); }
    @Override public Component inspectDetail() {
        return Component.translatable("message.quantumindustries.relay.status", Component.translatable(
                enabled ? "message.quantumindustries.relay.on" : "message.quantumindustries.relay.cutoff"),
                getBlockState().getValue(BlockStateProperties.POWERED) ? 15 : 0);
    }
    @Override public int receiveEnergy(int amount) {
        return energyPort.receiveNow(amount);
    }
    @Override public int extractEnergy(int amount) {
        return energyPort.extractNow(amount);
    }

    private record BatteryState(boolean enabled, boolean alarm) {}

    private BatteryState batteries(ServerLevel server) {
        boolean allowed = true, alarm = false;
        for (Direction direction : Direction.values()) {
            BlockPos adjacent = worldPosition.relative(direction);
            if (!server.hasChunkAt(adjacent)) continue;
            var neighbor = server.getBlockEntity(adjacent);
            if (!(neighbor instanceof VoltaicPileBlockEntity || neighbor instanceof LeadAcidAccumulatorBlockEntity
                    || neighbor instanceof GridBatteryBlockEntity)) continue;
            EnergyInspectable accumulator = (EnergyInspectable) neighbor;
            int percent = EnergyInspectable.percent(accumulator.energy(), accumulator.capacity());
            if (percent < 10) allowed = false;
            if (percent >= 80) alarm = true;
        }
        return new BatteryState(allowed, alarm);
    }

    private boolean canSupply() {
        return level instanceof ServerLevel server && batteries(server).enabled();
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        var status = batteries(server);
        if (enabled != status.enabled()) {
            initialLift = contactLift(0);
            switchedAt = server.getGameTime();
            enabled = status.enabled();
            changed();
        }
        boolean alarm = status.alarm();
        BlockState state=getBlockState();
        if (state.getValue(BlockStateProperties.POWERED) != alarm) {
            server.setBlock(worldPosition,state.setValue(BlockStateProperties.POWERED,alarm),3);
            server.updateNeighborsAt(worldPosition, ModBlocks.LOAD_RELAY.get());
        }
        if (!enabled || energy() <= 0) return;
        ConversionPower.distributeMeasured(server, worldPosition, this::energy, this::extractEnergy, transferBudget,
                target -> target.acceptsBatteryDischarge() && !(target instanceof LoadRelayBlockEntity));
    }
    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("stored_fe",energy());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        enabled = in.getBooleanOr("relay_enabled", true);
        switchedAt = in.getLongOr("visual_switch", -10);
        initialLift = Math.clamp(in.getFloatOr("visual_lift", 0), 0f, 1f);
        battery.set(Math.clamp(in.getIntOr("stored_fe",0),0,CAPACITY));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putBoolean("relay_enabled", enabled);
        tag.putLong("visual_switch", switchedAt);
        tag.putFloat("visual_lift", initialLift);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
