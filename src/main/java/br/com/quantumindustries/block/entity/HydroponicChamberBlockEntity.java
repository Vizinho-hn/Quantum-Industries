package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.fluid.WaterInlet;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.production.ProductionPort;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Automated hydroponic chamber: consumes FE + water (+ optional phosphate fertilizer for 2x yield) to grow crops. */
public final class HydroponicChamberBlockEntity extends BlockEntity
        implements ProductionPort, EnergyInspectable, MachineStatusInspectable {
    public static final int CAPACITY = 4800;
    public static final int FE_PER_TICK = 12;
    public static final int RECEIVE_RATE = 128;
    public static final int WATER_CAPACITY = 4000;
    public static final int WATER_PER_CYCLE = 250;
    public static final int CYCLE_TICKS = 200;

    public record CropEntry(Item output, int baseCount) {}

    private static final Map<Item, CropEntry> SUPPORTED_CROPS = Map.ofEntries(
            Map.entry(Items.WHEAT_SEEDS, new CropEntry(Items.WHEAT, 2)),
            Map.entry(Items.MELON_SEEDS, new CropEntry(Items.MELON_SEEDS, 3)),
            Map.entry(Items.PUMPKIN_SEEDS, new CropEntry(Items.PUMPKIN_SEEDS, 3)),
            Map.entry(Items.SUNFLOWER, new CropEntry(Items.SUNFLOWER, 2)),
            Map.entry(Items.SUGAR_CANE, new CropEntry(Items.SUGAR_CANE, 3)),
            Map.entry(Items.OAK_SAPLING, new CropEntry(Items.OAK_LOG, 2)),
            Map.entry(Items.BIRCH_SAPLING, new CropEntry(Items.BIRCH_LOG, 2)),
            Map.entry(Items.SPRUCE_SAPLING, new CropEntry(Items.SPRUCE_LOG, 2)),
            Map.entry(Items.DARK_OAK_SAPLING, new CropEntry(Items.DARK_OAK_LOG, 2)));

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, RECEIVE_RATE, FE_PER_TICK);
    private final TransferBudget transferBudget = new TransferBudget(RECEIVE_RATE);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(
            this, battery, () -> true, () -> false, transferBudget, this::changed);

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, WATER_CAPACITY) {
        @Override
        public boolean isValid(int slot, FluidResource resource) {
            return resource.is(Fluids.WATER) && super.isValid(slot, resource);
        }

        @Override
        protected void onContentsChanged(int slot, FluidStack stack) {
            if (level instanceof ServerLevel) markDirty();
        }
    };

    private final WaterInlet waterInlet = new WaterInlet(this, tank);

    private ItemStack seed = ItemStack.EMPTY;
    private ItemStack fertilizer = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int progress;
    private boolean working;
    private boolean syncPending;

    private final MachineItemSlot fertilizerSlot = new MachineItemSlot(
            this,
            () -> fertilizer,
            stack -> fertilizer = stack,
            stack -> stack.is(ModItems.PHOSPHATE_FERTILIZER.get()),
            64,
            before -> changed());

    private final MachineItemSlot outputSlot = new MachineItemSlot(
            this,
            () -> output,
            stack -> output = stack,
            null,
            64,
            before -> changed());

    private final ResourceHandler<ItemResource> itemHandler =
            new CombinedResourceHandler<>(List.of(fertilizerSlot, outputSlot));

    public HydroponicChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HYDROPONIC_CHAMBER_ENTITY.get(), pos, state);
    }

    public static CropEntry cropFor(ItemStack stack) {
        return stack.isEmpty() ? null : SUPPORTED_CROPS.get(stack.getItem());
    }

    public static boolean isFertilizer(ItemStack stack) {
        return !stack.isEmpty() && stack.is(ModItems.PHOSPHATE_FERTILIZER.get());
    }

    public EnergyHandler electric(Direction side) {
        return energyPort;
    }

    public ResourceHandler<FluidResource> fluid(Direction side) {
        return waterInlet;
    }

    public ResourceHandler<ItemResource> items(Direction side) {
        return itemHandler;
    }

    @Override
    public ConnectionMode itemMode(Direction face) {
        return ConnectionMode.AUTO;
    }

    @Override
    public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && isFertilizer(stack) && fertilizerRoom(stack) > 0;
    }

    @Override
    public boolean supply(ItemStack stack) {
        if (!canSupply(stack)) return false;
        int moved = Math.min(stack.getCount(), fertilizerRoom(stack));
        if (fertilizer.isEmpty()) fertilizer = stack.copyWithCount(moved);
        else fertilizer.grow(moved);
        stack.shrink(moved);
        changed();
        return true;
    }

    private int fertilizerRoom(ItemStack stack) {
        int max = Math.min(64, stack.getMaxStackSize());
        if (fertilizer.isEmpty()) return max;
        return ItemStack.isSameItemSameComponents(fertilizer, stack) ? max - fertilizer.getCount() : 0;
    }

    @Override
    public ItemStack product() {
        return output.copy();
    }

    @Override
    public ItemStack takeProduct(int limit) {
        if (!(level instanceof ServerLevel) || isRemoved() || output.isEmpty() || limit <= 0) return ItemStack.EMPTY;
        ItemStack taken = output.split(limit);
        if (output.isEmpty()) output = ItemStack.EMPTY;
        changed();
        return taken;
    }

    @Override
    public int energy() {
        return (int) battery.getAmountAsLong();
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    @Override
    public boolean acceptsBatteryDischarge() {
        return true;
    }

    @Override
    public int receiveEnergy(int maxReceive) {
        if (!(level instanceof ServerLevel) || maxReceive <= 0) return 0;
        try (var tx = Transaction.openRoot()) {
            int accepted = energyPort.insert(maxReceive, tx);
            if (accepted > 0) tx.commit();
            return accepted;
        }
    }

    public int storedWater() {
        return tank.getAmountAsInt(0);
    }

    public ItemStack seed() {
        return seed;
    }

    public ItemStack fertilizer() {
        return fertilizer;
    }

    public ItemStack output() {
        return output;
    }

    public int progress() {
        return progress;
    }

    public boolean working() {
        return working;
    }

    public boolean addWaterBucket() {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        if (WATER_CAPACITY - storedWater() < 1000) return false;
        try (var tx = Transaction.openRoot()) {
            int inserted = tank.insert(FluidResource.of(Fluids.WATER), 1000, tx);
            if (inserted == 1000) {
                tx.commit();
                changed();
                return true;
            }
        }
        return false;
    }

    private boolean canFitOutput(Item item, int count) {
        if (output.isEmpty()) return count <= Math.min(64, item.getDefaultMaxStackSize());
        if (!output.is(item)) return false;
        return output.getCount() + count <= Math.min(64, output.getMaxStackSize());
    }

    private void depositOutput(Item item, int count) {
        if (output.isEmpty()) {
            output = new ItemStack(item, count);
        } else {
            output.grow(count);
        }
    }

    public boolean touch(ServerPlayer player, ItemStack held, InteractionHand hand) {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;

        if (held.is(Items.WATER_BUCKET)) {
            if (addWaterBucket()) {
                if (!player.getAbilities().instabuild) {
                    ItemStack emptyBucket = new ItemStack(Items.BUCKET);
                    if (held.getCount() == 1) {
                        player.setItemInHand(hand, emptyBucket);
                    } else {
                        held.shrink(1);
                        if (!player.getInventory().add(emptyBucket)) {
                            player.drop(emptyBucket, false);
                        }
                    }
                }
                player.sendOverlayMessage(statusDetail());
                return true;
            }
            player.sendOverlayMessage(statusDetail());
            return true;
        }

        if (isFertilizer(held)) {
            int max = Math.min(64, held.getMaxStackSize());
            int space = fertilizer.isEmpty() ? max : (ItemStack.isSameItemSameComponents(fertilizer, held) ? max - fertilizer.getCount() : 0);
            if (space > 0) {
                int move = player.getAbilities().instabuild ? Math.min(1, space) : Math.min(held.getCount(), space);
                if (fertilizer.isEmpty()) {
                    fertilizer = held.copyWithCount(move);
                } else {
                    fertilizer.grow(move);
                }
                if (!player.getAbilities().instabuild) {
                    held.shrink(move);
                }
                changed();
            }
            player.sendOverlayMessage(statusDetail());
            return true;
        }

        if (cropFor(held) != null) {
            ItemStack old = seed;
            seed = held.copyWithCount(1);
            progress = 0;
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
                if (!old.isEmpty() && !player.getInventory().add(old)) {
                    player.drop(old, false);
                }
            }
            changed();
            player.sendOverlayMessage(statusDetail());
            return true;
        }

        if (held.isEmpty()) {
            if (player.isShiftKeyDown() && !seed.isEmpty()) {
                ItemStack removed = seed;
                seed = ItemStack.EMPTY;
                progress = 0;
                if (!player.getInventory().add(removed)) {
                    player.drop(removed, false);
                }
                changed();
                player.sendOverlayMessage(statusDetail());
                return true;
            }
            if (!output.isEmpty()) {
                ItemStack removed = output;
                output = ItemStack.EMPTY;
                if (!player.getInventory().add(removed)) {
                    player.drop(removed, false);
                }
                changed();
                player.sendOverlayMessage(statusDetail());
                return true;
            }
        }

        player.sendOverlayMessage(statusDetail());
        return true;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        boolean wasWorking = working;
        working = false;

        CropEntry crop = cropFor(seed);
        if (crop != null && energy() >= FE_PER_TICK && storedWater() >= WATER_PER_CYCLE
                && tank.getResource(0).is(Fluids.WATER)) {
            boolean useFertilizer = isFertilizer(fertilizer) && canFitOutput(crop.output(), crop.baseCount() * 2);
            int expected = useFertilizer ? crop.baseCount() * 2 : crop.baseCount();
            if (canFitOutput(crop.output(), expected)) {
                try (var tx = Transaction.openRoot()) {
                    if (battery.extract(FE_PER_TICK, tx) == FE_PER_TICK) {
                        tx.commit();
                        working = true;
                        progress++;
                        if (progress >= CYCLE_TICKS) {
                            try (var fluidTx = Transaction.openRoot()) {
                                if (tank.extract(FluidResource.of(Fluids.WATER), WATER_PER_CYCLE, fluidTx) == WATER_PER_CYCLE) {
                                    fluidTx.commit();
                                    if (useFertilizer) {
                                        fertilizer.shrink(1);
                                        if (fertilizer.isEmpty()) fertilizer = ItemStack.EMPTY;
                                    }
                                    depositOutput(crop.output(), expected);
                                    progress = 0;
                                    changed();
                                }
                            }
                        } else {
                            markDirty();
                        }
                    }
                }
            }
        }

        if (wasWorking != working) changed();
        else if (syncPending && server.getGameTime() % 10 == 0) sync();
    }

    @Override
    public Component inspectTitle() {
        return Component.translatable("block.quantumindustries.hydroponic_chamber");
    }

    @Override
    public Component statusTitle() {
        return inspectTitle();
    }

    @Override
    public Component statusDetail() {
        String seedName = seed.isEmpty() ? "-" : seed.getHoverName().getString();
        String outText = output.isEmpty() ? "-" : output.getCount() + "x " + output.getHoverName().getString();
        int pct = progress * 100 / CYCLE_TICKS;
        return Component.literal(
                "Crop: " + seedName
                        + " | Out: " + outText
                        + " | Fert: " + fertilizer.getCount()
                        + " | Water: " + storedWater() + "/" + WATER_CAPACITY + " mB"
                        + " | FE: " + energy() + "/" + CAPACITY
                        + " | " + pct + "%");
    }

    @Override
    public State statusState() {
        if (working) return State.WORKING;
        if (!output.isEmpty() && cropFor(seed) == null) return State.READY;
        if (cropFor(seed) != null && (energy() < FE_PER_TICK || storedWater() < WATER_PER_CYCLE)) return State.BLOCKED;
        return State.IDLE;
    }

    @Override
    public float statusProgress() {
        return (float) progress / CYCLE_TICKS;
    }

    private void markDirty() {
        setChanged();
        syncPending = true;
    }

    private void changed() {
        markDirty();
        sync();
    }

    private void sync() {
        if (level instanceof ServerLevel server && !isRemoved()) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            syncPending = false;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        tank.serialize(out);
        out.putInt("stored_fe", energy());
        out.putInt("progress", progress);
        out.putBoolean("working", working);
        if (!seed.isEmpty()) out.store("seed", ItemStack.CODEC, seed);
        if (!fertilizer.isEmpty()) out.store("fertilizer", ItemStack.CODEC, fertilizer);
        if (!output.isEmpty()) out.store("output", ItemStack.CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        tank.deserialize(in);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        progress = Math.clamp(in.getIntOr("progress", 0), 0, CYCLE_TICKS - 1);
        working = in.getBooleanOr("working", false);
        seed = in.read("seed", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        fertilizer = in.read("fertilizer", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            if (!seed.isEmpty()) {
                var drop = seed;
                seed = ItemStack.EMPTY;
                Block.popResource(server, pos, drop);
            }
            if (!fertilizer.isEmpty()) {
                var drop = fertilizer;
                fertilizer = ItemStack.EMPTY;
                Block.popResource(server, pos, drop);
            }
            if (!output.isEmpty()) {
                var drop = output;
                output = ItemStack.EMPTY;
                Block.popResource(server, pos, drop);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
