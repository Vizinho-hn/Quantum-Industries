package br.com.quantumindustries.qa;

import br.com.quantumindustries.core.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Compare a single block, a repeated surface, the four horizontal directions and the inventory at a fixed scale. */
final class MegastructurePreview extends FactoryScene<MegastructurePreview.View> {
    enum View { FRAME, JOINT, LATTICE, DOCK, COIL, POLE, BLANKET, FUSION, TOGETHER, BUS, LOOP, LINKS, TRUSS, COLLECTOR, RECEIVER, RADIATOR, PROCESSOR, BRAIN, ORBIT, GIRDER, DIRECTIONS, INVENTORY }

    MegastructurePreview() { super(View.values()); }
    @Override protected String result() { return "Invar frames, tokamak and orbital blocks, orientations, seams and item models"; }
    @Override protected int duration(View v) { return 25; }
    @Override protected boolean screen(View v) { return v == View.INVENTORY; }

    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        Block[] fusion = {ModBlocks.PLASMA_WALL.get(), ModBlocks.TOROIDAL_COIL.get(), ModBlocks.FUSION_PLANT.get(),
                ModBlocks.TOKAMAK_SOLENOID.get(), ModBlocks.PARTICLE_CONVERTER.get()};
        Block[] end = {ModBlocks.ORBITAL_PROCESSOR.get(), ModBlocks.ORBITAL_RADIATOR.get(), ModBlocks.MATRIOSHKA_BRAIN.get(),
                ModBlocks.ORBITAL_TRUSS.get(), ModBlocks.ORBITAL_RECEIVER.get()};
        for (int x = -5; x <= 5; x++) for (int y = 0; y < 3; y++)
            place(level, ORIGIN.offset(x, y, 0), Blocks.AIR);
        switch (v) {
            case JOINT, LATTICE -> {
                for (int x = -2; x <= 2; x++) for (int y = 0; y < 3; y++) {
                    var at = ORIGIN.offset(x, y, 0);
                    var facing = Direction.from2DDataValue((x + y + 4) & 3);
                    level.setBlockAndUpdate(at, ModBlocks.INVAR_FRAME.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
                    check(level.getBlockState(at).getValue(BlockStateProperties.HORIZONTAL_FACING) == facing, "frame rotation");
                }
                if (v == View.JOINT) camera(player, ORIGIN.above(), 1.46, 180, 0, .15);
                else camera(player, ORIGIN.above(), 4.75, 160, 13, .44);
            }
            case TOGETHER, ORBIT -> {
                var row = v == View.TOGETHER ? fusion : end;
                for (int i = 0; i < row.length; i++) place(level, ORIGIN.offset((i-2)*2, 0, 0), row[i]);
                camera(player, ORIGIN, 5.3, 176, 16);
            }
            case LINKS -> {
                for (int x = -3; x <= 3; x++) {
                    place(level, ORIGIN.east(x), ModBlocks.LIGHT_BUS.get());
                    place(level, ORIGIN.east(x).above(), ModBlocks.HEAT_LOOP.get());
                }
                camera(player, ORIGIN, 4.2, 152, 16, 1.0);
            }
            case GIRDER -> {
                for (int x = -3; x <= 3; x++) {
                    place(level, ORIGIN.offset(x, 0, 0), ModBlocks.ORBITAL_TRUSS.get());
                    if (x != 0) place(level, ORIGIN.offset(x, 1, 0), ModBlocks.COLLECTOR_WING.get());
                }
                place(level, ORIGIN.above(), ModBlocks.ORBITAL_RECEIVER.get());
                camera(player, ORIGIN, 4.4, 158, 9, 1.0);
            }
            case DIRECTIONS -> {
                int i = -3;
                for (var dir : Direction.Plane.HORIZONTAL) {
                    var p = ORIGIN.east(i);
                    level.setBlockAndUpdate(p, ModBlocks.ORBITAL_RADIATOR.get().defaultBlockState()
                            .setValue(BlockStateProperties.HORIZONTAL_FACING, dir));
                    check(level.getBlockState(p).getValue(BlockStateProperties.HORIZONTAL_FACING) == dir, "facing");
                    i += 2;
                }
                camera(player, ORIGIN, 4.5, 170, 24);
            }
            case INVENTORY -> {
                for (int i = 0; i < 4; i++) {
                    player.getInventory().setItem(i, new ItemStack(fusion[(i + 1) % 4]));
                    player.getInventory().setItem(i+4, new ItemStack(end[i]));
                }
                player.getInventory().setItem(8, new ItemStack(ModBlocks.COLLECTOR_WING.get()));
                player.getInventory().setItem(9, new ItemStack(ModBlocks.LIGHT_BUS.get()));
                player.getInventory().setItem(10, new ItemStack(ModBlocks.HEAT_LOOP.get()));
                player.getInventory().setItem(11, new ItemStack(ModBlocks.CONSTRUCTION_DOCK.get()));
                player.getInventory().setItem(12, new ItemStack(ModBlocks.INVAR_FRAME.get()));
                menu(player);
                place(level, ORIGIN, ModBlocks.ORBITAL_TRUSS.get());
                place(level, ORIGIN.east(), Blocks.CRAFTING_TABLE);
                place(level, ORIGIN.west(), ModBlocks.TOROIDAL_COIL.get());
            }
            default -> {
                Block block = switch (v) {
                    case FRAME -> ModBlocks.INVAR_FRAME.get();
                    case DOCK -> ModBlocks.CONSTRUCTION_DOCK.get();
                    case COIL -> ModBlocks.TOROIDAL_COIL.get();
                    case POLE -> ModBlocks.TOKAMAK_SOLENOID.get();
                    case BLANKET -> ModBlocks.PLASMA_WALL.get();
                    case FUSION -> ModBlocks.FUSION_PLANT.get();
                    case BUS -> ModBlocks.LIGHT_BUS.get();
                    case LOOP -> ModBlocks.HEAT_LOOP.get();
                    case TRUSS -> ModBlocks.ORBITAL_TRUSS.get();
                    case COLLECTOR -> ModBlocks.COLLECTOR_WING.get();
                    case RECEIVER -> ModBlocks.ORBITAL_RECEIVER.get();
                    case RADIATOR -> ModBlocks.ORBITAL_RADIATOR.get();
                    case PROCESSOR -> ModBlocks.ORBITAL_PROCESSOR.get();
                    case BRAIN -> ModBlocks.MATRIOSHKA_BRAIN.get();
                    default -> throw new AssertionError(v);
                };
                place(level, ORIGIN, block);
                camera(player, ORIGIN, 1.66, 149, 22);
            }
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {}
}
