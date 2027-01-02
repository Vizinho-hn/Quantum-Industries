package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.Commission;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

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

    private static final int SCAN_PERIOD = 40, IDLE_PERIOD = 200, MAX_SCALED_LANES = QuantumComputer.LOCAL_GROUPS;
    /** An open door costs about 180 units in its 90 ticks. A vestibule cycle pays one pulse of 14, near 8%. */
    private static final int DOOR_LEAK = 10, AIRLOCK_PULSE = 14, VAPOR = 1;
    /** Interior of the 9 x 9 x 7 plan. Larger rooms take proportionally longer to evacuate and chill. */
    private static final int PLANNED_VOLUME = 7 * 7 * 5;
    private CryoRoomScanner.Room room;
    private CryoRoomScanner.Fault roomFault = CryoRoomScanner.Fault.NONE;
    private BlockPos roomWhere = BlockPos.ZERO, coreOffset = BlockPos.ZERO, roomMin = BlockPos.ZERO, roomMax = BlockPos.ZERO;
    private boolean customRoom, dedicated, venting;
    private int racks, volume, headroom, reach, ambient, exchanged, exchangers, blocked, pace;
    private long nextScan, doorMask;
    private final java.util.Set<BlockPos> pulsed = new java.util.HashSet<>();
    private final java.util.Set<BlockPos> spinning = new java.util.HashSet<>();
    private final java.util.Set<UUID> shielded = new java.util.HashSet<>();
    private int cryoPulse;
    private final java.util.Set<BlockPos> plated = new java.util.HashSet<>();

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

    public boolean customRoom() { return customRoom; }
    public CryoRoomScanner.Fault roomFault() { return roomFault; }
    public BlockPos coreOffset() { return coreOffset; }
    public BlockPos roomMin() { return roomMin; }
    public BlockPos roomMax() { return roomMax; }
    /** Free blocks between the computer and the ceiling, and from the computer to the nearest wall. */
    public int headroom() { return headroom; }
    public int reach() { return reach; }
    public int volume() { return volume; }
    public int racks() { return racks; }
    public int ambientGain() { return ambient; }
    public int blockedExchangers() { return blocked; }
    public boolean venting() { return venting; }
    private boolean roomMatters() { return customRoom || dedicated; }

    @Override protected void rescan() { nextScan = 0; }

    /** The exact plan always wins. Otherwise a sealed room of any shape takes its place. */
    @Override protected Blueprint.Survey inspect(ServerLevel server) {
        long now = server.getGameTime();
        if (customRoom && room != null && now < nextScan) {
            if (CryoRoomScanner.verify(server, room, owner).sealed() && doorMask == doors(server, room)) return accept(server);
            nextScan = now;
        }
        boolean full = now >= nextScan;
        if (roomy()) {
            if (full) survey(server, now);
            if (room != null) return accept(server);
            return plan().scan(server, owner);
        }
        Blueprint.Survey report = null;
        if (!roomMatters() || full) {
            report = plan().scan(server, owner);
            if (report.ready()) {
                if (roomMatters()) leaveRoom();
                return report;
            }
        }
        if (full) survey(server, now);
        if (room != null) return accept(server);
        if (roomMatters()) return Blueprint.Survey.unsealed();
        return report == null ? plan().scan(server, owner) : report;
    }

    private void leaveRoom() {
        fans(false);
        plates(false);
        shielded.clear();
        customRoom = dedicated = venting = false;
        room = null;
        roomFault = CryoRoomScanner.Fault.NONE;
        racks = volume = ambient = exchanged = exchangers = blocked = 0;
        changed();
    }

    private void survey(ServerLevel server, long now) {
        var result = CryoRoomScanner.scan(server, worldPosition, front(), owner);
        var where = result.where() == null ? BlockPos.ZERO : result.where();
        if (roomFault != result.fault() || !roomWhere.equals(where)) changed();
        roomFault = result.fault();
        roomWhere = where;
        room = result.room();
        dedicated = result.dedicated();
        nextScan = now + (room != null || dedicated ? SCAN_PERIOD : IDLE_PERIOD);
        // A neighbour chunk that is still loading has not opened the wall.
        if (room != null || roomFault != CryoRoomScanner.Fault.UNLOADED) plates(room != null);
        if (room == null) {
            venting = false;
            // Without a link or a dedicated block, guide the player with the ready-made plan again.
            if (!attached && !dedicated) customRoom = false;
            return;
        }
        doorMask = doors(server, room);
        int up = 0, side = Integer.MAX_VALUE;
        while (up < CryoRoomScanner.MAX_INTERIOR && !CryoRoomScanner.shell(server.getBlockState(room.core().above(up + 1)))) up++;
        for (var way : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int span = 0;
            while (span < side && !CryoRoomScanner.shell(server.getBlockState(room.core().above(Math.min(up, 1)).relative(way, span + 1)))) span++;
            side = Math.min(side, span);
        }
        var core = room.core().subtract(worldPosition);
        if (!customRoom || volume != room.volume() || racks != room.racks().size() || headroom != up || reach != side
                || !coreOffset.equals(core)) changed();
        customRoom = true;
        volume = room.volume();
        racks = room.racks().size();
        headroom = up;
        reach = side;
        coreOffset = core;
        roomMin = room.min().subtract(worldPosition);
        roomMax = room.max().subtract(worldPosition);
    }

    private static long doors(ServerLevel server, CryoRoomScanner.Room room) {
        long mask = 1;
        for (var door : room.doors()) mask = 31 * mask + (CryoDoorBlock.isOpen(server, door) ? 1 : 2);
        return mask;
    }

    private Blueprint.Survey accept(ServerLevel server) {
        int total = 0, stopped = room.misplaced();
        for (var pos : room.exchangers()) {
            int output = CryoHeatExchangerBlock.output(server, pos);
            total += output;
            if (output == 0) stopped++;
        }
        int climate = CryoHeatExchangerBlock.hotBiome(server, worldPosition) ? 150
                : CryoHeatExchangerBlock.coldBiome(server, worldPosition) ? 50 : 100;
        int gain = room.heat() * climate / 10_000;
        if (total != exchanged || stopped != blocked || gain != ambient || exchangers != room.exchangers().size()) changed();
        exchanged = total;
        blocked = stopped;
        ambient = gain;
        exchangers = room.exchangers().size();
        var hatches = new java.util.ArrayList<ServiceHatch>();
        for (var pos : room.hatches()) if (server.getBlockEntity(pos) instanceof ServiceHatch hatch) hatches.add(hatch);
        return Blueprint.Survey.sealed(plan().required(), room.fins(), hatches);
    }

    private void fans(boolean on) {
        if (level == null) return;
        if (on && room != null) spinning.addAll(room.exchangers());
        for (var pos : spinning) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CryoHeatExchangerBlock)) continue;
            boolean lit = on && CryoHeatExchangerBlock.output(level, pos) > 0;
            if (state.getValue(CryoHeatExchangerBlock.LIT) != lit)
                level.setBlock(pos, state.setValue(CryoHeatExchangerBlock.LIT, lit), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        if (!on) spinning.clear();
    }

    /** Joins the walls of the sealed room into one plate, or returns them to loose panels. */
    private void plates(boolean on) {
        if (level == null) return;
        java.util.Set<BlockPos> sealed = on && room != null ? new java.util.HashSet<>(room.plates()) : java.util.Set.of();
        for (var pos : plated) if (!sealed.contains(pos)) plate(pos, false);
        for (var pos : sealed) plate(pos, true);
        if (plated.equals(sealed)) return;
        plated.clear();
        plated.addAll(sealed);
        setChanged();
    }

    private void plate(BlockPos pos, boolean formed) {
        if (!level.hasChunkAt(pos)) return;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CryoWallBlock) || state.getValue(CryoWallBlock.FORMED) == formed) return;
        level.setBlock(pos, state.setValue(CryoWallBlock.FORMED, formed), net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
    }

    /** Warm air entering in this step. The bath itself stays in its sump. */
    private int leak(ServerLevel server) {
        if (room == null) return 0;
        int gain = 0;
        boolean direct = false;
        for (var door : room.doors()) {
            if (!CryoDoorBlock.isOpen(server, door)) { pulsed.remove(door); continue; }
            var partners = CryoRoomScanner.partners(server, door);
            if (partners.isEmpty() || partners.stream().anyMatch(other -> CryoDoorBlock.isOpen(server, other))) direct = true;
            else if (pulsed.add(door)) gain += AIRLOCK_PULSE;
        }
        if (direct) {
            // Proportional to the remaining temperature difference.
            gain += Math.max(1, DOOR_LEAK * (ServiceHatch.CYLINDER - heat) / ServiceHatch.CYLINDER);
            if (primed && payment(0, VAPOR) == null) pay(0, VAPOR);
            if (!venting) server.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .5f, .7f);
            if (submerged()) {
                for (var door : room.doors()) {
                    if (!CryoDoorBlock.isOpen(server, door)) continue;
                    var out = server.getBlockState(door).getValue(CryoDoorBlock.FACING);
                    double mx = door.getX() + .5 + out.getStepX() * .35;
                    double my = door.getY() + 1.0;
                    double mz = door.getZ() + .5 + out.getStepZ() * .35;
                    server.sendParticles(ParticleTypes.SNOWFLAKE, mx, my, mz, 5, .25, .45, .25, .02);
                    server.sendParticles(ParticleTypes.CLOUD, mx, my - .3, mz, 2, .2, .25, .2, .01);
                }
            }
        }
        if (direct != venting) changed();
        venting = direct;
        return gain;
    }
    @Override protected boolean leaking() { return enabled && venting; }

    @Override public Component statusDetail() {
        if (roomMatters() && roomFault != CryoRoomScanner.Fault.NONE)
            return tr("cabinet.room." + roomFault.name().toLowerCase(java.util.Locale.ROOT), roomWhere.toShortString());
        if (venting) return tr("cabinet.door_open");
        if (customRoom && blocked > 0) return tr("cabinet.exchanger_blocked", blocked);
        if (!customRoom && enterable() && !assembled()) return tr("cabinet.next_part", nextPart().title());
        return super.statusDetail();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        fans(false);
        plates(false);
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
    /** Teleport hatch disabled; roomy chambers use the physical Cryo Door inside CryoRoomScanner. */
    public boolean enterable() { return false; }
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
    /** Visual submersion level of the bath: empty when stopped in a free room, rising while chilling. */
    public int bathLevel() {
        if (!customRoom) return liquid();
        if (!enabled || !complete() || !primed || preparation < VACUUM) return 0;
        if (preparation < COLD) return liquid() * (preparation - VACUUM) / (COLD - VACUUM);
        return liquid();
    }
    public boolean submerged() { return customRoom && enabled && complete() && bathLevel() > 0; }
    /** Null when a free-form room has no data socket in its shell. */
    public BlockPos outlet() {
        if (customRoom) return room == null ? null : room.socket();
        return worldPosition.above().relative(front().getOpposite(), 2 * radius());
    }
    private long permitUntil = -1;

    Cabinet(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int tiers() { return 3; }
    @Override protected boolean keepsLoaded() { return true; }
    @Override public int settings() { return 3; }
    /** The three plans hold 14, 22 and 30 racks for 2, 3 and 4 lanes. Free rooms continue the same line. */
    public int limit() { return customRoom ? Math.clamp((racks + 2) / 8, 1, MAX_SCALED_LANES) : tier + 2; }
    private int rating() { return customRoom ? Math.clamp(limit(), 2, 4) : tier + 2; }
    public int lanes() { return lanes; }
    public int dispatchLanes(boolean accelerated) {
        if (mode == 1) return 1;
        if (!accelerated) return mode == 2 ? limit() : Math.min(limit(), cooling / rating());
        if (mode == 2) return QuantumComputer.LOCAL_GROUPS;
        // Automatic mode sustains full groups after cooling the ME boosts.
        var cpu = computer();
        int spare = cooling - (cpu == null ? 0 : cpu.auxiliaryHeat());
        int groupLoad = Commission.groupLoad(cpu != null && cpu.overclockReady()
                ? Commission.OVERCLOCK_WIDTH : Commission.WIDTH);
        return Math.clamp(spare / groupLoad, cooling > 0 ? 1 : 0, QuantumComputer.LOCAL_GROUPS);
    }
    public int busy() { return busy; }
    public int fee() {
        int base = customRoom ? Math.clamp(32 - 6 * (limit() - 2), 8, 32) : 32 - 6 * tier;
        return base + (mode == 2 ? 4 : 0);
    }
    public int maximum() { return quantum ? QuantumComputer.LOCAL_GROUPS : limit(); }
    public int demand() {
        var cpu = computer();
        int groupLoad = quantum ? Commission.groupLoad(cpu != null && cpu.overclockReady()
                ? Commission.OVERCLOCK_WIDTH : Commission.WIDTH) : rating();
        return groupLoad * (mode == 1 ? 1 : maximum());
    }
    public int memoryRackCount() { return memoryRacks; }
    public BlockPos computerPos() {
        if (customRoom) return worldPosition.offset(coreOffset);
        return worldPosition.above().relative(front().getOpposite(), radius());
    }
    public QuantumComputer computer() {
        var p = computerPos();
        return level != null && level.hasChunkAt(p) && level.getBlockEntity(p) instanceof QuantumComputer desk ? desk : null;
    }
    @Override protected Blueprint layout() {
        int r = radius(), top = r + margin;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, top + 1);
        if (roomy()) {
            var wall = ModBlocks.CRYO_WALL.get();
            b.add(0, 1, r, ModBlocks.QUANTUM_COMPUTER.get(), SOUTH);
            b.add(0, 1, 2 * r, ModBlocks.DATA_SOCKET.get(), NORTH);
            for (int z = r + 1; z < 2 * r; z++) b.add(0, 1, z, ModBlocks.DATA_BUS.get());
            b.add(-1, 1, 2 * r, ModBlocks.FE_INLET.get(), NORTH);
            b.add(1, 1, 2 * r, ModBlocks.CRYOGENIC_INLET.get(), NORTH);
            // Physical 2-block hermetic door on the left wall. Upper half is placed automatically by Blueprint.place().
            b.add(-r, 1, r, ModBlocks.CRYO_DOOR.get(), WEST);
            // Active heat exchangers on the exterior walls facing outward (1 at tier 0, 2 at tiers 1-2).
            // Players can swap any Cryo Wall block for additional exchangers to scale cooling.
            b.add(0, 2, 2 * r, ModBlocks.CRYO_HEAT_EXCHANGER.get(), NORTH);
            if (r >= 4) b.add(r, 2, r, ModBlocks.CRYO_HEAT_EXCHANGER.get(), EAST);
            // Exact rack counts for tiers 0/1/2: 14, 22, 30 (limits 2, 3, 4).
            for (int z = 1; z < 2 * r; z++) {
                if (z != r) b.add(-r, 1, z, ModBlocks.MEMORY_RACK.get(), WEST);
                b.add(r, 1, z, ModBlocks.MEMORY_RACK.get(), EAST);
            }
            b.add(r, 2, 1, ModBlocks.MEMORY_RACK.get(), EAST);
            for (int x : new int[]{1 - r, r - 1}) {
                for (int y = 1; y <= 2 * r - 4; y++) {
                    if (b.free(x, y, 2 * r)) b.add(x, y, 2 * r, ModBlocks.MEMORY_RACK.get(), NORTH);
                }
            }
            for (int x = -r; x <= r; x++) for (int z = 0; z <= 2 * r; z++) {
                boolean outer = Math.abs(x) == r || z == 0 || z == 2 * r;
                if (b.free(x, 0, z)) b.add(x, 0, z, wall);
                if (b.free(x, top, z)) b.add(x, top, z, wall);
                for (int y = 1; y < top; y++) {
                    if (x == -r && y == 2 && z == r) continue;
                    if (!b.free(x, y, z)) continue;
                    if (outer) b.add(x, y, z, z == 0 && Math.abs(x) < r ? ModBlocks.CRYO_GLASS.get() : wall);
                    else b.air(x, y, z);
                }
            }
            return b.build();
        }
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(0, 1, r, ModBlocks.QUANTUM_COMPUTER.get(), SOUTH);
        b.add(0, 1, 2 * r, ModBlocks.DATA_SOCKET.get(), NORTH);
        for (int z = r + 1; z < 2 * r; z++) b.add(0, 1, z, ModBlocks.DATA_BUS.get());
        b.add(-r, 0, r, ModBlocks.FE_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(0, top, 2 * r, ModBlocks.COOLING_FIN.get());
        for (int x : new int[]{-r, r}) {
            for (int j = 1; j <= r; j++) {
                b.add(x, j, r, ModBlocks.MEMORY_RACK.get(), x < 0 ? WEST : EAST);
                for (int z : new int[]{0, 2 * r}) b.add(x, j, z, frame);
            }
            for (int z = 1; z < 2 * r; z++) {
                b.extra(x, top, z, ModBlocks.COOLING_FIN.get());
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
                else if (z == 2 * r && Math.abs(x) == r - 1 && x != 0)
                    b.add(x, y, z, ModBlocks.MEMORY_RACK.get(), NORTH);
                else if (wall) b.add(x, y, z, net.minecraft.world.level.block.Blocks.GLASS);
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
        var desk = computer();
        if (desk == null || !desk.bind(user, this)) return false;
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
        if (!enabled || !complete()) venting = false;
        if (!ready()) fans(false);
        if (!submerged()) shielded.clear();
        // A neighbour chunk that is still loading has not broken the vacuum.
        boolean waiting = enabled && customRoom && roomFault == CryoRoomScanner.Fault.UNLOADED;
        if (!enabled || !complete() && !waiting || condition == Condition.LOST || condition == Condition.OWNER) {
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
        if (level instanceof ServerLevel server && enterable() && !customRoom) ImmersionChamber.tick(server, this);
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
        cooling = Math.max(0, 4 * fins() + (dilution() ? 4 : 0) + (superconducting ? 4 : 0) + exchanged - ambient);
        if (customRoom) {
            heat = Math.clamp(heat + leak(server), 0, ServiceHatch.CYLINDER);
            chillOccupants(server);
        }
        quantum = cpu.accelerated();
        lanes = dispatchLanes(quantum);
        busy = cpu.inFlight();
        progress = cpu.progress();
        cycles = cpu.delivered();
        dispatches = cpu.operations();
        load = cpu.localHeat(rating()) + cpu.auxiliaryHeat() + cpu.diskHeat();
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
            if (advancePrep()) preparation++;
            progress = preparation;
            changed();
            if (preparation < VACUUM) return Condition.EVACUATING;
            if (preparation < COLD) return Condition.CHILLING;
            if (preparation < READY) return Condition.STABILIZING;
            progress = cpu.progress();
        }
        if (customRoom) fans(true);
        // In the sealed bath, heat tracks the fraction in the vapor phase.
        // Fins condense it again. The cylinder is charged only when priming the chamber.
        if (load > 0) {
            if (!cpu.monitoringFee(this)) return Condition.POWER;
            cost++;
            int drift = 5 * (load - cooling);
            heat = Math.clamp(heat + (venting ? Math.max(0, drift) : drift), 0, ServiceHatch.CYLINDER);
            changed();
        }
        permitUntil = server.getGameTime() + 5;
        monitorOrbit(server, false);
        if (load == 0) return cpu.queued() > 0 && cpu.cables() == 0 ? Condition.NO_NETWORK : Condition.IDLE;
        return Condition.RUNNING;
    }
    /** Freezes unsuited occupants inside the flooded main chamber while leaving the dry airlock safe. */
    private void chillOccupants(ServerLevel server) {
        if (room == null || !submerged()) {
            shielded.clear();
            return;
        }
        var interior = room.interior();
        var box = AABB.encapsulatingFullBlocks(room.min(), room.max());
        var present = new java.util.HashSet<UUID>();
        boolean damageTick = ++cryoPulse % 4 == 0;
        boolean warnTick = cryoPulse % 8 == 0;
        for (var entity : server.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            var feet = entity.blockPosition();
            var eye = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
            if (!interior.contains(feet) && !interior.contains(eye)) continue;
            var id = entity.getUUID();
            present.add(id);
            if (entity instanceof ServerPlayer player) ImmersionChamber.soakPlayer(player, server.getGameTime());
            if (QuantumArmor.complete(entity)
                    || br.com.quantumindustries.item.personal.IndustrialSuitArmor.complete(entity,
                            br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind.CRYO)) {
                if (entity.getTicksFrozen() > 0) entity.setTicksFrozen(0);
                if (entity instanceof ServerPlayer player && shielded.add(id))
                    player.sendOverlayMessage(tr("cabinet.suit_sealed"));
                continue;
            }
            if (entity instanceof Player player && (player.isCreative() || player.isSpectator())) continue;
            shielded.remove(id);
            entity.setTicksFrozen(Math.min(entity.getTicksRequiredToFreeze() + 40, entity.getTicksFrozen() + 25));
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 1, false, false, true));
            if (damageTick) entity.hurtServer(server, server.damageSources().freeze(), 2.0f);
            if (warnTick && entity instanceof ServerPlayer player)
                player.sendOverlayMessage(tr("cabinet.cryo_hazard"));
        }
        shielded.retainAll(present);
    }
    /** Every step is paid, but a room larger than the biggest plan needs more than one step per stage. */
    private boolean advancePrep() {
        int needed = 100 + (customRoom ? Math.max(0, volume - PLANNED_VOLUME) / 16 : 0);
        pace += 100;
        if (pace < needed) return false;
        pace -= needed;
        return true;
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
            case 1 -> customRoom ? tr("cabinet.climate", cooling, demand(), exchangers, ambient)
                    : tr("cabinet.cooling", cooling, demand(), fins());
            case 2 -> tr("cabinet.charge", fee(), liquid());
            case 3 -> orbitalLanes == -1 ? tr("cabinet.output", cycles, dispatches)
                    : tr(orbitalLanes == -2 ? "cabinet.sleep" : orbitalLanes == 0 ? "cabinet.orbit_offline" : "cabinet.orbit", orbitalLanes);
            default -> enterable() && !assembled() ? tr("cabinet.next_part", nextPart().title()) : tr(!primed ? "cabinet.help" : dilution() ? "cabinet.loop" : "cabinet.upgrade");
        };
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove("orbital_link");
        tag.remove("room_plates");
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
        out.putBoolean("custom_room", customRoom);
        out.putBoolean("room_dedicated", dedicated);
        out.putBoolean("room_venting", venting);
        out.putInt("room_fault", roomFault.ordinal());
        out.store("room_where", BlockPos.CODEC, roomWhere);
        if (customRoom) {
            out.store("room_core", BlockPos.CODEC, coreOffset);
            out.store("room_min", BlockPos.CODEC, roomMin);
            out.store("room_max", BlockPos.CODEC, roomMax);
            out.putInt("room_racks", racks);
            out.putInt("room_volume", volume);
            out.putInt("room_headroom", headroom);
            out.putInt("room_reach", reach);
            out.putInt("room_ambient", ambient);
            out.putInt("room_exchangers", exchangers);
            out.putInt("room_blocked", blocked);
        }
        // Kept so that a wall opened right after loading still returns to loose panels.
        if (!plated.isEmpty()) out.store("room_plates", com.mojang.serialization.Codec.LONG_STREAM,
                plated.stream().mapToLong(BlockPos::asLong));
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
        customRoom = in.getBooleanOr("custom_room", false);
        dedicated = in.getBooleanOr("room_dedicated", false);
        venting = in.getBooleanOr("room_venting", false);
        roomFault = CryoRoomScanner.Fault.values()[Math.clamp(in.getIntOr("room_fault", 0), 0, CryoRoomScanner.Fault.values().length - 1)];
        roomWhere = in.read("room_where", BlockPos.CODEC).orElse(BlockPos.ZERO);
        coreOffset = in.read("room_core", BlockPos.CODEC).orElse(BlockPos.ZERO);
        roomMin = in.read("room_min", BlockPos.CODEC).orElse(BlockPos.ZERO);
        roomMax = in.read("room_max", BlockPos.CODEC).orElse(BlockPos.ZERO);
        racks = in.getIntOr("room_racks", 0);
        volume = in.getIntOr("room_volume", 0);
        headroom = in.getIntOr("room_headroom", 0);
        reach = in.getIntOr("room_reach", 0);
        ambient = in.getIntOr("room_ambient", 0);
        exchangers = in.getIntOr("room_exchangers", 0);
        blocked = in.getIntOr("room_blocked", 0);
        room = null;
        nextScan = 0;
        plated.clear();
        in.read("room_plates", com.mojang.serialization.Codec.LONG_STREAM)
                .ifPresent(all -> all.mapToObj(BlockPos::of).forEach(plated::add));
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
