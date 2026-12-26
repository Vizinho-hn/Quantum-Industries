package br.com.quantumindustries.production;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.recipe.ModRecipes;
import br.com.quantumindustries.orders.Commission;
import br.com.quantumindustries.orders.WorkCell;
import java.util.List;
import java.util.Locale;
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
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** Two independent input/output lanes. No resource is consumed until both products fit. */
public final class PlantBlockEntity extends PoweredMachine implements ProductionPort, WorkCell {
    public enum Reason {
        EMPTY, INCOMPLETE, NO_AIR, VENT, COOLANT, HEAD, OUTPUT, POWER, PAUSED, RUNNING, READY;
        public Component text() {
            return Component.translatable("gui.quantumindustries.plant.state." + name().toLowerCase(Locale.ROOT));
        }
    }
    public static final int CAPACITY = 4800;
    public static final int INTAKE = 64;
    private final Station station;
    private Commission commission;
    private String program = "";
    private int progress, duration, draw, cycleTick, pipedNitrogen;
    private boolean paused, invalidate = true;
    private String reserved = "";
    private Reason reason = Reason.EMPTY;
    private long sampleTime;
    private RecipeMap source;
    private boolean hasProfile;
    private ItemStack firstProduct = ItemStack.EMPTY, secondProduct = ItemStack.EMPTY;
    private RecipeHolder<PlantRecipe> selected;
    private final SimpleContainer inventory = new SimpleContainer(4) {
        @Override public void setChanged() { contentsChanged(); }
        @Override public boolean canPlaceItem(int slot, ItemStack stack) { return accepts(slot, stack); }
    };

    private MachineItemSlot slot(int index) {
        return new MachineItemSlot(this, () -> stack(index), item -> inventory.getItems().set(index, item),
                index < 2 ? stack -> accepts(index, stack) : null, 64, before -> contentsChanged());
    }

    private final ResourceHandler<ItemResource> input = new CombinedResourceHandler<>(slot(0), slot(1));
    private final ResourceHandler<ItemResource> output = new CombinedResourceHandler<>(slot(2), slot(3));
    private final ResourceHandler<ItemResource> both = new CombinedResourceHandler<>(input, output);

