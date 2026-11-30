package br.com.quantumindustries.item.personal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class GeologicalHammerItem extends Item {
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));
    public static final int RADIUS = 6;
    private static final int COOLDOWN = 60;

    public GeologicalHammerItem(Properties properties) {
        super(properties.durability(96));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var level = context.getLevel();
        BlockPos center = context.getClickedPos();
        var player = context.getPlayer();
        if (player == null || !level.isLoaded(center)) return InteractionResult.PASS;
        var sample = level.getBlockState(center);
        if (!sample.is(BlockTags.STONE_ORE_REPLACEABLES) && !sample.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES)
                && !sample.is(Blocks.NETHERRACK) && !sample.is(ORES)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer inspector) {
            if (!player.mayInteract(server, center)
                    || player.getCooldowns().isOnCooldown(context.getItemInHand())) return InteractionResult.PASS;
            int score = indications(server, center);
            String strength = score >= 30 ? "strong" : score >= 12 ? "moderate" : score > 0 ? "weak" : "none";
            inspector.sendOverlayMessage(Component.translatable("item.quantumindustries.personal.geology." + strength,
                    sample.getBlock().getName()));
            level.playSound(null, center, SoundEvents.STONE_HIT, SoundSource.BLOCKS, .7f, 1.15f);
            player.getCooldowns().addCooldown(context.getItemInHand(), COOLDOWN);
            context.getItemInHand().hurtAndBreak(1, inspector, context.getHand());
        }
        return InteractionResult.SUCCESS;
    }

    private static int indications(ServerLevel level, BlockPos center) {
        int score = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (!level.hasChunkAt(pos.setWithOffset(center, x, 0, z))) continue;
                for (int y = -RADIUS; y <= RADIUS; y++) {
                    int distance = x * x + y * y + z * z;
                    if (distance > RADIUS * RADIUS) continue;
                    pos.setWithOffset(center, x, y, z);
                    if (level.getBlockState(pos).is(ORES)) score += distance <= 9 ? 3 : 1;
                }
            }
        }
        return score;
    }
}

