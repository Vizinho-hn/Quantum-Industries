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
    CALIBRATION_CHAMBER("calibration_chamber"),
    CABINET_CONSOLE("cabinet_console"),
    DISPATCH_YARD("dispatch_yard"),
    CORE_REACTOR("core_reactor"),
    CRYSTAL_REACTOR("crystal_reactor"),
    GEOTHERMAL_PLANT("geothermal_plant"),
    SORPTION_COLUMN("sorption_column"),
    SYNCHROTRON("synchrotron"),
    POSITRON_TRAP("positron_trap"),
    FISSION_PLANT("fission_plant"),
    TURBINE_STAGE("turbine_stage"),
    MATRIOSHKA_BRAIN("matrioshka_brain"),
    RECONSTRUCTION_CHAMBER("reconstruction_chamber"),
    PRECISION_LINE("precision_line"),
    BONDING_HEAD("bonding_head"),
    ISOTOPE_CASCADE("isotope_cascade"),
    FUSION_PLANT("fusion_plant"),
    RETURN_STATION("return_station"),
    RETURN_ANTENNA("return_antenna"),
    ORIGIN_BEACON("origin_beacon"),
    RESONANCE_PYLON("resonance_pylon"),
    INDUCTION_CRUCIBLE("induction_crucible"),
    CIRCUIT_ENGRAVER("circuit_engraver"),
    QUANTUM_COMPUTER("quantum_computer"),
    MATERIAL_ANALYZER("material_analyzer"),
    MATTER_DECOMPOSER("matter_decomposer"),
    ATOMIC_BANK("atomic_bank"),
    MATTER_ASSEMBLER("matter_assembler"),
    PRECISION_LATHE("precision_lathe"),
    ATMOSPHERIC_COLLECTOR("atmospheric_collector"),
    AIR_COMPRESSOR("air_compressor"),
    HEAT_EXCHANGER("heat_exchanger"),
    CRYO_HEAT_EXCHANGER("cryo_heat_exchanger"),
    CRYOGENIC_COLUMN("cryogenic_column"),
    ELECTROLYTIC_CELL("electrolytic_cell"),
    STONE_MILL("stone_mill"),
    SCREW_PRESS("screw_press"),
    EJECTOR("bellows_ejector"),
    CONVEYOR("conveyor_drum"),
    RELAY("load_relay"),
    PIEZO("piezo_switch"),
    ACCUMULATOR("lead_acid_accumulator"),
    PUMP("peristaltic_pump"),
    LONG_PUMP("peristaltic_pump_long"),
    SUBMERSIBLE_PUMP("submersible_pump"),
    VAT("biomass_vat"),
    BIOFUEL("biofuel_generator"),
    COMBUSTION("combustion_generator"),
    THERMAL("thermal_generator"),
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
        if (state.is(ModBlocks.CALIBRATION_CHAMBER.get())) return CALIBRATION_CHAMBER;
        if (state.is(ModBlocks.CABINET_CONSOLE.get())) return CABINET_CONSOLE;
        if (state.is(ModBlocks.DISPATCH_YARD.get())) return DISPATCH_YARD;
        if (state.is(ModBlocks.CORE_REACTOR.get())) return CORE_REACTOR;
        if (state.is(ModBlocks.CRYSTAL_REACTOR.get())) return CRYSTAL_REACTOR;
        if (state.is(ModBlocks.GEOTHERMAL_PLANT.get())) return GEOTHERMAL_PLANT;
        if (state.is(ModBlocks.SORPTION_COLUMN.get())) return SORPTION_COLUMN;
        if (state.is(ModBlocks.SYNCHROTRON.get())) return SYNCHROTRON;
        if (state.is(ModBlocks.POSITRON_TRAP.get())) return POSITRON_TRAP;
        if (state.is(ModBlocks.FISSION_PLANT.get())) return FISSION_PLANT;
        if (state.is(ModBlocks.TURBINE_STAGE.get())) return TURBINE_STAGE;
        if (state.is(ModBlocks.MATRIOSHKA_BRAIN.get())) return MATRIOSHKA_BRAIN;
        if (state.is(ModBlocks.RECONSTRUCTION_CHAMBER.get())) return RECONSTRUCTION_CHAMBER;
        if (state.is(ModBlocks.PRECISION_LINE.get())) return PRECISION_LINE;
        if (state.is(ModBlocks.BONDING_HEAD.get())) return BONDING_HEAD;
        if (state.is(ModBlocks.ISOTOPE_CASCADE.get())) return ISOTOPE_CASCADE;
        if (state.is(ModBlocks.FUSION_PLANT.get())) return FUSION_PLANT;
        if (state.is(ModBlocks.RETURN_STATION.get())) return RETURN_STATION;
        if (state.is(ModBlocks.RETURN_ANTENNA.get())) return RETURN_ANTENNA;
        if (state.is(ModBlocks.ORIGIN_BEACON.get())) return ORIGIN_BEACON;
        if (state.is(ModBlocks.RESONANCE_PYLON.get())) return RESONANCE_PYLON;
        if (state.is(ModBlocks.INDUCTION_CRUCIBLE.get())) return INDUCTION_CRUCIBLE;
        if (state.is(ModBlocks.CIRCUIT_ENGRAVER.get())) return CIRCUIT_ENGRAVER;
        if (state.is(ModBlocks.QUANTUM_COMPUTER.get())) return QUANTUM_COMPUTER;
        if (state.is(ModBlocks.MATERIAL_ANALYZER.get())) return MATERIAL_ANALYZER;
        if (state.is(ModBlocks.MATTER_DECOMPOSER.get())) return MATTER_DECOMPOSER;
        if (state.is(ModBlocks.ATOMIC_BANK.get())) return ATOMIC_BANK;
        if (state.is(ModBlocks.MATTER_ASSEMBLER.get())) return MATTER_ASSEMBLER;
        if (state.is(ModBlocks.PRECISION_LATHE.get())) return PRECISION_LATHE;
        if (state.is(ModBlocks.ATMOSPHERIC_COLLECTOR.get())) return ATMOSPHERIC_COLLECTOR;
        if (state.is(ModBlocks.AIR_COMPRESSOR.get())) return AIR_COMPRESSOR;
        if (state.is(ModBlocks.HEAT_EXCHANGER.get())) return HEAT_EXCHANGER;
        if (state.is(ModBlocks.CRYO_HEAT_EXCHANGER.get())) return CRYO_HEAT_EXCHANGER;
        if (state.is(ModBlocks.CRYOGENIC_COLUMN.get())) return CRYOGENIC_COLUMN;
        if (state.is(ModBlocks.ELECTROLYTIC_CELL.get())) return ELECTROLYTIC_CELL;
        if (state.is(ModBlocks.STONE_MILL.get())) return STONE_MILL;
        if (state.is(ModBlocks.SCREW_PRESS.get())) return SCREW_PRESS;
        if (state.is(ModBlocks.BELLOWS_EJECTOR.get())) return EJECTOR;
        if (state.is(ModBlocks.MECHANICAL_CONVEYOR.get())) return CONVEYOR;
        if (state.is(ModBlocks.LOAD_RELAY.get())) return RELAY;
        if (state.is(ModBlocks.PIEZO_SWITCH.get())) return PIEZO;
        if (state.is(ModBlocks.LEAD_ACID_ACCUMULATOR.get())) return ACCUMULATOR;
        if (state.is(ModBlocks.PERISTALTIC_PUMP.get()))
            return state.getValue(br.com.quantumindustries.block.PeristalticPumpBlock.FORMED) ? LONG_PUMP : PUMP;
        if (state.is(ModBlocks.SUBMERSIBLE_PUMP.get())) return SUBMERSIBLE_PUMP;
        if (state.is(ModBlocks.BIOMASS_VAT.get())) return VAT;
        if (state.is(ModBlocks.BIOFUEL_GENERATOR.get())) return BIOFUEL;
        if (state.is(ModBlocks.ELECTROMECHANICAL_PRESS.get())) return PRESS;
        if (state.is(ModBlocks.WIRE_DRAWING_BENCH.get())) return DRAWBENCH;
        if (state.is(ModBlocks.ELECTRIC_ALLOY_SMELTER.get())) return SMELTER;
        if (state.is(ModBlocks.ELECTRIC_SAWMILL.get())) return SAWMILL;
        if (state.is(ModBlocks.COMBUSTION_GENERATOR.get())) return COMBUSTION;
        if (state.is(ModBlocks.THERMAL_GENERATOR.get())) return THERMAL;
        if (state.is(ModBlocks.ELECTRIC_MOTOR.get())) return MOTOR;
        if (state.is(ModBlocks.ELECTROMAGNETIC_GENERATOR.get())) return GENERATOR;
        if (state.is(ModBlocks.ELECTRIC_FURNACE.get())) return FURNACE;
        return null;
    }

    public void submit(PoseStack pose, float turns, SubmitNodeCollector collector, int light) {
        submit(pose, turns, 0, collector, light);
    }

    public void submit(PoseStack pose, float turns, float progress, SubmitNodeCollector collector, int light) {
        draw(pose, turns, progress, bone -> {
            boolean glowing = this == RETURN_ANTENNA && progress > 0
                    || this == ORIGIN_BEACON && progress > 0 && "zenith".equals(bone.name())
                    || this == INDUCTION_CRUCIBLE && ("metal_pool".equals(bone.name()) || bone.name().startsWith("fill_"))
                    || this == THERMAL || this == ACCUMULATOR || this == COMBUSTION && "lava".equals(bone.name())
                    || this == CIRCUIT_ENGRAVER && "shine".equals(bone.name())
                    || this == QUANTUM_COMPUTER && "indicator".equals(bone.name());
            int brightness = glowing ? 0x00F000F0 : light;
            collector.submitCustomGeometry(pose, RenderTypes.entityCutout(texture),
                    (pass, consumer) -> QksCompiledModel.submitBone(bone, pass, consumer, brightness));
        });
    }

    public void draw(PoseStack pose, float turns, float progress, Consumer<CompiledBone> submit) {
        var parts = QksModelCache.get(model);
        switch (this) {
            case CALIBRATION_CHAMBER -> rotate(pose, parts.bone("turret"), Axis.YP, turns, submit);
            case CABINET_CONSOLE -> rotate(pose, parts.bone("drive"), Axis.ZP, turns, submit);
            case DISPATCH_YARD -> rotate(pose, parts.bone("drive"), Axis.YP, turns, submit);
            case CORE_REACTOR -> rotate(pose, parts.bone("regulator"), Axis.ZP, turns, submit);
            case CRYSTAL_REACTOR -> rotate(pose, parts.bone("prism"), Axis.YP, turns, submit);
            case GEOTHERMAL_PLANT -> rotate(pose, parts.bone("wheel"), Axis.ZP, turns, submit);
            case SORPTION_COLUMN -> rotate(pose, parts.bone("valve"), Axis.ZP, turns, submit);
            case SYNCHROTRON -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case POSITRON_TRAP -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case FISSION_PLANT -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case TURBINE_STAGE -> rotate(pose, parts.bone("wheel"), Axis.ZP, turns, submit);
            case MATRIOSHKA_BRAIN -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case RECONSTRUCTION_CHAMBER -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case PRECISION_LINE -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case BONDING_HEAD -> {
                float travel = 20 * progress;
                slide(pose, parts.bone("die"), -travel, submit);
                var rod = parts.bone("guide_rod");
                pose.pushPose();
                pose.translate(0, rod.pivotY(), 0);
                pose.scale(1, 1 + travel / 2, 1);
                pose.translate(0, -rod.pivotY(), 0);
                submit.accept(rod);
                pose.popPose();
            }
            case ISOTOPE_CASCADE -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case FUSION_PLANT -> rotate(pose, parts.bone("dial"), Axis.ZP, turns, submit);
            case RETURN_STATION -> {
                rotate(pose, parts.bone("takeup"), Axis.ZP, turns, submit);
                rotate(pose, parts.bone("supply"), Axis.ZP, turns, submit);
            }
            case RETURN_ANTENNA -> rotate(pose, parts.bone("polarizer"), Axis.ZP, turns / 2, submit);
            case ORIGIN_BEACON -> {
                rotate(pose, parts.bone("azimuth"), Axis.YP, turns, submit);
                rotate(pose, parts.bone("planetary"), Axis.YP, -2 * turns, submit);
                submit.accept(parts.bone("zenith"));
            }
            case RESONANCE_PYLON -> rotate(pose, parts.bone("collar"), Axis.YP, turns, submit);
            case QUANTUM_COMPUTER -> {
                rotate(pose, parts.bone("supply"), Axis.ZP, turns * .5f, submit);
                rotate(pose, parts.bone("takeup"), Axis.ZP, turns * .75f, submit);
                if (progress > 0) slide(pose, parts.bone("indicator"), 5.5f * (turns % 1), submit);
            }
            case INDUCTION_CRUCIBLE -> {
                rotate(pose, parts.bone("rotor"), Axis.YP, turns * .5f, submit);
                if (progress > 0) {
                    float level = Math.min(1, 4 * Math.min(progress, 1 - progress));
                    slide(pose, parts.bone("metal_pool"), 2.5f * level, submit);
                    if (level >= .1f) submit.accept(parts.bone("fill_0"));
                    if (level >= .5f) submit.accept(parts.bone("fill_1"));
                    if (level >= .9f) submit.accept(parts.bone("fill_2"));
                }
            }
            case CIRCUIT_ENGRAVER -> {
                // The bridge carries the head. The lens sweeps across four tracks and returns home.
                float z = 5 * Math.min(progress / .91f, (1 - progress) / .09f);
                float x = 2.5f * (1 - (float) Math.cos(Math.TAU * 4 * Math.min(1, progress / .91f)));
                pose.pushPose();
                pose.translate(0, 0, z / 16);
                submit.accept(parts.bone("carriage"));
                pose.translate(x / 16, 0, 0);
                submit.accept(parts.bone("tip"));
                if (progress > 0 && progress < .91f) submit.accept(parts.bone("shine"));
                pose.popPose();
            }
            case MATERIAL_ANALYZER -> {
                // Each quarter-turn has a short exposure dwell at the detent.
                float step = progress * 8;
                float sweep = Math.clamp((step % 1 - .45f) / .55f, 0f, 1f);
                rotate(pose, parts.bone("turret"), Axis.YP,
                        ((int) step + sweep * sweep * (3 - 2 * sweep)) / 4f, submit);
            }
            case ATOMIC_BANK -> rotate(pose, parts.bone("vault"), Axis.YP, turns * .25f, submit);
            case MATTER_DECOMPOSER -> {
                rotate(pose, parts.bone("mill_a"), Axis.XP, turns * .75f, submit);
                rotate(pose, parts.bone("mill_b"), Axis.XP, turns * -.75f, submit);
            }
            case MATTER_ASSEMBLER -> {
                float close = (float) Math.pow(Math.sin(progress * Math.PI), 2);
                for (int side = 1; side >= -1; side -= 2) {
                    pose.pushPose();
                    pose.translate(side * 1.5f * close / 16, 0, 0);
                    submit.accept(parts.bone(side > 0 ? "needle_l" : "needle_r"));
                    pose.popPose();
                }
                slide(pose, parts.bone("clamp"), -.5f * close, submit);
            }
            case PRECISION_LATHE -> {
                rotate(pose, parts.bone("chuck"), Axis.XP, turns * 1.5f, submit);
                pose.pushPose();
                pose.translate(3 * (1 - Math.abs(2 * progress - 1)) / 16, 0, 0);
                submit.accept(parts.bone("toolslide"));
                pose.popPose();
            }
            case ATMOSPHERIC_COLLECTOR -> rotate(pose, parts.bone("impeller"), Axis.YP, turns, submit);
            case HEAT_EXCHANGER, CRYO_HEAT_EXCHANGER -> rotate(pose, parts.bone("fan"), Axis.ZP, turns * 2, submit);
            case AIR_COMPRESSOR -> {
                rotate(pose, parts.bone("crank"), Axis.ZP, turns, submit);
                float travel = .75f * (1 - (float) Math.cos(turns * Math.TAU));
                piston(pose, parts.bone("rod_0"), parts.bone("piston_0"), travel, submit);
                piston(pose, parts.bone("rod_1"), parts.bone("piston_1"), 1.5f - travel, submit);
            }
            case CRYOGENIC_COLUMN -> slide(pose, parts.bone("float"), progress * 8, submit);
            case ELECTROLYTIC_CELL -> {
                if (progress > 0) submit.accept(parts.bone("electrolyte"));
                float immersion = Math.min(1, 5 * Math.min(progress, 1 - progress));
                slide(pose, parts.bone("electrodes"), -2 * immersion, submit);
            }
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
                // Both bellows close on the glass barrel. The leather is three units tall at rest.
                float travel = 2 * Math.clamp(turns, 0f, 1f);
                slide(pose, parts.bone("plate_top"), -travel, submit);
                slide(pose, parts.bone("plate_low"), travel, submit);
                rise(pose, parts.bone("folds_top"), 11.5f, 1 - travel / 3, submit);
                rise(pose, parts.bone("folds_low"), 4.5f, 1 - travel / 3, submit);
            }
            // The top of the drum follows the belt, towards the front of the block.
            case CONVEYOR -> rotate(pose, parts.bone("drum"), Axis.XP, -turns, submit);
            case PRESS -> slide(pose, parts.bone("ram"), -PRESS_STROKE * stroke(turns), submit);
            case RELAY -> rotate(pose, parts.bone("bridge"), Axis.XP, turns * RELAY_LIFT / 360, submit);
            case PIEZO -> slide(pose, parts.bone("tread"), -.5f * turns, submit);
            case DRAWBENCH -> {
                for (var part : new String[]{"feed", "feed_coil", "takeup", "takeup_coil"})
                    rotate(pose, parts.bone(part), Axis.ZP, turns, submit);
                submit.accept(parts.bone("wire"));
            }
            case COMBUSTION -> {
                rotate(pose, parts.bone("pulley"), Axis.ZP, turns, submit);
                if (progress > 0) rise(pose, parts.bone("lava"), 10, progress, submit);
            }
            // The progress is the height of the flames. Without fire only the coal is left.
            case THERMAL -> { if (progress > 0) rise(pose, parts.bone("fire"), 2.5f, progress, submit); }
            case MOTOR, GENERATOR -> rotate(pose, parts.bone("rotor"), Axis.XP, turns, submit);
            // Eight strokes per cut. The frame is drawn at the lowest point.
            case SAWMILL -> slide(pose, parts.bone("sash"), SASH_STROKE / 2 * (float) (1 - Math.cos(turns * 4 * Math.PI)), submit);
            // The turns are the charge, shown as the height of the light.
            case ACCUMULATOR -> { if (turns > 0) rise(pose, parts.bone("level"), 3.5f, Math.min(turns, 1), submit); }
            case PUMP, LONG_PUMP -> rotate(pose, parts.bone("fan"), Axis.ZP, turns, submit);
            case SUBMERSIBLE_PUMP -> rotate(pose, parts.bone("impeller"), Axis.YP, turns, submit);
            case BIOFUEL -> rotate(pose, parts.bone("impeller"), Axis.ZP, turns, submit);
            case VAT, SMELTER -> rotate(pose, parts.bone("agitator"), Axis.YP, turns, submit);
            case FURNACE -> rotate(pose, parts.bone("fan"), Axis.YP, turns, submit);
        }
    }

    /** A short dwell at bottom dead centre puts the impact at half the real cycle. */
    /** Way of the ram, in sixteenths of a block. It stops one sheet above the anvil. */
    static final float PRESS_STROKE = 2.5f;
    /** Way of the blades of the sawmill, in the same unit. */
    static final float SASH_STROKE = 1.5f;

    static float stroke(float phase) {
        float t = Math.clamp((.5f - Math.abs(phase - .5f)) / .45f, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void piston(PoseStack pose, CompiledBone rod, CompiledBone piston,
            float travel, Consumer<CompiledBone> submit) {
        slide(pose, piston, travel, submit);
        pose.pushPose();
        pose.translate(0, rod.pivotY(), 0);
        pose.scale(1, 1 + travel, 1);
        pose.translate(0, -rod.pivotY(), 0);
        submit.accept(rod);
        pose.popPose();
    }

    static float screwTravel(float phase) {
        return (float) (1.5 * (1 - Math.cos(phase * Math.TAU)));
    }

    /** Stretches a part upwards from its floor, given in sixteenths of a block. */
    static void rise(PoseStack pose, CompiledBone bone, float floor, float height, Consumer<CompiledBone> draw) {
        pose.pushPose();
        pose.translate(0, floor / 16 * (1 - height), 0);
        pose.scale(1, height, 1);
        draw.accept(bone);
        pose.popPose();
    }

    /** Degrees between the contacts of the relay when the spring lifts the arm. */
    private static final float RELAY_LIFT = 11;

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
