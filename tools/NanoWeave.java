import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Rebuild the quantum knight skins, back flower, equipment layers and icons with java tools/NanoWeave.java. */
public final class NanoWeave {
    private static final String DIR = "src/main/resources/assets/quantumindustries/textures/";
    /** Two painted cells per model pixel, stored at four texels per model pixel. */
    private static final int CELL = 2;
    private static final int INNER = 0x141519, PLATE = 0x24262b, VISOR = 0x0e2c36, GOLD = 0xeab53f, CYAN = 0x43e6ee, EYE = 0x9ffcff;

    /** The colors of one configuration. Plates keep the same shape in all of them. */
    private record Look(String suffix, int inner, int plate, int visor, int gold, int cyan, int eye) {}
    private static final Look[] LOOKS = {
            new Look("",INNER,PLATE,VISOR,GOLD,CYAN,EYE),
            new Look("_water",INNER,PLATE,0x1768ad,GOLD,0x3a8cff,0xd8f4ff),
            new Look("_heat",0x8b919a,0xdadee4,0xe39a1f,GOLD,0xff8426,0xfff3c4),
            new Look("_shield",INNER,PLATE,0x23707c,0xffcf62,0xe4ffff,0xffffff)};

    private static BufferedImage image(int w, int h) {
        return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
    }
    private static int tint(int color, int d) {
        int r=Math.clamp((color>>16&255)+d,0,255), g=Math.clamp((color>>8&255)+d,0,255), b=Math.clamp((color&255)+d,0,255);
        return 0xff000000 | r<<16 | g<<8 | b;
    }
    private static void cell(BufferedImage out, int x, int y, int argb) {
        for (int j=0; j<CELL; j++) for (int i=0; i<CELL; i++) out.setRGB(x*CELL+i,y*CELL+j,argb);
    }

