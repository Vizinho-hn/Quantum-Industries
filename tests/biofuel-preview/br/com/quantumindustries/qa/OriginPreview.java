package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.origin.OriginBeacon;
import br.com.quantumindustries.origin.SkyArray;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class OriginPreview extends FactoryScene<OriginPreview.View> {
    enum View {
        TERRACE, BEACON, LENS, SET, DUSK, ALIGN, LIFT, BEAM, DESCENT, FLASH, ORBIT, FIELD, STAR
    }
    private static final OriginPreview RUN = "origin".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new OriginPreview() : null;
    private static final BlockPos CENTER = ORIGIN.above(19);
    private OriginBeacon core;
    private volatile boolean shot;
    private int accepted;
    private OriginPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View view) { return shot ? 9 : 2000; }
    @Override protected boolean clip(View view) { return view.ordinal() >= View.ALIGN.ordinal() && view.ordinal() <= View.ORBIT.ordinal(); }
    @Override protected String result() { return "Origin star created from a compass at night. 12,000 FE, both effects and one star."; }

    private static void command(ServerLevel level, String command) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
    private static void terrace(ServerLevel level) {
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) {
            int a = Math.abs(x), b = Math.abs(z), d = Math.max(a, b);
            if (a + b > 14) continue;
            Block stone = d == 10 || a + b == 14 ? Blocks.POLISHED_ANDESITE
                    : d == 8 || a + b == 12 ? Blocks.POLISHED_BLACKSTONE_BRICKS
                    : d > 6 ? Blocks.STONE_BRICKS : Blocks.POLISHED_DEEPSLATE;
            if (a == b && d <= 5 || d == 4 && a + b <= 6) stone = Blocks.WAXED_CUT_COPPER;
            if (a + b == 3 && d <= 2 || d == 5 && a + b < 8) stone = Blocks.WAXED_OXIDIZED_CUT_COPPER;
            if (a + b == 0 || a == b && d == 2) stone = Blocks.CHISELED_DEEPSLATE;
            if (a == b && d == 3 || a + b == 4 && d == 4) stone = Blocks.OCHRE_FROGLIGHT;
            place(level, CENTER.offset(x, -1, z), stone);
            if (d == 10 || a + b == 14) {
                boolean pier = (a + b) % 3 == 0 || a == b;
                place(level, CENTER.offset(x, 0, z), pier ? Blocks.STONE_BRICKS : Blocks.STONE_BRICK_WALL);
                if (pier) place(level, CENTER.offset(x, 1, z), Blocks.LANTERN);
            }
        }
    }
    private void load(ServerLevel level, ServerPlayer user, BlockPos pos, ItemStack sample) {
        user.setGameMode(GameType.SURVIVAL);
        user.connection.teleport(CENTER.getX() + .5, CENTER.getY(), CENTER.getZ() + 2.5, 180, 17);
        level.getBlockState(pos).useItemOn(sample, level, user, InteractionHand.MAIN_HAND,
                new BlockHitResult(pos.getCenter(), Direction.UP, pos, false));
        check(sample.isEmpty(), "insertion " + sample);
        user.setGameMode(GameType.SPECTATOR);
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (view) {
            case TERRACE -> {
                br.com.quantumindustries.engineering.TechnologyCatalog.validate();
                terrace(level);
                place(level, CENTER, ModBlocks.ORIGIN_BEACON.get());
                for (int i = 0; i < 4; i++) place(level, SkyArray.corner(CENTER, i), ModBlocks.RESONANCE_PYLON.get());
                core = (OriginBeacon) level.getBlockEntity(CENTER);
                camera(player, CENTER, 4.74, 162, 39, .25);
            }
            case BEACON -> camera(player, CENTER, 1.62, 146, 26, .55);
            case LENS -> {
                for (int i = 0; i < 4; i++) load(level, player, SkyArray.corner(CENTER, i),
                        SkyArray.Tone.ALL.get((i + 2) % 4).icon());
                camera(player, SkyArray.corner(CENTER, 3), 1.87, 151, 22, .73);
            }
            case SET -> {
                check(SkyArray.inspect(level, CENTER).intact(), "incomplete");
                load(level, player, CENTER, new ItemStack(ModItems.STELLAR_COMPASS.get()));
                camera(player, CENTER, 2.04, 202, 29, .85);
            }
            case DUSK -> {
                check(core.waiting() && core.phase() == OriginBeacon.Phase.DAY && core.elapsed() == 0, "day");
                command(level, "time set 12500");
                camera(player, CENTER, 5.25, 163, 22, .7);
            }
            case ALIGN -> {
                command(level, "time set midnight");
                camera(player, CENTER, 5.58, 199, 35, .72);
            }
            case LIFT -> camera(player, CENTER, 4.65, 164, 19, 1.46);
            case BEAM -> camera(player, CENTER, 6.10, 164, -14, 3.31);
            case DESCENT -> camera(player, CENTER, 7.75, 167, -9, 4.75);
            case FLASH -> camera(player, CENTER, 5.10, 173, 13, 1.83);
            case ORBIT -> camera(player, CENTER, 2.32, 194, 19, 1.09);
            case FIELD -> {
                check(core.litStar() && core.signal() == 15, "no prize");
                player.setGameMode(GameType.SURVIVAL);
                player.connection.teleport(CENTER.getX() + .5, CENTER.getY(), CENTER.getZ() + 3.5, 180, 16);
            }
            case STAR -> {
                check(player.hasEffect(MobEffects.HASTE) && player.hasEffect(MobEffects.NIGHT_VISION), "missing field");
                player.setShiftKeyDown(true);
                click(player, CENTER);
                player.setShiftKeyDown(false);
                check(player.getInventory().countItem(ModItems.ORIGIN_STAR.get()) == 1 && !core.litStar(), "withdrawal");
                player.setGameMode(GameType.SPECTATOR);
                camera(player, CENTER, 3.75, 160, 47, .4);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        accepted += core.receiveEnergy(128);
        if (core.waiting()) check(accepted - core.energy() == 40 * core.elapsed(), "incorrect charge");
        shot = switch (view) {
            case TERRACE -> age >= 45;
            case ALIGN -> core.elapsed() >= 70;
            case LIFT -> core.elapsed() >= 129;
            case BEAM -> core.elapsed() >= 192;
            case DESCENT -> core.elapsed() >= 265;
            case FLASH -> core.elapsed() >= 288;
            case ORBIT -> core.litStar() && age >= 64;
            case FIELD -> player.hasEffect(MobEffects.HASTE) && age > 24;
            default -> age >= 29;
        };
        check(age < 220, "stalled " + core.elapsed() + " " + core.phase());
    }
}
