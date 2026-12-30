package br.com.quantumindustries.energy;

import br.com.quantumindustries.block.entity.GridBatteryBlockEntity;
import br.com.quantumindustries.block.CopperCableBlock;
import br.com.quantumindustries.block.entity.CopperCableBlockEntity;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

/** Read-only, physically connected scope; never loads chunks or transfers FE. */
public final class ElectricalNetworkTelemetry {
    public static final int RADIUS=16, MAX_NODES=128, TOP=6;
    private ElectricalNetworkTelemetry(){}
    public record MapNode(BlockPos pos,int utilization,boolean endpoint) {}
    public record CableReading(BlockPos pos,int peak,int limit,int throughput,CableLossReading loss) {}
    public record Snapshot(boolean connected,boolean partial,int cables,int endpoints,
            long stored,long capacity,int injected,int delivered,int losses,
            int saturated,List<CableReading> busiest,List<MapNode> nodes) {
        public static final Snapshot EMPTY=new Snapshot(false,false,0,0,0,0,0,0,0,0,List.of(),List.of());
    }
    public static Snapshot scan(ServerLevel level,BlockPos origin,BlockPos anchor){
        if(!level.hasChunkAt(anchor)||!(level.getBlockEntity(anchor) instanceof CopperCableBlockEntity))return Snapshot.EMPTY;
        Set<BlockPos> cables=new LinkedHashSet<>(),endpoints=new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue=new ArrayDeque<>();
        cables.add(anchor.immutable());queue.add(anchor.immutable());
        boolean partial=false;
        long stored=0,capacity=0;
        int injected=0,delivered=0,losses=0,saturated=0;
        List<CableReading> readings=new ArrayList<>();
        List<MapNode> nodes=new ArrayList<>();
        long time=level.getGameTime();
        while(!queue.isEmpty()){
            BlockPos pos=queue.removeFirst();
            if(!(level.getBlockEntity(pos) instanceof CopperCableBlockEntity be))continue;
            var sample=be.completedTelemetry(time);
            injected+=sample.injected();delivered+=sample.delivered();losses+=sample.loss();
            int limit=be.capacity();
            if(limit>0&&sample.peakFlow()>=limit)saturated++;
            readings.add(new CableReading(pos,sample.peakFlow(),limit,sample.throughput(),
                    CableLossReading.completed(pos,time,sample)));
            nodes.add(new MapNode(pos,limit<=0?0:Math.clamp(100*sample.peakFlow()/limit,0,100),false));
            for(Direction side:Direction.values()){
                var own=ConfigurableConduit.modeAt(level,pos,side,br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY);
                if(!own.allowsInput()&&!own.allowsOutput())continue;
                BlockPos next=pos.relative(side);
                if(cables.contains(next)||endpoints.contains(next))continue;
                if(!level.hasChunkAt(next)){partial=true;continue;}
                boolean cable=level.getBlockState(next).getBlock() instanceof CopperCableBlock;
                var target=level.getBlockEntity(next);
                if(cable&&!(target instanceof CopperCableBlockEntity)){partial=true;continue;}
                var foreign=cable||target instanceof EnergyInspectable?null:ForeignEnergy.at(level,next,pos);
                if(!cable&&foreign==null&&(!(target instanceof EnergyInspectable)||!EnergyPorts.connects(level.getBlockState(next),side.getOpposite())))continue;
                var other=ConfigurableConduit.modeAt(level,next,side.getOpposite(),br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY);
                if(!(own.allowsInput()&&other.allowsOutput()||own.allowsOutput()&&other.allowsInput()))continue;
                if(next.distSqr(origin)>RADIUS*RADIUS||cables.size()+endpoints.size()>=MAX_NODES){partial=true;continue;}
                if(cable){
                    cables.add(next.immutable());queue.addLast(next.immutable());
                }else if(foreign!=null){
                    endpoints.add(next.immutable());
                    nodes.add(new MapNode(next.immutable(),0,true));
                    stored+=foreign.stored();capacity+=foreign.total();
                }else{
                    // Batteries that touch share one charge, so the whole bank counts even if one block meets the cable.
                    var bank=new ArrayDeque<BlockPos>();
                    endpoints.add(next.immutable());bank.add(next.immutable());
                    while(!bank.isEmpty()){
                        BlockPos member=bank.removeFirst();
                        nodes.add(new MapNode(member,0,true));
                        EnergyInspectable e=(EnergyInspectable)level.getBlockEntity(member);
                        stored+=Math.max(0,e.energy());capacity+=Math.max(0,e.capacity());
                        if(!(e instanceof GridBatteryBlockEntity))continue;
                        for(Direction way:Direction.values()){
                            BlockPos beside=member.relative(way);
                            if(endpoints.contains(beside)||!level.hasChunkAt(beside)
                                    ||!(level.getBlockEntity(beside) instanceof GridBatteryBlockEntity))continue;
                            if(beside.distSqr(origin)>RADIUS*RADIUS||cables.size()+endpoints.size()>=MAX_NODES){partial=true;continue;}
                            endpoints.add(beside);bank.add(beside);
                        }
                    }
                }
            }
        }
        readings.sort(Comparator.<CableReading>comparingDouble(r->r.limit()>0?(double)r.peak()/r.limit():0).reversed()
                .thenComparing(Comparator.comparingInt(CableReading::throughput).reversed())
                .thenComparingLong(r->r.pos().asLong()));
        return new Snapshot(true,partial,cables.size(),endpoints.size(),stored,capacity,injected,delivered,losses,
                saturated,List.copyOf(readings.subList(0,Math.min(TOP,readings.size()))),List.copyOf(nodes));
    }
}
