package br.com.quantumindustries.client.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.client.gui.WorkshopTheme;
import br.com.quantumindustries.facility.ImmersionChamber;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

/** Client-side buoyancy, cold mist particles and visor overlay inside the flooded quantum chamber. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class ImmersionClient {
    private static final int TINT = 0x264AD8F5;
    private static final int FROST = 0x44C8F6FF;

    private ImmersionClient() {}

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        var player = game.player;
        var level = game.level;
        if (player == null || level == null || game.isPaused()) return;
        if (ImmersionChamber.soaked(player) && !player.getAbilities().flying && !player.isSpectator()) {
            var keys = player.input.keyPresses;
            Vec3 v = player.getDeltaMovement();
            double vy;
            if (keys.jump() && !keys.shift()) vy = Math.min(0.11, v.y + 0.035);
            else if (keys.shift() && !keys.jump()) vy = Math.max(-0.11, v.y - 0.035);
            else vy = v.y * 0.78 - 0.004;
            player.setDeltaMovement(v.x * 0.92, vy, v.z * 0.92);
            player.resetFallDistance();
        }
        if (player.tickCount % 4 == 0) {
            var room = ImmersionChamber.around(player);
            if (room != null && room.flooded()) {
                var box = room.interior();
                var rng = level.getRandom();
                for (int i = 0; i < 2; i++) {
                    double px = box.minX + 0.2 + rng.nextDouble() * (box.maxX - box.minX - 0.4);
                    double py = box.minY + 0.2 + rng.nextDouble() * (box.maxY - box.minY - 0.4);
                    double pz = box.minZ + 0.2 + rng.nextDouble() * (box.maxZ - box.minZ - 0.4);
                    var particle = i == 0 ? ParticleTypes.SNOWFLAKE : ParticleTypes.CLOUD;
                    level.addParticle(particle, px, py, pz, 0.0, 0.015, 0.0);
                }
            }
        }
    }

    @SubscribeEvent public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "immersion_overlay"),
                (graphics, delta) -> draw(graphics, Minecraft.getInstance()));
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft game) {
        var player = game.player;
        if (player == null || game.level == null || !ImmersionChamber.soaked(player)) return;
        int w = g.guiWidth(), h = g.guiHeight();
        if (game.options.getCameraType().isFirstPerson()) {
            g.fill(0, 0, w, h, TINT);
            int edge = Math.max(4, Math.min(w, h) / 48);
            g.fill(0, 0, w, edge, FROST);
            g.fill(0, h - edge, w, h, FROST);
            g.fill(0, edge, edge, h - edge, FROST);
            g.fill(w - edge, edge, w, h - edge, FROST);
        }
        if (game.options.hideGui || game.screen != null) return;
        if (!IndustrialSuitArmor.complete(player, IndustrialSuitArmor.Kind.CRYO)) return;
        int air = IndustrialSuitArmor.charge(player.getItemBySlot(EquipmentSlot.CHEST));
        int seconds = Math.max(0, air / 20);
        int maxSeconds = IndustrialSuitArmor.CRYO_MAX_AIR / 20;
        String text = "O2 " + seconds + " s";
        int color = seconds <= 15 ? 0xFFFF8569 : 0xFF70F1FF;
        int tw = game.font.width(text);
        int boxW = tw + 18;
        int x = (w - boxW) / 2;
        int y = h - 54;
        WorkshopTheme.plate(g, x, y, boxW, 14);
        WorkshopTheme.lamp(g, x + 4, y + 4, color);
        g.text(game.font, text, x + 14, y + 3, color, false);
        WorkshopTheme.meter(g, x + 3, y + 11, boxW - 6, 2, seconds, maxSeconds, color);
    }
}
