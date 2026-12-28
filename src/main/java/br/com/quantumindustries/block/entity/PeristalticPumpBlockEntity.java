package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.PeristalticPumpBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.fluid.PumpSuction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Fixed rear inlet and top discharge; one transfer of up to 50 mB per operation. */
public final class PeristalticPumpBlockEntity extends BlockEntity implements EnergyInspectable, MachineStatusInspectable {
    private static final int CAPACITY=240,FE_PER_TICK=1,MAX_RATE=50;
    public static final int MAX_RECEIVE = 32;
    private final SimpleEnergyHandler battery=new SimpleEnergyHandler(CAPACITY, MAX_RECEIVE, FE_PER_TICK);
    private static final int INLET_CAPACITY = 1000;
    private static final int PRIME_TICKS = 40;
    private final FluidStacksResourceHandler inletBuffer = new FluidStacksResourceHandler(1, INLET_CAPACITY) {
        @Override
        protected void onContentsChanged(int slot, net.neoforged.neoforge.fluids.FluidStack stack) {
            changed();
        }
    };
    // The rotor follows liquid that actually left the pump. No recipe timing or cost depends on it.
    private static final int MB_PER_TURN = 16 * MAX_RATE;
    private int rotorMb, strokeMb;
    private long lastStroke;
    private boolean handStroke;
    private long lastManual=-10;
    private int lastFlow;
    private BlockPos drainedSource;
    private long primeUntil;
    private boolean lostPrime;
    public enum Status { IDLE, RUNNING, AIR, PRIMING, HEAT, BYPASS, INCOMPLETE, MIXED, BLOCKED }
    private Status status = Status.IDLE;
    public Status status() { return status; }
    public int lastFlow() { return lastFlow; }
    private final TransferBudget transferBudget = new TransferBudget(MAX_RECEIVE);
    private final MachineEnergyPort energyPort =
        new MachineEnergyPort(this, battery, () -> true, () -> false, transferBudget, this::changed);

    public net.neoforged.neoforge.transfer.energy.EnergyHandler energyPort() { return energyPort; }

    public PeristalticPumpBlockEntity(BlockPos pos,BlockState state){super(ModBlocks.PERISTALTIC_PUMP_ENTITY.get(),pos,state);}
    @Override public int energy(){return (int)battery.getAmountAsLong();}
    @Override public int capacity(){return CAPACITY;}
    @Override public boolean acceptsBatteryDischarge() { return true; }
    @Override public Component inspectTitle(){return Component.translatable("block.quantumindustries.peristaltic_pump");}
    @Override public Component inspectDetail() {
        return Component.translatable("message.quantumindustries.pump.status", lastFlow, energy())
                .append(" | ").append(Component.translatable(statusKey()));
    }

