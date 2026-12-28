package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.WaterInlet;
import br.com.quantumindustries.thermal.ThermalBody;
import br.com.quantumindustries.thermal.ThermalInspectable;
import br.com.quantumindustries.thermal.ThermalNetwork;
import br.com.quantumindustries.thermal.ThermalParticipant;
import br.com.quantumindustries.thermal.ThermalSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Thermal sink offering passive radiator cooling or evaporative water-assisted cooling. */
public final class CoolingTowerBlockEntity extends BlockEntity
        implements ThermalParticipant, ThermalInspectable, MachineStatusInspectable {
    public static final int WATER_CAPACITY = 4000;
    public static final int WATER_PER_PULSE = 25;
    private static final int WATER_BUCKET_MB = 1000;
    private static final int PULSE_INTERVAL_TICKS = 10;
    private static final int ACTIVE_DELTA_TEMP_C = 5;

    private static final String THERMAL_PREFIX = "thermal_";
    private static final String WATER_PREFIX = "water_";

    private static final int INITIAL_TEMP_C = 20;
    private static final int HEAT_CAPACITY_TU_PER_C = 400;
    private static final int PASSIVE_CONDUCTANCE_MILLI = 60;
    private static final int INSULATION_PERMIL = 0;
    private static final int MIN_OPERATING_TEMP_C = -60;
    private static final int MAX_OPERATING_TEMP_C = 1200;
    private static final int CONTACT_CONDUCTANCE_MILLI = 500;
    private static final int PASSIVE_COOLING_CONDUCTANCE_MILLI = 220;
    private static final int EVAPORATIVE_COOLING_CONDUCTANCE_MILLI = 850;

    private final ThermalBody body = new ThermalBody(
            INITIAL_TEMP_C,
            HEAT_CAPACITY_TU_PER_C,
            PASSIVE_CONDUCTANCE_MILLI,
            INSULATION_PERMIL,
            MIN_OPERATING_TEMP_C,
            MAX_OPERATING_TEMP_C
    );

    private final FluidStacksResourceHandler waterTank = new FluidStacksResourceHandler(1, WATER_CAPACITY) {
        @Override
        public boolean isValid(int slot, FluidResource resource) {
            return resource.is(Fluids.WATER) && super.isValid(slot, resource);
        }

        @Override
        protected void onContentsChanged(int slot, FluidStack stack) {
            if (level instanceof ServerLevel) {
                setChanged();
            }
        }
    };

    private final WaterInlet waterInlet = new WaterInlet(this, waterTank);

    private boolean evaporativeActive;

    public CoolingTowerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COOLING_TOWER_ENTITY.get(), pos, state);
    }

    public ResourceHandler<FluidResource> fluid(Direction side) {
        return waterInlet;
    }

    public boolean addWaterBucket() {
        if (waterTank.getAmountAsInt(0) > WATER_CAPACITY - WATER_BUCKET_MB) {
            return false;
        }
        try (var tx = Transaction.openRoot()) {
            int inserted = waterTank.insert(FluidResource.of(Fluids.WATER), WATER_BUCKET_MB, tx);
            if (inserted == WATER_BUCKET_MB) {
                tx.commit();
                setChanged();
                return true;
            }
        }
        return false;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;

        long previousEnergy = body.thermalEnergyTu();
        int previousWater = waterTank.getAmountAsInt(0);
        long gameTime = server.getGameTime();

        body.beginTick(gameTime);
        ThermalNetwork.stepNeighbors(server, worldPosition, this);

        int ambient = ThermalNetwork.ambientAt(server, worldPosition);
        boolean wantsEvaporative = body.temperatureC() > ambient + ACTIVE_DELTA_TEMP_C
                && waterTank.getAmountAsInt(0) >= WATER_PER_PULSE
                && waterTank.getResource(0).is(Fluids.WATER);

        int activeConductance;
        if (wantsEvaporative) {
            activeConductance = EVAPORATIVE_COOLING_CONDUCTANCE_MILLI;
            evaporativeActive = true;
            if (gameTime % PULSE_INTERVAL_TICKS == 0) {
                try (var tx = Transaction.openRoot()) {
                    if (waterTank.extract(FluidResource.of(Fluids.WATER), WATER_PER_PULSE, tx) == WATER_PER_PULSE) {
                        tx.commit();
                        server.sendParticles(
                                ParticleTypes.CLOUD,
                                worldPosition.getX() + 0.5,
                                worldPosition.getY() + 1.05,
                                worldPosition.getZ() + 0.5,
                                1,
                                0.15,
                                0.05,
                                0.15,
                                0.01
                        );
                    }
                }
            }
        } else {
            activeConductance = PASSIVE_COOLING_CONDUCTANCE_MILLI;
            evaporativeActive = false;
        }

        body.stepAmbient(ambient, activeConductance);

        if (previousEnergy != body.thermalEnergyTu() || previousWater != waterTank.getAmountAsInt(0)) {
            setChanged();
        }
    }

    public boolean touch(ServerPlayer player, ItemStack stack, InteractionHand hand) {
        if (stack.is(Items.WATER_BUCKET)) {
            if (addWaterBucket() && !player.hasInfiniteMaterials()) {
                ItemStack emptyBucket = new ItemStack(Items.BUCKET);
                if (stack.getCount() == 1) {
                    player.setItemInHand(hand, emptyBucket);
                } else {
                    stack.shrink(1);
                    player.getInventory().placeItemBackInInventory(emptyBucket);
                }
            }
            player.sendOverlayMessage(statusDetail());
            return true;
        }
        if (stack.isEmpty()) {
            player.sendOverlayMessage(statusDetail());
            return true;
        }
        return false;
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
    public Component statusTitle() {
        return Component.translatable("block.quantumindustries.cooling_tower");
    }

    @Override
    public Component statusDetail() {
        String mode = evaporativeActive ? "Evaporative" : "Passive";
        return Component.literal(body.temperatureC() + " °C | "
                + waterTank.getAmountAsInt(0) + "/" + WATER_CAPACITY + " mB H2O (" + mode + ")");
    }

    @Override
    public State statusState() {
        if (evaporativeActive) {
            return State.WORKING;
        }
        return body.temperatureC() > body.lastAmbientC() + ACTIVE_DELTA_TEMP_C ? State.READY : State.IDLE;
    }

    @Override
    public float statusProgress() {
        return (float) waterTank.getAmountAsInt(0) / WATER_CAPACITY;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        body.save(out, THERMAL_PREFIX);
        waterTank.serialize(out.child(WATER_PREFIX));
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        body.load(in, THERMAL_PREFIX, INITIAL_TEMP_C);
        waterTank.deserialize(in.childOrEmpty(WATER_PREFIX));
        evaporativeActive = false;
    }
}
