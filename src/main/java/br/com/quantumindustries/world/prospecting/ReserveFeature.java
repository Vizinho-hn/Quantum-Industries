package br.com.quantumindustries.world.prospecting;

import br.com.quantumindustries.QuantumIndustries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ReserveFeature extends Feature<ReserveFeature.Config> {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, QuantumIndustries.MODID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, QuantumIndustries.MODID);
    static {
        FEATURES.register("mineral_reserve", () -> new ReserveFeature(Config.CODEC));
    }
    public static final java.util.function.Supplier<AttachmentType<ReserveIndex>> INDEX =
            ATTACHMENTS.register("mineral_reserves", () -> AttachmentType.builder(ReserveIndex::empty)
                    .serialize(ReserveIndex.CODEC).build());

    public record Config(String mineral, int minSize, int maxSize, BlockState stone, BlockState deep)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("mineral").forGetter(Config::mineral),
                Codec.intRange(1, 256).fieldOf("min_size").forGetter(Config::minSize),
                Codec.intRange(1, 256).fieldOf("max_size").forGetter(Config::maxSize),
                BlockState.CODEC.fieldOf("stone_ore").forGetter(Config::stone),
                BlockState.CODEC.fieldOf("deep_ore").forGetter(Config::deep)
        ).apply(i, Config::new));
    }

    public ReserveFeature(Codec<Config> codec) { super(codec); }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        var level = context.level();
        var config = context.config();
        var random = context.random();
        var origin = context.origin();
        var chunk = level.getChunk(origin);
        var center = new BlockPos(chunk.getPos().getMiddleBlockX(), origin.getY(), chunk.getPos().getMiddleBlockZ());
        int target = random.nextIntBetweenInclusive(config.minSize(), Math.max(config.minSize(), config.maxSize()));
        List<BlockPos> frontier = new ArrayList<>();
        List<BlockPos> placed = new ArrayList<>();
        var visited = new HashSet<BlockPos>();
        frontier.add(center);
        visited.add(center);
        while (!frontier.isEmpty() && placed.size() < target && visited.size() <= target * 8) {
            int pick = random.nextInt(frontier.size());
            var pos = frontier.get(pick);
            var last = frontier.removeLast();
            if (pick < frontier.size()) frontier.set(pick, last);
            var host = level.getBlockState(pos);
            var ore = host.is(BlockTags.STONE_ORE_REPLACEABLES) ? config.stone()
                    : host.is(BlockTags.DEEPSLATE_ORE_REPLACEABLES) ? config.deep() : null;
            if (ore == null || !level.setBlock(pos, ore, 2)) continue;
            placed.add(pos);
            for (Direction direction : Direction.values()) {
                var next = pos.relative(direction);
                if (Math.abs(next.getX() - center.getX()) > 6 || Math.abs(next.getZ() - center.getZ()) > 6
                        || Math.abs(next.getY() - center.getY()) > 4 || level.isOutsideBuildHeight(next.getY())) continue;
                if (visited.add(next)) frontier.add(next);
            }
        }
        if (placed.isEmpty()) return false;
        chunk.setData(INDEX.get(), chunk.getData(INDEX.get()).add(config.mineral(), placed));
        return true;
    }
}
