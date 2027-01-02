package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.production.ProductionPort;
import java.util.List;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Heavy industrial slag reprocessor: consumes FE to recycle industrial waste into usable materials. */
public final class SlagReprocessorBlockEntity extends BlockEntity
        implements ProductionPort, EnergyInspectable, MachineStatusInspectable {
    public static final int CAPACITY = 6400;
    public static final int FE_PER_TICK = 24;
    public static final int RECEIVE_RATE = 128;
    public static final int CYCLE_TICKS = 160;

    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, RECEIVE_RATE, FE_PER_TICK);
    private final TransferBudget transferBudget = new TransferBudget(RECEIVE_RATE);
    private final MachineEnergyPort energyPort = new MachineEnergyPort(
            this, battery, () -> true, () -> false, transferBudget, this::changed);

    private ItemStack input = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int progress;
    private boolean working;
    private boolean syncPending;

    private final MachineItemSlot inputSlot = new MachineItemSlot(
            this,
            () -> input,
            stack -> {
                input = stack;
                if (input.isEmpty() || outputFor(input) == null) {
                    progress = 0;
                }
            },
            stack -> outputFor(stack) != null,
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
            new CombinedResourceHandler<>(List.of(inputSlot, outputSlot));

    public SlagReprocessorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.SLAG_REPROCESSOR_ENTITY.get(), pos, state);
    }

    public static Item outputFor(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.is(ModItems.SPENT_MATRIX.get())) return ModItems.REFRACTORY_BRICK.get();
        if (stack.is(ModItems.ORGANIC_RESIDUE.get())) return ModItems.CHEMICAL_PRODUCTS.get("graphite").get();
        if (stack.is(ModItems.PIGMENT_SEDIMENT.get())) return ModItems.CHEMICAL_PRODUCTS.get("sulfur").get();
        return null;
    }

    public static boolean isValidWaste(ItemStack stack) {
        return outputFor(stack) != null;
    }

    public EnergyHandler electric(Direction side) {
        return energyPort;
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
        return level instanceof ServerLevel && !isRemoved() && isValidWaste(stack) && inputRoom(stack) > 0;
    }

    @Override
    public boolean supply(ItemStack stack) {
        if (!canSupply(stack)) return false;
        int moved = Math.min(stack.getCount(), inputRoom(stack));
        if (input.isEmpty()) input = stack.copyWithCount(moved);
        else input.grow(moved);
        stack.shrink(moved);
        changed();
        return true;
    }

    private int inputRoom(ItemStack stack) {
        int max = Math.min(64, stack.getMaxStackSize());
        if (input.isEmpty()) return max;
        return ItemStack.isSameItemSameComponents(input, stack) ? max - input.getCount() : 0;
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

    public ItemStack input() {
        return input;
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

        if (isValidWaste(held)) {
            int max = Math.min(64, held.getMaxStackSize());
            int space = input.isEmpty()
                    ? max
                    : (ItemStack.isSameItemSameComponents(input, held) ? max - input.getCount() : 0);
            if (space > 0) {
                int move = player.getAbilities().instabuild ? Math.min(1, space) : Math.min(held.getCount(), space);
                if (input.isEmpty()) {
                    input = held.copyWithCount(move);
                } else {
                    input.grow(move);
                }
                if (!player.getAbilities().instabuild) {
                    held.shrink(move);
                }
                changed();
            }
            player.sendOverlayMessage(statusDetail());
            return true;
        }

        if (held.isEmpty()) {
            if (player.isShiftKeyDown() && !input.isEmpty()) {
                ItemStack removed = input;
                input = ItemStack.EMPTY;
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

        Item result = outputFor(input);
        if (result != null && canFitOutput(result, 1) && energy() >= FE_PER_TICK) {
            try (var tx = Transaction.openRoot()) {
                if (battery.extract(FE_PER_TICK, tx) == FE_PER_TICK) {
                    tx.commit();
                    working = true;
                    progress++;
                    if (progress >= CYCLE_TICKS) {
                        input.shrink(1);
                        if (input.isEmpty()) input = ItemStack.EMPTY;
                        depositOutput(result, 1);
                        progress = 0;
                        changed();
                    } else {
                        markDirty();
                    }
                }
            }
        } else if (result == null && progress != 0) {
            progress = 0;
            markDirty();
        }

        if (wasWorking != working) changed();
        else if (syncPending && server.getGameTime() % 10 == 0) sync();
    }

    @Override
    public Component inspectTitle() {
        return Component.translatable("block.quantumindustries.slag_reprocessor");
    }

    @Override
    public Component statusTitle() {
        return inspectTitle();
    }

    @Override
    public Component statusDetail() {
        Component feed = input.isEmpty() ? Component.literal("-")
                : Component.translatable("message.quantumindustries.stack", input.getCount(), input.getHoverName());
        Component product = output.isEmpty() ? Component.literal("-")
                : Component.translatable("message.quantumindustries.stack", output.getCount(), output.getHoverName());
        int pct = progress * 100 / CYCLE_TICKS;
        return Component.translatable("message.quantumindustries.slag_reprocessor.status", feed, product, energy(), CAPACITY, pct);
    }

    @Override
    public State statusState() {
        if (working) return State.WORKING;
        if (!output.isEmpty() && outputFor(input) == null) return State.READY;
        Item result = outputFor(input);
        if (result != null && (energy() < FE_PER_TICK || !canFitOutput(result, 1))) return State.BLOCKED;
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
        out.putInt("stored_fe", energy());
        out.putInt("progress", progress);
        out.putBoolean("working", working);
        if (!input.isEmpty()) out.store("input", ItemStack.CODEC, input);
        if (!output.isEmpty()) out.store("output", ItemStack.CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        progress = Math.clamp(in.getIntOr("progress", 0), 0, CYCLE_TICKS - 1);
        working = in.getBooleanOr("working", false);
        input = in.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            if (!input.isEmpty()) {
                var drop = input;
                input = ItemStack.EMPTY;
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
