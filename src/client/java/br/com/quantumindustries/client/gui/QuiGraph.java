package br.com.quantumindustries.client.gui;

import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class QuiGraph {
    private QuiGraph() {}
    /** Samples are chronological. The empty interval precedes the first known measurement. */
    static void draw(GuiGraphicsExtractor g,int x,int y,int w,int h,int count,int window,
                     IntUnaryOperator sample,int min,int max,int color) {
        g.fill(x,y,x+w,y+h,0xff071822);
        for(int i=0;i<5;i++) {
            int row=y+i*(h-1)/4;
            g.fill(x,row,x+w,row+1,0xff244050);
        }
        for(int i=0;i<=6;i++){
            int col=x+i*(w-1)/6;
            g.fill(col,y,col+1,y+h,0xff193744);
        }
        int previousX=0,previousY=0;
        int shown=Math.min(count,window);
        for(int i=0;i<shown;i++){
            int px=x+(window-shown+i)*(w-1)/(window-1);
            int py=y+h-1-Math.clamp((sample.applyAsInt(count-shown+i)-min)*(h-1)/Math.max(1,max-min),0,h-1);
            if(i==0)g.fill(px,py,px+1,py+1,color);
            else {
                for(int j=previousX+1;j<=px;j++){
                    int height=previousY+(py-previousY)*(j-previousX)/(px-previousX);
                    int last=previousY+(py-previousY)*(j-1-previousX)/(px-previousX);
                    g.fill(j,Math.min(last,height),j+1,Math.max(last,height)+1,color);
                }
            }
            previousX=px;previousY=py;
        }
    }
}
