package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.orders.WorkshopNetwork;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import static br.com.quantumindustries.orders.RequestPart.*;
import static br.com.quantumindustries.orders.QuantumComputer.StateCode.*;

final class OrdersRestart extends RestartScene {
    private static final BlockPos DESK = new BlockPos(6, 149, 8), LINE = Chamber.outlet(DESK), FOUNDRY = LINE.west(2),
            TURN = LINE.west(4), CHIP = LINE.east(2), BANK = LINE.east(5), GAP = FOUNDRY.below();
    private QuantumComputer desk;
    private AtomicBank bank;
    private PlantBlockEntity foundry, lathe, engraver;
    private FakePlayer owner;
    private ComputerMenu menu;
    private int phase;
    private int elapsed;

    OrdersRestart(ServerLevel level) { super(level); }
    private void feed(ItemLike item, int count) {
        var stack = new ItemStack(item.asItem(), count);
        check(desk.supply(stack) && stack.isEmpty(), "feed " + item);
    }
    private int count(ItemLike item) {
        return desk.inventory().countItem(item.asItem());
    }
    private void attach() {
        desk = chamber.desk();
        bank = (AtomicBank) level.getBlockEntity(BANK);
        foundry = (PlantBlockEntity) level.getBlockEntity(FOUNDRY);
        lathe = (PlantBlockEntity) level.getBlockEntity(TURN);
        engraver = (PlantBlockEntity) level.getBlockEntity(CHIP);
        check(resumed ? desk.canUse(owner) : desk.bind(owner), "owner binding");
        var second = player("Other");
        second.setPos(owner.position());
        check(!desk.bind(second) && !desk.canUse(second), "private terminal");
        menu = new ComputerMenu(7, owner.getInventory(), DESK);
        owner.containerMenu = menu;
        check(!menu.clickMenuButton(second, ComputerMenu.PAUSE), "foreign menu click");
        check(!menu.clickMenuButton(owner, Integer.MAX_VALUE), "bad command");
        check(desk.port(Direction.DOWN) == null && desk.terminal(Direction.UP) == null, "ports closed");
    }
    @Override protected void start() {
        owner = player("Architect");
        owner.setPos(DESK.getCenter().add(0, 0, 2.5));
        chamber = resumed ? Chamber.find(level, owner, DESK) : Chamber.build(this, owner, DESK);
    }
    @Override protected void begin() {
        if (!resumed) {
            place(FOUNDRY, Station.INDUCTION_CRUCIBLE.block());
            place(TURN, Station.PRECISION_LATHE.block());
            place(CHIP, Station.CIRCUIT_ENGRAVER.block());
            place(BANK, ModBlocks.ATOMIC_BANK.get());
            place(BANK.east(), ModBlocks.MATTER_ASSEMBLER.get());
            place(BANK.west(), ModBlocks.MATTER_DECOMPOSER.get());
            for (int x = 2; x <= 11; x++) place(new BlockPos(x, LINE.getY() - 1, LINE.getZ()), ModBlocks.DATA_BUS.get());
            attach();
            for (var part : RequestPart.ALL) check(!part.icon().isEmpty(), "unregistered request " + part);
            check(!engraver.accepts(0, PHASE_ROTOR.icon()), "final program is controlled");
            var graph = WorkshopNetwork.scan(level, DESK);
            check(graph.cables() == 13 && graph.deviceCount() == 4 && graph.reaches(BANK),
                    "physical graph " + graph.cables() + " " + graph.deviceCount());
            place(CHIP.east(), ModBlocks.QUANTUM_COMPUTER.get());
            check(WorkshopNetwork.scan(level, DESK).conflict(), "double controller");
            place(CHIP.east(), Blocks.AIR);
            bank.inventory().setItem(AtomicBank.CARDS + MatterMaterial.TIN.ordinal(), MatterMaterial.TIN.card());
            check(bank.supply(MatterMaterial.TIN.sample()), "tin stock");
            feed(Items.COPPER_INGOT, 3);
            feed(ModItems.ETCHED_PROCESSOR.get(), 1);
            feed(ModItems.ECHO_CONDENSATE.get(), 1);
            feed(ModItems.CINDER_CRYSTAL.get(), 1);
            feed(ModItems.QUARTZ_GRIT.get(), 1);
            feed(Items.GLASS_PANE, 1);
            check(!desk.request(BRONZE_GEAR, 0) && !desk.request(BRONZE_GEAR, desk.maxOrder() + 1), "bad quantities");
            check(desk.request(STELLAR_COMPASS, 1) && desk.request(BRONZE_GEAR, 1), "two jobs");
            check(desk.request(PHASE_ROTOR, 1) && desk.request(IRON_GEAR, 1), "four jobs");
            int limit = desk.queueLimit();
            while (desk.queued() < limit) check(desk.request(IRON_GEAR, 1), "room at " + desk.queued());
            int expectedQueue = Math.min(QuantumComputer.QUEUE,
                    QuantumComputer.LOCAL_QUEUE + 16 * chamber.hub().memoryRackCount());
            check(limit == expectedQueue && !desk.request(QUARTZ, 1), "queue limit " + limit);
            for (int i = limit - 1; i >= 4; i--) check(desk.cancel(i), "trim " + i);
            int stale = ComputerMenu.rowAction(desk.order(2), true);
            check(menu.clickMenuButton(owner, stale) && !menu.clickMenuButton(owner, stale), "stale cancel");
            check(desk.cancel(2) && desk.prioritize(1) && desk.order(0).part() == BRONZE_GEAR, "priority");
            return;
        }
        attach();
        check(desk.queued() == 2 && desk.order(0).part() == BRONZE_GEAR && desk.occupied(), "saved order");
        check(desk.owns(foundry.commission(), FOUNDRY) && foundry.progress() >= 20, "saved reservation");
        check(bank.balance(1) == 0 && count(Items.COPPER_INGOT) == 0 && count(TIN_INGOT.item()) == 0, "no duplicate stock");
        check(foundry.stack(0).getCount() == 3 && foundry.stack(1).getCount() == 1, "real charge");
        check(!foundry.canUse(owner) && !foundry.canSupply(TIN_INGOT.icon()), "reservation gates");
        check(desk.operations() == 1 && desk.delivered() == 0, "one completed bank operation");
        place(GAP, Blocks.AIR);
    }
    @Override protected boolean tick() {
        desk.receiveEnergy(96);
        bank.receiveEnergy(96);
        foundry.receiveEnergy(64);
        lathe.receiveEnergy(64);
        engraver.receiveEnergy(64);
        if (!resumed) {
            if (ticks == 70) {
                check(desk.state() == MISSING && desk.hint() == ModItems.PLANT_GREASE.get(), "deficit " + desk.state() + " " + desk.hint());
                check(!desk.occupied() && count(Items.COPPER_INGOT) == 3 && bank.balance(1) == 1, "partial debit");
                feed(ModItems.PLANT_GREASE.get(), 2);
            }
            if (ticks > 350) throw new AssertionError("dispatch " + desk.state() + " " + desk.hint());
            return foundry.progress() >= 20;
        }
        if (ticks == 90) {
            check(desk.state() == DETACHED && foundry.completed(), "offline escrow " + desk.state());
            check(foundry.takeProduct(64).isEmpty() && foundry.stack(2).getCount() == 4, "no tube race");
            try (var tx = Transaction.openRoot()) {
                check(foundry.port(Direction.DOWN).extract(ItemResource.of(BRONZE_INGOT.icon()), 1, tx) == 0, "no external extraction");
            }
            place(GAP, ModBlocks.DATA_BUS.get());
        }
        if (ticks > 1800) throw new AssertionError("stalled at " + desk.state() + " " + desk.hint() + " step " + desk.operations());
        if (phase == 0 && desk.delivered() == 2) {
            check(count(STELLAR_COMPASS.item()) == 1 && count(BRONZE_GEAR.item()) == 1 && desk.operations() == 9,
                    "physical end products " + desk.operations());
            check(desk.queued() == 0 && count(BRONZE_INGOT.item()) == 0 && count(ModItems.PLANT_GREASE.get()) == 0, "no extra precursors");
            check(desk.product().isEmpty() && desk.takeProduct(1).isEmpty(), "private output");
            desk.allowExport(true);
            var port = desk.port(Direction.DOWN);
            check(port != null && desk.takeMatching(1, s -> s.is(STELLAR_COMPASS.item())).is(STELLAR_COMPASS.item()), "filtered delivery");
            desk.allowExport(false);
            try (var tx = Transaction.openRoot()) {
                check(port.extract(ItemResource.of(BRONZE_GEAR.icon()), 1, tx) == 0, "cached port closed");
            }
            desk.allowExport(true);
            check(desk.takeProduct(64).getCount() == 1 && desk.takeProduct(64).isEmpty(), "exactly once");
            feed(Items.IRON_INGOT, 4);
            feed(ModItems.PLANT_GREASE.get(), 2);
            desk.replenish(IRON_GEAR, 1);
            phase = 1;
        } else if (phase == 1 && lathe.progress() > 9) {
            check(desk.cancel(0) && desk.keep() == -1 && !desk.occupied() && !lathe.reservedForDesk(), "abort remote");
            check(count(Items.IRON_INGOT) == 4 && count(ModItems.PLANT_GREASE.get()) == 2 && lathe.inventory().isEmpty(), "physical refund");
            desk.replenish(IRON_GEAR, 1);
            phase = 2;
        } else if (phase == 2 && desk.delivered() == 3) {
            check(desk.takeProduct(1).is(IRON_GEAR.item()), "one requested refill");
            phase = 3;
        } else if (phase == 3 && desk.delivered() == 4 && ++elapsed > 35) {
            check(desk.queued() == 0 && count(IRON_GEAR.item()) == 1 && count(Items.IRON_INGOT) == 0, "maintained level");
            desk.replenish(null, 0);
            check(desk.takeProduct(64).getCount() == 1, "drain last automatic delivery");
            feed(Items.IRON_INGOT, 2);
            feed(ModItems.PLANT_GREASE.get(), 1);
            check(desk.request(IRON_GEAR, 1), "request before disconnection");
            phase = 4;
        } else if (phase == 4 && lathe.progress() > 9) {
            place(GAP, Blocks.AIR);
            check(desk.cancel(0) && !desk.occupied() && !lathe.reservedForDesk(), "abort while detached");
            check(count(Items.IRON_INGOT) == 0 && count(ModItems.PLANT_GREASE.get()) == 0, "no transfer across a gap");
            check(lathe.stack(0).getCount() == 2 && lathe.stack(1).getCount() == 1, "lost cargo on disconnect");
            place(GAP, ModBlocks.DATA_BUS.get());
            phase = 5;
        } else if (phase == 5 && !lathe.product().isEmpty()) {
            check(lathe.takeProduct(1).is(IRON_GEAR.item()) && lathe.inventory().isEmpty(), "local completion only once");
            check(desk.delivered() == 4 && desk.takeProduct(64).isEmpty(), "no canceled dispatch delivered");
            feed(Items.IRON_INGOT, 2);
            feed(ModItems.PLANT_GREASE.get(), 1);
            check(desk.request(IRON_GEAR, 1), "request before workstation removal");
            phase = 6;
        } else if (phase == 6 && lathe.progress() > 9) {
            place(TURN, Blocks.AIR);
            phase = 7;
        } else if (phase == 7 && desk.paused()) {
            check(desk.state() == LOST && !desk.occupied(), "missing station must pause the queue");
            check(count(Items.IRON_INGOT) == 0 && count(IRON_GEAR.item()) == 0, "no spare copies on break");
            check(desk.cancel(0) && desk.queued() == 0, "clear lost job");
            return true;
        }
        return false;
    }
}
