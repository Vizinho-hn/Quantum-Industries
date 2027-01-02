package br.com.quantumindustries.matter;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.PoweredMachine;
import br.com.quantumindustries.production.ProductionPort;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.orders.Commission;
import br.com.quantumindustries.orders.WorkCell;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** One durable ledger for the bank and its two arms. The optional analyzer retains its inventory. No material moves until the final tick. */
public final class AtomicBank extends PoweredMachine implements ProductionPort, WorkCell {
    public static final int CAPACITY = 24000, RATE = 96, MAX_ORDER = 64;
    public static final int FEED = 0, CATALYST = 1, CARDS = 2, PRODUCT = 8, RETURN = 9, SLOTS = 10;
    public enum Reason {
        EMPTY, READY, RECOVERING, FORMING, PAUSED, POWER, LEFT, RIGHT, ARCHIVE, MATERIAL,
        REAGENT, OUTPUT, FULL, UNKNOWN, SEALED, FEW;
        public Component text() {
            return Component.translatable("gui.quantumindustries.bank.state." + name().toLowerCase(Locale.ROOT));
        }
    }
    private final ElementStock stock = new ElementStock();
    private final SimpleContainer inventory = new SimpleContainer(SLOTS) {
        @Override public void setChanged() { contentsChanged(); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return accepts(slot, stack); }
    };
    private Commission commission;
    private boolean suppliedReagent;
    /** A formula outside the six cards: the product of a computer order, or the item being taken apart. */
    private ItemStack formula = ItemStack.EMPTY;
    private boolean dismantling, collected;
    private RecipeMap source;
    private AtomicRecipe.Library library = AtomicRecipe.Library.EMPTY;
    private MatterMaterial target = MatterMaterial.COPPER, working;
    private int pending, progress, duration, draw, cycle;
    private boolean assembling, paused;
    private Reason reason = Reason.EMPTY;
    private long sampleTime;

    public AtomicBank(BlockPos pos, BlockState state) {
        super(ModBlocks.ATOMIC_BANK_ENTITY.get(), pos, state, CAPACITY, RATE);
    }
    @Override public void onLoad() {
        super.onLoad();
        br.com.quantumindustries.facility.stellar.StellarSynthesizer.register(this);
    }
    @Override public void setRemoved() {
        br.com.quantumindustries.facility.stellar.StellarSynthesizer.unregister(this);
        super.setRemoved();
    }
    private java.util.UUID operator;
    public boolean ownedBy(java.util.UUID id) { return id != null && id.equals(operator); }
    public java.util.UUID stellarOwner() { return operator; }
    public void assignOperator(ServerPlayer player) {
        if (operator == null && canUse(player)) {
            operator = player.getUUID();
            setChanged();
        }
    }

