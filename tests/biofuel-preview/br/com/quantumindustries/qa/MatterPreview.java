package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.BankScreen;
import br.com.quantumindustries.client.gui.PlantScreen;
import br.com.quantumindustries.client.matter.MatterRecipes;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.BankSample;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.BankMenu;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.research.MaterialBlueprintItem;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class MatterPreview extends FactoryScene<MatterPreview.View> {
    enum View {
        ANALYZER(40), SCAN(53), FILM(21), REPORT(28), BANK(27), MISSING(22), SPLIT(39), STORE(53),
        ORDER(27), DETACH(17), HOLD(21), FORM(48), INGOT(25), ELEMENTS(14), QUARTZ(14), CRATE(18), RESTORE(26), FINAL(32), TABLE(25);
        final int delay;
        View(int delay) { this.delay = delay; }
    }
    private static final MatterPreview RUN = "matter".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new MatterPreview() : null;
    private ItemStack sample = ItemStack.EMPTY;
    private AtomicBank bank;
    private PlantBlockEntity analyzer;
    private int accepted, held;
    private MatterPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return view.delay; }
    @Override protected boolean screen(View view) {
        return view == View.FILM || view == View.REPORT || view == View.ORDER || view == View.INGOT || view == View.ELEMENTS || view == View.QUARTZ || view == View.CRATE || view == View.TABLE;
    }
    @Override protected boolean clip(View view) { return view == View.SCAN || view == View.SPLIT || view == View.FORM; }
    @Override protected String result() {
        return "Diffraction card, two credits, one assembly across arm removal, one packed and restored Cu. 1080 + 1360 FE.";
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case ANALYZER -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                place(level, ORIGIN, ModBlocks.MATERIAL_ANALYZER.get());
                analyzer = (PlantBlockEntity) level.getBlockEntity(ORIGIN);
                camera(player, ORIGIN, 1.82, 148, 24);
            }
            case SCAN -> {
                check(analyzer.supply(new ItemStack(Items.COPPER_INGOT)), "copper");
                check(analyzer.supply(new ItemStack(ModItems.ANALYSIS_FILM.get())), "film");
                camera(player, ORIGIN, 1.51, 206, 19);
            }
            case FILM, ORDER, INGOT -> menu(player);
            case REPORT -> {}
            case BANK -> {
                close(player);
                var blueprint = analyzer.takeProduct(1);
                check(MatterMaterial.COPPER.permits(blueprint), "invalid issued card " + MaterialBlueprintItem.read(blueprint));
                sample = analyzer.takeProduct(1);
                check(sample.is(Items.COPPER_INGOT) && sample.getCount() == 1, "sample not returned");
                check(accepted - analyzer.energy() == 1080, "scan charge");
                analyzer = null;
                accepted = 0;
                place(level, ORIGIN, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(ORIGIN);
                check(bank.library().synthesis().size() == 6 && bank.library().recovery().size() == 8, "rates");
                check(!bank.request(MatterMaterial.COPPER, 1), "unlicensed request");
                for (var route : bank.library().recovery().values())
                    check(!route.material().sample().isEmpty(), "unregistered " + route.material());
                check(bank.accepts(AtomicBank.CARDS, blueprint), "card slot");
                bank.inventory().setItem(AtomicBank.CARDS, blueprint);
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                camera(player, ORIGIN, 2.6, 145, 24);
            }
            case MISSING -> {
                check(bank.supply(sample) && sample.isEmpty() && bank.supply(new ItemStack(Items.COPPER_INGOT)), "feed refused");
                camera(player, ORIGIN, 2.71, 185, 32);
            }
            case SPLIT -> {
                check(bank.reason() == AtomicBank.Reason.LEFT && bank.progress() == 0 && bank.energy() == accepted,
                        "free recovery without an arm");
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                camera(player, bank.armPos(false), 1.92, 208, 43);
            }
            case STORE -> camera(player, ORIGIN, 2.79, 164, 23);
            case DETACH -> {
                close(player);
                check(bank.pending() == 1 && bank.progress() > 0 && bank.balance(0) == 2, "order state");
                place(level, bank.armPos(true), Blocks.AIR);
                camera(player, ORIGIN, 2.51, 152, 17);
            }
            case HOLD -> {
                check(bank.reason() == AtomicBank.Reason.RIGHT && bank.balance(0) == 2 && bank.product().isEmpty(),
                        "lost atomic reservation");
                held = bank.progress();
            }
            case FORM -> {
                check(bank.progress() == held, "worked while arm was absent");
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                camera(player, bank.armPos(true), 1.83, 153, 18);
            }
            case CRATE -> {
                check(bank.balance(0) == 1 && bank.pending() == 0, "double debit");
                check(accepted - bank.energy() == 1360, "energy " + (accepted - bank.energy()));
            }
            case RESTORE -> {
                close(player);
                check(bank.balance(0) == 0, "packing did not debit");
                var cell = bank.takeMatching(1, item -> item.is(ModItems.ELEMENT_CELL.get()));
                check(cell.is(ModItems.ELEMENT_CELL.get()) && bank.supply(cell) && cell.isEmpty(), "cell transfer");
                camera(player, ORIGIN, 1.77, 161, 23);
            }
            case TABLE -> {
                for (var material : MatterMaterial.ARCHIVE)
                    bank.inventory().setItem(AtomicBank.CARDS + material.ordinal(), material.card());
                check(bank.supply(BankSample.inventory(248, 88, 4096, 502, 1600, 325,
                        304, 75, 37, 105, 64, 382, 18, 32, 25, 19, 76, 3, 1300, 708, 62, 346, 881, 672)),
                        "table sample");
                menu(player);
            }
            case FINAL -> {
                check(bank.balance(0) == 1 && bank.stack(AtomicBank.FEED).isEmpty(), "lost capsule");
                var item = bank.takeProduct(64);
                check(item.is(Items.COPPER_INGOT) && item.getCount() == 1 && bank.product().isEmpty(), "duplicate delivery");
                check(bank.installed(MatterMaterial.COPPER) && !bank.request(MatterMaterial.DIAMOND, 1), "archive");
                camera(player, ORIGIN, 2.84, 191, 22);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        if (age == 6 && (view == View.FILM || view == View.ORDER || view == View.INGOT || view == View.TABLE)) click(player, ORIGIN);
        accepted += analyzer == null ? bank.receiveEnergy(96) : analyzer.receiveEnergy(64);
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (view == View.FILM || view == View.REPORT) return game.screen instanceof PlantScreen;
        if (!(game.screen instanceof BankScreen) || !(game.player.containerMenu instanceof BankMenu menu)) return false;
        if (MatterRecipes.rates().synthesis().size() != 6) return false;
        if (view == View.TABLE) {
            TerminalHand.park(game);
            if (menu.balance(0) != 249 || menu.balance(2) != 4096 || menu.balance(23) != 672) return false;
            if (BiofuelPanelPreview.find(game, "bank.one") == null) return false;
            press(game, "bank.choose.quartz");
        }
        if (view == View.ORDER) {
            if (menu.balance(0) != 2 || menu.layout() != 3) return false;
            press(game, "bank.one");
        }
        if (view == View.ELEMENTS) {
            TerminalHand.park(game);
            TerminalHand.click(game, 118, 175, TerminalHand.LEFT, 0);
        }
        if (view == View.QUARTZ) {
            TerminalHand.click(game, 118, 175, TerminalHand.LEFT, 0);
            press(game, "bank.choose.quartz");
        }
        if (view == View.CRATE) {
            press(game, "bank.choose.copper");
            press(game, "bank.pack");
        }
        return true;
    }
}
