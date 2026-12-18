package br.com.quantumindustries.origin;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.orders.RequestPart;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

import static br.com.quantumindustries.origin.ObservatoryBlock.tr;

/** World-aligned corners read clockwise from NW. The samples are unordered. Never loads a chunk. */
public final class SkyArray {
    public enum Tone {
        MILL(() -> RequestPart.BRONZE_GEAR.item(), 0xFFAE54, .84f),
        OPTICS(ModItems.POLISHED_LENS, 0x62F4FD, 1f),
        ASH(ModItems.CINDER_CRYSTAL, 0xFF602F, 1.26f),
        ECHO(ModItems.ECHO_CONDENSATE, 0xC788FF, 1.50f);

        public static final List<Tone> ALL = List.of(values());
        private final Supplier<Item> sample;
        private final int tint;
        private final float pitch;
        Tone(Supplier<Item> item, int tint, float pitch) {
            this.sample = item;
            this.tint = tint;
            this.pitch = pitch;
        }
        public int strength() { return ordinal() + 1; }
        public int tint() { return tint; }
        public float pitch() { return pitch; }
        public ItemStack icon() { return new ItemStack(sample.get()); }
        public static Tone byId(int id) { return id > 0 && id <= ALL.size() ? ALL.get(id - 1) : null; }
        static Tone match(ItemStack stack) {
            if (!stack.isEmpty()) for (var tone : ALL) if (stack.is(tone.sample.get())) return tone;
            return null;
        }
    }

    public enum Fault { OK, WORLD, UNLOADED, MISSING, COVER, EMPTY, DUPLICATE }
    public record Survey(Fault fault, int location, int samples, int stands, int seen) {
        public boolean intact() { return fault == Fault.OK; }
        public Tone needed() {
            for (var tone : Tone.ALL) if ((seen & 1 << tone.ordinal()) == 0) return tone;
            return null;
        }
        public Component reason() {
            var where = location < 0 ? tr("middle") : tr("corner." + location);
            var piece = needed() == null ? Component.empty() : needed().icon().getHoverName();
            return switch (fault) {
                case OK -> tr("ready");
                case WORLD -> tr("world");
                case UNLOADED -> tr("unloaded", where);
                case MISSING -> tr("missing", where);
                case COVER -> tr("cover", where);
                case EMPTY -> tr("empty", where, piece);
                case DUPLICATE -> tr("duplicate", where, piece);
            };
        }
    }
    private SkyArray() {}

    public static BlockPos corner(BlockPos center, int n) {
        return center.offset(n == 0 || n == 3 ? -2 : 2, 0, n < 2 ? -2 : 2);
    }
    public static Tone sample(int packed, int n) { return Tone.byId(packed >> (4 * n) & 15); }
    public static boolean dark(ServerLevel level) {
        long clock = Math.floorMod(level.getOverworldClockTime(), 24000L);
        return clock >= 13000 && clock < 23000;
    }
    public static Survey inspect(ServerLevel level, BlockPos center) {
        int samples = 0, seen = 0, stands = 0;
        Fault fault = level.dimension() == Level.OVERWORLD ? Fault.OK : Fault.WORLD;
        int location = -1;
        if (fault == Fault.OK && !level.hasChunkAt(center)) fault = Fault.UNLOADED;
        if (fault == Fault.OK && (level.getHeight(Heightmap.Types.MOTION_BLOCKING,
                center.getX(), center.getZ()) > center.getY() + 1 || !level.isEmptyBlock(center.above())))
            fault = Fault.COVER;
        for (int n = 0; n < 4; n++) {
            BlockPos pos = corner(center, n);
            Fault issue = Fault.OK;
            if (!level.hasChunkAt(pos)) issue = Fault.UNLOADED;
            else if (!(level.getBlockEntity(pos) instanceof ResonancePylon stand)) issue = Fault.MISSING;
            else {
                stands |= 1 << n;
                var sample = stand.tone();
                if (!level.isEmptyBlock(pos.above())) issue = Fault.COVER;
                if (sample == null) {
                    if (issue == Fault.OK) issue = Fault.EMPTY;
                } else {
                    samples |= sample.strength() << (4 * n);
                    int bit = 1 << sample.ordinal();
                    if ((seen & bit) != 0 && issue == Fault.OK) issue = Fault.DUPLICATE;
                    seen |= bit;
                }
            }
            if (fault == Fault.OK && issue != Fault.OK) {
                fault = issue;
                location = n;
            }
        }
        return new Survey(fault, location, samples, stands, seen);
    }
    /** Local preview for one player. A projected plan never changes the world. */
    public static void mark(ServerLevel level, BlockPos center, ServerPlayer viewer) {
        if (!level.hasChunkAt(center) || viewer.distanceToSqr(center.getCenter()) > 100) return;
        var survey = inspect(level, center);
        boolean built = level.getBlockState(center).is(ModBlocks.ORIGIN_BEACON.get());
        for (int n = 0; n < 4; n++) {
            var pos = corner(center, n);
            if (!level.hasChunkAt(pos)) continue;
            var tone = sample(survey.samples, n);
            var dust = new DustParticleOptions(tone == null ? 0xFFCC70 : tone.tint(), 1.15f);
            double height = (survey.stands & 1 << n) == 0 ? pos.getY() + .18 : pos.getY() + 1.22;
            for (int i = 0; i < 8; i++) {
                double a = i * Math.TAU / 8;
                level.sendParticles(viewer, dust, false, false, pos.getX() + .5 + Math.cos(a) * .43, height,
                        pos.getZ() + .5 + Math.sin(a) * .43, 1, .005, .005, .005, 0);
            }
        }
        viewer.sendOverlayMessage(!built ? tr("project") : survey.reason());
    }
}
