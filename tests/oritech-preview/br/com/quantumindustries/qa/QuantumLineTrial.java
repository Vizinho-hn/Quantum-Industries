package br.com.quantumindustries.qa;

import appeng.api.config.Actionable;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.LinkedHashMap;
import java.util.Map;

import static br.com.quantumindustries.qa.FactoryScene.place;

/** Control group: the Quantum's own order queue, with all raw materials in the same AE2 drive. */
final class QuantumLineTrial {
    private static final int RACKS = 12;
    private final QuantumComputer desk;
    private final PlantBlockEntity[] plant = new PlantBlockEntity[3];
    private final int[] busy = new int[3];
    private final long[] fe = new long[3];
    private final Map<Item, Integer> raw = new LinkedHashMap<>();
    private int before, operations, supplied;
    private long start, startedNs, fees;
    private String test;
    private AtomicBank bank;
    private boolean fed;
    private long bankEnergy, bankBefore;
    private int firstDelivered;

    QuantumLineTrial(QuantumComputer desk, ServerLevel level) {
        this.desk = desk;
        var floor = ChamberRig.REAR.below();
        place(level, floor.west(3), Blocks.PACKED_ICE);
        for (var pos : new BlockPos[]{floor.west(2).north(), floor.west(3).north(), ChamberRig.REAR.west(3).north()})
            place(level, pos, ModBlocks.DATA_BUS.get());
        install(level, 0, ChamberRig.REAR.west(2), Station.ELECTROLYTIC_CELL);
        install(level, 1, ChamberRig.REAR.west(3), Station.HEAT_EXCHANGER);
        install(level, 2, ChamberRig.REAR.east(2), Station.CIRCUIT_ENGRAVER);
        raw.put(ModItems.QUARTZ_GRIT.get(), 30);
        raw.put(ModItems.GALVANIC_ELECTROLYTE.get(), 15);
        raw.put(ModItems.NITROGEN_CYLINDER.get(), 3);
        raw.put(Items.COPPER_INGOT, 12);
        raw.put(ModItems.INVAR_FRAME.get(), 6);
    }

    private void install(ServerLevel level, int i, BlockPos pos, Station station) {
        place(level, pos, station.block());
        plant[i] = (PlantBlockEntity)level.getBlockEntity(pos);
    }

    private int count(Item item) { return desk.inventory().countItem(item); }

    private void installBank(ServerLevel level) {
        var pos = ChamberRig.REAR.east(5);
        for (int x = 3; x <= 5; x++) place(level, ChamberRig.REAR.below().east(x), ModBlocks.DATA_BUS.get());
        place(level, pos, ModBlocks.ATOMIC_BANK.get());
        bank = (AtomicBank)level.getBlockEntity(pos);
        place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
        place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
        place(level, pos.above(), ModBlocks.MATERIAL_ANALYZER.get());
        var head = bank.analyzer();
        if (head == null || !head.supply(new ItemStack(Items.COPPER_INGOT))
                || !head.supply(new ItemStack(ModItems.ANALYSIS_FILM.get()))) throw new AssertionError("Copper analysis");
    }

    void supply() {
        if (bank != null) {
            int received = bank.receiveEnergy(96);
            if (start > 0) bankEnergy += received;
            if (!fed && bank.installed(MatterMaterial.COPPER) && bank.balance(0) == 1)
                fed = bank.supply(new ItemStack(Items.COPPER_INGOT, 5));
        }
        for (int i = 0; i < plant.length; i++) {
            int previous = plant[i].energy();
            plant[i].receiveEnergy(512);
            if (start > 0) {
                fe[i] += plant[i].energy() - previous;
                if (plant[i].commission() != null) busy[i]++;
            }
        }
    }

    void setup(ServerPlayer player, IGridNode node, String test) {
        this.test = test;
        firstDelivered = -1;
        if (test.equals("RACKS_MIX")) {
            installBank(player.level());
            raw.put(Items.COPPER_INGOT, 6);
        }
        before = count(ModItems.MEMORY_RACK.get());
        var store = node.getGrid().getStorageService().getInventory();
        for (var entry : raw.entrySet()) {
            var key = AEItemKey.of(entry.getKey());
            if (count(entry.getKey()) != 0 || store.getAvailableStacks().get(key) != 0
                    || store.insert(key, entry.getValue(), Actionable.MODULATE, IActionSource.ofPlayer(player)) != entry.getValue())
                throw new AssertionError("Initial stock " + key);
        }
        java.util.Arrays.fill(busy, 0);
        java.util.Arrays.fill(fe, 0);
        operations = desk.operations();
        fees = desk.fees();
        supplied = desk.industrial().supplied();
    }

    boolean measure(ServerLevel level, IGridNode node, int age) {
        long now = level.getGameTime();
        if (start == 0) {
            if (bank != null) {
                if (!fed || bank.balance(0) != 6 || bank.energy() != AtomicBank.CAPACITY) {
                    if (age > 800) throw new AssertionError("Bank not primed, fed=" + fed + " Cu=" + bank.balance(0) + " FE=" + bank.energy());
                    return false;
                }
                bankBefore = bank.energy();
            }
            start = now;
            startedNs = System.nanoTime();
            if (!desk.request(ModItems.MEMORY_RACK.get(), RACKS, QuantumComputer.Mode.CRAFT))
                throw new AssertionError("Memory rack order rejected");
        }
        long elapsed = now - start;
        int delivered = count(ModItems.MEMORY_RACK.get()) - before;
        if (firstDelivered < 0 && delivered > 0) firstDelivered = Math.toIntExact(elapsed);
        if (elapsed % 200 == 0) System.out.println("QI_BENCH " + test + " tick=" + elapsed + " state=" + desk.state()
                + " operations=" + (desk.operations() - operations) + " imported=" + (desk.industrial().supplied() - supplied)
                + " delivered=" + delivered + " stations=" + java.util.Arrays.toString(busy));
        if (desk.queued() != 0 || desk.occupied()) return false;
        long wallMs = (System.nanoTime() - startedNs) / 1_000_000;
        var stock = node.getGrid().getStorageService().getInventory().getAvailableStacks();
        for (var item : raw.keySet())
            if (stock.get(AEItemKey.of(item)) != 0 || count(item) != 0) throw new AssertionError("Leftover " + item);
        if (bank != null && bank.balance(0) != 0) throw new AssertionError("Unspent Cu " + bank.balance(0));
        if (delivered != RACKS || desk.industrial().supplied() - supplied != (bank == null ? 66 : 60))
            throw new AssertionError("Racks " + delivered + ", imported " + (desk.industrial().supplied() - supplied));
        for (int i = 0; i < plant.length; i++) {
            if (busy[i] <= 0 || fe[i] <= 0) throw new AssertionError("Unused machine " + i);
            System.out.println("QI_BENCH plant " + test + " index=" + i + " busy=" + busy[i] + " power=" + fe[i]);
        }
        System.out.println("QI_BENCH result " + test + " racks=" + delivered + " ticks=" + elapsed + " wallMs=" + wallMs
                + " operations=" + (desk.operations() - operations) + " fees=" + (desk.fees() - fees)
                + " imported=" + (desk.industrial().supplied() - supplied) + " first=" + firstDelivered
                + " copperAtoms=" + (bank == null ? 0 : 6) + " bankFE=" + (bank == null ? 0 : bankEnergy + bankBefore - bank.energy()));
        start = 0;
        return true;
    }
}
