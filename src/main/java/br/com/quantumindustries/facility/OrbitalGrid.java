package br.com.quantumindustries.facility;

import java.util.Arrays;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.facility.OrbitalStructure.section;

/** Four independent services. A payment always stays on the same meridian as its compute node. */
public final class OrbitalGrid {
    public static final int POWER = 120, HARVEST = 5;
    public enum State {
        INCOMPLETE, AVAILABLE, ISOLATED, DRY, BACKED_UP, EMPTY, LOW_POWER;
        public Component text() { return Facility.tr("orbit.state." + name().toLowerCase(Locale.ROOT)); }
    }
    private static final State[] STATES = State.values();
    private final int[] state = new int[12], energy = new int[4], gas = new int[4], panels = new int[4], lot = new int[4];
    private int structure, online, tested, returns;

    public int structure() { return structure; }
    public int online() { return online; }
    public int tested() { return tested; }
    public int ready(int band) { return (online >> (4 * band)) & 15; }
    public int routes() { return ready(0) & ready(1) & ready(2); }
    public int energy(int card) { return energy[card]; }
    public int coolant(int card) { return gas[card]; }
    public int panels(int card) { return panels[card]; }
    public int lot(int card) { return lot[card]; }
    public int totalFE() { return Arrays.stream(energy).sum(); }
    public int totalGas() { return Arrays.stream(gas).sum(); }
    public int returns() { return returns; }
    public State state(int band, int card) { return STATES[state[band * 4 + card]]; }

    private boolean record(int band, int card, State value) {
        int i = band * 4 + card;
        boolean diff = state[i] != value.ordinal();
        state[i] = value.ordinal();
        if (value != State.INCOMPLETE) structure |= 1 << i;
        if (value == State.AVAILABLE) online |= 1 << i;
        return diff;
    }
    private static boolean set(int[] values, int card, int value) {
        boolean diff = values[card] != value;
        values[card] = value;
        return diff;
    }
    boolean scan(ServerLevel server, MatrioshkaBrain brain, Blueprint.Survey survey) {
        int lastReturns = returns;
        returns = online = structure = 0;
        boolean diff = false;
        for (int i = 0; i < 4; i++) {
            int thermal = section(1, i), power = section(2, i);
            var cpu = brain.node(0, i);
            var state = !survey.intact(section(0, i)) || !server.isPositionEntityTicking(cpu)
                    || !server.hasChunksAt(cpu.offset(-1, -1, -1), cpu.offset(1, 1, 1)) ? State.INCOMPLETE
                    : server.hasNeighborSignal(cpu) ? State.ISOLATED : State.AVAILABLE;
            diff |= record(0, i, state);

            var tank = survey.port(thermal, CRYOGENIC_INLET);
            var exit = survey.port(thermal, COOLANT_RETURN);
            diff |= set(gas, i, tank == null ? 0 : tank.coolant());
            if (exit != null) returns += exit.product().getCount();
            diff |= record(1, i, !survey.intact(thermal) || tank == null || exit == null ? State.INCOMPLETE
                    : tank.coolant() < brain.nitrogen() ? State.DRY
                    : !tank.available(brain.nitrogen(), exit) ? State.BACKED_UP : State.AVAILABLE);

            var collector = survey.port(power, ORBITAL_RECEIVER);
            var buffer = survey.port(power, FE_INLET);
            var stack = collector == null ? net.minecraft.world.item.ItemStack.EMPTY : collector.stock();
            diff |= set(panels, i, stack.getCount());
            diff |= set(lot, i, OrbitalPanel.lot(stack));
            diff |= set(energy, i, buffer == null ? 0 : buffer.energy());
            diff |= record(2, i, !survey.intact(power) || collector == null || buffer == null ? State.INCOMPLETE
                    : panels[i] == 0 ? State.EMPTY : energy[i] < POWER ? State.LOW_POWER : State.AVAILABLE);
        }
        int previous = tested;
        if (server.dimension() == net.minecraft.world.level.Level.END) tested |= online;
        return diff || returns != lastReturns || previous != tested;
    }

    record Harvest(int accepted, int overflow) {}

    /** Empty branches and unverified shell segments cannot harvest. No chunk is loaded here. */
    Harvest harvest(Blueprint.Survey survey) {
        int gained = 0, overflow = 0;
        for (int i = 0; i < 4; i++) {
            if (state(2, i) == State.INCOMPLETE || panels[i] == 0) continue;
            int offered = HARVEST * panels[i];
            int accepted = survey.port(section(2, i), FE_INLET).collect(offered);
            gained += accepted;
            overflow += offered - accepted;
        }
        return new Harvest(gained, overflow);
    }

    /** Round-robin at reduced load avoids draining only the first accumulator. */
    int select(int requested, int first, int allowed) {
        int live = routes() & allowed, selected = 0;
        for (int i = 0; i < 4 && Integer.bitCount(selected) < requested; i++)
            selected |= live & (1 << ((first + i) & 3));
        return selected;
    }
    boolean pay(Blueprint.Survey survey, int selected, int nitrogen) {
        if (selected == 0 || (selected & ~routes()) != 0) return false;
        for (int i = 0; i < 4; i++) {
            if ((selected & 1 << i) == 0) continue;
            int t = section(1, i);
            if (survey.port(section(2, i), FE_INLET).energy() < POWER
                    || !survey.port(t, CRYOGENIC_INLET).available(nitrogen, survey.port(t, COOLANT_RETURN))) return false;
        }
        for (int i = 0; i < 4; i++) {
            if ((selected & 1 << i) == 0) continue;
            int t = section(1, i);
            if (!survey.port(section(2, i), FE_INLET).draw(POWER)
                    || !survey.port(t, CRYOGENIC_INLET).cool(nitrogen, survey.port(t, COOLANT_RETURN)))
                throw new IllegalStateException("Orbital port changed during payment");
        }
        return true;
    }

    void save(ValueOutput out) {
        out.putIntArray("orbit_states", state);
        out.putIntArray("orbit_charge", energy);
        out.putIntArray("orbit_nitrogen", gas);
        out.putIntArray("orbit_panels", panels);
        out.putIntArray("orbit_lots", lot);
        out.putInt("orbit_tests", tested);
    }
    private static void restore(ValueInput in, String key, int[] target, int max) {
        var data = in.getIntArray(key).orElse(null);
        for (int i = 0; i < target.length; i++)
            target[i] = data == null || data.length != target.length ? 0 : Math.clamp(data[i], 0, max);
    }
    void load(ValueInput in) {
        restore(in, "orbit_states", state, STATES.length - 1);
        restore(in, "orbit_charge", energy, ServiceHatch.CAPACITY);
        restore(in, "orbit_nitrogen", gas, ServiceHatch.CYLINDER * 65);
        restore(in, "orbit_panels", panels, 8);
        restore(in, "orbit_lots", lot, Integer.MAX_VALUE);
        structure = online = 0;
        for (int i = 0; i < 12; i++) record(i / 4, i % 4, STATES[state[i]]);
        tested = in.getIntOr("orbit_tests", 0) & 4095;
    }
}
