package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.MachineProcessingMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

public final class MachineProcessingScreen extends QuiProcessScreen<MachineProcessingMenu> {
    public MachineProcessingScreen(MachineProcessingMenu menu,Inventory inv,Component title){
        super(menu,inv,title,menu.crusher()?ModBlocks.JAW_CRUSHER.get():ModBlocks.ELECTRIC_ALLOY_SMELTER.get());
    }
    @Override protected void init(){
        super.init();
        if(!menu.crusher() && connectionControls(menu.position,true))return;
        if(menu.crusher())tab("crank",null,260,29,124,15,()->false,()->{
            if(minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,0);
        });
    }
    @Override public void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt){
        if(connections){frame(g,tr("connections"),ACCENT);drawConnections(g);finish(g,mx,my,pt);return;}
        var result=menu.result();
        var recipe=menu.recipe();
        boolean crusher=menu.crusher();
        Component status;
        if(!result.isEmpty()){
            status=crusher?Component.translatable("gui.quantumindustries.crusher."+(menu.working()?"crushing_material":"manual_material"),menu.getSlot(0).getItem().getHoverName()):
                    Component.translatable("gui.quantumindustries.smelter."+(menu.working()?"melting":"paused_material"),
                    Component.translatable("gui.quantumindustries.smelter.alloy."+recipe.alloyId()));
        }else if(menu.getSlot(menu.inputCount()).hasItem())status=Component.translatable("gui.quantumindustries.smelter.result_material",menu.getSlot(menu.inputCount()).getItem().getHoverName());
        else status=Component.translatable(crusher?"gui.quantumindustries.crusher.waiting_input":"gui.quantumindustries.smelter.waiting_pair");
        frame(g,tr(menu.working()?"running":"standby"),menu.working()?GOOD:IDLE);
        line(g,status,12,33,crusher?235:360,TEXT,mx,my);
        processLane(g);
        int duration=menu.duration(),progress=menu.progress();
        timeline(g,progress,duration,crusher?tr("work",duration):tr("cycle",duration>0?decimal(duration/20d)+" s":"—"),
                crusher?tr("strokes",result.isEmpty()?"—":(duration-progress+6)/7):
                tr("remaining",menu.working()?decimal((duration-progress)/20d)+" s":"—"));
        facts(g,tr(crusher?"work_label":"energy"),tr("per_cycle"),tr(crusher?"output":"production"));
        if(crusher)value(g,progress+" / "+duration,14,172,MECHANICAL);else energy(g,menu.energy(),menu.capacity());
        value(g,result.isEmpty()?"—":"×"+result.getCount()+(crusher?"":" · "+recipe.totalFe()+" FE"),145,171,TEXT);
        if(crusher)line(g,result.isEmpty()?tr("standby"):result.getHoverName(),267,171,109,TEXT,mx,my);
        else value(g,duration==0?"—":decimal(result.getCount()*1200d/duration)+" / min",267,171,POWER);
        finish(g,mx,my,pt);
    }
}
