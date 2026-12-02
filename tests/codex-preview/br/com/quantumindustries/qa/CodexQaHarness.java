package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.block.QuantumVaultBlock;
import br.com.quantumindustries.block.entity.QuantumVaultBlockEntity;
import br.com.quantumindustries.client.QuantumGuidebookScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class CodexQaHarness {
    @EventBusSubscriber(modid = "quantumindustries")
    public static final class ServerHooks {
        private static volatile boolean opened = false;

        @SubscribeEvent
        public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (!Boolean.getBoolean("quantumindustries.codexPreview")) return;
            if (event.getEntity() instanceof ServerPlayer player && !opened) {
                opened = true;
                if (Boolean.getBoolean("quantumindustries.codexPedestal")) {
                    ServerLevel level = (ServerLevel) player.level();
                    BlockPos pedPos = player.blockPosition().offset(0, 0, -2);
                    level.setBlock(pedPos, ModBlocks.QUANTUM_VAULT.get().defaultBlockState().setValue(QuantumVaultBlock.OPEN, true), Block.UPDATE_ALL);
                    level.setBlock(pedPos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    if (level.getBlockEntity(pedPos) instanceof QuantumVaultBlockEntity be) {
                        be.setInitialItem(new ItemStack(ModItems.QUANTUM_GUIDEBOOK.get()));
                    }
                    player.setPos(pedPos.getX() + 0.5, pedPos.getY() + 0.35, pedPos.getZ() + 2.2);
                    player.setYRot(180.0f);
                    player.setXRot(20.0f);
                    return;
                }
                if ("tutorial".equals(System.getProperty("quantumindustries.codexTag"))) {
                    QuantumGuidebookMenu.open(player, "mechanical_transmission");
                    return;
                }
                player.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new QuantumGuidebookMenu(id, inv),
                        Component.translatable("item.quantumindustries.quantum_guidebook")));
            }
        }
    }

    @EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
    public static final class ClientHooks {
        private static int ticks = 0;
        private static int originalGuiScale = 0;

        private static void grab(Minecraft game, String name) {
            Screenshot.grab(game.gameDirectory, name, game.getMainRenderTarget(), 1,
                    c -> System.out.println("CODEX_QA_SHOT " + name + " -> " + c.getString()));
        }

        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            if (!Boolean.getBoolean("quantumindustries.codexPreview")) return;
            Minecraft game = Minecraft.getInstance();
            if (game.player == null) return;
            if (Boolean.getBoolean("quantumindustries.codexPedestal")) {
                ticks++;
                if (ticks == 1) {
                    game.options.hideGui = true;
                    game.player.setYRot(180.0f);
                    game.player.setXRot(22.0f);
                } else if (ticks == 20) {
                    grab(game, "pedestal-active.png");
                } else if (ticks == 25) {
                    var server = game.getSingleplayerServer();
                    if (server != null) {
                        server.execute(() -> {
                            for (var p : server.getPlayerList().getPlayers()) {
                                BlockPos pedPos = p.blockPosition().offset(0, 0, -2);
                                if (p.level().getBlockEntity(pedPos) instanceof QuantumVaultBlockEntity be) {
                                    be.extract(true);
                                }
                            }
                        });
                    }
                } else if (ticks == 31) {
                    grab(game, "pedestal-dissolve.png");
                } else if (ticks == 50) {
                    grab(game, "pedestal-empty.png");
                } else if (ticks == 56) {
                    game.options.hideGui = false;
                    Runtime.getRuntime().halt(0);
                }
                return;
            }
            if (!(game.screen instanceof QuantumGuidebookScreen screen)) return;
            String tag = System.getProperty("quantumindustries.codexTag", "default");

            ticks++;
            if ("tutorial".equals(tag)) {
                if (ticks == 15) {
                    float scale = Math.min((screen.width - 8f) / 672, (screen.height - 8f) / 376);
                    screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
                            screen.width / 2d + (400 - 336) * scale,
                            screen.height / 2d + (322 - 188) * scale,
                            new net.minecraft.client.input.MouseButtonInfo(0, 0)), false);
                }
                if (ticks == 50 || ticks == 150 || ticks == 217 || ticks == 225 || ticks == 340)
                    grab(game, tag + "-" + ticks + ".png");
                if (ticks == 355) game.stop();
                return;
            }
            if (ticks == 1) {
                originalGuiScale = game.options.guiScale().get();
                game.options.guiScale().set(2);
                game.resizeGui();
            } else if (ticks == 15) {
                grab(game, tag + "-scale2-overview.png");
            } else if (ticks == 25) {
                game.options.guiScale().set(3);
                game.resizeGui();
            } else if (ticks == 40) {
                grab(game, tag + "-scale3-overview.png");
            } else if (ticks == 50) {
                game.options.guiScale().set(originalGuiScale);
                game.resizeGui();
                System.out.println("CODEX_QA_DONE " + tag);
            } else if (ticks == 58) {
                Runtime.getRuntime().halt(0);
            }
        }
    }
}
