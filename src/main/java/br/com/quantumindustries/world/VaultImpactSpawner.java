package br.com.quantumindustries.world;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.QuantumIndustries;
import br.com.quantumindustries.relay.ArrivalArchive;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import br.com.quantumindustries.block.QuantumVaultBlock;
import br.com.quantumindustries.block.entity.QuantumVaultBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.research.WorldResearchData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = QuantumIndustries.MODID)
public final class VaultImpactSpawner {
    private VaultImpactSpawner() {}

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) arrive(player);
    }

    public static void arrive(ServerPlayer player) {
        ServerLevel server = player.level();
        if (server.dimension() != Level.OVERWORLD || player.isSpectator()) return;
        WorldResearchData data = WorldResearchData.get(server);
        if (data.isVaultSpawned()) return;

        // Leave existing terrain, flora, buildings and containers untouched. Only add rubble on open ground.
        BlockPos patch = null;
        for (int[] delta : new int[][]{{12,8},{-12,8},{8,-12},{-8,-12},{6,6},{-6,6},{6,-6},{-6,-6}}) {
            var target = player.blockPosition().offset(delta[0], 0, delta[1]);
            if (!server.hasChunksAt(target.offset(-3, 0, -3), target.offset(3, 0, 3))) continue;
            var air = server.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target);
            if (Math.abs(air.getY() - player.getBlockY()) <= 6 && clear(server, player, air, 0)) {
                if (clear(server, player, air, 2)) {
                    install(player, air.above(), true);
                    return;
                }
                if (patch == null) patch = air;
            }
        }
        if (patch != null) {
            install(player, patch, false);
        } else {
            // Ocean, dense forest or protected spawn. No block placement required.
            ArrivalArchive.get(server).locate(server, player.blockPosition());
            data.markVaultSpawned();
            player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.QUANTUM_GUIDEBOOK.get()));
            player.sendSystemMessage(Component.translatable(ArrivalArchive.LABEL + "shelter"));
            return;
        }
    }

    private static boolean clear(ServerLevel level, Player player, BlockPos air, int radius) {
        if (!level.isInWorldBounds(air.above(2))) return false;
        for (BlockPos p : BlockPos.betweenClosed(air.offset(-radius, 0, -radius), air.offset(radius, 0, radius))) {
            var floor = level.getBlockState(p.below());
            if (!(floor.is(Blocks.GRASS_BLOCK) || floor.is(Blocks.DIRT) || floor.is(Blocks.SAND)
                    || floor.is(Blocks.STONE) || floor.is(Blocks.GRAVEL) || floor.is(Blocks.RED_SAND)
                    || floor.is(Blocks.PODZOL) || floor.is(Blocks.COARSE_DIRT))) return false;
            if (!level.getWorldBorder().isWithinBounds(p) || !level.isEmptyBlock(p)
                    || !level.isEmptyBlock(p.above()) || !level.isEmptyBlock(p.above(2))
                    || !level.mayInteract(player, p) || !level.mayInteract(player, p.above())) return false;
        }
        return level.getEntities(null, new AABB(air).inflate(radius, 1, radius)).isEmpty();
    }

    private static void install(ServerPlayer player, BlockPos surface, boolean rubble) {
        ServerLevel server = player.level();
        BlockPos basinFloor = surface.below();
        if (rubble) scar(server, basinFloor);
        server.setBlock(surface, ModBlocks.QUANTUM_VAULT.get().defaultBlockState().setValue(QuantumVaultBlock.OPEN, true), Block.UPDATE_ALL);
        if (server.getBlockEntity(surface) instanceof QuantumVaultBlockEntity vaultBe) {
            vaultBe.setInitialItem(new ItemStack(ModItems.QUANTUM_GUIDEBOOK.get()));
        }
        server.playSound(null, surface, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.8f, 0.7f);
        ArrivalArchive.get(server).locate(server, surface);
        WorldResearchData.get(server).markVaultSpawned();
        player.sendOverlayMessage(Component.translatable("message.quantumindustries.vault_landed"));
    }

    private static void scar(ServerLevel server, BlockPos basinFloor) {
        RandomSource random = RandomSource.create(basinFloor.asLong());
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos floorPos = basinFloor.offset(dx, 0, dz);
                int dist = Math.max(Math.abs(dx), Math.abs(dz));
                BlockState scorched;
                if (dx == 0 && dz == 0) {
                    scorched = Blocks.MAGMA_BLOCK.defaultBlockState();
                } else if (dist == 1) {
                    scorched = (dx + dz) % 2 == 0
                            ? Blocks.MAGMA_BLOCK.defaultBlockState()
                            : Blocks.BLACKSTONE.defaultBlockState();
                } else {
                    scorched = random.nextBoolean()
                            ? Blocks.BASALT.defaultBlockState()
                            : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                }
                server.setBlock(floorPos, scorched, Block.UPDATE_ALL);
            }
        }
    }
}
