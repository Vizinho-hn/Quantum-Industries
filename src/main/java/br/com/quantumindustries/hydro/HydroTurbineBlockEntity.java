package br.com.quantumindustries.hydro;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import java.util.ArrayDeque;
import java.util.HashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Turns the fall of the water into FE for the generator mounted on top. Power is flow times head. */
public final class HydroTurbineBlockEntity extends BlockEntity implements MachineStatusInspectable {
    public static final int MAX_PIPE = 128, SYNC = 10;
    public enum Condition { RUNNING, NO_GENERATOR, NO_PIPE, NO_LAKE, SIPHON, LOW_HEAD, EMPTY, CLOSED, TAILRACE, FULL,
        PUMPING, NO_WATER, NO_POWER, LAKE_FULL }

    private boolean automatic = true, pump, signal;
    private int gate = HydroModel.GATE_STEPS;
    private Condition condition = Condition.NO_PIPE;
    private BlockPos intake;
    private int pipes, crest;
    private long nextSearch;
    private double flow, head, power, spent, remainder, owed;
    private float turns, speed;

    public HydroTurbineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HYDRO_TURBINE_ENTITY.get(), pos, state);
    }

    public Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    /** From the middle of the machine to the block outside of it. */
    private int reach() { return getBlockState().getValue(Footprint.FORMED) ? 2 : 1; }
    public BlockPos outlet() { return worldPosition.relative(front(), reach()); }
    private boolean signal(ServerLevel server) {
        for (var pos : ((HydroTurbineBlock) getBlockState().getBlock()).cells(worldPosition, getBlockState()))
            if (server.hasNeighborSignal(pos) || server.hasNeighborSignal(pos.above())) return true;
        return false;
    }
    public void pipeChanged() { nextSearch = 0; }

    /** Follows the penstock from the back of the case to the nearest intake. */
    private void search(ServerLevel server) {
        intake = null;
        pipes = 0;
        crest = worldPosition.getY();
        var start = worldPosition.relative(front().getOpposite(), reach());
        var from = new HashMap<BlockPos, BlockPos>();
        var queue = new ArrayDeque<BlockPos>();
        from.put(start, start);
        queue.add(start);
        while (!queue.isEmpty()) {
            var pos = queue.remove();
            if (!server.hasChunkAt(pos) || !(server.getBlockState(pos).getBlock() instanceof PenstockBlock)) continue;
            for (var side : Direction.values()) {
                var next = pos.relative(side);
                if (!server.hasChunkAt(next)) continue;
                var state = server.getBlockState(next);
                if (state.getBlock() instanceof WaterIntakeBlock && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == side) {
                    intake = next;
                    for (var step = pos; ; step = from.get(step)) {
                        pipes++;
                        crest = Math.max(crest, step.getY());
                        if (step.equals(start)) return;
                    }
                }
                if (state.getBlock() instanceof PenstockBlock && from.size() < MAX_PIPE && from.putIfAbsent(next, pos) == null) queue.add(next);
            }
        }
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (server.getGameTime() >= nextSearch) {
            search(server);
            nextSearch = server.getGameTime() + 40;
        }
        var before = condition;
        flow = power = spent = 0;
        signal = signal(server);
        condition = run(server);
        if (condition != Condition.RUNNING) remainder = 0;
        if (flow > 0) effects(server);
        speed = (float) (flow == 0 ? 0 : 4 + 18 * flow / HydroModel.usefulFlow(Math.max(head, HydroModel.MIN_HEAD)));
        if (pumping()) speed = -speed;
        if (before != condition || server.getGameTime() % SYNC == 0) {
            setChanged();
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private Condition run(ServerLevel server) {
        head = 0;
        if (intake == null || !server.hasChunkAt(intake) || !(server.getBlockEntity(intake) instanceof WaterIntakeBlockEntity source))
            return Condition.NO_PIPE;
        var lake = source.reservoir();
        if (lake.cells() == 0) return Condition.NO_LAKE;
        lake.connect(worldPosition.getY());
        head = Math.max(0, lake.surface() - worldPosition.getY());
        if (!(server.getBlockEntity(worldPosition.above()) instanceof HydroGeneratorBlockEntity generator)) return Condition.NO_GENERATOR;
        if (crest >= lake.getBlockPos().getY() + lake.depth()) return Condition.SIPHON;
        if (head < HydroModel.MIN_HEAD) return Condition.LOW_HEAD;
        var outlet = outlet();
        if (server.getBlockState(outlet).isFaceSturdy(server, outlet, front().getOpposite())) return Condition.TAILRACE;
        if (!automatic && gate == 0) return Condition.CLOSED;
        if (pumping()) return lift(server, lake, generator, outlet);
        // A full generator closes the gates. The lake keeps the water for later.
        if (generator.room() < HydroModel.RATED_POWER) return Condition.FULL;
        lake.join();
        double limit = HydroModel.usefulFlow(head);
        double wanted = automatic ? Math.min(limit, HydroModel.sustainable(lake.inflow(), lake.fill(), lake.turbines()))
                : limit * gate / HydroModel.GATE_STEPS;
        flow = lake.draw(wanted);
        if (flow < .01) return Condition.EMPTY;
        power = HydroModel.power(flow, head);
        remainder += power;
        int whole = (int) remainder;
        remainder -= whole;
        generator.deposit(whole);
        generator.spin(speed);
        return Condition.RUNNING;
    }

    /** The generator becomes a motor and the wheel returns the water of the lower bank to the lake. */
    private Condition lift(ServerLevel server, WaterIntakeBlockEntity lake, HydroGeneratorBlockEntity generator, BlockPos outlet) {
        if (!water(server, outlet) && !water(server, outlet.below())) return Condition.NO_WATER;
        if (lake.room() < 1) return Condition.LAKE_FULL;
        double climb = lake.lift(worldPosition.getY());
        double limit = HydroModel.usefulFlow(head) * (automatic ? 1 : gate / (double) HydroModel.GATE_STEPS);
        double wanted = Math.min(Math.min(limit, lake.room()), (generator.energy() - owed) / HydroModel.lift(1, climb));
        if (wanted < 1) return Condition.NO_POWER;
        double cost = HydroModel.lift(wanted, climb);
        int whole = (int) (owed + cost);
        if (!generator.spend(whole)) return Condition.NO_POWER;
        owed += cost - whole;
        spent = cost;
        flow = lake.raise(wanted, worldPosition.getY());
        generator.spin(speed);
        return Condition.PUMPING;
    }
    private static boolean water(ServerLevel server, BlockPos pos) {
        var fluid = server.getFluidState(pos);
        return fluid.isSource() && fluid.is(FluidTags.WATER);
    }

    private void effects(ServerLevel server) {
        long time = server.getGameTime() + worldPosition.asLong();
        var out = outlet();
        if (Math.floorMod(time, 3) == 0) server.sendParticles(ParticleTypes.SPLASH, out.getX() + .5 - .3 * front().getStepX(),
                out.getY() + .15, out.getZ() + .5 - .3 * front().getStepZ(), 2 + (int) (6 * flow / HydroModel.FULL_FLOW), .22, .05, .22, 0);
        if (Math.floorMod(time, 60) == 0) server.playSound(null, worldPosition, SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS, .5f, .7f);
    }

    /** Client only. The wheel follows the last speed reported by the server and coasts to a stop. */
    public void spin() {
        shown += (speed - shown) * .08f;
        turns = (turns + shown) % 360;
    }
    private float shown;
    public float angle(float partial) { return turns + shown * partial; }

    public void setGate(int value) {
        automatic = false;
        gate = Math.clamp(value, 0, HydroModel.GATE_STEPS);
        setChanged();
    }
    public void setAutomatic() {
        automatic = true;
        setChanged();
    }
    public void togglePump() {
        pump = !pump;
        setChanged();
    }
    /** A redstone signal pumps too, so a sensor can store the surplus and return to generating by itself. */
    public boolean pumping() { return pump || signal; }
    public double spent() { return spent; }
    public boolean automatic() { return automatic; }
    public int gate() { return gate; }
    public Condition condition() { return condition; }
    public double flow() { return flow; }
    public double head() { return head; }
    public double power() { return power; }
    public int pipes() { return pipes; }
    public WaterIntakeBlockEntity lake() {
        return level != null && intake != null && level.hasChunkAt(intake)
                && level.getBlockEntity(intake) instanceof WaterIntakeBlockEntity source ? source.reservoir() : null;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.hydro." + key, args);
    }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() {
        return switch (condition) {
            case RUNNING, PUMPING -> State.WORKING;
            case FULL, LAKE_FULL -> State.READY;
            case CLOSED -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public float statusProgress() { return (float) ((power + spent / HydroModel.PUMP_COST) / HydroModel.RATED_POWER); }
    @Override public Component statusDetail() {
        if (condition == Condition.PUMPING) return text("pumping", Math.round(spent), Math.round(flow), Math.round(10 * head) / 10d);
        return condition == Condition.RUNNING ? text("running", Math.round(power), Math.round(flow), Math.round(10 * head) / 10d)
                : text(condition.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("automatic", automatic);
        out.putInt("gate", gate);
        out.putDouble("remainder", remainder);
        out.putBoolean("pump", pump);
        out.putDouble("owed", owed);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        automatic = in.getBooleanOr("automatic", true);
        gate = Math.clamp(in.getIntOr("gate", HydroModel.GATE_STEPS), 0, HydroModel.GATE_STEPS);
        remainder = Math.clamp(in.getDoubleOr("remainder", 0), 0, 1);
        pump = in.getBooleanOr("pump", false);
        owed = Math.clamp(in.getDoubleOr("owed", 0), 0, 1);
        if (in.getIntOr("condition", -1) >= 0) {
            condition = Condition.values()[Math.min(in.getIntOr("condition", 0), Condition.values().length - 1)];
            speed = in.getFloatOr("speed", 0);
            flow = in.getDoubleOr("flow", 0);
            head = in.getDoubleOr("head", 0);
            power = in.getDoubleOr("power", 0);
            spent = in.getDoubleOr("spent", 0);
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = saveWithoutMetadata(registry);
        tag.putInt("condition", condition.ordinal());
        tag.putFloat("speed", speed);
        tag.putDouble("flow", flow);
        tag.putDouble("head", head);
        tag.putDouble("power", power);
        tag.putDouble("spent", spent);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
