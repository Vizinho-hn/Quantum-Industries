package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.BankSample;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.QuantumComputer.StateCode;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.ChamberRig.ORIGIN;
import static br.com.quantumindustries.qa.ChamberRig.REAR;

/** Same recipe at both speeds, then every way to interrupt a virtual group, then sixteen machines. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class QuantumPreview extends FactoryScene<QuantumPreview.View> {
    enum View { WORKSHOP, NORMAL, ENABLE, FAST, SHORT, REFILL, RELOAD, CANCEL, PAUSE, STARVED, BREAK, FULL, BYPRODUCT,
        PRIORITY, CHAIN, CHAIN_SHORT, ATOMS, HALL, ARRAY, PEAK, HEAT, NORMAL_AGAIN }
    private static final QuantumPreview RUN = "quantum".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new QuantumPreview() : null;
    private static final BlockPos LATHE = REAR.west(2), BANK = REAR.north().below(), SIDE = REAR.east(2), FORGE = REAR.west(3);
    private Item ingot, gear, iron, grease;
    private final List<PlantBlockEntity> plants = new ArrayList<>();
    private final StringBuilder results = new StringBuilder();
    private ChamberRig rig;
    private QuantumComputer desk;
    private boolean feeding = true, dispatched, finished;
    private long started, received, reserve, fees;
    private volatile int step;
    private AtomicBank bank;
    private java.util.Map<String, Integer> atoms;
    private long bankPaid;
    private int mark, peak, peakMachines, normalWork, normalTotal, hottest;
    private volatile boolean shot;

    private QuantumPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View view) { return shot ? 12 : 4000; }
    @Override protected int timeoutTicks() { return 2600; }
    @Override protected boolean screen(View view) { return view != View.WORKSHOP && view != View.HALL; }
    @Override protected String result() { return results.toString(); }

    private void log(String text) {
        System.out.println("QI_TEST " + text);
        results.append(text).append(". ");
    }
    private void feed(Item item, int count) {
        while (count > 0) {
            int n = Math.min(count, new ItemStack(item).getMaxStackSize());
            var stack = new ItemStack(item, n);
            while (!stack.isEmpty()) check(desk.supply(stack), "no room for " + item);
            count -= n;
        }
    }
    private int stock(Item item) { return desk.inventory().countItem(item); }
    private void clear() { desk.inventory().clearContent(); }
    private void order(ServerPlayer player, RequestPart part, int amount) {
        check(desk.request(part, amount), "request " + part + " " + desk.state());
        started = player.level().getGameTime();
        dispatched = finished = false;
        peak = peakMachines = 0;
        received = 0;
        reserve = plants.stream().mapToLong(PlantBlockEntity::energy).sum();
        fees = desk.fees();
    }
    private int spent() {
        return (int) (reserve + received - plants.stream().mapToLong(PlantBlockEntity::energy).sum());
    }
    private PlantBlockEntity station(ServerLevel level, BlockPos pos, Station type) {
        place(level, pos, type.block());
        var plant = (PlantBlockEntity) level.getBlockEntity(pos);
        plants.add(plant);
        return plant;
    }
    private static void apply(BlockEntity entity, CompoundTag tag) {
        entity.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, entity.getLevel().registryAccess(), tag));
    }
    private static CompoundTag save(BlockEntity entity) { return entity.saveWithoutMetadata(entity.getLevel().registryAccess()); }
    private static void setEnergy(BlockEntity entity, int amount) {
        var tag = save(entity);
        tag.putInt("stored_fe", amount);
        apply(entity, tag);
    }
    private PlantBlockEntity lathe() { return plants.getFirst(); }
    private void group(int copies) {
        check(desk.batches() == copies && lathe().stack(0).getCount() == 2 * copies && lathe().stack(1).getCount() == copies,
                "group of " + copies + " is " + desk.batches() + " with " + lathe().stack(0) + " and " + lathe().stack(1));
    }
    private void empty() {
        check(!desk.occupied() && desk.queued() == 0 && plants.stream().allMatch(p -> p.inventory().isEmpty()), "loose cargo");
    }
    private int dropped(ServerLevel level, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(LATHE).inflate(6)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        step = mark = 0;
        switch (view) {
            case WORKSHOP -> {
                ingot = RequestPart.BRONZE_INGOT.item();
                gear = RequestPart.BRONZE_GEAR.item();
                iron = RequestPart.IRON_GEAR.item();
                grease = ModItems.PLANT_GREASE.get();
                rig = ChamberRig.install(player, level);
                desk = rig.desk();
                rig.fill();
                station(level, LATHE, Station.PRECISION_LATHE);
                close(player);
                SupplyLinePreview.camera(player, ORIGIN, 9, 149, 14, 1.45);
            }
            case NORMAL -> {
                menu(player);
                rig.open(player);
                feed(ingot, 32);
                feed(grease, 16);
                check(!desk.accelerated(), "off by default");
                order(player, RequestPart.BRONZE_GEAR, 16);
            }
            case ENABLE -> clear();
            case FAST, RELOAD, CANCEL, PAUSE, STARVED, BREAK, FULL -> {
                check(desk.accelerated(), "button did not reach the server");
                clear();
                feed(ingot, view == View.PAUSE ? 64 : 32);
                feed(grease, view == View.PAUSE ? 32 : 16);
                if (view == View.FULL) for (int i = QuantumComputer.INPUT_END; i < QuantumComputer.SLOT_COUNT; i++)
                    desk.inventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                if (view == View.STARVED) setEnergy(lathe(), 12);
                feeding = view != View.STARVED;
                order(player, RequestPart.BRONZE_GEAR, view == View.PAUSE ? 32 : 16);
            }
            case SHORT -> {
                clear();
                // Eleven ingots are five recipes, never five and a half.
                feed(ingot, 11);
                feed(grease, 16);
                order(player, RequestPart.BRONZE_GEAR, 16);
            }
            case REFILL -> feed(ingot, 21);
            case BYPRODUCT -> {
                clear();
                station(level, SIDE, Station.ELECTROLYTIC_CELL);
                feed(ModItems.QUARTZ_GRIT.get(), 32);
                feed(ModItems.GALVANIC_ELECTROLYTE.get(), 16);
                order(player, RequestPart.SILICON_WAFER, 32);
            }
            case PRIORITY -> {
                clear();
                station(level, FORGE, Station.INDUCTION_CRUCIBLE);
                feed(Items.COPPER_INGOT, 3);
                feed(RequestPart.TIN_INGOT.item(), 1);
                feed(Items.IRON_INGOT, 4);
                feed(grease, 2);
                order(player, RequestPart.BRONZE_GEAR, 2);
                check(desk.request(RequestPart.IRON_GEAR, 2), "second order");
            }
            case CHAIN -> {
                clear();
                // The second crucible takes the place of the cell, so two machines share the casting.
                plants.remove(1);
                station(level, SIDE, Station.INDUCTION_CRUCIBLE);
                feed(Items.COPPER_INGOT, 96);
                feed(RequestPart.TIN_INGOT.item(), 32);
                feed(grease, 64);
                order(player, RequestPart.BRONZE_GEAR, 64);
            }
            case CHAIN_SHORT -> {
                clear();
                feed(Items.COPPER_INGOT, 30);
                feed(RequestPart.TIN_INGOT.item(), 10);
                feed(grease, 64);
                order(player, RequestPart.BRONZE_GEAR, 64);
            }
            case ATOMS -> {
                clear();
                place(level, BANK, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(BANK);
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                for (var metal : List.of(MatterMaterial.COPPER, MatterMaterial.TIN))
                    bank.inventory().setItem(AtomicBank.CARDS + metal.ordinal(), metal.card());
                check(bank.supply(BankSample.inventory(2731, 860, 1480, 396, 1548, 182)), "atoms");
                feed(grease, 16);
            }
            case HALL -> {
                clear();
                for (var pos : List.of(bank.armPos(false), bank.armPos(true), BANK)) place(level, pos, Blocks.AIR);
                bank = null;
                player.closeContainer();
                for (var pos : List.of(SIDE, FORGE)) place(level, pos, Blocks.AIR);
                plants.clear();
                for (int x = -8; x <= 8; x++) {
                    place(level, REAR.below().offset(x, 0, 0), ModBlocks.DATA_BUS.get());
                    if (x != 0) station(level, REAR.offset(x, 0, 0), Station.PRECISION_LATHE);
                }
                check(plants.size() == 16, "sixteen lathes");
                check(rig.rack().command(player, Facility.Action.MODE) && rig.rack().command(player, Facility.Action.MODE), "turbo");
                close(player);
                SupplyLinePreview.camera(player, REAR, 15, 180, 38, 1);
            }
            case ARRAY, PEAK -> {
                if (view == View.ARRAY) { menu(player); rig.open(player); }
                clear();
                feed(ingot, 512);
                feed(grease, 256);
                if (view == View.PEAK) {
                    feeding = false;
                    for (var plant : plants) setEnergy(plant, 0);
                }
                order(player, RequestPart.BRONZE_GEAR, 64);
                for (int i = 0; i < 3; i++) check(desk.request(RequestPart.BRONZE_GEAR, 64), "order " + i);
            }
            case HEAT -> {
                clear();
                check(rig.rack().command(player, Facility.Action.MODE), "automatic cooling");
                feeding = false;
                for (var plant : plants) setEnergy(plant, 0);
                hottest = 0;
            }
            // The seven groups still waiting for cooling keep their ingredients in stock.
            case NORMAL_AGAIN -> feeding = true;
        }
    }

    /** True once the complete order has arrived in the output bins. */
    private boolean watch(ServerLevel level) {
        if (desk.occupied()) {
            dispatched = true;
            peak = Math.max(peak, desk.batches());
            peakMachines = Math.max(peakMachines, desk.inFlight());
        }
        return dispatched && !desk.occupied() && desk.queued() == 0;
    }
    /** The console adds 1 FE of monitoring every five ticks of work. */
    private boolean charged(ServerLevel level, long dispatch) {
        long rest = desk.fees() - fees - dispatch;
        return rest >= 0 && rest <= 1 + elapsed(level) / 5;
    }
    private int elapsed(ServerLevel level) { return (int) (level.getGameTime() - started); }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        if (feeding) for (var plant : plants) received += plant.receiveEnergy(64);
        if (screen(view) && !(player.containerMenu instanceof ComputerMenu) && desk.workAllowed() && age % 20 == 5) rig.open(player);
        if (bank != null) bankPaid += bank.receiveEnergy(96);
        if (shot) return;
        boolean done = watch(level);
        check(age < (view == View.NORMAL ? 2500 : 900), "stalled " + desk.state() + " " + desk.hint() + " step " + step + " " + rig.rack().condition());
        switch (view) {
            case WORKSHOP -> {
                // Send the view again after the client has received the new building.
                if (age == 60) SupplyLinePreview.camera(player, ORIGIN, 9, 149, 14, 1.45);
                shot = desk.workAllowed() && desk.energy() == QuantumComputer.CAPACITY && age > 160;
            }
            case NORMAL -> {
                if (!done) return;
                normalWork = spent() / 5;
                normalTotal = elapsed(level);
                check(stock(gear) == 16 && stock(ingot) == 0 && stock(grease) == 0 && normalWork == 1280, "normal yield " + normalWork);
                log("Normal 16 gears, 1 lathe: processing " + normalWork + " t, delivery " + normalTotal + " t, lathe " + spent() + " FE");
                empty();
                shot = true;
            }
            case ENABLE -> shot = desk.accelerated() && age > 10;
            case FAST -> {
                if (step == 0 && desk.occupied()) {
                    group(16);
                    check(!((ComputerMenu) player.containerMenu).clickMenuButton(player, ComputerMenu.ACCELERATE)
                            && desk.accelerated(), "mode changed under a running group");
                    check(desk.lastCharge() == 16 * (rig.rack().fee() + 5), "dispatch charge " + desk.lastCharge());
                    check(desk.localHeat(2) == 3, "heat of a full group");
                    step++;
                }
                if (!done) return;
                int work = spent() / 5;
                check(stock(gear) == 16 && stock(ingot) == 0 && stock(grease) == 0 && work == 5 && peak == 16, "fast yield " + work);
                int total = elapsed(level);
                check(total * 16 < normalTotal, "slower than announced");
                log("Quantum 16 gears, 1 lathe: processing " + work + " t, delivery " + total + " t, dispatch "
                        + desk.lastCharge() + " FE, lathe " + spent() + " FE");
                empty();
                shot = true;
            }
            case SHORT -> {
                if (step == 0 && desk.occupied()) { group(5); step = 1; }
                // One loose ingot: the planner asks for the crucible that would cast the rest.
                if (step == 0 || desk.state() != StateCode.MACHINE) return;
                check(stock(gear) == 5 && stock(ingot) == 1 && stock(grease) == 11 && desk.queued() == 1
                        && desk.hint() == Station.INDUCTION_CRUCIBLE.block().asItem(), "partial group");
                shot = true;
            }
            case REFILL -> {
                if (!done) return;
                check(stock(gear) == 16 && stock(ingot) == 0 && stock(grease) == 0, "after refill");
                log("11 ingots made 5 gears and kept 1, refill completed 16");
                shot = true;
            }
            case RELOAD -> {
                if (step == 0 && lathe().progress() == 2) {
                    // Swap both endpoints for what is on disk, as a chunk reload does.
                    var controller = save(desk);
                    var machine = save(lathe());
                    int balance = lathe().energy();
                    apply(desk, controller);
                    apply(lathe(), machine);
                    check(lathe().progress() == 2 && lathe().duration() == 5 && lathe().energy() == balance, "saved progress");
                    check(desk.accelerated() && desk.owns(lathe().commission(), LATHE), "reservation identity");
                    group(16);
                    step++;
                }
                if (!done) return;
                check(step == 1 && stock(gear) == 16 && stock(ingot) == 0 && stock(grease) == 0 && spent() == 25, "reload yield " + spent());
                log("Both endpoints reloaded at 2/5, 16 gears, no repeated FE");
                empty();
                shot = true;
            }
            case CANCEL -> {
                if (step == 0) {
                    if (lathe().progress() != 2) return;
                    check(desk.cancel(0), "cancel");
                    check(stock(ingot) == 32 && stock(grease) == 16 && stock(gear) == 0, "refund");
                    empty();
                    step++;
                } else if (++mark > 20) {
                    check(stock(ingot) == 32 && stock(grease) == 16 && lathe().inventory().isEmpty(), "late production");
                    log("Cancel at 2/5 returned 32 ingots and 16 grease");
                    shot = true;
                }
            }
            case PAUSE -> {
                if (step == 0 && lathe().progress() == 2) { desk.setPaused(true); step++; }
                if (step == 1 && !desk.occupied() && ++mark > 20) {
                    check(desk.state() == StateCode.PAUSED && desk.queued() == 1, "pause " + desk.state());
                    int gears = stock(gear);
                    check(gears == 16 && stock(ingot) == 32 && stock(grease) == 16, "one group finished " + gears);
                    desk.setPaused(false);
                    step++;
                }
                if (step < 2 || !done) return;
                check(stock(gear) == 32 && stock(ingot) == 0 && stock(grease) == 0, "after pause");
                log("Pause finished the current group and held the next, 32 gears");
                shot = true;
            }
            case STARVED -> {
                if (step == 0 && desk.state() == StateCode.CELL_POWER && ++mark > 20) {
                    check(lathe().progress() == 2 && lathe().energy() == 2, "progress without FE " + lathe().progress());
                    group(16);
                    feeding = true;
                    step++;
                }
                if (!done) return;
                check(step == 1 && stock(gear) == 16 && spent() == 25, "after blackout " + spent());
                log("Lathe blackout held 2/5 and resumed, 25 FE in total");
                shot = true;
            }
            case BREAK -> {
                if (step == 0 && lathe().progress() == 2) {
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(LATHE).inflate(8)).forEach(ItemEntity::discard);
                    place(level, LATHE, Blocks.AIR);
                    check(dropped(level, ingot) == 32 && dropped(level, grease) == 16 && dropped(level, gear) == 0, "drops");
                    step++;
                } else if (step == 1 && desk.paused()) {
                    check(desk.state() == StateCode.LOST && !desk.occupied(), "lost machine " + desk.state());
                    check(stock(ingot) + stock(grease) + stock(gear) == 0, "copies on break");
                    check(desk.cancel(0), "clear lost order");
                    desk.setPaused(false);
                    plants.clear();
                    station(level, LATHE, Station.PRECISION_LATHE);
                    level.getEntitiesOfClass(ItemEntity.class, new AABB(LATHE).inflate(8)).forEach(ItemEntity::discard);
                    log("Broken lathe dropped 32 ingots and 16 grease, queue paused");
                    shot = true;
                }
            }
            case FULL -> {
                if (step == 0 && desk.state() == StateCode.OUTPUT && ++mark > 30) {
                    check(stock(gear) == 16 && desk.queued() == 1 && desk.delivered() > 0, "held products " + stock(gear));
                    desk.inventory().removeItem(QuantumComputer.INPUT_END, 64);
                    step++;
                }
                if (!done) return;
                check(step == 1 && stock(gear) == 16 && stock(Items.COBBLESTONE) == 192
                        && desk.inventory().getItem(QuantumComputer.INPUT_END).getCount() == 16, "released output");
                log("Full output kept 16 gears in stock until a bin opened");
                shot = true;
            }
            case BYPRODUCT -> {
                if (!done) return;
                check(peak == 16 && stock(RequestPart.SILICON_WAFER.item()) == 32 && stock(Items.GLASS_BOTTLE) == 16
                        && stock(ModItems.QUARTZ_GRIT.get()) == 0 && stock(ModItems.GALVANIC_ELECTROLYTE.get()) == 0, "byproducts " + peak);
                log("16 etching batches gave 32 wafers and 16 bottles");
                shot = true;
            }
            case PRIORITY -> {
                if (!done) return;
                check(stock(gear) == 2 && stock(grease) == 0, "first order lost its ingredients");
                // Without grease the lathe is out, so the processor uses one ingot and four nuggets per gear.
                check(stock(iron) == 2 && stock(Items.IRON_INGOT) == 1 && stock(Items.IRON_NUGGET) == 1,
                        "second order " + stock(iron) + " " + stock(Items.IRON_INGOT) + " " + stock(Items.IRON_NUGGET));
                log("Multi-step order kept its grease, second order used the processor grid");
                shot = true;
            }
            case CHAIN -> {
                if (step == 0 && desk.occupied()) {
                    check(desk.inFlight() == 2 && desk.batches() == 32 && lathe().inventory().isEmpty(),
                            "casting on " + desk.inFlight() + " with " + desk.batches());
                    check(desk.lastCharge() == 32 * (rig.rack().fee() + 10), "casting charge " + desk.lastCharge());
                    check(stock(Items.COPPER_INGOT) == 0 && stock(RequestPart.TIN_INGOT.item()) == 0, "casting ingredients");
                    step++;
                }
                if (!done) return;
                check(stock(gear) == 64 && stock(ingot) == 0 && stock(grease) == 0, "chain yield " + stock(gear));
                check(charged(level, 32L * (rig.rack().fee() + 10) + 64L * (rig.rack().fee() + 5)) && spent() == 200,
                        "chain cost " + (desk.fees() - fees) + " and " + spent());
                log("64 gears from copper and tin: 32 casts on 2 crucibles, delivery " + elapsed(level) + " t");
                empty();
                shot = true;
            }
            case CHAIN_SHORT -> {
                // Forty ingots are twenty gears. Nothing may be left halfway when the metal runs out.
                if (stock(gear) < 20 || desk.occupied() || desk.state() != StateCode.MISSING) return;
                check(stock(gear) == 20 && stock(ingot) == 0 && stock(Items.COPPER_INGOT) == 0
                        && stock(RequestPart.TIN_INGOT.item()) == 0 && stock(grease) == 44 && desk.queued() == 1, "short chain");
                check(desk.cancel(0), "cancel chain");
                log("30 copper and 10 tin made 20 gears, then the order waited for metal");
                shot = true;
            }
            case ATOMS -> {
                boolean charged = bank.energy() == AtomicBank.CAPACITY && desk.energy() > 4000;
                switch (step) {
                    case 0 -> {
                        if (!charged || bank.balances().values().stream().allMatch(n -> n == 0)) return;
                        atoms = bank.balances();
                        order(player, RequestPart.BRONZE_GEAR, 16);
                        step++;
                    }
                    case 1 -> {
                        if (bank.progress() != 2) return;
                        check(bank.pending() == 16 && bank.duration() == 4 && bank.draw() == 2880 && desk.batches() == 16,
                                "group in the bank " + bank.pending() + " " + bank.duration() + " " + bank.draw());
                        check(desk.cancel(0), "cancel bank group");
                        check(bank.balances().equals(atoms) && bank.pending() == 0 && bank.product().isEmpty()
                                && stock(Items.COPPER_INGOT) == 0 && stock(grease) == 16, "cancelled atoms");
                        empty();
                        step++;
                    }
                    case 2 -> {
                        if (!charged) return;
                        order(player, RequestPart.BRONZE_GEAR, 16);
                        bankPaid = bank.energy();
                        step++;
                    }
                    case 3 -> {
                        if (bank.progress() != 2) return;
                        apply(bank, save(bank));
                        check(bank.progress() == 2 && bank.pending() == 16 && bank.draw() == 2880
                                && desk.owns(bank.commission(), BANK), "bank reload");
                        step++;
                    }
                    default -> {
                        if (!done) return;
                        long used = bankPaid - bank.energy();
                        int fee = rig.rack().fee();
                        check(stock(gear) == 16 && stock(ingot) == 0 && stock(Items.COPPER_INGOT) == 0
                                && stock(RequestPart.TIN_INGOT.item()) == 0 && stock(grease) == 0, "gears from atoms");
                        var left = new java.util.HashMap<>(atoms);
                        MatterMaterial.COPPER.units().forEach((s, n) -> left.merge(s, -24 * n, Integer::sum));
                        MatterMaterial.TIN.units().forEach((s, n) -> left.merge(s, -8 * n, Integer::sum));
                        check(left.equals(bank.balances()), "atoms spent " + bank.balances());
                        check(used == 32 * 720 && charged(level, 32L * fee + 8L * (fee + 10) + 16L * (fee + 5)),
                                "bank cost " + used + " and " + (desk.fees() - fees));
                        log("16 gears from 24 Cu and 8 Sn formed in 3 bank groups, " + used + " FE, delivery " + elapsed(level) + " t");
                        empty();
                        shot = true;
                    }
                }
            }
            case HALL -> shot = age > 60 && desk.energy() == QuantumComputer.CAPACITY
                    && plants.stream().allMatch(p -> p.energy() > 1000);
            case ARRAY -> {
                if (!done) return;
                int total = elapsed(level);
                check(peak == 256 && peakMachines == 16 && stock(gear) == 256 && stock(ingot) == 0 && stock(grease) == 0, "array " + peak + "/" + peakMachines);
                check(desk.lastBatches() == 256 && desk.lastMachines() == 16 && desk.lastCharge() == 256 * (rig.rack().fee() + 5), "indicators");
                check(spent() == 16 * 25, "machine FE " + spent());
                log("Quantum 4 x 64 gears, 16 lathes: peak " + peak + " batches on " + peakMachines + " machines, processing 5 t, delivery "
                        + total + " t, dispatch " + desk.lastCharge() + " FE, lathes " + spent() + " FE, heat " + rig.rack().heat());
                empty();
                shot = true;
            }
            case PEAK -> {
                // Hold the full array without machine power to show the live counters.
                if (desk.batches() == 256 && ++mark > 12) shot = true;
            }
            case HEAT -> {
                feeding = step == 0;
                if (step == 0) {
                    if (!done) return;
                    check(stock(gear) == 256, "held array lost gears " + stock(gear));
                    clear();
                    feeding = false;
                    for (var plant : plants) setEnergy(plant, 0);
                    feed(ingot, 512);
                    feed(grease, 256);
                    order(player, RequestPart.BRONZE_GEAR, 64);
                    for (int i = 0; i < 3; i++) check(desk.request(RequestPart.BRONZE_GEAR, 64), "order " + i);
                    step++;
                    return;
                }
                hottest = Math.max(hottest, rig.rack().heat());
                if (!desk.occupied() || ++mark < 200) return;
                var rack = rig.rack();
                check(rack.running() && rack.load() <= rack.cooling() && rack.heat() < hottest && desk.inFlight() == rack.cooling() / 3, "automatic cooling "
                        + rack.condition() + " " + rack.load() + "/" + rack.cooling());
                log("Automatic mode held " + desk.inFlight() + " groups for 200 t with load " + rack.load() + "/" + rack.cooling()
                        + ", heat fell from " + hottest + " to " + rack.heat());
                shot = true;
            }
            case NORMAL_AGAIN -> {
                if (step == 0 && done) {
                    check(stock(gear) == 256, "automatic array " + stock(gear));
                    clear();
                    step++;
                } else if (step == 1 && !desk.accelerated()) {
                    feed(ingot, 4);
                    feed(grease, 2);
                    order(player, RequestPart.BRONZE_GEAR, 2);
                    step++;
                } else if (step == 2 && done) {
                    check(peakMachines == 2 && peak == 2 && spent() == 800 && stock(gear) == 2, "normal mode " + spent());
                    log("Mode off restored two ordinary 400 FE jobs");
                    shot = true;
                }
            }
        }
    }

    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m) || m.report() == null) return false;
        if (BiofuelPanelPreview.find(game, "cpu.export") == null) press(game, "terminal.craft");
        if (view == View.ENABLE) press(game, "terminal.quantum_short");
        if (view == View.NORMAL_AGAIN) {
            if (step != 1 || m.inFlight() > 0 || !m.accelerated()) return false;
            press(game, "terminal.quantum_short");
        }
        return true;
    }
}
