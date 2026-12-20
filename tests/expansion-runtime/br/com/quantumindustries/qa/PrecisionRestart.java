package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.PrecisionLine;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.production.PlantBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

final class PrecisionRestart extends PlantRestart {
    private static final BlockPos INTERRUPT = ORIGIN.south();
    private PrecisionLine line;
    private ServiceHatch feed, carrier, gas, power, outlet;
    private PlantBlockEntity foundry, lathe, bath, chip;
    private int phase;

    PrecisionRestart(ServerLevel level) { super(level); }

    private ItemStack goods(String id, int n) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("quantumindustries", id)), n);
    }
    private PlantBlockEntity station(BlockPos pos, Block b, ItemStack a, ItemStack extra) {
        if (!resumed) place(pos, b);
        var plant = (PlantBlockEntity) level.getBlockEntity(pos);
        if (!resumed) check(plant.supply(a) && a.isEmpty() && plant.supply(extra) && extra.isEmpty(), "feeds " + b);
        return plant;
    }

    @Override protected void start() {}
    private void setup() {
        user = player("Dina");
        if (!resumed) {
            var small = build(ORIGIN.south(6), ModBlocks.PRECISION_LINE.get(), PrecisionLine.class, 0, false);
            check(small.plan().width() == 5 && small.lanes() == 1 && small.curve().percent() == 65, "one lane");
            line = build(ORIGIN, ModBlocks.PRECISION_LINE.get(), PrecisionLine.class, 2, false);
            check(line.plan().width() == 9 && line.lanes() == 3 && !line.configure(user, 77), "maximum");
            check(line.configure(user, 4) && line.curve().percent() == 91 && line.steps() == 33, "matching");
            check(line.configure(user, line.settings()) && !line.cold(), "needs fins");
            fins(line);
            check(line.command(user, START) && line.curve().percent() == 100 && line.steps() == 30, "four fins");
            check(PrecisionLine.transmission(0, true) == 0 && PrecisionLine.transmission(400, true) == 64
                    && PrecisionLine.transmission(125, false) == PrecisionLine.transmission(80, false), "limits");
        } else {
            line = (PrecisionLine) level.getBlockEntity(ORIGIN);
            check(line.enabled() && line.progress() == 1200 && line.batch() == 3 && line.cost() == 5856, "restore in flight");
            check(line.command(user, START) && line.cold(), "fins");
        }
        var ports = line.plan().scan(level, user.getUUID());
        feed = ports.port(1, MATERIAL_INLET);
        carrier = ports.port(2, MATERIAL_INLET);
        gas = ports.port(CRYOGENIC_INLET);
        power = ports.port(FE_INLET);
        outlet = ports.port(MATERIAL_OUTLET);
        foundry = station(ORIGIN.west(6), ModBlocks.INDUCTION_CRUCIBLE.get(), goods("uranium_ingot", 3),
                new ItemStack(ModItems.REFRACTORY_BRICK.get(), 3));
        lathe = station(ORIGIN.east(6), ModBlocks.PRECISION_LATHE.get(), goods("invar_ingot", 6),
                new ItemStack(Items.IRON_NUGGET, 6));
        bath = station(ORIGIN.west(6).north(3), ModBlocks.ELECTROLYTIC_CELL.get(),
                goods("graphite_dust", 3), new ItemStack(Items.AMETHYST_SHARD));
        chip = station(ORIGIN.east(6).north(3), ModBlocks.CIRCUIT_ENGRAVER.get(),
                new ItemStack(ModItems.ORBITAL_BOARD.get()), new ItemStack(ModItems.COOLED_WAFER.get(), 2));
        if (resumed) {
            check(feed.stock().isEmpty() && carrier.stock().isEmpty() && outlet.product().isEmpty(), "reserved");
            check(line.workInProgress().get(0).getCount() == 12 && line.workInProgress().get(1).getCount() == 3, "contents");
            check(line.used() == 216 && gas.coolant() == 1784, "cryogen");
            check(!line.configure(player("Koa"), 0) && !line.command(user, SMALLER), "ownership and size");
        }
    }

    @Override protected boolean tick() {
        if (!level.isPositionEntityTicking(ORIGIN)) return false;
        if (line == null) setup();
        for (var plant : new PlantBlockEntity[]{foundry, lathe, bath, chip}) plant.receiveEnergy(64);
        power.receiveEnergy(512);
        if (!resumed) {
            if (phase == 0 && foundry.product().getCount() == 12 && lathe.product().getCount() == 3) {
                check(foundry.product().is(ModItems.CERAMIC_SLUG.get()) && lathe.product().is(ModItems.ALLOY_SLEEVE.get()), "actual parts");
                check(feed.supply(foundry.takeProduct(12)) && carrier.supply(lathe.takeProduct(3)), "transfer");
                phase++;
            }
            if (phase == 1 && line.condition() == Facility.Condition.COOLANT) {
                check(line.cost() == 0 && feed.stock().getCount() == 12 && carrier.stock().getCount() == 3, "dry");
                check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 2)), "N2");
                phase++;
            }
            return line.progress() == 1200;
        }
        if (phase == 0 && line.fuel() == 3) {
            check(outlet.product().is(ModItems.FUEL_BUNDLE.get()) && outlet.product().getCount() == 3
                    && line.cost() == 14640 && line.used() == 540, "exact fuel cost");
            check(chip.product().getCount() == 4 && bath.product().getCount() == 4, "nano ingredients");
            check(feed.supply(bath.takeProduct(4)) && carrier.supply(chip.takeProduct(2)), "switch");
            phase++;
        } else if (phase == 1 && line.condition() == Facility.Condition.OUTPUT) {
            check(line.cost() == 14640 && line.batch() == 0 && line.job() == PrecisionLine.Job.SWARM, "output blocked");
            check(outlet.takeProduct(3).getCount() == 3, "clear");
            phase++;
        } else if (phase == 2 && line.progress() == 500) {
            place(INTERRUPT, Blocks.REDSTONE_BLOCK);
            phase++;
        } else if (phase == 3 && line.condition() == Facility.Condition.HALTED) {
            check(line.progress() == 500 && line.batch() == 2 && line.cost() == 16360, "interlock");
            level.removeBlock(INTERRUPT, false);
            phase++;
        } else if (phase == 4 && line.capsules() == 8) {
            check(line.cost() == 24960 && line.used() == 900 && outlet.takeProduct(8).is(ModItems.NANITE_CELL.get()), "swarm");
            check(feed.supply(new ItemStack(ModItems.CERAMIC_SLUG.get(), 4)) && carrier.supply(chip.takeProduct(1)), "wrong kit");
            phase++;
        } else if (phase == 5 && line.condition() == Facility.Condition.INPUT) {
            check(line.cost() == 24960 && carrier.stock().is(ModItems.NANITE_SEED.get()) && feed.stock().getCount() == 4, "mismatch");
            var at = carrier.getBlockPos();
            level.removeBlock(at, false);
            check(line.command(user, STOP) && !line.complete(), "missing");
            place(at, ModBlocks.MATERIAL_INLET.get());
            carrier = (ServiceHatch) level.getBlockEntity(at);
            check(carrier.supply(new ItemStack(ModItems.ALLOY_SLEEVE.get())) && line.command(user, START), "restored");
            phase++;
        } else if (phase == 6 && line.batch() == 1) {
            check(line.command(user, STOP) && line.command(user, CLEAR) && !line.command(user, CLEAR), "release once");
            check(user.getInventory().countItem(ModItems.CERAMIC_SLUG.get()) == 4
                    && user.getInventory().countItem(ModItems.ALLOY_SLEEVE.get()) == 1, "refund plain material");
            return true;
        }
        return false;
    }
}
