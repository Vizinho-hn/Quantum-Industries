package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.client.render.BeamMesh;
import net.minecraft.world.phys.Vec3;

/** Schematic vacuum display. Annihilation lights travel towards the two opposing readout heads. */
final class TrapRenderer {
    private TrapRenderer() {}
    static void draw(BeamMesh mesh, FacilityRenderer.Frame f) {
        int r = 2 + f.tier;
        var center = new Vec3(.5, r + .5, r + .5);
        float time = f.time;
        int color = f.reserve < 55 ? 0xff864b : f.reserve < 96 ? 0xffce75 : 0x66ffdc;
        if (f.confined > 0) {
            if (f.sinceInjection < 14) {
                var target = center.add(0, -1, r);
                mesh.beam(target, center.add(0, -1, 0), .086, color, 230);
                mesh.sparkle(target, .33, 0xffc65c);
            }
            for (int i = 0; i < f.confined; i++) {
                double offset = i * Math.TAU / f.confined;
                double turn = time * Math.TAU / 24 + offset;
                double wave = time * Math.TAU / 60 + offset;
                var pt = center.add(.30 * Math.cos(turn), (r - 1.43) * Math.sin(wave), .30 * Math.sin(turn));
                mesh.beam(pt.add(0, -.06, 0), pt.add(0, .06, 0), .065, 0xf0fffb, 250);
                mesh.sparkle(pt, .25, color);
                for (int k = 1; k <= 8; k++) {
                    turn -= .21;
                    wave -= .084;
                    var last = center.add(.30 * Math.cos(turn), (r - 1.43) * Math.sin(wave), .30 * Math.sin(turn));
                    mesh.beam(pt, last, .055 - k * .004, color, 255 - k * 17);
                    pt = last;
                }
            }
            for (int side : new int[]{-1, 1}) {
                var electrode = center.add(0, side * (r - 1.08), 0);
                FacilityRenderer.ring(mesh, electrode, .37, color, .04);
                mesh.beam(electrode, center, .014, color, 129);
            }
        }
        if (f.sinceFlash < 14 || f.active && time % 22 < 7) {
            mesh.sparkle(center, .40, 0xfffddb);
            for (int side : new int[]{-1, 1}) {
                var detector = center.add(side * 1.43, 0, 0);
                mesh.beam(center, detector, .052, 0xffebaa, 230);
                mesh.sparkle(detector, .24, 0xffd481);
            }
        }
    }
}
