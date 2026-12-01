package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.ResearchTableBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import br.com.quantumindustries.engineering.EngineeringMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

public class ResearchTableBlock extends BaseEntityBlock {
    public static final Property<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public ResearchTableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(ResearchTableBlock::new);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ResearchTableBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return openEngineering(state, level, pos, player);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Research is handled by the world-level research profile, not a ticking block entity.
        return null;
    }

    @Override
    public InteractionResult useItemOn(ItemStack itemStack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (itemStack.is(br.com.quantumindustries.ModItems.ENGINEERING_BLUEPRINT.get())) {
            if (player instanceof net.minecraft.server.level.ServerPlayer operator && !operator.isSpectator()
                    && operator.mayInteract(operator.level(), pos)) {
                br.com.quantumindustries.engineering.EngineeringBlueprintItem.importCopy(operator, itemStack);
            }
            return InteractionResult.SUCCESS;
        }
        if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                && state.is(ModBlocks.RESEARCH_TABLE.get())) {
            var profile = br.com.quantumindustries.assay.InstrumentalAnalysis.profile(itemStack);
            if (profile != null) {
                if (level instanceof net.minecraft.server.level.ServerLevel server
                        && player instanceof net.minecraft.server.level.ServerPlayer op
                        && player.mayBuild() && server.mayInteract(player, pos)) {
                    br.com.quantumindustries.assay.InstrumentalAnalysis.analyze(op, itemStack, profile);
                }
                return InteractionResult.SUCCESS;
            }
        }
        if (hand == InteractionHand.MAIN_HAND && itemStack.is(net.minecraft.world.item.Items.FEATHER)
                && br.com.quantumindustries.assay.AssayCatalog.material(player.getOffhandItem()) != null) {
            if (level instanceof net.minecraft.server.level.ServerLevel server) {
                var material = br.com.quantumindustries.assay.AssayCatalog.material(player.getOffhandItem());
                var profile = br.com.quantumindustries.assay.AssayProfile.of(player);
                if (profile.mask(material) != br.com.quantumindustries.assay.AssayCatalog.COMPLETE_MASK) {
                    ((net.minecraft.server.level.ServerPlayer) player).sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                            "message.quantumindustries.field_notes.incomplete"));
                    return InteractionResult.SUCCESS;
                }
                int paperSlot = -1;
                for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                    if (player.getInventory().getItem(slot).is(net.minecraft.world.item.Items.PAPER)) {
                        paperSlot = slot;
                        break;
                    }
                }
                if (paperSlot < 0 && !player.getAbilities().instabuild) {
                    ((net.minecraft.server.level.ServerPlayer) player).sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                            "message.quantumindustries.field_notes.paper"));
                    return InteractionResult.SUCCESS;
                }
                if (!player.getAbilities().instabuild) {
                    itemStack.shrink(1);
                    player.getInventory().getItem(paperSlot).shrink(1);
                }
                player.getInventory().placeItemBackInInventory(
                        br.com.quantumindustries.assay.EmpiricalFieldNotesItem.create(material));
                ((net.minecraft.server.level.ServerPlayer) player).sendOverlayMessage(net.minecraft.network.chat.Component.translatable(
                        "message.quantumindustries.field_notes.written"));
            }
            return InteractionResult.SUCCESS;
        }
        return openEngineering(state, level, pos, player);
    }

    private static InteractionResult openEngineering(BlockState state, Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof ResearchTableBlockEntity)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            EngineeringMenu.open(server, pos, state.is(ModBlocks.RESEARCH_TABLE_TIER_1.get()));
        }
        return InteractionResult.SUCCESS;
    }
}