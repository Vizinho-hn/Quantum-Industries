package br.com.quantumindustries.client.render;

import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

/**
 * Raises the suit's plates and gold lines from the skin. The relief image has two cells per model
 * pixel and follows the skin layout. Red is the height in hundredths of a model pixel and blue marks the lights.
 */
final class SuitRelief {
    private record Quad(Vector3f[] corners, float[] u, float[] v, Vector3f normal, float distance) {}
    record Limb(List<Quad> quads, List<Quad> lights, float near, float far) {}
    final Limb head, body, rightArm, leftArm, rightLeg, leftLeg;
    /** Closed pieces that fit over the player's own skin and its outer layer. */
    final Limb helmet, chest, rightGauntlet, leftGauntlet, rightBoot, leftBoot;
    private static final float OVER_HAT = .56f, OVER_SLEEVE = .32f, ELBOW = 4, SHIN = 6.5f;

    SuitRelief(String name, boolean slim) throws IOException {
        this(KnightOrnaments.texture(name + "_relief"), slim);
    }

    SuitRelief(Identifier reliefTex, boolean slim) throws IOException {
        int arm = slim ? 3 : 4;
        try (var in = Minecraft.getInstance().getResourceManager().open(reliefTex);
             var map = NativeImage.read(in)) {
            head = new Box(new Vector3f(),map,0,0,-4,-8,-4,8,8,8).build();
            body = new Box(new Vector3f(),map,16,16,-4,0,-2,8,12,4).build();
            rightArm = new Box(new Vector3f(-5,2,0),map,40,16,1-arm,-2,-2,arm,12,4).build();
            leftArm = new Box(new Vector3f(5,2,0),map,32,48,-1,-2,-2,arm,12,4).build();
            rightLeg = new Box(new Vector3f(-1.9f,12,0),map,0,16,-2,0,-2,4,12,4).build();
            leftLeg = new Box(new Vector3f(1.9f,12,0),map,16,48,-2,0,-2,4,12,4).build();
            helmet = new Box(new Vector3f(),map,0,0,-4,-8,-4,8,8,8,OVER_HAT,-8).build();
            chest = new Box(new Vector3f(),map,16,16,-4,0,-2,8,12,4,OVER_SLEEVE,0).build();
            rightGauntlet = new Box(new Vector3f(-5,2,0),map,40,16,1-arm,-2,-2,arm,12,4,OVER_SLEEVE,ELBOW).build();
            leftGauntlet = new Box(new Vector3f(5,2,0),map,32,48,-1,-2,-2,arm,12,4,OVER_SLEEVE,ELBOW).build();
            rightBoot = new Box(new Vector3f(-1.9f,12,0),map,0,16,-2,0,-2,4,12,4,OVER_SLEEVE,SHIN).build();
            leftBoot = new Box(new Vector3f(1.9f,12,0),map,16,48,-2,0,-2,4,12,4,OVER_SLEEVE,SHIN).build();
        }
    }

    void submit(PlayerModel model, SuitGear gear, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        submit(helmet, model.head, gear, Piece.HELMET, pose, out, light, overlay);
        submit(chest, model.body, gear, Piece.CHEST, pose, out, light, overlay);
        submit(rightGauntlet, model.rightArm, gear, Piece.RIGHT_GAUNTLET, pose, out, light, overlay);
        submit(leftGauntlet, model.leftArm, gear, Piece.LEFT_GAUNTLET, pose, out, light, overlay);
        submit(rightBoot, model.rightLeg, gear, Piece.BOOTS, pose, out, light, overlay);
        submit(leftBoot, model.leftLeg, gear, Piece.BOOTS, pose, out, light, overlay);
    }

    /** A piece grows from its end closest to the chest. */
    void submit(Limb limb, ModelPart joint, SuitGear gear, Piece piece, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        float grown = gear.of(piece);
        if (grown > 0) submit(limb, joint, new SuitLook.Blend(SuitLook.HIDDEN, gear.tone(),
                grown >= 1 ? Float.MAX_VALUE : limb.near + (limb.far - limb.near) * grown, gear.narrow()), pose, out, light, overlay);
    }

