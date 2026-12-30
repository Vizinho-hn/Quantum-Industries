package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.entity.RotaryConversionBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.relay.OrbitFixture;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.qa.OrbitPreview.BASE;

final class OrbitalLinkPreview extends FactoryScene<OrbitalLinkPreview.View> {
    enum View { END, CHAMBER, LOCAL, LOCAL_DONE, LINK, PARALLEL, UNPLUG, COMPLETE, FALLBACK, RESULT,
        NETHER, NETHER_JOBS, NETHER_DONE, REVOKE, REVOKED }
    private final OrbitPreview orbit = new OrbitPreview();
    private final PlantBlockEntity[] lathes = new PlantBlockEntity[5];
    private ChamberRig rig;
    private ItemStack plan, stale;
    private long started, baseline, accelerated;
    private boolean built, done, measured;
    private volatile boolean shot;

    OrbitalLinkPreview() { super(View.values()); }
    @Override protected int duration(View view) {
        return !shot ? 2000 : view==View.PARALLEL || view==View.NETHER_JOBS || view==View.LOCAL ? 35 : 15;
    }
    @Override protected int timeoutTicks() { return 1400; }
    @Override protected boolean screen(View view) { return view.ordinal() >= View.LOCAL.ordinal() && view!=View.NETHER && view!=View.REVOKE; }
    @Override protected String result() {
        return "End to Overworld. Five gears in " + baseline + " ticks locally and " + accelerated
                + " with three remote jobs. Paid 360 FE and 18 mB. Disconnect and fallback OK. Nether used three more nodes. Revocation OK.";
    }

