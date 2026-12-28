package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.fluid.FluidTransfer;
import java.util.Locale;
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
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Draws the renewable water it sits in. Without a suction line, no air can get in. */
public final class SubmersiblePumpBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable {
    public static final int MAX_RATE = 200, FE_PER_TICK = 4, MAX_RECEIVE = 64;
    private static final int CAPACITY = 960;

    public enum Status { IDLE, RUNNING, DRY, SHALLOW, BLOCKED }

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, MAX_RECEIVE, FE_PER_TICK);
    private final TransferBudget budget = new TransferBudget(MAX_RECEIVE);
    private final MachineEnergyPort port = new MachineEnergyPort(this, battery, () -> true, () -> false, budget, this::changed);
    private Status status = Status.IDLE;
    private int lastFlow;

    public SubmersiblePumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SUBMERSIBLE_PUMP_ENTITY.get(), pos, state);
    }

    public EnergyHandler energyPort() { return port; }
    public Status status() { return status; }
    public int lastFlow() { return lastFlow; }

    @Override public int energy() { return battery.getAmountAsInt(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int receiveEnergy(int amount) { return port.receiveNow(amount); }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() {
        return Component.translatable("message.quantumindustries.pump.status", lastFlow, energy()).append(" | ").append(statusText());
    }
    @Override public Component statusTitle() { return inspectTitle(); }
    @Override public Component statusDetail() {
        return status == Status.RUNNING ? Component.translatable("message.quantumindustries.pump.transferred", lastFlow) : statusText();
    }
    @Override public State statusState() {
        return switch (status) {
            case RUNNING -> State.WORKING;
            case IDLE -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public float statusProgress() { return lastFlow / (float) MAX_RATE; }

    private Component statusText() {
        String key = status == Status.IDLE || status == Status.RUNNING ? "pump." : "submersible_pump.";
        return Component.translatable("message.quantumindustries." + key + status.name().toLowerCase(Locale.ROOT));
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!getBlockState().getValue(BlockStateProperties.WATERLOGGED)) report(Status.DRY, 0);
        else if (!FluidTransfer.renewableWater(server, worldPosition)) report(Status.SHALLOW, 0);
        else if (energy() < FE_PER_TICK) report(Status.IDLE, 0);
        else pump(server);
    }

    private void pump(ServerLevel server) {
        var outlet = worldPosition.above();
        int moved = FluidTransfer.drawRenewableWater(server, worldPosition,
                FluidTransfer.handler(server, outlet, Direction.DOWN), MAX_RATE);
        if (moved == 0) {
            report(Status.BLOCKED, 0);
            return;
        }
        try (var tx = Transaction.openRoot()) {
            battery.extract(FE_PER_TICK, tx);
            tx.commit();
        }
        if (server.getBlockEntity(outlet) instanceof FluidPipeBlockEntity pipe) {
            pipe.showTransfer(pipe.tank().getResource(0), moved, Direction.DOWN, null);
            pipe.pressurize(20, MAX_RATE, Direction.DOWN);
        }
        setChanged();
        report(Status.RUNNING, moved);
    }

    private void report(Status next, int flow) {
        if (status == next && lastFlow == flow) return;
        status = next;
        lastFlow = flow;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("stored_fe", energy());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        lastFlow = Math.clamp(in.getIntOr("visual_flow", 0), 0, MAX_RATE);
        status = Status.values()[Math.clamp(in.getIntOr("visual_status", 0), 0, Status.values().length - 1)];
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putInt("visual_flow", lastFlow);
        tag.putInt("visual_status", status.ordinal());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