    void submit(PlayerModel model, SuitLook.Blend look, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        submit(head, model.head, look, pose, out, light, overlay);
        submit(body, model.body, look, pose, out, light, overlay);
        submit(rightArm, model.rightArm, look, pose, out, light, overlay);
        submit(leftArm, model.leftArm, look, pose, out, light, overlay);
        submit(rightLeg, model.rightLeg, look, pose, out, light, overlay);
        submit(leftLeg, model.leftLeg, look, pose, out, light, overlay);
    }

    void submit(Limb limb, ModelPart joint, SuitLook.Blend look, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        pose.pushPose();
        joint.translateAndRotate(pose);
        layer(limb, look, look.to(), pose, out, light, overlay);
        if (!look.complete()) layer(limb, look, look.from(), pose, out, light, overlay);
        pose.popPose();
    }

    /** Renders all six relief limbs with a static high-res texture pair (no transition blend). */
    void submitStatic(PlayerModel model, Identifier color, Identifier glow,
                      PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        submitStaticLimb(head, model.head, color, glow, pose, out, light, overlay);
        submitStaticLimb(body, model.body, color, glow, pose, out, light, overlay);
        submitStaticLimb(rightArm, model.rightArm, color, glow, pose, out, light, overlay);
        submitStaticLimb(leftArm, model.leftArm, color, glow, pose, out, light, overlay);
        submitStaticLimb(rightLeg, model.rightLeg, color, glow, pose, out, light, overlay);
        submitStaticLimb(leftLeg, model.leftLeg, color, glow, pose, out, light, overlay);
    }

