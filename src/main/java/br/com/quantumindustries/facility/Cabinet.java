package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.Commission;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** The existing computer remains the only authority over its inventory, reservations and queue. */
public final class Cabinet extends Facility {
    private static final int VACUUM = 8, COLD = 20, READY = 26;
    public static final int MAX_MEMORY_RACKS = 30;
    private int preparation, lanes, busy, dispatches;
    private int memoryRacks;
    /** Every new chamber. Saves from before it keep the margin they were built with. */
    private static final int ROOMY = 3, COMPACT = 2, LEGACY = 1;
    /** Racks in the biggest layout of each margin, counted once. */
    private static final int[] LARGEST_RACKS = new int[ROOMY + 1];
    private long memoryRacksSample = Long.MIN_VALUE;
    private boolean helium3, helium4, wireless, quantum;
    /** Blocks between the computer and the walls of the smallest size. The roof follows the same number. */
    private int margin = ROOMY;
    /** Pieces of the refrigerator already hung, in the order of {@link CabinetPart}. */
    private int stage;
    private boolean superconducting;
    /** Drawn level of the bath. Only the client moves it. */
    private float shownBath = -1;
    private double shownAt;
    private final java.util.EnumMap<CabinetModule, ItemStack> modules = new java.util.EnumMap<>(CabinetModule.class);

    private UUID orbit;
    private long renewAt, wakeUntil;
    private int orbitalLanes = -1;

    public int orbitalLanes() { return orbitalLanes; }

    void connectOrbit(ServerPlayer user, ItemStack plan) {
        if (!(level instanceof ServerLevel server) || !bind(user)) return;
        var key = OrbitalPlanItem.key(plan);
        if (user.isShiftKeyDown()) {
            orbit = null;
        } else if (OrbitalPlanItem.valid(server, plan) && OrbitalLinks.get(server).matches(key, owner)) {
            orbit = key;
        } else {
            user.sendOverlayMessage(tr("cabinet.orbit_invalid"));
            return;
        }
        renewAt = wakeUntil = 0;
        orbitalLanes = orbit == null ? -1 : 0;
        changed();
        user.sendOverlayMessage(tr(orbit == null ? "cabinet.orbit_removed" : "cabinet.orbit_linked"));
    }

    private void monitorOrbit(ServerLevel server, boolean demand) {
        if (orbit == null) return;
        long now = server.getGameTime();
        boolean renew = demand && now >= renewAt;
        if (renew) {
            if (renewAt == 0 || now >= renewAt + 40) wakeUntil = now + 40;
            renewAt = now + 20;
        }
        var links = OrbitalLinks.get(server);
        if (!links.matches(orbit, owner)) {
            orbit = null;
            orbitalLanes = -1;
            renewAt = wakeUntil = 0;
            changed();
            return;
        }
        var brain = links.resolve(server, orbit, owner, renew);
        int supply = brain == null ? (now < wakeUntil ? 0 : -2) : brain.remoteCapacity();
        if (supply > 0 || brain != null && !brain.enabled()) wakeUntil = 0;
        if (supply != orbitalLanes) {
            orbitalLanes = supply;
            changed();
        }
    }

    /** Optionally wakes the linked Matrioshka and reports whether it can carry a terminal between dimensions. */
    boolean relays(boolean wake) {
        if (orbit == null || !(level instanceof ServerLevel server)) return false;
        if (wake) monitorOrbit(server, true);
        var brain = OrbitalLinks.get(server).resolve(server, orbit, owner, false);
        return brain != null && brain.relays();
    }

    public boolean wakingOrbit(QuantumComputer cpu) {
        if (orbit == null || !permits(cpu) || !(level instanceof ServerLevel server)) return false;
        monitorOrbit(server, true);
        return orbitalLanes <= 0 && server.getGameTime() < wakeUntil;
    }

    /** Returns the nitrogen paid for this extra job, or zero if the desk could not submit it. */
    public int dispatchRemote(QuantumComputer cpu, BooleanSupplier submit) {
        if (orbit == null || !permits(cpu) || !(level instanceof ServerLevel server)) return 0;
        var brain = OrbitalLinks.get(server).resolve(server, orbit, owner, false);
        return brain != null && brain.dispatchRemote(submit) ? brain.nitrogen() : 0;
    }

