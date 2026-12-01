package br.com.quantumindustries.engineering;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

public final class EngineeringProjects extends SavedData {
    private static final int MAX_PROJECTS = 128;
    private static final int MAX_PER_PLAYER = 8;
    private static final Codec<EngineeringProjects> CODEC = IndustrialProject.CODEC.listOf(0, MAX_PROJECTS)
            .xmap(EngineeringProjects::new, store -> List.copyOf(store.projects.values()));
    private static final SavedDataType<EngineeringProjects> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath("quantumindustries", "engineering_projects"),
            () -> new EngineeringProjects(List.of()), CODEC);
    private final Map<UUID, IndustrialProject> projects = new LinkedHashMap<>();

    private EngineeringProjects(List<IndustrialProject> values) {
        for (var project : values) projects.putIfAbsent(project.id(), project);
    }

    public static EngineeringProjects get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<IndustrialProject> list(UUID actor) {
        return projects.values().stream().filter(project -> project.canRead(actor)).toList();
    }

    public IndustrialProject read(UUID actor, UUID id) {
        var project = projects.get(id);
        if (project == null || !project.canRead(actor)) throw new IllegalArgumentException("unavailable");
        return project;
    }

    private IndustrialProject owned(UUID actor, UUID id) {
        var project = read(actor, id);
        if (!project.author().equals(actor)) throw new IllegalArgumentException("private_edit");
        return project;
    }

    public IndustrialProject create(UUID actor, String name, BlockPos size) {
        for (int length : new int[]{size.getX(), size.getY(), size.getZ()}) {
            if (length < 1 || length > IndustrialProject.MAX_SIDE) throw new IllegalArgumentException("dimensions");
        }
        return copyNew(actor, name, size, List.of(), Map.of(), Map.of());
    }

    public IndustrialProject resize(UUID actor, UUID id, long expected, BlockPos size) {
        var project = owned(actor, id);
        if (project.modified() != expected) throw new IllegalArgumentException("stale");
        if (size.getX() < 1 || size.getX() > IndustrialProject.MAX_SIDE
                || size.getZ() < 1 || size.getZ() > IndustrialProject.MAX_SIDE
                || size.getY() != project.dimensions().getY()) throw new IllegalArgumentException("dimensions");
        if (size.equals(project.dimensions())) return project;
        if (project.elements().stream().anyMatch(element ->
                element.position().getX() >= size.getX() || element.position().getZ() >= size.getZ())) {
            throw new IllegalArgumentException("resize_occupied");
        }
        return save(new IndustrialProject(project.id(), project.author(), project.name(), project.version(),
                project.created(), nextRevision(project), size, project.elements(), project.readers(),
                project.resources(), project.environment(), project.blueprintToken()));
    }

    public IndustrialProject duplicate(UUID actor, UUID id, String name) {
        var source = read(actor, id);
        return copyNew(actor, name, source.dimensions(), source.elements(), source.resources(), source.environment());
    }

    private IndustrialProject copyNew(UUID actor, String name, BlockPos size, List<IndustrialProject.Element> elements,
            Map<Identifier, Integer> resources, Map<String, String> environment) {
        if (projects.size() >= MAX_PROJECTS || projects.values().stream()
                .filter(project -> project.author().equals(actor)).count() >= MAX_PER_PLAYER) {
            throw new IllegalArgumentException("quota");
        }
        long now = System.currentTimeMillis();
        return save(new IndustrialProject(UUID.randomUUID(), actor, cleanName(name), IndustrialProject.VERSION,
                now, now, size, elements, java.util.Set.of(), resources, environment, java.util.Optional.empty()));
    }

    public IndustrialProject rename(UUID actor, UUID id, String name) {
        var project = owned(actor, id);
        return update(project, cleanName(name), project.elements(), project.readers());
    }

    public IndustrialProject share(UUID actor, UUID id, UUID reader, boolean allow) {
        var project = owned(actor, id);
        var readers = new java.util.HashSet<>(project.readers());
        if (!actor.equals(reader)) {
            if (allow) readers.add(reader); else readers.remove(reader);
        }
        if (readers.size() > 16) throw new IllegalArgumentException("readers");
        return update(project, project.name(), project.elements(), readers);
    }

    public IndustrialProject place(UUID actor, UUID id, BlockPos position, net.minecraft.world.level.block.state.BlockState state) {
        var project = owned(actor, id);
        if (!project.contains(position)) throw new IllegalArgumentException("position");
        if (!EngineeringCatalog.canPlace(state)) throw new IllegalArgumentException("block");
        if (project.elements().size() >= IndustrialProject.MAX_BLOCKS) throw new IllegalArgumentException("blocks");
        if (project.elements().stream().anyMatch(e -> e.position().equals(position))) throw new IllegalArgumentException("occupied");
        var items = new ArrayList<>(project.elements());
        items.add(EngineeringCatalog.capture(position, state));
        return update(project, project.name(), items, project.readers());
    }

    public IndustrialProject remove(UUID actor, UUID id, BlockPos position) {
        var project = owned(actor, id);
        var items = new ArrayList<>(project.elements());
        if (!items.removeIf(e -> e.position().equals(position))) throw new IllegalArgumentException("empty");
        return update(project, project.name(), items, project.readers());
    }

    public IndustrialProject edit(UUID actor, UUID id, long expected, List<IndustrialProject.Element> remove,
            List<IndustrialProject.Element> add) {
        var project = owned(actor, id);
        if (project.modified() != expected) throw new IllegalArgumentException("stale");
        var items = new ArrayList<>(project.elements());
        for (var element : remove) {
            if (!items.remove(element)) throw new IllegalArgumentException("stale");
        }
        for (var element : add) {
            if (!project.contains(element.position())) throw new IllegalArgumentException("position");
            if (items.stream().anyMatch(existing -> existing.position().equals(element.position()))) {
                throw new IllegalArgumentException("occupied");
            }
            items.add(element);
        }
        if (items.size() > IndustrialProject.MAX_BLOCKS) throw new IllegalArgumentException("blocks");
        return update(project, project.name(), items, project.readers());
    }

    public IndustrialProject configureSimulation(UUID actor, IndustrialProject expected, Identifier item,
            EngineeringSimulation.Settings settings) {
        var project = owned(actor, expected.id());
        if (project.modified() != expected.modified()) throw new IllegalArgumentException("stale");
        var resources = Map.of(item, settings.stock());
        var environment = new LinkedHashMap<>(project.environment());
        environment.put("test_feed_continuous", Boolean.toString(settings.continuous()));
        environment.put("test_flow", Integer.toString(settings.flow()));
        if (resources.equals(project.resources()) && environment.equals(project.environment())) return project;
        return save(new IndustrialProject(project.id(), project.author(), project.name(), project.version(),
                project.created(), nextRevision(project), project.dimensions(), project.elements(), project.readers(),
                resources, environment, project.blueprintToken()));
    }

    public IndustrialProject issueBlueprint(UUID actor, UUID id) {
        var project = owned(actor, id);
        if (project.blueprintToken().isPresent()) return project;
        return save(new IndustrialProject(project.id(), project.author(), project.name(), project.version(), project.created(),
                project.modified(), project.dimensions(), project.elements(), project.readers(), project.resources(),
                project.environment(), java.util.Optional.of(UUID.randomUUID())));
    }

    public IndustrialProject importBlueprint(UUID actor, UUID id, UUID token) {
        var source = readBlueprint(id, token);
        return copyNew(actor, source.name(), source.dimensions(), source.elements(), source.resources(), source.environment());
    }

    public IndustrialProject readBlueprint(UUID id, UUID token) {
        var source = projects.get(id);
        if (source == null || source.blueprintToken().filter(token::equals).isEmpty()) {
            throw new IllegalArgumentException("unavailable");
        }
        return source;
    }

    public void delete(UUID actor, UUID id) {
        owned(actor, id);
        projects.remove(id);
        setDirty();
    }

    private IndustrialProject update(IndustrialProject project, String name,
            List<IndustrialProject.Element> elements, java.util.Set<UUID> readers) {
        return save(new IndustrialProject(project.id(), project.author(), name, project.version(), project.created(),
                nextRevision(project), project.dimensions(), elements, readers, project.resources(), project.environment(), project.blueprintToken()));
    }

    private static long nextRevision(IndustrialProject project) {
        return Math.max(System.currentTimeMillis(), project.modified() + 1);
    }

    private IndustrialProject save(IndustrialProject project) {
        projects.put(project.id(), project);
        setDirty();
        return project;
    }

    private static String cleanName(String name) {
        String clean = name.strip();
        if (clean.isEmpty() || clean.length() > IndustrialProject.MAX_NAME
                || clean.chars().anyMatch(Character::isISOControl)) throw new IllegalArgumentException("name");
        return clean;
    }
}
