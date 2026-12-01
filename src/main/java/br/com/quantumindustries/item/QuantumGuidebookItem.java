package br.com.quantumindustries.item;

import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import br.com.quantumindustries.research.GuidebookCatalog;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class QuantumGuidebookItem extends Item {
    public QuantumGuidebookItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) QuantumGuidebookMenu.open(server, "");
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        var block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
        var chapter = chapterFor(block);
        if (chapter == null) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) QuantumGuidebookMenu.open(server, chapter.id());
        return InteractionResult.SUCCESS;
    }

    public static GuidebookCatalog.Chapter chapterFor(net.minecraft.world.level.block.Block block) {
        var id = BuiltInRegistries.BLOCK.getKey(block);
        if (!"quantumindustries".equals(id.getNamespace())) return null;

        var chapters = GuidebookCatalog.chapters();
        return chapters.stream()
                .filter(entry -> entry.id().equals(id.getPath()) && entry.icon().get().is(block.asItem()))
                .findFirst().orElseGet(() -> chapters.stream()
                        .filter(entry -> entry != GuidebookCatalog.INTRO_VAULT && entry.icon().get().is(block.asItem()))
                        .findFirst().orElse(null));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.quantumindustries.quantum_guidebook.block_shortcut"));
    }
}
