package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.Locale;
import java.util.function.BooleanSupplier;

import static br.com.quantumindustries.client.gui.QuiTheme.*;

abstract class QuiMachineScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int W=416,H=282;
    private final ItemStack icon;
    boolean connections;
    private boolean sync;
    private br.com.quantumindustries.logistics.MachineFaces.Medium medium=br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY;
    private net.minecraft.core.BlockPos position;
    private net.minecraft.core.Direction[] faces() {
        var state=minecraft.level.getBlockState(position);
        var facing=state.getValueOrElse(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH);
        return new net.minecraft.core.Direction[]{facing,facing.getOpposite(),facing.getClockWise(),facing.getCounterClockWise(),net.minecraft.core.Direction.UP,net.minecraft.core.Direction.DOWN};
    }
    private void changeFace(int side) {
        var machine=minecraft.level.getBlockEntity(position);
        if(!(machine instanceof br.com.quantumindustries.logistics.MachineFaces.Owner)||minecraft.gameMode==null)return;
        var face=faces()[side];
        var physical=br.com.quantumindustries.logistics.MachineFaces.physical(machine,medium,face);
        var current=br.com.quantumindustries.logistics.MachineFaces.effective(machine,medium,face);
        var next=physical==br.com.quantumindustries.logistics.ConnectionMode.AUTO?current.next():
                current==br.com.quantumindustries.logistics.ConnectionMode.NONE?physical:br.com.quantumindustries.logistics.ConnectionMode.NONE;
        if(physical!=br.com.quantumindustries.logistics.ConnectionMode.NONE)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,br.com.quantumindustries.logistics.MachineFaces.button(medium,face,next,sync));
    }
    boolean connectionControls(net.minecraft.core.BlockPos pos,boolean items) {
        position=pos;
        tab("connections","⇄",390,72,20,18,()->connections,()->showConnections(!connections));
        if(!connections)return false;
        tab("energy",null,12,32,86,16,()->medium==br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY,()->medium=br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY);
        if(items)tab("items",null,102,32,80,16,()->medium==br.com.quantumindustries.logistics.MachineFaces.Medium.ITEMS,()->medium=br.com.quantumindustries.logistics.MachineFaces.Medium.ITEMS);
        tab("sync",null,204,32,174,16,()->sync,()->sync=!sync);
        for(int i=0;i<6;i++){
            int side=i;
            tab("change","›",357,62+i*20,19,16,()->false,()->changeFace(side));
        }
        return true;
    }
    void showConnections(boolean showing) {
        if (connections == showing) return;
        connections = showing;
        if (menu instanceof br.com.quantumindustries.menu.PortConfigurationMenu configurable) configurable.showingFaces = showing;
        rebuildWidgets();
    }

    void openCodex() {
        if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                br.com.quantumindustries.menu.PortConfigurationMenu.OPEN_CODEX);
    }
    void drawConnections(GuiGraphicsExtractor g){
        panelAt(g,5,27,380,162);
        var machine=minecraft.level.getBlockEntity(position);
        if(!(machine instanceof br.com.quantumindustries.logistics.MachineFaces.Owner))return;
        var sides=faces();
        String[] relative={"front","back","left","right","top","bottom"};
        text(g,tr("face"),14,51,MUTED);text(g,tr("port"),135,51,MUTED);text(g,tr("adjacent"),249,51,MUTED);
        for(int i=0;i<sides.length;i++){
            var face=sides[i];
            var neighbor=minecraft.level.getBlockEntity(position.relative(face));
            var fixed=br.com.quantumindustries.logistics.MachineFaces.physical(machine,medium,face);
            var current=br.com.quantumindustries.logistics.MachineFaces.effective(machine,medium,face);
            int y=66+i*20;
            var label=tr(relative[i]).copy();
            if(face.getAxis().isHorizontal())label.append(" · ").append(Component.translatable("gui.quantumindustries.connection.face."+face.getName()));
            text(g,label,14,y,TEXT);
            text(g,fixed==br.com.quantumindustries.logistics.ConnectionMode.NONE?tr("fixed"):switch(current){case PULL->tr("input");case PUSH->tr("output");default->current.label();},135,y,fixed==br.com.quantumindustries.logistics.ConnectionMode.NONE?IDLE:CYAN);
            if(br.com.quantumindustries.logistics.MachineFaces.compatible(neighbor,medium)){
                var conduit=(br.com.quantumindustries.logistics.ConfigurableConduit)neighbor;
                text(g,conduit.connectionMode(face.getOpposite()).label(),249,y,MUTED);
            }else value(g,"—",249,y,IDLE);
        }
    }
    QuiMachineScreen(M menu,Inventory inventory,Component title,ItemStack icon) {
        super(menu,inventory,title,W,H);
        this.icon=icon;
        titleLabelY=inventoryLabelY=-10000;
    }
    // Preserve the container's native slot coordinates on small GUI canvases.
    @Override protected void init() {
        super.init();
        if(menu instanceof br.com.quantumindustries.menu.PortConfigurationMenu &&
                icon.getItem() instanceof net.minecraft.world.item.BlockItem block &&
                br.com.quantumindustries.item.QuantumGuidebookItem.chapterFor(block.getBlock())!=null)
            tab("codex","book",390,94,20,18,()->false,this::openCodex);
    }
    private float fit() {
        return Math.min(1f, Math.min((width-4f)/W,(height-4f)/H));
    }
    private double logical(double coordinate, int extent) {
        return (coordinate-extent/2f)/fit()+extent/2f;
    }
    private net.minecraft.client.input.MouseButtonEvent logical(net.minecraft.client.input.MouseButtonEvent event) {
        return new net.minecraft.client.input.MouseButtonEvent(logical(event.x(),width),logical(event.y(),height),event.buttonInfo());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
        float scale=fit();
        if(scale>=1f){super.extractRenderState(g,mx,my,partial);return;}
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(width/2f,height/2f).scale(scale).translate(-width/2f,-height/2f);
        super.extractRenderState(g,(int)Math.floor(logical(mx,width)),(int)Math.floor(logical(my,height)),partial);
        pose.popMatrix();
    }
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice) {
        return super.mouseClicked(logical(event),twice);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        return super.mouseReleased(logical(event));
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy) {
        return super.mouseDragged(logical(event),dx/fit(),dy/fit());
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        return super.mouseScrolled(logical(x,width),logical(y,height),dx,dy);
    }
    static Component tr(String key,Object... arguments){return Component.translatable("gui.quantumindustries.qui."+key,arguments);}
    String decimal(double number){return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),"%.1f",number);}
    void text(GuiGraphicsExtractor g,Component label,int x,int y,int color){g.text(font,label,leftPos+x,topPos+y,color,false);}
    void value(GuiGraphicsExtractor g,String label,int x,int y,int color){text(g,Component.literal(label),x,y,color);}
    void panelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){panel(g,leftPos+x,topPos+y,w,h);}
    void modelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){model(g,icon,leftPos+x,topPos+y,w,h);}
    void bar(GuiGraphicsExtractor g,int x,int y,int w,int h,int current,int max,int color){meter(g,leftPos+x,topPos+y,w,h,current,max,color);}
    void tab(String key,String symbol,int x,int y,int w,int h,BooleanSupplier selected,Runnable click) {
        Component label=tr(key);
        var widget=new Button(Button.builder(label,b->click.run()).bounds(leftPos+x,topPos+y,w,h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector){}
            @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt) {
                CodexTheme.drawTab(g,getX(),getY(),getWidth(),getHeight(),selected.getAsBoolean(),isHoveredOrFocused());
                if("book".equals(symbol)){
                    CodexTheme.drawIcon(g,CodexTheme.ICON_BOOK,getX()+4,getY()+3,12);
                    return;
                }
                Component caption=symbol==null?label:Component.literal(symbol);
                g.text(font,caption,getX()+(getWidth()-font.width(caption))/2,getY()+(getHeight()-8)/2,TEXT,false);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        addRenderableWidget(widget);
    }
    void frame(GuiGraphicsExtractor g,Component status,int stateColor) {
        panelAt(g,0,0,W,H);
        panelAt(g,2,2,W-4,24);
        g.fill(leftPos+8,topPos+11,leftPos+13,topPos+16,CYAN);
        g.fill(leftPos+15,topPos+6,leftPos+20,topPos+11,POWER);
        g.fill(leftPos+15,topPos+17,leftPos+20,topPos+22,CYAN);
        CodexTheme.drawScaledText(g,font,"QUANTUM INDUSTRIES",leftPos+25,topPos+10,.85f,MUTED);
        CodexTheme.drawEraPill(g,leftPos+120,topPos+4,184,20);
        g.item(icon,leftPos+124,topPos+6);
        float titleScale=Math.min(1f,151f/Math.max(1,font.width(title)));
        CodexTheme.drawScaledText(g,font,title.getString(),leftPos+146,topPos+10,titleScale,TEXT);
        panelAt(g,308,4,100,20);
        g.fill(leftPos+314,topPos+11,leftPos+318,topPos+15,stateColor);
        text(g,status,322,10,stateColor);
        panelAt(g,3,191,410,88);
        text(g,playerInventoryTitle,11,199,MUTED);
    }
    void finish(GuiGraphicsExtractor g,int mx,int my,float pt) {
        for(var slot:menu.slots) if(slot.isActive()) slot(g,leftPos+slot.x,topPos+slot.y);
        super.extractContents(g,mx,my,pt);
        extractTooltip(g,mx,my);
    }
}
