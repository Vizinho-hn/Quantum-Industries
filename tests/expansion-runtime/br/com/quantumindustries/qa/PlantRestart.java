package br.com.quantumindustries.qa;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;

/** The same layer builder, inventory and permissions used in survival. */
abstract class PlantRestart extends RestartScene {
    protected FakePlayer user;

    PlantRestart(ServerLevel level) { super(level); }

    protected void parts(Block block, int count) {
        while (count > 0) {
            var stack = new ItemStack(block, Math.min(64, count));
            count -= stack.getCount();
            check(user.getInventory().add(stack) && stack.isEmpty(), "parts " + block);
        }
    }
    protected void fins(Facility machine) {
        int n = machine.plan().sockets();
        parts(ModBlocks.COOLING_FIN.get(), n);
        for (int i = 0; i < machine.plan().height(); i++) n -= machine.plan().build(user, i, true, 256);
        check(n == 0, "complete cooling circuit");
    }
    protected <T extends Facility> T build(BlockPos at, Block controller, Class<T> type, int size, boolean cooled) {
        return build(at, controller, type, size, cooled, Direction.SOUTH);
    }
    protected <T extends Facility> T build(BlockPos at, Block controller, Class<T> type, int size, boolean cooled, Direction face) {
        user.setPos(at.relative(face, 2).getCenter());
        level.setBlockAndUpdate(at, controller.defaultBlockState().setValue(HORIZONTAL_FACING, face));
        var m = type.cast(level.getBlockEntity(at));
        check(m != null && m.bind(user), "controller");
        for (int i = 0; i < size; i++) check(m.command(user, LARGER), "size " + i);
        m.plan().materials().forEach(this::parts);
        int left = m.plan().required();
        for (int y = 0; y < m.plan().height(); y++) {
            int n;
            do {
                n = m.plan().build(user, y, false, 256);
                left -= n;
            } while (n == 256);
        }
        check(left == 0, "missing parts " + left);
        if (cooled) fins(m);
        check(user.getInventory().isEmpty(), "exact inventory");
        check(m.command(user, START), "assembled " + m.statusDetail().getString());
        return m;
    }
}