    public boolean canUse(ServerPlayer player) {
        return !reservedForDesk() && level == player.level() && !isRemoved() && player.isAlive() && !player.isSpectator()
                && player.mayBuild() && level.mayInteract(player, worldPosition)
                && player.distanceToSqr(worldPosition.getCenter()) <= 64;
    }
    public SimpleContainer inventory() { return inventory; }
    public ItemStack stack(int i) { return inventory.getItem(i); }
    public int balance(int index) { return stock.get(ElementStock.SYMBOLS.get(index)); }
    public Map<String, Integer> balances() { return stock.snapshot(); }
    /** Adds one synthesized atom only when the real stock ledger has capacity for it. */
    public boolean creditStellarAtoms(String symbol) {
        if (!(level instanceof ServerLevel) || isRemoved() || operator == null || !ElementStock.SYMBOLS.contains(symbol)) return false;
        boolean credited = stock.add(Map.of(symbol, 1));
        if (credited) changed();
        return credited;
    }
    public int progress() { return progress; }
    public int duration() { return duration; }
    public int draw() { return draw; }
    public int pending() { return pending; }
    public boolean paused() { return paused; }
    public boolean assembling() { return formula.isEmpty() ? assembling : !dismantling; }
    public MatterMaterial target() { return target; }
    public MatterMaterial working() { return working; }
    public Reason reason() { return reason; }
    public boolean running() { return reason == Reason.RECOVERING || reason == Reason.FORMING; }
    public ItemStack formula() { return formula; }
    public boolean busy() { return working != null || !formula.isEmpty() && progress > 0; }
    private AtomicTable table() { return level instanceof ServerLevel server ? AtomicTable.of(server) : null; }
    /** Any item with a known composition. A partial batch waits, so no fraction of an atom disappears unnoticed. */
    public boolean separable(ItemStack stack) {
        var table = table();
        return table != null && !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()))
                && library().forSample(stack) == null && table.known(stack.getItem())
                && !table.split(stack.getItem(), table.batch(stack.getItem())).isEmpty();
    }
    public boolean installed(MatterMaterial type) {
        return MatterMaterial.ARCHIVE.contains(type) && type.permits(stack(CARDS + type.ordinal()));
    }
    public int installedMask() {
        int mask = 0;
        for (var material : MatterMaterial.ARCHIVE) if (installed(material)) mask |= 1 << material.ordinal();
        return mask;
    }
    public BlockPos armPos(boolean assemble) {
        return worldPosition.relative(assemble ? front().getCounterClockWise() : front().getClockWise());
    }
    public boolean attached(boolean assemble) {
        BlockPos pos = armPos(assemble);
        if (level == null || !level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.is(assemble ? ModBlocks.MATTER_ASSEMBLER.get() : ModBlocks.MATTER_DECOMPOSER.get())
                && state.getValue(HORIZONTAL_FACING) == front();
    }
    public int layout() { return (attached(false) ? 1 : 0) | (attached(true) ? 2 : 0); }
    /** The three-block base remains usable by itself. Never load a chunk to complete the T. */
    public PlantBlockEntity analyzer() {
        if (level == null || isRemoved()) return null;
        var top = worldPosition.above();
        if (!level.hasChunkAt(top) || !(level.getBlockEntity(top) instanceof PlantBlockEntity head)
                || head.isRemoved() || head.station() != Station.MATERIAL_ANALYZER || head.front() != front()
                || layout() != 3) return null;
        return head;
    }

    private boolean linked(PlantBlockEntity head) {
        return level instanceof ServerLevel && !paused && !reservedForDesk() && !head.paused()
                && !head.reservedForDesk() && head.sameOperator(operator) && analyzer() == head;
    }

    /** Share just the deficit for this scan tick, through the analyzer's normal input budget. */
    public void powerScan(PlantBlockEntity head) {
        int missing = head.draw() - head.energy();
        if (missing > 0 && energy() >= missing && linked(head)) spend(head.receiveEnergy(missing));
    }

    /** Accept the new pair only. Earlier scans and work commissioned by a computer stay in their own slots. */
    public boolean fileScan(PlantBlockEntity head, ItemStack card, ItemStack sample) {
        if (!linked(head) || card.getCount() != 1 || sample.getCount() != 1 || !stack(FEED).isEmpty()
                || !formula.isEmpty() || (working != null && !assembling) || !accepts(FEED, sample)) return false;
        for (var material : MatterMaterial.ARCHIVE) {
            if (!material.permits(card) || !material.isSample(sample)) continue;
            int slot = CARDS + material.ordinal();
            if (!stack(slot).isEmpty()) return false;
            inventory.getItems().set(slot, card);
            inventory.getItems().set(FEED, sample);
            changed();
            return true;
        }
        return false;
    }

    public AtomicRecipe.Library library() {
        if (!(level instanceof ServerLevel server)) return AtomicRecipe.Library.EMPTY;
        var recipes = server.recipeAccess().recipeMap();
        if (source != recipes) {
            source = recipes;
            library = AtomicRecipe.Library.read(recipes);
        }
        return library;
    }

    private MachineItemSlot exposed(int slot) {
        return new MachineItemSlot(this, () -> stack(slot), item -> inventory.getItems().set(slot, item),
                slot < CARDS ? item -> automated(slot, item) : null, 64, before -> contentsChanged());
    }
    private final ResourceHandler<ItemResource> incoming = new CombinedResourceHandler<>(exposed(FEED), exposed(CATALYST));
    private final ResourceHandler<ItemResource> outgoing = new CombinedResourceHandler<>(exposed(PRODUCT), exposed(RETURN));
    private final ResourceHandler<ItemResource> both = new CombinedResourceHandler<>(incoming, outgoing);

    @Override public ConnectionMode itemMode(Direction face) {
        if (face == null) return ConnectionMode.AUTO;
        if (face == Direction.UP) return ConnectionMode.PULL;
        if (face == Direction.DOWN) return ConnectionMode.PUSH;
        return ConnectionMode.NONE;
    }
    public ResourceHandler<ItemResource> port(Direction face) {
        return switch (itemMode(face)) {
            case AUTO -> both;
            case PULL -> incoming;
            case PUSH -> outgoing;
            case NONE -> null;
        };
    }
    private void contentsChanged() {
        if (level instanceof ServerLevel) changed();
    }
    /** Pipes keep the original short list. Taking a machine apart is always a deliberate choice. */
    private boolean automated(int lane, ItemStack stack) {
        return accepts(lane, stack) && (lane != FEED || !separable(stack));
    }
    public boolean accepts(int lane, ItemStack stack) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || stack.isEmpty()) return false;
        if (lane == FEED) return stack.is(ModItems.ELEMENT_CELL.get())
                ? !ElementCellItem.contents(stack).isEmpty() : library().forSample(stack) != null || separable(stack);
        if (lane == CATALYST) return ItemStack.isSameItemSameComponents(stack, MatterMaterial.DIAMOND.reagent());
        return lane >= CARDS && lane < PRODUCT && MatterMaterial.ARCHIVE.get(lane - CARDS).permits(stack);
    }
    private int inlet(ItemStack offered) {
        for (int i = FEED; i < CARDS; i++) {
            var old = stack(i);
            if ((old.isEmpty() || old.getCount() < old.getMaxStackSize()
                    && ItemStack.isSameItemSameComponents(old, offered)) && automated(i, offered)) return i;
        }
        return -1;
    }
    @Override public boolean canSupply(ItemStack offered) { return inlet(offered) >= 0; }
    @Override public boolean supply(ItemStack offered) {
        int i = inlet(offered);
        if (i == -1) return false;
        int count = Math.min(offered.getCount(), offered.getMaxStackSize() - stack(i).getCount());
        if (count <= 0) return false;
        add(i, offered.split(count));
        contentsChanged();
        return true;
    }
    @Override public ItemStack product() { return stack(PRODUCT).isEmpty() ? stack(RETURN) : stack(PRODUCT); }
    @Override public ItemStack takeProduct(int limit) { return takeMatching(limit, ignored -> true); }
    @Override public ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || limit < 1) return ItemStack.EMPTY;
        for (int i = PRODUCT; i < SLOTS; i++) {
            var original = stack(i);
            if (!original.isEmpty() && accepted.test(original.copyWithCount(Math.min(limit, original.getCount()))))
                return inventory.removeItem(i, limit);
        }
        return ItemStack.EMPTY;
    }
    private boolean fits(int i, ItemStack next) {
        if (next.isEmpty()) return true;
        var old = stack(i);
        return old.isEmpty() || ItemStack.isSameItemSameComponents(old, next)
                && old.getCount() + next.getCount() <= next.getMaxStackSize();
    }
    private void add(int i, ItemStack next) {
        if (next.isEmpty()) return;
        if (stack(i).isEmpty()) inventory.getItems().set(i, next);
        else stack(i).grow(next.getCount());
    }

    @Override public Commission commission() { return commission; }
    public boolean canDispatch() {
        return available() && attached(true);
    }
    private boolean available() {
        return level instanceof ServerLevel && !isRemoved() && !reservedForDesk() && working == null
                && !paused && pending == 0 && stack(FEED).isEmpty() && stack(PRODUCT).isEmpty();
    }
    public boolean canDismantle() { return available() && attached(false); }
    /** Condensate the order must bring. A few pieces left in the slot by hand cannot be mixed with a delivery. */
    public ItemStack requiredItem(AtomicTable.Bill bill) {
        return bill.reagent() <= stack(CATALYST).getCount() ? ItemStack.EMPTY
                : MatterMaterial.DIAMOND.reagent().copyWithCount(bill.reagent());
    }
    public boolean affords(AtomicTable.Bill bill) {
        return bill != null && stock.covers(bill.atoms()) && (bill.reagent() <= stack(CATALYST).getCount()
                || stack(CATALYST).isEmpty() && bill.reagent() <= MatterMaterial.DIAMOND.reagent().getMaxStackSize());
    }
    public boolean hasRoom(Map<String, Integer> atoms) { return stock.hasRoom(atoms); }
    /** Assembles a batch the computer has learned. The bill is read again here and once more before the debit. */
    public boolean assemble(Commission ticket, net.minecraft.world.item.Item item, int count, ItemStack catalyst) {
        var bill = canDispatch() && ticket != null && count > 0 && count <= new ItemStack(item).getMaxStackSize()
                ? table().cost(item, count) : null;
        if (!affords(bill) || !ItemStack.matches(requiredItem(bill), catalyst)) return false;
        start(ticket, new ItemStack(item, count), false, bill.energy());
        suppliedReagent = !catalyst.isEmpty();
        if (suppliedReagent) inventory.setItem(CATALYST, catalyst);
        changed();
        return true;
    }
    public boolean dismantle(Commission ticket, ItemStack feed) {
        if (!canDismantle() || ticket == null || !separable(feed) && library().forSample(feed) == null
                || feed.getCount() > feed.getMaxStackSize()) return false;
        if (!stock.hasRoom(atoms(feed)) || !takesShell(feed)) return false;
        start(ticket, feed.copy(), true, splitCost(feed));
        inventory.setItem(FEED, feed);
        changed();
        return true;
    }
    /** The original samples keep their exact formula and give the cylinder back. */
    public Map<String, Integer> atoms(ItemStack feed) {
        var sample = library().forSample(feed);
        if (sample == null) return table().split(feed.getItem(), feed.getCount());
        var units = new java.util.HashMap<String, Integer>();
        sample.material().units().forEach((symbol, n) -> units.put(symbol, n * feed.getCount()));
        return units;
    }
    /** Empty cylinder left by a sample. */
    public ItemStack shell(ItemStack feed) {
        var sample = library().forSample(feed);
        return sample == null ? ItemStack.EMPTY : sample.material().recovery().copyWithCount(feed.getCount());
    }
    public boolean takesShell(ItemStack feed) { return fits(RETURN, shell(feed)); }
    private int splitCost(ItemStack feed) {
        return atoms(feed).values().stream().mapToInt(Integer::intValue).sum() * AtomicTable.SPLIT_FE;
    }
    public static int cycleEnergy(int energy) {
        return RATE * Math.max(20, Math.ceilDiv(energy, RATE));
    }
    private void start(Commission ticket, ItemStack order, boolean split, int energy) {
        commission = ticket;
        formula = order;
        dismantling = split;
        collected = false;
        progress = 0;
        int total = cycleEnergy(energy);
        duration = ticks(total / RATE);
        draw = Math.ceilDiv(total, duration);
    }
    /** The Quantum ×16 mode shortens the cycle and draws the same FE faster, from the reserve of the bank. */
    private int ticks(int normal) { return commission == null ? normal : commission.ticks(normal); }
    /** Ordinary jobs form one piece per cycle. A group forms every piece in the same cycle. */
    private int lot() { return commission != null && commission.parallel() > 0 && pending > 0 ? pending : 1; }
    private int duration(AtomicRecipe job) { return ticks(job.ticks()); }
    private int draw(AtomicRecipe job) { return Math.ceilDiv(job.cost() * (job.synthesize() ? lot() : 1), duration(job)); }

    /** Copies one group can take now. Condensate left in the slot by hand is never mixed with a delivery. */
    public int batchLimit(MatterMaterial material, int requested) {
        for (var part : material.units().entrySet()) requested = Math.min(requested, stock.get(part.getKey()) / part.getValue());
        if (!material.reagent().isEmpty() && !stack(CATALYST).isEmpty()) requested = Math.min(requested, stack(CATALYST).getCount());
        return Math.min(requested, material.sample().getMaxStackSize());
    }
    private ItemStack requiredItem(MatterMaterial material, int copies) {
        var reagent = material.reagent();
        return !reagent.isEmpty() && !ItemStack.isSameItemSameComponents(stack(CATALYST), reagent)
                ? reagent.copyWithCount(copies) : ItemStack.EMPTY;
    }
    public boolean begin(Commission ticket, MatterMaterial material, ItemStack catalyst) {
        if (!canDispatch() || ticket == null || material.blueprint().isEmpty() || !installed(material)
                || batchLimit(material, ticket.batches()) != ticket.batches()
                || !ItemStack.matches(requiredItem(material, ticket.batches()), catalyst)
                || !catalyst.isEmpty() && !stack(CATALYST).isEmpty()) return false;
        var rate = library().synthesis().get(material);
        if (rate == null || stock.quote(material.blueprint().get(), ticket.batches(), (long) rate.cost() * ticket.batches()).isEmpty()
                || !request(material, ticket.batches())) return false;
        commission = ticket;
        suppliedReagent = !catalyst.isEmpty();
        if (suppliedReagent) inventory.setItem(CATALYST, catalyst);
        changed();
        return true;
    }
    @Override public boolean completed() {
        return reservedForDesk() && (collected || pending == 0 && !stack(PRODUCT).isEmpty());
    }
    @Override public List<ItemStack> cargo() {
        if (!reservedForDesk()) return List.of();
        if (completed()) return collected ? List.of() : List.of(stack(PRODUCT).copy());
        if (dismantling) return List.of(stack(FEED).copy());
        return suppliedReagent && !stack(CATALYST).isEmpty() ? List.of(stack(CATALYST).copy()) : List.of();
    }
    @Override public void release(Commission ticket, boolean transferred) {
        if (!(level instanceof ServerLevel) || commission == null || !commission.equals(ticket)) return;
        if (transferred) {
            inventory.removeItemNoUpdate(PRODUCT);
            if (suppliedReagent) inventory.removeItemNoUpdate(CATALYST);
            if (dismantling) inventory.removeItemNoUpdate(FEED);
        }
        commission = null;
        clearFormula();
        suppliedReagent = false;
        cancel();
    }

    public boolean request(MatterMaterial material, int count) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || count < 1 || count > MAX_ORDER - pending
                || pending > 0 && material != target || !installed(material)
                || !library().synthesis().containsKey(material)) return false;
        target = material;
        pending += count;
        changed();
        return true;
    }
    public void setPaused(boolean value) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || paused == value) return;
        paused = value;
        changed();
    }
    public void cancel() {
        if (reservedForDesk() || !(level instanceof ServerLevel)) return;
        pending = 0;
        if (assembling) clearJob();
        changed();
    }
    public boolean pack() {
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || working != null || !formula.isEmpty() || pending != 0 || !stack(RETURN).isEmpty())
            return false;
        var cell = drain();
        if (cell.isEmpty()) return false;
        inventory.setItem(RETURN, cell);
        return true;
    }
    private ItemStack drain() {
        var cell = ElementCellItem.sealed(stock);
        if (!cell.isEmpty()) for (var key : ElementStock.SYMBOLS) stock.restore(key, 0);
        return cell;
    }
    private Reason restore() {
        var elements = ElementCellItem.contents(stack(FEED));
        if (elements.isEmpty()) return Reason.UNKNOWN;
        for (var entry : elements.entrySet())
            if (stock.get(entry.getKey()) > ElementStock.LIMIT - entry.getValue()) return Reason.FULL;
        elements.forEach((key, count) -> stock.restore(key, stock.get(key) + count));
        inventory.setItem(FEED, ItemStack.EMPTY);
        return Reason.SEALED;
    }

    private void clearFormula() {
        if (formula.isEmpty()) return;
        formula = ItemStack.EMPTY;
        dismantling = collected = false;
        progress = draw = duration = 0;
    }
    private Reason workFormula(ServerLevel server) {
        if (collected || !dismantling && !stack(PRODUCT).isEmpty()) return Reason.READY;
        var table = AtomicTable.of(server);
        var item = formula.getItem();
        int count = formula.getCount();
        if (!attached(!dismantling)) return dismantling ? Reason.LEFT : Reason.RIGHT;
        var bill = dismantling ? null : table.cost(item, count);
        var atoms = dismantling ? atoms(formula) : null;
        if (dismantling) {
            if (stack(FEED).getCount() < count || !stack(FEED).is(item) || atoms.isEmpty()) return Reason.UNKNOWN;
            if (!stock.hasRoom(atoms)) return Reason.FULL;
            if (!takesShell(formula)) return Reason.OUTPUT;
        } else {
            if (bill == null) return Reason.UNKNOWN;
            if (!stock.covers(bill.atoms())) return Reason.MATERIAL;
            if (stack(CATALYST).getCount() < bill.reagent()) return Reason.REAGENT;
        }
        if (!spend(draw)) return Reason.POWER;
        cycle = (cycle + 1) % 2400;
        if (++progress < duration) return dismantling ? Reason.RECOVERING : Reason.FORMING;
        if (dismantling) {
            var left = shell(formula);
            stock.add(atoms);
            stack(FEED).shrink(count);
            add(RETURN, left);
            collected = reservedForDesk();
        } else {
            stock.take(bill.atoms());
            if (bill.reagent() > 0) stack(CATALYST).shrink(bill.reagent());
            add(PRODUCT, formula.copy());
        }
        chime(server, !dismantling);
        if (!reservedForDesk()) clearFormula();
        changed();
        return Reason.READY;
    }
    private void chime(ServerLevel server, boolean build) {
        var pos = armPos(build);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .48f, build ? 1.44f : .82f);
        var center = pos.getCenter();
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y + .42, center.z, 4, .14, .05, .14, .01);
    }

    private void clearJob() {
        working = null;
        progress = draw = duration = 0;
        assembling = false;
    }

    private Reason canAssemble(AtomicRecipe recipe) {
        if (recipe == null) return Reason.UNKNOWN;
        if (!installed(target)) return Reason.ARCHIVE;
        if (!attached(true)) return Reason.RIGHT;
        for (var part : target.units().entrySet())
            if (stock.get(part.getKey()) < part.getValue() * lot()) return Reason.MATERIAL;
        var extra = target.reagent();
        if (!extra.isEmpty() && (!ItemStack.isSameItemSameComponents(extra, stack(CATALYST)) || stack(CATALYST).getCount() < lot()))
            return Reason.REAGENT;
        return fits(PRODUCT, target.sample().copyWithCount(lot())) ? Reason.FORMING : Reason.OUTPUT;
    }

    private Reason work(ServerLevel server) {
        if (paused) return Reason.PAUSED;
        if (!formula.isEmpty() && (reservedForDesk() || ItemStack.isSameItemSameComponents(formula, stack(FEED))
                && stack(FEED).getCount() >= formula.getCount())) return workFormula(server);
        clearFormula();
        if (working == null && stack(FEED).is(ModItems.ELEMENT_CELL.get())) return restore();
        var recipes = library();
        var synthesis = pending > 0 ? recipes.synthesis().get(target) : null;
        var reclaim = recipes.forSample(stack(FEED));
        var forming = pending > 0 ? canAssemble(synthesis) : Reason.EMPTY;
        if (working == null && forming != Reason.FORMING && separable(stack(FEED))) {
            int batch = AtomicTable.of(server).batch(stack(FEED).getItem());
            if (stack(FEED).getCount() < batch) return Reason.FEW;
            var feed = stack(FEED).copyWithCount(batch);
            if (!attached(false)) return Reason.LEFT;
            if (!stock.hasRoom(atoms(feed))) return Reason.FULL;
            start(null, feed, true, splitCost(feed));
            return workFormula(server);
        }
        // Finish an in-flight recovery first. Otherwise draw only when the entire item can be assembled.
        boolean build = working == null ? forming == Reason.FORMING || pending > 0 && reclaim == null : assembling;
        var job = build ? synthesis : reclaim;
        if (working != null && (job == null || working != job.material() || duration(job) != duration || draw(job) != draw)) {
            clearJob();
            changed();
            return Reason.EMPTY;
        }
        if (build && forming != Reason.FORMING) return forming;
        if (job == null) {
            if (!stack(FEED).isEmpty()) return Reason.UNKNOWN;
            return product().isEmpty() ? Reason.EMPTY : Reason.READY;
        }
        if (!build && !attached(false)) return Reason.LEFT;
        if (!build && !stock.hasRoom(job.material())) return Reason.FULL;
        if (!build && !fits(RETURN, job.material().recovery())) return Reason.OUTPUT;
        if (energy() < draw(job)) return Reason.POWER;
        if (working == null) {
            working = job.material();
            assembling = build;
            duration = duration(job);
            draw = draw(job);
        }
        if (!spend(draw)) return Reason.POWER;
        cycle = (cycle + 1) % 2400;
        if (++progress < duration) return build ? Reason.FORMING : Reason.RECOVERING;

        // All checks above run on this server tick, with no external callbacks between the debit and item delivery.
        if (build) {
            int made = lot();
            if (!stock.debit(working.blueprint().orElseThrow(), made, (long) job.cost() * made)) {
                clearJob();
                return Reason.MATERIAL;
            }
            if (!working.reagent().isEmpty()) stack(CATALYST).shrink(made);
            add(PRODUCT, working.sample().copyWithCount(made));
            pending -= made;
        } else {
            if (!stock.recover(working)) {
                clearJob();
                return Reason.FULL;
            }
            stack(FEED).shrink(1);
            add(RETURN, working.recovery());
        }
        clearJob();
        changed();
        chime(server, build);
        return Reason.READY;
    }
    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (commission != null && commission.orphaned(server, worldPosition)) release(commission, false);
        if (commission != null && commission.paused(server)) {
            boolean transition = reason != Reason.PAUSED;
            reason = Reason.PAUSED;
            update(transition);
            return;
        }
        var previous = reason;
        reason = work(server);
        update(reason != previous);
    }

    private float delta(float partial) {
        return level != null && level.isClientSide() && running()
                ? Math.clamp(level.getGameTime() - sampleTime + partial, 0, 5) : 0;
    }
    public float turns(float partial) { return (cycle + delta(partial)) / 20f; }
    public float visualProgress(float partial) {
        return duration == 0 ? 0 : Math.min(1, (progress + delta(partial)) / duration);
    }
    @Override public float statusProgress() { return reason == Reason.READY ? 1 : visualProgress(0); }
    @Override public State statusState() {
        return switch (reason) {
            case FORMING, RECOVERING -> State.WORKING;
            case READY, SEALED -> State.READY;
            case EMPTY -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public Component statusDetail() {
        return running() ? reason.text().copy().append(" " + (int)(statusProgress() * 100) + "% • " + draw + " FE/t")
                : reason.text();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, drain());
            for (int i = 0; i < SLOTS; i++) Block.popResource(server, pos, inventory.removeItemNoUpdate(i));
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (operator != null) out.store("radio_owner", net.minecraft.core.UUIDUtil.CODEC, operator);
        for (int i = 0; i < SLOTS; i++) if (!stack(i).isEmpty()) out.store("slot_" + i, ItemStack.CODEC, stack(i));
        for (String s : ElementStock.SYMBOLS) out.putInt("stock_" + s, stock.get(s));
        if (commission != null) {
            commission.write(out);
            out.putBoolean("supplied_reagent", suppliedReagent);
        }
        if (!formula.isEmpty()) {
            out.store("formula", ItemStack.CODEC, formula);
            out.putBoolean("dismantling", dismantling);
            out.putBoolean("collected", collected);
        }
        out.putString("target", target.getSerializedName());
        out.putInt("pending", pending);
        if (working != null) out.putString("working", working.getSerializedName());
        out.putBoolean("assembling", assembling);
        out.putBoolean("paused", paused);
        out.putInt("progress", progress);
        out.putInt("duration", duration);
        out.putInt("draw", draw);
        out.putInt("cycle", cycle);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        operator = in.read("radio_owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        for (int i = 0; i < SLOTS; i++) inventory.getItems().set(i, in.read("slot_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        for (String s : ElementStock.SYMBOLS) stock.restore(s, in.getIntOr("stock_" + s, 0));
        commission = Commission.read(in);
        suppliedReagent = in.getBooleanOr("supplied_reagent", false);
        target = MatterMaterial.CODEC.byName(in.getStringOr("target", ""));
        pending = Math.clamp(in.getIntOr("pending", 0), 0, MAX_ORDER);
        if (target == null || !MatterMaterial.ARCHIVE.contains(target)) {
            target = MatterMaterial.COPPER;
            pending = 0;
        }
        working = MatterMaterial.CODEC.byName(in.getStringOr("working", ""));
        assembling = in.getBooleanOr("assembling", false);
        paused = in.getBooleanOr("paused", false);
        duration = Math.clamp(in.getIntOr("duration", 0), 0, 12000);
        draw = Math.clamp(in.getIntOr("draw", 0), 0, CAPACITY);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, Math.max(0, duration - 1));
        cycle = Math.floorMod(in.getIntOr("cycle", 0), 2400);
        formula = in.read("formula", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        dismantling = in.getBooleanOr("dismantling", false);
        collected = in.getBooleanOr("collected", false);
        if (!formula.isEmpty()) working = null;
        else if (working == null || duration == 0 || draw == 0 || assembling && (pending == 0 || working != target)) clearJob();
        source = null;
        reason = Reason.values()[Math.clamp(in.getIntOr("display", 0), 0, Reason.values().length - 1)];
        sampleTime = in.getLongOr("sample_time", 0);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        // Only the pose and inspection data travel to every nearby client. Storage travels through the menu.
        var tag = new CompoundTag();
        tag.putInt("display", reason.ordinal());
        tag.putInt("stored_fe", energy());
        tag.putInt("cycle", cycle);
        tag.putLong("sample_time", level == null ? 0 : level.getGameTime());
        if (busy() && working == null) {
            tag.store("formula", ItemStack.CODEC, registry.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), formula);
            tag.putBoolean("dismantling", dismantling);
            tag.putInt("duration", duration);
            tag.putInt("draw", draw);
            tag.putInt("progress", progress);
        }
        if (working != null) {
            tag.putString("working", working.getSerializedName());
            tag.putInt("duration", duration);
            tag.putInt("draw", draw);
            tag.putInt("progress", progress);
            tag.putBoolean("assembling", assembling);
            if (assembling) {
                tag.putString("target", target.getSerializedName());
                tag.putInt("pending", pending);
            }
        }
        return tag;
    }
}
