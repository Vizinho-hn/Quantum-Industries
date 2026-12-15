package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.block.PneumaticTubeBlock;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ItemRouting;
import br.com.quantumindustries.logistics.ItemRouting.Blockage;
import br.com.quantumindustries.logistics.ConfigurableConduit;
import br.com.quantumindustries.logistics.ConnectionModes;
import br.com.quantumindustries.logistics.ConnectionMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** One physically resident packet per segment, persisted on chunk unload. */
public final class PneumaticTubeBlockEntity extends BlockEntity implements ConfigurableConduit {
    public static final int HOP_TICKS = 5;
    private ItemStack packet = ItemStack.EMPTY;
    private Direction inlet = Direction.DOWN;
    private int progress;
    private int outputCursor, inputCursor;
    private static final Direction[] SIDES = Direction.values();
    private long enteredAt;
    private final ConnectionModes connections = new ConnectionModes();

    public PneumaticTubeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.PNEUMATIC_TUBE_ENTITY.get(), pos, state);
    }
    private Blockage blockage = Blockage.NONE;
    public boolean destinationBlocked() { return blockage != Blockage.NONE; }
    public Blockage blockage() { return blockage; }
    public ItemStack packet() { return packet; }
    public float fraction(float partialTick) { return Math.min(1f, (progress + partialTick) / HOP_TICKS); }
    public Direction inlet() { return inlet; }
    public long enteredAt() { return enteredAt; }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) {
            BlockState state = getBlockState();
            BlockState connected = PneumaticTubeBlock.computeState(server, worldPosition, state);
            if (connected != state) server.setBlock(worldPosition, connected, Block.UPDATE_ALL);
        }
    }
    @Override public ConnectionModes connectionModes() { return connections; }
    @Override public void connectionChanged() {
        changed();
        if (level instanceof ServerLevel server) {
            BlockState state = PneumaticTubeBlock.computeState(server, worldPosition, getBlockState());
            server.setBlock(worldPosition, state, Block.UPDATE_ALL);
            server.updateNeighborsAt(worldPosition, state.getBlock());
        }
    }

    public boolean canAccept(Direction from) {
        return level instanceof ServerLevel && !isRemoved() && packet.isEmpty() && connectionMode(from).allowsInput();
    }

    public boolean accept(ItemStack incoming, Direction from) {
        if (incoming.isEmpty() || !canAccept(from)) return false;
        packet = incoming.copy();
        incoming.setCount(0);
        inlet = from;
        blockage = Blockage.NONE;
        progress = 0;
        enteredAt=((ServerLevel)level).getGameTime();
        changed();
        return true;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        if (packet.isEmpty()) {
            if (server.getGameTime() % HOP_TICKS == 0) pullFromInventory(server);
            return;
        }
        if (server.getGameTime() == enteredAt || ++progress < HOP_TICKS) return;
        progress = HOP_TICKS;
        // A stationary packet should not rescan a factory on every tick. Stagger retries by position.
        if (destinationBlocked() && Math.floorMod(server.getGameTime() + worldPosition.asLong(), HOP_TICKS) != 0) return;
        var route = ItemRouting.route(server, worldPosition, inlet, packet, outputCursor);
        Direction next = route.next();
        boolean moved = next != null
                ? ItemRouting.insert(server, worldPosition.relative(next), packet, next.getOpposite())
                : route.rejected() && ItemRouting.returnToSource(server, worldPosition, inlet, packet);
        if (moved) {
            if (next != null) outputCursor = (next.ordinal() + 1) % SIDES.length;
            if (packet.isEmpty()) {
                packet = ItemStack.EMPTY;
                progress = 0;
            }
            blockage = Blockage.NONE;
            changed();
            return;
        }
        var reason = next == null ? route.blockage() : Blockage.OCCUPIED;
        if (blockage != reason) {
            blockage = reason;
            changed();
        }
    }

    private void pullFromInventory(ServerLevel server) {
        for (int i = 0; i < SIDES.length; i++) {
            Direction direction = SIDES[(inputCursor + i) % SIDES.length];
            if (connectionMode(direction) != ConnectionMode.PULL) continue;
            BlockPos source = worldPosition.relative(direction);
            if (!server.hasChunkAt(source) || !ItemRouting.canExtractFrom(server, source, direction.getOpposite())) continue;
            ItemStack extracted = ItemRouting.extractMatching(server, source, 1,
                    candidate -> ItemRouting.hasAcceptingRoute(server, worldPosition, direction, candidate));
            if (!extracted.isEmpty()) {
                if (accept(extracted, direction)) {
                    inputCursor = (direction.ordinal() + 1) % SIDES.length;
                } else {
                    ItemRouting.restoreExtraction(server, source, direction.getOpposite(), worldPosition, extracted);
                }
                return;
            }
        }
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        connections.save(out);
        if (!packet.isEmpty()) out.store("packet", ItemStack.CODEC, packet);
        out.putInt("inlet", inlet.get3DDataValue());
        out.putInt("progress", progress);
        out.putInt("input_cursor", inputCursor);
        out.putInt("output_cursor", outputCursor);
        out.putLong("entered_at", enteredAt);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        connections.load(in);
        packet = in.read("packet", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        inlet = Direction.from3DDataValue(in.getIntOr("inlet", 0));
        inputCursor = Math.floorMod(in.getIntOr("input_cursor", 0), SIDES.length);
        outputCursor = Math.floorMod(in.getIntOr("output_cursor", 0), SIDES.length);
        int reason = in.getIntOr("blockage", 0);
        blockage = reason >= 0 && reason < Blockage.values().length ? Blockage.values()[reason] : Blockage.NONE;
        progress = Math.clamp(in.getIntOr("progress", 0), 0, HOP_TICKS);
        enteredAt = in.getLongOr("entered_at", 0L);
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !packet.isEmpty()) {
            Block.popResource(server, pos, packet.copy());
            packet = ItemStack.EMPTY;
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookups) {
        var tag = saveCustomOnly(lookups);
        tag.putBoolean("blocked", destinationBlocked());
        tag.putInt("blockage", blockage.ordinal());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
