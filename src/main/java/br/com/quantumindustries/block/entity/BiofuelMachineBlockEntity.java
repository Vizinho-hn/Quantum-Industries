package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.ConversionPower;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.fluid.Biofuel;
import br.com.quantumindustries.fluid.FluidInspectable;
import br.com.quantumindustries.logistics.MachineItemSlot;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class BiofuelMachineBlockEntity extends BlockEntity implements FluidInspectable, EnergyInspectable, MachineStatusInspectable {
    public static final int TANK_CAPACITY = 2000;
    public static final int BATCH_MB = 250;
    public static final int BATCH_TICKS = 100;
    public static final int FE_PER_MB = 24;
    public static final int ENERGY_CAPACITY = 2400;
    public static final int TRANSFER = 32;

    public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> BIOMASS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("quantumindustries", "biomass"));

    private final SimpleContainer inventory = new SimpleContainer(2);
    private ItemStack batchIngredient = ItemStack.EMPTY;
    private boolean paused;
    private int sentToNetwork;
    private int driveTicks;
    private long lastSync;
    private int progress;
    private boolean working;
    private boolean dirty;
    private final FluidStacksResourceHandler water = tank(() -> Fluids.WATER);
    private final FluidStacksResourceHandler fuel = tank(Biofuel.SOURCE);
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(ENERGY_CAPACITY, TRANSFER, TRANSFER);
    private final TransferBudget budget = new TransferBudget(TRANSFER);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(this, battery, () -> false, this::generator, budget, this::changed);
    private final MachineItemSlot inputSlot = new MachineItemSlot(this, this::input,
            stack -> inventory.setItem(0, stack, true), BiofuelMachineBlockEntity::acceptsBiomass, 64, before -> inventoryChanged());
    private final MachineItemSlot outputSlot = new MachineItemSlot(this, this::output,
            stack -> inventory.setItem(1, stack, true), null, 64, before -> changed());
    private final ResourceHandler<FluidResource> waterIn = sided(water, true);
    private final ResourceHandler<FluidResource> fuelIn = sided(fuel, true);
    private final ResourceHandler<FluidResource> fuelOut = sided(fuel, false);

    public BiofuelMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.BIOFUEL_MACHINE_ENTITY.get(), pos, state);
    }

    public boolean generator() { return getBlockState().is(ModBlocks.BIOFUEL_GENERATOR.get()); }

    private FluidStacksResourceHandler tank(Supplier<Fluid> accepted) {
        return new FluidStacksResourceHandler(1, TANK_CAPACITY) {
            @Override public boolean isValid(int slot, FluidResource resource) {
                return resource.is(accepted.get()) && super.isValid(slot, resource);
            }
            @Override protected void onContentsChanged(int slot, FluidStack stack) { changed(); }
        };
    }

    private ResourceHandler<FluidResource> sided(FluidStacksResourceHandler tank, boolean inlet) {
        return new DelegatingResourceHandler<>(tank) {
            @Override public int insert(int index, FluidResource resource, int amount, TransactionContext tx) {
                return inlet && level instanceof ServerLevel && !isRemoved() ? tank.insert(index, resource, amount, tx) : 0;
            }
            @Override public int insert(FluidResource resource, int amount, TransactionContext tx) {
                return insert(0, resource, amount, tx);
            }
            @Override public int extract(int index, FluidResource resource, int amount, TransactionContext tx) {
                return !inlet && level instanceof ServerLevel && !isRemoved() ? tank.extract(index, resource, amount, tx) : 0;
            }
            @Override public int extract(FluidResource resource, int amount, TransactionContext tx) {
                return extract(0, resource, amount, tx);
            }
        };
    }

    public ResourceHandler<FluidResource> fluidPort(Direction side) {
        return switch (BiofuelMachineBlock.port(getBlockState(), side)) {
            case WATER_IN -> waterIn;
            case FUEL_IN -> fuelIn;
            case FUEL_OUT -> fuelOut;
            default -> null;
        };
    }

    public ResourceHandler<ItemResource> itemPort(Direction side) {
        return switch (BiofuelMachineBlock.port(getBlockState(), side)) {
            case SCRAPS_IN -> inputSlot;
            case RESIDUE_OUT -> outputSlot;
            default -> null;
        };
    }

    public MachineEnergyPort energyPort() { return energyPort; }

    public static boolean acceptsBiomass(ItemStack stack) {
        return stack.is(BIOMASS);
    }

    public boolean canInsertBiomass(ItemStack stack, Direction side) {
        return !generator() && (side == null || side == Direction.UP) && acceptsBiomass(stack)
                && (input().isEmpty() || ItemStack.isSameItemSameComponents(input(), stack)
                        && input().getCount() < input().getMaxStackSize());
    }

    public boolean insertBiomass(ItemStack stack) {
        if (!(level instanceof ServerLevel) || !canInsertBiomass(stack, null)) return false;
        try (var tx = Transaction.openRoot()) {
            int accepted = inputSlot.insert(ItemResource.of(stack), stack.getCount(), tx);
            if (accepted == 0) return false;
            tx.commit();
            stack.shrink(accepted);
            return true;
        }
    }

    private ItemStack input() { return inventory.getItem(0); }
    private ItemStack output() { return inventory.getItem(1); }
    public SimpleContainer menuInventory() { return inventory; }
    public ItemStack residue() { return output().copy(); }
    public boolean paused() { return paused; }
    public int sentToNetwork() { return sentToNetwork; }

    public void setPaused(boolean pause) {
        if (!(level instanceof ServerLevel) || isRemoved() || paused == pause) return;
        paused = pause;
        if (paused) working = false;
        changed();
        sync();
    }

    /** Slot updates and committed automation share the same two stacks. A swap starts a new batch. */
    public void inventoryChanged() {
        if (!(level instanceof ServerLevel) || isRemoved()) return;
        if (progress > 0 && !ItemStack.isSameItemSameComponents(batchIngredient, input())) {
            progress = 0;
            working = false;
            batchIngredient = ItemStack.EMPTY;
        }
        changed();
    }

    /** Extrapolate only a short time beyond the latest confirmed work tick. Never run on idle time. */
    public float turns(float partial) {
        float age = working && level != null ? Math.clamp(level.getGameTime() - lastSync + partial, 0f, 8f) : 0;
        return (driveTicks + age) / (generator() ? 16f : 25f);
    }
    public int biomassCount() { return input().getCount(); }
    public int waterAmount() { return water.getAmountAsInt(0); }
    public boolean working() { return working; }
    public int progress() { return progress; }

    public ItemStack takeBiomass() {
        if (!(level instanceof ServerLevel) || generator() || input().isEmpty()) return ItemStack.EMPTY;
        ItemStack removed = inventory.removeItemNoUpdate(0);
        inventoryChanged();
        return removed;
    }

    public ItemStack takeResidue(int limit) {
        if (!(level instanceof ServerLevel) || output().isEmpty() || limit <= 0) return ItemStack.EMPTY;
        ItemStack result = output().split(limit);
        changed();
        return result;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        boolean wasWorking = working;
        working = false;
        if (generator()) {
            if (!paused && energy() <= ENERGY_CAPACITY - FE_PER_MB && storedFluid() > 0) {
                try (var tx = Transaction.openRoot()) {
                    if (fuel.extract(0, fuel.getResource(0), 1, tx) == 1
                            && battery.insert(FE_PER_MB, tx) == FE_PER_MB) {
                        tx.commit();
                        working = true;
                    }
                }
            }
            // A stopped engine can still deliver energy that was already stored.
            sentToNetwork = ConversionPower.distributeMeasured(server, worldPosition, this::energy, this::extractEnergy, budget);
        } else if (!paused) {
            mix();
        }
        if (working) driveTicks = (driveTicks + 1) % 400;
        if (wasWorking != working || dirty && server.getGameTime() % 4 == 0) sync();
    }

    private void sync() {
        dirty = false;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Old saves or custom items must be recoverable without duplicating their components. */
    public static boolean residueBlocked(ItemStack stack) {
        return !stack.isEmpty() && (!stack.is(ModItems.ORGANIC_RESIDUE.get())
                || !stack.getComponentsPatch().isEmpty() || stack.getCount() >= stack.getMaxStackSize());
    }

    private void mix() {
        if (!acceptsBiomass(input()) || waterAmount() < BATCH_MB || storedFluid() > TANK_CAPACITY - BATCH_MB || residueBlocked(output())) return;
        if (progress < BATCH_TICKS) {
            if (progress == 0) batchIngredient = input().copyWithCount(1);
            progress++;
            setChanged();
            if (progress % 5 == 0) dirty = true;
        }
        if (progress < BATCH_TICKS) {
            working = true;
            return;
        }
        try (var tx = Transaction.openRoot()) {
            if (water.extract(0, water.getResource(0), BATCH_MB, tx) != BATCH_MB
                    || fuel.insert(0, FluidResource.of(Biofuel.SOURCE.get()), BATCH_MB, tx) != BATCH_MB) return;
            tx.commit();
        }
        working = true;
        input().shrink(1);
        if (output().isEmpty()) inventory.setItem(1, new ItemStack(ModItems.ORGANIC_RESIDUE.get()));
        else output().grow(1);
        progress = 0;
        batchIngredient = ItemStack.EMPTY;
        changed();
    }

    private void changed() {
        if (level instanceof ServerLevel) {
            setChanged();
            dirty = true;
        }
    }

    @Override public int storedFluid() { return fuel.getAmountAsInt(0); }
    @Override public int fluidCapacity() { return TANK_CAPACITY; }
    @Override public Component fluidTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component fluidDetail() {
        return generator() ? Component.translatable("message.quantumindustries.biofuel_generator.status",
                storedFluid(), TANK_CAPACITY, energy(), ENERGY_CAPACITY)
                : Component.translatable("message.quantumindustries.biomass_vat.status", biomassCount(),
                        waterAmount(), storedFluid(), TANK_CAPACITY, output().getCount());
    }
    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return generator() ? ENERGY_CAPACITY : 0; }
    @Override public Component inspectTitle() { return fluidTitle(); }
    @Override public Component inspectDetail() { return fluidDetail(); }
    @Override public Component statusTitle() { return fluidTitle(); }
    @Override public State statusState() {
        if (paused) return State.IDLE;
        if (working) return State.WORKING;
        if (generator()) return energy() > ENERGY_CAPACITY - FE_PER_MB ? State.READY : State.IDLE;
        if (residueBlocked(output()) || storedFluid() > TANK_CAPACITY - BATCH_MB || !input().isEmpty()) return State.BLOCKED;
        return storedFluid() > 0 || !output().isEmpty() ? State.READY : State.IDLE;
    }

    @Override public float statusProgress() {
        return generator() ? (float) storedFluid() / TANK_CAPACITY : (float) progress / BATCH_TICKS;
    }

    @Override public Component statusDetail() {
        String key = "gui.quantumindustries.biofuel.";
        if (paused) return Component.translatable(key + "paused");
        if (generator()) {
            if (working) return Component.translatable(key + "generating", FE_PER_MB, storedFluid());
            return Component.translatable(key + (energy() > ENERGY_CAPACITY - FE_PER_MB ? "reserve_full" : "need_fuel"));
        }
        if (working && progress > 0) return Component.translatable(key + "mixing", progress * 100 / BATCH_TICKS, storedFluid());
        if (residueBlocked(output())) return Component.translatable(key + "remove_residue");
        if (storedFluid() > TANK_CAPACITY - BATCH_MB) return Component.translatable(key + "drain");
        if (input().isEmpty()) return Component.translatable(key + "feed", storedFluid());
        if (!acceptsBiomass(input())) return Component.translatable(key + "remove_input");
        if (waterAmount() < BATCH_MB) return Component.translatable(key + "need_water", BATCH_MB - waterAmount());
        return Component.translatable(key + "batch", storedFluid());
    }

    @Override public int extractEnergy(int amount) {
        try (var tx = Transaction.openRoot()) {
            int extracted = energyPort.extract(amount, tx);
            if (extracted > 0) tx.commit();
            return extracted;
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        water.serialize(out.child("water"));
        fuel.serialize(out.child("fuel"));
        out.putInt("energy", energy());
        out.putInt("progress", progress);
        out.putBoolean("paused", paused);
        if (!input().isEmpty()) out.store("biomass", ItemStack.CODEC, input());
        if (!output().isEmpty()) out.store("residue", ItemStack.CODEC, output());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        water.deserialize(in.childOrEmpty("water"));
        fuel.deserialize(in.childOrEmpty("fuel"));
        battery.set(Math.clamp(in.getIntOr("energy", 0), 0, ENERGY_CAPACITY));
        progress = Math.clamp(in.getIntOr("progress", 0), 0, BATCH_TICKS);
        paused = in.getBooleanOr("paused", false);
        working = !paused && in.getBooleanOr("working", false);
        driveTicks = in.getIntOr("drive", 0);
        lastSync = in.getLongOr("sync", 0);
        inventory.setItem(0, in.read("biomass", ItemStack.CODEC).orElse(ItemStack.EMPTY), true);
        inventory.setItem(1, in.read("residue", ItemStack.CODEC).orElse(ItemStack.EMPTY), true);
        if (input().isEmpty()) progress = 0;
        batchIngredient = progress > 0 ? input().copyWithCount(1) : ItemStack.EMPTY;
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, inventory.removeItemNoUpdate(0));
            Block.popResource(server, pos, inventory.removeItemNoUpdate(1));
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putBoolean("working", working);
        tag.putInt("drive", driveTicks);
        if (level != null) tag.putLong("sync", level.getGameTime());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
