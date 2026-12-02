package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.codex.CodexTheme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

public final class QuiTheme {
    public static final int TEXT=CodexTheme.TEXT, MUTED=CodexTheme.SUBTEXT, CYAN=CodexTheme.CYAN,
            POWER=CodexTheme.AMBER, GOOD=CodexTheme.EMERALD, HOT=0xffff815d, COLD=0xff64cfff,
            EDGE=0xff52778b, IDLE=0xff96a4af, MECHANICAL=0xffdca36a, GAS=0xffbe9ae8;
    private QuiTheme() {}

    public static void panel(GuiGraphicsExtractor g,int x,int y,int w,int h) {
        CodexTheme.drawPanel(g,x,y,w,h);
    }

    public static void slot(GuiGraphicsExtractor g,int x,int y) {
        g.fill(x-1,y-1,x+17,y+17,0xff496173);
        g.fill(x,y,x+16,y+16,0xff14222e);
        g.fill(x,y,x+16,y+1,0xff08131c);
    }

    public static void meter(GuiGraphicsExtractor g,int x,int y,int w,int h,int value,int maximum,int color) {
        g.fill(x,y,x+w,y+h,EDGE);
        g.fill(x+1,y+1,x+w-1,y+h-1,0xff07141e);
        int filled=maximum<=0?0:(int)Math.clamp((long)value*(w-4)/maximum,0,w-4);
        for(int i=0;i<w-4;i+=6) {
            int length=Math.min(5,w-4-i);
            g.fill(x+2+i,y+2,x+2+i+length,y+h-2,0xff203241);
            int lit=Math.clamp(filled-i,0,length);
            if(lit>0) g.fill(x+2+i,y+2,x+2+i+lit,y+h-2,color);
        }
    }

    public static void model(GuiGraphicsExtractor g,ItemStack item,int x,int y,int w,int h) {
        CodexTheme.drawPreviewStage(g,x,y,w,h);
        var start=g.pose().transformPosition(x+2,y+2,new org.joml.Vector2f());
        var end=g.pose().transformPosition(x+w-2,y+h-2,new org.joml.Vector2f());
        var clip=new net.minecraft.client.gui.navigation.ScreenRectangle(Math.round(start.x),Math.round(start.y),
                Math.max(1,Math.round(end.x-start.x)),Math.max(1,Math.round(end.y-start.y)));
        g.submitPictureInPictureRenderState(new br.com.quantumindustries.client.codex.CodexMachinePreviewState(
                item.getItem(),155f,22f,clip.left(),clip.top(),clip.right(),clip.bottom(),Math.min(clip.width(),clip.height())*.63f,clip));
    }
}
