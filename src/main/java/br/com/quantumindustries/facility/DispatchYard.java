package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.orders.WorkshopNetwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** The moving trolley owns a real stack from pickup to delivery. No virtual inventory is created by a route. */
public final class DispatchYard extends Facility {
    public static final int MAX = 6;
    public static final List<Integer> TARGETS = List.of(1, 4, 8, 16, 32, 64);
    private final RequestPart[] parts = new RequestPart[MAX];
    private final int[] goals = new int[MAX], stored = new int[MAX], sent = new int[MAX];
    private ItemStack cargo = ItemStack.EMPTY;
    private int bay = -1, next, feed, queued, supplied, jam = -1;
    private BlockPos controller;
    private int lastBay;
    private long returnUntil;
    public float trolleyX(float partial) {
        if (bay >= 0) {
            float fraction = Math.clamp((displayStep(partial) / duration() - .2f) / .6f, 0, 1);
            return -offset(bay) * ease(fraction);
        }
        float left = level == null ? 0 : Math.clamp((returnUntil - level.getGameTime() - partial) / 10f, 0, 1);
        return -offset(lastBay) * ease(left);
    }
    public float trolleyY(float partial) {
        float unit = Math.clamp(displayStep(partial) / duration(), 0, 1);
        float lift = ease(Math.min(1, Math.min(unit, 1 - unit) * 5));
        return 1.2f + tier * lift;
    }
    private static float ease(float t) { return t * t * (3 - 2 * t); }
    private Component report = Component.empty();

