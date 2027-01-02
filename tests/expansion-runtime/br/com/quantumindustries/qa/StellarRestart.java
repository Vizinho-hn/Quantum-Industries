package br.com.quantumindustries.qa;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.OrbitalPowerSnapshot;
import br.com.quantumindustries.facility.stellar.TemporalAnchorEntity;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.relay.OrbitFixture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** A resonant array pays for synthesis and for two overlapping anchors around one vanilla furnace. */
final class StellarRestart extends OrbitRig {
    private static final BlockPos ANCHOR = ORIGIN.east(3), SECOND = ANCHOR.east(2), FURNACE = ANCHOR.east(),
            CONTROL = ORIGIN.offset(-6, 0, -6), WIRED = CONTROL.north(2);
    private AtomicBank bank;
    private TemporalAnchorEntity anchor, second;
    private FurnaceBlockEntity furnace, control;
    private int phase, since, energy;

    StellarRestart(ServerLevel level) { super(level); }

    @Override protected void start() {
        bootEnd("Orion");
        if (resumed) return;
        var owner = player("Orion");
        place(ORIGIN, ModBlocks.ATOMIC_BANK.get());
        bank = (AtomicBank) level.getBlockEntity(ORIGIN);
        check(!bank.creditStellarAtoms("Fe"), "a bank without owner accepts nothing");
        bank.assignOperator(owner);
        anchor = anchor(ANCHOR);
        second = anchor(SECOND);
        anchor.adjust(player("Stranger"));
        check(anchor.width() == 3, "only the owner adjusts the anchor");
        furnace = furnace(FURNACE);
        control = furnace(CONTROL);
        place(WIRED, ModBlocks.TEMPORAL_ANCHOR.get());
        place(WIRED.west(2), ModBlocks.LEAD_ACID_ACCUMULATOR.get());
        ((br.com.quantumindustries.block.entity.LeadAcidAccumulatorBlockEntity) level.getBlockEntity(WIRED.west(2))).setStoredEnergy(2000);
        place(WIRED.west(), ModBlocks.COPPER_BUSBAR.get());
    }
    private TemporalAnchorEntity anchor(BlockPos pos) {
        place(pos, ModBlocks.TEMPORAL_ANCHOR.get());
        var result = (TemporalAnchorEntity) level.getBlockEntity(pos);
        var owner = player("Orion");
        result.placeOwner(owner.getUUID());
        owner.setShiftKeyDown(true);
        result.adjust(owner);
        check(result.width() == 3 && result.multiplier() == 4, "four times over 3x3");
        return result;
    }
    private FurnaceBlockEntity furnace(BlockPos pos) {
        place(pos, Blocks.FURNACE);
        var result = (FurnaceBlockEntity) level.getBlockEntity(pos);
        result.setItem(0, new ItemStack(Items.RAW_IRON, 16));
        result.setItem(1, new ItemStack(Items.COAL, 8));
        return result;
    }
    private int atoms() { return bank.balances().values().stream().mapToInt(Integer::intValue).sum(); }
    private long flux() { return OrbitalPowerSnapshot.best(level, user.getUUID()).flux(); }
    private void flux(long value) throws Exception {
        var field = MatrioshkaBrain.class.getDeclaredField("flux");
        field.setAccessible(true);
        field.setLong(brain, value);
    }

    @Override protected boolean tick() throws Exception {
        if (ticks > 1200) throw new AssertionError("Stellar stalled " + phase + " " + brain.condition() + " "
                + OrbitalPowerSnapshot.best(level, user.getUUID()) + " " + anchor.active() + " " + anchor.energy());
        if (resumed) {
            bank = (AtomicBank) level.getBlockEntity(ORIGIN);
            anchor = (TemporalAnchorEntity) level.getBlockEntity(ANCHOR);
            check(bank != null && atoms() > 0, "synthesized atoms survive restart");
            check(anchor != null && anchor.ownedBy(user.getUUID()) && anchor.width() == 3 && anchor.multiplier() == 4
                    && anchor.energy() > 0, "anchor owner, settings and FE survive restart");
            check(!bank.creditStellarAtoms("missing"), "unknown element is rejected");
            while (bank.creditStellarAtoms("Fe")) check(bank.balance(2) <= 4096, "stock limit");
            check(bank.balance(2) == 4096, "full stock rejects atoms without overflow");
            return true;
        }
        if (phase == 0) {
            if (!sectorsLoaded() || ticks < 12) return false;
            form(player("Station"));
            check(brain.configure(user, 2) && brain.configure(user, 3), "four cooled nodes");
            fins(brain);
            check(brain.command(user, Facility.Action.START) && brain.cold(), "cooled");
            var plan = OrbitFixture.confirmed(player("Station"), ORIGIN);
            check(brain.importPlan(user, plan), "second copy");
            var owner = player("Orion");
            anchor.connect(level, owner, plan);
            second.connect(level, owner, plan);
            phase = 1;
            return false;
        }
        charge(512);
        if (phase == 1) {
            if (!OrbitalPowerSnapshot.best(level, user.getUUID()).resonant()) return false;
            check(!anchor.active() && anchor.energy() == 0, "no FE, no extra time");
            check(atoms() == 0 || flux() >= OrbitalPowerSnapshot.FLUX_RESERVE, "synthesis never uses the reserve");
            flux(OrbitalPowerSnapshot.FLUX_RESERVE + 130);
            phase = 2;
            since = ticks;
        } else if (phase == 2 && ticks - since > 45) {
            check(atoms() >= 3 && flux() >= OrbitalPowerSnapshot.FLUX_RESERVE, "surplus becomes atoms, reserve stays");
            check(((TemporalAnchorEntity) level.getBlockEntity(WIRED)).energy() > 0, "the mod's own cable charges an anchor");
            furnace.setItem(2, ItemStack.EMPTY);
            control.setItem(2, ItemStack.EMPTY);
            phase = 3;
        } else if (phase == 3) {
            feed();
            if (!anchor.active() && !second.active()) return false;
            since = ticks;
            phase = 4;
        } else if (phase == 4) {
            feed();
            if (ticks - since < 200) return false;
            int fast = furnace.getItem(2).getCount(), slow = control.getItem(2).getCount();
            check(slow == 1, "control furnace keeps vanilla speed " + slow);
            check(fast >= 3 && fast <= 5, "overlapping anchors give four times, not seven: " + fast);
            for (int i = 0; i < 4; i++) signal(i, true);
            since = ticks;
            phase = 5;
        } else if (phase == 5 && ticks - since > 45) {
            check(!anchor.active() && !second.active(), "an isolated array stops both anchors");
            energy = anchor.energy() + second.energy();
            since = ticks;
            phase = 6;
        } else if (phase == 6 && ticks - since > 30) {
            check(energy > 0 && anchor.energy() + second.energy() == energy, "a stopped anchor spends nothing");
            return true;
        }
        return false;
    }
    private void feed() {
        anchor.energyPort().receiveNow(2000);
        second.energyPort().receiveNow(2000);
    }
}
