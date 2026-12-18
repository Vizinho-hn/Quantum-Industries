package br.com.quantumindustries.matter;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.production.PoweredMachine;
import br.com.quantumindustries.production.ProductionPort;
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

/** One durable ledger and one item inventory for all three blocks. No material moves until the final tick. */
public final class AtomicBank extends PoweredMachine implements ProductionPort, WorkCell {
    public static final int CAPACITY = 24000, RATE = 96, MAX_ORDER = 64;
    public static final int FEED = 0, CATALYST = 1, CARDS = 2, PRODUCT = 8, RETURN = 9, SLOTS = 10;
    public enum Reason {
        EMPTY, READY, RECOVERING, FORMING, PAUSED, POWER, LEFT, RIGHT, ARCHIVE, MATERIAL,
        REAGENT, OUTPUT, FULL, UNKNOWN, SEALED;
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
    public boolean canUse(ServerPlayer player) {
        return !reservedForDesk() && level == player.level() && !isRemoved() && player.isAlive() && !player.isSpectator()
                && player.mayBuild() && level.mayInteract(player, worldPosition)
                && player.distanceToSqr(worldPosition.getCenter()) <= 64;
    }
    public SimpleContainer inventory() { return inventory; }
    public ItemStack stack(int i) { return inventory.getItem(i); }
    public int balance(int index) { return stock.get(ElementStock.SYMBOLS.get(index)); }
    public Map<String, Integer> balances() { return stock.snapshot(); }
    public int progress() { return progress; }
    public int duration() { return duration; }
    public int draw() { return draw; }
    public int pending() { return pending; }
    public boolean paused() { return paused; }
    public boolean assembling() { return assembling; }
    public MatterMaterial target() { return target; }
    public MatterMaterial working() { return working; }
    public Reason reason() { return reason; }
    public boolean running() { return reason == Reason.RECOVERING || reason == Reason.FORMING; }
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
                slot < CARDS ? item -> accepts(slot, item) : null, 64, before -> contentsChanged());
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
    public boolean accepts(int lane, ItemStack stack) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || stack.isEmpty()) return false;
        if (lane == FEED) return stack.is(ModItems.ELEMENT_CELL.get())
                ? !ElementCellItem.contents(stack).isEmpty() : library().forSample(stack) != null;
        if (lane == CATALYST) return ItemStack.isSameItemSameComponents(stack, MatterMaterial.DIAMOND.reagent());
        return lane >= CARDS && lane < PRODUCT && MatterMaterial.ARCHIVE.get(lane - CARDS).permits(stack);
    }
    private int inlet(ItemStack offered) {
        for (int i = FEED; i < CARDS; i++) {
            var old = stack(i);
            if ((old.isEmpty() || old.getCount() < old.getMaxStackSize()
                    && ItemStack.isSameItemSameComponents(old, offered)) && accepts(i, offered)) return i;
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
        return level instanceof ServerLevel && !isRemoved() && !reservedForDesk() && working == null
                && !paused && pending == 0 && stack(FEED).isEmpty() && stack(PRODUCT).isEmpty() && attached(true);
    }
    public ItemStack requiredItem(MatterMaterial material) {
        var reagent = material.reagent();
        return !reagent.isEmpty() && !ItemStack.isSameItemSameComponents(stack(CATALYST), reagent)
                ? reagent : ItemStack.EMPTY;
    }
    public boolean begin(Commission ticket, MatterMaterial material, ItemStack catalyst) {
        if (!canDispatch() || ticket == null || material.blueprint().isEmpty() || !installed(material)
                || !ItemStack.matches(requiredItem(material), catalyst)
                || !catalyst.isEmpty() && !stack(CATALYST).isEmpty()) return false;
        var rate = library().synthesis().get(material);
        if (rate == null || stock.quote(material.blueprint().get(), rate.cost()).isEmpty() || !request(material, 1)) return false;
        commission = ticket;
        suppliedReagent = !catalyst.isEmpty();
        if (suppliedReagent) inventory.setItem(CATALYST, catalyst);
        changed();
        return true;
    }
    @Override public boolean completed() {
        return reservedForDesk() && pending == 0 && !stack(PRODUCT).isEmpty();
    }
    @Override public List<ItemStack> cargo() {
        if (!reservedForDesk()) return List.of();
        if (completed()) return List.of(stack(PRODUCT).copy());
        return suppliedReagent && !stack(CATALYST).isEmpty() ? List.of(stack(CATALYST).copy()) : List.of();
    }
    @Override public void release(Commission ticket, boolean transferred) {
        if (!(level instanceof ServerLevel) || commission == null || !commission.equals(ticket)) return;
        if (transferred) {
            inventory.removeItemNoUpdate(PRODUCT);
            if (suppliedReagent) inventory.removeItemNoUpdate(CATALYST);
        }
        commission = null;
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
        if (reservedForDesk() || !(level instanceof ServerLevel) || isRemoved() || working != null || pending != 0 || !stack(RETURN).isEmpty())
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
            if (stock.get(part.getKey()) < part.getValue()) return Reason.MATERIAL;
        var extra = target.reagent();
        if (!extra.isEmpty() && !ItemStack.isSameItemSameComponents(extra, stack(CATALYST))) return Reason.REAGENT;
        return fits(PRODUCT, target.sample()) ? Reason.FORMING : Reason.OUTPUT;
    }

    private Reason work(ServerLevel server) {
        if (paused) return Reason.PAUSED;
        if (working == null && stack(FEED).is(ModItems.ELEMENT_CELL.get())) return restore();
        var recipes = library();
        var synthesis = pending > 0 ? recipes.synthesis().get(target) : null;
        var reclaim = recipes.forSample(stack(FEED));
        var forming = pending > 0 ? canAssemble(synthesis) : Reason.EMPTY;
        // Finish an in-flight recovery first. Otherwise draw only when the entire item can be assembled.
        boolean build = working == null ? forming == Reason.FORMING || pending > 0 && reclaim == null : assembling;
        var job = build ? synthesis : reclaim;
        if (working != null && (job == null || working != job.material() || job.ticks() != duration || job.power() != draw)) {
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
        if (energy() < job.power()) return Reason.POWER;
        if (working == null) {
            working = job.material();
            assembling = build;
            duration = job.ticks();
            draw = job.power();
        }
        if (!spend(draw)) return Reason.POWER;
        cycle = (cycle + 1) % 2400;
        if (++progress < duration) return build ? Reason.FORMING : Reason.RECOVERING;

        // All checks above run on this server tick, with no external callbacks between the debit and item delivery.
        if (build) {
            if (!stock.debit(working.blueprint().orElseThrow(), job.cost())) {
                clearJob();
                return Reason.MATERIAL;
            }
            if (!working.reagent().isEmpty()) stack(CATALYST).shrink(1);
            add(PRODUCT, working.sample());
            pending--;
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
        var pos = armPos(build);
        server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .48f, build ? 1.44f : .82f);
        var center = pos.getCenter();
        server.sendParticles(ParticleTypes.END_ROD, center.x, center.y + .42, center.z, 4, .14, .05, .14, .01);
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
        for (int i = 0; i < SLOTS; i++) if (!stack(i).isEmpty()) out.store("slot_" + i, ItemStack.CODEC, stack(i));
        for (String s : ElementStock.SYMBOLS) out.putInt("stock_" + s, stock.get(s));
        if (commission != null) {
            commission.write(out);
            out.putBoolean("supplied_reagent", suppliedReagent);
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
        draw = Math.clamp(in.getIntOr("draw", 0), 0, 64);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, Math.max(0, duration - 1));
        cycle = Math.floorMod(in.getIntOr("cycle", 0), 2400);
        if (working == null || duration == 0 || draw == 0 || assembling && (pending == 0 || working != target)) clearJob();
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
