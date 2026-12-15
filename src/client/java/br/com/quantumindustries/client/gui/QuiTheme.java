package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.client.render.MachinePose;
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

    public static void card(GuiGraphicsExtractor g,int x,int y,int w,int h,int border,int topBg,int bottomBg) {
        if (w <= 2 || h <= 2) return;
        g.fill(x,y,x+w,y+h,border);
        g.fillGradient(x+1,y+1,x+w-1,y+h-1,topBg,bottomBg);
        g.fill(x+1,y+1,x+w-1,y+2,(border & 0x00FFFFFF) | 0x44000000);
    }

    public static void hologramStage(GuiGraphicsExtractor g,int x,int y,int w,int h) {
        card(g,x,y,w,h,0xFF14537A,0xFF0E385A,0xFF09233B);
        int grid=0x223CC8F0;
        for(int gx=x+12;gx<x+w-1;gx+=12) g.fill(gx,y+1,gx+1,y+h-1,grid);
        for(int gy=y+12;gy<y+h-1;gy+=12) g.fill(x+1,gy,x+w-1,gy+1,grid);
    }

    public static void slot(GuiGraphicsExtractor g,int x,int y) {
        g.fill(x-1,y-1,x+17,y+17,0xff496173);
        g.fill(x,y,x+16,y+16,0xff14222e);
        g.fill(x,y,x+16,y+1,0xff08131c);
    }

    public static void meter(GuiGraphicsExtractor g,int x,int y,int w,int h,int value,int maximum,int color) {
        segmentedBar(g,x,y,w,h,value,maximum,EDGE,0xff07141e,0xff203241,color);
    }

    public static void segmentedBar(GuiGraphicsExtractor g,int x,int y,int w,int h,int value,int maximum,
                                    int border,int bg,int emptySeg,int color) {
        if (w <= 4 || h < 3) return;
        int inset = h < 5 ? 1 : 2;
        g.fill(x,y,x+w,y+h,border);
        g.fill(x+1,y+1,x+w-1,y+h-1,bg);
        int filled=maximum<=0?0:(int)Math.clamp((long)value*(w-4)/maximum,0,w-4);
        for(int i=0;i<w-4;i+=6) {
            int length=Math.min(5,w-4-i);
            g.fill(x+2+i,y+inset,x+2+i+length,y+h-inset,emptySeg);
            int lit=Math.clamp(filled-i,0,length);
            if(lit>0) g.fill(x+2+i,y+inset,x+2+i+lit,y+h-inset,color);
        }
    }

    public static void model(GuiGraphicsExtractor g,ItemStack item,int x,int y,int w,int h) {
        model(g,item,x,y,w,h,155f,22f,true);
    }

    public static void model(GuiGraphicsExtractor g,ItemStack item,int x,int y,int w,int h,
                             float yawDeg,float pitchDeg,boolean drawStage) {
        model(g, item, x, y, w, h, yawDeg, pitchDeg, drawStage, MachinePose.IDLE);
    }

    public static void model(GuiGraphicsExtractor g, ItemStack item, int x, int y, int w, int h,
                             float yawDeg, float pitchDeg, boolean drawStage, MachinePose pose) {
        if (drawStage) CodexTheme.drawPreviewStage(g,x,y,w,h);
        var start=g.pose().transformPosition(x+2,y+2,new org.joml.Vector2f());
        var end=g.pose().transformPosition(x+w-2,y+h-2,new org.joml.Vector2f());
        var clip=new net.minecraft.client.gui.navigation.ScreenRectangle(Math.round(start.x),Math.round(start.y),
                Math.max(1,Math.round(end.x-start.x)),Math.max(1,Math.round(end.y-start.y)));
        g.submitPictureInPictureRenderState(new br.com.quantumindustries.client.codex.CodexMachinePreviewState(
                item.getItem(),yawDeg,pitchDeg,pose,clip.left(),clip.top(),clip.right(),clip.bottom(),Math.min(clip.width(),clip.height()) * (pose.extended() ? .42f : .55f),clip));
    }
}
