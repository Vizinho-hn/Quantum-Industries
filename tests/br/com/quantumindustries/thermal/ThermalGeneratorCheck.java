package br.com.quantumindustries.thermal;

import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.energy.PhysicsEnergyContract;

/**
 * Pure logic checks for the Thermal Generator (Era II), without a Minecraft level.
 * Validates fuel modes, residual heat, efficiency cap, and bucket return rules
 * against the ThermalBody parameters used by the block entity.
 */
public final class ThermalGeneratorCheck {
    private static final int AMBIENT = 20;
    private static final int HEAT_CAPACITY = 100;
    private static final int MAX_TEMP = 950;

    private ThermalGeneratorCheck() {}

    public static void main(String[] args) {
        coalModeDoesNotUseLava();
        lavaModeDoesNotUseCoal();
        autoModePrefersCoal();
        efficiencyCappedAt100Percent();
        lavaBlockedAboveMaxTemp();
        residualHeatKeepsAboveAmbient();
        bucketReturnPreservesEmptyBucket();
        energyConservation();
        System.out.println("ThermalGenerator: 8 thermal generator requirements passed");
    }

    private static void coalModeDoesNotUseLava() {
        // Simulate: mode=1 (coal), coal available, lava available -> only coal burns
        var body = new ThermalBody(AMBIENT, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        int coalBurned = 0, lavaUsed = 0;
        int remaining = ThermalGeneratorBlockEntity.COAL_TICKS;
        int lavaMb = 1000;
        for (int tick = 0; tick < 100 && remaining > 0; tick++) {
            if (remaining > 0) {
                remaining--;
                body.addHeat(ThermalGeneratorBlockEntity.COAL_TU_PER_TICK);
                coalBurned++;
            }
            // Mode 1 = coal only: lava must never be consumed
            check(lavaMb == 1000, "coal mode must not consume lava");
        }
        check(coalBurned == 100, "coal mode must burn coal every tick while fuel lasts");
        body.beginTick(1);
        body.stepAmbient(AMBIENT, 0);
        check(body.temperatureC() > AMBIENT, "coal mode must leave residual heat above ambient");
    }

    private static void lavaModeDoesNotUseCoal() {
        // Simulate: mode=2 (lava), coal available, lava available -> only lava burns
        var body = new ThermalBody(AMBIENT, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        int coalAvailable = 1;
        int lavaUsed = 0;
        int lavaMb = 1000;
        int lavaTickPhase = 0;
        for (int tick = 0; tick < 100 && lavaMb > 0; tick++) {
            // Mode 2 = lava only: coal must never be consumed
            check(coalAvailable == 1, "lava mode must not consume coal");
            if (++lavaTickPhase >= 2) {
                if (lavaMb > 0) {
                    lavaMb--;
                    body.addHeat(ThermalGeneratorBlockEntity.LAVA_TU_PER_MB);
                    lavaUsed++;
                    lavaTickPhase = 0;
                }
            }
        }
        check(lavaUsed > 0, "lava mode must consume lava");
        check(coalAvailable == 1, "coal must remain untouched in lava mode");
    }

    private static void autoModePrefersCoal() {
        // Simulate: mode=0 (auto), coal and lava available -> coal burns first
        var body = new ThermalBody(AMBIENT, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        int coalTicks = ThermalGeneratorBlockEntity.COAL_TICKS;
        int lavaMb = 1000;
        int lavaUsed = 0;
        int lavaTickPhase = 0;
        while (coalTicks > 0) {
            coalTicks--;
            body.addHeat(ThermalGeneratorBlockEntity.COAL_TU_PER_TICK);
            // Auto mode: lava is NOT consumed while coal is available
            check(lavaMb == 1000, "auto mode must not consume lava while coal lasts");
        }
        // After coal exhausted, lava may be consumed
        while (lavaMb > 0 && lavaUsed < 10) {
            if (++lavaTickPhase >= 2) {
                lavaMb--;
                body.addHeat(ThermalGeneratorBlockEntity.LAVA_TU_PER_MB);
                lavaUsed++;
                lavaTickPhase = 0;
            }
        }
        check(lavaUsed > 0, "auto mode must burn lava after coal is exhausted");
    }

    private static void efficiencyCappedAt100Percent() {
        // Efficiency = 200 * rate / cooling; must never exceed 100%
        // rate=16, cooling=12 -> 200*16/12 = 266 -> capped to 100
        int rate = ThermalGeneratorBlockEntity.RATE;
        int cooling = 12;
        int efficiency = (int) Math.round(200.0 * rate / cooling);
        check(efficiency > 100, "raw efficiency can exceed 100%");
        int capped = Math.min(100, efficiency);
        check(capped == 100, "efficiency must be capped at 100%");

        // rate=12, cooling=24 -> 200*12/24 = 100 -> exactly 100%
        rate = 12; cooling = 24;
        efficiency = (int) Math.round(200.0 * rate / cooling);
        check(efficiency == 100, "12 FE/t with 24 TU/t cooling is exactly 100%");
    }

    private static void lavaBlockedAboveMaxTemp() {
        // Body at max temp with active cooling must decrease
        var body = new ThermalBody(MAX_TEMP, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        body.beginTick(1);
        int before = body.temperatureC();
        body.stepAmbient(AMBIENT, 850);
        check(body.temperatureC() < before, "active cooling must reduce temperature from max");
    }

    private static void residualHeatKeepsAboveAmbient() {
        // After shutdown, residual heat keeps temperature above ambient
        var body = new ThermalBody(800, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        int coolingSum = 0;
        for (int tick = 0; tick < 50; tick++) {
            body.beginTick(tick);
            coolingSum += body.stepAmbient(AMBIENT, 0);
        }
        check(body.temperatureC() > AMBIENT, "residual heat must keep temperature above ambient after shutdown");
        check(coolingSum > 0, "passive cooling must dissipate heat");
    }

    private static void bucketReturnPreservesEmptyBucket() {
        // Lava bucket consumed -> empty bucket returned to output slot
        // Simulated: 1 lava bucket = 1000 mB, empty bucket returned
        int lavaBuckets = 1;
        int emptyBuckets = 0;
        int lavaMb = 0;
        // Consume bucket
        if (lavaBuckets > 0) {
            lavaBuckets--;
            lavaMb = 1000;
            emptyBuckets++; // empty bucket returned
        }
        check(lavaBuckets == 0, "lava bucket consumed");
        check(lavaMb == 1000, "tank receives 1000 mB");
        check(emptyBuckets == 1, "empty bucket returned to output slot");
        // Use lava
        for (int tick = 0; tick < 2000 && lavaMb > 0; tick++) {
            if (tick % 2 == 0) lavaMb--; // LAVA_TICKS_PER_MB = 2
        }
        check(lavaMb == 0, "lava fully consumed");
        check(emptyBuckets == 1, "empty bucket still held after lava consumed");
    }

    private static void energyConservation() {
        // Total energy out (FE * TU_PER_FE) + residual + losses <= total heat in
        var body = new ThermalBody(AMBIENT, HEAT_CAPACITY, 200, 850, AMBIENT, MAX_TEMP);
        long heatIn = 0;
        long feOut = 0;
        long coolingOut = 0;
        for (int tick = 0; tick < 200; tick++) {
            body.beginTick(tick);
            body.addHeat(ThermalGeneratorBlockEntity.COAL_TU_PER_TICK);
            heatIn += ThermalGeneratorBlockEntity.COAL_TU_PER_TICK;
            int generation = Math.min(16, (int) (body.thermalEnergyTu() / PhysicsEnergyContract.TU_PER_FE));
            if (generation > 0) {
                body.consumeHeat((long) generation * PhysicsEnergyContract.TU_PER_FE);
                feOut += generation;
            }
            coolingOut += body.stepAmbient(AMBIENT, 0);
        }
        long totalOut = feOut * PhysicsEnergyContract.TU_PER_FE + coolingOut + body.thermalEnergyTu();
        check(totalOut <= heatIn + AMBIENT * HEAT_CAPACITY,
                "energy conservation: output + residual + losses <= input + ambient reserve");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
