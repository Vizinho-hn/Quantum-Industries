package br.com.quantumindustries.qa;

import br.com.quantumindustries.client.gui.ComputerScreen;
import br.com.quantumindustries.menu.ComputerMenu;
import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.LineStock;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.TerminalLink;
import net.minecraft.world.item.Items;
import mekanism.api.Upgrade;
import mekanism.common.tile.base.TileEntityMekanism;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class HardwarePreview extends FactoryScene<HardwarePreview.View> {
    enum View { LAB, COMPRESSOR, POWER_SCREEN, INFUSER, MEK_SCREEN, DISCONNECT, CONSOLE, TERMINAL, PRODUCTION, JOBS, DRIVES, EMPTY }
    private static final HardwarePreview RUN = Boolean.getBoolean("quantumindustries.hardwareTest") ? new HardwarePreview() : null;
    private static final String EP = "energizedpower:compressor", MEK = "mekanism:metallurgic_infuser";
    private static final BlockPos A = ChamberRig.ORIGIN.north(12), B = A.east(3);
    private static final BlockPos RACK = A.west(3), SPARE = RACK.east(), BARREL = B.east(2);
    private ChamberRig rig;
    private volatile boolean done;
    private volatile int phase;
    private int clicks;
    private View page;

    private HardwarePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN != null) RUN.client();
    }
    private static Item item(String id) { return BuiltInRegistries.ITEM.getValue(Identifier.parse(id)); }
    @Override protected String result() { return "SSD swap and mixed craft, console access, physical Speed and Energy upgrades, two native screens and disconnect."; }
    @Override protected int duration(View view) { return done ? 1 : Integer.MAX_VALUE; }
    @Override protected int timeoutTicks() { return 5000; }
    @Override protected boolean screen(View view) { return view != View.LAB && view != View.DISCONNECT && view != View.DRIVES && view != View.EMPTY; }

    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        done = false;
        phase = 0;
        System.out.println("QI_HW " + view);
        if (view == View.LAB) {
            rig = ChamberRig.install(player, level);
            rig.installDilution(player);
            place(level, ChamberRig.REAR, Blocks.AIR);
            for (var pos : new BlockPos[]{RACK, SPARE}) {
                place(level, pos, ModBlocks.STORAGE_RACK.get());
                click(player, pos);
            }
            place(level, BARREL, Blocks.BARREL);
            var named = new ItemStack(Blocks.BARREL);
            named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("QI"));
            var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(BARREL);
            barrel.applyComponentsFromItemStack(named);
            barrel.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
            mount(player, RACK, new ItemStack(ModItems.STORAGE_SSD.get()));
            place(level, A, BuiltInRegistries.BLOCK.getValue(Identifier.parse(EP)));
            place(level, B, BuiltInRegistries.BLOCK.getValue(Identifier.parse(MEK)));
        } else if (view == View.COMPRESSOR || view == View.INFUSER) {
            player.closeContainer();
            rig.open(player);
        } else if (view == View.DISCONNECT) place(level, B, Blocks.AIR);
        else if (view == View.CONSOLE) {
            player.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 23));
            click(player, rig.rack().getBlockPos());
        }
        else if (view == View.PRODUCTION) {
            var cpu = rig.desk();
            check(cpu.completionId() == 1 && cpu.completion(0).item() == Items.IRON_BLOCK, "first completion");
            check(cpu.request(Items.GOLD_BLOCK, 1, QuantumComputer.Mode.CRAFT), "gold");
            check(cpu.supply(new ItemStack(Items.OAK_LOG, 2)), "log");
            check(cpu.request(Items.OAK_PLANKS, 4, QuantumComputer.Mode.CRAFT), "planks");
        } else if (view == View.JOBS) {
            var cpu = rig.desk();
            cpu.setPaused(true);
            var gear = br.com.quantumindustries.orders.RequestPart.BRONZE_GEAR;
            check(cpu.queueLimit() == 32, "local limit");
            for (int i = 0; i < 32; i++) check(cpu.request(gear, i+1), "order " + i);
            check(!cpu.request(gear, 1), "accepted 33");
            System.out.println("QI_HW LOCAL PASS 32 accepted 33 rejected");
        } else if (view == View.DRIVES || view == View.EMPTY) {
            player.closeContainer();
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            if (view == View.DRIVES) {
                for (int i = 0; i < 3; i++) mount(player, SPARE, new ItemStack(ModItems.STORAGE_SSD.get()));
            } else {
                for (int i = 0; i < 4; i++) {
                    player.setShiftKeyDown(true);
                    click(player, SPARE);
                    player.setShiftKeyDown(false);
                }
                check(player.getInventory().countItem(ModItems.STORAGE_SSD.get()) == 4, "all SSDs returned");
            }
            close(player);
            SupplyLinePreview.camera(player, SPARE, 1.65, 163, 14);
        }
    }

    private void mount(ServerPlayer player, BlockPos pos, ItemStack disk) {
        var level = player.level();
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, disk);
        level.getBlockState(pos).useItemOn(disk, level, player, hand, new net.minecraft.world.phys.BlockHitResult(
                pos.getCenter(), net.minecraft.core.Direction.SOUTH, pos, false));
        check(disk.isEmpty(), "mount");
        player.setItemInHand(hand, ItemStack.EMPTY);
    }
    private int online(ServerPlayer player, Item item) {
        return FactorySurvey.read(0, player, rig.desk()).stock().stream()
                .filter(lot -> lot.item() == item && lot.node() != 0).mapToInt(lot -> lot.amount()).sum();
    }

    @Override protected boolean interact(View view, Minecraft game) {
        if (!screen(view)) return true;
        if (page != view) { clicks = 0; page = view; }
        if (view == View.CONSOLE) return game.screen instanceof br.com.quantumindustries.client.gui.FacilityScreen;
        if (view == View.TERMINAL) {
            if (game.screen instanceof br.com.quantumindustries.client.gui.FacilityScreen && clicks == 0) {
                BiofuelPanelPreview.press(game, "facility.access");
                clicks++;
                return false;
            }
            if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                    || menu.report() == null) return false;
            check(menu.slots.size() == 36, "hidden shelf");
            if (clicks == 1 && menu.getSlot(0).getItem().is(Items.GOLD_INGOT)) {
                clicks++;
                TerminalHand.click(game, 136, 209, 0, org.lwjgl.glfw.GLFW.GLFW_MOD_SHIFT);
            }
            TerminalHand.park(game);
            return clicks == 2 && !menu.getSlot(0).hasItem() && menu.report().stock().stream()
                    .anyMatch(lot -> lot.node() != 0 && lot.item() == Items.GOLD_INGOT && lot.amount() == 23);
        }
        if (view == View.PRODUCTION) {
            if (!(game.player.containerMenu instanceof ComputerMenu menu)) return false;
            TerminalHand.park(game);
            if (menu.completionId() >= 3 && clicks == 0) {
                clicks++;
                net.minecraft.client.Screenshot.grab(game.gameDirectory, "rising.png", game.getMainRenderTarget(), 1, ignored -> {});
            }
            return done && clicks > 0 && menu.completion(0).count() >= 1;
        }
        if (view == View.JOBS) {
            if (!(game.player.containerMenu instanceof ComputerMenu menu) || !(game.screen instanceof ComputerScreen screen)) return false;
            if (clicks == 0 && menu.queued() == 32) {
                BiofuelPanelPreview.press(game, "terminal.craft");
                clicks++;
                return false;
            }
            if (clicks == 1 && menu.cascade() != null && menu.cascade().jobs().size() >= 32) {
                for (int i = 0; i < 22; i++) screen.mouseScrolled(screen.width / 2d - 115, screen.height / 2d, 0, -1);
                clicks++;
                return false;
            }
            if (clicks == 2) {
                TerminalHand.click(game, 124, 257, 0, 0);
                clicks++;
            }
            TerminalHand.park(game);
            return done && menu.queued() == 31;
        }
        if (view == View.POWER_SCREEN || view == View.MEK_SCREEN) {
            if (game.screen instanceof ComputerScreen) {
                if (clicks++ == 0) TerminalHand.click(game, 362, 250, 0, 0);
                return false;
            }
            if (game.screen == null) return false;
            var name = game.screen.getClass().getName();
            return name.startsWith(view == View.POWER_SCREEN ? "me.jddev0.ep" : "mekanism.");
        }
        if (!(game.screen instanceof ComputerScreen) || !(game.player.containerMenu instanceof ComputerMenu menu)
                || menu.catalog() == null || menu.link() == null || menu.report() == null) return false;
        TerminalHand.park(game);
        if (clicks == 0) { BiofuelPanelPreview.press(game, "cpu.network"); clicks++; return false; }
        if (menu.upgrades().size() != 2) return false;
        if (clicks == 1) { TerminalHand.find(game, item(view == View.COMPRESSOR ? EP : MEK)); clicks++; return false; }
        if (clicks == 2) { TerminalHand.device(game, 0); clicks++; return false; }
        if (clicks == 3) { TerminalHand.click(game, 212, 250, 0, 0); clicks++; return false; }
        if (view == View.INFUSER && clicks == 4 && phase == 1) {
            TerminalHand.click(game, 290, 250, 0, 0); clicks++;
        }
        return done;
    }

    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        rig.battery().receiveEnergy(512);
        if (done) return;
        var desk = rig.desk();
        check(age < 600, "timeout " + player.containerMenu + " phase=" + phase + " clicks=" + clicks);
        switch (view) {
            case LAB -> {
                if (age == 75) rig.fill();
                if (age > 185 && desk.workAllowed() && phase == 0) {
                    ReceiverChecks.module(rig, player);
                    check(online(player, Items.IRON_INGOT) == 5, "QI barrel");
                    for (int i = 0; i < 2; i++)
                        check(LineStock.store(player, desk, new ItemStack(Items.IRON_INGOT, 64)) == 64, "deposit");
                    check(online(player, Items.IRON_INGOT) == 133, "combined inventory");
                    player.setShiftKeyDown(true);
                    click(player, RACK);
                    player.setShiftKeyDown(false);
                    check(online(player, Items.IRON_INGOT) == 5, "offline disk counted");
                    var inv = player.getInventory();
                    int slot = 0;
                    while (slot < 36 && !inv.getItem(slot).is(ModItems.STORAGE_SSD.get())) slot++;
                    check(slot < 36, "eject");
                    mount(player, SPARE, inv.removeItemNoUpdate(slot));
                    check(online(player, Items.IRON_INGOT) == 133, "remount");
                    check(LineStock.withdraw(player, desk, Items.IRON_INGOT, 64) == 64
                            && LineStock.withdraw(player, desk, Items.IRON_INGOT, 60) == 60, "withdraw");
                    check(online(player, Items.IRON_INGOT) == 9, "4 SSD + 5 QI");
                    for (String id : new String[]{"energizedpower:speed_upgrade_module_1","mekanism:upgrade_speed","mekanism:upgrade_energy"})
                        check(LineStock.store(player, desk, new ItemStack(item(id), 1)) == 1, id);
                    System.out.println("QI_HW linked " + desk.boosts().report(player));
                    var quote = br.com.quantumindustries.orders.CascadeReport.quote(0, desk, Items.IRON_BLOCK, 1);
                    var route = quote.options().stream().filter(option -> !option.usesMe()
                            && option.sources().stream().anyMatch(src -> src.item() == Items.IRON_INGOT && src.local() == 9))
                            .findFirst().orElseThrow(() -> new AssertionError("wrong sources " + quote.options()));
                    check(desk.orderRoute(Items.IRON_BLOCK, 1, QuantumComputer.Mode.CRAFT, route.key(), route), "order");
                    phase = 1;
                } else if (phase == 1 && desk.queued() == 0) {
                    check(online(player, Items.IRON_INGOT) == 0 && desk.inventory().countItem(Items.IRON_BLOCK) == 1,
                            "mixed storage craft");
                    System.out.println("QI_HW SSD PASS 133->5->133 withdrawn=124 craft=4+5->1");
                    done = true;
                } else if (phase == 1 && age % 60 == 0) System.out.println("QI_HW wait " + desk.state() + " " + desk.hint());
            }
            case COMPRESSOR -> {
                var be = (me.jddev0.ep.block.entity.CompressorBlockEntity)level.getBlockEntity(A);
                var upgrade = item("energizedpower:speed_upgrade_module_1");
                if (be.getUpgradeModuleInventory().countItem(upgrade) == 1 && age > 20) {
                    check(online(player, upgrade) == 0 && desk.stocked(upgrade) == 0 && desk.supply(new ItemStack(upgrade)), "EP debit");
                    var menu = (ComputerMenu)player.containerMenu;
                    check(!menu.execute(player,new TerminalLink.Request(menu.containerId,TerminalLink.Action.INSTALL_SPEED,item(EP),1,A))
                            && desk.stocked(upgrade) == 1, "EP double install");
                    done = true;
                }
            }
            case INFUSER -> {
                var component = ((TileEntityMekanism)level.getBlockEntity(B)).getComponent();
                if (component.getUpgrades(Upgrade.SPEED) == 1) phase = 1;
                if (phase == 1 && component.getUpgrades(Upgrade.ENERGY) == 1) {
                    check(online(player, item("mekanism:upgrade_speed")) == 0 && online(player, item("mekanism:upgrade_energy")) == 0, "MEK debit");
                    done = true;
                }
            }
            case POWER_SCREEN, MEK_SCREEN -> {
                if (age > 24) {
                    var pos = view == View.POWER_SCREEN ? A : B;
                    check(player.distanceToSqr(pos.getCenter()) > 64 && player.containerMenu != player.inventoryMenu
                            && !(player.containerMenu instanceof ComputerMenu) && player.containerMenu.stillValid(player), "remote panel");
                    System.out.println("QI_HW native " + player.containerMenu.getClass() + " distance=" + Math.sqrt(player.distanceToSqr(pos.getCenter())));
                    done = true;
                }
            }
            case CONSOLE, DRIVES, EMPTY -> done = age > 20;
            case TERMINAL -> {
                if (age > 20 && player.containerMenu instanceof ComputerMenu menu
                        && player.getInventory().getItem(9).isEmpty() && online(player, Items.GOLD_INGOT) == 23) {
                    check(menu.slots.size() == 36 && desk.stocked(Items.GOLD_INGOT) == 0, "shift storage");
                    System.out.println("QI_HW SHIFT PASS gold=23 rack=23 shelf=0");
                    done = true;
                }
            }
            case PRODUCTION -> {
                if (desk.queued() == 0 && desk.completionId() >= 3) {
                    if (phase++ == 0) {
                        check(desk.completion(0).item() == Items.OAK_PLANKS && desk.completion(0).count() == 4
                                && desk.completion(1).item() == Items.GOLD_BLOCK, "output history " + desk.completion(0));
                        System.out.println("QI_HW HISTORY PASS " + desk.completion(0) + " " + desk.completion(1));
                    }
                    done = phase > 22;
                }
            }
            case JOBS -> {
                if (desk.queued() == 31 && phase++ > 14) {
                    check(desk.order(30).total() == 31, "wrong scrolled row cancelled");
                    done = true;
                    System.out.println("QI_HW SCROLL PASS canceled=32 retained=31");
                }
            }
            case DISCONNECT -> {
                if (age > 8) { check(player.containerMenu == player.inventoryMenu, "removed machine"); done = true; }
            }
        }
    }
}
