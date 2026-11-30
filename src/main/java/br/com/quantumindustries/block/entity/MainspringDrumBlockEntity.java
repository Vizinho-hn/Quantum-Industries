package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.KineticSnapshot;
import br.com.quantumindustries.mechanical.MechanicalNetwork;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * BlockEntity do Tambor de Mola Helicoidal (Ep,e = 0.5 * k * x^2).
 *
 * <p>QKS energy conservation contract:
 * <ul>
 *   <li>WINDING draws real positive mechanical work via {@link KineticNetworkManager#claimLoadWork},
 *       never charging from unpowered coasting or overloaded networks.</li>
 *   <li>Resistive winding load scales from 4 UM at rest up to nominal {@value #WINDING_LOAD} UM near full
 *       tension (matching Hooke's elastic torque &tau; = k&middot;x and letting a 6 UM hand crank wind the
 *       unlocked spring up to ~35% before requiring hydraulic drive).</li>
 *   <li>RELEASING exposes remaining stored energy via {@link #availableDriveWork()} and debits exact
 *       delivered mechanical work via {@link #spendDriveWork(double)}, guaranteeing E_out &le; E_in.</li>
 *   <li>LOCKED retains stored energy and allows the through-axle to freewheel without jamming the network.</li>
 * </ul>
 */
public final class MainspringDrumBlockEntity extends RotationalBlockEntity {
    public static final double SPRING_CONSTANT_K = 1200.0;
    public static final double MAX_ENERGY_JOULES = 0.5 * SPRING_CONSTANT_K;
    private static final int MIN_WINDING_LOAD = 4;
    private static final int WINDING_LOAD = 10;
    private static final int MAX_PEAK_TORQUE = 28;
    private static final double SYNC_THRESHOLD = 0.0025;

    private Mode mode = Mode.WINDING;
    private boolean redstoneReleasing = false;
    private double tension = 0.0;
    private double previousTension = 0.0;
    private double lastSyncedTension = 0.0;
    private int windingDirection = 1;
    private long visualUpdateTick = Long.MIN_VALUE;

    public MainspringDrumBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MAINSPRING_DRUM_ENTITY.get(), pos, state);
    }

    public enum Mode {
        WINDING("winding"),
        LOCKED("locked"),
        RELEASING("releasing");

        private final String key;

        Mode(String key) {
            this.key = key;
        }

        public Mode next() {
            return switch (this) {
                case WINDING -> LOCKED;
                case LOCKED -> RELEASING;
                case RELEASING -> WINDING;
            };
        }

        public String translationKey() {
            return "gui.quantumindustries.mainspring_drum.mode." + key;
        }
    }

    public void tickServer() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }

        boolean signal = server.hasNeighborSignal(worldPosition);
        if (signal != redstoneReleasing) {
            redstoneReleasing = signal;
            syncClient();
            MechanicalNetwork.invalidate(server);
        }

        tickTransmission();
        KineticSnapshot snap = KineticNetworkManager.snapshot(server, worldPosition);
        Mode effective = effectiveMode();

        if (effective == Mode.WINDING && requestedLoad() > 0 && snap.powered()) {
            double work = KineticNetworkManager.claimLoadWork(server, worldPosition);
            if (work > 0.0 && tension < 1.0) {
                if (snap.spinDirection() != 0) {
                    windingDirection = snap.spinDirection();
                }
                double currentEnergy = elasticEnergyJoules();
                double newEnergy = Math.min(MAX_ENERGY_JOULES, currentEnergy + work);
                double nextTension = Math.min(1.0, Math.sqrt(2.0 * newEnergy / SPRING_CONSTANT_K));
                updateTension(nextTension, false);
            }
        }
    }

    private void updateTension(double nextTension, boolean forceSync) {
        double clamped = Math.clamp(nextTension, 0.0, 1.0);
        if (Math.abs(clamped - tension) <= 1e-9 && !forceSync) {
            return;
        }
        previousTension = tension;
        tension = clamped;
        visualUpdateTick = level == null ? Long.MIN_VALUE : level.getGameTime();
        setChanged();
        boolean crossedBoundary = (clamped == 0.0 && lastSyncedTension > 0.0)
                || (clamped >= 1.0 - 1e-6 && lastSyncedTension < 1.0 - 1e-6);
        if (forceSync || crossedBoundary || Math.abs(clamped - lastSyncedTension) >= SYNC_THRESHOLD) {
            lastSyncedTension = clamped;
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void syncClient() {
        setChanged();
        lastSyncedTension = tension;
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public void refreshRedstoneSignal() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        boolean signal = server.hasNeighborSignal(worldPosition);
        if (signal != redstoneReleasing) {
            redstoneReleasing = signal;
            syncClient();
            MechanicalNetwork.invalidate(server);
        }
    }

    public Mode effectiveMode() {
        if ((redstoneReleasing || (level != null && level.hasNeighborSignal(worldPosition))) && tension > 0.0) {
            return Mode.RELEASING;
        }
        return mode;
    }

    public double tension() {
        return tension;
    }

    public double visualTension(float partialTick) {
        double frac = (level != null && level.getGameTime() == visualUpdateTick) ? partialTick : 1.0;
        return Mth.lerp(frac, previousTension, tension);
    }

    public int windingDirection() {
        return windingDirection;
    }

    public void cycleMode() {
        mode = mode.next();
        syncClient();
        if (level instanceof ServerLevel server) {
            MechanicalNetwork.invalidate(server);
        }
    }

    /**
     * Transfers stored QKS work to a portable spring while the drive is locked.
     * Three units of stored work purchase one assisted operation.
     */
    public int chargePortableSpring(net.minecraft.world.item.ItemStack stack) {
        if (!(level instanceof ServerLevel) || effectiveMode() != Mode.LOCKED
                || !stack.is(br.com.quantumindustries.ModItems.IMPACT_PICKAXE.get())) return 0;
        double energy = elasticEnergyJoules();
        int affordable = (int) (energy / 3.0);
        int steps = br.com.quantumindustries.item.personal.ImpactPickaxeItem.addCharge(stack, affordable);
        if (steps > 0) {
            updateTension(Math.sqrt(2.0 * Math.max(0.0, energy - 3.0 * steps) / SPRING_CONSTANT_K), true);
        }
        return steps;
    }

    public double elasticEnergyJoules() {
        return 0.5 * SPRING_CONSTANT_K * tension * tension;
    }

    public Component statusLine() {
        return Component.translatable(
                "gui.quantumindustries.mainspring_drum.status",
                Component.translatable(effectiveMode().translationKey()),
                String.format("%.0f", tension * 100.0),
                String.format("%.0f", elasticEnergyJoules()));
    }

    @Override
    public Direction.Axis axle() {
        return getBlockState().getValue(BlockStateProperties.AXIS);
    }

    @Override
    public boolean allowsCrank() {
        return true;
    }

    @Override
    public int sourceDirection() {
        return effectiveMode() == Mode.RELEASING ? -windingDirection : 1;
    }

    @Override
    public int sourceCapacity() {
        if (effectiveMode() == Mode.RELEASING && tension > 1e-3) {
            return Math.max(2, (int) Math.round(MAX_PEAK_TORQUE * tension));
        }
        return effectiveMode() == Mode.WINDING ? super.sourceCapacity() : 0;
    }

    @Override
    public double availableDriveWork() {
        return effectiveMode() == Mode.RELEASING ? elasticEnergyJoules() : Double.POSITIVE_INFINITY;
    }

    @Override
    public void spendDriveWork(double work) {
        if (work <= 0.0 || tension <= 0.0) {
            return;
        }
        double remaining = Math.max(0.0, elasticEnergyJoules() - work);
        double next = remaining <= 1e-6 ? 0.0 : Math.sqrt(2.0 * remaining / SPRING_CONSTANT_K);
        updateTension(next, remaining <= 1e-6);
    }

    @Override
    public int requestedLoad() {
        if (effectiveMode() == Mode.WINDING && tension < 1.0 - 1e-6) {
            return Math.clamp((int) Math.ceil(MIN_WINDING_LOAD + (WINDING_LOAD - MIN_WINDING_LOAD) * tension),
                    MIN_WINDING_LOAD, WINDING_LOAD);
        }
        return 0;
    }

    @Override
    public double kineticInertia() {
        return 4.5;
    }

    @Override
    public double kineticDrag() {
        return 0.05;
    }

    @Override
    public double staticFrictionTorque() {
        return 0.05;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("spring_mode", mode.name());
        output.putDouble("spring_tension", tension);
        output.putInt("spring_wind_dir", windingDirection);
        output.putBoolean("spring_redstone", redstoneReleasing);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        previousTension = tension;
        try {
            mode = Mode.valueOf(input.getStringOr("spring_mode", Mode.WINDING.name()));
        } catch (IllegalArgumentException ignored) {
            mode = Mode.WINDING;
        }
        double loaded = input.getDoubleOr("spring_tension", 0.0);
        tension = Double.isFinite(loaded) ? Math.clamp(loaded, 0.0, 1.0) : 0.0;
        lastSyncedTension = tension;
        windingDirection = input.getIntOr("spring_wind_dir", 1) < 0 ? -1 : 1;
        redstoneReleasing = input.getBooleanOr("spring_redstone", false);
        visualUpdateTick = level == null ? Long.MIN_VALUE : level.getGameTime();
        if (visualUpdateTick == Long.MIN_VALUE) {
            previousTension = tension;
        }
    }
}
