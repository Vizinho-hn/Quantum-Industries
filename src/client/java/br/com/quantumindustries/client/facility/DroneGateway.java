package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.StellarTransit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;

/** A visible launch gate and scheduled builder drones, rendered without entities. */
final class DroneGateway {
    private static final Vec3 CENTER = new Vec3(.5, 22.5, .5);
    private DroneGateway() {}

    private static void hull(PoseStack.Pose pose, VertexConsumer out, Vec3 p, double w, double h, double l, int color) {
        Vec3 a=p.add(-w,-h,l), b=p.add(w,-h,l), c=p.add(w,h,l), d=p.add(-w,h,l);
        Vec3 e=a.add(0,0,-2*l), f=b.add(0,0,-2*l), g=c.add(0,0,-2*l), k=d.add(0,0,-2*l);
        StellarConstruction.quad(pose,out,a,b,c,d,color);
        StellarConstruction.quad(pose,out,f,e,k,g,color);
        StellarConstruction.quad(pose,out,d,c,g,k,0xc0d4dd);
        StellarConstruction.quad(pose,out,e,f,b,a,0x394559);
        StellarConstruction.quad(pose,out,b,f,g,c,color);
        StellarConstruction.quad(pose,out,e,a,d,k,color);
    }

    private static Vec3 gate(double a, double r) {
        return CENTER.add(Math.cos(a)*r,Math.sin(a)*r,-.08);
    }

    static void draw(PoseStack.Pose pose, VertexConsumer atlas, float time, int local, float spin) {
        VertexConsumer out = StellarConstruction.solid(atlas);
        BeamMesh mesh=new BeamMesh(pose,out);
        // Broad octagonal pressure collar with bolted copper ribs and an energized inner lip.
        for (int i=0;i<8;i++) {
            double a=Math.TAU*i/8, b=a+Math.TAU/8;
            Vec3 outer=gate(a,4.12), outer2=gate(b,4.12);
            Vec3 inner=gate(a,3.66), inner2=gate(b,3.66);
            Vec3 front = new Vec3(0,0,.33);
            StellarConstruction.quad(pose,out,inner,outer,outer2,inner2,0x314357);
            StellarConstruction.quad(pose,out,inner.add(front),outer.add(front),outer2.add(front),inner2.add(front),0x486479);
            StellarConstruction.quad(pose,out,outer,outer.add(front),outer2.add(front),outer2,0x1c2d3c);
            StellarConstruction.quad(pose,out,inner,inner.add(front),inner2.add(front),inner2,0x152c45);
            mesh.beam(outer.add(front),outer2.add(front),.105,0xe58749,250);
            mesh.beam(inner.add(front),inner2.add(front),.085,0x44eeff,240);
            Vec3 bolt=gate(a,3.95).add(0,0,.29);
            hull(pose,out,bolt,.26,.26,.29,0xb96131);
            hull(pose,out,bolt.add(0,0,.29),.17,.17,.05,0x24344c);
            hull(pose,out,bolt.add(0,0,.36),.09,.09,.025,0x83fffd);
        }
        // Independent spiral bands share boundaries and stay clear of the glowing filaments.
        for(int layer=0;layer<18;layer++) for(int i=0;i<64;i++) {
            double a=Math.TAU*i/64, b=a+Math.TAU/64;
            double ra=layer*.192, rb=(layer+1)*.192;
            double wave = Math.cos(a*4+layer*.68-spin*Math.TAU/50)+.46*Math.sin(a*7-layer*.31+spin*Math.TAU/72);
            int light=(int)(20+13*wave);
            int color=(10+light/2)<<16 | (16+light+layer*3)<<8 | (52+light*2+layer*3);
            StellarConstruction.quad(pose,out,gate(a,ra),gate(a+.17,rb),gate(b+.17,rb),gate(b,ra),color);
        }
        for (int arm=0;arm<4;arm++) {
            Vec3 last=CENTER;
            for (int j=1;j<=52;j++) {
                double a=spin*Math.TAU/200+arm*Math.PI/2-j*.068;
                Vec3 next=gate(a,j*.065).add(0,0,.15);
                mesh.beam(last,next,.026,0x75ebff,215-j*3);
                if (j%13==0) mesh.sparkle(next,.085,0xb3ffff);
                last=next;
            }
        }
        mesh.sparkle(CENTER.add(0,0,.16),.38,0xd2ffff);
        // Each builder banks out of the loading bay, levels off and vanishes at the near face.
        for (int i=0; i<StellarTransit.COUNT; i++) {
            double remaining = StellarTransit.crossing(i)-time;
            if (remaining > 35 || remaining < -6) continue;
            if (remaining < 5) {
                double pulse = (5-remaining)/11;
                mesh.sparkle(CENTER.add(0,0,.14),.16+Math.sin(Math.PI*pulse)*1.12,0xd7ffff);
                for (int k=0;k<32;k++) {
                    double a=k*Math.TAU/32;
                    mesh.beam(gate(a,3.2*pulse).add(0,0,.24),gate(a+Math.TAU/32,3.2*pulse).add(0,0,.24),
                            .073,0xcfffff,(int)(255*(1-pulse)));
                }
            }
            if ((local & (1 << i)) == 0 || remaining <= 0) continue;
            double t = 1-remaining/35, u = 1-t;
            double lane = 3.3 + .48*Math.sin(i*2.4);
            Vec3 launch = new Vec3(lane,18.95,7.85);
            Vec3 bend = new Vec3(lane+1.2,25.35,7.1);
            Vec3 align = new Vec3(-.82,22.4,3.7);
            Vec3 p = launch.scale(u*u*u).add(bend.scale(3*u*u*t)).add(align.scale(3*u*t*t)).add(CENTER.scale(t*t*t));
            Vec3 heading = bend.subtract(launch).scale(u*u).add(align.subtract(bend).scale(2*u*t))
                    .add(CENTER.subtract(align).scale(t*t));
            double yaw = Math.atan2(-heading.x,-heading.z);
            double pitch = Math.atan2(heading.y,heading.horizontalDistance())*.66;
            double bank = -.43*Math.sin(Math.TAU*t-.4);
            double throttle = .52+.44*Math.sin(t*Math.PI);
            // The nose, grippers and fins stay on this side until the flash swallows the last pixel.
            double size = Math.min(1.32*OrbitalBuilder.ease(t*5), (p.z-CENTER.z)*.79);
            OrbitalBuilder.draw(pose,atlas,new OrbitalBuilder.Flight(p,size,yaw,pitch,bank,throttle),null,time+i*6);
        }
    }
}
