package br.com.quantumindustries.engineering;

import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.energy.PhysicsEnergyContract;

/** Local virtual simulation of a Thermal Generator in the engineering editor,
 * without world mutations. Models coal/lava burn, residual heat, the 100%
 * efficiency cap and a bounded FE buffer. */
final class ThermalGeneratorCell {
    private final int capacity = ThermalGeneratorBlockEntity.CAPACITY;
    private final int rate = ThermalGeneratorBlockEntity.RATE;
    private int energy;
    private int coalTicks;
    private int lavaMb;
    private int thermalTu;
    private int temperatureC;

    private static final int MAX_TEMP = 950;
    private static final int HEAT_CAPACITY_TU_PER_C = 100;
    private static final int TU_PER_FE = PhysicsEnergyContract.TU_PER_FE;

    ThermalGeneratorCell(int stock, int lava) {
        this.coalTicks = stock * ThermalGeneratorBlockEntity.COAL_TICKS;
        this.lavaMb = lava;
        this.temperatureC = 20;
    }

    int capacity() { return capacity; }
    int energy() { return energy; }
    int temperatureC() { return temperatureC; }
    int storedLavaMb() { return lavaMb; }
    int remainingBurnTicks() { return coalTicks; }

    /** Extract up to max FE from the internal buffer, return amount extracted. */
    int extractEnergy(int max) {
        int extracted = Math.clamp(max, 0, energy);
        energy -= extracted;
        return extracted;
    }

    String diagnostic() {
        if (energy >= capacity) return "generator_full";
        if (coalTicks > 0 || lavaMb > 0 || thermalTu > 0) return "thermal_ready";
        return "no_input";
    }

    /** Simulate one tick, return FE generated. */
    int tick() {
        int generated = 0;

        boolean room = energy < capacity && temperatureC < MAX_TEMP;
        boolean useCoal = room && coalTicks > 0;
        boolean useLava = room && lavaMb > 0;

        if (useCoal) {
            coalTicks--;
            thermalTu += ThermalGeneratorBlockEntity.COAL_TU_PER_TICK;
            temperatureC = Math.min(MAX_TEMP, temperatureC + 1);
        }
        if (useLava) {
            lavaMb--;
            thermalTu += ThermalGeneratorBlockEntity.LAVA_TU_PER_MB;
            temperatureC = Math.min(MAX_TEMP, temperatureC + 2);
        }

        long ambientReserve = 20L * HEAT_CAPACITY_TU_PER_C;
        long convertibleTu = Math.max(0L, thermalTu - ambientReserve);
        int sourceRate = (useCoal && useLava) ? rate : useCoal ? 8 : useLava ? 12 : rate;
        int operatingRate = Math.clamp((temperatureC - 20) / 30, 0, sourceRate);
        generated = Math.min(operatingRate, Math.min(capacity - energy, (int) (convertibleTu / TU_PER_FE)));
        if (generated > 0) {
            energy += generated;
            thermalTu -= generated * TU_PER_FE;
        }

        // Passive cooling toward ambient
        int cooling = Math.clamp((temperatureC - 20) * 4, 0, 100);
        thermalTu = Math.max(0, thermalTu - cooling);
        temperatureC = Math.max(20, temperatureC - cooling / 100);

        return generated;
    }

    void injectCoal(int count) {
        coalTicks += count * ThermalGeneratorBlockEntity.COAL_TICKS;
    }

    void injectLava(int mb) {
        lavaMb = Math.min(ThermalGeneratorBlockEntity.TANK_CAPACITY, lavaMb + mb);
    }
}
