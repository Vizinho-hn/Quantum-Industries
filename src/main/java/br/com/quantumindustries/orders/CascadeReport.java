package br.com.quantumindustries.orders;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.AtomicTable;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer.Mode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The order list and one cascade, from the shelf to the product. Serial zero is a quote that was not ordered yet. */
public record CascadeReport(int menuId, Job target, List<Part> parts, List<Stage> stages, List<Atom> atoms, List<Atom> gain,
                            int energy, int reagent, int flags, List<Job> jobs, List<Option> options, int revision) implements CustomPacketPayload {
    public static final int CRAFT = 1, LEARNED = 2, FORMULA = 4, SEPARABLE = 8, BUILD_ARM = 16, SPLIT_ARM = 32, ARCHIVED = 64;
    private static final int LIMIT = 256;
    public enum Kind { PLANT, CPU, BANK, DISMANTLE }
    public enum Phase { WAITING, RUNNING, DONE, ABSENT }
    public record Job(int serial, Item item, Mode mode, int total, int done, boolean managed, boolean closed, boolean cancelled) {
        static Job of(QuantumComputer.Order order, boolean closed, boolean cancelled) {
            return new Job(order.serial(), order.item(), order.mode(), order.total(), order.delivered(), order.managed(), closed, cancelled);
        }
    }
    /** used: already spent. need: still to be spent. have: on the shelf now. */
    public record Part(Item item, int used, int need, int have) { public boolean lacking() { return need > have; } }
    public record Atom(int symbol, int need, int have) {}
    /** Concrete items taken from each inventory. Bank counts are reconstructed pieces, not atoms. */
    public record Supply(Item item, int local, int me, int bank, int refined) {
        public Supply(Item item, int local, int me, int bank) { this(item, local, me, bank, 0); }
    }
    public record Option(String key, Item machine, int output, int energy, List<Part> inputs, List<Supply> sources) {
        public Option {
            inputs = List.copyOf(inputs);
            sources = List.copyOf(sources);
        }
        public boolean usesRefined() { return sources.stream().anyMatch(source -> source.refined > 0); }
        public boolean external() { return usesRefined() || usesMe(); }
        public boolean usesMe() { return sources.stream().anyMatch(source -> source.me > 0); }
        public boolean partial() { return key.startsWith(OrbitalBatch.PREFIX); }
        public boolean atomic() { return key.equals("atoms"); }
        public boolean archived() { return key.equals("bank"); }
        public boolean mixed() { return key.startsWith("mixed/"); }
    }
    public record Stage(Kind kind, Phase phase, Item machine, BlockPos pos, Item output, int made, int running, int total,
                        int progress, List<Part> inputs) {}
    public CascadeReport {
        parts = List.copyOf(parts);
        stages = List.copyOf(stages);
        atoms = List.copyOf(atoms);
        gain = List.copyOf(gain);
        jobs = List.copyOf(jobs);
        options = List.copyOf(options);
    }

    /** Identifies the exact choices sent by this menu, independent of running jobs and progress updates. */
    public CascadeReport withRevision(int value) {
        return new CascadeReport(menuId, target, parts, stages, atoms, gain, energy, reagent, flags, jobs, options, value);
    }

    private static final class Draft {
        Item machine, output;
        Kind kind;
        BlockPos pos;
        List<ItemStack> inputs = List.of();
        int made, running, planned, progress;
        Stage freeze(Map<Item, Integer> shelf) {
            var phase = running > 0 ? Phase.RUNNING : planned == 0 ? Phase.DONE : pos == null ? Phase.ABSENT : Phase.WAITING;
            return new Stage(kind, phase, machine, pos, output, made, running, made + running + planned, progress,
                    inputs.stream().filter(stack -> !stack.isEmpty()).map(stack -> new Part(stack.getItem(), 0, stack.getCount(),
                            shelf.getOrDefault(stack.getItem(), 0))).toList());
        }
    }
    private static Draft draft(Map<JobTrace.Key, Draft> map, JobTrace.Key key) {
        return map.computeIfAbsent(key, ignored -> {
            var draft = new Draft();
            draft.kind = Kind.values()[key.kind().ordinal()];
            draft.machine = key.machine();
            draft.output = key.kind() == OrderPlanner.Kind.DISMANTLE ? Items.AIR : key.output();
            return draft;
        });
    }

    private static List<Job> jobs(QuantumComputer desk) {
        var jobs = new ArrayList<Job>();
        for (int i = 0; i < desk.queued(); i++) jobs.add(Job.of(desk.order(i), false, false));
        var past = new ArrayList<>(desk.traces());
        for (int i = past.size() - 1; i >= 0; i--) {
            var trace = past.get(i);
            if (trace.closed) jobs.add(Job.of(trace.order, true, trace.cancelled));
        }
        return jobs;
    }
    private static int flags(ServerLevel level, QuantumComputer desk, WorkshopNetwork network, Item item) {
        var table = AtomicTable.of(level);
        int flags = desk.planner().makes(level, item) ? CRAFT : 0;
        if (desk.knows(item)) flags |= LEARNED;
        if (table.known(item)) flags |= FORMULA;
        if (!table.split(item, new ItemStack(item).getMaxStackSize()).isEmpty()) flags |= SEPARABLE;
        for (var bank : network.banks()) {
            flags |= (bank.attached(true) ? BUILD_ARM : 0) | (bank.attached(false) ? SPLIT_ARM : 0);
            for (var material : MatterMaterial.ARCHIVE)
                if (material.item() == item && bank.installed(material)) flags |= ARCHIVED;
        }
        return flags;
    }
    /** Show one real inventory, even when no single bank can afford the order. */
    private static AtomicBank candidate(QuantumComputer desk, WorkshopNetwork network, Item item,
                                        AtomicTable.Bill bill, Map<Item, Long> remote) {
        AtomicBank best = null;
        int missing = Integer.MAX_VALUE;
        for (var bank : network.banks()) {
            if (!bank.attached(true)) continue;
            if (desk.canPay(bank, bill, item, remote)) return bank;
            int gap = 0;
            var stock = bank.balances();
            for (var e : bill.atoms().entrySet()) gap += Math.max(0, e.getValue() - stock.getOrDefault(e.getKey(), 0));
            if (gap < missing) {
                missing = gap;
                best = bank;
            }
        }
        return best;
    }
    private static List<Atom> lines(AtomicBank bank, Map<String, Integer> atoms) {
        var list = new ArrayList<Atom>();
        for (int i = 0; i < ElementStock.SYMBOLS.size(); i++) {
            int need = atoms.getOrDefault(ElementStock.SYMBOLS.get(i), 0), have = 0;
            if (need == 0) continue;
            if (bank != null) have = bank.balance(i);
            list.add(new Atom(i, need, have));
        }
        return list;
    }

    static CascadeReport empty(int menu, QuantumComputer desk) {
        return new CascadeReport(menu, null, List.of(), List.of(), List.of(), List.of(), 0, 0, 0, jobs(desk), List.of(), 0);
    }
    /** Zero follows the order that is being worked on, or the latest one when the queue is empty. */
    public static CascadeReport order(int menu, QuantumComputer desk, int serial) {
        if (serial == 0) serial = desk.occupied() ? desk.activeSerial() : desk.queued() > 0 ? desk.order(0).serial()
                : desk.traces().stream().mapToInt(trace -> trace.order.serial()).max().orElse(0);
        QuantumComputer.Order order = null;
        for (int i = 0; i < desk.queued(); i++) if (desk.order(i).serial() == serial) order = desk.order(i);
        var trace = desk.trace(serial);
        if (order == null && trace == null) return empty(menu, desk);
        return build(menu, desk, order, trace);
    }
    public static CascadeReport quote(int menu, QuantumComputer desk, Item item, int amount) {
        if (item == null || item == Items.AIR || amount < 1 || amount > desk.maxOrder()) return empty(menu, desk);
        return build(menu, desk, new QuantumComputer.Order(0, item, Mode.CRAFT, amount, 0, false), null);
    }
    private static CascadeReport build(int menu, QuantumComputer desk, QuantumComputer.Order order, JobTrace trace) {
        var level = (ServerLevel) desk.getLevel();
        var network = WorkshopNetwork.scan(level, desk.getBlockPos());
        var shown = order == null ? trace.order : order;
        var item = shown.item();
        var shelf = desk.shelf();
        var lines = new LinkedHashMap<JobTrace.Key, Draft>();
        var used = trace == null ? Map.<Item, Integer>of() : trace.drawn();
        int active = 0;
        var goods = new HashMap<>(shelf);
        if (trace != null) for (var entry : trace.lines.entrySet()) {
            var line = entry.getValue();
            var draft = draft(lines, entry.getKey());
            draft.made = line.made;
            draft.running = line.running();
            draft.pos = line.pos;
            draft.inputs = line.inputs;
            if (draft.running == 0) continue;
            draft.progress = progress(level, desk, line.pos);
            if (entry.getKey().output() == item) active += draft.running;
            else goods.merge(entry.getKey().output(), draft.running, Integer::sum);
        }
        Map<Item, Integer> planned = Map.of(), fetched = Map.of(), lacking = Map.of();
        int energy = 0;
        var table = AtomicTable.of(level);
        boolean quote = shown.serial() == 0;
        var options = new ArrayList<Option>();
        int count = order == null ? shown.delivered() : Math.max(1, shown.remaining() - active);
        var remote = order != null ? desk.remoteStock(shown) : Map.<Item, Long>of();
        var bill = table.orderCost(item, count);
        var bank = bill != null && (quote || shown.mode() == Mode.ATOMS)
                ? candidate(desk, network, item, bill, remote) : null;
        int atomicEnergy = 0;
        if (bill != null && (quote || shown.mode() == Mode.ATOMS)) {
            int limit = new ItemStack(item).getMaxStackSize();
            for (int remaining = count; remaining > 0; remaining -= limit)
                atomicEnergy += desk.dispatchCost() + AtomicBank.cycleEnergy(table.cost(item, Math.min(remaining, limit)).energy());
        }
        if (order != null && (shown.mode() == Mode.CRAFT || shown.mode() == Mode.STOCK)) {
            int left = shown.remaining() - active - (shown.mode() == Mode.STOCK ? shelf.getOrDefault(item, 0) : 0);
            boolean wired = shown.route().startsWith(LineRecipe.PREFIX);
            // Keep the downstream stages visible while the physical machine holds their inputs.
            var line = wired ? desk.waitingSteps(level, shown) : null;
            if (line == null && left > 0 && (quote || wired && !desk.occupied()) && !network.workstations().isEmpty())
                line = desk.linePlan(level, network, item, left, shown.route());
            if (line != null) {
                if (quote) options.add(line.option(desk.dispatchCost()));
                energy = line.tasks().size() * desk.dispatchCost();
                for (var task : line.tasks()) {
                    var path = task.path();
                    var kind = path.kind() == LineRecipe.Kind.GRID ? OrderPlanner.Kind.CPU : OrderPlanner.Kind.PLANT;
                    var draft = draft(lines, new JobTrace.Key(kind, path.kind().icon(), path.product().getItem()));
                    draft.pos = kind == OrderPlanner.Kind.CPU ? desk.getBlockPos() : network.workstations().entrySet().stream()
                            .filter(e -> e.getValue() == path.kind()).map(Map.Entry::getKey).findFirst().orElse(null);
                    draft.inputs = task.feed();
                    draft.planned += task.output().getCount();
                }
            }
            if (!wired && left > 0 && desk.planner().makes(level, item)) {
                var forecast = desk.planner().survey(level, network, goods, remote, shown, left,
                        desk.accelerated(), quote ? options : null);
                if (line == null) {
                    for (var step : forecast.steps()) {
                        var key = new JobTrace.Key(step.kind(), step.machine(), step.output().getItem());
                        var draft = draft(lines, key);
                        if (draft.pos == null) draft.pos = step.pos();
                        draft.inputs = step.inputs();
                        draft.planned += step.output().getCount() * step.batches();
                    }
                    // What this order made itself is an intermediate, even while it waits on the shelf.
                    planned = new LinkedHashMap<>(forecast.drawn());
                    if (trace != null) for (var key : trace.lines.keySet()) planned.remove(key.output());
                    fetched = forecast.fetched();
                    lacking = forecast.lacking();
                    energy = forecast.energy();
                }
            }
        } else if (order != null) {
            boolean build = shown.mode() == Mode.ATOMS;
            var arm = (build ? ModBlocks.MATTER_ASSEMBLER : ModBlocks.MATTER_DECOMPOSER).get().asItem();
            var draft = draft(lines, new JobTrace.Key(build ? OrderPlanner.Kind.BANK : OrderPlanner.Kind.DISMANTLE, arm, item));
            draft.planned = shown.remaining() - active;
            if (draft.pos == null && build && bank != null) draft.pos = bank.getBlockPos();
            if (draft.pos == null) for (var b : network.banks()) if (b.attached(build)) draft.pos = b.getBlockPos();
            if (!build) {
                draft.inputs = List.of(new ItemStack(item));
                planned = Map.of(item, draft.planned);
            } else if (bill != null && bill.reagent() > 0 && (bank == null || !bank.requiredItem(bill).isEmpty())) {
                planned = Map.of(MatterMaterial.DIAMOND.reagent().getItem(), bill.reagent());
            }
            if (build) energy = atomicEnergy;
            else {
                int limit = new ItemStack(item).getMaxStackSize();
                for (int left = draft.planned; left > 0; left -= limit) {
                    int atoms = table.split(item, Math.min(left, limit)).values().stream().mapToInt(Integer::intValue).sum();
                    if (atoms > 0) energy += desk.dispatchCost() + AtomicBank.cycleEnergy(atoms * AtomicTable.SPLIT_FE);
                }
            }
        }
        var parts = new LinkedHashMap<Item, int[]>();
        used.forEach((key, n) -> parts.computeIfAbsent(key, ignored -> new int[2])[0] += n);
        planned.forEach((key, n) -> parts.computeIfAbsent(key, ignored -> new int[2])[1] += n);
        fetched.forEach((key, n) -> parts.computeIfAbsent(key, ignored -> new int[2])[1] += n);
        lacking.forEach((key, n) -> parts.computeIfAbsent(key, ignored -> new int[2])[1] += n);
        // The gap already excludes what is on the shelf, so report the full need next to the real count.
        var list = new ArrayList<Part>();
        parts.forEach((key, n) -> list.add(new Part(key, n[0], n[1], shelf.getOrDefault(key, 0))));
        var stages = arrange(lines.values().stream().limit(LIMIT).map(draft -> draft.freeze(shelf)).toList());
        if (quote && bank != null && desk.canPay(bank, bill, item, remote)) {
            var catalyst = bank.requiredItem(bill);
            var sources = new ArrayList<Supply>();
            if (!catalyst.isEmpty()) {
                int local = Math.min(catalyst.getCount(), desk.stocked(catalyst.getItem()));
                sources.add(desk.sources(catalyst.getItem(), local, catalyst.getCount() - local, 0));
            }
            options.add(new Option("atoms", ModBlocks.MATTER_ASSEMBLER.get().asItem(), count, atomicEnergy, List.of(), sources));
        }
        if (quote && options.isEmpty() && !network.workstations().isEmpty() && desk.orbitalLanes() > 0
                && desk.operator(level) != null && !network.conflict() && !network.oversized()) {
            for (var root : LineRecipe.Book.of(level, network).roots(network, item)) {
                if (options.size() == 32) break;
                options.add(new Option(OrbitalBatch.route(root), root.kind().icon(), root.product().getCount(),
                        desk.dispatchCost(), List.of(), List.of()));
            }
        }
        if (network.conflict() || network.oversized()) options.clear();
        return new CascadeReport(menu, Job.of(shown, order == null, trace != null && trace.cancelled),
                list.stream().limit(LIMIT).toList(), stages,
                bill != null && (quote || shown.mode() == Mode.ATOMS) ? lines(bank, bill.atoms()) : List.of(),
                quote || shown.mode() == Mode.DISMANTLE ? lines(null, table.split(item, shown.total())) : List.of(),
                energy, bill != null && quote ? bill.reagent() : 0, flags(level, desk, network, item), jobs(desk), options, 0);
    }
    /** Suppliers come before what uses them. Ties have a fixed order, so rows never swap places while work advances. */
    private static List<Stage> arrange(List<Stage> stages) {
        var makers = new HashMap<Item, List<Stage>>();
        for (var stage : stages) makers.computeIfAbsent(stage.output, key -> new ArrayList<>()).add(stage);
        var users = new java.util.IdentityHashMap<Stage, List<Stage>>();
        var remaining = new java.util.IdentityHashMap<Stage, Integer>();
        var depth = new java.util.IdentityHashMap<Stage, Integer>();
        var ready = new java.util.ArrayDeque<Stage>();
        for (var stage : stages) {
            for (var part : stage.inputs) for (var source : makers.getOrDefault(part.item(), List.of())) {
                if (source == stage) continue;
                users.computeIfAbsent(source, key -> new ArrayList<>()).add(stage);
                remaining.merge(stage, 1, Integer::sum);
            }
            if (!remaining.containsKey(stage)) ready.add(stage);
        }
        while (!ready.isEmpty()) {
            var source = ready.removeFirst();
            int next = depth.getOrDefault(source, 0) + 1;
            for (var user : users.getOrDefault(source, List.of())) {
                depth.merge(user, next, Math::max);
                if (remaining.merge(user, -1, Integer::sum) == 0) ready.add(user);
            }
        }
        // Cycles (e.g. packing and unpacking) follow the acyclic chain in stable order.
        for (var stage : stages) if (remaining.getOrDefault(stage, 0) > 0) depth.put(stage, stages.size());
        return stages.stream().sorted(Comparator.comparingInt((Stage stage) -> depth.getOrDefault(stage, 0))
                .thenComparing(stage -> stage.kind).thenComparingInt(stage -> Item.getId(stage.output))).toList();
    }
    private static int progress(ServerLevel level, QuantumComputer desk, BlockPos pos) {
        if (pos.equals(desk.getBlockPos())) return desk.bench().percent();
        return level.hasChunkAt(pos) && level.getBlockEntity(pos)
                instanceof br.com.quantumindustries.block.entity.MachineStatusInspectable machine
                ? Math.clamp(Math.round(100 * machine.statusProgress()), 0, 100) : 0;
    }

    private static final Type<CascadeReport> TYPE = new Type<>(Identifier.fromNamespaceAndPath(QuantumIndustries.MODID, "terminal_cascade"));
    @Override public Type<CascadeReport> type() { return TYPE; }
    private static <T> void list(RegistryFriendlyByteBuf b, List<T> list, BiConsumer<RegistryFriendlyByteBuf, T> writer) {
        b.writeVarInt(list.size());
        for (var entry : list) writer.accept(b, entry);
    }
    private static <T> List<T> list(RegistryFriendlyByteBuf b, Function<RegistryFriendlyByteBuf, T> reader) {
        int size = b.readVarInt();
        if (size < 0 || size > LIMIT) throw new IllegalArgumentException("Cascade size");
        var list = new ArrayList<T>(size);
        for (int i = 0; i < size; i++) list.add(reader.apply(b));
        return list;
    }
    private static void writeJob(RegistryFriendlyByteBuf b, Job job) {
        b.writeVarInt(job.serial);
        b.writeVarInt(Item.getId(job.item));
        b.writeEnum(job.mode);
        b.writeVarInt(job.total);
        b.writeVarInt(job.done);
        b.writeByte((job.managed ? 1 : 0) | (job.closed ? 2 : 0) | (job.cancelled ? 4 : 0));
    }
    private static Job readJob(RegistryFriendlyByteBuf b) {
        int serial = b.readVarInt();
        var item = Item.byId(b.readVarInt());
        var mode = b.readEnum(Mode.class);
        int total = b.readVarInt(), done = b.readVarInt(), bits = b.readByte();
        return new Job(serial, item, mode, total, done, (bits & 1) != 0, (bits & 2) != 0, (bits & 4) != 0);
    }
    private static void writePart(RegistryFriendlyByteBuf b, Part part) {
        b.writeVarInt(Item.getId(part.item));
        b.writeVarInt(part.used);
        b.writeVarInt(part.need);
        b.writeVarInt(part.have);
    }
    private static void writeSupply(RegistryFriendlyByteBuf b, Supply source) {
        b.writeVarInt(Item.getId(source.item));
        b.writeVarInt(source.local);
        b.writeVarInt(source.me);
        b.writeVarInt(source.bank);
        b.writeVarInt(source.refined);
    }
    private static Supply readSupply(RegistryFriendlyByteBuf b) {
        return new Supply(Item.byId(b.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
    }
    private static Part readPart(RegistryFriendlyByteBuf b) {
        return new Part(Item.byId(b.readVarInt()), b.readVarInt(), b.readVarInt(), b.readVarInt());
    }
    private static void writeAtom(RegistryFriendlyByteBuf b, Atom atom) {
        b.writeVarInt(atom.symbol);
        b.writeVarInt(atom.need);
        b.writeVarInt(atom.have);
    }
    private static Atom readAtom(RegistryFriendlyByteBuf b) { return new Atom(b.readVarInt(), b.readVarInt(), b.readVarInt()); }
    private static void writeStage(RegistryFriendlyByteBuf b, Stage stage) {
        b.writeEnum(stage.kind);
        b.writeEnum(stage.phase);
        b.writeVarInt(Item.getId(stage.machine));
        b.writeBoolean(stage.pos != null);
        if (stage.pos != null) b.writeBlockPos(stage.pos);
        b.writeVarInt(Item.getId(stage.output));
        b.writeVarInt(stage.made);
        b.writeVarInt(stage.running);
        b.writeVarInt(stage.total);
        b.writeVarInt(stage.progress);
        list(b, stage.inputs, CascadeReport::writePart);
    }
    private static Stage readStage(RegistryFriendlyByteBuf b) {
        return new Stage(b.readEnum(Kind.class), b.readEnum(Phase.class), Item.byId(b.readVarInt()),
                b.readBoolean() ? b.readBlockPos() : null, Item.byId(b.readVarInt()), b.readVarInt(), b.readVarInt(),
                b.readVarInt(), b.readVarInt(), list(b, CascadeReport::readPart));
    }
    private static final StreamCodec<RegistryFriendlyByteBuf, CascadeReport> CODEC = StreamCodec.of((b, p) -> {
        b.writeVarInt(p.menuId);
        b.writeBoolean(p.target != null);
        if (p.target != null) writeJob(b, p.target);
        list(b, p.parts, CascadeReport::writePart);
        list(b, p.stages, CascadeReport::writeStage);
        list(b, p.atoms, CascadeReport::writeAtom);
        list(b, p.gain, CascadeReport::writeAtom);
        b.writeVarInt(p.energy);
        b.writeVarInt(p.reagent);
        b.writeVarInt(p.flags);
        list(b, p.jobs, CascadeReport::writeJob);
        list(b, p.options, (buf, opt) -> {
            buf.writeUtf(opt.key, 256);
            buf.writeVarInt(Item.getId(opt.machine));
            buf.writeVarInt(opt.output);
            buf.writeVarInt(opt.energy);
            list(buf, opt.inputs, CascadeReport::writePart);
            list(buf, opt.sources, CascadeReport::writeSupply);
        });
        b.writeVarInt(p.revision);
    }, b -> new CascadeReport(b.readVarInt(), b.readBoolean() ? readJob(b) : null, list(b, CascadeReport::readPart),
            list(b, CascadeReport::readStage), list(b, CascadeReport::readAtom), list(b, CascadeReport::readAtom),
            b.readVarInt(), b.readVarInt(), b.readVarInt(), list(b, CascadeReport::readJob),
            list(b, buf -> new Option(buf.readUtf(256), Item.byId(buf.readVarInt()), buf.readVarInt(),
                    buf.readVarInt(), list(buf, CascadeReport::readPart), list(buf, CascadeReport::readSupply))), b.readVarInt()));
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(TYPE, CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player().containerMenu instanceof ComputerMenu menu && menu.containerId == p.menuId) menu.accept(p);
        }));
    }
}
