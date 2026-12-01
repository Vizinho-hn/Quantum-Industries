package br.com.quantumindustries.engineering;

import br.com.quantumindustries.assay.AssayCatalog;
import br.com.quantumindustries.assay.AssayProfile;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.research.GuidebookCatalog;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.world.inventory.ContainerData;
import br.com.quantumindustries.core.ModMenuTypes;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.PacketDistributor;

public final class EngineeringMenu extends AbstractContainerMenu {
    private final Player player;
    private static final List<AssayCatalog.Material> ASSAY_MATERIALS = List.of(AssayCatalog.Material.values());
    private static final int SAW_PLANKS_COUNT = 0, SAW_PLANKS_TICKS = 1;
    private final int[] productionPreview = new int[2];
    private final int[] observations = new int[ASSAY_MATERIALS.size()];
    private final BlockPos bench;
    private final net.minecraft.world.level.Level playerLevel;
    private final boolean tierOne;
    private final ContainerLevelAccess access;
    private final ArrayDeque<Edit> undo = new ArrayDeque<>();
    private final ArrayDeque<Edit> redo = new ArrayDeque<>();
    private long lastAction = Long.MIN_VALUE;
    private UUID active;
    private EngineeringProtocol.Reply reply;
    private EngineeringProtocol.RecipePreview recipePreview;
    private long lastRecipeQuery = -20;
    private EngineeringProtocol.Simulation simulationReply;
    private EngineeringSimulation simulation;
    private EngineeringSimulation.Settings settings;
    private br.com.quantumindustries.recipe.MechanicalProcessingRecipe recipe;
    private boolean running;
    private long simulationRevision;

    public EngineeringMenu(int id, Inventory inventory, BlockPos bench, boolean tierOne) {
        super(ModMenuTypes.ENGINEERING_MENU.get(), id);
        this.player = inventory.player;
        this.bench = bench;
        this.playerLevel = player.level();
        this.tierOne = tierOne;
        access = ContainerLevelAccess.create(player.level(), bench);
        addDataSlots(new ContainerData() {
            @Override public int get(int index) {
                return player instanceof ServerPlayer ? AssayProfile.of(player).mask(ASSAY_MATERIALS.get(index))
                        : observations[index];
            }
            @Override public void set(int index, int value) { observations[index] = value; }
            @Override public int getCount() { return observations.length; }
        });
        if (player.level() instanceof net.minecraft.server.level.ServerLevel level) {
            var oakLog = net.minecraft.world.item.Items.OAK_LOG.getDefaultInstance();
            var recipe = br.com.quantumindustries.recipe.MechanicalProcesses.find(level, oakLog);
            if (recipe != null && recipe.value().result().is(net.minecraft.world.item.Items.OAK_PLANKS)) {
                productionPreview[SAW_PLANKS_COUNT] = recipe.value().result().getCount();
                productionPreview[SAW_PLANKS_TICKS] = recipe.value().ticks();
            }
        }
        addDataSlots(new ContainerData() {
            @Override public int get(int index) { return productionPreview[index]; }
            @Override public void set(int index, int value) { productionPreview[index] = value; }
            @Override public int getCount() { return productionPreview.length; }
        });
    }

