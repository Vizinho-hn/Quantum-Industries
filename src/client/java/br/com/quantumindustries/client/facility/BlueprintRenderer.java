package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;

/** Scale model of the selected plan. A voxel stands for one cell, even for intricate multiblock parts. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class BlueprintRenderer extends InstrumentViewport<BlueprintRenderer.View> {
    private static final Identifier RAY = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "textures/block/origin_ray.png");
    private record Voxel(Vec3 position, double radius, int color, int index) {}
    private record Model(List<Voxel> voxels, Vec3 marker, int accent, double radius, double height) {}
    public record View(int x0, int y0, int x1, int y1, float scale, ScreenRectangle scissorArea, ScreenRectangle bounds,
                       Model model, float pitch, float yaw) implements PictureInPictureRenderState {}

    public BlueprintRenderer(MultiBufferSource.BufferSource buffers) { super(buffers); }
    @SubscribeEvent public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(View.class, BlueprintRenderer::new);
    }
    @Override public Class<View> getRenderStateClass() { return View.class; }
    @Override protected String getTextureLabel() { return "quantum_blueprint"; }

    /** Per-widget cache. Do not hold references to a level or a console in the shared picture renderer. */
    public static final class Preview {
        private Blueprint plan;
        private Model snapshot;
        private View shown;
        private int cut, matched, pin;
        private boolean progress, locate, single;
        private Block filter;
        private long nextScan;

        public void show(GuiGraphicsExtractor g, int x, int y, int w, int h, Facility core, int ceiling,
                         boolean work, boolean focus, boolean solo, Block selected, int index, float pitch, float yaw) {
            var level = core.getLevel();
            if (level == null) { shown = null; return; }
            long now = level.getGameTime();
            if (core.plan() != plan || cut != ceiling || progress != work || locate != focus || filter != selected ||
                    single != solo || pin != index || core.matched() != matched || now >= nextScan) {
                plan = core.plan();
                cut = ceiling;
                single = solo;
                pin = index;
                progress = work;
                locate = focus;
                filter = selected;
                matched = core.matched();
                nextScan = now + 5;
                Model current = sample(core);
                if (!current.equals(snapshot)) snapshot = current;
            }
            var clip = viewport(g, x, y, w, h);
            double tilt = Math.toRadians(pitch);
            double half = snapshot.radius * Math.sin(tilt) + snapshot.height * Math.cos(tilt);
            float scale = (float) (.48 * Math.min(clip.width() / snapshot.radius, clip.height() / half));
            shown = new View(clip.left(), clip.top(), clip.right(), clip.bottom(), scale, clip, clip, snapshot, pitch, yaw);
            g.submitPictureInPictureRenderState(shown);
        }

        /** The same clipped viewport and scale that produced the image, including compact GUI layouts. */
        public int pick(Blueprint source, double u, double v) {
            if (shown == null || source != plan || u < 0 || u >= 1 || v < 0 || v >= 1) return -1;
            var ray = new BlueprintRay((u - .5) * shown.bounds.width() / shown.scale,
                    (v - .5) * shown.bounds.height() / shown.scale,
                    snapshot.radius + snapshot.height + 4, shown.pitch, shown.yaw);
            for (var part : snapshot.voxels) {
                if (part.radius < .2) continue; // Context dots in a material filter are deliberately transparent to picking.
                var p = part.position;
                ray.test(part.index, p.x, p.y, p.z, part.radius);
            }
            return ray.cell();
        }

        private Model sample(Facility core) {
            BlockPos base = core.getBlockPos();
            int x0 = base.getX(), z0 = base.getZ(), x1 = x0, z1 = z0;
            for (var cell : plan.cells()) {
                var pos = cell.pos();
                x0 = Math.min(x0, pos.getX());
                x1 = Math.max(x1, pos.getX());
                z0 = Math.min(z0, pos.getZ());
                z1 = Math.max(z1, pos.getZ());
            }
            // Use actual positions, including shifted and rectangular plans, rather than assuming a square.
            var origin = new Vec3((x0 + x1) * .5, base.getY() + (single ? cut : cut * .5), (z0 + z1) * .5);
            var console = Vec3.atLowerCornerOf(base).subtract(origin);
            var parts = new ArrayList<Voxel>(plan.required() + 1);
            if (!single || cut == 0) parts.add(new Voxel(console, .5, 0xd897fc, -1));
            double radius = Math.hypot(console.x, console.z) + .75;
            Vec3 marker = null;
            var problem = core.problem();
            int accent = locate ? 0xff5346 : 0x57eeff;
            for (int i = 0; i < plan.cells().size(); i++) {
                var cell = plan.cells().get(i);
                if (cell.layer() > cut) break;
                if (single && cell.layer() < cut) continue;
                var center = Vec3.atLowerCornerOf(cell.pos()).subtract(origin);
                radius = Math.max(radius, Math.hypot(center.x, center.z) + .75);
                var fault = cell == problem ? core.fault() : cell.test(core.getLevel());
                boolean empty = cell.optional() && fault == Blueprint.Fault.OK && core.getLevel().isEmptyBlock(cell.pos());
                if (cell.block() == Blocks.AIR && fault == Blueprint.Fault.OK) continue;
                if (filter != null && (cell.block() != filter || cell.optional())) {
                    if (cell.block() != Blocks.AIR) parts.add(new Voxel(center, .12, 0x546985, -1));
                    continue;
                }
                boolean active = false;
                for (int drone = 0; drone < core.crew().size(); drone++) {
                    if (core.crew().target(drone) == cell) active = true;
                }
                int color = switch (fault) {
                    case UNLOADED -> 0x838198;
                    case MISSING -> progress ? 0xf5b75e : material(cell.block());
                    case OK -> empty ? 0x64cfff : progress ? 0x60dfbf : material(cell.block());
                    default -> 0xff5446;
                };
                if ((locate && cell == problem) || pin == i) {
                    marker = center;
                    color = accent;
                } else if (active) color = 0xfffaac;
                parts.add(new Voxel(center, empty ? .23 : .46, color, i));
            }
            return new Model(List.copyOf(parts), marker, accent, radius, (single ? 0 : cut * .5) + (marker == null ? .6 : 1.7));
        }
    }

    private static int material(Block b) {
        if (b instanceof HatchBlock) return 0x75f4c8;
        if (b == ModBlocks.INVAR_FRAME.get() || b == ModBlocks.ORBITAL_TRUSS.get()
                || b == ModBlocks.PLASMA_WALL.get()) return 0x839dbd;
        if (b == ModBlocks.TOROIDAL_COIL.get() || b == ModBlocks.LIGHT_BUS.get()
                || b == ModBlocks.TOKAMAK_SOLENOID.get() || b == ModBlocks.RF_CAVITY.get()) return 0xffad5e;
        if (b == ModBlocks.HEAT_LOOP.get() || b == ModBlocks.ORBITAL_RADIATOR.get()
                || b == ModBlocks.COOLING_FIN.get()) return 0x50cbff;
        if (b == ModBlocks.COLLECTOR_WING.get() || b == ModBlocks.PULSE_GUIDE.get()
                || b == ModBlocks.CONTAINMENT_BAND.get()) return 0x5481ba;
        return 0xcadff2;
    }

    @Override protected void drawInstrument(View view, PoseStack pose) {
        pose.scale(1, -1, -1);
        pose.mulPose(Axis.XP.rotationDegrees(view.pitch));
        pose.mulPose(Axis.YP.rotationDegrees(view.yaw));
        pose.last().normal().identity().rotateX((float)Math.PI + .4f);
        var out = bufferSource.getBuffer(RenderTypes.entityTranslucentEmissive(RAY));
        for (var part : view.model.voxels) voxel(pose.last(), out, part);
        var p = view.model.marker;
        if (p != null) {
            var mesh = new BeamMesh(pose.last(), out);
            var tip = p.add(0, 1.28, 0);
            for (int i = 0; i < 4; i++) {
                var dir = new Vec3(i == 0 ? 1 : i == 1 ? -1 : 0, 0, i == 2 ? 1 : i == 3 ? -1 : 0);
                var top = p.add(0, .56, 0);
                mesh.beam(top.add(dir.scale(.83)), top.add(dir.scale(1.5)), .105, 0xffeda8, 250);
            }
            mesh.beam(p.add(0, .49, 0), tip, .115, view.model.accent, 255);
            mesh.sparkle(tip, .41, 0xffdf9a);
            FacilityRenderer.ring(mesh, p.add(0, .5, 0), .74, view.model.accent, .125);
        }
    }

    private static void voxel(PoseStack.Pose pose, VertexConsumer out, Voxel part) {
        var p = part.position;
        double r = part.radius;
        var a = p.add(-r, -r, -r);
        var b = p.add(r, -r, -r);
        var c = p.add(r, -r, r);
        var d = p.add(-r, -r, r);
        var e = p.add(-r, r, -r);
        var f = p.add(r, r, -r);
        var h = p.add(r, r, r);
        var k = p.add(-r, r, r);
        int side = (part.color & 0xfefefe) >> 1;
        int front = side + ((part.color & 0xfcfcfc) >> 2);
        StellarConstruction.quad(pose, out, k, h, f, e, part.color);
        StellarConstruction.quad(pose, out, b, a, e, f, front);
        StellarConstruction.quad(pose, out, d, c, h, k, front);
        StellarConstruction.quad(pose, out, c, b, f, h, side);
        StellarConstruction.quad(pose, out, a, d, k, e, side);
    }
}
