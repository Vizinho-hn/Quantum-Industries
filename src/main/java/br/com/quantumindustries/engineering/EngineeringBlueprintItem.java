package br.com.quantumindustries.engineering;

import br.com.quantumindustries.ModItems;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

public final class EngineeringBlueprintItem extends Item {
    private static final String KEY = "item.quantumindustries.engineering_blueprint.";
    public EngineeringBlueprintItem(Properties properties) { super(properties.stacksTo(1)); }

    public static void export(ServerPlayer player, EngineeringProjects store, UUID id) {
        var inventory = player.getInventory();
        int paper = -1;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(Items.PAPER)) {
                paper = slot;
                break;
            }
        }
        if (paper < 0 && !player.isCreative()) throw new IllegalArgumentException("blueprint_paper");
        var project = store.issueBlueprint(player.getUUID(), id);
        if (!player.isCreative()) inventory.getItem(paper).shrink(1);
        var stack = new ItemStack(ModItems.ENGINEERING_BLUEPRINT.get());
        var tag = new CompoundTag();
        tag.putString("project", project.id().toString());
        tag.putString("token", project.blueprintToken().orElseThrow().toString());
        tag.putString("name", project.name());
        tag.putString("author", player.getGameProfile().name());
        tag.putString("dimensions", project.dimensions().toShortString());
        tag.putInt("blocks", project.elements().size());
        tag.putInt("version", project.version());
        tag.putInt("materials", (int)project.elements().stream().map(IndustrialProject.Element::block).distinct().count());
        CustomData.set(DataComponents.CUSTOM_DATA, stack, tag);
        inventory.placeItemBackInInventory(stack);
        player.sendOverlayMessage(Component.translatable(KEY + "exported"));
    }

    public static void importCopy(ServerPlayer player, ItemStack stack) {
        var tag = data(stack);
        try {
            var project = EngineeringProjects.get(player.level()).importBlueprint(player.getUUID(),
                    UUID.fromString(tag.getStringOr("project", "")), UUID.fromString(tag.getStringOr("token", "")));
            player.sendOverlayMessage(Component.translatable(KEY + "imported", project.name()));
        } catch (IllegalArgumentException failure) {
            String error = "quota".equals(failure.getMessage()) ? "quota" : "unavailable";
            player.sendOverlayMessage(Component.translatable("commands.quantumindustries.engineering.error." + error));
        }
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        if (context.getPlayer() == null) return net.minecraft.world.InteractionResult.PASS;
        if (context.getPlayer() instanceof ServerPlayer player) {
            if (player.isSpectator() || !player.mayInteract(player.level(), context.getClickedPos())) {
                return net.minecraft.world.InteractionResult.PASS;
            }
            if (player.isShiftKeyDown()) {
                clearProjection(player);
            } else {
                try {
                    var tag = data(context.getItemInHand());
                    var project = EngineeringProjects.get(player.level()).readBlueprint(UUID.fromString(tag.getStringOr("project", "")),
                            UUID.fromString(tag.getStringOr("token", "")));
                    var origin = context.getClickedPos().relative(context.getClickedFace());
                    if (!player.mayInteract(player.level(), origin)) return net.minecraft.world.InteractionResult.PASS;
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new EngineeringProjection(
                            player.level().dimension().identifier(), origin, EngineeringProjection.orientation(player.getDirection()),
                            project.id(), project.elements()));
                    player.sendOverlayMessage(Component.translatable(KEY + "projecting", project.name()));
                } catch (IllegalArgumentException unavailable) {
                    player.sendOverlayMessage(Component.translatable("commands.quantumindustries.engineering.error.unavailable"));
                }
            }
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player user,
            net.minecraft.world.InteractionHand hand) {
        if (!user.isShiftKeyDown()) return net.minecraft.world.InteractionResult.PASS;
        if (user instanceof ServerPlayer player) clearProjection(player);
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    private static void clearProjection(ServerPlayer player) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new EngineeringProjection(
                player.level().dimension().identifier(), net.minecraft.core.BlockPos.ZERO,
                net.minecraft.world.level.block.Rotation.NONE, new UUID(0, 0), java.util.List.of()));
    }

    public static boolean represents(ItemStack stack, UUID project) {
        return stack.is(ModItems.ENGINEERING_BLUEPRINT.get())
                && data(stack).getStringOr("project", "").equals(project.toString());
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        var tag = data(stack);
        if (tag.contains("project")) {
            tooltip.accept(Component.translatable(KEY + "by", tag.getStringOr("name", ""), tag.getStringOr("author", "")));
            tooltip.accept(Component.translatable(KEY + "summary", tag.getStringOr("dimensions", ""),
                    tag.getIntOr("blocks", 0), tag.getIntOr("materials", 0), tag.getIntOr("version", 0)));
        }
        tooltip.accept(Component.translatable(KEY + "controls"));
        tooltip.accept(Component.translatable(KEY + "preview"));
    }
}
