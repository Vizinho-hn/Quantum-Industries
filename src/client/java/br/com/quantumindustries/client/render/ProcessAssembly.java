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
    STONE_MILL("stone_mill"),
    SCREW_PRESS("screw_press"),
    EJECTOR("bellows_ejector"),
    RELAY("load_relay"),
    PIEZO("piezo_switch"),
    ACCUMULATOR("lead_acid_accumulator"),
    PUMP("peristaltic_pump"),
    VAT("biomass_vat"),
    BIOFUEL("biofuel_generator"),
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
        if (state.is(ModBlocks.STONE_MILL.get())) return STONE_MILL;
        if (state.is(ModBlocks.SCREW_PRESS.get())) return SCREW_PRESS;
        if (state.is(ModBlocks.BELLOWS_EJECTOR.get())) return EJECTOR;
        if (state.is(ModBlocks.LOAD_RELAY.get())) return RELAY;
        if (state.is(ModBlocks.PIEZO_SWITCH.get())) return PIEZO;
        if (state.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get())) return ACCUMULATOR;
        if (state.is(ModBlocks.PERISTALTIC_PUMP.get())) return PUMP;
        if (state.is(ModBlocks.BIOMASS_VAT.get())) return VAT;
        if (state.is(ModBlocks.BIOFUEL_GENERATOR.get())) return BIOFUEL;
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
            case STONE_MILL -> rotate(pose, parts.bone("runner"), Axis.YP, turns, submit);
            case SCREW_PRESS -> {
                float travel = screwTravel(turns);
                rotate(pose, parts.bone("tommy_bar"), Axis.YP, travel / 3, submit);
                slide(pose, parts.bone("follower"), -travel, submit);
                var spindle = parts.bone("spindle");
                pose.pushPose();
                pose.translate(0, spindle.pivotY(), 0);
                pose.scale(1, 1 + travel / 2, 1);
                pose.translate(0, -spindle.pivotY(), 0);
                submit.accept(spindle);
                pose.popPose();
            }
            case EJECTOR -> {
                // Compress the leather against the fixed nozzle. The rear sleeve extends by the
                // same distance, keeping both ends in contact throughout the four-unit stroke.
                float travel = 4 * Math.clamp(turns, 0f, 1f);
                stretchZ(pose, parts.bone("folds"), 1 - travel / 8, submit);
                pose.pushPose();
                pose.translate(0, 0, -travel / 16);
                submit.accept(parts.bone("piston"));
                pose.popPose();
                stretchZ(pose, parts.bone("ramrod"), 1 + travel / 1.5f, submit);
            }
            case PRESS -> slide(pose, parts.bone("ram"), -4 * stroke(turns), submit);
            case RELAY -> slide(pose, parts.bone("bridge"), 2 * turns, submit);
            case PIEZO -> slide(pose, parts.bone("tread"), -.5f * turns, submit);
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
            // The needle starts at -65 degrees in the project. Its travel spans 130 degrees.
            case ACCUMULATOR -> rotate(pose, parts.bone("needle"), Axis.ZP,
                    Math.clamp(turns, 0f, 1f) * (130f / 360f), submit);
            case PUMP -> rotate(pose, parts.bone("rollers"), Axis.XP, turns, submit);
            case BIOFUEL -> rotate(pose, parts.bone("impeller"), Axis.ZP, turns, submit);
            case VAT, SMELTER -> rotate(pose, parts.bone("agitator"), Axis.YP, turns, submit);
            case FURNACE -> rotate(pose, parts.bone("fan"), Axis.YP, turns, submit);
        }
    }

    /** A short dwell at bottom dead centre puts the impact at half the real cycle. */
    static float stroke(float phase) {
        float t = Math.clamp((.5f - Math.abs(phase - .5f)) / .45f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    static float screwTravel(float phase) {
        return (float) (1.5 * (1 - Math.cos(phase * Math.TAU)));
    }

    private static void stretchZ(PoseStack pose, CompiledBone bone, float scale, Consumer<CompiledBone> draw) {
        pose.pushPose();
        pose.translate(0, 0, bone.pivotZ());
        pose.scale(1, 1, scale);
        pose.translate(0, 0, -bone.pivotZ());
        draw.accept(bone);
        pose.popPose();
    }

    private static void slide(PoseStack pose, CompiledBone bone, float units, Consumer<CompiledBone> draw) {
        pose.pushPose();
        pose.translate(0, units / 16, 0);
        draw.accept(bone);
        pose.popPose();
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
