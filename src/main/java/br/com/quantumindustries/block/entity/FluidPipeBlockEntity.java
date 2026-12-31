package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidInspectable;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.fluid.SidedPipeHandler;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionModes;
import br.com.quantumindustries.logistics.ConnectionMode;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/** 250 mB segment; passive lines only flow level/down, pressure propagates uphill. */
public final class FluidPipeBlockEntity extends BlockEntity implements FluidInspectable, ConfigurableConduit {
    /** The base rate, and the most that a pressurized line carries when its pump delivers more. */
    public static final int CAPACITY=250, MAX_RATE=50, PRESSURE_RATE=200;
    private final FluidStacksResourceHandler tank=new FluidStacksResourceHandler(1,CAPACITY) {
        @Override public boolean isValid(int slot, FluidResource fluid) {
            return (refractory() || !FluidTransfer.isLava(fluid)) && super.isValid(slot, fluid);
        }
        @Override public int insert(int slot, FluidResource fluid, int amount, TransactionContext transaction) {
            return isValid(slot, fluid) ? super.insert(slot, fluid, amount, transaction) : 0;
        }
        @Override protected void onContentsChanged(int slot,net.neoforged.neoforge.fluids.FluidStack stack) {
            FluidPipeBlockEntity.this.changed();
        }
    };
    private int pressureTicks, lastFlow, pressureRate = MAX_RATE;
    private long lastFlowTime=-1;
    private VisualFlow visualFlow;
    private long visualFlowTime;
    private final ConnectionModes connections = new ConnectionModes();
    public FluidPipeBlockEntity(BlockPos pos,BlockState state){super(ModBlocks.FLUID_PIPE_ENTITY.get(),pos,state);}
    private Direction flowDirection;
    /** The liquid does not turn back to where the pressure comes from, or long lines would only slosh. */
    private Direction pressureSide;
    public Direction flowDirection() { return lastFlow > 0 ? flowDirection : null; }
    public record VisualFlow(FluidResource fluid, int amount, Optional<Direction> inlet, Optional<Direction> outlet) {
        private static final Codec<VisualFlow> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                FluidResource.CODEC.fieldOf("fluid").forGetter(VisualFlow::fluid),
                Codec.intRange(1, PRESSURE_RATE).fieldOf("amount").forGetter(VisualFlow::amount),
                Direction.CODEC.optionalFieldOf("inlet").forGetter(VisualFlow::inlet),
                Direction.CODEC.optionalFieldOf("outlet").forGetter(VisualFlow::outlet)
        ).apply(instance, VisualFlow::new));
    }

    public VisualFlow visualFlow() { return visualFlow; }

    /** Publish a committed transfer for the sight glass, independently of the tank contents. */
    public void showTransfer(FluidResource fluid, int amount, Direction inlet, Direction outlet) {
        if (!(level instanceof ServerLevel) || amount <= 0 || fluid.isEmpty()
                || !((FluidPipeBlock) getBlockState().getBlock()).hasWindow()) return;
        visualFlowTime = level.getGameTime();
        var sample = new VisualFlow(fluid, amount, Optional.ofNullable(inlet), Optional.ofNullable(outlet));
        if (!sample.equals(visualFlow)) {
            visualFlow = sample;
            syncVisuals();
        }
    }
    public Component fluidContents() {
        var resource = tank.getResource(0);
        return resource.isEmpty() ? Component.translatable("gui.quantumindustries.gas.empty")
                : Component.translatable(resource.getFluid().getFluidType().getDescriptionId());
    }
    public FluidStacksResourceHandler tank(){return tank;}
    public boolean refractory() { return ((FluidPipeBlock) getBlockState().getBlock()).refractory(); }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            BlockState connected = FluidPipeBlock.computeState(server, worldPosition, state);
            if (connected != state) server.setBlock(worldPosition, connected, Block.UPDATE_ALL);
        }
    }
    @Override public ConnectionModes connectionModes() { return connections; }
    @Override public void connectionChanged() {
        changed();
        if (level instanceof ServerLevel server) {
            BlockState state = FluidPipeBlock.computeState(server, worldPosition, getBlockState());
            server.setBlock(worldPosition, state, Block.UPDATE_ALL);
            server.updateNeighborsAt(worldPosition, state.getBlock());
        }
    }
    public net.neoforged.neoforge.transfer.ResourceHandler<FluidResource> sidedTank(Direction side) {
        return side == null ? tank : new SidedPipeHandler(tank, connections, side);
    }
    /** The line keeps the best rate it received until it loses pressure. The side is where the pressure comes from. */
    public void pressurize(int ticks, int rate, Direction side) {
        pressureTicks = Math.max(pressureTicks, ticks);
        pressureRate = Math.clamp(rate, pressureRate, PRESSURE_RATE);
        pressureSide = side;
        changed();
    }
    @Override public int storedFluid(){return tank.getAmountAsInt(0);}
    @Override public int fluidCapacity(){return CAPACITY;}
    @Override public Component fluidTitle(){
        return getBlockState().getBlock().getName();
    }
    @Override public Component fluidDetail(){return Component.translatable("message.quantumindustries.fluid.line",lastFlow,pressureTicks);}
    public void tick(){
        if(!(level instanceof ServerLevel server))return;
        if (pressureTicks > 0 && --pressureTicks == 0) {
            pressureRate = MAX_RATE;
            pressureSide = null;
            changed();
        }
        Direction pulledFrom = pullFromNeighbor(server);
        if (storedFluid() > 0) pushToNeighbor(server, pulledFrom);
        long time = server.getGameTime();
        if (time - lastFlowTime > 2 && lastFlow != 0) {
            lastFlow = 0;
            syncVisuals();
        }
        if (visualFlow != null && time - visualFlowTime > 2) {
            visualFlow = null;
            syncVisuals();
        }
    }
    private void pushToNeighbor(ServerLevel server, Direction pulledFrom) {
        for(Direction dir: new Direction[]{Direction.DOWN,Direction.NORTH,Direction.SOUTH,Direction.EAST,Direction.WEST,Direction.UP}){
            if (!connectionMode(dir).allowsOutput() || dir == pressureSide || dir == pulledFrom) continue;
            if(dir==Direction.UP&&pressureTicks<=0)continue;
            BlockPos next=worldPosition.relative(dir);
            if(!server.hasChunkAt(next))continue;
            var neighbor=server.getBlockEntity(next);
            if(neighbor instanceof FluidPipeBlockEntity other && connectionMode(dir) == ConnectionMode.AUTO
                    && storedFluid()<=other.storedFluid()+15)continue;
            var target=FluidTransfer.handler(server,next,dir.getOpposite());
            var fluid = tank.getResource(0);
            int moved=FluidTransfer.move(tank,target,pressureRate);
            if(moved<=0)continue;
            lastFlow=moved;lastFlowTime=server.getGameTime();flowDirection=dir;
            Direction entry = visualFlow != null && visualFlow.fluid().equals(fluid)
                    && server.getGameTime() - visualFlowTime <= 2 ? visualFlow.inlet().orElse(null) : null;
            showTransfer(fluid, moved, entry == dir ? null : entry, dir);
            if (neighbor instanceof FluidPipeBlockEntity pipe) {
                pipe.showTransfer(fluid, moved, dir.getOpposite(), null);
                if (pressureTicks > 0) pipe.pressurize(20, pressureRate, dir.getOpposite());
            }
            syncVisuals();
            return;
        }
    }
    private Direction pullFromNeighbor(ServerLevel server) {
        if (storedFluid() >= CAPACITY) return null;
        for (Direction side : Direction.values()) {
            ConnectionMode mode = connectionMode(side);
            if (side == Direction.DOWN && pressureTicks <= 0) continue;
            BlockPos sourcePos = worldPosition.relative(side);
            if (!server.hasChunkAt(sourcePos) || server.getBlockEntity(sourcePos) instanceof FluidPipeBlockEntity) continue;
            boolean isTank = server.getBlockEntity(sourcePos) instanceof FluidTankBlockEntity;
            if (mode != ConnectionMode.PULL && !(mode == ConnectionMode.AUTO && isTank)) continue;
            var source = FluidTransfer.handler(server, sourcePos, side.getOpposite());
            int moved = FluidTransfer.move(source, tank, MAX_RATE);
            if (moved <= 0) continue;
            lastFlow = moved;
            flowDirection = side.getOpposite();
            lastFlowTime = server.getGameTime();
            showTransfer(tank.getResource(0), moved, side, null);
            syncVisuals();
            return side;
        }
        return null;
    }
    private void changed(){setChanged();syncVisuals();}
    private void syncVisuals(){if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
    @Override protected void saveAdditional(ValueOutput out){
        super.saveAdditional(out);tank.serialize(out);out.putInt("pressure_ticks",pressureTicks);out.putInt("pressure_rate",pressureRate);
        connections.save(out);
    }
    @Override protected void loadAdditional(ValueInput in){
        super.loadAdditional(in);tank.deserialize(in);
        connections.load(in);
        pressureTicks=Math.clamp(in.getIntOr("pressure_ticks",0),0,20);
        pressureRate = Math.clamp(in.getIntOr("pressure_rate", MAX_RATE), MAX_RATE, PRESSURE_RATE);
        lastFlow=Math.clamp(in.getIntOr("visual_flow",0),0,PRESSURE_RATE);
        int face=in.getIntOr("flow_direction",-1);
        flowDirection=face<0?null:Direction.from3DDataValue(face);
        visualFlow = in.read("transfer_visual", VisualFlow.CODEC).orElse(null);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider regs){
        CompoundTag tag=saveCustomOnly(regs);
        tag.putInt("visual_flow",lastFlow);
        if (flowDirection!=null) tag.putInt("flow_direction",flowDirection.get3DDataValue());
        if (visualFlow != null) tag.store("transfer_visual", VisualFlow.CODEC,
                regs.createSerializationContext(NbtOps.INSTANCE), visualFlow);
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
}
