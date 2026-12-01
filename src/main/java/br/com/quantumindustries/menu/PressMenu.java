package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.material.FormingMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class PressMenu extends AbstractContainerMenu {
    private final ElectromechanicalPressBlockEntity machine;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    public final BlockPos position;
    public boolean showingFaces;

    public PressMenu(int id, Inventory inventory, BlockPos pos) {
        super(ModMenuTypes.PRESS_MENU.get(),id);
        position=pos.immutable();
        var level=inventory.player.level();
        access=ContainerLevelAccess.create(level,pos);
        machine=!level.isClientSide() && level.getBlockEntity(pos) instanceof ElectromechanicalPressBlockEntity press ? press : null;
        var storage=machine==null?new SimpleContainer(2):machine.menuInventory();
        addSlot(new Slot(storage,0,64,80) {
            @Override public boolean isActive(){return !showingFaces;}
            @Override public boolean mayPlace(ItemStack stack){return !FormingMaterials.pressResult(stack).isEmpty();}
        });
        addSlot(new Slot(storage,1,322,80) {
            @Override public boolean isActive(){return !showingFaces;}
            @Override public boolean mayPlace(ItemStack stack){return false;}
        });
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)
            addSlot(new Slot(inventory,9+row*9+col,128+col*18,200+row*18));
        for(int col=0;col<9;col++) addSlot(new Slot(inventory,col,128+col*18,258));
        data=machine==null?new SimpleContainerData(3):new ContainerData() {
            public int get(int i){return switch(i){case 0->machine.energy(); case 1->machine.progress(); default->machine.duration();};}
            public void set(int i,int value){}
            public int getCount(){return 3;}
        };
        addDataSlots(data);
    }
    public int energy(){return data.get(0);}
    public int progress(){return data.get(1);}
    public int duration(){return Math.max(1,data.get(2));}
    public ItemStack result(){return FormingMaterials.pressResult(getSlot(0).getItem());}
    public boolean outputBlocked(){
        var result=result();
        var out=getSlot(1).getItem();
        return !result.isEmpty() && !out.isEmpty() && (!ItemStack.isSameItemSameComponents(out,result)
                || result.getCount()+out.getCount()>out.getMaxStackSize());
    }
    @Override public boolean clickMenuButton(Player player,int button) {
        return player instanceof net.minecraft.server.level.ServerPlayer operator
                && br.com.quantumindustries.logistics.MachineFaces.apply(this,operator,position,button);
    }
    @Override public boolean stillValid(Player player) {
        return player.level().isClientSide() || machine!=null && player.level().getBlockEntity(position)==machine
                && machine.mayConfigure(player) && stillValid(access,player,ModBlocks.ELECTROMECHANICAL_PRESS.get());
    }
    @Override public ItemStack quickMoveStack(Player player,int index) {
        if(!stillValid(player)||index<0||index>=slots.size())return ItemStack.EMPTY;
        var slot=getSlot(index);
        var stack=slot.getItem();
        if(stack.isEmpty())return ItemStack.EMPTY;
        var before=stack.copy();
        if(index<2) {
            if(!moveItemStackTo(stack,2,slots.size(),true))return ItemStack.EMPTY;
        } else if(!getSlot(0).mayPlace(stack)||!moveItemStackTo(stack,0,1,false))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(player,stack);
        return before;
    }
}
