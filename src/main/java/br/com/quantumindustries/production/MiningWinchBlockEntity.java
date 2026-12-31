package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import static br.com.quantumindustries.production.MiningCycle.Phase;

/** The controller owns the cutter and the skip throughout the trip, even when the timberwork is removed. */
public final class MiningWinchBlockEntity extends RotationalBlockEntity implements ProductionPort, MachineStatusInspectable {
    private static final String KEY = "message.quantumindustries.mine.";
    private final Map<Direction, MachineItemSlot> outputs = new HashMap<>();
    private final List<ItemStack> cargo = new ArrayList<>();
    private MiningCycle cycle = new MiningCycle(1);
    private MiningFrame.Check check;
    private UUID owner;
    private String ownerName = "";
    private MiningOperator operator;
    private ItemStack bit = ItemStack.EMPTY;
    private BlockState cutting;
    private boolean brake, dropsPaused;
    // Client snapshots carry no tool components and can never be inserted into the server cargo.
    private ItemStack visualSample = ItemStack.EMPTY;
    private int visualLife;
    private int mined;
    private long sampledAt;
    private double rate;
    private int previousSignal = -1;

    public MiningWinchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MINING_WINCH_ENTITY.get(), pos, state);
        check = new MiningFrame.Check(MiningFrame.Fault.UNLOADED, pos);
    }

    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    public MiningFrame frame() { return new MiningFrame(worldPosition, front(), cycle.rig()); }
    @Override public Direction.Axis axle() { return front().getClockWise().getAxis(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return 1.8 + cycle.rig().radius() * .5; }
    @Override public double kineticDrag() { return .16; }
    @Override public int requestedLoad() {
        return owner != null && check.ready() && !brake && !dropsPaused
                && (!bit.isEmpty() || cycle.returning()) ? cycle.load() : 0;
    }

    public void assign(ServerPlayer user) {
        owner = user.getUUID();
        ownerName = user.getGameProfile().name();
        operator = null;
        setChanged();
    }

    public boolean controls(ServerPlayer user) {
        return owner != null && owner.equals(user.getUUID()) && authorized(user) && !user.isSpectator()
                && user.isAlive() && user.level().getBlockEntity(worldPosition) == this;
    }

    public boolean canRotate(ServerPlayer user) {
        return controls(user) && cycle.parked() && cargo.isEmpty() && bit.isEmpty();
    }

    public void use(ServerPlayer user, InteractionHand hand) {
        if (!(level instanceof ServerLevel server) || !WorkshopFeederBlock.allowed(user, server, worldPosition)) return;
        if (owner == null) assign(user);
        if (!controls(user)) {
            user.sendOverlayMessage(Component.translatable(KEY + "owner"));
            return;
        }
        var stack = user.getItemInHand(hand);
        var layout = frame();
        var previousCheck = check;
        int previousLoad = requestedLoad();
        var previousBit = bit;
        var previousCycle = cycle;
        var previousPhase = cycle.phase();
        check = layout.inspect(server);
        if (stack.isEmpty()) {
            if (user.isShiftKeyDown()) {
                if (!bit.isEmpty()) {
                    var old = bit;
                    bit = ItemStack.EMPTY;
                    user.getInventory().placeItemBackInInventory(old);
                } else if (cycle.parked() && cargo.isEmpty()) {
                    cycle = new MiningCycle(cycle.rig().radius() % 3 + 1);
                    mined = 0;
                    cutting = null;
                }
            } else if (cycle.phase() == Phase.UNLOAD && !cargo.isEmpty()) {
                while (!cargo.isEmpty()) user.getInventory().placeItemBackInInventory(cargo.removeFirst());
                cycle.emptied();
            }
        } else if (MiningOperator.bit(stack)) {
            if (check.ready() && bit.isEmpty() && cycle.phase() != Phase.DONE) {
                bit = stack.split(1);
                server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .7f, .75f);
            }
        } else {
            layout.assemble(user, hand, this);
        }
        if (isRemoved()) return;
        check = frame().inspect(server);
        if (!check.ready() && check.fault() != MiningFrame.Fault.UNLOADED) {
            var marker = check.pos().getCenter();
            server.sendParticles(ParticleTypes.WAX_ON, marker.x, marker.y, marker.z, 12, .26, .32, .26, .02);
        }
        if (previousBit != bit || previousCycle != cycle || previousPhase != cycle.phase()
                || !previousCheck.equals(check) || previousLoad != requestedLoad()) {
            rate = 0;
            changed();
        }
        user.sendOverlayMessage(statusDetail());
    }

    // The front port exposes only material at the lip of the chute. No extraction through a moving rope.
    public LineSetting sortingSample(ServerPlayer player) {
        return controls(player) && cycle.phase() == Phase.UNLOAD && !cargo.isEmpty()
                ? LineSetting.STRAIGHT_SPLIT.marked(cargo.getFirst()) : null;
    }

    public ItemStack takeWithTongs(ServerPlayer player) {
        if (!controls(player) || cycle.phase() != Phase.UNLOAD || cargo.isEmpty()) return ItemStack.EMPTY;
        var taken = cargo.removeFirst();
        transferred();
        return taken;
    }

    private boolean atChute() {
        return level instanceof ServerLevel && !isRemoved() && !brake && check.ready()
                && cycle.phase() == Phase.UNLOAD && !cargo.isEmpty();
    }
    @Override public ConnectionMode itemMode(Direction face) { return face == null || face == front() ? ConnectionMode.PUSH : ConnectionMode.NONE; }
    @Override public boolean canSupply(ItemStack stack) { return false; }
    @Override public boolean supply(ItemStack stack) { return false; }
    @Override public ItemStack product() { return atChute() ? cargo.getFirst().copy() : ItemStack.EMPTY; }
    @Override public ItemStack takeProduct(int limit) { return takeMatching(limit, stack -> true); }
    @Override public ItemStack takeMatching(int limit, Predicate<ItemStack> filter) {
        if (!atChute() || limit < 1) return ItemStack.EMPTY;
        for (var stack : cargo) {
            if (!filter.test(stack.copyWithCount(Math.min(stack.getCount(), limit)))) continue;
            var taken = stack.split(limit);
            transferred();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    public ResourceHandler<ItemResource> port(Direction side) {
        if (!itemMode(side).allowsOutput()) return null;
        return outputs.computeIfAbsent(side, face -> new MachineItemSlot(this,
                () -> atChute() ? cargo.getFirst() : ItemStack.EMPTY,
                stack -> cargo.set(0, stack), null, 64, before -> transferred())
                .whenAvailable(() -> atChute() && itemMode(face).allowsOutput()));
    }

    private void transferred() {
        cargo.removeIf(ItemStack::isEmpty);
        if (cargo.isEmpty()) {
            cycle.emptied();
            changed();
        } else sync();
    }

    public int signal() { return cycle.signal(!cargo.isEmpty() || !visualSample.isEmpty()); }

    private void sync() {
        setChanged();
        if (level instanceof ServerLevel server)
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        var layout = frame();
        var time = server.getGameTime() + worldPosition.asLong();
        int signal = signal();
        if (signal != previousSignal) {
            previousSignal = signal;
            server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }

        var before = check;
        boolean oldBrake = brake, oldPause = dropsPaused;
        if (!layout.loaded(server) || !server.hasChunkAt(worldPosition.relative(front()))) {
            check = new MiningFrame.Check(MiningFrame.Fault.UNLOADED, worldPosition);
        } else {
            brake = server.hasNeighborSignal(worldPosition);
            if (time % (requestedLoad() > 0 ? 5 : 20) == 0) check = layout.inspect(server);
        }
        dropsPaused = !cycle.returning() && !server.getGameRules().get(GameRules.BLOCK_DROPS);
        if (!before.equals(check) || oldBrake != brake || oldPause != dropsPaused) {
            rate = 0;
            changed();
        }
        var motion = KineticNetworkManager.snapshot(server, worldPosition);
        applyKineticSnapshot(motion);
        if (!check.ready() || brake || owner == null) return;
        if (cycle.phase() == Phase.UNLOAD) {
            if (cargo.isEmpty()) {
                cycle.emptied();
                changed();
            } else if (time % 4 == 0 && WorkshopTransfer.sendOne(server, worldPosition, front(), cargo.getFirst(), true))
                transferred();
            return;
        }
        if (requestedLoad() == 0) return;

        double earned = motion.powered() ? KineticNetworkManager.claimLoadWork(server, worldPosition) : 0;
        double radians = earned / kineticLoadTorque();
        if (!(radians > 0)) {
            if (rate != 0) {
                rate = 0;
                sync();
            }
            return;
        }
        var pos = layout.target(cycle.cell());
        double hardness = 0;
        if (cycle.phase() == Phase.CUT) {
            var current = server.getBlockState(pos);
            if (cutting != null && cutting != current) cycle.restartCut();
            cutting = current;
            if (MiningOperator.allowed(server, pos, current)) hardness = current.getDestroySpeed(server, pos);
        }

        double start = cycle.stroke();
        double previous = rate;
        boolean complete = cycle.drive(radians, hardness);
        rate = cycle.stroke() - start;
        setChanged();
        if (!complete) {
            if (previous == 0 || time % 4 == 0) sync();
            return;
        }
        int oldLoad = requestedLoad();
        rate = 0;
        if (cycle.phase() == Phase.OUT && !clearBore(server, pos)) {
            cycle.closeColumn();
        } else if (cycle.phase() == Phase.CUT) {
            // Never trust the periodic check for a destructive operation.
            check = layout.inspect(server);
            if (check.ready()) {
                if (clearBore(server, pos) && drill(server, pos)) {
                    cycle.cut(!bit.isEmpty() && server.isInWorldBounds(pos.below()));
                } else cycle.closeColumn();
                cutting = null;
            }
        } else {
            if (cycle.phase() == Phase.BACK)
                server.playSound(null, worldPosition, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .55f, .8f);
            if (cycle.phase() == Phase.TIP && !cargo.isEmpty())
                server.playSound(null, worldPosition, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, .42f, 1.45f);
            cycle.completeMotion();
        }
        if (isRemoved()) return;
        if (cycle.phase() == Phase.DONE)
            server.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, .32f, 1.65f);
        if (oldLoad != requestedLoad()) changed();
        else sync();
    }

    private boolean clearBore(ServerLevel world, BlockPos pos) {
        if (!world.isInWorldBounds(pos) || !world.getWorldBorder().isWithinBounds(pos) || !world.hasChunkAt(pos))
            return false;
        var probe = pos.mutable();
        while (probe.getY() < worldPosition.getY()) {
            if (!world.getBlockState(probe.move(Direction.UP)).isAir()) return false;
        }
        return true;
    }

    private boolean drill(ServerLevel server, BlockPos pos) {
        if (cutting.isAir()) return true;
        if (!MiningOperator.allowed(server, pos, cutting) || !MiningOperator.bit(bit)) return false;
        if (operator == null) operator = new MiningOperator(server, new GameProfile(owner, ownerName));
        // Transfer ownership during hooks. Removing the winch inside a break event must drop the tool once.
        operator.setItemInHand(InteractionHand.MAIN_HAND, bit);
        bit = ItemStack.EMPTY;
        try {
            boolean cut = operator.cut(server, pos, cutting, cargo);
            if (cut) mined++;
            return cut;
        } finally {
            bit = operator.getMainHandItem();
            operator.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (isRemoved()) dropContents(server);
        }
    }

    public boolean formed() { return check.ready(); }
    public boolean braked() { return brake || dropsPaused; }
    private int life() {
        if (level != null && level.isClientSide()) return visualLife;
        return bit.isEmpty() ? 0 : Math.max(1, bit.getMaxDamage() - bit.getDamageValue());
    }
    public boolean equipped() { return life() > 0; }
    public boolean done() { return cycle.phase() == Phase.DONE; }
    public boolean waiting() { return cycle.phase() == Phase.UNLOAD && (!cargo.isEmpty() || !visualSample.isEmpty()); }
    public ItemStack sample() { return visualSample; }
    public MiningCycle.Pose pose(float partial) {
        double dt = level == null || !level.isClientSide() ? 0 : Math.clamp(level.getGameTime() - sampledAt + partial, 0, 4);
        return cycle.pose(rate * dt);
    }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public Component statusDetail() {
        var rig = cycle.rig();
        if (!check.ready()) {
            var p = check.pos();
            return Component.translatable(KEY + check.fault().name().toLowerCase(Locale.ROOT),
                    rig.span(), p.getX(), p.getY(), p.getZ(), rig.span() * 2);
        }
        String mode = done() ? "done" : brake ? "brake" : dropsPaused ? "drops" : waiting() ? "unload"
                : !equipped() && !cycle.returning() ? "pick" : rate == 0 ? "drive" : "working";
        return Component.translatable(KEY + mode, rig.span(), rig.depthLimit(), cycle.cell().depth(), cycle.load(),
                mined, Integer.bitCount(cycle.closed()), life());
    }
    @Override public State statusState() {
        if (done() || waiting()) return State.READY;
        if (!formed() || !equipped() && !cycle.returning()) return State.IDLE;
        return braked() || rate == 0 ? State.BLOCKED : State.WORKING;
    }
    @Override public float statusProgress() { return cycle.cursor() / (float) cycle.rig().capacity(); }

    private void dropContents(ServerLevel server) {
        Block.popResource(server, worldPosition, bit);
        bit = ItemStack.EMPTY;
        for (var stack : cargo) Block.popResource(server, worldPosition, stack);
        cargo.clear();
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) dropContents(server);
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) {
            out.store("operator", UUIDUtil.CODEC, owner);
            out.putString("operator_name", ownerName);
        }
        if (!bit.isEmpty()) out.store("bit", ItemStack.CODEC, bit);
        if (!cargo.isEmpty()) out.store("skip", ItemStack.CODEC.listOf(), cargo);
        if (cutting != null) out.store("cutting", BlockState.CODEC, cutting);
        out.putInt("radius", cycle.rig().radius());
        out.putInt("cursor", cycle.cursor());
        out.putInt("closed", cycle.closed());
        out.putInt("mined", mined);
        out.putString("phase", cycle.phase().name());
        out.putDouble("stroke", cycle.stroke());
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("operator", UUIDUtil.CODEC).orElse(null);
        ownerName = in.getStringOr("operator_name", "");
        operator = null;
        bit = in.read("bit", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        cargo.clear();
        cargo.addAll(in.read("skip", ItemStack.CODEC.listOf()).orElse(List.of()));
        cutting = in.read("cutting", BlockState.CODEC).orElse(null);
        cycle = MiningCycle.restore(in.getIntOr("radius", 1), in.getIntOr("cursor", 0), in.getIntOr("closed", 0),
                in.getStringOr("phase", "OUT"), in.getDoubleOr("stroke", 0));
        mined = Math.clamp(in.getIntOr("mined", 0), 0, cycle.rig().capacity());
        previousSignal = -1;
        var faults = MiningFrame.Fault.values();
        int fault = in.getIntOr("visual_fault", MiningFrame.Fault.UNLOADED.ordinal());
        var pos = BlockPos.of(in.getLongOr("visual_marker", worldPosition.asLong()));
        check = new MiningFrame.Check(faults[Math.clamp(fault, 0, faults.length - 1)], pos);
        brake = in.getBooleanOr("visual_brake", false);
        dropsPaused = in.getBooleanOr("visual_drops", false);
        visualLife = in.getIntOr("visual_life", 0);
        sampledAt = in.getLongOr("sampled_at", 0);
        rate = in.getDoubleOr("visual_rate", 0);
        visualSample = in.read("visual_cargo", BuiltInRegistries.ITEM.byNameCodec())
                .map(Item::getDefaultInstance).orElse(ItemStack.EMPTY);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove("operator");
        tag.remove("operator_name");
        tag.remove("bit");
        tag.remove("skip");
        tag.remove("cutting");
        if (!cargo.isEmpty()) tag.store("visual_cargo", BuiltInRegistries.ITEM.byNameCodec(), cargo.getFirst().getItem());
        tag.putInt("visual_life", life());
        tag.putBoolean("visual_drops", dropsPaused);
        tag.putInt("visual_fault", check.fault().ordinal());
        tag.putLong("visual_marker", check.pos().asLong());
        tag.putBoolean("visual_brake", brake);
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        tag.putDouble("visual_rate", rate);
        return tag;
    }
}
