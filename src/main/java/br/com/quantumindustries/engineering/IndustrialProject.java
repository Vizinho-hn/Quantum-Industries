package br.com.quantumindustries.engineering;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

public record IndustrialProject(UUID id, UUID author, String name, int version, long created, long modified,
        BlockPos dimensions, List<Element> elements, Set<UUID> readers,
        Map<Identifier, Integer> resources, Map<String, String> environment, java.util.Optional<UUID> blueprintToken) {
    public static final int VERSION = 1;
    public static final int MAX_SIDE = 32;
    public static final int MAX_BLOCKS = 256;
    public static final int MAX_NAME = 40;
    public static final Codec<IndustrialProject> CODEC = RecordCodecBuilder.<IndustrialProject>create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(IndustrialProject::id),
            UUIDUtil.CODEC.fieldOf("author").forGetter(IndustrialProject::author),
            Codec.string(1, MAX_NAME).fieldOf("name").forGetter(IndustrialProject::name),
            Codec.intRange(VERSION, VERSION).fieldOf("version").forGetter(IndustrialProject::version),
            Codec.LONG.fieldOf("created").forGetter(IndustrialProject::created),
            Codec.LONG.fieldOf("modified").forGetter(IndustrialProject::modified),
            BlockPos.CODEC.fieldOf("dimensions").forGetter(IndustrialProject::dimensions),
            Element.CODEC.listOf(0, MAX_BLOCKS).fieldOf("elements").forGetter(IndustrialProject::elements),
            UUIDUtil.CODEC.listOf(0, 16).xmap(Set::copyOf, List::copyOf).fieldOf("readers").forGetter(IndustrialProject::readers),
            Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, 65536)).fieldOf("resources").forGetter(IndustrialProject::resources),
            Codec.unboundedMap(Codec.string(1, 48), Codec.string(1, 64)).fieldOf("environment").forGetter(IndustrialProject::environment),
            UUIDUtil.CODEC.optionalFieldOf("blueprint_token").forGetter(IndustrialProject::blueprintToken)
    ).apply(i, IndustrialProject::new)).validate(IndustrialProject::validate);

    public record Element(BlockPos position, Identifier block, Map<String, String> state, Map<String, String> ports) {
        private static final Codec<Map<String, String>> SETTINGS =
                Codec.unboundedMap(Codec.string(1, 48), Codec.string(1, 48));
        public static final Codec<Element> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("position").forGetter(Element::position),
                Identifier.CODEC.fieldOf("block").forGetter(Element::block),
                SETTINGS.fieldOf("state").forGetter(Element::state),
                SETTINGS.fieldOf("ports").forGetter(Element::ports)
        ).apply(i, Element::new));

        public Element {
            position = position.immutable();
            state = Map.copyOf(state);
            ports = Map.copyOf(ports);
        }
    }

    public IndustrialProject {
        blueprintToken = java.util.Objects.requireNonNull(blueprintToken);
        dimensions = dimensions.immutable();
        elements = List.copyOf(elements);
        readers = Set.copyOf(readers);
        resources = Map.copyOf(resources);
        environment = Map.copyOf(environment);
    }

    private DataResult<IndustrialProject> validate() {
        if (dimensions.getX() > MAX_SIDE || dimensions.getY() > MAX_SIDE || dimensions.getZ() > MAX_SIDE
                || Math.min(dimensions.getX(), Math.min(dimensions.getY(), dimensions.getZ())) < 1) {
            return DataResult.error(() -> "Invalid project dimensions");
        }
        if (resources.size() > 64 || environment.size() > 32) return DataResult.error(() -> "Too many project settings");
        var seen = new java.util.HashSet<BlockPos>();
        for (var element : elements) {
            if (!contains(element.position()) || !seen.add(element.position())) {
                return DataResult.error(() -> "Invalid or occupied project cell");
            }
            if (element.state().size() > 32 || element.ports().size() > 16) {
                return DataResult.error(() -> "Too many element settings");
            }
        }
        return DataResult.success(this);
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= 0 && pos.getX() < dimensions.getX()
                && pos.getY() >= 0 && pos.getY() < dimensions.getY()
                && pos.getZ() >= 0 && pos.getZ() < dimensions.getZ();
    }

    public boolean canRead(UUID player) {
        return author.equals(player) || readers.contains(player);
    }
}
