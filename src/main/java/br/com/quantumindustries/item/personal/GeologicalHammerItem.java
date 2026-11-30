package br.com.quantumindustries.item.personal;

import java.util.Locale;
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
    private static final String MESSAGE = "item.quantumindustries.personal.geology.";

    private enum Family {
        FERROUS, NON_FERROUS, CRYSTALLINE, CARBONACEOUS, CHEMICAL, OTHER;

        final String key = name().toLowerCase(Locale.ROOT);
        final TagKey<Block> tag = TagKey.create(Registries.BLOCK,
                Identifier.fromNamespaceAndPath("quantumindustries", "geology/" + key));
    }

    private static final Family[] FAMILIES = Family.values();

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
            inspector.sendOverlayMessage(surveyMessage(server, center, sample.getBlock().getName()));
            level.playSound(null, center, SoundEvents.STONE_HIT, SoundSource.BLOCKS, .7f, 1.15f);
            player.getCooldowns().addCooldown(context.getItemInHand(), COOLDOWN);
            context.getItemInHand().hurtAndBreak(1, inspector, context.getHand());
        }
        return InteractionResult.SUCCESS;
    }

    public static Component surveyMessage(ServerLevel level, BlockPos center, Component sample) {
        int[] scores = indications(level, center);
        var signals = Component.empty();
        for (var family : FAMILIES) {
            int value = scores[family.ordinal()];
            if (value == 0) continue;
            if (!signals.getSiblings().isEmpty()) signals.append(" · ");
            String strength = value >= 30 ? "strong" : value >= 12 ? "moderate" : "weak";
            signals.append(Component.translatable(MESSAGE + "signal",
                    Component.translatable(MESSAGE + "family." + family.key),
                    Component.translatable(MESSAGE + "strength." + strength)));
        }
        if (signals.getSiblings().isEmpty()) return Component.translatable(MESSAGE + "none", sample);
        return Component.translatable(MESSAGE + "report", sample, signals);
    }

    private static int[] indications(ServerLevel level, BlockPos center) {
        int[] scores = new int[FAMILIES.length];
        var pos = new BlockPos.MutableBlockPos();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                if (!level.hasChunkAt(pos.setWithOffset(center, x, 0, z))) continue;
                for (int y = -RADIUS; y <= RADIUS; y++) {
                    int distance = x * x + y * y + z * z;
                    if (distance > RADIUS * RADIUS) continue;
                    pos.setWithOffset(center, x, y, z);
                    var state = level.getBlockState(pos);
                    if (!state.is(ORES)) continue;
                    Family family = Family.OTHER;
                    for (var candidate : FAMILIES) {
                        if (state.is(candidate.tag)) {
                            family = candidate;
                            break;
                        }
                    }
                    scores[family.ordinal()] += distance <= 9 ? 3 : distance <= 20 ? 2 : 1;
                }
            }
        }
        return scores;
    }
}
