package br.com.quantumindustries.qa;

import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingPlan;
import appeng.blockentity.crafting.PatternProviderBlockEntity;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import appeng.api.networking.pathing.ChannelMode;
import br.com.quantumindustries.orders.IndustrialController;
import br.com.quantumindustries.orders.IndustrialController.Status;
import appeng.api.networking.GridHelper;
import appeng.api.parts.PartHelper;
import appeng.api.util.AEColor;
import appeng.core.definitions.AEParts;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.storage.DriveBlockEntity;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.ChamberRig.ORIGIN;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class TerminalPreview extends FactoryScene<TerminalPreview.View> {
    enum View { VACUUM, CHILLING, STABILIZING, CHAMBER, DETAIL, STOCK, SEARCH, TAKE, MACHINES, SELECT, PAUSED, RESUMED, NETWORK, CRAFT, DIAGNOSIS, MANUAL, SUPPLIED,
        CHANNELS, BOOSTED, CPU, DUAL, MAXIMUM, OVERLOAD, BLACKOUT, ASSEMBLY, CONTROL, WEST, EAST, DISABLE, OFFLINE, STOP, RESET, BROKEN }
    private static final TerminalPreview RUN = "terminal".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new TerminalPreview() : null;
    private static final BlockPos PORT = ChamberRig.REAR.above();
    private ChamberRig rig;
    private static final BlockPos HUB = PORT.north(4);
    private boolean seeded, asked;
    private int energy, coolant;
    private java.util.concurrent.Future<ICraftingPlan> plan;
    private boolean submitted;
    private volatile boolean assembled, restored;
    private boolean blackout;
    private QuantumComputer desk;
    private PlantBlockEntity plant;
    private TerminalPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @Override protected int duration(View view) { return switch (view) {
        case VACUUM -> 25;
        case CHILLING -> 48;
        case STABILIZING -> 41;
        case CHAMBER -> 60;
        case STOCK -> 35;
        case OVERLOAD -> 86;
        case BLACKOUT -> restored ? 20 : 1200;
        case ASSEMBLY -> assembled ? 92 : 2600;
        case BOOSTED, CONTROL, WEST, EAST, DISABLE -> 80;
        case CPU, DUAL, MAXIMUM -> 20;
        case SUPPLIED -> 50;
        case STOP, BROKEN -> 35;
        case RESET -> 160;
        default -> 25;
    }; }
    @Override protected int timeoutTicks() { return 2700; }
    @Override protected boolean screen(View view) { return view!=View.CHAMBER && view!=View.DETAIL && view.ordinal()<View.STOP.ordinal(); }
    @Override protected String result() { return "ME cell, CPU, keyboard search, withdrawal, remote pause/resume, manual input race, automatic ME supply, FE blackout with 64 busy CPUs, pause during assembly, one-click CPU withdrawal, 9 channels, 64 concurrent virtual 4 KiB CPUs, two separate cable branches, 288 FE/t, one sealed bath, He-3 + He-4 dilution, bare and dry lockout, stop/restart, broken glass, disconnect."; }
    private void ae(ServerLevel level, BlockPos pos, String name) {
        place(level, pos, BuiltInRegistries.BLOCK.getValue(Identifier.parse("ae2:" + name)));
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case VACUUM -> {
                rig = ChamberRig.install(player,level);
                rig.installDilution(player);
                desk = rig.desk();
                place(level, ChamberRig.REAR.west(2), Station.INDUCTION_CRUCIBLE.block());
                place(level, ChamberRig.REAR.west(3), Station.PRECISION_LATHE.block());
                place(level, ChamberRig.REAR.east(2), Station.CIRCUIT_ENGRAVER.block());
                plant = (PlantBlockEntity) level.getBlockEntity(ChamberRig.REAR.west(2));
                ae(level,PORT,"interface");
                ae(level,PORT.west(),"drive");
                ae(level,PORT.above(),"creative_energy_cell");
                var drive=(DriveBlockEntity)level.getBlockEntity(PORT.west());
                drive.getInternalInventory().setItemDirect(0,new ItemStack(
                        BuiltInRegistries.ITEM.getValue(Identifier.parse("ae2:item_storage_cell_1k"))));
                for (var item : java.util.List.of(Items.COPPER_INGOT,RequestPart.TIN_INGOT.item(),
                        ModItems.ETCHED_PROCESSOR.get(),ModItems.ECHO_CONDENSATE.get(),ModItems.CINDER_CRYSTAL.get(),
                        ModItems.QUARTZ_GRIT.get(),Items.GLASS_PANE)) desk.supply(new ItemStack(item,4));
            }
            case CHILLING -> check(!desk.workAllowed() && !rig.rack().command(player,Facility.Action.ACCESS),"partial vacuum");
            case STABILIZING -> check(!desk.workAllowed() && rig.rack().vacuum()==100 && rig.rack().refrigeration()>0,"cooling");
            case CHAMBER -> {
                check(!desk.workAllowed() && rig.rack().stability()<100,"premature boot");
                player.closeContainer();
                close(player);
                SupplyLinePreview.camera(player,ORIGIN,14.2,158,10,1.45);
            }
            case DETAIL -> SupplyLinePreview.camera(player,ORIGIN,8.6,175,5,1.49);
            case STOCK -> {
                menu(player);
                check(desk.workAllowed() && rig.rack().liquid()==1000,"not prepared "+rig.rack().condition());
                check(rig.rack().cooling()==4*rig.rack().fins()+4,"dilution capacity");
                System.out.println("AE_TEST stable at simulated 10 mK, cooling="+rig.rack().cooling());
                rig.open(player);
            }
            case SEARCH -> {
                var link = TerminalLink.read(0,player,desk);
                check(link.cpus()==0 && link.bytes()==0,"crafting CPU "+link.cpus()+" bytes "+link.bytes());
            }
            case MACHINES -> {
                check(player.getInventory().countItem(Items.DIAMOND)==64, "withdrawal");
                check(TerminalLink.read(0,player,desk).stock().get(Items.DIAMOND)==960L, "ME conservation");
            }
            case RESUMED -> check(plant.paused(),"not paused");
            case NETWORK -> {
                check(!plant.paused(),"not resumed");
                check(player.containerMenu instanceof ComputerMenu m && m.showingFaces
                    && m.quickMoveStack(player, 0).isEmpty(),"hidden slot");
            }
            case CRAFT -> check(desk.request(RequestPart.STELLAR_COMPASS,1),"order");
            case DIAGNOSIS -> check(desk.state()==QuantumComputer.StateCode.MISSING
                    && desk.hint()==ModItems.PLANT_GREASE.get(),"expected grease, got "+desk.state()+" "+desk.hint());
            case MANUAL -> {
                // Supply the old hint and change the blocker in the same tick as enabling automation.
                var menu = (ComputerMenu)player.containerMenu;
                check(menu.clickMenuButton(player,ComputerMenu.INDUSTRIAL + IndustrialController.AUTO), "auto on");
                replaceInput(Items.GLASS_PANE,4, new ItemStack(ModItems.PLANT_GREASE.get()));
            }
            case SUPPLIED -> {
                check(desk.industrial().supplied()==0 && desk.hint()==Items.GLASS_PANE, "stale deficit "+desk.hint());
                check(TerminalLink.read(0,player,desk).stock().get(ModItems.PLANT_GREASE.get())==16L, "duplicate import");
                var menu = (ComputerMenu)player.containerMenu;
                check(menu.clickMenuButton(player,ComputerMenu.INDUSTRIAL + IndustrialController.AUTO), "auto off");
                replaceInput(ModItems.PLANT_GREASE.get(),1, new ItemStack(Items.GLASS_PANE,4));
            }
            case CHANNELS -> {
                check(desk.industrial().supplied()==1, "auto supply "+desk.industrial().requested()+" "+desk.industrial().status());
                check(TerminalLink.read(0,player,desk).stock().get(ModItems.PLANT_GREASE.get())==15L,"supply");
            }
            case CPU -> check(desk.industrial().active()==1,"channels "+desk.industrial().status());
            case DUAL -> check(TerminalLink.read(0,player,desk).cpus()==1, "one virtual CPU");
            case MAXIMUM -> check(TerminalLink.read(0,player,desk).cpus()==2, "two virtual CPUs");
            case OVERLOAD -> {
                verifyCpu(player);
                check(rig.tank().product().is(ModItems.EMPTY_CYLINDER.get()) && rig.tank().product().getCount()==1,"chamber return");
                var providerPos = PORT.west(2);
                ae(level, providerPos, "pattern_provider");
                var provider = (PatternProviderBlockEntity)level.getBlockEntity(providerPos);
                var diamonds = java.util.stream.IntStream.range(0,9).mapToObj(i -> new ItemStack(Items.DIAMOND)).toList();
                var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING,CraftingInput.of(3,3,diamonds),level).orElseThrow();
                var pattern = PatternDetailsHelper.encodeCraftingPattern(recipe,diamonds.toArray(ItemStack[]::new),
                        new ItemStack(Items.DIAMOND_BLOCK),false,false);
                provider.getLogic().getPatternInv().setItemDirect(0,pattern);
            }
            case ASSEMBLY -> {
                check(TerminalLink.read(0,player,desk).busy()==64, "64 independent busy CPUs");
                check(!((ComputerMenu)player.containerMenu).clickMenuButton(player,ComputerMenu.REMOVE_CPU), "busy CPU removed");
                var saved = desk.saveWithoutMetadata(level.registryAccess());
                var restored = new QuantumComputer(ORIGIN, desk.getBlockState());
                restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(), saved));
                restored.setLevel(level);
                check(restored.industrial().processors()==64 && !restored.industrial().canReduce(), "busy CPU reload");
                desk.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess(),
                        restored.saveWithoutMetadata(level.registryAccess())));
                check(!desk.industrial().canReduce(),"jobs lost when applying save");
                System.out.println("AE_TEST 64 busy CPUs, job state recovered on deserialization");
                ae(level, PORT.west(2).above(), "molecular_assembler");
            }
            case CONTROL -> {
                checkOutput(player);
                check(rig.rack().used()==1000 && desk.bathLevel()>0, "sealed bath");
                for (int i=2;i<=8;i++) place(level,PORT.west(i),Blocks.AIR);
                var menu = (ComputerMenu)player.containerMenu;
                menu.clickMenuButton(player,ComputerMenu.INDUSTRIAL + IndustrialController.CHANNELS);
                for (int i=1; i<=3; i++) ae(level,PORT.north(i),"interface");
                ae(level,HUB,"controller");
                for (var cable : java.util.List.of(HUB.west(),HUB.east())) {
                    check(PartHelper.setPart(level,cable,null,player,AEParts.SMART_CABLE.item(AEColor.TRANSPARENT))!=null,
                            "smart cable "+cable);
                    for (int i=1;i<=4;i++) ae(level,cable.above(i),"interface");
                    for (int i=1;i<=5;i++) ae(level,cable.north(i),"interface");
                }
            }
            case WEST -> {
                verifyBranches(level,8,8);

            }
            case EAST -> verifyBranches(level,Integer.MAX_VALUE,8);
            case DISABLE -> {
                verifyBranches(level,8,Integer.MAX_VALUE);
                verifyCpu(player);
                var menu = (ComputerMenu)player.containerMenu;
                check(menu.canReduce(),"idle CPUs");
            }
            case STOP -> {
                player.closeContainer();
                check(rig.rack().command(player,Facility.Action.STOP) && !desk.workAllowed(), "stop");
                close(player);
                SupplyLinePreview.camera(player,ORIGIN,14.2,158,10,1.45);
            }
            case RESET -> {
                menu(player);
                check(!rig.rack().command(player,Facility.Action.ACCESS) && !desk.workAllowed(),"blocked panel");
                check(rig.rack().command(player,Facility.Action.START),"restart");
            }
            case BROKEN -> {
                check(desk.workAllowed() && rig.rack().used()==1000,"resume with same bath");
                rig.open(player);
                place(level, ORIGIN.south(2).above(), Blocks.AIR);
            }
            case OFFLINE -> {
                var link=TerminalLink.read(0,player,desk);
                check(link.cpus()==0 && link.bytes()==0 && desk.industrial().active()==0, "withdraw all CPUs");
                verifyBranches(level,8,8);
                place(level,PORT,Blocks.AIR);
                var m = (ComputerMenu)player.containerMenu;
                m.clickMenuButton(player,ComputerMenu.SHOW_MACHINE_SLOTS);
                check(!m.execute(player,new TerminalLink.Request(m.containerId,TerminalLink.Action.WITHDRAW,
                        Items.DIAMOND,1,ORIGIN)), "disconnected extraction");
                m.clickMenuButton(player,ComputerMenu.HIDE_MACHINE_SLOTS);
                check(TerminalLink.read(0,player,desk).stock().isEmpty(),"stale link");
            }
            default -> {}
        }
    }
    /** Starve the core while its CPUs are busy. Capacity must go, jobs must stay. */
    private void blackout(ServerPlayer player, ServerLevel level) {
        if (restored) return;
        var grid = GridHelper.getNodeHost(level,PORT).getGridNode(Direction.SOUTH).getGrid();
        if (!blackout) {
            if (desk.industrial().status()!=Status.POWER) return;
            check(desk.industrial().active()==0 && desk.industrial().consumption()==0, "unpaid boost");
            check(grid.getPathingService().getChannelMode()==ChannelMode.DEFAULT, "unpaid channels");
            check(TerminalLink.read(0,player,desk).cpus()==0, "unpaid CPUs");
            var menu = (ComputerMenu)player.containerMenu;
            check(!menu.clickMenuButton(player,ComputerMenu.REMOVE_CPUS) && desk.industrial().processors()==64, "busy CPUs withdrawn");
            System.out.println("AE_TEST FE blackout, 0 CPUs, channel mode "+grid.getPathingService().getChannelMode()+", 64 jobs kept");
            blackout = true;
        } else if (desk.industrial().status()==Status.ONLINE) {
            var link = TerminalLink.read(0,player,desk);
            if (link.cpus()!=64) return;
            check(link.busy()==64 && desk.industrial().active()==3
                    && grid.getPathingService().getChannelMode()==ChannelMode.INFINITE, "restore "+link.busy());
            System.out.println("AE_TEST power restored, 64 busy CPUs, 288 FE/t");
            restored = true;
        }
    }
    private void checkOutput(ServerPlayer player) {
                var level = player.level();
                verifyCpu(player);
                var stock = TerminalLink.read(0,player,desk).stock();
                check(submitted && stock.getOrDefault(Items.DIAMOND_BLOCK,0L)==64L && stock.get(Items.DIAMOND)==384L,
                        "craft output "+stock.get(Items.DIAMOND_BLOCK)+" diamonds "+stock.get(Items.DIAMOND));
                System.out.println("AE_TEST output 64 diamond blocks from 576 diamonds, remaining "+stock.get(Items.DIAMOND));
                var node = GridHelper.getNodeHost(level,PORT).getGridNode(Direction.SOUTH);
                var path = node.getGrid().getPathingService();
                System.out.println("AE_TEST channels="+path.getUsedChannels()+" mode="+path.getChannelMode());
                check(node.isActive() && path.getUsedChannels()>=9 && path.getChannelMode()==ChannelMode.INFINITE, "overload");
    }
    private void replaceInput(net.minecraft.world.item.Item old, int count, ItemStack replacement) {
        for (int i=0; i<QuantumComputer.INPUT_END; i++) {
            if (!desk.inventory().getItem(i).is(old)) continue;
            check(desk.inventory().removeItem(i,count).getCount()==count && desk.supply(replacement),"swap "+old);
            return;
        }
        throw new AssertionError("no input "+old);
    }
    private void verifyBranches(ServerLevel level, int west, int east) {
        for (var pos : java.util.List.of(HUB.west(),HUB.east())) {
            var cable=PartHelper.getPart(level,pos,null).getGridNode();
            int expected=pos.equals(HUB.west()) ? west : east;
            int active=0;
            for (int i=1;i<=4;i++)
                if (GridHelper.getNodeHost(level,pos.above(i)).getGridNode(Direction.DOWN).isActive()) active++;
            for (int i=1;i<=5;i++)
                if (GridHelper.getNodeHost(level,pos.north(i)).getGridNode(Direction.SOUTH).isActive()) active++;
            var mode = cable.getGrid().getPathingService();
            System.out.println("AE_TEST cable "+pos+" "+active+" active, "+cable.getUsedChannels()+"/"+cable.getMaxChannels()
                    +" expected="+expected+" "+mode.getControllerState()+" "+mode.getChannelMode());
            check(mode.getChannelMode()==ChannelMode.DEFAULT && cable.getMaxChannels()==expected
                    && active==Math.min(9,expected), "isolated channel capacity");
        }
    }
    private void verifyCpu(ServerPlayer player) {
        var link = TerminalLink.read(0,player,desk);
        System.out.println("AE_TEST cpu="+link.cpus()+" bytes="+link.bytes()+" active="+desk.industrial().active()
                +" status="+desk.industrial().status()+" N2="+desk.bathLevel());
        check(link.cpus()==64 && link.bytes()==262144 && desk.industrial().active()==3, "missing 4K");
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        if (view==View.VACUUM && age==4) click(player,rig.rack().getBlockPos());
        if (view==View.CHILLING && age==21) {
            check(!desk.workAllowed() && rig.rack().condition()==Facility.Condition.COOLANT
                    && !rig.rack().command(player, Facility.Action.ACCESS), "dry chamber "+rig.rack().condition());
            rig.fill();
        }
        if (view.ordinal() >= View.CHANNELS.ordinal() && view.ordinal() < View.OFFLINE.ordinal()
                && !(player.containerMenu instanceof ComputerMenu) && age % 20 == 5) rig.open(player);
        if (view==View.BLACKOUT) blackout(player,level);
        // Finished parts must still reach their job while the owner has the queue paused.
        if (view==View.ASSEMBLY && (age==60 || age==180)) {
            check(TerminalLink.read(0,player,desk).busy()>0 || age==180, "no job to pause");
            desk.setPaused(age==60);
        }
        if (view==View.ASSEMBLY && age==170) check(desk.industrial().status()==Status.PAUSED && desk.industrial().active()==0,"pause");
        if (view!=View.OVERLOAD && view!=View.BLACKOUT || view==View.OVERLOAD && age!=10 || blackout) rig.battery().receiveEnergy(512);
        if (view==View.BROKEN && age==24) {
            check(!desk.workAllowed() && !(player.containerMenu instanceof ComputerMenu), "broken chamber still open");
            close(player);
            SupplyLinePreview.camera(player,ORIGIN,14.2,158,10,1.45);
            System.out.println("AE_TEST bare, dry, stopped and broken blocked, resume on one cylinder");
        }
        if (view==View.OVERLOAD && age>=60 && !submitted) {
            var terminal = GridHelper.getNodeHost(level, PORT).getGridNode(Direction.SOUTH);
            var grid = terminal.getGrid();
            var service = grid.getCraftingService();
            var source = IActionSource.ofPlayer(player);
            if (plan==null) {
                var key = AEItemKey.of(Items.DIAMOND_BLOCK);
                var store = grid.getStorageService().getInventory().getAvailableStacks();
                System.out.println("AE_TEST diamonds="+store.get(AEItemKey.of(Items.DIAMOND))+" channels="
                        +grid.getPathingService().getUsedChannels()+" patterns="+service.getCraftingFor(key));
                check(!service.getCraftingFor(key).isEmpty(),"pattern unavailable");
                var requester = new ICraftingSimulationRequester() {
                    @Override public IActionSource getActionSource() { return source; }
                    @Override public IGridNode getGridNode() { return terminal; }
                };
                plan = service.beginCraftingCalculation(level,requester,key,1,CalculationStrategy.REPORT_MISSING_ITEMS);
            } else if (plan.isDone()) {
                ICraftingPlan job;
                try { job = plan.get(); } catch (Exception ex) { throw new AssertionError(ex); }
                job.missingItems().forEach(e -> System.out.println("AE_TEST missing "+e.getKey()+" x"+e.getLongValue()));
                job.usedItems().forEach(e -> System.out.println("AE_TEST used "+e.getKey()+" x"+e.getLongValue()));
                for (var cpu : service.getCpus()) {
                    check(cpu.getAvailableStorage()==4096, "virtual CPU bytes");
                    var result = service.submitJob(job,null,cpu,true,source);
                    check(result.successful(), "craft failed "+result.errorCode());
                    System.out.println("AE_TEST submitted diamond block to "+cpu.getName().getString());
                }
                check(service.getCpus().stream().filter(c -> c.isBusy()).count()==64, "parallel jobs");
                submitted=true;
            }
        }
        if (view==View.ASSEMBLY && age>=80 && age%10==0) {
            var link=TerminalLink.read(0,player,desk);
            assembled=link.stock().getOrDefault(Items.DIAMOND_BLOCK,0L)==64L && link.busy()==0;
        }
        if (view==View.ASSEMBLY && age==48) {
            for (int i=3; i<=8; i++) ae(level, PORT.west(i), "interface");
        }
        if (view==View.OVERLOAD && age==9) {
            energy=desk.energy()+rig.battery().energy();
            coolant=(int)desk.fees();
        }
        if (view==View.OVERLOAD && age==10) {
            int debit = energy - desk.energy() - rig.battery().energy() - ((int)desk.fees()-coolant);
            check(debit==288, "AE2 debit "+debit);
            System.out.println("AE_TEST 288 FE/t, N2 bath "+desk.bathLevel()+" charged "+rig.rack().used());
        }
        if (age%40==0) System.out.println("AE_TEST "+view+" "+age+" "+desk.industrial().status()+" FE="+desk.energy()
                +" N2="+desk.bathLevel()+" "+rig.rack().condition());
        for (int i : new int[]{-3,-2,2}) ((PlantBlockEntity)level.getBlockEntity(ChamberRig.REAR.offset(i,0,0))).receiveEnergy(64);
        if (view == View.STOCK && age >= 1 && !seeded) {
            var node = GridHelper.getNodeHost(level,PORT).getGridNode(Direction.SOUTH);
            if (!node.isActive()) {
                if (age % 20 == 0) System.out.println("ME_BOOT power=" + node.isPowered() + " boot="
                        + node.hasGridBooted() + " channels=" + node.meetsChannelRequirements());
                check(age < 170, "ME interface offline");
                return;
            }
            seeded = true;
            var storage = node.getGrid().getStorageService().getInventory();
            var source = IActionSource.ofPlayer(player);
            check(storage.insert(AEItemKey.of(Items.DIAMOND),1024,Actionable.MODULATE,source)==1024,"ME drive");
            storage.insert(AEItemKey.of(ModItems.PLANT_GREASE.get()),16,Actionable.MODULATE,source);
            int n = 0;
            // No glass here: the processor would turn it into panes and clear the blocker that MANUAL sets up.
            for (var item : java.util.List.of(Items.GOLD_INGOT,Items.IRON_INGOT,Items.REDSTONE,Items.QUARTZ,
                    Items.LAPIS_LAZULI,Items.COAL,Items.EMERALD,Items.GLOWSTONE_DUST,Items.COPPER_INGOT,Items.ENDER_PEARL,
                    Items.STRING,Items.AMETHYST_SHARD,Items.OBSIDIAN,Items.SLIME_BALL,Items.NETHERITE_INGOT,
                    Items.IRON_BLOCK,Items.GOLD_BLOCK,Items.COPPER_BLOCK,Items.BLAZE_POWDER,Items.REPEATER,
                    Items.HOPPER,Items.PISTON,Items.COMPARATOR,Items.REDSTONE_TORCH,Items.CHEST,Items.CRAFTER))
                storage.insert(AEItemKey.of(item),128-3*n++,Actionable.MODULATE,source);
        }
        if (view==View.OFFLINE && age==20)
            check(((ComputerMenu)player.containerMenu).link().stock().isEmpty(),"menu still connected");
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (view==View.STOP || view==View.RESET || view==View.BROKEN || view==View.CHAMBER || view==View.DETAIL) return true;
        if (view.ordinal()<View.CHAMBER.ordinal()) return game.screen instanceof br.com.quantumindustries.client.gui.FacilityScreen;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.link()==null || m.report()==null) return false;
        if (view == View.WEST || view == View.EAST || view == View.DISABLE) {
            if (!m.link().route().controller() && m.link().route().cable()==null) return false;
            if (BiofuelPanelPreview.find(game, "terminal.cable_next")==null) {
                if (BiofuelPanelPreview.find(game, "terminal.run_all")==null) press(game,"cpu.network");
                else TerminalHand.device(game,1);
                return false;
            }
        }
        switch (view) {
            case STOCK -> { return m.link().stock().containsKey(Items.DIAMOND); }
            case SEARCH -> TerminalHand.find(game,Items.DIAMOND);
            case TAKE -> {
                // One click fills the hand from ME, the next one drops the stack in the inventory.
                if (m.getCarried().isEmpty()) {
                    if (game.player.getInventory().countItem(Items.DIAMOND)==64) return true;
                    if (!asked) TerminalHand.cell(game,0,TerminalHand.LEFT,0);
                    asked = true;
                } else TerminalHand.click(game,193,205,TerminalHand.LEFT,0);
                return false;
            }
            case MACHINES -> press(game,"cpu.network");
            case SELECT -> {
                int row = 0;
                while (m.report().nodes().get(row).icon()!=Station.INDUCTION_CRUCIBLE.block().asItem()) row++;
                TerminalHand.device(game,row+1);
            }
            case PAUSED -> press(game,"bio.pause");
            case RESUMED -> press(game,"bio.run");
            case NETWORK, CHANNELS -> TerminalHand.device(game,1);
            case CRAFT -> press(game,"terminal.craft");
            case DIAGNOSIS -> press(game,"terminal.ai");
            case SUPPLIED -> { press(game,"cpu.network"); press(game,"terminal.auto"); }
            case BOOSTED -> press(game,"terminal.boost");
            case CPU, DUAL -> press(game,"terminal.cpu_more");
            case MAXIMUM -> press(game,"terminal.max_cpu");
            case WEST -> { press(game,"terminal.cable_next"); press(game,"terminal.boost"); }
            case EAST -> press(game,"terminal.cable_next");
            case DISABLE -> { press(game,"terminal.cpu_none"); press(game,"terminal.boost"); }
        }
        return true;
    }
}
