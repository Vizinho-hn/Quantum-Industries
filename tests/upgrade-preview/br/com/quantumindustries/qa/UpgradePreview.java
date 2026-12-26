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
import appeng.parts.automation.ExportBusPart;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.MachineBoosts;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.orders.WorkshopNetwork;
import com.google.gson.JsonParser;
import com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity;
import com.klikli_dev.occultism.common.blockentity.SacrificialBowlBlockEntity;
import com.klikli_dev.occultism.util.ItemNBTUtil;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Future;
import mekanism.api.RelativeSide;
import mekanism.api.Upgrade;
import mekanism.common.lib.transmitter.TransmissionType;
import mekanism.common.tile.component.config.DataType;
import mekanism.common.tile.machine.TileEntityMetallurgicInfuser;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** End-to-end fixture. AE2 feeds both sides of each infuser. Occultism validates and consumes its own ritual. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class UpgradePreview extends FactoryScene<UpgradePreview.View> {
    enum View { LAB, NORMAL, TERMINAL, FAST, CHECKS, ALTAR, RITUAL, RETURN, WIRELESS, RECEIVER }
    private static final UpgradePreview RUN = "upgrades".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new UpgradePreview() : null;
    private static final BlockPos PORT = ChamberRig.REAR.above(), HUB = PORT.north(3).below(2);
    private static final BlockPos ALTAR = HUB.north(14).above(), CATCHER = ALTAR.east(2);
    private static final BlockPos[] BOWLS = {ALTAR.offset(1,0,0), ALTAR.offset(-1,0,0), ALTAR.north(), ALTAR.south()};
    private static final String INFUSER = "mekanism:metallurgic_infuser", GOLDEN = "occultism:golden_sacrificial_bowl";
    private static final String MATRIX = "occultism:dimensional_matrix";
    private static final String[] INPUTS = {"minecraft:copper_ingot", "mekanism:alloy_infused", "mekanism:alloy_reinforced", "mekanism:alloy_atomic"};
    private static final String[] EXTRA = {"minecraft:redstone", "mekanism:dust_diamond", "mekanism:dust_refined_obsidian"};
    private final TileEntityMetallurgicInfuser[] machines = new TileEntityMetallurgicInfuser[3];
    private final int[] work = new int[3], normalWork = new int[3];
    private final long[] used = new long[3], normalUsed = new long[3];
    private ChamberRig rig;
    private QuantumComputer desk;
    private GoldenSacrificialBowlBlockEntity bowl;
    private Future<ICraftingPlan> plan;
    private volatile boolean done;
    private int baseline, elapsed, paidTicks, phase, ritualDuration, normalRitual;
    private long startNanos, boostEnergy;
    private boolean submitted;
    private int clicks, offeringStep;
    private View clientView;
    private int wirelessWork;
    private long wirelessEnergy;

    private UpgradePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN != null) RUN.client();
    }
    @Override protected int timeoutTicks() { return 5800; }
    @Override protected int duration(View view) { return done ? 1 : Integer.MAX_VALUE; }
    @Override protected boolean screen(View view) { return view == View.TERMINAL || view == View.RETURN || view == View.RECEIVER; }
    @Override protected String result() { return "Virtual upgrades on Mekanism and Occultism. Check QI_UPGRADE logs for timing and resources."; }

    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (clientView != view) { clientView = view; clicks = 0; }
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.catalog() == null || menu.link() == null || menu.report() == null) return false;
        TerminalHand.park(game);
        if (clicks == 0) {
            BiofuelPanelPreview.press(game, "cpu.network");
            clicks++;
            return false;
        }
        if (menu.upgrades().size() != 4) return false;
        boolean ritual = view == View.RETURN || view == View.RECEIVER;
        if (clicks == 1) {
            TerminalHand.find(game, item(ritual ? GOLDEN : INFUSER));
            clicks++;
            return false;
        }
        if (clicks == 2) {
            TerminalHand.device(game, 0);
            clicks++;
            return false;
        }
        if (!ritual && clicks == 3) {
            TerminalHand.click(game, 375, 194, 0, 0);
            clicks++;
            return false;
        }
        return menu.upgrades().stream().anyMatch(e -> e.item() == item(ritual ? GOLDEN : INFUSER) && e.tier() == 4);
    }

    private static Item item(String name) {
        var result = BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
        if (result == null || result == net.minecraft.world.item.Items.AIR) throw new AssertionError(name);
        return result;
    }
    private static AEItemKey key(String name) { return AEItemKey.of(item(name)); }
    private static void block(ServerLevel level, BlockPos pos, String name) {
        var type = BuiltInRegistries.BLOCK.getValue(Identifier.parse(name));
        if (type == Blocks.AIR) throw new AssertionError(name);
        place(level, pos, type);
    }
    private static void wire(ServerPlayer player, BlockPos pos, boolean dense) {
        var cable = dense ? AEParts.SMART_DENSE_CABLE.item(AEColor.TRANSPARENT) : AEParts.SMART_CABLE.item(AEColor.TRANSPARENT);
        if (PartHelper.setPart(player.level(), pos, null, player, cable) == null) throw new AssertionError("wire " + pos);
    }
    private IGridNode node(ServerLevel level) { return GridHelper.getNodeHost(level, PORT).getGridNode(Direction.SOUTH); }

    private void install(ServerPlayer player, ServerLevel level) {
        rig = ChamberRig.install(player, level);
        rig.installDilution(player);
        desk = rig.desk();
        for (var p : BlockPos.betweenClosed(HUB.offset(-10, -2, -22), HUB.offset(10, 9, 2)))
            place(level, p.immutable(), p.getY() < HUB.getY() ? Blocks.POLISHED_DEEPSLATE : Blocks.AIR);
        block(level, PORT, "ae2:interface");
        block(level, PORT.above(), "ae2:creative_energy_cell");
        block(level, PORT.west(), "ae2:drive");
        var drive = (DriveBlockEntity)level.getBlockEntity(PORT.west());
        drive.getInternalInventory().setItemDirect(0, new ItemStack(item("ae2:item_storage_cell_16k")));
        block(level, HUB, "ae2:controller");
        for (int i = 1; i <= 3; i++) wire(player, PORT.north(i), false);
        wire(player, HUB.above(), false);
        for (int i = 1; i <= 2; i++) wire(player, HUB.north(i), true);
        for (int i = -5; i <= 5; i++) if (i != 0) wire(player, HUB.north(2).east(i), true);
        for (int i = 0; i < 3; i++) {
            BlockPos pos = HUB.north(4).east(i*5-5).above();
            wire(player, pos.below().south(), false);
            block(level, pos.below(), "ae2:pattern_provider");
            var provider = (PatternProviderBlockEntity)level.getBlockEntity(pos.below());
            var pattern = PatternDetailsHelper.encodeProcessingPattern(List.of(new GenericStack(key(INPUTS[i]), 1)),
                    List.of(new GenericStack(key(INPUTS[i+1]), 1)));
            provider.getLogic().getPatternInv().setItemDirect(0, pattern);
            block(level, pos, INFUSER);
            var tile = machines[i] = (TileEntityMetallurgicInfuser)level.getBlockEntity(pos);
            var faces = tile.getConfig().getConfig(TransmissionType.ITEM);
            faces.setDataType(DataType.INPUT, RelativeSide.BOTTOM);
            faces.setDataType(DataType.EXTRA, RelativeSide.fromDirections(tile.getDirection(), Direction.WEST));
            faces.setDataType(DataType.OUTPUT, RelativeSide.fromDirections(tile.getDirection(), Direction.EAST));
            wire(player, pos.west().below(), false);
            wire(player, pos.west(), false);
            var export = (ExportBusPart)PartHelper.setPart(level, pos.west(), Direction.EAST, player, AEParts.EXPORT_BUS.asItem());
            check(export != null, "extra bus");
            export.getConfig().setStack(0, new GenericStack(key(EXTRA[i]), 1));
            wire(player, pos.east().below(), false);
            wire(player, pos.east(), false);
            check(PartHelper.setPart(level, pos.east(), Direction.WEST, player, AEParts.IMPORT_BUS.asItem()) != null, "output bus");
        }
        circle(player, level);
        menu(player);
    }

    private void circle(ServerPlayer player, ServerLevel level) {
        // Read the installed guide's pattern so the test covers its real colors and dimensions.
        var path = Identifier.parse("occultism:modonomicon/multiblocks/craft_djinni.json");
        try (var reader = level.getServer().getResourceManager().getResourceOrThrow(path).openAsReader()) {
            var doc = JsonParser.parseReader(reader).getAsJsonObject();
            var rows = doc.getAsJsonArray("pattern").get(0).getAsJsonArray();
            for (int row = 0; row < rows.size(); row++) {
                String line = rows.get(row).getAsString();
                for (int col = 0; col < line.length(); col++) {
                    var pos = ALTAR.offset(col-line.length()/2, 0, row-rows.size()/2);
                    block(level, pos.below(), (col+row)%2 == 0 ? "occultism:otherstone" : "occultism:otherrock");
                    String mark = line.substring(col, col+1);
                    if (mark.equals("_") || mark.equals("0")) continue;
                    if (mark.equals("1")) {
                        level.setBlockAndUpdate(pos, Blocks.CANDLE.defaultBlockState()
                                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true));
                    } else if (mark.equals("2")) place(level, pos, Blocks.SKELETON_SKULL);
                    else block(level, pos, doc.getAsJsonObject("mapping").getAsJsonObject(mark).get("display").getAsString());
                }
            }
        } catch (java.io.IOException e) { throw new AssertionError(e); }
        // The bowl gets only a data connection. Its catcher returns the actual named stack via an ME import bus.
        var start = ChamberRig.REAR.below().west(3);
        for (int x = 0; x <= 5; x++) place(level, start.west(x), ModBlocks.DATA_BUS.get());
        for (int y = 1; y <= 2; y++) place(level, start.west(5).below(y), ModBlocks.DATA_BUS.get());
        for (int z = 1; z <= 17; z++) place(level, start.west(5).below(2).north(z), ModBlocks.DATA_BUS.get());
        for (int x = -7; x <= 0; x++) place(level, ALTAR.below(3).east(x), ModBlocks.DATA_BUS.get());
        place(level, ALTAR.below(2), ModBlocks.DATA_BUS.get());
        place(level, ALTAR.below(), ModBlocks.DATA_BUS.get());
        block(level, ALTAR, GOLDEN);
        bowl = (GoldenSacrificialBowlBlockEntity)level.getBlockEntity(ALTAR);
        for (int z = 0; z <= 13; z++) {
            var pos = HUB.below().north(z);
            place(level, pos, Blocks.AIR);
            wire(player, pos, false);
        }
        var under = ALTAR.below(2);
        for (var pos : List.of(under.south().east(), under.south().east(2), CATCHER.below(2),
                under.south().west(), under.west(), under.east(), under.east().north(), under.north())) {
            place(level, pos, Blocks.AIR);
            wire(player, pos, false);
        }
        for (int i = 0; i < BOWLS.length; i++) {
            var port = BOWLS[i].below();
            place(level, port, Blocks.AIR);
            wire(player, port, false);
            var arm = (ExportBusPart)PartHelper.setPart(level, port, Direction.UP, player, AEParts.EXPORT_BUS.asItem());
            check(arm != null, "offering bus " + i);
            arm.getConfig().setStack(0, new GenericStack(key(i == 3 ? "minecraft:ender_pearl" : "minecraft:quartz_block"), 1));
            block(level, BOWLS[i], "occultism:sacrificial_bowl");
        }
        place(level, CATCHER.below(), Blocks.AIR);
        wire(player, CATCHER.below(), false);
        block(level, CATCHER, "occultism:ritual_catcher");
        check(PartHelper.setPart(level, CATCHER.below(), Direction.UP, player, AEParts.IMPORT_BUS.asItem()) != null, "catcher bus");
    }

    private void fill(ServerPlayer player, String id, int amount) {
        var storage = node(player.level()).getGrid().getStorageService().getInventory();
        check(storage.insert(key(id), amount, Actionable.MODULATE, IActionSource.ofPlayer(player)) == amount, "ME input " + id);
    }
    private void begin(ServerPlayer player) {
        var level = player.level();
        var terminal = node(level);
        var grid = terminal.getGrid();
        check(desk.workAllowed() && grid.getCraftingService().getCpus().size() == 1, "no virtual CPU");
        check(grid.getStorageService().getInventory().getAvailableStacks().get(key(INPUTS[3])) == 0, "seed product");
        Arrays.fill(work, 0);
        Arrays.fill(used, 0);
        paidTicks = 0;
        boostEnergy = 0;
        fill(player, INPUTS[0], 1);
        for (int i = 0; i < 3; i++) fill(player, EXTRA[i], 1 << i);
        var requester = new ICraftingSimulationRequester() {
            @Override public IActionSource getActionSource() { return IActionSource.ofPlayer(player); }
            @Override public IGridNode getGridNode() { return terminal; }
        };
        plan = grid.getCraftingService().beginCraftingCalculation(level, requester, key(INPUTS[3]), 1,
                CalculationStrategy.REPORT_MISSING_ITEMS);
        submitted = false;
        elapsed = 0;
        startNanos = System.nanoTime();
    }
    private void run(ServerPlayer player, boolean fast) {
        var level = player.level();
        var grid = node(level).getGrid();
        var service = grid.getCraftingService();
        var inventory = grid.getStorageService().getInventory();
        if (!submitted && plan.isDone()) {
            ICraftingPlan job;
            try { job = plan.get(); } catch (Exception ex) { throw new AssertionError(ex); }
            check(!job.simulation() && job.patternTimes().size() == 3, "missing ME pattern");
            var cpu = service.getCpus().iterator().next();
            check(!cpu.isBusy() && cpu.getAvailableStorage() == 4096, "CPU");
            var result = service.submitJob(job, null, cpu, true, IActionSource.ofPlayer(player));
            check(result.successful(), "ME " + result.errorCode());
            submitted = true;
        }
        elapsed++;
        int cost = desk.boosts().consumption();
        if (cost > 0) paidTicks++;
        boostEnergy += cost;
        if (elapsed % 150 == 0) {
            for (var m : machines) System.out.println("QI_UPGRADE lane " + m.getBlockPos() + " progress=" + m.getOperatingTicks()
                    + " chemical=" + m.infusionTank.getStored() + " slots=" + m.getInventorySlots(null).stream().map(x -> x.getStack().toString()).toList());
        }
        check(elapsed < 1600, "infusion stalled " + Arrays.toString(work));
        var stock = inventory.getAvailableStacks();
        if (!submitted || stock.get(key(INPUTS[3])) == 0) return;
        check(stock.get(key(INPUTS[3])) == 1, "duplicate output");
        for (int i = 0; i < 3; i++) {
            var tile = machines[i];
            check(tile.getComponent().getUpgrades(Upgrade.SPEED) == 0, "physical speed upgrade");
            check(tile.infusionTank.isEmpty() && tile.getInventorySlots(null).stream().allMatch(s -> s.getStack().isEmpty()), "remainder " + i);
            check(stock.get(key(INPUTS[i])) == 0 && stock.get(key(EXTRA[i])) == 0 && used[i] > 0, "balance " + i);
        }
        System.out.println("QI_UPGRADE alloy fast=" + fast + " ticks=" + elapsed + " work=" + Arrays.toString(work)
                + " machineJ=" + Arrays.toString(used) + " boostFE=" + boostEnergy + " paidTicks=" + paidTicks
                + " wallMs=" + (System.nanoTime() - startNanos)/1_000_000 + " result=1 intermediates=0 physical=0");
        if (fast) {
            check(elapsed < baseline && Arrays.equals(used, normalUsed) && paidTicks == elapsed, "speed or energy regression");
            for (int i=0; i<3; i++) check(work[i] == Math.ceilDiv(normalWork[i], 16), "native cycle count " + i);
        } else {
            check(boostEnergy == 0, "baseline charged");
            baseline = elapsed;
            System.arraycopy(used, 0, normalUsed, 0, 3);
            System.arraycopy(work, 0, normalWork, 0, 3);
            check(inventory.extract(key(INPUTS[3]), 1, Actionable.MODULATE, IActionSource.ofPlayer(player)) == 1, "clear");
        }
        done = true;
    }

    private void ritual(ServerPlayer player) {
        var level = player.level();
        var source = IActionSource.ofPlayer(player);
        var inventory = node(level).getGrid().getStorageService().getInventory();
        check(age < 350, "offering export " + offeringStep);
        if (offeringStep == 0) {
            var book = new ItemStack(item("occultism:book_of_binding_bound_djinni"));
            ItemNBTUtil.setBoundSpiritName(book, "Lepton");
            var bound = AEItemKey.of(book);
            check(inventory.insert(bound, 1, Actionable.MODULATE, source) == 1
                    && inventory.extract(bound, 1, Actionable.MODULATE, source) == 1, "bound book");
            player.setItemInHand(InteractionHand.MAIN_HAND, bound.toStack());
            fill(player, "minecraft:quartz_block", 3);
            offeringStep = 1;
            return;
        }
        for (int i = 0; i < (offeringStep == 1 ? 3 : 4); i++) {
            var vessel = (SacrificialBowlBlockEntity)level.getBlockEntity(BOWLS[i]);
            var contents = vessel.itemStackHandler.getResource(0);
            if (contents.isEmpty()) return;
            check(contents.toStack().is(item(i == 3 ? "minecraft:ender_pearl" : "minecraft:quartz_block")), "wrong offering");
        }
        if (offeringStep == 1) {
            bowl.activate(level, ALTAR, player, InteractionHand.MAIN_HAND, Direction.UP);
            check(bowl.currentRitualRecipe == null && !player.getMainHandItem().isEmpty(), "missing offering accepted");
            fill(player, "minecraft:ender_pearl", 1);
            offeringStep = 2;
            return;
        }
        check(inventory.getAvailableStacks().get(key("minecraft:ender_pearl")) == 0
                && inventory.getAvailableStacks().get(key("minecraft:quartz_block")) == 0, "ME export balance");
        bowl.activate(level, ALTAR, player, InteractionHand.MAIN_HAND, Direction.UP);
        offeringStep = 3;
        check(bowl.currentRitualRecipe != null && bowl.currentRitualRecipe.id().identifier().getPath().equals("ritual/craft_dimensional_matrix"),
                "invalid ritual " + bowl.currentRitualRecipeId + " hand " + player.getMainHandItem());
        ritualDuration = bowl.currentRitualRecipe.value().getDuration();
        check(ritualDuration > 0 && player.getMainHandItem().isEmpty(), "activation");
        elapsed = 0;
        boostEnergy = 0;
        startNanos = System.nanoTime();
        System.out.println("QI_UPGRADE ritual start duration=" + ritualDuration + " missing offering rejected");
    }
    private void checkRitual(ServerPlayer player, boolean fast) {
        var level = player.level();
        elapsed++;
        boostEnergy += desk.boosts().consumption();
        if (elapsed % 400 == 0) System.out.println("QI_UPGRADE altar t=" + elapsed + " progress=" + bowl.currentTime
                + " active=" + bowl.ritualActive + " charge=" + desk.boosts().consumption());
        check(elapsed < 3600, "ritual stalled " + bowl.currentTime);
        var inventory = node(level).getGrid().getStorageService().getInventory();
        for (var stack : inventory.getAvailableStacks()) {
            if (!(stack.getKey() instanceof AEItemKey k) || k.getItem() != item(MATRIX)) continue;
            check(stack.getLongValue() == 1 && "Lepton".equals(ItemNBTUtil.getBoundSpiritName(k.toStack())), "matrix name/count");
            check(bowl.currentRitualRecipe == null && bowl.itemStackHandler.getResource(0).isEmpty(), "book retained");
            for (var pos : BOWLS)
                check(((SacrificialBowlBlockEntity)level.getBlockEntity(pos)).itemStackHandler.getResource(0).isEmpty(), "unused offering " + pos);
            System.out.println("QI_UPGRADE ritual fast=" + fast + " ticks=" + elapsed + " boostFE=" + boostEnergy
                    + " wallMs=" + (System.nanoTime()-startNanos)/1_000_000 + " offerings=4 book=1 ME=1 spirit=Lepton");
            if (!fast) {
                normalRitual = elapsed;
                check(boostEnergy == 0 && inventory.extract(k, 1, Actionable.MODULATE, IActionSource.ofPlayer(player)) == 1, "normal matrix");
            } else check(elapsed * 6 < normalRitual && boostEnergy > 0, "ritual speed");
            done = true;
            return;
        }
    }

    private void guards(ServerPlayer player, ServerLevel level) {
        var pos = machines[0].getBlockPos();
        var gap = pos.below().south();
        var lease = (MachineBoosts.Target) machines[0];
        if (age == 0) {
            check(desk.boosts().requested() == 3, "requests");
            check(!desk.boosts().configure(player, pos, item(GOLDEN), 4)
                    && !desk.boosts().configure(player, pos, item(INFUSER), 5)
                    && !desk.boosts().configure(player, pos.above(8), item(INFUSER), 2), "invalid upgrade accepted");
            var copy = (QuantumComputer)desk.getType().create(desk.getBlockPos(), desk.getBlockState());
            var registries = level.registryAccess();
            copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, desk.saveWithoutMetadata(registries)));
            check(copy.boosts().requested() == 3 && copy.boosts().consumption() == 0, "save restored a lease");
            desk.setPaused(true);
        }
        if (age == 4) {
            check(desk.boosts().consumption() == 0 && lease.qiChannel() == null, "pause");
            desk.setPaused(false);
        }
        if (age == 10) {
            check(desk.boosts().consumption() == 192 && desk.boosts().loadUnits() == 6, "restart");
            place(level, gap, Blocks.AIR);
        }
        if (age == 60) {
            check(lease.qiChannel() == null && desk.boosts().consumption() <= 128, "disconnected provider");
            wire(player, gap, false);
        }
        if (age < 122) return;
        if (phase == 0) {
            check(lease.qiChannel() != null, "provider reconnection");
            phase = 1;
        } else if (phase == 1 && (!desk.workAllowed() || desk.energy() < MachineBoosts.cost(4))) {
            System.out.println("QI_UPGRADE power starvation FE=" + desk.energy() + " charge=" + desk.boosts().consumption());
            phase = 2;
        } else if (phase == 2) {
            check(desk.boosts().consumption() == 0 && lease.qiChannel() == null, "unpaid");
            phase = 3;
        } else if (phase == 3 && desk.workAllowed() && lease.qiChannel() != null) {
            for (var m : machines) check(desk.boosts().configure(player, m.getBlockPos(), item(INFUSER), 0), "release");
            check(lease.qiChannel() == null, "still bound");
            System.out.println("QI_UPGRADE PASS spoof, NBT, pause, disconnect, no FE, recovery, 1x");
            done = true;
        }
        if (age % 400 == 0) System.out.println("QI_UPGRADE phase=" + phase + " power=" + desk.energy() + " inlet=" + rig.battery().energy());
    }

    private void wireless(ServerPlayer player, ServerLevel level) {
        var machine = machines[0];
        var pos = machine.getBlockPos();
        var base = desk.getBlockPos();
        if (age == 0) {
            check(desk.boosts().configure(player, ALTAR, item(GOLDEN), 0), "return to normal speed");
            desk.industrial().configure(desk, 0);
            place(level, PORT, Blocks.AIR);
            place(level, ChamberRig.REAR, Blocks.AIR);
            place(level, pos.east(), Blocks.AIR);
            place(level, pos.west(), Blocks.AIR);
            place(level, pos.below(), Blocks.AIR);
        }
        if (age == 25) {
            check(TerminalLink.read(0, player, desk).state() != TerminalLink.State.ONLINE
                    && desk.boosts().report(player).isEmpty(), "ME provider still available");
            ReceiverChecks.module(rig, player);
            var net = WorkshopNetwork.scan(level, base);
            check(net.reaches(pos) && !net.reaches(ALTAR) && desk.boosts().report(player).size() == 3,
                    "proximity only");
            check(!desk.boosts().configure(player, ALTAR, item(GOLDEN), 4), "unpaired remote bowl");
            ReceiverChecks.fit(player, ALTAR);
        }
        if (age == 50) {
            var net = WorkshopNetwork.scan(level, base);
            check(net.reaches(ALTAR) && desk.boosts().report(player).size() == 4, "bowl receiver");
            check(desk.boosts().configure(player, pos, item(INFUSER), 4)
                    && desk.boosts().configure(player, ALTAR, item(GOLDEN), 4), "reserve both");
        }
        if (age == 58) {
            check(desk.boosts().consumption() == 128, "radio reservation");
            machine.getInventorySlots(Direction.DOWN).getFirst().setStack(new ItemStack(item(INPUTS[0])));
            machine.getInventorySlots(Direction.WEST).getFirst().setStack(new ItemStack(item(EXTRA[0])));
        }
        if (age <= 58) return;
        var result = machine.getInventorySlots(Direction.EAST).getFirst().getStack();
        check(age < 125, "wireless infuser stalled");
        if (result.isEmpty()) return;
        check(result.is(item(INPUTS[1])) && result.getCount() == 1 && machine.infusionTank.isEmpty()
                && machine.getInventorySlots(Direction.DOWN).getFirst().getStack().isEmpty()
                && machine.getInventorySlots(Direction.WEST).getFirst().getStack().isEmpty(), "wireless conservation");
        check(wirelessWork == Math.ceilDiv(normalWork[0], 16) && wirelessEnergy == normalUsed[0], "wireless speed or cost");
        System.out.println("QI_UPGRADE wireless ME=off infusers=3 bowls=1 nativeTicks=" + normalWork[0] + " boostedTicks="
                + wirelessWork + " machineJ=" + wirelessEnergy + " boostFEt=" + desk.boosts().consumption() + " result=1");
        done = true;
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        done = false;
        System.out.println("QI_UPGRADE view=" + view);
        if (view == View.LAB) {
            install(player, level);
            SupplyLinePreview.camera(player, HUB.north(4), 9, 154, 24, 1.5);
        } else {
            player.closeContainer();
            menu(player);
        }
        if (view == View.NORMAL) desk.industrial().configure(desk, IndustrialController.CPU);
        if (view == View.FAST) {
            for (var machine : machines)
                check(desk.boosts().configure(player, machine.getBlockPos(), item(INFUSER), 4), "infuser tier");
        }
        if (view == View.RITUAL) check(desk.boosts().configure(player, ALTAR, item(GOLDEN), 4), "ritual tier");
        if (view == View.ALTAR || view == View.RITUAL) {
            offeringStep = 0;
            player.connection.teleport(ALTAR.getX()+.5, ALTAR.getY(), ALTAR.getZ()+4.5, 180, 19);
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        if (view != View.CHECKS || phase != 1 && phase != 2) rig.battery().receiveEnergy(512);
        for (int i = 0; i < 3; i++) {
            var buffer = machines[i].getEnergyContainer();
            var debit = buffer.getMaxEnergy() - buffer.getEnergy();
            if (!done && debit > 0 && (view == View.NORMAL || view == View.FAST) && age > 80) {
                work[i]++;
                used[i] += debit;
            }
            if (view == View.WIRELESS && !done && i == 0 && debit > 0 && age > 58) {
                wirelessWork++;
                wirelessEnergy += debit;
            }
            buffer.setEnergy(buffer.getMaxEnergy());
        }
        if (done) return;
        switch (view) {
            case LAB -> {
                if (age == 70) rig.fill();
                if (age > 185 && desk.workAllowed()) done = true;
            }
            case NORMAL, FAST -> {
                if (age == 80) {
                    var list = desk.boosts().report(player);
                    System.out.println("QI_UPGRADE targets=" + list);
                    check(list.size() == 4, "expected three infusers and one bowl, saw " + list);
                    begin(player);
                }
                if (age > 80) run(player, view == View.FAST);
            }
            case TERMINAL, RETURN -> {
                if (age == 6) rig.open(player);
                if (age >= 45 && desk.boosts().requested() == 1 && desk.boosts().consumption() == 64) {
                    if (view == View.TERMINAL) {
                        var menu = (ComputerMenu)player.containerMenu;
                        check(!menu.execute(player, new TerminalLink.Request(menu.containerId, TerminalLink.Action.UPGRADE,
                                item(GOLDEN), 4, machines[1].getBlockPos())), "forged packet");
                    }
                    done = true;
                }
            }
            case WIRELESS -> wireless(player, level);
            case RECEIVER -> {
                if (age == 6) rig.open(player);
                if (age == 75) {
                    player.setShiftKeyDown(true);
                    ReceiverChecks.use(player, ALTAR, ItemStack.EMPTY);
                    player.setShiftKeyDown(false);
                }
                if (age == 80) {
                    check(((MachineBoosts.Target)bowl).qiChannel() == null && desk.boosts().consumption() == 64,
                            "far removal did not cancel the reservation");
                    ReceiverChecks.fit(player, ALTAR);
                }
                if (age >= 108 && desk.boosts().consumption() == 128) {
                    System.out.println("QI_UPGRADE PASS local infuser, remote bowl, loss, recovery, no ME interface");
                    done = true;
                }
            }
            case CHECKS -> guards(player, level);
            case ALTAR, RITUAL -> {
                if (offeringStep == 3) checkRitual(player, view == View.RITUAL);
                else if (age >= 15) ritual(player);
            }
        }
    }
}
