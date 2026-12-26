package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.menu.StationMenu;
import br.com.quantumindustries.relay.ArrivalArchive;
import br.com.quantumindustries.relay.ReturnStation;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import static br.com.quantumindustries.client.gui.WorkshopTheme.*;
import static br.com.quantumindustries.relay.ReturnStation.*;

public final class StationScreen extends QuiMachineScreen<StationMenu> {
    private static final int INK = 0xff492f22, PAPER = 0xffedd8ab, MINT = 0xff9be3be;
    private final Button[] switches = new Button[Command.values().length];
    public StationScreen(StationMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, new ItemStack(ModItems.RETURN_STATION.get()));
    }

    private void key(Command cmd, int x, int y, int width, String sign) {
        switches[cmd.ordinal()] = tab("relay." + cmd.name().toLowerCase(Locale.ROOT), sign, x, y, width, 18,
                () -> false, () -> {
                    if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, cmd.ordinal());
                });
    }
    @Override protected void init() {
        super.init();
        key(Command.PREVIOUS, 16, 111, 19, "‹");
        key(Command.NEXT, 137, 111, 19, "›");
        key(Command.MODE, 16, 135, 140, null);
        key(Command.TRANSMIT, 16, 239, 113, null);
        key(Command.REPLY, 16, 239, 113, null);
        key(Command.RESET, 131, 239, 96, null);
        key(Command.PRINT, 239, 239, 139, null);
        key(Command.RESTORE, 239, 239, 139, null);
    }
    private void show(Command cmd, boolean visible, boolean enabled) {
        var btn = switches[cmd.ordinal()];
        btn.visible = visible;
        btn.active = enabled;
    }
    private void keys(ReturnStation s) {
        boolean idle = s.phase() == Phase.IDLE, ready = s.signal() == Signal.READY;
        for (var which : new Command[]{Command.PREVIOUS, Command.NEXT, Command.MODE}) show(which, true, idle);
        show(Command.TRANSMIT, s.mode() != Mode.RX, idle && s.mode() == Mode.TX && ready);
        show(Command.REPLY, s.mode() == Mode.RX, s.phase() == Phase.READ && ready);
        show(Command.RESET, true, !idle);
        show(Command.PRINT, s.located(), s.mayPrint() && s.signal() != Signal.MAST);
        show(Command.RESTORE, !s.located(), idle);
    }
    private void dial(GuiGraphicsExtractor g, ReturnStation s, float partial) {
        int x = leftPos + 16, y = topPos + 36;
        g.fill(x, y, x + 140, y + 69, Stage.current().rim);
        g.fill(x + 2, y + 2, x + 138, y + 67, 0xff0b1017);
        for (int i = 0; i < 16; i++) {
            int ink = i + 1 == s.channel() ? POWER : 0xff558576;
            g.fill(x + 10 + 8 * i, y + 50, x + 12 + 8 * i, y + (i + 1 == s.channel() ? 64 : 59), ink);
        }
        var role = s.mode() == Mode.CLOSED ? tr("relay.off")
                : Component.literal((s.phase() == Phase.BACK || s.phase() == Phase.READ) == (s.mode() == Mode.RX) ? "TX" : "RX");
        fitted(g, role, 24, 44, 46, 1f, MINT);
        fitted(g, Component.literal(s.distance() > 0 ? s.distance() + " m" : "––"), 111, 44, 34, 1f, MINT);
        g.fill(x + 7, y + 33, x + 133, y + 34, 0xff407263);
        float phase = s.position(partial);
        int prev = 0;
        for (int i = 0; i < 126; i++) {
            double a = (i + phase * (s.broadcasting() ? 2 : -2)) * .35;
            int amp = s.live() ? 7 : s.signal() == Signal.READY ? 2 : 0;
            int line = (int) Math.round(amp * Math.sin(a) * (1 + .72 * Math.cos(a / 4)));
            g.fill(x + 7 + i, y + 33 + Math.min(prev, line), x + 8 + i, y + 34 + Math.max(prev, line), MINT);
            prev = line;
        }
        fitted(g, tr("relay.channel", s.channel()), 54, 116, 79, 1f, POWER);
    }
    private void tape(GuiGraphicsExtractor g, ReturnStation s) {
        int x = leftPos + 175, y = topPos + 37;
        g.fill(x - 2, y - 2, x + 201, y + 143, 0xff281b13);
        g.fill(x, y, x + 199, y + 141, PAPER);
        g.fill(x + 8, y, x + 9, y + 141, 0xffd69c75);
        for (int i = 0; i < 14; i++) {
            g.fill(x + 2, y + 4 + i * 10, x + 5, y + 7 + i * 10, 0xff513a28);
            g.fill(x + 193, y + 4 + i * 10, x + 196, y + 7 + i * 10, 0xff513a28);
        }
        fitted(g, Component.translatable(ArrivalArchive.LABEL + "title"), 189, 45, 175, 1f, INK);
        g.fill(x + 13, y + 20, x + 189, y + 21, 0xffae815d);
        var body = switch (s.phase()) {
            case IDLE -> tr("relay.manual");
            case OUT -> tr("relay.sending");
            default -> Component.translatableWithFallback(ArrivalArchive.LABEL + "text", ArrivalArchive.TEXT);
        };
        int dy = y + 26;
        for (var line : font.split(body, 174)) {
            g.text(font, line, x + 13, dy, INK, false);
            dy += 10;
        }
    }
    @Override public void extractContents(GuiGraphicsExtractor g, int mx, int my, float pt) {
        var s = menu.station();
        if (s == null) return;
        keys(s);
        int tone = switch (s.signal()) {
            case READY, ARCHIVED -> GOOD;
            case OFF -> IDLE;
            case CHARGE, PEER_CHARGE -> POWER;
            default -> HOT;
        };
        frame(g, tr("relay.phase." + s.phase().name().toLowerCase(Locale.ROOT)), tone);
        panelAt(g, 7, 27, 157, 161);
        panelAt(g, 167, 27, 217, 161);
        dial(g, s, pt);
        tape(g, s);
        fitted(g, Component.literal(s.energy() + " / " + s.capacity() + " FE"), 16, 158, 136, .95f, TEXT);
        bar(g, 16, 170, 140, 8, s.energy(), s.capacity(), POWER);
        panelAt(g, 7, 192, 387, 80);
        fitted(g, s.statusDetail(), 16, 201, 293, 1f, tone);
        fitted(g, Component.literal(s.elapsed() + " / " + TICKS), 320, 201, 60, .94f, TEXT);
        bar(g, 16, 215, 362, 6, s.elapsed(), TICKS, tone);
        fitted(g, tr(!s.located() ? "relay.guide" : s.mayPrint() ? "relay.paper" :
                "relay.hint." + s.phase().name().toLowerCase(Locale.ROOT)), 16, 225, 364, .92f, COLD);
        finish(g, mx, my, pt);
    }
}
