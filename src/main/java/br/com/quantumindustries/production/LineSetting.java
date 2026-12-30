package br.com.quantumindustries.production;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** The gauge carries a setting, never a workpiece, its components or the current turn. */
public record LineSetting(int batch, boolean right, boolean corner, Item sample) {
    public static final int MAX_BATCH = 16;
    public static final LineSetting STRAIGHT_SPLIT = new LineSetting(0, true, false, Items.AIR);
    public static final LineSetting THREE = lot(3);
    private static final String KEY = "message.quantumindustries.workshop.";

    public static LineSetting lot(int count) {
        return new LineSetting(Math.clamp(count, 1, MAX_BATCH), false, false, Items.AIR);
    }

    public boolean scale() { return batch > 0; }
    public boolean filtered() { return sample != Items.AIR; }
    public boolean alternating() { return !scale() && !corner && !filtered(); }

    public boolean turns(ItemStack packet, boolean nextSide) {
        if (filtered()) return packet.is(sample);
        return corner || nextSide;
    }

    public LineSetting marked(ItemStack stack) {
        return new LineSetting(0, right, false, stack.getItem());
    }

    public LineSetting adjust(boolean reverse) {
        if (scale()) return lot(1 + Math.floorMod(batch - 1 + (reverse ? -1 : 1), MAX_BATCH));
        if (!reverse) return new LineSetting(0, !right, corner, sample);
        // Taking the sample off returns to split mode. A second click locks the elbow.
        return new LineSetting(0, right, alternating(), Items.AIR);
    }

    public Component description() {
        if (scale()) return Component.translatable(KEY + "batch", batch);
        Component side = Component.translatable(KEY + (right ? "right" : "left"));
        if (filtered()) return Component.translatable(KEY + "filter", sample.getDefaultInstance().getHoverName(), side);
        return Component.translatable(KEY + (corner ? "corner" : "alternate"), side);
    }

    public CompoundTag save() {
        var data = new CompoundTag();
        data.putInt("batch", batch);
        if (!scale()) {
            data.putBoolean("right", right);
            data.putBoolean("corner", corner);
            if (filtered()) data.putString("mark", BuiltInRegistries.ITEM.getKey(sample).toString());
        }
        return data;
    }

    public static LineSetting read(CompoundTag data) {
        int count = data.getIntOr("batch", -1);
        if (count < 0 || count > MAX_BATCH) return null;
        if (count > 0) return lot(count);
        Item sample = Items.AIR;
        if (data.contains("mark")) {
            var key = Identifier.tryParse(data.getStringOr("mark", ""));
            if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) return null;
            sample = BuiltInRegistries.ITEM.getValue(key);
            if (sample == Items.AIR) return null;
        }
        return new LineSetting(0, data.getBooleanOr("right", true),
                sample == Items.AIR && data.getBooleanOr("corner", false), sample);
    }
}
