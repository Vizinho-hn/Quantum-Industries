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
        int localBuilders, bath, radius, aperture;
        boolean cabinet, stable, freeRoom;
        CryoRoomTrim trim;
        int lamps;
        float coreX, coreY, coreZ, ceiling, stack;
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
        if (!f.freeRoom && f.bath > 0) collector.submitCustomGeometry(pose, RenderTypes.entityTranslucentEmissive(RAY),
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

    private static void refrigerator(Frame f, PoseStack pose, SubmitNodeCollector collector) {
        var model = QksModelCache.get("dilution_refrigerator");
        var layer = RenderTypes.entityCutout(CRYOSTAT);
        int light = f.stable ? 0x00F000F0 : f.lightCoords;
        int tint = !f.stable ? 0xff36505a : f.heat > 700 ? 0xffffaa56 : 0xffffffff;
        if (f.freeRoom) {
            // The real walls, windows and racks replace the decorative lining. CryoRoomTrim draws the outer armour.
            if (f.stack <= 0) return;
            pose.pushPose();
            pose.translate(f.coreX, f.ceiling - f.stack, f.coreZ);
            pose.scale(f.stack, f.stack, f.stack);
            pose.translate(-.5, 0, -.5);
            collector.submitCustomGeometry(pose, layer, (pass, out) -> {
                QksCompiledModel.submitBone(model.bone("cryostat"), pass, out, light);
                QksCompiledModel.submitBone(model.bone("qubits"), pass, out, light, tint);
            });
            pose.popPose();
            return;
        }
        float height = f.aperture;
        // The front pane occupies the first block of depth. Keep the cold stack in front of the core.
        pose.pushPose();
        pose.translate(.5, 1, f.radius * .5);
        pose.scale(height, height, f.radius);
        pose.translate(-.5, 0, -.5);
        collector.submitCustomGeometry(pose, layer, (pass, out) -> {
            QksCompiledModel.submitBone(model.bone("cryostat"), pass, out, light);
            QksCompiledModel.submitBone(model.bone("qubits"), pass, out, light, tint);
        });
        pose.popPose();
        pose.pushPose();
        pose.translate(.5, 1, 0);
        pose.scale(2 * f.radius - 1, height, 1);
        pose.translate(-.5, 0, 0);
        collector.submitCustomGeometry(pose, layer, (pass, out) -> {
            QksCompiledModel.submitBone(model.bone("bezel"), pass, out, f.lightCoords);
            QksCompiledModel.submitBone(model.bone("lamps"), pass, out, light, tint);
        });
        pose.popPose();
        if (f.radius == f.tier + 1) return;
        float width = 2 * f.radius + 1;
        float span = width / 5;
        panel(pose, collector, model, f, "crown", .5, height, 0, span, 1, 1);
        panel(pose, collector, model, f, "pylons", .5, 1, 0, span, height, 1);
        panel(pose, collector, model, f, "plinth", .5, 1, 0, span, 1, 1);
        panel(pose, collector, model, f, "canopy", .5, height + 1, 0, span, 1, span);
        panel(pose, collector, model, f, "banks", .5, 1, 0, span, height / 3, span);
        panel(pose, collector, model, f, "ports", .5, 1, 0, span, 1, span);
        // The console block has its own desk and screen, so the decorative copy would only hide it.
        if (f.stable) panel(pose, collector, model, f, "bank_leds", .5, 1, 0, span, height / 3, span);
        // Line the open Invar skeleton, leaving the inlet faces and the data socket unobstructed.
        for (int sign : new int[]{-1, 1}) {
            for (int z : new int[]{0, 2 * f.radius}) {
                panel(pose, collector, model, f, "liner", .5 + sign * f.radius, 0, z, 1, height + 2, 1);
            }
        }
        panel(pose, collector, model, f, "liner", .5, height + 1, f.radius, width - 2, 1, width);
        panel(pose, collector, model, f, "liner", .5, 0, f.radius, width - 2, 1, width - 2);
    }

    private static void panel(PoseStack pose, SubmitNodeCollector collector, QksCompiledModel model, Frame f,
            String name, double x, double y, double z, float sx, float sy, float sz) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        pose.translate(-.5, 0, 0);
        var bone = model.bone(name);
        int light = name.equals("bank_leds") ? 0x00F000F0 : f.lightCoords;
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(CRYOSTAT),
                (pass, out) -> QksCompiledModel.submitBone(bone, pass, out, light));
        pose.popPose();
    }

    private static void bath(BeamMesh mesh, Frame f) {
        // A free room keeps its bath in a sump around the computer instead of flooding the floor.
        double width = f.freeRoom ? .56 : f.radius - .54;
        double center = f.freeRoom ? f.coreX : .5, base = f.freeRoom ? f.coreY + .02 : 1.02;
        double surface = base + (f.freeRoom ? .90 : f.aperture - .10) * f.bath / 1000.0;
        double x0 = center - width, x1 = center + width;
        double z0 = f.freeRoom ? f.coreZ - width : .055, z1 = f.freeRoom ? f.coreZ + width : 2 * f.radius + .04;
        int tint = f.heat >= 700 ? 0xffb45c : 0x63edff;
        for (double y = base; y < surface; y += .0625) {
            mesh.beam(new Vec3(x0,y,z0),new Vec3(x1,y,z0),.033,0x3389cc,24);
            if (!f.freeRoom) continue;
            mesh.beam(new Vec3(x0,y,z1),new Vec3(x1,y,z1),.033,0x3389cc,24);
            for (double x : new double[]{x0,x1}) mesh.beam(new Vec3(x,y,z0),new Vec3(x,y,z1),.033,0x3389cc,24);
        }
        for (double z : new double[]{z0,z1})
            mesh.beam(new Vec3(x0,surface,z),new Vec3(x1,surface,z),.016,tint,226);
        for (double x : new double[]{x0,x1})
            mesh.beam(new Vec3(x,surface,z0),new Vec3(x,surface,z1),.015,tint,225);
        for (int i=0; i<10*(1+f.tier); i++) {
            double phase = (f.time * (.006 + (i%3)*.002) + i*.38197) % 1;
            double x = x0 + (x1-x0)*((.13+i*.61803)%1);
            mesh.sparkle(new Vec3(x,base+(surface-base)*phase,z0-.012),.022*Math.sin(Math.PI*phase),tint);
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
