package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** One physical tray, owned by the base for the entire trip. The guides have no inventory. */
public final class FreightLiftBlockEntity extends RotationalBlockEntity implements ProductionPort, MachineStatusInspectable {
    public static final int MAX_RISE = 12, CAPACITY = 4;
    private static final double DRUM_RADIUS = 3.0 / 16;
    private static final String KEY = "message.quantumindustries.workshop.lift_";
    private final Map<Direction, MachineItemSlot> inputs = new HashMap<>();
    public enum Trip { IDLE, ASCEND, DOCK, RETURN, RECLAIM }
    private Trip trip = Trip.IDLE;
    private ItemStack cargo = ItemStack.EMPTY;
    private int rise;
    private double height, speed;
    private boolean brake, blocked;
    private long sampledAt;

    public FreightLiftBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FREIGHT_LIFT_ENTITY.get(), pos, state);
    }
    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    @Override public Direction.Axis axle() { return front().getClockWise().getAxis(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return 1.6; }
    @Override public double kineticDrag() { return .14; }
    @Override public int requestedLoad() {
        return trip == Trip.ASCEND && !brake ? 2 + cargo.getCount() + (rise - 1) / 4 : 0;
    }

    public int rise() { return rise; }
    public Trip trip() { return trip; }
    public ItemStack cargo() { return cargo.copy(); }
    public double height() { return height; }
    public boolean blocked() { return blocked; }
    public boolean brake() { return brake; }
    public boolean canRotate() { return trip == Trip.IDLE && measure() == 0; }

    private int measure() {
        if (level == null) return 0;
        var cursor = worldPosition.mutable();
        int count = 0;
        while (count < MAX_RISE) {
            var guide = level.getBlockState(cursor.move(Direction.UP));
            if (!guide.is(ModBlocks.LIFT_GUIDE.get()) || guide.getValue(BlockStateProperties.HORIZONTAL_FACING) != front())
                break;
            count++;
        }
        return count;
    }

    @Override public ConnectionMode itemMode(Direction face) {
        return face == null || face == front().getOpposite() ? ConnectionMode.PULL : ConnectionMode.NONE;
    }
    public ResourceHandler<ItemResource> port(Direction side) {
        if (!itemMode(side).allowsInput()) return null;
        return inputs.computeIfAbsent(side, face -> new MachineItemSlot(this, () -> cargo, stack -> cargo = stack,
                this::canSupply, CAPACITY, before -> embark()).whenAvailable(() -> itemMode(face).allowsInput()));
    }
    @Override public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && !stack.isEmpty() && trip == Trip.IDLE
                && cargo.isEmpty() && !level.hasNeighborSignal(worldPosition) && measure() > 0;
    }
    @Override public boolean supply(ItemStack stack) { return insert(stack, CAPACITY); }
    public boolean insert(ItemStack stack, int limit) {
        if (limit < 1 || !canSupply(stack)) return false;
        cargo = stack.split(Math.min(CAPACITY, limit));
        embark();
        return true;
    }
    @Override public ItemStack product() { return ItemStack.EMPTY; }
    @Override public ItemStack takeProduct(int limit) { return ItemStack.EMPTY; }

    private void embark() {
        rise = measure();
        trip = rise == 0 ? Trip.RECLAIM : Trip.ASCEND;
        height = speed = 0;
        brake = blocked = false;
        changed();
    }

    /** Loaded trays return under the governor. A second interaction retrieves the material at floor level. */
    public boolean recall() {
        if (!(level instanceof ServerLevel) || isRemoved()) return false;
        if (trip == Trip.RETURN) return true;
        if (trip != Trip.ASCEND && trip != Trip.DOCK) return false;
        returning();
        return height > 0;
    }
    private void returning() {
        trip = height > 0 ? Trip.RETURN : cargo.isEmpty() ? Trip.IDLE : Trip.RECLAIM;
        speed = 0;
        blocked = false;
        changed();
    }
    public ItemStack recover() {
        if (!(level instanceof ServerLevel) || isRemoved() || trip != Trip.RECLAIM) return ItemStack.EMPTY;
        ItemStack result = cargo;
        cargo = ItemStack.EMPTY;
        trip = Trip.IDLE;
        rise = measure();
        changed();
        return result;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        var motion = KineticNetworkManager.snapshot(server, worldPosition);
        applyKineticSnapshot(motion);
        long time = server.getGameTime() + worldPosition.asLong();
        if (trip == Trip.IDLE && time % 5 != 0) return;
        boolean before = brake;
        brake = server.hasNeighborSignal(worldPosition);
        if (before != brake) {
            speed = 0;
            changed();
        }
        if (brake || trip == Trip.RECLAIM) return;
        if (trip == Trip.IDLE) {
            int rails = measure();
            if (rise != rails) {
                rise = rails;
                update(server);
            }
            if (rails == 0 || !motion.powered()) return;
            var from = worldPosition.relative(front().getOpposite());
            cargo = WorkshopTransfer.load(server, from, front(), CAPACITY);
            if (!cargo.isEmpty()) embark();
            return;
        }
        if (trip == Trip.RETURN) {
            // A centrifugal governor limits the descent. This never supplies power back into the shaft.
            advance(server, -Math.min(.075, height));
            if (height <= 0) returning();
            return;
        }
        if (measure() != rise) {
            returning();
            return;
        }
        if (trip == Trip.DOCK) {
            if (time % 4 != 0) return;
            if (!WorkshopTransfer.sendOne(server, worldPosition.above(rise), front(), cargo, true)) {
                if (!blocked) {
                    blocked = true;
                    update(server);
                }
                return;
            }
            blocked = false;
            if (cargo.isEmpty()) returning();
            else update(server);
            return;
        }
        // A ratchet can wind in either direction. Only paid shaft work moves cargo upwards.
        double earned = motion.powered() ? KineticNetworkManager.claimLoadWork(server, worldPosition) : 0;
        double travel = earned * DRUM_RADIUS / Math.max(1, kineticLoadTorque());
        advance(server, Math.min(rise - height, Math.min(.12, travel)));
        if (height >= rise) {
            trip = Trip.DOCK;
            speed = 0;
            server.playSound(null, worldPosition.above(rise), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .35f, 1.3f);
            changed();
        }
    }

    private void advance(ServerLevel server, double step) {
        boolean transition = step == 0 != (speed == 0);
        speed = step;
        if (step != 0) {
            height = Math.clamp(height + step, 0, rise);
            setChanged();
        }
        if (transition || step != 0 && server.getGameTime() % 4 == 0) update(server);
    }
    private void update(ServerLevel server) {
        setChanged();
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    public double travel(float partial) {
        float dt = level == null || !level.isClientSide() ? 0 : Math.clamp(level.getGameTime() - sampledAt + partial, 0, 4);
        return Math.clamp(height + speed * dt, 0, rise);
    }

    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component statusDetail() {
        String mode = brake ? "brake" : switch (trip) {
            case IDLE -> rise == 0 ? "guides" : "idle";
            case ASCEND -> speed == 0 ? "drive" : "up";
            case DOCK -> blocked ? "blocked" : "dock";
            case RETURN -> "down";
            case RECLAIM -> "retrieve";
        };
        return Component.translatable(KEY + mode, rise, cargo.getCount(), requestedLoad());
    }
    @Override public State statusState() {
        if (brake || blocked || trip == Trip.ASCEND && speed == 0) return State.BLOCKED;
        return switch (trip) {
            case IDLE -> State.IDLE;
            case DOCK, RECLAIM -> State.READY;
            case RETURN, ASCEND -> State.WORKING;
        };
    }
    @Override public float statusProgress() { return rise == 0 ? 0 : (float) (height / rise); }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !cargo.isEmpty()) {
            var drop = cargo;
            cargo = ItemStack.EMPTY;
            Block.popResource(server, pos, drop);
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("rise", rise);
        out.putDouble("height", height);
        out.putString("trip", trip.name());
        out.putBoolean("brake", brake);
        out.putBoolean("blocked", blocked);
        if (!cargo.isEmpty()) out.store("cargo", ItemStack.CODEC, cargo);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        rise = Math.clamp(in.getIntOr("rise", 0), 0, MAX_RISE);
        double saved = in.getDoubleOr("height", 0);
        height = Double.isFinite(saved) ? Math.clamp(saved, 0, rise) : 0;
        cargo = in.read("cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        String state = in.getStringOr("trip", "");
        if (cargo.isEmpty()) trip = height > 0 ? Trip.RETURN : Trip.IDLE;
        else if ("RETURN".equals(state) && height > 0) trip = Trip.RETURN;
        else if (rise > 0 && "ASCEND".equals(state)) trip = Trip.ASCEND;
        else if (rise > 0 && height == rise && "DOCK".equals(state)) trip = Trip.DOCK;
        else trip = height > 0 ? Trip.RETURN : Trip.RECLAIM;
        brake = in.getBooleanOr("brake", false);
        blocked = trip == Trip.DOCK && in.getBooleanOr("blocked", false);
        sampledAt = in.getLongOr("sampled_at", 0);
        speed = in.getDoubleOr("visual_speed", 0);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        tag.putDouble("visual_speed", speed);
        return tag;
    }
}
