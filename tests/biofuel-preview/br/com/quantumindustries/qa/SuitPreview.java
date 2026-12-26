package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.PersonalEquipmentKeys;
import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.client.gui.FactoryScreen;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import br.com.quantumindustries.facility.SuitTerminal;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.menu.FactoryMenu;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.orders.TerminalLink;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import br.com.quantumindustries.relay.OrbitFixture;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import static br.com.quantumindustries.qa.OrbitPreview.BASE;

/** The real key opens a chamber nobody is near, first in one dimension and then through the Matrioshka. */
final class SuitPreview extends FactoryScene<SuitPreview.View> {
    enum View { END, CHAMBER, PAIR, FAR, TAKE, CRAFT, CLOSED, COLLECT, CENTRAL, STRIPPED, REFUSED, LINK, NETHER,
        NETHER_CRAFT, NETHER_TAKE, LOST, REVOKED }
    private static final BlockPos CONSOLE = ChamberRig.ORIGIN.south(2).below(), LATHE = ChamberRig.REAR.offset(1, 0, 0),
            CAMP = new BlockPos(1608, 200, 8), ROOF = new BlockPos(408, 160, 8);
    // This class loads before the item registry.
    private static Item ingot() { return RequestPart.BRONZE_INGOT.item(); }
    private static Item gear() { return RequestPart.BRONZE_GEAR.item(); }
    private final OrbitPreview orbit = new OrbitPreview();
    private ItemStack plan, plate;
    private boolean built;
    private int step;
    private volatile boolean shot, go;
    private boolean sent;

