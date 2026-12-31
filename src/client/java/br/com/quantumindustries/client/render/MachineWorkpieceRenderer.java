package br.com.quantumindustries.client.render;

import br.com.quantumindustries.block.entity.BellowsBrazierBlockEntity;
import br.com.quantumindustries.block.entity.BellowsEjectorBlockEntity;
import br.com.quantumindustries.block.entity.GravitationalSorterBlockEntity;
import br.com.quantumindustries.block.entity.BellowsAlloyKilnBlockEntity;
import br.com.quantumindustries.block.entity.ElectricAlloySmelterBlockEntity;
import br.com.quantumindustries.block.entity.ManualGrainMillBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Renders server-confirmed stocks and moving parts without changing the machine inventory. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MachineWorkpieceRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, MachineWorkpieceRenderer.State> {
    private static final Identifier MILL_TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/manual_grain_mill_atlas.png");
    private static final Identifier KILN_TEXTURE = Identifier.fromNamespaceAndPath(
            "quantumindustries", "textures/block/bellows_alloy_kiln.png");
    private final ItemModelResolver models;

    public MachineWorkpieceRenderer(BlockEntityRendererProvider.Context context) {
        this.models = context.itemModelResolver();
    }

    public static final class State extends BlockEntityRenderState {
        final ItemStackRenderState item = new ItemStackRenderState();
        final ItemStackRenderState second = new ItemStackRenderState();
        final ItemStackRenderState ingot = new ItemStackRenderState();
        final MetalStock left = new MetalStock(), right = new MetalStock(), ready = new MetalStock();
        Direction facing = Direction.NORTH;
        float x = 0.5f, y = 0.72f, z = 0.5f;
        float scale = 0.45f;
        boolean working;
        boolean linked, leftClear, rightClear, scanning, recovering, forming;
        float linkTime;
        long gameTime;
        boolean kiln, pouring, mill;
        ProcessAssembly assembly;
        float turns, progress, travel;
        boolean sieve, aside;
        float runnerAngle;
        float compression, heat, melt, ripple;
    }

    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlocks.COMPUTER_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.ATOMIC_BANK_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.BANK_ARM_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.PLANT_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.MILLWORK_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.BELLOWS_EJECTOR_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.GRAVITATIONAL_SORTER_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.LOAD_RELAY_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.PIEZO_SWITCH_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.LEAD_ACID_ACCUMULATOR_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.PERISTALTIC_PUMP_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.SUBMERSIBLE_PUMP_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.COMBUSTION_GENERATOR_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.ELECTRIC_FURNACE_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.MANUAL_GRAIN_MILL_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.BELLOWS_ALLOY_KILN_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.BELLOWS_BRAZIER_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.THERMAL_GENERATOR_ENTITY.get(), MachineWorkpieceRenderer::new);
        event.registerBlockEntityRenderer(ModBlocks.ELECTRIC_ALLOY_SMELTER_ENTITY.get(), MachineWorkpieceRenderer::new);
    }

    /** Share of the batch after which the metals are below the surface of the bath. */
    private static final float SUNK = .6f;
    /** Pile on the sill of the alloy smelter: x and y of each bar. Each one stands for two ingots. */
    private static final float[][] READY_BARS = { { 9.6f, 2.5f }, { 6.4f, 2.5f }, { 8, 4 }, { 12, 2.5f }, { 4, 2.5f }, { 11.2f, 4 } };

    @Override public State createRenderState() { return new State(); }

    @Override public void extractRenderState(T entity, State state, float partialTick,
            Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTick, camera, overlay);
        state.item.clear();
        state.second.clear();
        state.ingot.clear();
        state.left.clear();
        state.right.clear();
        state.ready.clear();
        state.working = false;
        state.linked = false;
        state.sieve = false;
        state.kiln = false;
        state.mill = false;
        state.assembly = ProcessAssembly.of(entity.getBlockState());
        state.turns = 0;
        state.progress = 0;
        Level level = entity.getLevel();
        if (level == null) return;
        state.gameTime = level.getGameTime();
        state.facing = entity.getBlockState().getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);

        if (entity instanceof PlantBlockEntity || entity instanceof AtomicBank
                || entity instanceof br.com.quantumindustries.matter.BankArm
                || entity instanceof br.com.quantumindustries.orders.QuantumComputer) {
            var snapshot = MachinePose.capture(entity, partialTick);
            state.turns = snapshot.turns();
            state.progress = snapshot.fill();
            if (entity instanceof PlantBlockEntity plant && state.assembly == ProcessAssembly.MATERIAL_ANALYZER) {
                var specimen = plant.stack(0).isEmpty() ? plant.stack(3) : plant.stack(0);
                resolve(state.item, specimen, level);
                state.x = .5f;
                state.y = 6.2f / 16;
                state.z = 5.9f / 16;
                state.scale = .32f;
            } else if (entity instanceof AtomicBank bank) {
                var analyzer = bank.analyzer();
                if (analyzer != null) {
                    state.linked = true;
                    state.leftClear = level.isEmptyBlock(bank.armPos(false).above());
                    state.rightClear = level.isEmptyBlock(bank.armPos(true).above());
                    state.scanning = analyzer.reason() == PlantBlockEntity.Reason.RUNNING;
                    state.recovering = bank.reason() == AtomicBank.Reason.RECOVERING;
                    state.forming = bank.reason() == AtomicBank.Reason.FORMING;
                    state.linkTime = state.gameTime % 2400L + partialTick;
                }
            }
            return;
        }
        if (entity instanceof MillworkBlockEntity millwork) {
            state.turns = millwork.phase(partialTick);
            resolve(state.item, millwork.input(), level);
            resolve(state.second, millwork.product(), level);
            return;
        }
        if (state.assembly == ProcessAssembly.EJECTOR
                || state.assembly == ProcessAssembly.RELAY || state.assembly == ProcessAssembly.PIEZO
                || state.assembly == ProcessAssembly.ACCUMULATOR || state.assembly == ProcessAssembly.PUMP || state.assembly == ProcessAssembly.LONG_PUMP
                || state.assembly == ProcessAssembly.SUBMERSIBLE_PUMP
                || state.assembly == ProcessAssembly.FURNACE
                || state.assembly == ProcessAssembly.THERMAL || state.assembly == ProcessAssembly.COMBUSTION) {
            MachinePose snapshot = MachinePose.capture(entity, partialTick);
            state.turns = snapshot.turns();
            state.progress = snapshot.fill();
            if (entity instanceof BellowsEjectorBlockEntity ejector && ejector.passage(partialTick) < 1) {
                resolve(state.item, ejector.blown(), level);
                state.travel = ejector.passage(partialTick);
            }
            return;
        }
        if (entity instanceof GravitationalSorterBlockEntity sorter) {
            state.sieve = true;
            state.aside = sorter.aside();
            state.travel = sorter.slide(partialTick);
            resolve(state.item, sorter.packet(), level);
            return;
        }
        ItemStack shown = ItemStack.EMPTY;
        if (entity instanceof ManualGrainMillBlockEntity mill) {
            state.mill = true;
            float t = Math.clamp((state.gameTime - mill.lastStroke() + partialTick)
                    / ManualGrainMillBlockEntity.STROKE_TICKS, 0f, 1f);
            float eased = t * t * (3 - 2 * t);
            state.runnerAngle = (mill.quarterTurns() - 1 + eased) * (360f / ManualGrainMillBlockEntity.STROKES);
            resolve(state.item, mill.input(), level);
            resolve(state.second, mill.output(), level);
            return;
        }
        if (entity instanceof BellowsAlloyKilnBlockEntity kiln) {
            state.kiln = true;
            double now = level.getGameTime() + partialTick;
            float stroke = (float) Math.clamp((now - kiln.lastPuff()) / 10, 0, 1);
            state.compression = (float) Math.pow(Math.sin(Math.PI * stroke), 2);
            state.heat = kiln.visualHeat() / (float) BellowsAlloyKilnBlockEntity.MAX_HEAT;
            state.melt = kiln.visuallyWorking() ? kiln.statusProgress() : 0;
            state.ripple = (float) Math.sin(now * .32);
            double pourAge = now - kiln.lastPour();
            state.pouring = pourAge >= 0 && pourAge < 8 && !kiln.output().isEmpty();
            if (state.melt < .55f) {
                resolve(state.item, kiln.inputA(), level);
                resolve(state.second, kiln.inputB(), level);
            }
            resolve(state.ingot, kiln.output(), level);
            // The metals rest on the bottom of the crucible and rise with the melt.
            state.x = 9.3f / 16;
            state.y = (state.melt > .25f ? 13.7f + .5f * (state.melt - 1) : 11.2f) / 16;
            state.z = .5f;
            state.scale = .16f;
            return;
        } else if (entity instanceof BellowsBrazierBlockEntity brazier) {
            shown = !brazier.output().isEmpty() ? brazier.output() : brazier.input();
            state.x = 0.5f; state.y = 11.7f / 16f; state.z = 0.5f; state.scale = 0.48f;
            state.working = brazier.progress() > 0;
        } else if (entity instanceof ElectricAlloySmelterBlockEntity smelter) {
            state.turns = smelter.agitatorTurns(partialTick);
            // The two metals lie on the bath and sink into it as the batch melts.
            state.melt = Math.clamp(state.turns / 2, 0, 1);
            if (state.melt < SUNK) {
                stock(state.left, state.item, smelter.inputA(), Math.min(3, smelter.inputA().getCount()), level);
                stock(state.right, state.second, smelter.inputB(), Math.min(3, smelter.inputB().getCount()), level);
            }
            stock(state.ready, state.ingot, smelter.output(), Math.min(READY_BARS.length, (smelter.output().getCount() + 1) / 2), level);
            return;
        }

        resolve(state.item, shown, level);
    }

    private void stock(MetalStock target, ItemStackRenderState icon, ItemStack stack, int shown, Level level) {
        resolve(icon, stack, level);
        target.set(stack, icon, shown);
    }

    private void resolve(ItemStackRenderState target, ItemStack stack, Level level) {
        if (!stack.isEmpty()) {
            models.updateForTopItem(target, stack.copyWithCount(1), ItemDisplayContext.FIXED, level, null, 0);
        }
    }

    @Override public AABB getRenderBoundingBox(T entity) {
        if (entity instanceof AtomicBank)
            return new AABB(entity.getBlockPos()).inflate(1, 0, 1).expandTowards(0, 1, 0);
        if (entity instanceof br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity) return new AABB(entity.getBlockPos()).inflate(1, 0, 1);
        return BlockEntityRenderer.super.getRenderBoundingBox(entity);
    }

    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(.5f, 0, .5f);
        pose.mulPose(Axis.YP.rotationDegrees(180 - state.facing.toYRot()));
        pose.translate(-.5f, 0, -.5f);
        if (state.assembly != null) state.assembly.submit(pose, state.turns, state.progress, collector, state.lightCoords);
        if (state.linked) submitLink(state, pose, collector);
        if (state.assembly == ProcessAssembly.EJECTOR || state.sieve) {
            if (!state.item.isEmpty()) submitPassing(state, pose, collector);
            pose.popPose();
            return;
        }
        if (state.assembly == ProcessAssembly.STONE_MILL || state.assembly == ProcessAssembly.SCREW_PRESS) {
            boolean press = state.assembly == ProcessAssembly.SCREW_PRESS;
            float stock = press ? 4.78f : 15.3f;
            float slot = press ? 1.98f : 2.25f;
            float squeeze = press ? 1 - .25f * ProcessAssembly.screwTravel(state.turns) : 1;
            pose.pushPose();
            pose.translate(.5, stock / 16, .5);
            pose.scale(1, squeeze, 1);
            submitItem(state.item, pose, collector, state.lightCoords, 0, 0, 0, press ? .36f : .22f);
            pose.popPose();
            submitItem(state.second, pose, collector, state.lightCoords,
                    .5f, 2.32f / 16, slot / 16, press ? .19f : .25f);
            pose.popPose();
            return;
        }
        if (state.mill) {
            submitMill(state, pose, collector);
            pose.popPose();
            return;
        }
        if (state.assembly == ProcessAssembly.SMELTER) {
            float sunk = state.melt / SUNK, y = 6.5f - 3.2f * sunk;
            int light = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(state.lightCoords), Math.round(15 * Math.min(1, 3 * sunk))),
                    LightCoordsUtil.sky(state.lightCoords));
            for (int side = 0; side < 2; side++) {
                var metal = side == 0 ? state.left : state.right;
                float x = side == 0 ? 9.75f : 6.25f;
                // In front of the paddle, behind it, and over the first one.
                if (metal.count() > 0) metal.submit(pose, collector, light, x, y, 5.5f, 0, sunk);
                if (metal.count() > 1) metal.submit(pose, collector, light, x, y, 10.5f, 0, sunk);
                if (metal.count() > 2) metal.submit(pose, collector, light, x, y + 1.5f, 5.5f, 0, sunk);
            }
            // The finished alloy is stacked on the sill until it is taken.
            for (int i = 0; i < state.ready.count(); i++)
                state.ready.submit(pose, collector, state.lightCoords, READY_BARS[i][0], READY_BARS[i][1], 2, 0, 0);
            pose.popPose();
            return;
        }
        if (state.kiln) submitKiln(state, pose, collector);
        float jitter = state.working ? (float) Math.sin(state.gameTime * 0.45) * 0.015f : 0.0f;
        submitItem(state.item, pose, collector, state.lightCoords, state.x, state.y + jitter, state.z, state.scale);
        submitItem(state.second, pose, collector, state.lightCoords, 11.7f / 16, state.y, .5f, .16f);
        submitItem(state.ingot, pose, collector, state.lightCoords, 10.5f / 16, 1.2f / 16, 2.25f / 16, .18f);
        pose.popPose();
    }

    /** The item crosses the barrel of the ejector or slides down the sieve of the sorter. */
    private static void submitPassing(State state, PoseStack pose, SubmitNodeCollector collector) {
        boolean solid = state.item.usesBlockLight();
        pose.pushPose();
        if (state.sieve) {
            // Same tilt and pivot as the sieve. The light items drift towards the side outlet.
            pose.translate(.5, 10.5 / 16, .5);
            pose.mulPose(Axis.XP.rotationDegrees(-30));
            pose.translate(state.aside ? 3 * state.travel / 16 : 0, (solid ? 2 : .8f) / 16, (4.5 - 8.5 * state.travel) / 16);
            if (!solid) pose.mulPose(Axis.XP.rotationDegrees(90));
        } else {
            pose.translate(.5, .5, 1 - state.travel);
            pose.mulPose(Axis.YP.rotationDegrees(90));
        }
        pose.scale(.38f, .38f, .38f);
        state.item.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    private static void submitLink(State state, PoseStack pose, SubmitNodeCollector collector) {
        var model = QksModelCache.get("matter_link");
        var layer = RenderTypes.entityCutout(ProcessAssembly.ATOMIC_BANK.texture);
        boolean active = state.scanning || state.recovering || state.forming;
        int light = state.lightCoords;
        int glow = active ? 0x00F000F0 : light;
        collector.submitCustomGeometry(pose, layer, (pass, out) -> {
            QksCompiledModel.submitBone(model.bone("chassis"), pass, out, light);
            if (state.leftClear) QksCompiledModel.submitBone(model.bone("east"), pass, out, light);
            if (state.rightClear) QksCompiledModel.submitBone(model.bone("west"), pass, out, light);
            QksCompiledModel.submitBone(model.bone("field"), pass, out, glow);
        });
        var seed = model.bone("seed");
        pose.pushPose();
        pose.translate(seed.pivotX(), seed.pivotY(), seed.pivotZ());
        if (active) pose.translate(0, .022f * Math.sin(state.linkTime * Math.PI / 10), 0);
        pose.mulPose(Axis.ZP.rotationDegrees(45 + (active ? state.linkTime * 3 : 0)));
        pose.translate(-seed.pivotX(), -seed.pivotY(), -seed.pivotZ());
        collector.submitCustomGeometry(pose, layer, (pass, out) -> QksCompiledModel.submitBone(seed, pass, out, glow));
        pose.popPose();
        if (!active) return;
        for (int i = 0; i < 3; i++) {
            float phase = (state.linkTime / 24 + i / 3f) % 1;
            float travel = state.recovering ? 1 - phase : state.forming ? -phase : phase;
            pose.pushPose();
            pose.translate(1.18f * travel, 0, 0);
            collector.submitCustomGeometry(pose, layer,
                    (pass, out) -> QksCompiledModel.submitBone(model.bone("packet"), pass, out, glow));
            pose.popPose();
        }
    }

    private static void submitMill(State state, PoseStack pose, SubmitNodeCollector collector) {
        var runner = QksModelCache.get("manual_grain_mill").bone("runner");
        int light = state.lightCoords;
        pose.pushPose();
        pose.translate(runner.pivotX(), runner.pivotY(), runner.pivotZ());
        pose.mulPose(Axis.YP.rotationDegrees(state.runnerAngle));
        pose.translate(-runner.pivotX(), -runner.pivotY(), -runner.pivotZ());
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(MILL_TEXTURE),
                (pass, consumer) -> QksCompiledModel.submitBone(runner, pass, consumer, light));
        pose.popPose();
        submitItem(state.item, pose, collector, light, .5f, 14.9f / 16, 8.5f / 16, .26f);
        submitItem(state.second, pose, collector, light, .5f, 3.45f / 16, 2.55f / 16, .265f);
    }

    private static void submitKiln(State state, PoseStack pose, SubmitNodeCollector collector) {
        var model = QksModelCache.get("bellows_alloy_kiln");
        int light = state.lightCoords;
        int thermalLight = LightCoordsUtil.pack(Math.max(LightCoordsUtil.block(light), Math.round(15 * state.heat)),
                LightCoordsUtil.sky(light));
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(KILN_TEXTURE), (pass, consumer) -> {
            PoseStack work = new PoseStack();
            work.last().pose().set(pass.pose());
            work.last().normal().set(pass.normal());

            // The upright bellows folds down onto its bottom board and carries the lid with it.
            work.pushPose();
            work.translate(0, -11.5f / 16 * .46f * state.compression, 0);
            QksCompiledModel.submitBone(model.bone("bellows_lid"), work.last(), consumer, light);
            QksCompiledModel.submitBone(model.bone("bellows_handle"), work.last(), consumer, light);
            work.popPose();

            work.pushPose();
            work.translate(0, 1.5f / 16, 0);
            work.scale(1, 1 - .46f * state.compression, 1);
            work.translate(0, -1.5f / 16, 0);
            QksCompiledModel.submitBone(model.bone("bellows_leather"), work.last(), consumer, light);
            work.popPose();

            if (state.heat > 0) {
                work.pushPose();
                work.translate(0, 6 / 16f, 0);
                work.scale(1, .22f + .78f * state.heat, 1);
                work.translate(0, -6 / 16f, 0);
                QksCompiledModel.submitBone(model.bone("embers"), work.last(), consumer, thermalLight);
                work.popPose();
            }
            if (state.melt > .25f) {
                work.pushPose();
                work.translate(0, (state.melt - 1) * .032f + state.ripple * .003f, 0);
                QksCompiledModel.submitBone(model.bone("molten_metal"), work.last(), consumer, thermalLight);
                work.popPose();
            }
            if (state.pouring) {
                QksCompiledModel.submitBone(model.bone("pour"), work.last(), consumer, thermalLight);
            }
        });
    }

    private static void submitItem(ItemStackRenderState item, PoseStack pose, SubmitNodeCollector collector,
            int light, float x, float y, float z, float scale) {
        if (item.isEmpty()) return;
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(90f));
        pose.scale(scale, scale, scale);
        item.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }
}