    /* Drawings of the suit. One character is half a model pixel.
       . fabric   k plate   a sleeve   s thick sleeve plate   G gold   V dark glass   E eye   C core
       Halves run from the outside to the centre line and are mirrored. */
    private static final String[] FACE = {
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk",
            "GGGkkkkk","GVVGGkkk","GVVVVGGG","GVVVVVVV",
            "GVVEEEVV","GGGVVVVV","kkGGGVVV","kkkkGVVV",
            "kkkkGVVV","kkkkGVVV","kkkkGVVV","kkkkGVVV"};
    private static final String[] NAPE = {
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk",
            "kkkkkkkk","GGkkkkkk",".GGkkkkk","..GGkkkk",
            "...GGkkk","....GGGG","........","kkkkk...",
            "kkkkkk..","kkkkkk..","kkkkkk..","kkkkkkkk"};
    // From the back of the head to the visor.
    private static final String[] TEMPLE = {
            "kkkkkkkkkkkkkkkk","kkkkkkkkkkkkkkkk","kkkkkkkkkkkkkkkk","kkkkkkkkkkkkkkkk",
            "kkkkkkkkkkkkGGGG","GGkkkkkkkkkGGkkk",".GGkkkkkkGGGkkkk","..GGGGGGGGkkkkkk",
            "............kkkk","kkkkkkk.....kkkk","kkkkkkkk....kkkk","kkkkkkkkk...kkkk",
            "kkkkkkkkk...kkkk","kkkkkkkkk...kkkk","kkkkkkkkkk..kkkk","kkkkkkkkkkkkkkkk"};
    private static final String[] CHEST = {
            "........","........","GGG.....","kkkGG...","kkkkkGGG","kkkkkkkk",
            "kkkkkkCC","kkkkkCCC","GkkkkCCC","GGkkkCCC",".GGkkkCC","..GGkkkk",
            "G..GGkkk","G...GGkk","kG...GGG","kG....GG","kkG.....","kkG.....",
            "kkkG....","kkkG....","kkkkG...","kkkkG...","kkkkGG..","kkkkG..."};
    private static final String[] BACK = {
            "........","kk......","kkkk....","kkkkkkkk","kkkkkkkk","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","Gkkkkkkk","Gkkkkkkk",
            ".Gkkkkkk",".Gkkkkkk","..Gkkkkk","..Gkkkkk","...Gkkkk","...Gkkkk",
            "....Gkkk","G...Gkkk","G....Gkk","G.....GG","G.....GG",".G......"};
    // Shoulder plate, two bracelets and the opening used by the nanites.
    private static final String[] ARM_FRONT = {
            "sssssssG","sssssssG","sssssssG","sssssssG","ssssssGG","sssssGGa",
            "sssGGGaa","GGGGaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","GGGGGGGG","ssssssss","ssssssss",
            "ssssssss","GGGGGGGG","aaaaaaaa","aaaCCaaa","aaaaaaaa","aaaaaaaa"};
    private static final String[] ARM_BACK = {
            "sssssssG","sssssssG","sssssssG","sssssssG","ssssssGG","sssssGGa",
            "sssGGGaa","GGGGaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","GGGGGGGG","ssssssss","ssssssss",
            "ssssssss","GGGGGGGG","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa"};
    private static final String[] ARM_OUTER = {
            "ssssssss","ssssssss","ssssssss","ssssssss","ssssssss","ssssssss",
            "ssssssss","GGGGGGGG","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","GGGGGGGG","ssssssss","ssssssss",
            "ssssssss","GGGGGGGG","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa"};
    private static final String[] ARM_INNER = {
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","aaaaaaaa","aaaaaaaa","GGGGGGGG","aaaaaaaa","aaaaaaaa",
            "aaaaaaaa","GGGGGGGG","aaaaaaaa","aaaaaaaa","aaaaaaaa","aaaaaaaa"};
    private static final String[] LEG_FRONT = {
            "kkkkG...","kkkGG...","kkkG....","kkkG....","kkkG....","kkGG....",
            "kkG.....","kGG.....","GG......","........","kkkkkkkk","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","........","........","GGGGGGGG","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk"};
    private static final String[] LEG_BACK = {
            ".Gkkkkkk",".GGkkkkk","..Gkkkkk","..GGkkkk","...Gkkkk","...GGkkk",
            "....GGkk",".....GGk","......GG","........","........","........",
            "........","........","........","........","GGGGGGGG","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk"};
    private static final String[] LEG_OUTER = {
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","GGGGGGGG","........","kkkkkkkk","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","........","........","GGGGGGGG","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk"};
    private static final String[] LEG_INNER = {
            "........","........","........","........","........","........",
            "........","........","........","........","........","........",
            "........","........","........","........","GGGGGGGG","kkkkkkkk",
            "kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk","kkkkkkkk"};

    private static String[] flipped(String[] art) {
        var out=new String[art.length];
        for (int i=0; i<art.length; i++) out[i]=new StringBuilder(art[i]).reverse().toString();
        return out;
    }
    private static String[] whole(String[] half) {
        var other=flipped(half);
        var out=new String[half.length];
        for (int i=0; i<half.length; i++) out[i]=half[i]+other[i];
        return out;
    }
    // Slim arms lose the two cells beside the outer edge.
    private static String[] narrow(String[] art, int width) {
        if (width==4) return art;
        var out=new String[art.length];
        for (int i=0; i<art.length; i++) out[i]=art[i].charAt(0)+art[i].substring(3);
        return out;
    }
    private static String[] fill(int w, int h, char kind) {
        var out=new String[h];
        java.util.Arrays.fill(out,String.valueOf(kind).repeat(w));
        return out;
    }

    /** The relief stores how far SuitRelief raises each cell, in hundredths of a model pixel, in red. Blue marks its lights. */
    private record Suit(Look look, BufferedImage color, BufferedImage glow, BufferedImage relief) {
        void face(String[] art, int u, int v, int shade, int metal, boolean flat) {
            for (int y=0; y<art.length; y++) for (int x=0; x<art[y].length(); x++) {
                int grain=((x*7+y*13+x*y)%5==0 ? 3 : (x+y*3)%7==0 ? -2 : 0);
                cell(color,u*2+x,v*2+y,tint(look.inner,shade+grain+(y%6==5 ? -4 : 0)));
                char k=art[y].charAt(x);
                int height=flat ? 0 : switch (k) {
                    case 'G' -> metal;
                    case 's' -> 70;
                    case 'C' -> 60;
                    case 'E' -> 5;
                    case 'k' -> 30;
                    case 'a' -> 15;
                    default -> 0;
                };
                relief.setRGB(u*2+x,v*2+y,0xff000000 | height<<16 | (k=='E' || k=='C' ? 255 : 0));
                if (k=='.') continue;
                boolean top=y==0 || art[y-1].charAt(x)!=k, bottom=y==art.length-1 || art[y+1].charAt(x)!=k;
                int argb=switch (k) {
                    case 'G' -> tint(look.gold,shade*2+(top ? 24 : 0)+(bottom ? -26 : 0)+grain*2);
                    case 'V' -> tint(look.visor,shade+(top ? -6 : 0)+((x+y)%9==0 ? 10 : 0));
                    case 'E' -> tint(look.eye,0);
                    case 'C' -> tint(look.cyan,top ? 26 : 0);
                    case 'a' -> tint(look.plate,shade+grain-3);
                    case 's' -> tint(look.plate,shade+grain+(top ? 12 : 2));
                    default -> tint(look.plate,shade+grain+(top ? 15 : bottom ? -9 : 0));
                };
                cell(color,u*2+x,v*2+y,argb);
                if (k=='E' || k=='C') cell(glow,u*2+x,v*2+y,argb);
            }
        }
        /** Faces in player skin order. Flat is the side that touches another limb: -1 right, 1 left. */
        void box(int u, int v, int w, int h, int d, int metal, int flat, char crown, char sole,
                 String[] right, String[] front, String[] left, String[] back) {
            face(fill(w*2,d*2,crown),u+d,v,7,metal,false);
            face(fill(w*2,d*2,sole),u+d+w,v,-6,metal,true);
            face(right,u,v+d,-2,metal,flat<0);
            face(front,u+d,v+d,1,metal,false);
            face(left,u+d+w,v+d,-2,metal,flat>0);
            face(back,u+2*d+w,v+d,0,metal,false);
        }
    }

    private static Suit suit(int width, Look look) {
        var s=new Suit(look,image(256,256),image(256,256),image(128,128));
        s.box(0,0,8,8,8,50,0,'k','.',TEMPLE,whole(FACE),flipped(TEMPLE),whole(NAPE));
        var flank=fill(8,24,'.');
        s.box(16,16,8,12,4,50,0,'.','.',flank,whole(CHEST),flank,whole(BACK));
        var front=narrow(ARM_FRONT,width);
        var back=narrow(ARM_BACK,width);
        s.box(40,16,width,12,4,95,1,'s','a',ARM_OUTER,front,ARM_INNER,flipped(back));
        s.box(32,48,width,12,4,95,-1,'s','a',ARM_INNER,flipped(front),ARM_OUTER,back);
        s.box(0,16,4,12,4,50,1,'.','k',LEG_OUTER,LEG_FRONT,LEG_INNER,flipped(LEG_BACK));
        s.box(16,48,4,12,4,50,-1,'.','k',LEG_INNER,flipped(LEG_FRONT),LEG_OUTER,LEG_BACK);
        return s;
    }

    private static void copy(BufferedImage out, BufferedImage skin, int u, int v, int w, int h) {
        var g=out.createGraphics();
        g.drawImage(skin.getSubimage(u*4,v*4,w*4,h*4),u*4,v*4,null);
        g.dispose();
    }

    /** One box of the back flower or the crest, with a lit upper edge and a dark lower edge on each face. */
    private static void block(BufferedImage color, BufferedImage glow, double u, double v, double w, double h, double d, int ink, boolean light) {
        double[][] faces={{u+d,v,w,d,10},{u+d+w,v,w,d,-18},{u,v+d,d,h,-8},{u+d,v+d,w,h,0},{u+d+w,v+d,d,h,-8},{u+2*d+w,v+d,w,h,4}};
        for (var f : faces) {
            int x0=(int)Math.round(f[0]*4), y0=(int)Math.round(f[1]*4), fw=(int)Math.round(f[2]*4), fh=(int)Math.round(f[3]*4);
            for (int y=0; y<fh; y++) for (int x=0; x<fw; x++) {
                int edge=y<2 || x<2 && fw>6 ? 24 : y>=fh-2 || x>=fw-2 && fw>6 ? -34 : 0;
                int argb=light ? tint(ink,Math.min(x,Math.min(y,Math.min(fw-1-x,fh-1-y)))*9-12) : tint(ink,(int)f[4]+edge);
                color.setRGB(x0+x,y0+y,argb);
                if (light) glow.setRGB(x0+x,y0+y,argb);
            }
        }
    }
    private static void core(Look look) throws Exception {
        var color=image(256,256);
        var glow=image(256,256);
        // Texture origins match NanoSuitModel.ornaments.
        block(color,glow,0,0,3,1,2,look.gold,false);
        block(color,glow,12,0,2,1,3,look.gold,false);
        block(color,glow,24,0,2,.35,1.25,look.gold-0x201408,false);
        block(color,glow,48,0,1.25,.35,2,look.gold-0x201408,false);
        block(color,glow,34,0,1.5,.25,.75,look.cyan,true);
        block(color,glow,56,0,.75,.25,1.5,look.cyan,true);
        block(color,glow,42,0,1,.5,1,look.cyan,true);
        block(color,glow,0,8,4,4,.5,look.gold-0x201408,false);
        block(color,glow,12,8,3,3,1.5,look.cyan,true);
        block(color,glow,24,8,2,2,.5,look.eye,true);
        block(color,glow,0,16,2,1,8,look.plate,false);
        block(color,glow,24,16,1,.5,8.25,look.cyan,true);
        block(color,glow,0,28,2,5,.5,look.plate,false);
        block(color,glow,8,28,1,4.5,.5,look.cyan,true);
        block(color,glow,14,28,2,2.5,.5,look.plate,false);
        block(color,glow,20,28,1,1.25,.5,look.cyan,true);
        // Air bottles and fins of the dive configuration.
        block(color,glow,0,36,1,2,2,look.gold,false);
        block(color,glow,8,36,2,1.75,1.75,look.cyan,true);
        block(color,glow,20,36,.5,5,3,look.plate,false);
        block(color,glow,30,36,.25,4,1,look.cyan,true);
        save(color,"entity/equipment/eclipse_core"+look.suffix);
        save(glow,"entity/equipment/eclipse_core"+look.suffix+"_glow");
    }

    private static void save(BufferedImage art, String name) throws Exception {
        ImageIO.write(art,"png",new File(DIR+name+".png"));
    }

    public static void main(String[] args) throws Exception {
        for (var look : LOOKS) {
            for (int width=3; width<=4; width++) {
                var art=suit(width,look);
                String name="entity/equipment/eclipse_"+(width==4 ? "wide" : "slim");
                save(art.color,name+look.suffix);
                save(art.glow,name+look.suffix+"_glow");
                if (look==LOOKS[0]) save(art.relief,name+"_relief");
            }
            core(look);
        }

        var wide=suit(4,LOOKS[0]);
        // Partial sets and armor stands still use vanilla's mirrored 64 x 32 equipment layout.
        var armor=image(256,128);
        copy(armor,wide.color,0,0,32,16);
        copy(armor,wide.color,16,16,24,16);
        copy(armor,wide.color,40,16,16,16);
        copy(armor,wide.color,0,16,16,16);
        var pants=image(256,128);
        copy(pants,wide.color,0,16,16,16);
        var skin=armor.getSubimage(64,116,96,12);
        pants.createGraphics().drawImage(skin,64,116,null);
        for (int y=64; y<112; y++) for (int x=0; x<64; x++)
            if (y>=80 || x<32 || x>=48) armor.setRGB(x,y,0);
        save(armor,"entity/equipment/humanoid/quantum");
        save(pants,"entity/equipment/humanoid_leggings/quantum");
        icons();
    }

    // Outline, four plate tones and two rim lights of the worn suit.
    private static final int[] CLOTH = {0x0a0b0d, 0x17181c, 0x212328, 0x2c2f35, 0x3a3e46, 0x51565f, 0x767c86};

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
        // Gold brow, two lit eyes and a glass slit down to the chin.
        int[] brow={9,10,11,11,12,12,13,13,13,13};
        for (int y=0; y<brow.length; y++) for (int x=y<4 ? 6 : brow[y]; x<=15; x++) both(helmet,x,12+y,VISOR);
        for (int y=11; y<=16; y++) both(helmet,5,y,GOLD);
        for (int x=5; x<=9; x++) both(helmet,x,11,GOLD+0x141414);
        for (int x=10; x<=12; x++) both(helmet,x,12,GOLD);
        for (int x=13; x<=15; x++) both(helmet,x,13,GOLD+0x141414);
        for (int x=6; x<=11; x++) both(helmet,x,17,GOLD-0x180c00);
        for (int y=18; y<=25; y++) both(helmet,12,y,GOLD-(y>21 ? 0x301c08 : 0));
        for (int x=8; x<=11; x++) both(helmet,x,15,x==8 ? CYAN : EYE);
        for (int y=18; y<=25; y++) for (int x=13; x<=15; x++) both(helmet,x,y,VISOR);
        for (int y=4; y<=10; y++) both(helmet,15,y,CYAN);
        line(helmet,8,11,6,CLOTH[6]);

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
        for (int x=0; x<7; x++) {
            both(chest,9+x,11+x,GOLD+(x%2==0 ? 0x141414 : 0));
            both(chest,9+x,12+x,GOLD-0x301c08);
        }
        for (int y=0; y<7; y++) both(chest,10+y/2,19+y,GOLD-(y>3 ? 0x180c00 : 0));
        for (int x=11; x<=15; x++) both(chest,x,x<13 ? 7 : 8,GOLD);
        for (int y=10; y<=14; y++) both(chest,15,y,y==12 ? EYE : CYAN);
        for (int y=11; y<=13; y++) both(chest,14,y,CYAN);
        for (int x=3; x<=7; x++) both(chest,x,13,GOLD);
        for (int x=2; x<=6; x++) { both(chest,x,18,GOLD); both(chest,x,21,GOLD-0x180c00); }

        var pants=image(32,32);
        flip(pants,6,new int[]{7,7,7,6,6,6,6,6,6,6,6,7,7,7,7,7,7,7,7,8,8,8},
                new int[]{15,15,15,15,15,15,14,14,14,14,14,14,14,14,13,13,13,13,13,13,13,13},.15f,-.2f);
        int[] waist={8,7,7,7};
        volume(pants,3,waist,mirror(waist),.3f);
        line(pants,8,23,4,CLOTH[5]);
        line(pants,9,14,4,CLOTH[6]);
        for (int x=8; x<=13; x++) both(pants,x,5,GOLD);
        line(pants,15,16,4,CYAN);
        for (int y=6; y<=14; y++) both(pants,14-(y-5)*2/3,y,GOLD-(y>11 ? 0x180c00 : 0));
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
        for (int x=6; x<=12; x++) both(boots,x,11,GOLD+(x<9 ? 0x141414 : 0));
        for (int x=3; x<=12; x++) both(boots,x,21,GOLD-(x>9 ? 0x180c00 : 0));
        save(helmet,"item/quantum_helmet");
        save(chest,"item/quantum_chestplate");
        save(pants,"item/quantum_leggings");
        save(boots,"item/quantum_boots");
    }
}
