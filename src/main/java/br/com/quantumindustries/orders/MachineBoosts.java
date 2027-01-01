package br.com.quantumindustries.orders;

import br.com.quantumindustries.block.IndustrialConversionBlock;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.fml.ModList;

/** A reservation belongs to a controller, never to a machine's physical upgrade inventory. */
public final class MachineBoosts {
    public static final int MAX_TIER = 6, LIMIT = 32, VISIBLE = 64;
    private static final Identifier MOTOR = Identifier.fromNamespaceAndPath("quantumindustries", "electric_motor");
    private static final Set<Identifier> SUPPORTED = Set.of(
            MOTOR, Identifier.parse("thaumaturge:infusion_matrix"), Identifier.parse("energizedpower:assembling_machine"),
            Identifier.parse("energizedpower:compressor"),
            Identifier.parse("energizedpower:fluid_transposer"), Identifier.parse("energizedpower:powered_furnace"),
            Identifier.parse("oritech:pulverizer"), Identifier.parse("oritech:foundry"),
            Identifier.parse("oritech:centrifuge"), Identifier.parse("oritech:assembler"),
            Identifier.parse("mekanism:metallurgic_infuser"), Identifier.parse("mekanism:enrichment_chamber"),
            Identifier.parse("mekanism:crusher"), Identifier.parse("mekanism:energized_smelter"),
            Identifier.parse("mekanism:basic_infusing_factory"), Identifier.parse("mekanism:advanced_infusing_factory"),
            Identifier.parse("mekanism:elite_infusing_factory"), Identifier.parse("mekanism:ultimate_infusing_factory"),
            Identifier.parse("quantumindustries:electric_furnace"), Identifier.parse("quantumindustries:jaw_crusher"),
            Identifier.parse("quantumindustries:electric_sawmill"), Identifier.parse("quantumindustries:gas_compressor"),
            Identifier.parse("occultism:golden_sacrificial_bowl"),
            Identifier.parse("occultism:dark_golden_sacrificial_bowl"));
    /** Shafts stop at 4x on the computer alone. The Matrioshka link opens 8x. */
    public static final int SHAFT_TIER = 2, ORBITAL_SHAFT_TIER = 3;
    public static boolean shaft(Item item) { return MOTOR.equals(BuiltInRegistries.ITEM.getKey(item)); }
    public static int maxTier(Item item) { return shaft(item) ? ORBITAL_SHAFT_TIER : MAX_TIER; }
    public static int available(Item item, boolean orbital) { return available(item, orbital, false); }
    public static int available(Item item, boolean orbital, boolean overclock) {
        return shaft(item) ? orbital ? ORBITAL_SHAFT_TIER : SHAFT_TIER : overclock ? orbital ? 6 : 5 : 4;
    }
    static boolean supported(BlockState state) {
        if (state.getBlock() instanceof IndustrialConversionBlock) return IndustrialConversionBlock.governed(state);
        return SUPPORTED.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }
    public static int cost(int tier) { return tier == 0 ? 0 : 4 << tier; }
    public static int heat(int tier) { return (tier + 1) / 2; }

    /** Optional mixins only retain a transient reference to the currently paying controller. */
    public interface Filler { boolean qiFilling(); }

    public interface Target {
        Channel qiChannel();
        void qiChannel(Channel channel);
    }
    public enum State { NORMAL, READY, WORKING, NO_LINK, PAUSED, POWER, BUSY }
    /** Draw is everything the desk paid in the last tick. RPM is only read from shafts. */
    public record Entry(BlockPos pos, Item item, int tier, State state, int draw, int rpm) {}

    public final class Channel {
        private final BlockPos pos;
        private final Item item;
        private final int tier;
        private Target target;
        private State state = State.NO_LINK;
        private long paid = -1, lastWork = -100;
        private int active, work, draw;

