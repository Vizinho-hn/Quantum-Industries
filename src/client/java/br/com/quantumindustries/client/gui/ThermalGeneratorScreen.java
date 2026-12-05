package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ThermalGeneratorMenu;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

/**
 * Thermal Generator dashboard. The canvas follows the shared QUI grid:
 * header, three tabs, a specification sidebar, a centre monitor and a fuel
 * column. Every number comes from the menu (server-owned block entity).
 */
public final class ThermalGeneratorScreen extends QuiMachineScreen<ThermalGeneratorMenu>{
    private static final int CAPACITY=8000,TANK=4000,COAL_TICKS=1600,HISTORY=60;
    private static final int LAVA_ENERGY=0xFFFF9A4D;
    private static final String[] GRAPHS={"generation","thermal.export","temperature","thermal.reserve","thermal.thermal_energy","thermal.heat_input"};
    private static final int[] WINDOWS={6,12,60};
    private int section, window=60;
    private int graph;

    public ThermalGeneratorScreen(ThermalGeneratorMenu menu,Inventory inv,Component title){
        super(menu,inv,title,ModBlocks.THERMAL_GENERATOR.get().asItem().getDefaultInstance());
    }

    @Override protected void init(){
        super.init();
        if(connectionControls(menu.position,true))return;
        tab("monitor",null,5,28,124,14,()->section==0,()->{section=0;rebuildWidgets();});
        tab("fuels",null,131,28,124,14,()->section==1,()->{section=1;rebuildWidgets();});
        tab("diagnostics",null,257,28,124,14,()->section==2,()->{section=2;rebuildWidgets();});
        if(section==0){
            tab("thermal.graph", "›",169,143,18,11,()->false,()->graph=(graph+1)%GRAPHS.length);
            for(int i=0;i<WINDOWS.length;i++){
                int selected=WINDOWS[i];
                tab("thermal.window_"+selected,null,189+i*21,143,20,11,
                        ()->window==selected,()->window=selected);
            }
        }
        if(section==1)for(int i=0;i<3;i++){
            int mode=i;
            tab(new String[]{"thermal.mode_auto_short","thermal.mode_coal","thermal.mode_lava"}[i],null,
                    105+i*51,60,48,14,()->menu.value(67)==mode,
                    ()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,121+mode));
        }
    }

    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        int fe=menu.value(0),lava=menu.value(1),remaining=menu.value(2),rate=menu.value(3),
                cursor=menu.value(4),count=menu.value(5),temp=menu.value(66),mode=menu.value(67),
                thermal=menu.value(68),cooling=menu.value(69),exported=menu.value(70),heatInput=menu.value(73);
        int coal=menu.getSlot(0).getItem().getCount();
        int coalTicks=mode==2?0:remaining+coal*COAL_TICKS;
        int lavaTicks=mode==1?0:lava*2;
        int autonomy=mode==0&&coalTicks>0&&lavaTicks>0?Math.min(coalTicks,lavaTicks):coalTicks+lavaTicks;
        int efficiency=cooling<=0?0:Math.clamp((int)Math.round(100.0*rate/cooling),0,100);
        int dissipation=Math.max(0,cooling-rate);
        String stateKey=fe>=CAPACITY?"output_full"
                :rate>0?(menu.value(71)!=0?"running":"thermal.residual")
                :menu.value(71)!=0?"thermal.heating"
                :remaining==0&&coal==0&&lava==0?"no_input":"thermal.idle";
        int stateColor="running".equals(stateKey)?GOOD
                :"thermal.residual".equals(stateKey)?HOT
                :"output_full".equals(stateKey)?POWER
                :"no_input".equals(stateKey)?MUTED:CYAN;
        frame(g,tr(stateKey),stateColor);
        if(connections){drawConnections(g);finish(g,mx,my,pt);return;}

        drawSidebar(g,stateKey,stateColor,fe,temp,mode,efficiency,autonomy);
        drawFuelColumn(g,coal,remaining,lava);
        drawModeFooter(g,exported,mode,fe);

        if(section==1)drawFuelTab(g,coal,coalTicks,lava,lavaTicks,mode);
        else if(section==2)drawDiagnostics(g,stateKey,stateColor,rate,temp,thermal,dissipation,efficiency,autonomy,fe,count,exported,heatInput);
        else drawMonitor(g,rate,count,cursor,temp,exported,mx,my);
        finish(g,mx,my,pt);
    }

    private void drawSidebar(GuiGraphicsExtractor g,String stateKey,int stateColor,int fe,
                             int temp,int mode,int efficiency,int autonomy){
        panelAt(g,6,44,90,144);
        header(g,"thermal.status",12,49);
        row(g,60,tr("status"),tr(stateKey).getString(),stateColor);
        row(g,71,tr("thermal.mode"),tr(modeKey(mode)).getString(),CYAN);
        row(g,82,tr("temperature"),temp+" \u00b0C",temp>=800?HOT:TEXT);
        row(g,93,tr("thermal.recovery"),efficiency+" %",efficiency>=80?GOOD:efficiency>0?POWER:MUTED);
        row(g,104,tr("thermal.autonomy"),duration(autonomy),TEXT);
        divider(g,114);
        header(g,"thermal.reserve",12,117);
        scaled(g,number(fe)+" / "+number(CAPACITY)+" FE",12,128,.6f,TEXT);
        bar(g,12,138,78,6,fe,CAPACITY,POWER);
        divider(g,148);
        header(g,"thermal.info",12,151);
        scaled(g,tr("thermal.category_line").getString(),12,161,.6f,MUTED);
        scaled(g,tr("thermal.size_line").getString(),12,170,.6f,MUTED);
        scaled(g,tr("thermal.authoritative").getString(),12,179,.55f,IDLE);
    }

    private void drawFuelColumn(GuiGraphicsExtractor g,int coal,int remaining,int lava){
        panelAt(g,264,44,120,46);
        header(g,"coal_fuel",270,49);
        scaled(g,coal+" \u00d7 "+number(19200)+" TU",270,64,.62f,TEXT);
        scaled(g,tr("thermal.burn").getString()+": "+duration(remaining),270,73,.58f,remaining>0?HOT:MUTED);
        bar(g,270,82,108,4,remaining,COAL_TICKS,HOT);

        panelAt(g,264,94,120,46);
        header(g,"lava_fuel",270,99);
        scaled(g,number(lava)+" / "+number(TANK)+" mB",270,114,.62f,TEXT);
        scaled(g,number(lava*24)+" TU",270,123,.58f,LAVA_ENERGY);
        bar(g,270,132,108,4,lava,TANK,LAVA_ENERGY);
    }

    private void drawModeFooter(GuiGraphicsExtractor g,int exported,int mode,int fe){
        panelAt(g,264,144,120,44);
        header(g,"thermal.export",270,149);
        scaled(g,fe>=CAPACITY?tr("output_full").getString()
                        :number(exported)+" FE/t · "+tr(modeKey(mode)).getString(),
                270,177,.55f,fe>=CAPACITY?POWER:GOOD);
    }

    private void drawMonitor(GuiGraphicsExtractor g,int rate,int count,int cursor,int temp,int exported,int mx,int my){
        panelAt(g,100,44,160,64);
        modelAt(g,106,45,148,62);

        panelAt(g,100,112,160,26);
        header(g,"generation",106,116);
        CodexTheme.drawScaledBoldText(g,font,decimal(rate)+" FE/t",leftPos+106,topPos+122,1.35f,POWER);
        CodexTheme.drawScaledText(g,font,tr("thermal.ratio").getString(),
                leftPos+208,topPos+128,.55f,MUTED);

        panelAt(g,100,142,160,46);
        scaled(g,tr("history",window*5,tr(GRAPHS[graph]).getString()).getString(),106,146,.55f,TEXT);
        if(count>0){
            int shown=Math.min(window,count);
            int maximum=graphMaximum(graph,count,cursor,shown);
            QuiGraph.draw(g,leftPos+106,topPos+156,148,22,count,window,
                    i->graphSample(graph,Math.floorMod(cursor-count+i,HISTORY)),0,maximum,graph<2?GOOD:graph==2?HOT:POWER);
            int n=Math.min(window,count);double sum=0;int peak=0;
            for(int j=0;j<n;j++){
                int sample=graphSample(graph,Math.floorMod(cursor-1-j,HISTORY));
                sum+=sample;peak=Math.max(peak,sample);
            }
            scaled(g,tr("mean",formatGraph(graph,sum/n)).getString(),106,180,.5f,GOOD);
            scaled(g,tr("peak",formatGraph(graph,peak)).getString(),176,180,.5f,POWER);
            if(mx>=leftPos+106&&mx<leftPos+254&&my>=topPos+156&&my<topPos+178){
                int localX=mx-leftPos-106;
                int relative=(int)Math.round(localX*(window-1)/147.0)-(window-shown);
                int sampleIndex=Math.clamp(relative,0,shown-1);
                int physical=Math.floorMod(cursor-shown+sampleIndex,HISTORY);
                g.setTooltipForNextFrame(Component.literal(tr(GRAPHS[graph]).getString()+": "+formatGraph(
                        graph,graphSample(graph,physical))),mx,my);
            }
            scaled(g,formatGraph(graph,maximum),106,153,.42f,MUTED);
        }else{
            scaled(g,tr("thermal.no_history").getString(),106,164,.6f,MUTED);
        }
    }

    private void drawFuelTab(GuiGraphicsExtractor g,int coal,int coalTicks,int lava,int lavaTicks,int mode){
        panelAt(g,100,44,160,144);
        header(g,"fuels",106,49);

        g.item(Items.COAL.getDefaultInstance(),leftPos+106,topPos+78);
        scaled(g,tr("coal_fuel").getString(),126,78,.68f,TEXT);
        scaled(g,coal+" un. \u00b7 "+number(coal*19200)+" TU",126,87,.54f,MUTED);
        scaled(g,tr("thermal.runtime_short").getString()+": "+duration(coalTicks),126,96,.54f,TEXT);
        divider(g,106);

        g.item(Items.LAVA_BUCKET.getDefaultInstance(),leftPos+106,topPos+108);
        scaled(g,tr("lava_fuel").getString(),126,108,.68f,TEXT);
        scaled(g,number(lava)+" mB \u00b7 "+number(lava*24)+" TU",126,117,.54f,MUTED);
        scaled(g,tr("thermal.runtime_short").getString()+": "+duration(lavaTicks),126,126,.54f,TEXT);
        divider(g,136);

        header(g,"thermal.active",106,139);
        scaled(g,tr("thermal.active_mode",tr(modeKey(mode)).getString()).getString(),106,148,.54f,CYAN);
        scaled(g,tr("thermal.conversion").getString(),106,158,.50f,MUTED);
        scaled(g,tr("thermal.residual_hint").getString(),106,168,.50f,MUTED);
        scaled(g,tr("thermal.full_hint").getString(),106,178,.50f,MUTED);
    }

    private void drawDiagnostics(GuiGraphicsExtractor g,String stateKey,int stateColor,int rate,int temp,
                                 int thermal,int dissipation,int efficiency,int autonomy,int fe,int count,int exported,int heatInput){
        panelAt(g,100,44,160,144);
        header(g,"diagnostics",106,49);
        diag(g,64,tr("status"),tr(stateKey).getString(),stateColor);
        diag(g,75,tr("thermal.mode"),tr(modeKey(menu.value(67))).getString(),CYAN);
        diag(g,86,tr("generation"),rate+" FE/t",POWER);
        diag(g,97,tr("temperature"),temp+" \u00b0C",temp>=800?HOT:TEXT);
        diag(g,108,tr("thermal.thermal_energy"),number(thermal)+" TU",HOT);
        diag(g,119,tr("thermal.dissipation"),dissipation+" TU/t",MUTED);
        diag(g,130,tr("thermal.recovery"),efficiency+" %",efficiency>=80?GOOD:efficiency>0?POWER:MUTED);
        diag(g,141,tr("thermal.autonomy"),duration(autonomy),TEXT);
        diag(g,152,tr("thermal.reserve"),number(fe)+" / "+number(CAPACITY),POWER);
        diag(g,163,tr("thermal.heat_input"),heatInput+" TU/t",HOT);
        diag(g,174,tr("thermal.export"),exported+" FE/t",POWER);
    }

    private int graphSample(int channel,int physical){
        if(channel==0)return menu.value(6+physical)/10;
        return menu.value(74+(channel-1)*HISTORY+physical);
    }
    private int graphMaximum(int channel,int count,int cursor,int shown){
        int observed=0;
        for(int i=0;i<shown;i++)observed=Math.max(observed,graphSample(channel,Math.floorMod(cursor-shown+i,HISTORY)));
        int floor=switch(channel){case 0->4;case 1->4;case 2->100;case 3->1000;case 4->10000;default->4;};
        double target=Math.max(floor,observed);
        double magnitude=Math.pow(10,Math.floor(Math.log10(target)));
        double normalized=target/magnitude;
        double step=normalized<=1?1:normalized<=2?2:normalized<=5?5:10;
        return Math.max(1,(int)Math.ceil(target/(step*magnitude))* (int)(step*magnitude));
    }
    private String formatGraph(int channel,double value){
        return switch(channel){case 0,1->decimal(value)+" FE/t";case 2->Math.round(value)+" °C";case 3->number((int)value)+" FE";case 4->number((int)value)+" TU";default->decimal(value)+" TU/t";};
    }

    private String modeKey(int mode){
        return switch(mode){case 1->"thermal.mode_coal";case 2->"thermal.mode_lava";default->"thermal.mode_auto";};
    }

    private String duration(int ticks){
        int seconds=Math.max(0,ticks)/20;
        if(seconds<=0)return "\u2014";
        if(seconds>=60)return (seconds/60)+" min "+(seconds%60)+" s";
        return seconds+" s";
    }

    private String number(int value){
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),"%,d",value);
    }

    private void header(GuiGraphicsExtractor g,String key,int x,int y){
        CodexTheme.drawScaledText(g,font,tr(key).getString().toUpperCase(Locale.ROOT),
                leftPos+x,topPos+y,.66f,MUTED);
    }

    private void scaled(GuiGraphicsExtractor g,String text,int x,int y,float scale,int color){
        CodexTheme.drawScaledText(g,font,text,leftPos+x,topPos+y,scale,color);
    }

    private void row(GuiGraphicsExtractor g,int y,Component label,String value,int color){
        CodexTheme.drawScaledText(g,font,label.getString(),leftPos+12,topPos+y,.66f,MUTED);
        int width=Math.round(font.width(value)*.66f);
        CodexTheme.drawScaledText(g,font,value,leftPos+90-width,topPos+y,.66f,color);
    }

    private void diag(GuiGraphicsExtractor g,int y,Component label,String value,int color){
        CodexTheme.drawScaledText(g,font,label.getString(),leftPos+106,topPos+y,.68f,MUTED);
        int width=Math.round(font.width(value)*.68f);
        CodexTheme.drawScaledText(g,font,value,leftPos+254-width,topPos+y,.68f,color);
    }

    private void divider(GuiGraphicsExtractor g,int y){
        g.fill(leftPos+12,topPos+y,leftPos+90,topPos+y+1,0x552E5A70);
    }
}
