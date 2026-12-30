package br.com.quantumindustries.client;

import br.com.quantumindustries.item.personal.PersonalEquipmentAction;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PersonalEquipmentKeys {
    private static final KeyMapping BACKPACK = new KeyMapping(
            "key.quantumindustries.backpack", GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.INVENTORY);
    public static final KeyMapping PHASE = new KeyMapping(
            "key.quantumindustries.phase", GLFW.GLFW_KEY_V, KeyMapping.Category.GAMEPLAY);
    public static final KeyMapping SWARM = new KeyMapping(
            "key.quantumindustries.swarm", GLFW.GLFW_KEY_N, KeyMapping.Category.GAMEPLAY);
    public static final KeyMapping TERMINAL = new KeyMapping(
            "key.quantumindustries.terminal", GLFW.GLFW_KEY_B, KeyMapping.Category.GAMEPLAY);
    public static final KeyMapping CAMOUFLAGE = new KeyMapping(
            "key.quantumindustries.camouflage", GLFW.GLFW_KEY_H, KeyMapping.Category.GAMEPLAY);
    private static final KeyMapping LAMP = new KeyMapping(
            "key.quantumindustries.mining_lamp", GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.GAMEPLAY);

    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
        event.register(BACKPACK);
        event.register(LAMP);
        event.register(PHASE);
        event.register(SWARM);
        event.register(TERMINAL);
        event.register(CAMOUFLAGE);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.screen != null) {
            while (SWARM.consumeClick()) { /* discard input typed in menus */ }
            while (CAMOUFLAGE.consumeClick()) { /* discard input typed in menus */ }
            while (TERMINAL.consumeClick()) { /* discard input typed in menus */ }
            while (PHASE.consumeClick()) { /* never queue a jump from a text field */ }
            return;
        }
        if (SWARM.consumeClick()) ClientPacketDistributor.sendToServer(
                new br.com.quantumindustries.item.personal.SwarmAction(game.options.keyShift.isDown()));
        if (CAMOUFLAGE.consumeClick()) ClientPacketDistributor.sendToServer(
                new br.com.quantumindustries.item.personal.CamouflageAction());
        if (TERMINAL.consumeClick()) ClientPacketDistributor.sendToServer(
                new br.com.quantumindustries.item.personal.TerminalAction(game.options.keyShift.isDown()));
        if (PHASE.consumeClick()) ClientPacketDistributor.sendToServer(
                new br.com.quantumindustries.item.personal.PhaseAction(game.options.keyShift.isDown()));
        if (BACKPACK.consumeClick()) ClientPacketDistributor.sendToServer(new PersonalEquipmentAction(true));
        if (LAMP.consumeClick()) ClientPacketDistributor.sendToServer(new PersonalEquipmentAction(false));
        if (game.player.tickCount % 8 == 0) preview(game);
    }

    private static void preview(Minecraft game) {
        if (game.level == null || game.player.isSpectator()
                || !(game.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return;
        var held = game.player.getMainHandItem();
        if (held.getItem() instanceof br.com.quantumindustries.item.personal.AreaMiningItem mining
                && br.com.quantumindustries.item.personal.AreaMiningItem.areaEnabled(held)) {
            var normal = hit.getDirection().getUnitVec3();
            for (var pos : mining.preview(game.level, game.player, held, hit)) {
                if (pos.equals(hit.getBlockPos())) continue;
                var face = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(normal.scale(.52));
                mark(game, face.x, face.y, face.z);
            }
        } else if (held.getItem() instanceof br.com.quantumindustries.item.MechanicalScytheItem
                && br.com.quantumindustries.item.MechanicalScytheItem.canHarvest(game.level.getBlockState(hit.getBlockPos()))) {
            var center = hit.getBlockPos();
            for (var pos : net.minecraft.core.BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
                if (game.level.hasChunkAt(pos)
                        && br.com.quantumindustries.item.MechanicalScytheItem.canHarvest(game.level.getBlockState(pos))) {
                    mark(game, pos.getX() + .5, pos.getY() + .92, pos.getZ() + .5);
                }
            }
        }
    }

    private static void mark(Minecraft game, double x, double y, double z) {
        game.level.addParticle(net.minecraft.core.particles.ParticleTypes.WAX_ON, x, y, z, 0, 0, 0);
    }
}
