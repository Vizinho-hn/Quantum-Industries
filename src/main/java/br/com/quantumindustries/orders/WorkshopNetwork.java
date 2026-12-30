package br.com.quantumindustries.orders;

import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Wired routes have priority. A fitted radio adds only owned endpoints in loaded chunks. */
public final class WorkshopNetwork {
    public static final int MAX_CABLES = 96;
    private final Map<BlockPos, BlockPos> parent = new HashMap<>();
    private final List<PlantBlockEntity> plants = new ArrayList<>();
    private final List<AtomicBank> banks = new ArrayList<>();
    private final List<Facility> sites = new ArrayList<>();
    private final List<ServiceHatch> readers = new ArrayList<>();
    private final List<QuantumComputer> computers = new ArrayList<>();
    private boolean conflict, oversized;
    private final List<BlockPos> lines = new ArrayList<>();
    private final List<BlockPos> external = new ArrayList<>();
    private final Map<BlockPos, LineRecipe.Kind> workstations = new java.util.LinkedHashMap<>();
    private final List<BlockPos> supply = new ArrayList<>();
    Map<BlockPos, LineRecipe.Kind> workstations() { return workstations; }
    public int lineMask() {
        if (conflict || oversized) return 0;
        int mask = 0;
        for (var kind : workstations.values()) mask |= 1 << kind.ordinal();
        return mask;
    }
    List<BlockPos> supply() { return supply; }
    List<BlockPos> external() { return external; }
    private int cables;
    List<BlockPos> lines() { return lines; }
    BlockPos parentOf(BlockPos pos) { return parent.get(pos); }

    public static WorkshopNetwork scan(ServerLevel level, BlockPos base) {
        var network = wired(level, base);
        if (!network.conflict && !network.oversized && level.hasChunkAt(base)
                && level.getBlockEntity(base) instanceof QuantumComputer desk && desk.wireless())
            desk.radio().connect(level, desk, network);
        return network;
    }

    static WorkshopNetwork wired(ServerLevel level, BlockPos base) {
        var network = new WorkshopNetwork();
        var queue = new ArrayDeque<BlockPos>();
        network.parent.put(base, base);
        queue.add(base);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            for (var d : Direction.values()) {
                var next = pos.relative(d);
                if (network.parent.containsKey(next) || !level.hasChunkAt(next)) continue;
                var state = level.getBlockState(next);
                if (state.getBlock() instanceof DataBusBlock || state.is(br.com.quantumindustries.core.ModBlocks.DATA_SOCKET.get())) {
                    if (++network.cables > MAX_CABLES) {
                        network.oversized = true;
                        return network;
                    }
                    network.parent.put(next, pos);
                    queue.addLast(next);
                    network.lines.add(next);
                } else if (!pos.equals(base) && DataBusBlock.terminal(state)) {
                    var entity = level.getBlockEntity(next);
                    if (entity instanceof QuantumComputer desk) {
                        network.computers.add(desk);
                        network.conflict = true;
                    }
                    else if (entity instanceof PlantBlockEntity machine) network.plants.add(machine);
                    else if (entity instanceof AtomicBank bank) network.banks.add(bank);
                    else if (entity instanceof Facility site) network.sites.add(site);
                    else if (entity instanceof ServiceHatch reader) network.readers.add(reader);
                    else if (!network.peripheral(entity, d == Direction.UP)) continue;
                    network.parent.put(next, pos);
                }
            }
        }
        return network;
    }

    private boolean peripheral(BlockEntity device, boolean canSupply) {
        if (device == null || device.isRemoved()) return false;
        var pos = device.getBlockPos();
        var state = device.getBlockState();
        if ((device instanceof StorageRack || device instanceof BarrelBlockEntity && canSupply) && supply.size() < 8) return supply.add(pos);
        boolean upgrade = device instanceof MachineBoosts.Target && MachineBoosts.supported(state);
        if (upgrade) external.add(pos);
        var kind = LineRecipe.Kind.device(state);
        if (kind != null) workstations.put(pos, kind);
        return upgrade || kind != null;
    }

    void addWireless(BlockPos base, BlockEntity device) {
        if (parent.containsKey(device.getBlockPos())) return;
        if (device instanceof PlantBlockEntity plant) plants.add(plant);
        else if (device instanceof AtomicBank bank) banks.add(bank);
        else if (device instanceof Facility facility) sites.add(facility);
        else if (!peripheral(device, true)) return;
        parent.put(device.getBlockPos(), base);
    }

    /** When the search starts at a peripheral, exactly one attached controller must answer. */
    public QuantumComputer controller() { return !oversized && computers.size() == 1 ? computers.getFirst() : null; }
    public int cables() { return cables; }
    public int deviceCount() {
        int count = plants.size() + banks.size() + sites.size() + readers.size() + workstations.size();
        for (var pos : external) if (!workstations.containsKey(pos)) count++;
        return count;
    }
    public List<Facility> sites() { return sites; }
    List<PlantBlockEntity> plants() { return plants; }
    List<ServiceHatch> readers() { return readers; }
    public boolean conflict() { return conflict; }
    public boolean oversized() { return oversized; }
    public boolean reaches(BlockPos pos) { return parent.containsKey(pos); }
    public List<AtomicBank> banks() { return banks; }
    public boolean has(Station station) {
        for (var plant : plants) if (plant.station() == station) return true;
        return false;
    }
    PlantBlockEntity any(Station station) {
        for (var plant : plants) if (plant.station() == station) return plant;
        return null;
    }
    public PlantBlockEntity ready(Station station) {
        for (var plant : plants) if (plant.station() == station && plant.canDispatch()) return plant;
        return null;
    }
    public int stationMask() {
        int result = 0;
        for (var plant : plants) result |= 1 << plant.station().ordinal();
        return result;
    }
    public void signal(ServerLevel level, BlockPos endpoint) {
        var node = parent.get(endpoint);
        int budget = 24;
        while (node != null && !node.equals(parent.get(node)) && budget-- > 0) {
            var center = node.getCenter();
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x, center.y + .19, center.z,
                    1, .04, .02, .04, .01);
            node = parent.get(node);
        }
    }
}