    private static final BlockPos MOTOR = ChamberRig.ORIGIN.offset(-7,-1,3);
    private static RotaryConversionBlockEntity rotor(ServerLevel level) {
        return (RotaryConversionBlockEntity)level.getBlockEntity(MOTOR);
    }
    private void use(ServerPlayer user, BlockPos pos, ItemStack stack) {
        var level = user.level();
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        level.getBlockState(pos).useItemOn(stack, level, user, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        user.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
    private void order(ServerPlayer p, int n) {
        p.closeContainer();
        var cpu = rig.desk();
        check(cpu.supply(new ItemStack(RequestPart.BRONZE_INGOT.item(), 2*n))
                && cpu.supply(new ItemStack(ModItems.PLANT_GREASE.get(), n))
                && cpu.request(RequestPart.BRONZE_GEAR,n), "order " + cpu.state());
        started = p.level().getGameTime();
        measured = done = false;
        rig.open(p);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case END -> {
                plan = OrbitFixture.confirmed(p, SupplyLinePreview.ORIGIN);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        BASE.getCenter().add(0,6,4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case CHAMBER -> p.teleport(new TeleportTransition(level.getServer().overworld(),
                    ChamberRig.ORIGIN.getCenter().add(0,1,4), Vec3.ZERO, 180, 20, TeleportTransition.DO_NOTHING));
            case NETHER -> {
                rig=null;
                close(p);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.NETHER),
                        ChamberRig.ORIGIN.getCenter().add(0,1,4), Vec3.ZERO, 180, 20, TeleportTransition.DO_NOTHING));
            }
            case NETHER_JOBS -> {
                menu(p);
                use(p,rig.rack().getBlockPos(),plan);
                check(rig.rack().orbitalLanes()!=-1,"Nether link");
                order(p,5);
            }
            case REVOKE -> {
                check(rig.desk().delivered()==5 && rig.desk().orbitalLanes()!=-1,"Nether delivery");
                close(p);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        BASE.getCenter().add(0,6,4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case REVOKED -> {
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.NETHER),
                        ChamberRig.ORIGIN.getCenter().add(0,1,4), Vec3.ZERO, 180, 20, TeleportTransition.DO_NOTHING));
            }
            case LOCAL -> { menu(p); order(p,5); }
            case LINK -> {
                p.closeContainer();
                var console = rig.rack().getBlockPos();
                use(p,console,new ItemStack(ModItems.ORBITAL_PLAN.get()));
                check(rig.rack().orbitalLanes() == -1, "forged plan");
                var end = level.getServer().getLevel(Level.END);
                check(end.players().isEmpty() && end.isPositionEntityTicking(BASE), "Matrioshka did not keep the End loaded");
                use(p,console,plan);
                check(rig.rack().orbitalLanes() != -1,"pair");
                click(p,console);
                System.out.println("AE_TEST End kept loaded, no players, invalid plan rejected, linked");
            }
            case PARALLEL -> {
                CabinetPreview.stand(p,MOTOR);
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                place(level,MOTOR,ModBlocks.ELECTRIC_MOTOR.get());
                var kit = new ItemStack(ModItems.ROTATION_GOVERNOR.get());
                ReceiverChecks.use(p,MOTOR,kit);
                check(kit.isEmpty() && rotor(level).governed(),"governor");
                CabinetPreview.stand(p,rig.rack().getBlockPos());
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                ReceiverChecks.module(rig,p);
                menu(p);
                check(rig.desk().boosts().configure(p,MOTOR,ModItems.ELECTRIC_MOTOR.get(),3),"8x with the Matrioshka");
                order(p,5);
            }
            case UNPLUG -> {
                check(rig.desk().remoteFlights()==3,"late disconnect");
                var cpu = rig.desk();
                check(cpu.queueLimit() == 128 && cpu.queued() == 1, "orbital limit");
                for (int i = 1; i < 128; i++) check(cpu.request(RequestPart.BRONZE_GEAR, 1), "orbital order " + i);
                check(!cpu.request(RequestPart.BRONZE_GEAR, 1), "accepted 129");
                var saved = cpu.saveWithoutMetadata(level.registryAccess());
                var copy = (QuantumComputer)cpu.getType().create(cpu.getBlockPos(),cpu.getBlockState());
                copy.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING,level.registryAccess(),saved));
                check(copy.queued() == 128 && copy.order(127).serial() == cpu.order(127).serial(), "save 128");
                p.closeContainer();
                p.setShiftKeyDown(true);
                use(p,rig.rack().getBlockPos(),plan);
                p.setShiftKeyDown(false);
                check(rotor(level).gear()==8 && Math.abs(rotor(level).rpm())>800,"8x shaft "+rotor(level).rpm());
                check(rig.rack().orbitalLanes()==-1,"unplug");
                check(cpu.queueLimit() == 32 && cpu.queued() == 128 && !cpu.request(RequestPart.BRONZE_GEAR, 1), "shrink");
                for (int i = 127; i > 0; i--) check(cpu.cancel(i), "cleanup " + i);
                System.out.println("QI_ORBIT PASS 128 accepted, 129 rejected, 128 restored, 128 retained on disconnect");
                rig.open(p);
            }
            case FALLBACK -> order(p,3);
            case RESULT -> {
                System.out.println("QI_ORBIT shaft without the star gear="+rotor(level).gear()+" rpm="+rotor(level).rpm());
                check(rotor(level).gear()==4 && Math.abs(rotor(level).rpm())<=459,"shaft kept 8x");
                check(accelerated < baseline && rig.desk().delivered()==13
                        && rig.desk().inventory().countItem(RequestPart.BRONZE_GEAR.item())==13, "stock");
                System.out.println("AE_TEST Overworld finished");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (v==View.END) {
            if (level.dimension()!=Level.END || age<50) return;
            if (!built) {
                for (int x=-1;x<=1;x++) for (int z=-1;z<=1;z++)
                    if (!level.isPositionEntityTicking(BASE.offset(16*x,0,16*z))) return;
                orbit.setup(p,level);
                orbit.build(p,6,12);
                orbit.finish(p,level);
                CabinetPreview.stand(p,BASE);
                check(orbit.brain.configure(p,2),"four nodes");
                use(p,BASE,plan);
                check(orbit.brain.authorized() && OrbitalPlanItem.key(plan)!=null,"publish");
                close(p);
                SupplyLinePreview.camera(p,BASE,28,148,23,11.6);
                built = true;
            }
            shot = age>118 && orbit.brain.available()==4;
            return;
        }
        if (v==View.REVOKE) {
            if (level.dimension()!=Level.END || age<45 || stale!=null || !level.isPositionEntityTicking(BASE)) return;
            var brain=(MatrioshkaBrain)level.getBlockEntity(BASE);
            CabinetPreview.stand(p,BASE);
            stale=plan.copy();
            p.setShiftKeyDown(true);
            use(p,BASE,plan);
            p.setShiftKeyDown(false);
            check(!brain.authorized() && OrbitalPlanItem.key(plan)==null,"revoke");
            close(p);
            SupplyLinePreview.camera(p,BASE,28,148,23,11.6);
            shot=true;
            return;
        }
        if (level.dimension()!=(v.ordinal()>=View.NETHER.ordinal()?Level.NETHER:Level.OVERWORLD)) return;
        if (v==View.REVOKED) {
            if (age<60 || shot || !level.isPositionEntityTicking(ChamberRig.ORIGIN)) return;
            menu(p);
            var cpu=(QuantumComputer)level.getBlockEntity(ChamberRig.ORIGIN);
            var console=rig.rack().getBlockPos();
            var rack=(br.com.quantumindustries.facility.Cabinet)level.getBlockEntity(console);
            check(rack.ownedBy(p.getUUID()) && rack.orbitalLanes()==-1 && cpu.orbitalLanes()==-1,"revocation");
            use(p,console,stale);
            check(rack.orbitalLanes()==-1 && cpu.orbitalLanes()==-1,"stale key reused");
            click(p,console);
            System.out.println("AE_TEST "+result());
            shot=true;
            return;
        }
        if ((v==View.CHAMBER || v==View.NETHER) && age<30) return;
        if (rig==null) {
            if(v==View.NETHER) SupplyLinePreview.shop(level);
            rig = ChamberRig.install(p,level);
            rig.fill();
            int i=0;
            for (int x : new int[]{-3,-2,-1,1,2}) {
                var pos=ChamberRig.REAR.offset(x,0,0);
                place(level,pos,Station.PRECISION_LATHE.block());
                lathes[i++] = (PlantBlockEntity)level.getBlockEntity(pos);
            }
            close(p);
            SupplyLinePreview.camera(p,ChamberRig.ORIGIN,9,149,14,1.45);
        }
        rig.battery().receiveEnergy(96);
        for (var lathe : lathes) lathe.receiveEnergy(64);
        if (level.dimension()==Level.OVERWORLD && level.getBlockEntity(MOTOR) instanceof RotaryConversionBlockEntity motor)
            motor.receiveEnergy(32);
        var cpu=rig.desk();
        if (v==View.CHAMBER || v==View.NETHER) { shot=age>185 && cpu.workAllowed(); return; }
        if (v==View.LINK || v==View.RESULT) { shot=age>18; return; }
        long ticks=level.getGameTime()-started;
        if (!measured && cpu.inFlight()>0) {
            int n=v==View.PARALLEL || v==View.NETHER_JOBS ? 5 : 2;
            System.out.println("AE_TEST "+v+" running="+cpu.inFlight()+" remote="+cpu.remoteFlights()+" tick="+ticks);
            check(cpu.inFlight()==n && cpu.remoteFlights()==n-2,"parallelism "+cpu.orbitalLanes());
            if (n==5) {
                var end=level.getServer().getLevel(Level.END);
                var brain=(MatrioshkaBrain)end.getBlockEntity(BASE);
                int batches=v==View.NETHER_JOBS?2:1;
                check(end.players().isEmpty() && brain.cost()==360*batches && brain.used()==18*batches
                        && cpu.orbitalGas()==18,"orbital fee");
                var restored=(QuantumComputer)cpu.getType().create(cpu.getBlockPos(),cpu.getBlockState());
                restored.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                        net.minecraft.util.ProblemReporter.DISCARDING,level.registryAccess(),cpu.saveWithoutMetadata(level.registryAccess())));
                check(restored.inFlight()==5 && restored.remoteFlights()==3,"restore");
            }
            measured=true;
        }
        if (!done && cpu.queued()==0) {
            check(measured,"did not run");
            done=true;
            if (v==View.LOCAL_DONE || v==View.LOCAL) baseline=ticks;
            if (v==View.UNPLUG || v==View.COMPLETE) accelerated=ticks;
            System.out.println("AE_TEST "+v+" delivered="+cpu.delivered()+" ticks="+ticks);
        }
        shot = switch (v) {
            case LOCAL, PARALLEL, NETHER_JOBS -> measured;
            case UNPLUG -> age>10;
            default -> done;
        };
        check(ticks<700,"timeout "+cpu.state()+" "+cpu.stations()+" "+cpu.cables());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!screen(v)) return true;
        if (v==View.LINK || v==View.REVOKED)
            return game.screen instanceof br.com.quantumindustries.client.gui.FacilityScreen;
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu m)
                || m.report()==null) return false;
        if (v==View.LOCAL || v==View.PARALLEL || v==View.UNPLUG || v==View.FALLBACK || v==View.NETHER_JOBS)
            BiofuelPanelPreview.press(game,"terminal.craft");
        return true;
    }
}
