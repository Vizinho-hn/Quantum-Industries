package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.FluidPipeBlock;
import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity;
import br.com.quantumindustries.block.entity.PeristalticPumpBlockEntity.Status;
import br.com.quantumindustries.block.entity.SettlingVatBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.fluid.FluidTransfer;
import br.com.quantumindustries.logistics.ConnectionMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class PumpPreview {
    static final int WATER = 32;
    private static final int LAVA = 52;
    private static int ticks;
    public static volatile int scene;
    public static volatile boolean ready;

    private static BlockPos at(int x, int y, int z) { return new BlockPos(x, y, z); }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.pumpPreview") || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (!ready) return;
        ServerLevel level = player.level();
        switch (++ticks) {
            case 20 -> {
                player.gameMode.changeGameModeForPlayer(GameType.SPECTATOR);
                build(level, WATER, false);
                view(player, WATER);
            }
            case 65 -> {
                var pump = pump(level, WATER);
                int received = ((SettlingVatBlockEntity) level.getBlockEntity(at(WATER + 4, 101, 0))).storedFluid();
                require(pump.status() == Status.RUNNING && received > 0, "água para a cuba: " + pump.status() + " / " + received);
                checkSuctionFlow(level);
                checkReducers(level, WATER);
                var intake = level.getBlockState(at(WATER - 3, 100, 0));
                require(intake.getValue(BlockStateProperties.WATERLOGGED), "captação submersa");
                show(player, 1, "Água | captação submersa | saída: " + pump.lastFlow() + " mB/t");
            }
            case 100 -> {
                placePipe(level, at(WATER - 2, 101, 1), false, false);
                placePipe(level, at(WATER - 2, 101, 2), false, false);
                mode(level, at(WATER - 2, 101, 2), Direction.SOUTH, ConnectionMode.PULL);
            }
            case 125 -> {
                var pump = pump(level, WATER);
                require(pump.status() == Status.AIR && pump.lastFlow() == 0, "ramal exposto para a bomba");
                require(pipe(level, WATER - 1, 101, 0).visualFlow() == null, "vidro de sucção sem fluxo com entrada de ar");
                show(player, 2, "Ar na sucção | ramal aberto | saída: 0 mB/t");
            }
            case 161 -> mode(level, at(WATER - 2, 101, 2), Direction.SOUTH, ConnectionMode.PUSH);
            case 170 -> {
                require(pump(level, WATER).status() == Status.PRIMING, "escorva após sair de Puxar");
                require(pipe(level, WATER - 1, 101, 0).visualFlow() == null, "vidro de sucção sem fluxo durante a escorva");
            }
            case 217 -> {
                var pump = pump(level, WATER);
                require(pump.status() == Status.RUNNING && pump.lastFlow() > 0, "retomada após a escorva");
                checkSuctionFlow(level);
                require(pipe(level, WATER - 2, 101, 1).visualFlow() == null, "ramal sem transferência permanece sem fluxo");
                show(player, 3, "Ramal fechado | escorva concluída | saída: " + pump.lastFlow() + " mB/t");
            }
            case 235 -> mode(level, at(WATER - 2, 101, 2), Direction.SOUTH, ConnectionMode.NONE);
            case 240 -> require(pump(level, WATER).status() == Status.RUNNING, "ramal em Nenhum mantém a sucção");
            case 250 -> {
                build(level, LAVA, true);
                view(player, LAVA);
            }
            case 275 -> {
                var pump = pump(level, LAVA);
                require(pump.status() == Status.HEAT && level.getBlockState(at(LAVA - 3, 100, 0)).is(Blocks.LAVA),
                        "cobre/vidro comum bloqueiam lava: " + pump.status());
                show(player, 4, "Vidro comum | lava bloqueada | fonte intacta");
            }
            case 310 -> {
                for (int offset = -3; offset <= 5; offset++) {
                    if (offset != 0) placePipe(level, at(LAVA + offset, 101, 0), true, false);
                }
                mode(level, at(LAVA - 3, 101, 0), Direction.DOWN, ConnectionMode.PULL);
            }
            case 345 -> {
                int delivered = 0;
                for (int offset = 1; offset <= 5; offset++) {
                    var pipe = (FluidPipeBlockEntity) level.getBlockEntity(at(LAVA + offset, 101, 0));
                    if (FluidTransfer.isLava(pipe.tank().getResource(0))) delivered += pipe.storedFluid();
                }
                require(delivered == 1000, "lava refratária chegou à saída; total: " + delivered);
                require(!level.getFluidState(at(LAVA - 3, 100, 0)).isSource(), "fonte de lava consumida");
                checkReducers(level, LAVA);
                show(player, 5, "Tubulação refratária | " + delivered + " mB de lava na saída");
            }
            case 380 -> {
                player.connection.teleport(LAVA + 1.05, 100.75, 3.30, 162f, 14f);
                show(player, 6, "Redutores | pontas alinhadas às flanges da bomba");
            }
            case 425 -> {
                checkChunkBoundary(level);
                var rotors = java.util.List.of(ModBlocks.SMALL_COGWHEEL.get(), ModBlocks.LARGE_COGWHEEL.get(),
                        ModBlocks.IRON_FLYWHEEL.get());
                for (int i = 0; i < rotors.size(); i++)
                    level.setBlock(at(LAVA + 2 * i, 108, 0), rotors.get(i).defaultBlockState()
                            .setValue(BlockStateProperties.AXIS, Direction.Axis.Z), Block.UPDATE_ALL);
                player.connection.teleport(LAVA + 2.5, 108.6, 7, 180f, 10f);
                show(player, 7, "Engrenagens e volante");
            }
            case 510 -> scene = 8;
            default -> { }
        }
        if (ticks >= 22 && ticks < 250) pump(level, WATER).receiveEnergy(8);
        if (ticks >= 252 && ticks < 380) pump(level, LAVA).receiveEnergy(8);
    }

    private static void checkChunkBoundary(ServerLevel level) {
        BlockPos inlet = at(160015, 224, 160008);
        level.getChunkAt(inlet);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        level.setBlock(inlet, ModBlocks.GLASS_PIPE.get().defaultBlockState(), flags);
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(inlet);
        pipe.connectionModes().set(Direction.WEST, ConnectionMode.PULL);
        for (var pos : java.util.List.of(inlet.west(), inlet.west().north(), inlet.west().south()))
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), flags);
        var pumpPos = inlet.north();
        level.setBlock(pumpPos, ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH), flags);
        level.setBlock(pumpPos.north(), ModBlocks.SETTLING_VAT.get().defaultBlockState(), flags);
        var pump = (PeristalticPumpBlockEntity) level.getBlockEntity(pumpPos);
        var vat = (SettlingVatBlockEntity) level.getBlockEntity(pumpPos.north());
        require(!level.hasChunkAt(inlet.east()), "vizinho descarregado antes do bombeamento");
        int before = vat.storedFluid();
        pump.receiveEnergy(8);
        require(pump.pump(true) && vat.storedFluid() > before, "face automática permite entrega na borda");
        for (var side : java.util.List.of(ConnectionMode.PULL, ConnectionMode.PUSH)) {
            pipe.connectionModes().set(Direction.EAST, side);
            pump.receiveEnergy(8);
            require(!pump.pump(true) && pump.status() == Status.INCOMPLETE, "face explícita na borda " + side);
        }
        require(!level.hasChunkAt(inlet.east()), "vizinho continua descarregado");
        for (var pos : java.util.List.of(inlet, inlet.west(), inlet.west().north(), inlet.west().south(), pumpPos, pumpPos.north()))
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
    }

    private static void require(boolean ok, String description) {
        if (!ok) throw new AssertionError("PUMP QA: " + description);
        System.out.println("PUMP QA PASS: " + description);
    }

    private static void show(ServerPlayer player, int index, String caption) {
        player.sendOverlayMessage(Component.literal(caption));
        scene = index;
    }

    private static void view(ServerPlayer player, int x) {
        player.connection.teleport(x + 1.5, 102.35, 7.65, 169f, 20f);
    }

    private static void checkReducers(ServerLevel level, int x) {
        var inlet = level.getBlockState(at(x - 1, 101, 0));
        var outlet = level.getBlockState(at(x + 1, 101, 0));
        require(FluidPipeBlock.end(inlet, Direction.EAST) == FluidPipeBlock.End.REDUCED
                && FluidPipeBlock.end(outlet, Direction.WEST) == FluidPipeBlock.End.REDUCED
                && FluidPipeBlock.end(outlet, Direction.EAST) == FluidPipeBlock.End.FULL,
                "redutores somente nas faces ligadas à bomba");
    }

    private static void checkSuctionFlow(ServerLevel level) {
        var straight = pipe(level, WATER - 1, 101, 0);
        var flow = straight.visualFlow();
        var bend = pipe(level, WATER - 3, 101, 0).visualFlow();
        require(straight.storedFluid() == 0 && flow != null && flow.fluid().is(net.minecraft.world.level.material.Fluids.WATER)
                && flow.inlet().orElse(null) == Direction.WEST && flow.outlet().orElse(null) == Direction.EAST,
                "vidro mostra água em trânsito sem alterar o reservatório");
        require(bend != null && bend.inlet().orElse(null) == Direction.DOWN && bend.outlet().orElse(null) == Direction.EAST,
                "trajeto visual acompanha curva ascendente na sucção");
    }

    private static FluidPipeBlockEntity pipe(ServerLevel level, int x, int y, int z) {
        return (FluidPipeBlockEntity) level.getBlockEntity(at(x, y, z));
    }

    private static PeristalticPumpBlockEntity pump(ServerLevel level, int x) {
        return (PeristalticPumpBlockEntity) level.getBlockEntity(at(x, 101, 0));
    }

    private static void placePipe(ServerLevel level, BlockPos pos, boolean refractory, boolean submerged) {
        var block = refractory ? ModBlocks.REFRACTORY_PIPE.get() : ModBlocks.GLASS_PIPE.get();
        var state = block.defaultBlockState().setValue(BlockStateProperties.WATERLOGGED, submerged);
        level.setBlock(pos, state, Block.UPDATE_ALL);
    }

    private static void mode(ServerLevel level, BlockPos pos, Direction side, ConnectionMode value) {
        var pipe = (FluidPipeBlockEntity) level.getBlockEntity(pos);
        pipe.connectionModes().set(side, value);
        pipe.connectionChanged();
    }

    private static void build(ServerLevel level, int x, boolean lava) {
        for (int dx = -6; dx <= 6; dx++) {
            for (int z = -3; z <= 3; z++) {
                level.setBlock(at(x + dx, 99, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                for (int y = 100; y <= 103; y++) {
                    level.setBlock(at(x + dx, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        for (int dx = -6; dx <= -2; dx++) {
            for (int z = -2; z <= 2; z++) {
                if (dx == -6 || dx == -2 || Math.abs(z) == 2) {
                    level.setBlock(at(x + dx, 100, z), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
                } else if (!lava) {
                    level.setBlock(at(x + dx, 100, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        if (lava) level.setBlock(at(x - 3, 100, 0), Blocks.LAVA.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(at(x, 100, 0), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(at(x, 101, 0), ModBlocks.PERISTALTIC_PUMP.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), Block.UPDATE_ALL);
        for (int offset = -3; offset <= (lava ? 5 : 3); offset++) {
            if (offset != 0) placePipe(level, at(x + offset, 101, 0), false, false);
        }
        if (lava) {
            mode(level, at(x - 3, 101, 0), Direction.DOWN, ConnectionMode.PULL);
        } else {
            placePipe(level, at(x - 3, 100, 0), false, true);
            mode(level, at(x - 3, 100, 0), Direction.WEST, ConnectionMode.PULL);
            level.setBlock(at(x + 4, 100, 0), Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(at(x + 4, 101, 0), ModBlocks.SETTLING_VAT.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }
}
