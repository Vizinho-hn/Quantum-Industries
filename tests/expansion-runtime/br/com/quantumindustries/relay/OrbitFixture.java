package br.com.quantumindustries.relay;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Begin a disposable endgame save just after the confirmed second transmission. */
public final class OrbitFixture {
    private OrbitFixture() {}
    public static ItemStack confirmed(ServerPlayer operator, BlockPos origin) {
        var level = operator.level();
        var archive = ArrivalArchive.get(level);
        var owner = ArrivalArchive.Operator.of(operator);
        if (!archive.confirmed()) {
            if (!archive.locate(level, origin) || !archive.record(level, origin, origin.east(20),
                    owner, owner, 1, archive.first())) throw new AssertionError("Return record");
        }
        return OrbitalPlanItem.print(archive);
    }
}
