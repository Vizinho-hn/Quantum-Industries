package br.com.quantumindustries.personal;

import br.com.quantumindustries.item.personal.AreaMiningItem;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "quantumindustries")
public final class PersonalMiningVerification {
    private static final BlockPos CENTER = new BlockPos(8, 128, 8);
    private static ServerLevel level;
    private static FakePlayer player;
    private static BlockPos protectedPos;
    private static int checks, ticks;

    @SubscribeEvent
    public static void start(ServerStartedEvent event) {
        if (!Boolean.getBoolean("quantumindustries.verifyPersonalMining")) return;
        level = event.getServer().overworld();
        level.setChunkForced(0, 0, true);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) throws Exception {
        if (level == null || ++ticks != 40) return;
        try {
            player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PersonalMiningQA"));
            player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            br.com.quantumindustries.item.personal.StorageVerification.verify(level);
            verifyPlane();
            verifyArea();
            verifyEnchantments();
            verifyImpact();
            verifyGeology();
            Files.writeString(Path.of("../result.txt"), "PASS: " + checks + " mining checks plus portable storage\n");
        } catch (Throwable error) {
            Files.writeString(Path.of("../result.txt"), "FAIL: " + error + "\n");
            error.printStackTrace();
        } finally {
            event.getServer().halt(false);
        }
    }

    @SubscribeEvent
    public static void protect(BreakBlockEvent event) {
        if (event.getPlayer() == player && event.getPos().equals(protectedPos)) event.setCanceled(true);
    }

    private static void verifyPlane() {
        for (Direction.Axis axis : Direction.Axis.values()) {
            var neighbors = AreaMiningItem.adjacentPlane(CENTER, axis);
            check(neighbors.size() == 8 && new HashSet<>(neighbors).size() == 8, "unique neighbors: " + axis);
            check(neighbors.stream().allMatch(p -> !p.equals(CENTER)
                    && axis.choose(p.getX(), p.getY(), p.getZ()) == axis.choose(CENTER.getX(), CENTER.getY(), CENTER.getZ())),
                    "plane coordinate: " + axis);
        }
    }

    private static void verifyArea() {
        for (int x = -2; x <= 2; x++) for (int y = -2; y <= 2; y++) for (int z = -4; z <= 1; z++) {
            set(CENTER.offset(x, y, z), Blocks.AIR);
        }
        player.snapTo(8.5, 127, 5.5, 0, 0);
        var hammer = equip("mining_hammer");
        for (var pos : AreaMiningItem.adjacentPlane(CENTER, Direction.Axis.Z)) set(pos, Blocks.STONE);
        set(CENTER, Blocks.STONE);
        protectedPos = CENTER.above();
        set(CENTER.below(), Blocks.DIAMOND_ORE);
        set(CENTER.east(), Blocks.BEDROCK);
        set(CENTER.west(), Blocks.CHEST);
        set(CENTER.south(), Blocks.STONE);
        hammer.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(player.gameMode.destroyBlock(CENTER), "center break succeeds");
        check(level.getBlockState(CENTER).isAir(), "center mined");
        check(level.getBlockState(CENTER.east().above()).isAir(), "same-plane diagonal mined");
        check(level.getBlockState(protectedPos).is(Blocks.STONE), "protection event stops secondary mining");
        check(level.getBlockState(CENTER.east()).is(Blocks.BEDROCK), "bedrock preserved");
        check(level.getBlockState(CENTER.west()).is(Blocks.CHEST), "block entity preserved");
        check(level.getBlockState(CENTER.south()).is(Blocks.STONE), "block behind the plane is preserved");
        // Iron can harvest diamond ore, but the harder ore must not piggyback onto a stone break.
        check(level.getBlockState(CENTER.below()).is(Blocks.DIAMOND_ORE), "harder ore preserved");
        check(hammer.getDamageValue() == 5, "durability counts the center and four successfully mined diagonals");
        protectedPos = null;

        var excavator = equip("mechanical_excavator");
        set(CENTER, Blocks.DIRT);
        set(CENTER.above(), Blocks.DIRT);
        set(CENTER.east(), Blocks.STONE);
        excavator.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(player.gameMode.destroyBlock(CENTER), "excavator breaks center dirt");
        check(level.getBlockState(CENTER.above()).isAir() && level.getBlockState(CENTER.east()).is(Blocks.STONE),
                "excavator only affects shovel blocks");
        check(excavator.getDamageValue() == 2, "excavator consumes one durability per broken block");
    }

