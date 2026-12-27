package br.com.quantumindustries.client.render;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.ThermoelectricGeneratorBlockEntity;
import br.com.quantumindustries.client.kinetic.QksCompiledModel.CompiledBone;
import br.com.quantumindustries.client.kinetic.QksModelCache;
import br.com.quantumindustries.energy.ThermalModules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Consumer;

/** The four slots are viewed from the machine's front, in the same order as the menu. */
public final class ThermalModuleRenderer {
    private static final int COPPER = 1, ALUMINUM = 2, STOPPED = 3, SPINNING = 4;
    private ThermalModuleRenderer() {}

    /** Four bits per slot. The server spends one FE per active fan in slot order. */
    static int capture(ThermoelectricGeneratorBlockEntity machine) {
        int rack = 0, paid = machine.fanCost();
        for (int slot = 0; slot < 4; slot++) {
            var stack = machine.modules().getItem(slot);
            int type;
            if (ThermalModules.fan(stack)) type = paid-- > 0 ? SPINNING : STOPPED;
            else if (stack.is(ModItems.COPPER_HEATSINK.get())) type = COPPER;
            else if (stack.is(ModItems.ALUMINUM_HEATSINK.get())) type = ALUMINUM;
            else continue;
            rack |= type << (slot * 4);
        }
        return rack;
    }

    public static void submit(PoseStack pose, MachinePose motion, Consumer<CompiledBone> draw) {
        var model = QksModelCache.get("thermoelectric_generator");
        for (int slot = 0; slot < 4; slot++) {
            int type = (motion.modules() >>> (slot * 4)) & 15;
            if (type == 0) continue;
            var part = model.bone(type == COPPER ? "copper" : type == ALUMINUM ? "aluminum" : "cooler");
            pose.pushPose();
            pose.translate((slot & 1) == 0 ? .75 : .25, part.pivotY(), slot < 2 ? .75 : .25);
            if (type == SPINNING) pose.mulPose(Axis.YP.rotationDegrees(motion.degrees()));
            pose.translate(-part.pivotX(), -part.pivotY(), -part.pivotZ());
            draw.accept(part);
            pose.popPose();
        }
    }
}
