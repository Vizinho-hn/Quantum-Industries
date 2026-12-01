package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import static br.com.quantumindustries.client.gui.QuiTheme.*;

abstract class QuiMachineScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int W=416,H=282;
    private final ItemStack icon;
    QuiMachineScreen(M menu,Inventory inventory,Component title,ItemStack icon) {
        super(menu,inventory,title,W,H);
        this.icon=icon;
        titleLabelY=inventoryLabelY=-10000;
    }
    static Component tr(String key,Object... arguments){return Component.translatable("gui.quantumindustries.qui."+key,arguments);}
    String decimal(double number){return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),"%.1f",number);}
    void text(GuiGraphicsExtractor g,Component label,int x,int y,int color){g.text(font,label,leftPos+x,topPos+y,color,false);}
    void value(GuiGraphicsExtractor g,String label,int x,int y,int color){text(g,Component.literal(label),x,y,color);}
    void panelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){panel(g,leftPos+x,topPos+y,w,h);}
    void modelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){model(g,icon,leftPos+x,topPos+y,w,h);}
    void bar(GuiGraphicsExtractor g,int x,int y,int w,int h,int current,int max,int color){meter(g,leftPos+x,topPos+y,w,h,current,max,color);}
    void tab(String key,String symbol,int x,int y,int w,int h,BooleanSupplier selected,Runnable click) {
        Component label=tr(key);
        var widget=new Button(Button.builder(label,b->click.run()).bounds(leftPos+x,topPos+y,w,h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector){}
            @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt) {
                CodexTheme.drawTab(g,getX(),getY(),getWidth(),getHeight(),selected.getAsBoolean(),isHoveredOrFocused());
                Component caption=symbol==null?label:Component.literal(symbol);
                g.text(font,caption,getX()+(getWidth()-font.width(caption))/2,getY()+(getHeight()-8)/2,TEXT,false);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }
    void frame(GuiGraphicsExtractor g,Component status,int stateColor) {
        panelAt(g,0,0,W,H);
        panelAt(g,2,2,W-4,24);
        CodexTheme.drawLogoQ(g,leftPos+8,topPos+7,14);
        CodexTheme.drawScaledText(g,font,"QUANTUM INDUSTRIES",leftPos+25,topPos+10,.85f,MUTED);
        CodexTheme.drawEraPill(g,leftPos+120,topPos+4,184,20);
        g.item(icon,leftPos+124,topPos+6);
        text(g,title,146,10,TEXT);
        panelAt(g,308,4,100,20);
        g.fill(leftPos+314,topPos+11,leftPos+318,topPos+15,stateColor);
        text(g,status,322,10,stateColor);
        panelAt(g,3,191,410,88);
        text(g,playerInventoryTitle,11,199,MUTED);
    }
    void finish(GuiGraphicsExtractor g,int mx,int my,float pt) {
        for(var slot:menu.slots) if(slot.isActive()) slot(g,leftPos+slot.x,topPos+slot.y);
        super.extractContents(g,mx,my,pt);
        extractTooltip(g,mx,my);
    }
}
