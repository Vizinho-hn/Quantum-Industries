package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricFurnaceMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.client.gui.QuiTheme.*;
import static br.com.quantumindustries.block.entity.ElectricFurnaceBlockEntity.*;

public final class ElectricFurnaceScreen extends QuiProcessScreen<ElectricFurnaceMenu> {
    public ElectricFurnaceScreen(ElectricFurnaceMenu menu,Inventory inv,Component title){
        super(menu,inv,title,ModBlocks.ELECTRIC_FURNACE.get());
    }
    @Override protected void init(){super.init();connectionControls(menu.position,true);}
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        if(connections){frame(g,tr("connections"),CYAN);drawConnections(g);finish(g,mx,my,pt);return;}
        var state=menu.operatingState();
        boolean working=state.processing();
        frame(g,tr(working?"running":"standby"),working?GOOD:IDLE);
        line(g,state.label(),12,34,170,TEXT,mx,my);
        line(g,Component.translatable(GUI_KEY+(menu.isHeating()?"heater_on":"heater_off")),204,34,177,HOT,mx,my);
        processLane(g);
        int duration=menu.duration();
        timeline(g,menu.progress(),duration,tr("cycle",duration>0?decimal(duration/20d)+" s":"—"),
                tr("remaining",working?decimal((duration-menu.progress())/20d)+" s":"—"));
        facts(g,tr("energy"),tr("temperature"),tr("thermal_flow"));
        energy(g,menu.energy(),CAPACITY);
        value(g,menu.temperatureC()+" / "+menu.requiredTempC()+" °C",145,171,HOT);
        bar(g,145,181,100,5,menu.temperatureC(),menu.maxTempC(),HOT);
        value(g,"+"+menu.heatingRateTu()+" / −"+menu.coolingRateTu()+" TU/t",267,171,COLD);
        text(g,Component.translatable(GUI_KEY+"heater_module"),301,201,MUTED);
        value(g,menu.thermalEnergyTu()+" TU",307,252,HOT);
        value(g,menu.debitedFe()+" FE/t",307,265,POWER);
        if(menu.resistanceMilliOhms()>0){
            value(g,"R  "+decimal(menu.resistanceMilliOhms()/1000d)+" Ω",11,218,MUTED);
            value(g,"U  "+decimal(menu.terminalMilliVolts()/1000d)+" V",11,232,MUTED);
            value(g,"I  "+decimal(menu.currentMilliAmps()/1000d)+" A",11,246,MUTED);
            value(g,"P  "+decimal(menu.powerMilliWatts()/1000d)+" W",11,260,MUTED);
        }
        finish(g,mx,my,pt);
    }
}
