package br.com.quantumindustries.orders;

import java.util.List;
import java.util.function.Consumer;
import me.jddev0.ep.block.entity.FluidTransposerBlockEntity;
import me.jddev0.ep.block.entity.PoweredFurnaceBlockEntity;
import me.jddev0.ep.inventory.IEnergizedPowerItemStackHandler;
import me.jddev0.ep.recipe.FluidTransposerRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.material.Fluids;

/** Optional Energized Power integration. The native worker owns all water, FE and recipe progress. */
final class PoweredProcessing {
    private PoweredProcessing() {}

    static void index(RecipeMap map, Consumer<LineRecipe> add) {
        for (var holder : map.byType(FluidTransposerRecipe.Type.INSTANCE)) {
            var recipe = holder.value();
            if (recipe.getMode() != FluidTransposerBlockEntity.Mode.FILLING || recipe.getOutput() == null) continue;
            var fluid = recipe.getFluid().left().orElse(null);
            if (fluid == null || fluid.fluid().value() != Fluids.WATER || fluid.amount() <= 0) continue;
            add.accept(new LineRecipe(LineRecipe.Kind.FILL, holder, recipe.getOutput().create(),
                    List.of(LineRecipe.Slot.one(recipe.getInput())), 1, 1));
        }
    }

    static List<ItemStack> products(ServerLevel level, LineRecipe path, List<ItemStack> cells) {
        var recipe = (FluidTransposerRecipe) path.holder().value();
        var input = new SingleRecipeInput(cells.getFirst());
        if (!recipe.matches(input, level)) return List.of();
        return path.checked(recipe.assemble(input), List.of());
    }

    private static IEnergizedPowerItemStackHandler inventory(ServerLevel level, BlockPos pos) {
        var be = level.getBlockEntity(pos);
        if (be instanceof FluidTransposerBlockEntity transposer
                && transposer.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        if (be instanceof PoweredFurnaceBlockEntity furnace
                && furnace.getItemHandlerCapability(null) instanceof IEnergizedPowerItemStackHandler inv) return inv;
        return null;
    }

    private static boolean empty(ServerLevel level, BlockPos pos) {
        var inv = inventory(level, pos);
        return inv != null && inv.getStackInSlot(0).isEmpty() && inv.getStackInSlot(1).isEmpty();
    }

    static boolean emptyFurnace(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PoweredFurnaceBlockEntity machine
                && machine.getRecipeForFurnaceModeUpgrade() == RecipeType.SMELTING && empty(level, pos);
    }

    static boolean startFurnace(ServerLevel level, BlockPos pos, ItemStack input) {
        if (!emptyFurnace(level, pos)) return false;
        inventory(level, pos).setStackInSlot(0, input.copy());
        return true;
    }

    static boolean ready(ServerLevel level, BlockPos pos, LineRecipe path) {
        if (!(level.getBlockEntity(pos) instanceof FluidTransposerBlockEntity machine)
                || !(machine instanceof MachineBoosts.Filler filler) || !filler.qiFilling() || !empty(level, pos)) return false;
        var tank = machine.getFluidHandlerCapability(null);
        var fluid = ((FluidTransposerRecipe)path.holder().value()).getFluid().left().orElse(null);
        return tank != null && fluid != null && tank.getAmountAsLong(0) >= fluid.amount()
                && tank.getResource(0).matches(fluid);
    }

    static boolean start(ServerLevel level, BlockPos pos, LineRecipe path, ItemStack input) {
        if (!ready(level, pos, path)) return false;
        inventory(level, pos).setStackInSlot(0, input.copy());
        return true;
    }

    static ItemStack result(ServerLevel level, BlockPos pos, ItemStack expected, boolean extract) {
        var inv = inventory(level, pos);
        if (inv == null || !inv.getStackInSlot(0).isEmpty() || !ItemStack.matches(inv.getStackInSlot(1), expected))
            return ItemStack.EMPTY;
        return extract ? inv.extractItem(1, expected.getCount()) : inv.getStackInSlot(1).copy();
    }
}
