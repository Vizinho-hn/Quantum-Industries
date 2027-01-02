package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.client.render.BeamMesh;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.DispatchYard;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.FissionPlant;
import br.com.quantumindustries.facility.FusionPlant;
import br.com.quantumindustries.facility.GeothermalPlant;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.facility.OperatingCurve;
import br.com.quantumindustries.facility.PrecisionLine;
import br.com.quantumindustries.facility.IsotopeCascade;
import br.com.quantumindustries.facility.Synchrotron;
import br.com.quantumindustries.facility.PositronTrap;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.resources.model.geometry.BakedQuad;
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
    private static final Identifier CRYOSTAT = Identifier.fromNamespaceAndPath("quantumindustries",
            "textures/block/dilution_refrigerator.png");
    private static final Identifier RAY = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/origin_ray.png");
    private static final float MAX_STACK = 5;
    private final ItemModelResolver items;
    /** Exterior of each visible free room, measured again every two seconds. */
    private final java.util.Map<Facility, CryoRoomTrim> trims = new java.util.WeakHashMap<>();
    private record Pallet(float x, int count, ItemStackRenderState model) {}
    private record Ghost(Vec3 pos, Vec3 arrow, int color, boolean first) {}
    public static final class Frame extends BlockEntityRenderState {
        final List<ConstructionRenderer.Lift> lifts = new ArrayList<>();
        final List<Ghost> ghosts = new ArrayList<>();
        private Ghost guide;
        private List<BakedQuad> preview = List.of();
        final ItemStackRenderState specimen = new ItemStackRenderState();
        final ItemStackRenderState trolley = new ItemStackRenderState();
        final List<Pallet> pallets = new ArrayList<>();
        float slide, lift, fraction;
        ProcessAssembly assembly;
        float facing, motion, time;
        int tier, heat, load, step;
        int builtPercent;
        boolean active, ring, detector, trap;
        SteamGallery.Reading steam;
        int trains;
        int confined, reserve, panels, meridians, orbits, online;
        boolean brainBuilt, stellar;
        float construction;
        int localBuilders, bath, radius, aperture, stage;
        boolean cabinet, stable, superconducting, enterable, flooded, legacyCabinet, roomy, freeRoom;
        CryoRoomTrim trim;
        int lamps;
        float coreX, coreY, coreZ, ceiling, stack, bathLevel;
        /** Camera height and distance behind the front wall, in blocks from the console. */
        double eye, depth;
        float sinceInjection, sinceFlash, returnFlash;
        int echoes, presses, filled;
        boolean nano, wind;
        FusionRenderer.State fusion;
        TokamakJacket jacket;
        OperatingCurve curve;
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
        f.guide = null;
        f.preview = List.of();
        f.lifts.clear();
        f.specimen.clear();
        f.trolley.clear();
        f.pallets.clear();
        f.assembly = ProcessAssembly.of(machine.getBlockState());
        f.curve = machine instanceof OperatingCurve.Instrument instrument ? instrument.curve() : null;
        var level = machine.getLevel();
        if (level == null) return;
        f.facing = 180 - machine.front().toYRot();
        f.motion = machine.motion(partial);
        f.time = Math.floorMod(level.getGameTime(), 7200) + partial;
        f.tier = machine.tier();
        f.builtPercent = machine.crew().active()
                ? 100 * machine.matched() / Math.max(1, machine.plan().required()) : -1;
        f.heat = machine.heat();
        f.cabinet = machine instanceof Cabinet && machine.complete();
        f.radius = f.cabinet ? ((Cabinet) machine).radius() : 0;
        f.aperture = f.cabinet ? machine.plan().height() - 2 : 0;
        f.bath = f.cabinet ? ((Cabinet) machine).bathLevel() : 0;
        f.stable = f.cabinet && ((Cabinet) machine).ready();
        f.freeRoom = f.cabinet && ((Cabinet) machine).customRoom();
        f.trim = null;
        if (f.freeRoom) {
            var chamber = (Cabinet) machine;
            f.trim = CryoRoomTrim.of(trims.get(machine), chamber, level);
            f.lamps = CryoRoomTrim.tone(chamber);
            trims.put(machine, f.trim);
            if (f.bath > 0 && f.trim.submerged(camera.x, camera.y, camera.z, f.bath))
                CryoSubmersionOverlay.mark(level.getGameTime(), f.heat >= 700);
            var core = chamber.coreOffset();
            var back = machine.front().getOpposite();
            var left = machine.front().getClockWise();
            f.coreX = .5f + core.getX() * left.getStepX() + core.getZ() * left.getStepZ();
            f.coreY = core.getY();
            f.coreZ = .5f + core.getX() * back.getStepX() + core.getZ() * back.getStepZ();
            f.ceiling = f.coreY + 1 + chamber.headroom();
            // The widest stage spans 0.83 of the height, so the walls limit the stack before it is stretched.
            f.stack = Math.min(Math.min(chamber.headroom(), MAX_STACK), (chamber.reach() + .5f) / .42f);
            f.stage = br.com.quantumindustries.facility.CabinetPart.COUNT;
            f.superconducting = chamber.superconducting();
            f.enterable = false;
            f.flooded = f.bath > 0;
            f.legacyCabinet = false;
            f.roomy = false;
            f.bathLevel = 0;
        } else if (f.cabinet) {
            var rack = (Cabinet) machine;
            f.stage = rack.stage();
            f.superconducting = rack.superconducting();
            f.enterable = rack.enterable();
            f.flooded = rack.flooded();
            f.legacyCabinet = rack.legacySize();
            f.roomy = rack.roomy();
            f.eye = camera.y - machine.getBlockPos().getY();
            f.depth = .5 - camera.subtract(Vec3.atCenterOf(machine.getBlockPos()))
                    .dot(Vec3.atLowerCornerOf(machine.front().getUnitVec3i()));
            f.bathLevel = rack.shownBath(level.getGameTime() + partial);
        } else {
            f.stage = 0;
            f.superconducting = f.enterable = f.flooded = f.legacyCabinet = f.roomy = false;
            f.bathLevel = 0;
        }
        f.load = machine instanceof Cabinet cabinet ? cabinet.busy() : machine.load();
        f.active = machine.running();
        f.step = machine.progress();
        f.orbits = f.meridians = f.online = 0;
        f.brainBuilt = machine instanceof MatrioshkaBrain && machine.complete();
        f.localBuilders = 0;
        f.construction = 0;
        f.stellar = f.brainBuilt && level.dimension() == net.minecraft.world.level.Level.END;
        if (machine instanceof MatrioshkaBrain brain && brain.commissioned()) {
            f.construction = brain.constructionTime(partial);
            f.localBuilders = brain.localBuilders();
            f.orbits = brain.grid().structure();
            f.online = brain.grid().online();
            f.meridians = brain.activeMask();
        }
        if (machine instanceof FusionPlant plant && plant.complete()) {
            f.fusion = FusionRenderer.state(plant, partial);
            f.jacket = TokamakJacket.of(plant);
        } else {
            f.fusion = null;
            f.jacket = null;
        }
        f.steam = machine instanceof FissionPlant reactor && machine.complete() ? SteamGallery.Reading.of(reactor) : null;
        f.trains = machine instanceof GeothermalPlant && machine.complete() ? 1 + machine.tier() : 0;
        f.fraction = machine.statusProgress();
        f.presses = f.filled = 0;
        f.wind = machine instanceof IsotopeCascade cascade && cascade.stellar();
        f.nano = false;
        if (machine instanceof PrecisionLine line && line.complete()) {
            f.presses = line.lanes();
            f.filled = line.batch();
            f.nano = line.job() == PrecisionLine.Job.SWARM;
            if (f.filled > 0) {
                var item = f.fraction >= .63f ? line.job().product(1) : line.job().carrier(1);
                items.updateForTopItem(f.specimen, item, ItemDisplayContext.FIXED, level, null, 0);
                items.updateForTopItem(f.trolley, line.job().feed(1), ItemDisplayContext.FIXED, level, null, 0);
                float delta = (machine.displayStep(partial) - f.step) / 5f;
                f.fraction = Math.min(1, (f.step + delta * f.curve.percent()) / machine.duration());
            }
        }
        f.echoes = 0;
        f.returnFlash = 0;
        if (machine instanceof ReconstructionChamber chamber && chamber.complete() && chamber.enabled()) {
            f.echoes = chamber.linked() ? chamber.stored() : 0;
            f.returnFlash = chamber.flash(partial);
        }
        f.trap = machine instanceof PositronTrap && machine.complete();
        if (f.trap && machine instanceof PositronTrap trap) {
            f.confined = trap.confined();
            f.reserve = trap.reserve();
            f.sinceInjection = level.getGameTime() - trap.injected() + partial;
            f.sinceFlash = trap.flash() > 0 ? level.getGameTime() - trap.flash() + partial : Float.POSITIVE_INFINITY;
        }
        f.ring = machine instanceof Synchrotron && machine.complete();
        f.detector = f.ring && machine.enabled() && (f.step > 0 || f.active);
        if (f.ring && f.active && machine instanceof Synchrotron accelerator) {
            float delta = (machine.displayStep(partial) - f.step) / 5f;
            int boundary = (accelerator.marks() + 1) * 1000;
            f.fraction = Math.min(boundary, f.step + delta * accelerator.efficiency()) / machine.duration();
        }
        f.panels = 0;
        if (machine instanceof Calibration lab && f.step < machine.duration()) {
            var held = lab.specimen();
            if (!held.isEmpty()) {
                f.panels = lab.panels();
                if (f.panels > 1) held = new ItemStack(ModItems.PANEL_BLANK.get());
                items.updateForTopItem(f.specimen, held, ItemDisplayContext.FIXED, level, null, 0);
            }
        }
        if (machine instanceof DispatchYard yard && yard.complete()) {
            items.updateForTopItem(f.trolley, new ItemStack(ModItems.GANTRY_TROLLEY.get()), ItemDisplayContext.NONE, level, null, 0);
            items.updateForTopItem(f.specimen, yard.cargo(), ItemDisplayContext.NONE, level, null, 0);
            f.slide = yard.trolleyX(partial);
            f.lift = yard.trolleyY(partial);
            for (int i = 0; i < yard.bays(); i++) {
                if (yard.target(i) == null || yard.stored(i) <= 0) continue;
                var model = new ItemStackRenderState();
                items.updateForTopItem(model, yard.target(i).icon(), ItemDisplayContext.NONE, level, null, 0);
                int count = Math.clamp(1 + yard.stored(i) / 5, 1, 3);
                f.pallets.add(new Pallet(.5f - yard.offset(i), count, model));
            }
        }
        if (machine.crew().size() > 0) ConstructionRenderer.extract(machine, f, items, partial);
        var marked = AssemblyGuide.target(machine);
        if (marked != null && level.hasChunkAt(marked.pos()) && !net.minecraft.client.Minecraft.getInstance().options.hideGui) {
            var center = Vec3.atCenterOf(marked.pos().subtract(machine.getBlockPos()));
            var face = marked.face() == null ? Vec3.ZERO : Vec3.atLowerCornerOf(marked.face().getUnitVec3i());
            f.guide = new Ghost(center, face, AssemblyGuide.ink(machine), true);
            f.ghosts.add(f.guide);
            if (!marked.state().isAir() && level.isEmptyBlock(marked.pos())) f.preview = BlueprintBlocks.get(marked.state());
        }
        if (!machine.projected()) return;
        var peer = machine instanceof Synchrotron ring && !ring.docked() ? ring.trapPosition()
                : machine instanceof PositronTrap trap && !trap.paired() ? trap.ringPosition() : null;
        if (peer != null) {
            var center = Vec3.atCenterOf(peer.subtract(machine.getBlockPos()));
            var arrow = Vec3.atLowerCornerOf(machine.front().getOpposite().getUnitVec3i());
            f.ghosts.add(new Ghost(center, arrow, 0x5af1e2, true));
        }
        for (var cell : machine.plan().cells()) {
            if (cell.layer() != machine.layer() || (f.guide != null && cell.equals(marked))) continue;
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
        if (!f.preview.isEmpty()) {
            // A full-sized block would hide the orientation arrow and suggest the player can stand on it.
            var center = f.guide.pos;
            var preview = f.preview;
            pose.pushPose();
            pose.translate(center.x, center.y, center.z);
            pose.scale(.82f, .82f, .82f);
            pose.translate(-.5, -.5, -.5);
            collector.submitCustomGeometry(pose, RenderTypes.translucentMovingBlock(), (matrix, out) -> {
                var light = BlueprintBlocks.light(0x9082e6ff);
                for (var quad : preview) out.putBakedQuad(matrix, quad, light);
            });
            pose.popPose();
        }
        if (!f.ghosts.isEmpty()) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> shadows(new BeamMesh(matrix, out), f));
        if (f.trim != null) f.trim.submit(pose, collector, f.lamps);
        if (f.freeRoom && f.bath > 0 && f.trim != null) f.trim.submitBath(pose, collector, f.bath, f.heat, f.time);
        if (!f.lifts.isEmpty()) ConstructionRenderer.submit(f, pose, collector);
        if (f.assembly == null) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(f.facing));
        pose.translate(-.5, 0, -.5);
        f.assembly.submit(pose, f.motion / 60, f.active ? 1 : 0, collector, f.lightCoords);
        if (f.curve != null) {
            pose.pushPose();
            if (f.assembly == ProcessAssembly.CALIBRATION_CHAMBER) {
                // This bench has an 8 × 3.5 pixel sight below the rotating lens.
                pose.translate(.246, .225, .009);
                pose.scale(.675f, .335f, .35f);
            }
            scope(pose, collector, f);
            pose.popPose();
        }
        if (f.steam != null) {
            f.steam.submit(pose, collector, f.lightCoords, f.time, f.motion);
            pose.pushPose();
            pose.translate(0, 2 + f.tier, 1);
            ProcessAssembly.TURBINE_STAGE.submit(pose, f.motion / 22, f.active ? 1 : 0, collector,
                    f.active ? 0xf000f0 : f.lightCoords);
            pose.popPose();
        }
        for (int i = 0; i < f.trains; i++) {
            pose.pushPose();
            pose.translate(0, 2 + i, 2 + f.tier);
            ProcessAssembly.TURBINE_STAGE.submit(pose, f.motion / (18 + 3 * i), f.active ? 1 : 0, collector,
                    f.active ? 0xf000f0 : f.lightCoords);
            pose.popPose();
        }
        if (f.cabinet) refrigerator(f, pose, collector);
        if (!f.freeRoom && f.roomy) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> reflections(new BeamMesh(matrix, out), f));
        if (!f.freeRoom && f.bathLevel > 0.005f) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> bath(new BeamMesh(matrix, out), f));
        if (f.presses > 0) LineRenderer.submit(f, pose, collector);
        else if (!f.trolley.isEmpty()) trolley(f, pose, collector);
        else if (!f.specimen.isEmpty()) {
            pose.pushPose();
            pose.translate(.5, 1.5, 1.5);
            if (f.panels == 0) {
                pose.mulPose(Axis.YP.rotationDegrees(f.motion * 3.5f));
                pose.scale(.53f, .53f, .53f);
                f.specimen.submit(pose, collector, 0xf000f0, 655360, 0);
            } else {
                pose.translate(0, 0, -.04 * (f.panels - 1));
                pose.mulPose(Axis.ZP.rotationDegrees(f.curve.setting()));
                pose.scale(.80f, .80f, .80f);
                for (int i = 0; i < f.panels; i++) {
                    f.specimen.submit(pose, collector, i == 0 ? 0xf000f0 : f.lightCoords, 655360, 0);
                    pose.translate(0, 0, .1);
                }
            }
            pose.popPose();
        }
        if (f.fusion != null) {
            f.jacket.submit(pose, collector, f.lightCoords, f.fusion);
            if (f.fusion.field() > 0)
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                        (matrix, out) -> FusionRenderer.draw(matrix, out, f.fusion));
        } else if (f.assembly == ProcessAssembly.RECONSTRUCTION_CHAMBER) {
            if (f.active || f.echoes != 0 || f.returnFlash > 0)
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                        (matrix, out) -> EchoRenderer.draw(new BeamMesh(matrix, out), f));
        } else if (f.brainBuilt || f.orbits != 0) {
            if (f.stellar) {
                pose.pushPose();
                pose.translate(.5, 0, .5);
                pose.mulPose(Axis.YP.rotationDegrees(180));
                pose.translate(-.5, 0, -.5);
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(MatrioshkaSky.ATLAS),
                        (matrix, out) -> DroneGateway.draw(matrix, out, f.construction, f.localBuilders, f.time));
                pose.popPose();
            }
            if (f.brainBuilt) {
                collector.submitCustomGeometry(pose, RenderTypes.entityCutout(RAY),
                        (matrix, out) -> OrbitalRenderer.shell(matrix, out, f));
            }
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                    (matrix, out) -> OrbitalRenderer.draw(new BeamMesh(matrix, out), f));
        } else if (f.trap) {
            TrapRenderer.submit(f, pose, collector);
            if (f.confined > 0 || PenningDisplay.coincidence(f.sinceFlash))
                collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                        (matrix, out) -> TrapRenderer.draw(new BeamMesh(matrix, out), f));
        } else if (f.ring) {
            DiffractionRenderer.submit(f, pose, collector);
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                    (matrix, out) -> BeamlineRenderer.draw(new BeamMesh(matrix, out), f));
        } else if (f.active && f.presses > 0) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> LineRenderer.inspect(new BeamMesh(matrix, out), f));
        else if (f.active) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
                (matrix, out) -> cycle(new BeamMesh(matrix, out), f));
        pose.popPose();
    }

    /** Places the bones of one atlas in a single submission. A large chamber has hundreds of plates. */
    private record Kit(PoseStack pose, VertexConsumer out, QksCompiledModel model, int light) {
        static Kit of(PoseStack.Pose root, VertexConsumer out, QksCompiledModel model, int light) {
            var pose = new PoseStack();
            pose.mulPose(root.pose());
            return new Kit(pose, out, model, light);
        }
        void put(String name, float x, float y, float z, float turn) { put(name, x, y, z, 1, turn, light, -1); }
        void put(String name, float x, float y, float z, float scale, float turn, int glow, int color) {
            var bone = model.bone(name);
            if (bone == null) return;
            pose.pushPose();
            pose.translate(x + .5f, y, z + .5f);
            if (turn != 0) pose.mulPose(Axis.YP.rotationDegrees(turn));
            pose.scale(scale, scale, scale);
            pose.translate(-.5f, 0, -.5f);
            QksCompiledModel.submitBone(bone, pose.last(), out, glow, color);
            pose.popPose();
        }
    }

    private static void refrigerator(Frame f, PoseStack pose, SubmitNodeCollector collector) {
        var model = QksModelCache.get("dilution_refrigerator");
        if (f.freeRoom) {
            // The real walls, windows and racks replace the decorative lining. CryoRoomTrim draws the outer armour.
            if (f.stack <= 0) return;
            float s = Math.max(.3f, f.stack / 4f);
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CRYOSTAT), (root, out) -> {
                var kit = Kit.of(root, out, model, f.lightCoords);
                lustreAt(f, kit, f.coreX - .5f, f.ceiling - 4 * s, f.coreZ - .5f, s, 5);
            });
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CRYOSTAT), (root, out) -> {
            var kit = Kit.of(root, out, model, f.lightCoords);
            shell(f, kit);
            lustre(f, kit);
        });
        if (f.legacyCabinet || !f.enterable || f.stage >= 5) return;
        // Silhouettes of the missing pieces and a ring around the next one.
        float s = lustreScale(f);
        int pulse = 175 + (int) (50 * Math.sin(f.time * .18));
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(CRYOSTAT), (root, out) -> {
            var kit = Kit.of(root, out, model, FULL);
            for (int i = f.stage; i < PIECES.length; i++) for (var bone : PIECES[i])
                kit.put(bone, 0, 2, f.radius, s, 0, FULL, i == f.stage ? pulse << 24 | 0x54F2FF : 0x3054F2FF);
        });
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (root, out) -> {
            var mesh = new BeamMesh(root, out);
            var center = new Vec3(.5, 2 + GUIDE_HEIGHT[f.stage] * s, f.radius + .5);
            ring(mesh, center, GUIDE_RADIUS[f.stage] * s, 0x66F6FF, .045);
        });
    }

    private static final int FULL = 0xF000F0;
    private static final String[][] PIECES = {{"ghost_mount"}, {"ghost_stages"}, {"ghost_risers", "ghost_risers_glow"},
            {"ghost_coil_copper"}, {"ghost_chip", "ghost_chip_glow"}};
    private static final float[] GUIDE_HEIGHT = {3.5f, 1.85f, 2.2f, 2.0f, .55f}, GUIDE_RADIUS = {1.65f, 1.4f, .7f, 1.1f, .65f};

    private static int roof(Frame f) { return f.aperture + 1; }
    /** The refrigerator is modelled four blocks tall, the height left above the computer in the smallest chamber. */
    private static float lustreScale(Frame f) { return Math.max(.3f, (roof(f) - 2) / 4f); }

    /** Navy steel with thin copper lines. Each plate covers one block, so no size stretches the texture. */
    private static void shell(Frame f, Kit kit) {
        int r = f.radius, back = 2 * r, top = roof(f);
        int lamp = f.stable ? FULL : f.lightCoords;
        int tint = !f.stable ? 0xff36505a : f.heat > 700 ? 0xffffaa56 : -1;
        // The cold bath lights the room. A dry chamber stays dim.
        int room = f.flooded ? FULL : f.lightCoords;
        int paint = f.heat > 700 && f.flooded ? 0xffd8b8a0 : f.flooded ? -1 : 0xff77808f;
        int[] xs = {-r, -r, r, r}, zs = {0, back, back, 0};
        for (int i = 0; i < 4; i++) {
            kit.put("corner_bottom", xs[i], 0, zs[i], 90 * i);
            kit.put("corner_top", xs[i], top, zs[i], 90 * i);
            for (int y = 1; y < top; y++) kit.put("edge_v", xs[i], y, zs[i], 90 * i);
        }
        // The console, the data outlet and both inlets stay uncovered.
        for (int n = 1 - r; n < r; n++) {
            kit.put("edge_h_top", n, top, 0, 0);
            kit.put("edge_h_top", n, top, back, 180);
            kit.put("edge_h_top", -r, top, r + n, 90);
            kit.put("edge_h_top", r, top, r + n, 270);
            kit.put("edge_h_bottom", n, 0, back, 180);
            if (n == 0) continue;
            kit.put("edge_h_bottom", n, 0, 0, 0);
            kit.put("edge_h_bottom", -r, 0, r + n, 90);
            kit.put("edge_h_bottom", r, 0, r + n, 270);
        }
        for (int y = 1; y < top; y++) for (int n = 1 - r; n < r; n++) {
            kit.put("wall_panel", -r, y, r + n, 90);
            kit.put("wall_panel", r, y, r + n, 270);
            kit.put("lining", -r, y, r + n, 1, 270, room, paint);
            kit.put("lining", r, y, r + n, 1, 90, room, paint);
            if (!f.roomy) continue;
            if (n != 0 || y != 1) kit.put("wall_panel", n, y, back, 180);
            kit.put("lining", n, y, back, 1, 0, room, paint);
        }
        for (int x = 1 - r; x < r; x++) for (int z = 1; z < back; z++) {
            kit.put("roof_tile", x, top, z, 0);
            kit.put("ceiling_tile", x, top, z, 1, 0, room, paint);
            kit.put("floor_tile", x, 1, z, 1, 0, room, paint);
        }
        kit.put("console_trim", 0, 0, 0, 0);
        if (f.stable) kit.put("scope", 0, 0, 0, 1, 0, FULL, -1);
        for (int x = -1; x <= 1; x += 2) kit.put("lamp", x, 0, 0, 1, 0, lamp, tint);

        for (int z = 1; z < back; z++) for (int y = 1; y < (z == r && !f.roomy ? r + 1 : 2); y++) {
            if (!f.enterable || Math.abs(z - r) > 1) bank(f, kit, 1 - r, y, z, 90, tint);
            bank(f, kit, r - 1, y, z, 270, tint);
        }
        int shelves = f.roomy ? Math.min(top - 1, 2 * r - 4) : top - 1;
        for (int y = 1; y <= shelves; y++) for (int x = 1 - r; x < r; x += back - 2) bank(f, kit, x, y, back - 1, 180, tint);

        if (!f.enterable) return;
        float size = f.roomy ? 1.25f : 1;
        int ring = f.flooded ? 0xffffb45c : 0xff70f1ff;
        // The bones are centred half a block above their origin. Keep the centre when the hatch grows.
        float y = 2.5f - .5f * size;
        kit.put("hatch_outer", -r - .5f, y, r, size, 0, f.lightCoords, -1);
        kit.put("hatch_led_outer", -r - .5f, y, r, size, 0, FULL, ring);
        kit.put("hatch_inner", .5f - r, y, r, size, 0, f.lightCoords, -1);
        kit.put("hatch_led_inner", .5f - r, y, r, size, 0, FULL, ring);
    }

    private static void bank(Frame f, Kit kit, int x, int y, int z, int turn, int tint) {
        kit.put("memory_bank", x, y, z, turn);
        if (f.stable) kit.put("memory_leds", x, y, z, 1, turn, FULL, tint);
    }

    /** The five hand-hung pieces, from the ceiling down to the chip over the computer. */
    private static void lustre(Frame f, Kit kit) {
        lustreAt(f, kit, 0, 2, f.radius, lustreScale(f), f.legacyCabinet ? 5 : f.stage);
    }

    private static void lustreAt(Frame f, Kit kit, float x, float y, float z, float s, int shown) {
        int metal = f.stable || f.flooded ? FULL : f.lightCoords;
        int tube = f.stable || f.flooded ? -1 : 0xff7fa8b8;
        int chip = !f.stable ? 0xff36505a : f.heat > 700 ? 0xffffaa56 : -1;
        if (shown >= 1) kit.put("part_mount", x, y, z, s, 0, metal, -1);
        if (shown >= 2) kit.put("part_stages", x, y, z, s, 0, metal, -1);
        if (shown >= 3) {
            kit.put("part_risers", x, y, z, s, 0, metal, -1);
            kit.put("part_risers_glow", x, y, z, s, 0, metal, f.heat > 700 ? 0xffffc070 : tube);
        }
        if (shown >= 4) {
            kit.put(f.superconducting ? "part_coil_super" : "part_coil_copper", x, y, z, s, 0, metal, -1);
            if (f.superconducting) kit.put("part_coil_super_glow", x, y, z, s, 0, FULL, -1);
        }
        if (shown >= 5) {
            kit.put("part_chip", x, y, z, s, 0, metal, -1);
            kit.put("part_chip_glow", x, y, z, s, 0, f.stable ? FULL : f.lightCoords, chip);
        }
    }

    /** Short diagonal reflections at two corners of the pane. They replace the grid of ordinary glass. */
    private static void reflections(BeamMesh mesh, Frame f) {
        double left = f.radius - .25, right = 1.25 - f.radius, top = roof(f) - .25;
        for (int i = 0; i < 5; i++) {
            double t = .16 * i;
            mesh.panel(new Vec3(left - t, top - .8 + t, -.012), new Vec3(-.16, 0, 0), new Vec3(0, .16, 0), 0xffffff, 120);
            if (i < 3) mesh.panel(new Vec3(left - .45 - t, top - .8 + t, -.012), new Vec3(-.16, 0, 0), new Vec3(0, .16, 0), 0xffffff, 80);
            if (i < 4) mesh.panel(new Vec3(right + .64 - t, 1.25 + t, -.012), new Vec3(-.16, 0, 0), new Vec3(0, .16, 0), 0xffffff, 95);
        }
    }

    private static double noise(int a, int b, int c) {
        int h = a * 73856093 ^ b * 19349663 ^ c * 83492791;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        return ((h ^ h >>> 15) & 1023) / 1023.0;
    }

    /** The bright face of each sheet looks at the camera. */
    private static void sheet(BeamMesh mesh, boolean front, Vec3 corner, Vec3 across, Vec3 up, int rgb, int alpha) {
        if (front) mesh.panel(corner, across, up, rgb, alpha);
        else mesh.reverse(corner, across, up, rgb, alpha);
    }

    /** Clear cold liquid: flat veils for depth, a tiled surface and a low white mist. */
    private static void bath(BeamMesh mesh, Frame f) {
        int r = f.radius;
        double x0 = 1.02 - r, wide = 2 * r - 1.04, z0 = f.roomy ? 1.02 : .08, z1 = 2 * r + (f.roomy ? -.04 : .02), deep = z1 - z0;
        double level = Math.clamp(f.bathLevel, 0f, 1f), height = (roof(f) - 1) * .8 * level, surface = 1.03 + height;
        boolean hot = f.heat >= 700;
        int ink = hot ? 0xe08a48 : 0x2fb2ff, pale = hot ? 0xffd9a8 : 0xd2f5ff;
        var across = new Vec3(wide, 0, 0);
        int rows = Math.max(1, (int) Math.ceil(height * 2));
        for (int i = 0; i < rows; i++) {
            var rise = new Vec3(0, height / rows, 0);
            int shade = 78 - 36 * i / rows;
            double y = 1.03 + i * height / rows;
            sheet(mesh, f.depth > z0, new Vec3(x0, y, z0), across, rise, ink, shade);
            sheet(mesh, f.depth > z0, new Vec3(x0, y, z0 + deep * .72), across, rise, ink, shade / 3);
            if (!f.roomy) sheet(mesh, f.depth > z0, new Vec3(x0, y, z1), across, rise, ink, shade);
        }
        int beat = (int) (f.time / 14);
        int cells = Math.max(1, (int) Math.round(wide * 2)), rowsDeep = Math.max(1, (int) Math.round(deep * 2));
        var right = new Vec3(wide / cells, 0, 0);
        var away = new Vec3(0, 0, deep / rowsDeep);
        for (int i = 0; i < cells; i++) for (int j = 0; j < rowsDeep; j++)
            sheet(mesh, f.eye < surface, new Vec3(x0 + i * right.x, surface, z0 + j * away.z), right, away, pale,
                    88 + (int) (26 * noise(i, j, beat)));
        // Mist drifts one tile at a time and gathers at the glass.
        int fine = cells * 2, fineDeep = rowsDeep * 2, drift = (int) (f.time / 9);
        for (int layer = 0; layer < 2; layer++) for (int i = 0; i < fine; i++) for (int j = 0; j < fineDeep; j++) {
            double puff = noise((i + drift * (layer + 1)) / 3, j / 2, 7 + layer);
            if (puff < .62 + .1 * layer) continue;
            sheet(mesh, f.eye < surface, new Vec3(x0 + i * right.x / 2, surface + .07 + .11 * layer, z0 + j * away.z / 2),
                    right.scale(.5), away.scale(.5), hot ? 0xffe6cc : 0xdcf4ff, 84 - 22 * layer);
        }
        for (int i = 0; i < fine; i++) {
            double crest = .07 + .17 * noise((i + drift) / 2, 3, 1);
            sheet(mesh, f.depth > z0, new Vec3(x0 + i * right.x / 2, surface - .03, z0 - .004), right.scale(.5), new Vec3(0, crest, 0), hot ? 0xffe6cc : 0xdcf4ff, 170);
        }
        for (int i = 0; i < 16 + 10 * f.tier; i++) {
            double phase = (f.time * (.0045 + (i % 3) * .0015) + i * .38197) % 1;
            double size = .035 + .02 * (i % 3);
            var at = new Vec3(x0 + .2 + (wide - .4) * ((.13 + i * .61803) % 1), 1.05 + (height - .1) * phase,
                    z0 + .15 + (deep - .3) * ((.29 + i * .38197) % 1));
            sheet(mesh, f.depth > at.z, at, new Vec3(size, 0, 0), new Vec3(0, size, 0), 0xe4fbff, 170);
        }
    }

    private static void scope(PoseStack pose, SubmitNodeCollector collector, Frame frame) {
        var curve = frame.curve;
        int percent = frame.builtPercent >= 0 ? frame.builtPercent : curve.percent();
        int ink = frame.builtPercent < 0 ? 0xa4ffef : frame.lifts.isEmpty() ? 0xffba55 : 0x89dbff;
        // Front face of the 11 by 12 pixel glass. Local +X points to the viewer's left.
        collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (matrix, out) -> {
            var mesh = new BeamMesh(matrix, out);
            var zero = new Vec3(.631, .227, .051);
            mesh.beam(zero, zero.add(-.51, 0, 0), .009, 0x5b959b, 200);
            mesh.beam(zero, zero.add(0, .371, 0), .009, 0x5b959b, 200);
            if (frame.builtPercent >= 0) {
                // The little instrument becomes a twenty-segment progress gauge until commissioning.
                for (int i = 0; i < 20; i++) {
                    var start = zero.add(-.041 - .098 * (i % 5), .052 + .083 * (i / 5), -.008);
                    boolean full = 5 * (i + 1) <= percent;
                    boolean cursor = i == percent / 5;
                    mesh.beam(start, start.add(-.063, 0, 0), .025, full ? ink : cursor ? 0xffca60 : 0x315467,
                            cursor ? 170 + (int) (80 * Math.sin(frame.time * .3)) : 255);
                }
                return;
            }
            Vec3 last = null;
            for (int i = 0; i <= 24; i++) {
                var pt = zero.add(-.5 * i / 24, .00355 * curve.sample(i, 24), -.003);
                if (last != null) mesh.beam(last, pt, .009, 0x76f3e7, 255);
                last = pt;
            }
            var point = zero.add(-.5 * curve.marker(), .00355 * curve.percent(), -.012);
            mesh.beam(point.add(0, -.027, 0), point.add(0, .027, 0), .026, 0xffd580, 255);
        });
        pose.pushPose();
        pose.translate(.617, .777, .043);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.scale(.017f, -.017f, .017f);
        collector.submitText(pose, 0, 0, Component.literal(percent + "%").getVisualOrderText(), false,
                Font.DisplayMode.NORMAL, 0xf000f0, 0xff000000 | ink, 0, 0);
        pose.popPose();
    }

    private static void trolley(Frame f, PoseStack pose, SubmitNodeCollector collector) {
        for (var pallet : f.pallets) for (int i = 0; i < pallet.count; i++) {
            pose.pushPose();
            pose.translate(pallet.x, 1.246, 1.28 + .42 * i);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.mulPose(Axis.XP.rotationDegrees(15));
            pose.scale(.69f, .69f, .69f);
            pallet.model.submit(pose, collector, f.lightCoords, 655360, 0);
            pose.popPose();
        }
        pose.pushPose();
        pose.translate(.5 + f.slide, 0, .5);
        pose.pushPose();
        pose.translate(0, f.tier + 1.67, 0);
        pose.scale(.67f, .67f, .67f);
        f.trolley.submit(pose, collector, f.lightCoords, 655360, 0);
        pose.popPose();
        if (!f.specimen.isEmpty()) {
            collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY), (matrix, out) -> {
                var m = new BeamMesh(matrix, out);
                for (int i : new int[]{-1, 1}) {
                    var base = new Vec3(.16 * i, f.lift + .03, 0);
                    m.beam(new Vec3(.24 * i, f.tier + 1.52, 0), base, .043, 0xd59341, 255);
                    m.sparkle(base, .1, 0x73fff5);
                }
            });
            pose.translate(0, f.lift, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180 + 9 * (float) Math.sin(f.motion * .15)));
            pose.scale(.42f, .42f, .42f);
            f.specimen.submit(pose, collector, f.lightCoords, 655360, 0);
        }
        pose.popPose();
    }

    private static void shadows(BeamMesh mesh, Frame f) {
        int pulse = (int) (36 * Math.cos(f.time * Math.TAU / 36));
        for (var mark : f.ghosts) {
            var center = mark.pos;
            double r = mark == f.guide ? .53 : mark.color == 0xff4f31 ? .516 : .454;
            if (mark == f.guide) {
                var point = center.add(0, .84 + .06 * Math.sin(f.time * Math.TAU / 32), 0);
                ring(mesh, point, .26, mark.color, .032);
                mesh.beam(point.add(0, -.20, 0), point.add(0, .19, 0), .04, 0xfff4df, 248);
                mesh.sparkle(point.add(0, .20, 0), .12, mark.color);
            }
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
        if (f.assembly == ProcessAssembly.ISOTOPE_CASCADE) {
            int ink = f.wind ? 0xffbf58 : 0x71e6ff;
            int h = 4 + f.tier;
            for (int i = 0; i <= f.tier; i++) {
                double x = .5 + 2 * i - f.tier;
                for (int n = 0; n < 6 * h; n++) {
                    double t = (f.motion / (31 * h) + n / (6d * h)) % 1;
                    double a = 2 * Math.TAU * t * h + 1.6 * i;
                    var p = new Vec3(x + .286 * Math.cos(a), 1 + (h - 1) * (f.wind ? 1 - t : t),
                            2.5 + .305 * Math.sin(a));
                    mesh.beam(p.add(0, -.07, 0), p.add(0, .07, 0), .041, ink, 240);
                }
                if (f.wind) for (int n = 0; n < 9; n++) {
                    double t = (f.motion / 25 + n / 9d) % 1;
                    double theta = Math.TAU * n / 9;
                    var at = new Vec3(x + (.2 + .49 * t) * Math.cos(theta),
                            h + .56 + t * 1.83, 2.5 + (.2 + .49 * t) * Math.sin(theta));
                    mesh.sparkle(at, .066 * (1 - t) + .018, ink);
                }
            }
        } else if (f.assembly == ProcessAssembly.FISSION_PLANT) {
            double y = 2.5 + f.tier;
            for (int i = 0; i < 5; i++) {
                double t = (f.motion / 36 + i / 5d) % 1;
                var steam = new Vec3(1.5 - 2 * t, y + .34 + .065 * Math.sin(t * Math.TAU), 1.045);
                mesh.beam(steam, steam.add(.15, 0, 0), .044, 0xffe7af, 235);
                var water = new Vec3(-.5 + 2 * t, y - .36, 1.045);
                mesh.beam(water, water.add(-.14, 0, 0), .04, 0x68dbff, 225);
            }
            Vec3 center = new Vec3(.5, y, f.tier + 3.5);
            for (int j = 0; j < 4; j++)
                ring(mesh, center.add(0, -.45 + .3 * j, 0), .71, 0x83d0ed, .044);
        } else if (f.assembly == ProcessAssembly.GEOTHERMAL_PLANT) {
            double z = f.tier + 2.5, face = z - .53;
            // Heat climbs the well. Steam crosses each turbine and the water comes back below it.
            for (int i = 0; i < 6; i++) {
                double t = (f.motion / 40 + i / 6d) % 1;
                for (int side : new int[]{-1, 1})
                    mesh.beam(new Vec3(.5 + .3 * side, 1 + .8 * t, face), new Vec3(.5 + .3 * side, 1.12 + .8 * t, face), .06, 0xff7a24, 240);
            }
            for (int row = 0; row <= f.tier; row++) for (int i = 0; i < 5; i++) {
                double t = (f.motion / 32 + i / 5d + .3 * row) % 1, y = 2.5 + row;
                var steam = new Vec3(1.5 - 2 * t, y + .34 + .065 * Math.sin(t * Math.TAU), face);
                mesh.beam(steam, steam.add(.15, 0, 0), .044, 0xffe7af, 235);
                var water = new Vec3(-.5 + 2 * t, y - .36, face);
                mesh.beam(water, water.add(-.14, 0, 0), .04, 0x68dbff, 225);
            }
        } else if (f.assembly == ProcessAssembly.SORPTION_COLUMN) {
            int r = 1 + f.tier;
            for (int channel = r > 1 ? -1 : 0; channel <= (r > 1 ? 1 : 0); channel++) {
                Vec3 root = new Vec3(.5 + channel, 1, r + .5 + Math.abs(channel));
                // The packed zone rises with the lot. Leave the steel collars dark.
                for (int section = 0; section < 2 * r; section++) {
                    double fill = Math.clamp(2 * r * f.fraction - section, 0d, 1d);
                    if (fill <= 0) continue;
                    for (int face = 0; face < 4; face++) {
                        double a = face * Math.PI / 2;
                        Vec3 axis = new Vec3(Math.sin(a), 0, Math.cos(a));
                        Vec3 inner = root.add(axis.scale(.202)).add(0, section + .15, 0);
                        mesh.beam(inner, inner.add(0, .7 * fill, 0), .10, 0x2fb9a7, 174);
                        var end = inner.add(axis.scale(.044)).add(0, .7 * fill, 0);
                        var side = new Vec3(axis.z, 0, -axis.x).scale(.115);
                        mesh.beam(end.subtract(side), end.add(side), .023, 0x91ffeb, 242);
                    }
                }
                for (int i = 0; i < 8 * r; i++) {
                    double t = (f.motion / (36 * r) + i / (8.0 * r)) % 1;
                    double a = t * 4 * Math.TAU + 2.4 * i + channel;
                    var tip = new Vec3(.5 + channel + .247 * Math.cos(a), 1.08 + t * (2 * r - .16),
                            .5 + r + Math.abs(channel) + .247 * Math.sin(a));
                    mesh.beam(tip, tip.add(0, -.094, 0), .036, 0xb5fff2, 255);
                    if (i % 4 == 0) mesh.sparkle(tip, .084, 0xb2fff2);
                }
            }
        } else if (f.assembly == ProcessAssembly.CALIBRATION_CHAMBER && f.panels > 0) {
            double t = .5 + .5 * Math.cos(f.motion * Math.TAU / 39);
            var lens = new Vec3(.5, 1.48 + .084 * Math.sin(f.motion / 12), .54);
            var emitter = new Vec3(.5, .935, .5);
            mesh.beam(emitter, lens, .046, 0x73e4ff, 205);
            mesh.beam(emitter, lens, .019, 0xe5faff, 248);
            var center = new Vec3(.5, 1.20 + .60 * t, 1.44 - .04 * (f.panels - 1));
            for (int i = -1; i <= 1; i++) {
                mesh.beam(lens, center.add(.29 * i, 0, 0), .014, 0x63ccff, 154);
            }
            mesh.beam(center.add(-.29, 0, 0), center.add(.29, 0, 0), .031, 0xa0ffe9, 249);
            mesh.sparkle(lens, .14, 0xd1fbff);
        } else if (f.assembly == ProcessAssembly.CALIBRATION_CHAMBER) {
            double pulse = .5 + .5 * Math.cos(f.motion * Math.TAU / 20);
            mesh.beam(new Vec3(.5, 1, 1.5), new Vec3(.5, 2, 1.5), .05 + pulse * .065, 0x77fff1, 245);
            ring(mesh, new Vec3(.5, 1.25 + pulse * .50, 1.5), .41, 0x83faff, .027);
            mesh.sparkle(new Vec3(.5, 1.5, 1.5), .24 + .21 * pulse, 0xffcc72);
        } else if (f.assembly == ProcessAssembly.CRYSTAL_REACTOR) {
            int r = 2 + f.tier;
            var center = new Vec3(.5, 2.2 + .19 * Math.sin(f.motion * Math.TAU / 60), .5 + r);
            double pulse = .5 + .5 * Math.cos(f.motion * Math.TAU / 30);
            for (int i = 0; i < 4; i++) {
                double a = i * Math.TAU / 4;
                var head = new Vec3(.5 + Math.sin(a) * (r - .45), r + 1.56, .5 + r + Math.cos(a) * (r - .45));
                double t = (f.motion / 20 + .25 * i) % 1;
                var tip = center.lerp(head, t);
                mesh.beam(center, head, .112, 0xb970ff, 174);
                mesh.beam(tip, center.lerp(head, Math.min(t + .25, 1)), .057, 0x9effff, 247);
                mesh.sparkle(head, .19 + pulse * .12, 0x7cfff5);
                mesh.sparkle(tip, .21, 0xf9c2ff);
            }
            ring(mesh, new Vec3(.5, 1.10, .5 + r), .98 + .18 * pulse, 0x8a57dd, .051);
        } else if (f.assembly == ProcessAssembly.CORE_REACTOR) {
            int r = 3 + f.tier;
            Vec3 core = new Vec3(.5, r - .5, r + .5);
            double pulse = .5 + .5 * Math.cos(f.motion * Math.TAU / 30);
            double span = r - 2.13;
            ring(mesh, core, .85 + pulse * .33, 0xffdc75, .18);
            // Broken, luminous helices can be followed even through the window mullions.
            for (int strand = 0; strand < 2; strand++) {
                Vec3 previous = null;
                for (int k = 0; k <= 32; k++) {
                    double t = k / 32d;
                    double a = Math.TAU * (f.motion / 60 + strand * .5 + t * 1.25);
                    double radius = .79 + .6 * Math.sin(t * Math.PI) + .16 * pulse;
                    Vec3 point = core.add(radius * Math.sin(a), (2 * t - 1) * (span * .83), radius * Math.cos(a));
                    if (previous != null && k % 8 > 0) {
                        mesh.beam(previous, point, .19, 0xff5017, 185);
                        mesh.beam(previous, point, .085, 0xffd077, 240);
                    }
                    if (k % 8 == 1) mesh.sparkle(point, .19, 0xfffbcb);
                    previous = point;
                }
            }
            for (int side : new int[]{-1, 1}) {
                double height = side * (.25 + span * pulse * .63);
                ring(mesh, core.add(0, height, 0), 1.1 + span * .43, 0xff7526, .127);
                for (int i = 0; i < 4; i++) {
                    double a = (f.motion / 40 * side + i * .25) * Math.TAU;
                    Vec3 tail = core.add(Math.sin(a) * 1.17, -.24 * side, Math.cos(a) * 1.17);
                    Vec3 head = core.add(Math.sin(a + .8) * (1.1 + span * .43), height,
                            Math.cos(a + .8) * (1.1 + span * .43));
                    mesh.beam(tail, head, .14, 0xff9f2c, 217);
                    mesh.sparkle(head, .31 + .18 * pulse, 0xffffb3);
                }
            }
            for (int i = 0; i < 12; i++) {
                double t = (f.motion / 45 + .083333 * i) % 1;
                double a = Math.TAU * (t * .21 + .39 * i);
                Vec3 p = core.add(.86 * Math.sin(a), span * (2 * t - 1), .86 * Math.cos(a));
                mesh.beam(p, p.add(0, .32, 0), .046, 0xffbb40, (int) (250 * Math.sin(Math.PI * t)));
            }
        } else if (f.freeRoom) {
            var tip = new Vec3(f.coreX, f.ceiling - f.stack + .1, f.coreZ);
            var core = new Vec3(f.coreX, f.coreY + 1, f.coreZ);
            int tone = f.heat > 650 ? 0xff7145 : 0x54fcd9;
            if (tip.y > core.y) mesh.beam(tip, core, .03, tone, 150);
            for (int i = 0; i < f.load; i++) mesh.sparkle(tip.lerp(core, (f.motion / 40 + .25 * i) % 1), .12, 0xffcf78);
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
        var bounds = machineBounds(machine);
        var mark = AssemblyGuide.target(machine);
        return mark == null ? bounds : bounds.minmax(new AABB(mark.pos()).inflate(1));
    }

    private AABB machineBounds(Facility machine) {
        var box = new AABB(machine.getBlockPos());
        if (machine.crew().size() > 0) {
            var plan = machine.plan();
            int reach = Math.max(plan.depth(), plan.width()) + 2;
            return box.inflate(reach, 1, reach).expandTowards(0, plan.height() + 4, 0);
        }
        if (machine instanceof FusionPlant && machine.complete()) {
            int r = machine.plan().width() / 2;
            return new AABB(machine.getBlockPos().relative(machine.front().getOpposite(), r))
                    .inflate(r + 1, 0, r + 1).expandTowards(0, machine.plan().height(), 0);
        }
        if (machine instanceof MatrioshkaBrain && machine.complete())
            return box.inflate(17, 1, 17).expandTowards(0, 27, 0);
        if (machine instanceof Cabinet rack && rack.customRoom() && rack.complete()) {
            // A projected plan may reach past the room itself.
            if (rack.projected()) box = box.inflate(Math.max(rack.plan().depth(), rack.plan().width()) + 1);
            // One block of shell, then the armour. The trim also knows the vestibules outside these bounds.
            box = box.minmax(AABB.encapsulatingFullBlocks(machine.getBlockPos().offset(rack.roomMin()),
                    machine.getBlockPos().offset(rack.roomMax()))).inflate(2);
            var trim = trims.get(machine);
            return trim == null ? box : box.minmax(trim.bounds());
        }
        if (machine instanceof Cabinet rack && rack.complete() && !rack.projected())
            return box.inflate(rack.radius() + 1, 0, rack.radius() + 1)
                    .expandTowards(rack.front().getOpposite().getStepX() * rack.radius(), rack.plan().height() - 1,
                            rack.front().getOpposite().getStepZ() * rack.radius());
        if (!machine.projected() && !machine.running() && !(machine instanceof DispatchYard)
                && !(machine instanceof Synchrotron) && !(machine instanceof PositronTrap)
                && !(machine instanceof MatrioshkaBrain) && !(machine instanceof FissionPlant)
                && !(machine instanceof ReconstructionChamber) && !(machine instanceof PrecisionLine)) return box;
        var plan = machine.plan();
        int side = Math.max(plan.depth(), plan.width());
        if (machine.projected() && (machine instanceof Synchrotron || machine instanceof PositronTrap))
            side = Math.max(side, 13 + 8 * machine.tier());
        return box.inflate(side + 1, 1, side + 1).expandTowards(0, plan.height(), 0);
    }
}
