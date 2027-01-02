package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.EnergyInspectable;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.CableNetwork;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.production.ProductionPort;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** Resources live in the hatch, including any gas left after partially emptying a cylinder. */
public final class ServiceHatch extends BlockEntity implements ProductionPort, EnergyInspectable, MachineStatusInspectable {
    public static final int WATER_CAPACITY = WaterFeed.CAPACITY;
    public static final int CAPACITY = 64000, RATE = 4096, CYLINDER = 1000, PIPED_GAS_CAPACITY = 16_000;
    /** Reactors deliver on another scale. Their outlets grow with them, so a pulse fills the same share as before. */
    public static final int REACTOR_SCALE = 256, OUTLET_CAPACITY = CAPACITY * REACTOR_SCALE, OUTLET_RATE = 512 * REACTOR_SCALE;
    private final HatchBlock.Type type;
    private final SimpleEnergyHandler store;
    private final MachineEnergyPort terminal;
    private final TransferBudget budget;
    private final WaterFeed water;
    private final ResourceHandler<ItemResource> slots;
    private UUID owner;
    private ItemStack feed = ItemStack.EMPTY, product = ItemStack.EMPTY;
    private int gas, signal = -1;
    private boolean dirty;

    public ServiceHatch(BlockPos pos, BlockState state) {
        super(ModBlocks.HATCH_ENTITY.get(), pos, state);
        type = ((HatchBlock) state.getBlock()).type();
        int rate = type == FE_OUTLET ? OUTLET_RATE : RATE;
        store = new SimpleEnergyHandler(type == FE_OUTLET ? OUTLET_CAPACITY : CAPACITY, rate, rate);
        water = type == WATER_INLET ? new WaterFeed(this, this::dirty) : null;
        budget = type.power() ? new TransferBudget(rate) : null;
        terminal = type.power() ? new MachineEnergyPort(this, store, () -> type == FE_INLET,
                () -> type == FE_OUTLET, budget, this::dirty) : null;
        ResourceHandler<ItemResource> input = type.input()
                ? new MachineItemSlot(this, () -> feed, stack -> feed = stack, this::accepts, inputLimit(), before -> dirty()) : null;
        ResourceHandler<ItemResource> output = type.output()
                ? new MachineItemSlot(this, () -> product, stack -> product = stack, null, 64, before -> dirty()) : null;
        slots = input == null ? output : output == null ? input : new CombinedResourceHandler<>(input, output);
    }

    public HatchBlock.Type type() { return type; }
    public Direction face() { return getBlockState().getValue(HORIZONTAL_FACING); }
    public boolean ownedBy(UUID user) { return user != null && user.equals(owner); }
    public boolean accessible(UUID user) { return user != null && (owner == null || user.equals(owner)); }
    public void assign(UUID user) { if (owner == null) { owner = user; dirty(); } }
    public int comparator() {
        if (water != null) return fill(water(), WaterFeed.CAPACITY);
        if (type.power()) return fill(energy(), capacity());
        if (type == ORBITAL_RECEIVER) return fill(feed.getCount(), inputLimit());
        if (type == CRYOGENIC_INLET) return fill(coolant(), 64 * CYLINDER);
        var stack = type.input() ? feed : product;
        return stack.isEmpty() ? 0 : fill(stack.getCount(), stack.getMaxStackSize());
    }
    private static int fill(int value, int max) { return value > 0 ? Math.min(15, 1 + 14 * value / max) : 0; }
    @Override public Component inspectTitle() { return statusTitle(); }
    @Override public Component inspectDetail() { return statusDetail(); }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() { return comparator() > 0 ? State.READY : State.IDLE; }
    @Override public float statusProgress() { return comparator() / 15f; }
    @Override public Component statusDetail() {
        if (type == ORBITAL_RECEIVER)
            return Facility.tr("orbit.lot", feed.getCount(), inputLimit(), OrbitalPanel.lot(feed));
        if (type == DRY_CASK) return Facility.tr("nuclear.cask", feed.getCount(), 64);
        if (water != null) return Facility.tr("water.level", water(), WaterFeed.CAPACITY);
        if (type == STOCK_READER) return br.com.quantumindustries.orders.FactoryReport.tr("reader");
        if (type.power()) return Component.literal(Facility.grouped(energy()) + " / " + Facility.grouped(capacity()) + " FE");
        if (type == CRYOGENIC_INLET) return Facility.tr("nitrogen", coolant(), product.getCount());
        var stack = type.input() ? feed : product;
        return stack.isEmpty() ? Facility.tr("empty") : Component.literal(stack.getCount() + " × ").append(stack.getHoverName());
    }

    public int water() { return water == null ? 0 : water.amount(); }
    public ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> fluid(Direction side) {
        return water == null ? null : water.inlet(side);
    }
    boolean consumeWater(int amount) { return water != null && water.consume(amount); }

