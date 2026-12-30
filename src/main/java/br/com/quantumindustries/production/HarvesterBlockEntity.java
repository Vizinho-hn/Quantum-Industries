package br.com.quantumindustries.production;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.item.MechanicalScytheItem;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * An arm that sweeps the crops around it. Only ripe plants are cut, and each one is sown again with its own seed.
 * Organic residue ages a growing plant by one step, so the yield still depends on the field and on daylight.
 */
public final class HarvesterBlockEntity extends RotationalBlockEntity implements ProductionPort, MachineStatusInspectable {
    public static final int RADIUS = 4, SLOTS = 9, SYNC = 4, LOAD = 6;
    /** Work units are ticks at rated speed. A faster shaft covers more ground in the same time. */
    private static final double SKIM = 1.5, COMPOST = 6, HARVEST = 12;
    private record Cell(int x, int z, float degrees) {}
    private static final List<Cell> FIELD = field();

    private final SimpleContainer store = new SimpleContainer(SLOTS);
    private ItemStack residue = ItemStack.EMPTY;
    private UUID owner;
    private String ownerName = "";
    private int cursor, plants, cut, lastPlants, lastCut;
    private double work;
    private boolean turning, full;
    private long sampledAt;
    private final ResourceHandler<ItemResource> items = handler();

