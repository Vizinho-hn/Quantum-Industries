import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import java.util.Random;

import static java.lang.Math.*;

/** Offline artwork source. Run java tools/StellarAtlas.java from the project root. */
public final class StellarAtlas {
    private static final BufferedImage SHEET = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);

    private static double clamp(double n) { return max(0, min(1, n)); }
    private static double smooth(double t) { t = clamp(t); return t*t*(3-2*t); }
    private static double mix(double a, double b, double k) { return a + (b-a)*k; }
    private static double hash(int i, int j) {
        int v = i*0x4b1d1bd3 ^ j*0x73feb16d;
        v = (v ^ v >>> 16) * 0x7feb352d;
        v = (v ^ v >>> 15) * 0x846ca68b;
        return ((v ^ v >>> 16) & 65535)/65535.;
    }
    private static double noise(double x, double y) {
        int i = (int)floor(x), j = (int)floor(y);
        double u=smooth(x-i), v=smooth(y-j);
        return mix(mix(hash(i,j),hash(i+1,j),u),mix(hash(i,j+1),hash(i+1,j+1),u),v);
    }
    private static double fbm(double x, double y) {
        double sum=0, w=.53;
        for (int k=0;k<6;k++) {
            sum += w*noise(x,y);
            double next = 1.67*x+1.23*y+9;
            y = -1.23*x+1.67*y+19;
            x = next;
            w *= .51;
        }
        return sum;
    }
    private static int color(int a, int b, double t) {
        t=clamp(t);
        int r=(int)mix(a>>16&255,b>>16&255,t), g=(int)mix(a>>8&255,b>>8&255,t), bl=(int)mix(a&255,b&255,t);
        return r<<16|g<<8|bl;
    }
    private static int alpha(int rgb,double opacity) { return (int)(clamp(opacity)*255)<<24|rgb; }

    private static void firmament() {
        Random rng = new Random(37141);
        for(int y=0;y<512;y++) for(int x=0;x<1024;x++){
            double u=(x-512)/512., v=(y-256)/256.;
            double edge=smooth((1-abs(u))*3)*smooth((1-abs(v))*3);
            double dust=fbm(7*u,5*v);
            double lane=v-.55*u+.22+.36*(dust-.5);
            double ridge=exp(-lane*lane*16);
            double deep=fbm(12*u+dust*3,9*v+2*dust);
            double strength=(.12+.62*ridge)*smooth((deep-.27)*2.2);
            int rgb=color(0x16102b,color(0x70438e,0x286a93,smooth(1.4*dust+u-.17)),strength);
            SHEET.setRGB(x,y,alpha(color(0x100c18,rgb,edge),.12+edge*(.08+.7*strength)));
        }
        for(int i=0;i<3400;i++) {
            int x=3+rng.nextInt(1018), y=3+rng.nextInt(506);
            double strength=pow(rng.nextDouble(),5);
            int star=color(0x9eaffc,0xffe5ca,rng.nextDouble());
            double a=.16+.79*strength;
            SHEET.setRGB(x,y,alpha(star,a));
            if(strength>.92) for(int s:new int[]{-1,1}) {
                SHEET.setRGB(x+s,y,alpha(star,.32));
                SHEET.setRGB(x,y+s,alpha(star,.32));
            }
        }
    }

    private static final int[] FIRE = {0x911529,0xde2a12,0xf45113,0xff8017,0xffab26,0xffc945,0xffdd66,0xffec99,0xfff8d8};
    private static void sun() {
        for(int j=0;j<512;j++) for(int i=0;i<512;i++) {
            double x=(i-255.5)/116, y=(j-255.5)/116;
            double r=hypot(x,y), theta=atan2(y,x);
            double cells=fbm(x*6+5,y*6+7), warp=fbm(x*7+31,y*7-15);
            double u=x+.16*warp, v=y+.18*cells;
            double grain=fbm(32*u,32*v);
            double edge=1+.024*(grain-.5)+.014*(cells-.5);
            int pixel;
            if (r<edge) {
                double z=sqrt(max(0,1-r*r));
                double magnetic=sin(27*u+19*v+16*cells+9*warp);
                double heat=.14+.60*z+.85*(grain-.5)+.71*(cells-.5)+.09*magnetic;
                double filament=abs(sin(8*u-14*v+9*warp+3*cells));
                heat -= .32*smooth((.18-filament)*6)*smooth((.55-cells)*8);
                heat += .25*exp(-pow((r-.981)*115,2));
                int n=(int)(clamp(heat)*7.999);
                pixel=alpha(color(FIRE[n],FIRE[n+1],.5),1);
            } else {
                double h=r-edge;
                double f=fbm(21*cos(theta)+h*1.3,21*sin(theta)+h*2);
                double flare=pow(f,3)*exp(-h*6);
                double field=exp(-h*4.9)*(.7+.56*warp)+3.2*flare;
                int rgb=color(0x240e24,0xff6615,exp(-h*5)+flare);
                pixel=alpha(rgb,field*smooth((2.15-r)*2));
            }
            SHEET.setRGB(i,512+j,pixel);
        }
        // Torn magnetic loops on the limb, in the same pixel grid as the photosphere.
        Random random=new Random(55);
        for(double a:new double[]{.32,1.75,2.52,3.49,4.13,5.76}) {
            double size=.10+.16*random.nextDouble();
            for(int strand=0;strand<30;strand++) {
                double height=size*(.62+random.nextDouble()*.54);
                for(int n=0;n<=140;n++) {
                    double t=n/140., angle=a+(t-.5)*size*1.46+.01*sin(t*9+strand);
                    double r=.99+height*sin(t*PI)+.014*sin(t*17+strand*.3);
                    int x=(int)round(255.5+116*r*cos(angle)), y=(int)round(255.5+116*r*sin(angle));
                    double b=.3+.7*random.nextDouble();
                    SHEET.setRGB(x,y+512,alpha(color(0xff4b11,0xffcf46,b*abs(t-.5)*2),b));
                }
            }
        }
    }

    // Four solar-compute modules. UV gutters separate the accent strips and the white beam texel.
    private static void modules() {
        for(int tile=0;tile<4;tile++) for(int y=0;y<64;y++) for(int x=0;x<64;x++) {
            int accent = new int[]{0xffac43,0x3aebd4,0x96dcff,0xffbd62}[tile];
            int body = new int[]{0x6a3241,0x1f4158,0x27384d,0xa95530}[tile];
            int d=min(min(x,63-x),min(y,63-y));
            int c = d<2 ? 0x080f1e : d<5 ? (y<4||x<4 ? 0x91aabd : 0x304154) : body;
            if(d>=7) {
                c = color(body,0x0c172d,.58);
                if (x%12<2 || y%12<2) c=color(body,0x9ca2c4,.14);
                if (x==31 || x==32 || y==31 || y==32) c=0x101a2b;
            }
            if ((x<12 || x>51) && (y<12 || y>51)) c=d<2?0x152136:0xb16a3b;
            if (y>=5 && y<=8 && x>=15 && x<=48 || y>=54 && y<=57 && x>=23 && x<=40) c=accent;
            if (d>15 && abs(x-32)+abs(y-32)<10) c=0x81939e;
            if (abs(x-32)+abs(y-32)<6) c=0x1b2638;
            if (abs(x-32)+abs(y-32)<3) c=accent;
            SHEET.setRGB(512+64*tile+x,512+y,alpha(c,1));
        }
        for(int y=960;y<1024;y++) for(int x=960;x<1024;x++) SHEET.setRGB(x,y,-1);
    }

    private static void builders() throws Exception {
        // Two ramps per material keep the silhouette readable in silhouette and in full light.
        int[] colors = {0x1b2435,0x3b5266,0x7695a2,0xf6e4bd,0xe76c27,0xffbd43,0x1b6d89,0x55f8ff,
                0x78ffff,0x152539,0xff6324,0x0b3342,0x675563,0xc08b55,0xfafbe3,0x265164};
        for (int m=0; m<16; m++) for (int y=0;y<32;y++) for(int x=0;x<32;x++) {
            int v=colors[m];
            int edge=min(min(x,31-x),min(y,31-y));
            if (m==8) v=edge<3?0x1b839a:edge<6?0x20e6ff:0xe1ffff;
            else if (m==9) v= y%8<3 ? 0x0a1120 : 0x476076;
            else if (m==10) v=(x+y)%16<8 ? 0xffb541:0x252b32;
            else if (m==11) v= x%7<=1||y%7<=1 ? 0x358195:0x172444;
            else if (m==12) v=edge<3 ? 0xc07849 : edge<6 ? 0x242b44 : 0x3a5569;
            else if(m!=7 && m!=14) {
                if (edge<2) v=color(v,0x0b1320,.54);
                else if (edge<4) v=color(v,y<6||x<6?0xffffdf:0x0e1427,.26);
                else if (y>=21) v=color(v,0x17202d,.10);
                if ((x==5 || x==26) && (y==5 || y==26)) v=0x29363e;
            }
            SHEET.setRGB(512+m%4*32+x,640+m/4*32+y,alpha(v,1));
        }
        ImageIO.write(SHEET.getSubimage(512,640,128,128),"png",new File("design/industrial/orbital_builder.png"));
    }

    public static void main(String[] args) throws Exception {
        firmament();
        sun();
        modules();
        builders();
        File out=new File("src/main/resources/assets/quantumindustries/textures/environment/stellar_atlas.png");
        out.getParentFile().mkdirs();
        ImageIO.write(SHEET,"png",out);
    }
}