        private Channel(BlockPos pos, Item item, int tier) {
            this.pos = pos.immutable();
            this.item = item;
            this.tier = tier;
        }
        private void release(State reason) {
            if (target != null && target.qiChannel() == this) target.qiChannel(null);
            target = null;
            paid = -1;
            lastWork = -100;
            active = work = draw = 0;
            state = reason;
        }
        private void connect(Target device, long now) {
            if (device == null || ((BlockEntity) device).getBlockState().getBlock().asItem() != item) {
                release(State.NO_LINK);
                return;
            }
            if (target != device) release(State.NO_LINK);
            if (device.qiChannel() != null && device.qiChannel() != this) {
                release(State.BUSY);
                return;
            }
            // Losing the star slows the shaft down to what the computer can hold by itself.
            active = Math.min(tier, available(item, desk.orbitalLanes() > 0, desk.overclockAvailable()));
            if (desk.energy() <= cost(active)) {
                release(State.POWER);
                return;
            }
            if (paid != now) desk.payIndustrial(cost(active));
            paid = now;
            target = device;
            device.qiChannel(this);
            state = now - lastWork <= 1 ? State.WORKING : State.READY;
            load += heat(active);
            draw = cost(active) + work;
            work = 0;
            consumption += draw;
        }
        /** Metered work on top of the reservation. A quarter of the buffer stays available for orders. */
        public int draw(int fe) {
            if (speed(null) == 1) return 0;
            int amount = Math.clamp(desk.energy() - desk.capacity() / 4, 0, Math.max(0, fe));
            if (amount > 0) desk.payIndustrial(amount);
            work += amount;
            return amount;
        }
        /** All-or-nothing work debit for machines that only run an accelerated step when fully paid. */
        public int drawExact(int fe) {
            if (fe <= 0 || speed(null) == 1 || desk.energy() - desk.capacity() / 4 < fe) return 0;
            desk.payIndustrial(fe);
            work += fe;
            return fe;
        }
        /** Only accelerate work that this desk submitted to the physical production line. */
        public int lineSpeed(UUID caster) {
            return desk.hasLineJob(pos) ? speed(caster) : 1;
        }
        /** Block tick order varies. Allow only the current or the immediately preceding paid tick. */
        public int speed(UUID caster) {
            if (target == null || desk.isRemoved() || desk.paused() || !desk.workAllowed()
                    || caster != null && !desk.ownedBy(caster)) return 1;
            var machine = (BlockEntity) target;
            if (machine.isRemoved() || machine.getLevel() != desk.getLevel()) return 1;
            long now = machine.getLevel().getGameTime();
            if (paid < now - 1 || paid > now) return 1;
            lastWork = now;
            return 1 << active;
        }
    }

    private final QuantumComputer desk;
    private final Map<BlockPos, Channel> requests = new LinkedHashMap<>();
    private int load, consumption;
    MachineBoosts(QuantumComputer desk) { this.desk = desk; }
    public int loadUnits() { return load; }
    public int consumption() { return consumption; }
    public int requested() { return requests.size(); }

    static void collect(Map<BlockPos, Target> devices, ServerPlayer user, ServerLevel level, BlockPos pos) {
        if (devices.size() >= VISIBLE || devices.containsKey(pos) || !level.hasChunkAt(pos)
                || !level.getWorldBorder().isWithinBounds(pos) || !supported(level.getBlockState(pos))
                || !level.mayInteract(user, pos)) return;
        if (level.getBlockEntity(pos) instanceof Target device && !((BlockEntity) device).isRemoved())
            devices.put(pos.immutable(), device);
    }

    /** Discovery is bounded. During operation only check providers adjacent to configured targets. */
    private Map<BlockPos, Target> discover(ServerPlayer user, ServerLevel level, Set<BlockPos> wanted) {
        var devices = new LinkedHashMap<BlockPos, Target>();
        if (ModList.get().isLoaded("ae2")) MeInterface.machines(user, desk, level, wanted, devices);
        if (wanted == null || devices.size() < wanted.size()) {
            var bus = WorkshopNetwork.scan(level, desk.getBlockPos());
            if (!bus.oversized() && !bus.conflict()) {
                for (var pos : bus.external())
                    if (wanted == null || wanted.contains(pos)) collect(devices, user, level, pos);
            }
        }
        return devices;
    }