    @Override public Component statusTitle() { return inspectTitle(); }
    @Override public Component statusDetail() {
        return status == Status.RUNNING ? Component.translatable("message.quantumindustries.pump.transferred", lastFlow)
                : Component.translatable(statusKey());
    }
    @Override public State statusState() {
        return switch (status) {
            case RUNNING -> State.WORKING;
            case PRIMING, IDLE -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public float statusProgress() { return lastFlow / (float) MAX_RATE; }

    public float rollerTurns(float partial) {
        float mb = rotorMb;
        if (level != null && strokeMb != 0) {
            float elapsed = Math.max(0, level.getGameTime() - lastStroke + partial);
            if (handStroke) {
                float t = Math.clamp(elapsed / 8f, 0, 1);
                mb -= strokeMb * (1 - t * t * (3 - 2 * t));
            } else if (status == Status.RUNNING) {
                mb += strokeMb * Math.min(elapsed, 4f);
            }
        }
        return -mb / MB_PER_TURN;
    }

    private String statusKey() {
        return "message.quantumindustries.pump." + status.name().toLowerCase(java.util.Locale.ROOT);
    }
    @Override public int receiveEnergy(int amount) {
        return energyPort.receiveNow(amount);
    }
    private boolean isInlet(Direction side) {
        return side == Direction.DOWN || side == getBlockState()
                .getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
    }

    public ResourceHandler<FluidResource> fluidInlet(Direction side) {
        if (!isInlet(side)) return null;
        return new ResourceHandler<>() {
            @Override public int size() { return inletBuffer.size(); }
            @Override public FluidResource getResource(int slot) { return inletBuffer.getResource(slot); }
            @Override public long getAmountAsLong(int slot) { return inletBuffer.getAmountAsLong(slot); }
            @Override public long getCapacityAsLong(int slot, FluidResource fluid) {
                return inletBuffer.getCapacityAsLong(slot, fluid);
            }
            @Override public boolean isValid(int slot, FluidResource fluid) {
                return isInlet(side) && !FluidTransfer.isLava(fluid) && inletBuffer.isValid(slot, fluid);
            }
            @Override public int insert(int slot, FluidResource fluid, int amount, TransactionContext transaction) {
                return level instanceof ServerLevel && !isRemoved() && isValid(slot, fluid)
                        ? inletBuffer.insert(slot, fluid, amount, transaction) : 0;
            }
            @Override public int extract(int slot, FluidResource fluid, int amount, TransactionContext transaction) {
                return 0;
            }
        };
    }

    /** World suction is independent of gravity in the passive pipe tanks. */
    public boolean pump(boolean powered) {
        if (!(level instanceof ServerLevel server) || powered && energy() < FE_PER_TICK) return false;
        long time = server.getGameTime();
        if (!powered && time - lastManual < 10) return false;
        Direction front = getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        // Pumps of older worlds have no motor in front and still push that way while nothing takes liquid on top.
        Direction output = getBlockState().getValue(PeristalticPumpBlock.FORMED) || FluidTransfer.handler(server, worldPosition.above(), Direction.DOWN) != null ? Direction.UP : front;
        BlockPos outlet = worldPosition.relative(output);
        BlockPos inlet = worldPosition.relative(front.getOpposite());
        if (inletBuffer.getAmountAsInt(0) == 0) drainedSource = null;
        boolean inletLoaded = server.hasChunkAt(inlet);
        boolean outletLoaded = server.hasChunkAt(outlet);
        BlockEntity inletEntity = inletLoaded ? server.getBlockEntity(inlet) : null;
        boolean rearPipeConnected = inletEntity instanceof FluidPipeBlockEntity first
                && first.connectionMode(front).allowsOutput();
        var line = inletLoaded && (rearPipeConnected || !(inletEntity instanceof FluidPipeBlockEntity))
                ? PumpSuction.inspect(server, inlet, front, outlet, drainedSource)
                : new PumpSuction.Line(null, false, PumpSuction.Fault.NONE, null);
        if (line.fault() != PumpSuction.Fault.NONE) {
            if (line.fault() == PumpSuction.Fault.AIR || line.fault() == PumpSuction.Fault.BYPASS) {
                lostPrime = true;
                primeUntil = 0;
                var leak = line.faultPosition();
                if (time % 8 == 0) server.sendParticles(ParticleTypes.CLOUD, leak.getX() + .5,
                        leak.getY() + .5, leak.getZ() + .5, 2, .1, .1, .1, .01);
            }
            return report(Status.valueOf(line.fault().name()), 0);
        }
        var target = outletLoaded ? FluidTransfer.handler(server, outlet, output.getOpposite()) : null;
        if (target == null) return report(Status.BLOCKED, 0);

        FluidResource stored = inletBuffer.getResource(0);
        boolean lava = FluidTransfer.isLava(stored)
                || line.source() != null && FluidTransfer.isLava(line.source().fluid());
        if (lava && (!line.refractory()
                || !(server.getBlockEntity(outlet) instanceof FluidPipeBlockEntity pipe) || !pipe.refractory())) {
            return report(Status.HEAT, 0);
        }
        if (lostPrime) {
            if (primeUntil == 0) primeUntil = time + PRIME_TICKS;
            if (time < primeUntil) return report(Status.PRIMING, 0);
            lostPrime = false;
            primeUntil = 0;
        }

        int moved = FluidTransfer.move(inletBuffer, target, MAX_RATE);
        if (moved == 0 && line.source() != null && inletBuffer.getAmountAsInt(0) == 0
                && server.hasChunkAt(line.source().position())) {
            var source = line.source();
            if (source.renewable(server)) {
                moved = FluidTransfer.drawRenewableWater(server, source.position(), target, MAX_RATE);
            } else if (captureSource(server, source, target)) {
                moved = FluidTransfer.move(inletBuffer, target, MAX_RATE);
            }
            if (moved > 0) {
                for (var segment : line.path()) {
                    if (server.hasChunkAt(segment.position())
                            && server.getBlockEntity(segment.position()) instanceof FluidPipeBlockEntity pipe) {
                        pipe.showTransfer(source.fluid(), moved, segment.inlet(), segment.outlet());
                    }
                }
            }
        }
        if (moved == 0 && line.source() == null && inletLoaded && !(inletEntity instanceof PeristalticPumpBlockEntity)) {
            var source = FluidTransfer.handler(server, inlet, front);
            moved = transferFrom(server, inlet, front, source, target);
        }
        if (moved == 0) {
            BlockPos bottomPos = worldPosition.below();
            if (server.hasChunkAt(bottomPos)) {
                var bottomSource = !(server.getBlockEntity(bottomPos) instanceof PeristalticPumpBlockEntity)
                        ? FluidTransfer.handler(server, bottomPos, Direction.UP) : null;
                moved = bottomSource == null
                        ? FluidTransfer.drawRenewableWater(server, bottomPos, target, MAX_RATE)
                        : transferFrom(server, bottomPos, Direction.UP, bottomSource, target);
            }
        }
        if (moved == 0) {
            if (!rearPipeConnected && inletEntity instanceof FluidPipeBlockEntity) {
                return report(Status.INCOMPLETE, 0);
            }
            return report(Status.BLOCKED, 0);
        }

        if (powered) {
            try (var tx = Transaction.openRoot()) {
                battery.extract(FE_PER_TICK, tx);
                tx.commit();
            }
        } else lastManual = time;
        if (outletLoaded && server.getBlockEntity(outlet) instanceof FluidPipeBlockEntity pipe) {
            pipe.showTransfer(pipe.tank().getResource(0), moved, output.getOpposite(), null);
            pipe.pressurize(20, MAX_RATE, output.getOpposite());
        }
        rotorMb = (rotorMb + moved) % MB_PER_TURN;
        strokeMb = moved;
        lastStroke = time;
        handStroke = !powered;
        setChanged();
        if (status == Status.RUNNING && lastFlow == moved && (!powered || time % 4 == 0)) changed();
        return report(Status.RUNNING, moved);
    }

    private int transferFrom(ServerLevel server, BlockPos position, Direction towardsPump,
            ResourceHandler<FluidResource> source, ResourceHandler<FluidResource> target) {
        if (!server.hasChunkAt(position)) return 0;
        var pipe = server.getBlockEntity(position) instanceof FluidPipeBlockEntity entity ? entity : null;
        var fluid = pipe == null ? FluidResource.EMPTY : pipe.tank().getResource(0);
        int moved = FluidTransfer.move(new HeatSafeSource(source), target, MAX_RATE);
        if (pipe != null) pipe.showTransfer(fluid, moved, null, towardsPump);
        return moved;
    }

    private boolean captureSource(ServerLevel server, PumpSuction.Source source, ResourceHandler<FluidResource> target) {
        if (!server.hasChunkAt(source.position())) return false;
        // Simulate acceptance before consuming a finite world source, then store the
        // full bucket so subsequent ticks can discharge it at the normal rate.
        try (var tx = Transaction.openRoot()) {
            if (target.insert(source.fluid(), MAX_RATE, tx) == 0) return false;
        }
        try (var tx = Transaction.openRoot()) {
            if (inletBuffer.insert(source.fluid(), INLET_CAPACITY, tx) != INLET_CAPACITY) return false;
            if (!server.setBlock(source.position(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) return false;
            drainedSource = source.position();
            tx.commit();
            return true;
        }
    }

    private boolean report(Status next, int flow) {
        if (status != next || lastFlow != flow) {
            status = next;
            lastFlow = flow;
            changed();
        }
        return flow > 0;
    }

    private record HeatSafeSource(ResourceHandler<FluidResource> source) implements ResourceHandler<FluidResource> {
        @Override public int size() { return source == null ? 0 : source.size(); }
        @Override public FluidResource getResource(int slot) { return source.getResource(slot); }
        @Override public long getAmountAsLong(int slot) { return source.getAmountAsLong(slot); }
        @Override public long getCapacityAsLong(int slot, FluidResource fluid) { return 0; }
        @Override public boolean isValid(int slot, FluidResource fluid) { return false; }
        @Override public int insert(int slot, FluidResource fluid, int amount, TransactionContext tx) { return 0; }
        @Override public int extract(int slot, FluidResource fluid, int amount, TransactionContext tx) {
            return FluidTransfer.isLava(fluid) ? 0 : source.extract(slot, fluid, amount, tx);
        }
    }

    public void tick() {
        if (!(level instanceof ServerLevel)) return;
        if (energy() >= FE_PER_TICK) pump(true);
        else if (status != Status.IDLE) report(Status.IDLE, 0);
    }
    private void changed(){setChanged();if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);out.putInt("stored_fe",energy());out.putLong("last_manual",lastManual);
        inletBuffer.serialize(out.child("pump_inlet"));
        if (drainedSource != null) out.store("drained_source", BlockPos.CODEC, drainedSource);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);battery.set(Math.clamp(in.getIntOr("stored_fe",0),0,CAPACITY));
        lastManual=in.getLongOr("last_manual",-10);
        in.child("pump_inlet").ifPresent(inletBuffer::deserialize);
        drainedSource = in.read("drained_source", BlockPos.CODEC).orElse(null);
        rotorMb = Math.floorMod(in.getIntOr("visual_rotor", 0), MB_PER_TURN);
        strokeMb = Math.clamp(in.getIntOr("visual_stroke", 0), 0, MAX_RATE);
        lastStroke = in.getLongOr("visual_time", 0);
        handStroke = in.getBooleanOr("visual_manual", false);
        lastFlow = Math.clamp(in.getIntOr("visual_flow", 0), 0, MAX_RATE);
        status = Status.values()[Math.clamp(in.getIntOr("visual_status", 0), 0, Status.values().length - 1)];
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider reg){
        CompoundTag tag = saveCustomOnly(reg);
        tag.putInt("visual_rotor", rotorMb);
        tag.putInt("visual_stroke", strokeMb);
        tag.putLong("visual_time", lastStroke);
        tag.putBoolean("visual_manual", handStroke);
        tag.putInt("visual_flow", lastFlow);
        tag.putInt("visual_status", status.ordinal());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
