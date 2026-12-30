package br.com.quantumindustries.menu;

import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModMenuTypes;
import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.energy.ThermalModules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class ThermoelectricMenu extends PortConfigurationMenu {
    /** Places of the panel, shared by the slots and the drawing. */
    public static final class Layout {
        public static final int WIDTH = 180, HEIGHT = 180, TAB_WIDTH = 22;
        public static final int MODULE_X = 43, MODULE_Y = 27;
        public static final int HOT_X = 14, HOT_Y = 22, HOT_W = 11, HOT_H = 44, COLD_X = 95, COLD_Y = 22, COLD_W = 11, COLD_H = 44;
        public static final int HOT_TEXT_X = 5, HOT_TEXT_Y = 69, HOT_TEXT_W = 38, COLD_TEXT_X = 82, COLD_TEXT_Y = 69, COLD_TEXT_W = 38;
        public static final int PROGRESS_X = 108, PROGRESS_Y = 35, PROGRESS_W = 50, PROGRESS_H = 18;
        public static final int RATE_X = 108, RATE_Y = 24, RATE_W = 50;
        public static final int ENERGY_X = 160, ENERGY_Y = 22, ENERGY_W = 11, ENERGY_H = 44;
        public static final int INVENTORY_X = 10, INVENTORY_Y = 95, HOTBAR_Y = 153;
        public static final int TITLE_X = 9, TITLE_Y = 8, TITLE_W = 162;
        public static final int STATUS_X = 68, STATUS_Y = 83, STATUS_W = 103;

        private Layout() {}
    }

    public static final int SLOTS=4, HEADER=12;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final ThermoelectricGeneratorBlockEntity machine;
    public ThermoelectricMenu(int id,Inventory inv,BlockPos pos){
        super(ModMenuTypes.THERMOELECTRIC_MENU.get(),id,pos);
        access=ContainerLevelAccess.create(inv.player.level(),pos);
        var entity=inv.player.level().getBlockEntity(pos);
        machine=entity instanceof ThermoelectricGeneratorBlockEntity t&&!inv.player.level().isClientSide()?t:null;
        Container items=machine==null?new SimpleContainer(SLOTS):machine.modules();
        int size=HEADER+ThermalHistory.CHANNELS*ThermalHistory.SIZE;
        data=machine==null?new SimpleContainerData(size):new ContainerData(){
            @Override public int get(int i){
                return switch(i){
                    case 0->machine.energy();case 1->machine.hotTemperature();case 2->machine.coldTemperature();
                    case 3->machine.ambientTemperature();case 4->machine.efficiency();case 5->machine.netPower();
                    case 6->machine.coolantRemaining();case 7->machine.conditionCode();case 8->machine.thermalInput();
                    case 9->machine.thermalExchange();case 10->machine.history().count();case 11->machine.history().cursor();
                    default->machine.history().physical((i-HEADER)/ThermalHistory.SIZE,(i-HEADER)%ThermalHistory.SIZE);
                };
            }
            @Override public void set(int i,int value){}
            @Override public int getCount(){return size;}
        };
        for(int i=0;i<SLOTS;i++)addSlot(new Slot(items,i,Layout.MODULE_X+(i%2)*18,Layout.MODULE_Y+(i/2)*18){
            @Override public boolean isActive(){return !showingFaces;}
            @Override public boolean mayPlace(ItemStack stack){return allowed(inv.player)&&ThermalModules.accepts(stack);}
            @Override public boolean mayPickup(Player player){return allowed(player);}
            @Override public int getMaxStackSize(){return 1;}
        });
        for(int r=0;r<3;r++)for(int c=0;c<9;c++)addSlot(carried(inv,9+r*9+c,Layout.INVENTORY_X+c*18,Layout.INVENTORY_Y+r*18));
        for(int c=0;c<9;c++)addSlot(carried(inv,c,Layout.INVENTORY_X+c*18,Layout.HOTBAR_Y));
        addDataSlots(data);
    }
    private boolean allowed(Player p){return p.level().isClientSide()||machine!=null&&p.level().getBlockEntity(machine.getBlockPos())==machine&&machine.canConfigure(p);}
    public int value(int index){return data.get(index);}
    public int count(){return Math.clamp(data.get(10),0,ThermalHistory.SIZE);}
    public int sample(int channel,int index){
        int physical=Math.floorMod(data.get(11)-count()+index,ThermalHistory.SIZE);
        return data.get(HEADER+channel*ThermalHistory.SIZE+physical);
    }
    @Override public boolean stillValid(Player p){return allowed(p)&&stillValid(access,p,ModBlocks.THERMOELECTRIC_GENERATOR.get());}
    @Override public ItemStack quickMoveStack(Player p,int index){
        if(!allowed(p)||index<0||index>=slots.size()||!slots.get(index).hasItem())return ItemStack.EMPTY;
        if(showingFaces)return moveWithinInventory(p,index);
        Slot slot=slots.get(index);
        ItemStack stack=slot.getItem(),copy=stack.copy();
        if(index<SLOTS){
            if(!moveItemStackTo(stack,SLOTS,slots.size(),true))return ItemStack.EMPTY;
        }else if(!ThermalModules.accepts(stack)||!moveItemStackTo(stack,0,SLOTS,false))return ItemStack.EMPTY;
        if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,stack);return copy;
    }
}
