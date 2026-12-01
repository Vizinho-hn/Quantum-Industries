package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ThermoelectricMenu;
import br.com.quantumindustries.energy.ThermalHistory;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class ThermoelectricScreen extends QuiMachineScreen<ThermoelectricMenu> {
    private static final String[] CONDITIONS={"no_heat","no_coolant","overheat","locked","no_gradient","full","generating"};
    private int channel=3,window=ThermalHistory.SIZE;
    public ThermoelectricScreen(ThermoelectricMenu menu,Inventory inventory,Component title){
        super(menu,inventory,title,ModBlocks.THERMOELECTRIC_GENERATOR.get().asItem().getDefaultInstance());
    }
    @Override protected void init(){
        super.init();
        if(connectionControls(menu.position,false))return;
        tab("next_metric","›",390,50,20,18,()->false,()->channel=(channel+1)%4);
        tab("generation",null,8,33,84,15,()->channel==3,()->channel=3);
        tab("hot",null,8,50,84,15,()->channel==0,()->channel=0);
        tab("cold",null,8,67,84,15,()->channel==1,()->channel=1);
        tab("efficiency",null,8,84,84,15,()->channel==2,()->channel=2);
        tab("window",null,8,164,84,17,()->window==30,()->window=window==30?ThermalHistory.SIZE:30);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        int state=Math.clamp(menu.value(7),0,CONDITIONS.length-1);
        Component condition=Component.translatable("message.quantumindustries.thermoelectric_generator."+CONDITIONS[state]);
        int tint=state==6?GOOD:state==2?HOT:state==5?IDLE:POWER;
        frame(g,state==6?tr("active"):tr("standby"),tint);
        if(connections){drawConnections(g);finish(g,mx,my,pt);return;}
        panelAt(g,4,28,92,161);
        text(g,tr("transfer"),11,110,MUTED);
        value(g,ThermoelectricGeneratorBlockEntity.TRANSFER+" FE/t",11,123,POWER);
        text(g,tr("ambient"),11,140,MUTED);
        value(g,menu.value(3)+" °C",11,151,TEXT);
        modelAt(g,99,30,94,59);
        panelAt(g,197,30,91,28);panelAt(g,197,60,91,28);
        text(g,tr("hot"),204,34,HOT);value(g,menu.value(1)+" °C",204,46,TEXT);
        text(g,tr("cold"),204,64,COLD);value(g,menu.value(2)+" °C",204,76,TEXT);
        g.fill(leftPos+288,topPos+44,leftPos+296,topPos+45,HOT);
        g.fill(leftPos+288,topPos+74,leftPos+296,topPos+75,COLD);
        g.fill(leftPos+295,topPos+44,leftPos+296,topPos+75,CYAN);
        g.fill(leftPos+296,topPos+59,leftPos+302,topPos+60,CYAN);
        panelAt(g,301,44,85,31);
        value(g,"ΔT",308,49,MUTED);br.com.quantumindustries.client.codex.CodexTheme.drawScaledBoldText(g,font,(menu.value(1)-menu.value(2))+" K",leftPos+308,topPos+60,1.35f,TEXT);
        panelAt(g,99,92,130,26);panelAt(g,231,92,76,26);panelAt(g,309,92,77,26);
        text(g,tr("net"),106,96,MUTED);br.com.quantumindustries.client.codex.CodexTheme.drawScaledBoldText(g,font,menu.count()==0?"—":decimal(menu.value(5)/100.0)+" FE/t",leftPos+106,topPos+106,1.25f,POWER);
        text(g,tr("efficiency"),236,96,MUTED);value(g,menu.count()==0?"—":decimal(menu.value(4)/100.0)+"%",236,108,GOOD);
        text(g,tr("cooling"),315,96,MUTED);value(g,menu.value(6)+"%",315,108,COLD);
        panelAt(g,99,120,287,19);
        text(g,tr("buffer"),106,126,MUTED);
        bar(g,166,126,114,8,menu.value(0),ThermoelectricGeneratorBlockEntity.CAPACITY,POWER);
        value(g,menu.value(0)+" / "+ThermoelectricGeneratorBlockEntity.CAPACITY+" FE",286,126,TEXT);
        panelAt(g,99,141,190,48); panelAt(g,291,141,95,48);
        int count=menu.count(),n=Math.min(count,window);
        String unit=channel==3?"FE/t":channel==2?"%":"°C";
        int lo=channel==3?-400:channel==2?0:-60,hi=channel==3?600:channel==2?10000:300;
        for(int i=count-n;i<count;i++){lo=Math.min(lo,menu.sample(channel,i));hi=Math.max(hi,menu.sample(channel,i));}
        text(g,tr("history",window,unit),104,145,MUTED);
        QuiGraph.draw(g,leftPos+105,topPos+157,111,25,count,window,i->menu.sample(channel,i),lo,hi,channel==3?GOOD:channel==0?HOT:channel==1?COLD:POWER);
        int sum=0,peak=Integer.MIN_VALUE;
        for(int i=count-n;i<count;i++){int sample=menu.sample(channel,i);sum+=sample;peak=Math.max(peak,sample);}
        double scale=channel>=2?100:1;
        text(g,tr("mean",n==0?"—":decimal(sum/(scale*n))),219,158,MUTED);
        text(g,tr("peak",n==0?"—":decimal(peak/scale)),219,171,TEXT);
        if(mx>=leftPos+105&&mx<leftPos+216&&my>=topPos+157&&my<topPos+182) {
            int idx=count-window+Math.round((mx-leftPos-105)*(window-1)/110f);
            g.setTooltipForNextFrame(idx>=0&&idx<count?Component.literal(decimal(menu.sample(channel,idx)/scale)+" "+unit):tr("no_sample"),mx,my);
        }
        text(g,tr("diagnostics"),296,147,MUTED);
        int y=161;
        for(var line:font.split(condition,84)){g.text(font,line,leftPos+296,topPos+y,tint,false);y+=9;}
        text(g,tr("modules"),305,201,MUTED);
        text(g,tr("heat_in",menu.value(8)),11,222,HOT);
        text(g,tr("exchange",menu.value(9)),11,237,COLD);
        finish(g,mx,my,pt);
    }
}
