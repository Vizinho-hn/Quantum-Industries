package br.com.quantumindustries.engineering;

import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.energy.ThermoelectricModel;
import br.com.quantumindustries.energy.ThermoelectricModel.Coolant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Local opposing contacts for the virtual thermoelectric generator, without world mutations. */
final class ThermalCell {
    private final Coolant coolant;
    private final int hot;
    private int absorbed;
    private int remainder;
    int energy;

    ThermalCell(BlockPos position, VirtualLiquids layout) {
        Coolant best = Coolant.NONE;
        int bestHot = ThermoelectricModel.AMBIENT, bestPower = 0;
        for (var face : Direction.values()) {
            var current = ThermoelectricGeneratorBlockEntity.coolantAt(layout.getBlockState(position.relative(face)));
            int source = ThermoelectricGeneratorBlockEntity.contactTemperature(layout.getBlockState(position.relative(face.getOpposite())));
            int power = ThermoelectricModel.initialPowerNumerator(source, current);
            if (power <= bestPower) continue;
            best = current;
            bestHot = source;
            bestPower = power;
        }
        coolant = best;
        hot = bestHot;
        absorbed = best.initialHeat();
    }

    String diagnostic() {
        if (coolant == Coolant.NONE) return "thermal_no_gradient";
        if (coolant.exhausted(absorbed)) return "thermal_exhausted";
        if (energy >= ThermoelectricGeneratorBlockEntity.CAPACITY) return "generator_full";
        return "thermal_ready";
    }

    int tick() {
        if (coolant == Coolant.NONE || coolant.exhausted(absorbed) || energy >= ThermoelectricGeneratorBlockEntity.CAPACITY) return 0;
        int cold = coolant.temperature(absorbed);
        int total = remainder + ThermoelectricModel.powerNumerator(hot, cold, coolant);
        int produced = Math.min(total / ThermoelectricModel.POWER_SCALE, ThermoelectricGeneratorBlockEntity.CAPACITY - energy);
        energy += produced;
        remainder = energy == ThermoelectricGeneratorBlockEntity.CAPACITY ? 0 : total % ThermoelectricModel.POWER_SCALE;
        if (coolant.finite()) {
            absorbed = Math.clamp(absorbed + ThermoelectricModel.heatFlow(hot, cold, coolant) - produced,
                    coolant.minHeat(), coolant.maxHeat());
        }
        return produced;
    }
}
