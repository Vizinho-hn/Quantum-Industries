package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.client.kinetic.QksBlockEntityRenderer;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** The baked frame stays in the chunk mesh. Only the working parts follow live QKS and boiler state. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ConversionMachineRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, ConversionMachineRenderer.State> {
    private static final Identifier THERMAL = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/thermoelectric_generator_atlas.png");
    private static final Identifier GOVERNOR = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/steam_engine_head_atlas.png");
    private static final Identifier ENGINE = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/steam_engine_atlas.png");
    private static final Identifier BOILER = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/steam_boiler_atlas.png");

    public static final class State extends BlockEntityRenderState {
        Direction facing;
        boolean engine, thermal;
        ProcessAssembly conversion;
        MachinePose motion;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.THERMOELECTRIC_GENERATOR_ENTITY.get(), context -> new ConversionMachineRenderer<>());
        event.registerBlockEntityRenderer(ModBlocks.STEAM_BOILER_ENTITY.get(), context -> new ConversionMachineRenderer<>());
        event.registerBlockEntityRenderer(ModBlocks.ROTARY_CONVERSION_ENTITY.get(), context -> new ConversionMachineRenderer<>());
    }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(T entity) {
        var box = new net.minecraft.world.phys.AABB(entity.getBlockPos());
        return entity.getBlockState().is(ModBlocks.STEAM_ENGINE.get()) ? box.expandTowards(0, 1, 0) : box;
    }

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(T entity, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, overlay);
        state.facing = IndustrialConversionBlock.facing(entity.getBlockState());
        state.conversion = ProcessAssembly.of(entity.getBlockState());
        state.thermal = entity.getBlockState().is(ModBlocks.THERMOELECTRIC_GENERATOR.get());
        state.engine = entity instanceof RotaryConversionBlockEntity;
        if (entity instanceof RotaryConversionBlockEntity engine)
            br.com.quantumindustries.client.kinetic.ClientKineticTracker.applyPending(engine);
        state.motion = MachinePose.capture(entity, partialTick);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5, 0, -.5);
        float turns = state.motion.turns() * QksBlockEntityRenderer.worldAxisSign(Direction.Axis.X, state.facing);
        if (state.conversion != null)
            state.conversion.submit(pose, turns, collector, state.lightCoords);
        else if (state.engine) {
            float radians = (float) (turns * 2 * Math.PI);
            submitDrive(pose, radians, bone -> draw(pose, collector, ENGINE, bone, state.lightCoords));
            if (state.motion.extended()) {
                pose.pushPose();
                pose.translate(0, 1, 0);
                submitGovernor(pose, radians, bone -> draw(pose, collector, GOVERNOR, bone, state.lightCoords));
                pose.popPose();
            }
        } else if (state.thermal) ThermalRack.submit(pose, state.motion,
                bone -> draw(pose, collector, THERMAL, bone, state.lightCoords),
                bone -> draw(pose, collector, THERMAL, bone,
                        LightCoordsUtil.pack(15, LightCoordsUtil.sky(state.lightCoords))));
        else submitBoiler(pose, state.motion,
                bone -> draw(pose, collector, BOILER, bone, state.lightCoords),
                bone -> draw(pose, collector, BOILER, bone,
                        LightCoordsUtil.pack(15, LightCoordsUtil.sky(state.lightCoords))));
        pose.popPose();
    }

    /** Shared with engineering and Codex previews. A virtual cell has no world or block entity. */
    public static void submitDrive(PoseStack pose, float angle, Consumer<CompiledBone> draw) {
        var model = QksModelCache.get("steam_engine");
        var wheel = model.bone("flywheel");
        var pin = model.bone("crankpin");
        pose.pushPose();
        pose.translate(wheel.pivotX(), wheel.pivotY(), wheel.pivotZ());
        pose.mulPose(Axis.XP.rotation(angle));
        pose.translate(-wheel.pivotX(), -wheel.pivotY(), -wheel.pivotZ());
        draw.accept(wheel);
        pose.popPose();

        // Scotch yoke. The crosshead only travels vertically. Its shoe also slides along the slot.
        float radius = pin.pivotY() - wheel.pivotY();
        pose.pushPose();
        pose.translate(0, radius * (Math.cos(angle) - 1), 0);
        draw.accept(model.bone("crosshead"));
        pose.translate(0, 0, radius * Math.sin(angle));
        draw.accept(pin);
        pose.popPose();
    }

    public static void submitGovernor(PoseStack pose, float shaftAngle, Consumer<CompiledBone> draw) {
        var governor = QksModelCache.get("steam_engine_head").bone("governor");
        pose.pushPose();
        pose.translate(governor.pivotX(), governor.pivotY(), governor.pivotZ());
        pose.mulPose(Axis.YP.rotation(-shaftAngle));
        pose.translate(-governor.pivotX(), -governor.pivotY(), -governor.pivotZ());
        draw.accept(governor);
        pose.popPose();
    }

    public static void submitBoiler(PoseStack pose, MachinePose motion,
            Consumer<CompiledBone> draw, Consumer<CompiledBone> glow) {
        var model = QksModelCache.get("steam_boiler");
        if (motion.flame() > 0) {
            var fire = model.bone("embers");
            pose.pushPose();
            pose.translate(0, fire.pivotY() * (1 - motion.flame()), 0);
            pose.scale(1, motion.flame(), 1);
            glow.accept(fire);
            pose.popPose();
        }
        float level = motion.fill();
        if (level > 0) {
            var water = model.bone("water");
            pose.pushPose();
            pose.translate(0, water.pivotY() * (1 - level), 0);
            pose.scale(1, level, 1);
            draw.accept(water);
            pose.popPose();
        }
        var needle = model.bone("needle");
        pose.pushPose();
        pose.translate(needle.pivotX(), needle.pivotY(), needle.pivotZ());
        pose.mulPose(Axis.ZP.rotationDegrees(motion.degrees()));
        pose.translate(-needle.pivotX(), -needle.pivotY(), -needle.pivotZ());
        draw.accept(needle);
        pose.popPose();
    }

    private static void draw(PoseStack pose, SubmitNodeCollector collector, Identifier texture, CompiledBone bone, int light) {
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture),
                (pass, consumer) -> QksCompiledModel.submitBone(bone, pass, consumer, light));
    }
}