    public HarvesterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.HARVESTER_ENTITY.get(), pos, state);
    }

    private static List<Cell> field() {
        var cells = new ArrayList<Cell>();
        for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
            if (x == 0 && z == 0) continue;
            cells.add(new Cell(x, z, (float) ((Math.toDegrees(Math.atan2(z, x)) + 360) % 360)));
        }
        cells.sort(Comparator.comparingDouble(Cell::degrees).thenComparingInt(c -> c.x * c.x + c.z * c.z));
        return List.copyOf(cells);
    }
    @SuppressWarnings("unchecked")
    private ResourceHandler<ItemResource> handler() {
        var slots = new ResourceHandler[SLOTS + 1];
        slots[0] = new MachineItemSlot(this, () -> residue, s -> residue = s, HarvesterBlockEntity::fertilizer, 64, before -> refresh());
        for (int i = 0; i < SLOTS; i++) {
            int slot = i;
            slots[i + 1] = new MachineItemSlot(this, () -> store.getItem(slot), s -> store.getItems().set(slot, s),
                    null, 64, before -> refresh());
        }
        return new CombinedResourceHandler<ItemResource>(slots);
    }

    private Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    @Override public Direction.Axis axle() { return front().getAxis(); }
    @Override public boolean connectsMechanical(Direction face) { return face == front().getOpposite(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return 3.4; }
    @Override public int requestedLoad() { return full ? 0 : LOAD; }

    /** The arm covers the top and the shaft enters at the back. Tubes may use the remaining faces both ways. */
    @Override public ConnectionMode itemMode(Direction face) {
        return face == Direction.UP || face == front().getOpposite() ? ConnectionMode.NONE : ConnectionMode.AUTO;
    }
    public ResourceHandler<ItemResource> port(Direction face) {
        return itemMode(face) == ConnectionMode.NONE ? null : items;
    }
    public static boolean fertilizer(ItemStack stack) {
        return ItemStack.isSameItemSameComponents(stack, new ItemStack(ModItems.ORGANIC_RESIDUE.get()));
    }
    @Override public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && fertilizer(stack) && residue.getCount() < stack.getMaxStackSize();
    }
    @Override public boolean supply(ItemStack stack) {
        if (!canSupply(stack)) return false;
        int moved = Math.min(stack.getCount(), stack.getMaxStackSize() - residue.getCount());
        if (residue.isEmpty()) residue = stack.copyWithCount(moved);
        else residue.grow(moved);
        stack.shrink(moved);
        refresh();
        return true;
    }
    public int residue() { return residue.getCount(); }
    @Override public ItemStack product() {
        for (int i = 0; i < SLOTS; i++) if (!store.getItem(i).isEmpty()) return store.getItem(i);
        return ItemStack.EMPTY;
    }
    @Override public ItemStack takeProduct(int limit) { return takeMatching(limit, stack -> true); }
    /** Every kind of produce is offered, so a filtered tube is never stuck behind another crop. */
    @Override public ItemStack takeMatching(int limit, java.util.function.Predicate<ItemStack> accepted) {
        if (!(level instanceof ServerLevel) || limit < 1) return ItemStack.EMPTY;
        for (int i = 0; i < SLOTS; i++) {
            var stack = store.getItem(i);
            if (stack.isEmpty() || !accepted.test(stack.copyWithCount(Math.min(limit, stack.getCount())))) continue;
            var taken = stack.split(limit);
            refresh();
            return taken;
        }
        return ItemStack.EMPTY;
    }

    public void assign(ServerPlayer player) {
        owner = player.getUUID();
        ownerName = player.getGameProfile().name();
        setChanged();
    }

    private BlockPos target() {
        var cell = FIELD.get(cursor);
        return worldPosition.offset(cell.x, 0, cell.z);
    }
    private static boolean growing(BlockState state) {
        return state.is(MechanicalScytheItem.CROPS) && state.getBlock() instanceof CropBlock;
    }
    private double cost(ServerLevel server) {
        var pos = target();
        if (!server.hasChunkAt(pos)) return SKIM;
        var state = server.getBlockState(pos);
        if (!growing(state)) return SKIM;
        return MechanicalScytheItem.canHarvest(state) ? HARVEST : residue.isEmpty() ? SKIM : COMPOST;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        tickTransmission();
        boolean before = turning;
        turning = false;
        if (!full && owner != null && KineticNetworkManager.snapshot(server, worldPosition).powered()) {
            double rate = KineticNetworkManager.claimLoadWork(server, worldPosition)
                    / (LOAD * RATED_SPEED * KineticNetworkManager.STEP_SECONDS);
            if (rate > 0) {
                turning = true;
                // Stored work never exceeds one cut, so an idle field cannot build up a burst.
                work = Math.min(work + rate, HARVEST + rate);
                for (double price; !full && work >= (price = cost(server)); ) {
                    work -= price;
                    visit(server);
                    if (full) break;
                    if (++cursor == FIELD.size()) {
                        cursor = 0;
                        lastPlants = plants;
                        lastCut = cut;
                        plants = cut = 0;
                    }
                }
                setChanged();
            }
        }
        if (before != turning || turning && server.getGameTime() % SYNC == 0)
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void visit(ServerLevel server) {
        var pos = target();
        if (!server.hasChunkAt(pos)) return;
        var state = server.getBlockState(pos);
        if (!growing(state)) return;
        plants++;
        boolean ripe = MechanicalScytheItem.canHarvest(state);
        if (!ripe && residue.isEmpty()) return;
        var crop = (CropBlock) state.getBlock();
        // Land claims and spawn protection see the player who placed the machine.
        var farmer = FakePlayerFactory.get(server, new GameProfile(owner, ownerName));
        if (!server.mayInteract(farmer, pos)
                || NeoForge.EVENT_BUS.post(new BreakBlockEvent(server, pos, state, farmer)).isCanceled()) return;
        if (!ripe) {
            residue.shrink(1);
            server.setBlock(pos, crop.getStateForAge(crop.getAge(state) + 1), Block.UPDATE_CLIENTS);
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + .5, pos.getY() + .4, pos.getZ() + .5, 3, .25, .2, .25, 0);
            return;
        }
        var drops = new ArrayList<ItemStack>();
        for (var drop : Block.getDrops(state, server, pos, null)) if (!drop.isEmpty()) drops.add(drop.copy());
        var seed = state.getCloneItemStack(server, pos, false);
        if (!sow(drops, seed)) return;
        if (!stow(drops)) {
            full = true;
            return;
        }
        cut++;
        server.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        server.setBlock(pos, crop.getStateForAge(0), Block.UPDATE_CLIENTS);
    }
    /** One seed of the harvest goes back to the ground. A plant that gives none is left standing. */
    private static boolean sow(List<ItemStack> drops, ItemStack seed) {
        for (var drop : drops) if (ItemStack.isSameItem(drop, seed)) {
            drop.shrink(1);
            return true;
        }
        return false;
    }
    /** All or nothing, so a full store never destroys part of a harvest. */
    private boolean stow(List<ItemStack> drops) {
        var next = new ArrayList<ItemStack>();
        for (int i = 0; i < SLOTS; i++) next.add(store.getItem(i).copy());
        for (var drop : drops) {
            int left = drop.getCount();
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < SLOTS && left > 0; i++) {
                var slot = next.get(i);
                if (pass == 0 ? slot.isEmpty() || !ItemStack.isSameItemSameComponents(slot, drop) : !slot.isEmpty()) continue;
                int moved = Math.min(left, drop.getMaxStackSize() - slot.getCount());
                if (moved <= 0) continue;
                if (slot.isEmpty()) next.set(i, drop.copyWithCount(moved));
                else slot.grow(moved);
                left -= moved;
            }
            if (left > 0) return false;
        }
        for (int i = 0; i < SLOTS; i++) store.getItems().set(i, next.get(i));
        return true;
    }

    private void refresh() {
        if (!(level instanceof ServerLevel server)) return;
        full = false;
        setChanged();
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Direction of the arm in degrees from the east, clockwise when seen from above. */
    public float heading() {
        float from = FIELD.get(cursor).degrees, to = cursor + 1 == FIELD.size() ? 360 : FIELD.get(cursor + 1).degrees;
        return from + (to - from) * (float) Math.clamp(work / HARVEST, 0, 1);
    }
    public long sampledAt() { return sampledAt; }
    public boolean turning() { return turning; }
    /** Plants seen and cut in the last complete turn. */
    public int lastPlants() { return lastPlants; }
    public int lastCut() { return lastCut; }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.quantumindustries.harvester." + key, args);
    }
    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() {
        return full ? State.BLOCKED : turning ? State.WORKING : product().isEmpty() ? State.IDLE : State.READY;
    }
    @Override public float statusProgress() { return heading() / 360; }
    @Override public Component statusDetail() {
        if (full) return text("full");
        if (!turning) return text("shaft");
        if (Math.max(plants, lastPlants) == 0) return text("sow", RADIUS);
        return text("field", Math.max(plants, lastPlants), lastCut, residue.getCount());
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            for (int i = 0; i < SLOTS; i++) Block.popResource(server, pos, store.removeItemNoUpdate(i));
            Block.popResource(server, pos, residue);
            residue = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) {
            out.store("owner", UUIDUtil.CODEC, owner);
            out.putString("owner_name", ownerName);
        }
        for (int i = 0; i < SLOTS; i++) if (!store.getItem(i).isEmpty()) out.store("slot_" + i, ItemStack.CODEC, store.getItem(i));
        if (!residue.isEmpty()) out.store("residue", ItemStack.CODEC, residue);
        out.putInt("cell", cursor);
        out.putDouble("work", work);
        out.putInt("plants", plants);
        out.putInt("cut", cut);
        out.putInt("last_plants", lastPlants);
        out.putInt("last_cut", lastCut);
        out.putBoolean("full", full);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = in.getStringOr("owner_name", "");
        for (int i = 0; i < SLOTS; i++) store.getItems().set(i, in.read("slot_" + i, ItemStack.CODEC).orElse(ItemStack.EMPTY));
        residue = in.read("residue", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        cursor = Math.clamp(in.getIntOr("cell", 0), 0, FIELD.size() - 1);
        double saved = in.getDoubleOr("work", 0);
        work = Double.isFinite(saved) ? Math.clamp(saved, 0, HARVEST) : 0;
        plants = in.getIntOr("plants", 0);
        cut = in.getIntOr("cut", 0);
        lastPlants = in.getIntOr("last_plants", 0);
        lastCut = in.getIntOr("last_cut", 0);
        full = in.getBooleanOr("full", false);
        turning = in.getBooleanOr("turning", false);
        sampledAt = in.getLongOr("sampled_at", 0);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        tag.putBoolean("turning", turning);
        return tag;
    }
}
