package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.QuantumGuidebookScreen;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.world.level.block.Block;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.GameType;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

import static br.com.quantumindustries.qa.FactoryScene.place;

final class LabScene {
    private LabScene() {}
    static <T extends Facility> T plant(ServerPlayer player, BlockPos origin, Block console,
                                          Class<T> type, int size, boolean cooled) {
        return plant(player, origin, console, type, size, cooled, Direction.SOUTH);
    }
    static <T extends Facility> T plant(ServerPlayer player, BlockPos origin, Block console,
                                          Class<T> type, int size, boolean cooled, Direction face) {
        var level = player.level();
        face(player, origin, face);
        level.setBlockAndUpdate(origin, console.defaultBlockState().setValue(HORIZONTAL_FACING, face));
        var machine = type.cast(level.getBlockEntity(origin));
        if (!machine.bind(player)) throw new AssertionError("Controller");
        for (int n = 0; n < size; n++) if (!machine.command(player, Facility.Action.LARGER))
            throw new AssertionError("Size");
        for (int y = 0; y < machine.plan().height(); y++) {
            while (machine.plan().build(player, y, false, 256) == 256) { /* continue on same layer */ }
            if (cooled) machine.plan().build(player, y, true, 256);
        }
        var survey = machine.plan().scan(level, player.getUUID());
        if (!survey.ready()) throw new AssertionError("Missing " + survey.problem());
        if (!machine.command(player, Facility.Action.START)) throw new AssertionError("Startup");
        return machine;
    }
    static void face(ServerPlayer player, BlockPos origin, Direction face) {
        player.setGameMode(GameType.CREATIVE);
        var spot = origin.relative(face, 3).getBottomCenter();
        player.connection.teleport(spot.x, spot.y, spot.z, face.getOpposite().toYRot(), 18);
    }
    static boolean tap(Minecraft game, int x, int y) {
        if (!(game.screen instanceof QuantumGuidebookScreen screen)) return false;
        double scale = Math.min((screen.width - 8d) / 672, (screen.height - 8d) / 376);
        var event = new MouseButtonEvent(screen.width / 2d + (x - 336) * scale,
                screen.height / 2d + (y - 188) * scale, new MouseButtonInfo(0, 0));
        if (!screen.mouseClicked(event, false)) throw new AssertionError("Missed lab button " + x + " " + y);
        screen.mouseReleased(event);
        return true;
    }
    static void terrace(ServerLevel world, BlockPos center) {
        for (int x = -19; x <= 19; x++) for (int z = -10; z <= 9; z++) {
            int i = Math.abs(x), j = Math.abs(z);
            var p = center.north(4).offset(x, -1, z);
            if (i + j > 25) continue;
            boolean edge = i == 19 || z == 9 || z == -10 || i + j == 25;
            boolean seam = (x + 4) % 9 == 0 || j == 5;
            place(world, p, edge ? Blocks.END_STONE_BRICKS : seam ? Blocks.PURPUR_PILLAR
                    : j == 6 && i % 3 == 0 ? Blocks.SEA_LANTERN
                    : (i + j) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
            if (edge && (i + j) % 4 == 0) {
                place(world, p.above(), Blocks.PURPUR_BLOCK);
                place(world, p.above(2), Blocks.END_ROD);
            }
        }
    }
}
