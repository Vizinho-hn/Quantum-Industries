package br.com.quantumindustries.block.entity;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidInspectable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** 16-bucket industrial fluid storage tank with gravity equalization between stacked tanks. */
public final class FluidTankBlockEntity extends BlockEntity implements FluidInspectable {
    public static final int CAPACITY = 16000, GRAVITY_RATE = 200;

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, CAPACITY) {
        @Override protected void onContentsChanged(int slot, FluidStack stack) {
            FluidTankBlockEntity.this.sync();
        }
    };

    public FluidTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FLUID_TANK_ENTITY.get(), pos, state);
    }

    public FluidStacksResourceHandler tank() { return tank; }
    public FluidResource fluidResource() { return tank.getResource(0); }
    @Override public int storedFluid() { return tank.getAmountAsInt(0); }
    @Override public int fluidCapacity() { return CAPACITY; }
    @Override public Component fluidTitle() { return Component.translatable("block.quantumindustries.fluid_tank"); }

    public Component fluidContents() {
        var resource = tank.getResource(0);
        return resource.isEmpty() ? Component.translatable("gui.quantumindustries.gas.empty")
                : Component.translatable(resource.getFluid().getFluidType().getDescriptionId());
    }

    @Override public Component fluidDetail() {
        return Component.translatable("message.quantumindustries.fluid_tank.status",
                fluidContents(), storedFluid(), CAPACITY);
    }

    public void tick() {
        if (!(level instanceof ServerLevel server) || storedFluid() <= 0) return;
        BlockPos down = worldPosition.below();
        if (!server.hasChunkAt(down)) return;
        if (!(server.getBlockEntity(down) instanceof FluidTankBlockEntity below)) return;
        if (below.storedFluid() >= CAPACITY) return;
        FluidResource resource = tank.getResource(0);
        if (resource.isEmpty()) return;
        int offer = Math.min(GRAVITY_RATE, Math.min(storedFluid(), CAPACITY - below.storedFluid()));
        if (offer <= 0) return;
        try (var tx = Transaction.openRoot()) {
            int inserted = below.tank.insert(resource, offer, tx);
            if (inserted > 0) {
                int extracted = tank.extract(resource, inserted, tx);
                if (extracted == inserted) {
                    tx.commit();
                }
            }
        }
    }

    private void sync() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        tank.serialize(out);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        tank.deserialize(in);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider lookup) { return saveCustomOnly(lookup); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
