package br.com.quantumindustries.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;

public final class PortableSawItem extends Item {
    private static final int MAX_HORIZONTAL_DISTANCE = 4;
    private static final String MODE = "qi_saw_tree";
    private static final String CUT_STARTED = "qi_saw_cut_started";
    private static final int STROKE_TICKS = 14;
    private static final TagKey<Block> TRUNKS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("quantumindustries", "saw_trunks"));

    public PortableSawItem(Properties properties) {
        super(properties.axe(ToolMaterial.IRON, 5.0f, -3.1f).durability(512));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            PersonalToolModes.toggle(serverPlayer, player.getItemInHand(hand), MODE, "saw_single", "saw_tree");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) return use(context.getLevel(), player, context.getHand());
        var state = context.getLevel().getBlockState(context.getClickedPos());
        if (!state.is(TRUNKS) || !PersonalToolModes.enabled(context.getItemInHand(), MODE)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        var level = serverPlayer.level();
        var tool = context.getItemInHand();
        if (serverPlayer.isSpectator() || serverPlayer.getCooldowns().isOnCooldown(tool)) return InteractionResult.FAIL;
        var logs = findTree(level, context.getClickedPos(), state.getBlock(), PersonalProductionConfig.SAW_LOG_LIMIT.get());
        if (logs.isEmpty()) {
            PersonalToolModes.feedback(serverPlayer, "saw_no_tree");
            return InteractionResult.SUCCESS;
        }
        serverPlayer.getCooldowns().addCooldown(tool, 16);
        var cut = false;
        for (BlockPos pos : logs) {
            if (tool.isEmpty() || player.getMainHandItem() != tool) break;
            if (!level.hasChunkAt(pos) || !serverPlayer.mayInteract(level, pos)) break;
            var current = level.getBlockState(pos);
            if (!current.is(state.getBlock()) || !tool.isCorrectToolForDrops(current)) break;
            // Uses vanilla per-block drops, experience, axe wear and NeoForge break events.
            if (!serverPlayer.gameMode.destroyBlock(pos)) break;
            cut = true;
        }
        if (cut) level.playSound(null, context.getClickedPos(), SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, .8f, .75f);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (level instanceof ServerLevel server && state.is(TRUNKS)
                && stack.isCorrectToolForDrops(state) && state.getDestroySpeed(level, pos) > 0) {
            var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            long previous = data.getLongOr(CUT_STARTED, Long.MIN_VALUE);
            if (previous != server.getGameTime()) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack,
                        tag -> tag.putLong(CUT_STARTED, server.getGameTime()));
                setFrame(stack, 1);
                server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, .3f, 1.2f);
                server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                        pos.getX() + .5, pos.getY() + .55, pos.getZ() + .5, 10, .28, .2, .28, .12);
            }
        }
        return super.mineBlock(stack, level, state, pos, miner);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity carrier, EquipmentSlot slot) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        var started = data.getLong(CUT_STARTED);
        if (started.isEmpty()) return;
        long elapsed = level.getGameTime() - started.get();
        if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND || elapsed < 0 || elapsed >= STROKE_TICKS) {
            setFrame(stack, 0);
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(CUT_STARTED));
            return;
        }
        // Longer dwell during acceleration and braking, rapid alternating chain frames during the cut.
        int frame = elapsed < 3 ? 1 : elapsed < 10 ? 2 + ((int) elapsed & 1) : elapsed < 12 ? 2 : 1;
        setFrame(stack, frame);
    }

    private static void setFrame(ItemStack stack, int frame) {
        var current = stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY);
        if (current.getFloat(0) != null && current.getFloat(0) == frame) return;
        var floats = new ArrayList<>(current.floats());
        if (floats.isEmpty()) floats.add((float) frame);
        else floats.set(0, (float) frame);
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.copyOf(floats), current.flags(), current.strings(), current.colors()));
    }

    private static List<BlockPos> findTree(ServerLevel level, BlockPos origin, Block species, int logLimit) {
        var logs = new ArrayList<BlockPos>();
        var pending = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        boolean canopy = false;
        if (!level.hasChunkAt(origin.below()) || !level.getBlockState(origin.below()).is(BlockTags.DIRT)) return List.of();
        if (!verticalTrunk(level, origin, species)) return List.of();
        pending.add(origin);
        visited.add(origin);
        while (!pending.isEmpty()) {
            BlockPos pos = pending.removeFirst();
            logs.add(pos);
            if (logs.size() > logLimit) return List.of();
            for (Direction side : Direction.values()) {
                BlockPos neighbor = pos.relative(side);
                if (!level.hasChunkAt(neighbor)) return List.of();
                var state = level.getBlockState(neighbor);
                if (state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_FENCES)
                        || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS)) return List.of();
                if (neighbor.getY() >= origin.getY() + 2 && naturalLeaf(level, neighbor)) canopy = true;
                if (!state.is(species) || visited.contains(neighbor)) continue;
                // Sideways logs at the base often belong to fences, floors and other constructions.
                if (side.getAxis().isHorizontal() && neighbor.getY() < origin.getY() + 2
                        && (!verticalTrunk(level, neighbor, species)
                        || neighbor.getY() == origin.getY() && !level.getBlockState(neighbor.below()).is(BlockTags.DIRT))) {
                    return List.of();
                }
                if (!queue(origin, pending, visited, neighbor, logLimit)) return List.of();
            }
            if (pos.getY() >= origin.getY() + 1) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        BlockPos branch = pos.offset(dx, 1, dz);
                        if (!level.hasChunkAt(branch)) return List.of();
                        if (visited.contains(branch) || !level.getBlockState(branch).is(species)
                                || !touchesNaturalLeaf(level, branch)) continue;
                        if (!queue(origin, pending, visited, branch, logLimit)) return List.of();
                    }
                }
            }
        }
        return canopy ? logs : List.of();
    }

    private static boolean queue(BlockPos origin, ArrayDeque<BlockPos> pending, HashSet<BlockPos> visited,
                                 BlockPos neighbor, int logLimit) {
        if (Math.abs(neighbor.getX() - origin.getX()) > MAX_HORIZONTAL_DISTANCE
                || Math.abs(neighbor.getZ() - origin.getZ()) > MAX_HORIZONTAL_DISTANCE
                || neighbor.getY() < origin.getY() || neighbor.getY() - origin.getY() > logLimit
                || visited.size() >= logLimit) return false;
        visited.add(neighbor);
        pending.addLast(neighbor);
        return true;
    }

    private static boolean verticalTrunk(ServerLevel level, BlockPos pos, Block species) {
        var state = level.getBlockState(pos);
        return state.is(species) && state.hasProperty(RotatedPillarBlock.AXIS)
                && state.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.Y;
    }

    private static boolean touchesNaturalLeaf(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (naturalLeaf(level, pos.relative(direction))) return true;
        }
        return false;
    }

    private static boolean naturalLeaf(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        return state.getBlock() instanceof LeavesBlock && !state.getValue(LeavesBlock.PERSISTENT);
    }
}
