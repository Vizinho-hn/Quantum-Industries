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

public final class ThermalGeneratorBlockEntity extends BlockEntity implements EnergyInspectable, br.com.quantumindustries.logistics.MachineFaces.Owner {
    private final br.com.quantumindustries.logistics.MachineFaces faces=new br.com.quantumindustries.logistics.MachineFaces();
    public br.com.quantumindustries.logistics.MachineFaces faces(){return faces;}
    @Override public net.minecraft.nbt.CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider lookup){var tag=new net.minecraft.nbt.CompoundTag();faces.writeDisplay(tag);return tag;}
    @Override public void handleUpdateTag(ValueInput in){faces.load(in);}
    @Override public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket(){return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);}
    public static final int CAPACITY=16000, RATE=10, HISTORY=60;
    public final SimpleContainer stock=new SimpleContainer(2){@Override public void setChanged(){super.setChanged();ThermalGeneratorBlockEntity.this.setChanged();}};
    private int fe, lava, remaining, generated, accumulated, ticks, cursor, count;
    private final int[] history=new int[HISTORY];
    public ThermalGeneratorBlockEntity(BlockPos pos,BlockState state){super(ModBlocks.THERMAL_GENERATOR_ENTITY.get(),pos,state);}
    public void tick(){
        if(!(level instanceof ServerLevel server))return;
        var bucket=stock.getItem(1);
        if(lava==0 && bucket.is(Items.LAVA_BUCKET)){lava=1000;stock.setItem(1,new ItemStack(Items.BUCKET));setChanged();}
        generated=0;
        if(fe<=CAPACITY-RATE){
            if(remaining==0 && stock.getItem(0).is(Items.COAL)){stock.removeItem(0,1);remaining=160;}
            if(remaining>0){remaining--;generated=RATE;}
            else if(lava>0){lava--;generated=RATE;}
            fe+=generated;
            if(generated>0)setChanged();
        }
        if(fe>0)CableNetwork.transfer(server,worldPosition,()->fe,amount->{int debit=Math.min(amount,fe);fe-=debit;if(debit>0)setChanged();return debit;},Math.min(32,fe));
        accumulated+=generated;
        if(++ticks==100){history[cursor]=accumulated;cursor=(cursor+1)%HISTORY;count=Math.min(count+1,HISTORY);accumulated=ticks=0;}
    }
    public int reading(int i){return switch(i){case 0->fe;case 1->lava;case 2->remaining;case 3->generated;case 4->cursor;case 5->count;default->history[i-6];};}
    public int energy(){return fe;} public int capacity(){return CAPACITY;}
    public Component inspectTitle(){return getBlockState().getBlock().getName();}
    public Component inspectDetail(){return Component.literal(generated+" FE/t · "+fe+" / "+CAPACITY+" FE");}
    @Override protected void saveAdditional(ValueOutput out){super.saveAdditional(out);faces.save(out);out.putInt("fe",fe);out.putInt("lava",lava);out.putInt("burn",remaining);
        for(int i=0;i<2;i++)if(!stock.getItem(i).isEmpty())out.store("slot"+i,ItemStack.CODEC,stock.getItem(i));}
    @Override protected void loadAdditional(ValueInput in){super.loadAdditional(in);faces.load(in);fe=Math.clamp(in.getIntOr("fe",0),0,CAPACITY);lava=Math.clamp(in.getIntOr("lava",0),0,1000);remaining=Math.clamp(in.getIntOr("burn",0),0,160);
        for(int i=0;i<2;i++)stock.setItem(i,in.read("slot"+i,ItemStack.CODEC).orElse(ItemStack.EMPTY));}
    @Override public void preRemoveSideEffects(BlockPos pos,BlockState state){super.preRemoveSideEffects(pos,state);if(level instanceof ServerLevel server)net.minecraft.world.Containers.dropContents(server,pos,stock);}
}