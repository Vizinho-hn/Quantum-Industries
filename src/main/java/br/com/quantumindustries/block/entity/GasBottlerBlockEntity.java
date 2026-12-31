package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.gas.IndustrialGas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Server-authoritative gas cylinder bottler/discharger connected to gas pipes and tanks. */
public final class GasBottlerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4000, MAX_RATE = 40, MAX_KPA = GasTransporterBlockEntity.MAX_KPA;
    private IndustrialGas gas;
    private int amount;

    public GasBottlerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GAS_BOTTLER_ENTITY.get(), pos, state);
    }

    public IndustrialGas gas() { return gas; }
    public int amount() { return amount; }
    public int pressureKpa() { return gas == null ? 0 : gas.pressureKpa(amount, CAPACITY); }

    public Direction facing() {
        return getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
    }

    public boolean acceptsFace(Direction face) {
        return face == null || face != facing();
    }

    public Component gasContents() {
        return gas == null ? Component.translatable("gui.quantumindustries.gas.empty")
                : Component.translatable("gas.quantumindustries." + gas.id.getPath());
    }

    public Component gasDetail() {
        return Component.translatable("message.quantumindustries.gas_bottler.status",
                gasContents(), amount, CAPACITY, pressureKpa());
    }

    public int insertGas(IndustrialGas resource, int offer, Direction face) {
        if (!acceptsFace(face) || resource == null || offer <= 0) return 0;
        if (gas != null && gas != resource) return 0;
        int accepted = Math.min(offer, CAPACITY - amount);
        if (accepted <= 0) return 0;
        gas = resource;
        amount += accepted;
        sync();
        return accepted;
    }

    public int extractGas(IndustrialGas filter, int offer, Direction face) {
        if (!acceptsFace(face) || amount <= 0 || offer <= 0) return 0;
        if (filter != null && gas != filter) return 0;
        int taken = Math.min(offer, amount);
        amount -= taken;
        if (amount == 0) gas = null;
        sync();
        return taken;
    }

    /** Drains one filled cylinder into the internal buffer and returns an empty cylinder. */
    public boolean drainCylinder(ServerPlayer player, ItemStack held) {
        IndustrialGas cylinderGas = IndustrialGas.fromCylinder(held);
        if (cylinderGas == null) return false;
        if (gas != null && gas != cylinderGas) {
            player.sendOverlayMessage(gasDetail());
            return false;
        }
        if (amount + IndustrialGas.CYLINDER_VOLUME > CAPACITY) {
            player.sendOverlayMessage(gasDetail());
            return false;
        }
        gas = cylinderGas;
        amount += IndustrialGas.CYLINDER_VOLUME;
        if (!player.getAbilities().instabuild) held.shrink(1);
        giveOrDrop(player, new ItemStack(ModItems.EMPTY_CYLINDER.get()));
        sync();
        player.sendOverlayMessage(gasDetail());
        return true;
    }

    /** Fills one empty cylinder from the internal buffer. */
    public boolean fillCylinder(ServerPlayer player, ItemStack held) {
        if (!held.is(ModItems.EMPTY_CYLINDER.get())) return false;
        Item filled = gas == null ? null : gas.cylinderItem();
        if (filled == null || amount < IndustrialGas.CYLINDER_VOLUME) {
            player.sendOverlayMessage(gasDetail());
            return false;
        }
        amount -= IndustrialGas.CYLINDER_VOLUME;
        if (amount == 0) gas = null;
        if (!player.getAbilities().instabuild) held.shrink(1);
        giveOrDrop(player, new ItemStack(filled));
        sync();
        player.sendOverlayMessage(gasDetail());
        return true;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack result) {
        if (!player.getInventory().add(result)) player.drop(result, false);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || amount <= 0) return;
        Direction front = facing();
        int start = Math.floorMod(server.getGameTime() + worldPosition.asLong(), 6);
        for (int i = 0; i < 6; i++) {
            Direction side = Direction.values()[(start + i) % 6];
            if (side == front) continue;
            BlockPos next = worldPosition.relative(side);
            if (!server.hasChunkAt(next)) continue;
            var neighbor = server.getBlockEntity(next);
            Direction face = side.getOpposite();
            if (neighbor instanceof GasTankBlockEntity tank && tank.acceptsFace(face)) {
                int diff = pressureKpa() - tank.pressureKpa();
                if (diff > 0 && (tank.gas() == null || tank.gas() == gas)) {
                    int offer = Math.min(Math.min(amount, MAX_RATE), Math.max(1, diff / 2));
                    int moved = tank.insertGas(gas, offer, face);
                    if (moved > 0) extractGas(gas, moved, side);
                }
            } else if (neighbor instanceof GasBottlerBlockEntity other && other.acceptsFace(face)) {
                int diff = pressureKpa() - other.pressureKpa();
                if (diff > 0 && (other.gas == null || other.gas == gas)) {
                    int offer = Math.min(Math.min(amount, MAX_RATE), Math.max(1, diff / 2));
                    int moved = other.insertGas(gas, offer, face);
                    if (moved > 0) extractGas(gas, moved, side);
                }
            }
            if (amount <= 0) break;
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (gas != null) output.putString("gas", gas.id.toString());
        output.putInt("amount", amount);
    }

    @Override protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        gas = IndustrialGas.byId(input.getStringOr("gas", ""));
        amount = gas == null ? 0 : Math.clamp(input.getIntOr("amount", 0), 0, CAPACITY);
        if (amount == 0) gas = null;
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
