package br.com.quantumindustries.item;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class RetractableGrapplingHookItem extends Item {
    private static final int RANGE = 20;
    private static final int DURATION = 60;
    private static final double MAX_SPEED = 0.70;
    private static final Map<ServerPlayer, Anchor> ACTIVE = new WeakHashMap<>();

    public RetractableGrapplingHookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return context.getPlayer() == null ? InteractionResult.PASS
                : use(context.getLevel(), context.getPlayer(), context.getHand());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isSpectator() || player.isPassenger()) return InteractionResult.FAIL;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (ACTIVE.containsKey(serverPlayer)) {
            release(serverPlayer);
            return InteractionResult.SUCCESS;
        }
        var tool = player.getItemInHand(hand);
        if (!player.onGround() || player.getCooldowns().isOnCooldown(tool)) return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(tool, 8);
        var serverLevel = serverPlayer.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(RANGE));
        if (allChunksLoaded(serverLevel, eye, end)) {
            var hit = trace(serverLevel, serverPlayer, eye, end);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos();
                var state = serverLevel.getBlockState(pos);
                if (state.isFaceSturdy(serverLevel, pos, hit.getDirection()) && !state.hasBlockEntity()
                        && serverLevel.getWorldBorder().isWithinBounds(pos)) {
                    tool.hurtAndBreak(1, serverPlayer, hand);
                    if (!tool.isEmpty()) {
                        long launched = serverLevel.getGameTime();
                        int flightTicks = Math.max(1, (int) Math.ceil(eye.distanceTo(hit.getLocation()) / 4.0));
                        ACTIVE.put(serverPlayer, new Anchor(serverLevel, pos, hit.getLocation(), state, tool, hand,
                                eye, launched, launched + flightTicks, launched + flightTicks + DURATION));

                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }
        PersonalToolModes.feedback(serverPlayer, "hook_no_anchor");
        return InteractionResult.SUCCESS;
    }

    @SubscribeEvent
    public static void pull(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Anchor anchor = ACTIVE.get(player);
        if (anchor == null) return;
        var level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 delta = anchor.point().subtract(eye);
        double distance = delta.length();
        if (level != anchor.level() || !player.isAlive() || player.isSpectator() || player.isPassenger()
                || player.getItemInHand(anchor.hand()) != anchor.tool() || anchor.tool().isEmpty()
                || level.getGameTime() > anchor.attaches() && (player.horizontalCollision || player.verticalCollision && !player.onGround())
                || level.getGameTime() >= anchor.expires()
                || distance <= 1.5 || distance > RANGE + 1
                || !allChunksLoaded(level, eye, anchor.point())
                || level.getBlockState(anchor.pos()) != anchor.state()) {
            release(player);
            return;
        }
        Vec3 direction = delta.scale(1 / distance);
        var obstruction = trace(level, player, eye, anchor.point().add(direction.scale(0.03)));
        if (obstruction.getType() != HitResult.Type.BLOCK || !obstruction.getBlockPos().equals(anchor.pos())) {
            release(player);
            return;
        }
        long now = level.getGameTime();
        if (now < anchor.attaches()) {
            double progress = (double) (now - anchor.launched()) / (anchor.attaches() - anchor.launched());
            Vec3 head = anchor.start().lerp(anchor.point(), Math.clamp(progress, 0, 1));
            drawRope(level, eye, head);
            level.sendParticles(ParticleTypes.CRIT, head.x, head.y, head.z, 1, 0, 0, 0, 0);
            return;
        }
        if (now == anchor.attaches()) PersonalToolModes.feedback(player, "hook_engaged");
        double speed = Math.min(MAX_SPEED, Math.max(0.20, player.getDeltaMovement().dot(direction) + 0.12));
        Vec3 nextVelocity = direction.scale(speed);
        // The eye ray can clear a ledge while the player's torso would strike it.
        if (!level.noCollision(player, player.getBoundingBox().expandTowards(nextVelocity))) {
            release(player);
            return;
        }
        player.setDeltaMovement(nextVelocity);
        player.hurtMarked = true;

        if (now % 3 == 0) drawRope(level, eye, anchor.point());
    }

    private static void drawRope(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 length = to.subtract(from);
        int segments = Math.max(1, Math.min(10, (int) Math.ceil(length.length() / 1.5)));
        for (int i = 1; i <= segments; i++) {
            Vec3 sample = from.add(length.scale(i / (segments + 1.0)));
            level.sendParticles(ParticleTypes.WAX_ON, sample.x, sample.y - 0.15, sample.z, 1, 0, 0, 0, 0);
        }
    }

    private static net.minecraft.world.phys.BlockHitResult trace(ServerLevel level, ServerPlayer player,
            Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
    }

    private static boolean allChunksLoaded(ServerLevel level, Vec3 from, Vec3 to) {
        int x0 = ((int) Math.floor(Math.min(from.x, to.x))) >> 4;
        int z0 = ((int) Math.floor(Math.min(from.z, to.z))) >> 4;
        int x1 = ((int) Math.floor(Math.max(from.x, to.x))) >> 4;
        int z1 = ((int) Math.floor(Math.max(from.z, to.z))) >> 4;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!level.hasChunkAt(new BlockPos(x << 4, 0, z << 4))) return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ACTIVE.remove(player);
    }

    private static void release(ServerPlayer player) {
        ACTIVE.remove(player);
        PersonalToolModes.feedback(player, "hook_released");
    }

    private record Anchor(ServerLevel level, BlockPos pos, Vec3 point, BlockState state, ItemStack tool,
            InteractionHand hand, Vec3 start, long launched, long attaches, long expires) {}
}
