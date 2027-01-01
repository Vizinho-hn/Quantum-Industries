package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.facility.StellarTransit;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;

import static br.com.quantumindustries.client.facility.OrbitalBuilder.ease;

/** The sun, the back faces of the shells and their fronts share one depth-sorted sky batch. */
final class StellarConstruction {
    private static final Vec3 EXIT = new Vec3(18.4, 7.5, 2);
    private static final double ARC = Math.TAU / OrbitalAssembly.SECTORS;
    private static final int[] ACCENT = {0xffb64c, 0x51ede6, 0x8bcaff};
    private static final int[] METAL = {0x835246, 0x457080, 0x4c627c};
    private static final double[] RADII = {8.7, 11.8, 15.4};
    private static final double[] APERTURE = {.84, .84, .88};
    private static final float[] TILT = {-.235f, .31f, -.435f};
    private static final int ROWS = 9, RING_SEGMENTS = 32;
    private static final double ROW = .185;
    private static final float[] RING_COS = new float[RING_SEGMENTS + 1];
    private static final float[] RING_SIN = new float[RING_SEGMENTS + 1];
    static {
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            double a = i * Math.TAU / RING_SEGMENTS;
            RING_COS[i] = (float) Math.cos(a);
            RING_SIN[i] = (float) Math.sin(a);
        }
    }
    private StellarConstruction() {}

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, Vec3 p, int color, float u, float v) {
        out.addVertex(pose, (float)p.x, (float)p.y, (float)p.z).setColor(color)
                .setUv(u/1024, v/1024).setOverlay(655360).setLight(0xf000f0).setNormal(pose,0,1,0);
    }

    static void quad(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int rgb) {
        textured(pose, out, a, b, c, d, 0xff000000 | rgb, 512, 512, 0, 0);
    }

    private static void textured(PoseStack.Pose pose, VertexConsumer out, Vec3 a, Vec3 b, Vec3 c, Vec3 d,
                                 int color, int x, int y, int w, int h) {
        vertex(pose, out, a, color, x+.5f, y+.5f);
        vertex(pose, out, b, color, x+w-.5f, y+.5f);
        vertex(pose, out, c, color, x+w-.5f, y+h-.5f);
        vertex(pose, out, d, color, x+.5f, y+h-.5f);
    }

    private static Vec3 sky(double x, double y, double z, double angle) {
        return new Vec3(x*Math.cos(angle)-y*Math.sin(angle), x*Math.sin(angle)+y*Math.cos(angle), z);
    }

    private static void photosphere(PoseStack.Pose pose, VertexConsumer out, BeamMesh mesh, float time) {
        double spin = time * Math.TAU / 2400;
        double half = 13.46 + .044*Math.sin(time*Math.TAU/100);
        textured(pose,out,sky(-half,half,0,spin),sky(half,half,0,spin),
                sky(half,-half,0,spin),sky(-half,-half,0,spin),-1,0,512,512,512);
        // Arcing prominences rise and subside at different longitudes.
        for (int n=0; n<7; n++) {
            double phase = (time/160. + n*.43)%1;
            double a = n*2.4 + spin;
            double h = Math.sin(phase*Math.PI);
            Vec3 last = sky(5.95,0,.25,a);
            for (int i=1; i<=16; i++) {
                double t = i/16.;
                Vec3 next = sky(5.95+h*(1.05+.34*Math.cos(n))*Math.sin(t*Math.PI),0,.32,a+t*.27);
                mesh.beam(last,next,.037,0xffd757,(int)(195*h));
                last=next;
            }
        }
    }

    private record Shell(int layer, double roll) {
        Vec3 point(double a, double polar, double lift) {
            double r = RADII[layer]+lift, circumference = Math.sin(polar)*r;
            return new Vec3(circumference*Math.cos(a), circumference*Math.sin(a), r*Math.cos(polar))
                    .xRot(TILT[layer]).zRot((float)roll);
        }
        double lip(int sector) {
            // Maintenance openings are part of each rotating shell, not a cutout tied to the camera.
            int bay = Math.floorMod(sector+layer*3,10);
            return APERTURE[layer] + (bay==0 ? .21 : bay==1 || bay==9 ? .08 : 0);
        }
    }

    private static void structure(PoseStack.Pose pose, VertexConsumer atlas, VertexConsumer solid,
                                  BeamMesh mesh, Shell shell, OrbitalAssembly route, double front,
                                  float t, float time) {
        int layer=shell.layer;
        for (int i=route.first(); i<Math.ceil(front); i++) {
            double age = (front-i)*route.ticksPerSector() + Math.max(0,t-route.finish());
            double fraction = Math.min(1, front-i);
            if (fraction < .035) continue;
            double a=ARC*i, b=a+ARC*fraction, lip=shell.lip(i);
            // Pairs of stepped, solid rims frame the open polar bore.
            Vec3 inner=shell.point(a,lip,-.32), end=shell.point(b,lip,-.32);
            Vec3 outer=shell.point(a,lip,.13), corner=shell.point(b,lip,.13);
            quad(pose,solid,inner,end,corner,outer,i%5==0 ? 0xf2a758 : METAL[layer]);
            mesh.beam(inner,end,.048,ACCENT[layer],235);
            mesh.beam(outer,corner,.055,0xed9552,245);
            if (i%5==0) {
                Vec3 rim=shell.point(a,lip,.34);
                mesh.beam(inner,rim,.124,0xf49042,255);
                mesh.sparkle(rim,.16,ACCENT[layer]);
            }
            // Radial cooling vanes stand proud of each outer service sector.
            if (layer==2 && i%5==2 && age>13) {
                for(int vane=0;vane<3;vane++) {
                    double u=a+(b-a)*(.12+.30*vane), v=u+(b-a)*.21;
                    double reach=(1.4+(vane==1?.7:0))*ease((age-13-vane*1.4)/6);
                    if (reach<.08) continue;
                    Vec3 foot=shell.point(u,1.54,.04), foot2=shell.point(v,1.54,.04);
                    Vec3 tip=shell.point(u,1.54,reach), tip2=shell.point(v,1.54,reach);
                    quad(pose,solid,foot,foot2,tip2,tip,0x548299);
                    quad(pose,solid,foot,tip,shell.point(u,1.72,reach),shell.point(u,1.72,0),0x243e57);
                    mesh.beam(tip,tip2,.058,0x79f8fd,240);
                }
            }
            if (i%10==0) {
                // These service bays expose the other two radii.
                mesh.beam(outer,shell.point(a,lip+(1.74-lip)*ease(age/6),.2),.065,0xc77639,255);
                continue;
            }
            for(int j=0;j<ROWS;j++) {
                // Hinges unfold successively from the bus toward the far side.
                double opening=ease((age-2-j*1.52)/5.3);
                if (opening<.003) continue;
                double lo=lip+j*ROW, hi=lo+(ROW-.009)*Math.sin(opening*Math.PI*.5);
                double hinge=(ROW-.009)*RADII[layer]*Math.cos(opening*Math.PI*.5);
                if (lo>2.45 || (j>=4 && (i+j)%7==0)) continue;
                double left=a+.003, right=b-.003;
                if (right<=left) continue;
                boolean frame = j==0 || j==4 || i%5==0;
                double lift=frame ? .10 : 0;
                Vec3 p=shell.point(left,lo,lift), q=shell.point(right,lo,lift);
                Vec3 r=shell.point(right,hi,lift+hinge), s=shell.point(left,hi,lift+hinge);
                double lighting=.67+.22*Math.cos(a+shell.roll-2.35)+.09*Math.sin(13*i+j*19);
                int tint=0xff000000 | (int)(Math.clamp(lighting, .32, 1)*255)*0x010101;
                int tile = (j==4 || (j==0 && i%5==0)) ? 3 : layer;
                textured(pose,atlas,p,q,r,s,tint,512+64*tile,512,64,64);
                if (opening<1) mesh.beam(r,s,.042,0xffd36c,(int)(210*(1-opening)));
                if (j==0 || j==4) {
                    double charge=ease((age-7-j*1.52)/3);
                    mesh.beam(p,p.lerp(q,charge),.046,j==4 ? 0xf79a54 : ACCENT[layer],225);
                    if (j==0) quad(pose,solid,p,q,corner,outer,0x354250);
                }
                if (i%5==0) mesh.beam(p,s,.052,0xc77e4a,235);
                if (j==1 && i%2==0) {
                    double pulse = .5+.5*Math.cos(i*ARC*3-time*Math.TAU/120+layer);
                    mesh.beam(p.lerp(q,.26),p.lerp(q,.74),.047,ACCENT[layer],(int)(100+155*pulse));
                }
            }
        }
    }

    private static void relay(BeamMesh mesh, float t) {
        if (t<35 || t>320) return;
        double flash=0;
        for(int i=0;i<StellarTransit.COUNT;i++)
            flash=Math.max(flash,1-Math.abs(t-StellarTransit.arrival(i))/7);
        double opening=ease((t-35)/6.)*ease((320-t)/12.);
        for(int j=0;j<2;j++) {
            double radius=(.61+j*.19+flash*.22)*opening;
            Vec3 prev=EXIT.add(radius,0,0);
            for (int k=1;k<=24;k++) {
                double a=k*Math.TAU/24;
                Vec3 next=EXIT.add(Math.cos(a)*radius,Math.sin(a)*radius,0);
                mesh.beam(prev,next,.039,j==1?0x91ffff:0x4794ee,220);
                prev=next;
            }
        }
        mesh.sparkle(EXIT,opening*(.13+flash*.63),0xddffff);
    }

    private record BuilderPose(OrbitalBuilder.Flight flight, OrbitalBuilder.Delivery delivery) {}

    private static Shell shell(int layer, float time) {
        double roll = layer * 2.1 + time * Math.TAU * (layer == 1 ? -1 : 1)
                / (layer == 0 ? 1200 : layer == 1 ? 1600 : 2400);
        return new Shell(layer, roll);
    }

    /** The camera and the visible tool use the same orbital pose, including approach and docking. */
    static Vec3 target(OrbitalAssembly route, float tick, float time) {
        var frame = builderPose(shell(route.layer(), time), route, tick, route.first() + route.advance(tick));
        if (frame == null) return null;
        return frame.flight.center().lerp(frame.delivery.target(), .26 * frame.delivery.release());
    }

    private static BuilderPose builderPose(Shell shell, OrbitalAssembly route, float t, double front) {
        int id=route.id();
        double arrival=StellarTransit.arrival(id);
        double approach=ease((t-arrival)/(route.start()-arrival-10));
        double release=ease((t-route.start()+10)/10.);
        double dock=ease((t-route.finish()-3)/19.);
        if (dock>=1 || t<=arrival) return null;

        // Smooth the lip at maintenance bays. The gripper follows the same arc as the new rail.
        double a=front*ARC;
        int sector=(int)Math.floor(front);
        double lip=shell.lip(sector);
        double lat=lip+(shell.lip(sector+1)-lip)*ease(front-sector);
        Vec3 weld=shell.point(a,lat,.14);
        Vec3 station=shell.point(a+.051,.88+.037*Math.sin(.14*t+id),
                1.8+.13*Math.sin(t*.22+id*2));
        Vec3 cradle=shell.point(a+.14,.97,.22);
        // Exit, swing in front of the sphere, brake, attach the bus and traverse a dedicated arc.
        double arc=Math.sin(approach*Math.PI);
        Vec3 p=EXIT.lerp(station,approach).add(-1.9*arc,(id%2==0?1:-1)*arc*3.2,arc*9)
                .lerp(cradle,dock);
        double size=(.36+.37*approach)*ease((t-arrival)/4.)*(1-ease((dock-.48)/.52));
        double yaw=1.95*(1-approach)+.56*Math.cos(a+shell.roll)+.15*Math.sin(t*.12+id);
        double bank=-.56*arc+.21*Math.sin(a+shell.roll+.2)+.08*Math.cos(t*.21+id);
        double pitch=-.24+.16*Math.sin(a+shell.roll)+.13*Math.cos(t*.16+id);
        double grip=approach*(.46+.52*Math.sin(Math.PI*release)+.16*Math.sin(t*.27+id))*(1-dock);
        var flight=new OrbitalBuilder.Flight(p,size,yaw,pitch,bank,.24+.7*arc);
        var delivery=new OrbitalBuilder.Delivery(weld,release,grip);
        return new BuilderPose(flight, delivery);
    }

    private static void builder(PoseStack.Pose pose, VertexConsumer atlas, BeamMesh mesh, Shell shell,
                                OrbitalAssembly route, float t, double front) {
        var frame = builderPose(shell, route, t, front);
        if (frame == null) return;
        int id = route.id();
        var flight = frame.flight;
        var delivery = frame.delivery;
        OrbitalBuilder.draw(pose, atlas, flight, delivery, t + id * 7);
        var p = flight.center();
        var weld = delivery.target();
        double bank = flight.bank(), pitch = flight.pitch(), yaw = flight.yaw();
        double power = delivery.release() * (1 - ease((t - route.finish()) / 6.));
        if (power<.001) return;
        for (int side=-1; side<=1; side+=2) {
            Vec3 tip=p.add(new Vec3(.32*side,-.25,-.62).zRot((float)bank)
                    .xRot((float)pitch).yRot((float)yaw));
            mesh.beam(tip,weld,.062,0x39dfff,(int)(95*power));
            mesh.beam(tip,weld,.023,0xc6ffff,(int)(255*power));
        }
        mesh.sparkle(weld,(.24+.10*Math.sin(t*.85+id))*power,0xffda68);
        for(int j=0;j<4;j++) {
            double life=(t*.145+j*.25)%1;
            Vec3 fleck=weld.add(Math.sin(j*2.4+id)*life*.69,Math.cos(j*2.4+id)*life*.69,life*.35);
            mesh.sparkle(fleck,.09*(1-life)*power,0xffa642);
        }
    }

    static VertexConsumer solid(VertexConsumer atlas) {
        return new VertexConsumerWrapper(atlas) {
            @Override public VertexConsumer setUv(float u, float v) {
                return super.setUv(.97f,.97f);
            }
        };
    }

    private static void ringVertex(PoseStack.Pose pose, VertexConsumer out, float x, float y,
                                   float ct, float st, float cr, float sr, int argb) {
        float yr = y * ct, zr = y * st;
        out.addVertex(pose, x * cr - yr * sr, x * sr + yr * cr, zr).setColor(argb)
                .setUv(.97f, .97f).setOverlay(655360).setLight(0xf000f0).setNormal(pose, 0, 1, 0);
    }

    private static void resonanceRing(PoseStack.Pose pose, VertexConsumer solid,
                                      float inner, float outer, float tiltX, float roll, int argb) {
        float ct = (float) Math.cos(tiltX), st = (float) Math.sin(tiltX);
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);
        for (int i = 0; i < RING_SEGMENTS; i++) {
            float c0 = RING_COS[i], s0 = RING_SIN[i];
            float c1 = RING_COS[i + 1], s1 = RING_SIN[i + 1];
            ringVertex(pose, solid, inner * c0, inner * s0, ct, st, cr, sr, argb);
            ringVertex(pose, solid, inner * c1, inner * s1, ct, st, cr, sr, argb);
            ringVertex(pose, solid, outer * c1, outer * s1, ct, st, cr, sr, argb);
            ringVertex(pose, solid, outer * c0, outer * s0, ct, st, cr, sr, argb);
        }
    }

    private static void resonanceHalo(PoseStack.Pose pose, VertexConsumer solid, float time, float resonance) {
        if (resonance < 0.005f) return;
        int outerAlpha = Math.clamp((int) (resonance * 72), 0, 72);
        int innerAlpha = Math.clamp((int) (resonance * 48), 0, 48);
        float roll = time * (float) Math.TAU / 1800f;
        float expand = 0.35f * resonance;
        resonanceRing(pose, solid, 15.8f + expand, 16.9f + expand * 1.8f, TILT[2], roll,
                (outerAlpha << 24) | 0x51ede6);
        resonanceRing(pose, solid, 12.2f + expand * 0.5f, 12.8f + expand, TILT[1], -roll * 1.3f,
                (innerAlpha << 24) | 0x8bcaff);
    }

    static void draw(PoseStack.Pose pose, VertexConsumer atlas, float t, int arrived, float time) {
        draw(pose, atlas, t, arrived, time, 0f);
    }

    static void draw(PoseStack.Pose pose, VertexConsumer atlas, float t, int arrived, float time, float resonance) {
        textured(pose,atlas,new Vec3(-152,76,-25),new Vec3(152,76,-25),new Vec3(152,-76,-25),
                new Vec3(-152,-76,-25),-1,0,0,1024,512);
        drawSystem(pose, atlas, t, arrived, time, resonance);
    }

    static void drawSystem(PoseStack.Pose pose, VertexConsumer atlas, float t, int arrived, float time) {
        drawSystem(pose, atlas, t, arrived, time, 0f);
    }

    static void drawSystem(PoseStack.Pose pose, VertexConsumer atlas, float t, int arrived, float time, float resonance) {
        VertexConsumer solid=solid(atlas);
        BeamMesh mesh=new BeamMesh(pose,solid);
        photosphere(pose,atlas,mesh,time);
        if (t<35) return;
        relay(mesh,t);
        for (int layer=0;layer<3;layer++) {
            Shell shell = shell(layer, time);
            for (OrbitalAssembly route : OrbitalAssembly.ROUTES) {
                if (route.layer()!=layer || (arrived & (1<<route.id()))==0) continue;
                double front=route.first()+route.advance(t);
                structure(pose,atlas,solid,mesh,shell,route,front,t,time);
                builder(pose,atlas,mesh,shell,route,t,front);
            }
        }
        resonanceHalo(pose, solid, time, resonance);
    }
}