    public EnergyHandler electric(Direction direction) { return direction == null || direction == face() ? terminal : null; }
    @Override public int capacity() { return type.power() ? (int) store.getCapacityAsLong() : 0; }
    @Override public int energy() { return (int) store.getAmountAsLong(); }
    @Override public boolean acceptsBatteryDischarge() { return type == FE_INLET; }
    @Override public int receiveEnergy(int amount) { return type == FE_INLET ? terminal.receiveNow(amount) : 0; }
    @Override public int extractEnergy(int amount) { return type.power() && type != FE_INLET ? terminal.extractNow(amount) : 0; }

    /** The collector has its own local input buffer. It never exports into a cable. */
    int collect(int amount) {
        if (!usable() || type != FE_INLET || amount <= 0) return 0;
        int n = Math.min(amount, capacity() - energy());
        if (n > 0) {
            store.set(energy() + n);
            dirty();
        }
        return n;
    }
    boolean draw(int amount) {
        if (!usable() || type != FE_INLET || amount < 0 || amount > energy()) return false;
        store.set(energy() - amount);
        dirty();
        return true;
    }
    boolean deposit(int amount) {
        if (!usable() || !type.power() || type == FE_INLET || amount < 0 || amount > capacity() - energy()) return false;
        store.set(energy() + amount);
        dirty();
        return true;
    }

