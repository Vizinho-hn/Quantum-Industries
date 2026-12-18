package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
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
        boolean active;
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
        if (machine instanceof Calibration && f.step > 0 && f.step < machine.duration())
            items.updateForTopItem(f.specimen, new ItemStack(ModItems.RAW_CORE.get()), ItemDisplayContext.FIXED, level, null, 0);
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
            pose.translate(.5, 1.5, 1.5);
            pose.mulPose(Axis.YP.rotationDegrees(f.motion * 3.5f));
            pose.scale(.53f, .53f, .53f);
            f.specimen.submit(pose, collector, 0xf000f0, 655360, 0);
            pose.popPose();
        }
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
        }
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
