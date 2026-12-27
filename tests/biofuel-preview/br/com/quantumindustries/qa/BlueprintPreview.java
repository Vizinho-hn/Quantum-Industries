package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.BlueprintProbe;
import br.com.quantumindustries.facility.ConsoleBlock;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.FacilityMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.find;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;

/** Exercise the actual plan tab of each registered console at its largest scale, with no construction stock. */
final class BlueprintPreview extends FactoryScene<ConsoleBlock.Type> {
    // The workshop walls intersect some north- and west-facing plans. Survey empty space above the roof.
    private static final BlockPos SITE = ORIGIN.above(44);
    private Facility core;
    private int pieces, stage, probes;
    private ConsoleBlock.Type opened;

    BlueprintPreview() { super(ConsoleBlock.Type.values()); }

    @Override protected int duration(ConsoleBlock.Type type) { return 36; }
    @Override protected boolean screen(ConsoleBlock.Type type) { return true; }
    @Override protected String result() {
        return "3D models at maximum size, " + pieces + " required parts, " + probes + " selected parts, four orientations, zero placements";
    }
    @Override protected void enter(ConsoleBlock.Type type, ServerPlayer user, ServerLevel level) {
        user.closeContainer();
        if (core == null) {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
                level.setBlockAndUpdate(SITE.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
            user.setGameMode(GameType.SURVIVAL);
            user.connection.teleport(SITE.getX() + .5, SITE.getY(), SITE.getZ() + 3.3, 180, 19);
        }
        var block = BuiltInRegistries.BLOCK.stream()
                .filter(b -> b instanceof ConsoleBlock console && console.type() == type).findFirst().orElseThrow();
        var face = Direction.from2DDataValue(type.ordinal() & 3);
        level.setBlockAndUpdate(SITE, block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face));
        core = (Facility)level.getBlockEntity(SITE);
        check(core.bind(user), "bind");
        for (int i = 1; i < core.tiers(); i++) check(core.command(user, Facility.Action.LARGER), "scale");
        check(core.front() == face && core.tier() + 1 == core.tiers(), "plan size and orientation");
        check(core.plan().cells().stream().allMatch(cell -> level.isEmptyBlock(cell.pos())), "unobstructed site");
        pieces += core.plan().required();
    }
    @Override protected void tick(ConsoleBlock.Type type, ServerPlayer user, ServerLevel level) {
        if (age % 20 == 8 && user.containerMenu == user.inventoryMenu) click(user, SITE);
        check(!core.crew().active() && core.matched() == 0 && core.layer() == 0, "read-only preview");
    }
    @Override protected boolean interact(ConsoleBlock.Type type, Minecraft game) {
        if (game.screen == null || !(game.player.containerMenu instanceof FacilityMenu menu)) return false;
        var shown = menu.machine();
        if (shown == null || ((ConsoleBlock) shown.getBlockState().getBlock()).type() != type
                || shown.tier() + 1 != shown.tiers()) return false;
        if (opened != type) {
            if (find(game, "model.open") == null) return false;
            press(game, "model.open");
            opened = type;
            stage = 0;
            return false;
        }
        if (find(game, "model.home") == null || find(game, "model.back") == null) return false;
        switch (++stage) {
            case 1 -> {
                export(game, shown);
                press(game, "model.single");
                int floor = shown.plan().height() - 1;
                int middle = floor / 2;
                int target = shown.plan().cells().stream()
                        .filter(c -> !c.optional() && c.block() != Blocks.AIR)
                        .min(java.util.Comparator.comparingInt(c -> Math.abs(middle - c.layer()))).orElseThrow().layer();
                while (floor-- > target) press(game, "model.lower");
            }
            case 4 -> {
                var aim = BlueprintProbe.aim(game, shown);
                BiofuelPanelPreview.click(game, aim.x(), aim.y(), false);
                check(aim.expected().equals(BlueprintProbe.selected(game)), "wrong pick " + aim + " got " + BlueprintProbe.selected(game));
                probes++;
            }
            case 8 -> Screenshot.grab(game.gameDirectory, "detail-" + shown.id() + ".png",
                    game.getMainRenderTarget(), 1, ignored -> {});
            case 10 -> {
                press(game, "model.home");
                check(!BlueprintProbe.single(game) && BlueprintProbe.selected(game) == null, "reset");
            }
        }
        return stage > 13;
    }

    /** Per-plan drawings in block units, relative to the console. No world seed, absolute coordinates or player data. */
    private static void export(Minecraft game, Facility shown) {
        var dir = game.gameDirectory.toPath().resolve("plans");
        var data = new StringBuilder(shown.front().getName()).append('\n');
        for (var cell : shown.plan().cells()) {
            var p = cell.pos().subtract(shown.getBlockPos());
            data.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append(' ')
                    .append(BuiltInRegistries.BLOCK.getKey(cell.block())).append(' ')
                    .append(cell.face() == null ? "-" : cell.face().getName()).append(' ')
                    .append(cell.optional() ? 1 : 0).append('\n');
        }
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(shown.id() + ".txt"), data);
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
}