    public static void open(ServerPlayer player, BlockPos bench, boolean tierOne) {
        if (player.isSpectator() || !player.mayInteract(player.level(), bench)) return;
        player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new EngineeringMenu(id, inventory, bench, tierOne),
                Component.translatable("gui.quantumindustries.engineering.title")), buffer -> {
                    buffer.writeBlockPos(bench);
                    buffer.writeBoolean(tierOne);
                });
    }

    public int sawPlanksCount() { return productionPreview[SAW_PLANKS_COUNT]; }
    public int sawPlanksTicks() { return productionPreview[SAW_PLANKS_TICKS]; }

    public boolean hasObservation(AssayCatalog.Material material, AssayCatalog.Method method) {
        return (observations[material.ordinal()] & (1 << method.ordinal())) != 0;
    }

    public boolean tierOne() { return tierOne; }
    public EngineeringProtocol.RecipePreview recipePreview() { return recipePreview; }
    void receive(EngineeringProtocol.RecipePreview value) { recipePreview = value; }

    public EngineeringProtocol.Reply reply() { return reply; }
    void receive(EngineeringProtocol.Reply value) { reply = value; }
    void receive(EngineeringProtocol.Simulation value) { simulationReply = value; }
    public EngineeringProtocol.Simulation simulationReply() { return simulationReply; }

    @Override
    public boolean stillValid(Player user) {
        return user == player && !user.isSpectator() && user.level() == playerLevel
                && stillValid(access, user, tierOne ? ModBlocks.RESEARCH_TABLE_TIER_1.get() : ModBlocks.RESEARCH_TABLE.get());
    }

    @Override public ItemStack quickMoveStack(Player user, int index) { return ItemStack.EMPTY; }

    public void accept(ServerPlayer user, EngineeringProtocol.Request request) {
        if (!stillValid(user) || !user.mayInteract(user.level(), bench)) return;
        long now = user.level().getGameTime();
        if (lastAction == now) return;
        lastAction = now;
        var store = EngineeringProjects.get(user.level());
        var actor = user.getUUID();
        String error = "";
        try {
            if (request.action() == EngineeringProtocol.Action.OPEN_DOCUMENT_ARCHIVE) {
                if (user.level().getBlockEntity(bench) instanceof br.com.quantumindustries.block.entity.ResearchTableBlockEntity table) {
                    user.openMenu(table, bench);
                }
                return;
            }
            if (request.action() == EngineeringProtocol.Action.QUERY_RECIPES) {
                var product = Identifier.tryParse(request.value());
                if (product != null && TechnologyCatalog.NODES.containsKey(product) && now - lastRecipeQuery >= 10) {
                    lastRecipeQuery = now;
                    PacketDistributor.sendToPlayer(user, new EngineeringProtocol.RecipePreview(containerId, product,
                            TechnologyRecipes.find(user.level(), product)));
                }
                return;
            }
            if (request.action() == EngineeringProtocol.Action.OPEN_CODEX) {
                String chapter = request.value();
                if (GuidebookCatalog.chapters().stream().noneMatch(entry -> entry.id().equals(chapter))) throw bad("unavailable");
                QuantumGuidebookMenu.open(user, chapter);
                return;
            }
            perform(store, actor, request);
            if (request.action().name().startsWith("SIM_") || simulation != null) syncSimulation(user);
        } catch (IllegalArgumentException failure) {
            error = failure.getMessage();
        }
        var visible = store.list(actor);
        var entries = visible.stream().map(p -> new EngineeringProtocol.Summary(p.id(), p.name(), p.author().equals(actor))).toList();
        var document = visible.stream().filter(p -> p.id().equals(active)).findFirst().orElse(null);
        if (document == null) select(null);
        PacketDistributor.sendToPlayer(user, new EngineeringProtocol.Reply(containerId, error, entries, document));
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (running && simulation != null && player instanceof ServerPlayer server && stillValid(server)
                && server.mayInteract(server.level(), bench)) {
            try {
                if (EngineeringProjects.get(server.level()).read(server.getUUID(), active).modified() != simulationRevision) {
                    resetSimulation();
                    return;
                }
            } catch (IllegalArgumentException unavailable) {
                resetSimulation();
                return;
            }
            running = simulation.tick();
            if (server.level().getGameTime() % 4 == 0 || !running) syncSimulation(server);
        }
    }

    private void syncSimulation(ServerPlayer user) {
        PacketDistributor.sendToPlayer(user, new EngineeringProtocol.Simulation(containerId,
                simulation == null ? null : simulation.snapshot(), running));
    }

    private void perform(EngineeringProjects store, UUID actor, EngineeringProtocol.Request request) {
        switch (request.action()) {
            case LIST -> {}
            case OPEN -> select(store.read(actor, request.project()).id());
            case NEW -> select(store.create(actor, request.value(), request.destination()).id());
            case RENAME -> {
                requireActive(store, actor, request);
                store.rename(actor, active, request.value());
            }
            case RESIZE -> {
                var project = requireActive(store, actor, request);
                store.resize(actor, active, project.modified(), request.destination());
                undo.clear();
                redo.clear();
                resetSimulation();
            }
            case EXPORT -> {
                requireActive(store, actor, request);
                if (!(player instanceof ServerPlayer operator)) throw bad("unavailable");
                EngineeringBlueprintItem.export(operator, store, active);
            }
            case COPY -> select(store.duplicate(actor, request.project(), request.value()).id());
            case DELETE -> {
                requireActive(store, actor, request);
                store.delete(actor, active);
                select(null);
            }
            case SIM_CONFIG, SIM_TOGGLE, SIM_STEP, SIM_RESET, SIM_FLOW, SIM_END ->
                    simulate(store, actor, requireActive(store, actor, request), request);
            default -> {
                edit(store, actor, requireActive(store, actor, request), request);
                resetSimulation();
            }
        }
    }

    private void simulate(EngineeringProjects store, UUID actor, IndustrialProject project, EngineeringProtocol.Request request) {
        if (tierOne || !(player instanceof ServerPlayer server)) throw bad("simulation_tier");
        switch (request.action()) {
            case SIM_CONFIG -> {
                Identifier itemId = Identifier.tryParse(request.value());
                if (itemId == null) throw bad("simulation_input");
                var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(itemId)
                        .orElseThrow(() -> bad("simulation_input"));
                var process = br.com.quantumindustries.recipe.MechanicalProcesses.find(server.level(), item.getDefaultInstance());
                if (process == null) throw bad("simulation_input");
                var configured = new EngineeringSimulation.Settings(request.destination().getX(),
                        request.destination().getY() != 0, request.destination().getZ());
                if (project.author().equals(actor)) project = store.configureSimulation(actor, project, itemId, configured);
                settings = configured;
                recipe = process.value();
                simulation = new EngineeringSimulation(project, recipe, settings);
                simulationRevision = project.modified();
                running = false;
            }
            case SIM_TOGGLE -> {
                requireSimulation();
                running = !running;
            }
            case SIM_STEP -> {
                requireSimulation();
                running = false;
                simulation.tick();
            }
            case SIM_RESET -> {
                requireSimulation();
                simulation = new EngineeringSimulation(project, recipe, settings);
                simulationRevision = project.modified();
                running = false;
            }
            case SIM_FLOW -> {
                requireSimulation();
                simulation.cycleFlow();
            }
            case SIM_END -> resetSimulation();
            default -> throw bad("stale");
        }
    }

    private void requireSimulation() {
        if (simulation == null) throw bad("simulation_input");
    }

    private void resetSimulation() {
        boolean activeSimulation = simulation != null;
        simulation = null;
        running = false;
        if (activeSimulation && player instanceof ServerPlayer server) syncSimulation(server);
    }

    private void select(UUID id) {
        resetSimulation();
        active = id;
        undo.clear();
        redo.clear();
    }

    private IndustrialProject requireActive(EngineeringProjects store, UUID actor, EngineeringProtocol.Request request) {
        var project = store.read(actor, request.project());
        if (!project.id().equals(active) || project.modified() != request.revision()) throw bad("stale");
        return project;
    }

    private void edit(EngineeringProjects store, UUID actor, IndustrialProject project, EngineeringProtocol.Request request) {
        if (request.action() == EngineeringProtocol.Action.UNDO || request.action() == EngineeringProtocol.Action.REDO) {
            boolean reverse = request.action() == EngineeringProtocol.Action.UNDO;
            var from = reverse ? undo : redo;
            var to = reverse ? redo : undo;
            var change = from.peek();
            if (change == null) throw bad("empty");
            apply(store, actor, project, reverse ? new Edit(change.add(), change.remove()) : change);
            to.push(from.pop());
            return;
        }
        var change = switch (request.action()) {
            case PLACE -> {
                var key = Identifier.tryParse(request.value());
                if (key == null) throw bad("block");
                var replacement = new IndustrialProject.Element(request.destination(), key, java.util.Map.of(), java.util.Map.of());
                var state = EngineeringCatalog.resolve(replacement).filter(EngineeringCatalog::canPlace)
                        .orElseThrow(() -> bad("block"));
                yield new Edit(List.of(), List.of(EngineeringCatalog.capture(request.destination(), state)));
            }
            case CLEAR -> new Edit(project.elements(), List.of());
            case REMOVE -> new Edit(List.of(at(project, request.source())), List.of());
            case MOVE, DUPLICATE -> {
                var source = at(project, request.source());
                var target = new IndustrialProject.Element(request.destination(), source.block(), source.state(), source.ports());
                yield new Edit(request.action() == EngineeringProtocol.Action.MOVE ? List.of(source) : List.of(), List.of(target));
            }
            case PORT, SWITCH -> configurePort(project, request);
            case ROTATE -> {
                var source = at(project, request.source());
                var state = EngineeringCatalog.resolve(source).orElseThrow(() -> bad("block"));
                var rotated = EngineeringCatalog.liquid(state) ? EngineeringCatalog.cycleLiquid(state)
                        : EngineeringCatalog.rotate(state, Rotation.CLOCKWISE_90);
                var capture = EngineeringCatalog.capture(source.position(), rotated);
                var ports = new java.util.LinkedHashMap<String, String>();
                for (var side : net.minecraft.core.Direction.values()) {
                    String old = source.ports().get(side.getSerializedName());
                    if (old != null) ports.put(Rotation.CLOCKWISE_90.rotate(side).getSerializedName(), old);
                }
                yield new Edit(List.of(source), List.of(new IndustrialProject.Element(source.position(),
                        source.block(), capture.state(), ports)));
            }
            default -> throw bad("stale");
        };
        apply(store, actor, project, change);
        undo.push(change);
        if (undo.size() > 32) undo.removeLast();
        redo.clear();
    }

    private static Edit configurePort(IndustrialProject project, EngineeringProtocol.Request request) {
        var source = at(project, request.source());
        var state = EngineeringCatalog.resolve(source).orElseThrow(() -> bad("block"));
        if (!EngineeringTopology.isCable(state)) throw bad("block");
        var ports = new java.util.LinkedHashMap<>(source.ports());
        if (state.getBlock() instanceof br.com.quantumindustries.block.IndustrialCircuitSwitchBlock) {
            if (request.action() != EngineeringProtocol.Action.SWITCH) throw bad("block");
            state = state.cycle(br.com.quantumindustries.block.IndustrialCircuitSwitchBlock.CLOSED);
        } else {
            var face = net.minecraft.core.Direction.byName(request.value());
            if (face == null || request.action() != EngineeringProtocol.Action.PORT) throw bad("block");
            ports.put(face.getSerializedName(), EngineeringTopology.mode(state, ports, face).next().name());
        }
        var capture = EngineeringCatalog.capture(source.position(), state);
        return new Edit(List.of(source), List.of(new IndustrialProject.Element(source.position(),
                source.block(), capture.state(), ports)));
    }

    private static void apply(EngineeringProjects store, UUID actor, IndustrialProject project, Edit change) {
        store.edit(actor, project.id(), project.modified(), change.remove(), change.add());
    }

    private static IndustrialProject.Element at(IndustrialProject project, BlockPos cell) {
        return project.elements().stream().filter(e -> e.position().equals(cell)).findFirst().orElseThrow(() -> bad("empty"));
    }

    private static IllegalArgumentException bad(String key) { return new IllegalArgumentException(key); }
    private record Edit(List<IndustrialProject.Element> remove, List<IndustrialProject.Element> add) {}
}
