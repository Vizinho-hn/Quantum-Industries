package br.com.quantumindustries.client.assay;

import br.com.quantumindustries.assay.*;
import br.com.quantumindustries.assay.AssayCatalog.*;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** PixelFX sprites, positioned in apparatus space in both world and GUI. */
public final class AssayVfx {
    public static final Identifier FLAME=Identifier.fromNamespaceAndPath("quantumindustries","textures/assay/burner.png");
    public static boolean burning(AssayMotion m,int tools){return (tools&8)!=0||(m.method()==Method.HEATING&&m.ticks()>=15&&m.ticks()<92);}
    public static void submit(PoseStack pose,SubmitNodeCollector collector,AssayMotion m,Material material,int tools){
        if(!burning(m,tools))return;
        collector.submitCustomGeometry(pose,RenderTypes.entityTranslucentEmissive(FLAME),(p,v)->{
            PoseStack stack=new PoseStack();stack.last().pose().set(p.pose());stack.last().normal().set(p.normal());draw(stack,v,m,material,tools);
        });
    }
    public static void draw(PoseStack pose,VertexConsumer out,AssayMotion m,Material material,int tools){
        if(!burning(m,tools))return;
        float flameTicks=m.method()!=null?m.ticks():(net.minecraft.client.Minecraft.getInstance().level!=null?net.minecraft.client.Minecraft.getInstance().level.getGameTime():0f);
        int frame=((int)flameTicks/2)%20;
        // Flame-test reagent is represented by the kit, not a claim that a bare ingot burns green.
        int color=material==Material.COPPER&&m.working()>.45f?0xFF61FFB0:0xFFFFFFFF;
        float flare=m.method()==Method.HEATING?m.bellows():0f;
        float y=17.4f/16,h=(.34f+.26f*flare);float u0=0,u1=1,v0=frame/20f,v1=(frame+1)/20f;
        float[][][] quads={{{21.4f/16,y,11.6f/16},{25.2f/16,y,11.6f/16},{25.2f/16,y+h,11.6f/16},{21.4f/16,y+h,11.6f/16}},{{23.3f/16,y,9.7f/16},{23.3f/16,y,13.5f/16},{23.3f/16,y+h,13.5f/16},{23.3f/16,y+h,9.7f/16}}};
        for(var quad:quads)for(int i=0;i<4;i++)out.addVertex(pose.last(),quad[i][0],quad[i][1],quad[i][2]).setColor(color)
            .setUv(i==0||i==3?u0:u1,i<2?v1:v0).setOverlay(655360).setLight(0x00F000F0).setNormal(pose.last(),0,0,-1);
    }
}
