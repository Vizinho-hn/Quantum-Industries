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
    private static final KeyMapping LAMP = new KeyMapping(
            "key.quantumindustries.mining_lamp", GLFW.GLFW_KEY_UNKNOWN, KeyMapping.Category.GAMEPLAY);

    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event) {
        event.register(BACKPACK);
        event.register(LAMP);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        if (game.player == null || game.screen != null) return;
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
