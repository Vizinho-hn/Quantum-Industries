package br.com.quantumindustries.block;

import br.com.quantumindustries.block.entity.RadioTowerBlockEntity;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.RadioTowerMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class RadioTowerBlock extends BaseEntityBlock {
    public static final int AZIMUTH_STEPS = 16;
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty AZIMUTH =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("azimuth", 0, AZIMUTH_STEPS - 1);

    public RadioTowerBlock(Properties properties){
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH).setValue(AZIMUTH,0));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec(){return simpleCodec(RadioTowerBlock::new);}
    @Override protected RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(BlockStateProperties.HORIZONTAL_FACING, AZIMUTH);}
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,context.getHorizontalDirection()).setValue(AZIMUTH,
                Math.floorMod(Math.round((context.getHorizontalDirection().toYRot()+180)/22.5f), AZIMUTH_STEPS));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new RadioTowerBlockEntity(pos,state);}
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type){
        return level.isClientSide()?null:createTickerHelper(type,ModBlocks.RADIO_TOWER_ENTITY.get(),(l,p,s,b)->b.tick());
    }
    @Override protected boolean isSignalSource(BlockState state){return true;}
    @Override protected int getSignal(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos, Direction side){
        return level.getBlockEntity(pos) instanceof RadioTowerBlockEntity tower ? tower.output() : 0;
    }
    public static boolean allowed(ServerLevel server,Player player,BlockPos pos){
        return player.level()==server&&player.distanceToSqr(pos.getCenter())<=64&&server.mayInteract(player,pos);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level instanceof ServerLevel server&&player instanceof ServerPlayer op){
            if(!allowed(server,op,pos)){
                op.sendOverlayMessage(Component.translatable("message.quantumindustries.network_analyzer.locked"));
                return InteractionResult.SUCCESS;
            }
            op.openMenu(new SimpleMenuProvider((id,inv,p)->new RadioTowerMenu(id,inv,pos),
                    Component.translatable("block.quantumindustries.radio_tower")),pos);
        }
        return InteractionResult.SUCCESS;
    }
}
