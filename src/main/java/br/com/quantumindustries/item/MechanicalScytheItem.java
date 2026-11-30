package br.com.quantumindustries.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class MechanicalScytheItem extends Item {
    private static final String REPLANT = "qi_scythe_replant";
    private static final TagKey<Block> CROPS = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("quantumindustries", "scythe_crops"));

    public MechanicalScytheItem(Properties properties) {
        super(properties);
    }

    public static boolean canHarvest(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(CROPS) && state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            PersonalToolModes.toggle(serverPlayer, player.getItemInHand(hand), REPLANT, "scythe_harvest", "scythe_replant");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null || context.getHand() != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player.isShiftKeyDown()) return use(context.getLevel(), player, context.getHand());
        var origin = context.getClickedPos();
        if (!context.getLevel().getBlockState(origin).is(CROPS)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        var level = serverPlayer.level();
        var tool = context.getItemInHand();
        if (serverPlayer.isSpectator() || serverPlayer.getCooldowns().isOnCooldown(tool)) return InteractionResult.FAIL;
        boolean replant = PersonalToolModes.enabled(tool, REPLANT);
        serverPlayer.getCooldowns().addCooldown(tool, 6);
        boolean missingSeed = false;
        boolean harvested = false;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, 0, -1), origin.offset(1, 0, 1))) {
            if (tool.isEmpty() || player.getMainHandItem() != tool) break;
            if (!level.hasChunkAt(pos) || !serverPlayer.mayInteract(level, pos)) continue;
            var state = level.getBlockState(pos);
            if (!canHarvest(state)) continue;
            ItemStack seedType = replant ? state.getCloneItemStack(level, pos, false) : ItemStack.EMPTY;
            if (serverPlayer.gameMode.destroyBlock(pos)) {
                if (!player.isCreative()) tool.hurtAndBreak(1, serverPlayer, InteractionHand.MAIN_HAND);
                harvested = true;
                if (!seedType.isEmpty() && !replant(serverPlayer, level, pos, seedType)) missingSeed = true;
            }
        }
        if (harvested) {
            level.playSound(null, origin, SoundEvents.CROP_BREAK, SoundSource.BLOCKS, .65f, .85f);
        }
        if (missingSeed) PersonalToolModes.feedback(serverPlayer, "scythe_missing_seeds");
        return InteractionResult.SUCCESS;
    }

    /** Returns false only when no compatible seed was in the inventory. */
    private static boolean replant(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack seedType) {
        if (!level.getBlockState(pos).isAir()) return true;
        BlockPos soil = pos.below();
        if (!player.mayInteract(level, soil)) return true;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack seed = inventory.getItem(i);
            if (!ItemStack.isSameItemSameComponents(seed, seedType)) continue;
            BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, soil, false);
            // The seed's normal placement path checks survival, permissions, events and consumption.
            seed.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, seed, hit));
            return true;
        }
        return false;
    }
}