    private static void verifyEnchantments() {
        var hammer = equip("mining_hammer");
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        var silk = enchantments.getOrThrow(Enchantments.SILK_TOUCH);
        var fortune = enchantments.getOrThrow(Enchantments.FORTUNE);
        check(silk.value().isSupportedItem(hammer) && fortune.value().isSupportedItem(hammer),
                "vanilla permits Silk Touch and Fortune on the hammer");
        var excavator = equip("mechanical_excavator");
        check(fortune.value().isSupportedItem(excavator), "vanilla permits Fortune on the excavator");
        player.setItemInHand(InteractionHand.MAIN_HAND, hammer);
        hammer.enchant(silk, 1);
        set(CENTER, Blocks.COAL_ORE);
        set(CENTER.east(), Blocks.COAL_ORE);
        hammer.getItem().use(level, player, InteractionHand.MAIN_HAND);
        check(player.gameMode.destroyBlock(CENTER), "silk touch area break");
        check(level.getBlockState(CENTER.east()).isAir(), "silk touch mines the secondary block");
        var coalOre = level.getEntitiesOfClass(ItemEntity.class, new AABB(CENTER).inflate(3.0),
                drop -> drop.getItem().is(Blocks.COAL_ORE.asItem()));
        int drops = coalOre.stream().mapToInt(drop -> drop.getItem().getCount()).sum();
        check(drops == 2, "both primary and secondary ore use Silk Touch loot rules, got " + drops);
    }

    private static void verifyImpact() {
        var impact = equip("impact_pickaxe");
        var stone = Blocks.STONE.defaultBlockState();
        float basic = impact.getDestroySpeed(stone);
        impact.getItem().use(level, player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(true);
        impact.getItem().use(level, player, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        check(impact.getDestroySpeed(stone) > basic, "wound spring increases applicable mining speed");
        check(impact.getDestroySpeed(Blocks.DIRT.defaultBlockState()) == 1, "spring does not increase digging speed");
        for (int i = 0; i < 3; i++) {
            set(CENTER, Blocks.STONE);
            check(player.gameMode.destroyBlock(CENTER), "spring-assisted break " + i);
        }
        check(impact.getDestroySpeed(stone) == basic, "three uses exhaust one winding");
        check(Boolean.TRUE.equals(impact.getOrDefault(DataComponents.CUSTOM_MODEL_DATA, CustomModelData.EMPTY).getBoolean(0)),
                "successful assisted strike selects the stroke frame");
        check(impact.getDamageValue() == 3, "assisted mining still consumes normal durability");
    }

    private static void verifyGeology() {
        var geology = equip("geological_hammer");
        set(CENTER, Blocks.STONE);
        set(CENTER.above(), Blocks.IRON_ORE);
        var hit = new BlockHitResult(Vec3.atCenterOf(CENTER), Direction.NORTH, CENTER, false);
        var action = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        geology.getItem().useOn(action);
        check(geology.getDamageValue() == 1 && player.getCooldowns().isOnCooldown(geology),
                "valid survey spends durability and starts cooldown");
        geology.getItem().useOn(action);
        check(geology.getDamageValue() == 1, "cooldown blocks repeated surveys");
        check(level.getBlockState(CENTER.above()).is(Blocks.IRON_ORE), "survey leaves the deposit in place");
    }

    private static void set(BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    private static ItemStack equip(String id) {
        var item = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("quantumindustries", id));
        check(item != null && item != net.minecraft.world.item.Items.AIR, "item registered: " + id);
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private static void check(boolean condition, String label) {
        checks++;
        if (!condition) throw new AssertionError(label);
    }
}
