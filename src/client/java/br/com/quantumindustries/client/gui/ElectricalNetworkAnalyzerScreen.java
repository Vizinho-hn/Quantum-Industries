package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.inspection.ClientInspectionCache;
import br.com.quantumindustries.menu.ElectricalNetworkAnalyzerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.Locale;

public final class ElectricalNetworkAnalyzerScreen extends AbstractContainerScreen<ElectricalNetworkAnalyzerMenu>{
    private static final int FG=WorkshopTheme.TEXT, MUTED=WorkshopTheme.MUTED, COPPER=0xffd99866, GREEN=WorkshopTheme.GOOD,
            GOLD=WorkshopTheme.POWER, RED=WorkshopTheme.HOT, BLUE=WorkshopTheme.COLD, DARK=0xff1a2029;
    private static final int PLOT=142, MAP_X=212, MAP_Y=83, CABLES=177,ROW=9;
    public ElectricalNetworkAnalyzerScreen(ElectricalNetworkAnalyzerMenu menu,Inventory inv,Component title){
        super(menu,inv,title,328,238);titleLabelY=inventoryLabelY=-10000;
    }
    private void box(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){
        if(w>0&&h>0)g.fill(leftPos+x,topPos+y,leftPos+x+w,topPos+y+h,c);
    }
    private void text(GuiGraphicsExtractor g,Component t,int x,int y,int c){g.text(font,t,leftPos+x,topPos+y,c,false);}
    /** Shrinks a line that would leave its panel. */
    private void line(GuiGraphicsExtractor g,Component t,int x,int y,int width,int c){
        int length=font.width(t);
        if(length<=width)text(g,t,x,y,c);
        else br.com.quantumindustries.client.codex.CodexTheme.drawScaledText(g,font,t.getString(),leftPos+x,topPos+y+1,width/(float)length,c);
    }
    private Component tr(String key,Object... args){return Component.translatable("gui.quantumindustries.network_analyzer."+key,args);}
    private String rate(int perSecond){return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),"%.2f",perSecond/20.0);}
    private String compact(long value){
        if(value<100_000)return Long.toString(value);
        double unit=value>=1_000_000_000?1e9:value>=1_000_000?1e6:1e3;
        return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),
                unit==1e3?"%.1fk":unit==1e6?"%.2fM":"%.2fG",value/unit);
    }
    private int cableColor(int utilization){return utilization>=100?RED:utilization>=85?GOLD:utilization>0?COPPER:0xFF66717E;}
    private void plot(GuiGraphicsExtractor g,int channel,int max,int color){
        int lastX=0,lastY=0;
        for(int i=0;i<menu.count();i++){
            int x=14+(ElectricalNetworkAnalyzerMenu.HISTORY-menu.count()+i)*149/(ElectricalNetworkAnalyzerMenu.HISTORY-1);
            int y=PLOT-(int)Math.min(57,(long)menu.history(channel,i)*57/Math.max(1,max));
            if(i>0){
                for(int px=lastX;px<=x;px++){
                    int py=lastY+(y-lastY)*(px-lastX)/Math.max(1,x-lastX);
                    box(g,px,py,1,1,color);
                }
                box(g,x,Math.min(y,lastY),1,Math.abs(y-lastY)+1,color);
            }else box(g,x,y,1,1,color);
            lastX=x;lastY=y;
        }
    }
    private void map(GuiGraphicsExtractor g){
        box(g,MAP_X,MAP_Y,99,99,DARK);
        // Project only actual sampled nodes onto XZ, not inferred edges.
        // Draw busier conductors last, then endpoint markers.
        for(int pass=0;pass<4;pass++){
            for(int i=0;i<Math.clamp(menu.value(13),0,128);i++){
                int style=menu.mapStyle(i),p=menu.mapPosition(i);
                int category=style==101?3:style>=85?2:style>0?1:0;
                if(category!=pass)continue;
                int x=MAP_X+3*(p/64),y=MAP_Y+3*(p%64);
                if(style==101)box(g,x,y,3,3,BLUE);else box(g,x,y,3,3,cableColor(style));
            }
        }
        box(g,MAP_X+16*3,MAP_Y+16*3,3,3,0xFFF5F0E6);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        Stage.enter(br.com.quantumindustries.core.ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get());
        Stage.current().window(g,leftPos,topPos,328,238);
        for(int[] well:new int[][]{{8,26,312,39},{8,68,190,91},{8,162,190,68},{203,68,117,162}})
            WorkshopTheme.panel(g,leftPos+well[0],topPos+well[1],well[2],well[3]);
        g.item(br.com.quantumindustries.core.ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get().asItem().getDefaultInstance(),leftPos+9,topPos+6);
        boolean linked=menu.value(0)!=0,whole=linked&&menu.value(1)==0;
        var state=tr(!linked?"disconnected":whole?"connected":"partial");
        int stateWidth=Math.min(130,font.width(state));
        line(g,title,30,10,274-stateWidth,FG);
        line(g,state,316-stateWidth,10,130,whole?GREEN:GOLD);
        line(g,tr("injected",rate(menu.value(6))),14,31,148,GREEN);
        line(g,tr("delivered",rate(menu.value(7))),168,31,148,BLUE);
        line(g,tr("loss",rate(menu.value(8))),14,42,148,RED);
        line(g,tr("storage",compact(menu.stored()),compact(menu.capacity())),168,42,148,FG);
        line(g,tr("counts",menu.value(2),menu.value(3)),14,53,148,FG);
        line(g,tr("saturated",menu.value(9)),168,53,148,menu.value(9)>0?RED:FG);
        int max=20;
        for(int i=0;i<menu.count();i++)for(int c=0;c<3;c++)max=Math.max(max,menu.history(c,i));
        line(g,tr("history"),14,73,176,FG);
        for(int j=0;j<4;j++)box(g,14,PLOT-57+19*j,150,1,DARK);
        plot(g,0,max,GREEN);plot(g,1,max,BLUE);plot(g,2,max,RED);
        line(g,Component.literal("0 – "+rate(max)+" FE/t"),14,147,176,MUTED);
        line(g,tr("map"),209,73,106,FG);map(g);
        line(g,tr("map_legend"),209,187,106,MUTED);
        line(g,tr("map_cable"),209,197,106,COPPER);
        line(g,tr("map_endpoint"),209,207,106,BLUE);
        line(g,tr("map_hot"),209,217,106,RED);
        line(g,tr("bottlenecks"),14,166,176,FG);
        Component lossTooltip=null;
        for(int i=0;i<Math.clamp(menu.value(12),0,ElectricalNetworkAnalyzerMenu.TOP);i++){
            int peak=menu.top(i,3),limit=menu.top(i,4);
            int util=limit>0?(int)Math.clamp(100L*peak/limit,0,100):0;
            int y=CABLES+ROW*i;
            text(g,Component.literal(menu.top(i,0)+","+menu.top(i,1)+","+menu.top(i,2)),14,y,MUTED);
            line(g,Component.literal(compact(peak)+"/"+compact(limit)+" FE/t"),82,y,73,cableColor(util));
            box(g,158,y+1,36,6,DARK);box(g,158,y+1,36*util/100,6,cableColor(util));
            if(mx>=leftPos+14&&mx<leftPos+194&&my>=topPos+y&&my<topPos+y+ROW){
                var loss=menu.cableLoss(i);
                lossTooltip=loss==null?Component.translatable("gui.quantumindustries.cable.loss_pending")
                        :ClientInspectionCache.cableLossText(loss);
            }
        }
        super.extractContents(g,mx,my,pt);extractTooltip(g,mx,my);
        if(lossTooltip!=null)g.setTooltipForNextFrame(lossTooltip,mx,my);
    }
}
