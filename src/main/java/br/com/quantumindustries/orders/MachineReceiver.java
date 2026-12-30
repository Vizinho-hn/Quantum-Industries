package br.com.quantumindustries.orders;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The antenna lives on the machine. Replacing the block cannot inherit a link at the same coordinates. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class MachineReceiver extends Item {
    public static final int NEAR = 16, RANGE = 64;
    private record Binding(UUID owner, boolean fitted) {
        static final MapCodec<Binding> CODEC = RecordCodecBuilder.mapCodec(b -> b.group(
                UUIDUtil.CODEC.fieldOf("owner").forGetter(Binding::owner),
                Codec.BOOL.fieldOf("fitted").forGetter(Binding::fitted)).apply(b, Binding::new));
    }
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QuantumIndustries.MODID);
    private static final Supplier<AttachmentType<Binding>> BINDING = ATTACHMENTS.register("machine_link",
            () -> AttachmentType.builder(() -> new Binding(new UUID(0, 0), false)).serialize(Binding.CODEC).build());

    public MachineReceiver(Properties properties) { super(properties); }

    /** Installed through ConsoleBlock so existing module stacks retain their item id and components. */
    public static final class Module extends Item {
        public Module(Properties properties) { super(properties); }
        @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                Consumer<Component> tooltip, TooltipFlag flag) {
            tooltip.accept(Component.translatable("item.quantumindustries.wireless_module.console"));
            tooltip.accept(Component.translatable("item.quantumindustries.wireless_module.near", NEAR));
            tooltip.accept(Component.translatable("item.quantumindustries.wireless_module.range", RANGE));
        }
    }

    private static boolean supported(BlockState state) {
        return state.is(net.minecraft.world.level.block.Blocks.BARREL) || MachineBoosts.supported(state)
                || LineRecipe.Kind.device(state) != null;
    }
    private static boolean compatible(BlockEntity be) {
        return be != null && !be.isRemoved() && (be instanceof BarrelBlockEntity
                || be instanceof MachineBoosts.Target && MachineBoosts.supported(be.getBlockState())
                || LineRecipe.Kind.device(be.getBlockState()) != null);
    }
    private static void bind(BlockEntity be, ServerPlayer owner, boolean fitted) {
        be.setData(BINDING, new Binding(owner.getUUID(), fitted));
        be.setChanged();
    }

    /** A motor becomes a network device only when its governor is fitted, long after it was placed. */
    static void adopt(BlockEntity be, ServerPlayer owner) {
        if (be.getExistingDataOrNull(BINDING) == null) bind(be, owner, false);
    }

    /** Without its governor a motor has no network use, so the antenna goes back with it. */
    static void retire(BlockEntity be, ServerPlayer player) {
        var binding = be.getExistingDataOrNull(BINDING);
        if (binding == null) return;
        be.removeData(BINDING);
        be.setChanged();
        if (binding.fitted && !player.isCreative())
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.WIRELESS_RECEIVER.get()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer owner) || !(event.getLevel() instanceof ServerLevel level)
                || !supported(event.getPlacedBlock())) return;
        var be = level.getBlockEntity(event.getPos());
        if (compatible(be) && be.getExistingDataOrNull(BINDING) == null) bind(be, owner, false);
    }

    static boolean reachable(BlockEntity be, ServerPlayer player, double distanceSquared) {
        if (distanceSquared > RANGE * RANGE || !compatible(be)) return false;
        var binding = be.getExistingDataOrNull(BINDING);
        // Legacy machines without a placing owner require physical pairing on a shared server.
        if (binding == null) {
            if (distanceSquared > NEAR * NEAR || !player.level().getServer().isSingleplayerOwner(player.nameAndId()))
                return false;
        } else if (!binding.owner.equals(player.getUUID()) || !binding.fitted && distanceSquared > NEAR * NEAR) {
            return false;
        }
        return !(be instanceof BarrelBlockEntity barrel) || LineStock.accessible(barrel, player);
    }

    private static boolean mayChange(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return player.level() == level && player.isAlive() && player.mayBuild() && !player.isSpectator()
                && level.hasChunkAt(pos) && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos);
    }
    private static Component message(String key) {
        return Component.translatable("item.quantumindustries.wireless_receiver." + key);
    }
    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var pos = context.getClickedPos();
        if (!supported(context.getLevel().getBlockState(pos))) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !mayChange(player, level, pos)
                || !stack.is(this) || stack.isEmpty()) return InteractionResult.FAIL;
        var be = level.getBlockEntity(pos);
        if (!compatible(be)) return InteractionResult.FAIL;
        var binding = be.getExistingDataOrNull(BINDING);
        if (binding != null && !binding.owner.equals(player.getUUID())) {
            player.sendOverlayMessage(message("denied"));
        } else if (binding != null && binding.fitted) {
            player.sendOverlayMessage(message("already"));
        } else if (be instanceof BarrelBlockEntity barrel && !LineStock.accessible(barrel, player)) {
            player.sendOverlayMessage(message("barrel"));
        } else {
            bind(be, player, true);
            if (!player.isCreative()) stack.shrink(1);
            player.sendOverlayMessage(message("installed"));
        }
        return InteractionResult.SUCCESS;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void remove(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()
                || !(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || !(event.getLevel() instanceof ServerLevel level) || !mayChange(player, level, event.getPos())) return;
        var be = level.getBlockEntity(event.getPos());
        if (!compatible(be)) return;
        var binding = be.getExistingDataOrNull(BINDING);
        if (binding == null || !binding.fitted || !binding.owner.equals(player.getUUID())) return;
        bind(be, player, false);
        if (!player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.WIRELESS_RECEIVER.get()));
        player.sendOverlayMessage(message("removed"));
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void drops(BlockDropsEvent event) {
        var be = event.getBlockEntity();
        if (be == null) return;
        var binding = be.getExistingDataOrNull(BINDING);
        if (binding == null || !binding.fitted || event.getDrops().stream()
                .anyMatch(drop -> drop.getItem().has(DataComponents.BLOCK_ENTITY_DATA))) return;
        be.removeData(BINDING);
        var center = event.getPos().getCenter();
        event.getDrops().add(new ItemEntity(event.getLevel(), center.x, center.y, center.z,
                new ItemStack(ModItems.WIRELESS_RECEIVER.get())));
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(message("tip"));
        tooltip.accept(message("usage"));
    }
}
