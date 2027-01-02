package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;



record ChamberRig(Cabinet rack, QuantumComputer desk, ServiceHatch tank, ServiceHatch battery) {
    static final BlockPos ORIGIN = SupplyLinePreview.ORIGIN.above();
    static final BlockPos REAR = ORIGIN.north(3);
    static ChamberRig install(ServerPlayer player, ServerLevel level) {
        BlockPos console = ORIGIN.south(2).below();
        // Open the workshop wall so the camera can frame the whole cabinet from the courtyard.
        for (var pos : BlockPos.betweenClosed(ORIGIN.offset(-12,-1,7),ORIGIN.offset(12,5,8)))
            FactoryScene.place(level,pos.immutable(),Blocks.AIR);
        CabinetPreview.stand(player, console);
        for (var pos : BlockPos.betweenClosed(ORIGIN.offset(-2,-1,-2),ORIGIN.offset(2,3,2)))
            FactoryScene.place(level,pos.immutable(),Blocks.AIR);
        FactoryScene.place(level, ORIGIN, ModBlocks.QUANTUM_COMPUTER.get());
        var desk = (QuantumComputer)level.getBlockEntity(ORIGIN);
        FactoryScene.click(player,ORIGIN);
        if (player.containerMenu instanceof ComputerMenu || desk.workAllowed() || desk.request(RequestPart.STELLAR_COMPASS,1))
            throw new AssertionError("bare computer started");
        var rig = at(player, level, ORIGIN);
        for (int x=-3; x<=2; x++) FactoryScene.place(level,REAR.below().offset(x,0,0),ModBlocks.DATA_BUS.get());
        FactoryScene.place(level, ORIGIN.south(3).below(2),Blocks.POLISHED_ANDESITE);
        FactoryScene.menu(player);
        return rig;
    }
    /** Turns a fresh console into one saved before the roomy chamber, with its smaller footprint. */
    static void compact(Cabinet hub) {
        var registries = hub.getLevel().registryAccess();
        var tag = hub.saveWithoutMetadata(registries);
        tag.remove("margin");
        hub.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registries, tag));
        if (hub.plan().width() != 5 + 2 * hub.tier() || hub.roomy()) throw new AssertionError("compact save");
    }
    /** For scenes with their own layout. The console is in front of the computer and the data outlet three blocks behind it. */
    static ChamberRig at(ServerPlayer player, ServerLevel level, BlockPos core) {
        BlockPos console = core.south(2).below();
        CabinetPreview.stand(player, console);
        FactoryScene.place(level,console,ModBlocks.CABINET_CONSOLE.get());
        var rack = (Cabinet)level.getBlockEntity(console);
        compact(rack);
        if (!rack.bind(player)) throw new AssertionError("cabinet owner");
        for (int layer=0;layer<rack.plan().height();layer++) {
            rack.plan().build(player,layer,false,256);
            rack.plan().build(player,layer,true,256);
        }
        var report=rack.plan().scan(level,player.getUUID());
        if (!report.ready() || !rack.command(player,Facility.Action.START))
            throw new AssertionError("chamber "+report.problem());
        FactoryScene.place(level,core.north(3),ModBlocks.DATA_BUS.get());
        return new ChamberRig(rack,rack.computer(),report.port(HatchBlock.Type.CRYOGENIC_INLET), report.port(HatchBlock.Type.FE_INLET));
    }
    private void useGas(ServerPlayer user, ItemStack cylinder) {
        var pos = rack.getBlockPos();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        user.setItemInHand(hand, cylinder);
        user.level().getBlockState(pos).useItemOn(cylinder, user.level(), user, hand,
                new net.minecraft.world.phys.BlockHitResult(pos.getCenter(), net.minecraft.core.Direction.SOUTH, pos, false));
    }

    void installDilution(ServerPlayer user) {
        if (user.isCreative()) throw new AssertionError("survival required");
        var empty = ModItems.EMPTY_CYLINDER.get();
        var full = new ItemStack(ModItems.HELIUM4_CYLINDER.get(), 3);
        useGas(user,full);
        if (full.getCount()!=3 || !rack.command(user,Facility.Action.STOP)) throw new AssertionError("running fill");
        int before = user.getInventory().countItem(empty);
        useGas(user,full);
        useGas(user,full);
        if (full.getCount()!=2 || rack.dilution()) throw new AssertionError("duplicate helium");
        useGas(user,new ItemStack(ModItems.HELIUM3_CYLINDER.get()));
        if (!rack.dilution() || user.getInventory().countItem(empty)!=before+2) throw new AssertionError("closed loop");
        var registries = user.level().registryAccess();
        var tag = rack.saveWithoutMetadata(registries);
        var fresh = (Cabinet)rack.getType().create(rack.getBlockPos(),rack.getBlockState());
        fresh.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING,registries,tag));
        if (!fresh.dilution() || !rack.command(user,Facility.Action.START)) throw new AssertionError("helium reload");
        System.out.println("AE_TEST He-4 and He-3 installed, active and duplicate rejected, two empties, reload OK");
    }
    void fill() {
        if (!tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get()))) throw new AssertionError("fill chamber");
    }
    void open(ServerPlayer user) {
        if (!rack.command(user, Facility.Action.ACCESS) || !(user.containerMenu instanceof ComputerMenu))
            throw new AssertionError("access "+rack.condition()+" "+desk.energy()+" "+rack.liquid());
    }
}
