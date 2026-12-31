package br.com.quantumindustries.client.codex;

import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.SteamHeadBlock;
import br.com.quantumindustries.client.render.MachinePose;
import br.com.quantumindustries.client.render.MiningAssembly;
import br.com.quantumindustries.production.MiningCycle;
import br.com.quantumindustries.production.MiningRig;
import br.com.quantumindustries.client.renderer.BiofuelTankRenderer;
import br.com.quantumindustries.block.EmpiricalAssayBenchBlock;
import br.com.quantumindustries.client.kinetic.QksBlockEntityRenderer;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.render.ConversionMachineRenderer;
import br.com.quantumindustries.client.render.ProcessAssembly;
import br.com.quantumindustries.client.render.ThermalModuleRenderer;
import br.com.quantumindustries.core.ModBlocks;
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
import net.minecraft.world.level.material.Fluids;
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
    private static final float PILOT_WHEEL_X = -2.0f;
    private static final float PILOT_ASSEMBLY_Y = 1.0f;
    private static final float PILOT_MODEL_YAW = 90.0f;
    private static final int[][] BOX_EDGES = {
            {0, 1}, {0, 2}, {1, 3}, {2, 3},
            {4, 5}, {4, 6}, {5, 7}, {6, 7},
            {0, 4}, {1, 5}, {2, 6}, {3, 7}
    };

    private record QksSpec(String modelPath, Identifier texture) {}

    private record PlacedState(BlockState state, float ox, float oy, float oz) {}

    private static final Map<String, QksSpec> QKS_MODELS = Map.ofEntries(
            Map.entry("mechanical_sawmill", new QksSpec("mechanical_sawmill", tex("mechanical_sawmill"))),
            Map.entry("manual_dynamo", new QksSpec("manual_dynamo", tex("dynamo_materials"))),
            Map.entry("mechanical_shaft_block", new QksSpec("mechanical_shaft_block", tex("mechanical_shaft_a"))),
            Map.entry("primitive_water_wheel", new QksSpec("primitive_water_wheel", tex("water_wheel_d"))),
            Map.entry("medium_water_wheel", new QksSpec("medium_water_wheel", tex("water_wheel_d"))),
            Map.entry("large_water_wheel", new QksSpec("large_water_wheel", tex("water_wheel_d"))),
            Map.entry("small_cogwheel", new QksSpec("small_cogwheel", tex("small_cogwheel"))),
            Map.entry("large_cogwheel", new QksSpec("large_cogwheel", tex("large_cogwheel"))),
            Map.entry("iron_flywheel", new QksSpec("iron_flywheel", tex("iron_flywheel_a"))),
            Map.entry("mechanical_pulley", new QksSpec("mechanical_pulley", tex("mechanical_pulley"))),
            Map.entry("jaw_crusher", new QksSpec("jaw_crusher_compact", tex("jaw_crusher_compact"))),
            Map.entry("wind_turbine", new QksSpec("wind_turbine", tex("wind_turbine"))),
            Map.entry("mainspring_drum", new QksSpec("mainspring_drum", tex("mainspring_drum")))
    );
    private static final List<PlacedState> PILOT_SUPPORTS = pilotSupports();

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
                    state.tutorialStepProgress(), state.tutorialReversed(), state.tutorialZoom());
            pose.popPose();
            return;
        }

        Identifier key = BuiltInRegistries.ITEM.getKey(state.item());
        QksSpec qks = QKS_MODELS.get(key.getPath());
        if (qks != null) {
            renderQksModel(qks, pose, state.machinePose());
        } else if (state.item() instanceof BlockItem blockItem) {
            renderBlockStates(mc, previewStates(blockItem.getBlock(), state.machinePose()), pose, true, state.machinePose());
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
        if (spec == null) {
            // The caller still has to draw the baked frame.
            // A virtual shaft angle is not a charge or flow reading.
            ProcessAssembly assembly = ProcessAssembly.of(state);
            MachinePose preview = state.getBlock() instanceof br.com.quantumindustries.production.PlantBlock
                    || state.getBlock() instanceof br.com.quantumindustries.matter.BankBlock
                    || assembly == ProcessAssembly.CALIBRATION_CHAMBER
                    || assembly == ProcessAssembly.CABINET_CONSOLE
                    || assembly == ProcessAssembly.DISPATCH_YARD
                    || assembly == ProcessAssembly.CORE_REACTOR
                    || assembly == ProcessAssembly.CRYSTAL_REACTOR
                    || assembly == ProcessAssembly.GEOTHERMAL_PLANT
                    || assembly == ProcessAssembly.SORPTION_COLUMN
                    || assembly == ProcessAssembly.SYNCHROTRON
                    || assembly == ProcessAssembly.POSITRON_TRAP
                    || assembly == ProcessAssembly.FISSION_PLANT
                    || assembly == ProcessAssembly.TURBINE_STAGE
                    || assembly == ProcessAssembly.MATRIOSHKA_BRAIN
                    || assembly == ProcessAssembly.RECONSTRUCTION_CHAMBER
                    || assembly == ProcessAssembly.PRECISION_LINE
                    || assembly == ProcessAssembly.BONDING_HEAD
                    || assembly == ProcessAssembly.ISOTOPE_CASCADE
                    || assembly == ProcessAssembly.FUSION_PLANT
                    || assembly == ProcessAssembly.RETURN_STATION || assembly == ProcessAssembly.RETURN_ANTENNA
                    || assembly == ProcessAssembly.ORIGIN_BEACON || assembly == ProcessAssembly.RESONANCE_PYLON
                    || assembly == ProcessAssembly.QUANTUM_COMPUTER
                    || assembly == ProcessAssembly.EJECTOR
                    || assembly == ProcessAssembly.ACCUMULATOR || assembly == ProcessAssembly.PUMP || assembly == ProcessAssembly.LONG_PUMP
                    || assembly == ProcessAssembly.SUBMERSIBLE_PUMP
                    || assembly == ProcessAssembly.VAT || assembly == ProcessAssembly.BIOFUEL
                    || assembly == ProcessAssembly.PIEZO || assembly == ProcessAssembly.RELAY
                    ? MachinePose.IDLE : new MachinePose(false, angle / 360, 0);
            submitWorkshopParts(state, pose, buffers, preview, color);
            return false;
        }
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
        Axis rotorAxis = key.getPath().endsWith("sawmill") || key.getPath().equals("manual_dynamo") || key.getPath().equals("jaw_crusher") ? Axis.XP : Axis.ZP;
        float rotorAngle = br.com.quantumindustries.client.kinetic.QksBlockEntityRenderer.worldAxisSign(
                rotorAxis == Axis.XP ? Direction.Axis.X : Direction.Axis.Z, facing) * angle;
        for (String root : model.rootBoneNames()) submitQksBone(model, root, pose, consumer, rotorAngle, rotorAxis, color);
        pose.popPose();
        return true;
    }

    private static String assembly(BlockState state) {
        if (state.is(ModBlocks.MINING_WINCH.get())) return "mining_winch";
        if (state.is(ModBlocks.THERMOELECTRIC_GENERATOR.get())) return "thermoelectric_generator";
        if (state.is(ModBlocks.STEAM_ENGINE.get())) return "steam_engine";
        if (state.is(ModBlocks.STEAM_HEAD.get()) && !state.getValue(SteamHeadBlock.BOILER)) return "steam_engine_head";
        if (state.is(ModBlocks.STEAM_BOILER.get())) return "steam_boiler";
        if (state.is(ModBlocks.MANUAL_GRAIN_MILL.get())) return "manual_grain_mill";
        return null;
    }

    private static void submitWorkshopParts(BlockState state, PoseStack pose, MultiBufferSource buffers,
            MachinePose motion, int color) {
        String name = assembly(state);
        var process = ProcessAssembly.of(state);
        boolean biofuel = process == ProcessAssembly.VAT || process == ProcessAssembly.BIOFUEL;
        if (name == null && process == null) return;
        var facing = state.getBlock() instanceof IndustrialConversionBlock ? IndustrialConversionBlock.front(state)
                : state.getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees((biofuel ? 0 : 180) - facing.toYRot()));
        pose.translate(-.5, 0, -.5);
        if ("mining_winch".equals(name)) {
            submitMine(pose, buffers, motion, color);
            pose.popPose();
            return;
        }
        var texture = process != null ? process.texture : tex(state.is(ModBlocks.MANUAL_GRAIN_MILL.get()) ? name + "_atlas" : name);
        var consumer = buffers.getBuffer((color >>> 24) < 255
                ? RenderTypes.entityTranslucent(texture) : RenderTypes.entityCutout(texture));
        if (process != null) {
            float turns = motion.turns();
            if (process == ProcessAssembly.MOTOR || process == ProcessAssembly.GENERATOR)
                turns *= QksBlockEntityRenderer.worldAxisSign(Direction.Axis.X, facing);
            process.draw(pose, turns, motion.fill(),
                    bone -> QksCompiledModel.submitBone(bone, pose.last(), consumer, FULL_BRIGHT, color));
            if (biofuel) BiofuelTankRenderer.preview(process, motion.fill(), pose, buffers);
        } else if (name.equals("steam_engine") || name.equals("steam_engine_head")) {
            float radians = (float) Math.toRadians(motion.degrees()) * QksBlockEntityRenderer.worldAxisSign(Direction.Axis.X, facing);
            java.util.function.Consumer<QksCompiledModel.CompiledBone> draw =
                    bone -> QksCompiledModel.submitBone(bone, pose.last(), consumer, FULL_BRIGHT, color);
            if (name.equals("steam_engine")) ConversionMachineRenderer.submitDrive(pose, radians, draw);
            else ConversionMachineRenderer.submitGovernor(pose, radians, draw);
        } else if (name.equals("steam_boiler") || name.equals("thermoelectric_generator")) {
            java.util.function.Consumer<QksCompiledModel.CompiledBone> draw =
                    bone -> QksCompiledModel.submitBone(bone, pose.last(), consumer, FULL_BRIGHT, color);
            if (name.equals("steam_boiler")) ConversionMachineRenderer.submitBoiler(pose, motion, draw, draw);
            else ThermalModuleRenderer.submit(pose, motion, draw);
        } else {
            QksCompiledModel.submitBone(QksModelCache.get(name).bone("runner"), pose.last(), consumer, FULL_BRIGHT, color);
        }
        pose.popPose();
    }

    private static void submitMine(PoseStack pose, MultiBufferSource buffers, MachinePose motion, int color) {
        MiningAssembly.Painter paint = (atlas, bone, light) -> QksCompiledModel.submitBone(bone, pose.last(),
                buffers.getBuffer((color >>> 24) < 255 ? RenderTypes.entityTranslucent(atlas)
                        : RenderTypes.entityCutout(atlas)), light, color);
        var scene = motion.extended() ? MiningDiorama.at(motion.fill()) : null;
        boolean unload = scene != null && scene.phase() == MiningCycle.Phase.UNLOAD;
        double payout = scene == null ? 0 : scene.head().payout(MiningRig.of(1).depthLimit());
        MiningAssembly.drive(pose, paint, FULL_BRIGHT, motion.degrees(), unload, payout);
        if (scene == null) return;
        MiningAssembly.hoist(pose, paint, 1, scene.head(), true, FULL_BRIGHT, FULL_BRIGHT, null);
        if (scene.loaded()) {
            pose.pushPose();
            MiningAssembly.locatePayload(pose, scene.head(), 4.8);
            pose.translate(0, -2.4 / 16, 0);
            pose.scale(1.6f, 3.2f, 1.6f);
            pose.translate(-.5, 0, -.5);
            QksCompiledModel.submitBone(QksModelCache.get("metal_stock").bone("heap"), pose.last(),
                    buffers.getBuffer(RenderTypes.entityCutout(tex("metal_stock"))), FULL_BRIGHT, 0xffcf6435);
            pose.popPose();
        }
    }

    private static List<PlacedState> mineStates(BlockState winch, MachinePose motion) {
        var views = new ArrayList<PlacedState>();
        views.add(new PlacedState(winch, 0, 0, 0));
        for (var mount : MiningRig.of(1).frame()) {
            var part = switch (mount.part()) {
                case GEARBOX -> ModBlocks.COMPACT_GEARBOX.get().defaultBlockState();
                case TRESTLE -> ModBlocks.MINE_TRESTLE.get().defaultBlockState();
                case RAIL -> ModBlocks.MINE_RAIL.get().defaultBlockState();
                case SHAFT -> ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                        .setValue(BlockStateProperties.AXIS, Direction.Axis.X);
            };
            // The small tabletop faces south. Expose the ore through a cutaway below the posts.
            views.add(new PlacedState(part, -mount.x(), mount.y(), -mount.z()));
            if (mount.y() == 0) views.add(new PlacedState(Blocks.STONE.defaultBlockState(), -mount.x(), -1, -mount.z()));
        }
        if (MiningDiorama.at(motion.fill()).hasOre())
            views.add(new PlacedState(Blocks.COPPER_ORE.defaultBlockState(), 0, -1, -1));
        return views;
    }

    private static List<PlacedState> previewStates(Block block, MachinePose motion) {
        BlockState base = block.defaultBlockState();
        if (motion.extended() && base.is(ModBlocks.MINING_WINCH.get()))
            return mineStates(base.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH), motion);
        if (base.hasProperty(BlockStateProperties.LIT)) base = base.setValue(BlockStateProperties.LIT, motion.active());
        if (base.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            base = base.setValue(BlockStateProperties.HORIZONTAL_FACING,
                    IndustrialConversionBlock.outletBehind(base) ? Direction.NORTH : Direction.SOUTH);
        }
        if (motion.extended() && (base.is(ModBlocks.STEAM_ENGINE.get()) || base.is(ModBlocks.STEAM_BOILER.get()))) {
            BlockState head = ModBlocks.STEAM_HEAD.get().defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, IndustrialConversionBlock.facing(base))
                    .setValue(SteamHeadBlock.BOILER, base.is(ModBlocks.STEAM_BOILER.get()));
            return List.of(new PlacedState(base, 0, 0, 0), new PlacedState(head, 0, 1, 0));
        }
        if (block instanceof EmpiricalAssayBenchBlock) {
            // Render the complete two-block empirical assay workbench (FOOT + HEAD).
            BlockState foot = base.setValue(BlockStateProperties.BED_PART, BedPart.FOOT);
            BlockState head = base.setValue(BlockStateProperties.BED_PART, BedPart.HEAD);
            return List.of(new PlacedState(foot, 0f, 0f, 0f), new PlacedState(head, -1f, 0f, 0f));
        }
        return List.of(new PlacedState(base, 0f, 0f, 0f));
    }

    private void renderQksModel(QksSpec spec, PoseStack pose, MachinePose motion) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        for (String root : model.rootBoneNames()) {
            collectBoneBounds(model, root, bounds);
        }
        applyAutoFrame(pose, bounds);

        VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.entityCutout(spec.texture()));
        for (String root : model.rootBoneNames()) {
            submitQksBone(model, root, pose, consumer, motion.degrees(), Axis.XP, 0xFFFFFFFF);
        }
        if ("mainspring_drum".equals(spec.modelPath())) {
            br.com.quantumindustries.client.kinetic.MainspringSpiralMesh.submit(0.25f, pose.last(), consumer, FULL_BRIGHT);
        }
    }

    private void renderMechanicalPilot(Minecraft mc, PoseStack pose, int step, float angleDegrees,
                                       float stepProgress, boolean reversed, float zoom) {
        QksSpec wheel = QKS_MODELS.get("medium_water_wheel");
        QksSpec shaft = QKS_MODELS.get("mechanical_shaft_block");
        if (wheel == null || shaft == null) return;

        float[] bounds = {Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY,
                Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NEGATIVE_INFINITY};
        collectPlacedQksBounds(wheel, PILOT_WHEEL_X, PILOT_ASSEMBLY_Y, 0.0f, PILOT_MODEL_YAW, bounds);
        for (int segment = 0; segment < 5; segment++) {
            collectPlacedQksBounds(shaft, PILOT_WHEEL_X + segment, PILOT_ASSEMBLY_Y, 0.0f,
                    PILOT_MODEL_YAW, bounds);
        }
        bounds[0] = Math.min(bounds[0], -2.5f);
        bounds[1] = Math.min(bounds[1], -1.0f);
        bounds[2] = Math.min(bounds[2], -2.5f);
        bounds[3] = Math.max(bounds[3], 3.0f);
        bounds[4] = Math.max(bounds[4], 3.0f);
        bounds[5] = Math.max(bounds[5], 2.5f);
        applyAutoFrame(pose, bounds, zoom);

        renderStageFloor(pose);
        renderBlockStates(mc, PILOT_SUPPORTS, pose, false, MachinePose.IDLE);
        renderWaterFlow(mc, pose, reversed);

        renderPilotModel(wheel, PILOT_WHEEL_X, PILOT_ASSEMBLY_Y, 0.0f, PILOT_MODEL_YAW,
                angleDegrees, Axis.ZP, step >= 1, true,
                step == 0 ? stepProgress : 1.0f, pose);
        if (step >= 2) {
            float reveal = step == 2 ? stepProgress : 1.0f;
            for (int segment = 0; segment < 5; segment++) {
                float placement = reveal * 6 - segment;
                if (placement <= 0) break;
                boolean bearing = segment == 1 || segment == 4;
                renderPilotModel(shaft, PILOT_WHEEL_X + segment, PILOT_ASSEMBLY_Y, 0.0f,
                        PILOT_MODEL_YAW, angleDegrees, Axis.ZP, true, bearing, placement, pose);
            }
        }
        renderPilotHighlights(pose, step);
    }

    private static List<PlacedState> pilotSupports() {
        BlockState timber = Blocks.DARK_OAK_LOG.defaultBlockState();
        return List.of(
                new PlacedState(timber, -1.0f, 0.0f, 0.0f),
                new PlacedState(timber, 2.0f, 0.0f, 0.0f));
    }

    private void renderStageFloor(PoseStack pose) {
        final int radius = 14;
        final float cx = PILOT_WHEEL_X + 0.5f, cz = 0.5f;
        VertexConsumer fill = bufferSource.getBuffer(RenderTypes.entityTranslucent(FOAM_TEXTURE));
        for (int x = -radius; x < radius; x++) {
            for (int z = -radius; z < radius; z++) {
                float fade = stageFade(x, z, cx, cz, radius);
                if (fade <= 0.02f || isChannelTile(x, z)) continue;
                int shade = (x + z & 1) == 0 ? 0 : 6;
                int fillColor = Math.round(fade * 235) << 24 | (10 + shade) << 16 | (58 + shade) << 8 | 112;
                waterQuad(fill, pose, fillColor, 0, 0, 1, 1,
                        x, 0.0f, z, x + 1, 0.0f, z, x + 1, 0.0f, z + 1, x, 0.0f, z + 1);
            }
        }
        VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());
        for (int x = -radius; x < radius; x++) {
            for (int z = -radius; z < radius; z++) {
                float fade = stageFade(x, z, cx, cz, radius);
                if (fade <= 0.02f || isChannelTile(x, z)) continue;
                int a = Math.round(fade * 230);
                submitLine(lines, pose.last(), x, 0.004f, z, x + 1, 0.004f, z, 214, 232, 255, a);
                submitLine(lines, pose.last(), x, 0.004f, z, x, 0.004f, z + 1, 214, 232, 255, a);
            }
        }
    }

    private static boolean isChannelTile(int x, int z) {
        return x == (int) PILOT_WHEEL_X && z >= -2 && z < 3;
    }

    private static float stageFade(int x, int z, float cx, float cz, int radius) {
        float dist = (float) Math.hypot(x + 0.5f - cx, z + 0.5f - cz);
        return Math.clamp(1.0f - dist / (radius - 0.5f), 0.0f, 1.0f);
    }
    private static final Identifier FOAM_TEXTURE =
            Identifier.fromNamespaceAndPath(MOD, "textures/gui/codex/tutorial_foam.png");
    private static final int WATER_TINT = 0xFF3F76E4;

    private void renderWaterFlow(Minecraft mc, PoseStack pose, boolean reversed) {
        float minX = PILOT_WHEEL_X, maxX = PILOT_WHEEL_X + 1.0f;
        float minY = -1.0f, minZ = -2.0f, maxZ = 3.0f;
        renderChannelBasin(pose, minX, maxX, minY, minZ, maxZ);

        var model = mc.getModelManager().getFluidStateModelSet().get(Fluids.FLOWING_WATER.defaultFluidState());
        var sprite = model.flowingMaterial().sprite();
        VertexConsumer water = bufferSource.getBuffer(RenderTypes.translucentMovingBlock());
        int topColor = waterColor(0xE8, 1.0f);
        int sideColor = waterColor(0xD8, 0.80f);
        int capColor = waterColor(0xD8, 0.88f);
        float topU0 = sprite.getU(reversed ? 0.25f : 0.75f);
        float topU1 = sprite.getU(reversed ? 0.75f : 0.25f);
        float topV0 = sprite.getV(reversed ? 0.75f : 0.25f);
        float topV1 = sprite.getV(reversed ? 0.25f : 0.75f);
        float sideUBot = sprite.getU(0.25f);
        for (int z = (int) minZ; z < (int) maxZ; z++) {
            float y0 = waterSurfaceY(z, minZ, maxZ, reversed);
            float y1 = waterSurfaceY(z + 1, minZ, maxZ, reversed);
            float sideUTop0 = sprite.getU(0.25f + 0.5f * (y0 - minY));
            float sideUTop1 = sprite.getU(0.25f + 0.5f * (y1 - minY));
            outwardQuad(water, pose, topColor, 0.0f, 1.0f, 0.0f,
                    minX, y0, z, topU0, topV1,
                    minX, y1, z + 1, topU0, topV0,
                    maxX, y1, z + 1, topU1, topV0,
                    maxX, y0, z, topU1, topV1);
            outwardQuad(water, pose, sideColor, -1.0f, 0.0f, 0.0f,
                    minX, minY, z, sideUBot, topV1,
                    minX, minY, z + 1, sideUBot, topV0,
                    minX, y1, z + 1, sideUTop1, topV0,
                    minX, y0, z, sideUTop0, topV1);
            outwardQuad(water, pose, sideColor, 1.0f, 0.0f, 0.0f,
                    maxX, minY, z + 1, sideUBot, topV0,
                    maxX, minY, z, sideUBot, topV1,
                    maxX, y0, z, sideUTop0, topV1,
                    maxX, y1, z + 1, sideUTop1, topV0);
        }
        float yMinZ = waterSurfaceY(minZ, minZ, maxZ, reversed);
        float yMaxZ = waterSurfaceY(maxZ, minZ, maxZ, reversed);
        float capU0 = sprite.getU(0.0f), capU1 = sprite.getU(0.5f), capVBot = sprite.getV(0.5f);
        float capVTopMinZ = sprite.getV((1.0f - (yMinZ - minY)) * 0.5f);
        float capVTopMaxZ = sprite.getV((1.0f - (yMaxZ - minY)) * 0.5f);
        outwardQuad(water, pose, capColor, 0.0f, 0.0f, -1.0f,
                maxX, minY, minZ, capU0, capVBot,
                minX, minY, minZ, capU1, capVBot,
                minX, yMinZ, minZ, capU1, capVTopMinZ,
                maxX, yMinZ, minZ, capU0, capVTopMinZ);
        outwardQuad(water, pose, capColor, 0.0f, 0.0f, 1.0f,
                minX, minY, maxZ, capU0, capVBot,
                maxX, minY, maxZ, capU1, capVBot,
                maxX, yMaxZ, maxZ, capU1, capVTopMaxZ,
                minX, yMaxZ, maxZ, capU0, capVTopMaxZ);
    }

    private void renderChannelBasin(PoseStack pose, float minX, float maxX, float minY, float minZ, float maxZ) {
        VertexConsumer basin = bufferSource.getBuffer(RenderTypes.entityTranslucent(FOAM_TEXTURE));
        int bedColor = 0xE6051E3E;
        int wallXColor = 0xE0082B54;
        int wallZColor = 0xE00A3466;
        outwardQuad(basin, pose, bedColor, 0.0f, 1.0f, 0.0f,
                minX, minY, minZ, 0, 0,
                minX, minY, maxZ, 0, 1,
                maxX, minY, maxZ, 1, 1,
                maxX, minY, minZ, 1, 0);
        // Inner walls facing into the trench so the lowered flowing waterline sits inside a recessed canal.
        outwardQuad(basin, pose, wallXColor, 1.0f, 0.0f, 0.0f,
                minX, minY, maxZ, 0, 1,
                minX, minY, minZ, 1, 1,
                minX, 0.0f, minZ, 1, 0,
                minX, 0.0f, maxZ, 0, 0);
        outwardQuad(basin, pose, wallXColor, -1.0f, 0.0f, 0.0f,
                maxX, minY, minZ, 0, 1,
                maxX, minY, maxZ, 1, 1,
                maxX, 0.0f, maxZ, 1, 0,
                maxX, 0.0f, minZ, 0, 0);
        outwardQuad(basin, pose, wallZColor, 0.0f, 0.0f, 1.0f,
                minX, minY, minZ, 0, 1,
                maxX, minY, minZ, 1, 1,
                maxX, 0.0f, minZ, 1, 0,
                minX, 0.0f, minZ, 0, 0);
        outwardQuad(basin, pose, wallZColor, 0.0f, 0.0f, -1.0f,
                maxX, minY, maxZ, 0, 1,
                minX, minY, maxZ, 1, 1,
                minX, 0.0f, maxZ, 1, 0,
                maxX, 0.0f, maxZ, 0, 0);
    }

    private static float waterSurfaceY(float z, float minZ, float maxZ, boolean reversed) {
        float progress = reversed ? (z - minZ) / (maxZ - minZ) : (maxZ - z) / (maxZ - minZ);
        return -0.06f - 0.24f * Math.clamp(progress, 0.0f, 1.0f);
    }

    private static int waterColor(int alpha, float shade) {
        int r = Math.round(((WATER_TINT >>> 16) & 0xFF) * shade);
        int g = Math.round(((WATER_TINT >>> 8) & 0xFF) * shade);
        int b = Math.round((WATER_TINT & 0xFF) * shade);
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static void waterQuad(VertexConsumer out, PoseStack pose, int color, float u0, float v0, float u1, float v1,
                                  float ax, float ay, float az, float bx, float by, float bz,
                                  float cx, float cy, float cz, float dx, float dy, float dz) {
        float[][] p = {{ax, ay, az}, {bx, by, bz}, {cx, cy, cz}, {dx, dy, dz}};
        float[] u = {u0, u1, u1, u0};
        float[] v = {v1, v1, v0, v0};
        for (int side = 0; side < 2; side++) {
            for (int k = 0; k < 4; k++) {
                int i = side == 0 ? k : 3 - k;
                out.addVertex(pose.last(), p[i][0], p[i][1], p[i][2]).setColor(color).setUv(u[i], v[i])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
                        .setNormal(pose.last(), 0.0f, 1.0f, 0.0f);
            }
        }
    }

    private static void outwardQuad(VertexConsumer out, PoseStack pose, int color,
                                    float nx, float ny, float nz,
                                    float ax, float ay, float az, float au, float av,
                                    float bx, float by, float bz, float bu, float bv,
                                    float cx, float cy, float cz, float cu, float cv,
                                    float dx, float dy, float dz, float du, float dv) {
        PoseStack.Pose last = pose.last();
        out.addVertex(last, ax, ay, az).setColor(color).setUv(au, av)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(last, nx, ny, nz);
        out.addVertex(last, bx, by, bz).setColor(color).setUv(bu, bv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(last, nx, ny, nz);
        out.addVertex(last, cx, cy, cz).setColor(color).setUv(cu, cv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(last, nx, ny, nz);
        out.addVertex(last, dx, dy, dz).setColor(color).setUv(du, dv)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(last, nx, ny, nz);
    }
    private void renderPilotHighlights(PoseStack pose, int step) {
        float pulse = 0.62f + 0.28f * (0.5f + 0.5f
                * (float) Math.sin(System.nanoTime() / 1_000_000_000.0 * 3.5));
        int alpha = Math.round(pulse * 255);
        if (step == 0 || step == 3) {
            renderHighlightBox(pose, -2.05f, -1.05f, -2.05f, -0.95f, 0.05f, 3.05f,
                    56, 189, 248, alpha);
        }
        if (step == 1 || step == 3) {
            renderHighlightBox(pose, -2.12f, 0.0f, -1.3f, -0.88f, 2.4f, 1.3f,
                    251, 191, 36, alpha);
        }
        if (step == 2 || step == 3) {
            renderHighlightBox(pose, -2.0f, 1.18f, -0.43f, 3.0f, 1.82f, 0.43f,
                    125, 211, 252, alpha);
        }
    }

    private void renderHighlightBox(PoseStack pose, float minX, float minY, float minZ,
                                    float maxX, float maxY, float maxZ,
                                    int red, int green, int blue, int alpha) {
        VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());
        for (int[] edge : BOX_EDGES) {
            int from = edge[0];
            int to = edge[1];
            float x0 = (from & 1) == 0 ? minX : maxX;
            float y0 = (from & 2) == 0 ? minY : maxY;
            float z0 = (from & 4) == 0 ? minZ : maxZ;
            float x1 = (to & 1) == 0 ? minX : maxX;
            float y1 = (to & 2) == 0 ? minY : maxY;
            float z1 = (to & 4) == 0 ? minZ : maxZ;
            submitLine(lines, pose.last(), x0, y0, z0, x1, y1, z1, red, green, blue, alpha);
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

    private void collectPlacedQksBounds(QksSpec spec, float ox, float oy, float oz,
                                        float facingYaw, float[] bounds) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        for (String root : model.rootBoneNames()) {
            collectPlacedBoneBounds(model, root, ox, oy, oz, facingYaw, bounds);
        }
    }

    private static void collectPlacedBoneBounds(QksCompiledModel model, String name,
                                                float ox, float oy, float oz, float facingYaw,
                                                float[] bounds) {
        QksCompiledModel.CompiledBone bone = model.bone(name);
        float[] q = bone.quads();
        double radians = Math.toRadians(facingYaw);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        for (int i = 0; i < q.length; i += QksCompiledModel.FLOATS_PER_VERTEX) {
            float localX = q[i] - 0.5f;
            float localZ = q[i + 2] - 0.5f;
            float x = cos * localX + sin * localZ + 0.5f + ox;
            float y = q[i + 1] + oy;
            float z = -sin * localX + cos * localZ + 0.5f + oz;
            if (x < bounds[0]) bounds[0] = x;
            if (y < bounds[1]) bounds[1] = y;
            if (z < bounds[2]) bounds[2] = z;
            if (x > bounds[3]) bounds[3] = x;
            if (y > bounds[4]) bounds[4] = y;
            if (z > bounds[5]) bounds[5] = z;
        }
        for (String child : model.childBoneNames(name)) {
            collectPlacedBoneBounds(model, child, ox, oy, oz, facingYaw, bounds);
        }
    }

    private void renderPilotModel(QksSpec spec, float ox, float oy, float oz, float facingYaw,
                                  float angleDegrees, Axis rotorAxis, boolean animated,
                                  boolean renderBase, float reveal, PoseStack pose) {
        QksCompiledModel model = QksModelCache.get(spec.modelPath());
        VertexConsumer consumer = bufferSource.getBuffer(RenderTypes.entityCutout(spec.texture()));
        pose.pushPose();
        float progress = Math.clamp(reveal, 0.0f, 1.0f);
        pose.translate(ox, oy + (1.0f - progress) * 0.45f, oz + (1.0f - progress) * 0.55f);
        pose.translate(0.5f, 0.5f, 0.5f);
        if (facingYaw != 0.0f) pose.mulPose(Axis.YP.rotationDegrees(facingYaw));
        pose.translate(-0.5f, -0.5f, -0.5f);
        for (String root : model.rootBoneNames()) {
            if (!renderBase && "base".equals(root)) continue;
            submitQksBone(model, root, pose, consumer, animated ? angleDegrees : 0.0f,
                    rotorAxis, 0xFFFFFFFF);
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
        if ("roller".equals(name) && angle != 0) pose.mulPose(rotorAxis.rotationDegrees(-angle));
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

    private void renderBlockStates(Minecraft mc, List<PlacedState> states, PoseStack pose,
                                   boolean autoFrame, MachinePose motion) {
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
            if (assembly(placed.state()) != null || ProcessAssembly.of(placed.state()) != null) {
                // Include the full travel of the crank, millstone or gauge when framing the preview.
                bounds[0] = Math.min(bounds[0], placed.ox());
                bounds[1] = Math.min(bounds[1], placed.oy());
                bounds[2] = Math.min(bounds[2], placed.oz());
                bounds[3] = Math.max(bounds[3], placed.ox() + 1);
                boolean tower = motion.extended() && placed.state().is(ModBlocks.MINING_WINCH.get());
                bounds[4] = Math.max(bounds[4], placed.oy() + (tower ? 4 : 1));
                bounds[5] = Math.max(bounds[5], placed.oz() + 1);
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
            submitWorkshopParts(placed.state(), pose, bufferSource, motion, 0xFFFFFFFF);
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
        applyAutoFrame(pose, b, 1.0f);
    }

    private static void applyAutoFrame(PoseStack pose, float[] b, float zoom) {
        if (b[0] > b[3]) return;
        float dx = Math.max(0.15f, b[3] - b[0]);
        float dy = Math.max(0.15f, b[4] - b[1]);
        float dz = Math.max(0.15f, b[5] - b[2]);
        float diag = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float fit = 2.08f * Math.clamp(zoom, 0.65f, 1.4f) / Math.max(0.85f, diag);
        float cx = (b[0] + b[3]) * 0.5f;
        float cy = (b[1] + b[4]) * 0.5f;
        float cz = (b[2] + b[5]) * 0.5f;
        pose.scale(fit, fit, fit);
        pose.translate(-cx, -cy, -cz);
    }
}
