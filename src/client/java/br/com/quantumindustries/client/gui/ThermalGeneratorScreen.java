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
    private static final int CAPACITY=16000,TANK=4000,COAL_TICKS=160,HISTORY=60;
    private static final int LAVA_ENERGY=0xFFFF9A4D;
    private int section, window=60;

    public ThermalGeneratorScreen(ThermalGeneratorMenu menu,Inventory inv,Component title){
        super(menu,inv,title,ModBlocks.THERMAL_GENERATOR.get().asItem().getDefaultInstance());
    }

    @Override protected void init(){
        super.init();
        if(connectionControls(menu.position,true))return;
        tab("monitor",null,6,28,132,14,()->section==0,()->{section=0;rebuildWidgets();});
        tab("fuels",null,142,28,132,14,()->section==1,()->{section=1;rebuildWidgets();});
        tab("diagnostics",null,278,28,132,14,()->section==2,()->{section=2;rebuildWidgets();});
        for(int i=0;i<3;i++){
            int mode=i;
            tab(new String[]{"thermal.mode_auto","thermal.mode_coal","thermal.mode_lava"}[i],null,
                    265+i*39,160,38,14,()->menu.value(67)==mode,
                    ()->minecraft.gameMode.handleInventoryButtonClick(menu.containerId,121+mode));
        }
        tab("window","\u2194",390,50,20,18,()->window==12,()->window=window==60?12:60);
    }

    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        int fe=menu.value(0),lava=menu.value(1),remaining=menu.value(2),rate=menu.value(3),
                cursor=menu.value(4),count=menu.value(5),temp=menu.value(66),mode=menu.value(67),
                thermal=menu.value(68),cooling=menu.value(69);
        int coal=menu.getSlot(0).getItem().getCount();
        int coalTicks=mode==2?0:remaining+coal*COAL_TICKS;
        int lavaTicks=mode==1?0:lava;
        int autonomy=coalTicks+lavaTicks;
        int efficiency=cooling<=0?0:Math.min(100,(int)Math.round(200.0*rate/cooling));
        int dissipation=Math.max(0,cooling-2*rate);
        String stateKey=fe>=CAPACITY?"output_full"
                :rate>0?(remaining>0||lavaTicks>0?"running":"thermal.residual")
                :(coal==0&&lava==0?"no_input":"thermal.idle");
        int stateColor="running".equals(stateKey)?GOOD
                :"thermal.residual".equals(stateKey)?HOT
                :"output_full".equals(stateKey)?POWER
                :"no_input".equals(stateKey)?MUTED:CYAN;
        frame(g,tr(stateKey),stateColor);
        if(connections){drawConnections(g);finish(g,mx,my,pt);return;}

        drawSidebar(g,stateKey,stateColor,fe,temp,mode,efficiency,autonomy);
        drawFuelColumn(g,coal,remaining,lava);
        drawModeFooter(g,efficiency,fe);

        if(section==1)drawFuelTab(g,coal,coalTicks,lava,lavaTicks,mode);
        else if(section==2)drawDiagnostics(g,stateKey,stateColor,rate,temp,thermal,dissipation,efficiency,autonomy,fe,count);
        else drawMonitor(g,rate,count,cursor,temp);
        finish(g,mx,my,pt);
    }

    private void drawSidebar(GuiGraphicsExtractor g,String stateKey,int stateColor,int fe,
                             int temp,int mode,int efficiency,int autonomy){
        panelAt(g,6,44,90,144);
        header(g,"thermal.status",12,49);
        row(g,60,tr("status"),tr(stateKey).getString(),stateColor);
        row(g,71,tr("thermal.mode"),tr(modeKey(mode)).getString(),CYAN);
        row(g,82,tr("temperature"),temp+" \u00b0C",temp>=800?HOT:TEXT);
        row(g,93,tr("efficiency"),efficiency+" %",efficiency>=80?GOOD:efficiency>0?POWER:MUTED);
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
        scaled(g,coal+" \u00d7 "+number(3200)+" TU",270,64,.62f,TEXT);
        scaled(g,tr("thermal.burn").getString()+": "+duration(remaining),270,73,.58f,remaining>0?HOT:MUTED);
        bar(g,270,82,108,4,remaining,COAL_TICKS,HOT);

        panelAt(g,264,94,120,46);
        header(g,"lava_fuel",270,99);
        scaled(g,number(lava)+" / "+number(TANK)+" mB",270,114,.62f,TEXT);
        scaled(g,number(lava*24)+" TU",270,123,.58f,LAVA_ENERGY);
        bar(g,270,132,108,4,lava,TANK,LAVA_ENERGY);
    }

    private void drawModeFooter(GuiGraphicsExtractor g,int efficiency,int fe){
        panelAt(g,264,144,120,44);
        header(g,"thermal.mode",270,149);
        scaled(g,fe>=CAPACITY?tr("output_full").getString()
                        :tr("efficiency").getString()+": "+efficiency+" %",
                270,177,.58f,fe>=CAPACITY?POWER:GOOD);
    }

    private void drawMonitor(GuiGraphicsExtractor g,int rate,int count,int cursor,int temp){
        panelAt(g,100,44,160,64);
        modelAt(g,106,45,148,62);

        panelAt(g,100,112,160,26);
        header(g,"generation",106,116);
        CodexTheme.drawScaledBoldText(g,font,decimal(rate)+" FE/t",leftPos+106,topPos+122,1.35f,POWER);
        CodexTheme.drawScaledText(g,font,tr("thermal.ratio").getString(),
                leftPos+208,topPos+128,.55f,MUTED);

        panelAt(g,100,142,160,46);
        scaled(g,tr("history",window*5,"FE/t").getString(),106,146,.64f,TEXT);
        if(count>0){
            QuiGraph.draw(g,leftPos+106,topPos+156,148,22,count,window,
                    i->menu.value(6+Math.floorMod(cursor-count+i,HISTORY))/10,0,120,GOOD);
            int n=Math.min(window,count),sum=0,peak=0;
            for(int j=0;j<n;j++){
                int sample=menu.value(6+Math.floorMod(cursor-1-j,HISTORY));
                sum+=sample;peak=Math.max(peak,sample);
            }
            scaled(g,tr("mean",decimal(sum/(100d*n))).getString(),106,180,.56f,GOOD);
            scaled(g,tr("peak",decimal(peak/100d)).getString(),176,180,.56f,POWER);
        }else{
            scaled(g,tr("thermal.no_history").getString(),106,164,.6f,MUTED);
        }
        scaled(g,temp+" \u00b0C",228,180,.56f,temp>=800?HOT:MUTED);
    }

    private void drawFuelTab(GuiGraphicsExtractor g,int coal,int coalTicks,int lava,int lavaTicks,int mode){
        panelAt(g,100,44,160,144);
        header(g,"fuels",106,49);

        g.item(Items.COAL.getDefaultInstance(),leftPos+106,topPos+60);
        scaled(g,tr("coal_fuel").getString(),126,61,.72f,TEXT);
        scaled(g,coal+" un. \u00b7 "+number(coal*3200)+" TU",126,71,.58f,MUTED);
        scaled(g,tr("thermal.autonomy").getString()+": "+duration(coalTicks),126,80,.58f,TEXT);
        divider(g,92);

        g.item(Items.LAVA_BUCKET.getDefaultInstance(),leftPos+106,topPos+98);
        scaled(g,tr("lava_fuel").getString(),126,99,.72f,TEXT);
        scaled(g,number(lava)+" mB \u00b7 "+number(lava*24)+" TU",126,109,.58f,MUTED);
        scaled(g,tr("thermal.autonomy").getString()+": "+duration(lavaTicks),126,118,.58f,TEXT);
        divider(g,130);

        header(g,"thermal.active",106,135);
        scaled(g,tr(modeKey(mode)).getString()+" \u00b7 "+tr("thermal.mode_desc").getString(),106,146,.6f,CYAN);
        scaled(g,tr("thermal.conversion").getString(),106,158,.58f,MUTED);
        scaled(g,tr("thermal.residual_hint").getString(),106,168,.58f,MUTED);
        scaled(g,tr("thermal.full_hint").getString(),106,178,.58f,MUTED);
    }

    private void drawDiagnostics(GuiGraphicsExtractor g,String stateKey,int stateColor,int rate,int temp,
                                 int thermal,int dissipation,int efficiency,int autonomy,int fe,int count){
        panelAt(g,100,44,160,144);
        header(g,"diagnostics",106,49);
        diag(g,64,tr("status"),tr(stateKey).getString(),stateColor);
        diag(g,76,tr("thermal.mode"),tr(modeKey(menu.value(67))).getString(),CYAN);
        diag(g,88,tr("generation"),rate+" FE/t",POWER);
        diag(g,100,tr("temperature"),temp+" \u00b0C",temp>=800?HOT:TEXT);
        diag(g,112,tr("thermal.thermal_energy"),number(thermal)+" TU",HOT);
        diag(g,124,tr("thermal.dissipation"),dissipation+" TU/t",MUTED);
        diag(g,136,tr("efficiency"),efficiency+" %",efficiency>=80?GOOD:efficiency>0?POWER:MUTED);
        diag(g,148,tr("thermal.autonomy"),duration(autonomy),TEXT);
        diag(g,160,tr("thermal.reserve"),number(fe)+" / "+number(CAPACITY),POWER);
        diag(g,172,tr("thermal.history"),count*5+" s",TEXT);
        scaled(g,tr("thermal.authoritative").getString(),106,181,.52f,IDLE);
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
