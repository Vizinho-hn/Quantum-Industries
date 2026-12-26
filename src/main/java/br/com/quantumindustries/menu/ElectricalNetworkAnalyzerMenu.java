package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.ElectricalNetworkAnalyzerBlock;
import br.com.quantumindustries.block.entity.ElectricalNetworkAnalyzerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.energy.CableLossReading;
import br.com.quantumindustries.energy.ElectricalNetworkTelemetry;
import br.com.quantumindustries.inspection.CableLossPayload;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

/** Read-only telemetry; flows are split into two 16-bit data slots. */
public final class ElectricalNetworkAnalyzerMenu extends AbstractContainerMenu {
    public static final int HISTORY=ElectricalNetworkAnalyzerBlockEntity.HISTORY;
    public static final int TOP=ElectricalNetworkTelemetry.TOP;
    private static final int HEADER=19, TOP_FIELDS=6, HIST_BASE=HEADER+TOP*TOP_FIELDS,
            MAP_BASE=HIST_BASE+3*HISTORY*2, SIZE=MAP_BASE+ElectricalNetworkTelemetry.MAX_NODES*2;
    private final ContainerLevelAccess access;
    private final BlockPos pos;
    private final ElectricalNetworkAnalyzerBlockEntity analyzer;
    private final ContainerData data;
    private final Player viewer;
    private ElectricalNetworkTelemetry.Snapshot lastSent;
    private List<CableLossReading> cableLosses = List.of();
    public ElectricalNetworkAnalyzerMenu(int id,Inventory inv,BlockPos pos){
        super(ModMenuTypes.ELECTRICAL_NETWORK_ANALYZER_MENU.get(),id);
        this.pos=pos.immutable();
        viewer=inv.player;
        access=ContainerLevelAccess.create(inv.player.level(),pos);
        var entity=inv.player.level().getBlockEntity(pos);
        analyzer=entity instanceof ElectricalNetworkAnalyzerBlockEntity a&&!inv.player.level().isClientSide()?a:null;
        data=analyzer==null?new SimpleContainerData(SIZE):new ContainerData(){
            @Override public int get(int index){return serverValue(index);}
            @Override public void set(int index,int value){}
            @Override public int getCount(){return SIZE;}
        };
        addDataSlots(data);
    }
    @Override public void broadcastChanges(){
        super.broadcastChanges();
        if (!(viewer instanceof ServerPlayer player)) return;
        syncCableLoss(player, packet -> PacketDistributor.sendToPlayer(player, packet),
                NetworkRegistry.hasChannel(player.connection, CableLossPayload.TYPE.id()));
    }

    public boolean syncCableLoss(ServerPlayer player, Consumer<CableLossPayload> sender, boolean hasChannel){
        if (player.containerMenu != this || !stillValid(player) || !hasChannel) return false;
        var snapshot = analyzer.snapshot();
        if (snapshot == lastSent) return false;
        var readings = snapshot.busiest().stream().map(ElectricalNetworkTelemetry.CableReading::loss)
                .filter(Objects::nonNull).toList();
        sender.accept(new CableLossPayload(player.level().dimension().identifier(), containerId, readings));
        lastSent = snapshot;
        return true;
    }

    public void acceptCableLoss(CableLossPayload payload){
        if (analyzer == null && payload.menuId() == containerId) cableLosses = payload.readings();
    }

    public CableLossReading cableLoss(int row){
        BlockPos target = pos.offset(top(row,0), top(row,1), top(row,2));
        for (var reading : cableLosses) {
            if (reading.pos().equals(target)) return reading;
        }
        return null;
    }

    private int wideHeader(int index){
        var s=analyzer.snapshot();
        return switch(index){
            case 6->s.injected();
            case 7->s.delivered();
            case 8->s.losses();
            default->0;
        };
    }
    private int serverValue(int i){
        var s=analyzer.snapshot();
        // A bank of high-voltage batteries passes two billion FE, so the reserve is a long in two ints.
        if(i==4||i==14)return (int)(s.stored()>>>(i==4?0:32));
        if(i==5||i==15)return (int)(s.capacity()>>>(i==5?0:32));
        if(i>=6&&i<=8)return (short)wideHeader(i);
        if(i>=14&&i<HEADER)return (short)(wideHeader(i-10)>>>16);
        if(i<HEADER)return switch(i){
            case 0->s.connected()?1:0;case 1->s.partial()?1:0;
            case 2->s.cables();case 3->s.endpoints();case 9->s.saturated();
            case 10->analyzer.count();case 11->analyzer.cursor();
            case 12->s.busiest().size();case 13->s.nodes().size();default->0;
        };
        if(i<HIST_BASE){
            int n=(i-HEADER)/TOP_FIELDS,f=(i-HEADER)%TOP_FIELDS;
            if(n>=s.busiest().size())return 0;
            var c=s.busiest().get(n);
            return switch(f){
                case 0->c.pos().getX()-pos.getX();case 1->c.pos().getY()-pos.getY();case 2->c.pos().getZ()-pos.getZ();
                case 3->c.peak();case 4->c.limit();case 5->c.throughput();default->0;
            };
        }
        if(i<MAP_BASE){
            int n=(i-HIST_BASE)/2;
            int value=analyzer.history(n/HISTORY,n%HISTORY);
            return (short)((i-HIST_BASE)%2==0?value:value>>>16);
        }
        int n=(i-MAP_BASE)/2;
        if(n>=s.nodes().size())return 0;
        var node=s.nodes().get(n);
        if((i-MAP_BASE)%2==0)return (node.pos().getX()-pos.getX()+16)*64+node.pos().getZ()-pos.getZ()+16;
        return node.endpoint()?101:node.utilization();
    }
    private int wide(int lo,int hi){return (data.get(lo)&0xffff)|((data.get(hi)&0xffff)<<16);}
    public int value(int i){return i>=6&&i<=8?wide(i,i+10):data.get(i);}
    public long stored(){return reserve(4);}
    public long capacity(){return reserve(5);}
    private long reserve(int i){return (long)data.get(i+10)<<32|data.get(i)&0xffffffffL;}
    public int count(){return Math.clamp(value(10),0,HISTORY);}
    public int history(int channel,int index){
        int physical=Math.floorMod(value(11)-count()+index,HISTORY);
        int offset=HIST_BASE+2*(channel*HISTORY+physical);
        return wide(offset,offset+1);
    }
    public int top(int row,int field){return data.get(HEADER+row*TOP_FIELDS+field);}
    public int mapPosition(int row){return data.get(MAP_BASE+2*row);}
    public int mapStyle(int row){return data.get(MAP_BASE+2*row+1);}
    @Override public boolean stillValid(Player p){
        if(p.level().isClientSide())return true;
        return p.level() instanceof ServerLevel server&&analyzer!=null
                &&server.hasChunkAt(pos)&&server.getBlockEntity(pos)==analyzer
                &&stillValid(access,p,ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get())
                &&ElectricalNetworkAnalyzerBlock.allowed(server,p,pos);
    }
    @Override public ItemStack quickMoveStack(Player p,int index){return ItemStack.EMPTY;}
}
