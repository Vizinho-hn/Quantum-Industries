package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ElectricSawmillMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.block.entity.ElectricSawmillBlockEntity.*;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class ElectricSawmillScreen extends QuiProcessScreen<ElectricSawmillMenu> {
    public ElectricSawmillScreen(ElectricSawmillMenu menu,Inventory inv,Component title){super(menu,inv,title,ModBlocks.ELECTRIC_SAWMILL.get());}
    @Override protected void init(){super.init();connectionControls(menu.position,true);}
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        if(connections){frame(g,tr("connections"),ACCENT);drawConnections(g);finish(g,mx,my,pt);return;}
        Component status=Component.translatable("gui.quantumindustries.electric_sawmill.state."+menu.stateCode());
        boolean blocked = menu.stateCode() >= 2;
        frame(g, blocked ? status : tr(menu.working() ? "running" : "standby"),
                menu.working() ? GOOD : blocked ? POWER : IDLE);
        line(g,status,12,33,218,TEXT,mx,my);
        line(g,Component.translatable("gui.quantumindustries.electric_sawmill.products", YIELD),
                240,33,139,MUTED,mx,my);
        processLane(g);
        timeline(g,menu.progress(),WORK_TICKS,tr("cycle",decimal(WORK_TICKS/20d)+" s"),
                tr("remaining",menu.working()?decimal((WORK_TICKS-menu.progress())/20d)+" s":"—"));
        facts(g,tr("energy"),tr("production"),tr("per_cycle"));
        energy(g,menu.energy(),CAPACITY);
        line(g,Component.translatable("gui.quantumindustries.electric_sawmill.rate", YIELD * 1200 / WORK_TICKS),
                145,172,106,POWER,mx,my);
        value(g,FE_PER_TICK*WORK_TICKS+" FE",267,172,TEXT);
        int active=menu.activeSlot();
        if(active>=0 && active<4 && menu.getSlot(active).hasItem()){
            var input=menu.getSlot(active).getItem();
            line(g,input.getHoverName(),14,101,112,MUTED,mx,my);
            br.com.quantumindustries.client.MechanicalRecipeCache.all().stream().filter(r->r.accepts(input)).findFirst()
                    .ifPresent(r->line(g,r.result().getHoverName(),272,101,106,MUTED,mx,my));
        }
        text(g,Component.translatable("gui.quantumindustries.electric_sawmill.cost",menu.working()?FE_PER_TICK:0),10,218,POWER);
        var logistics=Component.translatable("gui.quantumindustries.electric_sawmill.logistics",(menu.transportFlags()&1)!=0?"+":"-",(menu.transportFlags()&2)!=0?"+":"-");
        line(g,logistics,10,238,114,MUTED,mx,my);
        finish(g,mx,my,pt);
    }
}
