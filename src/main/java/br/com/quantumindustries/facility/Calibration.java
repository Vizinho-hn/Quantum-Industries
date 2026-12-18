package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

public final class Calibration extends Facility {
    private ItemStack specimen = ItemStack.EMPTY;
    private int pauses;
    private long receipt;

    Calibration(BlockPos pos, BlockState state) { super(pos, state); }
    @Override protected Blueprint layout() {
        var b = new Blueprint.Builder(worldPosition, front(), 3, 3);
        var frame = ModBlocks.INVAR_FRAME.get();
        b.add(-1, 0, 0, ModBlocks.MATERIAL_INLET.get(), SOUTH);
        b.add(1, 0, 0, ModBlocks.MATERIAL_OUTLET.get(), SOUTH);
        b.add(0, 0, 2, ModBlocks.FE_INLET.get(), NORTH);
        b.add(1, 0, 1, ModBlocks.CRYOGENIC_INLET.get(), EAST);
        b.add(-1, 0, 1, ModBlocks.COOLING_FIN.get());
        b.add(0, 0, 1, ModBlocks.OPTICAL_CRADLE.get());
        for (int side : new int[]{-1, 1}) {
            b.add(side, 0, 2, frame);
            b.add(side, 1, 2, frame);
            b.add(side, 2, 2, frame);
            b.add(side, 2, 1, frame);
        }
        b.add(0, 2, 2, frame);
        b.add(0, 2, 1, ModBlocks.OPTICAL_CRADLE.get());
        b.air(0, 1, 1);
        return b.build();
    }
    @Override public java.util.List<ItemStack> workInProgress() { return java.util.List.of(specimen.copy()); }
    public int readings() { return progress / 20; }
    @Override public int duration() { return 200; }
    @Override public boolean hasClear() { return !specimen.isEmpty() && !enabled; }
    @Override protected boolean clear(ServerPlayer user) {
        if (!hasClear()) return false;
        user.getInventory().placeItemBackInInventory(specimen);
        specimen = ItemStack.EMPTY;
        progress = 0;
        return true;
    }
    @Override public Component line(int index) {
        return switch (index) {
            case 0 -> tr("lab.pulses", readings());
            case 1 -> tr("lab.fee");
            case 2 -> tr("lab.supply");
            case 3 -> tr("lab.receipt", receipt, pauses);
            default -> tr("lab.help");
        };
    }
    @Override protected Condition operate(ServerLevel server) {
        var input = port(MATERIAL_INLET);
        var output = port(MATERIAL_OUTLET);
        var result = new ItemStack(ModItems.CALIBRATED_CORE.get());
        if (specimen.isEmpty() && !input.stock().is(ModItems.RAW_CORE.get()))
            return cycles > 0 && input.stock().isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        if (!output.fits(result)) return Condition.OUTPUT;
        var blocked = payment(120, 50);
        if (blocked != null) return blocked;
        if (specimen.isEmpty()) {
            specimen = input.pull(1);
            progress = 0;
        }
        load = cooling = 1;
        heat = 180 + (progress % 20) * 20;
        progress += 5;
        changed();
        if (progress % 20 == 0) {
            pay(120, 50);
            server.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME.value(),
                    net.minecraft.sounds.SoundSource.BLOCKS, .28f, .62f + readings() / 12f);
        }
        if (progress < duration()) return Condition.RUNNING;
        output.put(result);
        specimen = ItemStack.EMPTY;
        cycles++;
        receipt = server.getGameTime();
        return Condition.COMPLETE;
    }
    @Override protected void stopped() {
        if (!specimen.isEmpty() && progress % 20 != 0) {
            progress -= progress % 20;
            pauses++;
            changed();
        }
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (!specimen.isEmpty() && level instanceof ServerLevel server) {
            Block.popResource(server, pos, specimen);
            specimen = ItemStack.EMPTY;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!specimen.isEmpty()) out.store("specimen", ItemStack.CODEC, specimen);
        out.putInt("pauses", pauses);
        out.putLong("receipt", receipt);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        specimen = in.read("specimen", ItemStack.CODEC).filter(s -> s.is(ModItems.RAW_CORE.get()) && s.getCount() == 1)
                .orElse(ItemStack.EMPTY);
        pauses = Math.max(0, in.getIntOr("pauses", 0));
        receipt = in.getLongOr("receipt", 0);
        progress = specimen.isEmpty() ? cycles == 0 ? 0 : duration() : (Math.clamp(progress, 0, duration() - 1) / 5) * 5;
    }
}
