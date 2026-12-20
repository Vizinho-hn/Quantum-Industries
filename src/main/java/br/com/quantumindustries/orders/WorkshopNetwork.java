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

/** Breadth-first from real cables. No dimension hopping, implicit area search or chunk tickets. */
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
    private int cables;
    List<BlockPos> lines() { return lines; }
    BlockPos parentOf(BlockPos pos) { return parent.get(pos); }

    public static WorkshopNetwork scan(ServerLevel level, BlockPos base) {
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
                    else continue;
                    network.parent.put(next, pos);
                }
            }
        }
        return network;
    }

    /** When the search starts at a peripheral, exactly one attached controller must answer. */
    public QuantumComputer controller() { return !oversized && computers.size() == 1 ? computers.getFirst() : null; }
    public int cables() { return cables; }
    public int deviceCount() { return plants.size() + banks.size() + sites.size() + readers.size(); }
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