    private boolean usable() { return level instanceof ServerLevel && !isRemoved(); }
    private int inputLimit() { return type == ORBITAL_RECEIVER ? 8 : 64; }
    private boolean accepts(ItemStack stack) {
        if (type == ORBITAL_RECEIVER) return stack.is(ModItems.CALIBRATED_PANEL.get());
        if (stack.isEmpty() || !type.input() || !ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()))) return false;
        if (type == DRY_CASK) return stack.is(ModItems.SPENT_BUNDLE.get());
        return type == MATERIAL_INLET || type == CRYOGENIC_INLET && stack.is(ModItems.NITROGEN_CYLINDER.get());
    }
    private static boolean room(ItemStack stock, ItemStack more) {
        return !more.isEmpty() && (stock.isEmpty() || ItemStack.isSameItemSameComponents(stock, more))
                && stock.getCount() <= more.getMaxStackSize() - more.getCount();
    }
    public ResourceHandler<ItemResource> items(Direction side) {
        return side == null || side == face() ? slots : null;
    }
    @Override public ConnectionMode itemMode(Direction side) {
        if (items(side) == null) return ConnectionMode.NONE;
        return type.input() && type.output() ? ConnectionMode.AUTO : type.input() ? ConnectionMode.PULL : ConnectionMode.PUSH;
    }
    @Override public boolean canSupply(ItemStack stack) {
        return usable() && accepts(stack) && feed.getCount() < inputLimit() && room(feed, stack.copyWithCount(1));
    }
    @Override public boolean supply(ItemStack stack) {
        if (!canSupply(stack)) return false;
        int n = Math.min(stack.getCount(), Math.min(stack.getMaxStackSize(), inputLimit()) - feed.getCount());
        if (feed.isEmpty()) feed = stack.split(n);
        else { feed.grow(n); stack.shrink(n); }
        dirty();
        return true;
    }
    public ItemStack stock() { return feed.copy(); }
    ItemStack pull(int count) {
        if (!usable() || count <= 0 || feed.getCount() < count) return ItemStack.EMPTY;
        var taken = feed.split(count);
        dirty();
        return taken;
    }
    public boolean fits(ItemStack result) { return usable() && type.output() && room(product, result); }
    boolean put(ItemStack result) {
        if (!fits(result)) return false;
        if (product.isEmpty()) product = result.copy();
        else product.grow(result.getCount());
        dirty();
        return true;
    }
    @Override public ItemStack product() { return product.copy(); }
    @Override public ItemStack takeProduct(int limit) {
        if (!usable() || product.isEmpty() || limit <= 0) return ItemStack.EMPTY;
        var taken = product.split(limit);
        dirty();
        return taken;
    }

    public int coolant() { return type == CRYOGENIC_INLET ? gas + CYLINDER * feed.getCount() : 0; }
    public boolean available(int amount) {
        if (!usable() || type != CRYOGENIC_INLET || amount < 0 || amount > PIPED_GAS_CAPACITY) return false;
        // A payment opens at most one cylinder.
        return gas >= amount || gas + CYLINDER >= amount && feed.is(ModItems.NITROGEN_CYLINDER.get()) && fits(new ItemStack(ModItems.EMPTY_CYLINDER.get()));
    }
    public int receiveGas(br.com.quantumindustries.gas.IndustrialGas resource, int offer, Direction face, int sourceKpa) {
        if (!usable() || type != CRYOGENIC_INLET || resource != br.com.quantumindustries.gas.IndustrialGas.NITROGEN
                || (face != null && face != face()) || offer <= 0) return 0;
        int accepted = Math.min(offer, Math.max(0, PIPED_GAS_CAPACITY - gas));
        if (accepted > 0) {
            gas += accepted;
            dirty();
        }
        return accepted;
    }
    boolean cool(int amount) { return cool(amount, this); }
    boolean available(int amount, ServiceHatch outlet) {
        if (outlet == this) return available(amount);
        return usable() && type == CRYOGENIC_INLET && amount >= 0 && amount <= CYLINDER
                && outlet != null && outlet.type == COOLANT_RETURN && outlet.usable()
                && (gas >= amount || feed.is(ModItems.NITROGEN_CYLINDER.get())
                && outlet.fits(new ItemStack(ModItems.EMPTY_CYLINDER.get())));
    }
    boolean cool(int amount, ServiceHatch outlet) {
        if (!available(amount, outlet)) return false;
        if (gas < amount) {
            feed.shrink(1);
            outlet.put(new ItemStack(ModItems.EMPTY_CYLINDER.get()));
            gas += CYLINDER;
        }
        gas -= amount;
        dirty();
        return true;
    }

    /** Puts one drained cylinder back, using an empty one left here by the filling. */
    boolean reclaim() {
        if (!usable() || type != CRYOGENIC_INLET || !product.is(ModItems.EMPTY_CYLINDER.get())
                || !canSupply(new ItemStack(ModItems.NITROGEN_CYLINDER.get()))) return false;
        product.shrink(1);
        return supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get()));
    }

    public void touch(ServerPlayer user, ItemStack held) {
        if (!usable() || user.level() != level || user.isSpectator() || !user.mayBuild() || !accessible(user.getUUID())
                || !user.level().mayInteract(user, worldPosition) || user.distanceToSqr(worldPosition.getCenter()) > 64) return;
        assign(user.getUUID());
        if (!held.isEmpty()) supply(user.getAbilities().instabuild ? held.copy() : held);
        else if (!product.isEmpty()) user.getInventory().placeItemBackInInventory(takeProduct(64));
        else if (user.isShiftKeyDown() && !feed.isEmpty()) user.getInventory().placeItemBackInInventory(pull(feed.getCount()));
        user.sendOverlayMessage(statusDetail());
    }

    // Only adjacent, opposed ports placed by the same operator can transfer without a pipe.
    private void storeBundle(ServerLevel server) {
        var adjacent = worldPosition.relative(face());
        if (owner == null || !server.hasChunkAt(adjacent) || !server.isPositionEntityTicking(adjacent)
                || !(server.getBlockEntity(adjacent) instanceof ServiceHatch source)
                || source.type != MATERIAL_OUTLET || !source.ownedBy(owner) || source.face() != face().getOpposite()
                || !canSupply(source.product)) return;
        var fuel = source.takeProduct(1);
        if (!fuel.isEmpty() && !supply(fuel)) source.put(fuel);
    }
    private void dirty() { setChanged(); dirty = true; }
    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (type == DRY_CASK && server.getGameTime() % 10 == 0) storeBundle(server);
        if (type == FE_OUTLET && energy() > 0) {
            CableNetwork.transfer(server, worldPosition, this::energy, this::extractEnergy, budget.extractRemaining(server.getGameTime()));
            if (energy() > 0) HomeGrid.send(server, owner, this, budget.extractRemaining(server.getGameTime()));
        }
        if (dirty && (server.getGameTime() + worldPosition.asLong()) % 5 == 0) {
            dirty = false;
            int current = comparator();
            if (current != signal) {
                signal = current;
                server.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
    @Override public void onLoad() {
        super.onLoad();
        if (type.power() && level instanceof ServerLevel server) CableNetwork.invalidate(server);
    }
    @Override public void setRemoved() {
        if (type.power() && level instanceof ServerLevel server) CableNetwork.invalidate(server);
        super.setRemoved();
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            if (!feed.isEmpty()) Block.popResource(server, pos, feed);
            if (!product.isEmpty()) Block.popResource(server, pos, product);
            feed = product = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        if (!feed.isEmpty()) out.store("feed", ItemStack.CODEC, feed);
        if (!product.isEmpty()) out.store("out", ItemStack.CODEC, product);
        out.putInt("energy", energy());
        out.putInt("gas", gas);
        if (water != null) water.save(out);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        if (water != null) water.load(in);
        feed = in.read("feed", ItemStack.CODEC).filter(this::accepts).orElse(ItemStack.EMPTY);
        if (feed.getCount() > inputLimit()) feed.setCount(inputLimit());
        product = type.output() ? in.read("out", ItemStack.CODEC).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        store.set(Math.clamp(in.getIntOr("energy", 0), 0, capacity()));
        gas = type == CRYOGENIC_INLET ? Math.clamp(in.getIntOr("gas", 0), 0, PIPED_GAS_CAPACITY) : 0;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = saveCustomOnly(registry);
        tag.remove("owner");
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
