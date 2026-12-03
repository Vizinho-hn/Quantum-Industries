package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import br.com.quantumindustries.mechanical.WindField;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class WindTurbineBlockEntity extends RotationalBlockEntity {
    public static final int YAW_SYNC_INTERVAL = 5;
    private static final float MAX_YAW_STEP = 2.5f;
    private long sampledAt = Long.MIN_VALUE;
    private long clearanceCheckedAt = Long.MIN_VALUE;
    private boolean exposed;
    private float heading;
    private int windDrive;
    private WindField.Sample wind = new WindField.Sample(0, 0, 0);

    public WindTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WIND_TURBINE_ENTITY.get(), pos, state);
        heading = Mth.wrapDegrees(facing().toYRot() + 180);
    }

    public Direction facing() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    @Override public Direction.Axis axle() { return facing().getClockWise().getAxis(); }
    @Override public boolean connectsMechanical(Direction side) { return side == facing().getClockWise(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return 7.0; }
    @Override public double kineticDrag() { return sourceCapacity() > 0 ? 2.6 : 18.0; }
    @Override public double maxAngularSpeed() { return 6.0; }

    public float heading() { return heading; }
    public WindField.Sample wind() { return wind; }

    public void tickWind() {
        tickTransmission();
        if (level instanceof ServerLevel server && server.getGameTime() % YAW_SYNC_INTERVAL == 0) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            setChanged();
        }
    }

    @Override public int sourceCapacity() {
        if (!(level instanceof ServerLevel server)) return 0;
        long now = server.getGameTime();
        if (sampledAt != now) {
            sampledAt = now;
            if (clearanceCheckedAt == Long.MIN_VALUE || now - clearanceCheckedAt >= 10) {
                clearanceCheckedAt = now;
                exposed = server.dimensionType().hasSkyLight() && hasClearance(server, worldPosition)
                        && server.canSeeSky(worldPosition.above(8));
            }
            wind = WindField.sample(server, worldPosition);
            if (exposed) {
                float error = Mth.wrapDegrees(wind.fromDegrees() - heading);
                heading = Mth.wrapDegrees(heading + Math.clamp(error, -MAX_YAW_STEP, MAX_YAW_STEP));
                double alignment = Math.max(0, Math.cos(Math.toRadians(wind.fromDegrees() - heading)));
                windDrive = (int) Math.min(40, Math.round(.40 * wind.speed() * wind.speed() * alignment));
            } else {
                windDrive = 0;
            }
        }
        return windDrive;
    }

    public static boolean hasClearance(Level level, BlockPos base) {
        for (int height = 1; height <= 2; height++) {
            if (!open(level, base.above(height))) return false;
        }
        for (int height = 3; height <= 7; height++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    if (!open(level, base.offset(x, height, z))) return false;
                }
            }
        }
        return true;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putFloat("wind_heading", heading);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        float saved = in.getFloatOr("wind_heading", facing().toYRot() + 180);
        heading = Float.isFinite(saved) ? Mth.wrapDegrees(saved) : 0;
    }

    private static boolean open(Level level, BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.hasChunkAt(pos) && level.getBlockState(pos).isAir();
    }
}
