package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Mounts atop a gas pipe, tank, bottler, compressor, or regulator and vents excess pressure. */
public final class PressureReliefValveBlockEntity extends BlockEntity {
    public static final int DEFAULT_THRESHOLD = 300, MIN_THRESHOLD = 150, MAX_THRESHOLD = GasTransporterBlockEntity.MAX_KPA, STEP = 50;
    public static final int VENT_RATE = 20;
    private int thresholdKpa = DEFAULT_THRESHOLD;
    private int lastPressureKpa;
    private boolean venting;

    public PressureReliefValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PRESSURE_RELIEF_VALVE_ENTITY.get(), pos, state);
    }

    public int thresholdKpa() { return thresholdKpa; }
    public int lastPressureKpa() { return lastPressureKpa; }
    public boolean venting() { return venting; }

    public int cycleThreshold() {
        thresholdKpa = thresholdKpa >= MAX_THRESHOLD ? MIN_THRESHOLD : thresholdKpa + STEP;
        sync();
        return thresholdKpa;
    }

    public Component status() {
        String stateKey = venting ? "message.quantumindustries.relief_valve.venting" : "message.quantumindustries.relief_valve.ok";
        return Component.translatable("message.quantumindustries.relief_valve.status",
                lastPressureKpa, thresholdKpa, Component.translatable(stateKey));
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        BlockPos below = worldPosition.below();
        if (!server.hasChunkAt(below)) return;
        var neighbor = server.getBlockEntity(below);
        int pressure = 0;
        int vented = 0;
        IndustrialGas ventedGas = null;

        if (neighbor instanceof GasTransporterBlockEntity pipe) {
            pressure = pipe.pressureKpa();
            if (pressure > thresholdKpa && pipe.gas() != null) {
                ventedGas = pipe.gas();
                vented = pipe.ventGas(VENT_RATE);
            }
        } else if (neighbor instanceof GasTankBlockEntity tank) {
            pressure = tank.pressureKpa();
            if (pressure > thresholdKpa && tank.gas() != null) {
                ventedGas = tank.gas();
                vented = tank.extractGas(ventedGas, VENT_RATE, Direction.UP);
            }
        } else if (neighbor instanceof GasBottlerBlockEntity bottler) {
            pressure = bottler.pressureKpa();
            if (pressure > thresholdKpa && bottler.gas() != null) {
                ventedGas = bottler.gas();
                vented = bottler.extractGas(ventedGas, VENT_RATE, Direction.UP);
            }
        } else if (neighbor instanceof GasCompressorBlockEntity comp) {
            pressure = comp.outPressureKpa();
            if (pressure > thresholdKpa && comp.gas() != null) {
                ventedGas = comp.gas();
                vented = comp.extractOutput(ventedGas, VENT_RATE);
            }
        } else if (neighbor instanceof PressureRegulatorBlockEntity reg) {
            pressure = reg.pressureKpa();
            if (pressure > thresholdKpa && reg.gas() != null) {
                ventedGas = reg.gas();
                vented = reg.ventGas(VENT_RATE);
            }
        }

        boolean nowVenting = vented > 0;
        if (nowVenting) {
            server.sendParticles(ParticleTypes.CLOUD,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.02, worldPosition.getZ() + 0.5,
                    2, 0.06, 0.08, 0.06, 0.03);
            if (server.getGameTime() % 12 == 0) {
                server.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                        SoundSource.BLOCKS, 0.18f, 1.6f);
            }
        }
        if (nowVenting != venting || Math.abs(pressure - lastPressureKpa) >= 5) {
            venting = nowVenting;
            lastPressureKpa = pressure;
            sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("threshold", thresholdKpa);
        output.putInt("last_pressure", lastPressureKpa);
        output.putBoolean("venting", venting);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        thresholdKpa = Math.clamp(input.getIntOr("threshold", DEFAULT_THRESHOLD), MIN_THRESHOLD, MAX_THRESHOLD);
        lastPressureKpa = Math.clamp(input.getIntOr("last_pressure", 0), 0, MAX_THRESHOLD);
        venting = input.getBooleanOr("venting", false);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
