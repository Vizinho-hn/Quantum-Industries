package br.com.quantumindustries.client.assay;

import br.com.quantumindustries.assay.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;

/** Renders the real submitted item, including its resource-pack model, in both views. */
public final class AssaySample {
    public static void submit(PoseStack pose,SubmitNodeCollector out,ItemStackRenderState item,AssayMotion motion,AssayCatalog.Material material,int light){
        if(item.isEmpty())return;
        var bounds=item.getModelBoundingBox();
        double footprint=Math.max(.001,Math.max(bounds.getXsize(),bounds.getYsize()));
        float strain=motion.deformation();
        // Compact 2.6-unit scale fits comfortably inside the 4.6x4.2 glass dish and 3.8x3.8 reaction vessel with >0.8u clearance on all sides.
        float baseScale=(float)(.165/footprint);
        pose.pushPose();
        pose.translate((16+motion.trayX())/16,(16.25+motion.trayY())/16,(8+motion.trayZ())/16);
        if(motion.method()==AssayCatalog.Method.INSPECTION){
            float d=motion.deployed();
            pose.mulPose(Axis.YP.rotationDegrees((float)Math.sin(motion.ticks()*.09)*22*d));
            pose.mulPose(Axis.ZP.rotationDegrees((float)Math.cos(motion.ticks()*.07)*6*d));
        }
        if(motion.method()==AssayCatalog.Method.HEATING&&motion.working()>.35f)light=0x00F000F0;
        int pieces=material!=null&&!material.malleable()&&strain>.45f?4:1;
        for(int i=0;i<pieces;i++){
            pose.pushPose();
            if(pieces>1){pose.translate((i%2==0?-1:1)*(1+strain)/28,0,(i<2?-1:1)*(1+strain)/28);pose.scale(.48f,1,.48f);}
            pose.scale(baseScale*(1+.35f*strain),(float)(.05/Math.max(.001,bounds.getZsize()))*(1-.55f*strain),baseScale*(1+.15f*strain));
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.translate(-(bounds.minX+bounds.maxX)/2,-(bounds.minY+bounds.maxY)/2,-bounds.maxZ);
            item.submit(pose,out,light,655360,0);pose.popPose();
        }
        pose.popPose();
    }
}
