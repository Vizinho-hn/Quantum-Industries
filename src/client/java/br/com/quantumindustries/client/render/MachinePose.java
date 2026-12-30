package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity;
import br.com.quantumindustries.block.entity.BiofuelMachineBlockEntity;
import br.com.quantumindustries.block.entity.CombustionGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity;
import br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity;
import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.block.entity.GasTransporterBlockEntity;
import br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity;
import br.com.quantumindustries.block.entity.LoadRelayBlockEntity;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.block.entity.SubmersiblePumpBlockEntity;
import br.com.quantumindustries.block.entity.PiezoSwitchBlockEntity;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.block.entity.SteamBoilerBlockEntity;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.block.entity.WireDrawingBenchBlockEntity;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.PlantBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Immutable snapshot for the preview. Never pass a live world or a machine into the GUI render pass. */
public record MachinePose(boolean active, float turns, float fill, float flame, int modules, boolean extended) {
    public MachinePose(boolean active, float turns, float fill) { this(active, turns, fill, 0, 0, false); }
    public static final MachinePose IDLE = new MachinePose(false, 0, 0);

    public static MachinePose capture(BlockEntity entity, float partial) {
        if (entity == null || entity.getLevel() == null) return IDLE;
        long time = entity.getLevel().getGameTime();
        boolean lit = entity.getBlockState().getValueOrElse(BlockStateProperties.LIT, false);
        if (entity instanceof ElectromechanicalPressBlockEntity press)
            return new MachinePose(press.running(), press.strokePhase(partial), 0);
        if (entity instanceof WireDrawingBenchBlockEntity bench)
            return new MachinePose(lit, bench.reelPhase(partial), 0);
        if (entity instanceof ElectricAlloySmelterBlockEntity smelter)
            return new MachinePose(lit, smelter.agitatorTurns(partial), 0);
        if (entity instanceof br.com.quantumindustries.orders.QuantumComputer desk) {
            boolean active = desk.state() == br.com.quantumindustries.orders.QuantumComputer.StateCode.RUNNING;
            return new MachinePose(active, desk.phase(partial), active ? Math.max(.01f, desk.statusProgress()) : 0);
        }
        if (entity instanceof br.com.quantumindustries.matter.AtomicBank bank)
            return new MachinePose(bank.running(), bank.turns(partial), bank.visualProgress(partial));
        if (entity instanceof br.com.quantumindustries.matter.BankArm arm) {
            var bank = arm.center();
            if (bank == null || !bank.busy() || bank.assembling() != arm.assembling()) return IDLE;
            return new MachinePose(bank.running(), bank.turns(partial), bank.visualProgress(partial));
        }
        if (entity instanceof PlantBlockEntity machine)
            return new MachinePose(machine.reason() == PlantBlockEntity.Reason.RUNNING,
                    machine.turns(partial), machine.visualProgress(partial));
        if (entity instanceof MillworkBlockEntity machine)
            return new MachinePose(machine.statusState() == MachineStatusInspectable.State.WORKING,
                    machine.phase(partial), 0);
        if (entity instanceof BellowsEjectorBlockEntity ejector) {
            float compression = ejector.compression(partial);
            return new MachinePose(compression > 0, compression, 0);
        }
        if (entity instanceof LoadRelayBlockEntity relay)
            return new MachinePose(!relay.outputPaused(), relay.contactLift(partial), 0);
        if (entity instanceof PiezoSwitchBlockEntity plate) {
            float compression = plate.compression(partial);
            return new MachinePose(compression > 0, compression, 0);
        }
        if (entity instanceof LeadAcidAccumulatorBlockEntity cell)
            return new MachinePose(false, cell.energy() / (float) cell.capacity(), 0);
        if (entity instanceof PeristalticPumpBlockEntity pump)
            return new MachinePose(pump.lastFlow() > 0, pump.rollerTurns(partial), 0);
        if (entity instanceof SubmersiblePumpBlockEntity pump)
            return new MachinePose(pump.lastFlow() > 0, pump.lastFlow() > 0 ? (time % 16 + partial) / 16f : 0, 0);
        if (entity instanceof BiofuelMachineBlockEntity bio)
            return new MachinePose(bio.working(), bio.turns(partial), bio.storedFluid() / (float) bio.fluidCapacity());
        if (entity instanceof CombustionGeneratorBlockEntity engine) {
            float fill = engine.storedFluid() / (float) CombustionGeneratorBlockEntity.LAVA_CAPACITY;
            return new MachinePose(lit, lit ? (time % 16 + partial) / 16f : 0, fill);
        }
        if (entity instanceof br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity) {
            double phase = (time % 40 + partial) * Math.PI / 20;
            return lit ? new MachinePose(true, 0, (float) (.9 + .07 * Math.sin(phase * 3) + .03 * Math.sin(phase * 7))) : IDLE;
        }
        if (entity instanceof ElectricFurnaceBlockEntity)
            return lit ? new MachinePose(true, (time % 24 + partial) / 24f, 0) : IDLE;
        if (entity instanceof ElectricSawmillBlockEntity saw)
            return new MachinePose(saw.working(), saw.visualProgress(partial) / 10, 0);
        if (entity instanceof ThermoelectricGeneratorBlockEntity unit) {
            int delta = ThermoelectricModel.gradient(unit.hotTemperature(), unit.coldTemperature());
            return new MachinePose(unit.statusState() == MachineStatusInspectable.State.WORKING,
                    (time % 18 + partial) / 18f, Math.min(1, (float) delta / ThermoelectricModel.MAX_HOT),
                    0, ThermalModuleRenderer.capture(unit), false);
        }
        if (entity instanceof SteamBoilerBlockEntity boiler) {
            boolean firing = boiler.statusState() == MachineStatusInspectable.State.WORKING;
            double phase = (time % 32 + partial) * Math.PI / 16;
            float flame = firing ? (float) (.83 + .11 * Math.sin(phase * 3) + .06 * Math.sin(phase * 7)) : 0;
            return new MachinePose(firing, .5f * boiler.outletPressureKpa() / GasTransporterBlockEntity.MAX_KPA,
                    Math.clamp((float) boiler.storedFluid() / boiler.fluidCapacity(), 0, 1), flame, 0, SteamHeadBlock.hasHead(entity.getLevel(), entity.getBlockPos()));
        }
        if (entity instanceof RotaryConversionBlockEntity rotor)
            return new MachinePose(rotor.isSpinning(),
                    (float) (rotor.interpolatedAngleRadians(time + partial) / (2 * Math.PI)), 0, 0, 0,
                    rotor.kind() == IndustrialConversionBlock.Kind.STEAM_ENGINE
                            && SteamHeadBlock.hasHead(entity.getLevel(), entity.getBlockPos()));
        return lit ? new MachinePose(true, 0, 0) : IDLE;
    }

    public float degrees() { return turns * 360; }
}
