package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.MachineProcessingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

/** Panel of the Jaw Crusher. */
public final class MachineProcessingScreen extends QuiProcessScreen<MachineProcessingMenu> {
    public MachineProcessingScreen(MachineProcessingMenu menu,Inventory inv,Component title){
        super(menu,inv,title,ModBlocks.JAW_CRUSHER.get());
    }
    @Override protected void init(){
        super.init();
        tab("crank",null,260,29,124,15,()->false,()->{
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        });
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        if(connections){frame(g,tr("connections"),ACCENT);drawConnections(g);finish(g,mx,my,pt);return;}
        var result=menu.result();
        Component status;
        if(!result.isEmpty())status=Component.translatable("gui.quantumindustries.crusher."+(menu.working()?"crushing_material":"manual_material"),menu.getSlot(0).getItem().getHoverName());
        else if(menu.getSlot(menu.inputCount()).hasItem())status=Component.translatable("gui.quantumindustries.smelter.result_material",menu.getSlot(menu.inputCount()).getItem().getHoverName());
        else status=Component.translatable("gui.quantumindustries.crusher.waiting_input");
        frame(g,tr(menu.working()?"running":"standby"),menu.working()?GOOD:IDLE);
        line(g,status,12,33,235,TEXT,mx,my);
        processLane(g);
        int duration=menu.duration(),progress=menu.progress();
        timeline(g,progress,duration,tr("work",duration),tr("strokes",result.isEmpty()?"—":(duration-progress+6)/7));
        facts(g,tr("work_label"),tr("per_cycle"),tr("output"));
        value(g,progress+" / "+duration,14,172,MECHANICAL);
        value(g,result.isEmpty()?"—":"×"+result.getCount(),145,171,TEXT);
        line(g,result.isEmpty()?tr("standby"):result.getHoverName(),267,171,109,TEXT,mx,my);
        finish(g,mx,my,pt);
    }
}
