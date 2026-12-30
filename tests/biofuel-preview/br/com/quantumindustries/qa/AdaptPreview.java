package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.component.ResolvableProfile;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.CustomData;
import br.com.quantumindustries.item.personal.SuitAdaptation;
import br.com.quantumindustries.item.personal.SuitAdaptation.Need;
import br.com.quantumindustries.item.personal.SuitAdaptation.Piece;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** The four looks side by side, then the real player in water, in lava and hit by a zombie. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class AdaptPreview extends FactoryScene<AdaptPreview.Shot> {
    enum Shot { LOOKS, LOOKS_BACK, LIFT, LIFT_BACK, WATER_BACK, SHIFT, PIECES, PIECES_BACK, NORMAL, CAMO, CAMO_HAND, AMBUSH, AMBUSH_HAND, CAMO_FLY, CAMO_FLY_BACK, CAMO_THRUST, SHOWN, WATER, SWIM, WATER_HAND, HEAT, HEAT_BACK, SHIELD, SHIELD_HAND, HOVER, HOVER_BACK, THRUST, THRUST_BACK, THRUST_HAND, LANDED, END }
    private static final AdaptPreview RUN = "adapt".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new AdaptPreview() : null;
    private static final BlockPos SITE = ORIGIN.above(24), POOL = SITE.south(9);
    private final Mannequin[] models = new Mannequin[4];
    private volatile Shot view;
    private volatile int elapsed;
    private AdaptPreview() { super(Shot.values()); }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception { if (RUN != null) RUN.client(); }
    @SubscribeEvent public static void keys(ClientTickEvent.Pre event) {
        var game = Minecraft.getInstance();
        if (RUN == null || game.player == null) return;
        game.options.keyUp.setDown(RUN.view == Shot.SWIM || RUN.fast());
        game.options.keySprint.setDown(RUN.view == Shot.SWIM || RUN.fast());
    }
    private boolean fast() { return view == Shot.THRUST || view == Shot.THRUST_BACK || view == Shot.THRUST_HAND || view == Shot.CAMO_THRUST; }
    private boolean aloft() { return fast() || view == Shot.CAMO_FLY || view == Shot.CAMO_FLY_BACK || view == Shot.HOVER || view == Shot.HOVER_BACK; }
    @Override protected int duration(Shot v) {
        return switch (v) { case SHIFT -> 5; case SHIELD, SHIELD_HAND -> 9; case SWIM -> 14; case THRUST, THRUST_BACK, THRUST_HAND, CAMO_THRUST -> 16; default -> 30; };
    }
    @Override protected String result() { return "Four looks, water, lava and shield on the real player"; }

    private static ItemStack plate(int need) {
        var plate = new ItemStack(ModItems.QUANTUM_CHESTPLATE.get());
        CustomData.update(DataComponents.CUSTOM_DATA, plate, tag -> {
            tag.putInt("suit_water", 60);
            tag.putInt("suit_heat", 30);
            tag.putInt("suit_flight", 100);
            if (need > 0) tag.putInt("suit_need", need);
        });
        return plate;
    }
    private static void wear(LivingEntity actor, ItemStack plate) {
        actor.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.QUANTUM_HELMET.get()));
        actor.setItemSlot(EquipmentSlot.CHEST, plate);
        actor.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.QUANTUM_LEGGINGS.get()));
        actor.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.QUANTUM_BOOTS.get()));
    }
    private void display(ServerLevel level, float yaw) {
        for (int i = 0; i < 4; i++) {
            if (models[i] == null) {
                var profile = new JsonObject();
                profile.addProperty("texture", "minecraft:entity/player/wide/steve");
                profile.addProperty("model", PlayerModelType.WIDE.getSerializedName());
                models[i] = new Mannequin(EntityType.MANNEQUIN, level);
                models[i].setComponent(DataComponents.PROFILE, ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, profile).getOrThrow());
                level.addFreshEntity(models[i]);
            }
            models[i].snapTo(SITE.getX() + .5 + (i - 1.5) * 1.15, SITE.getY(), SITE.getZ() + .5, yaw, 0);
            models[i].setYHeadRot(yaw);
            models[i].setYBodyRot(yaw);
            wear(models[i], plate(i % 3));
        }
    }
    private net.minecraft.world.entity.Mob hunter;
    private static void camo(LivingEntity actor, Need need, SuitAdaptation.Lift lift, Piece... pieces) {
        CustomData.update(DataComponents.CUSTOM_DATA, actor.getItemBySlot(EquipmentSlot.CHEST), tag -> {
            tag.putInt("suit_camouflage", 1);
            tag.putInt("suit_need", need.ordinal());
            tag.putInt("suit_lift", lift.ordinal());
            int mask = 0;
            for (var piece : pieces) mask |= 1 << piece.ordinal();
            tag.putInt("suit_pieces", mask);
        });
    }
    private void pulse(ServerLevel level) {
        CustomData.update(DataComponents.CUSTOM_DATA, models[3].getItemBySlot(EquipmentSlot.CHEST), tag -> {
            tag.putString("nano_effect", "BARRIER");
            tag.putLong("nano_pulse", level.getGameTime() + 1);
        });
    }
    private static void stand(ServerPlayer p, BlockPos at, float yaw, float pitch) {
        p.setGameMode(GameType.SURVIVAL);
        p.connection.teleport(at.getX() + .5, at.getY(), at.getZ() + .5, yaw, pitch);
    }
    private Need active(ServerPlayer p) { return SuitAdaptation.active(p.getItemBySlot(EquipmentSlot.CHEST)); }

    @Override protected void enter(Shot v, ServerPlayer p, ServerLevel level) {
        elapsed = 0;
        view = v;
        switch (v) {
            case LOOKS -> {
                new FactoryHall(level, SITE).build(11, 18);
                for (int x = -8; x <= 8; x++) for (int z = -6; z <= 14; z++) place(level, SITE.offset(x, -1, z), Blocks.POLISHED_ANDESITE);
                for (int x = -8; x <= 8; x++) for (int y = 0; y <= 5; y++) place(level, SITE.offset(x, y, -7),
                        Math.abs(x) == 5 && y < 5 ? Blocks.SEA_LANTERN : Blocks.DEEPSLATE_TILES);
                display(level, 0);
                camera(p, SITE, 3.1, 180, 2, 1);
            }
            case LOOKS_BACK -> display(level, 180);
            case LIFT, LIFT_BACK -> {
                display(level, v == Shot.LIFT ? 60 : 140);
                for (int i = 0; i < 4; i++) {
                    int lift = i == 0 ? 1 : 2;
                    models[i].setNoGravity(true);
                    if (i == 1 || i == 3) { models[i].snapTo(SITE.getX(), SITE.getY() + 40, SITE.getZ()); continue; }
                    models[i].setPos(SITE.getX() + .5 + (i == 0 ? -1.1 : 1.1), SITE.getY() + .8, SITE.getZ() + .5);
                    CustomData.update(DataComponents.CUSTOM_DATA, models[i].getItemBySlot(EquipmentSlot.CHEST), tag -> {
                        tag.putInt("suit_need", 3);
                        tag.putInt("suit_lift", lift);
                    });
                }
                camera(p, SITE.above(), 2.7, 180, 2, 1);
            }
            case WATER_BACK -> {
                display(level, 150);
                camera(p, SITE.west(), 1.9, 180, 4, .9);
            }
            case PIECES, PIECES_BACK -> {
                display(level, v == Shot.PIECES ? 0 : 180);
                for (var model : models) wear(model, plate(0));
                camo(models[0], Need.FLIGHT, SuitAdaptation.Lift.FIELD, Piece.CORE, Piece.BOOTS);
                camo(models[1], Need.WATER, SuitAdaptation.Lift.NONE, Piece.HELMET, Piece.TANKS, Piece.BOOTS, Piece.FINS);
                camo(models[2], Need.NONE, SuitAdaptation.Lift.NONE, Piece.CHEST);
                camo(models[3], Need.NONE, SuitAdaptation.Lift.NONE, Piece.RIGHT_GAUNTLET);
                camera(p, SITE, 3.1, 180, 2, 1);
            }
            case CAMO -> SuitAdaptation.camouflage(p);
            case AMBUSH -> {
                var husk = EntityType.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                husk.setPos(p.position().add(-3, 0, 1));
                husk.setNoAi(true);
                husk.setTarget(p);
                level.addFreshEntity(husk);
                hunter = husk;
            }
            case SHOWN -> {
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                stand(p, SITE, 0, 5);
                SuitAdaptation.camouflage(p);
            }
            case SHIFT -> {
                for (int i = 0; i < 4; i++) wear(models[i], plate(i == 0 ? 1 : i == 1 ? 2 : 0));
                camera(p, SITE, 3.1, 180, 2, 1);
            }
            case NORMAL -> {
                for (var model : models) model.discard();
                p.setGameMode(GameType.SURVIVAL);
                wear(p, plate(0));
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.NANITE_CELL.get()));
                check(NaniteSwarm.load(p, InteractionHand.MAIN_HAND), "capsule");
                stand(p, SITE, 0, 5);
            }
            case WATER -> {
                // A glass tank, so the camera also sees the player from inside the water.
                for (int x = -5; x <= 5; x++) for (int y = -1; y <= 5; y++) for (int z = -5; z <= 5; z++) {
                    boolean wall = Math.abs(x) == 5 || Math.abs(z) == 5 || y == -1;
                    place(level, POOL.offset(x, y, z), y == -1 && (x + z) % 4 == 0 ? Blocks.SEA_LANTERN : wall ? Blocks.PRISMARINE_BRICKS : Blocks.WATER);
                }
                stand(p, POOL.north(), 0, 5);
            }
            case SWIM -> stand(p, POOL.north(3).above(2), 0, 0);
            case WATER_HAND -> stand(p, POOL.above(), 0, 5);
            case HEAT -> {
                for (int x = -5; x <= 5; x++) for (int y = -1; y <= 5; y++) for (int z = -5; z <= 5; z++)
                    place(level, POOL.offset(x, y, z), y >= 0 && Math.abs(x) < 5 && Math.abs(z) < 5 ? Blocks.AIR : Blocks.BLACKSTONE);
                for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) level.setBlock(POOL.offset(x, 0, z), Blocks.LAVA.defaultBlockState(), 2);
                stand(p, POOL.north(), 0, 5);
            }
            case SHIELD -> {
                check(p.getHealth() == p.getMaxHealth(), "health in lava " + p.getHealth());
                stand(p, SITE, 0, 5);
            }
            case HOVER, HOVER_BACK, CAMO_FLY, CAMO_FLY_BACK -> {
                hunter.discard();
                stand(p, SITE.south(2).above(2), 0, 5);
                start = null;
            }
            case THRUST, THRUST_BACK, THRUST_HAND, CAMO_THRUST -> {
                // The hall is short, so the thrusters run above it.
                stand(p, SITE.above(60).north(20), 0, v == Shot.THRUST_HAND ? 10 : 0);
                start = p.position();
            }
            case LANDED -> {
                System.out.println("SUIT_SPEED blocks=" + p.position().distanceTo(start));
                p.getAbilities().flying = false;
                p.onUpdateAbilities();
                stand(p, SITE.above(14), 0, 5);
                p.fallDistance = 0;
            }
            default -> { }
        }
    }
    private net.minecraft.world.phys.Vec3 start;
    @Override protected void tick(Shot v, ServerPlayer p, ServerLevel level) {
        elapsed = age;
        if ((v == Shot.AMBUSH || v == Shot.AMBUSH_HAND) && age == 22) {
            CustomData.update(DataComponents.CUSTOM_DATA, p.getItemBySlot(EquipmentSlot.CHEST), tag -> tag.remove("nano_shield"));
            p.hurtServer(level, p.damageSources().mobAttack(hunter), 8);
            check(p.getHealth() == p.getMaxHealth(), "guard");
        }
        // The shield is short, so it is renewed for the photograph.
        if ((v == Shot.LOOKS || v == Shot.LOOKS_BACK) && age % 6 == 0) pulse(level);
        if ((v == Shot.SHIELD || v == Shot.SHIELD_HAND) && age == 2) {
            CustomData.update(DataComponents.CUSTOM_DATA, p.getItemBySlot(EquipmentSlot.CHEST), tag -> tag.remove("nano_shield"));
            var zombie = EntityType.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            zombie.setPos(p.position().add(0, 0, 2));
            int before = NaniteSwarm.read(p.getItemBySlot(EquipmentSlot.CHEST)).units();
            p.hurtServer(level, p.damageSources().mobAttack(zombie), 8);
            check(NaniteSwarm.read(p.getItemBySlot(EquipmentSlot.CHEST)).units() == before - 4 && p.getHealth() == p.getMaxHealth(), "shield");
        }
        if (aloft() && age == 1) {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
        if (v == Shot.LANDED && age == 28) check(p.onGround() && p.getHealth() == p.getMaxHealth(), "landing " + p.position() + " " + p.getHealth());
        if (age != 12) return;
        switch (v) {
            case CAMO, CAMO_HAND -> check(SuitAdaptation.hidden(p.getItemBySlot(EquipmentSlot.CHEST)), "camouflage");
            case AMBUSH, AMBUSH_HAND -> check(SuitAdaptation.pieces(p.getItemBySlot(EquipmentSlot.CHEST)) == 1 << Piece.RIGHT_GAUNTLET.ordinal(), "gauntlet");
            case CAMO_FLY, CAMO_FLY_BACK -> check(SuitAdaptation.wears(p.getItemBySlot(EquipmentSlot.CHEST), Piece.CORE)
                    && !SuitAdaptation.wears(p.getItemBySlot(EquipmentSlot.CHEST), Piece.HELMET), "core and boots");
            case CAMO_THRUST -> check(SuitAdaptation.wears(p.getItemBySlot(EquipmentSlot.CHEST), Piece.LEFT_GAUNTLET), "gauntlets for the thrusters");
            case SHOWN -> check(SuitAdaptation.pieces(p.getItemBySlot(EquipmentSlot.CHEST)) == SuitAdaptation.WHOLE, "assembled");
            case NORMAL -> check(active(p) == Need.NONE, "dry");
            case WATER, SWIM, WATER_HAND -> check(active(p) == Need.WATER && p.getAirSupply() == p.getMaxAirSupply(), "diving");
            case HEAT, HEAT_BACK -> check(active(p) == Need.HEAT, "heat");
            case HOVER, HOVER_BACK -> check(p.getAbilities().flying && SuitAdaptation.lift(p.getItemBySlot(EquipmentSlot.CHEST)) == SuitAdaptation.Lift.FIELD, "hover");
            case THRUST, THRUST_BACK, THRUST_HAND -> check(SuitAdaptation.lift(p.getItemBySlot(EquipmentSlot.CHEST)) == SuitAdaptation.Lift.THRUST, "thrust");
            default -> { }
        }
        System.out.println("SUIT_ADAPT " + v + " active=" + active(p) + " water=" + SuitAdaptation.reserve(p.getItemBySlot(EquipmentSlot.CHEST), Need.WATER)
                + " heat=" + SuitAdaptation.reserve(p.getItemBySlot(EquipmentSlot.CHEST), Need.HEAT) + " flight=" + SuitAdaptation.reserve(p.getItemBySlot(EquipmentSlot.CHEST), Need.FLIGHT) + " pos=" + p.position() + " health=" + p.getHealth());
    }
    @Override protected boolean screen(Shot v) { return v == Shot.WATER_HAND || v == Shot.SHIELD_HAND || v == Shot.THRUST_HAND || v == Shot.CAMO_HAND || v == Shot.AMBUSH_HAND; }
    @Override protected boolean interact(Shot v, Minecraft game) {
        game.options.setCameraType(switch (v) {
            case NORMAL, CAMO, AMBUSH, CAMO_FLY, SHOWN, WATER, SWIM, HEAT, SHIELD, HOVER, THRUST, LANDED -> CameraType.THIRD_PERSON_FRONT;
            case HEAT_BACK, CAMO_FLY_BACK, CAMO_THRUST, HOVER_BACK, THRUST_BACK -> CameraType.THIRD_PERSON_BACK;
            default -> CameraType.FIRST_PERSON;
        });
        return true;
    }
}
