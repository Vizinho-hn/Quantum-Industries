package br.com.quantumindustries.qa;

import br.com.quantumindustries.item.personal.IndustrialSuitArmor.Kind;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Pictures of the diving suit, the reactor suit and the exoskeleton on both skins, alone, in the hand and in the inventory. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class SuitsPreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.suitsPreview");
    private static final double X = 8.5, Y = 100, Z = 8.5;

    private enum Scene { FULL, SLIM, PIECES, STANDS, WALK, HAND, INVENTORY, NIGHT }
    private record Shot(String name, Scene scene, Kind kind, float yaw) {}
    private static final Shot[] SHOTS = {
        new Shot("scuba-front", Scene.FULL, Kind.SCUBA, 30), new Shot("scuba-back", Scene.FULL, Kind.SCUBA, 210),
        new Shot("hazmat-front", Scene.FULL, Kind.HAZMAT, 30), new Shot("hazmat-back", Scene.FULL, Kind.HAZMAT, 210),
        new Shot("exoskeleton-front", Scene.FULL, Kind.EXOSKELETON, 30), new Shot("exoskeleton-back", Scene.FULL, Kind.EXOSKELETON, 210),
        new Shot("cryo-front", Scene.FULL, Kind.CRYO, 30), new Shot("cryo-back", Scene.FULL, Kind.CRYO, 210),
        new Shot("slim", Scene.SLIM, null, 20), new Shot("slim-back", Scene.SLIM, null, 200),
        new Shot("pieces-scuba", Scene.PIECES, Kind.SCUBA, 20), new Shot("pieces-hazmat", Scene.PIECES, Kind.HAZMAT, 20),
        new Shot("pieces-exoskeleton", Scene.PIECES, Kind.EXOSKELETON, 20), new Shot("pieces-cryo", Scene.PIECES, Kind.CRYO, 20),
        new Shot("stands", Scene.STANDS, null, 20), new Shot("night", Scene.NIGHT, null, 200),
        new Shot("walk-scuba", Scene.WALK, Kind.SCUBA, 0), new Shot("walk-hazmat", Scene.WALK, Kind.HAZMAT, 0),
        new Shot("walk-exoskeleton", Scene.WALK, Kind.EXOSKELETON, 0), new Shot("walk-cryo", Scene.WALK, Kind.CRYO, 0),
        new Shot("hand-scuba", Scene.HAND, Kind.SCUBA, 0), new Shot("hand-hazmat", Scene.HAND, Kind.HAZMAT, 0),
        new Shot("hand-exoskeleton", Scene.HAND, Kind.EXOSKELETON, 0), new Shot("hand-cryo", Scene.HAND, Kind.CRYO, 0),
        new Shot("inventory", Scene.INVENTORY, Kind.CRYO, 0),
    };
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final String[] NAMES = {"helmet", "chestplate", "leggings", "boots"};

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static int ticks, frames;
    private static boolean saving;

    private static ItemStack item(Kind kind, int piece) {
        var id = Identifier.fromNamespaceAndPath("quantumindustries", kind.id + "_" + NAMES[piece]);
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id).orElseThrow());
    }

    private static void wear(LivingEntity actor, Kind kind, int mask) {
        for (int i = 0; i < 4; i++) actor.setItemSlot(SLOTS[i], kind != null && (mask >> i & 1) != 0 ? item(kind, i) : ItemStack.EMPTY);
    }

    private static void mannequin(ServerPlayer player, double x, float yaw, Kind kind, int mask, boolean slim) {
        var model = new Mannequin(EntityType.MANNEQUIN, player.level());
        var profile = new JsonObject();
        profile.addProperty("texture", slim ? "minecraft:entity/player/slim/alex" : "minecraft:entity/player/wide/steve");
        profile.addProperty("model", slim ? "slim" : "wide");
        model.setComponent(DataComponents.PROFILE, ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, profile).getOrThrow());
        show(player, model, x, yaw, kind, mask);
    }

    private static void show(ServerPlayer player, LivingEntity actor, double x, float yaw, Kind kind, int mask) {
        actor.snapTo(X + x, Y, Z, yaw, 0);
        actor.setYHeadRot(yaw);
        actor.setYBodyRot(yaw);
        wear(actor, kind, mask);
        player.level().addFreshEntity(actor);
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ON || !ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (++ticks == 1) {
            run(player, "time set noon");
            run(player, "weather clear");
            FurnacePreview.stand(player);
            player.getInventory().clearContent();
        }
        if (ticks < 30) return;
        if (applied != requested) {
            age = 0;
            build(SHOTS[requested], player);
            applied = requested;
        }
        age++;
    }

    private static void run(ServerPlayer player, String command) {
        var server = player.level().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }

    private static void build(Shot shot, ServerPlayer player) {
        var level = player.level();
        FurnacePreview.clear(level);
        for (var old : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(30)))
            if (!(old instanceof ServerPlayer)) old.discard();
        if (shot.scene() == Scene.NIGHT) run(player, "time set midnight");
        else if (shot.scene() == Scene.WALK) run(player, "time set noon");
        boolean self = shot.scene() == Scene.WALK || shot.scene() == Scene.HAND || shot.scene() == Scene.INVENTORY;
        wear(player, self ? shot.kind() : null, 15);
        var kinds = Kind.values();
        switch (shot.scene()) {
            case FULL -> mannequin(player, 0, shot.yaw(), shot.kind(), 15, false);
            case SLIM, NIGHT -> { for (int i = 0; i < kinds.length; i++) mannequin(player, 2.1 - i * 1.4, shot.yaw(), kinds[i], 15, shot.scene() == Scene.SLIM); }
            case PIECES -> { for (int i = 0; i < 4; i++) mannequin(player, 1.8 - i * 1.2, shot.yaw(), shot.kind(), 1 << i, i % 2 == 1); }
            case STANDS -> {
                for (int i = 0; i < kinds.length; i++) show(player, new ArmorStand(EntityType.ARMOR_STAND, level), 3.2 - i, shot.yaw(), kinds[i], 15);
                for (int i = 0; i < kinds.length; i++) {
                    Mob zombie = new net.minecraft.world.entity.monster.zombie.Zombie(EntityType.ZOMBIE, level);
                    zombie.setNoAi(true);
                    show(player, zombie, -0.8 - i, shot.yaw(), kinds[i], 15);
                }
            }
            default -> { }
        }
        if (shot.scene() == Scene.INVENTORY) {
            player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            for (int k = 0; k < kinds.length; k++) for (int i = 0; i < 4; i++) player.getInventory().setItem(9 + k * 9 + i, item(kinds[k], i));
        }
        double far = shot.scene() == Scene.FULL ? 2.6 : self ? 3 : 5;
        player.getAbilities().flying = !self;
        player.onUpdateAbilities();
        // The camera stands in front of the models, which face north.
        player.connection.teleport(X, self ? Y : Y - .25, Z + (self ? -4 : far), self ? 0 : 180, self ? 0 : 8);
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!ON) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        var shot = SHOTS[requested];
        if (captured) {
            saving = captured = false;
            frames = 0;
            game.options.keyUp.setDown(false);
            if (requested == SHOTS.length - 1) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"), "PASS " + SHOTS.length + " views");
                game.stop();
            } else requested++;
            return;
        }
        boolean walk = shot.scene() == Scene.WALK, hand = shot.scene() == Scene.HAND;
        game.options.fov().set(shot.scene() == Scene.FULL ? 50 : hand ? 70 : 50);
        game.options.setCameraType(walk ? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
        game.options.keyUp.setDown(walk && age > 40);
        if (shot.scene() == Scene.INVENTORY && frames == 15) game.setScreen(new InventoryScreen(game.player));
        // The hand is part of the interface.
        game.options.hideGui = !hand && shot.scene() != Scene.INVENTORY;
        if (!saving && !walk) {
            game.player.setYRot(shot.scene() == Scene.HAND || shot.scene() == Scene.INVENTORY ? 0 : 180);
            game.player.setXRot(shot.scene() == Scene.HAND ? 0 : shot.scene() == Scene.FULL ? 9 : 8);
        }
        if (++frames > 900) throw new AssertionError("Timed out at " + shot.name());
        if (saving || age < (walk ? 50 : 40) || frames < (requested == 0 ? 100 : 30)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, shot.name() + ".png", game.getMainRenderTarget(), 1, message -> captured = true);
    }
}
