package br.com.quantumindustries.origin;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModSounds;
import br.com.quantumindustries.production.PoweredMachine;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.origin.ObservatoryBlock.tr;

/** One physical socket, one conversion. Interrupted observations retain their compass and earned progress. */
public final class OriginBeacon extends PoweredMachine {
    public static final int CAPACITY = 16000, RATE = 128, TICKS = 300, WORK = 40, UPKEEP = 2;
    public enum Phase {
        EMPTY, FRAME, DAY, RAIN, LOW, ALIGN, TRANSMIT, REPLY, SHINING;
        boolean active() { return this == ALIGN || this == TRANSMIT || this == REPLY; }
        Component text() { return tr("phase." + name().toLowerCase(Locale.ROOT)); }
    }
    private ItemStack socket = ItemStack.EMPTY;
    private UUID keeper;
    private int elapsed, samples, stands, signal, nextScan;
    private Phase phase = Phase.EMPTY;
    private SkyArray.Survey survey;
    private long syncTick;

    public OriginBeacon(BlockPos pos, BlockState state) {
        super(ModBlocks.ORIGIN_BEACON_ENTITY.get(), pos, state, CAPACITY, RATE);
    }
    public int elapsed() { return elapsed; }
    public boolean waiting() { return socket.is(ModItems.STELLAR_COMPASS.get()); }
    public boolean litStar() { return socket.is(ModItems.ORIGIN_STAR.get()); }
    public int samples() { return samples; }
    public int stands() { return stands; }
    public Phase phase() { return phase; }
    public int signal() { return signal; }
    public boolean observing() { return phase.active(); }
    public float position(float partial) {
        if (!observing() || level == null || !level.isClientSide()) return elapsed;
        return Math.min(TICKS, elapsed + Math.clamp(level.getGameTime() - syncTick + partial, 0, 6));
    }
    public ItemStack display() {
        if (waiting()) return new ItemStack(ModItems.STELLAR_COMPASS.get());
        return litStar() ? new ItemStack(ModItems.ORIGIN_STAR.get()) : ItemStack.EMPTY;
    }
    @Override public float statusProgress() { return elapsed / (float) TICKS; }
    @Override public State statusState() {
        if (socket.isEmpty()) return State.IDLE;
        if (observing()) return State.WORKING;
        return phase == Phase.SHINING ? State.READY : State.BLOCKED;
    }
    @Override public Component statusDetail() {
        if (phase == Phase.FRAME && survey != null) return survey.reason();
        if (phase.active()) return tr("progress", phase.text(), elapsed / 3, (TICKS - elapsed) * WORK);
        return phase.text();
    }
    void touch(ServerPlayer player, ItemStack hand) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        boolean remove = hand.isEmpty() && player.isShiftKeyDown();
        if (remove && !socket.isEmpty()) {
            if (keeper != null && !keeper.equals(player.getUUID())) {
                player.sendOverlayMessage(tr("private"));
                return;
            }
            var item = socket;
            socket = ItemStack.EMPTY;
            elapsed = 0;
            keeper = null;
            player.getInventory().placeItemBackInInventory(item);
            refresh(server);
            return;
        }
        if (!hand.isEmpty() && socket.isEmpty()) {
            if (!(hand.is(ModItems.STELLAR_COMPASS.get()) || hand.is(ModItems.ORIGIN_STAR.get()))
                    || !ItemStack.isSameItemSameComponents(hand, new ItemStack(hand.getItem()))) {
                player.sendOverlayMessage(tr("socket"));
                return;
            }
            keeper = player.getUUID();
            socket = hand.copyWithCount(1);
            hand.consume(1, player);
            elapsed = litStar() ? TICKS : 0;
            refresh(server);
            server.playSound(null, worldPosition, ModSounds.ORIGIN_SIGNAL.get(), SoundSource.BLOCKS, .75f, 1.65f);
        }
        if (socket.isEmpty()) {
            SkyArray.mark(server, worldPosition, player);
            return;
        }
        player.sendOverlayMessage(tr("meter", statusDetail(), energy()));
        if (litStar()) player.sendSystemMessage(tr("retrieve").withStyle(ChatFormatting.AQUA));
    }
    private Phase evaluate(ServerLevel server) {
        survey = SkyArray.inspect(server, worldPosition);
        stands = survey.stands();
        samples = survey.samples();
        if (!survey.intact()) return Phase.FRAME;
        if (socket.isEmpty()) return Phase.EMPTY;
        if (!waiting() && !litStar()) return Phase.EMPTY;
        if (litStar()) return energy() >= UPKEEP ? Phase.SHINING : Phase.LOW;
        if (!SkyArray.dark(server)) return Phase.DAY;
        if (server.isRaining() || server.isThundering()) return Phase.RAIN;
        if (energy() < WORK) return Phase.LOW;
        return elapsed < 80 ? Phase.ALIGN : elapsed < 200 ? Phase.TRANSMIT : Phase.REPLY;
    }
    private void refresh(ServerLevel server) {
        phase = evaluate(server);
        nextScan = 0;
        changed();
        publish(server, true);
    }
    private void publish(ServerLevel server, boolean force) {
        int value = litStar() ? 15 : socket.isEmpty() ? 0 : 1 + elapsed * 14 / TICKS;
        if (force || value != signal) {
            boolean notify = value != signal;
            signal = value;
            ObservatoryBlock.lamp(server, worldPosition, observing() || phase == Phase.SHINING, notify);
        }
        update(force);
    }
    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (nextScan-- > 0) {
            update(false);
            return;
        }
        Phase old = phase;
        int previous = samples, frame = stands;
        phase = evaluate(server);
        if (observing()) {
            if (elapsed == 0 || elapsed == 80 || elapsed == 200)
                server.playSound(null, worldPosition, ModSounds.ORIGIN_ALIGN.get(), SoundSource.BLOCKS,
                        .8f, elapsed == 0 ? .8f : elapsed == 80 ? 1f : 1.25f);
            if (spend(WORK) && ++elapsed == TICKS) answer(server);
        } else if (phase == Phase.SHINING) {
            if (spend(UPKEEP) && Math.floorMod(server.getGameTime() + worldPosition.asLong(), 80) == 0) sustain(server);
        } else nextScan = socket.isEmpty() ? 19 : 4;
        publish(server, phase != old || samples != previous || frame != stands);
    }
    private void answer(ServerLevel server) {
        // Replace the deposited compass in its own slot. The light show never spawns a drop.
        socket = new ItemStack(ModItems.ORIGIN_STAR.get());
        phase = energy() >= UPKEEP ? Phase.SHINING : Phase.LOW;
        changed();
        server.playSound(null, worldPosition, ModSounds.ORIGIN_RETURN.get(), SoundSource.BLOCKS, 1.55f, 1f);
        var point = worldPosition.getCenter().add(0, 1.5, 0);
        server.sendParticles(ParticleTypes.END_ROD, point.x, point.y, point.z, 45, .56, .24, .56, .12);
        for (var player : server.players()) {
            if (player.distanceToSqr(point) > 40 * 40 || player.isSpectator()) continue;
            player.sendOverlayMessage(tr("answer").withStyle(ChatFormatting.GOLD));
            player.sendSystemMessage(tr("log.1").withStyle(ChatFormatting.AQUA));
            player.sendSystemMessage(tr("log.2").withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(tr("log.3").withStyle(ChatFormatting.GOLD));
        }
    }
    private void sustain(ServerLevel server) {
        for (var player : server.players()) {
            if (player.isSpectator() || !player.isAlive() || player.distanceToSqr(worldPosition.getCenter()) > 24 * 24) continue;
            player.addEffect(new MobEffectInstance(MobEffects.HASTE, 160, 0, true, false, true));
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 340, 0, true, false, true));
        }
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !socket.isEmpty()) {
            var item = socket;
            socket = ItemStack.EMPTY;
            Block.popResource(server, pos, item);
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!socket.isEmpty()) out.store("socket", ItemStack.CODEC, socket);
        if (keeper != null) out.putString("keeper", keeper.toString());
        out.putInt("observed", elapsed);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        nextScan = 0;
        if (in.getBooleanOr("visual", false)) {
            phase = Phase.values()[Math.clamp(in.getIntOr("phase", 0), 0, Phase.values().length - 1)];
            samples = in.getIntOr("samples", 0);
            stands = in.getIntOr("stands", 0);
            signal = in.getIntOr("comparator", 0);
            elapsed = in.getIntOr("observed", 0);
            syncTick = in.getLongOr("time", 0);
            socket = switch (in.getIntOr("display", 0)) {
                case 1 -> new ItemStack(ModItems.STELLAR_COMPASS.get());
                case 2 -> new ItemStack(ModItems.ORIGIN_STAR.get());
                default -> ItemStack.EMPTY;
            };
            return;
        }
        socket = in.read("socket", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        elapsed = waiting() ? Math.clamp(in.getIntOr("observed", 0), 0, TICKS - 1) : litStar() ? TICKS : 0;
        try { keeper = UUID.fromString(in.getStringOr("keeper", "")); }
        catch (IllegalArgumentException invalid) { keeper = null; }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = new CompoundTag();
        tag.putBoolean("visual", true);
        tag.putInt("stored_fe", energy());
        tag.putInt("phase", phase.ordinal());
        tag.putInt("observed", elapsed);
        tag.putInt("samples", samples);
        tag.putInt("stands", stands);
        tag.putInt("comparator", signal);
        tag.putInt("display", waiting() ? 1 : litStar() ? 2 : 0);
        tag.putLong("time", level == null ? 0 : level.getGameTime());
        return tag;
    }
}
