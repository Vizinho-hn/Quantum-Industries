package br.com.quantumindustries.qa;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.parts.PartHelper;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.util.AEColor;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEParts;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.IndustrialController;
import net.minecraft.client.Minecraft;
import br.com.quantumindustries.orders.QuantumComputer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import rearth.oritech.block.base.entity.MachineBlockEntity;
import rearth.oritech.util.MultiblockMachineController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Future;

/** Opt-in integrated server. The harness supplies power and raw materials, never intermediate products. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class OritechPreview extends FactoryScene<OritechPreview.View> {
    enum View {
        FACTORY, ONLINE, RACKS, RACKS_FAST, RACKS_MIX, STANDARD, ACCELERATED, MANY_CPUS, PARALLEL, SPLIT, STOCK;
        boolean racks() { return this == RACKS || this == RACKS_FAST || this == RACKS_MIX; }
        boolean extraMachines() { return this == PARALLEL || this == SPLIT; }
        int processors() { return this == MANY_CPUS ? 64 : this == SPLIT ? 3 : 1; }
    }
    private static final boolean TURBO = "oritech_turbo".equals(System.getProperty("quantumindustries.productionPreview"));
    private static final OritechPreview RUN = switch (System.getProperty("quantumindustries.productionPreview", "")) {
        case "oritech" -> new OritechPreview(Arrays.copyOf(View.values(), View.SPLIT.ordinal()));
        case "oritech_split", "oritech_turbo" -> new OritechPreview(View.FACTORY, View.ONLINE, View.SPLIT, View.STOCK);
        default -> null;
    };
    private static final BlockPos PORT = ChamberRig.REAR.above();
    private static final BlockPos HUB = PORT.north(3).below(2);
    private static final int LOT = 4;
    private static final String RESULT = "accelerator_ring";
    private final List<Station> stations = new ArrayList<>();
    private final Map<String, Integer> raw = new LinkedHashMap<>();
    private ChamberRig rig;
    private QuantumLineTrial nativeLine;
    private QuantumComputer desk;
    private Future<ICraftingPlan> plan;
    private volatile boolean finished;
    private long startTick, submitted, startedNs;
    private int before;
    private int received, busyPeak;
    private long deliveryTick, wallMs;

    private record Target(String name, int count) {}
    private static final List<Target> PARTS = List.of(new Target("superconductor", 4),
            new Target("industrial_glass", 8), new Target("steel_ingot", 12));
    private List<Target> targets;
    private int nextTarget;
    private long planning, calculationStart;

    private OritechPreview(View... views) { super(views); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN != null) RUN.client();
    }
    @Override protected boolean screen(View view) { return view == View.STOCK; }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.report() == null || menu.catalog() == null || menu.link() == null) return false;
        TerminalHand.park(game);
        TerminalHand.find(game, item(RESULT));
        return true;
    }
    @Override protected int timeoutTicks() { return 6000; }
    @Override protected int duration(View view) {
        return switch (view) {
            case FACTORY -> 185;
            case ONLINE -> 90;
            case STOCK -> 50;
            default -> finished ? 1 : Integer.MAX_VALUE;
        };
    }
    @Override protected String result() {
        if (TURBO) return "Four accelerator rings on three virtual CPUs with 12 Oritech machines at 4x.";
        return targets == PARTS ? "Three concurrent ME suborders supplied one native Quantum order for four Oritech rings."
                : "Four Oritech batches on virtual Quantum CPUs plus 12 memory racks per native order, with and without bank Cu.";
    }

    private static Item item(String name) {
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(name.contains(":") ? name : "oritech:" + name));
        if (item == net.minecraft.world.item.Items.AIR) throw new AssertionError("Unknown " + name);
        return item;
    }
    private static AEItemKey key(String name) { return AEItemKey.of(item(name)); }
    private static void block(ServerLevel level, BlockPos pos, String name) {
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(name));
        if (block == Blocks.AIR) throw new AssertionError("Unknown " + name);
        place(level, pos, block);
    }
    private static void cable(ServerLevel level, ServerPlayer player, BlockPos pos, boolean dense) {
        if (level.getBlockEntity(pos) != null) throw new AssertionError("Cable collision " + pos);
        var part = dense ? AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT) : AEParts.SMART_CABLE.item(AEColor.TRANSPARENT);
        if (PartHelper.setPart(level, pos, null, player, part) == null) throw new AssertionError("Cable " + pos);
    }

    private static class Station {
        final MachineBlockEntity machine;
        final String product;
        final PatternProviderBlockEntity provider;
        final ItemStack pattern;
        long active, first, last, power;
        final List<Long> spans = new ArrayList<>();
        Station(MachineBlockEntity machine, PatternProviderBlockEntity provider, String product, ItemStack pattern) {
            this.machine = machine;
            this.provider = provider;
            this.product = product;
            this.pattern = pattern;
        }
        void supply(long elapsed) {
            try (var tx = Transaction.openRoot()) {
                int supplied = machine.getEnergyLookup(Direction.UP).insert(100_000, tx);
                tx.commit();
                if (elapsed >= 0 && supplied > 0) {
                    power += supplied;
                    if (active == 0 || last + 1 != elapsed) {
                        spans.add(elapsed);
                        spans.add(elapsed);
                    } else spans.set(spans.size() - 1, elapsed);
                    if (active++ == 0) first = elapsed;
                    last = elapsed;
                }
            }
        }
        void enable() { provider.getLogic().getPatternInv().setItemDirect(0, pattern.copy()); }
    }

    private void process(ServerPlayer player, ServerLevel level, String type, String product, int amount, String... inputs) {
        int index = stations.size();
        int x = new int[]{-9, -6, -3, 2, 5, 8}[index % 6];
        BlockPos branch = HUB.offset(x, 0, index < 6 ? -2 : -8);
        BlockPos pos = branch.north(2).above();
        block(level, pos, "oritech:" + type);
        var machine = (MachineBlockEntity) level.getBlockEntity(pos);
        if (machine instanceof MultiblockMachineController controller) {
            for (int i = 0; i < controller.getCorePositions().size(); i++) {
                var core = controller.getNextMissingCore();
                check(core != null && level.isEmptyBlock(core), "blocked core " + type + " " + core);
                block(level, core, "oritech:machine_core_1");
            }
            check(controller.initMultiblock(level.getBlockState(pos)), "assembly " + type);
        }
        check(machine.isAssembled(level.getBlockState(pos)), "offline " + type);
        if (product.equals("flux_gate")) machine.cycleInputMode();
        cable(level, player, branch.north(), false);
        block(level, pos.below(), "ae2:pattern_provider");
        cable(level, player, pos.east().below(), false);
        cable(level, player, pos.east(), false);
        check(PartHelper.setPart(level, pos.east(), Direction.WEST, player, AEParts.IMPORT_BUS.asItem()) != null, "import bus");
        var provider = (PatternProviderBlockEntity) level.getBlockEntity(pos.below());
        var pattern = PatternDetailsHelper.encodeProcessingPattern(
                Arrays.stream(inputs).map(name -> new GenericStack(key(name), 1)).toList(),
                List.of(new GenericStack(key(product), amount)));
        var station = new Station(machine, provider, product, pattern);
        if (index < 10) station.enable();
        stations.add(station);
    }

    private void crafting(ServerLevel level, PatternProviderBlockEntity provider, int slot, String output, int amount, String... slots) {
        var inputs = Arrays.stream(slots).map(n -> n.isEmpty() ? ItemStack.EMPTY : new ItemStack(item(n))).toList();
        var grid = CraftingInput.of(3, 3, inputs);
        var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level).orElseThrow(() -> new AssertionError(output));
        var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe, inputs.toArray(ItemStack[]::new),
                new ItemStack(item(output), amount), false, false);
        provider.getLogic().getPatternInv().setItemDirect(slot, pattern);
    }

    private void install(ServerPlayer player, ServerLevel level) {
        rig = ChamberRig.install(player, level);
        rig.installDilution(player);
        desk = rig.desk();
        menu(player);
        check(desk.bind(player), "owner");
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        for (var p : BlockPos.betweenClosed(HUB.offset(-13, -1, -16), HUB.offset(13, 8, 2))) {
            int dx = p.getX() - HUB.getX();
            int dz = p.getZ() - HUB.getZ();
            boolean lane = Math.floorMod(-dz, 6) == 4;
            place(level, p.immutable(), p.getY() < HUB.getY()
                    ? (lane ? Blocks.POLISHED_DEEPSLATE : Math.abs(dx) == 1 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE)
                    : Blocks.AIR);
        }
        for (var p : BlockPos.betweenClosed(ChamberRig.ORIGIN.offset(-14, -1, 3), ChamberRig.ORIGIN.offset(14, 8, 8))) {
            if (p.getY() >= ChamberRig.ORIGIN.getY() && Math.abs(p.getX() - ChamberRig.ORIGIN.getX()) >= 12)
                place(level, p.immutable(), Blocks.AIR);
        }
        nativeLine = new QuantumLineTrial(desk, level);
        block(level, PORT, "ae2:interface");
        block(level, PORT.above(), "ae2:creative_energy_cell");
        block(level, PORT.west(), "ae2:drive");
        var drive = (DriveBlockEntity)level.getBlockEntity(PORT.west());
        drive.getInternalInventory().setItemDirect(0, new ItemStack(item("ae2:item_storage_cell_16k")));
        block(level, PORT.east(), "ae2:pattern_provider");
        block(level, PORT.east().above(), "ae2:molecular_assembler");
        var grid = (PatternProviderBlockEntity)level.getBlockEntity(PORT.east());
        String steel = "steel_ingot", red = "minecraft:redstone", iron = "minecraft:iron_ingot";
        String stone = "minecraft:stone", glass = "minecraft:glass", carbon = "coal_dust", alloy = "electrum_ingot";
        String plastic = "plastic_sheet", nickel = "nickel_ingot", flux = "fluxite", sculk = "minecraft:sculk";
        String enderic = "enderic_compound", adamant = "adamant_ingot", pane = "industrial_glass";
        crafting(level, grid, 0, "minecraft:redstone_torch", 1, red, "", "", "minecraft:stick", "", "", "", "", "");
        crafting(level, grid, 1, "iron_plating", 2, stone, steel, stone, steel, iron, steel, stone, steel, stone);
        crafting(level, grid, 2, pane, 4, glass, steel, glass, steel, "iron_plating", steel, glass, steel, glass);
        crafting(level, grid, 3, "dubious_container", 1, "", plastic, "", enderic, adamant, enderic, enderic, adamant, enderic);
        crafting(level, grid, 4, RESULT, 1, "", steel, "", steel, "minecraft:redstone_torch", steel, "superconductor", pane, pane);

        block(level, HUB, "ae2:controller");
        for (int i = 1; i <= 3; i++) cable(level, player, PORT.north(i), false);
        cable(level, player, HUB.above(), false);
        for (int i = 1; i <= 8; i++) cable(level, player, HUB.north(i), true);
        for (int z : new int[]{2, 8}) {
            for (int x = -9; x <= 8; x++) if (x != 0) cable(level, player, HUB.north(z).offset(x, 0, 0), true);
        }
        process(player, level, "pulverizer", carbon, 1, "minecraft:coal");
        process(player, level, "foundry", steel, 1, iron, carbon);
        process(player, level, "centrifuge", "carbon_fibre_strands", 1, carbon);
        process(player, level, "assembler", "processing_unit", 1, plastic, "carbon_fibre_strands", alloy, red);
        process(player, level, "assembler", "flux_gate", 1, "processing_unit", flux, flux, "platinum_ingot");
        process(player, level, "assembler", "superconductor", 4, "flux_gate", alloy, "dubious_container", "energite_ingot");
        process(player, level, "centrifuge", enderic, 1, sculk);
        process(player, level, "foundry", adamant, 1, "minecraft:diamond", nickel);
        process(player, level, "foundry", alloy, 1, "minecraft:gold_ingot", red);
        process(player, level, "foundry", "energite_ingot", 1, nickel, flux);
        process(player, level, "pulverizer", carbon, 1, "minecraft:coal");
        process(player, level, "centrifuge", enderic, 1, sculk);

        raw.put("minecraft:coal", 25);
        raw.put(iron, 25);
        raw.put(glass, 8);
        raw.put(stone, 4);
        raw.put("minecraft:stick", 4);
        raw.put(red, 7);
        raw.put("minecraft:gold_ingot", 2);
        raw.put("platinum_ingot", 1);
        raw.put(nickel, 3);
        raw.put("minecraft:diamond", 2);
        raw.put(flux, 3);
        raw.put(plastic, 2);
        raw.put(sculk, 4);
    }

    private IGridNode node(ServerLevel level) {
        return GridHelper.getNodeHost(level, PORT).getGridNode(Direction.SOUTH);
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        finished = false;
        if (view == View.FACTORY) {
            install(player, level);
            SupplyLinePreview.camera(player, HUB.north(3), 17.3, 37, 31, 1.6);
        } else if (view == View.ONLINE) {
            check(desk.workAllowed(), "chamber " + rig.rack().condition());
            desk.industrial().configure(desk, IndustrialController.CPU | IndustrialController.CHANNELS);
            SupplyLinePreview.camera(player, HUB.north(4).west(6), 5.5, 165, 22, 1.2);
        } else if (view == View.STOCK) {
            menu(player);
        } else if (view.racks()) {
            if (view == View.RACKS_FAST) check(desk.toggleAcceleration(), "rack acceleration");
            nativeLine.setup(player, node(level), view.name());
            if (view == View.RACKS_MIX) SupplyLinePreview.camera(player, ChamberRig.REAR.east(4), 5, 148, 15, 1.1);
            else SupplyLinePreview.camera(player, ChamberRig.REAR, 7, view == View.RACKS ? 30 : -30, 22, 1);
        } else {
            if (desk.accelerated() != (view != View.STANDARD)) check(desk.toggleAcceleration(), "acceleration");
            int delta = view.processors() - desk.industrial().processors();
            if (delta != 0) desk.industrial().changeProcessors(desk, delta);
            if (view.extraMachines()) {
                stations.get(10).enable();
                stations.get(11).enable();
            }
            if (TURBO) {
                menu(player);
                check(desk.boosts().report(player).size() == stations.size(), "provider discovery");
                for (var station : stations) {
                    var be = station.machine;
                    check(desk.boosts().configure(player, be.getBlockPos(), be.getBlockState().getBlock().asItem(), 2),
                            "virtual boost " + be.getBlockPos());
                }
            }
            targets = view == View.SPLIT ? PARTS : List.of(new Target(RESULT, LOT));
            nextTarget = 0;
            planning = 0;
            plan = null;
            submitted = startTick = -1;
            received = busyPeak = 0;
            deliveryTick = 0;
            for (var station : stations) {
                station.active = station.first = station.last = station.power = 0;
                station.spans.clear();
            }
            var storage = node(level).getGrid().getStorageService().getInventory();
            before = Math.toIntExact(storage.getAvailableStacks().get(key(RESULT)));
            for (var entry : raw.entrySet()) {
                var k = key(entry.getKey());
                check(storage.getAvailableStacks().get(k) == 0, "leftover " + k);
                check(storage.insert(k, entry.getValue(), Actionable.MODULATE, IActionSource.ofPlayer(player)) == entry.getValue(), "fill " + k);
            }
            SupplyLinePreview.camera(player, HUB.north(view.extraMachines() ? 10 : 4)
                    .east(view == View.STANDARD ? 5 : 2), 6, 160, 21, 1.2);
        }
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        nativeLine.supply();
        long tick = level.getGameTime();
        for (var station : stations) station.supply(startTick > 0 && !finished ? tick - startTick : -1);
        if (view == View.FACTORY && age == 70) rig.fill();
        if (view == View.STOCK) {
            if (age == 6) rig.open(player);
            check(desk.inventory().countItem(item(RESULT)) == LOT, "missing rings in terminal");
            return;
        }
        if (view.ordinal() < View.RACKS.ordinal() || age < 65 || finished) return;
        check(age < 4200, "order stalled");
        if (view.racks()) {
            finished = nativeLine.measure(level, node(level), age);
            return;
        }
        var terminal = node(level);
        var grid = terminal.getGrid();
        var service = grid.getCraftingService();
        var source = IActionSource.ofPlayer(player);
        var stock = grid.getStorageService().getInventory().getAvailableStacks();
        if (startTick < 0) {
            System.out.println("QI_BENCH " + view + " accelerated=" + desk.accelerated() + " cpus=" + service.getCpus().size()
                    + " channels=" + grid.getPathingService().getUsedChannels() + " status=" + desk.industrial().status());
            check(service.getCpus().size() == view.processors() && desk.workAllowed(), "Quantum not ready");
            for (var station : stations) {
                check(!service.getCraftingFor(key(station.product)).isEmpty(), "unavailable " + station.product);
                check(stock.get(key(station.product)) == 0, "pre-existing " + station.product);
            }
            check(!service.getCraftingFor(key(RESULT)).isEmpty(), "unavailable " + RESULT);
            startTick = tick;
            startedNs = System.nanoTime();
        }
        if (plan == null) {
            // In the split experiment the test operator reserves the first dust for the fibre branch.
            if (nextTarget == 1 && stations.get(2).active == 0) return;
            var requester = new ICraftingSimulationRequester() {
                @Override public IActionSource getActionSource() { return source; }
                @Override public IGridNode getGridNode() { return terminal; }
            };
            var target = targets.get(nextTarget);
            calculationStart = tick;
            plan = service.beginCraftingCalculation(level, requester, key(target.name()), target.count(),
                    CalculationStrategy.REPORT_MISSING_ITEMS);
        } else if (submitted < 0 && plan.isDone()) {
            ICraftingPlan job;
            try { job = plan.get(); } catch (Exception ex) { throw new AssertionError(ex); }
            job.missingItems().forEach(e -> System.out.println("QI_BENCH missing " + e.getKey() + " x" + e.getLongValue()));
            job.patternTimes().forEach((p, n) -> System.out.println("QI_BENCH pattern " + p.getPrimaryOutput() + " x" + n));
            check(!job.simulation(), "incomplete ME plan");
            if (view != View.SPLIT) {
                check(job.patternTimes().size() == 15, "plan " + job.patternTimes().size());
                check(job.patternTimes().values().stream().mapToLong(Long::longValue).sum() == 74, "recipe count");
            }
            var cpu = service.getCpus().stream().filter(candidate -> !candidate.isBusy()).findFirst().orElseThrow();
            check(cpu.getAvailableStorage() == 4096 && !cpu.isBusy(), "virtual CPU");
            var result = service.submitJob(job, null, cpu, true, source);
            check(result.successful(), "rejected " + result.errorCode());
            planning += tick - calculationStart;
            System.out.println("QI_BENCH submitted=" + cpu.getName().getString() + " bytes=" + job.bytes()
                    + " target=" + targets.get(nextTarget) + " tick=" + (tick - startTick));
            if (++nextTarget < targets.size()) {
                plan = null;
                return;
            }
            submitted = tick;
            if (view == View.SPLIT)
                check(desk.request(item(RESULT), LOT, QuantumComputer.Mode.CRAFT), "native ring request");
        } else if (submitted >= 0) {
            long elapsed = tick - startTick;
            int busy = (int)service.getCpus().stream().filter(cpu -> cpu.isBusy()).count();
            busyPeak = Math.max(busyPeak, busy);
            check(service.getCpus().size() == view.processors() && desk.workAllowed(), "CPU disconnected");
            if (elapsed % 200 == 0) {
                var items = new StringBuilder();
                for (var station : stations) {
                    items.append(station.product).append('=').append(station.active).append('/').append(station.machine.progress.get()).append(' ');
                }
                System.out.println("QI_BENCH " + view + " tick=" + elapsed + " " + items + " chamber=" + rig.rack().condition());
            }
            int done = view == View.SPLIT ? desk.inventory().countItem(item(RESULT))
                    : Math.toIntExact(stock.get(key(RESULT))) - before;
            if (done != received) {
                received = done;
                System.out.println("QI_BENCH delivery " + view + " tick=" + elapsed + " rings=" + done);
            }
            if (done >= LOT) {
                if (deliveryTick == 0) {
                    deliveryTick = elapsed;
                    wallMs = (System.nanoTime() - startedNs) / 1_000_000;
                }
                if (elapsed < deliveryTick + 10) return;
                check(done == LOT && busyPeak == targets.size(), "output " + done + " busy " + busyPeak);
                if (view == View.SPLIT) {
                    check(desk.queued() == 0 && !desk.occupied() && stock.get(key(RESULT)) == before, "split handoff");
                    check(desk.industrial().supplied() == 32, "expected 32 ME items, got " + desk.industrial().supplied());
                    for (var name : raw.keySet()) check(desk.inventory().countItem(item(name)) == 0, "remaining " + name);
                    for (var part : PARTS) check(desk.inventory().countItem(item(part.name())) == 0, "remaining " + part);
                    System.out.println("QI_BENCH handoff imports=" + desk.industrial().supplied()
                            + " nativeTick=" + (submitted - startTick) + " operations=" + desk.operations());
                }
                raw.keySet().forEach(name -> check(stock.get(key(name)) == 0, "unused " + name));
                for (String intermediate : List.of("iron_plating", "industrial_glass", "minecraft:redstone_torch", "dubious_container"))
                    check(stock.get(key(intermediate)) == 0, "surplus " + intermediate);
                check(grid.getCraftingService().getCpus().stream().noneMatch(cpu -> cpu.isBusy()), "CPU still busy");
                for (int i = 0; i < stations.size(); i++) {
                    var station = stations.get(i);
                    check(stock.get(key(station.product)) == 0, "surplus " + station.product);
                    check((i < 10 || view.extraMachines()) == (station.active > 0), "unexpected machine use " + i);
                    System.out.println("QI_BENCH station " + view + " index=" + i + " item=" + station.product
                            + " active=" + station.active + " first=" + station.first + " last=" + station.last + " power=" + station.power + " spans=" + station.spans);
                }
                long work = stations.stream().mapToLong(s -> s.active).sum();
                long power = stations.stream().mapToLong(s -> s.power).sum();
                if (TURBO) {
                    check(desk.boosts().consumption() == 12 * 16 && desk.boosts().loadUnits() == 12, "boost budget");
                    check(work >= Math.ceilDiv(2925, 4) && work <= Math.ceilDiv(2925, 4) + 74, "Oritech turbo work " + work);
                } else check(work == 2925, "Oritech work " + work);
                check(power == 201600, "Oritech energy " + power);
                System.out.println("QI_BENCH machineTicks=" + work + " upgradesFEt=" + desk.boosts().consumption());
                System.out.println("QI_BENCH result " + view + " rings=" + done + " ticks=" + deliveryTick
                        + " planning=" + planning + " wallMs=" + wallMs
                        + " cpus=" + view.processors() + " busyPeak=" + busyPeak + " power=" + power);
                finished = true;
            }
        }
    }
}
