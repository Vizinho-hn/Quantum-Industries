package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.PeristalticPumpBlock;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;

/** The half with the motor takes the cable. Everything it shows and receives belongs to the pump beside it. */
public final class PumpMotorBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable {
    public PumpMotorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PUMP_MOTOR_ENTITY.get(), pos, state); }

    public PeristalticPumpBlockEntity pump() {
        return level == null ? null : PeristalticPumpBlock.pumpAt(level, worldPosition, getBlockState());
    }
    public EnergyHandler energyPort() {
        var pump = pump();
        return pump == null ? null : pump.energyPort();
    }

    @Override public int energy() { var pump = pump(); return pump == null ? 0 : pump.energy(); }
    @Override public int capacity() { var pump = pump(); return pump == null ? 0 : pump.capacity(); }
    @Override public int receiveEnergy(int amount) { var pump = pump(); return pump == null ? 0 : pump.receiveEnergy(amount); }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component inspectDetail() { var pump = pump(); return pump == null ? null : pump.inspectDetail(); }
    @Override public Component statusTitle() { return inspectTitle(); }
    @Override public Component statusDetail() { var pump = pump(); return pump == null ? Component.empty() : pump.statusDetail(); }
    @Override public State statusState() { var pump = pump(); return pump == null ? State.IDLE : pump.statusState(); }
    @Override public float statusProgress() { var pump = pump(); return pump == null ? 0 : pump.statusProgress(); }
}
