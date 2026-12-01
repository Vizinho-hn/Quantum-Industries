package br.com.quantumindustries.client;

import br.com.quantumindustries.item.personal.ProspectingCompassItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterRangeSelectItemModelPropertyEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public record ProspectingNeedle() implements RangeSelectItemModelProperty {
    private static final MapCodec<ProspectingNeedle> CODEC = MapCodec.unit(new ProspectingNeedle());

    @SubscribeEvent
    public static void register(RegisterRangeSelectItemModelPropertyEvent event) {
        event.register(Identifier.fromNamespaceAndPath("quantumindustries", "prospecting_needle"), CODEC);
    }

    @Override
    public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
        var reading = ProspectingCompassItem.reading(stack);
        if (reading.getIntOr("strength", 0) == 0 || owner == null) return 0;
        float relative = owner.getVisualRotationYInDegrees() / 22.5f - reading.getIntOr("bearing", 0);
        // The baked needle frames rotate counterclockwise on the dial, opposite to increasing player yaw.
        return 1 + Math.floorMod(Math.round(relative), 16);
    }

    @Override
    public MapCodec<ProspectingNeedle> type() { return CODEC; }
}
