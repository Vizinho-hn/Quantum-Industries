package br.com.quantumindustries.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.item.RetractableGrapplingHookItem;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class PersonalProductionVerification {
    private static final BlockPos FIELD = new BlockPos(6, 112, 6);
    private static final BlockPos TREE = new BlockPos(6, 112, 12);
    private static final BlockPos ANCHOR = new BlockPos(10, 113, 4);
    private static FakePlayer player;
    private static ServerLevel level;
    private static BlockPos protectedPos;
    private static int ticks, checks;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!Boolean.getBoolean("quantumindustries.verifyPersonalProduction")) return;
        level = event.getServer().overworld();
        level.setChunkForced(0, 0, true);
    }

    @SubscribeEvent
    public static void protect(BreakBlockEvent event) {
        if (event.getPlayer() == player && event.getPos().equals(protectedPos)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) throws Exception {
        if (level == null || ++ticks < 40) return;
        try {
            if (ticks == 40) {
                player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PersonalProductionQA"));
                player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
                verifyScythe();
                verifySaw();
                startHook();
            }
            if (ticks == 44) player.fallDistance = 8;
            RetractableGrapplingHookItem.pull(new PlayerTickEvent.Post(player));
            if (ticks == 44) {
                check(player.getDeltaMovement().x > 0, "rope pulls toward anchor");
                check(player.getDeltaMovement().length() <= 0.70, "retraction velocity capped");
                check(player.fallDistance == 8, "retraction does not erase fall distance");
            }
            if (ticks == 45) {
                put(ANCHOR, Blocks.AIR);
                player.setDeltaMovement(Vec3.ZERO);
                RetractableGrapplingHookItem.pull(new PlayerTickEvent.Post(player));
                check(player.getDeltaMovement().lengthSqr() == 0, "destroyed surface releases rope");
                check(player.getMainHandItem().getDamageValue() == 1, "one durability per launch");
                Files.writeString(Path.of("../result.txt"), "PASS: " + checks + " personal production checks\n");
                event.getServer().halt(false);
            }
        } catch (Throwable error) {
            Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
            error.printStackTrace();
            event.getServer().halt(false);
        }
    }

    private static void verifyScythe() {
        var scythe = new ItemStack(ModItems.MECHANICAL_SCYTHE.get());
        player.setPos(6.5, 112, 8.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, scythe);
        player.getInventory().setItem(9, new ItemStack(Items.WHEAT_SEEDS));
        cycle(scythe);
        var wheat = (CropBlock) Blocks.WHEAT;
        for (BlockPos pos : BlockPos.betweenClosed(FIELD.offset(-1, 0, -1), FIELD.offset(1, 0, 1))) {
            put(pos.below(), Blocks.FARMLAND);
            put(pos, Blocks.AIR);
        }
        for (BlockPos pos : java.util.List.of(FIELD, FIELD.east(), FIELD.west())) {
            level.setBlock(pos, wheat.getStateForAge(7), Block.UPDATE_ALL);
        }
        level.setBlock(FIELD.north(), wheat.getStateForAge(2), Block.UPDATE_ALL);
        protectedPos = FIELD.west();
        interact(scythe, FIELD);
        int replanted = 0;
        for (BlockPos pos : java.util.List.of(FIELD, FIELD.east())) {
            var state = level.getBlockState(pos);
            if (state.is(Blocks.WHEAT) && wheat.getAge(state) == 0) replanted++;
        }
        check(replanted == 1 && player.getInventory().getItem(9).isEmpty(), "replant spends exactly one seed");
        check(wheat.getAge(level.getBlockState(FIELD.north())) == 2, "immature crop preserved");
        check(wheat.isMaxAge(level.getBlockState(FIELD.west())), "break protection respected");
        check(scythe.getDamageValue() == 2, "scythe wear counts harvested crops only");
        protectedPos = null;
    }

    private static void verifySaw() {
        var saw = new ItemStack(ModItems.PORTABLE_SAW.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, saw);
        player.setPos(6.5, 112, 10.5);
        cycle(saw);
        put(TREE.below(), Blocks.DIRT);
        for (int y = 0; y < 3; y++) put(TREE.above(y), Blocks.OAK_LOG);
        put(TREE.above(3), Blocks.OAK_LEAVES);
        BlockPos construction = TREE.east(3);
        put(construction, Blocks.OAK_LOG);
        interact(saw, construction);
        check(level.getBlockState(construction).is(Blocks.OAK_LOG), "leafless construction pulsed safely");
        put(TREE.above().west(), Blocks.OAK_PLANKS);
        interact(saw, TREE);
        check(level.getBlockState(TREE).is(Blocks.OAK_LOG), "planks adjoining trunk abort tree operation");
        put(TREE.above().west(), Blocks.AIR);
        // Upward branch touches the trunk only diagonally and has natural foliage.
        BlockPos diagonal = TREE.above(2).east().south();
        put(diagonal, Blocks.OAK_LOG);
        put(diagonal.above(), Blocks.OAK_LEAVES);
        interact(saw, TREE);
        for (int y = 0; y < 3; y++) check(level.getBlockState(TREE.above(y)).isAir(), "connected trunk felled");
        check(level.getBlockState(construction).is(Blocks.OAK_LOG), "separate structure preserved");
        check(level.getBlockState(diagonal).isAir(), "natural diagonal branch felled");
        check(saw.getDamageValue() == 4, "saw wears once per log");
    }

    private static void startHook() {
        for (int x = 2; x < 10; x++) put(new BlockPos(x, 113, 4), Blocks.AIR);
        put(ANCHOR, Blocks.STONE);
        player.setPos(2.5, 112, 4.5);
        player.setOnGround(true);
        player.setYRot(-90);
        player.setXRot(0);
        var hook = new ItemStack(ModItems.RETRACTABLE_GRAPPLING_HOOK.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, hook);
        hook.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(hook.getDamageValue() == 1, "valid anchor accepts launch");
    }

    private static void put(BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static void cycle(ItemStack tool) {
        player.setShiftKeyDown(true);
        tool.getItem().use(level, player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private static void interact(ItemStack tool, BlockPos target) {
        var hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
        tool.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
}