    private static int rpm(Target device) {
        return device instanceof RotaryConversionBlockEntity rotor ? (int) Math.round(Math.abs(rotor.rpm())) : 0;
    }
    public List<Entry> report(ServerPlayer user) {
        if (!desk.canUse(user) || !(desk.getLevel() instanceof ServerLevel level)) return List.of();
        var devices = discover(user, level, null);
        var result = new LinkedHashMap<BlockPos, Entry>();
        for (var ch : requests.values()) {
            result.put(ch.pos, new Entry(ch.pos, ch.item, ch.tier, ch.state, ch.draw, rpm(devices.get(ch.pos))));
        }
        for (var entry : devices.entrySet()) {
            if (result.size() >= VISIBLE) break;
            var target = entry.getValue();
            var item = ((BlockEntity) target).getBlockState().getBlock().asItem();
            result.putIfAbsent(entry.getKey(), new Entry(entry.getKey(), item, 0,
                    target.qiChannel() == null ? State.NORMAL : State.BUSY, 0, rpm(target)));
        }
        return result.values().stream().sorted(java.util.Comparator.comparing(Entry::pos)).toList();
    }

    boolean connected(ServerPlayer user, BlockEntity be) {
        if (!(desk.getLevel() instanceof ServerLevel level) || be.getLevel() != level) return false;
        var pos = be.getBlockPos();
        var id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        if (!id.getNamespace().equals("mekanism") && !id.getNamespace().equals("energizedpower")) return false;
        var device = discover(user, level, Set.of(pos)).get(pos);
        return device == be && (device.qiChannel() == null || device.qiChannel() == requests.get(pos));
    }

    public boolean configure(ServerPlayer user, BlockPos pos, Item item, int tier) {
        if (!desk.canUse(user) || !(desk.getLevel() instanceof ServerLevel level)
                || tier < 0 || tier > MAX_TIER) return false;
        var old = requests.get(pos);
        if (tier == 0) {
            // Even an unloaded or dismantled machine can be removed from the list.
            if (old == null || old.item != item) return false;
        } else {
            if (old == null && requests.size() >= LIMIT
                    || tier > available(item, desk.orbitalLanes() > 0, desk.overclockAvailable())) return false;
            var device = discover(user, level, Set.of(pos)).get(pos);
            if (device == null || ((BlockEntity) device).getBlockState().getBlock().asItem() != item
                    || device.qiChannel() != null && device.qiChannel() != old) return false;
        }
        if (old != null) old.release(State.NO_LINK);
        if (tier == 0) requests.remove(pos);
        else requests.put(pos.immutable(), new Channel(pos, item, tier));
        desk.setChanged();
        return true;
    }

    void suspend() {
        load = consumption = 0;
        for (var ch : requests.values()) ch.release(State.PAUSED);
    }
    void tick(ServerLevel level, UUID owner) {
        load = consumption = 0;
        if (requests.isEmpty()) return;
        var user = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        if (desk.paused() || user == null || !desk.industrial().present(desk, level, user)) {
            suspend();
            return;
        }
        var devices = discover(user, level, requests.keySet());
        for (var ch : requests.values()) ch.connect(devices.get(ch.pos), level.getGameTime());
    }

    void save(ValueOutput out) {
        if (requests.isEmpty()) return;
        var list = out.childrenList("machine_upgrades");
        for (var ch : requests.values()) {
            var row = list.addChild();
            row.putLong("position", ch.pos.asLong());
            row.putString("machine", BuiltInRegistries.ITEM.getKey(ch.item).toString());
            row.putInt("tier", ch.tier);
        }
    }
    void load(ValueInput in) {
        suspend();
        requests.clear();
        for (var row : in.childrenListOrEmpty("machine_upgrades")) {
            if (requests.size() >= LIMIT) break;
            var id = Identifier.tryParse(row.getStringOr("machine", ""));
            int tier = row.getIntOr("tier", 0);
            long raw = row.getLongOr("position", Long.MIN_VALUE);
            if (raw == Long.MIN_VALUE || id == null || !SUPPORTED.contains(id) || tier < 1) continue;
            var item = BuiltInRegistries.ITEM.getValue(id);
            if (tier > maxTier(item)) continue;
            var pos = BlockPos.of(raw);
            if (item != null && item != Items.AIR) requests.put(pos, new Channel(pos, item, tier));
        }
    }
}
