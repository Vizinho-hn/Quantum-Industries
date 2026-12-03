package br.com.quantumindustries.menu;
import br.com.quantumindustries.core.*;
import br.com.quantumindustries.block.entity.RadioTowerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;

public final class RadioTowerMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final RadioTowerBlockEntity tower;
    private final ContainerData data;
    public RadioTowerMenu(int id,Inventory inv,BlockPos pos) {
        super(ModMenuTypes.RADIO_TOWER_MENU.get(),id);
        this.pos=pos;
        tower=inv.player.level().getBlockEntity(pos) instanceof RadioTowerBlockEntity t ? t : null;
        data=tower==null || inv.player.level().isClientSide()?new SimpleContainerData(9):new ContainerData(){
            public int get(int i){return tower.value(i);}
            public void set(int i,int value){}
            public int getCount(){return 9;}
        };
        addDataSlots(data);
    }
    public int value(int i){return data.get(i);}
    public int remoteEnergy() { return (data.get(6) & 0xffff) << 16 | (data.get(5) & 0xffff); }
    public int remoteCapacity() { return (data.get(8) & 0xffff) << 16 | (data.get(7) & 0xffff); }
    @Override public boolean stillValid(Player player){
        return player.distanceToSqr(pos.getCenter())<=64 && tower!=null && player.level().getBlockEntity(pos)==tower;
    }
    @Override public boolean clickMenuButton(Player player,int button){
        if(button<0 || button>4 || !stillValid(player) || !(player.level() instanceof net.minecraft.server.level.ServerLevel level) || !level.mayInteract(player,pos))return false;
        tower.configure(button);return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int slot){return ItemStack.EMPTY;}
}
