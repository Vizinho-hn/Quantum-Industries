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
    public static final int FE_PER_MB = 6;
    public static final int ENERGY_CAPACITY = 2400;
    private static final int TRANSFER = 32;

    private ItemStack biomass = ItemStack.EMPTY;
    private ItemStack residue = ItemStack.EMPTY;
    private int progress;
    private boolean working;
    private boolean dirty;
    private final FluidStacksResourceHandler water = tank(() -> Fluids.WATER);
    private final FluidStacksResourceHandler fuel = tank(Biofuel.SOURCE);
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(ENERGY_CAPACITY, TRANSFER, TRANSFER);
    private final TransferBudget budget = new TransferBudget(TRANSFER);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(this, battery, () -> false, this::generator, budget, this::changed);
    private final MachineItemSlot inputSlot = new MachineItemSlot(this, () -> biomass, stack -> biomass = stack,
            BiofuelMachineBlockEntity::acceptsBiomass, 64, before -> changed());
    private final MachineItemSlot outputSlot = new MachineItemSlot(this, () -> residue, stack -> residue = stack,
            null, 64, before -> changed());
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

    private static ResourceHandler<FluidResource> sided(FluidStacksResourceHandler tank, boolean inlet) {
        return new DelegatingResourceHandler<>(tank) {
            @Override public int insert(int index, FluidResource resource, int amount, TransactionContext tx) {
                return inlet ? tank.insert(index, resource, amount, tx) : 0;
            }
            @Override public int insert(FluidResource resource, int amount, TransactionContext tx) {
                return insert(0, resource, amount, tx);
            }
            @Override public int extract(int index, FluidResource resource, int amount, TransactionContext tx) {
                return inlet ? 0 : tank.extract(index, resource, amount, tx);
            }
            @Override public int extract(FluidResource resource, int amount, TransactionContext tx) {
                return extract(0, resource, amount, tx);
            }
        };
    }

    public ResourceHandler<FluidResource> fluidPort(Direction side) {
        if (side == BiofuelMachineBlock.input(getBlockState())) return generator() ? fuelIn : waterIn;
        return !generator() && side == BiofuelMachineBlock.output(getBlockState()) ? fuelOut : null;
    }

    public ResourceHandler<ItemResource> itemPort(Direction side) {
        if (generator()) return null;
        if (side == Direction.UP) return inputSlot;
        return side == BiofuelMachineBlock.front(getBlockState()) ? outputSlot : null;
    }

    public MachineEnergyPort energyPort() { return energyPort; }

    public static boolean acceptsBiomass(ItemStack stack) {
        return stack.is(ModItems.WOOD_PULP.get()) || stack.is(Items.WHEAT_SEEDS)
                || stack.is(Items.BEETROOT_SEEDS) || stack.is(Items.PUMPKIN_SEEDS) || stack.is(Items.MELON_SEEDS);
    }

    public boolean canInsertBiomass(ItemStack stack, Direction side) {
        return !generator() && (side == null || side == Direction.UP) && acceptsBiomass(stack)
                && (biomass.isEmpty() || ItemStack.isSameItemSameComponents(biomass, stack)
                        && biomass.getCount() < biomass.getMaxStackSize());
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

    public ItemStack residue() { return residue.copy(); }
    public int biomassCount() { return biomass.getCount(); }
    public int waterAmount() { return water.getAmountAsInt(0); }
    public boolean working() { return working; }
    public int progress() { return progress; }

    public ItemStack takeBiomass() {
        if (!(level instanceof ServerLevel) || generator() || biomass.isEmpty()) return ItemStack.EMPTY;
        ItemStack removed = biomass;
        biomass = ItemStack.EMPTY;
        progress = 0;
        working = false;
        changed();
        return removed;
    }

    public ItemStack takeResidue(int limit) {
        if (!(level instanceof ServerLevel) || residue.isEmpty() || limit <= 0) return ItemStack.EMPTY;
        ItemStack result = residue.split(limit);
        changed();
        return result;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        boolean wasWorking = working;
        working = false;
        if (generator()) {
            if (energy() <= ENERGY_CAPACITY - FE_PER_MB && storedFluid() > 0) {
                try (var tx = Transaction.openRoot()) {
                    if (fuel.extract(0, fuel.getResource(0), 1, tx) == 1
                            && battery.insert(FE_PER_MB, tx) == FE_PER_MB) {
                        tx.commit();
                        working = true;
                    }
                }
            }
            ConversionPower.distribute(server, worldPosition, this::energy, this::extractEnergy, budget);
        } else {
            mix();
        }
        if (wasWorking != working || (dirty && server.getGameTime() % 4 == 0)) {
            dirty = false;
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private boolean residueFull() {
        return !residue.isEmpty() && residue.getCount() >= residue.getMaxStackSize();
    }

    private void mix() {
        if (biomass.isEmpty() || waterAmount() < BATCH_MB || storedFluid() > TANK_CAPACITY - BATCH_MB || residueFull()) return;
        if (progress < BATCH_TICKS) {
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
        biomass.shrink(1);
        if (residue.isEmpty()) residue = new ItemStack(ModItems.ORGANIC_RESIDUE.get());
        else residue.grow(1);
        progress = 0;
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
                        waterAmount(), storedFluid(), TANK_CAPACITY, residue.getCount());
    }
    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return generator() ? ENERGY_CAPACITY : 0; }
    @Override public Component inspectTitle() { return fluidTitle(); }
    @Override public Component inspectDetail() { return fluidDetail(); }
    @Override public Component statusTitle() { return fluidTitle(); }
    @Override public State statusState() {
        if (working) return State.WORKING;
        if (generator()) return energy() > ENERGY_CAPACITY - FE_PER_MB ? State.READY : State.IDLE;
        if (residueFull() || storedFluid() > TANK_CAPACITY - BATCH_MB || !biomass.isEmpty()) return State.BLOCKED;
        return storedFluid() > 0 || !residue.isEmpty() ? State.READY : State.IDLE;
    }

    @Override public float statusProgress() {
        return generator() ? (float) storedFluid() / TANK_CAPACITY : (float) progress / BATCH_TICKS;
    }

    @Override public Component statusDetail() {
        String key = "gui.quantumindustries.biofuel.";
        if (generator()) {
            if (working) return Component.translatable(key + "generating", FE_PER_MB, storedFluid());
            return Component.translatable(key + (energy() > ENERGY_CAPACITY - FE_PER_MB ? "reserve_full" : "need_fuel"));
        }
        if (working && progress > 0) return Component.translatable(key + "mixing", progress * 100 / BATCH_TICKS, storedFluid());
        if (residueFull()) return Component.translatable(key + "remove_residue");
        if (storedFluid() > TANK_CAPACITY - BATCH_MB) return Component.translatable(key + "drain");
        if (biomass.isEmpty()) return Component.translatable(key + "feed", storedFluid());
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
        if (!biomass.isEmpty()) out.store("biomass", ItemStack.CODEC, biomass);
        if (!residue.isEmpty()) out.store("residue", ItemStack.CODEC, residue);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        water.deserialize(in.childOrEmpty("water"));
        fuel.deserialize(in.childOrEmpty("fuel"));
        battery.set(Math.clamp(in.getIntOr("energy", 0), 0, ENERGY_CAPACITY));
        progress = Math.clamp(in.getIntOr("progress", 0), 0, BATCH_TICKS);
        working = in.getBooleanOr("working", false);
        biomass = in.read("biomass", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        residue = in.read("residue", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            ItemStack input = biomass, output = residue;
            biomass = residue = ItemStack.EMPTY;
            Block.popResource(server, pos, input);
            Block.popResource(server, pos, output);
        }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = saveCustomOnly(registries);
        tag.putBoolean("working", working);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
