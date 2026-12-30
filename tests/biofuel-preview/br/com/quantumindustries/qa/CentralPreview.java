package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.client.gui.FactoryScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Calibration;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.BankSample;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.FactoryMenu;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CentralPreview extends FactoryScene<CentralPreview.View> {
    enum View { LINE, READER, COMPUTER, OVERVIEW, STOCK, FIND, LOCATION, ATOMS, DEVICES, ORDERS, MAP, FLOOR, ALL, SELECT, CUT, RESTORED, RETURN }
    private static final CentralPreview RUN = "central".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new CentralPreview() : null;
    private static final BlockPos BASE = ORIGIN.above(16), BANK = BASE.west(3), LAB = BASE.west(7),
            READER = BASE.east(3), BREAK = READER.west().below(), CORE = BASE.south(3).above();
    private ChamberRig rig;
    private QuantumComputer desk;
    private AtomicBank bank;
    private PlantBlockEntity lathe;
    private ServiceHatch battery;
    private volatile boolean shot;
    private boolean clicked;

    private CentralPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post e) {
        if (RUN != null && e.getEntity() instanceof ServerPlayer p) RUN.server(p);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post e) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post e) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 17 : 2000; }
    @Override protected boolean screen(View v) { return v.ordinal() >= View.COMPUTER.ordinal(); }
    @Override protected boolean clip(View v) { return v == View.LINE || v == View.READER; }
    @Override protected String result() { return "Live network query, accent-free search, atom ledger, cable loss and reconnect."; }

    private void build(ServerPlayer player, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        CabinetPreview.platform(level, BASE.west().north(), 12, 7);
        place(level, LAB, ModBlocks.CALIBRATION_CHAMBER.get());
        CabinetPreview.stand(player, LAB);
        var lab = (Calibration) level.getBlockEntity(LAB);
        check(lab.bind(player), "bind");
        for (int y = 0; y < 3; y++) lab.plan().build(player, y, false, 256);
        var survey = lab.plan().scan(level, player.getUUID());
        check(survey.ready(), "calibration chamber");
        battery = survey.port(FE_INLET);
        check(survey.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 12))
                && survey.port(MATERIAL_INLET).supply(new ItemStack(ModItems.RAW_CORE.get(), 6)), "charge");
        check(lab.command(player, Facility.Action.START), "pulses");
        rig = ChamberRig.at(player, level, CORE);
        rig.fill();
        place(level, BASE, ModBlocks.DATA_BUS.get());
        place(level, BASE.east(), Station.PRECISION_LATHE.block());
        place(level, BANK, ModBlocks.ATOMIC_BANK.get());
        bank = (AtomicBank) level.getBlockEntity(BANK);
        place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
        place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
        for (var material : MatterMaterial.ARCHIVE) {
            if (material != MatterMaterial.DIAMOND)
                bank.inventory().setItem(AtomicBank.CARDS + material.ordinal(), material.card());
        }
        check(bank.supply(BankSample.inventory(2731, 860, 1480, 396, 1548, 182)), "sealed stock");
        desk = rig.desk();
        lathe = (PlantBlockEntity) level.getBlockEntity(BASE.east());
        CabinetPreview.stand(player, rig.rack().getBlockPos());
        check(desk.bind(player), "owner");
        for (int i = -7; i <= 5; i++) place(level, BASE.east(i).below(), ModBlocks.DATA_BUS.get());
        for (int i = 0; i < 3; i++) {
            BlockPos port = READER.east(i);
            place(level, port, ModBlocks.STOCK_READER.get());
            ((ServiceHatch) level.getBlockEntity(port)).assign(player.getUUID());
            place(level, port.north(), Blocks.BARREL);
            place(level, port.north().above(), Blocks.SPRUCE_SLAB);
            var goods = (Container) level.getBlockEntity(port.north());
            goods.setItem(0, new ItemStack(Items.COPPER_INGOT, 61 - i * 7));
            goods.setItem(1, new ItemStack(ModItems.BRONZE_GEAR.get(), 42 - i * 5));
            goods.setItem(2, new ItemStack(Items.QUARTZ, 40));
            goods.setItem(3, new ItemStack(i == 0 ? Items.DIAMOND : i == 1 ? Items.IRON_INGOT : Items.REDSTONE, 19 + i * 13));
            goods.setItem(4, new ItemStack(RequestPart.PHASE_ROTOR.item(), 3 + i));
        }
        check(desk.supply(new ItemStack(Items.COPPER_INGOT, 50))
                && desk.supply(new ItemStack(RequestPart.BRONZE_INGOT.item(), 44))
                && desk.supply(new ItemStack(ModItems.PLANT_GREASE.get(), 26)), "stock");
        close(player);
    }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        shot = clicked = false;
        switch (v) {
            case LINE -> {
                build(player, level);
                camera(player, BASE.west(), 10.3, 15, 24, 1.1);
            }
            case READER -> {
                check(desk.request(RequestPart.BRONZE_GEAR, 16) && desk.request(RequestPart.TRANSMISSION_DRIVE, 1)
                        && desk.request(RequestPart.STELLAR_COMPASS, 1), "jobs");
                camera(player, READER.east(), 4.2, 154, 27, .9);
            }
            case COMPUTER -> CabinetPreview.stand(player, rig.rack().getBlockPos());
            case CUT -> place(level, BREAK, Blocks.AIR);
            case RESTORED -> place(level, BREAK, ModBlocks.DATA_BUS.get());
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        battery.receiveEnergy(512);
        rig.battery().receiveEnergy(512);
        desk.receiveEnergy(96);
        bank.receiveEnergy(96);
        lathe.receiveEnergy(64);
        if (v == View.COMPUTER && age == 5) rig.open(player);
        shot = age > (v == View.LINE ? 70 : v == View.READER ? 52 : 26) && desk.workAllowed();
        check(age < 310, "view timeout");
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (v == View.COMPUTER) return game.screen instanceof ComputerScreen;
        if (v == View.RETURN) {
            if (!clicked && game.screen instanceof FactoryScreen) { press(game, "central.back"); clicked = true; }
            return clicked && game.screen instanceof ComputerScreen;
        }
        if (v == View.OVERVIEW && game.screen instanceof ComputerScreen && !clicked) {
            press(game, "cpu.network");
            press(game, "central.open");
            clicked = true;
            return false;
        }
        if (!(game.screen instanceof FactoryScreen screen) || !(game.player.containerMenu instanceof FactoryMenu m)
                || m.report() == null) return false;
        var report = m.report();
        long stored = report.stock().stream().filter(l -> l.item() == Items.COPPER_INGOT && l.role() == FactoryReport.Role.STORED)
                .mapToLong(FactoryReport.Lot::amount).sum();
        switch (v) {
            case OVERVIEW -> check(stored == 162 && report.banks().getFirst().balance().getFirst() == 2731, "snapshot");
            case STOCK -> press(game, "central.stock");
            case FIND -> {
                check(screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_F, 0, GLFW.GLFW_MOD_CONTROL)), "focus");
                String term = game.getLanguageManager().getSelected().equals("en_us") ? "copper" : "cobre";
                for (char c : term.toCharArray()) {
                    if (c == 'e') screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_E, 0, 0));
                    check(screen.charTyped(new CharacterEvent(c)), "character " + c);
                }
                check(game.screen == screen && screen.getFocused() instanceof EditBox query && query.getValue().equals(term), "search");
            }
            case LOCATION -> BiofuelPanelPreview.click(game, (screen.width - 416) / 2. + 256, (screen.height - 282) / 2. + 196, false);
            case ATOMS -> press(game, "central.matter");
            case DEVICES -> press(game, "central.sites");
            case ORDERS -> press(game, "central.orders");
            case MAP -> press(game, "central.map");
            case FLOOR -> press(game, "central.next");
            case ALL -> press(game, "central.prev");
            case SELECT -> BiofuelPanelPreview.click(game, (screen.width - 416) / 2. + 223, (screen.height - 282) / 2. + 155, false);
            case CUT -> {
                if (stored != 0) return false;
                press(game, "central.home");
            }
            case RESTORED -> {
                if (stored != 162) return false;
                press(game, "central.stock");
            }
            default -> {}
        }
        return true;
    }
}
