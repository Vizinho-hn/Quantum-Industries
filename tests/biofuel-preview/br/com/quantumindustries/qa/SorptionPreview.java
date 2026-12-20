package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.client.gui.FacilityScreen;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.ServiceHatch;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import br.com.quantumindustries.facility.SorptionColumn;
import br.com.quantumindustries.facility.EnderinVial;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SorptionPreview extends FactoryScene<SorptionPreview.View> {
    enum View { FLIGHT, PLANTS, DRAWING, BILL, BASELINE, PRESSURE, STARVED, PEAK, RUNNING, SCOPE, CLOSE, LAB, TEST, DOSE, JUMP, LANDED }
    private static final SorptionPreview RUN = "sorption".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new SorptionPreview() : null;
    private volatile boolean shot;

    private SorptionPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.east(352).above(16);
    private static final BlockPos HUB = BASE.east(8), ANCHOR = HUB.west(6).south(2);
    private SorptionColumn unit;
    private ServiceHatch gas, output, battery;
    private boolean built, jumped;

    @Override protected boolean screen(View v) {
        return switch (v) {
            case DRAWING, BILL, BASELINE, PRESSURE, STARVED, PEAK, LAB, TEST, DOSE, JUMP, LANDED -> true;
            default -> false;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) { case RUNNING, CLOSE, SCOPE, JUMP -> true; default -> false; };
    }
    @Override protected String result() {
        return "Enderin. Three scales, 64/91/100%, shortage, lab and survival jump with an empty bottle.";
    }
    private void setup(ServerPlayer player, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        LabScene.terrace(level, BASE);
        place(level, ANCHOR, Blocks.LODESTONE);
        for (int i : new int[]{-1, 1}) {
            place(level, ANCHOR.east(2 * i), Blocks.PURPUR_BLOCK);
            place(level, ANCHOR.east(2 * i).above(), Blocks.END_ROD);
        }
        for (int tier = 0; tier < 3; tier++) {
            var origin = HUB.west(tier == 2 ? 0 : tier == 1 ? 9 : 16);
            place(level, origin, ModBlocks.SORPTION_COLUMN.get());
            unit = (SorptionColumn) level.getBlockEntity(origin);
            stand(player, origin);
            check(unit.bind(player), "owner");
            for (int n = 0; n < tier; n++) check(unit.command(player, LARGER), "size");
            for (int y = 0; y < unit.plan().height(); y++) unit.plan().build(player, y, false, 256);
            var layout = unit.plan().scan(level, player.getUUID());
            check(layout.ready(), "missing " + layout.problem());
            gas = layout.port(CRYOGENIC_INLET);
            battery = layout.port(FE_INLET);
            output = layout.port(MATERIAL_OUTLET);
            check(layout.port(MATERIAL_INLET).supply(new ItemStack(ModItems.CHORUS_SAMPLE.get(), 16)), "feed");
            check(unit.command(player, START), "ready");
        }
        close(player);
        camera(player, BASE.north(3), 18, 157, 17, 3);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case FLIGHT -> p.teleport(new net.minecraft.world.level.portal.TeleportTransition(
                    level.getServer().getLevel(Level.END), BASE.getCenter().add(0, 6, 4), Vec3.ZERO, 180, 25,
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            case PLANTS -> camera(p, BASE.north(3), 17, 155, 16, 3);
            case DRAWING -> stand(p, HUB);
            case STARVED -> {
                for (int i = 1; i <= 3; i++) check(unit.plan().build(p, i, true, 8) == 2, "cooling " + i);
            }
            case PEAK -> check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 3)), "feed N₂");
            case RUNNING, CLOSE -> close(p);
            case SCOPE -> camera(p, HUB, 1.8, 178, 7);
            case LAB -> {
                stand(p, HUB);
                QuantumGuidebookMenu.open(p, "sorption_column");
            }
            case DOSE -> {
                p.closeContainer();
                stand(p, ANCHOR.north(1));
                p.setGameMode(GameType.SURVIVAL);
                p.getInventory().clearContent();
                var vial = output.takeProduct(1);
                check(vial.is(ModItems.ENDERIN_VIAL.get()), "dose");
                p.setItemInHand(InteractionHand.MAIN_HAND, vial);
                var hit = new BlockHitResult(ANCHOR.getCenter(), Direction.UP, ANCHOR, false);
                check(vial.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit)).consumesAction(), "link");
                check(EnderinVial.issue(level, p, vial) == null, "destination");
                p.connection.teleport(ANCHOR.getX() + .5, ANCHOR.getY(), ANCHOR.getZ() + 2.8, 180, 21);
            }
            case JUMP -> p.connection.teleport(HUB.getX() + 4.5, HUB.getY(), HUB.getZ() + 3.5, 205, 0);
            case LANDED -> {
                check(jumped && p.blockPosition().equals(ANCHOR.above()), "landed");
                check(p.getMainHandItem().is(Items.GLASS_BOTTLE), "glass");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (!built && level.dimension().equals(Level.END) && age >= 3) {
            int first = HUB.west(16).getX() >> 4, last = HUB.getX() >> 4;
            for (int i = first; i <= last; i++) level.setChunkForced(i, 0, true);
            check(age < 800, "End loading");
            if (age < 35 || !level.isPositionEntityTicking(HUB.west(16)) || !level.isPositionEntityTicking(HUB)) return;
            setup(p, level);
            built = true;
            for (int i = first; i <= last; i++) level.setChunkForced(i, 0, false);
        }
        if (!built) return;
        if (v.ordinal() >= View.BASELINE.ordinal()) battery.receiveEnergy(128);
        if (v == View.DRAWING && age == 8) click(p, HUB);
        if (v == View.RUNNING) camera(p, HUB.north(3), 9.3, 145f + .36f * age, 16, 3.6);
        if (v == View.CLOSE) camera(p, HUB.north(3), 4.4, 194f + .23f * age, 6, 3.4);
        if (v == View.JUMP) {
            var hand = InteractionHand.MAIN_HAND;
            if (age == 5) p.startUsingItem(hand);
            if (age == 29 && p.getMainHandItem().is(ModItems.ENDERIN_VIAL.get())) {
                p.stopUsingItem();
                p.setItemInHand(hand, p.getMainHandItem().finishUsingItem(level, p));
            }
            jumped |= p.blockPosition().equals(ANCHOR.above()) && p.getMainHandItem().is(Items.GLASS_BOTTLE);
        }
        shot = switch (v) {
            case FLIGHT -> age > 60;
            case BASELINE -> age > 18 && unit.running() && unit.efficiency() == 64;
            case PRESSURE -> age > 18 && unit.running() && unit.efficiency() == 91;
            case STARVED -> age > 18 && unit.condition() == Facility.Condition.COOLANT;
            case PEAK -> age > 18 && unit.running() && unit.efficiency() == 100;
            case RUNNING -> age > 81;
            case CLOSE -> age > 66;
            case JUMP -> age > 45 && jumped;
            default -> age > 30;
        };
        check(age < 340, "stalled " + unit.condition() + " " + unit.progress() + " " + p.position());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        if (!game.level.dimension().equals(Level.END)) return false;
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.TEST) {
            for (int i = 0; i < 6; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (!screen(v) || v.ordinal() >= View.DOSE.ordinal()) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case DRAWING -> press(game, "facility.drawing");
            case BILL -> press(game, "facility.bill");
            case BASELINE -> press(game, "facility.work");
            case PRESSURE -> { for (int i = 0; i < 6; i++) press(game, "curve.raise"); }
            default -> {}
        }
        return true;
    }
}
