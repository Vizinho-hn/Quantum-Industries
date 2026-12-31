package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Inline gas pressure regulator with a live analog gauge dial capping outlet pressure. */
public final class PressureRegulatorBlockEntity extends BlockEntity {
    public static final int CAPACITY = 400, MAX_KPA = GasTransporterBlockEntity.MAX_KPA;
    public static final int MIN_SETPOINT = 100, DEFAULT_SETPOINT = 250, STEP = 50;
    private IndustrialGas gas;
    private int amount;
    private int setpointKpa = DEFAULT_SETPOINT;

    public PressureRegulatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PRESSURE_REGULATOR_ENTITY.get(), pos, state);
    }

    public IndustrialGas gas() { return gas; }
    public int amount() { return amount; }
    public int setpointKpa() { return setpointKpa; }

    public int pressureKpa() {
        return gas == null ? 0 : gas.pressureKpa(amount, CAPACITY);
    }

    public int outletPressureKpa() {
        return Math.min(pressureKpa(), setpointKpa);
    }

    public Direction facing() {
        return getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }

    public Direction inletSide() { return facing().getClockWise(); }
    public Direction outletSide() { return facing().getCounterClockWise(); }

    public boolean acceptsSide(Direction side) {
        return side == inletSide() || side == outletSide();
    }

    public int insertGas(IndustrialGas resource, int offer, Direction face) {
        if (face != inletSide() || resource == null || offer <= 0) return 0;
        if (gas != null && gas != resource) return 0;
        int accepted = Math.min(offer, CAPACITY - amount);
        if (accepted <= 0) return 0;
        gas = resource;
        amount += accepted;
        sync();
        return accepted;
    }

    public int extractGas(IndustrialGas filter, int offer, Direction face) {
        if (face != outletSide() || amount <= 0 || offer <= 0) return 0;
        if (filter != null && gas != filter) return 0;
        int taken = Math.min(offer, amount);
        amount -= taken;
        if (amount == 0) gas = null;
        sync();
        return taken;
    }

    public int ventGas(int offer) {
        if (amount <= 0 || offer <= 0) return 0;
        int taken = Math.min(offer, amount);
        amount -= taken;
        if (amount == 0) gas = null;
        sync();
        return taken;
    }

    public int cycleSetpoint() {
        setpointKpa = setpointKpa >= MAX_KPA ? MIN_SETPOINT : setpointKpa + STEP;
        sync();
        return setpointKpa;
    }

    public Component status() {
        Component g = gas == null ? Component.translatable("gui.quantumindustries.gas.empty")
                : Component.translatable("gas.quantumindustries." + gas.id.getPath());
        return Component.translatable("message.quantumindustries.pressure_regulator.status",
                g, pressureKpa(), setpointKpa);
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (gas != null) output.putString("gas", gas.id.toString());
        output.putInt("amount", amount);
        output.putInt("setpoint", setpointKpa);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gas = IndustrialGas.byId(input.getStringOr("gas", ""));
        amount = gas == null ? 0 : Math.clamp(input.getIntOr("amount", 0), 0, CAPACITY);
        if (amount == 0) gas = null;
        setpointKpa = Math.clamp(input.getIntOr("setpoint", DEFAULT_SETPOINT), MIN_SETPOINT, MAX_KPA);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
