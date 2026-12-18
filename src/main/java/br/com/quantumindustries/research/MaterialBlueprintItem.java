package br.com.quantumindustries.research;

import br.com.quantumindustries.ModItems;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;

/** Material blueprint item. Kept separate from the engineering installation plan. */
public final class MaterialBlueprintItem extends Item {
    private static final String KEY = "item.quantumindustries.material_blueprint.";

    public MaterialBlueprintItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static ItemStack create(MaterialBlueprint blueprint) {
        if (blueprint == null || !blueprint.conservesFormulaUnits()) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(ModItems.MATERIAL_BLUEPRINT.get());
        CompoundTag data = new CompoundTag();
        data.putString("material", blueprint.materialId());
        data.putInt("version", blueprint.version());
        data.putInt("proportion_basis", blueprint.proportionBasis());
        data.putString("structure", blueprint.structure());
        data.putString("purity", blueprint.purity());
        data.putString("evidence", blueprint.evidence());
        CompoundTag composition = new CompoundTag();
        blueprint.composition().forEach(composition::putInt);
        data.put("composition", composition);
        CustomData.set(DataComponents.CUSTOM_DATA, stack, data);
        return stack;
    }

    public static Optional<MaterialBlueprint> read(ItemStack stack) {
        if (!stack.is(ModItems.MATERIAL_BLUEPRINT.get())) return Optional.empty();
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag compositionTag = data.getCompound("composition").orElse(null);
        if (compositionTag == null) return Optional.empty();
        Map<String, Integer> composition = compositionTag.keySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(key -> key,
                        key -> compositionTag.getIntOr(key, 0)));
        MaterialBlueprint blueprint = new MaterialBlueprint(
                data.getStringOr("material", ""), data.getIntOr("version", 0), composition,
                data.getIntOr("proportion_basis", 0), data.getStringOr("structure", ""),
                data.getStringOr("purity", ""), data.getStringOr("evidence", ""));
        return blueprint.conservesFormulaUnits() ? Optional.of(blueprint) : Optional.empty();
    }

    @Override public Component getName(ItemStack stack) {
        var definition = read(stack);
        return definition.isEmpty() ? super.getName(stack) : Component.translatable(KEY + "named",
                Component.translatable("gui.quantumindustries.material_blueprint." + definition.get().materialId()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
            Consumer<Component> tooltip, TooltipFlag flag) {
        read(stack).ifPresentOrElse(blueprint -> {
            tooltip.accept(Component.translatable(KEY + "summary",
                    Component.translatable("gui.quantumindustries.material_blueprint." + blueprint.materialId()), blueprint.version()));
            tooltip.accept(Component.translatable(KEY + "composition", compositionText(blueprint.composition()), blueprint.proportionBasis()));
            tooltip.accept(Component.translatable(KEY + "structure",
                    Component.translatable("gui.quantumindustries.material_blueprint.structure." + blueprint.structure())));
            tooltip.accept(Component.translatable(KEY + "purity",
                    Component.translatable("gui.quantumindustries.material_analysis." + blueprint.purity())));
            tooltip.accept(Component.translatable(KEY + "evidence",
                    Component.translatable("gui.quantumindustries.material_blueprint.evidence." + blueprint.materialId())));
        }, () -> tooltip.accept(Component.translatable(KEY + "invalid")));
    }

    private static String compositionText(Map<String, Integer> composition) {
        return composition.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + ":" + entry.getValue())
                .collect(java.util.stream.Collectors.joining(" "));
    }
}
