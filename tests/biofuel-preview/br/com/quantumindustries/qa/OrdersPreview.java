package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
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
public final class OrdersPreview extends FactoryScene<OrdersPreview.View> {
    enum View {
        WORKSHOP, CABLE, TERMINAL, CATALOG, MISSING, NETWORK, MELT, TURN, CONSOLE,
        ROUTE, ROTOR, GLASS, PRISM, TRACE, READY, DELIVERY
    }
    private static final OrdersPreview RUN = "orders".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new OrdersPreview() : null;
    private static final BlockPos ALLOY = ORIGIN.west(), TURN = ORIGIN.west(2), BOARD = ORIGIN.east();
    private PlantBlockEntity crucible, lathe, engraver;
    private QuantumComputer desk;
    private volatile boolean done;
    private int inserted;
    private OrdersPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return done ? 16 : 2000; }
    @Override protected boolean screen(View view) {
        return switch (view) {
            case CATALOG, MISSING, NETWORK, ROUTE, DELIVERY -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View view) {
        return switch (view) {
            case MELT, CONSOLE, ROUTE, DELIVERY -> age < 65;
            case TRACE -> age < 136;
            default -> false;
        };
    }
    private void feed(ItemLike item, int n) {
        var stack = new ItemStack(item, n);
        check(desk.supply(stack) && stack.isEmpty(), "stock " + item);
    }
    private PlantBlockEntity station(ServerLevel level, Station station, BlockPos pos) {
        place(level, pos, station.block());
        return (PlantBlockEntity) level.getBlockEntity(pos);
    }
    @Override protected String result() {
        return "One stellar compass by catalog click. Deficit, three linked stations, seven batches, two surplus bronze ingots.";
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        done = false;
        switch (view) {
            case WORKSHOP -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                for (int x = -2; x <= 1; x++) {
                    place(level, ORIGIN.offset(x, -2, 0), Blocks.DEEPSLATE_TILES);
                    place(level, ORIGIN.offset(x, -1, 0), ModBlocks.DATA_BUS.get());
                    place(level, ORIGIN.offset(x, -1, 1), Blocks.AIR);
                    place(level, ORIGIN.offset(x, -2, 1), Blocks.STONE_BRICKS);
                }
                place(level, ORIGIN, ModBlocks.QUANTUM_COMPUTER.get());
                desk = (QuantumComputer) level.getBlockEntity(ORIGIN);
                crucible = station(level, Station.INDUCTION_CRUCIBLE, ALLOY);
                lathe = station(level, Station.PRECISION_LATHE, TURN);
                engraver = station(level, Station.CIRCUIT_ENGRAVER, BOARD);
                feed(Items.COPPER_INGOT, 3);
                feed(RequestPart.TIN_INGOT.item(), 1);
                feed(ModItems.ETCHED_PROCESSOR.get(), 1);
                feed(ModItems.ECHO_CONDENSATE.get(), 1);
                feed(ModItems.CINDER_CRYSTAL.get(), 1);
                feed(ModItems.QUARTZ_GRIT.get(), 1);
                feed(Items.GLASS_PANE, 1);
                camera(player, ORIGIN, 3.18, 154, 26, .16);
            }
            case CABLE -> camera(player, ALLOY, 1.45, 189, 17, -.4);
            case TERMINAL -> {
                for (int x = -2; x <= 1; x++) place(level, ORIGIN.offset(x, -1, 1), Blocks.POLISHED_ANDESITE);
                camera(player, ORIGIN, 1.69, 153, 21);
            }
            case CATALOG, ROUTE, DELIVERY -> menu(player);
            case MISSING -> {}
            case NETWORK -> check(desk.state() == QuantumComputer.StateCode.MISSING
                    && desk.hint() == ModItems.PLANT_GREASE.get() && !desk.occupied(), "missing grease " + desk.hint());
            case MELT -> {
                close(player);
                check(desk.devices() == 3 && desk.cables() == 4, "unexpected network");
                feed(ModItems.PLANT_GREASE.get(), 1);
                camera(player, ALLOY, 1.54, 193, 18);
            }
            case TURN -> camera(player, TURN, 1.72, 211, 28);
            case CONSOLE -> camera(player, ORIGIN, 1.51, 166, 18);
            case ROTOR -> {
                close(player);
                camera(player, TURN, 2.18, 152, 21);
            }
            case GLASS -> camera(player, ALLOY, 2.92, 192, 26);
            case PRISM -> camera(player, BOARD, 1.81, 146, 24);
            case TRACE -> camera(player, BOARD, 1.48, 197, 31);
            case READY -> camera(player, ORIGIN, 2.76, 165, 29);
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        if (age == 6 && (view == View.CATALOG || view == View.ROUTE || view == View.DELIVERY)) click(player, ORIGIN);
        inserted += desk.receiveEnergy(96) + crucible.receiveEnergy(64) + lathe.receiveEnergy(64) + engraver.receiveEnergy(64);
        done = switch (view) {
            case MELT -> crucible.progress() >= 55;
            case TURN -> lathe.progress() >= 55;
            case CONSOLE -> desk.operations() >= 2 && engraver.progress() >= 45;
            case ROUTE -> desk.operations() >= 2 && age >= 32;
            case ROTOR -> desk.operations() >= 3 && lathe.progress() >= 84;
            case GLASS -> desk.operations() >= 4 && lathe.progress() >= 35;
            case PRISM -> desk.operations() >= 5 && engraver.progress() >= 91;
            case TRACE -> desk.operations() >= 6 && engraver.progress() >= 145;
            case READY -> desk.delivered() == 1;
            case DELIVERY -> {
                check(desk.queued() == 0 && desk.operations() == 7 && !desk.occupied(), "incomplete order");
                check(desk.inventory().getItem(QuantumComputer.INPUT_END).is(ModItems.STELLAR_COMPASS.get()), "compass");
                check(desk.inventory().countItem(RequestPart.BRONZE_INGOT.item()) == 2, "surplus");
                check(inserted - desk.energy() - crucible.energy() - lathe.energy() - engraver.energy() ==
                        700 + 400 + 1760 + 1920 + 162 + 1760 + 4800 + 280, "meter");
                yield age >= 34;
            }
            case WORKSHOP -> age >= 40;
            default -> age >= 26;
        };
        check(age < 310, "stalled " + desk.operations() + " " + desk.state() + " " + desk.hint());
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu)) return false;
        if (view == View.CATALOG) press(game, "cpu.parts");
        if (view == View.MISSING) {
            int i = RequestPart.STELLAR_COMPASS.ordinal();
            BiofuelPanelPreview.click(game, (game.screen.width - 416) / 2 + 204 + 18 * (i % 10),
                    (game.screen.height - 282) / 2 + 58 + 21 * (i / 10), false);
            press(game, "cpu.submit");
        }
        if (view == View.NETWORK) press(game, "cpu.network");
        return true;
    }
}
