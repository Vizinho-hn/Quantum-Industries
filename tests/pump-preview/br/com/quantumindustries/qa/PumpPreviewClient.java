package br.com.quantumindustries.qa;

import br.com.quantumindustries.block.entity.FluidPipeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PumpPreviewClient {
    private static final String[] FILES = {
        "", "01-agua-submersa.png", "02-ar-na-succao.png", "03-escorva-recuperada.png",
        "04-lava-bloqueada.png", "05-lava-refrataria.png", "06-reducoes-da-bomba.png", "07-rotores.png"
    };
    private static int stage;
    private static int frames;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("quantumindustries.pumpPreview")) return;
        var game = Minecraft.getInstance();
        if (game.player == null || game.screen != null && !PumpPreview.ready) return;
        if (!PumpPreview.ready) game.options.pauseOnLostFocus = false;
        PumpPreview.ready = true;
        if (stage != PumpPreview.scene) {
            stage = PumpPreview.scene;
            frames = 0;
        }
        if (stage == 8) {
            game.stop();
        } else if (stage > 0 && ++frames == 15) {
            if (stage <= 3) {
                var intake = (FluidPipeBlockEntity) game.level.getBlockEntity(new BlockPos(PumpPreview.WATER - 1, 101, 0));
                var flow = intake.visualFlow();
                boolean visible = flow != null && flow.fluid().is(Fluids.WATER)
                        && flow.inlet().orElse(null) == Direction.WEST && flow.outlet().orElse(null) == Direction.EAST;
                if (stage == 2 ? flow != null : !visible) throw new AssertionError("PUMP QA: sucção sincronizada na cena " + stage);
                System.out.println("PUMP QA PASS: sucção sincronizada na cena " + stage);
            }
            game.options.hideGui = false;
            Screenshot.grab(game.gameDirectory, FILES[stage], game.getMainRenderTarget(), 1,
                    message -> System.out.println("PUMP_SCREENSHOT " + message.getString()));
        }
    }
}
