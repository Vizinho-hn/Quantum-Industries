package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.AcceleratorPhysics;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ParticleAccelerator;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Layer hints are client geometry only. No display entities, marker blocks or chunk requests. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class FacilityRenderer implements BlockEntityRenderer<Facility, FacilityRenderer.Frame> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/origin_ray.png");
    private final ItemModelResolver items;
    private record Ghost(Vec3 pos, Vec3 arrow, int color, boolean first) {}
    public static final class Frame extends BlockEntityRenderState {
        final List<Ghost> ghosts = new ArrayList<>();
        final ItemStackRenderState specimen = new ItemStackRenderState();
        ProcessAssembly assembly;
        float facing, motion, time;
        int tier, heat, load, step;
        int freqMHz, effPct, fins, completedQuadrants;
        boolean active, isAccelerator;
    }
    public FacilityRenderer(BlockEntityRendererProvider.Context context) { items = context.itemModelResolver(); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.FACILITY_ENTITY.get(), FacilityRenderer::new);
    }
    @Override public Frame createRenderState() { return new Frame(); }
    @Override public void extractRenderState(Facility machine, Frame f, float partial, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(machine, f, partial, camera, overlay);
        f.ghosts.clear();
        f.specimen.clear();
        f.assembly = ProcessAssembly.of(machine.getBlockState());
        var level = machine.getLevel();
        if (level == null) return;
        f.facing = 180 - machine.front().toYRot();
        f.motion = machine.motion(partial);
        f.time = Math.floorMod(level.getGameTime(), 7200) + partial;
        f.tier = machine.tier();
        f.heat = machine.heat();
        f.load = machine instanceof Cabinet cabinet ? cabinet.busy() : machine.load();
        f.active = machine.running();
        f.step = machine.progress();
        if (machine instanceof ParticleAccelerator acc) {
            f.isAccelerator = true;
            f.freqMHz = acc.frequencyMHz();
            f.effPct = acc.efficiencyPercent();
            f.fins = acc.fins();
            f.completedQuadrants = acc.completedQuadrants();
            if (acc.hasCartridge()) {
                items.updateForTopItem(f.specimen, new ItemStack(ModItems.MINERAL_CARTRIDGE.get()),
                        ItemDisplayContext.FIXED, level, null, 0);
            }
        } else {
            f.isAccelerator = false;
            if (machine instanceof Calibration && f.step > 0 && f.step < machine.duration())
                items.updateForTopItem(f.specimen, new ItemStack(ModItems.RAW_CORE.get()), ItemDisplayContext.FIXED, level, null, 0);
        }
        if (!machine.projected()) return;
        for (var cell : machine.plan().cells()) {
            if (cell.layer() != machine.layer()) continue;
            var fault = cell.test(level);
            if (fault == Blueprint.Fault.UNLOADED || fault == Blueprint.Fault.BORDER) continue;
            if (fault == Blueprint.Fault.OK && (!cell.optional() || !level.isEmptyBlock(cell.pos()))) continue;
            var pos = Vec3.atCenterOf(cell.pos().subtract(machine.getBlockPos()));
            int color = switch (fault) {
                case MISSING -> 0xffcf76;
                case OK -> 0x77cdff;
                default -> 0xff4f31;
            };
            var arrow = cell.face() == null ? Vec3.ZERO : Vec3.atLowerCornerOf(cell.face().getUnitVec3i());
            f.ghosts.add(new Ghost(pos, arrow, color, cell == machine.problem()));
        }
    }
    @Override public void submit(Frame f, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!f.ghosts.isEmpty()) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> shadows(new BeamMesh(matrix, out), f));
        if (f.assembly == null) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(f.facing));
        pose.translate(-.5, 0, -.5);
        f.assembly.submit(pose, f.motion / 60, f.active ? 1 : 0, collector, f.lightCoords);
        if (!f.specimen.isEmpty()) {
            pose.pushPose();
            if (f.isAccelerator) {
                pose.translate(.5, 2.5, .5);
                pose.mulPose(Axis.YP.rotationDegrees(f.motion * 4.5f));
                pose.scale(.5f, .5f, .5f);
            } else {
                pose.translate(.5, 1.5, 1.5);
                pose.mulPose(Axis.YP.rotationDegrees(f.motion * 3.5f));
                pose.scale(.53f, .53f, .53f);
            }
            f.specimen.submit(pose, collector, 0xf000f0, 655360, 0);
            pose.popPose();
        }
        if (f.isAccelerator) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> liveScreen(new BeamMesh(matrix, out), f));
        if (f.active) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> cycle(new BeamMesh(matrix, out), f));
        pose.popPose();
    }

    private static void shadows(BeamMesh mesh, Frame f) {
        int pulse = (int) (36 * Math.cos(f.time * Math.TAU / 36));
        for (var mark : f.ghosts) {
            var center = mark.pos;
            double r = mark.color == 0xff4f31 ? .516 : .454;
            double w = mark.first ? .045 : .024;
            int alpha = (mark.first ? 218 : 145) + pulse;
            for (double i : new double[]{-r, r}) for (double j : new double[]{-r, r}) {
                mesh.beam(center.add(-r, i, j), center.add(r, i, j), w, mark.color, alpha);
                mesh.beam(center.add(i, -r, j), center.add(i, r, j), w, mark.color, alpha);
                mesh.beam(center.add(i, j, -r), center.add(i, j, r), w, mark.color, alpha);
            }
            if (mark.arrow != Vec3.ZERO) {
                var head = center.add(mark.arrow.scale(.82));
                var foot = center.add(mark.arrow.scale(.60));
                mesh.beam(center, head, .047, mark.color, 247);
                mesh.beam(head, foot.add(0, .18, 0), .048, mark.color, 247);
                mesh.beam(head, foot.add(0, -.18, 0), .048, mark.color, 247);
            }
        }
    }
    private static void cycle(BeamMesh mesh, Frame f) {
        if (f.assembly == ProcessAssembly.CALIBRATION_CHAMBER) {
            double pulse = .5 + .5 * Math.cos(f.motion * Math.TAU / 20);
            mesh.beam(new Vec3(.5, 1, 1.5), new Vec3(.5, 2, 1.5), .05 + pulse * .065, 0x77fff1, 245);
            ring(mesh, new Vec3(.5, 1.25 + pulse * .50, 1.5), .41, 0x83faff, .027);
            mesh.sparkle(new Vec3(.5, 1.5, 1.5), .24 + .21 * pulse, 0xffcc72);
        } else if (f.assembly == ProcessAssembly.CABINET_CONSOLE) {
            int r = f.tier + 1;
            int tone = f.heat > 650 ? 0xff7145 : 0x54fcd9;
            for (int i = 0; i < f.load; i++) {
                double t = (f.motion / 40 + .25 * i) % 1;
                double dir = i % 2 == 0 ? 1 : -1;
                Vec3 start = new Vec3(.5 + (.43 + i * .12) * dir, 1 + .12 * i, .48);
                Vec3 end = new Vec3(.5 + dir * (r - .55), 1.4 + i * .23, r + .10);
                mesh.beam(start, end, .035, tone, 140);
                mesh.sparkle(start.lerp(end, t), .15, 0xffcf78);
                mesh.beam(end, new Vec3(.5, 1.65, r + .5), .027, tone, 203);
            }
        } else if (f.assembly == ProcessAssembly.PARTICLE_ACCELERATOR) {
            double pulse = .5 + .5 * Math.cos(f.motion * Math.TAU / 16);
            mesh.beam(new Vec3(.5, 2.0, .5), new Vec3(.5, 3.0, .5), .045 + .03 * pulse, 0x77fff1, 230);
            Vec3[] corners = {
                    new Vec3(7.5, 2.5, .5),
                    new Vec3(-6.5, 2.5, .5),
                    new Vec3(-6.5, 2.5, 14.5),
                    new Vec3(7.5, 2.5, 14.5)
            };
            for (int q = 0; q < 4; q++) {
                boolean done = q < f.completedQuadrants;
                int color = done ? 0x8df8ff : 0x2ec7db;
                int alpha = done ? 235 : 145;
                mesh.beam(corners[q], corners[(q + 1) & 3], done ? .06 : .038, color, alpha);
            }
            double lap = (f.motion / 12.0) % 4.0;
            int seg = (int) lap;
            Vec3 packet = corners[seg].lerp(corners[(seg + 1) & 3], lap - seg);
            mesh.sparkle(packet, .22 + .08 * pulse, 0x9cfaff);
        }
    }
    private static void liveScreen(BeamMesh mesh, Frame f) {
        double x0 = .22, x1 = .78, y0 = .27, y1 = .51, z = .03;
        Vec3 prev = null;
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            int freq = AcceleratorPhysics.MIN_FREQ + (int) Math.round(t * (AcceleratorPhysics.MAX_FREQ - AcceleratorPhysics.MIN_FREQ));
            double eff = AcceleratorPhysics.efficiency(freq, f.fins, f.heat);
            double px = x0 + t * (x1 - x0);
            double py = y0 + ((eff - 0.50) / 0.50) * (y1 - y0);
            Vec3 cur = new Vec3(px, py, z);
            if (prev != null) mesh.beam(prev, cur, .012, 0x4de6f5, 200);
            prev = cur;
        }
        double curT = (f.freqMHz - AcceleratorPhysics.MIN_FREQ) / (double) (AcceleratorPhysics.MAX_FREQ - AcceleratorPhysics.MIN_FREQ);
        double curX = x0 + Math.clamp(curT, 0.0, 1.0) * (x1 - x0);
        double curY = y0 + Math.clamp((f.effPct / 100.0 - 0.50) / 0.50, 0.0, 1.0) * (y1 - y0);
        int markerColor = switch (AcceleratorPhysics.regime(f.freqMHz, f.fins, f.heat)) {
            case OPTIMAL -> 0x8de7c0;
            case UNDERTUNED -> 0xffcf76;
            case HEATING, OVERDRIVE -> 0xff5a3d;
        };
        mesh.sparkle(new Vec3(curX, curY, z - .005), .038, markerColor);
    }
    static void ring(BeamMesh mesh, Vec3 center, double r, int color, double width) {
        var current = center.add(r, 0, 0);
        for (int i = 1; i <= 24; i++) {
            double a = Math.TAU * i / 24;
            var next = center.add(r * Math.cos(a), 0, r * Math.sin(a));
            mesh.beam(current, next, width, color, 222);
            current = next;
        }
    }
    @Override public AABB getRenderBoundingBox(Facility machine) {
        var box = new AABB(machine.getBlockPos());
        if (!machine.projected() && !machine.running()) return box;
        var plan = machine.plan();
        int side = Math.max(plan.depth(), plan.width());
        return box.inflate(side + 1, 1, side + 1).expandTowards(0, plan.height(), 0);
    }
}