    public boolean wireless() { return wireless; }
    public boolean overclockReady(QuantumComputer cpu) {
        return !module(CabinetModule.OVERCLOCK).isEmpty() && permits(cpu);
    }
    public boolean autarchyReady(QuantumComputer cpu) {
        return !module(CabinetModule.AUTARCHY).isEmpty() && permits(cpu);
    }
    public boolean factoryReady(QuantumComputer cpu) {
        return !module(CabinetModule.FACTORY).isEmpty() && permits(cpu);
    }
    public boolean writeModule(QuantumComputer cpu, CabinetModule slot, java.util.function.UnaryOperator<ItemStack> update) {
        if (cpu == null || !cpu.linkedTo(worldPosition) || !cpu.canLink(this) || !permits(cpu)) return false;
        var current = modules.getOrDefault(slot, ItemStack.EMPTY);
        if (current.isEmpty()) return false;
        var next = update.apply(current.copy());
        if (next.isEmpty() || !next.is(slot.item())) return false;
        modules.put(slot, next.copyWithCount(1));
        changed();
        return true;
    }

    public ItemStack module(CabinetModule slot) { return modules.getOrDefault(slot, ItemStack.EMPTY).copy(); }

    /** The terminal checks the player and the running work before it moves a cartridge. */
    public void swapModule(CabinetModule slot, ItemStack stack) {
        if (stack.isEmpty()) modules.remove(slot);
        else if (stack.is(slot.item())) modules.put(slot, stack.copyWithCount(1));
        else return;
        changed();
    }

    public void installModule(ServerPlayer player, ItemStack held) {
        if (!bind(player)) return;
        for (var slot : CabinetModule.values()) {
            if (!held.is(slot.item()) || !module(slot).isEmpty()) continue;
            modules.put(slot, held.copyWithCount(1));
            if (!player.isCreative()) held.shrink(1);
            changed();
            player.sendOverlayMessage(tr("cabinet.module_installed"));
            return;
        }
    }

    public boolean removeModule(ServerPlayer player, net.minecraft.world.phys.BlockHitResult hit) {
        if (!bind(player)) return false;
        if (!player.getMainHandItem().isEmpty() || hit.getDirection() != UP) return false;
        CabinetModule installed = null;
        for (var slot : CabinetModule.values()) if (!module(slot).isEmpty()) { installed = slot; break; }
        if (installed == null) return false;
        var cpu = computer();
        if (cpu != null && cpu.inFlight() != 0) {
            player.sendOverlayMessage(tr("cabinet.radio_busy"));
            return true;
        }
        var stack = modules.remove(installed);
        player.getInventory().placeItemBackInInventory(stack);
        changed();
        player.sendOverlayMessage(tr("cabinet.module_removed"));
        return true;
    }

    public OrbitalPowerSnapshot orbitalPower() {
        return level instanceof ServerLevel server ? OrbitalPowerSnapshot.read(server, orbit, owner, false)
                : OrbitalPowerSnapshot.OFFLINE;
    }

    void installRadio(ServerPlayer player, ItemStack module) {
        if (!bind(player) || wireless || !module.is(ModItems.WIRELESS_MODULE.get())) return;
        if (!player.isCreative()) module.shrink(1);
        wireless = true;
        changed();
        player.sendOverlayMessage(tr("cabinet.online"));
    }

