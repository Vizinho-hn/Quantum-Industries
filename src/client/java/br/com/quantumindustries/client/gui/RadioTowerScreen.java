package br.com.quantumindustries.client.gui;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.facility.Facility;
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
        addRenderableWidget(new Button(Button.builder(label,b->{
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,action);
        }).bounds(leftPos+x,topPos+y,w,20)){
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector){}
            @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
                int ink=WorkshopTheme.button(g,getX(),getY(),getWidth(),getHeight(),active,false,isHoveredOrFocused());
                g.text(font,getMessage(),getX()+(getWidth()-font.width(getMessage()))/2,getY()+6,ink,false);
            }
        });
    }
    @Override protected void init(){
        super.init();button(12,128,40,Component.literal("−"),1);
        button(58,128,116,Component.literal("RX ⇄ TX"),0);button(180,128,40,Component.literal("+"),2);
        button(12,152,40,Component.literal("↶"),3);
        button(180,152,40,Component.literal("↷"),4);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        Stage.enter(br.com.quantumindustries.core.ModBlocks.RADIO_TOWER.get());
        Stage.current().window(g,leftPos,topPos,232,180);
        WorkshopTheme.panel(g,leftPos+10,topPos+28,212,92);
        g.text(font,title,leftPos+12,topPos+11,WorkshopTheme.TEXT,false);
        String mode=menu.value(1)==1?"TX":"RX";
        g.text(font,Component.literal(mode+"    "+(98+menu.value(0)/10)+"."+menu.value(0)%10+" MHz"),leftPos+20,topPos+40,WorkshopTheme.GOOD,false);
        g.text(font,Component.literal("RF  "+menu.value(2)+" %     OUT  "+menu.value(3)+"/15"),leftPos+20,topPos+59,WorkshopTheme.POWER,false);
        for(int i=0;i<25;i++)g.fill(leftPos+20+i*7,topPos+77,leftPos+25+i*7,topPos+85,i*4<menu.value(2)?WorkshopTheme.GOOD:0xff232b36);
        int stored = menu.remoteEnergy(), capacity = menu.remoteCapacity();
        Component battery = capacity > 0
                ? Component.translatable("gui.quantumindustries.radio_tower.charge", Facility.grouped(stored), Facility.grouped(capacity),
                        EnergyInspectable.percent(stored, capacity))
                : Component.translatable("gui.quantumindustries.radio_tower.no_charge");
        g.text(font,battery,leftPos+20,topPos+99,WorkshopTheme.GOOD,false);
        Component bearing = Component.translatable("gui.quantumindustries.radio_tower.bearing", menu.value(4) * 22.5);
        g.text(font,bearing,leftPos+64,topPos+158,WorkshopTheme.TEXT,false);
        super.extractContents(g,mx,my,pt);
    }
}
