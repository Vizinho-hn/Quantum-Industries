package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ConversionPower;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.ThermalExchange;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.logistics.MachineFaces;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.thermal.ThermalBody;
import br.com.quantumindustries.thermal.ThermalInspectable;
import br.com.quantumindustries.thermal.ThermalSnapshot;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** QTS fuel generator. All generated FE is paid for from the saved thermal body. */
public final class ThermalGeneratorBlockEntity extends BlockEntity
        implements EnergyInspectable, ThermalInspectable, MachineFaces.Owner {
    public static final int CAPACITY = 8_000;
    public static final int RATE = 16;
    public static final int TRANSFER_RATE = 32;
    public static final int TANK_CAPACITY = 4_000;
    public static final int COAL_TICKS = 1_600;
    public static final int COAL_TU_PER_TICK = 12;
    public static final int LAVA_TU_PER_MB = 24;
    public static final int LAVA_TICKS_PER_MB = 2;
    public static final int TU_PER_FE = br.com.quantumindustries.energy.PhysicsEnergyContract.TU_PER_FE;
    public static final int BUCKET_MB = 1_000;
    public static final int HISTORY = 60;
    private static final int DATA_HISTORY_START = 74;

    private final MachineFaces faces = new MachineFaces();
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, TRANSFER_RATE, TRANSFER_RATE);
    private final TransferBudget transferBudget = new TransferBudget(TRANSFER_RATE);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(
            this, battery, () -> false, () -> true, transferBudget, this::markChanged);
    private final ThermalBody chamber = new ThermalBody(20, 80, 100, 850, 20, 950);
    private final int[][] history = new int[6][HISTORY];
    private int historyCursor;
    private int historyCount;
    private int historyTicks;
    private long generationSum;
    private long exportSum;
    private long temperatureSum;
    private long reserveSum;
    private long thermalSum;
    private long heatInputSum;

    private boolean loading;
    private boolean portsShown;
    private int mode;
    private int remaining;
    private int burnTotal;
    private int lavaTickPhase;
    private int generation;
    private int exported;
    private int heatInput;
    private int coolingTu;
    private int ambientC = 20;
    private int fuelCode;

    public final SimpleContainer stock = new SimpleContainer(3) {
        @Override public void setChanged() {
            super.setChanged();
            if (!loading) markChanged();
        }
    };

    public final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, TANK_CAPACITY) {
        @Override public boolean isValid(int slot, FluidResource fluid) {
            return fluid.is(net.minecraft.world.level.material.Fluids.LAVA) && super.isValid(slot, fluid);
        }
        @Override protected void onContentsChanged(int slot, net.neoforged.neoforge.fluids.FluidStack stack) {
            if (!loading) markChanged();
        }
    };

    public final MachineItemSlot fuelPort = new MachineItemSlot(this,
            () -> stock.getItem(0), stack -> stock.setItem(0, stack),
            ThermalGeneratorBlockEntity::isSolidFuel, 64, before -> markChanged());
    private final MachineItemSlot lavaBucketPort = new MachineItemSlot(this,
            () -> stock.getItem(1), stack -> stock.setItem(1, stack),
            stack -> stack.is(Items.LAVA_BUCKET), 64, before -> markChanged());
    private final MachineItemSlot bucketOutputPort = new MachineItemSlot(this,
            () -> stock.getItem(2), stack -> stock.setItem(2, stack),
            null, 64, before -> markChanged());
    private final ResourceHandler<ItemResource> itemPort = new CombinedResourceHandler<>(fuelPort, lavaBucketPort, bucketOutputPort);

    public ThermalGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.THERMAL_GENERATOR_ENTITY.get(), pos, state);
    }

    public MachineFaces faces() { return faces; }
    public EnergyHandler energyPort() { return energyPort; }
    public ResourceHandler<ItemResource> itemPort() { return itemPort; }
    public SimpleContainer inventory() { return stock; }
    public int mode() { return mode; }
    public int remainingBurnTicks() { return remaining; }
    public int generatedPerTick() { return generation; }
    public int exportedPerTick() { return exported; }
    public int burnTotal() { return burnTotal; }
    public int storedLavaMb() { return tank.getAmountAsInt(0); }
    public long storedThermalTu() { return chamber.thermalEnergyTu(); }
    public int temperatureC() { return chamber.temperatureC(); }
    public int ambientC() { return ambientC; }
    public int fuelCode() { return fuelCode; }
    public int lavaTicksRemaining() { return storedLavaMb() * LAVA_TICKS_PER_MB; }
    public int coolingTuPerTick() { return coolingTu; }
    public int historyCount() { return historyCount; }
    public int historyCursor() { return historyCursor; }
    public ItemStack bucketPreview(int maximum) {
        ItemStack bucket = stock.getItem(2);
        return bucket.isEmpty() || maximum <= 0 ? ItemStack.EMPTY : bucket.copyWithCount(Math.min(maximum, bucket.getCount()));
    }
    public ItemStack extractBucket(int maximum) {
        if (maximum <= 0) return ItemStack.EMPTY;
        ItemStack extracted = stock.removeItem(2, maximum);
        if (!extracted.isEmpty()) markChanged();
        return extracted;
    }

    private static boolean isSolidFuel(ItemStack stack) {
        return stack.is(Items.COAL) || stack.is(Items.CHARCOAL);
    }

    public boolean acceptsCoal(ItemStack stack) {
        if (!(level instanceof ServerLevel) || stack.isEmpty() || mode == 2
                || temperatureC() >= chamber.maxOperatingTempC() || energy() >= CAPACITY || !isSolidFuel(stack)) return false;
        ItemStack current = stock.getItem(0);
        return current.isEmpty() || ItemStack.isSameItemSameComponents(stack, current)
                && current.getCount() < Math.min(64, current.getMaxStackSize());
    }

    public boolean insertCoal(ItemStack packet) {
        if (!acceptsCoal(packet)) return false;
        ItemStack current = stock.getItem(0);
        if (current.isEmpty()) stock.setItem(0, packet.split(1));
        else {
            current.grow(1);
            packet.shrink(1);
            stock.setChanged();
        }
        return true;
    }

    public void selectMode(int value) {
        mode = Math.clamp(value, 0, 2);
        markChanged();
    }

    public boolean acceptsFuel(ItemStack stack) { return acceptsCoal(stack); }

    public boolean insertFuel(ItemStack stack) { return insertCoal(stack); }

    private int changeLava(int delta) {
        FluidResource lava = FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA);
        try (var tx = Transaction.openRoot()) {
            int moved = delta > 0 ? tank.insert(lava, delta, tx) : tank.extract(lava, -delta, tx);
            if (moved != Math.abs(delta)) return 0;
            tx.commit();
            return moved;
        }
    }

    private void fillTankFromBucket() {
        ItemStack bucketIn = stock.getItem(1);
        if (!bucketIn.is(Items.LAVA_BUCKET) || TANK_CAPACITY - storedLavaMb() < BUCKET_MB) return;
        ItemStack bucketOut = stock.getItem(2);
        if (!bucketOut.isEmpty() && (!bucketOut.is(Items.BUCKET) || bucketOut.getCount() >= 64)) return;
        if (changeLava(BUCKET_MB) != BUCKET_MB) return;
        bucketIn.shrink(1);
        if (bucketIn.isEmpty()) stock.setItem(1, ItemStack.EMPTY);
        if (bucketOut.isEmpty()) stock.setItem(2, new ItemStack(Items.BUCKET));
        else bucketOut.grow(1);
        markChanged();
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (!portsShown) {
            MachineFaces.show(server, this);
            portsShown = true;
        }
        int oldEnergy = energy();
        int oldLava = storedLavaMb();
        int oldTemp = temperatureC();
        int oldMode = mode;
        int oldFuel = fuelCode;
        int oldRemaining = remaining;

        fillTankFromBucket();
        ambientC = ThermalExchange.ambient(server.getBiome(worldPosition).value().getBaseTemperature(),
                server.dimension().equals(Level.NETHER));
        chamber.beginTick(server.getGameTime());
        generation = 0;
        exported = 0;
        heatInput = 0;
        fuelCode = 0;

        boolean room = energy() < CAPACITY && temperatureC() < chamber.maxOperatingTempC();
        boolean useCoal = room && mode != 2;
        boolean useLava = room && mode != 1;
        boolean coalActive = false;
        boolean lavaActive = false;
        if (useCoal) {
            if (remaining <= 0 && isSolidFuel(stock.getItem(0))) {
                ItemStack fuel = stock.getItem(0);
                burnTotal = COAL_TICKS;
                remaining = COAL_TICKS;
                fuel.shrink(1);
                if (fuel.isEmpty()) stock.setItem(0, ItemStack.EMPTY);
                else stock.setChanged();
            }
            if (remaining > 0) {
                remaining--;
                chamber.addHeat(COAL_TU_PER_TICK);
                heatInput += COAL_TU_PER_TICK;
                coalActive = true;
            }
        }

        if (useLava && storedLavaMb() > 0) {
            lavaActive = true;
            if (++lavaTickPhase >= LAVA_TICKS_PER_MB) {
                if (changeLava(-1) == 1) {
                    chamber.addHeat(LAVA_TU_PER_MB);
                    heatInput += LAVA_TU_PER_MB;
                    lavaTickPhase = 0;
                } else lavaActive = false;
            }
        } else if (!useLava || storedLavaMb() == 0) {
            lavaTickPhase = 0;
        }

        long ambientReserveTu = (long) ambientC * chamber.heatCapacityTuPerC();
        long convertibleTu = Math.max(0L, chamber.thermalEnergyTu() - ambientReserveTu);
        int sourceRate = coalActive && lavaActive ? RATE : coalActive ? 8 : lavaActive ? 12 : mode == 1 ? 8 : mode == 2 ? 12 : RATE;
        int operatingRate = Math.clamp((temperatureC() - ambientC) / 30, 0, sourceRate);
        generation = Math.min(operatingRate, Math.min(CAPACITY - energy(), (int) Math.min(Integer.MAX_VALUE, convertibleTu / TU_PER_FE)));
        if (generation > 0) {
            try (var tx = Transaction.openRoot()) {
                int inserted = battery.insert(generation, tx);
                if (inserted != generation) throw new IllegalStateException("Thermal generator buffer rejected generated FE");
                tx.commit();
            }
            chamber.consumeHeat((long) generation * TU_PER_FE);
        }

        chamber.stepAmbient(ambientC, 0);
        coolingTu = (int) Math.clamp(chamber.lastCoolingRateTu(), 0L, (long) Integer.MAX_VALUE);
        fuelCode = coalActive && lavaActive ? 3 : coalActive ? 1 : lavaActive ? 2 : 0;
        exported = ConversionPower.distributeMeasured(server, worldPosition, this::energy, this::extractEnergy, transferBudget);

        var lit = br.com.quantumindustries.block.ThermalGeneratorBlock.LIT;
        BlockState state = getBlockState();
        boolean active = fuelCode != 0 || generation > 0;
        if (state.getValue(lit) != active) server.setBlock(worldPosition, state.setValue(lit, active), Block.UPDATE_ALL);

        recordHistory();
        if (oldEnergy != energy() || oldLava != storedLavaMb() || oldTemp != temperatureC()
                || oldMode != mode || oldFuel != fuelCode || oldRemaining != remaining || generation > 0 || exported > 0) {
            markChanged();
        }
    }

    private void recordHistory() {
        generationSum += generation * 10L;
        exportSum += exported * 10L;
        temperatureSum += temperatureC();
        reserveSum += energy();
        thermalSum += (int) Math.clamp(storedThermalTu(), 0L, (long) Integer.MAX_VALUE);
        heatInputSum += heatInput;
        if (++historyTicks < 100) return;
        history[0][historyCursor] = (int) (generationSum / historyTicks);
        history[1][historyCursor] = (int) (exportSum / historyTicks);
        history[2][historyCursor] = (int) (temperatureSum / historyTicks);
        history[3][historyCursor] = (int) (reserveSum / historyTicks);
        history[4][historyCursor] = (int) (thermalSum / historyTicks);
        history[5][historyCursor] = (int) Math.min(Integer.MAX_VALUE, heatInputSum / historyTicks);
        historyCursor = (historyCursor + 1) % HISTORY;
        historyCount = Math.min(historyCount + 1, HISTORY);
        historyTicks = 0;
        generationSum = exportSum = temperatureSum = reserveSum = thermalSum = heatInputSum = 0;
    }

    public int reading(int index) {
        if (index >= 6 && index < 6 + HISTORY) return history[0][index - 6];
        if (index >= DATA_HISTORY_START && index < DATA_HISTORY_START + (history.length - 1) * HISTORY) {
            int offset = index - DATA_HISTORY_START;
            return history[offset / HISTORY + 1][offset % HISTORY];
        }
        return switch (index) {
            case 0 -> energy();
            case 1 -> storedLavaMb();
            case 2 -> remaining;
            case 3 -> generation;
            case 4 -> historyCursor;
            case 5 -> historyCount;
            case 66 -> temperatureC();
            case 67 -> mode;
            case 68 -> (int) Math.clamp(storedThermalTu(), 0L, (long) Integer.MAX_VALUE);
            case 69 -> coolingTu;
            case 70 -> exported;
            case 71 -> fuelCode;
            case 72 -> burnTotal;
            case 73 -> heatInput;
            default -> 0;
        };
    }

    public ThermalSnapshot thermalSnapshot() {
        return chamber.snapshot(chamber.temperatureC());
    }

    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public int extractEnergy(int offered) {
        if (!(level instanceof ServerLevel server) || offered <= 0) return 0;
        int extracted;
        try (var tx = Transaction.openRoot()) {
            extracted = battery.extract(Math.min(offered, transferBudget.extractRemaining(server.getGameTime())), tx);
            if (extracted > 0) tx.commit();
        }
        if (extracted > 0) {
            transferBudget.recordExtract(server.getGameTime(), extracted);
            markChanged();
        }
        return extracted;
    }
    @Override public Component inspectTitle() { return Component.translatable("block.quantumindustries.thermal_generator"); }
    @Override public Component inspectDetail() {
        String source = switch (fuelCode) {
            case 1 -> "coal";
            case 2 -> "lava";
            case 3 -> "hybrid";
            default -> storedThermalTu() > 0 ? "residual" : "none";
        };
        return Component.translatable("message.quantumindustries.thermal_generator.status",
                generation, exported, energy(), CAPACITY, temperatureC(),
                Component.translatable("gui.quantumindustries.qui.thermal.source." + source));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        CompoundTag tag = new CompoundTag();
        faces.writeDisplay(tag);
        tag.putInt("fe", energy());
        tag.putInt("lava", storedLavaMb());
        tag.putInt("generation", generation);
        tag.putInt("exported", exported);
        tag.putInt("temperature", temperatureC());
        tag.putInt("mode", mode);
        tag.putInt("fuel", fuelCode);
        tag.putInt("burn", remaining);
        tag.putInt("thermal_tu", (int) Math.clamp(storedThermalTu(), 0L, (long) Integer.MAX_VALUE));
        return tag;
    }
    @Override public void handleUpdateTag(ValueInput in) {
        faces.load(in);
        battery.set(Math.clamp(in.getIntOr("fe", 0), 0, CAPACITY));
        generation = Math.clamp(in.getIntOr("generation", 0), 0, RATE);
        exported = Math.clamp(in.getIntOr("exported", 0), 0, RATE);
        mode = Math.clamp(in.getIntOr("mode", 0), 0, 2);
        fuelCode = Math.clamp(in.getIntOr("fuel", 0), 0, 3);
        remaining = Math.clamp(in.getIntOr("burn", 0), 0, COAL_TICKS);
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        faces.save(out);
        tank.serialize(out);
        chamber.save(out, "combustion");
        out.putInt("fe", energy());
        out.putInt("mode", mode);
        out.putInt("burn", remaining);
        out.putInt("burn_total", burnTotal);
        out.putInt("lava_phase", lavaTickPhase);
        for (int i = 0; i < history.length; i++) {
            out.putIntArray("history_" + i, history[i]);
        }
        out.putInt("history_cursor", historyCursor);
        out.putInt("history_count", historyCount);
        for (int i = 0; i < stock.getContainerSize(); i++) {
            ItemStack stack = stock.getItem(i);
            if (!stack.isEmpty()) out.store("slot" + i, ItemStack.CODEC, stack);
        }
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        faces.load(in);
        loading = true;
        try {
            tank.deserialize(in);
            int legacyLava = Math.clamp(in.getIntOr("lava", 0), 0, BUCKET_MB);
            if (tank.getAmountAsInt(0) == 0 && legacyLava > 0) changeLava(legacyLava);
            for (int i = 0; i < stock.getContainerSize(); i++) stock.setItem(i, in.read("slot" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        } finally {
            loading = false;
        }
        battery.set(Math.clamp(in.getIntOr("fe", 0), 0, CAPACITY));
        mode = Math.clamp(in.getIntOr("mode", 0), 0, 2);
        remaining = Math.clamp(in.getIntOr("burn", 0), 0, COAL_TICKS);
        burnTotal = Math.clamp(in.getIntOr("burn_total", remaining), remaining, COAL_TICKS);
        lavaTickPhase = Math.clamp(in.getIntOr("lava_phase", 0), 0, LAVA_TICKS_PER_MB - 1);
        for (int i = 0; i < history.length; i++) {
            int[] arr = in.getIntArray("history_" + i).orElse(null);
            if (arr != null) System.arraycopy(arr, 0, history[i], 0, Math.min(arr.length, HISTORY));
        }
        historyCursor = Math.clamp(in.getIntOr("history_cursor", 0), 0, HISTORY - 1);
        historyCount = Math.clamp(in.getIntOr("history_count", 0), 0, HISTORY);
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) Containers.dropContents(server, pos, stock);
    }
    private void markChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}
