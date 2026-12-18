package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.ElementStock;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.BankMenu;
import br.com.quantumindustries.research.MaterialBlueprint;
import br.com.quantumindustries.research.MaterialBlueprintItem;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

final class MatterRestart extends RestartScene {
    private static final BlockPos CELL = ORIGIN.south(3);
    private AtomicBank restart, abort;
    private final AtomicBank[] tests = new AtomicBank[6];
    private final int[] energy = new int[6];
    private int restartEnergy;
    MatterRestart(ServerLevel level) { super(level); }

    private AtomicBank create(BlockPos pos) {
        place(pos, ModBlocks.ATOMIC_BANK.get());
        var bank = (AtomicBank) level.getBlockEntity(pos);
        place(bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
        place(bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
        check(bank.layout() == 3, "both arms installed");
        return bank;
    }
    private void install(AtomicBank bank, MatterMaterial type) {
        int slot = AtomicBank.CARDS + type.ordinal();
        check(bank.accepts(slot, type.card()) && bank.accepts(0, type.sample()), "card and feed " + type);
        bank.inventory().setItem(slot, type.card());
        check(bank.installed(type), "card data " + type);
    }

    @Override protected void start() {
        if (!resumed) {
            restart = create(ORIGIN);
            install(restart, MatterMaterial.COPPER);
            var alien = new MaterialBlueprint("copper", 1, Map.of("Fe", 1), 1, "face_centered", "unknown",
                    "quantumindustries:diffraction_copper");
            check(MaterialBlueprintItem.create(alien).isEmpty(), "cross-element forgery");
            check(!restart.supply(new ItemStack(ModItems.BRONZE_GEAR.get())), "complex parts cannot enter the bank");
            var first = player("First");
            var other = player("Other");
            var menu = new BankMenu(5, first.getInventory(), ORIGIN);
            first.containerMenu = menu;
            check(!menu.clickMenuButton(other, BankMenu.ONE), "foreign viewer");
            check(!menu.clickMenuButton(first, BankMenu.EIGHT + 1), "missing card");
            check(!menu.clickMenuButton(first, -1), "unknown command");
            check(restart.port(Direction.WEST) == null && restart.terminal(Direction.UP) == null, "faces");
            var stack = ItemResource.of(new ItemStack(Items.COPPER_INGOT));
            try (var tx = Transaction.openRoot()) {
                check(restart.port(Direction.UP).insert(stack, 1, tx) == 1, "simulated insertion");
            }
            check(restart.stack(0).isEmpty(), "aborted insertion");
            check(restart.supply(new ItemStack(Items.COPPER_INGOT)), "stock");
            check(menu.clickMenuButton(first, BankMenu.ONE) && restart.pending() == 1, "local request");
            check(!restart.request(MatterMaterial.COPPER, 64), "overflow");
            return;
        }

        restart = (AtomicBank) level.getBlockEntity(ORIGIN);
        check(restart != null && restart.pending() == 1 && restart.installed(MatterMaterial.COPPER), "saved order");
        check(restart.assembling() && restart.progress() >= 17 && restart.progress() < 60,
                "saved progress " + restart.progress());
        check(restart.balance(0) == 1 && restart.product().isEmpty() && restart.stack(0).isEmpty(), "reserved copper");
        restartEnergy = restart.energy() + 320 + restart.progress() * 12;
        restart.inventory().setItem(AtomicBank.PRODUCT, new ItemStack(Items.IRON_INGOT));
        abort = create(CELL);
        install(abort, MatterMaterial.IRON);
        check(abort.supply(MatterMaterial.IRON.sample()) && abort.request(MatterMaterial.IRON, 1), "cancel setup");

        for (var type : MatterMaterial.ARCHIVE) {
            int i = type.ordinal();
            var pos = new BlockPos(i % 2 == 0 ? 2 : 13, 148, 3 + i / 2 * 4);
            var bank = tests[i] = create(pos);
            install(bank, type);
            if (!type.reagent().isEmpty()) check(bank.supply(type.reagent()), "diamond catalyst");
            check(bank.supply(type.sample().copyWithCount(2)) && bank.request(type, 1), "closed cycle " + type);
        }
    }

    @Override protected boolean tick() {
        restartEnergy += restart.receiveEnergy(96);
        if (!resumed) return restart.assembling() && restart.progress() >= 17;
        if (ticks == 15) {
            check(restart.reason() == AtomicBank.Reason.OUTPUT && restart.balance(0) == 1, "wrong output type");
            check(restart.takeProduct(64).is(Items.IRON_INGOT), "unblock output");
        }
        for (int i = 0; i < tests.length; i++) energy[i] += tests[i].receiveEnergy(96);
        abort.receiveEnergy(96);
        if (abort.assembling() && abort.progress() >= 9) abort.cancel();
        if (ticks < 480) return false;
        check(abort.balance(2) == 1 && abort.pending() == 0 && abort.product().isEmpty(), "cancellation");
        check(restart.pending() == 0 && restart.balance(0) == 0, "charge only once");
        check(restartEnergy - restart.energy() == 1040, "paid work lost across restart");
        try (var tx = Transaction.openRoot()) {
            check(restart.port(Direction.DOWN).extract(ItemResource.of(new ItemStack(Items.COPPER_INGOT)), 1, tx) == 1,
                    "output simulation");
        }
        check(restart.product().is(Items.COPPER_INGOT) && restart.product().getCount() == 1, "rollback extraction");
        check(restart.takeProduct(64).getCount() == 1 && restart.takeProduct(64).isEmpty(), "single restart delivery");
        for (var type : MatterMaterial.ARCHIVE) {
            int i = type.ordinal();
            var bank = tests[i];
            var original = bank.takeProduct(64);
            check(original.getCount() == 1 && type.isSample(original), "reconstructed once " + type);
            check(bank.product().isEmpty() && bank.pending() == 0 && bank.stack(0).isEmpty() && bank.stack(1).isEmpty(),
                    "remaining inputs " + type);
            for (String symbol : ElementStock.SYMBOLS)
                check(bank.balances().get(symbol).equals(type.units().getOrDefault(symbol, 0)), type + " " + symbol);
            int expected = 2 * bank.library().recovery().get(type).cost() + bank.library().synthesis().get(type).cost();
            check(energy[i] - bank.energy() == expected && bank.installed(type), type + " energy and knowledge");
            check(bank.pack() && !bank.pack() && bank.takeProduct(1).is(ModItems.ELEMENT_CELL.get()),
                    "no second capsule " + type);
        }
        return true;
    }
}
