package br.com.quantumindustries.logistics;

import br.com.quantumindustries.production.ProductionPort;

import br.com.quantumindustries.block.IndustrialCircuitSwitchBlock;
import br.com.quantumindustries.block.BiofuelMachineBlock;
import br.com.quantumindustries.block.entity.*;
import br.com.quantumindustries.energy.EnergyPorts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class MachineFaces {
    public enum Medium { ENERGY, ITEMS }
    public interface Owner { MachineFaces faces(); }
    private final ConnectionModes energy=new ConnectionModes(),items=new ConnectionModes();
    public ConnectionMode mode(Medium medium,Direction face){return face==null?ConnectionMode.AUTO:modes(medium).get(face);}
    private ConnectionModes modes(Medium medium){return medium==Medium.ENERGY?energy:items;}
    /** A machine set down by a player opens only the sides that the player asks for. */
    public void close(){for(var side:Direction.values()){energy.set(side,ConnectionMode.NONE);items.set(side,ConnectionMode.NONE);}}
    public void save(ValueOutput out){energy.save(out,"qui_energy_faces");items.save(out,"qui_item_faces");}
    public void load(ValueInput in){energy.load(in,"qui_energy_faces");items.load(in,"qui_item_faces");}

    public void writeDisplay(net.minecraft.nbt.CompoundTag tag) {
        for (var medium : Medium.values()) {
            var list = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < 6; i++)
                list.add(net.minecraft.nbt.IntTag.valueOf(mode(medium, Direction.from3DDataValue(i)).ordinal()));
            tag.put(medium == Medium.ENERGY ? "qui_energy_faces" : "qui_item_faces", list);
        }
    }

    public static boolean sealed(BlockState state,Direction side){
        return side!=null && state.getBlock() instanceof PortedMachine machine && machine.sealed(state,side);
    }

    public static ConnectionMode physical(BlockEntity machine,Medium medium,Direction face){
        if (sealed(machine.getBlockState(), face)) return ConnectionMode.NONE;
        if (medium == Medium.ITEMS && machine instanceof ProductionPort port) return port.itemMode(face);
        if (machine instanceof BiofuelMachineBlockEntity) {
            return switch (BiofuelMachineBlock.port(machine.getBlockState(), face)) {
                case POWER_OUT -> medium == Medium.ENERGY ? ConnectionMode.PUSH : ConnectionMode.NONE;
                case SCRAPS_IN -> medium == Medium.ITEMS ? ConnectionMode.PULL : ConnectionMode.NONE;
                case RESIDUE_OUT -> medium == Medium.ITEMS ? ConnectionMode.PUSH : ConnectionMode.NONE;
                default -> ConnectionMode.NONE;
            };
        }
        if(medium==Medium.ITEMS)return (machine instanceof ElectromechanicalPressBlockEntity || machine instanceof WireDrawingBenchBlockEntity || machine instanceof ElectricSawmillBlockEntity || machine instanceof ElectricAlloySmelterBlockEntity || machine instanceof ElectricFurnaceBlockEntity || machine instanceof CombustionGeneratorBlockEntity || machine instanceof ThermalGeneratorBlockEntity)?ConnectionMode.AUTO:ConnectionMode.NONE;
        if(!EnergyPorts.connects(machine.getBlockState(),face))return ConnectionMode.NONE;
        return (machine instanceof ThermoelectricGeneratorBlockEntity || machine instanceof CombustionGeneratorBlockEntity || machine instanceof ThermalGeneratorBlockEntity)?ConnectionMode.PUSH:ConnectionMode.PULL;
    }
    public static ConnectionMode effective(BlockEntity machine,Medium medium,Direction face){
        if (medium == Medium.ITEMS && machine instanceof ProductionPort port) return port.itemMode(face);
        if (machine instanceof BiofuelMachineBlockEntity && face != null) return physical(machine, medium, face);
        if(!(machine instanceof Owner owner)||face==null)return ConnectionMode.AUTO;
        var physical=physical(machine,medium,face);
        var configured=owner.faces().mode(medium,face);
        if(physical==ConnectionMode.AUTO)return configured;
        if(physical==ConnectionMode.NONE || configured==ConnectionMode.NONE)return ConnectionMode.NONE;
        return configured==ConnectionMode.AUTO||configured==physical?physical:ConnectionMode.NONE;
    }
    /** Mode a face takes on the next click. A port with a fixed direction only opens and closes. */
    public static ConnectionMode next(BlockEntity machine, Medium medium, Direction face) {
        var physical = physical(machine, medium, face);
        var current = effective(machine, medium, face);
        if (physical == ConnectionMode.AUTO) return current.next();
        return current == ConnectionMode.NONE ? physical : ConnectionMode.NONE;
    }
    public static boolean compatible(BlockEntity adjacent,Medium medium){
        return medium==Medium.ITEMS?adjacent instanceof PneumaticTubeBlockEntity:
                adjacent instanceof CopperCableBlockEntity && !(adjacent.getBlockState().getBlock() instanceof IndustrialCircuitSwitchBlock);
    }
    /** Explicit desired mode, safe to replay. Packet buttons on this menu occupy 0..95. */
    public static int button(Medium medium,Direction face,ConnectionMode mode,boolean sync){
        return ((medium.ordinal()*6+face.get3DDataValue())*4+mode.ordinal())*2+(sync?1:0);
    }
    public static boolean apply(AbstractContainerMenu menu,ServerPlayer player,BlockPos pos,int id){
        if(id<0||id>=96||player.containerMenu!=menu||!menu.stillValid(player)||!player.isAlive())return false;
        var level=player.level();
        if(!level.hasChunkAt(pos)||!player.mayBuild()||!level.mayInteract(player,pos)||player.distanceToSqr(pos.getCenter())>64)return false;
        var machine=level.getBlockEntity(pos);
        if(!(machine instanceof Owner owner))return false;
        var medium=Medium.values()[id/48];
        var side=Direction.from3DDataValue(id/8%6);
        var desired=ConnectionMode.values()[id/2%4];
        var fixed=physical(machine,medium,side);
        if(fixed==ConnectionMode.NONE || fixed!=ConnectionMode.AUTO && desired!=fixed && desired!=ConnectionMode.NONE)return false;
        owner.faces().modes(medium).set(side,desired);
        changed(level,machine);
        var neighbor=pos.relative(side);
        if((id&1)!=0 && level.hasChunkAt(neighbor) && level.mayInteract(player,neighbor)
                && player.distanceToSqr(neighbor.getCenter())<=64 && compatible(level.getBlockEntity(neighbor),medium)){
            var adjacent=(ConfigurableConduit)level.getBlockEntity(neighbor);
            var opposite=side.getOpposite();
            var mode=switch(desired){case PULL->ConnectionMode.PUSH;case PUSH->ConnectionMode.PULL;default->desired;};
            // A non-automatic face is an explicit manual override.
            if(adjacent.connectionModes().sync(opposite,mode)){
                adjacent.connectionChanged();
            }
        }
        level.updateNeighborsAt(pos,machine.getBlockState().getBlock());
        return true;
    }

    /** After the machine turns, its sealed side points another way. */
    public static void turned(net.minecraft.server.level.ServerLevel level,BlockPos pos){
        if(!(level.getBlockEntity(pos) instanceof Owner owner)||!hidesPorts(level.getBlockState(pos)))return;
        changed(level,(BlockEntity)owner);
        level.updateNeighborsAt(pos,level.getBlockState(pos).getBlock());
    }

    private static void changed(net.minecraft.server.level.ServerLevel level,BlockEntity machine){
        br.com.quantumindustries.energy.CableNetwork.invalidate(level);
        machine.setChanged();
        level.invalidateCapabilities(machine.getBlockPos());
        show(level,machine);
        level.sendBlockUpdated(machine.getBlockPos(),machine.getBlockState(),machine.getBlockState(),Block.UPDATE_ALL);
    }

    /** Whether the block draws a port only on its open sides. */
    public static boolean hidesPorts(BlockState state){return state.getBlock() instanceof PortedMachine;}

    public static boolean open(BlockEntity machine,Direction side){
        for(var medium:Medium.values())if(effective(machine,medium,side)!=ConnectionMode.NONE)return true;
        return false;
    }

    /** Copies the open sides to the block state, which only draws them. The saved modes stay in charge. */
    public static void show(net.minecraft.server.level.ServerLevel level,BlockEntity machine){
        var state=machine.getBlockState();
        if(!hidesPorts(state))return;
        for(var side:Direction.values())state=state.setValue(PortedMachine.PORTS.get(side),open(machine,side));
        if(state!=machine.getBlockState())level.setBlock(machine.getBlockPos(),state,Block.UPDATE_CLIENTS);
    }

    /** One click of the wrench. Power and items open together, and the click then chooses the way of the items. */
    public static ConnectionMode turn(net.minecraft.server.level.ServerLevel level,BlockEntity machine,Direction side){
        var faces=((Owner)machine).faces();
        var mode=open(machine,side)&&faces.items.get(side)==ConnectionMode.NONE?ConnectionMode.NONE:faces.items.get(side).next();
        faces.items.set(side,mode);
        faces.energy.set(side,mode==ConnectionMode.NONE?ConnectionMode.NONE:ConnectionMode.AUTO);
        changed(level,machine);
        level.updateNeighborsAt(machine.getBlockPos(),machine.getBlockState().getBlock());
        return mode;
    }
}
