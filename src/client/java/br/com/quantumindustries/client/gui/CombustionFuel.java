package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.energy.CombustionGeneratorModel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Examples in the built-in fuel guide and JEI use the same server fuel rules. */
public enum CombustionFuel {
    COAL("coal", Items.COAL),
    BLOCK("coal_block", Items.COAL_BLOCK),
    BLAZE_ROD("blaze_rod", Items.BLAZE_ROD),
    KELP("kelp", Items.DRIED_KELP_BLOCK),
    WOOD("wood", Items.OAK_LOG),
    SLABS("slabs", Items.OAK_SLAB),
    KINDLING("kindling", Items.STICK),
    LAVA("lava", Items.LAVA_BUCKET);

    public final String key;
    private final Item example;

    CombustionFuel(String key, Item example) {
        this.key = key;
        this.example = example;
    }

    public Component title() { return Component.translatable("jei.quantumindustries.combustion.profile." + key); }
    public ItemStack icon() { return example.getDefaultInstance(); }

    public int ticks() {
        return this == LAVA ? CombustionGeneratorModel.LAVA_BUCKET_MB * CombustionGeneratorModel.LAVA_TICKS_PER_MB
                : CombustionGeneratorModel.solidBurnTicks(icon());
    }

    public int rate() {
        return this == LAVA ? CombustionGeneratorModel.LAVA_FE_PER_TICK : CombustionGeneratorModel.SOLID_FE_PER_TICK;
    }
}
