package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CabinetModule;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.orders.FactoryDiskRunner;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.QuantumComputer.Mode;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.orders.QuantumComputer.StateCode.*;

/** Verifies Factory Disk recording/execution/conservation, Autarchy synthesis/dismantling, and 1024-unit orders across restart. */
final class AutarchyRestart extends RestartScene {
    private static final BlockPos DESK = new BlockPos(6, 149, 8), LINE = Chamber.outlet(DESK),
            LATHE = LINE.west(2), BANK = LINE.east(2), BIG_HUB = new BlockPos(24, 148, 10);
    private static final BlockHitResult CABINET_TOP = new BlockHitResult(Vec3.ZERO, Direction.UP, BlockPos.ZERO, false);
    private static final Path SNAPSHOT = Path.of("../autarchy-state.txt");

    private FakePlayer user;
    private Cabinet hub, bigHub;
    private QuantumComputer desk, bigDesk;
    private ServiceHatch power, bigPower;
    private PlantBlockEntity lathe;
    private AtomicBank bank;
    private int phase, waitTicks, drainTicks, lowFeProgress = -1;
    private long savedFees, savedEnergy;
    private int savedProgress, savedDuration, savedFe, savedCooling, savedFeBalance;
    private String savedRecipe = "";
    private ItemStack removedDisk = ItemStack.EMPTY;

    AutarchyRestart(ServerLevel level) { super(level); }

