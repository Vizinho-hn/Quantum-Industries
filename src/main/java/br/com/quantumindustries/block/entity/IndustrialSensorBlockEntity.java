package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.thermal.ThermalInspectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Telemetry comparator that emits a redstone signal when temperature, pressure, or energy behind it meets a threshold. */
public final class IndustrialSensorBlockEntity extends BlockEntity implements MachineStatusInspectable {
    public enum Mode {
        TEMP("temperature"),
        PRESSURE("pressure"),
        ENERGY("energy");

        public final String label;

        Mode(String label) {
            this.label = label;
        }

        public Mode next() {
            Mode[] values = values();
            return values[(ordinal() + 1) % values.length];
        }

        public static Mode byOrdinal(int ordinal) {
            Mode[] values = values();
            return ordinal >= 0 && ordinal < values.length ? values[ordinal] : TEMP;
        }
    }

    public static final int[] THRESHOLDS = {25, 50, 75, 90};
    private static final int MAX_TEMP_C = 800;
    private static final int MAX_PRESSURE_KPA = 400;
    private static final int SAMPLE_INTERVAL_TICKS = 5;

    private Mode mode = Mode.TEMP;
    private int thresholdIndex = 1; // Default 50%
    private int lastPct = 0;

    public IndustrialSensorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.INDUSTRIAL_SENSOR_ENTITY.get(), pos, state);
    }

    public Mode mode() {
        return mode;
    }

    public int thresholdIndex() {
        return thresholdIndex;
    }

    public int thresholdPercent() {
        return THRESHOLDS[thresholdIndex];
    }

    public int lastPercent() {
        return lastPct;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (server.getGameTime() % SAMPLE_INTERVAL_TICKS != 0) return;
        sampleAndUpdate(server);
    }

    private void sampleAndUpdate(ServerLevel server) {
        int pct = readTargetPercent(server);
        boolean active = pct >= thresholdPercent();
        BlockState current = getBlockState();
        boolean wasActive = current.getValueOrElse(BlockStateProperties.POWERED, false);

        boolean changedPct = pct != lastPct;
        lastPct = pct;

        if (active != wasActive) {
            BlockState next = current.setValue(BlockStateProperties.POWERED, active);
            server.setBlock(worldPosition, next, Block.UPDATE_ALL);
            server.updateNeighborsAt(worldPosition, next.getBlock());
            for (Direction direction : Direction.values()) {
                server.updateNeighborsAt(worldPosition.relative(direction), next.getBlock());
            }
            setChanged();
        } else if (changedPct) {
            sync();
        }
    }

    private int readTargetPercent(ServerLevel server) {
        Direction facing = getBlockState().getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        BlockPos behindPos = worldPosition.relative(facing.getOpposite());
        if (!server.hasChunkAt(behindPos)) return 0;

        BlockEntity target = server.getBlockEntity(behindPos);
        if (target == null) return 0;

        return switch (mode) {
            case TEMP -> {
                if (target instanceof ThermalInspectable thermal) {
                    int tempC = thermal.thermalSnapshot().temperatureC();
                    yield Math.clamp((tempC * 100) / MAX_TEMP_C, 0, 100);
                }
                yield 0;
            }
            case PRESSURE -> {
                int kpa = 0;
                if (target instanceof PressurizedGasTankBlockEntity tank) {
                    kpa = tank.pressureKpa();
                } else if (target instanceof GasTankBlockEntity tank) {
                    kpa = tank.pressureKpa();
                } else if (target instanceof GasTransporterBlockEntity pipe) {
                    kpa = pipe.pressureKpa();
                }
                yield Math.clamp((kpa * 100) / MAX_PRESSURE_KPA, 0, 100);
            }
            case ENERGY -> {
                if (target instanceof EnergyInspectable energy) {
                    int pct = (int) (((long) energy.energy() * 100L) / Math.max(1, energy.capacity()));
                    yield Math.clamp(pct, 0, 100);
                }
                yield 0;
            }
        };
    }

    public void cycle(ServerPlayer player, boolean shift) {
        if (shift) {
            thresholdIndex = (thresholdIndex + 1) % THRESHOLDS.length;
        } else {
            mode = mode.next();
        }
        if (level instanceof ServerLevel server) {
            sampleAndUpdate(server);
        }
        sync();
        boolean powered = getBlockState().getValueOrElse(BlockStateProperties.POWERED, false);
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.industrial_sensor." + (powered ? "on" : "off"),
                Component.translatable("message.quantumindustries.industrial_sensor." + mode.label), lastPct, thresholdPercent()));
    }

    @Override
    public Component statusTitle() {
        return Component.translatable("block.quantumindustries.industrial_sensor");
    }

    @Override
    public Component statusDetail() {
        boolean powered = getBlockState().getValueOrElse(BlockStateProperties.POWERED, false);
        return Component.translatable("message.quantumindustries.industrial_sensor." + (powered ? "on" : "off"),
                Component.translatable("message.quantumindustries.industrial_sensor." + mode.label), lastPct, thresholdPercent());
    }

    @Override
    public State statusState() {
        return getBlockState().getValueOrElse(BlockStateProperties.POWERED, false) ? State.READY : State.IDLE;
    }

    @Override
    public float statusProgress() {
        return Math.clamp(lastPct / 100f, 0f, 1f);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("mode", mode.ordinal());
        output.putInt("threshold", thresholdIndex);
        output.putInt("lastPct", lastPct);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        mode = Mode.byOrdinal(input.getIntOr("mode", 0));
        thresholdIndex = Math.clamp(input.getIntOr("threshold", 1), 0, THRESHOLDS.length - 1);
        lastPct = Math.clamp(input.getIntOr("lastPct", 0), 0, 100);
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
