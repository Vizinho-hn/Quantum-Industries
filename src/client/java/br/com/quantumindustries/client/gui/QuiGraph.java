package br.com.quantumindustries.client.gui;

import java.util.function.IntUnaryOperator;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class QuiGraph {
    private QuiGraph() {}
    /** Samples are chronological. The empty interval precedes the first known measurement. */
    static void draw(GuiGraphicsExtractor g,int x,int y,int w,int h,int count,int window,
                     IntUnaryOperator sample,int min,int max,int color) {
        int bg=0xFF072220;
        int hGrid=0x4446BE82;
        int vGrid=0x22307860;
        int area=(color & 0x00FFFFFF) | 0x58000000;
        g.fill(x,y,x+w,y+h,bg);
        for(int i=0;i<5;i++) {
            int row=y+i*(h-1)/4;
            g.fill(x,row,x+w,row+1,hGrid);
        }
        for(int i=0;i<=6;i++){
            int col=x+i*(w-1)/6;
            g.fill(col,y,col+1,y+h,vGrid);
        }
        int previousX=0,previousY=0;
        int shown=Math.min(count,window);
        int range=Math.max(1,max-min);
        for(int i=0;i<shown;i++){
            int px=x+(window-shown+i)*(w-1)/Math.max(1,window-1);
            int py=y+h-1-Math.clamp((sample.applyAsInt(count-shown+i)-min)*(h-1)/range,0,h-1);
            if(i==0){
                g.fill(px,py,px+1,y+h,area);
                g.fill(px,py,px+1,Math.min(y+h,py+2),color);
            }else {
                int span=Math.max(1,px-previousX);
                for(int j=previousX+1;j<=px;j++){
                    int height=previousY+(py-previousY)*(j-previousX)/span;
                    int last=previousY+(py-previousY)*(j-1-previousX)/span;
                    int top=Math.min(last,height);
                    int bot=Math.max(last,height);
                    g.fill(j,top,j+1,y+h,area);
                    g.fill(j,top,j+1,Math.min(y+h,bot+2),color);
                }
            }
            previousX=px;previousY=py;
        }
        if(shown>0){
            g.fill(Math.max(x,previousX-1),Math.max(y,previousY-1),
                    Math.min(x+w,previousX+2),Math.min(y+h,previousY+2),0xFFFFFFFF);
            g.fill(previousX,previousY,previousX+1,previousY+1,color);
        }
    }
}
