package br.com.quantumindustries.item;

import br.com.quantumindustries.ModItems;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class HydrogenJetpackItem extends Item {
    public static final String HYDROGEN_KEY = "hydrogen_mb";
    public static final int MAX_HYDROGEN = 4000;
    public static final int REFILL_AMOUNT = 1000;
    public static final int TICK_COST = 4;
    public static final int BURST_COST = 20;
    private static final int BAR_COLOR = 0x4FD1C5;
    private static final double MAX_ASCENT_SPEED = 0.36;
    private static final double THRUST_ACCEL = 0.12;
    private static final double BURST_VELOCITY = 0.55;

    public HydrogenJetpackItem(Properties properties) {
        super(properties.stacksTo(1)
                .component(DataComponents.EQUIPPABLE, Equippable.builder(EquipmentSlot.CHEST).build()));
    }

    public static int getHydrogen(ItemStack stack) {
        int stored = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getIntOr(HYDROGEN_KEY, 0);
        return Math.clamp(stored, 0, MAX_HYDROGEN);
    }

    public static void setHydrogen(ItemStack stack, int amount) {
        int clamped = Math.clamp(amount, 0, MAX_HYDROGEN);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(HYDROGEN_KEY, clamped));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;

        ItemStack jetpack = player.getItemInHand(hand);
        int current = getHydrogen(jetpack);

        if (current < MAX_HYDROGEN) {
            ItemStack cylinder = findCylinder(player, hand);
            if (!cylinder.isEmpty()) {
                int added = Math.min(REFILL_AMOUNT, MAX_HYDROGEN - current);
                int updated = current + added;
                setHydrogen(jetpack, updated);
                cylinder.shrink(1);
                player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.EMPTY_CYLINDER.get()));
                player.getInventory().setChanged();
                serverPlayer.level().playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY,
                        SoundSource.PLAYERS, 0.5F, 1.35F);
                sendFuelOverlay(serverPlayer, updated);
                return InteractionResult.SUCCESS;
            }
        }

        if (!player.onGround() && current >= BURST_COST && !player.getAbilities().flying && !player.isSpectator()) {
            setHydrogen(jetpack, current - BURST_COST);
            Vec3 vel = player.getDeltaMovement();
            player.setDeltaMovement(vel.x, Math.max(vel.y, BURST_VELOCITY), vel.z);
            player.hurtMarked = true;
            player.resetFallDistance();
            spawnThrustEffects(serverPlayer, true);
            sendFuelOverlay(serverPlayer, current - BURST_COST);
            return InteractionResult.SUCCESS;
        }

        sendFuelOverlay(serverPlayer, current);
        return InteractionResult.SUCCESS;
    }

    private static ItemStack findCylinder(Player player, InteractionHand usedHand) {
        InteractionHand otherHand = usedHand == InteractionHand.MAIN_HAND
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack other = player.getItemInHand(otherHand);
        if (other.is(ModItems.HYDROGEN_CYLINDER.get())) return other;

        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack candidate = inv.getItem(i);
            if (candidate.is(ModItems.HYDROGEN_CYLINDER.get())) return candidate;
        }
        return ItemStack.EMPTY;
    }

    private static void sendFuelOverlay(ServerPlayer player, int amount) {
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.hydrogen_jetpack.fuel", amount, MAX_HYDROGEN)
                .withStyle(amount > 0 ? ChatFormatting.AQUA : ChatFormatting.RED));
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (!(chest.getItem() instanceof HydrogenJetpackItem)) return;
        if (player.onGround() || player.isInWater() || player.isSwimming()
                || player.getAbilities().flying || player.isFallFlying()
                || player.isSpectator() || player.isPassenger()) {
            return;
        }
        if (player.isShiftKeyDown()) {
            boost(player, chest);
        }
    }

    public static void boost(ServerPlayer player, ItemStack chest) {
        int fuel = getHydrogen(chest);
        if (fuel < TICK_COST) {
            if (player.tickCount % 20 == 0) sendFuelOverlay(player, fuel);
            return;
        }

        setHydrogen(chest, fuel - TICK_COST);
        Vec3 vel = player.getDeltaMovement();
        double targetY = Math.min(MAX_ASCENT_SPEED, Math.max(vel.y + THRUST_ACCEL, -0.02));
        player.setDeltaMovement(vel.x, targetY, vel.z);
        player.hurtMarked = true;
        player.resetFallDistance();

        if (player.tickCount % 2 == 0) {
            spawnThrustEffects(player, false);
        }
    }

    private static void spawnThrustEffects(ServerPlayer player, boolean burst) {
        ServerLevel level = player.level();
        double x = player.getX();
        double y = player.getY() + 0.1;
        double z = player.getZ();
        int count = burst ? 8 : 3;
        level.sendParticles(ParticleTypes.CLOUD, x, y, z, count, 0.18, 0.05, 0.18, 0.02);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, burst ? 4 : 1, 0.12, 0.04, 0.12, 0.01);
        if (burst || player.tickCount % 8 == 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.PLAYERS, burst ? 0.35F : 0.15F, burst ? 1.5F : 1.75F);
        }
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13F * getHydrogen(stack) / MAX_HYDROGEN);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        int fuel = getHydrogen(stack);
        tooltip.accept(Component.translatable("message.quantumindustries.hydrogen_jetpack.fuel", fuel, MAX_HYDROGEN)
                .withStyle(fuel > 0 ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.quantumindustries.hydrogen_jetpack.use")
                .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
