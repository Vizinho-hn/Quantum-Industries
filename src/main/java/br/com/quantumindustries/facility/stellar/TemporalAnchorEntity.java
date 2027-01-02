package br.com.quantumindustries.facility.stellar;

import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.energy.MachineEnergyPort;
import br.com.quantumindustries.energy.TransferBudget;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import br.com.quantumindustries.orders.QuantumComputer;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.tags.BlockTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** Owner-controlled orbital accelerator. It only ticks blocks in chunks already loaded by the server. */
@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class TemporalAnchorEntity extends BlockEntity implements br.com.quantumindustries.block.entity.EnergyInspectable {
    private static final int CAPACITY = 200_000;
    private static final int ENERGY_RATE = 16_384;
    /** FE for each extra machine tick. */
    private static final int TICK_COST = 32;
    private static final int MAX_EXTRA_PER_ANCHOR = 512;
    private static final int MAX_EXTRA_PER_LEVEL = 2_048;
    private static final long RETRY_TICKS = 20;
    private static final long PULSE_TICKS = 20;
    private static final long TIME_BUDGET_NANOS = 5_000_000;
    private static final int[] WIDTHS = {3, 5, 7, 9};
    private static final int[] MULTIPLIERS = {0, 4, 8, 16};
    private static final java.util.Map<ServerLevel, List<WeakReference<TemporalAnchorEntity>>> ANCHORS = new java.util.WeakHashMap<>();
    private final SimpleEnergyHandler battery = new SimpleEnergyHandler(CAPACITY, ENERGY_RATE, ENERGY_RATE);
    private final MachineEnergyPort port = new MachineEnergyPort(this, battery, () -> true, () -> false,
            new TransferBudget(ENERGY_RATE), this::setChanged);
    private UUID owner;
    private UUID orbit;
    private int widthIndex;
    private int multiplierIndex;
    private boolean active;
    private long retryAt;
    private long pulseAt;

    public TemporalAnchorEntity(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        super(ModBlocks.TEMPORAL_ANCHOR_ENTITY.get(), pos, state);
    }

    @Override public void onLoad() {
        super.onLoad();
        register(this);
    }

    @Override public void setRemoved() {
        unregister(this);
        super.setRemoved();
    }

    public MachineEnergyPort energyPort() { return port; }
    @Override public int energy() { return (int) battery.getAmountAsLong(); }
    @Override public int capacity() { return CAPACITY; }
    @Override public net.minecraft.network.chat.Component inspectTitle() { return getBlockState().getBlock().getName(); }
    @Override public int receiveEnergy(int amount) { return port.receiveNow(amount); }
    @Override public boolean acceptsBatteryDischarge() { return true; }
    private boolean spendEnergy(int amount) {
        if (amount <= 0) return true;
        try (var transaction = Transaction.openRoot()) {
            if (battery.extract(amount, transaction) != amount) return false;
            transaction.commit();
            setChanged();
            return true;
        }
    }
    public boolean ownedBy(UUID player) { return player != null && player.equals(owner); }
    private void changed() {
        setChanged();
        if (level instanceof ServerLevel server) server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }
    public void placeOwner(UUID player) { if (owner == null && player != null) { owner = player; changed(); } }
    public int width() { return WIDTHS[widthIndex]; }
    public int multiplier() { return MULTIPLIERS[multiplierIndex]; }
    public boolean active() { return active; }

    public void connect(ServerLevel server, net.minecraft.server.level.ServerPlayer player,
            net.minecraft.world.item.ItemStack plan) {
        if (!ownedBy(player.getUUID())) { player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("block.quantumindustries.temporal_anchor.private")); return; }
        if (player.isShiftKeyDown()) orbit = null;
        else {
            UUID key = br.com.quantumindustries.relay.OrbitalPlanItem.key(plan);
            if (!br.com.quantumindustries.relay.OrbitalPlanItem.valid(server, plan)
                    || !OrbitalPowerSnapshot.linked(server, key, owner)) {
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("block.quantumindustries.temporal_anchor.invalid"));
                return;
            }
            orbit = key;
        }
        stop();
        changed();
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                orbit == null ? "block.quantumindustries.temporal_anchor.unlinked" : "block.quantumindustries.temporal_anchor.linked"));
    }

    public void adjust(net.minecraft.server.level.ServerPlayer player) {
        if (!ownedBy(player.getUUID())) { player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("block.quantumindustries.temporal_anchor.private")); return; }
        if (player.isShiftKeyDown()) multiplierIndex = (multiplierIndex + 1) % MULTIPLIERS.length;
        else widthIndex = (widthIndex + 1) % WIDTHS.length;
        stop();
        changed();
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("block.quantumindustries.temporal_anchor.settings",
                width(), multiplier() == 0 ? net.minecraft.network.chat.Component.translatable(
                        "block.quantumindustries.temporal_anchor.off") : multiplier() + "x"));
    }

    private void stop() { active = false; retryAt = 0; pulseAt = 0; }

    private static void remember(ServerLevel level, LevelChunk chunk) {
        for (var entity : chunk.getBlockEntities().values()) if (entity instanceof TemporalAnchorEntity anchor) register(anchor);
    }

    private static void register(TemporalAnchorEntity anchor) {
        if (!(anchor.getLevel() instanceof ServerLevel level) || anchor.isRemoved()) return;
        var anchors = ANCHORS.computeIfAbsent(level, ignored -> new ArrayList<>());
        if (anchors.stream().noneMatch(reference -> reference.get() == anchor)) anchors.add(new WeakReference<>(anchor));
    }

    private static void unregister(TemporalAnchorEntity anchor) {
        if (!(anchor.getLevel() instanceof ServerLevel level)) return;
        var anchors = ANCHORS.get(level);
        if (anchors != null) anchors.removeIf(reference -> reference.get() == null || reference.get() == anchor);
    }

    @SubscribeEvent public static void chunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) remember(level, chunk);
    }

    @SubscribeEvent public static void chunkUnloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var anchors = ANCHORS.get(level);
        if (anchors == null) return;
        long chunk = event.getChunk().getPos().pack();
        anchors.removeIf(ref -> {
            var anchor = ref.get();
            return anchor == null || ChunkPos.pack(anchor.worldPosition) == chunk;
        });
    }

    @SubscribeEvent public static void serverStopped(ServerStoppedEvent event) { ANCHORS.clear(); }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        for (var level : event.getServer().getAllLevels()) {
            Set<BlockPos> claimed = new HashSet<>();
            var anchors = ANCHORS.get(level);
            if (anchors == null) continue;
            long started = System.nanoTime();
            int levelBudget = MAX_EXTRA_PER_LEVEL;
            // A machine may place or remove an anchor during its own tick.
            for (var reference : List.copyOf(anchors)) {
                var anchor = reference.get();
                if (anchor == null || anchor.isRemoved() || anchor.getLevel() != level
                        || !level.hasChunkAt(anchor.worldPosition) || level.getBlockEntity(anchor.worldPosition) != anchor) continue;
                int spent = anchor.accelerate(level, claimed, levelBudget, started);
                levelBudget -= spent;
                if (levelBudget <= 0 || System.nanoTime() - started >= TIME_BUDGET_NANOS) break;
            }
            anchors.removeIf(reference -> reference.get() == null || reference.get().isRemoved()
                    || reference.get().getLevel() != level);
        }
    }

    private int accelerate(ServerLevel level, Set<BlockPos> claimed, int levelBudget, long started) {
        if (multiplier() == 0 || orbit == null || owner == null || levelBudget <= 0) { active = false; return 0; }
        long now = level.getGameTime();
        if (!active && now < retryAt) return 0;
        if (!active) retryAt = now + RETRY_TICKS;
        var targets = new ArrayList<BlockPos>();
        boolean work = false;
        int extraBudget = Math.min(MAX_EXTRA_PER_ANCHOR, levelBudget);
        int extras = multiplier() - 1;
        var center = worldPosition;
        int min = -(width() / 2);
        for (int y = -1; y <= 1 && targets.size() * extras < extraBudget; y++)
            for (int x = min; x <= -min && targets.size() * extras < extraBudget; x++)
                for (int z = min; z <= -min && targets.size() * extras < extraBudget; z++) {
                    if (System.nanoTime() - started >= TIME_BUDGET_NANOS) { active = false; return 0; }
                    BlockPos pos = center.offset(x, y, z);
                    if (pos.equals(center) || !level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                            || !level.hasChunkAt(pos)) continue;
                    if (claimed.contains(pos)) continue;
                    var state = level.getBlockState(pos);
                    if (state.is(TemporalAnchorBlock.BLACKLIST) || blocked(level, pos, state)) continue;
                    BlockEntity machine = level.getBlockEntity(pos);
                    if (machine != null && (machine.isRemoved() || machine instanceof Facility || machine instanceof QuantumComputer
                            || machine instanceof TemporalAnchorEntity || machine instanceof br.com.quantumindustries.matter.AtomicBank)) continue;
                    if (machine == null && (!state.is(BlockTags.CROPS) || !state.isRandomlyTicking())) continue;
                    if (machine != null && state.getTicker(level, machine.getType()) == null) continue;
                    work = true;
                    if (machine == null && !randomExtraDue(level, extras)) continue;
                    targets.add(pos.immutable());
                }
        if (!work) { active = false; return 0; }
        // The array is only kept awake while something in range can use the time.
        var power = OrbitalPowerSnapshot.read(level, orbit, owner, true);
        if (!power.online() || multiplier() == 16 && !power.resonant()) { active = false; return 0; }
        if (targets.isEmpty()) { active = true; return 0; }
        int cost = targets.size() * extras * TICK_COST;
        if (energy() < cost) { active = false; return 0; }
        if (now >= pulseAt) {
            if (!OrbitalPowerSnapshot.pulse(level, orbit, owner)) { active = false; return 0; }
            pulseAt = now + PULSE_TICKS;
        }
        // Claimed only once paid for, so an idle anchor never blocks a working one.
        claimed.addAll(targets);
        active = true;
        int used = 0;
        for (var pos : targets) {
            var state = level.getBlockState(pos);
            if (blocked(level, pos, state) || !level.hasChunkAt(pos)) continue;
            var machine = level.getBlockEntity(pos);
            if (machine == null) {
                if (System.nanoTime() - started < TIME_BUDGET_NANOS && spendEnergy(extras * TICK_COST)) {
                    state.randomTick(level, pos, level.getRandom());
                    used += extras;
                }
                continue;
            }
            BlockEntityTicker<BlockEntity> ticker = (BlockEntityTicker<BlockEntity>) state.getTicker(level, machine.getType());
            for (int i = 0; i < extras; i++) {
                if (System.nanoTime() - started >= TIME_BUDGET_NANOS || !level.hasChunkAt(pos)
                        || level.getBlockEntity(pos) != machine || machine.isRemoved()) break;
                if (!spendEnergy(TICK_COST)) { active = false; break; }
                ticker.tick(level, pos, state, machine);
                used++;
            }
            if (!active) break;
        }
        return used;
    }

    private static boolean randomExtraDue(ServerLevel level, int extras) {
        int randomTickSpeed = level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
        if (randomTickSpeed <= 0) return false;
        return level.getRandom().nextFloat() < Math.min(1f, (float) randomTickSpeed * extras / 4096f);
    }

    private static boolean blocked(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        if (state.is(Blocks.MOVING_PISTON) || state.is(Blocks.PISTON_HEAD) || state.is(Blocks.SPAWNER)
                || state.is(Blocks.NETHER_PORTAL) || state.is(Blocks.END_PORTAL) || state.is(Blocks.END_GATEWAY)) return true;
        if (level.getBlockEntity(pos) instanceof Facility || level.getBlockEntity(pos) instanceof QuantumComputer
                || level.getBlockEntity(pos) instanceof TemporalAnchorEntity
                // Storage and wiring gain nothing from extra ticks, and their transfer limit is counted per game tick.
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.CopperCableBlockEntity
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.GridBatteryBlockEntity
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.block.entity.LoadRelayBlockEntity
                || level.getBlockEntity(pos) instanceof br.com.quantumindustries.matter.AtomicBank) return true;
        return false;
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        if (orbit != null) out.store("orbit", UUIDUtil.CODEC, orbit);
        out.putInt("width_index", widthIndex);
        out.putInt("multiplier_index", multiplierIndex);
        out.putInt("stored_fe", energy());
        out.putBoolean("active", active);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        orbit = in.read("orbit", UUIDUtil.CODEC).orElse(null);
        widthIndex = Math.clamp(in.getIntOr("width_index", 0), 0, WIDTHS.length - 1);
        multiplierIndex = Math.clamp(in.getIntOr("multiplier_index", 0), 0, MULTIPLIERS.length - 1);
        battery.set(Math.clamp(in.getIntOr("stored_fe", 0), 0, CAPACITY));
        active = in.getBooleanOr("active", false);
        retryAt = pulseAt = 0;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = new CompoundTag();
        tag.putInt("width_index", widthIndex);
        tag.putInt("multiplier_index", multiplierIndex);
        tag.putInt("stored_fe", energy());
        tag.putBoolean("active", active);
        return tag;
    }
}
