package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.PressMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.block.entity.ElectromechanicalPressBlockEntity.*;
import static br.com.quantumindustries.client.gui.QuiTheme.*;

public final class PressScreen extends QuiMachineScreen<PressMenu> {
    private boolean details;
    public PressScreen(PressMenu menu,Inventory inv,Component title){
        super(menu,inv,title,ModBlocks.ELECTROMECHANICAL_PRESS.get().asItem().getDefaultInstance());
    }
    @Override protected void init() {
        super.init();
        if(connectionControls(menu.position,true))return;
        tab("inspect_model","i",390,50,20,18,()->details,()->details=!details);
        tab("process",null,7,28,186,17,()->!details,()->details=false);
        tab("diagnostics",null,197,28,186,17,()->details,()->details=true);
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt) {
        var result=menu.result();
        String state=result.isEmpty()?"no_input":menu.outputBlocked()?"output_full":menu.energy()<ENERGY_PER_TICK?"no_power":"running";
        boolean running=state.equals("running");
        int statusColor=running?GOOD:result.isEmpty()?IDLE:POWER;
        frame(g,tr(state),statusColor);
        if(connections){drawConnections(g);finish(g,mx,my,pt);return;}
        panelAt(g,7,47,124,65);panelAt(g,267,47,117,65);
        text(g,tr("input"),16,55,MUTED);text(g,tr("output"),277,55,MUTED);
        modelAt(g,150,47,98,65);
        value(g,"»",136,78,CYAN);value(g,"»",253,78,CYAN);
        int percent=Math.clamp(100*menu.progress()/menu.duration(),0,100);
        panelAt(g,7,115,377,34);
        text(g,tr("progress"),15,121,TEXT);
        bar(g,15,135,170,9,menu.progress(),menu.duration(),CYAN);
        value(g,percent+"%",189,135,TEXT);
        text(g,tr("cycle",result.isEmpty()?"—":decimal(menu.duration()/20.0)+" s"),236,121,MUTED);
        text(g,tr("remaining",running?decimal((menu.duration()-menu.progress())/20.0)+" s":"—"),236,134,MUTED);
        panelAt(g,7,151,138,36); panelAt(g,148,151,110,36);panelAt(g,261,151,123,36);
        text(g,tr("energy"),14,157,POWER);
        value(g,menu.energy()+" / "+CAPACITY+" FE",14,169,TEXT);
        bar(g,14,179,122,5,menu.energy(),CAPACITY,POWER);
        text(g,tr(details?"cost":"production"),155,157,MUTED);
        value(g,result.isEmpty()?"—":details?menu.duration()*ENERGY_PER_TICK+" FE":result.getCount()*1200/menu.duration()+" / min",155,173,POWER);
        text(g,tr(details?"per_cycle":"status"),268,157,MUTED);
        if(details)value(g,result.isEmpty()?"—":"×"+result.getCount()+" · "+ENERGY_PER_TICK+" FE/t",268,173,TEXT);
        else text(g,tr(state),268,173,statusColor);
        finish(g,mx,my,pt);
    }
}
