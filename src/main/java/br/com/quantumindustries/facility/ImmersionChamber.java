package br.com.quantumindustries.facility;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.item.personal.IndustrialSuitArmor;
import br.com.quantumindustries.item.personal.IndustrialSuitEffects;
import br.com.quantumindustries.item.personal.QuantumArmor;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * People inside the quantum computer. The bath is drawn by the client and the room stays made of air, so the server
 * decides who is soaked and marks them with an attribute the client already receives.
 */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class ImmersionChamber {
    private static final Identifier SOAKED = Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "nitrogen_bath");
    private static final Map<ServerPlayer, Long> LAST = new WeakHashMap<>();
    private static final int COLD_RATE = 5, COLD_PAUSE = 20;
    private static final float COLD_DAMAGE = 3, AIR_DAMAGE = 2;

    private ImmersionChamber() {}

    public static boolean soaked(Player player) {
        var gravity = player.getAttribute(Attributes.GRAVITY);
        return gravity != null && gravity.hasModifier(SOAKED);
    }

    private static Cabinet find(Level level, BlockPos near, Predicate<Cabinet> test) {
        int x = SectionPos.blockToSectionCoord(near.getX()), z = SectionPos.blockToSectionCoord(near.getZ());
        for (int i = x - 1; i <= x + 1; i++) for (int j = z - 1; j <= z + 1; j++) {
            if (!level.hasChunk(i, j) || !(level.getChunk(i, j) instanceof LevelChunk chunk)) continue;
            for (var entity : chunk.getBlockEntities().values())
                if (entity instanceof Cabinet rack && rack.enterable() && test.test(rack)) return rack;
        }
        return null;
    }

    /** The chamber this person is standing in. */
    public static Cabinet around(Player player) {
        return find(player.level(), player.blockPosition(), rack -> rack.holds(player));
    }

    @SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event) {
        var player = event.getEntity();
        if (player.isSpectator()) return;
        var held = event.getItemStack();
        boolean part = held.getItem() instanceof CabinetPartItem;
        boolean sneaking = player.isShiftKeyDown();
        boolean empty = player.getMainHandItem().isEmpty();
        if (event.getHand() != InteractionHand.MAIN_HAND && !part) return;
        var room = part || sneaking && empty ? around(player) : null;
        if (part && room != null) {
            if (player instanceof ServerPlayer user) room.fit(user, held);
            finish(event);
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var hatch = find(event.getLevel(), event.getPos(), rack -> rack.hatch(event.getPos()));
        if (hatch != null && (!sneaking || empty)) {
            if (player instanceof ServerPlayer user) {
                if (sneaking) hatch.drain(user);
                else pass(user, hatch);
            }
            finish(event);
        } else if (room != null && event.getPos().equals(room.computerPos())) {
            if (player instanceof ServerPlayer user) room.dismantle(user);
            finish(event);
        } else if (part && event.getLevel().getBlockEntity(event.getPos()) instanceof Cabinet rack && rack.enterable()) {
            if (player instanceof ServerPlayer user) user.sendOverlayMessage(Facility.tr("cabinet.enter_first"));
            finish(event);
        }
    }

    private static void finish(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Goes through the round hatch, in or out. Leaving is never refused to a guest. */
    private static void pass(ServerPlayer user, Cabinet rack) {
        boolean leaving = rack.holds(user);
        if (!leaving && !rack.admits(user)) {
            user.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.quantumindustries.cpu.private"));
            return;
        }
        var level = user.level();
        for (var spot : rack.landings(leaving)) {
            var feet = Vec3.atBottomCenterOf(spot);
            var box = user.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet);
            if (!level.noCollision(user, box) || leaving && !level.getFluidState(spot).isEmpty()) continue;
            float yaw = (leaving ? rack.side() : rack.side().getOpposite()).toYRot();
            user.stopRiding();
            user.teleportTo(level, feet.x, feet.y, feet.z, Set.of(), yaw, 0, true);
            level.playSound(null, spot, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, .8f, .6f);
            if (!leaving && rack.flooded())
                level.playSound(null, spot, SoundEvents.PLAYER_SPLASH, SoundSource.BLOCKS, .7f, .7f);
            return;
        }
        user.sendOverlayMessage(Facility.tr("cabinet.hatch_blocked"));
    }

    /** Called once per tick by a finished chamber. */
    static void tick(ServerLevel level, Cabinet rack) {
        if (!rack.flooded() && !rack.evacuated()) return;
        for (var user : level.players()) affect(level, rack, user);
    }

    static void affect(ServerLevel level, Cabinet rack, ServerPlayer user) {
        boolean bath = rack.flooded(), vacuum = rack.evacuated();
        if ((!bath && !vacuum) || !user.isAlive() || user.isSpectator() || !rack.holds(user)) return;
        if (bath) soak(user, level.getGameTime());
        if (user.hasInfiniteMaterials() || user.isInvulnerable()) return;
        boolean armor = QuantumArmor.complete(user);
        if (!armor && !IndustrialSuitEffects.breathe(user)) suffocate(level, user);
        if (bath && !armor && !IndustrialSuitArmor.complete(user, IndustrialSuitArmor.Kind.CRYO)) freeze(level, user);
    }

    private static void soak(ServerPlayer user, long now) {
        LAST.put(user, now);
        modifier(user, Attributes.GRAVITY, -1);
        modifier(user, Attributes.MOVEMENT_SPEED, -.45);
        modifier(user, Attributes.JUMP_STRENGTH, -.7);
        user.resetFallDistance();
    }

    /** The game gives four units of air back each tick in the open, so the loss covers them first. */
    private static void suffocate(ServerLevel level, ServerPlayer user) {
        int air = user.getAirSupply() - (user.getAirSupply() < user.getMaxAirSupply() ? 5 : 1);
        if (air <= -20) {
            air = 0;
            user.hurtServer(level, user.damageSources().drown(), AIR_DAMAGE);
        }
        user.setAirSupply(air);
    }

    private static void freeze(ServerLevel level, ServerPlayer user) {
        int limit = user.getTicksRequiredToFreeze();
        user.setTicksFrozen(Math.min(limit + 40, user.getTicksFrozen() + COLD_RATE));
        if (user.getTicksFrozen() >= limit && level.getGameTime() % COLD_PAUSE == 0)
            user.hurtServer(level, user.damageSources().freeze(), COLD_DAMAGE);
    }

    @SubscribeEvent public static void leave(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer user) || !LAST.containsKey(user)) return;
        long gap = user.level().getGameTime() - LAST.get(user);
        if (gap >= 0 && gap <= 2) return;
        LAST.remove(user);
        for (var attribute : java.util.List.of(Attributes.GRAVITY, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            var value = user.getAttribute(attribute);
            if (value != null) value.removeModifier(SOAKED);
        }
    }

    private static void modifier(ServerPlayer user, Holder<Attribute> attribute, double amount) {
        var value = user.getAttribute(attribute);
        if (value != null && !value.hasModifier(SOAKED))
            value.addTransientModifier(new AttributeModifier(SOAKED, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
