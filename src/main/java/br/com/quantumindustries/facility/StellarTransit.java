package br.com.quantumindustries.facility;

/** One bit per builder. A builder in transit belongs to neither endpoint. */
public final class StellarTransit {
    private static final int[] CROSSINGS = {35, 65, 95, 145, 195, 245, 295};
    public static final int COUNT = CROSSINGS.length;
    public static final int ALL = (1 << COUNT) - 1;
    private int local = ALL;
    private int orbital;

    public static int crossing(int id) { return CROSSINGS[id]; }
    public static int arrival(int id) { return crossing(id) + 6; }
    public static int localAt(long clock) {
        int mask = ALL;
        for (int id = 0; id < COUNT; id++) if (clock >= crossing(id)) mask &= ~(1 << id);
        return mask;
    }
    public static int arrivedAt(long clock) {
        int mask = 0;
        for (int id = 0; id < COUNT; id++) if (clock >= arrival(id)) mask |= 1 << id;
        return mask;
    }

    public int local() { return local; }
    public int orbital() { return orbital; }

    // Also reconstructs the fleet on load from the persisted operation clock.
    void advance(long clock) {
        if (orbital == ALL) return;
        orbital = arrivedAt(clock);
        local &= localAt(clock);
    }

    void restore(long clock) {
        local = ALL;
        orbital = 0;
        advance(clock);
    }
}
