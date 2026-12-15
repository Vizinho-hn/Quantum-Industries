package br.com.quantumindustries.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

abstract class QuiProcessScreen<M extends AbstractContainerMenu> extends QuiMachineScreen<M> {
    QuiProcessScreen(M menu,Inventory inv,Component title,Block machine){super(menu,inv,title,machine.asItem().getDefaultInstance());}
    void processLane(GuiGraphicsExtractor g){
        panelAt(g,7,47,124,65);panelAt(g,267,47,117,65);
        portIcon(g,leftPos+15,topPos+51,true);
        portIcon(g,leftPos+275,topPos+51,false);
        text(g,tr("input"),28,52,MUTED);text(g,tr("output"),288,52,MUTED);
        modelAt(g,147,47,105,65);
        value(g,"»",135,78,ACCENT);value(g,"»",255,78,ACCENT);
    }
    private static void portIcon(GuiGraphicsExtractor g,int x,int y,boolean input){
        g.fill(x,y+7,x+9,y+9,MUTED);
        g.fill(x,y+5,x+2,y+8,MUTED);
        g.fill(x+7,y+5,x+9,y+8,MUTED);
        g.fill(x+4,y,x+5,y+6,ACCENT);
        int arrow=y+(input?3:2);
        g.fill(x+2,arrow,x+3,arrow+1,ACCENT);
        g.fill(x+6,arrow,x+7,arrow+1,ACCENT);
        arrow+=input?1:-1;
        g.fill(x+3,arrow,x+6,arrow+1,ACCENT);
    }
    void timeline(GuiGraphicsExtractor g,int work,int duration,Component nominal,Component remaining){
        int percent=duration<=0?0:Math.clamp(work*100/duration,0,100);
        panelAt(g,7,115,377,34);
        text(g,tr("progress"),15,120,TEXT);
        bar(g,15,134,165,10,work,duration,ACCENT);
        value(g,percent+"%",184,135,TEXT);
        text(g,nominal,229,121,MUTED);text(g,remaining,229,134,MUTED);
    }
    void facts(GuiGraphicsExtractor g,Component left,Component middle,Component right){
        panelAt(g,7,151,128,36);panelAt(g,138,151,119,36);panelAt(g,260,151,124,36);
        fitted(g, left, 14, 156, 114, 1f, MUTED);
        fitted(g, middle, 145, 156, 105, 1f, MUTED);
        fitted(g, right, 267, 156, 110, 1f, MUTED);
    }
    void energy(GuiGraphicsExtractor g,int energy,int capacity){
        value(g,energy+" / "+capacity+" FE",14,167,POWER);
        bar(g,14,177,112,7,energy,capacity,POWER);
    }
    void line(GuiGraphicsExtractor g,Component label,int x,int y,int max,int color,int mx,int my){
        String full=label.getString();
        if(font.width(full)<=max){text(g,label,x,y,color);return;}
        if (font.width(full) <= max * 1.35f) fitted(g, label, x, y, max, 1f, color);
        else value(g, font.plainSubstrByWidth(full, max - font.width("…")) + "…", x, y, color);
        if(mx>=leftPos+x&&mx<leftPos+x+max&&my>=topPos+y&&my<topPos+y+10)g.setTooltipForNextFrame(label,mx,my);
    }
}
