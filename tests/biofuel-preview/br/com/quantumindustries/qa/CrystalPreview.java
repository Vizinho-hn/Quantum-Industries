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
import br.com.quantumindustries.facility.CrystalReactor;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class CrystalPreview extends FactoryScene<CrystalPreview.View> {
    enum View { FLIGHT, PLANTS, PEDESTAL, MISSING, ONLINE, PRISM, LENS, PARTIAL, FULL, STREAM, COLD, AGAIN }
    private static final CrystalPreview RUN = "crystal".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new CrystalPreview() : null;
    private volatile boolean shot;

    private CrystalPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.east(352).above(16), HUB = BASE.east(9);
    private CrystalReactor unit;
    private ServiceHatch gas, output;
    private EndCrystal source;
    private boolean built;

    @Override protected boolean screen(View v) {
        return switch (v) { case MISSING, ONLINE, PARTIAL, FULL, COLD, AGAIN -> true; default -> false; };
    }
    @Override protected boolean clip(View v) { return v == View.PRISM || v == View.LENS || v == View.STREAM; }
    @Override protected String result() { return "End Crystal. Monitored 150 and 300 FE/t, paused and recovered with the same crystal."; }
    private static void terrace(ServerLevel world) {
        for (int x = -19; x <= 19; x++) for (int z = -10; z <= 9; z++) {
            int i = Math.abs(x), j = Math.abs(z);
            var p = BASE.north(4).offset(x, -1, z);
            if (i + j > 25) continue;
            boolean edge = i == 19 || z == 9 || z == -10 || i + j == 25;
            boolean seam = (x + 4) % 9 == 0 || j == 5;
            place(world, p, edge ? Blocks.END_STONE_BRICKS : seam ? Blocks.PURPUR_PILLAR
                    : j == 6 && i % 3 == 0 ? Blocks.SEA_LANTERN
                    : (i + j) % 2 == 0 ? Blocks.POLISHED_BLACKSTONE : Blocks.POLISHED_BLACKSTONE_BRICKS);
            if (edge && (i + j) % 4 == 0) {
                place(world, p.above(), Blocks.PURPUR_BLOCK);
                place(world, p.above(2), Blocks.END_ROD);
            }
        }
    }
    private EndCrystal placeCrystal(ServerLevel level, ServerPlayer player, CrystalReactor site) {
        var p = site.pedestal();
        var stack = new ItemStack(Items.END_CRYSTAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(p.getCenter().add(0, .5, 0), Direction.UP, p, false);
        check(stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(), "place");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var crystals = level.getEntitiesOfClass(EndCrystal.class, new AABB(p.above()));
        check(crystals.size() == 1, "crystal");
        return crystals.getFirst();
    }
    private void setup(ServerPlayer player, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        terrace(level);
        for (int tier = 0; tier < 3; tier++) {
            var origin = HUB.west(tier == 2 ? 0 : tier == 1 ? 11 : 20);
            place(level, origin, ModBlocks.CRYSTAL_REACTOR.get());
            unit = (CrystalReactor) level.getBlockEntity(origin);
            stand(player, origin);
            check(unit.bind(player), "owner");
            for (int n = 0; n < tier; n++) check(unit.command(player, LARGER), "size");
            for (int y = 0; y < unit.plan().height(); y++) unit.plan().build(player, y, false, 256);
            var layout = unit.plan().scan(level, player.getUUID());
            check(layout.ready(), "missing " + layout.problem());
            gas = layout.port(CRYOGENIC_INLET);
            output = layout.port(FE_OUTLET);
            check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "N₂");
            if (tier < 2) placeCrystal(level, player, unit);
            check(unit.command(player, START), "ready");
        }
        close(player);
        camera(player, BASE.north(4), 21, 155, 22, 2.4);
    }
    @Override protected void enter(View v, ServerPlayer player, ServerLevel level) {
        shot = false;
        switch (v) {
            case FLIGHT -> player.teleport(new net.minecraft.world.level.portal.TeleportTransition(
                    level.getServer().getLevel(Level.END), BASE.getCenter().add(0, 6, 4), Vec3.ZERO, 180, 25,
                    net.minecraft.world.level.portal.TeleportTransition.DO_NOTHING));
            case PLANTS -> camera(player, BASE.north(4), 20, 157, 22, 2.5);
            case PEDESTAL -> camera(player, HUB.north(4), 9.2, 139, 25, 2.7);
            case MISSING, PARTIAL, COLD -> stand(player, HUB);
            case ONLINE -> source = placeCrystal(level, player, unit);
            case PRISM -> {
                close(player);
                camera(player, HUB.north(4), 9.2, 140, 17, 3);
            }
            case LENS -> camera(player, HUB.north(4), 5.6, 223, 18, 3.2);
            case FULL -> check(unit.plan().build(player, 2, true, 4) == 4, "fins");
            case STREAM -> {
                close(player);
                camera(player, HUB.north(4), 8.5, 220, 10, 2.9);
            }
            case AGAIN -> {
                check(unit.generated() == 93000 && unit.used() == 992 && source.isAlive(), "balance");
                check(gas.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get())), "replenish");
            }
        }
    }
    @Override protected void tick(View v, ServerPlayer player, ServerLevel level) {
        if (!built && level.dimension().equals(Level.END) && age >= 3) {
            int first = HUB.west(20).getX() >> 4, last = HUB.getX() >> 4;
            for (int col = first; col <= last; col++) level.setChunkForced(col, 0, true);
            check(age < 800, "End loading");
            if (age < 35 || !level.isPositionEntityTicking(HUB.west(20)) || !level.isPositionEntityTicking(HUB)) return;
            setup(player, level);
            built = true;
            for (int col = first; col <= last; col++) level.setChunkForced(col, 0, false);
        }
        if (!built) return;
        if (v != View.FLIGHT) check(level.dimension().equals(Level.END), "End");
        if (age == 8 && (v == View.MISSING || v == View.PARTIAL || v == View.COLD)) click(player, HUB);
        output.extractEnergy(390);
        shot = switch (v) {
            case FLIGHT -> age > 55;
            case MISSING -> age > 31 && unit.condition() == Facility.Condition.CRYSTAL;
            case PARTIAL -> age > 30 && unit.ratedPower() == 150;
            case FULL -> age > 21 && unit.ratedPower() == 300;
            case COLD -> age > 25 && unit.condition() == Facility.Condition.COOLANT;
            case AGAIN -> age > 32 && unit.running() && gas.product().getCount() == 2;
            case LENS, PRISM -> age > 54;
            case STREAM -> age > 57 && unit.generated() > 81000;
            default -> age > 29;
        };
        check(age < 950, "stalled " + unit.condition() + " " + unit.generated());
    }
    @Override protected boolean interact(View v, Minecraft game) {
        return game.level.dimension().equals(Level.END) && (!screen(v) || game.screen instanceof FacilityScreen);
    }
}
