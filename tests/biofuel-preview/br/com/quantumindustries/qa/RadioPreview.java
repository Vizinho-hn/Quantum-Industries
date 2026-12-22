package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import br.com.quantumindustries.facility.CoreReactor;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.client.gui.FactoryScreen;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import br.com.quantumindustries.menu.*;
import br.com.quantumindustries.orders.*;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.qa.ChamberRig.ORIGIN;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class RadioPreview extends FactoryScene<RadioPreview.View> {
    enum View { BUILD, POWER, PANEL, LATHE, OPEN, ORDER, RESULT, BANK, BANK_PANEL, RETURN, REACTOR, DISPLAY, START, STOP, UNPLUG }
    private static final RadioPreview RUN = "radio".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new RadioPreview() : null;
    private static final BlockPos LATHE = ORIGIN.west(15), HUB = ORIGIN.east(18);
    private ChamberRig rig;
    private CoreReactor reactor;
    private PlantBlockEntity lathe;
    private ServiceHatch tank;
    private long saved;
    private RadioPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View view) { return switch(view) {
        case BUILD -> 157;
        case ORDER -> 120;
        case START -> 45;
        default -> 25;
    }; }
    @Override protected boolean screen(View view) { return view.ordinal()>=View.PANEL.ordinal() && view!=View.UNPLUG; }
    @Override protected String result() { return "No external cable. Owner-only Wi-Fi, native bank and lathe panels, one bronze gear, reactor generation, stop, removal and invalidation."; }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BUILD -> {
                rig = ChamberRig.install(player, level);
                rig.fill();
                place(level,ChamberRig.REAR,Blocks.AIR);
                CabinetPreview.stand(player,LATHE);
                place(level,LATHE,Station.PRECISION_LATHE.block());
                lathe = (PlantBlockEntity) level.getBlockEntity(LATHE);
                lathe.getBlockState().getBlock().setPlacedBy(level,LATHE,lathe.getBlockState(),player,ItemStack.EMPTY);
                check(lathe.ownedBy(player.getUUID()), "lathe owner");
                place(level,LATHE.north(),Station.PRECISION_LATHE.block());
                var bank = LATHE.south(3);
                place(level,bank,ModBlocks.ATOMIC_BANK.get());
                level.getBlockState(bank).getBlock().setPlacedBy(level,bank,level.getBlockState(bank),player,ItemStack.EMPTY);
                CabinetPreview.stand(player,HUB);
                place(level,HUB,ModBlocks.CORE_REACTOR.get());
                reactor = (CoreReactor) level.getBlockEntity(HUB);
                check(reactor.bind(player),"reactor owner");
                for(int i=0;i<reactor.plan().height();i++) {
                    reactor.plan().build(player,i,false,256);
                    reactor.plan().build(player,i,true,256);
                }
                var report = reactor.plan().scan(level,player.getUUID());
                check(report.ready(),"reactor "+report.problem());
                tank = report.port(WATER_INLET);
                check(report.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CORE_CHARGE.get())), "fuel");
                try (var tx = Transaction.openRoot()) {
                    check(tank.fluid(tank.face()).insert(FluidResource.of(Fluids.WATER), 1000, tx)==1000, "water");
                    tx.commit();
                }
                close(player);
                SupplyLinePreview.camera(player,ORIGIN,8.25,149,12,1.45);
            }
            case POWER -> {
                menu(player);
                check(rig.desk().workAllowed() && !WorkshopNetwork.scan(level,ORIGIN).reaches(LATHE),"unpaired");
                var pos = rig.rack().getBlockPos();
                var chip = new ItemStack(ModItems.WIRELESS_MODULE.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, chip);
                level.getBlockState(pos).useItemOn(chip,level,player,InteractionHand.MAIN_HAND,
                        new BlockHitResult(pos.getCenter(),net.minecraft.core.Direction.SOUTH,pos,false));
                var network = WorkshopNetwork.scan(level,ORIGIN);
                check(chip.isEmpty() && network.reaches(LATHE) && network.reaches(HUB)
                        && !network.reaches(LATHE.north()), "ownership");
                close(player);
                SupplyLinePreview.camera(player,ORIGIN,9.4,232,16,1.4);
            }
            case PANEL -> { menu(player); rig.open(player); }
            case ORDER -> {
                check(player.containerMenu instanceof PlantMenu pm && pm.position.equals(LATHE),"native lathe menu");
                player.closeContainer();
                check(rig.desk().supply(new ItemStack(RequestPart.BRONZE_INGOT.item(),2))
                        && rig.desk().supply(new ItemStack(ModItems.PLANT_GREASE.get())), "ingredients");
                check(rig.desk().request(RequestPart.BRONZE_GEAR,1),"remote craft");
                rig.open(player);
            }
            case RESULT -> check(rig.desk().delivered()==1 && rig.desk().inventory().countItem(RequestPart.BRONZE_GEAR.item())==1,
                    "delivery "+rig.desk().state());
            case RETURN -> {
                check(player.containerMenu instanceof BankMenu m && m.position.equals(LATHE.south(3)), "native bank menu");
                player.closeContainer();
                rig.open(player);
            }
            case START -> {
                check(player.containerMenu instanceof FacilityMenu m && m.remote() && m.machine()==reactor
                        && !m.clickMenuButton(player, Facility.Action.BUILD.ordinal()),"limited remote panel");
            }
            case STOP -> {
                saved = reactor.generated();
                check(saved>0 && reactor.running() && tank.water()<1000,"remote generation "+reactor.condition());
            }
            case UNPLUG -> {
                check(!reactor.enabled() && reactor.generated()>=saved,"shutdown");
                player.setShiftKeyDown(true);
                click(player,rig.rack().getBlockPos());
                player.setShiftKeyDown(false);
                check(!rig.rack().wireless() && !player.containerMenu.stillValid(player)
                        && !WorkshopNetwork.scan(level,ORIGIN).reaches(HUB), "radio revocation");
                System.out.println("RADIO_TEST 15 blocks gear=1, reactor 18 blocks FE="+reactor.generated()+" water left="+tank.water());
                close(player);
                SupplyLinePreview.camera(player,ORIGIN,9.35,168,9,1.5);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer user, ServerLevel level) {
        rig.battery().receiveEnergy(96);
        lathe.receiveEnergy(64);
        if (view==View.ORDER && age==36)
            check(lathe.reservedForDesk() && !new RemotePanel(rig.desk(),lathe).valid(user),"reservation");
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (view==View.START || view==View.STOP) {
            if (!(game.screen instanceof FacilityScreen)) return false;
            press(game,view==View.START?"facility.start":"facility.stop");
            return true;
        }
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report()==null) return false;
        switch(view) {
            case PANEL, RESULT, RETURN -> press(game,"cpu.network");
            case LATHE, BANK, REACTOR -> {
                // The list repeats the server's order, with the ME link right after the computer.
                var icon = view==View.LATHE ? Station.PRECISION_LATHE.block().asItem()
                        : view==View.BANK ? ModBlocks.ATOMIC_BANK.get().asItem() : ModBlocks.CORE_REACTOR.get().asItem();
                var nodes = m.report().nodes();
                int row = 0;
                while (nodes.get(row).icon() != icon) row++;
                TerminalHand.device(game, row + 1);
            }
            case OPEN, DISPLAY, BANK_PANEL -> press(game,"terminal.panel");
            default -> {}
        }
        return true;
    }
}
