package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ThermalGeneratorBlockEntity;
import br.com.quantumindustries.core.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

public final class ThermalGeneratorMenu extends PortConfigurationMenu {
    private final ContainerLevelAccess access;
    private final ContainerData data;
    public ThermalGeneratorMenu(int id,Inventory inv,BlockPos pos){
        super(ModMenuTypes.THERMAL_GENERATOR.get(),id,pos);
        var level=inv.player.level();
        access=ContainerLevelAccess.create(level,pos);
        var machine=!level.isClientSide() && level.getBlockEntity(pos) instanceof ThermalGeneratorBlockEntity gen?gen:null;
        var stock=machine==null?new SimpleContainer(2):machine.stock;
        for(int i=0;i<2;i++){final int index=i;addSlot(new Slot(stock,i,356,i==0?47:97){
            public boolean isActive(){return !showingFaces;}
            public boolean mayPlace(ItemStack stack){return stack.is(index==0?Items.COAL:Items.LAVA_BUCKET);}
        });}
        for(int i=0;i<36;i++)addSlot(new Slot(inv,(i+9)%36,128+i%9*18,i<27?200+i/9*18:258));
        data=machine==null?new SimpleContainerData(70):new ContainerData(){
            public int get(int i){return machine.reading(i);} public void set(int i,int v){} public int getCount(){return 70;}
        };addDataSlots(data);
    }
    @Override public boolean clickMenuButton(Player player,int id){
        if(id<121 || id>123)return super.clickMenuButton(player,id);
        if(player.containerMenu!=this || !stillValid(player) || !player.mayBuild() || !(player.level() instanceof net.minecraft.server.level.ServerLevel level) || !level.mayInteract(player,position))return false;
        if(!(level.getBlockEntity(position) instanceof ThermalGeneratorBlockEntity gen))return false;
        gen.selectMode(id-121);return true;
    }
    public int value(int i){return data.get(i);}
    public boolean stillValid(Player p){return stillValid(access,p,ModBlocks.THERMAL_GENERATOR.get());}
    public ItemStack quickMoveStack(Player p,int i){
        if(i<0||i>=slots.size()||!stillValid(p))return ItemStack.EMPTY;
        var slot=getSlot(i);var stack=slot.getItem();var copy=stack.copy();
        if(stack.isEmpty()||!(i<2?moveItemStackTo(stack,2,38,true):moveItemStackTo(stack,0,2,false)))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,stack);return copy;
    }
}