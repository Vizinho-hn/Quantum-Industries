package br.com.quantumindustries.qa;

import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.block.entity.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid="quantumindustries",value=Dist.CLIENT)
public final class QuiCapture {
    private static final BlockPos PRESS = new BlockPos(0,100,0), GEN = PRESS.east(2);
    private static volatile int stage;
    private static int serverTicks, waitingForMenu;
    private static volatile boolean ready;
    private static boolean capturedPress, capturedConnections;
    private static int sequence;
    private static volatile boolean thermalMonitorCaptured;
    private static volatile int thermalStage;
    private static int thermalWait;
    private static final String[] SCENES={"press-no-power","generator-no-coolant","sawmill","furnace","smelter","crusher","network","codex","thermal-generator"};
    private static final Class<?>[] EXPECTED={
        br.com.quantumindustries.client.gui.PressScreen.class,br.com.quantumindustries.client.gui.ThermoelectricScreen.class,
        br.com.quantumindustries.client.gui.ElectricSawmillScreen.class,br.com.quantumindustries.client.gui.ElectricFurnaceScreen.class,
        br.com.quantumindustries.client.gui.ElectricAlloySmelterScreen.class,br.com.quantumindustries.client.gui.MachineProcessingScreen.class,
        br.com.quantumindustries.client.gui.ElectricalNetworkAnalyzerScreen.class,br.com.quantumindustries.client.QuantumGuidebookScreen.class,br.com.quantumindustries.client.gui.ThermalGeneratorScreen.class
    };
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ready || !(event.getEntity() instanceof ServerPlayer p)) return;
        var level = p.level();
        if (++serverTicks == 30) {
            for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
                var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
                if ("quantumindustries".equals(id.getNamespace()) && block instanceof net.minecraft.world.level.block.EntityBlock)
                    System.out.println("PANEL_STAGE " + id.getPath() + " " + br.com.quantumindustries.client.gui.Stage.of(block)
                            + (br.com.quantumindustries.item.QuantumGuidebookItem.chapterFor(block) == null ? " no-chapter" : ""));
            }
            p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            p.connection.teleport(1.5,100,3.5,180,16);
            for(int x=-1;x<4;x++) for(int z=-1;z<5;z++) {
                level.setBlock(new BlockPos(x,99,z),Blocks.STONE.defaultBlockState(),3);
                for(int y=100;y<104;y++) level.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),3);
            }
            level.setBlock(PRESS,ModBlocks.ELECTROMECHANICAL_PRESS.get().defaultBlockState(),3);
            level.setBlock(GEN.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            level.setBlock(GEN.above(),Blocks.PACKED_ICE.defaultBlockState(),3);
            level.setBlock(GEN,ModBlocks.THERMOELECTRIC_GENERATOR.get().defaultBlockState(),3);
        }
        // Wait for the client to acknowledge the teleport and receive block state updates.
        if (serverTicks == 50) {
            var press=(ElectromechanicalPressBlockEntity)level.getBlockEntity(PRESS);
            if (!press.bindAutomation(p)) throw new AssertionError("Press interaction denied at " + p.position());
            var stock=new ItemStack(Items.COPPER_INGOT,64);
            for(int i=0;i<64;i++) press.insertIngot(stock);
            level.getBlockState(PRESS).useWithoutItem(level,p,hit(PRESS));
            if(p.containerMenu instanceof br.com.quantumindustries.menu.PressMenu menu) {
                var cablePos=PRESS.west();
                level.setBlock(cablePos,ModBlocks.INSULATED_CONDUIT.get().defaultBlockState(),3);
                var cable=(br.com.quantumindustries.logistics.ConfigurableConduit)level.getBlockEntity(cablePos);
                var energy=br.com.quantumindustries.logistics.MachineFaces.Medium.ENERGY;
                var input=br.com.quantumindustries.logistics.ConnectionMode.PULL;
                var output=br.com.quantumindustries.logistics.ConnectionMode.PUSH;
                var off=br.com.quantumindustries.logistics.ConnectionMode.NONE;
                int disable=br.com.quantumindustries.logistics.MachineFaces.button(energy,Direction.WEST,off,true);
                int enable=br.com.quantumindustries.logistics.MachineFaces.button(energy,Direction.WEST,input,true);
                if(menu.clickMenuButton(p,255)||menu.clickMenuButton(p,br.com.quantumindustries.logistics.MachineFaces.button(energy,Direction.WEST,output,true)))
                    throw new AssertionError("Invalid or incompatible face command accepted");
                if(!menu.clickMenuButton(p,disable)||cable.connectionMode(Direction.EAST)!=off)
                    throw new AssertionError("Adjacent cable was not disabled");
                if(!menu.clickMenuButton(p,enable)||cable.connectionMode(Direction.EAST)!=output)
                    throw new AssertionError("Linked cable did not resume sending");
                cable.connectionModes().set(Direction.EAST,input);
                menu.clickMenuButton(p,disable);
                if(cable.connectionMode(Direction.EAST)!=input)throw new AssertionError("Explicit wrench setting overwritten");
                menu.clickMenuButton(p,enable);
                if(menu.getSlot(1).mayPlace(new ItemStack(Items.COPPER_INGOT)))throw new AssertionError("Output accepts insertion");
            }
            else throw new AssertionError("Expected the server to open the press, got " + p.containerMenu);
            stage=1;
        }
        if (serverTicks>=30 && stage==1)
            ((ElectromechanicalPressBlockEntity)level.getBlockEntity(PRESS)).receiveEnergy(12);
        if(stage>=10 && stage<50 && (stage%2)==0) {
            int index=(stage-10)/2;
            p.closeContainer();
            var block=switch(index){
                case 0->ModBlocks.ELECTROMECHANICAL_PRESS.get();
                case 1->ModBlocks.THERMOELECTRIC_GENERATOR.get();
                case 2->ModBlocks.ELECTRIC_SAWMILL.get();
                case 3->ModBlocks.ELECTRIC_FURNACE.get();
                case 4->ModBlocks.ELECTRIC_ALLOY_SMELTER.get();
                case 5->ModBlocks.JAW_CRUSHER.get();
                case 8->ModBlocks.THERMAL_GENERATOR.get();
                case 6->ModBlocks.ELECTRICAL_NETWORK_ANALYZER.get();
                default->ModBlocks.ELECTROMECHANICAL_PRESS.get();
            };
            p.setShiftKeyDown(false);
            level.setBlock(PRESS,block.defaultBlockState(),3);
            if(index==1)level.setBlock(PRESS.below(),Blocks.MAGMA_BLOCK.defaultBlockState(),3);
            level.getBlockState(PRESS).useWithoutItem(level,p,hit(PRESS));
            if(index==0) {
                var menu=(br.com.quantumindustries.menu.PressMenu)p.containerMenu;
                menu.getSlot(2).set(new ItemStack(Items.COPPER_INGOT,8));
                menu.quickMoveStack(p,2);
                if(menu.getSlot(0).getItem().getCount()!=8 || menu.energy()!=0)throw new AssertionError("Transfer or unpowered press");
                var guest=new net.neoforged.neoforge.common.util.FakePlayer(level,
                        new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"PortGuest"));
                if(menu.clickMenuButton(guest,0))throw new AssertionError("Foreign container accessible");
            }
            if(index==2)p.containerMenu.getSlot(0).set(new ItemStack(Items.OAK_LOG,4));
            if(index==3)p.containerMenu.getSlot(0).set(new ItemStack(Items.RAW_IRON,4));
            if(index==4){
                p.containerMenu.getSlot(0).set(new ItemStack(Items.COPPER_INGOT,12));
                p.containerMenu.getSlot(1).set(new ItemStack(br.com.quantumindustries.ModItems.INGOTS.get("tin").get(),4));
                ((ElectricAlloySmelterBlockEntity)level.getBlockEntity(PRESS)).receiveEnergy(64);
            }
            if(index==5)p.containerMenu.getSlot(0).set(new ItemStack(Items.RAW_COPPER,8));
            if(index==8){
                var testPos=PRESS.south(2);
                level.setBlock(testPos,ModBlocks.THERMAL_GENERATOR.get().defaultBlockState(),3);
                var test=(ThermalGeneratorBlockEntity)level.getBlockEntity(testPos);
                test.stock.setItem(1,new ItemStack(Items.LAVA_BUCKET));
                test.tick();
                if(test.storedLavaMb()!=ThermalGeneratorBlockEntity.BUCKET_MB
                        || !test.stock.getItem(2).is(Items.BUCKET)
                        || !test.stock.getItem(1).isEmpty())
                    throw new AssertionError("Lava bucket transfer, tank fill, and empty-bucket return");
                int lavaGeneration=0;
                for(int n=0;n<200;n++){test.tick();lavaGeneration+=test.reading(3);}
                if(lavaGeneration<=0)throw new AssertionError("Lava generation");
                test.selectMode(1);
                test.stock.setItem(0,new ItemStack(Items.COAL,8));
                int solidGeneration=0;
                for(int n=0;n<500;n++){test.tick();solidGeneration+=test.reading(3);}
                if(solidGeneration<=0 || test.stock.getItem(0).getCount()!=7)
                    throw new AssertionError("Coal is consumed once and retains its configured 1,600-tick burn time");
                level.setBlock(testPos,Blocks.AIR.defaultBlockState(),3);
                var gen=(ThermalGeneratorBlockEntity)level.getBlockEntity(PRESS);
                gen.stock.setItem(0,new ItemStack(Items.COAL,8));
                gen.stock.setItem(1,new ItemStack(Items.LAVA_BUCKET));
                for(int n=0;n<300;n++)gen.tick();
            }
            if(index==7 && !p.containerMenu.clickMenuButton(p,br.com.quantumindustries.menu.PortConfigurationMenu.OPEN_CODEX))
                throw new AssertionError("Contextual Codex unavailable");
            stage++;
        }
        if(stage==50){
            p.closeContainer();
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(-8,92,-8,9,110,9)).forEach(item->item.discard());
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,ItemStack.EMPTY);
            for(int x=-3;x<=4;x++)for(int z=-3;z<=4;z++){
                level.setBlock(new BlockPos(x,99,z),Blocks.SMOOTH_STONE.defaultBlockState(),3);
                for(int y=100;y<105;y++){
                    BlockPos scenePos=new BlockPos(x,y,z);
                    if(!scenePos.equals(PRESS))level.setBlock(scenePos,Blocks.AIR.defaultBlockState(),3);
                }
            }
            level.setBlock(PRESS,ModBlocks.THERMAL_GENERATOR.get().defaultBlockState(),3);
            if(level.getBlockEntity(PRESS) instanceof ThermalGeneratorBlockEntity gen){
                gen.stock.setItem(0,new ItemStack(Items.COAL,8));
                for(int n=0;n<40;n++)gen.tick();
            }
            level.getServer().getCommands().performPrefixedCommand(
                    level.getServer().createCommandSourceStack(), "time set day");
            p.connection.teleport(1.9,100.2,-2.2,40f,10f);
            stage=51;
        }
        if(stage==52){
            p.connection.teleport(1.9,100.2,2.2,140f,10f);
            stage=53;
        }
        if(stage==54){
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,ItemStack.EMPTY);
            level.setBlock(PRESS,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(PRESS,ModBlocks.THERMAL_GENERATOR.get().defaultBlockState(),3);
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(-8,92,-8,9,110,9)).forEach(item->item.discard());
            p.connection.teleport(1.9,100.2,-2.2,40f,10f);
            stage=55;
        }
        if(stage==4) {
            p.closeContainer();
            level.setBlock(PRESS,ModBlocks.IRON_FLYWHEEL.get().defaultBlockState(),3);
            p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,br.com.quantumindustries.ModItems.ENERGY_INSPECTION_GOGGLES.get().getDefaultInstance());
            p.connection.teleport(.5,100,3.5,180,21);
            stage=5;
        }
        if(stage==2) {
            p.closeContainer();
            level.getBlockState(GEN).useWithoutItem(level,p,hit(GEN));
            stage=3;
        }
    }
    private static BlockHitResult hit(BlockPos pos){return new BlockHitResult(Vec3.atCenterOf(pos),Direction.SOUTH,pos,false);}
    static boolean press(String key){
        var screen=Minecraft.getInstance().screen;
        if(screen==null)throw new AssertionError("No screen for "+key);
        var label=net.minecraft.network.chat.Component.translatable("gui.quantumindustries.qui."+key);
        for(var child:screen.children())
            if(child instanceof net.minecraft.client.gui.components.Button button
                    && button.getMessage().equals(label)){
                button.onPress(new net.minecraft.client.input.KeyEvent(32,0,0));
                return true;
            }
        throw new AssertionError("Button not found: "+key);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.quiPreview")) return;
        var game=Minecraft.getInstance();
        // The loading screen can close a menu opened while the integrated server is starting.
        if (!ready && game.player != null && game.level != null && game.screen == null && game.getOverlay() == null)
            ready = true;
        if (stage == 0) return;
        if(!capturedPress){
            if (!(game.screen instanceof br.com.quantumindustries.client.gui.PressScreen)) {
                if (++waitingForMenu > 120) throw new AssertionError("Press menu did not open: " + game.screen);
                return;
            }
            if(++sequence<5)return;
            capturedPress=true;
            sequence=0;
            Screenshot.grab(game.gameDirectory,"press.png",game.getMainRenderTarget(),1,message->{});
            for(var child:game.screen.children()) if(child instanceof net.minecraft.client.gui.components.Button b &&
                    b.getMessage().equals(net.minecraft.network.chat.Component.translatable("gui.quantumindustries.qui.connections"))) {
                b.onPress(new net.minecraft.client.input.KeyEvent(32,0,0));
                break;
            }
            return;
        }
        if(!capturedConnections){
            if(++sequence<20)return;
            capturedConnections=true;
            sequence=0;
            Screenshot.grab(game.gameDirectory,"press-connections.png",game.getMainRenderTarget(),1,message->{});
            stage=2;
            return;
        }
        int t=++sequence;
        if(t==85)Screenshot.grab(game.gameDirectory,"generator.png",game.getMainRenderTarget(),1,message->{});
        if(t==94)stage=4;
        if(t==144 || t==184) {
            Screenshot.grab(game.gameDirectory,t==144?"flywheel.png":"flywheel-detail.png",game.getMainRenderTarget(),1,message->{});
            game.options.keyShift.setDown(t==144);
        }
        if(t==198) stage=10;
        int elapsed=t-198;
        if(elapsed>0 && elapsed<=SCENES.length*40 && elapsed%40==0){
            int index=elapsed/40-1;
            if(!EXPECTED[index].isInstance(game.screen))throw new AssertionError("Unexpected screen for "+SCENES[index]+": "+game.screen);
            Screenshot.grab(game.gameDirectory,SCENES[index]+".png",game.getMainRenderTarget(),1,message->{
                if(index==8)thermalMonitorCaptured=true;
            });
            if(index+1<SCENES.length)stage=10+(index+1)*2;
        }
        int view=elapsed-SCENES.length*40;
        if(thermalMonitorCaptured){
            int wait=++thermalWait;
            switch(thermalStage){
                case 0->{press("fuels");thermalStage=1;thermalWait=0;}
                case 1->{if(wait>=6){thermalStage=99;Screenshot.grab(game.gameDirectory,"thermal-fuels.png",game.getMainRenderTarget(),1,message->thermalStage=2);}}
                case 2->{press("diagnostics");thermalStage=3;thermalWait=0;}
                case 3->{if(wait>=6){thermalStage=99;Screenshot.grab(game.gameDirectory,"thermal-diagnostics.png",game.getMainRenderTarget(),1,message->thermalStage=4);}}
                case 4->{press("connections");thermalStage=5;thermalWait=0;}
                case 5->{if(wait>=6){thermalStage=99;Screenshot.grab(game.gameDirectory,"thermal-connections.png",game.getMainRenderTarget(),1,message->thermalStage=6);}}
                case 6->{thermalStage=99;stage=50;}
                default->{}
            }
        }
        if(view==44 || view==84 || view==124){
            Screenshot.grab(game.gameDirectory,view==44?"thermal-front.png":view==84?"thermal-rear.png":"thermal-off.png",game.getMainRenderTarget(),1,message->{});
            if(view!=124)stage=view==44?52:54;
        }
        if(view==135){
            try {
                java.nio.file.Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                    game.getWindow().getWidth()+"x"+game.getWindow().getHeight()+" · GUI "+game.getWindow().getGuiScale());
            }catch(java.io.IOException e){throw new IllegalStateException(e);}
            game.stop();
        }
    }
}
