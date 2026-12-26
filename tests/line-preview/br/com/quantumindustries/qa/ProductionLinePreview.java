package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.MachineBoosts;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.orders.WorkshopNetwork;
import br.com.quantumindustries.relay.OrbitFixture;
import br.com.quantumindustries.facility.StellarProgress;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.facility.OrbitalStructure.section;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import com.google.gson.JsonParser;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.essentia.jar.AbstractBlockEntityJar;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityInfusionMatrix;
import com.leclowndu93150.thaumaturge.content.infusion.BlockEntityPedestal;
import com.leclowndu93150.thaumaturge.content.infusion.MatrixEnvironment;
import com.mojang.brigadier.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import me.jddev0.ep.block.entity.AssemblingMachineBlockEntity;
import me.jddev0.ep.inventory.IEnergizedPowerItemStackHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.OrbitPreview.BASE;

/** One order from physical stores. The raw scenario measures replenishment separately. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ProductionLinePreview extends FactoryScene<ProductionLinePreview.View> {
    enum View { RAW_EMPTY, RAW_STOCK, RAW_PROBE, RAW_END, WARMUP, END, WORKSHOP, NETWORK, QUOTE, LOCAL, PAIR, ORBITAL, BATCH, RESULT }
    private static final boolean RAW = Boolean.getBoolean("quantumindustries.lineRaw");
    private static final boolean LUNA = RAW && Boolean.getBoolean("quantumindustries.lineLuna");
    private static final boolean WIRELESS = RAW || Boolean.getBoolean("quantumindustries.lineWireless");
    private static final boolean BOOST = RAW || Boolean.getBoolean("quantumindustries.lineBoost");
    private static final boolean BATCH = RAW || Boolean.getBoolean("quantumindustries.lineBatch");
    private static final java.util.Set<String> TOOLS = java.util.Set.of(
            "thaumaturge:primordial_pearl", "mysticalagriculture:master_infusion_crystal", "ironfurnaces:rainbow_coal");
    private static final ProductionLinePreview RUN = "production_line".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new ProductionLinePreview() : null;
    private static final BlockPos FEED = ChamberRig.REAR.north(3);
    private static final BlockPos ALTAR = FEED.north(14);
    private static final String[] ASPECTS = {"praecantatio", "potentia", "alienis", "ordo", "perditio", "metallum"};
    private final OrbitPreview orbit = new OrbitPreview();
    private final List<BarrelBlockEntity> supplies = new ArrayList<>();
    private final List<AbstractBlockEntityJar> jars = new ArrayList<>();
    private final List<IEnergizedPowerItemStackHandler> machines = new ArrayList<>();
    private BlockEntityInfusionMatrix matrix;
    private ChamberRig rig;
    private QuantumComputer desk;
    private ItemStack plan;
    private Item star;
    private int serial, issued, lastOps, peak, remotePeak, infusionCount;
    private boolean wasCrafting, restored, programmed;
    private int shelfPeak, storageWait, overflowPeak;
    private final java.util.Set<Item> originals = new java.util.HashSet<>();
    private volatile boolean done;
    private volatile int clientProducts;
    private View searched;
    private boolean incremented, watching;
    private int networkClicks, paidTicks, assemblyTicks, ritualTicks;
    private long upgradeFE;
    private volatile boolean networkSeen;
    private int typingTicks, letters;
    private int visibleTicks;
    private long screenClosedMs = -1, firstStarMs = -1;
    private volatile boolean searchComplete;
    private volatile boolean canClick, watched;
    private volatile long clickedAt;
    private long started, charge, n2, baseline, orbital, nanos, requestStart, fees;
    private final List<ItemStack> returned = new ArrayList<>();

    private ProductionLinePreview() {
        super(RAW ? new View[]{View.WARMUP, View.END, View.WORKSHOP, View.NETWORK, View.RAW_EMPTY, View.RAW_STOCK, View.RAW_PROBE, View.RAW_END}
                : BATCH && (WIRELESS || BOOST)
                ? new View[]{View.WARMUP, View.END, View.WORKSHOP, View.NETWORK, View.QUOTE, View.BATCH, View.RESULT}
                : BATCH ? new View[]{View.WARMUP, View.END, View.WORKSHOP, View.QUOTE, View.BATCH, View.RESULT}
                : new View[]{View.WARMUP, View.END, View.WORKSHOP, View.QUOTE, View.LOCAL, View.PAIR, View.ORBITAL, View.RESULT});
    }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer))
            RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN != null) RUN.client();
    }

    @Override protected int timeoutTicks() { return 72_000; }
    @Override protected int duration(View view) { return done ? 1 : Integer.MAX_VALUE; }
    @Override protected boolean screen(View view) { return view == View.RAW_EMPTY || view == View.RAW_STOCK || view == View.RAW_END || view == View.NETWORK || view == View.QUOTE || view == View.BATCH || view == View.RESULT; }
    @Override protected String result() {
        if (RAW) return "Orbital batches. Ops=" + desk.operations() + ". Stars delivered = " + desk.inventory().countItem(star) + ". See BATCH_RESULT.";
        if (BATCH) return "Two ATM Stars from one terminal click in " + orbital + " ticks, including unattended production.";
        return "Two ATM Stars by infusion. Local " + baseline + " ticks, orbital " + orbital + " ticks. See QI_LINE and QI_TIMING.";
    }
    private void block(ServerLevel level, BlockPos pos, String id) {
        var block = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
        check(block != null && block != Blocks.AIR, "missing " + id);
        place(level, pos, block);
    }
    private void wire(ServerLevel level, BlockPos pos) {
        if (!WIRELESS) place(level, pos, ModBlocks.DATA_BUS.get());
    }
    private void build(ServerPlayer player, ServerLevel level) {
        rig = ChamberRig.install(player, level);
        rig.installDilution(player);
        if (WIRELESS) {
            place(level, ChamberRig.REAR, Blocks.AIR);
            for (int x=-3; x<=2; x++) place(level, ChamberRig.REAR.below().east(x), Blocks.AIR);
        }
        desk = rig.desk();
        for (var pos : BlockPos.betweenClosed(FEED.offset(-11,-2,-23), FEED.offset(11,7,2)))
            place(level, pos.immutable(), pos.getY() < FEED.getY() ? Blocks.POLISHED_DEEPSLATE : Blocks.AIR);
        for (int i=0; i<=3; i++) wire(level, ChamberRig.REAR.below().north(i));
        for (int x=-7; x<=7; x++) wire(level, FEED.below().offset(x,0,0));
        for (int x : new int[]{-6,-3,3,6}) {
            var pos = FEED.offset(x,0,0);
            block(level, pos, "energizedpower:assembling_machine");
            block(level, pos.above(), "energizedpower:creative_battery_box");
            var machine = (AssemblingMachineBlockEntity)level.getBlockEntity(pos);
            machines.add((IEnergizedPowerItemStackHandler)machine.getItemHandlerCapability(null));
        }
        for (int x : new int[]{-7,-5,-4,4,5,7}) {
            var pos = FEED.offset(x,0,1);
            wire(level, pos.below());
            place(level, pos, Blocks.BARREL);
            var barrel = (BarrelBlockEntity)level.getBlockEntity(pos);
            var named = new ItemStack(Blocks.BARREL);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("QI"));
            barrel.applyComponentsFromItemStack(named);
            check(barrel.getCustomName() != null, "barrel label");
            supplies.add(barrel);
        }
        block(level, FEED.east(1), "extendedcrafting:ultimate_table");
        if (RAW) {
            if (LUNA) {
                for (int i = 0; i < 4; i++) {
                    var pos = FEED.offset(2*i-3, 0, -4);
                    block(level, pos, "energizedpower:" + (i < 2 ? "alloy_furnace" : i == 2 ? "compressor" : "energizer"));
                    if (i >= 2) block(level, pos.above(), "energizedpower:creative_battery_box");
                }
            }
            place(level, process(0), Blocks.FURNACE);
            block(level, process(1), "ironfurnaces:iron_furnace");
            block(level, process(2), "energizedpower:powered_furnace");
            for (int i = 3; i < 5; i++) {
                block(level, process(i), "energizedpower:fluid_transposer");
                transposer(level, i).setMode(true);
            }
            for (int i = 2; i < 5; i++) block(level, process(i).above(), "energizedpower:creative_battery_box");
        }
        for (int z=0; z<=15; z++) wire(level, FEED.below(2).north(z));
        for (int y=-1; y<=2; y++) wire(level, ALTAR.north().above(y));
        block(level, ALTAR, "thaumaturge:pedestal_arcane");
        for (int x : new int[]{-1,1}) for (int z : new int[]{-1,1})
            block(level, ALTAR.offset(x,0,z), "thaumaturge:pillar_arcane");
        for (int x : new int[]{-3,0,3}) for (int z : new int[]{-3,0,3})
            if (x != 0 || z != 0) block(level, ALTAR.offset(x,0,z), "thaumaturge:pedestal_arcane");
        for (int distance : BATCH ? new int[]{5,6} : new int[]{5}) {
            addJars(level, distance);
        }
        for (var color : DyeColor.values()) {
            int x = 5+color.ordinal()/4, z = 2+color.ordinal()%4;
            for (int dx : new int[]{x,-x}) for (int dz : new int[]{z,-z})
                block(level, ALTAR.offset(dx,0,dz), "thaumaturge:candle_" + color.getName());
        }
        var top = ALTAR.above(2);
        block(level, top, "thaumaturge:infusion_matrix");
        matrix = (BlockEntityInfusionMatrix)level.getBlockEntity(top);
        check(MatrixEnvironment.validLocation(level, top), "invalid altar");
        var survey = MatrixEnvironment.survey(level, top);
        check(survey.stabilityReplenish() >= 1.6f && survey.pedestals().size() >= 7, "altar " + survey);
        matrix.onRightClick(level, player);
        check(matrix.isActive(), "altar is inactive");
        var network = WorkshopNetwork.scan(level, desk.getBlockPos());
        System.out.println("QI_LINE wired=" + network.cables() + " devices=" + network.deviceCount()
                + " stability=" + survey.stabilityReplenish() + " pedestals=" + survey.pedestals().size());
        check(!network.conflict() && !network.oversized() && network.reaches(top) != WIRELESS
                && network.reaches(FEED.east(1)) != WIRELESS && network.reaches(FEED.east(3)) != WIRELESS, "data bus");
        close(player);
        SupplyLinePreview.camera(player, FEED.north(6), 12, 158, 22, 1.3);
    }
    private void connect(ServerPlayer player, ServerLevel level) {
        menu(player);
        if (!WIRELESS) return;
        var base = desk.getBlockPos();
        var top = ALTAR.above(2);
        check(WorkshopNetwork.scan(level, base).cables() == rig.rack().radius(), "external cable");
        ReceiverChecks.module(rig, player);
        var nearby = WorkshopNetwork.scan(level, base);
        check(!nearby.reaches(top) && nearby.reaches(FEED.east(1)), "proximity vs receiver");
        for (int x : new int[]{-6,-3,3,6}) check(nearby.reaches(FEED.east(x)), "assembler range");
        for (var barrel : supplies) check(nearby.reaches(barrel.getBlockPos()), "barrel range");
        check(!desk.boosts().configure(player, top, matrix.getBlockState().getBlock().asItem(), 4), "unpaired boost");
        ReceiverChecks.fit(player, top);
    }
    private void stations(ServerPlayer player, ServerLevel level) {
        var top = ALTAR.above(2);
        var base = desk.getBlockPos();
        var network = WorkshopNetwork.scan(level, base);
        check(network.reaches(top), "no matrix at " + top);
        var report = FactorySurvey.read(0, player, desk);
        long stations = report.links().stream().filter(l -> l.kind() == FactoryReport.Kind.WORKSTATION
                && l.parent().equals(base) == WIRELESS).count();
        long barrels = report.links().stream().filter(l -> l.kind() == FactoryReport.Kind.SUPPLY
                && l.parent().equals(base) == WIRELESS).count();
        System.out.println("HEAT network stations=" + stations + " barrels=" + barrels);
        check(stations == (LUNA ? 15 : RAW ? 11 : 6) && barrels == 6, "routing " + report.links());
        if (LUNA) {
            var compressor = FEED.offset(1, 0, -4);
            check(desk.boosts().configure(player, compressor, level.getBlockState(compressor).getBlock().asItem(), 4),
                    "compressor upgrade");
        }
        if (RAW) for (int i = 2; i < 5; i++) {
            var pos = process(i);
            check(desk.boosts().configure(player, pos, level.getBlockState(pos).getBlock().asItem(), 4), "process upgrade");
        }
        if (BOOST) for (int x : new int[]{-6,-3,3,6}) {
            var pos = FEED.east(x);
            check(desk.boosts().configure(player, pos, level.getBlockState(pos).getBlock().asItem(), RAW ? 2 : 4), "assembler upgrade");
        }
        System.out.println("QI_LINE radio=" + WIRELESS + " boost=" + BOOST + " stations=" + stations + " barrels=" + barrels
                + " matrixDistance=" + Math.sqrt(top.distSqr(base)) + " externalCables=" + (network.cables()-rig.rack().radius()));
        rig.open(player);
    }
    private boolean network(Minecraft game, ComputerMenu menu) {
        TerminalHand.park(game);
        if (networkClicks == 0) {
            BiofuelPanelPreview.press(game, "cpu.network");
            networkClicks++;
            return false;
        }
        if (menu.upgrades().size() != (LUNA ? 9 : RAW ? 8 : 5)) return false;
        var matrix = menu.upgrades().stream().filter(e -> e.pos().equals(ALTAR.above(2))).findFirst().orElseThrow();
        if (networkClicks == 1) {
            TerminalHand.find(game, matrix.item());
            networkClicks++;
            return false;
        }
        if (networkClicks == 2) {
            TerminalHand.device(game, 0);
            networkClicks++;
            return false;
        }
        if (BOOST && networkClicks == 3) {
            TerminalHand.click(game, 375, 194, 0, 0);
            networkClicks++;
            return false;
        }
        networkSeen = menu.upgrades().stream().allMatch(e -> e.tier() ==
                (RAW && e.pos().getZ() == FEED.getZ() ? 2 : BOOST ? 4 : 0));
        return networkSeen;
    }
    private void addJars(ServerLevel level, int distance) {
        for (int x : new int[]{-distance,distance}) for (int z=-1; z<=1; z++) {
            var pos = ALTAR.offset(x,0,z);
            block(level, pos, "thaumaturge:jar_normal");
            jars.add((AbstractBlockEntityJar)level.getBlockEntity(pos));
        }
    }
    private void isolateReturns(ServerPlayer p) {
        // Account for and put aside empty containers and reusable tools before repeating the same order.
        for (int i = 0; i < QuantumComputer.INPUT_END; i++) {
            var stack = desk.inventory().getItem(i);
            if (stack.isEmpty() || stack.is(star)) continue;
            returned.add(stack.copy());
            check(p.getInventory().add(desk.inventory().removeItemNoUpdate(i)), "no room for returns");
        }
        desk.inventory().setChanged();
        System.out.println("QI_LINE removed from second run=" + returned);
    }
    private void stock(ServerLevel level) {
        // External input manifest contains only source materials. None are supplied after the order.
        var parser = new ItemParser(level.registryAccess());
        int slot = 0, amount = 0;
        try {
            var inputs = JsonParser.parseString(Files.readString(Path.of("line-inputs.json"))).getAsJsonObject();
            for (var entry : inputs.entrySet()) {
                var item = parser.parse(new StringReader(entry.getKey()));
                var type = item.createItemStack(1);
                originals.add(type.getItem());
                String id = BuiltInRegistries.ITEM.getKey(type.getItem()).toString();
                check(!id.startsWith("allthetweaks:") && !id.startsWith("kubegroovy:atm_star_shard")
                        && !id.equals("mysticalagradditions:creative_essence"), "pre-made " + id);
                int copies = BATCH && !TOOLS.contains(id) ? 2 : 1;
                for (int left = entry.getValue().getAsInt() * copies; left>0;) {
                    int count = Math.min(type.getMaxStackSize(), left);
                    var barrel = supplies.get(slot / 27);
                    check(barrel.getItem(slot % 27).isEmpty(), "unconsumed input " + slot);
                    barrel.setItem(slot++ % 27, type.copyWithCount(count));
                    amount += count;
                    left -= count;
                }
            }
            System.out.println("QI_LINE inputs=" + inputs.size() + " stacks=" + slot + " units=" + amount);
        } catch (Exception e) { throw new IllegalStateException("physical supply manifest", e); }
        for (int n=0; n<jars.size(); n++) {
            int i = n % ASPECTS.length;
            int quantity = (i == 0 || i == 2 || i == 4) ? 192 : 128;
            var aspect = ResourceKey.create(IAspect.REGISTRY_KEY, Identifier.parse("thaumaturge:" + ASPECTS[i]));
            jars.get(n).setStorageContents(aspect, quantity);
            check(jars.get(n).amount() == quantity, "jar " + n);
        }
    }

    private void use(ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, plan);
        var level = player.level();
        level.getBlockState(pos).useItemOn(plan, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
    private MatrioshkaBrain brain(ServerLevel level) {
        return (MatrioshkaBrain)level.getServer().getLevel(Level.END).getBlockEntity(BASE);
    }
    /** Remove one mandatory ingredient temporarily and replay the previous server quote. */
    private void checkShortage() {
        var route = CascadeReport.quote(0, desk, star, 1).options().stream()
                .filter(path -> path.key().startsWith("line/")).findFirst().orElseThrow();
        var item = BuiltInRegistries.ITEM.getValue(Identifier.parse("stellaris:heart_of_luna_trophy"));
        long before = desk.fees();
        for (var barrel : supplies) for (int slot = 0; slot < barrel.getContainerSize(); slot++) {
            if (!barrel.getItem(slot).is(item)) continue;
            var held = barrel.removeItem(slot, 1);
            try {
                long start = System.nanoTime();
                check(!desk.orderRoute(star, 1, QuantumComputer.Mode.CRAFT, route.key(), route), "accepted stale quote");
                check(!desk.occupied() && desk.queued() == 0 && desk.fees() == before, "charged incomplete order");
                System.out.println("QI_LINE staleRejectedMs=" + (System.nanoTime()-start)/1e6 + " missing=" + item);
            } finally {
                check(barrel.getItem(slot).isEmpty(), "unexpected change during quote");
                barrel.setItem(slot, held);
            }
            return;
        }
        throw new AssertionError("missing test ingredient");
    }

    private void prepareOrder(ServerPlayer player, ServerLevel level, boolean remote) {
        check(desk.workAllowed() && desk.accelerated() && desk.queued() == 0 && !desk.occupied(), "idle");
        check(TerminalLink.read(0,player,desk).state() != TerminalLink.State.ONLINE, "ME network");
        check(remote ? desk.orbitalLanes() > 0 : desk.orbitalLanes() == -1, "orbital lanes " + desk.orbitalLanes());
        check(!matrix.isCrafting() && matrix.stability() >= 20, "altar not ready");
        if (remote) {
            charge = brain(level).cost();
            n2 = brain(level).used();
        }
        requestStart = System.nanoTime();
        fees = desk.fees();
        started = level.getGameTime();
        issued = lastOps = desk.operations();
        shelfPeak = storageWait = overflowPeak = 0;
        peak = remotePeak = infusionCount = 0;
        restored = programmed = wasCrafting = false;
    }
    private void request(ServerPlayer player, ServerLevel level, boolean remote) {
        prepareOrder(player, level, remote);
        nanos = System.nanoTime();
        var report = CascadeReport.quote(0, desk, star, 1);
        long previewNs = System.nanoTime() - nanos;
        var line = report.options().stream().filter(o -> o.key().startsWith("line/")).findFirst().orElse(null);
        System.out.println("QI_LINE quoteMs=" + previewNs/1e6 + " paths=" + report.options().stream()
                .map(CascadeReport.Option::key).toList() + " steps=" + report.stages().size() + " charge=" + report.energy());
        check(line != null && !line.usesMe() && !line.atomic(), "no independent chain");
        check(report.stages().stream().filter(stage -> BuiltInRegistries.ITEM.getKey(stage.output()).getPath()
                .startsWith("atm_star_shard_")).count() == 5, "expected five intermediates");
        nanos = System.nanoTime();
        check(desk.orderRoute(star, 1, QuantumComputer.Mode.CRAFT, line.key(), line), "order");
        long requestNs = System.nanoTime()-nanos;
        var order = desk.order(0);
        serial = order.serial();
        System.out.println("QI_LINE submitted=" + serial + " route=" + order.route() + " recheckMs=" + requestNs/1e6);
        programmed = true;
    }
    private void observe(View view, ServerLevel level) {
        long elapsed = level.getGameTime() - started;
        if (BOOST) {
            int draw = desk.boosts().consumption();
            upgradeFE += draw;
            if (draw == 5 * MachineBoosts.cost(4)) paidTicks++;
            if (matrix.isCrafting()) ritualTicks++;
            for (var machine : machines) if (!machine.getStackInSlot(0).isEmpty()) assemblyTicks++;
        }
        if (matrix.isCrafting() && !wasCrafting) {
            infusionCount++;
            System.out.println("QI_LINE infusion=" + infusionCount + " tick=" + elapsed + " catalyst="
                    + ((BlockEntityPedestal)level.getBlockEntity(ALTAR)).getItem());
        }
        wasCrafting = matrix.isCrafting();
        if (!restored && matrix.isCrafting() && desk.inFlight() > 0) {
            var copy = (QuantumComputer)desk.getType().create(desk.getBlockPos(),desk.getBlockState());
            copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,level.registryAccess(),
                    desk.saveWithoutMetadata(level.registryAccess())));
            check(copy.queued() == 1 && copy.inFlight() == desk.inFlight()
                    && copy.order(0).route().equals(desk.order(0).route()), "receipts");
            restored = true;
        }
        peak = Math.max(peak, desk.inFlight());
        remotePeak = Math.max(remotePeak, desk.remoteFlights());
        if (desk.state().name().equals("STOCK")) {
            check(++storageWait < 100, "shelf blocked");
        } else storageWait = 0;
        if (elapsed % 500 == 0 || desk.operations() != lastOps) {
            int shelf = 0, buffered = 0;
            for (int i=0; i<QuantumComputer.INPUT_END; i++) if (!desk.inventory().getItem(i).isEmpty()) shelf++;
            for (var barrel : supplies) for (int i=0; i<barrel.getContainerSize(); i++) {
                var entry = barrel.getItem(i);
                if (!entry.isEmpty() && !originals.contains(entry.getItem())) buffered++;
            }
            shelfPeak = Math.max(shelfPeak, shelf);
            overflowPeak = Math.max(overflowPeak, buffered);
            lastOps = desk.operations();
            System.out.println("QI_LINE " + view + " t=" + elapsed + " completed=" + (lastOps-issued) + " running="
                    + desk.inFlight() + " remote=" + desk.remoteFlights() + " state=" + desk.state()
                    + " waiting=" + desk.hint() + " altar=" + matrix.isCrafting() + " stability=" + matrix.stability());
        }
        if (elapsed > 0 && elapsed % 250 == 0 && !desk.occupied() && desk.queued() != 0) {
            br.com.quantumindustries.orders.LineDiagnostics.explain(level, desk, star);
        }
        check(elapsed < 14_400, "stalled " + desk.state() + " " + desk.hint());
        if (desk.queued() != 0 || desk.occupied()) return;
        long requestMs = (System.nanoTime() - requestStart) / 1_000_000;
        LineTiming.report(view.name().toLowerCase(java.util.Locale.ROOT));
        var tasks = CascadeReport.order(0, desk, serial).stages();
        for (var stage : tasks)
            System.out.println("QI_LINE built " + view + " " + stage.output() + " x" + stage.made() + " via " + stage.machine());
        int targets = BATCH ? 2 : 1;
        check(restored && infusionCount == 2 * targets && lastOps - issued >= 40 * targets, "short-circuit " + (lastOps-issued));
        if (BATCH) {
            check(watched && visibleTicks > 0, "never received the live order");
            check(firstStarMs > 0 && screenClosedMs > 0 && screenClosedMs < requestMs, "unattended production");
            System.out.println("QI_LINE batchWindows visibleTicks=" + visibleTicks + " closedMs=" + screenClosedMs
                    + " firstMs=" + firstStarMs + " secondMs=" + requestMs);
            for (var tool : TOOLS) check(desk.inventory().countItem(BuiltInRegistries.ITEM.getValue(Identifier.parse(tool))) == 1,
                    "reusable tool lost or duplicated " + tool);
        }
        check(!matrix.isCrafting() && jars.stream().allMatch(jar -> jar.amount() == 0), "unused essentia");
        for (var barrel : supplies) for (int i = 0; i < barrel.getContainerSize(); i++)
            check(barrel.getItem(i).isEmpty(), "unused input " + barrel.getBlockPos() + " " + barrel.getItem(i));
        for (var machine : machines) for (int i=0; i<=4; i++) check(machine.getStackInSlot(i).isEmpty(), "unused slot");
        check(desk.inventory().countItem(star) == (view == View.LOCAL ? 1 : 2), "stars");
        if (view == View.LOCAL) {
            check(remotePeak == 0, "remote before pairing");
            baseline = elapsed;
        } else {
            orbital = elapsed;
            var brain = brain(level);
            check(remotePeak > 0 && brain.cost() > charge && brain.used() > n2, "no orbital work");
            System.out.println("QI_LINE orbitalFE=" + (brain.cost()-charge) + " orbitalN2=" + (brain.used()-n2));
        }
        if (BOOST) {
            check(paidTicks > 0 && assemblyTicks > 0 && ritualTicks > 0, "unpaid or no machine work");
            System.out.println("QI_LINE paidTicks=" + paidTicks + " upgradeFE=" + upgradeFE + " assemblyTicks="
                    + assemblyTicks + " ritualTicks=" + ritualTicks);
        }
        System.out.println("QI_LINE PASS " + view + " ticks=" + elapsed + " requestMs=" + requestMs
                + " computerFE=" + (desk.fees()-fees) + " peak=" + peak + " orbitalPeak=" + remotePeak
                + " operations=" + (lastOps-issued) + " shelfPeak=" + shelfPeak + " overflowPeak=" + overflowPeak
                + " stars=" + desk.inventory().countItem(star));
        done = true;
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (view == View.END && RAW) {
            if (game.level == null || game.level.dimension() != Level.END || StellarProgress.read(game.level) < StellarProgress.FINISHED) return false;
            System.out.println("RAW_SKY client="+StellarProgress.read(game.level));
            return true;
        }
        if (!screen(view)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.catalog() == null || menu.report() == null) return false;
        if (view == View.NETWORK) return network(game, menu);
        if (view == View.BATCH) return followBatch(game, menu);
        if (view == View.RESULT && BATCH) {
            // After delivery, measure a warm open with one character every 150 ms.
            String key = BuiltInRegistries.ITEM.getKey(star).toString();
            if (typingTicks++ == 0) {
                TerminalHand.park(game);
                TerminalHand.search(game, "");
            }
            if (typingTicks % 3 == 0 && letters < key.length()) {
                check(game.screen.charTyped(new net.minecraft.client.input.CharacterEvent(key.charAt(letters++))),
                        "search focus");
            }
            searchComplete = letters == key.length();
            return searchComplete;
        }
        if (searched != view) {
            if (view == View.RAW_EMPTY || view == View.RAW_STOCK) TerminalHand.recipe(game, star);
            else if (view == View.RAW_END) TerminalHand.find(game, Items.ENDER_EYE);
            else if (view == View.QUOTE) {
                int count = menu.catalog().flags().size();
                clientProducts = count;
                System.out.println("QI_LINE catalog on client=" + count);
                check(count > 16_384 && menu.catalog().has(star, br.com.quantumindustries.orders.CatalogReport.CRAFT),
                        "truncated catalog");
                TerminalHand.recipe(game, star);
            }
            else TerminalHand.find(game, star);
            TerminalHand.park(game);
            searched = view;
            return false;
        }
        if (view != View.QUOTE) return true;
        var report = menu.cascade();
        if (report == null || report.target() == null || report.target().item() != star) return false;
        if (BATCH && !incremented && report.target().total() == 1) {
            TerminalHand.click(game, 201, 74, TerminalHand.LEFT, 0);
            incremented = true;
            return false;
        }
        return report.target().total() == (BATCH ? 2 : 1)
                && report.options().stream().anyMatch(route -> route.key().startsWith("line/"))
                && BiofuelPanelPreview.find(game, "terminal.make") != null;
    }

    /** Follow the player's real click through the terminal packet, then leave the live queue visible. */
    private boolean followBatch(Minecraft game, ComputerMenu menu) {
        if (!canClick) return false;
        if (clickedAt == 0) {
            var quote = menu.cascade();
            check(quote != null && quote.target().total() == 2 && quote.options().size() == 1, "batch quote");
            clickedAt = System.nanoTime();
            TerminalHand.click(game, 306, 168, TerminalHand.LEFT, 0);
            return false;
        }
        if (!watching) {
            if (menu.queued() == 0) return false;
            check(menu.queued() == 1 && BiofuelPanelPreview.find(game, "terminal.view.0") != null, "stock after confirm");
            BiofuelPanelPreview.press(game, "terminal.craft");
            TerminalHand.park(game);
            watching = true;
            return false;
        }
        var live = menu.cascade();
        if (live == null || live.target() == null || live.target().serial() <= 0) return false;
        check(live.target().item() == star && live.target().total() == 2, "wrong live order");
        if (!watched) {
            System.out.println("QI_LINE batchLive=" + live.target() + " stages=" + live.stages().size()
                    + " clickToLiveMs=" + (System.nanoTime()-clickedAt)/1e6);
            watched = true;
        }
        return true;
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        done = false;
        System.out.println("QI_LINE view=" + view);
        switch (view) {
            case WARMUP -> {}
            case END -> {
                star = BuiltInRegistries.ITEM.getValue(Identifier.parse("allthetweaks:atm_star"));
                check(star != Items.AIR, "no ATM Star");
                plan = OrbitFixture.confirmed(player, SupplyLinePreview.ORIGIN);
                player.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        BASE.getCenter().add(0,6,4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case WORKSHOP -> { telescope=false; player.teleport(new TeleportTransition(level.getServer().overworld(),
                    ChamberRig.ORIGIN.getCenter().add(0,1,4), Vec3.ZERO, 180, 20, TeleportTransition.DO_NOTHING)); }
            case NETWORK -> connect(player, level);
            case RAW_EMPTY -> {
                player.closeContainer();
                menu(player);
                check(desk.toggleAcceleration() && desk.accelerated(), "quantum mode");
                use(player,rig.rack().getBlockPos());
            }
            case RAW_STOCK, RAW_PROBE, RAW_END -> {
                player.closeContainer();
                menu(player);
                if (view == View.RAW_STOCK) fillRaw();
            }
            case QUOTE -> {
                if (WIRELESS || BOOST) player.closeContainer();
                menu(player);
                check(desk.toggleAcceleration() && desk.accelerated(), "quantum mode");
                if (BATCH) use(player, rig.rack().getBlockPos());
                stock(level);
            }
            case PAIR -> {
                menu(player);
                use(player, rig.rack().getBlockPos());
                check(desk.orbitalLanes() != -1, "pairing");
                isolateReturns(player);
                stock(level);
            }
            case BATCH -> {
                LineTiming.report("terminal");
                br.com.quantumindustries.orders.LineDiagnostics.verifyCatalog(level, desk, clientProducts);
                check(player.containerMenu instanceof ComputerMenu && desk.orbitalLanes() > 0, "terminal or pairing");
            }
            case LOCAL, ORBITAL -> {
                if (view == View.LOCAL) {
                    LineTiming.report("terminal");
                    br.com.quantumindustries.orders.LineDiagnostics.verifyCatalog(level, desk, clientProducts);
                }
                player.closeContainer();
                menu(player);
                player.connection.teleport(FEED.getX()+.5, FEED.getY(), FEED.getZ()-3.5, 180, 3);
                programmed = false;
            }
            case RESULT -> {
                if (BATCH) player.closeContainer();
                menu(player);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer p, ServerLevel level) {
        if (rig != null) rig.battery().receiveEnergy(512);
        if (RAW && rig != null && level.dimension() == Level.OVERWORLD) monitorProcesses(level);
        if (done) {
            check(!screen(view) || age < 800 || view == View.BATCH, "client did not receive " + view);
            return;
        }
        if (view == View.WARMUP) { done = age > 600; return; }
        if (view == View.END) {
            if (level.dimension() != Level.END || age < 50) return;
            if (orbit.brain == null) {
                for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++)
                    if (!level.isPositionEntityTicking(BASE.offset(16*x,0,16*z))) return;
                orbit.setup(p, level);
                orbit.build(p, 6, 12);
                orbit.finish(p, level);
                CabinetPreview.stand(p, BASE);
                check(orbit.brain.configure(p, 2), "four nodes");
                use(p, BASE);
                check(orbit.brain.authorized() && OrbitalPlanItem.key(plan) != null, "publish");
                close(p);
                SupplyLinePreview.camera(p, BASE, 28, 148, 23, 11.6);
                if (RAW) {
                    hardware = orbit.brain.plan().scan(level, p.getUUID());
                    check(hardware.port(MATERIAL_INLET).supply(new ItemStack(br.com.quantumindustries.ModItems.PHASE_CHIP.get(), 2)), "isolated commissioning");
                }
            }
            if (!RAW) {
                done = age > 250 && orbit.brain.available() == 4;
                return;
            }
            for(int i=0;i<4;i++) hardware.port(section(2,i),FE_INLET).receiveEnergy(256);
            if (age > 92) {
                telescope=true;
                p.connection.teleport(BASE.getX()+13.9,BASE.getY()+22.4-p.getEyeHeight(),BASE.getZ()+17.6,180,-27);
            }
            if (age%100==0) System.out.println("RAW_SKY age="+age+" progress="+StellarProgress.read(level)+" mask="+orbit.brain.orbitalBuilders()+" boards="+orbit.brain.boards()+" ready="+orbit.brain.available());
            check(age < 1460,"construction timed out");
            if (orbit.brain.cycles()>=2 && StellarProgress.read(level)==StellarProgress.FINISHED && orbit.brain.available()==4) {
                System.out.println("RAW_SKY server="+StellarProgress.read(level)+" commissioned="+orbit.brain.commissioned()+" authorized="+orbit.brain.authorized()+" boards="+orbit.brain.boards()+" cost="+orbit.brain.cost()+" n2="+orbit.brain.used());
                done=true;
            }

            return;
        }
        if (level.dimension() != Level.OVERWORLD || view == View.WORKSHOP && age < 45) return;
        if (rig == null) build(p,level);
        if (view == View.WORKSHOP) {
            if (age == 95) rig.fill();
            done = age > 250 && desk.workAllowed() && matrix.stability() >= 20;
        } else if (view == View.NETWORK) {
            if (age == 30) stations(p, level);
            check(age < 500, "upgrade list or click failed " + desk.boosts().report(p));
            done = age >= 90 && networkSeen;
        } else if (view == View.RAW_EMPTY || view == View.RAW_STOCK || view == View.RAW_END) {
            if (age == 4) LineTiming.begin();
            if (age == 12) {
                check(desk.workAllowed() && desk.accelerated() && desk.orbitalLanes() > 0, "paired");
                
                rig.open(p);
            }
            if (age == 62 && view != View.RAW_END) quoteRaw(level,view);
            if (age == 100) {
                LineTiming.report(view.name());
                if (view == View.RAW_END) {
                    snapshotRaw(level,"beforeCancel");
                    check(desk.cancel(0) && desk.queued() == 0, "cancel pending order");
                    snapshotRaw(level,"afterCancel");
                    try {
                        check(Files.mismatch(Path.of("totals-beforeCancel.json"), Path.of("totals-afterCancel.json")) == -1, "cancellation changed stock");
                    } catch (java.io.IOException ex) { throw new IllegalStateException(ex); }
                }
                done = true;
            }
        } else if (view == View.RAW_PROBE) {
            audit(level);
        } else if (view == View.QUOTE || view == View.RESULT) {
            if (age == 6 && (view == View.QUOTE || BATCH)) LineTiming.begin();
            if (age == 7) {
                long before = System.nanoTime();
                rig.open(p);
                System.out.println("QI_LINE terminalOpenMs=" + (System.nanoTime()-before)/1e6);
            }
            if (age == 35 && view == View.QUOTE) {
                var quote = CascadeReport.quote(0,desk,star,BATCH ? 2 : 1);
                System.out.println("QI_LINE routes=" + quote.options().stream().map(CascadeReport.Option::key).toList());
                if (quote.options().stream().noneMatch(option -> option.key().startsWith("line/"))) {
                    br.com.quantumindustries.orders.LineDiagnostics.explain(level, desk, star);
                    throw new AssertionError("no independent route");
                }
            }
            if (view == View.RESULT && BATCH) {
                check(age < 320, "slow search did not finish");
                if (age >= 108 && searchComplete) {
                    LineTiming.report("reopen");
                    done = true;
                }
            } else done = age > 55;
        } else if (view == View.BATCH) {
            // Closing the window must not cancel a queued order. Only the initial click needs a menu.
            if (age < 240) check(p.containerMenu instanceof ComputerMenu, "lost terminal before ordering");
            if (age == 30) LineTiming.begin();
            if (age == 230) LineTiming.report("idle-batch");
            if (age == 240) {
                prepareOrder(p, level, true);
                LineTiming.begin();
                canClick = true;
            }
            if (!programmed && clickedAt != 0 && desk.queued() != 0) {
                var order = desk.order(0);
                check(order.item() == star && order.total() == 2 && order.route().startsWith("line/"), "wrong batch");
                serial = order.serial();
                requestStart = clickedAt;
                programmed = true;
                System.out.println("QI_LINE batchAccepted=" + serial + " clickToOrderMs=" + (System.nanoTime()-clickedAt)/1e6);
            }
            check(age < 380 || programmed && watched, "batch click or live report timed out");
            if (programmed) {
                long ms = (System.nanoTime() - clickedAt) / 1_000_000;
                if (p.containerMenu instanceof ComputerMenu) visibleTicks++;
                if (firstStarMs < 0 && desk.inventory().countItem(star) == 1) {
                    firstStarMs = ms;
                    System.out.println("QI_LINE firstDelivery=" + ms + " remaining=" + desk.queued());
                    if (p.containerMenu instanceof ComputerMenu) p.closeContainer();
                }
                if (screenClosedMs < 0 && !(p.containerMenu instanceof ComputerMenu)) {
                    screenClosedMs = ms;
                    System.out.println("QI_LINE terminalClosed=" + ms + " remaining=" + desk.queued());
                }
                observe(view,level);
            }
        } else if (view == View.PAIR) {
            done = age > 50 && desk.orbitalLanes() > 0 && matrix.stability() >= 20;
        } else {
            if (age == 5 && view == View.LOCAL) checkShortage();
            if (age == 30) LineTiming.begin();
            if (age == 230) LineTiming.report("idle-" + view.name().toLowerCase(java.util.Locale.ROOT));
            if (age == 240) LineTiming.begin();
            if (age == 241) request(p,level, view == View.ORBITAL);
            if (programmed) observe(view,level);
        }
    }

    private static BlockPos process(int i) { return FEED.offset(-4 + 2*i, 0, -2); }
    private static me.jddev0.ep.block.entity.FluidTransposerBlockEntity transposer(ServerLevel level, int i) {
        return (me.jddev0.ep.block.entity.FluidTransposerBlockEntity)level.getBlockEntity(process(i));
    }

    private int water = 64_000;
    private final int[] busy = new int[5];
    private final String[] previousInput = new String[5];

    private int waterLeft(ServerLevel level) {
        int left = water;
        for (int i = 3; i < 5; i++) left += transposer(level, i).getFluidHandlerCapability(null).getAmountAsInt(0);
        return left;
    }

    private final String[] previousFab = new String[4];
    private void monitorProcesses(ServerLevel level) {
        if (LUNA) for (int i = 0; i < 4; i++) {
            var be = level.getBlockEntity(FEED.offset(2*i-3, 0, -4));
            var handler = i < 2 ? ((me.jddev0.ep.block.entity.AlloyFurnaceBlockEntity)be).getItemHandlerCapability(null)
                    : i == 2 ? ((me.jddev0.ep.block.entity.CompressorBlockEntity)be).getItemHandlerCapability(null)
                    : ((me.jddev0.ep.block.entity.EnergizerBlockEntity)be).getItemHandlerCapability(null);
            var input = ((IEnergizedPowerItemStackHandler)handler).getStackInSlot(0);
            String name = input.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
            if (!input.isEmpty() && !name.equals(previousFab[i]))
                System.out.println("FABRICATE machine=" + i + " item=" + name + " tick=" + age);
            previousFab[i] = name;
        }
        for (int i = 0; i < 5; i++) {
            ItemStack input;
            if (i < 2) {
                var furnace = (net.minecraft.world.Container)level.getBlockEntity(process(i));
                input = furnace.getItem(0);
            } else {
                var handler = i == 2 ? ((me.jddev0.ep.block.entity.PoweredFurnaceBlockEntity)
                        level.getBlockEntity(process(i))).getItemHandlerCapability(null)
                        : transposer(level, i).getItemHandlerCapability(null);
                input = ((IEnergizedPowerItemStackHandler)handler).getStackInSlot(0);
            }
            if (i >= 3 && water > 0) {
                var tank = transposer(level, i).getFluidHandlerCapability(null);
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    int accepted = tank.insert(0, net.neoforged.neoforge.transfer.fluid.FluidResource.of(
                            net.minecraft.world.level.material.Fluids.WATER), Math.min(1000, water), tx);
                    tx.commit();
                    water -= accepted;
                }
            }
            String name = input.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
            if (!input.isEmpty()) {
                busy[i]++;
                if (!name.equals(previousInput[i])) System.out.println("HEAT feed=" + i + " item=" + name + " tick=" + age);
            }
            previousInput[i] = name;
        }
    }

    private long orbitBase, nitrogenBase;
    private br.com.quantumindustries.facility.Blueprint.Survey hardware;
    private static volatile boolean telescope;
    @SubscribeEvent public static void zoom(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov e) {
        if (RAW && telescope && e.usedConfiguredFov()) e.setFOV(38);
    }
    // Isolated QA input. A table roll checks the installed pack's loot, not boss combat or travel.
    private void lunarLoot(ServerLevel level) {
        var id = Identifier.parse("stellaris:heart_of_luna");
        var entity = BuiltInRegistries.ENTITY_TYPE.getValue(id).create(level,
                net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        check(entity != null, "missing lunar boss");
        var params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, entity)
                .withParameter(LootContextParams.ORIGIN, desk.getBlockPos().getCenter())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        var key = net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                Identifier.parse("stellaris:entities/heart_of_luna"));
        var drops = new ArrayList<ItemStack>();
        level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params, drops::add);
        var trophy = BuiltInRegistries.ITEM.getValue(Identifier.parse("stellaris:heart_of_luna_trophy"));
        var loot = drops.stream().filter(st -> st.is(trophy)).findFirst().orElseThrow();
        check(loot.getCount() == 1, "lunar trophy");
        for (var barrel : supplies) for (int i = 0; i < barrel.getContainerSize(); i++) {
            if (barrel.getItem(i).isEmpty()) {
                barrel.setItem(i, loot);
                System.out.println("LUNA table=" + key + " deposits=" + loot);
                return;
            }
        }
        throw new AssertionError("no free loot slot");
    }

    private void fillRaw() {
        int slot = 0;
        try {
            var inputs = JsonParser.parseString(Files.readString(Path.of(System.getProperty("quantumindustries.rawFile", "line-raw.json")))).getAsJsonObject();
            for (var entry : inputs.entrySet()) {
                Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(entry.getKey()));
                check(item != Items.AIR, entry.getKey());
                int left = entry.getValue().getAsInt();
                while (left > 0) {
                    int amount = Math.min(new ItemStack(item).getMaxStackSize(),left);
                    var stack = new ItemStack(item,amount);
                    if (List.of(Items.ENDER_PEARL,Items.BLAZE_ROD,Items.DIRT,Items.SAND,Items.GRAVEL,
                            Items.CACTUS, Items.COAL).contains(item)) {
                        check(desk.supply(stack), "supply " + item);
                    } else {
                        var b = supplies.get(slot / 27);
                        b.setItem(slot++ % 27,stack);
                    }
                    left -= amount;
                }
            }
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private int work, last, remoteEver, firstOps;
    private long click;
    private boolean fed;
    private void snapshotRaw(ServerLevel level,String label) {
        var stacks=new java.util.TreeMap<String,Integer>();
        for (var inventory : java.util.stream.Stream.concat(java.util.stream.Stream.of((net.minecraft.world.Container)desk.inventory()),
                supplies.stream()).toList()) for(int i=0;i<inventory.getContainerSize();i++) {
            var stack=inventory.getItem(i);
            if (!stack.isEmpty()) stacks.merge(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),stack.getCount(),Integer::sum);
        }
        try { Files.writeString(Path.of("totals-"+label+".json"),new com.google.gson.Gson().toJson(stacks)); }
        catch(Exception e) {throw new RuntimeException(e);}
        System.out.println("HEAT phase=" + label + " waterUsed=" + (64000 - waterLeft(level))
                + " busy=" + java.util.Arrays.toString(busy)
                + " fuel=" + ((net.minecraft.world.Container)level.getBlockEntity(process(0))).getItem(1) + "/"
                + ((net.minecraft.world.Container)level.getBlockEntity(process(1))).getItem(1));
        System.out.println("BATCH_RESULT phase="+label+" ticks="+age+" last="+last+" ops="+desk.operations()
             +" fees="+desk.fees()+" remotePeak="+remoteEver+" remoteFE="+(brain(level).cost()-orbitBase)
             +" remoteN2="+(brain(level).used()-nitrogenBase)+" lanes="+desk.orbitalLanes()
             +" queue="+desk.queued()+" state="+desk.state()+" gap="+desk.hint()+" stars="+desk.inventory().countItem(star));
    }
    private void quoteRaw(ServerLevel level,View view) {
        check(desk.accelerated() && desk.orbitalLanes()>0 && jars.stream().allMatch(j->j.amount()==0),"rig");
        orbitBase=brain(level).cost(); nitrogenBase=brain(level).used();
        long start=System.nanoTime();
        var quote=CascadeReport.quote(0,desk,star,1);
        System.out.println("BATCH_QUOTE phase="+view+" elapsedMs="+(System.nanoTime()-start)/1e6+
               " options="+quote.options().stream().map(CascadeReport.Option::key).toList());
        snapshotRaw(level,view.name());
    }
    private void audit(ServerLevel level) {
        if(age==0) {
            LineTiming.begin();
            var q=CascadeReport.quote(0,desk,star,1);
            var option=q.options().stream().filter(CascadeReport.Option::partial).findFirst().orElse(null);
            click=System.nanoTime();
            boolean ok=option!=null && desk.orderRoute(star,1,QuantumComputer.Mode.CRAFT,option.key(),option);
            System.out.println("BATCH_START success="+ok+" orderMs="+(System.nanoTime()-click)/1e6);
            check(ok, "partial option unavailable");
        }
        remoteEver=Math.max(remoteEver,desk.remoteFlights());
        if(desk.operations()!=work) {
            work=desk.operations();
            last=age;
            System.out.println("BATCH_WORK ticks="+age+" elapsedMs="+(System.nanoTime()-click)/1e6+" ops="+work+
                    " remote="+desk.remoteFlights()+" state="+desk.state()+" hint="+desk.hint());
        }
        if (age>0 && age%100==0) System.out.println("BATCH_WAIT energy="+desk.energy()+" draw="+desk.boosts().consumption()+" age="+age+" status="+desk.state()+" hint="+desk.hint()+" active="+desk.inFlight()+" ops="+work);
        if (age > (LUNA ? 32_000 : 12_000) || age-last > (LUNA ? 3300 : 900)) {
            snapshotRaw(level, "timeout");
            throw new AssertionError("order never settled");
        }
        if (age-last >= 150 && !desk.occupied() && desk.state() == QuantumComputer.StateCode.MISSING) {
            LineTiming.report(fed?"restock":"star");
            snapshotRaw(level,fed?"restock":"star");
            check(desk.queued() == 1 && desk.inventory().countItem(star) == 0, "lost order or free star");
            if (!fed) {
                check(work > 0 && remoteEver > 0 && brain(level).cost() > orbitBase && brain(level).used() > nitrogenBase, "no orbital work");
                check(waterLeft(level) <= 30_000 && desk.operations() > 495, "concrete or progress missing");
                for (int ticks : busy) check(ticks > 0, "unused processing station");
                firstOps = work;
                if (LUNA) lunarLoot(level);
                var copy = (QuantumComputer)desk.getType().create(desk.getBlockPos(),desk.getBlockState());
                copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING,level.registryAccess(),desk.saveWithoutMetadata(level.registryAccess())));
                check(copy.queued()==1 && copy.order(0).route().equals(desk.order(0).route()),"lost pinned route");
                var barrel=supplies.getLast();
                while (!barrel.getItem(26).isEmpty() || !barrel.getItem(25).isEmpty()) {
                    int idx = supplies.indexOf(barrel);
                    check(idx > 0, "restock slots");
                    barrel = supplies.get(idx - 1);
                }
                barrel.setItem(26,new ItemStack(Items.DIRT,64));
                barrel.setItem(25,new ItemStack(Items.DIRT,17));
                System.out.println("BATCH_FEED dirt=81 roundTrip=true");
                fed=true;last=age;click=System.nanoTime();LineTiming.begin();
            } else {
                if (LUNA) check(!desk.hint().toString().contains("heart_of_luna_trophy"), "unrecognized boss loot");
                check(work >= firstOps + 10, "restock did not process the extra dirt");
                done = true;
            }
        }
    }
}
