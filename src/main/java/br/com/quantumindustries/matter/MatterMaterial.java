package br.com.quantumindustries.matter;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.research.MaterialBankContract;
import br.com.quantumindustries.research.MaterialBlueprint;
import br.com.quantumindustries.research.MaterialBlueprintItem;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Raw stock has one canonical composition. The last two feeds can only be taken apart. */
public enum MatterMaterial implements StringRepresentable {
    COPPER(MaterialBlueprint.metal("copper")),
    TIN(MaterialBlueprint.metal("tin")),
    IRON(MaterialBlueprint.metal("iron")),
    QUARTZ(MaterialBlueprint.quartz()),
    GRAPHITE(MaterialBlueprint.graphite()),
    DIAMOND(MaterialBlueprint.diamond()),
    SILICON("silicon_wafer", "Si", 1),
    OXYGEN("oxygen_cylinder", "O", 2);

    public static final StringRepresentable.EnumCodec<MatterMaterial> CODEC = StringRepresentable.fromEnum(MatterMaterial::values);
    public static final List<MatterMaterial> ARCHIVE = List.of(COPPER, TIN, IRON, QUARTZ, GRAPHITE, DIAMOND);
    private final String key = name().toLowerCase(Locale.ROOT);
    private final Identifier raw;
    private final Optional<MaterialBlueprint> blueprint;
    private final Map<String, Integer> units;

    MatterMaterial(MaterialBlueprint blueprint) {
        this.blueprint = Optional.of(blueprint);
        this.raw = Identifier.parse(MaterialBankContract.outputId(blueprint).orElseThrow());
        this.units = blueprint.composition();
    }
    MatterMaterial(String raw, String element, int count) {
        this.blueprint = Optional.empty();
        this.raw = Identifier.fromNamespaceAndPath("quantumindustries", raw);
        this.units = Map.of(element, count);
    }
    @Override public String getSerializedName() { return key; }
    public Identifier itemId() { return raw; }
    public Item item() { return BuiltInRegistries.ITEM.getValue(raw); }
    public ItemStack sample() { return new ItemStack(item()); }
    public ItemStack card() { return blueprint.map(MaterialBlueprintItem::create).orElse(ItemStack.EMPTY); }
    public boolean permits(ItemStack stack) {
        return blueprint.isPresent() && blueprint.equals(MaterialBlueprintItem.read(stack));
    }
    public boolean isSample(ItemStack stack) {
        return !stack.isEmpty() && stack.is(item()) && ItemStack.isSameItemSameComponents(stack, sample());
    }
    public Optional<MaterialBlueprint> blueprint() { return blueprint; }
    public Map<String, Integer> units() { return units; }
    public ItemStack recovery() {
        return this == OXYGEN ? new ItemStack(ModItems.EMPTY_CYLINDER.get()) : ItemStack.EMPTY;
    }
    public ItemStack reagent() {
        return this == DIAMOND ? new ItemStack(ModItems.ECHO_CONDENSATE.get()) : ItemStack.EMPTY;
    }
    public String formula() {
        return units.entrySet().stream().sorted(Map.Entry.comparingByKey(java.util.Comparator.reverseOrder()))
                .map(e -> e.getKey() + (e.getValue() == 1 ? "" : " × " + e.getValue()))
                .collect(java.util.stream.Collectors.joining(" + "));
    }
}