    private int inputCount(Item item) {
        int n = 0;
        for (int i = 0; i < QuantumComputer.INPUT_END; i++) {
            var s = desk.inventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }
    private int outputCount(Item item) {
        int n = 0;
        for (int i = QuantumComputer.INPUT_END; i < QuantumComputer.SLOT_COUNT; i++) {
            var s = desk.inventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }
    private void clearOutput() {
        for (int i = QuantumComputer.INPUT_END; i < QuantumComputer.SLOT_COUNT; i++)
            desk.inventory().setItem(i, ItemStack.EMPTY);
    }
    private void clearInputs() {
        for (int i = 0; i < QuantumComputer.INPUT_END; i++)
            desk.inventory().setItem(i, ItemStack.EMPTY);
    }
    private void install(CabinetModule slot, ItemStack stack) {
        user.setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        hub.installModule(user, user.getMainHandItem());
        check(!hub.module(slot).isEmpty(), "install " + slot);
    }
    private ItemStack removeTop() {
        user.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        check(hub.removeModule(user, CABINET_TOP), "remove cartridge from top");
        for (int i = 0; i < user.getInventory().getContainerSize(); i++) {
            var s = user.getInventory().getItem(i);
            if (s.is(CabinetModule.FACTORY.item()) || s.is(CabinetModule.AUTARCHY.item()))
                return user.getInventory().removeItem(i, 1);
        }
        return ItemStack.EMPTY;
    }
    private void feed(Item item, int count) {
        var stack = new ItemStack(item, count);
        check(desk.supply(stack) && stack.isEmpty(), "feed " + item + " x" + count);
    }
    private void buildBigCabinet() {
        var home = user.position();
        user.setPos(BIG_HUB.south(2).getCenter());
        place(BIG_HUB, ModBlocks.CABINET_CONSOLE.get());
        bigHub = (Cabinet) level.getBlockEntity(BIG_HUB);
        check(bigHub.bind(user), "big cabinet owner");
        check(bigHub.command(user, LARGER) && bigHub.command(user, LARGER), "upgrade to tier 2");
        for (var e : bigHub.plan().materials().entrySet())
            for (int left = e.getValue(); left > 0; left -= 64)
                check(user.getInventory().add(new ItemStack(e.getKey(), Math.min(64, left))), "big cabinet parts");
        for (int i = 0; i < bigHub.plan().height(); i++)
            check(bigHub.plan().build(user, i, false, 512) > 0, "big layer " + i);
        Chamber.assemble(this, user, bigHub);
        check(bigHub.plan().scan(level, user.getUUID()).port(CRYOGENIC_INLET)
                .supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "big nitrogen");
        check(bigHub.command(user, START), "big start");
        user.setPos(home);
        bigDesk = bigHub.computer();
        bigPower = bigHub.plan().scan(level, user.getUUID()).port(FE_INLET);
    }
    private void attach() {
        desk = (QuantumComputer) level.getBlockEntity(DESK);
        hub = (Cabinet) level.getBlockEntity(Chamber.console(DESK));
        power = hub.plan().scan(level, user.getUUID()).port(FE_INLET);
        lathe = (PlantBlockEntity) level.getBlockEntity(LATHE);
        bank = (AtomicBank) level.getBlockEntity(BANK);
        bigHub = (Cabinet) level.getBlockEntity(BIG_HUB);
        bigDesk = bigHub.computer();
        bigPower = bigHub.plan().scan(level, user.getUUID()).port(FE_INLET);
        check(resumed ? desk.canUse(user) : desk.bind(user), "owner binding");
    }
    private boolean hasSampleTag(ItemStack disk) {
        return "keep-me".equals(disk.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getStringOr("sample", ""));
    }
    @Override protected int timeout() { return 3600; }

    @Override protected void start() throws Exception {
        level.setChunkForced(1, 0, true);
        user = player("Autarch");
        user.setPos(DESK.getCenter().add(0, 0, 2.5));
        if (!resumed) {
            chamber = Chamber.build(this, user, DESK);
            buildBigCabinet();
            return;
        }
        chamber = Chamber.find(level, user, DESK);
        var parts = Files.readString(SNAPSHOT).trim().split("\\|");
        savedRecipe = parts[0];
        savedProgress = Integer.parseInt(parts[1]);
        savedDuration = Integer.parseInt(parts[2]);
        savedFe = Integer.parseInt(parts[3]);
        savedCooling = Integer.parseInt(parts[4]);
        savedFees = Long.parseLong(parts[5]);
        savedEnergy = Long.parseLong(parts[6]);
    }
    @Override protected void begin() throws Exception {
        if (!resumed) {
            place(LATHE, Station.PRECISION_LATHE.block());
            place(BANK, ModBlocks.ATOMIC_BANK.get());
            place(BANK.east(), ModBlocks.MATTER_ASSEMBLER.get());
            place(BANK.west(), ModBlocks.MATTER_DECOMPOSER.get());
            for (int x = 4; x <= 8; x++) place(new BlockPos(x, LINE.getY() - 1, LINE.getZ()), ModBlocks.DATA_BUS.get());
            attach();
            chamber = null;
            check(desk.bind(user), "bind desk");
            // Seed Fe atoms in AtomicBank by dismantling 4 iron ingots cleanly.
            desk.learn(Items.IRON_INGOT);
            desk.learn(RequestPart.IRON_GEAR.item());
            feed(Items.IRON_INGOT, 4);
            check(desk.request(Items.IRON_INGOT, 4, Mode.DISMANTLE), "seed dismantle order");
            return;
        }
        attach();
        chamber = null;
        var disk = hub.module(CabinetModule.FACTORY);
        check(!disk.isEmpty() && hasSampleTag(disk), "disk sample tag survived restart");
        var line = FactoryDiskRunner.readLine(disk);
        check(line != null && line.recipeId().toString().equals(savedRecipe)
                && line.energy() == savedFe && line.cooling() == savedCooling && line.duration() == savedDuration,
                "disk line survived restart");
        check(desk.diskProgress() >= savedProgress && desk.diskProgress() < savedDuration,
                "disk progress survived restart: " + desk.diskProgress() + " vs " + savedProgress);
        savedProgress = desk.diskProgress();
        check(bigHub.memoryRackCount() == 30 && bigDesk.maxOrder() == 1024 && bigDesk.queueLimit() == 512,
                "big cabinet specs after restart");
        check(bigDesk.queued() == 1 && bigDesk.order(0).total() == 1024, "1024 order survived restart");
        savedFees = desk.fees();
        savedEnergy = desk.energy();
    }

    private void powerAll() {
        if (bigPower != null) bigPower.receiveEnergy(2048);
        if (phase != 70 && power.energy() < 512)
            power.receiveEnergy(512 - power.energy());
        if (lathe != null) lathe.receiveEnergy(64);
        if (bank != null) bank.receiveEnergy(96);
    }

    @Override protected boolean tick() throws Exception {
        powerAll();
        if (!resumed) {
            // Phase 0: wait for seed Fe atoms (4 Fe).
            if (phase == 0) {
                if (++waitTicks > 400) throw new AssertionError("phase 0 stalled: state=" + desk.state()
                        + " hint=" + desk.hint() + " occ=" + desk.occupied() + " q=" + desk.queued()
                        + " cables=" + desk.cables() + " banks=" + desk.banks() + " fe=" + desk.energy());
                if (desk.occupied() || desk.queued() > 0) return false;
                check(bank.balance(2) == 4, "seeded 4 Fe atoms, got " + bank.balance(2));
                // Phase 1: WITHOUT AUTARCHY, CRAFT IRON_GEAR with 0 IRON_INGOT must fail with MISSING.
                feed(ModItems.PLANT_GREASE.get(), 1);
                check(desk.request(RequestPart.IRON_GEAR.item(), 1, Mode.CRAFT), "request without autarchy");
                phase = 1;
                waitTicks = 0;
                return false;
            }
            if (phase == 1) {
                if (++waitTicks < 30) return false;
                check(desk.state() == MISSING && !desk.occupied(), "refuses missing craft without autarchy: " + desk.state());
                check(bank.balance(2) == 4 && inputCount(ModItems.PLANT_GREASE.get()) == 1, "nothing consumed without autarchy");
                check(desk.cancel(0), "cancel refused order");
                // Phase 2: WITH AUTARCHY, same order resolves via AtomicBank synthesis + lathe!
                install(CabinetModule.AUTARCHY, new ItemStack(CabinetModule.AUTARCHY.item()));
                check(desk.request(RequestPart.IRON_GEAR.item(), 1, Mode.CRAFT), "request with autarchy");
                phase = 2;
                waitTicks = 0;
                return false;
            }
            if (phase == 2) {
                if (++waitTicks > 500) throw new AssertionError("phase 2 stalled: state=" + desk.state()
                        + " hint=" + desk.hint() + " occ=" + desk.occupied() + " q=" + desk.queued()
                        + " fe=" + desk.energy() + " bankFe=" + bank.energy() + " bankBal=" + bank.balance(2));
                if (desk.occupied() || desk.queued() > 0) return false;
                // Direct bank synthesis (2 Fe, 1952 FE) is cheaper than bank (2 IRON_INGOT, 1952 FE) + lathe (272 FE).
                check(inputCount(RequestPart.IRON_GEAR.item()) == 1 && inputCount(ModItems.PLANT_GREASE.get()) == 1
                        && inputCount(Items.IRON_INGOT) == 0,
                        "autarchy picked lowest-cost synthesis route: gear=" + inputCount(RequestPart.IRON_GEAR.item())
                        + " grease=" + inputCount(ModItems.PLANT_GREASE.get())
                        + " iron=" + inputCount(Items.IRON_INGOT)
                        + " fe=" + bank.balance(2) + " state=" + desk.state());
                check(bank.balance(2) == 2, "autarchy consumed 2 Fe atoms, left " + bank.balance(2));
                clearInputs();
                // Phase 3: background dismantling ONLY above configured reserve, never custom-data items.
                feed(Items.IRON_INGOT, 8);
                var named = new ItemStack(Items.IRON_INGOT, 1);
                named.set(DataComponents.CUSTOM_NAME, Component.literal("Relic"));
                desk.inventory().setItem(10, named);
                feed(Items.COPPER_INGOT, 4);
                check(desk.reserve(Items.IRON_INGOT, 4), "set iron reserve to 4");
                phase = 3;
                waitTicks = 0;
                return false;
            }
            if (phase == 3) {
                if (desk.occupied() || desk.queued() > 0 || ++waitTicks < 60) return false;
                check(outputCount(Items.IRON_INGOT) == 4, "iron reserve kept in output: " + outputCount(Items.IRON_INGOT));
                check(inputCount(Items.IRON_INGOT) == 1 && desk.inventory().getItem(10).has(DataComponents.CUSTOM_NAME),
                        "named iron ingot never touched: input=" + inputCount(Items.IRON_INGOT));
                check(inputCount(Items.COPPER_INGOT) == 4, "unreserved copper never dismantled");
                check(bank.balance(2) == 6, "4 surplus iron dismantled into Fe: " + bank.balance(2));
                check(desk.reserve(Items.IRON_INGOT, 0), "clear reserve");
                clearInputs();
                clearOutput();
                removeTop();
                check(hub.module(CabinetModule.AUTARCHY).isEmpty(), "autarchy removed");
                // Phase 4: install blank factory disk with existing CUSTOM_DATA and record a real workshop order.
                var disk = new ItemStack(CabinetModule.FACTORY.item());
                var tag = new CompoundTag();
                tag.putString("sample", "keep-me");
                disk.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                install(CabinetModule.FACTORY, disk);
                feed(Items.IRON_INGOT, 2);
                feed(ModItems.PLANT_GREASE.get(), 1);
                check(desk.request(RequestPart.IRON_GEAR.item(), 1, Mode.CRAFT), "record real workshop order");
                phase = 4;
                return false;
            }
            if (phase == 4) {
                if (desk.occupied() || desk.queued() > 0) return false;
                var disk = hub.module(CabinetModule.FACTORY);
                check(desk.diskRecorded(), "disk recorded completed order");
                check(hasSampleTag(disk), "recording preserved existing CUSTOM_DATA");
                var line = FactoryDiskRunner.readLine(disk);
                check(line != null && line.duration() > 0 && line.energy() > 0 && line.cooling() > 0, "valid measured disk line");
                savedRecipe = line.recipeId().toString();
                savedDuration = line.duration();
                savedFe = (int) line.energy();
                savedCooling = line.cooling();
                clearInputs();
                clearOutput();
                // Phase 5: run one virtual batch and verify exact item & FE conservation + diskRate > 0.
                feed(Items.IRON_INGOT, 2);
                feed(ModItems.PLANT_GREASE.get(), 1);
                savedFees = desk.fees();
                savedEnergy = desk.energy();
                phase = 5;
                waitTicks = 0;
                return false;
            }
            if (phase == 5) {
                if (outputCount(RequestPart.IRON_GEAR.item()) == 0) {
                    if (++waitTicks > savedDuration + 20) throw new AssertionError("disk batch stalled at " + desk.diskProgress());
                    return false;
                }
                check(inputCount(Items.IRON_INGOT) == 0 && inputCount(ModItems.PLANT_GREASE.get()) == 0, "disk consumed exact inputs");
                check(outputCount(RequestPart.IRON_GEAR.item()) == 1, "disk produced exact output");
                long feeDelta = desk.fees() - savedFees;
                int expectedMonitor = Math.ceilDiv(savedDuration, 5);
                check(feeDelta == savedFe + expectedMonitor || feeDelta == savedFe + expectedMonitor - 1
                                || feeDelta == savedFe + expectedMonitor + 1,
                        "exact FE conservation: delta=" + feeDelta + " expected=" + (savedFe + expectedMonitor));
                check(desk.diskRate() > 0f, "diskRate positive while running: " + desk.diskRate());
                // Phase 6: verify overwrite is refused by running a different CRAFT order.
                clearOutput();
                feed(RequestPart.BRONZE_INGOT.item(), 2);
                feed(ModItems.PLANT_GREASE.get(), 1);
                check(desk.request(RequestPart.BRONZE_GEAR.item(), 1, Mode.CRAFT), "second craft order");
                phase = 6;
                return false;
            }
            if (phase == 6) {
                if (desk.occupied() || desk.queued() > 0) return false;
                var line = FactoryDiskRunner.readLine(hub.module(CabinetModule.FACTORY));
                check(line != null && line.recipeId().toString().equals(savedRecipe), "recorded disk never overwritten");
                clearInputs();
                clearOutput();
                // Phase 65: player order takes priority over disk.
                feed(Items.IRON_INGOT, 4);
                feed(ModItems.PLANT_GREASE.get(), 2);
                check(desk.request(RequestPart.IRON_GEAR.item(), 1, Mode.CRAFT), "priority player order");
                check(desk.diskProgress() == 0, "disk waits before player order starts");
                phase = 65;
                waitTicks = 0;
                return false;
            }
            if (phase == 65) {
                if (desk.occupied() || desk.queued() > 0) return false;
                clearInputs();
                clearOutput();
                // Phase 66: full output blocks disk with zero loss.
                for (int i = QuantumComputer.INPUT_END; i < QuantumComputer.SLOT_COUNT; i++)
                    desk.inventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
                feed(Items.IRON_INGOT, 2);
                feed(ModItems.PLANT_GREASE.get(), 1);
                savedFees = desk.fees();
                phase = 66;
                waitTicks = 0;
                return false;
            }
            if (phase == 66) {
                if (++waitTicks < 10) return false;
                check(desk.diskProgress() == 0 && desk.diskRate() == 0f, "full output blocks disk");
                check(inputCount(Items.IRON_INGOT) == 2 && inputCount(ModItems.PLANT_GREASE.get()) == 1, "no inputs lost when output full");
                check(desk.fees() == savedFees, "no FE spent when output full");
                clearOutput();
                // Phase 70: lack of FE blocks disk with zero loss.
                desk.prepare(hub, Math.max(0, desk.energy() - 1));
                savedFees = desk.fees();
                lowFeProgress = -1;
                phase = 70;
                waitTicks = 0;
                return false;
            }
            if (phase == 70) {
                if (power.energy() > 0 || desk.energy() >= savedFe) {
                    if (++drainTicks > 200) throw new AssertionError("phase 70 drain stalled: hatch="
                            + power.energy() + " desk=" + desk.energy() + " hub=" + hub.condition());
                    desk.prepare(hub, Math.max(0, desk.energy() - 1));
                    savedFees = desk.fees();
                    waitTicks = 0;
                    return false;
                }
                if (lowFeProgress < 0) lowFeProgress = desk.diskProgress();
                if (++waitTicks < 10) return false;
                check(desk.energy() < savedFe, "low FE condition active: " + desk.energy());
                check(desk.diskProgress() == lowFeProgress && desk.diskRate() == 0f,
                        "low FE blocks disk: " + desk.diskProgress() + " vs " + lowFeProgress);
                check(inputCount(Items.IRON_INGOT) == 2 && inputCount(ModItems.PLANT_GREASE.get()) == 1, "no inputs lost on low FE");
                phase = 75;
                waitTicks = 0;
                return false;
            }
            if (phase == 75) {
                if (++waitTicks > 300) throw new AssertionError("phase 75 stalled: prog=" + desk.diskProgress()
                        + " dur=" + savedDuration + " energy=" + desk.energy() + " hatch=" + power.energy()
                        + " work=" + desk.workAllowed() + " hub=" + hub.condition() + " state=" + desk.state()
                        + " iron=" + inputCount(Items.IRON_INGOT) + " grease=" + inputCount(ModItems.PLANT_GREASE.get())
                        + " outGear=" + outputCount(RequestPart.IRON_GEAR.item()));
                // Wait until disk starts progressing again after restart of power.
                if (desk.diskProgress() < Math.max(1, savedDuration / 3)) return false;
                savedFees = desk.fees();
                removedDisk = removeTop();
                check(!removedDisk.isEmpty() && hasSampleTag(removedDisk) && FactoryDiskRunner.hasLine(removedDisk),
                        "removed disk keeps data");
                phase = 76;
                waitTicks = 0;
                return false;
            }
            if (phase == 76) {
                if (++waitTicks < 5) return false;
                check(desk.diskProgress() == 0 && desk.diskRate() == 0f, "removed disk resets progress cleanly");
                check(inputCount(Items.IRON_INGOT) == 2 && inputCount(ModItems.PLANT_GREASE.get()) == 1, "zero loss on mid-batch removal");
                check(desk.fees() == savedFees, "zero FE lost after removal");
                // Reinstall disk, wait until mid-batch, queue 1024 order on bigDesk, and restart server!
                install(CabinetModule.FACTORY, removedDisk);
                phase = 80;
                waitTicks = 0;
                return false;
            }
            if (phase == 80) {
                if (++waitTicks > 600) throw new AssertionError("phase 80 stalled: bigWork=" + bigDesk.workAllowed()
                        + " racks=" + bigHub.memoryRackCount() + " prog=" + desk.diskProgress()
                        + " dur=" + savedDuration + " state=" + desk.state() + " energy=" + desk.energy());
                if (!bigDesk.workAllowed() || bigHub.memoryRackCount() < 30) return false;
                if (desk.diskProgress() < Math.max(1, savedDuration / 3) || desk.diskProgress() >= savedDuration - 1) return false;
                var home = user.position();
                user.setPos(bigDesk.getBlockPos().getCenter().add(0, 0, 2.5));
                check(bigDesk.bind(user), "bind big desk");
                check(bigDesk.maxOrder() == 1024 && bigDesk.queueLimit() == 512, "big desk limits");
                check(bigDesk.request(RequestPart.IRON_GEAR.item(), 1024, Mode.CRAFT), "queue 1024 order");
                user.setPos(home);
                Files.writeString(SNAPSHOT, savedRecipe + "|" + desk.diskProgress() + "|" + savedDuration + "|"
                        + savedFe + "|" + savedCooling + "|" + desk.fees() + "|" + desk.energy());
                return true;
            }
            return false;
        }
        // Post-restart: let the resumed mid-batch finish and verify exact conservation + clearDisk.
        if (outputCount(RequestPart.IRON_GEAR.item()) == 0) {
            if (++waitTicks > savedDuration + 30) throw new AssertionError("resumed disk batch stalled at " + desk.diskProgress());
            return false;
        }
        check(inputCount(Items.IRON_INGOT) == 0 && inputCount(ModItems.PLANT_GREASE.get()) == 0, "resumed batch consumed exact inputs");
        check(outputCount(RequestPart.IRON_GEAR.item()) == 1, "resumed batch delivered exact output");
        long feeDelta = desk.fees() - savedFees;
        int remaining = savedDuration - savedProgress;
        int expectedMonitor = Math.ceilDiv(remaining, 5);
        check(feeDelta >= savedFe && feeDelta <= savedFe + expectedMonitor + 2,
                "resumed batch charged FE once: delta=" + feeDelta + " fe=" + savedFe + " rem=" + remaining);
        check(desk.clearDisk(), "clearDisk succeeds");
        check(!desk.diskRecorded(), "disk line cleared");
        check(hasSampleTag(hub.module(CabinetModule.FACTORY)), "clearDisk preserved existing CUSTOM_DATA");
        return true;
    }
}
