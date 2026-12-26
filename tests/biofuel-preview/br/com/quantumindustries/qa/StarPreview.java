package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.CascadeReport;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.relay.OrbitFixture;
import br.com.quantumindustries.relay.OrbitalPlanItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.OrbitPreview.BASE;

/** Run in an isolated world with the pack's actual recipes. No ME interface, provider, cell or creative output. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class StarPreview extends FactoryScene<StarPreview.View> {
    enum View { MATRIOSHKA, CHAMBER, SHORT, FIRST, LOCAL, LINK, ORBITAL, STOCK }
    private static final StarPreview RUN = "star".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new StarPreview() : null;
    private static final String ID = "allthemods:atm_star/atm_star_from_shards";
    private static final int LOT = 64;
    private final OrbitPreview orbit = new OrbitPreview();
    private ItemStack plan;
    private Item shard, star;
    private ChamberRig rig;
    private QuantumComputer desk;
    private long started, baseline, remote, spent, used;
    private int peak, nodes;
    private volatile boolean done;
    private View searched;
    private int waiting;

    private StarPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN != null) RUN.client();
    }
    @Override protected int timeoutTicks() { return 5000; }
    @Override protected int duration(View view) { return done ? 1 : Integer.MAX_VALUE; }
    @Override protected boolean screen(View view) { return view.ordinal() >= View.SHORT.ordinal(); }
    @Override protected String result() {
        return "ATM Star, actual nine-shard recipe. Shortage preserved, 1+64+64 made. No ME network. Local "
                + baseline + " ticks, orbital " + remote + " ticks, " + nodes + " remote jobs.";
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view) || view == View.LINK) return true;
        if (++waiting % 60 == 0) {
            System.out.println("QI_STAR wait=" + waiting + " view=" + view + " screen=" + game.screen
                    + " menu=" + game.player.containerMenu + " done=" + done);
            if (game.player.containerMenu instanceof ComputerMenu m)
                System.out.println("QI_STAR report=" + (m.report() != null) + " catalog=" + (m.catalog() != null));
            check(waiting < 360, "menu " + view);
        }
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.catalog() == null || menu.report() == null) return false;
        if (searched != view) {
            waiting = 0;
            TerminalHand.find(game, view == View.SHORT ? shard : star);
            TerminalHand.park(game);
            searched = view;
            return false;
        }
        return true;
    }
    private void use(ServerPlayer player, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, plan);
        var level = player.level();
        level.getBlockState(pos).useItemOn(plan, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
    private void supply(int amount) {
        var stack = new ItemStack(shard, amount);
        while (!stack.isEmpty()) check(desk.supply(stack), "shards did not fit");
    }
    private void request(int amount) {
        var quote = CascadeReport.quote(0, desk, star, amount);
        var route = quote.options().stream().filter(o -> o.key().equals("grid/" + ID)).findFirst().orElse(null);
        check(route != null && !route.usesMe() && !route.atomic(), "invalid routes " + quote.options());
        check(desk.orderRoute(star, amount, QuantumComputer.Mode.CRAFT, route.key(), route), "rejected " + route);
        started = desk.getLevel().getGameTime();
        peak = nodes = 0;
        System.out.println("QI_STAR order=" + amount + " route=" + route.key() + " ME=false shards=" + desk.stocked(shard));
    }
    private MatrioshkaBrain brain(ServerLevel level) {
        return (MatrioshkaBrain)level.getServer().getLevel(Level.END).getBlockEntity(BASE);
    }

    @Override protected void enter(View view, ServerPlayer p, ServerLevel level) {
        done = false;
        System.out.println("QI_STAR view=" + view);
        switch (view) {
            case MATRIOSHKA -> {
                shard = BuiltInRegistries.ITEM.getValue(Identifier.parse("allthetweaks:atm_star_shard"));
                star = BuiltInRegistries.ITEM.getValue(Identifier.parse("allthetweaks:atm_star"));
                check(shard != Items.AIR && star != Items.AIR, "missing AllTheTweaks");
                var recipe = level.recipeAccess().recipeMap().byType(RecipeType.CRAFTING).stream()
                        .filter(h -> h.id().identifier().toString().equals(ID)).findFirst().orElseThrow().value();
                var inputs = recipe.placementInfo().ingredients();
                check(inputs.size() == 9 && inputs.stream().allMatch(i -> i.test(new ItemStack(shard))), "different recipe");
                System.out.println("QI_STAR recipe=" + ID + " class=" + recipe.getClass() + " ae2Installed=" + ModList.get().isLoaded("ae2"));
                plan = OrbitFixture.confirmed(p, SupplyLinePreview.ORIGIN);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        BASE.getCenter().add(0,6,4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case CHAMBER -> p.teleport(new TeleportTransition(level.getServer().overworld(),
                    ChamberRig.ORIGIN.getCenter().add(0,1,4), Vec3.ZERO, 180, 20, TeleportTransition.DO_NOTHING));
            case SHORT -> {
                menu(p);
                check(TerminalLink.read(0, p, desk).state() != TerminalLink.State.ONLINE && desk.orbitalLanes() == -1, "expected standalone");
                supply(8);
                check(desk.request(star, 1, QuantumComputer.Mode.CRAFT), "cannot request star");
            }
            case FIRST -> {
                check(desk.stocked(shard) == 8 && desk.stocked(star) == 0 && desk.queued() == 1, "shortage consumed goods");
                supply(1);
            }
            case LOCAL, ORBITAL -> {
                if (view == View.LOCAL) check(desk.toggleAcceleration() && desk.accelerated(), "turbo");
                if (view == View.ORBITAL) {
                    p.closeContainer();
                    check(desk.orbitalLanes() == 4 && desk.accelerated(), "nodes " + desk.orbitalLanes());
                    spent = brain(level).cost();
                    used = brain(level).used();
                    rig.open(p);
                }
                supply(9 * LOT);
                request(LOT);
            }
            case LINK -> {
                p.closeContainer();
                check(level.getServer().getLevel(Level.END).players().isEmpty(), "player in End");
                use(p, rig.rack().getBlockPos());
                check(desk.orbitalLanes() != -1, "pairing");
                click(p, rig.rack().getBlockPos());
            }
            case STOCK -> {
                check(TerminalLink.read(0, p, desk).state() != TerminalLink.State.ONLINE, "ME connected");
                check(desk.delivered() == 1+2*LOT && desk.inventory().countItem(star) == 1+2*LOT
                        && desk.inventory().countItem(shard) == 0, "stock mismatch");
                System.out.println("QI_STAR PASS " + result());
            }
        }
    }

    @Override protected void tick(View view, ServerPlayer p, ServerLevel level) {
        if (done) { if (rig != null) rig.battery().receiveEnergy(512); return; }
        check(age < 550, "timeout " + (desk == null ? "" : desk.state() + " queue=" + desk.queued()
                + " flights=" + desk.inFlight() + " lanes=" + desk.orbitalLanes() + " delivered=" + desk.delivered()));
        if (view == View.MATRIOSHKA) {
            if (level.dimension() != Level.END || age < 50) return;
            if (orbit.brain == null) {
                for (int x=-1; x<=1; x++) for (int z=-1; z<=1; z++)
                    if (!level.isPositionEntityTicking(BASE.offset(16*x,0,16*z))) return;
                orbit.setup(p, level);
                orbit.build(p, 6, 12);
                orbit.finish(p, level);
                CabinetPreview.stand(p, BASE);
                check(orbit.brain.configure(p, 2), "four nodes");
                use(p, BASE);
                check(orbit.brain.authorized() && OrbitalPlanItem.key(plan) != null, "publish");
                close(p);
                SupplyLinePreview.camera(p, BASE, 28, 148, 23, 11.6);
            }
            done = age > 125 && orbit.brain.available() == 4;
            return;
        }
        if (level.dimension() != Level.OVERWORLD || view == View.CHAMBER && age < 35) return;
        if (rig == null) {
            rig = ChamberRig.install(p, level);
            rig.installDilution(p);
            desk = rig.desk();
            close(p);
            SupplyLinePreview.camera(p, ChamberRig.ORIGIN, 9, 149, 14, 1.45);
        }
        rig.battery().receiveEnergy(512);
        if (view == View.CHAMBER) {
            if (age == 90) rig.fill();
            done = age > 230 && desk.workAllowed();
        } else if (view == View.SHORT) {
            if (age == 7) rig.open(p);
            if (age % 50 == 10) System.out.println("QI_STAR short state=" + desk.state() + " shard=" + desk.stocked(shard)
                    + " menu=" + p.containerMenu + " count=" + desk.queued());
            done = age > 30 && desk.inFlight() == 0 && desk.state() == QuantumComputer.StateCode.MISSING;
        } else if (view == View.FIRST) {
            done = age > 25 && desk.queued() == 0 && desk.stocked(star) == 1 && desk.stocked(shard) == 0;
        } else if (view == View.LINK) {
            done = age > 25 && desk.orbitalLanes() == 4;
        } else if (view == View.STOCK) done = age > 25;
        else if (view == View.LOCAL || view == View.ORBITAL) {
            if (desk.inFlight() > peak) {
                peak = desk.inFlight();
                nodes = desk.remoteFlights();
                var copy = (QuantumComputer)desk.getType().create(desk.getBlockPos(), desk.getBlockState());
                copy.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(),
                        desk.saveWithoutMetadata(level.registryAccess())));
                check(copy.inFlight() == peak && copy.remoteFlights() == nodes && copy.batches() == desk.batches(),
                        "lost work on load");
                System.out.println("QI_STAR peak=" + peak + " nodes=" + nodes + " batches=" + desk.batches()
                        + " orbitalGas=" + desk.orbitalGas() + " loadOK=true");
            }
            if (desk.queued() != 0 || desk.occupied()) return;
            long elapsed = level.getGameTime() - started;
            check(desk.stocked(shard) == 0, "leftover shards");
            if (view == View.LOCAL) {
                baseline = elapsed;
                check(peak == 1 && nodes == 0 && desk.stocked(star) == 1+LOT, "local");
            } else {
                remote = elapsed;
                var brain = brain(level);
                System.out.println("QI_STAR spentFE=" + (brain.cost()-spent) + " N2=" + (brain.used()-used));
                check(nodes == 3 && peak == 4 && remote < baseline && brain.cost()-spent == 360
                        && brain.used()-used == 18 && desk.stocked(star) == 1+2*LOT, "unpaid or slow");
            }
            System.out.println("QI_STAR " + view + " ticks=" + elapsed + " stars=" + desk.stocked(star));
            done = true;
        }
    }
}
