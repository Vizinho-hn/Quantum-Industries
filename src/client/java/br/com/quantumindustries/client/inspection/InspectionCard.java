package br.com.quantumindustries.client.inspection;

import br.com.quantumindustries.client.gui.QuiTheme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.List;

public final class InspectionCard {
    private InspectionCard() {}
    public static void draw(GuiGraphicsExtractor g,Minecraft game,BlockEntity machine,List<Component> readings) {
        int width=Math.min(206,g.guiWidth()-14);
        var lines=readings.stream().flatMap(t->game.font.split(t,width-16).stream()).toList();
        int height=33+lines.size()*10;
        QuiTheme.panel(g,7,7,width,height);
        g.item(machine.getBlockState().getBlock().asItem().getDefaultInstance(),12,11);
        g.text(game.font,machine.getBlockState().getBlock().getName(),31,15,QuiTheme.TEXT,false);
        g.fill(14,29,width,30,QuiTheme.EDGE);
        int y=34;
        for(var line:lines){g.text(game.font,line,14,y,QuiTheme.MUTED,false);y+=10;}
    }
}
