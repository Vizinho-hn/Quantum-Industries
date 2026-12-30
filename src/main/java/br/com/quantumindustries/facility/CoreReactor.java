package br.com.quantumindustries.facility;

import br.com.quantumindustries.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;

/** A fictional amethyst furnace. Each accepted step credits only its own FE and water. */
public final class CoreReactor extends GeneratorFacility {
    private int charges, residue;
    CoreReactor(BlockPos pos, BlockState state) { super(pos, state); }
    @Override public int fullCooling() { return 2 << tier; }
    @Override public int pulseFE() { return ServiceHatch.REACTOR_SCALE * switch (tier) { case 0 -> 800; case 1 -> 1450; default -> 2400; }; }
    @Override public int fluidCost() { return 25 << tier; }
    public int pulses() { return 40 - 4 * tier; }
    @Override public int duration() { return pulses() * 5; }
    public int charges() { return charges; }
    public int residue() { return residue; }
    public int batchesStarted() { return cycles + (progress > 0 ? 1 : 0); }
    @Override protected Blueprint layout() { return ReactorVessel.plan(this, false); }
    @Override protected void sample() {
        super.sample();
        int stock = port(MATERIAL_INLET) == null ? 0 : port(MATERIAL_INLET).stock().getCount();
        int waste = port(MATERIAL_OUTLET) == null ? 0 : port(MATERIAL_OUTLET).product().getCount();
        if (charges != stock || residue != waste) {
            charges = stock;
            residue = waste;
            changed();
        }
    }
    @Override protected void stopped() {
        if (progress > 0 && enabled && hold == null && condition != Condition.IDLE && condition != Condition.RUNNING) {
            hold = condition;
            enabled = false;
            changed();
        }
    }
    @Override protected Condition pulse(ServerLevel server) {
        var supply = port(MATERIAL_INLET);
        var waste = port(MATERIAL_OUTLET);
        var residue = new ItemStack(ModItems.SPENT_MATRIX.get());
        if (progress == 0 && !supply.stock().is(ModItems.CORE_CHARGE.get()))
            return cycles > 0 && supply.stock().isEmpty() ? Condition.COMPLETE : Condition.INPUT;
        if (!waste.fits(residue)) return Condition.OUTPUT;
        var block = checkSupply(server);
        if (block != null) return block;
        if (progress == 0 && supply.pull(1).isEmpty()) return Condition.INPUT;
        generate();
        if (progress < duration()) return Condition.RUNNING;
        if (!waste.put(residue)) throw new IllegalStateException("Output reservation lost");
        progress = 0;
        cycles++;
        return Condition.COMPLETE;
    }
    @Override public Component line(int i) {
        return switch (i) {
            case 0 -> tr("reactor.batch", cycles, condition == Condition.COMPLETE ? pulses() : progress / 5, pulses());
            case 1 -> tr("reactor.stock", charges, residue);
            case 2 -> tr("reactor.yield", grouped((long) pulseFE() * pulses()), fluidCost() * pulses());
            case 3 -> tr("reactor.paid", grouped(generated()), used);
            default -> tr("reactor.help");
        };
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (progress > 0 && level instanceof ServerLevel server) {
            Block.popResource(server, pos, new ItemStack(ModItems.SPENT_MATRIX.get()));
            progress = 0;
        }
    }
    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("charges", charges);
        out.putInt("waste", residue);
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        charges = Math.clamp(in.getIntOr("charges", 0), 0, 64);
        residue = Math.clamp(in.getIntOr("waste", 0), 0, 64);
        progress = Math.clamp(progress / 5, 0, pulses() - 1) * 5;
    }
}