    public PlantBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PLANT_ENTITY.get(), pos, state, CAPACITY, INTAKE);
        station = Station.of(state);
    }

    public Station station() { return station; }
    public SimpleContainer inventory() { return inventory; }
    public ItemStack stack(int index) { return inventory.getItem(index); }
    public int progress() { return progress; }
    public int duration() { return duration; }
    public int draw() { return draw; }
    public Reason reason() { return reason; }
    public boolean paused() { return paused; }
    private java.util.UUID operator;
    public boolean ownedBy(java.util.UUID id) { return id != null && id.equals(operator); }
    public boolean sameOperator(java.util.UUID id) { return java.util.Objects.equals(operator, id); }

    public AtomicBank linkedBank() {
        if (station != Station.MATERIAL_ANALYZER || level == null || isRemoved()) return null;
        var base = worldPosition.below();
        return level.hasChunkAt(base) && level.getBlockEntity(base) instanceof AtomicBank bank
                && bank.analyzer() == this ? bank : null;
    }

    public void assignOperator(ServerPlayer player) {
        if (operator == null && canUse(player)) {
            operator = player.getUUID();
            setChanged();
        }
    }

    public int extractPressurizedGas(br.com.quantumindustries.gas.IndustrialGas wanted, int maxAmount) {
        if (!(level instanceof ServerLevel) || station != Station.CRYOGENIC_COLUMN
                || wanted != br.com.quantumindustries.gas.IndustrialGas.NITROGEN || maxAmount <= 0) return 0;
        if (pipedNitrogen <= 0) {
            ItemStack out = stack(2);
            ItemStack additiveSlot = stack(1);
            boolean canReturnCylinder = additiveSlot.isEmpty()
                    || (additiveSlot.is(br.com.quantumindustries.ModItems.EMPTY_CYLINDER.get())
                    && additiveSlot.getCount() < additiveSlot.getMaxStackSize());
            if (out.is(br.com.quantumindustries.ModItems.NITROGEN_CYLINDER.get()) && canReturnCylinder) {
                out.shrink(1);
                if (out.isEmpty()) inventory.getItems().set(2, ItemStack.EMPTY);
                if (additiveSlot.isEmpty()) {
                    inventory.getItems().set(1, new ItemStack(br.com.quantumindustries.ModItems.EMPTY_CYLINDER.get()));
                } else {
                    additiveSlot.grow(1);
                }
                pipedNitrogen = 1000;
                contentsChanged();
            }
        }
        int taken = Math.min(maxAmount, pipedNitrogen);
        if (taken > 0) {
            pipedNitrogen -= taken;
            changed();
        }
        return taken;
    }

    public boolean canUse(ServerPlayer player) {
        return !reservedForDesk() && player.level() == level && !isRemoved() && player.isAlive() && !player.isSpectator()
                && player.mayBuild() && player.level().mayInteract(player, worldPosition)
                && player.distanceToSqr(worldPosition.getCenter()) <= 64;
    }

    public void setPaused(boolean value) {
        if (!reservedForDesk() && level instanceof ServerLevel && paused != value) {
            paused = value;
            changed();
            update(true);
        }
    }

    @Override public ConnectionMode itemMode(Direction face) {
        if (face == null) return ConnectionMode.AUTO;
        if (face == front().getClockWise()) return ConnectionMode.PULL;
        if (face == front().getCounterClockWise() || face == Direction.DOWN) return ConnectionMode.PUSH;
        return ConnectionMode.NONE;
    }
    public ResourceHandler<ItemResource> port(Direction face) {
        return switch (itemMode(face)) {
            case AUTO -> both;
            case PULL -> input;
            case PUSH -> output;
            case NONE -> null;
        };
    }

    private void contentsChanged() {
        if (!(level instanceof ServerLevel)) return;
        invalidate = true;
        if (progress > 0 && selected != null && !selected.value().ready(stack(0), stack(1))) clearJob();
        changed();
        update(true);
    }
    private void clearJob() {
        progress = 0;
        reserved = "";
    }

    public boolean accepts(int lane, ItemStack offered) {
        if (reservedForDesk() || !(level instanceof ServerLevel server) || isRemoved() || lane < 0 || lane >= 2 || offered.isEmpty()) return false;
        ItemStack opposite = stack(1 - lane);
        for (var holder : PlantRecipe.all(server)) {
            var recipe = holder.value();
            if (!recipe.controller() && recipe.station() == station && recipe.available(server) && recipe.accepts(lane, offered)
                    && (opposite.isEmpty() || recipe.accepts(1 - lane, opposite))) return true;
        }
        return false;
    }
    private int target(ItemStack offered) {
        for (int lane = 0; lane < 2; lane++) {
            var existing = stack(lane);
            if ((existing.isEmpty() || ItemStack.isSameItemSameComponents(existing, offered)
                    && existing.getCount() < existing.getMaxStackSize()) && accepts(lane, offered)) return lane;
        }
        return -1;
    }
    @Override public boolean canSupply(ItemStack stack) { return target(stack) >= 0; }
    @Override public boolean supply(ItemStack stack) {
        int lane = target(stack);
        if (lane < 0) return false;
        var existing = stack(lane);
        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - existing.getCount());
        if (moved <= 0) return false;
        if (existing.isEmpty()) inventory.getItems().set(lane, stack.copyWithCount(moved));
        else existing.grow(moved);
        stack.shrink(moved);
        contentsChanged();
        return true;
    }
    @Override public ItemStack product() { return stack(2).isEmpty() ? stack(3) : stack(2); }
    @Override public ItemStack takeProduct(int limit) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || limit <= 0 || isRemoved()) return ItemStack.EMPTY;
        return inventory.removeItem(stack(2).isEmpty() ? 3 : 2, limit);
    }

    @Override public ItemStack takeMatching(int limit, Predicate<ItemStack> accepted) {
        if (reservedForDesk() || !(level instanceof ServerLevel) || limit <= 0 || isRemoved()) return ItemStack.EMPTY;
        for (int i = 2; i <= 3; i++) {
            var candidate = stack(i);
            if (!candidate.isEmpty() && accepted.test(candidate.copyWithCount(Math.min(limit, candidate.getCount()))))
                return inventory.removeItem(i, limit);
        }
        return ItemStack.EMPTY;
    }

    private boolean fits(int lane, ItemStack product) {
        if (product.isEmpty()) return true;
        ItemStack current = stack(lane);
        return product.getCount() + current.getCount() <= product.getMaxStackSize()
                && (current.isEmpty() || ItemStack.isSameItemSameComponents(current, product));
    }
    private void add(int lane, ItemStack product) {
        if (product.isEmpty()) return;
        if (stack(lane).isEmpty()) inventory.getItems().set(lane, product);
        else stack(lane).grow(product.getCount());
    }

    @Override public Commission commission() { return commission; }
    public boolean canDispatch() {
        return level instanceof ServerLevel && !isRemoved() && !paused && !reservedForDesk()
                && progress == 0 && inventory.isEmpty();
    }
    /** The entire group shares one reservation. Items never leave the two physical input slots until completion. */
    public boolean begin(Commission ticket, RecipeHolder<PlantRecipe> order, ItemStack first, ItemStack second) {
        if (!canDispatch() || ticket == null || order.value().station() != station || !order.value().available(level)
                || !order.value().exactInputs(first, second, ticket.batches())
                || order.value().batchLimit(ticket.batches()) != ticket.batches()) return false;
        commission = ticket;
        program = order.id().identifier().toString();
        inventory.getItems().set(0, first);
        inventory.getItems().set(1, second);
        contentsChanged();
        return true;
    }
    @Override public boolean completed() {
        return reservedForDesk() && stack(0).isEmpty() && stack(1).isEmpty() && !stack(2).isEmpty();
    }
    @Override public List<ItemStack> cargo() {
        if (!reservedForDesk()) return List.of();
        return inventory.getItems().stream().filter(s -> !s.isEmpty()).map(ItemStack::copy).toList();
    }
    @Override public void release(Commission ticket, boolean transferred) {
        if (!(level instanceof ServerLevel) || commission == null || !commission.equals(ticket)) return;
        if (transferred) for (int i = 0; i < 4; i++) inventory.removeItemNoUpdate(i);
        commission = null;
        program = "";
        clearJob();
        contentsChanged();
    }

    private void resolve(ServerLevel server) {
        RecipeMap current = server.recipeAccess().recipeMap();
        if (!invalidate && source == current) return;
        invalidate = false;
        if (source != current) {
            source = current;
            hasProfile = station != Station.ATMOSPHERIC_COLLECTOR || PlantRecipe.all(server).stream()
                    .anyMatch(holder -> holder.value().station() == station && holder.value().available(server));
        }
        var batch = new PlantRecipe.Batch(station, stack(0), stack(1));
        selected = commission == null
                ? server.recipeAccess().getRecipeFor(ModRecipes.PLANT_TYPE.get(), batch, server).orElse(null)
                : PlantRecipe.all(server).stream().filter(h -> h.id().identifier().toString().equals(program)
                        && h.value().station() == station && h.value().available(server)
                        && h.value().exactInputs(stack(0), stack(1), commission.batches())
                        && h.value().batchLimit(commission.batches()) == commission.batches()).findFirst().orElse(null);
        if (selected == null) {
            clearJob();
            firstProduct = secondProduct = ItemStack.EMPTY;
            duration = draw = 0;
        } else {
            var recipe = selected.value();
            int ticks = commission == null ? recipe.ticks() : commission.ticks(recipe.ticks());
            if (!reserved.equals(selected.id().identifier().toString()) || duration != ticks || draw != recipe.power())
                clearJob();
            duration = ticks;
            draw = recipe.power();
            firstProduct = recipe.stack(2);
            secondProduct = recipe.stack(3);
            if (commission != null) {
                firstProduct.setCount(firstProduct.getCount() * commission.batches());
                if (!secondProduct.isEmpty()) secondProduct.setCount(secondProduct.getCount() * commission.batches());
            }
        }
    }

    private Reason operatingState(ServerLevel server) {
        if (paused) return Reason.PAUSED;
        if (selected == null) {
            if (!hasProfile) return Reason.NO_AIR;
            if (!product().isEmpty()) return Reason.READY;
            return stack(0).isEmpty() && stack(1).isEmpty() ? Reason.EMPTY : Reason.INCOMPLETE;
        }
        if (!fits(2, firstProduct) || !fits(3, secondProduct)) return Reason.OUTPUT;
        if (station == Station.ATMOSPHERIC_COLLECTOR && !server.isEmptyBlock(worldPosition.above())) return Reason.VENT;
        if (station == Station.CRYOGENIC_COLUMN && !server.getBlockState(worldPosition.above()).is(ModBlocks.REFLUX_HEAD.get()))
            return Reason.HEAD;
        if (station == Station.HEAT_EXCHANGER) {
            var below = worldPosition.below();
            var cold = server.getBlockState(below);
            if (!cold.is(Blocks.ICE) && !cold.is(Blocks.PACKED_ICE) && !cold.is(Blocks.BLUE_ICE)
                    && !cold.getFluidState().isSourceOfType(Fluids.WATER)) return Reason.COOLANT;
        }
        return energy() >= draw ? Reason.RUNNING : Reason.POWER;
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
        resolve(server);
        Reason previous = reason;
        reason = operatingState(server);
        var bank = commission == null && selected != null ? linkedBank() : null;
        if (bank != null && reason == Reason.POWER) {
            bank.powerScan(this);
            if (energy() >= draw) reason = Reason.RUNNING;
        }
        if (reason == Reason.RUNNING && spend(draw)) {
            if (progress == 0) reserved = selected.id().identifier().toString();
            cycleTick = (cycleTick + 1) % 2400;
            if (++progress >= duration) {
                var recipe = selected.value();
                int copies = commission == null ? 1 : commission.batches();
                stack(0).shrink(recipe.feed().count() * copies);
                recipe.additive().ifPresent(ingredient -> stack(1).shrink(ingredient.count() * copies));
                if (bank == null || !bank.fileScan(this, firstProduct, secondProduct)) {
                    add(2, firstProduct);
                    add(3, secondProduct);
                }
                clearJob();
                invalidate = true;
                reason = Reason.READY;
                finish(server);
            }
        }
        update(previous != reason);
    }

    private void finish(ServerLevel server) {
        var exit = worldPosition.getCenter().relative(front(), .46);
        server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .28f,
                station == Station.PRECISION_LATHE ? 1.36f : .85f);
        if (station == Station.HEAT_EXCHANGER || station == Station.CRYOGENIC_COLUMN)
            server.sendParticles(ParticleTypes.CLOUD, exit.x, exit.y + .25, exit.z, 4, .08, .06, .08, .01);
        else if (station == Station.INDUCTION_CRUCIBLE) {
            var center = worldPosition.getCenter();
            server.sendParticles(ParticleTypes.LAVA, center.x, center.y + .39, center.z, 4, .11, .02, .11, .01);
        } else if (station == Station.CIRCUIT_ENGRAVER)
            server.sendParticles(ParticleTypes.END_ROD, exit.x, exit.y, exit.z, 5, .11, .01, .09, .025);
        else if (station == Station.PRECISION_LATHE)
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, exit.x, exit.y, exit.z, 4, .1, .05, .04, .025);
    }

    private float delta(float partial) {
        return level != null && level.isClientSide() && reason == Reason.RUNNING
                ? Math.clamp(level.getGameTime() - sampleTime + partial, 0, 5) : 0;
    }
    public float turns(float partial) { return (cycleTick + delta(partial)) / 20f; }
    public float visualProgress(float partial) {
        return duration > 0 ? Math.min(1, (progress + delta(partial)) / duration) : 0;
    }
    @Override public float statusProgress() { return reason == Reason.READY ? 1 : visualProgress(0); }
    @Override public State statusState() {
        return switch (reason) {
            case RUNNING -> State.WORKING;
            case READY -> State.READY;
            case EMPTY -> State.IDLE;
            default -> State.BLOCKED;
        };
    }
    @Override public Component statusDetail() {
        return reason == Reason.RUNNING ? Component.translatable("gui.quantumindustries.plant.status",
                (int) (100 * statusProgress()), draw) : reason.text();
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            for (int i = 0; i < 4; i++) Block.popResource(server, pos, inventory.removeItemNoUpdate(i));
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (operator != null) out.store("radio_owner", net.minecraft.core.UUIDUtil.CODEC, operator);
        for (int i = 0; i < 4; i++) if (!stack(i).isEmpty()) out.store("slot_" + i, ItemStack.CODEC, stack(i));
        if (commission != null) {
            commission.write(out);
            out.putString("program", program);
        }
        out.putString("job", reserved);
        out.putInt("progress", progress);
        out.putInt("ticks", duration);
        out.putInt("draw", draw);
        out.putInt("cycle", cycleTick);
        out.putInt("piped_nitrogen", pipedNitrogen);
        out.putBoolean("paused", paused);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        operator = in.read("radio_owner", net.minecraft.core.UUIDUtil.CODEC).orElse(null);
        for (int i = 0; i < 4; i++) inventory.getItems().set(i, in.read("slot_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        commission = Commission.read(in);
        program = in.getStringOr("program", "");
        reserved = in.getStringOr("job", "");
        duration = Math.clamp(in.getIntOr("ticks", 0), 0, 12000);
        draw = Math.clamp(in.getIntOr("draw", 0), 0, 64);
        progress = Math.clamp(in.getIntOr("progress", 0), 0, Math.max(0, duration - 1));
        cycleTick = Math.floorMod(in.getIntOr("cycle", 0), 2400);
        pipedNitrogen = Math.clamp(in.getIntOr("piped_nitrogen", 0), 0, 1000);
        paused = in.getBooleanOr("paused", false);
        reason = Reason.values()[Math.clamp(in.getIntOr("display_state", 0), 0, Reason.values().length - 1)];
        sampleTime = in.getLongOr("sampled_at", 0);
        invalidate = true;
        selected = null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.remove("dispatch");
        tag.remove("desk_pos");
        tag.remove("program");
        tag.putInt("display_state", reason.ordinal());
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        return tag;
    }
}
