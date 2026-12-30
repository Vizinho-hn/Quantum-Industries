package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CombustionGeneratorModel;
import br.com.quantumindustries.energy.ConversionPower;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.ThermalExchange;
import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.fluid.FluidInspectable;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.thermal.ThermalInspectable;
import br.com.quantumindustries.thermal.ThermalSnapshot;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Era II Combustion Generator: burns solid furnace fuels (6 FE/t), molten lava from an
 * internal 4,000 mB tank (8 FE/t), or co-fires both (10 FE/t) with full QUI telemetry.
 */
public final class CombustionGeneratorBlockEntity extends BlockEntity
        implements EnergyInspectable, FluidInspectable, MachineStatusInspectable, ThermalInspectable, MachineFaces.Owner {
    public static final int CAPACITY = CombustionGeneratorModel.CAPACITY;
    public static final int TRANSFER = CombustionGeneratorModel.TRANSFER;
    public static final int LAVA_CAPACITY = CombustionGeneratorModel.LAVA_CAPACITY;
    public static final int SOLID_SLOT = 0;
    public static final int LAVA_BUCKET_SLOT = 1;
    public static final int BUCKET_OUT_SLOT = 2;
    public static final int SLOT_COUNT = 3;
    public static final String TITLE_KEY = "block.quantumindustries.combustion_generator";

    public enum Condition { NO_FUEL, FULL, GENERATING_SOLID, GENERATING_LAVA, GENERATING_DUAL }

    private final MachineFaces faces = new MachineFaces();
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, TRANSFER, TRANSFER);
    private final TransferBudget budget = new TransferBudget(TRANSFER);
    private final ThermalHistory history = new ThermalHistory();
    private final MachineEnergyPort energyPort =
            new MachineEnergyPort(this, battery, () -> false, () -> true, budget, this::markChanged);

    private boolean loading;
    private boolean portsShown;
    private boolean dirtySync;
    private String operator = "";
    private int burnTicks;
    private int burnTotal;
    private int lavaTickPhase;
    private int generation;
    private int temperatureC = CombustionGeneratorModel.AMBIENT_C;
    private int ambientC = CombustionGeneratorModel.AMBIENT_C;
    private int efficiencyBp;
    private int thermalInput;
    private int syncedLavaMb;
    private Condition condition = Condition.NO_FUEL;

    private final SimpleContainer inventory = new SimpleContainer(SLOT_COUNT) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!loading) markChanged();
        }
    };

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, LAVA_CAPACITY) {
        @Override
        public boolean isValid(int slot, FluidResource resource) {
            return resource.is(Fluids.LAVA) && super.isValid(slot, resource);
        }

        @Override
        protected void onContentsChanged(int slot, FluidStack stack) {
            if (!loading) markChanged();
        }
    };

    private final MachineItemSlot solidFuelPort = new MachineItemSlot(
            this,
            () -> inventory.getItem(SOLID_SLOT),
            stack -> inventory.setItem(SOLID_SLOT, stack),
            CombustionGeneratorModel::isSolidFuel,
            64,
            before -> markChanged());

    public CombustionGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(), pos, state);
    }

    public boolean bind(Player player) {
        if (!(level instanceof ServerLevel server) || player.level() != server
                || !player.mayBuild() || !server.mayInteract(player, worldPosition)) return false;
        if (operator.isEmpty()) {
            operator = player.getUUID().toString();
            markChanged();
        }
        return true;
    }

    public boolean canConfigure(Player player) {
        return level instanceof ServerLevel server && player.level() == server
                && player.mayBuild() && server.mayInteract(player, worldPosition);
    }

    @Override public MachineFaces faces() { return faces; }
    public EnergyHandler energyPort() { return energyPort; }
    public FluidStacksResourceHandler tank() { return tank; }
    public ResourceHandler<ItemResource> itemPort() { return solidFuelPort; }
    public SimpleContainer inventory() { return inventory; }
    public ThermalHistory history() { return history; }

    public ItemStack solidFuel() { return inventory.getItem(SOLID_SLOT); }
    public int burnTicks() { return burnTicks; }
    public int burnTotal() { return burnTotal; }
    public int generation() { return generation; }
    public int temperatureC() { return temperatureC; }
    public int ambientC() { return ambientC; }
    public int efficiencyBp() { return efficiencyBp; }
    public int conditionCode() { return condition.ordinal(); }
    public boolean generating() {
        return condition == Condition.GENERATING_SOLID
                || condition == Condition.GENERATING_LAVA
                || condition == Condition.GENERATING_DUAL;
    }

    /** Remaining solid-fuel burn time in ticks (active ember + queued stack). */
    public int totalSolidRemainingTicks() {
        ItemStack fuel = solidFuel();
        int queued = fuel.isEmpty() ? 0 : fuel.getCount() * CombustionGeneratorModel.solidBurnTicks(fuel);
        return burnTicks + queued;
    }

    /** Remaining lava burn time in ticks at 1 mB per 2 ticks. */
    public int totalLavaRemainingTicks() {
        return storedFluid() * CombustionGeneratorModel.LAVA_TICKS_PER_MB;
    }

    public boolean canInsertFuel(ItemStack stack) {
        if (!(level instanceof ServerLevel) || stack.isEmpty() || !CombustionGeneratorModel.isSolidFuel(stack)) return false;
        ItemStack current = solidFuel();
        int limit = inventory.getMaxStackSize(stack);
        return current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack) && current.getCount() < limit;
    }

    public boolean insertFuel(ItemStack stack) {
        if (!canInsertFuel(stack)) return false;
        inventory.setItem(SOLID_SLOT, stack.copyWithCount(solidFuel().getCount() + 1));
        stack.shrink(1);
        return true;
    }

    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int storedFluid() {
        return level != null && level.isClientSide() ? syncedLavaMb : tank.getAmountAsInt(0);
    }
    @Override public int fluidCapacity() { return LAVA_CAPACITY; }

    @Override
    public int extractEnergy(int offered) {
        if (!(level instanceof ServerLevel server) || offered <= 0) return 0;
        int extracted;
        try (var tx = Transaction.openRoot()) {
            extracted = battery.extract(Math.min(offered, budget.extractRemaining(server.getGameTime())), tx);
            if (extracted > 0) tx.commit();
        }
        if (extracted > 0) {
            budget.recordExtract(server.getGameTime(), extracted);
            markChanged();
        }
        return extracted;
    }

    private void drainLavaBucketSlot() {
        ItemStack bucketIn = inventory.getItem(LAVA_BUCKET_SLOT);
        if (!CombustionGeneratorModel.isLavaContainer(bucketIn)) return;
        if (LAVA_CAPACITY - storedFluid() < CombustionGeneratorModel.LAVA_BUCKET_MB) return;
        ItemStack out = inventory.getItem(BUCKET_OUT_SLOT);
        if (!out.isEmpty() && (!out.is(Items.BUCKET) || out.getCount() >= out.getMaxStackSize())) return;

        try (var tx = Transaction.openRoot()) {
            int inserted = tank.insert(FluidResource.of(Fluids.LAVA), CombustionGeneratorModel.LAVA_BUCKET_MB, tx);
            if (inserted == CombustionGeneratorModel.LAVA_BUCKET_MB) {
                tx.commit();
                bucketIn.shrink(1);
                if (bucketIn.isEmpty()) inventory.setItem(LAVA_BUCKET_SLOT, ItemStack.EMPTY);
                if (out.isEmpty()) inventory.setItem(BUCKET_OUT_SLOT, new ItemStack(Items.BUCKET));
                else out.grow(1);
                markChanged();
            }
        }
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!portsShown) {
            MachineFaces.show(server, this);
            portsShown = true;
        }

        int prevEnergy = energy();
        int prevGen = generation;
        int prevBurn = burnTicks;
        int prevTemp = temperatureC;
        int prevLava = storedFluid();
        Condition prevCondition = condition;

        if (server.getGameTime() % 20 == 0 || history.count() == 0) {
            ambientC = ThermalExchange.ambient(
                    server.getBiome(worldPosition).value().getBaseTemperature(),
                    server.dimension().equals(Level.NETHER));
        }

        drainLavaBucketSlot();

        boolean solidActive = false;
        boolean lavaActive = false;
        generation = 0;

        boolean hasSolidSource = burnTicks > 0 || CombustionGeneratorModel.isSolidFuel(solidFuel());
        boolean hasLavaSource = storedFluid() > 0;
        int neededRate = CombustionGeneratorModel.generationPerTick(hasSolidSource, hasLavaSource);
        boolean hasBufferRoom = neededRate > 0 && CAPACITY - energy() >= neededRate;

        if (!hasSolidSource && !hasLavaSource) {
            lavaTickPhase = 0;
            condition = Condition.NO_FUEL;
        } else if (!hasBufferRoom) {
            condition = Condition.FULL;
        } else {
            // Solid fuel step
            if (burnTicks > 0) {
                burnTicks--;
                solidActive = true;
            } else if (CombustionGeneratorModel.isSolidFuel(solidFuel())) {
                int duration = CombustionGeneratorModel.solidBurnTicks(solidFuel());
                ItemStack fuel = solidFuel();
                fuel.shrink(1);
                if (fuel.isEmpty()) inventory.setItem(SOLID_SLOT, ItemStack.EMPTY);
                burnTotal = duration;
                burnTicks = duration - 1;
                solidActive = true;
            }

            // Lava fuel step (1 mB per 2 ticks)
            if (storedFluid() > 0) {
                lavaActive = true;
                lavaTickPhase++;
                if (lavaTickPhase >= CombustionGeneratorModel.LAVA_TICKS_PER_MB) {
                    try (var tx = Transaction.openRoot()) {
                        int drained = tank.extract(FluidResource.of(Fluids.LAVA), 1, tx);
                        if (drained == 1) {
                            tx.commit();
                            lavaTickPhase = 0;
                        } else {
                            lavaActive = false;
                        }
                    }
                }
            } else {
                lavaTickPhase = 0;
            }

            int offered = CombustionGeneratorModel.generationPerTick(solidActive, lavaActive);
            if (offered > 0) {
                try (var tx = Transaction.openRoot()) {
                    generation = battery.insert(offered, tx);
                    if (generation > 0) tx.commit();
                }
            }

            if (solidActive && lavaActive) condition = Condition.GENERATING_DUAL;
            else if (lavaActive) condition = Condition.GENERATING_LAVA;
            else if (solidActive) condition = Condition.GENERATING_SOLID;
            else condition = Condition.NO_FUEL;
        }

        int targetTemp = CombustionGeneratorModel.targetTemperatureC(solidActive, lavaActive, ambientC);
        temperatureC = CombustionGeneratorModel.stepTemperatureC(temperatureC, targetTemp);
        efficiencyBp = CombustionGeneratorModel.efficiencyBasisPoints(solidActive, lavaActive, temperatureC);
        thermalInput = CombustionGeneratorModel.thermalInputTu(generation, efficiencyBp);

        history.tick(temperatureC, ambientC, thermalInput, generation, 0);

        ConversionPower.distribute(server, worldPosition, this::energy, this::extractEnergy, budget);

        boolean lit = solidActive || lavaActive;
        if (getBlockState().getValue(BlockStateProperties.LIT) != lit) {
            server.setBlock(worldPosition, getBlockState().setValue(BlockStateProperties.LIT, lit), Block.UPDATE_ALL);
        }

        if (prevEnergy != energy() || prevGen != generation || prevBurn != burnTicks
                || prevTemp != temperatureC || prevLava != storedFluid() || prevCondition != condition) {
            markChanged();
        }
        if (prevCondition != condition || (dirtySync && server.getGameTime() % 10 == 0)) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            dirtySync = false;
        }
    }

    private void markChanged() {
        setChanged();
        dirtySync = true;
    }

    @Override
    public ThermalSnapshot thermalSnapshot() {
        int heatCap = 12;
        long thermalEnergy = (long) Math.max(0, temperatureC - ambientC) * heatCap;
        return new ThermalSnapshot(temperatureC, ambientC, thermalEnergy, heatCap,
                thermalInput, generation, thermalInput - generation,
                ambientC, CombustionGeneratorModel.MAX_TEMP_C, List.of());
    }

    @Override public Component inspectTitle() { return Component.translatable(TITLE_KEY); }
    @Override public Component fluidTitle() { return inspectTitle(); }
    @Override public Component statusTitle() { return inspectTitle(); }

    @Override
    public Component inspectDetail() {
        return Component.translatable("message.quantumindustries.combustion_generator.status",
                energy(), CAPACITY, generation, storedFluid(), LAVA_CAPACITY, temperatureC,
                Component.translatable("message.quantumindustries.combustion_generator." + condition.name().toLowerCase(Locale.ROOT)));
    }

    @Override
    public Component fluidDetail() {
        return Component.translatable("message.quantumindustries.combustion_generator.fluid", storedFluid(), LAVA_CAPACITY);
    }

    @Override
    public Component statusDetail() {
        return Component.translatable("gui.quantumindustries.combustion.compact", generation, temperatureC,
                Component.translatable("message.quantumindustries.combustion_generator." + condition.name().toLowerCase(Locale.ROOT)));
    }

    @Override
    public State statusState() {
        return generating() ? State.WORKING : condition == Condition.FULL ? State.READY : State.BLOCKED;
    }

    @Override
    public float statusProgress() {
        return (float) energy() / CAPACITY;
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        faces.save(out);
        tank.serialize(out);
        out.putInt("stored_fe", energy());
        out.putString("operator", operator);
        out.putInt("burn_ticks", burnTicks);
        out.putInt("burn_total", burnTotal);
        out.putInt("lava_phase", lavaTickPhase);
        out.putInt("generation", generation);
        out.putInt("temp_c", temperatureC);
        out.putInt("ambient_c", ambientC);
        out.putInt("efficiency_bp", efficiencyBp);
        out.putInt("condition", condition.ordinal());
        for (int i = 0; i < SLOT_COUNT; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty()) out.store("slot_" + i, ItemStack.CODEC, stack);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        faces.load(in);
        loading = true;
        try {
            tank.deserialize(in);
            for (int i = 0; i < SLOT_COUNT; i++) {
                inventory.setItem(i, in.read("slot_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
            }
        } finally {
            loading = false;
        }
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        operator = in.getStringOr("operator", "");
        burnTicks = Math.max(0, in.getIntOr("burn_ticks", 0));
        burnTotal = Math.max(burnTicks, in.getIntOr("burn_total", burnTicks));
        lavaTickPhase = Math.clamp(in.getIntOr("lava_phase", 0), 0, CombustionGeneratorModel.LAVA_TICKS_PER_MB);
        generation = Math.clamp(in.getIntOr("generation", 0), 0, CombustionGeneratorModel.DUAL_FE_PER_TICK);
        ambientC = Math.clamp(in.getIntOr("ambient_c", CombustionGeneratorModel.AMBIENT_C), -60, 80);
        temperatureC = Math.clamp(in.getIntOr("temp_c", ambientC), -60, CombustionGeneratorModel.MAX_TEMP_C);
        efficiencyBp = Math.clamp(in.getIntOr("efficiency_bp", 0), 0, 10000);
        var values = Condition.values();
        condition = values[Math.clamp(in.getIntOr("condition", 0), 0, values.length - 1)];
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Containers.dropContents(server, pos, inventory);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        faces.writeDisplay(tag);
        tag.putInt("stored_fe", energy());
        tag.putInt("generation", generation);
        tag.putInt("temp_c", temperatureC);
        tag.putInt("lava_mb", storedFluid());
        tag.putInt("condition", condition.ordinal());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput in) {
        faces.load(in);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        generation = Math.clamp(in.getIntOr("generation", 0), 0, CombustionGeneratorModel.DUAL_FE_PER_TICK);
        temperatureC = Math.clamp(in.getIntOr("temp_c", CombustionGeneratorModel.AMBIENT_C), -60, CombustionGeneratorModel.MAX_TEMP_C);
        syncedLavaMb = Math.clamp(in.getIntOr("lava_mb", 0), 0, LAVA_CAPACITY);
        var values = Condition.values();
        condition = values[Math.clamp(in.getIntOr("condition", 0), 0, values.length - 1)];
    }

    @Override
    public void onDataPacket(Connection connection, ValueInput in) {
        handleUpdateTag(in);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
