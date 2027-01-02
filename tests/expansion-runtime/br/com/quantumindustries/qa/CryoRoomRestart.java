package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.CryoDoorBlock;
import br.com.quantumindustries.facility.CryoHeatExchangerBlock;
import br.com.quantumindustries.facility.CryoRoomScanner;
import br.com.quantumindustries.facility.CryoRoomScanner.Fault;
import br.com.quantumindustries.facility.CryoWallBlock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** An L-shaped room with an airlock to the west and a single service door to the east. */
final class CryoRoomRestart extends RestartScene {
    /** Interior: x 4..10, z 4..6 and x 4..6, z 1..3, three blocks high. The console is on the south wall. */
    private static final int FLOOR = 149, TOP = 151;
    private static final BlockPos HUB = new BlockPos(5, FLOOR, 7), CORE = new BlockPos(5, FLOOR, 2);
    private static final BlockPos SINGLE = new BlockPos(11, FLOOR, 5), INNER = new BlockPos(3, FLOOR, 5), OUTER = new BlockPos(0, FLOOR, 5);
    private static final BlockPos COOLER = new BlockPos(9, 150, 7), SOCKET = new BlockPos(5, FLOOR, 0), WINDOW = new BlockPos(7, 150, 7);
    private static final BlockPos POWER = new BlockPos(4, FLOOR, 7), COLD = new BlockPos(6, FLOOR, 7), LATHE = new BlockPos(6, FLOOR, -1);
    /** A plain panel, a corner that no interior face touches, and a wall of the airlock. */
    private static final BlockPos WALL = new BlockPos(8, TOP, 7), CORNER = new BlockPos(11, TOP, 7), HALL = new BlockPos(1, 150, 6);
    private static final BlockPos BEHIND = new BlockPos(10, FLOOR, 7);
    private FakePlayer user;
    private Cabinet hub;
    private QuantumComputer cpu;
    private ServiceHatch power, cold;
    private PlantBlockEntity lathe;
    private int phase, mark, heat, gas;
    private long usedBeforeStop;
    private Zombie bare, suited;
    private net.minecraft.world.entity.animal.cow.Cow dry;

    CryoRoomRestart(ServerLevel level) { super(level); }

    private static Set<BlockPos> interior() {
        var cells = new HashSet<BlockPos>();
        for (int y = FLOOR; y <= TOP; y++) {
            for (int x = 4; x <= 10; x++) for (int z = 4; z <= 6; z++) cells.add(new BlockPos(x, y, z));
            for (int x = 4; x <= 6; x++) for (int z = 1; z <= 3; z++) cells.add(new BlockPos(x, y, z));
        }
        return cells;
    }
    private void put(BlockPos pos, BlockState state) { level.setBlockAndUpdate(pos, state); }
    private static BlockState turned(Block block, Direction face) { return block.defaultBlockState().setValue(HORIZONTAL_FACING, face); }
    private void enclose(Set<BlockPos> cells) {
        for (var pos : cells) put(pos, Blocks.AIR.defaultBlockState());
        for (var pos : cells) for (var side : Direction.values()) {
            var next = pos.relative(side);
            if (!cells.contains(next)) put(next, ModBlocks.CRYO_WALL.get().defaultBlockState());
        }
    }
    private void door(BlockPos pos, Direction face) {
        var state = turned(ModBlocks.CRYO_DOOR.get(), face);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        put(pos.above(), state.setValue(CryoDoorBlock.HALF, DoubleBlockHalf.UPPER));
    }
    private boolean open(BlockPos pos) { return CryoDoorBlock.isOpen(level, pos); }
    private boolean locked(BlockPos pos) { return level.getBlockState(pos.above()).getValue(CryoDoorBlock.INTERLOCK_LOCKED); }
    private void click(BlockPos door, boolean shift) {
        user.setShiftKeyDown(shift);
        user.setPos(door.getCenter().add(0, 3, 0));
        var hit = new BlockHitResult(door.getCenter(), Direction.EAST, door, false);
        level.getBlockState(door).useWithoutItem(level, user, hit);
        user.setShiftKeyDown(false);
        user.setPos(HUB.south(2).getCenter());
    }
    private boolean formed(BlockPos pos) { return level.getBlockState(pos).getValue(CryoWallBlock.FORMED); }
    private CryoRoomScanner.Result scan() { return CryoRoomScanner.scan(level, HUB, Direction.SOUTH, user.getUUID()); }
    private void attach() {
        hub = (Cabinet) level.getBlockEntity(HUB);
        cpu = (QuantumComputer) level.getBlockEntity(CORE);
        power = (ServiceHatch) level.getBlockEntity(POWER);
        cold = (ServiceHatch) level.getBlockEntity(COLD);
        lathe = (PlantBlockEntity) level.getBlockEntity(LATHE);
        user.setPos(HUB.south(2).getCenter());
    }

