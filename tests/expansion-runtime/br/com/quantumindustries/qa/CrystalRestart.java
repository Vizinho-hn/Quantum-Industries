package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.CrystalReactor;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;

final class CrystalRestart extends RestartScene {
    private static final BlockPos BASE = ORIGIN.east(352).south(4);
    private static final UUID ENGINEER = UUID.nameUUIDFromBytes("Prism".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private final ServerLevel end;
    private CrystalReactor site, copy;
    private FakePlayer user;
    private EndCrystal source, duplicate;
    private ServiceHatch port, outlet;
    private int phase, drawn, since;
    private long paid;

    CrystalRestart(ServerLevel level) { super(level); end = level.getServer().getLevel(Level.END); }

    private CrystalReactor build(ServerLevel world, BlockPos base, int size) {
        var maker = new FakePlayer(world, new GameProfile(ENGINEER, "Prism"));
        maker.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        maker.setPos(base.south(2).getCenter());
        world.setBlockAndUpdate(base, ModBlocks.CRYSTAL_REACTOR.get().defaultBlockState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var plant = (CrystalReactor) world.getBlockEntity(base);
        check(plant.bind(maker), "owner");
        for (int s = 0; s <= size; s++) {
            if (s > 0) check(plant.command(maker, LARGER), "expand");
            check(plant.plan().width() == 5 + 2 * s && plant.plan().height() == 4 + s, "dimensions");
        }
        for (var e : plant.plan().materials().entrySet())
            check(maker.getInventory().add(new ItemStack(e.getKey(), e.getValue())), "inventory");
        for (int layer = 0; layer < plant.plan().height(); layer++)
            check(plant.plan().build(maker, layer, false, 256) > 0, "layer " + layer);
        check(plant.command(maker, START), "ready");
        check(maker.getInventory().isEmpty(), "consumed bill");
        return plant;
    }
    @Override protected void start() {
        end.setChunkForced(BASE.getX() >> 4, BASE.getZ() >> 4, true);
        end.getChunkAt(BASE);
        user = new FakePlayer(end, new GameProfile(ENGINEER, "Prism"));
        user.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        user.setPos(BASE.south(2).getCenter());
        if (!resumed) {
            copy = build(level, ORIGIN, 0);
            site = build(end, BASE, 2);
            check(site.pulseTicks() == 10 && site.fins() == 4 && site.ratedPower() == 150 * ServiceHatch.REACTOR_SCALE, "minimum cooling");
            check(end.getBlockState(site.pedestal()).is(Blocks.OBSIDIAN), "obsidian base");
        } else site = (CrystalReactor) end.getBlockEntity(BASE);
        var layout = site.plan().scan(end, user.getUUID());
        check(layout.ready(), "layout " + layout.problem());
        port = layout.port(CRYOGENIC_INLET);
        outlet = layout.port(FE_OUTLET);
        if (!resumed) check(port.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "one cylinder");
        else check(site.generated() == 93000L * ServiceHatch.REACTOR_SCALE && site.used() == 992 && port.coolant() == 8 && site.progress() == 10, "pulse checkpoint");
    }
    private EndCrystal crystal() {
        var list = end.getEntitiesOfClass(EndCrystal.class, new AABB(site.pedestal().above()));
        return list.size() == 1 ? list.get(0) : null;
    }
    private void install() {
        var pos = site.pedestal();
        var stack = new ItemStack(Items.END_CRYSTAL);
        user.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(pos.getCenter().add(0, .5, 0), Direction.UP, pos, false);
        check(stack.useOn(new UseOnContext(user, InteractionHand.MAIN_HAND, hit)).consumesAction(), "vanilla crystal item");
        source = crystal();
        check(source != null && stack.isEmpty(), "placed crystal");
        source.addTag("qi_untouched");
        var spot = pos.above().getBottomCenter();
        duplicate = new EndCrystal(end, spot.x, spot.y, spot.z);
        check(end.addFreshEntity(duplicate), "temporary second source");
    }
    private boolean initial() {
        if (phase == 0 && ticks >= 25) {
            check(copy.condition() == Facility.Condition.DIMENSION && copy.generated() == 0, "End only");
            check(site.condition() == Facility.Condition.CRYSTAL && site.used() == 0, "actual crystal needed");
            install();
            phase++;
        } else if (phase == 1 && site.condition() == Facility.Condition.AMBIGUOUS) {
            check(site.used() == 0, "no duplicate harvesting");
            duplicate.discard();
            check(site.command(user, MODE), "rated power");
            phase++;
        } else if (phase == 2 && site.condition() == Facility.Condition.DISSIPATION) {
            check(user.getInventory().add(new ItemStack(ModBlocks.COOLING_FIN.get(), 4)), "upgrade");
            check(site.plan().build(user, 2, true, 4) == 4, "add fins");
            phase++;
        } else if (phase == 3 && site.condition() == Facility.Condition.SATURATED) {
            check(site.generated() == 63000L * ServiceHatch.REACTOR_SCALE && site.used() == 672 && port.coolant() == 328, "buffer limit");
            check(site.ratedPower() == 300 * ServiceHatch.REACTOR_SCALE && site.fins() == 8, "full cooling");
            paid = site.generated();
            since = ticks;
            phase++;
        } else if (phase == 4 && ticks - since >= 9) {
            check(site.generated() == paid && outlet.energy() == paid, "no idle fuel charges");
            phase++;
        } else if (phase == 5) {
            drawn += outlet.extractEnergy(ServiceHatch.OUTLET_RATE);
            if (site.condition() == Facility.Condition.COOLANT) {
                check(site.generated() == 93000L * ServiceHatch.REACTOR_SCALE && site.used() == 992 && port.coolant() == 8, "one cylinder");
                check(outlet.energy() + drawn == site.generated(), "energy balance");
                check(source == crystal() && source.isAlive() && source.getBeamTarget() == null, "source preserved");
                check(port.product().getCount() == 1 && port.product().is(ModItems.EMPTY_CYLINDER.get()), "return once");
                return true;
            }
        }
        return false;
    }
    @Override protected boolean tick() {
        if (!resumed) return initial();
        if (phase == 0 && ticks >= 25) {
            source = crystal();
            check(source != null && source.entityTags().contains("qi_untouched"), "persisted crystal");
            check(site.generated() == 93000L * ServiceHatch.REACTOR_SCALE && port.product().getCount() == 1, "no unearned credit");
            check(port.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "fresh coolant");
            phase++;
        } else if (phase == 1 && site.generated() >= 96000L * ServiceHatch.REACTOR_SCALE) {
            check(site.used() == 1024 && port.coolant() == 976 && port.product().getCount() == 2, "crossed cylinder boundary");
            source.discard();
            phase++;
        } else if (phase == 2 && site.condition() == Facility.Condition.CRYSTAL) {
            check(site.generated() == 96000L * ServiceHatch.REACTOR_SCALE && site.used() == 1024, "crystal removed");
            check(site.command(user, STOP), "stop");
            end.removeBlock(site.pedestal().above(), false);
            install();
            duplicate.discard();
            check(site.command(user, MODE), "signal");
            check(site.command(user, START), "activation");
            since = ticks;
            phase++;
        } else if (phase == 3 && ticks - since > 12) {
            check(site.condition() == Facility.Condition.IDLE && site.used() == 1024, "redstone standby");
            end.setBlockAndUpdate(BASE.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            phase++;
        } else if (phase == 4 && site.running()) {
            check(site.generated() == 97500L * ServiceHatch.REACTOR_SCALE && site.used() == 1040, "redstone pulse");
            check(crystal() == source, "crystal after signal");
            return true;
        }
        return false;
    }
}
