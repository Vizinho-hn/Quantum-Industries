package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.facility.AssemblyGuide;
import br.com.quantumindustries.client.gui.BlueprintProbe;
import br.com.quantumindustries.facility.ConsoleBlock;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.menu.FacilityMenu;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import org.lwjgl.glfw.GLFW;

import static br.com.quantumindustries.qa.BiofuelPanelPreview.find;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;

/** Exercise the actual plan tab of each registered console at its largest scale, with no construction stock. */
final class BlueprintPreview extends FactoryScene<ConsoleBlock.Type> {
    // The workshop walls intersect some north- and west-facing plans. Survey empty space above the roof.
    private static final BlockPos SITE = ORIGIN.above(44);
    private Facility core;
    private int pieces, stage, probes, layouts;
    private int lastFrame = -1;
    private ConsoleBlock.Type opened;

    BlueprintPreview() { super(ConsoleBlock.Type.values()); }

    @Override protected int duration(ConsoleBlock.Type type) { return 36; }
    @Override protected boolean screen(ConsoleBlock.Type type) { return true; }
    @Override protected String result() {
        return "3D models at maximum size, " + pieces + " required parts, " + probes
                + " parts marked in 2D and 3D, " + layouts + " layouts in all four orientations, zero placements";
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
        var replica = Facility.create(SITE, core.getBlockState());
        for (int tier = 0; tier < core.tiers(); tier++) {
            if (tier > 0) check(core.command(user, Facility.Action.LARGER), "scale");
            verifyDisplay(level, replica, type);
            verifyRotations(level);
            export(Path.of("assembly-plans"), core, core.id() + "_" + tier, true);
        }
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
            var floor = BlueprintProbe.floor(game, shown);
            BiofuelPanelPreview.click(game, floor.x(), floor.y(), false);
            check(floor.expected().equals(AssemblyGuide.target(shown)), "2D click " + type);
            BiofuelPanelPreview.click(game, floor.x(), floor.y(), false);
            check(AssemblyGuide.target(shown) == null, "2D toggle");
            press(game, "model.open");
            opened = type;
            stage = 0;
            return false;
        }
        if (find(game, "model.home") == null || find(game, "model.back") == null) return false;
        if (renderedFrames() == lastFrame) return false;
        lastFrame = renderedFrames();
        switch (++stage) {
            case 1 -> {
                export(game.gameDirectory.toPath().resolve("plans"), shown, shown.id(), false);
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
                var shortcut = new KeyEvent(GLFW.GLFW_KEY_M, 0, 0);
                check(game.screen.keyPressed(shortcut) && aim.expected().equals(AssemblyGuide.target(shown)), "M to mark");
                check(game.screen.keyPressed(shortcut) && AssemblyGuide.target(shown) == null, "M to unmark");
                probes++;
            }
            case 6 -> {
                var toggle = BlueprintProbe.tool(game, false);
                BiofuelPanelPreview.click(game, toggle.x(), toggle.y(), false);
                check(!BlueprintProbe.textured(game), "switch to diagram");
                shortcut(game, GLFW.GLFW_KEY_V);
                check(BlueprintProbe.textured(game), "switch to blocks");
                var original = BlueprintProbe.selected(game);
                shortcut(game, GLFW.GLFW_KEY_RIGHT_BRACKET);
                check(BlueprintProbe.selected(game).block() == original.block(), "next part");
                shortcut(game, GLFW.GLFW_KEY_LEFT_BRACKET);
                check(BlueprintProbe.selected(game).equals(original), "previous part");
                var zoom = BlueprintProbe.tool(game, true);
                BiofuelPanelPreview.click(game, zoom.x(), zoom.y(), false);
                check(BlueprintProbe.zoom(game) == 2, "click to magnify");
                shortcut(game, GLFW.GLFW_KEY_Z);
                check(BlueprintProbe.zoom(game) == 4, "Z magnify");
                press(game, "model.mark");
                check(BlueprintProbe.selected(game).equals(AssemblyGuide.target(shown)), "world marker");
            }
            case 8 -> Screenshot.grab(game.gameDirectory, "detail-" + shown.id() + ".png",
                    game.getMainRenderTarget(), 1, ignored -> {});
            case 10 -> {
                press(game, "model.unmark");
                check(AssemblyGuide.target(shown) == null, "remove world marker");
                var center = BlueprintProbe.center(game);
                BiofuelPanelPreview.click(game, center.x(), center.y(), false);
                check(BlueprintProbe.selected(game) == null, "ray at zoomed selection " + type + " " + center);
                shortcut(game, GLFW.GLFW_KEY_Z);
                check(BlueprintProbe.zoom(game) == 8, "8x");
                shortcut(game, GLFW.GLFW_KEY_Z);
                check(BlueprintProbe.zoom(game) == 1, "return to 1x");
            }
            case 12 -> {
                press(game, "model.home");
                check(!BlueprintProbe.single(game) && BlueprintProbe.selected(game) == null
                        && BlueprintProbe.textured(game) && BlueprintProbe.zoom(game) == 1, "reset");
            }
        }
        return stage > 13;
    }

    private void shortcut(Minecraft game, int key) {
        check(game.screen.keyPressed(new KeyEvent(key, 0, 0)), "unhandled shortcut " + key);
    }

    private void verifyDisplay(ServerLevel level, Facility replica, ConsoleBlock.Type type) {
        var tag = core.getUpdateTag(level.registryAccess());
        Runnable apply = () -> replica.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        apply.run();
        var drawing = replica.plan();
        BlueprintProbe.verifyFloors(replica);
        check(drawing.cells().equals(core.plan().cells()), "wrong tier after resize " + type);
        apply.run();
        check(replica.plan() == drawing, "display packet replaced drawing " + type);
        if (type == ConsoleBlock.Type.CABINET_CONSOLE) {
            tag.putBoolean("legacy_size", true);
            apply.run();
            check(replica.plan().width() + 4 == drawing.width(), "legacy computer size");
            tag.putBoolean("legacy_size", false);
            apply.run();
            check(replica.plan().cells().equals(drawing.cells()), "current computer size");
        }
    }

    /** The standalone viewer turns a single drawing. Compare all its quarter turns with the real layouts. */
    private void verifyRotations(ServerLevel level) {
        var tag = core.getUpdateTag(level.registryAccess());
        var source = core;
        String prefix = core.id() + "_" + core.tier() + "_";
        export(Path.of("assembly-rotations"), core, prefix + core.front().getName(), true);
        for (int turn = 1; turn < 4; turn++) {
            var state = source.getBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, source.front().getClockWise());
            var next = Facility.create(SITE, state);
            next.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            var cells = source.plan().cells();
            var rotated = next.plan().cells();
            check(cells.size() == rotated.size(), "rotated part count");
            for (int i = 0; i < cells.size(); i++) {
                var from = cells.get(i);
                var to = rotated.get(i);
                var pos = from.pos().subtract(SITE);
                check(to.pos().equals(SITE.offset(-pos.getZ(), pos.getY(), pos.getX()))
                        && to.face() == (from.face() == null ? null : from.face().getClockWise())
                        && to.block() == from.block() && to.optional() == from.optional()
                        && to.layer() == from.layer() && to.section() == from.section(), "misaligned quarter turn");
            }
            export(Path.of("assembly-rotations"), next, prefix + next.front().getName(), true);
            source = next;
        }
        layouts++;
    }

    /** Per-plan drawings in block units, relative to the console. No world seed, absolute coordinates or player data. */
    private static void export(Path dir, Facility shown, String name, boolean includeStacks) {
        var data = new StringBuilder(shown.front().getName()).append('\n');
        for (var cell : shown.plan().cells()) {
            var p = cell.pos().subtract(shown.getBlockPos());
            data.append(p.getX()).append(' ').append(p.getY()).append(' ').append(p.getZ()).append(' ')
                    .append(BuiltInRegistries.BLOCK.getKey(cell.block())).append(' ')
                    .append(cell.face() == null ? "-" : cell.face().getName()).append(' ')
                    .append(cell.optional() ? 1 : 0);
            if (includeStacks) data.append(' ').append(cell.block().asItem().getDefaultInstance().getMaxStackSize());
            data.append('\n');
        }
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(name + ".txt"), data);
        } catch (IOException error) { throw new UncheckedIOException(error); }
    }
}
