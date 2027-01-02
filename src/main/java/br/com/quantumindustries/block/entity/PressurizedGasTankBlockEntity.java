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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Stationary high-capacity vessel for storing pressurized industrial gases. */
public final class PressurizedGasTankBlockEntity extends BlockEntity implements MachineStatusInspectable {
    public static final int CAPACITY = 16_000;

    private IndustrialGas gas;
    private int amount;

    public PressurizedGasTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PRESSURIZED_GAS_TANK_ENTITY.get(), pos, state);
    }

    public IndustrialGas gas() {
        return gas;
    }

    public int amount() {
        return amount;
    }

    public int pressureKpa() {
        return gas == null || amount <= 0 ? 0 : gas.pressureKpa(amount, CAPACITY);
    }

    public int receiveGas(IndustrialGas resource, int offer, Direction face, int sourceKpa) {
        if (resource == null || offer <= 0) return 0;
        if (gas != null && gas != resource) return 0;
        if (amount > 0 && sourceKpa < pressureKpa()) return 0;
        int accepted = Math.min(offer, CAPACITY - amount);
        if (accepted <= 0) return 0;
        gas = resource;
        amount += accepted;
        sync();
        return accepted;
    }

    public int extractGas(IndustrialGas wanted, int maxAmount) {
        if (maxAmount <= 0 || gas == null || amount <= 0) return 0;
        if (wanted != null && wanted != gas) return 0;
        int taken = Math.min(amount, maxAmount);
        amount -= taken;
        if (amount == 0) gas = null;
        sync();
        return taken;
    }

    public int comparator() {
        if (amount <= 0) return 0;
        return Math.min(15, 1 + (int) ((amount * 14L) / CAPACITY));
    }

    @Override
    public Component statusTitle() {
        return Component.translatable("block.quantumindustries.pressurized_gas_tank");
    }

    @Override
    public Component statusDetail() {
        if (gas == null || amount <= 0) {
            return Component.translatable("message.quantumindustries.pressurized_gas_tank.empty", CAPACITY);
        }
        return Component.translatable("message.quantumindustries.pressurized_gas_tank.status", gas.displayName(), amount, CAPACITY, pressureKpa());
    }

    @Override
    public State statusState() {
        if (amount <= 0) return State.IDLE;
        return amount >= CAPACITY ? State.READY : State.WORKING;
    }

    @Override
    public float statusProgress() {
        return amount <= 0 ? 0f : Math.min(1f, (float) amount / CAPACITY);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (gas != null && amount > 0) {
            output.putString("gas", gas.id.toString());
        }
        output.putInt("amount", amount);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gas = IndustrialGas.byId(input.getStringOr("gas", ""));
        amount = gas == null ? 0 : Math.clamp(input.getIntOr("amount", 0), 0, CAPACITY);
        if (amount == 0) gas = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveCustomOnly(lookup);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
