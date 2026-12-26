import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Rebuild the original woven player skins, equipment layers and icons with java tools/NanoWeave.java. */
public final class NanoWeave {
    private static final String DIR = "src/main/resources/assets/quantumindustries/textures/";
    private static final int SCALE = 4;
    private static final int[] TWILL = {-5, -3, 1, 4, 5, 3, 0, -3};
    private static final int[] GLASS = {0x192433, 0x17323f, 0x195365, 0x23828c, 0x36abb1, 0x4eddd5};
    private static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }

    // A repeating diagonal rib with a finer alternating thread. No borders around the joints.
    private static int thread(int x, int y, int shade) {
        int t = TWILL[(x+y)&7] + (((x-y)&2)==0 ? 1 : -1) + shade;
        return ((28+t)<<16) | ((33+t)<<8) | (46+t);
    }

    private static void fabric(BufferedImage out, int u, int v, int w, int h, int shade) {
        for (int y=0; y<h*SCALE; y++) {
            for (int x=0; x<w*SCALE; x++) {
                int edge = Math.min(x, w*SCALE-1-x);
                int tone = shade + (edge==0 ? -3 : edge==1 ? 2 : 0);
                out.setRGB(u*SCALE+x, v*SCALE+y, 0xff000000 | thread(x,y,tone));
            }
        }
    }

    private static void wrap(BufferedImage out, int u, int v, int w, int h, int d) {
        fabric(out,u+d,v,w,d,4);
        fabric(out,u+d+w,v,w,d,-6);
        fabric(out,u,v+d,d,h,-3);
        fabric(out,u+d,v+d,w,h,0);
        fabric(out,u+d+w,v+d,d,h,-3);
        fabric(out,u+2*d+w,v+d,w,h,-1);
    }

    private static void head(BufferedImage out) {
        wrap(out,0,0,8,8,8);
        for (int x=0; x<96; x++) {
            int distance = Math.max(0,Math.max(32-x,x-63));
            int color = distance==0 ? 0x62f4e2 : GLASS[Math.max(0,5-distance/4)];
            out.setRGB(x,49,0xff000000 | color);
        }
    }

    private static void arm(BufferedImage out, int u, int v, int width) {
        wrap(out,u,v,width,12,4);
        int center=(u+4)*SCALE+width*2;
        for (int x=center-3; x<center+3; x++) out.setRGB(x,v*SCALE+58,0xff51dfd6);
    }

    private static BufferedImage suit(int width) {
        BufferedImage out=image(256,256);
        head(out);
        wrap(out,16,16,8,12,4);
        arm(out,40,16,width);
        arm(out,32,48,width);
        wrap(out,0,16,4,12,4);
        wrap(out,16,48,4,12,4);
        return out;
    }

    private static void save(BufferedImage art, String name) throws Exception {
        ImageIO.write(art,"png",new File(DIR+name+".png"));
    }

    public static void main(String[] args) throws Exception {
        var wide=suit(4);
        save(wide,"entity/equipment/eclipse_wide");
        save(suit(3),"entity/equipment/eclipse_slim");

        // Partial sets and armor stands still use vanilla's mirrored 64 x 32 equipment layout.
        var armor=wide.getSubimage(0,0,256,128);
        var pants=image(256,128);
        wrap(pants,0,16,4,12,4);
        fabric(pants,16,29,24,3,-2);
        for (int y=64; y<112; y++) for (int x=0; x<64; x++) {
            if (y>=80 || x<32 || x>=48) armor.setRGB(x,y,0);
        }
        save(armor,"entity/equipment/humanoid/quantum");
        save(pants,"entity/equipment/humanoid_leggings/quantum");
        icons();
    }

    // Outline, four fabric tones and two rim lights, all inside the hue of the worn suit.
    private static final int[] CLOTH = {0x0c1018, 0x171d28, 0x202838, 0x2c364a, 0x3b485f, 0x52637f, 0x7c91b0};

    /** One padded volume, lit from the upper left. Each row runs from left[y] to right[y]. */
    private static void volume(BufferedImage out, int top, int[] left, int[] right, float shade) {
        int rows=left.length;
        for (int i=0; i<rows; i++) for (int x=left[i]; x<=right[i]; x++) {
            float across=(x-left[i]+.5f)/(right[i]-left[i]+1);
            float down=(i+.5f)/rows;
            float light=1-Math.abs(across-.34f)*1.7f-down*.45f+shade;
            int y=top+i;
            int tone=2+Math.round(light*2.6f+(((x+y)&3)==0 ? -.45f : ((x+y)&3)==2 ? .2f : 0));
            boolean lit=i==0 || x==left[i] || x<left[i-1] || x>right[i-1];
            boolean dark=i==rows-1 || x==right[i] || x<left[i+1] || x>right[i+1];
            int color=dark ? CLOTH[0] : lit ? CLOTH[1] : CLOTH[Math.clamp(tone,1,5)];
            out.setRGB(x,y,0xff000000 | color);
        }
    }

    private static int[] mirror(int[] left) {
        var right=new int[left.length];
        for (int i=0; i<left.length; i++) right[i]=31-left[i];
        return right;
    }

    private static void line(BufferedImage out, int x0, int x1, int y, int color) {
        for (int x=x0; x<=x1; x++) if (out.getRGB(x,y)!=0) out.setRGB(x,y,0xff000000 | color);
    }

    private static void both(BufferedImage out, int x, int y, int color) {
        line(out,x,x,y,color);
        line(out,31-x,31-x,y,color);
    }

    private static BufferedImage flip(BufferedImage out, int top, int[] left, int[] right, float leftShade, float rightShade) {
        volume(out,top,left,right,leftShade);
        volume(out,top,mirror(right),mirror(left),rightShade);
        return out;
    }

    private static void icons() throws Exception {
        var helmet=image(32,32);
        int[] dome={11,9,7,6,5,5,4,4,4,4,4,4,4,4,4,5,5,5,6,7,8,9,10};
        volume(helmet,4,dome,mirror(dome),.25f);
        // The visor glow runs right round the head, so it stays bright at the temples.
        for (int y=13; y<=18; y++) line(helmet,5,26,y,y==13 || y==18 ? CLOTH[0] : 0x0f2733);
        line(helmet,5,26,15,0x62f4e2);
        line(helmet,8,17,15,0xc9fff6);
        line(helmet,5,26,16,0x23828c);
        line(helmet,6,25,17,0x17434f);
        line(helmet,7,13,14,0x2b6f7d);
        for (int y=19; y<=24; y++) both(helmet,9+(y-19)/2,y,CLOTH[1]);
        for (int y=5; y<=12; y++) line(helmet,16,16,y,CLOTH[2]);
        line(helmet,10,14,6,CLOTH[6]);
        line(helmet,8,10,7,CLOTH[6]);
        line(helmet,12,19,24,CLOTH[4]);

        var chest=image(32,32);
        flip(chest,6,new int[]{5,4,3,3,2,2,2,2,1,1,1,1,1,1,1,1,2},
                new int[]{9,9,9,9,8,8,8,8,7,7,7,7,6,6,6,6,5},.1f,-.35f);
        int[] body={11,9,8,8,8,8,8,8,8,9,9,9,10,10,10,10,10,10,9,9,9,9,9};
        volume(chest,4,body,mirror(body),.15f);
        line(chest,12,19,4,CLOTH[5]);
        line(chest,13,18,5,CLOTH[0]);
        line(chest,14,17,6,CLOTH[1]);
        for (int x=0; x<6; x++) both(chest,15-x,12+(x<2 ? 1 : x<5 ? 0 : -1),CLOTH[1]);
        for (int y=7; y<=23; y++) line(chest,16,16,y,CLOTH[1]);
        for (int y=16; y<=22; y+=3) line(chest,13,18,y,CLOTH[2]);
        line(chest,10,13,8,CLOTH[6]);
        line(chest,4,6,8,CLOTH[6]);
        line(chest,10,21,24,CLOTH[4]);
        line(chest,2,5,19,0x51dfd6);
        line(chest,2,3,19,0xc9fff6);
        line(chest,2,5,20,0x195365);
        line(chest,26,29,19,0x51dfd6);
        line(chest,26,29,20,0x195365);

        var pants=image(32,32);
        flip(pants,6,new int[]{7,7,7,6,6,6,6,6,6,6,6,7,7,7,7,7,7,7,7,8,8,8},
                new int[]{15,15,15,15,15,15,14,14,14,14,14,14,14,14,13,13,13,13,13,13,13,13},.15f,-.2f);
        int[] waist={8,7,7,7};
        volume(pants,3,waist,mirror(waist),.3f);
        line(pants,8,23,4,CLOTH[5]);
        line(pants,9,14,4,CLOTH[6]);
        line(pants,15,16,4,0x51dfd6);
        for (int x=8; x<=12; x++) both(pants,x,16+(x==8 || x==12 ? 1 : 0),CLOTH[1]);
        for (int x=9; x<=11; x++) both(pants,x,19,CLOTH[1]);
        line(pants,9,11,17,CLOTH[5]);
        line(pants,20,22,17,CLOTH[4]);

        var boots=image(32,32);
        flip(boots,7,new int[]{6,6,6,6,6,6,6,6,6,6,5,4,3,3,2,2,2,2},
                new int[]{12,12,12,12,12,12,12,12,12,13,13,13,13,13,13,13,13,13},.2f,-.15f);
        for (int x=7; x<=11; x++) {
            both(boots,x,8,CLOTH[5]);
            both(boots,x,13,CLOTH[1]);
            both(boots,x,16,CLOTH[1]);
        }
        for (int x=3; x<=12; x++) both(boots,x,22,CLOTH[4]);
        for (int x=3; x<=12; x++) both(boots,x,23,CLOTH[2]);
        line(boots,4,6,19,CLOTH[6]);
        save(helmet,"item/quantum_helmet");
        save(chest,"item/quantum_chestplate");
        save(pants,"item/quantum_leggings");
        save(boots,"item/quantum_boots");
    }
}
