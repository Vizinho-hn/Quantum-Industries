package br.com.quantumindustries.item;

import br.com.quantumindustries.block.entity.MechanicalConveyorBlockEntity;
import br.com.quantumindustries.production.FreightLiftBlockEntity;
import br.com.quantumindustries.production.LineSetting;
import br.com.quantumindustries.production.Millwork;
import br.com.quantumindustries.production.MillworkBlockEntity;
import br.com.quantumindustries.production.MiningWinchBlockEntity;
import br.com.quantumindustries.production.WorkshopFeederBlock;
import br.com.quantumindustries.production.WorkshopFeederBlockEntity;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Tongs move actual workpieces. The gauge only copies a dimension or a sorting rule. */
public final class WorkshopToolItem extends Item {
    private static final String SETTING = "qi_workshop_setting";
    private static final String KEY = "message.quantumindustries.workshop.";
    private final boolean gauge;

    public WorkshopToolItem(Properties properties, boolean gauge) {
        super(properties.stacksTo(1));
        this.gauge = gauge;
    }

    public static LineSetting read(ItemStack tool) {
        return LineSetting.read(tool.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getCompoundOrEmpty(SETTING));
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!WorkshopFeederBlock.allowed(context.getPlayer(), level, pos)) return InteractionResult.FAIL;
        var target = level.getBlockEntity(pos);
        if (!(target instanceof WorkshopFeederBlockEntity || target instanceof MillworkBlockEntity
                || target instanceof FreightLiftBlockEntity || target instanceof MiningWinchBlockEntity
                || target instanceof MechanicalConveyorBlockEntity)) return InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer user) {
            if (target instanceof MiningWinchBlockEntity winch && !winch.controls(user)) {
                user.sendOverlayMessage(Component.translatable("message.quantumindustries.mine.owner"));
                return InteractionResult.SUCCESS;
            }
            Component result = gauge ? measure(user, target, context.getItemInHand())
                    : handle(user, target, context.getHand());
            user.sendOverlayMessage(result);
        }
        return InteractionResult.SUCCESS;
    }

    private Component measure(ServerPlayer player, BlockEntity target, ItemStack tool) {
        if (player.isShiftKeyDown()) {
            LineSetting mark;
            if (target instanceof WorkshopFeederBlockEntity feed) mark = feed.setting();
            else if (target instanceof MiningWinchBlockEntity winch) {
                mark = winch.sortingSample(player);
                if (mark == null) return Component.translatable(KEY + "empty");
            } else if (target instanceof MillworkBlockEntity mill) {
                var input = mill.input().isEmpty() ? player.getOffhandItem() : mill.input();
                var recipe = Millwork.find(mill.press(), input);
                if (recipe == null) return Component.translatable(KEY + "ingredient");
                mark = LineSetting.lot(recipe.amount());
            } else return Component.translatable(KEY + "wrong");
            CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> tag.put(SETTING, mark.save()));
            player.playSound(SoundEvents.CHAIN_PLACE, .35f, 1.5f);
            return Component.translatable(KEY + "copied", mark.description());
        }
        var mark = read(tool);
        if (mark == null) return Component.translatable(KEY + "blank");
        if (!(target instanceof WorkshopFeederBlockEntity feed) || mark.scale() != feed.scale())
            return Component.translatable(KEY + "wrong");
        if (!feed.configure(mark)) return Component.translatable(KEY + "busy");
        return Component.translatable(KEY + "applied", mark.description());
    }

    private Component handle(ServerPlayer player, BlockEntity target, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            var source = player.getOffhandItem();
            if (hand != InteractionHand.MAIN_HAND || source.isEmpty()) return Component.translatable(KEY + "offhand");
            var label = source.getHoverName();
            boolean inserted = switch (target) {
                case FreightLiftBlockEntity lift -> lift.insert(source, 1);
                case WorkshopFeederBlockEntity feed -> feed.insert(source, 1);
                case MechanicalConveyorBlockEntity belt -> belt.insertManual(player, source);
                case MillworkBlockEntity mill -> mill.insert(source, 1);
                default -> false;
            };
            if (!inserted) return Component.translatable(KEY + "no_room");
            player.playSound(SoundEvents.CHAIN_PLACE, .35f, 1.25f);
            return Component.translatable(KEY + "placed", label);
        }
        if (target instanceof FreightLiftBlockEntity lift && lift.recall()) return lift.statusDetail();
        var held = switch (target) {
            case MiningWinchBlockEntity winch -> winch.takeWithTongs(player);
            case FreightLiftBlockEntity lift -> lift.recover();
            case WorkshopFeederBlockEntity feed -> feed.recover();
            case MechanicalConveyorBlockEntity belt -> belt.take(player);
            case MillworkBlockEntity mill -> mill.product().isEmpty() ? mill.recover() : mill.takeProduct(64);
            default -> ItemStack.EMPTY;
        };
        if (held.isEmpty()) return Component.translatable(KEY + "empty");
        var result = Component.translatable(KEY + "removed", held.getCount(), held.getHoverName());
        player.getInventory().placeItemBackInInventory(held);
        player.playSound(SoundEvents.CHAIN_PLACE, .35f, .9f);
        return result;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        var key = "tooltip.quantumindustries." + (gauge ? "setting_gauge" : "workshop_tongs");
        tooltip.accept(Component.translatable(key + ".use"));
        tooltip.accept(Component.translatable(key + ".shift"));
        if (gauge) {
            var mark = read(stack);
            tooltip.accept(mark == null ? Component.translatable(KEY + "blank") : mark.description());
        }
        super.appendHoverText(stack, context, display, tooltip, flag);
    }
}