    boolean removeRadio(ServerPlayer player) {
        if (!wireless || !bind(player)) return false;
        var cpu = computer();
        if (cpu != null && cpu.inFlight() != 0) {
            player.sendOverlayMessage(tr("cabinet.radio_busy"));
            return true;
        }
        wireless = false;
        changed();
        if (!player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.WIRELESS_MODULE.get()));
        player.sendOverlayMessage(tr("cabinet.offline"));
        return true;
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && wireless) {
            wireless = false;
            net.minecraft.world.level.block.Block.popResource(server, pos, new ItemStack(ModItems.WIRELESS_MODULE.get()));
        }
        if (level instanceof ServerLevel server) for (var stack : modules.values())
            if (!stack.isEmpty()) net.minecraft.world.level.block.Block.popResource(server, pos, stack.copy());
        modules.clear();
        if (level instanceof ServerLevel server) for (int i = 0; i < stage; i++)
            net.minecraft.world.level.block.Block.popResource(server, pos, piece(i));
        stage = 0;
    }

    // Keep previously installed cores at their saved coordinates.
    public int radius() { return tier + margin; }
    public boolean legacySize() { return margin == LEGACY; }
    /** The roomy chamber has a clear pane in front and a closed back wall. */
    public boolean roomy() { return margin == ROOMY; }

    public int stage() { return stage; }
    public boolean assembled() { return stage >= CabinetPart.COUNT; }
    public boolean superconducting() { return superconducting; }
    public CabinetPart nextPart() { return assembled() ? null : CabinetPart.values()[stage]; }
    /** The oldest chambers keep their solid layout, with no room for a person. */
    public boolean enterable() { return !legacySize() && complete(); }
    public boolean flooded() { return primed; }
    boolean evacuated() { return enabled && !primed && preparation > 0; }
    /** The hatch is on the right of whoever faces the glass. */
    net.minecraft.core.Direction side() { return front().getCounterClockWise(); }
    private BlockPos at(int x, int y, int z) {
        return worldPosition.relative(side(), x).above(y).relative(front().getOpposite(), z);
    }
    public net.minecraft.world.phys.AABB interior() {
        int r = radius();
        return net.minecraft.world.phys.AABB.encapsulatingFullBlocks(at(1 - r, 1, 1), at(r - 1, r + 1, 2 * r - 1));
    }
    boolean holds(net.minecraft.world.entity.Entity actor) { return interior().contains(actor.position().add(0, .1, 0)); }
    boolean hatch(BlockPos pos) {
        int r = radius();
        for (int y = 1; y <= 3; y++) for (int z = r - 1; z <= r + 1; z++) if (at(r, y, z).equals(pos)) return true;
        return false;
    }
    boolean admits(ServerPlayer user) {
        return user.mayBuild() && user.level().mayInteract(user, worldPosition) && (owner == null || ownedBy(user.getUUID()));
    }
    java.util.List<BlockPos> landings(boolean outside) {
        int r = radius();
        var spots = new java.util.ArrayList<BlockPos>();
        if (!outside) {
            for (int z : new int[]{r, r - 1, r + 1}) spots.add(at(r - 1, 1, z));
            return spots;
        }
        for (int x = r + 1; x <= r + 2; x++) for (int y : new int[]{0, 1, -1, 2}) for (int z : new int[]{r, r - 1, r + 1, r - 2, r + 2})
            spots.add(at(x, y, z));
        return spots;
    }

    private boolean reach(ServerPlayer user) {
        if (level instanceof ServerLevel server && !complete()) refresh(server);
        if (admits(user) && enterable() && holds(user)) return true;
        user.sendOverlayMessage(tr("cabinet.enter_first"));
        return false;
    }

    /** Hangs the next piece. The better coil may also replace the copper one with the computer running. */
    public boolean fit(ServerPlayer user, ItemStack held) {
        var part = CabinetPart.of(held);
        if (part == null || !reach(user)) return false;
        boolean better = held.is(ModItems.SUPERCONDUCTING_COIL.get());
        boolean swap = better && !superconducting && stage > CabinetPart.COIL.ordinal();
        if (!swap && part != nextPart()) {
            user.sendOverlayMessage(assembled() ? tr("cabinet.part_present") : tr("cabinet.next_part", nextPart().title()));
            return false;
        }
        if (!user.hasInfiniteMaterials()) held.shrink(1);
        if (swap && !user.hasInfiniteMaterials())
            user.getInventory().placeItemBackInInventory(new ItemStack(ModItems.CRYOSTAT_COIL.get()));
        if (better) superconducting = true;
        if (!swap) stage++;
        changed();
        clink(1);
        user.sendOverlayMessage(swap ? tr("cabinet.coil_swapped") : assembled() ? tr("cabinet.assembled")
                : tr("cabinet.next_part", nextPart().title()));
        return true;
    }

    public boolean dismantle(ServerPlayer user) {
        if (stage == 0 || !reach(user)) return false;
        if (enabled || primed) {
            user.sendOverlayMessage(tr(enabled ? "cabinet.power_off_first" : "cabinet.drain_first"));
            return false;
        }
        var stack = piece(stage - 1);
        if (stage - 1 == CabinetPart.COIL.ordinal()) superconducting = false;
        stage--;
        if (!user.hasInfiniteMaterials()) user.getInventory().placeItemBackInInventory(stack);
        changed();
        clink(.7f);
        user.sendOverlayMessage(tr("cabinet.next_part", nextPart().title()));
        return true;
    }

    private ItemStack piece(int index) {
        var part = CabinetPart.values()[index];
        return new ItemStack(part == CabinetPart.COIL && superconducting ? ModItems.SUPERCONDUCTING_COIL.get() : part.item());
    }

    private void clink(float pitch) {
        if (level != null) level.playSound(null, computerPos(), net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_PLACE,
                net.minecraft.sounds.SoundSource.BLOCKS, .8f, pitch);
    }

    /** Empties a stopped chamber. The nitrogen returns to the tank when an empty cylinder is there to take it. */
    public boolean drain(ServerPlayer user) {
        if (!admits(user)) return false;
        if (enabled || !primed) {
            user.sendOverlayMessage(tr(enabled ? "cabinet.power_off_first" : "cabinet.dry"));
            return false;
        }
        if (survey == null && level instanceof ServerLevel server) refresh(server);
        var tank = port(CRYOGENIC_INLET);
        boolean saved = tank != null && tank.reclaim();
        primed = false;
        preparation = 0;
        heat = 0;
        changed();
        if (level != null) level.playSound(null, computerPos(), net.minecraft.sounds.SoundEvents.BUCKET_FILL,
                net.minecraft.sounds.SoundSource.BLOCKS, 1, .6f);
        user.sendOverlayMessage(tr(saved ? "cabinet.drained" : "cabinet.vented"));
        return true;
    }

    /** Eases the drawn level, so filling and draining are seen from outside. */
    public float shownBath(double time) {
        float target = liquid() / (float) ServiceHatch.CYLINDER;
        double passed = time - shownAt;
        shownAt = time;
        if (shownBath < 0 || passed < 0 || passed > 100) shownBath = target;
        float step = (float) passed / 90;
        return shownBath = shownBath < target ? Math.min(target, shownBath + step) : Math.max(target, shownBath - step);
    }

    public boolean dilution() { return helium3 && helium4; }

    void fillHelium(ServerPlayer user, ItemStack held) {
        if (!bind(user)) return;
        if (enabled) {
            user.sendOverlayMessage(tr("cabinet.stop_first"));
            return;
        }
        boolean light = held.is(ModItems.HELIUM3_CYLINDER.get());
        if (!light && !held.is(ModItems.HELIUM4_CYLINDER.get())) return;
        if (light ? helium3 : helium4) {
            user.sendOverlayMessage(tr("cabinet.already"));
            return;
        }
        if (!user.isCreative()) {
            held.shrink(1);
            user.getInventory().placeItemBackInInventory(new ItemStack(ModItems.EMPTY_CYLINDER.get()));
        }
        if (light) helium3 = true;
        else helium4 = true;
        changed();
        user.sendOverlayMessage(circuit());
    }

    public Component circuit() {
        if (!dilution()) return tr(helium3 ? "cabinet.need4" : helium4 ? "cabinet.need3" : "cabinet.basic");
        if (preparation < VACUUM || !primed) return tr("cabinet.sealed");
        if (preparation < VACUUM + 4) return tr("cabinet.pulse", 50);
        if (preparation < VACUUM + 8) return tr("cabinet.pulse", 4);
        return tr(preparation < COLD ? "cabinet.mixing" : "cabinet.base");
    }

    @Override protected void sample() {
        var battery = port(FE_INLET);
        var tank = port(CRYOGENIC_INLET);
        var desk = computer();
        int reserve = (battery == null ? 0 : battery.energy()) + (desk == null ? 0 : desk.energy());
        setReadings(reserve, tank == null ? 0 : tank.coolant(), tank == null ? 0 : tank.product().getCount());
    }

    public int vacuum() { return Math.min(100, 100 * preparation / VACUUM); }
    public int refrigeration() { return Math.clamp((preparation - VACUUM) * 100 / (COLD - VACUUM), 0, 100); }
    public int stability() { return Math.clamp((preparation - COLD) * 100 / (READY - COLD), 0, 100); }
    public boolean ready() { return enabled && complete() && preparation == READY && primed && !tripped; }
    public boolean preparing() { return enabled && complete() && preparation < READY; }
    @Override public int duration() { return preparing() ? READY : 100; }
    private boolean attached, tripped, primed;
    public int liquid() { return primed ? Math.max(0, ServiceHatch.CYLINDER - heat) : 0; }
    public BlockPos outlet() {
        return worldPosition.above().relative(front().getOpposite(), 2 * radius());
    }
    private long permitUntil = -1;

    Cabinet(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int tiers() { return 3; }
    @Override protected boolean keepsLoaded() { return true; }
    @Override public int settings() { return 3; }
    public int limit() { return tier + 2; }
    public int lanes() { return lanes; }
    public int dispatchLanes(boolean accelerated) {
        if (mode == 1) return 1;
        if (!accelerated) return mode == 2 ? limit() : Math.min(limit(), cooling / (tier + 2));
        if (mode == 2) return QuantumComputer.LOCAL_GROUPS;
        // Automatic mode sustains full groups after cooling the ME boosts.
        var cpu = computer();
        int spare = cooling - (cpu == null ? 0 : cpu.auxiliaryHeat());
        int groupLoad = Commission.groupLoad(cpu != null && cpu.overclockReady()
                ? Commission.OVERCLOCK_WIDTH : Commission.WIDTH);
        return Math.clamp(spare / groupLoad, cooling > 0 ? 1 : 0, QuantumComputer.LOCAL_GROUPS);
    }
    public int busy() { return busy; }
    public int fee() { return 32 - 6 * tier + (mode == 2 ? 4 : 0); }
    public int maximum() { return quantum ? QuantumComputer.LOCAL_GROUPS : limit(); }
    public int demand() {
        var cpu = computer();
        int groupLoad = quantum ? Commission.groupLoad(cpu != null && cpu.overclockReady()
                ? Commission.OVERCLOCK_WIDTH : Commission.WIDTH) : tier + 2;
        return groupLoad * (mode == 1 ? 1 : maximum());
    }
    public int memoryRackCount() { return memoryRacks; }
    public BlockPos computerPos() { return worldPosition.above().relative(front().getOpposite(), radius()); }
    public QuantumComputer computer() {
        var p = computerPos();
        return level != null && level.hasChunkAt(p) && level.getBlockEntity(p) instanceof QuantumComputer desk ? desk : null;
    }
    @Override protected Blueprint layout() {
        int r = radius(), top = r + margin;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, top + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(0, 1, r, ModBlocks.QUANTUM_COMPUTER.get(), SOUTH);
        b.add(0, 1, 2 * r, ModBlocks.DATA_SOCKET.get(), NORTH);
        for (int z = r + 1; z < 2 * r; z++) b.add(0, 1, z, ModBlocks.DATA_BUS.get());
        b.add(-r, 0, r, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(0, top, 2 * r, ModBlocks.COOLING_FIN.get());
        for (int x : new int[]{-r, r}) {
            for (int j = 1; j <= r; j++) {
                if (j == 1 || !roomy()) b.add(x, j, r, ModBlocks.MEMORY_RACK.get(), x < 0 ? WEST : EAST);
                for (int z : new int[]{0, 2 * r}) b.add(x, j, z, frame);
            }
            for (int z = 1; z < 2 * r; z++) {
                // A roomier chamber holds as many fins and racks as the compact one of the same tier.
                if (!roomy() || z > 1 && z < 2 * r - 1) b.extra(x, top, z, ModBlocks.COOLING_FIN.get());
                if (z != r) b.add(x, 1, z, ModBlocks.MEMORY_RACK.get(), x < 0 ? WEST : EAST);
            }
        }
        for (int x = -r; x <= r; x++) for (int z = 0; z <= 2 * r; z++) {
            boolean wall = Math.abs(x) == r || z == 0 || z == 2 * r;
            if (b.free(x, 0, z)) b.add(x, 0, z, frame);
            if (b.free(x, top, z)) b.add(x, top, z, frame);
            for (int y = 1; y < top; y++) {
                if (!b.free(x, y, z)) continue;
                if (Math.abs(x) == r && y > 1) b.add(x, y, z, frame);
                else if (z == 2 * r && Math.abs(x) == r - 1 && x != 0 && (!roomy() || y <= 2 * r - 4))
                    b.add(x, y, z, ModBlocks.MEMORY_RACK.get(), NORTH);
                else if (wall) b.add(x, y, z, !roomy() ? net.minecraft.world.level.block.Blocks.GLASS
                        : z == 0 ? ModBlocks.CHAMBER_GLASS.get() : frame);
                else b.air(x, y, z);
            }
        }
        return b.build();
    }
    @Override public boolean locked() { return enabled || attached; }
    @Override public boolean hasAccess() { return true; }
    @Override public boolean hasClear() { return attached && !enabled; }
    @Override protected boolean access(ServerPlayer user) {
        var desk = computer();
        if (desk == null || !desk.bind(user) || !desk.workAllowed()) {
            user.sendOverlayMessage(statusDetail());
            return false;
        }
        user.openMenu(new SimpleMenuProvider((id, inv, player) -> new ComputerMenu(id, inv, desk.getBlockPos()),
                desk.statusTitle()), desk.getBlockPos());
        return true;
    }
    @Override protected boolean allowed(ServerPlayer user, Action action) {
        if (action != Action.START) return true;
        if (!assembled()) {
            if (!user.hasInfiniteMaterials()) {
                user.sendOverlayMessage(tr("cabinet.next_part", nextPart().title()));
                return false;
            }
            stage = CabinetPart.COUNT;
            changed();
        }
        var desk = computer();
        if (desk == null || !desk.bind(user)) return false;
        return desk.canLink(this);
    }
    @Override protected boolean eligible(ServerLevel server) {
        var desk = computer();
        if (desk == null || !desk.link(this)) return false;
        attached = true;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear() || !user.level().hasChunkAt(computerPos())) return false;
        var desk = computer();
        if (desk != null && desk.linkedTo(worldPosition) && !desk.unlink(user, this)) return false;
        attached = false;
        return true;
    }
    public boolean permits(QuantumComputer desk) {
        return ready() && !isRemoved() && attached && desk.energy() > 0
                && level instanceof ServerLevel server && server.getGameTime() <= permitUntil
                && desk.getBlockPos().equals(computerPos()) && desk.linkedTo(worldPosition);
    }
    @Override protected void stopped() {
        if (!enabled || !complete() || condition == Condition.LOST || condition == Condition.OWNER) {
            if (preparation != 0) changed();
            preparation = 0;
            progress = 0;
        } else if (condition == Condition.POWER || condition == Condition.TEMP) {
            preparation = Math.min(preparation, VACUUM);
            progress = preparation;
        }
        if (condition != Condition.IDLE && condition != Condition.NO_NETWORK) permitUntil = -1;
    }
    private void transferPower() {
        var battery = port(FE_INLET);
        var cpu = computer();
        if (battery == null || battery.isRemoved() || cpu == null || !cpu.canLink(this) || !cpu.linkedTo(worldPosition)) return;
        int accepted = cpu.receiveEnergy(Math.min(cpu.receiveRate(), battery.energy()));
        if (accepted > 0) battery.draw(accepted);
    }
    @Override public void tick() {
        if (level instanceof ServerLevel && enabled && attached && complete()) transferPower();
        super.tick();
        if (level instanceof ServerLevel server && enterable()) ImmersionChamber.tick(server, this);
        if (level instanceof ServerLevel server && server.getGameTime() != memoryRacksSample
                && (memoryRacksSample == Long.MIN_VALUE || server.getGameTime() % 20 == 0)) {
            memoryRacksSample = server.getGameTime();
            int next = 0;
            if (attached) {
                int actual = intactMemoryRacks(server);
                int largestRacks = LARGEST_RACKS[margin];
                if (largestRacks == 0) {
                    var largest = new Cabinet(worldPosition, getBlockState());
                    largest.tier = tiers() - 1;
                    largest.margin = margin;
                    LARGEST_RACKS[margin] = largestRacks = (int) largest.plan().cells().stream()
                            .filter(cell -> cell.block() == ModBlocks.MEMORY_RACK.get()).count();
                }
                if (largestRacks > 0) next = Math.min(largestRacks, actual) * MAX_MEMORY_RACKS / largestRacks;
            }
            if (memoryRacks != next) {
                memoryRacks = next;
                changed();
            }
        }
    }
    private int intactMemoryRacks(ServerLevel server) {
        return (int) plan().cells().stream().filter(cell -> cell.block() == ModBlocks.MEMORY_RACK.get()
                && cell.test(server) == Blueprint.Fault.OK).count();
    }
    @Override protected Condition operate(ServerLevel server) {
        permitUntil = -1;
        var cpu = computer();
        if (!attached || cpu == null || !cpu.linkedTo(worldPosition)) return Condition.LOST;
        if (!cpu.canLink(this)) return Condition.OWNER;
        cooling = 4 * fins() + (dilution() ? 4 : 0) + (superconducting ? 4 : 0);
        quantum = cpu.accelerated();
        lanes = dispatchLanes(quantum);
        busy = cpu.inFlight();
        progress = cpu.progress();
        cycles = cpu.delivered();
        dispatches = cpu.operations();
        load = cpu.localHeat(tier + 2) + cpu.auxiliaryHeat() + cpu.diskHeat();
        if (cpu.energy() == 0) return Condition.POWER;
        if (preparation >= VACUUM && !primed) {
            int fill = ServiceHatch.CYLINDER - cpu.industrial().legacyCoolant();
            var blocked = payment(0, fill);
            if (blocked != null) return blocked;
            pay(0, fill);
            cpu.industrial().clearLegacyCoolant(cpu);
            primed = true;
            changed();
        }
        if (tripped && heat > 300) return Condition.TEMP;
        tripped = false;
        if (heat >= 850) {
            tripped = true;
            changed();
            return Condition.TEMP;
        }
        if (preparation < READY) {
            int draw = preparation < VACUUM ? 16 : preparation < COLD ? 32 : 12;
            if (!cpu.prepare(this, draw)) return Condition.POWER;
            cost += draw;
            preparation++;
            progress = preparation;
            changed();
            if (preparation < VACUUM) return Condition.EVACUATING;
            if (preparation < COLD) return Condition.CHILLING;
            if (preparation < READY) return Condition.STABILIZING;
            progress = cpu.progress();
        }
        // In the sealed bath, heat tracks the fraction in the vapor phase.
        // Fins condense it again. The cylinder is charged only when priming the chamber.
        if (load > 0) {
            if (!cpu.monitoringFee(this)) return Condition.POWER;
            cost++;
            heat = Math.clamp(heat + 5 * (load - cooling), 0, ServiceHatch.CYLINDER);
            changed();
        }
        permitUntil = server.getGameTime() + 5;
        monitorOrbit(server, false);
        if (load == 0) return cpu.queued() > 0 && cpu.cables() == 0 ? Condition.NO_NETWORK : Condition.IDLE;
        return Condition.RUNNING;
    }
    @Override public Component statusDetail() {
        return enterable() && !assembled() ? tr("cabinet.next_part", nextPart().title()) : super.statusDetail();
    }
    @Override public Component line(int index) {
        if (preparing()) return switch (index) {
            case 0 -> tr("cabinet.vacuum", vacuum());
            case 1 -> tr("cabinet.chill", refrigeration());
            case 2 -> tr("cabinet.stable", stability());
            case 3 -> tr("cabinet.bath", liquid());
            default -> tr("cabinet.prepare_help");
        };
        return switch (index) {
            case 0 -> orbitalLanes == -1 ? tr("cabinet.lanes", busy, lanes, maximum())
                    : tr("cabinet.parallel", busy, lanes, Math.max(0, orbitalLanes));
            case 1 -> tr("cabinet.cooling", cooling, demand(), fins());
            case 2 -> tr("cabinet.charge", fee(), liquid());
            case 3 -> orbitalLanes == -1 ? tr("cabinet.output", cycles, dispatches)
                    : tr(orbitalLanes == -2 ? "cabinet.sleep" : orbitalLanes == 0 ? "cabinet.orbit_offline" : "cabinet.orbit", orbitalLanes);
            default -> enterable() && !assembled() ? tr("cabinet.next_part", nextPart().title()) : tr(!primed ? "cabinet.help" : dilution() ? "cabinet.loop" : "cabinet.upgrade");
        };
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove("orbital_link");
        for (var slot : CabinetModule.values()) tag.remove("cartridge_" + slot.name().toLowerCase(java.util.Locale.ROOT));
        tag.putInt("orbital_display", orbitalLanes);
        return tag;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("assembly", stage);
        out.putBoolean("superconducting", superconducting);
        out.putBoolean("legacy_size", legacySize());
        out.putInt("margin", margin);
        out.putBoolean("attached", attached);
        out.putBoolean("bath_primed", primed);
        out.putBoolean("helium3", helium3);
        out.putBoolean("helium4", helium4);
        out.putBoolean("wireless", wireless);
        for (var entry : modules.entrySet()) out.store("cartridge_" + entry.getKey().name().toLowerCase(java.util.Locale.ROOT), ItemStack.CODEC, entry.getValue());
        if (orbit != null) out.store("orbital_link", UUIDUtil.CODEC, orbit);
        out.putInt("preparation", preparation);
        out.putBoolean("tripped", tripped);
        out.putBoolean("quantum", quantum);
        out.putInt("lanes", lanes);
        out.putInt("busy", busy);
        out.putInt("dispatches", dispatches);
        out.putInt("memory_racks", memoryRacks);
    }
    @Override protected void loadAdditional(ValueInput in) {
        int saved = in.getBooleanOr("legacy_size", in.getBooleanOr("attached", false)) ? LEGACY
                : Math.clamp(in.getIntOr("margin", COMPACT), COMPACT, ROOMY);
        if (saved != margin) invalidatePlan();
        margin = saved;
        super.loadAdditional(in);
        // Computers from before the hand assembly were delivered whole.
        stage = Math.clamp(in.getIntOr("assembly", CabinetPart.COUNT), 0, CabinetPart.COUNT);
        superconducting = in.getBooleanOr("superconducting", false);
        attached = in.getBooleanOr("attached", false);
        primed = in.getBooleanOr("bath_primed", false);
        helium3 = in.getBooleanOr("helium3", false);
        helium4 = in.getBooleanOr("helium4", false);
        wireless = in.getBooleanOr("wireless", false);
        modules.clear();
        for (var slot : CabinetModule.values()) {
            var stack = in.read("cartridge_" + slot.name().toLowerCase(java.util.Locale.ROOT), ItemStack.CODEC).orElse(ItemStack.EMPTY);
            if (stack.is(slot.item())) modules.put(slot, stack.copyWithCount(1));
        }
        orbit = in.read("orbital_link", UUIDUtil.CODEC).orElse(null);
        orbitalLanes = in.getIntOr("orbital_display", orbit == null ? -1 : -2);
        renewAt = wakeUntil = 0;
        preparation = Math.clamp(in.getIntOr("preparation", 0),0,primed ? READY : VACUUM);
        tripped = in.getBooleanOr("tripped", false);
        quantum = in.getBooleanOr("quantum", false);
        lanes = in.getIntOr("lanes", 0);
        busy = in.getIntOr("busy", 0);
        dispatches = in.getIntOr("dispatches", 0);
        memoryRacks = Math.clamp(in.getIntOr("memory_racks", 0), 0, MAX_MEMORY_RACKS);
        memoryRacksSample = Long.MIN_VALUE;
        permitUntil = -1;
    }
}
