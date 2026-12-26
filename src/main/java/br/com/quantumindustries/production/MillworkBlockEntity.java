package br.com.quantumindustries.production;

import br.com.quantumindustries.block.entity.MachineStatusInspectable;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.logistics.ConnectionMode;
import br.com.quantumindustries.logistics.MachineItemSlot;
import br.com.quantumindustries.mechanical.KineticNetworkManager;
import br.com.quantumindustries.mechanical.RotationalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/** One workpiece at a time. Hand and shaft work share a cycle and may never drive it together. */
public final class MillworkBlockEntity extends RotationalBlockEntity implements ProductionPort, MachineStatusInspectable {
    public static final int STROKE = 8;
    public static final int CYCLE = 4 * STROKE;
    private ItemStack input = ItemStack.EMPTY, output = ItemStack.EMPTY;
    private double work;
    private int handTicks;
    private float rate;
    private long sampledAt;
    private final MachineItemSlot feed = new MachineItemSlot(this, () -> input, s -> input = s,
            this::canSupply, 64, before -> changed());
    private final MachineItemSlot chute = new MachineItemSlot(this, () -> output, s -> output = s,
            null, 64, before -> changed());
    private final ResourceHandler<ItemResource> both = new CombinedResourceHandler<>(feed, chute);

    public MillworkBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.MILLWORK_ENTITY.get(), pos, state);
    }

    public boolean press() { return getBlockState().is(ModBlocks.SCREW_PRESS.get()); }
    private Direction front() { return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING); }
    @Override public Direction.Axis axle() { return front().getAxis(); }
    @Override public boolean connectsMechanical(Direction face) { return face == front().getOpposite(); }
    @Override public boolean allowsCrank() { return false; }
    @Override public double kineticInertia() { return press() ? 1.45 : 2.8; }
    @Override public int requestedLoad() { return handTicks == 0 && runnable() ? (press() ? 5 : 4) : 0; }
    @Override public ConnectionMode itemMode(Direction face) {
        if (face == null) return ConnectionMode.AUTO;
        if (face == Direction.UP) return ConnectionMode.PULL;
        return face == front() || face == Direction.DOWN ? ConnectionMode.PUSH : ConnectionMode.NONE;
    }
    public ResourceHandler<ItemResource> port(Direction face) {
        return switch (itemMode(face)) {
            case PULL -> feed;
            case PUSH -> chute;
            case AUTO -> both;
            case NONE -> null;
        };
    }

    public ItemStack input() { return input; }
    @Override public ItemStack product() { return output; }
    @Override public boolean canSupply(ItemStack stack) {
        return level instanceof ServerLevel && !isRemoved() && Millwork.find(press(), stack) != null
                && (input.isEmpty() || ItemStack.isSameItemSameComponents(input, stack)
                && input.getCount() < input.getMaxStackSize());
    }
    @Override public boolean supply(ItemStack stack) { return insert(stack, stack.getCount()); }
    public boolean insert(ItemStack stack, int limit) {
        if (limit < 1 || !canSupply(stack)) return false;
        int moved = Math.min(Math.min(limit, stack.getCount()), stack.getMaxStackSize() - input.getCount());
        if (moved < 1) return false;
        if (input.isEmpty()) input = stack.copyWithCount(moved);
        else input.grow(moved);
        stack.shrink(moved);
        changed();
        return true;
    }
    @Override public ItemStack takeProduct(int limit) {
        if (!(level instanceof ServerLevel) || limit < 1 || output.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = output.split(limit);
        changed();
        return taken;
    }
    public ItemStack recover() {
        if (!(level instanceof ServerLevel) || input.isEmpty()) return ItemStack.EMPTY;
        ItemStack taken = input;
        input = ItemStack.EMPTY;
        reset();
        changed();
        return taken;
    }
    private void reset() {
        work = 0;
        rate = 0;
        handTicks = 0;
    }

    private boolean runnable() {
        var batch = Millwork.find(press(), input);
        return batch != null && input.getCount() >= batch.amount()
                && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, batch.result())
                        && output.getCount() + batch.yield() <= output.getMaxStackSize());
    }

    public boolean stroke() {
        if (!(level instanceof ServerLevel server) || handTicks > 0 || !runnable()) return false;
        if (KineticNetworkManager.snapshot(server, worldPosition).powered()) return false;
        handTicks = STROKE;
        rate = 1;
        server.playSound(null, worldPosition, press() ? SoundEvents.BARREL_OPEN : SoundEvents.GRINDSTONE_USE,
                SoundSource.BLOCKS, .35f, .78f + .4f * statusProgress());
        changed();
        return true;
    }

    public void tick() {
        if (!(level instanceof ServerLevel server)) return;
        float oldRate = rate;
        rate = 0;
        if (runnable()) {
            if (handTicks > 0) {
                --handTicks;
                rate = 1;
            } else if (KineticNetworkManager.snapshot(server, worldPosition).powered()) {
                double earned = KineticNetworkManager.claimLoadWork(server, worldPosition);
                rate = (float) Math.clamp(earned / (press() ? 1.35 : 1.1), 0, 2 * Math.max(1, Math.abs(angularVelocity()) / RATED_SPEED));
            }
        }
        if (rate > 0) {
            work += rate;
            setChanged();
            if (work >= CYCLE) {
                var batch = Millwork.find(press(), input);
                if (output.isEmpty()) output = batch.result();
                else output.grow(batch.yield());
                input.shrink(batch.amount());
                reset();
                var spout = worldPosition.getCenter().relative(front(), .48).add(0, -.24, 0);
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, output.getItem()),
                        spout.x, spout.y, spout.z, 5, .08, .03, .08, .025);
                server.playSound(null, worldPosition, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, .4f, 1.12f);
                changed();
                return;
            }
        }
        if ((oldRate > 0) != (rate > 0) || rate > 0 && server.getGameTime() % 4 == 0) {
            server.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public float phase(float partial) {
        float dt = level == null || !level.isClientSide() ? 0 : Math.clamp(level.getGameTime() - sampledAt + partial, 0, 4);
        return Math.clamp((float) (work + dt * rate) / CYCLE, 0, 1);
    }

    @Override public Component statusTitle() { return getBlockState().getBlock().getName(); }
    @Override public State statusState() {
        if (rate > 0) return State.WORKING;
        if (!output.isEmpty()) return State.READY;
        return input.isEmpty() ? State.IDLE : State.BLOCKED;
    }
    @Override public float statusProgress() { return (float) (work / CYCLE); }
    @Override public Component statusDetail() {
        if (!output.isEmpty()) return Component.translatable("gui.quantumindustries.press.output_ready",
                output.getCount(), output.getHoverName());
        var batch = Millwork.find(press(), input);
        if (batch == null) return Component.translatable(press() ? "gui.quantumindustries.millwork.press"
                : "gui.quantumindustries.millwork.mill");
        if (input.getCount() < batch.amount()) return Component.translatable("gui.quantumindustries.millwork.more",
                input.getCount(), batch.amount(), input.getHoverName());
        return Component.translatable("gui.quantumindustries.millwork.batch", batch.result().getHoverName(),
                (int) (100 * statusProgress()));
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, input);
            Block.popResource(server, pos, output);
            input = output = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!input.isEmpty()) out.store("feed", ItemStack.CODEC, input);
        if (!output.isEmpty()) out.store("chute", ItemStack.CODEC, output);
        out.putDouble("work", work);
        out.putInt("hand_ticks", handTicks);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        input = in.read("feed", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        output = in.read("chute", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        work = in.getDoubleOr("work", 0);
        handTicks = Math.clamp(in.getIntOr("hand_ticks", 0), 0, STROKE);
        sampledAt = in.getLongOr("sampled_at", 0);
        rate = in.getFloatOr("visual_rate", 0);
        if (input.isEmpty() || !Double.isFinite(work) || work < 0 || work >= CYCLE) reset();
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registry) {
        var tag = super.getUpdateTag(registry);
        tag.putLong("sampled_at", level == null ? 0 : level.getGameTime());
        tag.putFloat("visual_rate", rate);
        return tag;
    }
}
