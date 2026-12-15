package br.com.quantumindustries.client.render;

import br.com.quantumindustries.client.kinetic.QksCompiledModel;
import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Consumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/** Only moving parts. The same local transforms serve world, engineering and machine previews. */
public enum ProcessAssembly {
    COMBUSTION("combustion_generator"),
    MOTOR("electric_motor"),
    GENERATOR("electromagnetic_generator"),
    SAWMILL("electric_sawmill"),
    SMELTER("electric_alloy_smelter"),
    PRESS("electromechanical_press"),
    DRAWBENCH("wire_drawing_bench"),
    FURNACE("electric_furnace");

    private final String model;
    public final Identifier texture;

    ProcessAssembly(String name) {
        model = name;
        texture = Identifier.fromNamespaceAndPath("quantumindustries", "textures/block/" + name + ".png");
    }

    public static ProcessAssembly of(BlockState state) {
        if (state.is(ModBlocks.ELECTROMECHANICAL_PRESS.get())) return PRESS;
        if (state.is(ModBlocks.WIRE_DRAWING_BENCH.get())) return DRAWBENCH;
        if (state.is(ModBlocks.ELECTRIC_ALLOY_SMELTER.get())) return SMELTER;
        if (state.is(ModBlocks.ELECTRIC_SAWMILL.get())) return SAWMILL;
        if (state.is(ModBlocks.COMBUSTION_GENERATOR.get())
                && state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)) return COMBUSTION;
        if (state.is(ModBlocks.ELECTRIC_MOTOR.get())) return MOTOR;
        if (state.is(ModBlocks.ELECTROMAGNETIC_GENERATOR.get())) return GENERATOR;
        if (state.is(ModBlocks.ELECTRIC_FURNACE.get())) return FURNACE;
        return null;
    }

    public void submit(PoseStack pose, float turns, SubmitNodeCollector collector, int light) {
        draw(pose, turns, bone -> collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture),
                (pass, consumer) -> QksCompiledModel.submitBone(bone, pass, consumer, light)));
    }

    public void draw(PoseStack pose, float turns, Consumer<CompiledBone> submit) {
        var parts = QksModelCache.get(model);
        switch (this) {
            case PRESS -> {
                pose.pushPose();
                pose.translate(0, -4 * stroke(turns) / 16f, 0);
                submit.accept(parts.bone("ram"));
                pose.popPose();
            }
            case DRAWBENCH -> {
                rotate(pose, parts.bone("feed"), Axis.ZP, turns, submit);
                rotate(pose, parts.bone("takeup"), Axis.ZP, turns, submit);
            }
            case COMBUSTION -> {
                float travel = (float) ((1 - Math.cos(turns * 2 * Math.PI)) / 16);
                pose.pushPose();
                pose.translate(0, -travel, 0);
                submit.accept(parts.bone("high"));
                pose.translate(0, 2 * travel, 0);
                submit.accept(parts.bone("low"));
                pose.popPose();
            }
            case MOTOR, GENERATOR -> rotate(pose, parts.bone("rotor"), Axis.XP, turns, submit);
            case SAWMILL -> {
                rotate(pose, parts.bone("rotor"), Axis.XP, turns, submit);
                // Four revolutions per cut. Short return stroke over the last fifth of the cycle.
                float t = Math.clamp(turns / 4f, 0, 1);
                float advance = Math.min(t / .8f, (1 - t) / .2f);
                pose.pushPose();
                pose.translate(0, 0, 8 * advance / 16f);
                submit.accept(parts.bone("carriage"));
                pose.popPose();
            }
            case SMELTER -> rotate(pose, parts.bone("agitator"), Axis.YP, turns, submit);
            case FURNACE -> rotate(pose, parts.bone("fan"), Axis.YP, turns, submit);
        }
    }

    /** A short dwell at bottom dead centre puts the impact at half the real cycle. */
    static float stroke(float phase) {
        float t = Math.clamp((.5f - Math.abs(phase - .5f)) / .45f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void rotate(PoseStack pose, CompiledBone bone, Axis axis, float turns, Consumer<CompiledBone> draw) {
        pose.pushPose();
        pose.translate(bone.pivotX(), bone.pivotY(), bone.pivotZ());
        pose.mulPose(axis.rotationDegrees(turns * 360f));
        pose.translate(-bone.pivotX(), -bone.pivotY(), -bone.pivotZ());
        draw.accept(bone);
        pose.popPose();
    }
}
