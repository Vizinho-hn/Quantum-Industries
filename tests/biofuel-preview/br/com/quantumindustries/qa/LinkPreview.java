package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.BankScreen;
import br.com.quantumindustries.client.gui.PlantScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.BankMenu;
import br.com.quantumindustries.menu.PlantMenu;
import br.com.quantumindustries.production.PlantBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class LinkPreview extends FactoryScene<LinkPreview.View> {
    enum View {
        BASE(32), LINKED(30), SCAN(46), HOLD(16), SPLIT(56), STOCK(39), TABLE(26), ORDER(13), FORM(21), DELIVERY(44), OVERFLOW(105), OUTPUTS(24);
        final int delay;
        View(int delay) { this.delay = delay; }
    }
    private static final LinkPreview RUN = "link".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new LinkPreview() : null;
    private AtomicBank bank;
    private PlantBlockEntity head;
    private int accepted, held, debit;
    private long lastFrame;
    private LinkPreview() { super(View.values()); }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) {
        if (RUN != null && System.nanoTime() - RUN.lastFrame >= 65_000_000L) {
            RUN.lastFrame = System.nanoTime();
            RUN.record();
        }
    }
    @Override protected int duration(View view) { return view.delay; }
    @Override protected boolean screen(View view) { return view == View.TABLE || view == View.ORDER || view == View.OUTPUTS; }
    @Override protected boolean clip(View view) { return view.ordinal() <= View.DELIVERY.ordinal() && !screen(view); }
    @Override protected String result() {
        return "Aligned T, shared power, auto-archive, one Cu recovered and reassembled (2120 FE), duplicate held (1080 FE).";
    }
    private int used() { return accepted - bank.energy() - head.energy(); }
    private void scan() {
        check(head.supply(new ItemStack(Items.COPPER_INGOT)), "copper");
        check(head.supply(new ItemStack(ModItems.ANALYSIS_FILM.get())), "film");
    }
    @Override protected void enter(View view, ServerPlayer player, ServerLevel level) {
        switch (view) {
            case BASE -> {
                place(level, ORIGIN, ModBlocks.ATOMIC_BANK.get());
                bank = (AtomicBank) level.getBlockEntity(ORIGIN);
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                check(bank.layout() == 3 && bank.analyzer() == null, "base");
                camera(player, ORIGIN, 2.68, 162, 15, .94);
            }
            case LINKED -> {
                level.setBlockAndUpdate(ORIGIN.above(), ModBlocks.MATERIAL_ANALYZER.get().defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
                check(bank.analyzer() == null, "wrong facing");
                place(level, ORIGIN.above(), ModBlocks.MATERIAL_ANALYZER.get());
                head = (PlantBlockEntity) level.getBlockEntity(ORIGIN.above());
                check(bank.analyzer() == head && head.linkedBank() == bank, "alignment");
                place(level, bank.armPos(true), Blocks.AIR);
                check(bank.analyzer() == null && head.linkedBank() == null, "missing arm");
                place(level, bank.armPos(true), ModBlocks.MATTER_ASSEMBLER.get());
                menu(player);
                bank.assignOperator(player);
                head.assignOperator(player);
                check(bank.ownedBy(player.getUUID()) && head.sameOperator(player.getUUID()), "ownership");
                close(player);
                camera(player, ORIGIN, 2.68, 162, 15, .94);
            }
            case SCAN -> {
                scan();
                camera(player, ORIGIN, 2.42, 180, 9, .98);
            }
            case HOLD -> {
                check(head.reason() == PlantBlockEntity.Reason.RUNNING, "scan paused " + head.reason());
                held = head.progress();
                debit = used();
                place(level, bank.armPos(false), Blocks.AIR);
            }
            case SPLIT -> {
                check(head.progress() == held && used() == debit && head.reason() == PlantBlockEntity.Reason.POWER,
                        "scan advanced without a link");
                place(level, bank.armPos(false), ModBlocks.MATTER_DECOMPOSER.get());
                camera(player, ORIGIN, 2.55, 201, 17, .89);
            }
            case STOCK -> {
                check(bank.reason() == AtomicBank.Reason.RECOVERING, "decomposition " + bank.reason());
                camera(player, ORIGIN, 2.57, 192, 11, .94);
            }
            case TABLE -> {
                check(bank.balance(0) == 1 && bank.installed(MatterMaterial.COPPER), "archive and credit");
                for (int i = 0; i < 4; i++) check(head.stack(i).isEmpty(), "retained scan slot " + i);
                check(used() == 1400 && bank.stack(AtomicBank.FEED).isEmpty(), "recovery cost " + used());
                menu(player);
            }
            case ORDER -> {}
            case FORM -> {
                close(player);
                check(bank.pending() == 1 && bank.progress() > 0, "order");
                camera(player, ORIGIN, 2.56, 158, 17, .88);
            }
            case DELIVERY -> {
                check(bank.reason() == AtomicBank.Reason.FORMING, "assembly");
                camera(player, ORIGIN, 2.53, 174, 12, .92);
            }
            case OVERFLOW -> {
                var item = bank.takeProduct(64);
                check(bank.balance(0) == 0 && item.is(Items.COPPER_INGOT) && item.getCount() == 1
                        && bank.product().isEmpty() && used() == 2120, "delivery " + used());
                scan();
            }
            case OUTPUTS -> {
                check(used() == 3200 && bank.balance(0) == 0 && bank.stack(AtomicBank.FEED).isEmpty(), "repeat charge");
                check(MatterMaterial.COPPER.permits(head.stack(2)) && head.stack(3).is(Items.COPPER_INGOT)
                        && head.stack(3).getCount() == 1, "duplicate outputs");
                menu(player);
            }
        }
    }
    @Override protected void tick(View view, ServerPlayer player, ServerLevel level) {
        accepted += bank.receiveEnergy(96);
        if (age == 6 && (view == View.TABLE || view == View.OUTPUTS)) click(player, view == View.TABLE ? ORIGIN : ORIGIN.above());
    }
    @Override protected boolean interact(View view, Minecraft game) {
        if (view == View.TABLE || view == View.ORDER) {
            if (!(game.screen instanceof BankScreen) || !(game.player.containerMenu instanceof BankMenu menu)
                    || menu.balance(0) != 1 || menu.layout() != 7) return false;
            TerminalHand.park(game);
            if (view == View.ORDER) BiofuelPanelPreview.press(game, "bank.one");
        }
        if (view == View.OUTPUTS) return game.screen instanceof PlantScreen
                && game.player.containerMenu instanceof PlantMenu menu && menu.linkedBank();
        return true;
    }
}
