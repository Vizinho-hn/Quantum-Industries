package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.block.EmpiricalAssayBenchBlock;
import br.com.quantumindustries.block.MechanicalConveyorBlock;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import org.joml.Vector3fc;

/** Renders real block, multiblock, and QKS machine models inside the Codex 3D viewport. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CodexMachinePreviewRenderer extends PictureInPictureRenderer<CodexMachinePreviewState> {
    private static final String MOD = "quantumindustries";
    private static final int FULL_BRIGHT = 0x00F000F0;

    private record QksSpec(String modelPath, Identifier texture) {}

    private record PlacedState(BlockState state, float ox, float oy, float oz) {}

    private static final Map<String, QksSpec> QKS_MODELS = Map.ofEntries(
            Map.entry("mechanical_sawmill", new QksSpec("mechanical_sawmill", tex("mechanical_sawmill"))),
            Map.entry("electric_sawmill", new QksSpec("electric_sawmill", tex("electric_sawmill"))),
            Map.entry("manual_dynamo", new QksSpec("manual_dynamo", tex("dynamo_materials"))),
            Map.entry("mechanical_shaft_block", new QksSpec("mechanical_shaft_block", tex("mechanical_shaft_a"))),
            Map.entry("primitive_water_wheel", new QksSpec("primitive_water_wheel", tex("water_wheel_d"))),
            Map.entry("medium_water_wheel", new QksSpec("medium_water_wheel", tex("water_wheel_d"))),
            Map.entry("large_water_wheel", new QksSpec("large_water_wheel", tex("water_wheel_d"))),
            Map.entry("small_cogwheel", new QksSpec("small_cogwheel", tex("small_cogwheel"))),
            Map.entry("large_cogwheel", new QksSpec("large_cogwheel", tex("large_cogwheel"))),
            Map.entry("iron_flywheel", new QksSpec("iron_flywheel", tex("iron_flywheel_a"))),
            Map.entry("mechanical_pulley", new QksSpec("mechanical_pulley", tex("mechanical_pulley"))),
            Map.entry("mainspring_drum", new QksSpec("mainspring_drum", tex("mainspring_drum")))
    );
    private static final List<PlacedState> SIMULATION_FLOOR = simulationFloor();
    private static final List<PlacedState> PILOT_WATER_CHANNEL = pilotWaterChannel();

    public CodexMachinePreviewRenderer(MultiBufferSource.BufferSource bufferSource) {
        super(bufferSource);
    }

    @SubscribeEvent
    public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(CodexMachinePreviewState.class, CodexMachinePreviewRenderer::new);
    }

    private static Identifier tex(String name) {
        return Identifier.fromNamespaceAndPath(MOD, "textures/block/" + name + ".png");
    }

    @Override
    public Class<CodexMachinePreviewState> getRenderStateClass() {
        return CodexMachinePreviewState.class;
    }

    @Override
    protected String getTextureLabel() {
        return "quantum_codex_machine_preview";
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height * 0.56f;
    }

    public static boolean supports3dPreview(Item item) {
        if (!(item instanceof BlockItem)) return false;
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        return QKS_MODELS.containsKey(key.getPath()) || item instanceof BlockItem;
    }

    @Override
    protected void renderToTexture(CodexMachinePreviewState state, PoseStack pose) {
        Minecraft mc = Minecraft.getInstance();
        mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);

        // PiP outer matrix scales (s, s, -s) in Y-down space. XP(180 + pitch) converts to
        // right-handed Y-up (+X right, +Y up, +Z toward camera) while looking DOWN onto the tabletop.
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(180.0f + state.pitchDeg()));
        pose.mulPose(Axis.YP.rotationDegrees(state.yawDeg()));

        if (state.mechanicalPilot()) {
            renderMechanicalPilot(mc, pose, state.tutorialStep(), state.tutorialAngleDegrees(),
                    state.tutorialStepProgress(), state.tutorialReversed());
            pose.popPose();
            return;
        }

        Identifier key = BuiltInRegistries.ITEM.getKey(state.item());
        QksSpec qks = QKS_MODELS.get(key.getPath());
        if (qks != null) {
            renderQksModel(qks, pose);
        } else if (state.item() instanceof BlockItem blockItem) {
            renderBlockStates(mc, previewStates(blockItem.getBlock()), pose);
        }
        pose.popPose();
    }

    /** Draw the same kinetic geometry in a virtual cell without binding a BlockEntity. */
    public static boolean submitVirtualMachine(BlockState state, PoseStack pose, MultiBufferSource buffers, float angle) {
        return submitVirtualMachine(state, pose, buffers, angle, 0xFFFFFFFF);
    }

    public static boolean submitVirtualMachine(BlockState state, PoseStack pose, MultiBufferSource buffers, float angle, int color) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        QksSpec spec = MOD.equals(key.getNamespace()) ? QKS_MODELS.get(key.getPath()) : null;
        if (spec == null) return false;
        Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING)
                : state.hasProperty(BlockStateProperties.AXIS) ? switch (state.getValue(BlockStateProperties.AXIS)) {
                    case X -> Direction.WEST;
                    case Y -> Direction.UP;
                    case Z -> Direction.NORTH;
                } : Direction.NORTH;
        pose.pushPose();
        pose.translate(.5f, .5f, .5f);
        if (facing == Direction.UP) pose.mulPose(Axis.XP.rotationDegrees(90));
        else pose.mulPose(Axis.YP.rotationDegrees(switch (facing) {
            case EAST -> -90;
            case SOUTH -> 180;
            case WEST -> 90;
            default -> 0;
        }));
        pose.translate(-.5f, -.5f, -.5f);
        var model = QksModelCache.get(spec.modelPath());
        var consumer = buffers.getBuffer((color >>> 24) < 255
                ? RenderTypes.entityTranslucent(spec.texture()) : RenderTypes.entityCutout(spec.texture()));
        Axis rotorAxis = key.getPath().endsWith("sawmill") || key.getPath().equals("manual_dynamo") ? Axis.XP : Axis.ZP;
        float rotorAngle = br.com.quantumindustries.client.kinetic.QksBlockEntityRenderer.worldAxisSign(
                rotorAxis == Axis.XP ? Direction.Axis.X : Direction.Axis.Z, facing) * angle;
        for (String root : model.rootBoneNames()) submitQksBone(model, root, pose, consumer, rotorAngle, rotorAxis, color);
        pose.popPose();
        return true;
    }

    private static List<PlacedState> previewStates(Block block) {
        BlockState base = block.defaultBlockState();
        if (base.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            base = base.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        if (block instanceof EmpiricalAssayBenchBlock) {
            // Render the complete two-block empirical assay workbench (FOOT + HEAD).
            BlockState foot = base.setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
            BlockState head = base.setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
            return List.of(new PlacedState(foot, 0f, 0f, 0f), new PlacedState(head, -1f, 0f, 0f));
        }
        if (block instanceof MechanicalConveyorBlock) {
            base = base.setValue(MechanicalConveyorBlock.GROUNDED, true);
        }
        return List.of(new PlacedState(base, 0f, 0f, 0f));
    }

    private void renderQksModel(QksSpec spec, PoseStack pose) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        for (String root : model.rootBoneNames()) {
            collectBoneBounds(model, root, bounds);
        }
        applyAutoFrame(pose, bounds);

        VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.entityCutout(spec.texture()));
        for (String root : model.rootBoneNames()) {
            submitQksBone(model, root, pose, consumer);
        }
        if ("mainspring_drum".equals(spec.modelPath())) {
            br.com.quantumindustries.client.kinetic.MainspringSpiralMesh.submit(0.25f, pose.last(), consumer, FULL_BRIGHT);
        }
    }

    private void renderMechanicalPilot(Minecraft mc, PoseStack pose, int step, float angleDegrees,
                                       float stepProgress, boolean reversed) {
        QksSpec wheel = QKS_MODELS.get("medium_water_wheel");
        QksSpec shaft = QKS_MODELS.get("mechanical_shaft_block");
        if (wheel == null || shaft == null) return;

        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        collectPlacedQksBounds(wheel, 0.0f, 0.0f, 0.0f, bounds);
        collectPlacedQksBounds(shaft, 0.0f, 0.0f, 1.0f, bounds);
        bounds[0] = Math.min(bounds[0], -1.6f);
        bounds[1] = Math.min(bounds[1], -1.0f);
        bounds[3] = Math.max(bounds[3], 1.6f);
        bounds[4] = Math.max(bounds[4], 1.9f);
        applyAutoFrame(pose, bounds);

        renderBlockTops(mc, SIMULATION_FLOOR, pose);
        renderSimulationGrid(pose);
        renderBlockStates(mc, PILOT_WATER_CHANNEL, pose, false);
        renderWaterFlow(pose, angleDegrees, reversed);

        renderPilotModel(wheel, 0.0f, 0.0f, 0.0f, 0.0f,
                angleDegrees, step >= 1, step == 0 ? stepProgress : 1.0f, pose);
        if (step >= 2) renderPilotModel(shaft, 0.0f, 0.0f, 1.0f, 0.0f,
                angleDegrees, true, step == 2 ? stepProgress : 1.0f, pose);
    }

    private static List<PlacedState> simulationFloor() {
        List<PlacedState> blocks = new ArrayList<>(225);
        BlockState floor = Blocks.BLUE_CONCRETE.defaultBlockState();
        for (int z = -7; z <= 7; z++) {
            for (int x = -7; x <= 7; x++) {
                blocks.add(new PlacedState(floor, x, -1.0f, z));
            }
        }
        return blocks;
    }

    private static List<PlacedState> pilotWaterChannel() {
        List<PlacedState> blocks = new ArrayList<>(3);
        BlockState water = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        for (int x = -1; x <= 1; x++) {
            blocks.add(new PlacedState(water, x, -0.75f, 0.0f));
        }
        return blocks;
    }

    private void renderBlockTops(Minecraft mc, List<PlacedState> states, PoseStack pose) {
        var modelSet = mc.getModelManager().getBlockStateModelSet();
        RandomSource random = RandomSource.create(42L);
        Map<BlockState, List<BakedQuad>> topQuads = new java.util.HashMap<>();
        List<List<BakedQuad>> stateQuads = new ArrayList<>(states.size());
        for (PlacedState placed : states) {
            stateQuads.add(topQuads.computeIfAbsent(placed.state(), state -> {
                BlockStateModel model = modelSet.get(state);
                List<BlockStateModelPart> parts = new ArrayList<>();
                random.setSeed(42L);
                model.collectParts(random, parts);
                List<BakedQuad> quads = new ArrayList<>();
                for (BlockStateModelPart part : parts) quads.addAll(part.getQuads(Direction.UP));
                return quads;
            }));
        }

        QuadInstance quadInstance = new QuadInstance();
        quadInstance.setColor(0xFFFFFFFF);
        quadInstance.setLightCoords(FULL_BRIGHT);
        quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        for (int i = 0; i < states.size(); i++) {
            PlacedState placed = states.get(i);
            pose.pushPose();
            pose.translate(placed.ox(), placed.oy(), placed.oz());
            for (BakedQuad quad : stateQuads.get(i)) {
                RenderType renderType = quad.materialInfo().itemRenderType();
                if (renderType == null) renderType = RenderTypes.cutoutMovingBlock();
                bufferSource.getBuffer(renderType).putBakedQuad(pose.last(), quad, quadInstance);
            }
            pose.popPose();
        }
    }

    private void renderSimulationGrid(PoseStack pose) {
        VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());
        for (int i = -14; i <= 14; i++) {
            float offset = i * 0.5f;
            submitLine(lines, pose.last(), offset, 0.006f, -7.5f, offset, 0.006f, 7.5f, 72, 157, 221, 130);
            submitLine(lines, pose.last(), -7.5f, 0.006f, offset, 7.5f, 0.006f, offset, 72, 157, 221, 130);
        }
    }

    private void renderWaterFlow(PoseStack pose, float angleDegrees, boolean reversed) {
        VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());
        float phase = angleDegrees / 360.0f * 2.4f;
        int direction = reversed ? -1 : 1;
        for (int i = 0; i < 3; i++) {
            float offset = (i * 0.8f + phase) % 2.4f;
            float startX = direction > 0 ? -1.2f + offset : 1.2f - offset;
            float endX = startX + direction * 0.28f;
            float y = 0.275f;
            float z = 0.5f;
            submitLine(lines, pose.last(), startX, y, z, endX, y, z, 133, 239, 255, 220);
            submitLine(lines, pose.last(), endX, y, z, endX - direction * 0.09f, y + 0.055f, z, 133, 239, 255, 220);
            submitLine(lines, pose.last(), endX, y, z, endX - direction * 0.09f, y - 0.055f, z, 133, 239, 255, 220);
        }
    }

    private static void submitLine(VertexConsumer out, PoseStack.Pose pose,
                                   float x0, float y0, float z0, float x1, float y1, float z1,
                                   int r, int g, int b, int a) {
        float nx = x1 - x0, ny = y1 - y0, nz = z1 - z0;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length > 1.0e-5f) {
            nx /= length;
            ny /= length;
            nz /= length;
        } else {
            nx = 0;
            ny = 1;
            nz = 0;
        }
        out.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0f);
        out.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0f);
    }

    private void collectPlacedQksBounds(QksSpec spec, float ox, float oy, float oz, float[] bounds) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        for (String root : model.rootBoneNames()) {
            collectPlacedBoneBounds(model, root, ox, oy, oz, bounds);
        }
    }

    private static void collectPlacedBoneBounds(QksCompiledModel model, String name,
                                                float ox, float oy, float oz, float[] bounds) {
        QksCompiledModel.CompiledBone bone = model.bone(name);
        float[] q = bone.quads();
        for (int i = 0; i < q.length; i += QksCompiledModel.FLOATS_PER_VERTEX) {
            float x = q[i] + ox;
            float y = q[i + 1] + oy;
            float z = q[i + 2] + oz;
            if (x < bounds[0]) bounds[0] = x;
            if (y < bounds[1]) bounds[1] = y;
            if (z < bounds[2]) bounds[2] = z;
            if (x > bounds[3]) bounds[3] = x;
            if (y > bounds[4]) bounds[4] = y;
            if (z > bounds[5]) bounds[5] = z;
        }
        for (String child : model.childBoneNames(name)) {
            collectPlacedBoneBounds(model, child, ox, oy, oz, bounds);
        }
    }

    private void renderPilotModel(QksSpec spec, float ox, float oy, float oz, float facingYaw,
                                  float angleDegrees, boolean animated, float reveal, PoseStack pose) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.entityCutout(spec.texture()));
        pose.pushPose();
        float progress = Math.clamp(reveal, 0.0f, 1.0f);
        pose.translate(ox, oy + (1.0f - progress) * 0.45f, oz + (1.0f - progress) * 0.55f);
        pose.translate(0.5f, 0.5f, 0.5f);
        if (facingYaw != 0.0f) pose.mulPose(Axis.YP.rotationDegrees(facingYaw));
        pose.translate(-0.5f, -0.5f, -0.5f);
        for (String root : model.rootBoneNames()) {
            submitQksBone(model, root, pose, consumer, animated ? angleDegrees : 0.0f, Axis.ZP, 0xFFFFFFFF);
        }
        pose.popPose();
    }

    private static void collectBoneBounds(QksCompiledModel model, String name, float[] b) {
        if ("crank".equals(name)) return;
        QksCompiledModel.CompiledBone bone = model.bone(name);
        float[] q = bone.quads();
        for (int i = 0; i < q.length; i += QksCompiledModel.FLOATS_PER_VERTEX) {
            float x = q[i], y = q[i + 1], z = q[i + 2];
            if (x < b[0]) b[0] = x;
            if (y < b[1]) b[1] = y;
            if (z < b[2]) b[2] = z;
            if (x > b[3]) b[3] = x;
            if (y > b[4]) b[4] = y;
            if (z > b[5]) b[5] = z;
        }
        for (String child : model.childBoneNames(name)) {
            collectBoneBounds(model, child, b);
        }
    }

    private static void submitQksBone(QksCompiledModel model, String name, PoseStack pose, VertexConsumer consumer) {
        submitQksBone(model, name, pose, consumer, 0, Axis.XP, 0xFFFFFFFF);
    }

    private static void submitQksBone(QksCompiledModel model, String name, PoseStack pose, VertexConsumer consumer, float angle, Axis rotorAxis, int color) {
        if ("crank".equals(name)) return;
        QksCompiledModel.CompiledBone bone = model.bone(name);
        pose.pushPose();
        pose.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        if ("rotor".equals(name) && angle != 0) pose.mulPose(rotorAxis.rotationDegrees(angle));
        if (bone.defaultRotZ() != 0) pose.mulPose(Axis.ZP.rotationDegrees(bone.defaultRotZ()));
        if (bone.defaultRotY() != 0) pose.mulPose(Axis.YP.rotationDegrees(bone.defaultRotY()));
        if (bone.defaultRotX() != 0) pose.mulPose(Axis.XP.rotationDegrees(bone.defaultRotX()));
        pose.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
        QksCompiledModel.submitBone(bone, pose.last(), consumer, FULL_BRIGHT, color);
        for (String child : model.childBoneNames(name)) {
            submitQksBone(model, child, pose, consumer, angle, rotorAxis, color);
        }
        pose.popPose();
    }

    private void renderBlockStates(Minecraft mc, List<PlacedState> states, PoseStack pose) {
        renderBlockStates(mc, states, pose, true);
    }

    private void renderBlockStates(Minecraft mc, List<PlacedState> states, PoseStack pose, boolean autoFrame) {
        var modelSet = mc.getModelManager().getBlockStateModelSet();
        RandomSource random = RandomSource.create(42L);
        List<List<BakedQuad>> stateQuads = new ArrayList<>(states.size());
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};

        for (PlacedState placed : states) {
            BlockStateModel model = modelSet.get(placed.state());
            List<BlockStateModelPart> parts = new ArrayList<>();
            random.setSeed(42L);
            model.collectParts(random, parts);
            List<BakedQuad> quads = new ArrayList<>();
            for (BlockStateModelPart part : parts) {
                addQuads(part.getQuads(null), quads, placed, bounds);
                for (Direction dir : Direction.values()) {
                    addQuads(part.getQuads(dir), quads, placed, bounds);
                }
            }
            stateQuads.add(quads);
        }

        if (bounds[0] > bounds[3]) return;
        if (autoFrame) applyAutoFrame(pose, bounds);

        QuadInstance quadInstance = new QuadInstance();
        quadInstance.setColor(0xFFFFFFFF);
        quadInstance.setLightCoords(FULL_BRIGHT);
        quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        for (int i = 0; i < states.size(); i++) {
            PlacedState placed = states.get(i);
            pose.pushPose();
            pose.translate(placed.ox(), placed.oy(), placed.oz());
            for (BakedQuad quad : stateQuads.get(i)) {
                RenderType rt = quad.materialInfo().itemRenderType();
                if (rt == null) rt = RenderTypes.cutoutMovingBlock();
                VertexConsumer consumer = bufferSource.getBuffer(rt);
                consumer.putBakedQuad(pose.last(), quad, quadInstance);
            }
            pose.popPose();
        }
    }

    private static void addQuads(List<BakedQuad> src, List<BakedQuad> dst, PlacedState placed, float[] b) {
        for (BakedQuad q : src) {
            dst.add(q);
            for (int v = 0; v < 4; v++) {
                Vector3fc p = q.position(v);
                float x = p.x() + placed.ox();
                float y = p.y() + placed.oy();
                float z = p.z() + placed.oz();
                if (x < b[0]) b[0] = x;
                if (y < b[1]) b[1] = y;
                if (z < b[2]) b[2] = z;
                if (x > b[3]) b[3] = x;
                if (y > b[4]) b[4] = y;
                if (z > b[5]) b[5] = z;
            }
        }
    }

    private static void applyAutoFrame(PoseStack pose, float[] b) {
        if (b[0] > b[3]) return;
        float dx = Math.max(0.15f, b[3] - b[0]);
        float dy = Math.max(0.15f, b[4] - b[1]);
        float dz = Math.max(0.15f, b[5] - b[2]);
        float diag = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float fit = 2.08f / Math.max(0.85f, diag);
        float cx = (b[0] + b[3]) * 0.5f;
        float cy = (b[1] + b[4]) * 0.5f;
        float cz = (b[2] + b[5]) * 0.5f;
        pose.scale(fit, fit, fit);
        pose.translate(-cx, -cy, -cz);
    }
}
