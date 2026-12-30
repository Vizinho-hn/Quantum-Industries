package br.com.quantumindustries.facility;

import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.QuantumArmor;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.orders.LineStock;
import br.com.quantumindustries.orders.QuantumComputer;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A full suit reaches one saved chamber. The chamber keeps its own chunks loaded while enabled. */
@EventBusSubscriber(modid = "quantumindustries")
public final class SuitTerminal {
    private static final String SERIAL = "terminal_link";
    private static final int CONNECT = 100;
    private static final Map<UUID, Long> CONNECTING = new HashMap<>();
    private SuitTerminal() {}

    public static void press(ServerPlayer user, boolean pair) {
        if (!user.isAlive() || user.isSpectator() || !user.mayBuild() || user.isSleeping()
                || user.containerMenu != user.inventoryMenu) return;
        if (!QuantumArmor.complete(user)) say(user, "incomplete");
        else if (pair) pair(user);
        else if (link(user) == null) say(user, "terminal_unpaired");
        else {
            CONNECTING.put(user.getUUID(), user.level().getGameTime() + CONNECT);
            connect(user);
            if (CONNECTING.containsKey(user.getUUID())) say(user, "terminal_connecting");
        }
    }

    private static void pair(ServerPlayer user) {
        if (!(user.pick(5, 1, false) instanceof BlockHitResult hit)
                || !(user.level().getBlockEntity(hit.getBlockPos()) instanceof Cabinet rack)) {
            say(user, "terminal_aim");
            return;
        }
        if (!rack.bind(user)) { say(user, "terminal_private"); return; }
        var pos = rack.getBlockPos();
        var serial = RecoveryLedger.terminals(user.level()).issue(user.getUUID(), GlobalPos.of(user.level().dimension(), pos));
        CustomData.update(DataComponents.CUSTOM_DATA, user.getItemBySlot(EquipmentSlot.CHEST),
                tag -> tag.putString(SERIAL, serial.toString()));
        user.sendOverlayMessage(PhaseDrive.tr("terminal_paired", pos.toShortString()));
    }

    /** The destination comes from the save. The armor only proves which pairing it carries. */
    private static RecoveryLedger.Link link(ServerPlayer user) {
        if (!user.isAlive() || user.isSpectator() || !user.mayBuild() || !QuantumArmor.complete(user)) return null;
        var link = RecoveryLedger.terminals(user.level()).current(user.getUUID());
        return link != null && link.serial().toString().equals(
                PhaseDrive.tag(user.getItemBySlot(EquipmentSlot.CHEST)).getStringOr(SERIAL, "")) ? link : null;
    }

    private static Cabinet rack(ServerPlayer user) {
        var link = link(user);
        if (link == null) return null;
        var world = user.level().getServer().getLevel(link.site().dimension());
        var pos = link.site().pos();
        return world != null && world.isInWorldBounds(pos) && world.getWorldBorder().isWithinBounds(pos)
                && world.mayInteract(user, pos) && world.hasChunkAt(pos)
                && world.getBlockEntity(pos) instanceof Cabinet rack && !rack.isRemoved()
                && rack.ownedBy(user.getUUID()) ? rack : null;
    }
    private static boolean ready(ServerPlayer user, Cabinet rack, QuantumComputer desk, boolean wake) {
        return desk != null && desk.ownedBy(user.getUUID()) && rack.permits(desk)
                && (rack.getLevel() == user.level() || rack.relays(wake));
    }

    /** Checked again for every action. Another dimension also needs a powered Matrioshka link. */
    public static boolean allows(ServerPlayer user, QuantumComputer desk) {
        if (desk == null || desk.isRemoved()) return false;
        var rack = rack(user);
        return rack != null && rack.computer() == desk && ready(user, rack, desk, false);
    }

    /** Takes one unit from the paired computer's stock. An idle Matrioshka may need a few calls to wake up. */
    public static boolean draw(ServerPlayer user, Item item, boolean wake) {
        var rack = rack(user);
        var desk = rack == null ? null : rack.computer();
        return rack != null && ready(user, rack, desk, wake) && LineStock.pull(user, desk, item, 1, true) == 1;
    }
    /** Returns an empty container to the same stock, or to the wearer when nothing there can take it. */
    public static void giveBack(ServerPlayer user, ItemStack stack) {
        var rack = rack(user);
        var desk = rack == null ? null : rack.computer();
        if (desk != null && ready(user, rack, desk, false)) {
            stack.shrink(LineStock.store(user, desk, stack));
            if (!stack.isEmpty()) stack.shrink(desk.deposit(stack, false));
        }
        if (!stack.isEmpty()) user.getInventory().placeItemBackInInventory(stack);
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer user && CONNECTING.containsKey(user.getUUID())) connect(user);
    }
    private static void connect(ServerPlayer user) {
        var id = user.getUUID();
        if (user.containerMenu != user.inventoryMenu || link(user) == null) { CONNECTING.remove(id); return; }
        var rack = rack(user);
        var desk = rack == null ? null : rack.computer();
        if (rack != null && ready(user, rack, desk, true)) {
            CONNECTING.remove(id);
            user.openMenu(new SimpleMenuProvider((menu, inv, viewer) -> new ComputerMenu(menu, inv, desk),
                    desk.statusTitle()), desk.getBlockPos());
        } else if (user.level().getGameTime() >= CONNECTING.get(id)) {
            CONNECTING.remove(id);
            boolean orbit = rack != null && rack.getLevel() != user.level() && desk != null && rack.permits(desk);
            say(user, orbit ? "terminal_orbit" : "terminal_offline");
        }
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        CONNECTING.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { CONNECTING.clear(); }

    private static void say(ServerPlayer user, String key) { user.sendOverlayMessage(PhaseDrive.tr(key)); }
}
