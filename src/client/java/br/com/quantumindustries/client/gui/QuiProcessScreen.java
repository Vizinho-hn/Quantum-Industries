package br.com.quantumindustries.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

abstract class QuiProcessScreen<M extends AbstractContainerMenu> extends QuiMachineScreen<M> {
    QuiProcessScreen(M menu,Inventory inv,Component title,Block machine){super(menu,inv,title,machine.asItem().getDefaultInstance());}
    void processLane(GuiGraphicsExtractor g){
        panelAt(g,7,47,124,65);panelAt(g,267,47,117,65);
        text(g,tr("input"),16,52,MUTED);text(g,tr("output"),277,52,MUTED);
        modelAt(g,147,47,105,65);
        value(g,"»",135,78,CYAN);value(g,"»",255,78,CYAN);
    }
    void timeline(GuiGraphicsExtractor g,int work,int duration,Component nominal,Component remaining){
        int percent=duration<=0?0:Math.clamp(work*100/duration,0,100);
        panelAt(g,7,115,377,34);
        text(g,tr("progress"),15,120,TEXT);
        bar(g,15,134,165,10,work,duration,CYAN);
        value(g,percent+"%",184,135,TEXT);
        text(g,nominal,229,121,MUTED);text(g,remaining,229,134,MUTED);
    }
    void facts(GuiGraphicsExtractor g,Component left,Component middle,Component right){
        panelAt(g,7,151,128,36);panelAt(g,138,151,119,36);panelAt(g,260,151,124,36);
        text(g,left,14,156,MUTED);text(g,middle,145,156,MUTED);text(g,right,267,156,MUTED);
    }
    void energy(GuiGraphicsExtractor g,int energy,int capacity){
        value(g,energy+" / "+capacity+" FE",14,167,POWER);
        bar(g,14,177,112,7,energy,capacity,POWER);
    }
    void line(GuiGraphicsExtractor g,Component label,int x,int y,int max,int color,int mx,int my){
        String full=label.getString();
        if(font.width(full)<=max){text(g,label,x,y,color);return;}
        value(g,font.plainSubstrByWidth(full,max-font.width("…"))+"…",x,y,color);
        if(mx>=leftPos+x&&mx<leftPos+x+max&&my>=topPos+y&&my<topPos+y+10)g.setTooltipForNextFrame(label,mx,my);
    }
}
