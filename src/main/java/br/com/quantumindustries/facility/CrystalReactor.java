package br.com.quantumindustries.facility;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.phys.AABB;

import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static net.minecraft.core.Direction.*;

/** Four collectors observe one live crystal above the pedestal. No changes to its AI, fire, beam or invulnerability. */
public final class CrystalReactor extends GeneratorFacility {
    public CrystalReactor(BlockPos pos, BlockState state) { super(pos, state); }
    public BlockPos pedestal() { return worldPosition.relative(front().getOpposite(), 2 + tier); }
    @Override public boolean wet() { return false; }
    @Override public int fullCooling() { return 2 << tier; }
    @Override public int pulseFE() { return ServiceHatch.REACTOR_SCALE * switch (tier) { case 0 -> 400; case 1 -> 800; default -> 1500; }; }
    @Override public int fluidCost() { return 8 + 4 * tier; }
    @Override public boolean locked() { return enabled; }
    @Override public int duration() { return 100; }

    @Override protected Blueprint layout() {
        int r = 2 + tier, top = r + 1;
        var b = new Blueprint.Builder(worldPosition, front(), 2 * r + 1, top + 1);
        var post = ModBlocks.RESONANT_STRUT.get();
        var frame = ModBlocks.INVAR_FRAME.get();
        var prism = ModBlocks.PRISM_HEAD.get();
        var fin = ModBlocks.COOLING_FIN.get();
        b.add(0, 0, r, Blocks.OBSIDIAN);
        b.add(-r, 0, r, ModBlocks.CRYOGENIC_INLET.get(), WEST);
        b.add(r, 0, r, ModBlocks.FE_OUTLET.get(), EAST);
        for (int side : new int[]{-1, 1}) {
            int end = r + side * r;
            // Front and back are arches. The outer collectors sit over the two utility ports.
            for (int y = 1; y < top; y++) {
                b.add(side * r, y, r, post);
                b.add(-1, y, end, y == top - 1 ? post : frame);
                b.add(1, y, end, y == top - 1 ? post : frame);
            }
            b.add(0, top - 1, end, frame);
            b.add(0, top, end, prism, side < 0 ? NORTH : SOUTH);
            b.add(side * r, top, r, prism, side < 0 ? EAST : WEST);
            for (int dz : new int[]{-1, 1}) {
                if (dz < 0 || tier == 2) b.add(side * r, 1, r + dz, fin);
                else b.extra(side * r, 1, r + dz, fin);
                if (tier == 2) b.extra(side * r, 2, r + dz, fin);
            }
        }
        for (int x = -r; x <= r; x++) for (int dz = -r; dz <= r; dz++) {
            int ax = Math.abs(x), az = Math.abs(dz), z = r + dz;
            if (ax + az > r + 1) continue;
            if (b.free(x, 0, z)) {
                // A solid pad keeps the approach to the pedestal visible through the arches.
                b.add(x, 0, z, ax + az == r + 1 ? frame : ax + az == r ? post
                        : ax == 0 || az == 0 ? Blocks.PURPUR_BLOCK : Blocks.END_STONE_BRICKS);
            }
            for (int y = 1; y <= top; y++) {
                // Vanilla may light a fire directly below the crystal in the End.
                if (ax + az == 0 && y == 1) continue;
                if (b.free(x, y, z)) b.air(x, y, z);
            }
        }
        return b.build();
    }

    private Condition checkCrystal(ServerLevel server) {
        if (!server.dimension().equals(Level.END)) return Condition.DIMENSION;
        BlockPos pedestal = pedestal().above();
        var state = server.getBlockState(pedestal);
        if (!state.isAir() && !state.is(Blocks.FIRE)) return Condition.CRYSTAL;
        var spot = pedestal.getBottomCenter();
        var present = server.getEntitiesOfClass(EndCrystal.class, new AABB(pedestal),
                crystal -> crystal.isAlive() && crystal.position().distanceToSqr(spot) < .0625);
        if (present.isEmpty()) return Condition.CRYSTAL;
        return present.size() == 1 ? null : Condition.AMBIGUOUS;
    }

    @Override protected Condition pulse(ServerLevel server) {
        var fault = checkCrystal(server);
        if (fault != null) return fault;
        var block = checkSupply(server);
        if (block != null) return block;
        generate();
        if (progress >= duration()) { cycles++; progress = 0; }
        return Condition.RUNNING;
    }
    @Override public Component statusDetail() {
        if (problem() == null && (condition == Condition.CRYSTAL || condition == Condition.AMBIGUOUS))
            return tr("crystal.locate", pedestal().toShortString());
        if (problem() == null && condition == Condition.DIMENSION) return tr("crystal.end");
        return super.statusDetail();
    }
    @Override public Component line(int i) {
        return switch (i) {
            case 0 -> tr("crystal.site", pedestal().toShortString());
            case 1 -> tr("crystal.flow", cycles, progress / 5);
            case 2 -> tr("crystal.returns", returns());
            case 3 -> tr("reactor.paid", grouped(generated()), used);
            default -> tr("crystal.help");
        };
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        progress = Math.clamp(progress / 5, 0, duration() / 5 - 1) * 5;
    }
}
