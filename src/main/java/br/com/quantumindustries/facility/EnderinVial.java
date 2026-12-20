package br.com.quantumindustries.facility;

import br.com.quantumindustries.relay.ArrivalArchive;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A local chorus jump. The vial records a physical lodestone and an operator, never a chunk ticket. */
public final class EnderinVial extends Item {
    public static final int RANGE = 96;
    public EnderinVial(Properties properties) { super(properties.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)); }

    private static Component msg(String key, Object... args) { return Facility.tr("enderin." + key, args); }
    private static CompoundTag sample(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }
    private static boolean bound(CompoundTag tag) { return tag.contains("lodestone"); }
    private static boolean owner(CompoundTag tag, ServerPlayer player) {
        return tag.getStringOr("operator", "").equals(player.getUUID().toString());
    }
    private static String world(ServerLevel level) { return ArrivalArchive.get(level).first().world().toString(); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(Blocks.LODESTONE)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(context.getPlayer() instanceof ServerPlayer user))
            return InteractionResult.SUCCESS;
        if (user.level() != server || user.isSpectator() || !user.mayBuild() || !user.isAlive()
                || user.distanceToSqr(pos.getCenter()) > 64 || !server.getWorldBorder().isWithinBounds(pos)
                || !server.mayInteract(user, pos)) return InteractionResult.FAIL;
        var held = context.getItemInHand();
        var tag = sample(held);
        if (bound(tag) && !owner(tag, user)) {
            user.sendOverlayMessage(msg("owner"));
            return InteractionResult.FAIL;
        }
        tag.putString("operator", user.getUUID().toString());
        tag.putString("world", world(server));
        tag.putString("dimension", server.dimension().identifier().toString());
        tag.putLong("lodestone", pos.asLong());
        if (held.getCount() == 1) CustomData.set(DataComponents.CUSTOM_DATA, held, tag);
        else {
            var dose = held.copyWithCount(1);
            CustomData.set(DataComponents.CUSTOM_DATA, dose, tag);
            if (!user.getInventory().add(dose)) {
                user.sendOverlayMessage(msg("space"));
                return InteractionResult.FAIL;
            }
            if (!user.isCreative()) held.shrink(1);
        }
        user.sendOverlayMessage(msg("linked", pos.toShortString()));
        server.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY() + 1.1, pos.getZ() + .5, 14, .25, .18, .25, .04);
        return InteractionResult.SUCCESS;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!bound(sample(player.getItemInHand(hand)))) {
            if (player instanceof ServerPlayer user) user.sendOverlayMessage(msg("guide", RANGE));
            return InteractionResult.FAIL;
        }
        if (player.isSpectator() || player.isPassenger() || player.isVehicle()) return InteractionResult.FAIL;
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return 24; }
    @Override public ItemUseAnimation getUseAnimation(ItemStack stack) { return ItemUseAnimation.DRINK; }

    public static Component issue(ServerLevel level, ServerPlayer user, ItemStack stack) {
        var tag = sample(stack);
        if (user.level() != level || !user.isAlive() || !user.mayBuild() || user.isSpectator() || user.isPassenger()
                || user.isVehicle() || !bound(tag) || !owner(tag, user)) return msg("owner");
        if (!tag.getStringOr("world", "").equals(world(level))
                || !tag.getStringOr("dimension", "").equals(level.dimension().identifier().toString())) return msg("dimension");
        var base = BlockPos.of(tag.getLongOr("lodestone", 0));
        var feet = base.above();
        var target = feet.getBottomCenter();
        if (user.distanceToSqr(target) > RANGE * RANGE) return msg("range", RANGE);
        if (!level.isInWorldBounds(base) || !level.isInWorldBounds(feet.above()) || !level.hasChunkAt(base)
                || !level.getWorldBorder().isWithinBounds(base) || !level.mayInteract(user, base)
                || !level.mayInteract(user, feet) || !level.mayInteract(user, feet.above())
                || !level.getBlockState(base).is(Blocks.LODESTONE)) return msg("lost");
        if (!level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                || !level.noCollision(user, user.getBoundingBox().move(target.subtract(user.position())))) return msg("blocked");
        return null;
    }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer user) || !stack.is(this)) return stack;
        Component fault = issue(server, user, stack);
        if (fault != null) { user.sendOverlayMessage(fault); return stack; }
        var target = BlockPos.of(sample(stack).getLongOr("lodestone", 0)).above().getBottomCenter();
        Vec3 start = user.position();
        if (!user.teleportTo(server, target.x, target.y, target.z, Set.of(), user.getYRot(), user.getXRot(), true)
                || user.level() != server || user.distanceToSqr(target) > 1.0e-5) {
            user.sendOverlayMessage(msg("blocked"));
            return stack;
        }
        user.setDeltaMovement(Vec3.ZERO);
        user.resetFallDistance();
        user.getCooldowns().addCooldown(stack, 60);
        for (var spot : new Vec3[]{start, target}) {
            server.sendParticles(ParticleTypes.PORTAL, spot.x, spot.y + .7, spot.z, 20, .25, .46, .25, .16);
            server.playSound(null, BlockPos.containing(spot), net.minecraft.sounds.SoundEvents.CHORUS_FRUIT_TELEPORT,
                    net.minecraft.sounds.SoundSource.PLAYERS, .55f, .93f);
        }
        if (user.isCreative()) return stack;
        stack.shrink(1);
        var glass = new ItemStack(Items.GLASS_BOTTLE);
        if (stack.isEmpty()) return glass;
        user.getInventory().placeItemBackInInventory(glass);
        return stack;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                           Consumer<Component> lines, TooltipFlag flag) {
        var tag = sample(stack);
        if (bound(tag)) {
            lines.accept(msg("linked", BlockPos.of(tag.getLongOr("lodestone", 0)).toShortString()));
            lines.accept(msg("drink", RANGE));
        } else lines.accept(msg("guide", RANGE));
    }
}
