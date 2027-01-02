package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.thermal.ThermalBody;
import br.com.quantumindustries.thermal.ThermalInspectable;
import br.com.quantumindustries.thermal.ThermalNetwork;
import br.com.quantumindustries.thermal.ThermalParticipant;
import br.com.quantumindustries.thermal.ThermalSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class ThermalConduitBlockEntity extends BlockEntity
        implements ThermalParticipant, ThermalInspectable {
    private static final String THERMAL_PREFIX = "thermal_";
    private static final int INITIAL_TEMP_C = 20;
    private static final int HEAT_CAPACITY_TU_PER_C = 200;
    private static final int PASSIVE_CONDUCTANCE_MILLI = 8;
    private static final int INSULATION_PERMIL = 800;
    private static final int MIN_OPERATING_TEMP_C = -60;
    private static final int MAX_OPERATING_TEMP_C = 1200;
    private static final int CONTACT_CONDUCTANCE_MILLI = 450;

    private final ThermalBody body = new ThermalBody(
            INITIAL_TEMP_C,
            HEAT_CAPACITY_TU_PER_C,
            PASSIVE_CONDUCTANCE_MILLI,
            INSULATION_PERMIL,
            MIN_OPERATING_TEMP_C,
            MAX_OPERATING_TEMP_C
    );

    public ThermalConduitBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.THERMAL_CONDUIT_ENTITY.get(), pos, state);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        long previousEnergy = body.thermalEnergyTu();
        body.beginTick(server.getGameTime());
        ThermalNetwork.stepNeighbors(server, worldPosition, this);
        body.stepAmbient(ThermalNetwork.ambientAt(server, worldPosition), 0);
        if (previousEnergy != body.thermalEnergyTu()) {
            setChanged();
        }
    }

    @Override
    public ThermalBody thermalBody() {
        return body;
    }

    @Override
    public boolean connectsThermal(Direction face) {
        return true;
    }

    @Override
    public int thermalContactConductanceMilli(Direction face) {
        return CONTACT_CONDUCTANCE_MILLI;
    }

    @Override
    public ThermalSnapshot thermalSnapshot() {
        return body.snapshot(body.temperatureC());
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        body.save(out, THERMAL_PREFIX);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        body.load(in, THERMAL_PREFIX, INITIAL_TEMP_C);
    }
}
