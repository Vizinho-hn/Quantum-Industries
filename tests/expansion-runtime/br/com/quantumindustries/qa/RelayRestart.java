package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.StationMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.relay.ArrivalArchive;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import br.com.quantumindustries.relay.ReturnStation;
import br.com.quantumindustries.research.WorldResearchData;
import br.com.quantumindustries.world.VaultImpactSpawner;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.relay.ReturnStation.*;
import static br.com.quantumindustries.relay.ReturnStation.Command.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class RelayRestart extends RestartScene {
    private static final BlockPos A = ORIGIN.north(5), B = ORIGIN.south(5), CPU = ORIGIN.west(3).above(), TURN = Chamber.outlet(CPU).west(2);
    private FakePlayer sender, listener;
    private StationMenu panel;
    private ReturnStation tx, rx;
    private QuantumComputer desk;
    private PlantBlockEntity lathe;
    private ArrivalArchive archive;
    private int held = -1, stage;

    RelayRestart(ServerLevel level) { super(level); }
    private void mast(BlockPos pos, Direction look) {
        level.setBlockAndUpdate(pos, ModBlocks.RETURN_STATION.get().defaultBlockState().setValue(HORIZONTAL_FACING, look));
        level.setBlockAndUpdate(pos.above(), ModBlocks.RETURN_ANTENNA.get().defaultBlockState().setValue(HORIZONTAL_FACING, look));
    }
    private void checkIntegrity() {
        var p = archive.first();
        check(archive.intact(p), "stored packet");
        check(!archive.intact(new ArrivalArchive.Packet(UUID.randomUUID(), 1, p.body(), p.checksum())), "foreign save");
        check(!archive.intact(new ArrivalArchive.Packet(p.world(), 2, p.body(), p.checksum())), "wrong sequence");
        check(!archive.intact(new ArrivalArchive.Packet(p.world(), 1, "cut", p.checksum())), "truncated record");
        check(!archive.intact(new ArrivalArchive.Packet(p.world(), 1, p.body(), p.checksum() + 1)), "checksum");
    }
    @Override protected void start() {
        sender = player("Emitter");
        listener = player("Listener");
        sender.setPos(A.south().getCenter());
        listener.setPos(B.north().getCenter());
        archive = ArrivalArchive.get(level);
        checkIntegrity();
        if (!resumed) {
            // An existing world knows the vault was generated but never stored its position.
            WorldResearchData.get(level).markVaultSpawned();
            place(A.east(), Blocks.CHEST);
            VaultImpactSpawner.arrive(sender);
            check(archive.impact() == null && level.getBlockState(A.east()).is(Blocks.CHEST), "no second impact");
            mast(A, Direction.SOUTH);
            mast(B, Direction.NORTH);
            chamber = Chamber.build(this, sender, CPU);
            place(TURN, Station.PRECISION_LATHE.block());
            for (int i = 0; i <= 2; i++) place(Chamber.outlet(CPU).west(i).below(), ModBlocks.DATA_BUS.get());
        }
        desk = (QuantumComputer) level.getBlockEntity(CPU);
        lathe = (PlantBlockEntity) level.getBlockEntity(TURN);
        tx = (ReturnStation) level.getBlockEntity(A);
        rx = (ReturnStation) level.getBlockEntity(B);
        check(tx.bind(sender) && rx.bind(listener) && !rx.bind(sender), "independent operators");
        panel = new StationMenu(32, sender.getInventory(), A);
        sender.containerMenu = panel;
        check(!panel.clickMenuButton(listener, MODE.ordinal()) && !panel.clickMenuButton(sender, 293), "menu permissions");
        if (resumed) {
            check(!archive.confirmed() && tx.phase() == Phase.BACK && tx.elapsed() == 49, "pending reply");
            check(archive.impact().equals(A) && tx.elapsed() == rx.elapsed(), "resumed both sides");
            check(tx.energy() == 3200 - TICKS * SEND - 49 * RECEIVE, "emitter save");
            check(rx.energy() == 3200 - TICKS * RECEIVE - 49 * SEND, "listener save");
            check(!rx.control(listener, REPLY) && !tx.control(sender, PRINT), "no replay or early blueprint");
        }
    }
    @Override protected void begin() {
        check(desk.bind(sender), "computer owner");
        check(desk.supply(new ItemStack(ModItems.BRONZE_GEAR.get(), 64)) &&
                desk.supply(new ItemStack(ModItems.MECHANICAL_SHAFT.get(), 2)), "two batches of gears");
        check(desk.request(RequestPart.TRANSMISSION_DRIVE, 1) && desk.request(RequestPart.TRANSMISSION_DRIVE, 1), "drive orders");
        check(!tx.control(sender, RESTORE), "legacy took no book");
        sender.getInventory().add(new ItemStack(ModItems.QUANTUM_GUIDEBOOK.get()));
        check(tx.control(sender, RESTORE) && archive.impact().equals(A) && !archive.locate(level, B), "recover once");
        check(panel.clickMenuButton(sender, MODE.ordinal()), "tx");
        check(rx.control(listener, MODE) && rx.control(listener, MODE), "rx");
        check(tx.control(sender, PREVIOUS) && tx.channel() == 16 && !tx.control(sender, TRANSMIT), "channel mismatch");
        check(tx.control(sender, NEXT) && !tx.control(sender, TRANSMIT), "no power");
        check(!tx.control(sender, PRINT), "not verified");
    }
    @Override protected boolean tick() {
        if (resumed) {
            if (tx.phase() != Phase.DONE) return false;
            check(rx.phase() == Phase.DONE && archive.confirmed(), "receipt");
            check(tx.energy() == 1280 && rx.energy() == 1280, "3,840 FE round trip");
            var note = archive.receipt();
            check(note.sentBy().id().equals(sender.getUUID()) && note.returnedBy().id().equals(listener.getUUID())
                    && note.sender().equals(A) && note.listener().equals(B) && note.channel() == 1, "operators, sites, channel");
            check(!tx.control(sender, PRINT), "paper missing");
            sender.getInventory().add(new ItemStack(Items.PAPER));
            check(panel.clickMenuButton(sender, PRINT.ordinal()), "issue plan");
            var plans = sender.getInventory().getNonEquipmentItems().stream()
                    .filter(stack -> stack.is(ModItems.ORBITAL_PLAN.get())).toList();
            check(plans.size() == 1 && OrbitalPlanItem.valid(level, plans.getFirst()), "bound plan");
            check(!OrbitalPlanItem.valid(level, new ItemStack(ModItems.ORBITAL_PLAN.get())), "unissued plan");
            check(!tx.control(sender, PRINT) && sender.getInventory().countItem(Items.PAPER) == 0, "one sheet only");
            check(tx.control(sender, RESET) && archive.receipt().equals(note), "reset preserves ledger");
            place(A, Blocks.AIR);
            mast(A, Direction.SOUTH);
            check(!panel.stillValid(sender) && !panel.clickMenuButton(sender, MODE.ordinal()), "replaced station");
            return true;
        }
        desk.receiveEnergy(64);
        lathe.receiveEnergy(64);
        if (stage == 0 && ticks > 600) throw new AssertionError("drive orders " + desk.state() + " " + desk.hint());
        if (stage == 0 && desk.queued() == 0) {
            check(desk.delivered() == 2 && desk.inventory().countItem(ModItems.TRANSMISSION_DRIVE.get()) == 2, "drive output");
            check(desk.inventory().countItem(ModItems.BRONZE_GEAR.get()) == 0 &&
                    desk.inventory().countItem(ModItems.MECHANICAL_SHAFT.get()) == 0, "64 gears and two shafts");
            tx.receiveEnergy(84);
            rx.receiveEnergy(128);
            check(tx.control(sender, TRANSMIT) && !tx.control(sender, TRANSMIT), "start once");
            check(!rx.control(listener, NEXT) && !rx.control(listener, REPLY), "interlock");
            stage = 1;
        } else if (stage == 1 && tx.elapsed() == 7) {
            check(tx.energy() == 0 && rx.energy() == 100, "first depletion");
            held = ticks;
            stage++;
        } else if (stage == 2 && ticks > held + 6) {
            check(tx.elapsed() == 7 && rx.energy() == 100, "no peer debit while stopped");
            place(ORIGIN.above(), Blocks.STONE);
            stage++;
        } else if (stage == 3) {
            check(tx.elapsed() == 7, "wall blocks both");
            tx.receiveEnergy(3200 - 7 * SEND - tx.energy());
            rx.receiveEnergy(3200 - 7 * RECEIVE - rx.energy());
            if (tx.energy() == 3200 - 7 * SEND && rx.energy() == 3200 - 7 * RECEIVE) {
                check(tx.signal() == Signal.BLOCKED, "broken line");
                place(ORIGIN.above(), Blocks.AIR);
                stage++;
            }
        } else if (stage == 4 && tx.phase() == Phase.READ) {
            check(!archive.confirmed() && !tx.control(sender, REPLY), "receiver required");
            check(rx.control(listener, REPLY), "authorized return");
            stage++;
        }
        return stage == 5 && tx.elapsed() == 49;
    }
}