    DispatchYard(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int tiers() { return 3; }
    @Override public int settings() { return 3; }
    @Override public int duration() { return 35 - 5 * tier; }
    @Override public boolean locked() { return enabled || !cargo.isEmpty(); }
    @Override public boolean hasClear() { return !enabled && !cargo.isEmpty(); }
    public int bays() { return 2 + 2 * tier; }
    public int batch() { return 4 << tier; }
    public int rate() { return 6 - 2 * tier; }
    public int goal(int i) { return goals[i]; }
    public int stored(int i) { return stored[i]; }
    public int sent(int i) { return sent[i]; }
    public int supplied() { return supplied; }
    public int jam() { return jam; }
    public RequestPart target(int i) { return parts[i]; }
    public ItemStack cargo() { return cargo.copy(); }
    public int lane() { return bay; }
    public int offset(int i) { int gap = i - bays() / 2; return gap < 0 ? gap : gap + 1; }
    public BlockPos controller() { return controller; }
    public BlockPos exit(int lane) { return worldPosition.relative(front().getCounterClockWise(), offset(lane)); }
    @Override public List<ItemStack> workInProgress() { return List.of(cargo()); }

    @Override protected Blueprint layout() {
        int r = tier + 2, top = tier + 2;
        var b = new Blueprint.Builder(worldPosition, front(), r * 2 + 1, top + 1);
        var frame = ModBlocks.INVAR_FRAME.get();
        var rail = ModBlocks.GANTRY_RAIL.get();
        for (int i = 0; i < bays(); i++) {
            int x = offset(i);
            b.add(x, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
            b.add(x, 0, 2 * r, ModBlocks.MATERIAL_INLET.get(), NORTH);
            for (int z = 1; z < 2 * r; z++) b.add(x, 0, z, ModBlocks.DISPATCH_TRACK.get(), SOUTH);
        }
        b.add(0, 0, 2 * r, ModBlocks.DATA_SOCKET.get(), NORTH);
        for (int z = 1; z < 2 * r; z++) b.add(0, 0, z, ModBlocks.DATA_BUS.get());
        for (int edge : new int[]{-r, r}) {
            for (int z : new int[]{0, 2 * r}) for (int y = 0; y < top; y++) b.add(edge, y, z, frame);
            for (int z = 1; z < 2 * r; z++) {
                b.add(edge, top, z, rail, WEST);
                if (edge == -r && z == r) b.add(edge, 0, z, ModBlocks.FE_INLET.get(), WEST);
                else b.add(edge, 0, z, frame);
            }
        }
        for (int x = -r; x <= r; x++) {
            b.add(x, top, 0, rail, SOUTH);
            b.add(x, top, 2 * r, rail, NORTH);
            if (Math.abs(x) < r)
                for (int y = 1; y < top; y++) b.air(x, y, 0);
        }
        return b.build();
    }

    public static int rule(int lane, RequestPart part, int amount) {
        int item = part == null ? 0 : 1 + part.ordinal();
        return (lane * (RequestPart.ALL.size() + 1) + item) * TARGETS.size() + amount;
    }
    @Override protected boolean option(ServerPlayer user, int code) {
        int group = code / TARGETS.size(), width = RequestPart.ALL.size() + 1;
        int slot = group / width, index = group % width;
        if (slot >= bays() || slot == bay) return false;
        var type = index == 0 ? null : RequestPart.ALL.get(index - 1);
        int goal = type == null ? 0 : Math.min(type.icon().getMaxStackSize(), TARGETS.get(code % TARGETS.size()));
        parts[slot] = type;
        goals[slot] = goal;
        return true;
    }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(cargo);
        cargo = ItemStack.EMPTY;
        progress = 0;
        bay = -1;
        return true;
    }

    @Override protected void sample() {
        super.sample();
        if (survey == null) return;
        var exits = survey.all(MATERIAL_OUTLET);
        if (exits.size() != bays()) return;
        int blocked = -1;
        for (int i = 0; i < bays(); i++) {
            var present = exits.get(i).product();
            boolean wrong = parts[i] != null && !present.isEmpty() && !present.is(parts[i].item());
            if (wrong && blocked < 0) blocked = i;
            int count = wrong ? -1 : present.getCount();
            if (count != stored[i]) { stored[i] = count; changed(); }
        }
        if (jam != blocked) { jam = blocked; changed(); }
    }
    public int ready() {
        int total = 0;
        for (int i = 0; i < bays(); i++) if (parts[i] != null && stored[i] >= goals[i]) total++;
        return total;
    }
    public boolean wants(RequestPart part) {
        if (!enabled || isRemoved() || mode == 1 || !(level instanceof ServerLevel server)
                || mode == 2 && !server.hasNeighborSignal(worldPosition)) return false;
        for (int i = 0; i < bays(); i++) if (parts[i] == part && stored[i] >= 0 && stored[i] < goals[i]) return true;
        return false;
    }
    public int rules() {
        int total = 0;
        for (int i = 0; i < bays(); i++) if (parts[i] != null) total++;
        return total;
    }
    @Override public int comparator() { return !complete() || rules() == 0 ? 0 : 15 * ready() / rules(); }

    /** Refill only from the designated rear inputs. The passive stock readers never grant extraction. */
    private void provide(QuantumComputer desk) {
        for (int n = 0; n < bays(); n++) {
            int i = (feed + n) % bays();
            var inlet = survey.all(MATERIAL_INLET).get(i);
            var stack = inlet.stock();
            if (stack.isEmpty() || !desk.canSupply(stack)) continue;
            int target = desk.state() == QuantumComputer.StateCode.MISSING && desk.hint() == stack.getItem()
                    ? Math.min(64, 16 + desk.deficit()) : 16;
            int quantity = Math.min(Math.min(batch(), stack.getCount()), target - desk.stocked(stack.getItem()));
            quantity = Math.min(quantity, port(FE_INLET).energy() / 2);
            if (quantity <= 0) continue;
            var transfer = stack.copyWithCount(quantity);
            if (desk.supply(transfer)) {
                int accepted = quantity - transfer.getCount();
                inlet.pull(accepted);
                pay(2 * accepted, 0);
                supplied += accepted;
                feed = (i + 1) % bays();
                return;
            }
        }
    }
    private Condition unload() {
        var output = survey.all(MATERIAL_OUTLET).get(bay);
        progress = Math.min(duration(), progress + 5);
        changed();
        if (progress < duration()) return Condition.RUNNING;
        if (!output.put(cargo)) return Condition.OUTPUT;
        int units = cargo.getCount();
        sent[bay] += units;
        cycles += units;
        next = (bay + 1) % bays();
        lastBay = bay;
        returnUntil = level.getGameTime() + 10;
        cargo = ItemStack.EMPTY;
        bay = -1;
        progress = 0;
        return Condition.COMPLETE;
    }
    @Override protected Condition operate(ServerLevel server) {
        if (!cargo.isEmpty()) return unload();
        if (returnUntil > server.getGameTime()) return Condition.COMPLETE;
        if (mode == 2 && !server.hasNeighborSignal(worldPosition)) return Condition.IDLE;
        var network = WorkshopNetwork.scan(server, worldPosition);
        var desk = network.controller();
        if (desk == null || !desk.ownedBy(owner)) {
            controller = null;
            report = Component.empty();
            return desk == null ? Condition.NO_NETWORK : Condition.OWNER;
        }
        // A controller behind another terminal or a second CPU cannot authorize a transfer.
        var outbound = WorkshopNetwork.scan(server, desk.getBlockPos());
        if (outbound.conflict() || outbound.oversized() || !outbound.reaches(worldPosition)) return Condition.NO_NETWORK;
        controller = desk.getBlockPos();
        if (!desk.exporting()) return Condition.EXPORT;
        if (!desk.workAllowed() || desk.paused()) return Condition.HALTED;
        if (rules() == 0) return Condition.NO_RULE;
        if (port(FE_INLET).energy() < rate()) return Condition.POWER;
        if (mode != 1) provide(desk);
        int remaining = 0;
        boolean fresh = false;
        for (int n = 0; n < bays(); n++) {
            int i = (next + n) % bays();
            var part = parts[i];
            if (part == null || stored[i] < 0 || stored[i] >= goals[i]) continue;
            int missing = goals[i] - stored[i];
            remaining += missing;
            int count = Math.min(Math.min(missing, batch()), desk.readyForPickup(part));
            if (count > 0) {
                count = Math.min(count, port(FE_INLET).energy() / rate());
                if (count < 1) return Condition.POWER;
                var exit = survey.all(MATERIAL_OUTLET).get(i);
                if (!exit.fits(part.icon().copyWithCount(count))) continue;
                var taken = desk.takeMatching(count, stack -> ItemStack.isSameItemSameComponents(stack, part.icon()));
                if (taken.isEmpty()) continue;
                cargo = taken;
                bay = i;
                progress = 0;
                pay(rate() * taken.getCount(), 0);
                return Condition.RUNNING;
            }
            if (!fresh && mode != 1 && desk.pending(part) == 0)
                fresh = desk.requestFromYard(this, part, missing);
        }
        if (queued != desk.queued() || !report.equals(desk.statusDetail())) {
            queued = desk.queued();
            report = desk.statusDetail();
            changed();
        }
        if (jam != -1) return Condition.OUTPUT;
        if (remaining == 0) return Condition.COMPLETE;
        return mode == 1 ? Condition.INPUT : Condition.ORDERING;
    }
    @Override public Component statusDetail() {
        if (problem() != null) return super.statusDetail();
        if (condition == Condition.ORDERING) return tr("yard.queue", queued, report);
        if (condition == Condition.OUTPUT && jam >= 0) return tr("yard.jam", jam + 1, exit(jam).toShortString());
        if (condition == Condition.RUNNING && !cargo.isEmpty())
            return tr("yard.moving", cargo.getCount(), cargo.getHoverName(), bay + 1);
        if (condition == Condition.IDLE && mode == 2) return tr("yard.redstone");
        return super.statusDetail();
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("yard.bays", ready(), rules(), bays());
            case 1 -> tr("yard.freight", batch(), rate());
            case 2 -> tr("yard.delivered", cycles, supplied);
            case 3 -> tr("yard.power", charge(), cost);
            default -> tr("yard.help");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!cargo.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, cargo);
            cargo = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("bay", bay);
        out.putInt("prior", lastBay);
        out.putLong("return_at", returnUntil);
        out.putInt("next", next);
        out.putInt("feed", feed);
        out.putInt("supplied", supplied);
        out.putInt("queue", queued);
        out.putInt("jam", jam);
        if (controller != null) out.store("source", BlockPos.CODEC, controller);
        out.store("notice", net.minecraft.network.chat.ComponentSerialization.CODEC, report);
        if (!cargo.isEmpty()) out.store("cargo", ItemStack.CODEC, cargo);
        for (int i = 0; i < MAX; i++) {
            if (parts[i] != null) out.putString("rule" + i, parts[i].id());
            out.putInt("goal" + i, goals[i]);
            out.putInt("stored" + i, stored[i]);
            out.putInt("sent" + i, sent[i]);
        }
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        lastBay = Math.clamp(in.getIntOr("prior", 0), 0, bays() - 1);
        returnUntil = in.getLongOr("return_at", 0);
        next = Math.clamp(in.getIntOr("next", 0), 0, bays() - 1);
        feed = Math.clamp(in.getIntOr("feed", 0), 0, bays() - 1);
        supplied = Math.max(0, in.getIntOr("supplied", 0));
        queued = Math.clamp(in.getIntOr("queue", 0), 0, QuantumComputer.QUEUE);
        jam = Math.clamp(in.getIntOr("jam", -1), -1, bays() - 1);
        controller = in.read("source", BlockPos.CODEC).orElse(null);
        report = in.read("notice", net.minecraft.network.chat.ComponentSerialization.CODEC).orElse(Component.empty());
        for (int i = 0; i < MAX; i++) {
            parts[i] = RequestPart.read(in.getStringOr("rule" + i, ""));
            goals[i] = parts[i] == null ? 0 : Math.clamp(in.getIntOr("goal" + i, 1), 1, 64);
            stored[i] = Math.clamp(in.getIntOr("stored" + i, 0), -1, 64);
            sent[i] = Math.max(0, in.getIntOr("sent" + i, 0));
        }
        cargo = in.read("cargo", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        bay = cargo.isEmpty() ? -1 : Math.clamp(in.getIntOr("bay", 0), 0, bays() - 1);
        progress = cargo.isEmpty() ? 0 : Math.clamp(progress, 0, duration());
    }
}
