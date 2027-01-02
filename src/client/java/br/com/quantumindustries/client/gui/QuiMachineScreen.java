package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.render.MachinePose;
import br.com.quantumindustries.menu.PortConfigurationMenu;
import br.com.quantumindustries.client.codex.CodexTheme;
import br.com.quantumindustries.client.codex.CodexJeiBridge;
import net.minecraft.core.registries.BuiltInRegistries;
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

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;

abstract class QuiMachineScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M> {
    static final int W=416,H=282;
    private final ItemStack icon;
    private final Stage stage;
    private MachinePose preview = MachinePose.IDLE;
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
        if(br.com.quantumindustries.logistics.MachineFaces.physical(machine,medium,face)!=br.com.quantumindustries.logistics.ConnectionMode.NONE)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,br.com.quantumindustries.logistics.MachineFaces.button(medium,face,
                    br.com.quantumindustries.logistics.MachineFaces.next(machine,medium,face),sync));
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
        hideMachineSlots(showing);
        rebuildWidgets();
    }

    final void hideMachineSlots(boolean hidden) {
        if (!(menu instanceof PortConfigurationMenu configurable) || configurable.showingFaces == hidden) return;
        configurable.showingFaces = hidden;
        if (minecraft.gameMode != null && (menu.slots.size() > 36
                || menu instanceof br.com.quantumindustries.menu.ComputerMenu))
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                    hidden ? PortConfigurationMenu.HIDE_MACHINE_SLOTS : PortConfigurationMenu.SHOW_MACHINE_SLOTS);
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
            fitted(g, label, 14, y, 116, 1f, TEXT);
            text(g,fixed==br.com.quantumindustries.logistics.ConnectionMode.NONE?tr("fixed"):switch(current){case PULL->tr("input");case PUSH->tr("output");default->current.label();},135,y,fixed==br.com.quantumindustries.logistics.ConnectionMode.NONE?IDLE:ACCENT);
            if(br.com.quantumindustries.logistics.MachineFaces.compatible(neighbor,medium)){
                var conduit=(br.com.quantumindustries.logistics.ConfigurableConduit)neighbor;
                fitted(g, conduit.connectionMode(face.getOpposite()).label(), 249, y, 103, 1f, MUTED);
            }else value(g,"—",249,y,IDLE);
        }
    }
    QuiMachineScreen(M menu,Inventory inventory,Component title,ItemStack icon) {
        super(menu,inventory,title,W,H);
        this.icon=icon;
        stage=Stage.of(net.minecraft.world.level.block.Block.byItem(icon.getItem()));
        titleLabelY=inventoryLabelY=-10000;
    }
    // Preserve the container's native slot coordinates on small GUI canvases.
    @Override protected void init() {
        super.init();
        var recipes = CodexJeiBridge.process(BuiltInRegistries.ITEM.getKey(icon.getItem()).getPath());
        if (recipes != null) tab("process_recipes", "?", toolX(), recipesY(), 20, 16, () -> false, recipes);
        if(menu instanceof br.com.quantumindustries.menu.PortConfigurationMenu &&
                icon.getItem() instanceof net.minecraft.world.item.BlockItem block &&
                br.com.quantumindustries.item.QuantumGuidebookItem.chapterFor(block.getBlock())!=null)
            tab("codex","book",toolX(),bookY(),20,18,()->false,this::openCodex);
    }
    int toolX() { return 390; }
    int bookY() { return 94; }
    int recipesY() { return 179; }
    /** Part of the panel in use, in panel coordinates. It goes to the middle of the canvas and shrinks only if it does not fit. */
    int areaX() { return 0; }
    int areaY() { return 0; }
    int areaWidth() { return W; }
    int areaHeight() { return H; }
    private int shiftX() { return areaX()+(areaWidth()-W)/2; }
    private int shiftY() { return areaY()+(areaHeight()-H)/2; }
    final float fit() {
        return Math.min(1f, Math.min((width-4f)/areaWidth(),(height-4f)/areaHeight()));
    }
    final double logicalX(double x) { return (x-width/2f)/fit()+width/2f+shiftX(); }
    final double logicalY(double y) { return (y-height/2f)/fit()+height/2f+shiftY(); }
    /** Canvas space taken by the panel. The item list stays out of it. */
    public final net.minecraft.client.renderer.Rect2i occupied() {
        float scale=fit();
        return new net.minecraft.client.renderer.Rect2i(Math.round((leftPos+areaX()-shiftX()-width/2f)*scale+width/2f),
                Math.round((topPos+areaY()-shiftY()-height/2f)*scale+height/2f), Math.round(areaWidth()*scale), Math.round(areaHeight()*scale));
    }
    private net.minecraft.client.input.MouseButtonEvent logical(net.minecraft.client.input.MouseButtonEvent event) {
        return new net.minecraft.client.input.MouseButtonEvent(logicalX(event.x()),logicalY(event.y()),event.buttonInfo());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
        Stage.enter(stage);
        preview = MachinePose.IDLE;
        if (menu instanceof br.com.quantumindustries.menu.PortConfigurationMenu ports
                && minecraft.level != null && minecraft.level.hasChunkAt(ports.position)
                && icon.getItem() instanceof net.minecraft.world.item.BlockItem block
                && minecraft.level.getBlockState(ports.position).is(block.getBlock())) {
            preview = MachinePose.capture(minecraft.level.getBlockEntity(ports.position), partial);
        }
        float scale=fit();
        if(scale>=1f && shiftX()==0 && shiftY()==0){super.extractRenderState(g,mx,my,partial);return;}
        var pose=g.pose();
        pose.pushMatrix();
        pose.translate(width/2f,height/2f).scale(scale).translate(-width/2f-shiftX(),-height/2f-shiftY());
        super.extractRenderState(g,(int)Math.floor(logicalX(mx)),(int)Math.floor(logicalY(my)),partial);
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
        return super.mouseScrolled(logicalX(x),logicalY(y),dx,dy);
    }
    static Component tr(String key,Object... arguments){return Component.translatable("gui.quantumindustries.qui."+key,arguments);}
    String decimal(double number){return String.format(Locale.forLanguageTag(minecraft.getLanguageManager().getSelected().replace('_','-')),"%.1f",number);}
    void text(GuiGraphicsExtractor g,Component label,int x,int y,int color){g.text(font,label,leftPos+x,topPos+y,color,false);}
    void value(GuiGraphicsExtractor g,String label,int x,int y,int color){text(g,Component.literal(label),x,y,color);}
    void fitted(GuiGraphicsExtractor g, Component label, int x, int y, int width, float maxScale, int color) {
        float scale = Math.min(maxScale, width / (float) Math.max(1, font.width(label)));
        CodexTheme.drawScaledText(g, font, label.getString(), leftPos + x,
                topPos + y + Math.round((maxScale - scale) * 4), scale, color);
    }

    void panelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){panel(g,leftPos+x,topPos+y,w,h);}
    void modelAt(GuiGraphicsExtractor g,int x,int y,int w,int h){modelAt(g, x, y, w, h, 25, 22);}
    void modelAt(GuiGraphicsExtractor g, int x, int y, int w, int h, float yaw, float pitch) {
        model(g, icon, leftPos + x, topPos + y, w, h, yaw, pitch, preview);
    }
    void bar(GuiGraphicsExtractor g,int x,int y,int w,int h,int current,int max,int color){meter(g,leftPos+x,topPos+y,w,h,current,max,color);}
    /** Background of a small key. Returns the color of its text. */
    int face(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean active, boolean chosen, boolean hover) {
        return WorkshopTheme.button(g, x, y, w, h, active, chosen, hover);
    }
    void mark(GuiGraphicsExtractor g, String text, int x, int y, int w, int h, int ink) {
        int width = font.width(text);
        float scale = Math.min(1f, (w - 6f) / Math.max(1, width));
        CodexTheme.drawScaledText(g, font, text, x + (w - Math.round(width * scale)) / 2,
                y + (h - Math.round(8 * scale)) / 2, scale, ink);
    }
    Button tab(String key,String symbol,int x,int y,int w,int h,BooleanSupplier selected,Runnable click) {
        Component label=tr(key);
        var widget=new Button(Button.builder(label,b->click.run()).bounds(leftPos+x,topPos+y,w,h)) {
            @Override protected void extractDefaultLabel(net.minecraft.client.gui.ActiveTextCollector collector){}
            @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float pt) {
                int ink = face(g, getX(), getY(), getWidth(), getHeight(),
                        active, selected.getAsBoolean(), isHoveredOrFocused());
                if("book".equals(symbol)){
                    book(g, getX() + 3, getY() + 3);
                    return;
                }
                Component caption=symbol==null?label:Component.literal(symbol);
                mark(g, caption.getString(), getX(), getY(), getWidth(), getHeight(), ink);
            }
        };
        widget.setTooltip(Tooltip.create(label));
        return addRenderableWidget(widget);
    }
    void frame(GuiGraphicsExtractor g,Component status,int stateColor) {
        console(g, leftPos, topPos);
        g.item(icon, leftPos + 9, topPos + 6);
        fitted(g, title, 30, 10, 260, 1f, TEXT);
        lamp(g, leftPos + 311, topPos + 9, stateColor);
        fitted(g, status, 324, 10, 79, 1f, stateColor);
        fitted(g, playerInventoryTitle, 16, 200, 100, .9f, TEXT);
    }
    void labBadge(GuiGraphicsExtractor g, int era) {
        int x = leftPos + 357, y = topPos + 249;
        g.fill(x, y, x + 33, y + 16, 0xff12151b);
        g.fill(x + 1, y + 1, x + 32, y + 15, stage.light);
        g.fill(x + 2, y + 2, x + 31, y + 14, stage.key);
        String label = era == 3 ? "III" : "IV";
        g.text(font, label, x + 17 - font.width(label) / 2, y + 4, 0xffd9e1ea, false);
    }
    void slotFrame(GuiGraphicsExtractor g, int x, int y) { slot(g, leftPos+x, topPos+y); }
    void finish(GuiGraphicsExtractor g,int mx,int my,float pt) {
        for(var slot:menu.slots) if(slot.isActive()) slotFrame(g,slot.x,slot.y);
        drawWidgets(g,mx,my,pt);
    }
    final void drawWidgets(GuiGraphicsExtractor g,int mx,int my,float pt) {
        super.extractContents(g,mx,my,pt);
        extractTooltip(g,mx,my);
    }
}
