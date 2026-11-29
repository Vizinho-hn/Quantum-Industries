package br.com.quantumindustries.client.assay;

import br.com.quantumindustries.assay.*;
import br.com.quantumindustries.assay.AssayCatalog.*;
import com.google.gson.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.resources.Identifier;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** One editable Blockbench geometry and one set of transforms for world and GUI. */
public final class AssayApparatus {
    public static final Identifier TEXTURE=Identifier.fromNamespaceAndPath("quantumindustries","textures/block/empirical_workshop.png");
    private record Box(String group,float[] from,float[] to,int material){}
    private static final List<Box> BOXES=load();
    private static List<Box> load(){
        try(var stream=AssayApparatus.class.getResourceAsStream("/assets/quantumindustries/assay/workshop.json")){
            if(stream==null)throw new IOException("Missing apparatus geometry");
            var root=JsonParser.parseReader(new InputStreamReader(stream,StandardCharsets.UTF_8)).getAsJsonObject();
            List<Box> boxes=new ArrayList<>();for(var el:root.getAsJsonArray("boxes")){
                var b=el.getAsJsonObject();boxes.add(new Box(b.get("group").getAsString(),vec(b.getAsJsonArray("from")),vec(b.getAsJsonArray("to")),b.get("material").getAsInt()));
            }return List.copyOf(boxes);
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    private static float[] vec(JsonArray a){return new float[]{a.get(0).getAsFloat(),a.get(1).getAsFloat(),a.get(2).getAsFloat()};}
    private static boolean isTranslucent(Box box){return box.material==5||box.material==10||box.material==15||box.group.equals("liquid");}
    public static void draw(PoseStack pose,VertexConsumer out,AssayMotion motion,Material material,boolean full,int light,int tools){
        drawPass(pose,out,motion,material,full,light,tools,false);
        drawPass(pose,out,motion,material,full,light,tools,true);
    }
    public static void drawOpaque(PoseStack pose,VertexConsumer out,AssayMotion motion,Material material,boolean full,int light,int tools){
        drawPass(pose,out,motion,material,full,light,tools,false);
    }
    public static void drawTranslucent(PoseStack pose,VertexConsumer out,AssayMotion motion,Material material,boolean full,int light,int tools){
        drawPass(pose,out,motion,material,full,light,tools,true);
    }
    private static void drawPass(PoseStack pose,VertexConsumer out,AssayMotion motion,Material material,boolean full,int light,int tools,boolean translucent){
        pose.pushPose();pose.scale(1/16f,1/16f,1/16f);
        for(var box:BOXES){
            if(!full&&box.group.equals("base"))continue;
            if(!visible(box.group,tools))continue;
            if(isTranslucent(box)!=translucent)continue;
            pose.pushPose();transform(pose,box.group,motion);
            int color=box.group.equals("liquid")?0xFF39A89D:0xFFFFFFFF;
            if(box.group.equals("liquid")&&motion.method()==Method.REACTION&&material!=null&&material.reactive())color=blend(0xFF39A89D,material.reactionColor(),motion.working());
            cuboid(pose,out,box.from,box.to,box.group.equals("liquid")?10:box.material,color,light);pose.popPose();
        }
        if(translucent&&(tools&4)!=0&&motion.method()==Method.REACTION&&motion.ticks()>=34&&motion.ticks()<76){
            float fall=((motion.ticks()-34f)%14f)/14f;
            float dropY=21.8f-fall*3.0f;
            cuboid(pose,out,new float[]{24.85f,dropY,3.85f},new float[]{25.15f,dropY+.42f,4.15f},15,0xFFB8ECE4,light);
        }
        if(translucent&&(tools&4)!=0&&material!=null&&material.reactive()&&motion.method()==Method.REACTION&&motion.ticks()>=24&&motion.ticks()<88){
            for(int i=0;i<5;i++){
                float y=17.0f+((motion.ticks()*.055f+i*.37f)%1.8f);
                float bx=23.75f+((i*47)%24)/10f;
                float bz=2.75f+((i*59)%24)/10f;
                cuboid(pose,out,new float[]{bx,y,bz},new float[]{bx+.22f,y+.22f,bz+.22f},15,0xFFE2FAF5,light);
            }
        }
        pose.popPose();
    }
    public static boolean visible(String group,int tools){
        if(group.equals("lupa")||group.equals("inspection_support"))return (tools&1)!=0;
        if(group.startsWith("bellows"))return (tools&2)!=0;
        if(group.equals("reaction_fixed")||group.equals("dropper")||group.equals("liquid"))return (tools&4)!=0;
        return true;
    }
    public static int blend(int a,int b,float t){int out=0xFF000000;for(int shift:new int[]{0,8,16})out|=(int)(((a>>shift)&255)*(1-t)+((b>>shift)&255)*t)<<shift;return out;}
    private static void transform(PoseStack pose,String group,AssayMotion m){
        switch(group){
            case "tray"->{} // The glass dish stays on the bench; only the actual item moves.
            case "head"->pose.translate(0,-2.2f*m.pressure(),0);
            case "screw"->{pose.translate(8,-2.2f*m.pressure(),8);pose.mulPose(Axis.YP.rotationDegrees(1440*m.pressure()));pose.translate(-8,0,-8);}
            case "lupa"->{
                if(m.method()==Method.INSPECTION){
                    float d=m.deployed();
                    pose.translate(0,-2.05f*d,0);
                    pose.translate(16,22.4,8);
                    pose.mulPose(Axis.YP.rotationDegrees((float)Math.sin(m.ticks()*.11)*9*d));
                    pose.mulPose(Axis.XP.rotationDegrees((float)Math.cos(m.ticks()*.09)*4.5f*d));
                    pose.translate(-16,-22.4,-8);
                }else if(m.method()!=null){
                    // Swing magnifying lens gently back toward its post so vertical sample lift above the dish has total clearance.
                    float d=m.deployed();
                    pose.translate(19.3,20.5,11.4);
                    pose.mulPose(Axis.XP.rotationDegrees(18*d));
                    pose.translate(-19.3,-20.5,-11.4);
                }
            }
            case "bellows_lid"->{
                pose.translate(28.0,18.5,12.0);
                pose.mulPose(Axis.ZP.rotationDegrees(14*(1-m.bellows())-2*m.bellows()));
                pose.translate(-28.0,-18.5,-12.0);
            }
            case "bellows_leather"->{
                pose.translate(28.2,18.3,12.0);
                pose.scale(1,0.78f+0.42f*(1-m.bellows()),1);
                pose.translate(-28.2,-18.3,-12.0);
            }
            case "dropper"->{
                if(m.method()==Method.REACTION){
                    float uncork=AssayMotion.smooth(AssayMotion.ramp(m.ticks(),0,7))*(1-AssayMotion.smooth(AssayMotion.ramp(m.ticks(),92,100)));
                    float aside=AssayMotion.smooth(AssayMotion.ramp(m.ticks(),4,11))*(1-AssayMotion.smooth(AssayMotion.ramp(m.ticks(),22,29)))
                        +AssayMotion.smooth(AssayMotion.ramp(m.ticks(),78,83))*(1-AssayMotion.smooth(AssayMotion.ramp(m.ticks(),92,97)));
                    float squeeze=m.ticks()>=34&&m.ticks()<76?(float)(.5-.5*Math.cos((m.ticks()-34)*2*Math.PI/14.0)):0f;
                    pose.translate(2.2f*aside,1.8f*uncork-.3f*squeeze,0);
                    pose.translate(25.0,22.8,4.0);
                    pose.mulPose(Axis.ZP.rotationDegrees(-14*aside));
                    pose.translate(-25.0,-22.8,-4.0);
                }
            }
            case "liquid"->{
                if(m.method()==Method.REACTION){
                    float splash=AssayMotion.smooth(AssayMotion.ramp(m.ticks(),18,24))*(1-AssayMotion.smooth(AssayMotion.ramp(m.ticks(),24,80)));
                    pose.translate(25.0,16.85,4.0);
                    pose.scale(1,1+(float)Math.sin(m.ticks()*.55)*.06f*splash,1);
                    pose.translate(-25.0,-16.85,-4.0);
                }
            }
            default->{}
        }
    }
    private static final int[][] FACES={{0,1,3,2},{5,4,6,7},{4,0,2,6},{1,5,7,3},{2,3,7,6},{4,5,1,0}};
    private static final float[][] NORMALS={{0,0,-1},{0,0,1},{-1,0,0},{1,0,0},{0,1,0},{0,-1,0}};
    private static void cuboid(PoseStack pose,VertexConsumer out,float[] f,float[] t,int material,int color,int light){
        float[][] v={{f[0],f[1],f[2]},{t[0],f[1],f[2]},{f[0],t[1],f[2]},{t[0],t[1],f[2]}, {f[0],f[1],t[2]},{t[0],f[1],t[2]},{f[0],t[1],t[2]},{t[0],t[1],t[2]}};
        float u=(material%8)*.125f,w=(material/8)*.25f;
        for(int face=0;face<6;face++)for(int i=0;i<4;i++){
            var p=v[FACES[face][i]];float[] n=NORMALS[face];
            out.addVertex(pose.last(),p[0],p[1],p[2]).setColor(color).setUv(u+(i==1||i==2?.124f:.001f),w+(i>=2?.001f:.249f))
                .setOverlay(655360).setLight(light).setNormal(pose.last(),n[0],n[1],n[2]);
        }
    }
}
