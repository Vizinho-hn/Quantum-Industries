package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.item.personal.QuantumArmor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Subtle translucent visor/frost wash while the camera sits inside a flooded cryogenic room. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CryoSubmersionOverlay {
    private static long lastTick = Long.MIN_VALUE / 4;
    private static boolean hot;

    private CryoSubmersionOverlay() {}

    static void mark(long gameTime, boolean warning) {
        lastTick = gameTime;
        hot = warning;
    }

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR,
                Identifier.fromNamespaceAndPath("quantumindustries", "cryo_submersion"),
                (graphics, delta) -> draw(graphics));
    }

    private static void draw(GuiGraphicsExtractor g) {
        var minecraft = Minecraft.getInstance();
        var level = minecraft.level;
        var player = minecraft.player;
        if (level == null || player == null || minecraft.screen != null) return;
        long age = level.getGameTime() - lastTick;
        if (age < -2 || age > 2) return;
        int w = g.guiWidth(), h = g.guiHeight();
        boolean suited = QuantumArmor.complete(player);
        int wash = hot ? 0x26e07838 : suited ? 0x1e38d0f0 : 0x3030a8e0;
        g.fill(0, 0, w, h, wash);
        if (suited) {
            int rim = hot ? 0x55ffaa56 : 0x4863edff;
            g.fill(0, 0, w, 3, rim);
            g.fill(0, h - 3, w, h, rim);
            g.fill(0, 3, 3, h - 3, rim);
            g.fill(w - 3, 3, w, h - 3, rim);
        } else {
            int edge = hot ? 0x60ff8040 : 0x5280eeff;
            int band = 14;
            g.fill(0, 0, w, band, edge);
            g.fill(0, h - band, w, h, edge);
            g.fill(0, band, band, h - band, edge);
            g.fill(w - band, band, w, h - band, edge);
        }
    }
}
