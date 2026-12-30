package br.com.quantumindustries.qa;

import java.nio.file.Files;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Opt-in, disposable integrated-server scene. Advance only after each screenshot has been flushed. */
abstract class FactoryScene<V extends Enum<V>> {
    private final V[] sequence;
    private final boolean clips;
    private volatile V requested, applied;
    private volatile boolean ready, captured;
    private volatile int sceneAge;
    private int ticks, frames, movieFrame, renderedFrames;
    private int nextView = 1;
    private boolean saving, acted;
    protected int age;

    FactoryScene(V[] views) {
        sequence = views;
        requested = views[0];
        clips = Boolean.getBoolean("quantumindustries.captureFrames");
    }
    protected abstract void enter(V view, ServerPlayer player, ServerLevel level);
    protected abstract void tick(V view, ServerPlayer player, ServerLevel level);
    protected abstract int duration(V view);
    protected abstract String result();
    protected boolean screen(V view) { return false; }
    protected int timeoutTicks() { return 500; }
    protected boolean clip(V view) { return false; }
    protected boolean interact(V view, Minecraft game) { return true; }
    protected void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(requested + " " + why);
    }
    protected static void menu(ServerPlayer player) {
        player.setGameMode(GameType.SURVIVAL);
        player.connection.teleport(8.5, 148, 11.3, 180, 19);
    }
    protected static void close(ServerPlayer player) {
        player.closeContainer();
        player.setGameMode(GameType.SPECTATOR);
    }
    protected static void click(ServerPlayer player, BlockPos pos) {
        var level = player.level();
        level.getBlockState(pos).useWithoutItem(level, player,
                new BlockHitResult(pos.getCenter(), Direction.SOUTH, pos, false));
    }
    protected static void place(ServerLevel level, BlockPos pos, Block block) {
        var state = block.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        level.setBlockAndUpdate(pos, state);
    }

    final void server(ServerPlayer player) {
        if (!ready) return;
        var level = player.level();
        if (++ticks == 1) {
            player.getInventory().clearContent();
            player.setGameMode(GameType.SPECTATOR);
            SupplyLinePreview.shop(level);
            camera(player, ORIGIN, 1.8, 151, 25);
        }
        if (ticks < 35) return;
        V view = requested;
        if (view != applied) {
            age = sceneAge = 0;
            enter(view, player, level);
            applied = view;
        }
        tick(view, player, level);
        sceneAge = ++age;
    }
    /** Client ticks can catch up in batches. Input that depends on the picture must wait for a real frame. */
    protected final int renderedFrames() { return renderedFrames; }
    final void record() {
        renderedFrames++;
        V view = applied;
        if (!clips || !ready || requested != view || captured || sceneAge < 4 || !clip(view)) return;
        var game = Minecraft.getInstance();
        String name = String.format(Locale.ROOT, "clip-%s-%05d.png", view.name().toLowerCase(Locale.ROOT), ++movieFrame);
        Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1, ignored -> {});
    }
    final void client() throws Exception {
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        V view = requested;
        if (captured) {
            saving = captured = acted = false;
            frames = 0;
            if (nextView == sequence.length) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + sequence.length + " views. " + result());
                game.stop();
            } else requested = sequence[nextView++];
            return;
        }
        game.options.hideGui = !screen(view);
        if (++frames > timeoutTicks()) throw new AssertionError("Timeout at " + view);
        if (!acted && frames >= 4) acted = interact(view, game);
        if (!acted || saving || frames < 7 || sceneAge < duration(view)) return;
        saving = true;
        System.out.println("FACTORY_VIEW " + view);
        Screenshot.grab(game.gameDirectory, view.name().toLowerCase(Locale.ROOT) + ".png",
                game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
