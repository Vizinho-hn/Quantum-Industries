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
import br.com.quantumindustries.facility.PrecisionLine;
import br.com.quantumindustries.item.personal.SwarmAction;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.client.CameraType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SwarmPreview extends FactoryScene<SwarmPreview.View> {
    enum View { WORKSHOP, BASELINE, MATCH, PEAK, LOTS, LOAD, HEADS, OUTPUT, AUTO, VEIN, BREAK, BARRIER, IMPACT, REPAIR, RESTORED, OFF, BOOK, LAB, SOLVE, GUIDE }
    private static final SwarmPreview RUN = "swarm".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new SwarmPreview() : null;
    private volatile boolean shot;

    private SwarmPreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 7 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(32), SITE = BASE.south(4);
    private PrecisionLine line;
    private ServiceHatch power, left, right, out;
    private ItemStack plate;
    private int harvested;
    private boolean hit;
    @Override protected boolean screen(View v) {
        return switch (v) {
            case WORKSHOP, LOAD, HEADS, OUTPUT, AUTO, VEIN, BREAK, BARRIER, IMPACT, REPAIR, OFF -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) {
            case WORKSHOP, LOAD, HEADS, AUTO, VEIN, BREAK, BARRIER, IMPACT, REPAIR -> true;
            default -> false;
        };
    }
    @Override protected String result() {
        return "Three production lanes, capsules " + harvested + ", units " + balance() + ", impact " + hit;
    }
    private int balance() { return NaniteSwarm.read(plate).units(); }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, BASE.north());
        hall.build(18, 13);
        hall.sector(0, 0, 4);
        line = LabScene.plant(p, BASE, ModBlocks.PRECISION_LINE.get(), PrecisionLine.class, 2, true);
        var ports = line.plan().scan(level, p.getUUID());
        power = ports.port(FE_INLET);
        left = ports.port(1, MATERIAL_INLET);
        right = ports.port(2, MATERIAL_INLET);
        out = ports.port(MATERIAL_OUTLET);
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "N2");
        close(p);
    }
    private void equip(ServerPlayer p) {
        p.setGameMode(GameType.SURVIVAL);
        p.connection.teleport(SITE.getX() + .5, SITE.getY(), SITE.getZ() + .5, 0, 5);
        plate = new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        p.setItemSlot(EquipmentSlot.CHEST, plate);
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
        var cells = out.takeProduct(64);
        harvested = cells.getCount();
        check(harvested == 12, "batch");
        p.setItemInHand(InteractionHand.MAIN_HAND, cells);
        for (int i = 0; i < 4; i++)
            check(cells.use(p.level(), p, InteractionHand.MAIN_HAND).consumesAction(), "capsule");
        check(balance() == 256 && cells.getCount() == 8, "injected");
        p.getInventory().setItem(3, cells);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        switch (v) {
            case WORKSHOP -> setup(p, level);
            case BASELINE -> stand(p, BASE);
            case LOAD -> {
                close(p);
                check(left.supply(new ItemStack(ModItems.GRAPHENE_FOIL.get(), 6)), "graphene");
                check(right.supply(new ItemStack(ModItems.NANITE_SEED.get(), 3)), "template");
            }
            case OUTPUT -> camera(p, BASE.north(), 4.2, 220, 1, 1.8);
            case AUTO -> equip(p);
            case VEIN -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
            case BREAK -> {
                for (int i = -3; i <= 3; i++) place(level, SITE.north().east(i), Blocks.DIAMOND_ORE);
            }
            case BARRIER -> {
                check(balance() == 250 && level.isEmptyBlock(SITE.north().west(3)), "vein " + balance());
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            case REPAIR -> {
                check(hit && p.getHealth() == p.getMaxHealth() && balance() == 246, "shield");
                plate.setDamageValue(16);
                p.connection.teleport(SITE.getX() + .5, SITE.getY(), SITE.getZ() + .5, 35, 6);
            }
            case OFF -> check(!plate.isDamaged() && balance() == 244, "repair");
            case BOOK, GUIDE -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, v == View.BOOK ? "precision_line" : "nanite_cell");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        power.receiveEnergy(512);
        if (v == View.WORKSHOP) camera(p, BASE.north(), 7, 139 + age * .48f, 13, 2);
        if (v == View.BASELINE && age == 8) click(p, BASE);
        if (v == View.LOAD) camera(p, BASE.north(), 6.15, 194 - age * .37f, 7, 1.92);
        if (v == View.HEADS) camera(p, BASE.north(), 3.55, 163 + age * .38f, 2, 1.92);
        if (v == View.AUTO || v == View.VEIN)
            p.connection.teleport(SITE.getX() + .5, SITE.getY(), SITE.getZ() + .5,
                    v == View.AUTO ? (age - 70) * 1.2f : (age - 49) * .66f, 6);
        if (v == View.BREAK && age == 25) check(p.gameMode.destroyBlock(SITE.north()), "real mining");
        if (v == View.IMPACT && age == 18) {
            var mob = EntityType.HUSK.create(level, EntitySpawnReason.COMMAND);
            mob.setPos(SITE.east().getCenter());
            p.hurtServer(level, p.damageSources().mobAttack(mob), 9);
            hit = true;
        }
        var mode = plate == null ? null : NaniteSwarm.read(plate).mode();
        shot = switch (v) {
            case WORKSHOP -> age > 67;
            case BASELINE -> age > 36 && line.curve().percent() == 65;
            case MATCH -> age > 23 && line.curve().percent() == 91;
            case PEAK -> age > 23 && line.curve().percent() == 100;
            case LOAD -> age > 62 && line.batch() == 3;
            case HEADS -> age > 47;
            case OUTPUT -> age > 26 && line.capsules() == 12;
            case AUTO -> age > 77;
            case VEIN -> age > 49 && mode == NaniteSwarm.Mode.VEIN;
            case BREAK -> age > 58 && balance() == 250;
            case BARRIER -> age > 42 && mode == NaniteSwarm.Mode.BARRIER;
            case IMPACT -> age >= 25;
            case REPAIR -> age > 90 && mode == NaniteSwarm.Mode.REPAIR && !plate.isDamaged();
            case OFF -> age > 24 && mode == NaniteSwarm.Mode.OFF;
            default -> age > 33;
        };
        check(age < 480, "wait " + line.statusDetail().getString() + " " + p.blockPosition() + " " + mode
                + " units " + (plate == null ? 0 : balance()));
    }
    @Override protected boolean interact(View v, Minecraft game) {
        boolean show = v.ordinal() >= View.AUTO.ordinal() && v.ordinal() <= View.OFF.ordinal();
        game.options.setCameraType(show ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        if (v == View.BOOK || v == View.GUIDE) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.SOLVE) {
            for (int i = 0; i < 4; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (show) {
            if (game.screen != null) return false;
            switch (v) {
                case VEIN, BARRIER, REPAIR, OFF -> ClientPacketDistributor.sendToServer(new SwarmAction(false));
                case RESTORED -> ClientPacketDistributor.sendToServer(new SwarmAction(true));
                default -> {}
            }
            return true;
        }
        if (!screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case MATCH -> { for (int i = 0; i < 4; i++) press(game, "curve.raise"); }
            case PEAK -> press(game, "curve.cooling");
            case LOTS -> press(game, "line.tab");
            default -> {}
        }
        return true;
    }
}
