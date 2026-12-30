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
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.item.personal.PhaseAction;
import br.com.quantumindustries.item.personal.PhaseDrive;
import br.com.quantumindustries.item.personal.SuitMind;
import br.com.quantumindustries.menu.QuantumGuidebookMenu;
import net.minecraft.client.CameraType;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import static br.com.quantumindustries.facility.Facility.Action.*;
import static br.com.quantumindustries.facility.HatchBlock.Type.*;
import static br.com.quantumindustries.qa.BiofuelPanelPreview.press;
import static br.com.quantumindustries.qa.CabinetPreview.stand;
import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class PhasePreview extends FactoryScene<PhasePreview.View> {
    enum View { DOCK, FRAME, BASELINE, TUNED, COLD, LINK, PAIR, WRITING, DISPLAY, READY, SUIT, BRACELET, JUMP, MARK, BACK, TRAINING, MIND, EXPEDITION, RECALL, RESCUE, RETURN, REFILL, CODEX, LAB, PEAK }
    private static final PhasePreview RUN = "phase".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new PhasePreview() : null;
    private volatile boolean shot;

    private PhasePreview() { super(View.values()); }
    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void clip(RenderFrameEvent.Post event) { if (RUN != null) RUN.record(); }
    @Override protected int duration(View v) { return shot ? 15 : 2000; }

    private static final BlockPos BASE = ORIGIN.north(32), PATH = BASE.west(11).south(6);
    private static final BlockPos OUTPOST = new BlockPos(105, 124, 6);
    private ReconstructionChamber chamber;
    private ServiceHatch battery, input;
    private ItemStack plate, wrist;
    private int jumps, rescued;
    private boolean unloaded;
    @Override protected boolean screen(View v) {
        return switch (v) {
            case DOCK, FRAME, WRITING, DISPLAY, SUIT, TRAINING, EXPEDITION -> false;
            default -> true;
        };
    }
    @Override protected boolean clip(View v) {
        return switch (v) {
            case SUIT, WRITING, DISPLAY, JUMP, RECALL, RESCUE, BACK -> true;
            default -> false;
        };
    }
    @Override protected String result() {
        return "Phase jumps on a connected player, adaptive suit, cross-world return, lethal emergency at zero power, one echo and no inventory copy.";
    }
    private void setup(ServerPlayer p, ServerLevel level) {
        br.com.quantumindustries.engineering.TechnologyCatalog.validate();
        var hall = new FactoryHall(level, BASE.north());
        hall.build(18, 13);
        hall.sector(0, 0, 4);
        chamber = LabScene.plant(p, BASE, ModBlocks.RECONSTRUCTION_CHAMBER.get(), ReconstructionChamber.class, 0, true);
        var ports = chamber.plan().scan(level, p.getUUID());
        battery = ports.port(FE_INLET);
        input = ports.port(MATERIAL_INLET);
        check(ports.port(CRYOGENIC_INLET).supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4)), "N2");
        plate = new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
        wrist = new ItemStack(ModItems.PHASE_BRACER.get());
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        p.setItemSlot(EquipmentSlot.CHEST, plate);
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
        p.getInventory().setItem(2, new ItemStack(Items.EMERALD, 7));
        p.getInventory().setItem(3, new ItemStack(ModItems.QUANTUM_WEAVE.get()));
        p.getInventory().setItem(4, new ItemStack(ModItems.ECHO_MATRIX.get()));
        for (int x = -1; x <= 24; x++) {
            for (int y = 0; y <= 3; y++) place(level, PATH.east(x).above(y), Blocks.AIR);
            place(level, PATH.east(x).below(), x % 5 == 0 ? Blocks.SEA_LANTERN : Blocks.POLISHED_DEEPSLATE);
        }
        place(level, PATH.below(), Blocks.LODESTONE);
        close(p);
        camera(p, BASE.north(), 5, 153, 15, 2);
    }
    private void walk(ServerPlayer p, BlockPos start, float yaw) {
        p.closeContainer();
        p.setGameMode(GameType.SURVIVAL);
        p.connection.teleport(start.getX() + .5, start.getY(), start.getZ() + .5, yaw, 5);
    }
    private void away(ServerPlayer p, ServerLevel level) {
        var end = level.getServer().getLevel(Level.END);
        for (int i = -3; i <= 3; i++) for (int j = -4; j <= 4; j++)
            place(end, OUTPOST.offset(i, -1, j), i == 0 && j == 0 ? Blocks.SEA_LANTERN : Blocks.PURPUR_BLOCK);
        p.teleport(new TeleportTransition(end, OUTPOST.getBottomCenter(), Vec3.ZERO, 46, 19, TeleportTransition.DO_NOTHING));
    }
    @Override protected void enter(View v, ServerPlayer p, ServerLevel level) {
        shot = false;
        if (v == View.RESCUE || v == View.RETURN) {
            // A dimension transfer can unload the old block entity. Inspect the one actually in the world.
            var live = (ReconstructionChamber) level.getBlockEntity(BASE);
            unloaded |= live != chamber;
            System.out.println("Reconnected " + v + " replaced=" + unloaded + " echo=" + live.stored()
                    + " rescued=" + live.rescues() + " power=" + PhaseDrive.charge(p.getItemBySlot(EquipmentSlot.CHEST)));
            chamber = live;
            plate = p.getItemBySlot(EquipmentSlot.CHEST);
            battery = chamber.plan().scan(level, p.getUUID()).port(FE_INLET);
        }
        switch (v) {
            case DOCK -> setup(p, level);
            case FRAME -> camera(p, BASE.north(), 4.1, 180, 7, 1.96);
            case BASELINE, READY, MIND, REFILL -> stand(p, BASE);
            case WRITING -> {
                check(chamber.wearsLinkedSuit(p), "paired by menu");
                close(p);
                check(input.supply(new ItemStack(ModItems.ECHO_MATRIX.get(), 3)), "feed");
            }
            case DISPLAY -> camera(p, BASE.north(), 2.55, 180, 0, 1.88);
            case SUIT -> walk(p, BASE.east(4).south(3), 0);
            case BRACELET -> {
                walk(p, PATH, -90);
                p.setItemInHand(InteractionHand.MAIN_HAND, wrist);
                var hit = new BlockHitResult(PATH.below().getCenter(), Direction.UP, PATH.below(), false);
                check(wrist.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit)).consumesAction(), "mark");
            }
            case MARK -> check(PhaseDrive.charge(wrist) == 31 && p.distanceToSqr(PATH.getCenter()) > 64, "bracer blink");
            case TRAINING -> {
                check(PhaseDrive.charge(wrist) == 29 && p.blockPosition().equals(PATH), "return to lodestone");
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.giveExperienceLevels(11);
            }
            case EXPEDITION -> {
                p.closeContainer();
                p.setGameMode(GameType.SURVIVAL);
                away(p, level);
            }
            case RESCUE -> {
                check(PhaseDrive.charge(plate) == 116 && chamber.stored() == 3, "manual kept rescue reserve");
                PhaseDrive.charge(plate, 0);
                away(p, level);
            }
            case RETURN -> {
                check(p.isAlive() && p.level().dimension() == Level.OVERWORLD && p.blockPosition().equals(chamber.landing()), "rescued");
                check(p.getInventory().countItem(Items.EMERALD) == 7 && p.experienceLevel == 11, "preserved");
                check(chamber.stored() == 2 && chamber.rescues() == 1 && PhaseDrive.charge(plate) == 0, "paid once");
            }
            case CODEX, LAB -> {
                stand(p, BASE);
                QuantumGuidebookMenu.open(p, v == View.CODEX ? "quantum_chestplate" : "reconstruction_chamber");
            }
            default -> {}
        }
    }
    @Override protected void tick(View v, ServerPlayer p, ServerLevel level) {
        if (level.dimension() == Level.OVERWORLD && !chamber.isRemoved()) battery.receiveEnergy(512);
        if (age == 8 && (v == View.BASELINE || v == View.READY || v == View.MIND || v == View.REFILL)) click(p, BASE);
        if (v == View.DOCK) camera(p, BASE.north(), 5.3, 140 + age * .4f, 16, 2);
        if (v == View.WRITING) camera(p, BASE.north(), 4.8, 156 + age * .31f, 10, 2.1);
        if (v == View.DISPLAY) camera(p, BASE.north(), 2.72, 185 - age * .16f, 0, 1.95);
        if (v == View.SUIT) p.connection.teleport(BASE.getX() + 4.5, BASE.getY(), BASE.getZ() + 3.5, age * 3.8f, 4);
        if (v == View.TRAINING && age >= 67 && (age - 67) % 45 == 0 && jumps < 8) {
            p.setYRot(jumps % 2 == 0 ? -90 : 90);
            p.setXRot(5);
            check(PhaseDrive.jump(p, false), "train by moving " + jumps);
            jumps++;
        }
        if (v == View.RESCUE && age == 44) {
            check(p.level().dimension() == Level.END, "End before rescue");
            p.setHealth(2);
            p.hurtServer(level, p.damageSources().magic(), 1000);
            check(p.getHealth() == p.getMaxHealth() && p.isAlive(), "cancelled only after move");
            rescued++;
        }
        shot = switch (v) {
            case DOCK -> age > 52;
            case FRAME -> age > 20;
            case BASELINE -> age > 39 && chamber.curve().percent() == 65;
            case TUNED -> age > 23 && chamber.curve().percent() == 91;
            case COLD -> age > 24 && chamber.curve().percent() == 100;
            case LINK -> age >= 20;
            case PAIR -> age > 23 && chamber.wearsLinkedSuit(p);
            case WRITING -> age > 104;
            case DISPLAY -> age > 93;
            case READY -> age > 36 && chamber.stored() == 3;
            case SUIT -> age > 89 && p.getArmorValue() == 20;
            case BRACELET -> age > 26;
            case JUMP -> age > 22 && PhaseDrive.charge(wrist) == 31;
            case MARK -> age > 14;
            case BACK -> age > 28 && p.blockPosition().equals(PATH);
            case TRAINING -> jumps == 8 && SuitMind.read(p).range() == 80;
            case MIND -> age > 50;
            case EXPEDITION -> age > 69;
            case RECALL -> age > 36 && level.dimension() == Level.OVERWORLD && p.blockPosition().equals(chamber.landing());
            case RESCUE -> age > 76 && rescued == 1 && level.dimension() == Level.OVERWORLD;
            case RETURN -> age > 33;
            case REFILL -> age > 47 && PhaseDrive.charge(plate) == 128;
            default -> age > 27;
        };
        check(age < 660, "wait " + chamber.statusDetail().getString() + " " + p.blockPosition() + " " + PhaseDrive.charge(plate));
    }
    private int stage;
    @Override protected boolean interact(View v, Minecraft game) {
        game.options.setCameraType(v == View.SUIT || v == View.RETURN ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        if (v == View.CODEX) return game.screen instanceof br.com.quantumindustries.client.QuantumGuidebookScreen;
        if (v == View.LAB) return LabScene.tap(game, 438, 87);
        if (v == View.PEAK) {
            for (int i = 0; i < 4; i++) LabScene.tap(game, 360, 221);
            return LabScene.tap(game, 417, 221);
        }
        if (v == View.JUMP || v == View.BACK || v == View.RECALL) {
            if (game.screen != null) return false;
            ClientPacketDistributor.sendToServer(new PhaseAction(v != View.JUMP));
            return true;
        }
        if (v == View.RESCUE || v == View.BRACELET || v == View.MARK || v == View.RETURN || !screen(v)) return game.screen == null;
        if (!(game.screen instanceof FacilityScreen)) return false;
        switch (v) {
            case TUNED -> { for (int i = 0; i < 4; i++) press(game, "curve.raise"); }
            case COLD -> press(game, "curve.cooling");
            case LINK -> press(game, "echo.tab");
            case PAIR -> press(game, "echo.pair");
            case MIND, REFILL -> {
                if (stage++ == 0) { press(game, "echo.tab"); return false; }
                if (stage < 6) return false;
                press(game, v == View.MIND ? "echo.mind" : "echo.recharge");
                stage = 0;
            }
            default -> {}
        }
        return true;
    }
}
