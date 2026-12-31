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
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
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

/** Heavy electrically powered deep-core drill rig cooled by water. */
public final class DeepCoreMinerBlockEntity extends BlockEntity
        implements ProductionPort, EnergyInspectable, MachineStatusInspectable {
    public static final int CAPACITY = 16000;
    public static final int FE_PER_TICK = 64;
    public static final int RECEIVE_RATE = 256;
    public static final int WATER_CAPACITY = 8000;
    public static final int WATER_PER_CYCLE = 500;
    public static final int CYCLE_TICKS = 300;
    public static final int OUTPUT_SLOTS = 4;

    private record OreEntry(Item item, int weight) {}

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, RECEIVE_RATE, FE_PER_TICK);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(
            this, battery, () -> true, () -> false, new TransferBudget(RECEIVE_RATE), this::markDirty);
    private final FluidStacksResourceHandler waterTank = new FluidStacksResourceHandler(1, WATER_CAPACITY) {
        @Override
        public boolean isValid(int slot, FluidResource resource) {
            return resource.is(Fluids.WATER) && super.isValid(slot, resource);
        }

        @Override
        protected void onContentsChanged(int slot, FluidStack stack) {
            if (level instanceof ServerLevel) markDirty();
        }
    };
    private final WaterInlet waterInlet = new WaterInlet(this, waterTank);
    private final SimpleContainer output = new SimpleContainer(OUTPUT_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (loading) DeepCoreMinerBlockEntity.this.setChanged();
            else DeepCoreMinerBlockEntity.this.markDirty();
        }
    };
    private final ResourceHandler<ItemResource> itemPort = new CombinedResourceHandler<>(
            IntStream.range(0, OUTPUT_SLOTS).mapToObj(this::automationSlot).toList());

    private int progress;
    private int cycleCount;
    private boolean working;
    private boolean loading;
    private boolean syncPending;

    public DeepCoreMinerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.DEEP_CORE_MINER_ENTITY.get(), pos, state);
    }

    private MachineItemSlot automationSlot(int slot) {
        return new MachineItemSlot(
                this,
                () -> output.getItem(slot),
                stack -> output.setItem(slot, stack),
                null,
                64,
                before -> changed());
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
    public int receiveEnergy(int maxReceive) {
        return energyPort.receiveNow(maxReceive);
    }

    @Override
    public boolean acceptsBatteryDischarge() {
        return true;
    }

    public EnergyHandler electric(Direction side) {
        return energyPort;
    }

    public ResourceHandler<FluidResource> fluid(Direction side) {
        return waterInlet;
    }

    public ResourceHandler<ItemResource> items(Direction side) {
        return itemPort;
    }

    @Override
    public ConnectionMode itemMode(Direction face) {
        return ConnectionMode.PUSH;
    }

    @Override
    public boolean canSupply(ItemStack stack) {
        return false;
    }

    @Override
    public boolean supply(ItemStack stack) {
        return false;
    }

    @Override
    public ItemStack product() {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (!output.getItem(i).isEmpty()) return output.getItem(i).copy();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack takeProduct(int limit) {
        return takeMatching(limit, stack -> true);
    }

    /** Looks past an ore the destination refuses, so it cannot hold back the other slots. */
    @Override
    public ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        if (!(level instanceof ServerLevel) || isRemoved() || limit <= 0) return ItemStack.EMPTY;
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack stack = output.getItem(i);
            if (stack.isEmpty() || !accepted.test(stack.copyWithCount(Math.min(limit, stack.getCount())))) continue;
            ItemStack taken = output.removeItem(i, limit);
            changed();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    public int water() {
        return waterTank.getAmountAsInt(0);
    }

    public int progress() {
        return progress;
    }

    public int cycleCount() {
        return cycleCount;
    }

    public boolean working() {
        return working;
    }

    public boolean isDeepStratigraphy() {
        return worldPosition.getY() <= 0;
    }

    public boolean addWaterBucket() {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        try (var tx = Transaction.openRoot()) {
            int inserted = waterTank.insert(FluidResource.of(Fluids.WATER), 1000, tx);
            if (inserted == 1000) {
                tx.commit();
                changed();
                return true;
            }
        }
        return false;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        boolean wasWorking = working;
        working = false;

        Item nextItem = pickMineral(cycleCount);
        ItemStack nextStack = new ItemStack(nextItem);
        boolean canRun = hasRoom(nextStack)
                && energy() >= FE_PER_TICK
                && water() >= WATER_PER_CYCLE
                && waterTank.getResource(0).is(Fluids.WATER);

        if (canRun) {
            try (var tx = Transaction.openRoot()) {
                if (battery.extract(FE_PER_TICK, tx) == FE_PER_TICK) {
                    tx.commit();
                    working = true;
                    progress++;
                    markDirty();
                }
            }
            if (working && progress >= CYCLE_TICKS) {
                try (var tx = Transaction.openRoot()) {
                    if (waterTank.extract(FluidResource.of(Fluids.WATER), WATER_PER_CYCLE, tx) == WATER_PER_CYCLE) {
                        tx.commit();
                        insertOutput(nextStack);
                        progress = 0;
                        cycleCount++;
                        changed();
                    } else {
                        progress = CYCLE_TICKS - 1;
                    }
                }
            }
        }

        BlockState state = getBlockState();
        if (state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT) != working) {
            server.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, working), Block.UPDATE_ALL);
        }
        if (wasWorking != working) changed();
        else if (syncPending && server.getGameTime() % 10 == 0) sync();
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
                        player.getInventory().placeItemBackInInventory(emptyBucket);
                    }
                }
                player.sendOverlayMessage(statusDetail());
                return true;
            }
            player.sendOverlayMessage(Component.literal("Deep Core Miner tank full (" + water() + "/" + WATER_CAPACITY + " mB)"));
            return true;
        }

        if (held.isEmpty()) {
            int collected = 0;
            for (int i = 0; i < OUTPUT_SLOTS; i++) {
                ItemStack stack = output.getItem(i);
                if (!stack.isEmpty()) {
                    collected += stack.getCount();
                    output.setItem(i, ItemStack.EMPTY);
                    player.getInventory().placeItemBackInInventory(stack);
                }
            }
            if (collected > 0) {
                changed();
                player.sendOverlayMessage(Component.literal("Collected " + collected + " core sample(s) | ")
                        .append(statusDetail()));
            } else {
                player.sendOverlayMessage(statusDetail());
            }
            return true;
        }

        return false;
    }

    private Item pickMineral(int cycle) {
        List<OreEntry> pool = isDeepStratigraphy() ? deepPool() : surfacePool();
        int totalWeight = 0;
        for (OreEntry entry : pool) {
            totalWeight += entry.weight();
        }
        int roll = Math.floorMod((int) deterministicHash(cycle), totalWeight);
        int cursor = 0;
        for (OreEntry entry : pool) {
            cursor += entry.weight();
            if (roll < cursor) return entry.item();
        }
        return pool.getFirst().item();
    }

    private long deterministicHash(int cycle) {
        long chunkX = worldPosition.getX() >> 4;
        long chunkZ = worldPosition.getZ() >> 4;
        long z = (chunkX * 0x9E3779B97F4A7C15L)
                ^ (chunkZ * 0xBF58476D1CE4E5B9L)
                ^ (worldPosition.asLong() * 0x94D049BB133111EBL)
                ^ ((long) cycle * 0xD6E8FEB86659FD93L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static List<OreEntry> surfacePool() {
        return List.of(
                new OreEntry(Items.RAW_IRON, 24),
                new OreEntry(Items.RAW_COPPER, 20),
                new OreEntry(Items.COAL, 18),
                new OreEntry(ModItems.RAW_MATERIALS.get("tin").get(), 10),
                new OreEntry(ModItems.RAW_MATERIALS.get("lead").get(), 8),
                new OreEntry(ModItems.RAW_MATERIALS.get("zinc").get(), 8),
                new OreEntry(Items.QUARTZ, 5),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("sulfur").get(), 3),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("graphite").get(), 2),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("fluorite").get(), 2)
        );
    }

    private static List<OreEntry> deepPool() {
        return List.of(
                new OreEntry(Items.RAW_IRON, 16),
                new OreEntry(Items.RAW_COPPER, 12),
                new OreEntry(Items.COAL, 10),
                new OreEntry(ModItems.RAW_MATERIALS.get("tin").get(), 8),
                new OreEntry(ModItems.RAW_MATERIALS.get("lead").get(), 8),
                new OreEntry(ModItems.RAW_MATERIALS.get("zinc").get(), 7),
                new OreEntry(Items.QUARTZ, 5),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("sulfur").get(), 4),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("graphite").get(), 4),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("fluorite").get(), 4),
                new OreEntry(ModItems.RAW_MATERIALS.get("uranium").get(), 5),
                new OreEntry(ModItems.RAW_MATERIALS.get("titanium").get(), 5),
                new OreEntry(ModItems.RAW_MATERIALS.get("tungsten").get(), 4),
                new OreEntry(ModItems.RAW_MATERIALS.get("platinum").get(), 2),
                new OreEntry(ModItems.RAW_MATERIALS.get("cobalt").get(), 3),
                new OreEntry(ModItems.RAW_MATERIALS.get("osmium").get(), 1),
                new OreEntry(ModItems.CHEMICAL_PRODUCTS.get("cinnabar").get(), 2)
        );
    }

    private boolean hasRoom(ItemStack stack) {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack slot = output.getItem(i);
            if (slot.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(slot, stack)
                    && slot.getCount() + stack.getCount() <= slot.getMaxStackSize()) {
                return true;
            }
        }
        return false;
    }

    private void insertOutput(ItemStack stack) {
        ItemStack remaining = stack.copy();
        for (int pass = 0; pass < 2 && !remaining.isEmpty(); pass++) {
            for (int i = 0; i < OUTPUT_SLOTS && !remaining.isEmpty(); i++) {
                ItemStack slot = output.getItem(i);
                if (pass == 0 && ItemStack.isSameItemSameComponents(slot, remaining)) {
                    int space = slot.getMaxStackSize() - slot.getCount();
                    int transfer = Math.min(space, remaining.getCount());
                    if (transfer > 0) {
                        slot.grow(transfer);
                        remaining.shrink(transfer);
                    }
                } else if (pass == 1 && slot.isEmpty()) {
                    output.setItem(i, remaining.copy());
                    return;
                }
            }
        }
    }

    private boolean hasStoredOutput() {
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            if (!output.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    @Override
    public Component inspectTitle() {
        return Component.translatable("block.quantumindustries.deep_core_miner");
    }

    @Override
    public Component inspectDetail() {
        return statusDetail();
    }

    @Override
    public Component statusTitle() {
        return inspectTitle();
    }

    @Override
    public Component statusDetail() {
        String zone = isDeepStratigraphy() ? "Deep" : "Surface";
        int pct = progress * 100 / CYCLE_TICKS;
        return Component.literal(
                zone + " | " + energy() + "/" + CAPACITY + " FE | "
                        + water() + "/" + WATER_CAPACITY + " mB | " + pct + "%");
    }

    @Override
    public State statusState() {
        if (working) return State.WORKING;
        if (hasStoredOutput() && !hasRoom(new ItemStack(pickMineral(cycleCount)))) return State.READY;
        if (energy() < FE_PER_TICK || water() < WATER_PER_CYCLE) return State.BLOCKED;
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
        waterTank.serialize(out);
        out.putInt("stored_fe", energy());
        out.putInt("progress", progress);
        out.putInt("cycle_count", cycleCount);
        out.putBoolean("working", working);
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            ItemStack stack = output.getItem(i);
            if (!stack.isEmpty()) out.store("out_" + i, ItemStack.CODEC, stack);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        loading = true;
        waterTank.deserialize(in);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        progress = Math.clamp(in.getIntOr("progress", 0), 0, CYCLE_TICKS - 1);
        cycleCount = Math.max(0, in.getIntOr("cycle_count", 0));
        working = in.getBooleanOr("working", false);
        for (int i = 0; i < OUTPUT_SLOTS; i++) {
            output.setItem(i, in.read("out_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        }
        loading = false;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            for (int i = 0; i < OUTPUT_SLOTS; i++) {
                ItemStack drop = output.removeItemNoUpdate(i);
                if (!drop.isEmpty()) Block.popResource(server, pos, drop);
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