    void submitStaticLimb(Limb limb, ModelPart joint, Identifier color, Identifier glow,
                          PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        pose.pushPose();
        joint.translateAndRotate(pose);
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(color),
                (matrix, to) -> emitAll(limb.quads, matrix, to, light, overlay));
        if (!limb.lights.isEmpty() && glow != null) {
            out.order(1).submitCustomGeometry(pose, RenderTypes.eyes(glow),
                    (matrix, to) -> emitAll(limb.lights, matrix, to, light, OverlayTexture.NO_OVERLAY));
        }
        pose.popPose();
    }

    private static void emitAll(List<Quad> quads, PoseStack.Pose matrix, VertexConsumer out, int light, int overlay) {
        for (var quad : quads) for (int i = 0; i < 4; i++) {
            var p = quad.corners[i];
            out.addVertex(matrix, p.x, p.y, p.z).setColor(-1).setUv(quad.u[i], quad.v[i]).setOverlay(overlay)
                    .setLight(light).setNormal(matrix, quad.normal.x, quad.normal.y, quad.normal.z);
        }
    }

    private static void layer(Limb limb, SuitLook.Blend look, SuitLook part, PoseStack pose, SubmitNodeCollector out, int light, int overlay) {
        if (part == SuitLook.HIDDEN) return;
        var texture = part.suit(look.narrow());
        out.submitCustomGeometry(pose, RenderTypes.entityCutout(texture.color()),
                (matrix, to) -> emit(limb.quads, look, part, matrix, to, light, overlay));
        if (!limb.lights.isEmpty()) out.order(1).submitCustomGeometry(pose, RenderTypes.eyes(texture.glow()),
                (matrix, to) -> emit(limb.lights, look, part, matrix, to, light, OverlayTexture.NO_OVERLAY));
    }

    private static void emit(List<Quad> quads, SuitLook.Blend look, SuitLook part, PoseStack.Pose matrix, VertexConsumer out, int light, int overlay) {
        for (var quad : quads) if (look.at(quad.distance) == part) for (int i=0; i<4; i++) {
            var p = quad.corners[i];
            out.addVertex(matrix, p.x, p.y, p.z).setColor(-1).setUv(quad.u[i], quad.v[i]).setOverlay(overlay)
                    .setLight(light).setNormal(matrix, quad.normal.x, quad.normal.y, quad.normal.z);
        }
    }

    /** One face. Origin is its first texel, and across and down follow the texture. All lengths are cells. */
    private record Face(Vector3f origin, Vector3f across, Vector3f down, Vector3f normal, int u, int v, int w, int h, float[][] height, boolean[][] lit) {
        Vector3f at(float x, float y, float z) {
            return new Vector3f(origin).fma(x,across).fma(y,down).fma(z,normal);
        }
        float near(Vector3f point) {
            var local = new Vector3f(point).sub(origin);
            return height[Math.clamp((int)Math.floor(local.dot(down)),0,h-1)][Math.clamp((int)Math.floor(local.dot(across)),0,w-1)];
        }
    }

    private static final class Box {
        private final List<Face> faces = new ArrayList<>();
        private final List<Quad> quads = new ArrayList<>(), lights = new ArrayList<>();

        private final Vector3f joint;
        // Extra height of every cell, the highest point that keeps any, and the longest side of a shared quad.
        private final float lift, top;
        private final int span;

        Box(Vector3f joint, NativeImage map, int u, int v, float x, float y, float z, int w, int h, int d) {
            this(joint,map,u,v,x,y,z,w,h,d,0,y);
        }
        Box(Vector3f joint, NativeImage map, int u, int v, float x, float y, float z, int w, int h, int d, float over, float cut) {
            this.joint = joint;
            lift = over*2;
            top = cut*2;
            span = over > 0 ? 3 : Integer.MAX_VALUE;
            // Work in half pixels, the size of a painted cell.
            x*=2; y*=2; z*=2; u*=2; v*=2; w*=2; h*=2; d*=2;
            var right = new Vector3f(1,0,0);
            var down = new Vector3f(0,1,0);
            var back = new Vector3f(0,0,1);
            var left = new Vector3f(-1,0,0);
            var up = new Vector3f(0,-1,0);
            var front = new Vector3f(0,0,-1);
            face(map,new Vector3f(x,y,z+d),front,down,left,u,v+d,d,h);
            face(map,new Vector3f(x,y,z),right,down,front,u+d,v+d,w,h);
            face(map,new Vector3f(x+w,y,z),back,down,right,u+d+w,v+d,d,h);
            face(map,new Vector3f(x+w,y,z+d),left,down,back,u+2*d+w,v+d,w,h);
            face(map,new Vector3f(x,y,z+d),right,front,up,u+d,v,w,d);
            face(map,new Vector3f(x,y+h,z+d),right,front,down,u+d+w,v,w,d);
        }

        private void face(NativeImage map, Vector3f origin, Vector3f across, Vector3f down, Vector3f normal, int u, int v, int w, int h) {
            var height = new float[h][w];
            var lit = new boolean[h][w];
            for (int y=0; y<h; y++) for (int x=0; x<w; x++) {
                int pixel = map.getPixel(u+x,v+y);
                boolean cut = origin.y + across.y*(x+.5f) + down.y*(y+.5f) < top;
                height[y][x] = cut ? 0 : (pixel>>16 & 255) / 50f + lift;
                lit[y][x] = !cut && (pixel & 255) != 0;
            }
            faces.add(new Face(origin,across,down,normal,u,v,w,h,height,lit));
        }

        Limb build() {
            for (var f : faces) {
                for (int y=0; y<f.h; y++) for (int x=0; x<f.w; x++) cell(f,x,y);
                plates(f);
            }
            float near = Float.MAX_VALUE, far = 0;
            for (var quad : quads) {
                near = Math.min(near, quad.distance);
                far = Math.max(far, quad.distance);
            }
            return new Limb(List.copyOf(quads),List.copyOf(lights),near,far);
        }

        /** Cells of one height away from the corners share a single quad. */
        private void plates(Face f) {
            var done = new boolean[f.h][f.w];
            for (int y=1; y<f.h-1; y++) for (int x=1; x<f.w-1; x++) {
                if (done[y][x] || f.height[y][x] == 0) continue;
                int w=1, h=1;
                while (w<span && same(f,done,x,y,x+w,y)) w++;
                grow: while (h<span) {
                    for (int i=0; i<w; i++) if (!same(f,done,x,y,x+i,y+h)) break grow;
                    h++;
                }
                for (int j=0; j<h; j++) for (int i=0; i<w; i++) done[y+j][x+i] = true;
                float z = f.height[y][x];
                quad(f,x,y,w,h,f.normal,f.at(x,y,z),f.at(x,y+h,z),f.at(x+w,y+h,z),f.at(x+w,y,z));
            }
        }

        private static boolean same(Face f, boolean[][] done, int x, int y, int i, int j) {
            return i<f.w-1 && j<f.h-1 && !done[j][i] && f.height[j][i]==f.height[y][x] && f.lit[j][i]==f.lit[y][x];
        }

        private float beside(Face f, Vector3f direction, float x, float y) {
            for (var other : faces) if (other.normal.dot(direction) > .5f) return other.near(f.at(x,y,0));
            return 0;
        }

        private void cell(Face f, int x, int y) {
            float z = f.height[y][x];
            // At a corner, reach out as far as the plate on the next face so both meet without a gap.
            float x0 = x>0 ? x : -beside(f,new Vector3f(f.across).negate(),x+.5f,y+.5f);
            float x1 = x<f.w-1 ? x+1 : f.w+beside(f,f.across,x+.5f,y+.5f);
            float y0 = y>0 ? y : -beside(f,new Vector3f(f.down).negate(),x+.5f,y+.5f);
            float y1 = y<f.h-1 ? y+1 : f.h+beside(f,f.down,x+.5f,y+.5f);
            boolean corner = x==0 || y==0 || x==f.w-1 || y==f.h-1;
            if (corner && (z>0 || x0<x || x1>x+1 || y0<y || y1>y+1)) quad(f,x,y,f.normal,f.at(x0,y0,z),f.at(x0,y1,z),f.at(x1,y1,z),f.at(x1,y0,z));
            float below;
            if (x>0 && (below=f.height[y][x-1])<z) quad(f,x,y,new Vector3f(f.across).negate(),f.at(x,y0,below),f.at(x,y1,below),f.at(x,y1,z),f.at(x,y0,z));
            if (x<f.w-1 && (below=f.height[y][x+1])<z) quad(f,x,y,f.across,f.at(x+1,y0,z),f.at(x+1,y1,z),f.at(x+1,y1,below),f.at(x+1,y0,below));
            if (y>0 && (below=f.height[y-1][x])<z) quad(f,x,y,new Vector3f(f.down).negate(),f.at(x0,y,below),f.at(x0,y,z),f.at(x1,y,z),f.at(x1,y,below));
            if (y<f.h-1 && (below=f.height[y+1][x])<z) quad(f,x,y,f.down,f.at(x0,y+1,z),f.at(x0,y+1,below),f.at(x1,y+1,below),f.at(x1,y+1,z));
        }

        private void quad(Face f, int x, int y, Vector3f normal, Vector3f... corners) { quad(f,x,y,1,1,normal,corners); }

        private void quad(Face f, int x, int y, int w, int h, Vector3f normal, Vector3f... corners) {
            // Distance from the middle of the chest while standing, in model pixels.
            float distance = new Vector3f(corners[0]).add(corners[2]).div(4).add(joint).sub(0,4,0).length();
            for (var corner : corners) corner.div(32);
            float u0=(f.u+x)/128f, u1=(f.u+x+w)/128f, v0=(f.v+y)/128f, v1=(f.v+y+h)/128f;
            var quad = new Quad(corners,new float[]{u0,u0,u1,u1},new float[]{v0,v1,v1,v0},normal,distance);
            quads.add(quad);
            if (f.lit[y][x]) lights.add(quad);
        }
    }
}
