package br.com.quantumindustries.production;

import com.mojang.authlib.GameProfile;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A dedicated operator keeps the installed tool separate from players and other machines. */
@EventBusSubscriber(modid = "quantumindustries")
public final class MiningOperator extends FakePlayer {
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("quantumindustries", "winch_mineable"));
    private BlockPos cutting;
    private BlockDropsEvent captured;
    private List<ItemStack> drops = List.of();

    MiningOperator(ServerLevel level, GameProfile owner) { super(level, owner); }

    static boolean bit(ItemStack stack) {
        return stack.is(Items.IRON_PICKAXE) || stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE);
    }

    static boolean allowed(ServerLevel world, BlockPos pos, BlockState state) {
        return world.hasChunkAt(pos) && !world.isOutsideBuildHeight(pos)
                && world.getWorldBorder().isWithinBounds(pos) && state.is(GROUND)
                && state.getFluidState().isEmpty() && !state.hasBlockEntity() && world.getBlockEntity(pos) == null
                && state.getDestroySpeed(world, pos) >= 0 && world.getGameRules().get(GameRules.BLOCK_DROPS);
    }

    // ServerPlayerGameMode runs the normal BreakBlockEvent, canHarvestBlock, durability and loot pipeline.
    boolean cut(ServerLevel world, BlockPos pos, BlockState state, List<ItemStack> cargo) {
        if (cutting != null || !bit(getMainHandItem()) || !allowed(world, pos, state)
                || isCreative() || isSpectator()) return false;
        setPos(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
        if (!world.mayInteract(this, pos) || !state.canHarvestBlock(world, pos, this)
                || world.getBlockState(pos) != state) return false;
        cutting = pos;
        try {
            boolean broken = gameMode.destroyBlock(pos);
            if (captured != null && !captured.isCanceled()) cargo.addAll(drops);
            return broken && world.getBlockState(pos) != state;
        } finally {
            cutting = null;
            captured = null;
            drops = List.of();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void collect(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof MiningOperator operator) || event.isCanceled()
                || event.getLevel() != operator.level() || !event.getPos().equals(operator.cutting)
                || operator.captured != null) return;
        operator.captured = event;
        operator.drops = event.getDrops().stream().filter(entity -> !entity.isRemoved())
                .map(entity -> entity.getItem()).filter(stack -> !stack.isEmpty()).toList();
        event.getDrops().clear();
        event.setDroppedExperience(0);
    }
}
