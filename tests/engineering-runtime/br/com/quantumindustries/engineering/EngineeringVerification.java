package br.com.quantumindustries.engineering;

import br.com.quantumindustries.core.ModBlocks;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class EngineeringVerification {
    private static final UUID OWNER = UUID.fromString("16cffc54-1d2a-42e9-8beb-690374b4cb42");
    private static final UUID READER = UUID.fromString("b7215a7d-787d-4ba0-bddb-621413182f64");
    private static final BlockPos BENCH = new BlockPos(8, 101, 8);
    private static final BlockPos CELL = new BlockPos(1, 2, 3);
    private static HydraulicSawmillParity parity;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) throws Exception {
        if (!Boolean.getBoolean("quantumindustries.verifyEngineering")) return;
        try {
            check(EngineeringCatalog.search("minecraft:oak_log").stream().anyMatch(EngineeringCatalog.Entry::placeable),
                    "vanilla block is available in catalog");
            check(EngineeringCatalog.search("minecraft:copper_ingot").stream().noneMatch(EngineeringCatalog.Entry::placeable),
                    "ingot is a resource rather than a block");
            check(EngineeringCatalog.search("quantumindustries:mechanical_sawmill").stream()
                    .anyMatch(EngineeringCatalog.Entry::placeable), "mod equipment is available in the same catalog");
            var level = event.getServer().overworld();
            var store = EngineeringProjects.get(level);
            TechnologyCatalog.validate();
            System.out.println("Technology map coverage candidates: " + TechnologyCatalog.uncataloguedGuidebookEquipment());
            var pump = net.minecraft.resources.Identifier.parse("quantumindustries:peristaltic_pump");
            check(TechnologyCatalog.EDGES.stream().noneMatch(edge -> edge.to().equals(pump)
                    && edge.relation() == TechnologyCatalog.Relation.MOTION), "pump has no QKS drive");
            check(TechnologyCatalog.EDGES.stream().anyMatch(edge -> edge.to().equals(pump)
                    && edge.relation() == TechnologyCatalog.Relation.POWER), "pump uses electrical drive");
            check(!TechnologyCatalog.NODES.get(pump).support().isSimulated(), "pump has no simulation adapter");
            var shaft = net.minecraft.resources.Identifier.parse("quantumindustries:mechanical_shaft_block");
            for (String id : java.util.List.of("iron_flywheel", "gravity_winch", "mainspring_drum")) {
                var storage = net.minecraft.resources.Identifier.parse("quantumindustries:" + id);
                check(TechnologyCatalog.EDGES.contains(new TechnologyCatalog.Edge(shaft, storage, TechnologyCatalog.Relation.CHARGE))
                        && TechnologyCatalog.EDGES.contains(new TechnologyCatalog.Edge(storage, shaft, TechnologyCatalog.Relation.DISCHARGE)),
                        id + " can accept and return mechanical work");
            }
            check(TechnologyCatalog.CHAINS.stream().anyMatch(chain -> chain.id().equals("coil")
                    && chain.steps().contains(net.minecraft.resources.Identifier.parse("quantumindustries:wire_drawing_bench"))),
                    "coil chain includes the wire drawing alternative");

            check(TechnologyCatalog.CHAINS.stream().anyMatch(chain -> chain.id().equals("reduction")
                    && chain.steps().contains(net.minecraft.resources.Identifier.parse("quantumindustries:large_cogwheel"))),
                    "reduction chain includes its driven cog");
            var wire = net.minecraft.resources.Identifier.parse("quantumindustries:copper_wire");
            var displayContext = net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(level);
            check(TechnologyRecipes.find(level, wire).stream()
                    .anyMatch(display -> display.result().resolveForFirstStack(displayContext).getCount() == 6),
                    "recipe lookup reads the real copper wire output");
            check(TechnologyRecipes.find(level, net.minecraft.resources.Identifier.parse("minecraft:oak_planks")).stream()
                    .anyMatch(display -> display.result().resolveForFirstStack(displayContext).getCount() == 4),
                    "recipe lookup includes vanilla crafting output");
            verifySimulation(level, store);
            verifyElectrical(level, store);
            verifyProjection();
            verifyLiquids(level, store);
            var sameOwner = new FakePlayer(level, new GameProfile(OWNER, "EngineeringQA"));
            Path marker = Path.of("../project-id.txt");
            if (Files.exists(marker)) {
                var project = store.read(READER, UUID.fromString(Files.readString(marker).strip()));
                check(project.name().equals("Oficina Hidráulica") && project.elements().size() == 1, "persistent project");
                check(project.dimensions().equals(new BlockPos(12, 4, 12)), "resized grid survives restart");
                check(project.blueprintToken().isPresent(), "blueprint token survives restart");
                check(project.resources().get(net.minecraft.resources.Identifier.parse("minecraft:oak_log")) == 12
                        && "true".equals(project.environment().get("test_feed_continuous")),
                        "initial virtual resources survive restart");
                check(EngineeringCatalog.resolve(project.elements().getFirst()).orElseThrow()
                        .getValue(BlockStateProperties.AXIS) == Direction.Axis.X, "persistent orientation");
                level.setBlock(BENCH, ModBlocks.RESEARCH_TABLE.get().defaultBlockState(), 3);
                sameOwner.snapTo(8.5, 100, 6.5, 0, 0);
                command(event, sameOwner, "renomear " + project.id() + " Oficina Tier 2");
                check(store.read(OWNER, project.id()).name().equals("Oficina Tier 2"), "same project from Tier 2");
            } else {
                sameOwner.snapTo(8.5, 100, 6.5, 0, 0);
                command(event, sameOwner, "novo 8 4 8 Bloqueado");
                check(store.list(OWNER).isEmpty(), "remote commands cannot create projects");
                level.setBlock(BENCH, ModBlocks.RESEARCH_TABLE_TIER_1.get().defaultBlockState(), 3);
                command(event, sameOwner, "novo 8 4 8 Oficina Hidráulica");
                var project = store.list(OWNER).getFirst();
                var id = project.id();
                check(store.list(READER).isEmpty(), "private by default");
                command(event, sameOwner, "colocar " + id + " 1 2 3 minecraft:oak_log[axis=x]");
                check(store.read(OWNER, id).elements().size() == 1, "registered state placed by command");
                check(!level.getBlockState(CELL).is(Blocks.OAK_LOG), "virtual position never touches world");
                rejected(() -> store.place(OWNER, id, CELL, Blocks.STONE.defaultBlockState()));
                rejected(() -> store.place(OWNER, id, new BlockPos(-1, 1, 1), Blocks.STONE.defaultBlockState()));
                store.share(OWNER, id, READER, true);
                var original = store.read(OWNER, id);
                rejected(() -> store.resize(READER, id, original.modified(), new BlockPos(12, 4, 12)));
                rejected(() -> store.resize(OWNER, id, original.modified(), new BlockPos(2, 4, 3)));
                rejected(() -> store.resize(OWNER, id, original.modified(), new BlockPos(12, 5, 12)));
                var expanded = store.resize(OWNER, id, original.modified(), new BlockPos(12, 4, 12));
                check(expanded.elements().equals(original.elements()) && expanded.contains(new BlockPos(11, 0, 11)),
                        "expansion preserves blocks and enables new cells");
                rejected(() -> store.remove(READER, id, CELL));
                var copy = store.duplicate(READER, id, "Minha oficina");
                check(copy.author().equals(READER) && copy.elements().equals(store.read(OWNER, id).elements()), "reader imports a private copy");
                store.delete(READER, copy.id());
                rejected(() -> store.issueBlueprint(READER, id));
                var token = store.issueBlueprint(OWNER, id).blueprintToken().orElseThrow();
                rejected(() -> store.importBlueprint(READER, id, UUID.randomUUID()));
                var imported = store.importBlueprint(READER, id, token);
                check(imported.author().equals(READER) && imported.blueprintToken().isEmpty(), "physical blueprint imports a private copy");
                store.delete(READER, imported.id());
                sameOwner.getInventory().setItem(9, net.minecraft.world.item.Items.PAPER.getDefaultInstance());
                EngineeringBlueprintItem.export(sameOwner, store, id);
                check(sameOwner.getInventory().countItem(net.minecraft.world.item.Items.PAPER) == 0,
                        "export consumes exactly one paper");
                net.minecraft.world.item.ItemStack physical = net.minecraft.world.item.ItemStack.EMPTY;
                for (int slot = 0; slot < sameOwner.getInventory().getContainerSize(); slot++) {
                    var stack = sameOwner.getInventory().getItem(slot);
                    if (stack.is(br.com.quantumindustries.ModItems.ENGINEERING_BLUEPRINT.get())) physical = stack;
                }
                check(!physical.isEmpty(), "export hands the owner a tangible blueprint");
                check(EngineeringBlueprintItem.represents(physical, id)
                        && !EngineeringBlueprintItem.represents(physical, UUID.randomUUID())
                        && !EngineeringBlueprintItem.represents(net.minecraft.world.item.ItemStack.EMPTY, id),
                        "only the corresponding blueprint enables the projection");
                var guest = new FakePlayer(level, new GameProfile(READER, "EngineeringGuest"));
                EngineeringBlueprintItem.importCopy(guest, physical);
                var guestCopy = store.list(READER).stream().filter(candidate -> candidate.author().equals(READER)).findFirst()
                        .orElseThrow();
                check(guestCopy.elements().equals(store.read(OWNER, id).elements()), "physical item imports a copy");
                store.delete(READER, guestCopy.id());
                project = store.configureSimulation(OWNER, store.read(OWNER, id),
                        net.minecraft.resources.Identifier.parse("minecraft:oak_log"), new EngineeringSimulation.Settings(12, true, -1));
                var encoded = IndustrialProject.CODEC.encodeStart(JsonOps.INSTANCE, project).getOrThrow();
                check(IndustrialProject.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow().equals(project), "codec round trip");
                var badVersion = encoded.deepCopy().getAsJsonObject();
                badVersion.addProperty("version", 99);
                check(IndustrialProject.CODEC.parse(JsonOps.INSTANCE, badVersion).error().isPresent(), "reject unsupported version");
                var unknown = new IndustrialProject.Element(CELL,
                        net.minecraft.resources.Identifier.parse("missingmod:missing_block"), java.util.Map.of(), java.util.Map.of());
                check(EngineeringCatalog.resolve(unknown).isEmpty(), "missing blocks remain displayable as unresolved IDs");
                Files.writeString(marker, id.toString());
            }
            verifyTemperatureResistanceCurveParity();
            parity = new HydraulicSawmillParity(level);
        } catch (Throwable error) {
            finish(event.getServer(), error);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterTick(ServerTickEvent.Post event) throws Exception {
        if (parity == null) return;
        try {
            if (!parity.afterTick()) return;
        } catch (Throwable error) {
            finish(event.getServer(), error);
            return;
        }
        finish(event.getServer(), null);
    }

    private static void verifyTemperatureResistanceCurveParity() {
        var copper = br.com.quantumindustries.energy.qes.ElectricalMaterial.COPPER;
        var porcelain = br.com.quantumindustries.energy.qes.ElectricalMaterial.PORCELAIN;
        check(br.com.quantumindustries.energy.qes.ElectricalMaterial.resistanceMOhmAtTemperature(copper, 100, 20.0)
                .orElseThrow() == 100, "20C reference resistance preserved");
        check(br.com.quantumindustries.energy.qes.ElectricalMaterial.resistanceMOhmAtTemperature(porcelain, 100, 175.0)
                .isEmpty(), "insulators remain unrated across temperature");
        int cold = br.com.quantumindustries.energy.qes.ElectricalMaterial.resistanceMOhmAtTemperature(copper, 100, -30.0)
                .orElseThrow();
        int heated = br.com.quantumindustries.energy.qes.ElectricalMaterial.resistanceMOhmAtTemperature(copper, 100, 175.0)
                .orElseThrow();
        int cooled = br.com.quantumindustries.energy.qes.ElectricalMaterial.resistanceMOhmAtTemperature(copper, 100, 20.0)
                .orElseThrow();
        check(cold < 100 && heated == 161 && cooled == 100, "world and workbench thermal range matches curve and returns to nominal");
        double share = 0.0172 / (0.0172 + 0.490);
        int coupleHot = br.com.quantumindustries.energy.qes.ElectricalMaterial.coupleResistanceMOhm(1000, share, 175.0);
        check(coupleHot >= 1000 && coupleHot <= 1030
                && br.com.quantumindustries.energy.qes.ElectricalMaterial.coupleResistanceMOhm(1000, share, 20.0) == 1000,
                "thermocouple series curve bounded and reversible");
    }

    private static void finish(net.minecraft.server.MinecraftServer server, Throwable error) throws Exception {
        parity = null;
        try {
            if (error == null) {
                Files.writeString(Path.of("../result.txt"),
                        "PASS: engineering projects and workbench parity (cold start, shutdown, saturated busbar, full output)\n");
            } else {
                Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
                error.printStackTrace();
            }
        } finally {
            server.halt(false);
        }
    }

    private static void verifySimulation(net.minecraft.server.level.ServerLevel level, EngineeringProjects store) {
        var author = UUID.randomUUID();
        var project = store.create(author, "Simulation fixture", new BlockPos(6, 3, 4));
        var wheel = new BlockPos(0, 0, 1);
        var shaft = new BlockPos(1, 0, 1);
        var saw = new BlockPos(2, 0, 1);
        store.place(author, project.id(), wheel, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        store.place(author, project.id(), shaft, ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        project = store.place(author, project.id(), saw, ModBlocks.MECHANICAL_SAWMILL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OAK_LOG);
        var recipe = br.com.quantumindustries.recipe.MechanicalProcesses.find(level, item).value();
        var settings = new EngineeringSimulation.Settings(2, false, 1);
        var run = new EngineeringSimulation(project, recipe, settings);
        for (int i = 0; i < recipe.ticks() + 5; i++) run.tick();
        var first = run.snapshot();
        check(first.processed() == 1 && first.stock() == 1 && first.produced() == recipe.output().count(),
                "powered saw uses its datapack process and conserves input");
        check(first.capacity() > 0 && first.angles().get(wheel).equals(first.angles().get(saw)),
                "wheel and saw share the calculated QKS angular phase");
        run.cycleFlow();
        for (int i = 0; i < recipe.ticks() + 5; i++) run.tick();
        check(run.snapshot().processed() == 1 && run.snapshot().status().equals("no_motion"), "no flow stops work");
        run.cycleFlow();
        for (int i = 0; i < recipe.ticks() + 5; i++) run.tick();
        check(run.snapshot().processed() == 2 && run.snapshot().stock() == 0, "reversed drive still processes");
        var secondWheel = new BlockPos(1, 0, 2);
        var belt = new BlockPos(2, 0, 2);
        var chest = new BlockPos(2, 0, 3);
        store.place(author, project.id(), secondWheel, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        store.place(author, project.id(), belt, ModBlocks.MECHANICAL_CONVEYOR.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var logisticsPlan = store.place(author, project.id(), chest, Blocks.CHEST.defaultBlockState());
        var diagram = EngineeringTopology.diagram(logisticsPlan);
        check(diagram.stream().filter(e -> e.network() == EngineeringTopology.Network.MECHANICAL).count() == 3,
                "diagram shows real axles and hydraulic drives");
        check(diagram.stream().filter(e -> e.network() == EngineeringTopology.Network.ITEMS).count() == 2,
                "diagram includes the saw, belt and chest connections");
        var logistics = new EngineeringSimulation(logisticsPlan, recipe, settings);
        for (int i = 0; i < 1000; i++) logistics.tick();
        check(logistics.snapshot().stored() == 2 * recipe.output().count()
                && logistics.snapshot().stored() == logistics.snapshot().produced()
                && logistics.snapshot().cargo().isEmpty(), "powered conveyor transfers every plank to the virtual chest");
        store.remove(author, project.id(), secondWheel);
        store.remove(author, project.id(), belt);
        store.remove(author, project.id(), chest);
        var old = store.read(author, project.id());
        project = store.remove(author, project.id(), shaft);
        var separated = new EngineeringSimulation(project, recipe, settings);
        for (int i = 0; i < recipe.ticks() + 5; i++) separated.tick();
        check(separated.snapshot().processed() == 0, "disconnected machine stays idle");
        rejected(() -> store.edit(author, old.id(), old.modified(), java.util.List.of(), java.util.List.of()));
        store.delete(author, project.id());
    }

    private static void verifyElectrical(net.minecraft.server.level.ServerLevel level, EngineeringProjects store) {
        var author = UUID.randomUUID();
        var p = store.create(author, "Electrical fixture", new BlockPos(8, 3, 3));
        store.place(author, p.id(), new BlockPos(0, 0, 0), ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        store.place(author, p.id(), new BlockPos(1, 0, 0), ModBlocks.MECHANICAL_SHAFT_BLOCK.get().defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        store.place(author, p.id(), new BlockPos(2, 0, 0), ModBlocks.MANUAL_DYNAMO.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var cable = new BlockPos(3, 0, 0);
        store.place(author, p.id(), cable, ModBlocks.INSULATED_CONDUIT.get().defaultBlockState());
        store.place(author, p.id(), new BlockPos(4, 0, 0), ModBlocks.LEAD_ACID_ACCUMULATOR.get().defaultBlockState());
        p = store.place(author, p.id(), new BlockPos(5, 0, 0), ModBlocks.ELECTRIC_SAWMILL.get().defaultBlockState());
        var recipe = br.com.quantumindustries.recipe.MechanicalProcesses.find(level,
                net.minecraft.world.item.Items.OAK_LOG.getDefaultInstance()).value();
        var settings = new EngineeringSimulation.Settings(2, false, 1);
        var simulation = new EngineeringSimulation(p, recipe, settings);
        for (int i = 0; i < 2000; i++) simulation.tick();
        var data = simulation.snapshot();
        check(data.processed() == 2 && data.produced() == 16, "electric saw respects FE and original recipe yield");
        check(data.generatedFe() == data.consumedFe() + data.storedFe() + data.lostFe()
                && data.consumedFe() == 240, "electric circuit conserves FE including cable loss");
        var originalCable = p.elements().stream().filter(e -> e.position().equals(cable)).findFirst().orElseThrow();
        var blockedCable = new IndustrialProject.Element(cable, originalCable.block(), originalCable.state(),
                java.util.Map.of("west", "NONE"));
        var closedPort = store.edit(author, p.id(), p.modified(), java.util.List.of(originalCable), java.util.List.of(blockedCable));
        var disabled = new EngineeringSimulation(closedPort, recipe, settings);
        for (int i = 0; i < 250; i++) disabled.tick();
        check(disabled.snapshot().processed() == 0 && disabled.snapshot().storedFe() > 0,
                "virtual cable face mode blocks transfer without erasing generated FE");
        check(EngineeringTopology.diagram(closedPort).stream().noneMatch(edge ->
                edge.network() == EngineeringTopology.Network.POWER && edge.from().equals(cable.west()) && edge.to().equals(cable)),
                "a disabled port does not appear as a connected route");
        var disconnected = new EngineeringSimulation(store.remove(author, p.id(), cable), recipe, settings);
        for (int i = 0; i < 250; i++) disconnected.tick();
        check(disconnected.snapshot().processed() == 0 && "no_energy".equals(disconnected.snapshot().status()),
                "disconnected electric network cannot run its saw");
        store.delete(author, p.id());
    }

    private static void verifyProjection() {
        var start = new BlockPos(6, 104, 8);
        var projection = new EngineeringProjection(net.minecraft.resources.Identifier.parse("minecraft:overworld"),
                start, EngineeringProjection.orientation(Direction.WEST), UUID.randomUUID(), java.util.List.of());
        check(projection.position(new BlockPos(1, 2, 3)).equals(new BlockPos(3, 106, 9)),
                "projection rotates around the selected origin");
        var oak = Blocks.OAK_LOG.defaultBlockState();
        var axisX = oak.setValue(BlockStateProperties.AXIS, Direction.Axis.X);
        check(EngineeringProjection.compare(oak, axisX, true) == EngineeringProjection.Match.WRONG_ORIENTATION,
                "projection distinguishes wrong orientation");
        check(EngineeringProjection.compare(oak, oak, true) == EngineeringProjection.Match.MATCHING,
                "projection recognizes the correct block");
        check(EngineeringProjection.compare(oak, Blocks.AIR.defaultBlockState(), false) == EngineeringProjection.Match.MISSING,
                "projection previews missing blocks");
        check(EngineeringProjection.compare(oak, Blocks.STONE.defaultBlockState(), true) == EngineeringProjection.Match.OBSTRUCTED,
                "projection flags solid obstruction");
        check(EngineeringProjection.compare(oak, Blocks.TORCH.defaultBlockState(), false) == EngineeringProjection.Match.WRONG_BLOCK,
                "projection flags incorrect non-solid blocks");
    }

    private static void verifyLiquids(net.minecraft.server.level.ServerLevel level, EngineeringProjects store) {
        var owner = UUID.randomUUID();
        var p = store.create(owner, "Virtual liquids", new BlockPos(6, 4, 6));
        var wheel = new BlockPos(1, 1, 1);
        var water = wheel.south();
        store.place(owner, p.id(), wheel, ModBlocks.PRIMITIVE_WATER_WHEEL.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        var still = store.place(owner, p.id(), water, Blocks.WATER.defaultBlockState());
        var recipe = br.com.quantumindustries.recipe.MechanicalProcesses.find(level,
                net.minecraft.world.item.Items.OAK_LOG.getDefaultInstance()).value();
        var setup = new EngineeringSimulation.Settings(1, false, 0);
        var stationary = new EngineeringSimulation(still, recipe, setup);
        stationary.tick();
        check(stationary.snapshot().capacity() == 0, "still water cannot turn the wheel");
        store.remove(owner, p.id(), water);
        var falling = Blocks.WATER.defaultBlockState().setValue(net.minecraft.world.level.block.LiquidBlock.LEVEL, 8);
        p = store.place(owner, p.id(), water, falling);
        var wet = new EngineeringSimulation(p, recipe, setup);
        for (int n = 0; n < 20; n++) wet.tick();
        check(wet.snapshot().capacity() > 0 && wet.snapshot().angles().get(wheel) != 0, "placed falling water drives wheel");
        var thermal = new BlockPos(4, 1, 4);
        store.place(owner, p.id(), thermal, ModBlocks.THERMOELECTRIC_GENERATOR.get().defaultBlockState());
        store.place(owner, p.id(), thermal.below(), Blocks.MAGMA_BLOCK.defaultBlockState());
        p = store.place(owner, p.id(), thermal.above(), falling);
        var cooled = new EngineeringSimulation(p, recipe, setup);
        for (int n = 0; n < 40; n++) cooled.tick();
        check(cooled.snapshot().diagnosticCell() != null && !"unsupported".equals(cooled.snapshot().status()),
                "thermoelectric-only project reports the generator instead of a sawmill diagnostic");
        check(cooled.snapshot().generatedFe() > 0 && cooled.snapshot().generatedFe() == cooled.snapshot().storedFe(),
                "placed water and magma generate conserved virtual FE");
        check(EngineeringCatalog.canPlace(Blocks.LAVA.defaultBlockState()), "lava can be placed");
        store.delete(owner, p.id());
    }

    private static void command(ServerStartedEvent event, FakePlayer player, String arguments) {
        event.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack(),
                "quantum:engenharia " + arguments);
    }

    private static void rejected(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("invalid operation accepted");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
