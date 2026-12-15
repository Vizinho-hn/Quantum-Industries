package br.com.quantumindustries.client.gui;
import br.com.quantumindustries.menu.RadioTowerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class RadioTowerScreen extends AbstractContainerScreen<RadioTowerMenu>{
    public RadioTowerScreen(RadioTowerMenu menu,Inventory inv,Component title){
        super(menu,inv,title,232,180); titleLabelY=inventoryLabelY=-10000;
    }
    private void button(int x,int y,int w,Component label,int action){
        addRenderableWidget(Button.builder(label,b->{
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
        }).bounds(leftPos+x,topPos+y,w,20).build());
    }
    @Override protected void init(){
        super.init();button(12,128,40,Component.literal("−"),1);
        button(58,128,116,Component.literal("RX ⇄ TX"),0);button(180,128,40,Component.literal("+"),2);
        button(12,152,40,Component.literal("↶"),3);
        button(180,152,40,Component.literal("↷"),4);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        QuiTheme.panel(g,leftPos,topPos,232,180);
        g.text(font,title,leftPos+12,topPos+11,QuiTheme.TEXT,false);
        g.fill(leftPos+10,topPos+30,leftPos+222,topPos+120,0xff10251e);
        String mode=menu.value(1)==1?"TX":"RX";
        g.text(font,Component.literal(mode+"    "+(98+menu.value(0)/10)+"."+menu.value(0)%10+" MHz"),leftPos+20,topPos+40,0xffb3ebae,false);
        g.text(font,Component.literal("RF  "+menu.value(2)+" %     OUT  "+menu.value(3)+"/15"),leftPos+20,topPos+59,0xffe3d3a5,false);
        for(int i=0;i<25;i++)g.fill(leftPos+20+i*7,topPos+77,leftPos+25+i*7,topPos+85,i*4<menu.value(2)?0xff81c992:0xff345048);
        int stored = menu.remoteEnergy(), capacity = menu.remoteCapacity();
        Component battery = capacity > 0
                ? Component.translatable("gui.quantumindustries.radio_tower.charge", stored, capacity, stored * 100 / capacity)
                : Component.translatable("gui.quantumindustries.radio_tower.no_charge");
        g.text(font,battery,leftPos+20,topPos+99,0xffb3ebae,false);
        Component bearing = Component.translatable("gui.quantumindustries.radio_tower.bearing", menu.value(4) * 22.5);
        g.text(font,bearing,leftPos+64,topPos+158,QuiTheme.TEXT,false);
        super.extractContents(g,mx,my,pt);
    }
}
