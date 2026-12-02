package br.com.quantumindustries.menu;

import br.com.quantumindustries.logistics.MachineFaces;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

public abstract class PortConfigurationMenu extends AbstractContainerMenu {
    public static final int OPEN_CODEX = 120;
    public final BlockPos position;
    public boolean showingFaces;

    protected PortConfigurationMenu(MenuType<?> type, int id, BlockPos position) {
        super(type, id);
        this.position = position.immutable();
    }

    @Override public boolean clickMenuButton(Player player, int action) {
        if (!(player instanceof ServerPlayer operator) || player.containerMenu != this || !stillValid(player)) return false;
        if (action == OPEN_CODEX) {
            var chapter = br.com.quantumindustries.item.QuantumGuidebookItem.chapterFor(player.level().getBlockState(position).getBlock());
            if (chapter == null) return false;
            QuantumGuidebookMenu.open(operator, chapter.id());
            return true;
        }
        return MachineFaces.apply(this, operator, position, action);
    }
}
