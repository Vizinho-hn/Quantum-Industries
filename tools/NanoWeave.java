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

    private static void icons() throws Exception {
        var helmet=image(32,32);
        var chest=image(32,32);
        var pants=image(32,32);
        var boots=image(32,32);
        for (int y=0; y<32; y++) for (int x=0; x<32; x++) {
            int edge=Math.min(x,31-x);
            int color=0xff000000 | thread(x,y,edge<7 ? 9 : 18);
            if (y>=4 && y<28 && edge>=(y==4 || y==27 ? 6 : 5))
                helmet.setRGB(x,y,y==16 ? 0xff62f4e2 : y==4 ? 0xff56637a : color);
            if (y>=4 && y<28 && edge>=(y<21 ? 3 : 9) && (y>=7 || edge<12))
                chest.setRGB(x,y,y==19 && edge>=5 && edge<=7 ? 0xff51dfd6 : y==4 ? 0xff56637a : color);
            if (y>=3 && y<29 && edge>=6 && (y<10 || edge<15))
                pants.setRGB(x,y,y==3 ? 0xff56637a : color);
            if (y>=7 && y<26 && edge>=(y<20 ? 6 : 3) && edge<=13)
                boots.setRGB(x,y,y==7 ? 0xff56637a : color);
        }
        save(helmet,"item/quantum_helmet");
        save(chest,"item/quantum_chestplate");
        save(pants,"item/quantum_leggings");
        save(boots,"item/quantum_boots");
    }
}
