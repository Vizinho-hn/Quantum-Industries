package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ThermalGeneratorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class ThermalGeneratorScreen extends QuiMachineScreen<ThermalGeneratorMenu>{
    public ThermalGeneratorScreen(ThermalGeneratorMenu menu,Inventory inv,Component title){super(menu,inv,title,ModBlocks.THERMAL_GENERATOR.get().asItem().getDefaultInstance());}
    private int section, window=60;
    @Override protected void init(){
        super.init();
        if(connectionControls(menu.position,false))return;
        tab("monitor",null,6,28,122,14,()->section==0,()->section=0);
        tab("fuels",null,131,28,122,14,()->section==1,()->section=1);
        tab("diagnostics",null,256,28,128,14,()->section==2,()->section=2);
        tab("window","↔",390,50,20,18,()->window==12,()->window=window==60?12:60);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        int rate=menu.value(3),lava=menu.value(1),coal=menu.getSlot(0).getItem().getCount(),fe=menu.value(0);
        var state=tr(rate>0?"running":fe>15990?"output_full":"no_input");
        frame(g,state,rate>0?GOOD:POWER);
        if(connections){drawConnections(g);finish(g,mx,my,pt);return;}
        panelAt(g,6,44,90,141);text(g,tr(section==1?"fuels":section==2?"diagnostics":"monitor"),13,49,CYAN);
        text(g,tr("generation"),13,65,MUTED);value(g,rate+" FE/t",13,78,POWER);
        text(g,tr("burn"),13,100,MUTED);value(g,decimal(menu.value(2)/20d)+" s",13,114,TEXT);
        if(section==1){value(g,"1 mB / tick",13,142,HOT);value(g,"1600 FE /",13,154,POWER);text(g,Items.COAL.getDefaultInstance().getHoverName(),13,166,TEXT);}
        if(section==2){text(g,state,13,141,rate>0?GOOD:POWER);value(g,"≤ 32 FE/t",13,157,TEXT);}
        if(section==0 && menu.value(5)>0){
            int n=Math.min(window,menu.value(5)),sum=0,peak=0;
            for(int j=0;j<n;j++){int sample=menu.value(6+Math.floorMod(menu.value(4)-1-j,60));sum+=sample;peak=Math.max(peak,sample);}
            text(g,tr("mean",decimal(sum/(100d*n))),13,141,GOOD);text(g,tr("peak",decimal(peak/100d)),13,157,POWER);
        }
        modelAt(g,100,44,109,55);
        panelAt(g,214,44,170,27);text(g,net.minecraft.world.level.block.Blocks.LAVA.getName(),248,46,HOT);
        value(g,lava+" / 1000 mB",248,55,TEXT);bar(g,248,65,125,6,lava,1000,HOT);
        panelAt(g,214,72,170,27);text(g,Items.COAL.getDefaultInstance().getHoverName(),248,74,TEXT);
        value(g,coal+" / 64",248,83,TEXT);bar(g,248,93,125,6,coal,64,CYAN);
        panelAt(g,100,101,284,21);text(g,tr("generation"),115,108,MUTED);br.com.quantumindustries.client.codex.CodexTheme.drawScaledBoldText(g,font,rate+" FE/t",leftPos+247,topPos+105,1.45f,POWER);
        panelAt(g,100,125,185,62);text(g,tr("history",window*5,"FE/t"),107,130,TEXT);
        int count=menu.value(5);
        QuiGraph.draw(g,leftPos+108,topPos+143,168,37,count,window,i->menu.value(6+Math.floorMod(menu.value(4)-count+i,60)),0,1000,GOOD);
        panelAt(g,288,125,120,62);text(g,tr("buffer"),295,131,MUTED);value(g,fe+" / 16000 FE",295,148,TEXT);
        bar(g,295,164,105,9,fe,16000,POWER);finish(g,mx,my,pt);
    }
}