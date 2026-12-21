package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Stamped calibration witness produced after a mineral cartridge completes all four ring quadrants.
 */
public final class PulseWitnessItem extends Item {
    public record Stamp(int efficiencyPct, int freqMHz, int fe, int n2, int[] marks, long tick) {}

    public PulseWitnessItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack stamp(int efficiencyPct, int freqMHz, int fe, int n2, int[] marks, long gameTime) {
        var result = new ItemStack(ModItems.PULSE_WITNESS.get());
        CompoundTag data = new CompoundTag();
        data.putInt("efficiency", Math.clamp(efficiencyPct, 50, 100));
        data.putInt("freq", Math.clamp(freqMHz, AcceleratorPhysics.MIN_FREQ, AcceleratorPhysics.MAX_FREQ));
        data.putInt("fe", Math.max(0, fe));
        data.putInt("n2", Math.max(0, n2));
        data.putLong("tick", Math.max(0L, gameTime));
        int[] copy = new int[4];
        if (marks != null) System.arraycopy(marks, 0, copy, 0, Math.min(4, marks.length));
        data.putIntArray("marks", copy);
        CompoundTag root = new CompoundTag();
        root.put("pulse_witness_v1", data);
        CustomData.set(DataComponents.CUSTOM_DATA, result, root);
        return result;
    }

    public static Stamp read(ItemStack stack) {
        if (!stack.is(ModItems.PULSE_WITNESS.get()) || stack.getCount() != 1) return null;
        var root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var data = root.getCompound("pulse_witness_v1").orElse(null);
        if (data == null) return null;
        int eff = data.getIntOr("efficiency", -1);
        int freq = data.getIntOr("freq", -1);
        int fe = data.getIntOr("fe", -1);
        int n2 = data.getIntOr("n2", -1);
        long tick = data.getLongOr("tick", -1L);
        int[] marks = data.getIntArray("marks").orElse(new int[0]);
        if (eff < 50 || eff > 100 || freq < AcceleratorPhysics.MIN_FREQ || freq > AcceleratorPhysics.MAX_FREQ
                || fe < 0 || n2 < 0 || tick < 0 || marks.length != 4) {
            return null;
        }
        return new Stamp(eff, freq, fe, n2, marks, tick);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        var stamp = read(stack);
        if (stamp == null) {
            tooltip.accept(Component.translatable("tooltip.quantumindustries.pulse_witness.uncalibrated"));
            return;
        }
        tooltip.accept(Component.translatable("tooltip.quantumindustries.pulse_witness.marks",
                stamp.marks[0], stamp.marks[1], stamp.marks[2], stamp.marks[3]));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.pulse_witness.tuning",
                stamp.efficiencyPct, stamp.freqMHz));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.pulse_witness.cost",
                stamp.fe, stamp.n2));
    }
}
