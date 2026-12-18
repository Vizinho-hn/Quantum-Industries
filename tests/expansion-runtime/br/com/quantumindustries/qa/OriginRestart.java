package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.origin.OriginBeacon;
import br.com.quantumindustries.origin.ResonancePylon;
import br.com.quantumindustries.origin.SkyArray;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.origin.OriginBeacon.Phase.*;
import static br.com.quantumindustries.origin.SkyArray.Tone.*;

/** The ritual uses actual block interactions. All exterior slots and the core survive a second JVM. */
final class OriginRestart extends RestartScene {
    private OriginBeacon core;
    private FakePlayer builder, guest;
    private int accepted, stopped, charged;
    private final List<SkyArray.Tone> pitch = List.of(ASH, MILL, ECHO, OPTICS);

    OriginRestart(ServerLevel level) { super(level); }
    private void command(String text) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), text);
    }
    private BlockPos pos(int i) { return i == -1 ? ORIGIN : SkyArray.corner(ORIGIN, i); }
    private void touch(int i, FakePlayer actor, ItemStack hand, boolean remove) {
        BlockPos at = pos(i);
        actor.setShiftKeyDown(remove);
        var hit = new BlockHitResult(at.getCenter(), Direction.SOUTH, at, false);
        if (hand.isEmpty()) level.getBlockState(at).useWithoutItem(level, actor, hit);
        else level.getBlockState(at).useItemOn(hand, level, actor, InteractionHand.MAIN_HAND, hit);
        actor.setShiftKeyDown(false);
    }
    private void put(int i, ItemStack hand) {
        touch(i, builder, hand, false);
        check(hand.isEmpty(), "sample not transferred " + i + " " + hand);
    }
    private ResonancePylon stand(int i) { return (ResonancePylon) level.getBlockEntity(pos(i)); }
    private int drops(BlockPos at, ItemStack object) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(object.getItem())).mapToInt(ItemStack::getCount).sum();
    }
    @Override protected void start() {
        builder = player("Stargazer");
        guest = player("SpectatorTwo");
        if (!resumed) {
            command("time set noon");
            command("weather clear");
            place(ORIGIN, ModBlocks.ORIGIN_BEACON.get());
            check(SkyArray.inspect(level, ORIGIN).fault() == SkyArray.Fault.MISSING, "missing stand");
            for (int i = 0; i < 4; i++) place(pos(i), ModBlocks.RESONANCE_PYLON.get());
            var bogus = new ItemStack(Items.DIAMOND);
            touch(0, builder, bogus, false);
            check(bogus.getCount() == 1 && stand(0).tone() == null, "non sample");
            for (int i = 0; i < 3; i++) put(i, pitch.get(i).icon());
            check(SkyArray.inspect(level, ORIGIN).fault() == SkyArray.Fault.EMPTY, "empty stand");
            put(3, MILL.icon());
            check(SkyArray.inspect(level, ORIGIN).fault() == SkyArray.Fault.DUPLICATE, "duplicate tone");
            touch(3, guest, ItemStack.EMPTY, true);
            check(guest.getInventory().isEmpty() && stand(3).tone() == MILL, "foreign retrieval");
            touch(3, builder, ItemStack.EMPTY, true);
            check(builder.getInventory().countItem(MILL.icon().getItem()) == 1 && stand(3).tone() == null, "recover stand");
            put(3, OPTICS.icon());
            check(SkyArray.inspect(level, ORIGIN).intact(), "valid array");
            put(-1, new ItemStack(ModItems.STELLAR_COMPASS.get()));
        }
        core = (OriginBeacon) level.getBlockEntity(ORIGIN);
        check(core.waiting() && !core.litStar(), "lost compass");
        for (int i = 0; i < 4; i++) check(stand(i).tone() == pitch.get(i), "corner " + i);
        check(core.terminal(Direction.NORTH) != null && core.terminal(Direction.EAST) == null, "rear power");
        touch(-1, guest, ItemStack.EMPTY, true);
        check(core.waiting() && guest.getInventory().isEmpty(), "foreign compass");
        if (resumed) {
            check(core.elapsed() == 112, "resume at " + core.elapsed());
            accepted = core.energy() + core.elapsed() * OriginBeacon.WORK;
            place(ORIGIN.above(4), Blocks.STONE);
        }
    }
    @Override protected boolean tick() {
        if (ticks > 510) throw new AssertionError(core.phase() + " " + core.elapsed() + " clock " + level.getOverworldClockTime());
        if (!resumed) {
            if (ticks == 10) {
                check(core.phase() == DAY && core.elapsed() == 0, "daylight " + core.phase());
                command("time set midnight");
            }
            if (ticks == 20) {
                check(core.phase() == LOW && core.elapsed() == 0, "starved");
                command("weather rain");
            }
            if (ticks == 52) {
                check(core.phase() == RAIN && core.elapsed() == 0, "rain " + core.phase());
                command("weather clear");
            }
            if (ticks > 45) {
                accepted += core.receiveEnergy(300);
                check(core.receiveEnergy(1) == 0, "shared input rate");
            }
            if (ticks == 105) {
                stopped = core.elapsed();
                check(stopped > 0 && core.observing(), "no sky lock");
                place(pos(0).above(), Blocks.STONE);
            }
            if (ticks == 116) {
                check(core.elapsed() == stopped && core.phase() == FRAME, "covered pylon");
                place(pos(0).above(), Blocks.AIR);
            }
            check(accepted - core.energy() == core.elapsed() * OriginBeacon.WORK, "bad work charge");
            return core.elapsed() == 112;
        }
        if (ticks == 10) {
            check(core.phase() == FRAME && core.elapsed() == 112, "sky blocked");
            place(ORIGIN.above(4), Blocks.AIR);
        }
        if (ticks == 14) touch(2, builder, ItemStack.EMPTY, true);
        if (ticks == 25) {
            check(core.phase() == FRAME && stand(2).tone() == null, "disconnected corner");
            check(builder.getInventory().countItem(ECHO.icon().getItem()) == 1, "missing echo");
            var stack = builder.getInventory().removeItem(builder.getInventory().findSlotMatchingItem(ECHO.icon()), 1);
            put(2, stack);
        }
        if (charged == 0) {
            check(accepted - core.energy() == core.elapsed() * OriginBeacon.WORK, "charge mismatch after restart");
            if (!core.litStar()) return false;
            check(core.elapsed() == 300 && core.signal() == 15 && !core.waiting(), "one completion");
            check(accepted - core.energy() == 12000, "cost");
            charged = ticks;
        }
        if (ticks - charged < 25) return false;
        check(accepted - core.energy() == 12050 && core.phase() == SHINING, "field overhead");
        touch(-1, guest, ItemStack.EMPTY, true);
        check(guest.getInventory().isEmpty() && core.litStar(), "stolen star");
        touch(-1, builder, ItemStack.EMPTY, true);
        touch(-1, builder, ItemStack.EMPTY, true);
        check(!core.waiting() && !core.litStar() && core.signal() == 0, "unload");
        check(builder.getInventory().countItem(ModItems.ORIGIN_STAR.get()) == 1, "duplicate reward");
        var prize = new ItemStack(ModItems.ORIGIN_STAR.get());
        put(-1, builder.getInventory().removeItem(builder.getInventory().findSlotMatchingItem(prize), 1));
        place(ORIGIN, Blocks.AIR);
        check(drops(ORIGIN, prize) == 1, "drop once");
        for (int i = 0; i < 4; i++) {
            place(pos(i), Blocks.AIR);
            check(drops(pos(i), pitch.get(i).icon()) == 1, "recovered corner " + i);
        }
        return true;
    }
}
