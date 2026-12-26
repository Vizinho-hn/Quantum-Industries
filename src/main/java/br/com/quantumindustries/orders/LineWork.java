package br.com.quantumindustries.orders;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A receipt, not a stored output. Only a finished stack still in the actual machine can be collected. */
record LineWork(Commission commission, ServerLevel level, ServerPlayer owner, BlockPos pos, ItemStack expected)
        implements WorkCell {
    private ItemStack result(boolean extract) {
        if (owner == null || !level.hasChunkAt(pos) || !level.mayInteract(owner, pos)) return ItemStack.EMPTY;
        var kind = LineRecipe.Kind.device(level.getBlockState(pos));
        if (kind != null && kind.fabrication()) return PoweredFabrication.result(level, pos, kind, expected, extract);
        if (kind == LineRecipe.Kind.SMELT) return LineFurnace.result(level, pos, expected, extract);
        if (kind == LineRecipe.Kind.FILL) return PoweredProcessing.result(level, pos, expected, extract);
        if (kind == LineRecipe.Kind.INFUSION) return InfusionAltar.result(level, owner, pos, expected, extract);
        if (kind == LineRecipe.Kind.ASSEMBLY) return EnergizedAssembler.result(level, pos, expected, extract);
        return ItemStack.EMPTY;
    }
    @Override public boolean completed() { return !result(false).isEmpty(); }
    @Override public List<ItemStack> cargo() {
        var stack = result(false);
        return stack.isEmpty() ? List.of() : List.of(stack);
    }
    @Override public void release(Commission ticket, boolean transferred) {
        if (transferred && ticket.equals(commission) && completed()
                && !ItemStack.matches(expected, result(true)))
            throw new IllegalStateException("Machine output changed during collection");
    }
}
