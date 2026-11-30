package br.com.quantumindustries.item.personal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class AreaMiningItem extends Item {
    private static final String AREA = "qi_mining_area";
    private static final String MODE = "item.quantumindustries.personal.mode.";
    private static final ThreadLocal<Boolean> SECONDARY_BREAK = new ThreadLocal<>();
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    private final TagKey<Block> effectiveBlocks;
    private final boolean excavator;

    public AreaMiningItem(Properties properties, boolean excavator) {
        super(excavator ? properties.shovel(ToolMaterial.IRON, 1.5f, -3f)
                : properties.pickaxe(ToolMaterial.IRON, 2f, -3.2f));
        this.excavator = excavator;
        effectiveBlocks = excavator ? BlockTags.MINEABLE_WITH_SHOVEL : BlockTags.MINEABLE_WITH_PICKAXE;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            boolean area = !MiningSettings.enabled(stack, AREA);
            MiningSettings.setEnabled(stack, AREA, area);
            serverPlayer.sendOverlayMessage(Component.translatable(MODE + (area ? "area" : "individual")));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable(MODE + (MiningSettings.enabled(stack, AREA) ? "area" : "individual")));
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos center, LivingEntity miner) {
        boolean result = super.mineBlock(stack, level, state, center, miner);
        if (!(level instanceof ServerLevel server) || !(miner instanceof ServerPlayer player)
                || stack.isEmpty() || player.getMainHandItem() != stack || SECONDARY_BREAK.get() != null
                || !areaEnabled(stack) || !eligible(server, stack, state, center)) return result;
        // The primary block still exists when vanilla calls mineBlock, so the server can verify its face.
        var eye = player.getEyePosition();
        var end = eye.add(player.getViewVector(1).scale(Math.min(8.0, player.blockInteractionRange())));
        var first = BlockPos.containing(eye);
        var last = BlockPos.containing(end);
        // At most eight blocks of reach means the ray's X/Z rectangle covers at most four chunks.
        if (!server.hasChunkAt(first) || !server.hasChunkAt(last)
                || !server.hasChunkAt(new BlockPos(first.getX(), center.getY(), last.getZ()))
                || !server.hasChunkAt(new BlockPos(last.getX(), center.getY(), first.getZ()))) return result;
        BlockHitResult hit = server.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(center)) return result;
        float primaryHardness = state.getDestroySpeed(level, center);
        boolean expanded = false;
        SECONDARY_BREAK.set(true);
        try {
            for (BlockPos pos : adjacentPlane(center, hit.getDirection().getAxis())) {
                if (stack.isEmpty() || player.getMainHandItem() != stack) break;
                if (eligibleSecondary(server, player, stack, pos, primaryHardness)) {
                    // Uses the normal player path and fires NeoForge protection events per block.
                    expanded |= player.gameMode.destroyBlock(pos);
                }
            }
        } finally {
            SECONDARY_BREAK.remove();
        }
        if (expanded) server.playSound(null, center, excavator ? SoundEvents.GRAVEL_BREAK : SoundEvents.ANVIL_LAND,
                SoundSource.BLOCKS, 0.32f, excavator ? 0.88f : 1.45f);
        return result;
    }

    private boolean eligible(Level level, ItemStack stack, BlockState state, BlockPos pos) {
        return state.is(effectiveBlocks) && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) > 0
                && (state.is(ORES) || !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("quantumindustries"))
                && stack.isCorrectToolForDrops(state);
    }

    public static boolean areaEnabled(ItemStack stack) {
        return MiningSettings.enabled(stack, AREA);
    }

    private boolean eligibleSecondary(Level level, Player player, ItemStack stack, BlockPos pos, float hardness) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || (level instanceof ServerLevel server && !player.mayInteract(server, pos)) || !player.isWithinBlockInteractionRange(pos, 1)) return false;
        var state = level.getBlockState(pos);
        return eligible(level, stack, state, pos) && state.getDestroySpeed(level, pos) <= hardness * 1.5f;
    }

    /** The server still checks protection events when each block is actually broken. */
    public List<BlockPos> preview(Level level, Player player, ItemStack stack, BlockHitResult hit) {
        BlockPos center = hit.getBlockPos();
        if (!level.hasChunkAt(center)) return List.of();
        var state = level.getBlockState(center);
        if (player.isSpectator() || (level instanceof ServerLevel server && !player.mayInteract(server, center)) || !eligible(level, stack, state, center)) return List.of();
        if (!areaEnabled(stack)) return List.of(center);
        int remaining = player.isCreative() ? 9 : stack.getMaxDamage() - stack.getDamageValue();
        var blocks = new ArrayList<BlockPos>(Math.min(9, Math.max(1, remaining)));
        blocks.add(center);
        float hardness = state.getDestroySpeed(level, center);
        for (BlockPos pos : adjacentPlane(center, hit.getDirection().getAxis())) {
            if (blocks.size() >= remaining) break;
            if (eligibleSecondary(level, player, stack, pos, hardness)) blocks.add(pos);
        }
        return blocks;
    }

    public static List<BlockPos> adjacentPlane(BlockPos center, Direction.Axis normal) {
        List<BlockPos> positions = new ArrayList<>(8);
        for (int v = -1; v <= 1; v++) {
            for (int u = -1; u <= 1; u++) {
                if (u == 0 && v == 0) continue;
                positions.add(switch (normal) {
                    case X -> center.offset(0, v, u);
                    case Y -> center.offset(u, 0, v);
                    case Z -> center.offset(u, v, 0);
                });
            }
        }
        return positions;
    }
}
