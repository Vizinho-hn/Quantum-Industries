package br.com.quantumindustries.orders;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/** Fitted to an electric motor. The Quantum Computer then sets the speed of the whole shaft. */
public final class RotationGovernor extends Item {
    public RotationGovernor(Properties properties) { super(properties); }

    private static Component message(String key) {
        return Component.translatable("item.quantumindustries.rotation_governor." + key);
    }
    private static RotaryConversionBlockEntity motor(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        return player.isAlive() && player.mayBuild() && !player.isSpectator() && level.hasChunkAt(pos)
                && level.getWorldBorder().isWithinBounds(pos) && level.mayInteract(player, pos)
                && player.distanceToSqr(pos.getCenter()) <= 64
                && level.getBlockEntity(pos) instanceof RotaryConversionBlockEntity rotor && rotor.isMotor() ? rotor : null;
    }
    private static void set(ServerLevel level, BlockPos pos, boolean fitted) {
        level.setBlock(pos, level.getBlockState(pos).setValue(IndustrialConversionBlock.GOVERNED, fitted), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .5f, fitted ? 1.5f : 1.1f);
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var pos = context.getClickedPos();
        var state = context.getLevel().getBlockState(pos);
        if (!(state.getBlock() instanceof IndustrialConversionBlock block)
                || block.kind() != IndustrialConversionBlock.Kind.MOTOR) return InteractionResult.PASS;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (!(context.getPlayer() instanceof ServerPlayer player) || !stack.is(this)) return InteractionResult.FAIL;
        var rotor = motor(player, pos);
        if (rotor == null) return InteractionResult.FAIL;
        if (rotor.governed()) {
            player.sendOverlayMessage(message("already"));
        } else if (!rotor.bind(player)) {
            player.sendOverlayMessage(message("denied"));
        } else {
            set(level, pos, true);
            MachineReceiver.adopt(rotor, player);
            if (!player.isCreative()) stack.shrink(1);
            player.sendOverlayMessage(message("installed"));
        }
        return InteractionResult.SUCCESS;
    }

    public static boolean remove(ServerPlayer player, BlockPos pos) {
        var rotor = motor(player, pos);
        if (rotor == null || !rotor.governed()) return false;
        set(player.level(), pos, false);
        MachineReceiver.retire(rotor, player);
        if (!player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.ROTATION_GOVERNOR.get()));
        player.sendOverlayMessage(message("removed"));
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(message("tip"));
        tooltip.accept(message("speeds"));
        tooltip.accept(message("usage"));
    }
}