    SuitPreview() { super(View.values()); }
    @Override protected int duration(View v) { return shot ? 15 : 3000; }
    @Override protected int timeoutTicks() { return 1500; }
    @Override protected boolean screen(View v) {
        return switch (v) { case END, CHAMBER, CLOSED, LINK -> false; default -> true; };
    }
    @Override protected String result() {
        return "Suit paired by key. Terminal opened 1,600 blocks away with the chamber keeping itself loaded and from the Nether with the Matrioshka.";
    }
    private static ServerLevel over(ServerPlayer p) { return p.level().getServer().overworld(); }
    private Cabinet rack(ServerPlayer p) {
        var world = over(p);
        // Reading a block entity refreshes its chunk, so an idle chamber must not be polled.
        return world.isPositionEntityTicking(CONSOLE) && world.getBlockEntity(CONSOLE) instanceof Cabinet it ? it : null;
    }
    private QuantumComputer desk(ServerPlayer p) {
        var rack = rack(p);
        return rack == null ? null : rack.computer();
    }
    private boolean open(ServerPlayer p) {
        return p.containerMenu instanceof ComputerMenu m && m.report() != null && m.link() != null;
    }
    private void go(ServerPlayer p, ResourceKey<Level> dimension, BlockPos pos) {
        p.closeContainer();
        p.setGameMode(GameType.SURVIVAL);
        var world = p.level().getServer().getLevel(dimension);
        for (var at : BlockPos.betweenClosed(pos.offset(-4, -1, -4), pos.offset(4, -1, 4)))
            place(world, at.immutable(), Blocks.POLISHED_DEEPSLATE);
        p.teleport(new TeleportTransition(world, pos.getBottomCenter(), Vec3.ZERO, 180, 10, TeleportTransition.DO_NOTHING));
    }
    private void suit(ServerPlayer p) {
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
    }
    private String serial(ServerPlayer p) {
        return PhaseDrive.tag(p.getItemBySlot(EquipmentSlot.CHEST)).getStringOr("terminal_link", "");
    }
    private void use(ServerPlayer user, BlockPos pos, ItemStack stack) {
        var level = user.level();
        var held = user.getMainHandItem();
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        level.getBlockState(pos).useItemOn(stack, level, user, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
        user.setItemInHand(InteractionHand.MAIN_HAND, held);
    }
    private void log(ServerPlayer p, String text) { System.out.println("QI_TEST " + applied() + " age=" + age + " " + text); }
    private View view;
    private View applied() { return view; }

    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        view = v;
        shot = go = false;
        step = 0;
        switch (v) {
            case END -> {
                plan = OrbitFixture.confirmed(p, SupplyLinePreview.ORIGIN);
                p.teleport(new TeleportTransition(level.getServer().getLevel(Level.END),
                        BASE.getCenter().add(0, 6, 4), Vec3.ZERO, 180, 25, TeleportTransition.DO_NOTHING));
            }
            case CHAMBER, LINK, REVOKED -> {
                p.closeContainer();
                p.teleport(new TeleportTransition(over(p), ChamberRig.ORIGIN.getCenter().add(0, 1, 4), Vec3.ZERO,
                        180, 20, TeleportTransition.DO_NOTHING));
            }
            case PAIR -> {
                check(desk(p).supply(new ItemStack(ingot(), 32)) && desk(p).supply(new ItemStack(ModItems.PLANT_GREASE.get(), 16)), "stock");
                suit(p);
                CabinetPreview.stand(p, CONSOLE);
                p.setGameMode(GameType.SURVIVAL);
                SuitTerminal.press(p, false);
                check(!SuitTerminal.allows(p, desk(p)) && p.containerMenu == p.inventoryMenu, "opened without pairing");
            }
            case FAR -> { plate = p.getItemBySlot(EquipmentSlot.CHEST).copy(); go(p, Level.OVERWORLD, CAMP); }
            case CLOSED -> p.closeContainer();
            case STRIPPED -> {
                check(p.containerMenu instanceof FactoryMenu, "central open");
                p.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
            }
            case REFUSED -> { suit2(p); go(p, Level.NETHER, ROOF); }
            case NETHER -> go(p, Level.NETHER, ROOF);
            case LOST -> level.getServer().getLevel(Level.END).setBlockAndUpdate(BASE, Blocks.AIR.defaultBlockState());
            default -> go = true;
        }
    }
    private void suit2(ServerPlayer p) { p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get())); }

    /** Power is supplied only while the chamber is really loaded, by the player or by the suit's ticket. */
    private void feed(ServerPlayer p) {
        var rack = rack(p);
        if (rack == null || !built) return;
        var port = rack.plan().scan(over(p), p.getUUID()).port(HatchBlock.Type.FE_INLET);
        if (port != null) port.receiveEnergy(96);
        if (over(p).getBlockEntity(LATHE) instanceof PlantBlockEntity lathe) lathe.receiveEnergy(64);
    }
    /** The wired line asks for its owner here. Terminal access stays a separate and stricter rule. */
    private boolean working(ServerPlayer p) {
        try {
            var method = QuantumComputer.class.getDeclaredMethod("operator", ServerLevel.class);
            method.setAccessible(true);
            return method.invoke(desk(p), over(p)) == p;
        } catch (ReflectiveOperationException problem) { throw new AssertionError(problem); }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (v == View.END) {
            if (level.dimension() != Level.END || age < 50) return;
            if (step == 0) {
                for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
                    if (!level.isPositionEntityTicking(BASE.offset(16 * x, 0, 16 * z))) return;
                orbit.setup(p, level);
                orbit.build(p, 6, 12);
                orbit.finish(p, level);
                CabinetPreview.stand(p, BASE);
                check(orbit.brain.configure(p, 2), "four nodes");
                use(p, BASE, plan);
                check(orbit.brain.authorized(), "publish");
                close(p);
                SupplyLinePreview.camera(p, BASE, 28, 148, 23, 11.6);
                step = 1;
            }
            shot = age > 118 && orbit.brain.available() == 4;
            return;
        }
        if (built) feed(p);
        switch (v) {
            case CHAMBER -> {
                if (level.dimension() != Level.OVERWORLD || age < 30) return;
                if (!built) {
                    var rig = ChamberRig.install(p, level);
                    rig.fill();
                    place(level, LATHE, Station.PRECISION_LATHE.block());
                    close(p);
                    SupplyLinePreview.camera(p, ChamberRig.ORIGIN, 9, 149, 14, 1.45);
                    built = true;
                }
                shot = age > 185 && desk(p).workAllowed();
            }
            case PAIR -> {
                if (age == 20) go = true;
                if (!shot && !serial(p).isEmpty()) { log(p, "paired by key"); shot = true; }
                check(age < 200, "pair");
            }
            case FAR -> {
                if (age < 40 || shot) return;
                if (!go) {
                    if (age < 300) return;
                    check(over(p).isPositionEntityTicking(CONSOLE) && over(p).isPositionEntityTicking(CONSOLE.west(32)), "loaded area");
                    check(!over(p).hasChunkAt(CONSOLE.west(160)), "nothing else keeps the area");
                    log(p, "chamber still running, distance=" + (int) Math.sqrt(p.distanceToSqr(CONSOLE.getCenter())));
                    step = age;
                    go = true;
                } else if (open(p)) {
                    check(((ComputerMenu) p.containerMenu).remote() && !desk(p).canUse(p) && desk(p).serves(p), "remote");
                    log(p, "opened after " + (age - step) + " ticks");
                    shot = true;
                }
            }
            case TAKE -> {
                if (shot || p.getInventory().countItem(ingot()) == 0) return;
                check(p.getInventory().countItem(ingot()) == 4 && desk(p).inventory().countItem(ingot()) == 28, "withdrawal");
                var menu = (ComputerMenu) p.containerMenu;
                for (var node : menu.report().nodes())
                    check(!menu.execute(p, new TerminalLink.Request(menu.containerId, TerminalLink.Action.PANEL,
                            node.icon(), 1, node.pos())), "remote panel " + node.pos());
                log(p, "4 ingots taken, 28 left, panels refused");
                shot = true;
            }
            case CRAFT -> shot |= desk(p).queued() == 1;
            case CLOSED -> {
                check(p.containerMenu == p.inventoryMenu, "menu closed");
                var desk = desk(p);
                if (step == 0 && desk != null && desk.queued() == 0) {
                    check(desk.inventory().countItem(gear()) == 4 && desk.inventory().countItem(ingot()) == 20, "closed delivery");
                    log(p, "4 gears delivered with the screen closed");
                    step = 1;
                }
                shot = step == 1;
            }
            case COLLECT -> {
                if (shot || p.getInventory().countItem(gear()) == 0) return;
                check(p.getInventory().countItem(gear()) == 4 && desk(p).inventory().countItem(gear()) == 0, "gears");
                log(p, "4 gears collected after reload");
                shot = true;
            }
            case CENTRAL -> shot |= p.containerMenu instanceof FactoryMenu menu && menu.report() != null;
            case STRIPPED -> {
                if (age < 5) return;
                check(p.containerMenu == p.inventoryMenu && !SuitTerminal.allows(p, desk(p)), "missing boots");
                if (!shot) log(p, "removing the boots closed the terminal");
                shot = true;
            }
            case REFUSED -> {
                if (level.dimension() != Level.NETHER || age < 40) return;
                go = true;
                if (age == 100) check(working(p), "the workshop stopped because its owner is in the Nether");
                check(p.containerMenu == p.inventoryMenu, "opened without Matrioshka");
                if (age > 40 && desk(p) != null && desk(p).workAllowed()) step++;
                if (!shot && age > 160) { check(step > 60, "chamber was awake " + step); log(p, "refused without Matrioshka"); shot = true; }
            }
            case LINK -> {
                if (level.dimension() != Level.OVERWORLD || age < 40 || desk(p) == null || !desk(p).workAllowed()) return;
                if (step == 0) {
                    CabinetPreview.stand(p, CONSOLE);
                    use(p, CONSOLE, plan);
                    check(rack(p).orbitalLanes() != -1, "orbital link");
                    step = 1;
                }
                shot = true;
            }
            case NETHER -> {
                if (level.dimension() != Level.NETHER || age < 40 || shot) return;
                if (!go) {
                    var end = level.getServer().getLevel(Level.END);
                    check(end.players().isEmpty() && end.isPositionEntityTicking(BASE) && over(p).players().isEmpty()
                            && over(p).isPositionEntityTicking(CONSOLE), "both run without players");
                    log(p, "chamber and Matrioshka running in empty dimensions");
                    step = age;
                    go = true;
                } else if (open(p)) {
                    log(p, "opened after " + (age - step) + " ticks across dimensions");
                    shot = true;
                }
            }
            case NETHER_CRAFT -> {
                if (shot || desk(p) == null || desk(p).queued() > 0 || desk(p).inventory().countItem(gear()) < 4) return;
                check(open(p) && desk(p).inventory().countItem(ingot()) == 12, "delivery");
                log(p, "4 gears made from the Nether");
                shot = true;
            }
            case NETHER_TAKE -> {
                if (shot || p.getInventory().countItem(gear()) < 8) return;
                check(p.getInventory().countItem(gear()) == 8 && desk(p).inventory().countItem(gear()) == 0
                        && p.getInventory().countItem(ingot()) == 4, "conservation");
                log(p, "8 gears in hand, none copied");
                shot = true;
            }
            case LOST -> {
                if (age < 5) return;
                check(p.containerMenu == p.inventoryMenu && !SuitTerminal.allows(p, desk(p)), "lost Matrioshka");
                if (level.getServer().getLevel(Level.END).isPositionEntityTicking(BASE)) { check(age < 200, "End released"); return; }
                if (!shot) log(p, "terminal closed and End released without the Matrioshka");
                shot = true;
            }
            case REVOKED -> {
                if (level.dimension() != Level.OVERWORLD || age < 60 || shot || desk(p) == null || !desk(p).workAllowed()) return;
                if (step == 0) {
                    CabinetPreview.stand(p, CONSOLE);
                    p.setGameMode(GameType.SURVIVAL);
                    step = age;
                    return;
                }
                if (age < step + 10) return;
                var old = serial(p);
                SuitTerminal.press(p, true);
                check(!serial(p).isEmpty() && !serial(p).equals(old), "new pairing");
                var fresh = p.getItemBySlot(EquipmentSlot.CHEST);
                p.setItemSlot(EquipmentSlot.CHEST, plate);
                SuitTerminal.press(p, false);
                check(p.containerMenu == p.inventoryMenu && !SuitTerminal.allows(p, desk(p)), "stale suit");
                p.setItemSlot(EquipmentSlot.CHEST, fresh);
                SuitTerminal.press(p, false);
                check(p.containerMenu instanceof ComputerMenu && SuitTerminal.allows(p, desk(p)), "current suit");
                p.closeContainer();
                check(rack(p).command(p, Facility.Action.STOP), "stop");
                check(!SuitTerminal.allows(p, desk(p)), "stopped chamber");
                log(p, "old pairing and stopped chamber refused");
                shot = true;
            }
            default -> {}
        }
    }

    private void press(Minecraft game, boolean pair) {
        if (sent) return;
        game.options.keyShift.setDown(pair);
        KeyMapping.click(PersonalEquipmentKeys.TERMINAL.getKey());
        sent = true;
    }
    private void order(Minecraft game) {
        if (sent) return;
        BiofuelPanelPreview.press(game, "terminal.craft");
        game.gameMode.handleInventoryButtonClick(game.player.containerMenu.containerId,
                ComputerMenu.command(ComputerMenu.ORDER, RequestPart.BRONZE_GEAR.ordinal(), 1));
        sent = true;
    }
    private void take(Minecraft game, Item item) {
        if (sent) return;
        // Physical stock is usable only on its own tab.
        BiofuelPanelPreview.press(game, "terminal.stock");
        var menu = (ComputerMenu) game.player.containerMenu;
        ClientPacketDistributor.sendToServer(new TerminalLink.Request(menu.containerId, TerminalLink.Action.WITHDRAW,
                item, 4, menu.position));
        sent = true;
    }
    private boolean done() { sent = false; return true; }
    private boolean terminal(Minecraft game) {
        return game.screen instanceof ComputerScreen && game.player.containerMenu instanceof ComputerMenu m
                && m.report() != null && m.link() != null && m.remote();
    }
    @Override protected boolean interact(View v, Minecraft game) {
        switch (v) {
            case PAIR, REFUSED -> {
                if (!go) return false;
                press(game, v == View.PAIR);
                if (!shot) return false;
                game.options.keyShift.setDown(false);
                return done();
            }
            case FAR, NETHER, COLLECT -> {
                if (!go) return false;
                if (!terminal(game)) { press(game, false); return false; }
                if (v == View.COLLECT) {
                    var menu = (ComputerMenu) game.player.containerMenu;
                    if (game.player.getInventory().countItem(gear()) == 0 && menu.report() != null) {
                        sent = false;
                        if (game.player.tickCount % 10 == 0) take(game, gear());
                        return false;
                    }
                }
                return done();
            }
            case TAKE, NETHER_TAKE -> {
                if (!go) return false;
                take(game, v == View.TAKE ? ingot() : gear());
                return shot && done();
            }
            case CRAFT, NETHER_CRAFT -> {
                if (!go) return false;
                order(game);
                return shot && done();
            }
            case CENTRAL -> {
                if (!go) return false;
                if (!sent) game.gameMode.handleInventoryButtonClick(game.player.containerMenu.containerId, ComputerMenu.FACTORY);
                sent = true;
                return shot && game.screen instanceof FactoryScreen && done();
            }
            default -> { return true; }
        }
    }
}
