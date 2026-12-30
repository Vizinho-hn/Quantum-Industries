package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** A sprung turntable or a gravity escapement. Neither transmits rotation or exposes stock for pulling. */
public final class WorkshopFeederBlockEntity extends BlockEntity implements ProductionPort, MachineStatusInspectable {
    private static final String KEY = "message.quantumindustries.workshop.";
    private static final int TURN_TICKS = 14, DROP_TICKS = 7;
    private final boolean scale;
    private final Map<Direction, MachineItemSlot> inputs = new HashMap<>();
    private LineSetting setting;
    private ItemStack stock = ItemStack.EMPTY;
    private boolean nextSide = true, releasing, paused, blocked;
    private int elapsed;
    private long sampledAt;
    // Rendering only. The spring returns after a committed hand-off, even when the next packet is already arriving.
    private long returnedAt = -100, weighedAt = -100;
    private float previousLoad, lastLoad;
    private int returnSign;

    public WorkshopFeederBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.WORKSHOP_FEEDER_ENTITY.get(), pos, state);
        scale = state.is(ModBlocks.BATCH_SCALE.get());
        setting = scale ? LineSetting.THREE : LineSetting.STRAIGHT_SPLIT;
    }

    public boolean scale() { return scale; }
    public LineSetting setting() { return setting; }
    public ItemStack stock() { return stock.copy(); }
    public boolean occupied() { return !stock.isEmpty(); }
    public boolean releasing() { return releasing; }
    public boolean paused() { return paused; }
    public boolean blocked() { return blocked; }
    public boolean turning() { return !scale && setting.turns(stock, nextSide); }
    private int period() { return scale ? DROP_TICKS : TURN_TICKS; }
    private int capacity() { return scale ? setting.batch() : 1; }
    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    public Direction outlet() {
        if (scale) return Direction.DOWN;
        if (!turning()) return front();
        return setting.right() ? front().getClockWise() : front().getCounterClockWise();
    }

    public boolean configure(LineSetting value) {
        if (!(level instanceof ServerLevel server) || isRemoved() || occupied() || value == null
                || value.scale() != scale || value.batch() < 0 || value.batch() > LineSetting.MAX_BATCH) return false;
        setting = value;
        server.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .35f, 1.3f);
        changed();
        return true;
    }

    @Override public ConnectionMode itemMode(Direction face) {
        return face == null || face == Direction.UP || face == front().getOpposite()
                ? ConnectionMode.PULL : ConnectionMode.NONE;
    }

    public ResourceHandler<ItemResource> port(Direction side) {
        if (!itemMode(side).allowsInput()) return null;
        return inputs.computeIfAbsent(side, face -> new MachineItemSlot(this, () -> stock, stack -> stock = stack,
                this::canSupply, this::capacity, before -> received()).whenAvailable(() -> itemMode(face).allowsInput()));
    }

    @Override public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && !stack.isEmpty() && !releasing
                && stack.getMaxStackSize() >= capacity()
                && (stock.isEmpty() || ItemStack.isSameItemSameComponents(stock, stack) && stock.getCount() < capacity());
    }

    @Override public boolean supply(ItemStack stack) { return insert(stack, stack.getCount()); }
    public boolean insert(ItemStack stack, int limit) {
        if (limit <= 0 || !canSupply(stack)) return false;
        int amount = Math.min(limit, Math.min(stack.getCount(), capacity() - stock.getCount()));
        if (stock.isEmpty()) stock = stack.split(amount);
        else {
            stock.grow(amount);
            stack.shrink(amount);
        }
        received();
        return true;
    }

    private void received() {
        releasing = stock.getCount() >= capacity();
        paused = releasing && level.hasNeighborSignal(worldPosition);
        changed();
    }

    // Withdrawals by tubes, hoppers and adjacent belts would bypass the gate.
    @Override public ItemStack product() { return ItemStack.EMPTY; }
    @Override public ItemStack takeProduct(int limit) { return ItemStack.EMPTY; }

    public ItemStack recover() {
        if (!(level instanceof ServerLevel) || isRemoved() || stock.isEmpty()) return ItemStack.EMPTY;
        var held = stock;
        clearLoad();
        changed();
        return held;
    }

    private void clearLoad() {
        stock = ItemStack.EMPTY;
        elapsed = 0;
        releasing = blocked = paused = false;
    }

    public void tick() {
        if (!releasing || !(level instanceof ServerLevel server) || stock.isEmpty()) return;
        boolean brake = server.hasNeighborSignal(worldPosition);
        if (brake != paused) {
            paused = brake;
            changed();
        }
        if (paused) return;
        if (elapsed < period()) {
            if (++elapsed < period()) return;
        } else if ((server.getGameTime() + worldPosition.asLong()) % 4 != 0) return;
        int turn = turning() ? (setting.right() ? -1 : 1) : 0;
        if (!WorkshopTransfer.sendOne(server, worldPosition, outlet(), stock, false)) {
            if (!blocked) {
                blocked = true;
                changed();
            }
            return;
        }
        if (turn != 0) {
            returnSign = turn;
            returnedAt = server.getGameTime();
        }
        if (setting.alternating()) nextSide = !nextSide;
        blocked = false;
        elapsed = 0;
        if (stock.isEmpty()) clearLoad();
        server.playSound(null, worldPosition, scale ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.BARREL_CLOSE,
                SoundSource.BLOCKS, scale ? .14f : .22f, scale ? 1.65f : 1.28f);
        changed();
    }

    public int signal() {
        if (stock.isEmpty()) return 0;
        return stock.getCount() >= capacity() ? 15 : 1 + 14 * (stock.getCount() - 1) / (capacity() - 1);
    }

    public float stroke(float partial) {
        if (!releasing) return 0;
        float delta = paused || blocked || level == null || !level.isClientSide()
                ? 0 : Math.clamp(level.getGameTime() - sampledAt + partial, 0, period());
        return Math.clamp((elapsed + delta) / period(), 0, 1);
    }

    public float spring(float partial) {
        return returnSign * (1 - since(returnedAt, partial));
    }

    public float weighing(float partial) {
        float progress = since(weighedAt, partial);
        return previousLoad + (statusProgress() - previousLoad) * progress;
    }

    private float since(long time, float partial) {
        if (level == null) return 1;
        float t = Math.clamp((level.getGameTime() - time + partial) / 4f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component statusDetail() {
        Component label = setting.description();
        if (!occupied()) return label;
        return Component.translatable(KEY + (paused ? "brake" : blocked ? "jam" : "load"),
                label, stock.getCount(), stock.getHoverName());
    }
    @Override public State statusState() {
        if (paused || blocked) return State.BLOCKED;
        return releasing ? State.WORKING : State.IDLE;
    }
    @Override public float statusProgress() { return scale ? (float) stock.getCount() / capacity() : stroke(0); }

    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server) {
            if (scale && lastLoad != statusProgress()) {
                previousLoad = lastLoad;
                lastLoad = statusProgress();
                weighedAt = server.getGameTime();
            }
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !stock.isEmpty()) {
            var cargo = stock;
            clearLoad();
            Block.popResource(server, pos, cargo);
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.store("setting", CompoundTag.CODEC, setting.save());
        out.putBoolean("next_side", nextSide);
        if (!stock.isEmpty()) {
            out.store("stock", ItemStack.CODEC, stock);
            out.putBoolean("releasing", releasing);
            out.putBoolean("paused", paused);
            out.putBoolean("blocked", blocked);
            out.putInt("elapsed", elapsed);
        }
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        var saved = in.read("setting", CompoundTag.CODEC).map(LineSetting::read).orElse(null);
        setting = saved != null && saved.scale() == scale ? saved : scale ? LineSetting.THREE : LineSetting.STRAIGHT_SPLIT;
        nextSide = in.getBooleanOr("next_side", true);
        stock = in.read("stock", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        releasing = !stock.isEmpty() && (stock.getCount() >= capacity() || in.getBooleanOr("releasing", false));
        paused = releasing && in.getBooleanOr("paused", false);
        blocked = releasing && in.getBooleanOr("blocked", false);
        elapsed = releasing ? Math.clamp(in.getIntOr("elapsed", 0), 0, period()) : 0;
        sampledAt = in.getLongOr("sampled_at", 0);
        lastLoad = scale ? statusProgress() : 0;
        previousLoad = in.getFloatOr("previous_load", lastLoad);
        weighedAt = in.getLongOr("weighed_at", -100);
        returnedAt = in.getLongOr("returned_at", -100);
        returnSign = in.getIntOr("return_sign", 0);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = saveCustomOnly(registry);
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        if (scale) {
            tag.putFloat("previous_load", previousLoad);
            tag.putLong("weighed_at", weighedAt);
        } else {
            tag.putLong("returned_at", returnedAt);
            tag.putInt("return_sign", returnSign);
        }
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