    @Override protected void start() {
        user = player("Cryogenist");
        if (resumed) {
            attach();
            check(hub.customRoom() && hub.enabled() && hub.computerPos().equals(CORE), "room restored");
            check(hub.volume() == 90 && hub.racks() == 14 && cpu.linkedTo(HUB), "restored size and link");
            check(level.getBlockState(INNER).is(ModBlocks.CRYO_DOOR.get()) && !open(INNER) && !open(OUTER), "restored doors");
            check(hub.liquid() > 0, "restored bath");
            return;
        }
        var cells = interior();
        check(cells.size() == 90, "fixture size " + cells.size());
        enclose(cells);
        var hall = new HashSet<BlockPos>();
        for (int x = 1; x <= 2; x++) for (int y = FLOOR; y <= TOP; y++) for (int z = 4; z <= 5; z++) hall.add(new BlockPos(x, y, z));
        enclose(hall);
        for (var pos : cells) put(pos, Blocks.AIR.defaultBlockState());
        put(CORNER, ModBlocks.CRYO_WALL.get().defaultBlockState());
        door(INNER, Direction.WEST);
        door(OUTER, Direction.WEST);
        door(SINGLE, Direction.EAST);
        put(HUB, turned(ModBlocks.CABINET_CONSOLE.get(), Direction.SOUTH));
        put(POWER, turned(ModBlocks.FE_INLET.get(), Direction.SOUTH));
        put(COLD, turned(ModBlocks.CRYOGENIC_INLET.get(), Direction.SOUTH));
        put(WINDOW, ModBlocks.CRYO_GLASS.get().defaultBlockState());
        put(COOLER, ModBlocks.CRYO_HEAT_EXCHANGER.get().defaultBlockState().setValue(CryoHeatExchangerBlock.FACING, Direction.SOUTH));
        put(SOCKET, turned(ModBlocks.DATA_SOCKET.get(), Direction.NORTH));
        put(SOCKET.south(), ModBlocks.DATA_BUS.get().defaultBlockState());
        put(SOCKET.north(), ModBlocks.DATA_BUS.get().defaultBlockState());
        put(LATHE, turned(Station.PRECISION_LATHE.block(), Direction.NORTH));
        hub = (Cabinet) level.getBlockEntity(HUB);
        check(scan().fault() == Fault.NO_CORE, "a room needs a computer " + scan());
        put(CORE, turned(ModBlocks.QUANTUM_COMPUTER.get(), Direction.SOUTH));
        // Two rows of racks stand free in the long arm of the room.
        int racks = 0;
        for (int y = FLOOR; y <= TOP && racks < 14; y++) for (int x = 8; x <= 10 && racks < 14; x++) for (int z : new int[]{4, 6})
            if (racks < 14 && !(x == 9 && y == 150 && z == 6)) { put(new BlockPos(x, y, z), turned(ModBlocks.MEMORY_RACK.get(), Direction.SOUTH)); racks++; }
        attach();
        check(hub.bind(user), "claim");

        var room = scan();
        check(room.sealed() && room.room().core().equals(CORE), "sealed L " + room);
        check(room.room().volume() == 90 && room.room().racks().size() == 14 && room.room().doors().size() == 2, "survey " + room.room().volume());
        check(SOCKET.equals(room.room().socket()) && room.room().exchangers().size() == 1, "services");

        put(WINDOW, Blocks.AIR.defaultBlockState());
        long began = System.nanoTime();
        var broken = scan();
        check(broken.fault() == Fault.BREACH && WINDOW.equals(broken.where()), "open wall " + broken);
        check(System.nanoTime() - began < 1_000_000_000L, "the open wall must fail quickly");
        check(!hub.command(user, Facility.Action.START) && hub.roomFault() == Fault.BREACH && !hub.enabled(), "start refused");
        put(WINDOW, Blocks.STONE.defaultBlockState());
        check(scan().fault() == Fault.BREACH, "stone does not insulate");
        put(WINDOW, ModBlocks.INVAR_FRAME.get().defaultBlockState());
        var frame = scan();
        check(frame.fault() == Fault.BREACH && !frame.sealed(), "an Invar frame does not seal a free room " + frame);
        put(WINDOW, Blocks.GLASS.defaultBlockState());
        check(scan().fault() == Fault.BREACH, "common glass does not seal a free room");
        check(!formed(WALL) && !formed(CORNER), "loose panels before the room is sealed");
        // From here the whole cycle runs without a single window.
        put(WINDOW, ModBlocks.CRYO_WALL.get().defaultBlockState());
        var blind = scan();
        check(blind.sealed() && blind.room().shell().stream().noneMatch(pos -> level.getBlockState(pos).is(ModBlocks.CRYO_GLASS.get())),
                "windows are optional " + blind);
        var twin = new BlockPos(6, TOP, 5);
        put(twin, turned(ModBlocks.QUANTUM_COMPUTER.get(), Direction.SOUTH));
        check(scan().fault() == Fault.AMBIGUOUS, "two computers");
        put(twin, Blocks.AIR.defaultBlockState());
        hugeRoom();
        ventilation();
        check(cold.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 3)), "nitrogen");
        user.setPos(HUB.south(5).getCenter());
        check(user.distanceToSqr(CORE.getCenter()) > 64, "the computer is out of reach");
        check(hub.command(user, Facility.Action.START), "start " + hub.statusDetail().getString());
        check(hub.customRoom() && hub.computer() == cpu && hub.volume() == 90 && hub.limit() == 2, "free room in use");
        user.setPos(HUB.south(2).getCenter());
    }

    private void hugeRoom() {
        var console = new BlockPos(8, 170, 15);
        var cells = new HashSet<BlockPos>();
        for (int x = 0; x < 17; x++) for (int y = 170; y < 187; y++) for (int z = -2; z < 15; z++) cells.add(new BlockPos(x, y, z));
        for (var pos : cells) for (var side : Direction.values()) {
            var next = pos.relative(side);
            if (!cells.contains(next)) level.setBlock(next, ModBlocks.CRYO_WALL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        put(console, turned(ModBlocks.CABINET_CONSOLE.get(), Direction.SOUTH));
        long began = System.nanoTime();
        var result = CryoRoomScanner.scan(level, console, Direction.SOUTH, user.getUUID());
        check(result.fault() == Fault.ROOM_TOO_LARGE, "4913 blocks " + result);
        check(System.nanoTime() - began < 1_000_000_000L, "the large room must fail quickly");
        put(console, Blocks.AIR.defaultBlockState());
    }

    private void ventilation() {
        var out = COOLER.south();
        check(CryoHeatExchangerBlock.output(level, COOLER) == 12, "open air");
        put(out, Blocks.STONE.defaultBlockState());
        check(CryoHeatExchangerBlock.output(level, COOLER) == 0, "obstructed");
        put(out, Blocks.PACKED_ICE.defaultBlockState());
        check(CryoHeatExchangerBlock.output(level, COOLER) == 16, "packed ice");
        put(out, Blocks.BLUE_ICE.defaultBlockState());
        check(CryoHeatExchangerBlock.output(level, COOLER) == 18, "blue ice");
        put(out, Blocks.WATER.defaultBlockState());
        check(CryoHeatExchangerBlock.output(level, COOLER) == 16, "water");
        put(out, Blocks.AIR.defaultBlockState());
    }

    private void next() { phase++; mark = ticks; }

    @Override protected boolean tick() {
        power.receiveEnergy(4096);
        lathe.receiveEnergy(64);
        if (ticks > 2800) throw new AssertionError("phase " + phase + " " + hub.condition() + " " + hub.statusDetail().getString()
                + " " + cpu.state() + " heat " + hub.heat() + " flights " + cpu.inFlight());
        int age = ticks - mark;
        if (resumed) {
            if (!hub.ready() || !cpu.workAllowed()) return false;
            check(hub.customRoom() && hub.roomFault() == Fault.NONE && hub.cooling() == 10, "cooling after restart " + hub.cooling());
            check(hub.used() >= 1000 && hub.liquid() > 900, "no second bath " + hub.used());
            put(WINDOW, Blocks.AIR.defaultBlockState());
            check(formed(WALL) && formed(CORNER), "joined walls after restart");
            check(!hub.command(user, Facility.Action.START) && hub.roomFault() == Fault.BREACH && !hub.complete(), "breach while running");
            check(!formed(WALL) && !formed(CORNER) && !formed(HALL), "breach separates the walls");
            return true;
        }
        switch (phase) {
            case 0 -> {
                if (!cpu.workAllowed()) return false;
                check(hub.cooling() == 10 && hub.ambientGain() == 2, "ventilated exchanger less ambient gain " + hub.cooling() + " " + hub.ambientGain());
                check(level.getBlockState(COOLER).getValue(CryoHeatExchangerBlock.LIT), "fan turns");
                check(level.getBlockState(WINDOW).is(ModBlocks.CRYO_WALL.get()), "running without glass");
                check(formed(WALL) && formed(WINDOW) && formed(CORNER) && formed(HALL), "sealed walls join");
                check(formed(BEHIND), "the wall behind a rack joins");
                check(cpu.supply(new ItemStack(RequestPart.BRONZE_GEAR.item())) && cpu.supply(new ItemStack(RequestPart.PHASE_CHIP.item())), "parts");
                check(cpu.request(RequestPart.PHASE_ROTOR, 1), "order");
                next();
            }
            case 1 -> {
                if (cpu.inFlight() == 0) return false;
                heat = hub.heat();
                gas = hub.liquid();
                click(SINGLE, false);
                check(open(SINGLE), "single door opens");
                next();
            }
            case 2 -> {
                if (age < 75) return false;
                check(open(SINGLE) && hub.venting(), "still open at 75 ticks");
                check(hub.heat() >= heat + 80 && hub.heat() < 400, "heat rises slowly " + heat + " to " + hub.heat());
                check(hub.liquid() > 600 && hub.liquid() < gas, "bath stays in its sump " + hub.liquid());
                check(hub.enabled() && hub.complete() && cpu.workAllowed(), "work goes on");
                next();
            }
            case 3 -> {
                if (open(SINGLE)) { check(age < 30, "automatic closing by 105 ticks"); return false; }
                check(age >= 5, "not before 80 ticks");
                next();
            }
            case 4 -> {
                if (cpu.queued() > 0 || cpu.inFlight() > 0 || hub.heat() > 0) return false;
                check(!hub.venting() && cpu.inventory().countItem(RequestPart.PHASE_ROTOR.item()) == 1, "order delivered");
                click(OUTER, false);
                check(open(OUTER) && locked(INNER), "outer door locks the inner one");
                click(INNER, false);
                check(!open(INNER) && locked(INNER), "interlock");
                click(INNER, true);
                check(open(INNER), "forced open");
                next();
            }
            case 5 -> {
                if (age < 20) return false;
                check(hub.venting() && hub.heat() >= 30, "forced airlock leaks " + hub.heat());
                click(INNER, false);
                click(OUTER, false);
                check(!open(INNER) && !open(OUTER) && !locked(INNER) && !locked(OUTER), "lamps clear");
                next();
            }
            case 6 -> {
                if (hub.heat() > 0 || age < 10) return false;
                click(INNER, false);
                check(open(INNER) && locked(OUTER), "inner door locks the outer one");
                heat = 0;
                next();
            }
            case 7 -> {
                heat = Math.max(heat, hub.heat());
                if (open(INNER)) { check(age < 110 && !hub.venting(), "airlock cycle"); return false; }
                check(age >= 80 && heat > 0 && heat <= 18, "minimal pulse " + heat);
                var cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
                cow.setNoAi(true);
                cow.setPos(SINGLE.getBottomCenter());
                click(SINGLE, false);
                level.addFreshEntity(cow);
                next();
            }
            case 8 -> {
                if (age < 120) return false;
                check(open(SINGLE), "never closes on an animal");
                level.getEntitiesOfClass(net.minecraft.world.entity.animal.cow.Cow.class, new net.minecraft.world.phys.AABB(SINGLE).inflate(2)).forEach(cow -> cow.discard());
                next();
            }
            case 9 -> {
                if (open(SINGLE)) { check(age < 25, "closes once clear"); return false; }
                put(COOLER.south(), Blocks.STONE.defaultBlockState());
                next();
            }
            case 10 -> {
                if (age < 20) return false;
                check(hub.blockedExchangers() == 1 && hub.cooling() == 0, "obstruction reported");
                check(!level.getBlockState(COOLER).getValue(CryoHeatExchangerBlock.LIT), "fan stops");
                put(COOLER.south(), Blocks.AIR.defaultBlockState());
                next();
            }
            case 11 -> {
                if (age < 40 || hub.heat() > 0 || !hub.ready() || hub.blockedExchangers() != 0) return false;
                // Opening one block returns every panel to its loose state.
                put(WINDOW, Blocks.AIR.defaultBlockState());
                next();
            }
            case 12 -> {
                if (age < 20) return false;
                check(hub.roomFault() == Fault.BREACH && !formed(WALL) && !formed(CORNER) && !formed(HALL), "breach separates the walls");
                put(WINDOW.above(), ModBlocks.CRYO_GLASS.get().defaultBlockState());
                put(WINDOW, ModBlocks.CRYO_GLASS.get().defaultBlockState());
                check(level.getBlockState(WINDOW).getValue(PipeBlock.UP) && level.getBlockState(WINDOW.above()).getValue(PipeBlock.DOWN), "glass joins");
                check(!level.getBlockState(WINDOW).getValue(PipeBlock.EAST), "the frame stays beside a wall");
                check(hub.command(user, Facility.Action.START) || hub.enabled(), "restart with a window " + hub.statusDetail().getString());
                next();
            }
            case 13 -> {
                if (age < 40 || !formed(WALL) || hub.heat() != 0 || !hub.ready() || hub.blockedExchangers() != 0) return false;
                check(hub.submerged() && hub.bathLevel() == hub.liquid(), "chamber flooded " + hub.bathLevel());
                bare = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                bare.setNoAi(true);
                bare.setPersistenceRequired();
                bare.setPos(new BlockPos(5, FLOOR, 5).getBottomCenter());
                level.addFreshEntity(bare);
                suited = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
                suited.setNoAi(true);
                suited.setPersistenceRequired();
                suited.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
                suited.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
                suited.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
                suited.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
                suited.setPos(new BlockPos(6, FLOOR, 5).getBottomCenter());
                level.addFreshEntity(suited);
                dry = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
                dry.setNoAi(true);
                dry.setPos(new BlockPos(1, FLOOR, 4).getBottomCenter());
                level.addFreshEntity(dry);
                next();
            }
            case 14 -> {
                if (age < 65) return false;
                check(bare.getTicksFrozen() > 0 && bare.hasEffect(MobEffects.SLOWNESS) && bare.getHealth() < bare.getMaxHealth(),
                        "unsuited freezes " + bare.getTicksFrozen() + " hp " + bare.getHealth());
                check(suited.getTicksFrozen() == 0 && suited.getHealth() == suited.getMaxHealth(),
                        "quantum suit protects " + suited.getTicksFrozen() + " hp " + suited.getHealth());
                check(dry.getTicksFrozen() == 0 && dry.getHealth() == dry.getMaxHealth(),
                        "airlock stays dry " + dry.getTicksFrozen() + " hp " + dry.getHealth());
                bare.discard();
                suited.discard();
                dry.discard();
                usedBeforeStop = hub.used();
                check(hub.command(user, Facility.Action.STOP), "stop chamber");
                check(!hub.submerged() && hub.bathLevel() == 0 && hub.liquid() > 900,
                        "bath retracts without losing N2 " + hub.bathLevel() + " / " + hub.liquid());
                check(hub.command(user, Facility.Action.START), "restart chamber");
                next();
            }
            default -> {
                if (!hub.ready() || !hub.submerged() || hub.bathLevel() != hub.liquid() || hub.heat() != 0) return false;
                check(hub.used() == usedBeforeStop, "no second nitrogen cylinder on restart " + usedBeforeStop + " -> " + hub.used());
                return true;
            }
        }
        return false;
    }
}
