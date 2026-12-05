package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.*;

public final class ThermalGeneratorBlockEntity extends BlockEntity implements EnergyInspectable, br.com.quantumindustries.thermal.ThermalInspectable, br.com.quantumindustries.logistics.MachineFaces.Owner {
    private final br.com.quantumindustries.logistics.MachineFaces faces=new br.com.quantumindustries.logistics.MachineFaces();
    public br.com.quantumindustries.logistics.MachineFaces faces(){return faces;}
    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider lookup){var tag=new net.minecraft.nbt.CompoundTag();faces.writeDisplay(tag);return tag;}
    @Override public void handleUpdateTag(ValueInput in){faces.load(in);}
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);}
    public static final int CAPACITY=16000, RATE=12, HISTORY=60;
    public static final int TANK_CAPACITY=4000, COAL_TICKS=160, COAL_TU_PER_TICK=20,
            LAVA_TU_PER_MB=24, TU_PER_FE=2, BUCKET_MB=1000;
    public final SimpleContainer stock=new SimpleContainer(2){@Override public void setChanged(){super.setChanged();ThermalGeneratorBlockEntity.this.setChanged();}};
    private int fe, lava, remaining, generated, accumulated, ticks, cursor, count;
    private long coolingTu;
    private final int[] history=new int[HISTORY];
    public ThermalGeneratorBlockEntity(BlockPos pos,BlockState state){super(ModBlocks.THERMAL_GENERATOR_ENTITY.get(),pos,state);}
    private final br.com.quantumindustries.thermal.ThermalBody chamber=new br.com.quantumindustries.thermal.ThermalBody(20,4,12,600,20,950);
    public boolean acceptsCoal(ItemStack stack){
        var current=stock.getItem(0);
        return stack.is(Items.COAL) && (current.isEmpty() || ItemStack.isSameItemSameComponents(stack,current) && current.getCount()<current.getMaxStackSize());
    }
    public boolean insertCoal(ItemStack packet){
        if(!(level instanceof ServerLevel)||!acceptsCoal(packet))return false;
        var current=stock.getItem(0);
        if(current.isEmpty())stock.setItem(0,packet.split(1));else{current.grow(1);packet.shrink(1);stock.setChanged();}
        return true;
    }
    private int mode;
    public void selectMode(int value){mode=value;setChanged();}
    public final net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler tank=new net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler(1,TANK_CAPACITY){
        @Override public boolean isValid(int slot,net.neoforged.neoforge.transfer.fluid.FluidResource fluid){return fluid.is(net.minecraft.world.level.material.Fluids.LAVA);}
        @Override protected void onContentsChanged(int slot,net.neoforged.neoforge.fluids.FluidStack stack){setChanged();}
    };
    private int changeLava(int delta){
        var resource=net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA);
        try(var tx=net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()){
            int moved=delta>0?tank.insert(resource,delta,tx):tank.extract(resource,-delta,tx);
            if(moved!=Math.abs(delta))return 0;
            tx.commit();return moved;
        }
    }
    public final br.com.quantumindustries.logistics.MachineItemSlot fuelPort=new br.com.quantumindustries.logistics.MachineItemSlot(this,()->stock.getItem(0),s->stock.setItem(0,s),s->s.is(Items.COAL),64,s->setChanged());
    public void tick(){
        if(!(level instanceof ServerLevel server))return;
        var bucket=stock.getItem(1);
        if(bucket.is(Items.LAVA_BUCKET) && changeLava(BUCKET_MB)==BUCKET_MB)stock.setItem(1,new ItemStack(Items.BUCKET));
        chamber.beginTick(server.getGameTime());
        long before=chamber.thermalEnergyTu();
        if(fe<CAPACITY && chamber.temperatureC()<950){
            if(mode!=2 && remaining==0 && stock.getItem(0).is(Items.COAL)){stock.removeItem(0,1);remaining=COAL_TICKS;}
            if(mode!=2 && remaining>0){remaining--;chamber.addHeat(COAL_TU_PER_TICK);setChanged();}
            else if(mode!=1 && changeLava(-1)==1)chamber.addHeat(LAVA_TU_PER_MB);
        }
        int available=(int)Math.max(0,chamber.thermalEnergyTu()-80);
        generated=Math.min(CAPACITY-fe, Math.min(RATE,available/40));
        chamber.consumeHeat((long)TU_PER_FE*generated);
        fe+=generated;
        chamber.stepAmbient(20,0);
        coolingTu=chamber.lastCoolingRateTu();
        if(before!=chamber.thermalEnergyTu() || generated>0)setChanged();
        var state=getBlockState();
        var lit=br.com.quantumindustries.block.ThermalGeneratorBlock.LIT;
        if(state.getValue(lit)!=(generated>0))server.setBlock(worldPosition,state.setValue(lit,generated>0),3);
        if(fe>0)CableNetwork.transfer(server,worldPosition,()->fe,amount->{int debit=Math.min(amount,fe);fe-=debit;if(debit>0)setChanged();return debit;},Math.min(32,fe));
        accumulated+=generated;
        if(++ticks==100){history[cursor]=accumulated;cursor=(cursor+1)%HISTORY;count=Math.min(count+1,HISTORY);accumulated=ticks=0;}
    }
    public int reading(int i){return switch(i){case 0->fe;case 66->chamber.temperatureC();case 67->mode;case 1->tank.getAmountAsInt(0);case 2->remaining;case 3->generated;case 4->cursor;case 5->count;
        case 68->(int)Math.clamp(chamber.thermalEnergyTu(),0L,(long)Integer.MAX_VALUE);
        case 69->(int)Math.clamp(coolingTu,0L,(long)Integer.MAX_VALUE);
        default->history[i-6];};}
    public br.com.quantumindustries.thermal.ThermalSnapshot thermalSnapshot(){return chamber.snapshot(950);}
    public int energy(){return fe;} public int capacity(){return CAPACITY;}
    public Component inspectTitle(){return getBlockState().getBlock().getName();}
    public Component inspectDetail(){return Component.literal(generated+" FE/t · "+fe+" / "+CAPACITY+" FE");}
    @Override protected void saveAdditional(ValueOutput out){super.saveAdditional(out);faces.save(out);out.putInt("fe",fe);tank.serialize(out);chamber.save(out,"combustion");out.putInt("mode",mode);out.putInt("burn",remaining);
        for(int i=0;i<2;i++)if(!stock.getItem(i).isEmpty())out.store("slot"+i,ItemStack.CODEC,stock.getItem(i));}
    @Override protected void loadAdditional(ValueInput in){super.loadAdditional(in);faces.load(in);fe=Math.clamp(in.getIntOr("fe",0),0,CAPACITY);tank.deserialize(in);int legacy=Math.clamp(in.getIntOr("lava",0),0,BUCKET_MB);if(legacy>0 && tank.getAmountAsInt(0)==0)changeLava(legacy);chamber.load(in,"combustion",20);mode=Math.clamp(in.getIntOr("mode",0),0,2);remaining=Math.clamp(in.getIntOr("burn",0),0,COAL_TICKS);
        for(int i=0;i<2;i++)stock.setItem(i,in.read("slot"+i,ItemStack.CODEC).orElse(ItemStack.EMPTY));}
    @Override public void preRemoveSideEffects(BlockPos pos,BlockState state){super.preRemoveSideEffects(pos,state);if(level instanceof ServerLevel server)net.minecraft.world.Containers.dropContents(server,pos,stock);}
}