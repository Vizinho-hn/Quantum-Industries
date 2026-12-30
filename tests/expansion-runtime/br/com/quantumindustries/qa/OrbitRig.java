package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Blueprint;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.MatrioshkaBrain;
import br.com.quantumindustries.facility.OrbitalStructure;
import br.com.quantumindustries.relay.OrbitFixture;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.facility.OrbitalStructure.section;

/** End chunks are tickets of the disposable test world, never of the production controller. */
abstract class OrbitRig extends PlantRestart {
    static final BlockPos BASE = ORIGIN.east(352);
    final ServerLevel end;
    MatrioshkaBrain brain;
    Blueprint.Survey survey;

    OrbitRig(ServerLevel level) { super(level); end = level.getServer().getLevel(Level.END); }

    void bootEnd(String name) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var pos = BASE.offset(x * 16, 0, z * 16);
            end.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
            end.getChunkAt(pos);
        }
        user = new FakePlayer(end, new GameProfile(UUID.nameUUIDFromBytes(
                name.getBytes(java.nio.charset.StandardCharsets.UTF_8)), name));
        user.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        user.setPos(BASE.south(2).getCenter());
        if (resumed) brain = (MatrioshkaBrain) end.getBlockEntity(BASE);
    }
    boolean sectorsLoaded() {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++)
            if (!end.isPositionEntityTicking(BASE.offset(x * 16, 0, z * 16))) return false;
        return true;
    }
    void form(FakePlayer surveyor) {
        end.setBlockAndUpdate(BASE, ModBlocks.MATRIOSHKA_BRAIN.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        brain = (MatrioshkaBrain) end.getBlockEntity(BASE);
        check(brain.bind(user) && !brain.command(user, Facility.Action.START), "empty shell");
        check(!brain.importPlan(user, new ItemStack(ModItems.ORBITAL_PLAN.get())), "unverified document");
        var plan = OrbitFixture.confirmed(surveyor, ORIGIN);
        check(brain.importPlan(user, plan) && brain.authorized(), "valid copy");
        user.setShiftKeyDown(true);
        check(brain.importPlan(user, plan) && !brain.authorized(), "withdraw");
        user.setShiftKeyDown(false);
        check(brain.importPlan(user, plan) && brain.authorized() && plan.getCount() == 1, "import without consumption");
        Blueprint design = brain.plan();
        check(design.width() == 31 && design.depth() == 31 && design.height() == 19 && design.sockets() == 4, "volume");
        check(design.cells().stream().map(Blueprint.Cell::pos).distinct().count() == design.cells().size(), "no overlap");
        design.materials().forEach(this::parts);
        int placed = 0;
        for (int y = 0; y < design.height(); y++) {
            int n = design.build(user, y, false, 256);
            check(n > 0 && design.build(user, y, false, 256) == 0, "layer " + y);
            placed += n;
            if (y == 5 || y == 11 || y == 18) {
                var partial = design.scan(end, user.getUUID());
                int band = y == 5 ? 0 : y == 11 ? 1 : 2;
                for (int i = 0; i < 4; i++) {
                    check(partial.intact(section(band, i)), "layer survey " + band + "/" + i);
                    if (band < 2) check(!partial.intact(section(band + 1, i)), "future shell");
                }
            }
        }
        check(placed == design.required() && user.getInventory().isEmpty(), "survival bill");
        survey = design.scan(end, user.getUUID());
        check(survey.ready(), "assembly " + survey.fault() + " " + survey.problem());
        check(survey.all(FE_INLET).size() == 4 && survey.all(CRYOGENIC_INLET).size() == 4, "services");
        for (int i = 0; i < 4; i++) {
            var collector = survey.port(section(2, i), ORBITAL_RECEIVER);
            var panels = new ItemStack(ModItems.CALIBRATED_PANEL.get(), 9);
            check(!collector.supply(new ItemStack(ModItems.PANEL_BLANK.get())), "blank rejected");
            check(collector.supply(panels) && panels.getCount() == 1 && !collector.supply(panels), "eight panel limit");
            var tank = survey.port(section(1, i), CRYOGENIC_INLET);
            check(tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "coolant");
            var node = brain.node(0, i);
            check(end.getBlockState(node).getValue(BlockStateProperties.HORIZONTAL_FACING)
                    == OrbitalStructure.face(brain.front(), i), "processor face");
        }
        check(brain.command(user, Facility.Action.START), "startup");
    }
    void signal(int card, boolean on) {
        var stop = brain.node(0, card).below();
        // The contact sits directly below the node, clear of the memory rack.
        end.setBlockAndUpdate(stop, (on ? Blocks.REDSTONE_BLOCK : Blocks.AIR).defaultBlockState());
    }
    int charge(int amount) {
        int paid = 0;
        for (int i = 0; i < 4; i++) {
            var power = survey.port(section(2, i), FE_INLET);
            paid += power.receiveEnergy(amount);
        }
        return paid;
    }
}
