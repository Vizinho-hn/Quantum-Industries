package br.com.quantumindustries.origin;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.core.ModSounds;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.origin.ObservatoryBlock.tr;

/** A passive socket. The sample stays on this block even when another corner is removed. */
public final class ResonancePylon extends BlockEntity {
    private ItemStack sample = ItemStack.EMPTY;
    private UUID depositor;

    public ResonancePylon(BlockPos pos, BlockState state) {
        super(ModBlocks.RESONANCE_PYLON_ENTITY.get(), pos, state);
    }
    public SkyArray.Tone tone() { return SkyArray.Tone.match(sample); }
    void touch(ServerPlayer player, ItemStack held) {
        if (!(level instanceof ServerLevel server) || isRemoved()) return;
        var note = tone();
        if (held.isEmpty() && player.isShiftKeyDown() && !sample.isEmpty()) {
            if (depositor != null && !depositor.equals(player.getUUID())) {
                player.sendOverlayMessage(tr("private"));
                return;
            }
            var returning = sample;
            sample = ItemStack.EMPTY;
            depositor = null;
            player.getInventory().placeItemBackInInventory(returning);
        } else if (!sample.isEmpty()) {
            player.sendOverlayMessage(tr("recover", sample.getHoverName()));
            return;
        } else {
            note = SkyArray.Tone.match(held);
            if (note == null) {
                player.sendOverlayMessage(tr("pylon"));
                return;
            }
            sample = held.copyWithCount(1);
            held.consume(1, player);
            depositor = player.getUUID();
            player.sendOverlayMessage(tr("tuned", sample.getHoverName()));
        }
        setChanged();
        ObservatoryBlock.lamp(server, worldPosition, !sample.isEmpty(), true);
        server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        server.playSound(null, worldPosition, ModSounds.ORIGIN_SIGNAL.get(), SoundSource.BLOCKS,
                .62f, note == null ? .8f : note.pitch());
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !sample.isEmpty()) {
            var stack = sample;
            sample = ItemStack.EMPTY;
            Block.popResource(server, pos, stack);
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!sample.isEmpty()) out.store("sample", ItemStack.CODEC, sample);
        if (depositor != null) out.putString("depositor", depositor.toString());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        if (in.getBooleanOr("visual", false)) {
            var tone = SkyArray.Tone.byId(in.getIntOr("tone", 0));
            sample = tone == null ? ItemStack.EMPTY : tone.icon();
            return;
        }
        sample = in.read("sample", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        try { depositor = UUID.fromString(in.getStringOr("depositor", "")); }
        catch (IllegalArgumentException invalid) { depositor = null; }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = new CompoundTag();
        tag.putBoolean("visual", true);
        tag.putInt("tone", tone() == null ? 0 : tone().strength());
        return tag;
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
