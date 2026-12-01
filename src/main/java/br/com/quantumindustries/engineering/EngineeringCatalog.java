package br.com.quantumindustries.engineering;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class EngineeringCatalog {
    private EngineeringCatalog() {}

    public record Entry(Identifier id, net.minecraft.world.item.Item item, boolean placeable) {}

    public static java.util.List<Entry> search(String filter) {
        String query = filter.strip().toLowerCase(java.util.Locale.ROOT);
        return BuiltInRegistries.ITEM.keySet().stream().filter(id -> id.toString().contains(query))
                .sorted().map(id -> {
                    var item = BuiltInRegistries.ITEM.getValue(id);
                    return new Entry(id, item, item instanceof net.minecraft.world.item.BlockItem block
                            && canPlace(block.getBlock().defaultBlockState()));
                }).filter(entry -> entry.item() != Items.AIR).limit(16).toList();
    }

    public static boolean canPlace(BlockState state) {
        return !state.isAir() && (liquid(state) || state.getBlock().asItem() != Items.AIR);
    }

    public static boolean liquid(BlockState state) {
        return state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock
                && (state.is(net.minecraft.world.level.block.Blocks.WATER) || state.is(net.minecraft.world.level.block.Blocks.LAVA));
    }

    public static net.minecraft.world.item.Item icon(BlockState state) {
        if (state.is(net.minecraft.world.level.block.Blocks.WATER)) return Items.WATER_BUCKET;
        if (state.is(net.minecraft.world.level.block.Blocks.LAVA)) return Items.LAVA_BUCKET;
        return state.getBlock().asItem();
    }

    public static BlockState cycleLiquid(BlockState state) {
        var level = net.minecraft.world.level.block.LiquidBlock.LEVEL;
        return state.setValue(level, switch (state.getValue(level)) { case 0 -> 1; case 1 -> 8; default -> 0; });
    }

    public static IndustrialProject.Element capture(BlockPos position, BlockState state) {
        var settings = new LinkedHashMap<String, String>();
        for (var property : state.getProperties()) writeProperty(state, property, settings);
        return new IndustrialProject.Element(position, BuiltInRegistries.BLOCK.getKey(state.getBlock()), settings, Map.of());
    }

    private static <T extends Comparable<T>> void writeProperty(BlockState state, Property<T> property,
            Map<String, String> settings) {
        settings.put(property.getName(), property.getName(state.getValue(property)));
    }

    public static BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        var transformed = state.rotate(rotation);
        if (transformed != state) return transformed;
        var facing = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        if (state.hasProperty(facing)) return state.setValue(facing, rotation.rotate(state.getValue(facing)));
        if (state.hasProperty(axis) && state.getValue(axis).isHorizontal()
                && (rotation == net.minecraft.world.level.block.Rotation.CLOCKWISE_90
                || rotation == net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90)) {
            return state.setValue(axis, state.getValue(axis) == net.minecraft.core.Direction.Axis.X
                    ? net.minecraft.core.Direction.Axis.Z : net.minecraft.core.Direction.Axis.X);
        }
        return state;
    }

    /** A missing registry entry or changed property leaves the original document readable. */
    public static java.util.Optional<BlockState> resolve(IndustrialProject.Element element) {
        var block = BuiltInRegistries.BLOCK.getOptional(element.block());
        if (block.isEmpty()) return java.util.Optional.empty();
        var state = block.get().defaultBlockState();
        for (var setting : element.state().entrySet()) {
            var property = state.getBlock().getStateDefinition().getProperty(setting.getKey());
            if (property == null) return java.util.Optional.empty();
            var updated = applyProperty(state, property, setting.getValue());
            if (updated.isEmpty()) return java.util.Optional.empty();
            state = updated.get();
        }
        return java.util.Optional.of(state);
    }

    private static <T extends Comparable<T>> java.util.Optional<BlockState> applyProperty(
            BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(parsed -> state.setValue(property, parsed));
    }
}
