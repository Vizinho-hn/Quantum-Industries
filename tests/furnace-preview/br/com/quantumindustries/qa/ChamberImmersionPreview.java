package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.Cabinet;
import br.com.quantumindustries.facility.Facility;
import br.com.quantumindustries.facility.HatchBlock;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.nio.file.Files;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** In-game QA shots of Chamber 1A, the 5-piece dilution refrigerator (1b) and Cryogenic Suit 2A. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class ChamberImmersionPreview {
    private static final boolean ON = Boolean.getBoolean("quantumindustries.chamberPreview");
    private static final BlockPos BASE = new BlockPos(8, 100, 8);

    private enum Shot {
        EMPTY("camara-vazia"),
        HATCH("camara-escotilha"),
        ASSEMBLING("camara-montando"),
        FLOODED("camara-cheia"),
        FRONT("camara-frente"),
        BACK("camara-costas"),
        SUPER("camara-supercondutora"),
        INSIDE("camara-dentro"),
        SIZES("camara-tamanhos"),
        OLD_SAVE("camara-antiga"),
        SUIT_FRONT("traje-frente"),
        SUIT_BACK("traje-costas"),
        ITEMS("traje-itens");

        final String file;
        Shot(String file) { this.file = file; }
    }

    private static volatile boolean ready, captured;
    private static volatile int requested, applied = -1, age;
    private static volatile float camYaw, camPitch;
    private static int ticks, frames;
    private static boolean saving, compact;

    private static void run(ServerPlayer player, String cmd) {
        var server = player.level().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), cmd);
    }

    private static void clearArea(ServerLevel level) {
        for (int x = -18; x <= 38; x++) for (int z = -12; z <= 38; z++) {
            for (int y = 99; y <= 114; y++) {
                var p = new BlockPos(x, y, z);
                var block = y == 99 ? ((Math.abs(x) + Math.abs(z)) % 2 == 0 ? Blocks.DEEPSLATE_TILES : Blocks.POLISHED_DEEPSLATE) : Blocks.AIR;
                level.setBlock(p, block.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class,
                new net.minecraft.world.phys.AABB(-20, 96, -15, 40, 120, 40)))
            if (!(e instanceof ServerPlayer)) e.discard();
    }

    private static void equipCryo(LivingEntity actor) {
        actor.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ModItems.CRYO_HELMET.get()));
        actor.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ModItems.CRYO_CHESTPLATE.get()));
        actor.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ModItems.CRYO_LEGGINGS.get()));
        actor.setItemSlot(EquipmentSlot.FEET, new ItemStack(ModItems.CRYO_BOOTS.get()));
    }

    private static void clearArmor(LivingEntity actor) {
        for (var s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            actor.setItemSlot(s, ItemStack.EMPTY);
    }

    private static void mannequin(ServerLevel level, double x, double y, double z, float yaw, boolean cryo, ItemStack hand) {
        var m = new Mannequin(EntityType.MANNEQUIN, level);
        var profile = new JsonObject();
        profile.addProperty("texture", "minecraft:entity/player/wide/steve");
        profile.addProperty("model", "wide");
        m.setComponent(DataComponents.PROFILE, ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, profile).getOrThrow());
        m.snapTo(x, y, z, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        if (cryo) equipCryo(m);
        if (!hand.isEmpty()) m.setItemSlot(EquipmentSlot.MAINHAND, hand);
        level.addFreshEntity(m);
    }

    private static Cabinet buildChamber(ServerPlayer player, ServerLevel level, BlockPos pos, int tier, int stage,
            boolean superconducting, boolean flooded) {
        player.setGameMode(GameType.CREATIVE);
        level.setBlockAndUpdate(pos, ModBlocks.CABINET_CONSOLE.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        var rack = (Cabinet) level.getBlockEntity(pos);
        player.connection.teleport(pos.getX() + 0.5, pos.getY(), pos.getZ() + 2.5, 180, 0);
        if (compact) {
            var registries = level.registryAccess();
            var old = rack.saveWithoutMetadata(registries);
            old.remove("margin");
            rack.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, registries, old));
        }
        rack.bind(player);
        for (int i = 0; i < tier; i++) rack.command(player, Facility.Action.LARGER);
        for (int layer = 0; layer < rack.plan().height(); layer++) {
            rack.plan().build(player, layer, false, 512);
            rack.plan().build(player, layer, true, 512);
        }
        var report = rack.plan().scan(level, player.getUUID());
        var power = report.port(HatchBlock.Type.FE_INLET);
        var tank = report.port(HatchBlock.Type.CRYOGENIC_INLET);
        if (power != null) power.receiveEnergy(10000);
        if (tank != null) tank.supply(new ItemStack(ModItems.NITROGEN_CYLINDER.get(), 4));
        var cpu = rack.computer();
        if (cpu != null) cpu.receiveEnergy(10000);
        if (flooded) {
            rack.command(player, Facility.Action.START);
            var regs = level.registryAccess();
            var tag = rack.saveWithoutMetadata(regs);
            tag.putInt("assembly", stage);
            tag.putBoolean("superconducting", superconducting);
            tag.putBoolean("enabled", true);
            tag.putBoolean("bath_primed", true);
            tag.putInt("preparation", 26);
            rack.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, regs, tag));
        } else {
            var regs = level.registryAccess();
            var tag = rack.saveWithoutMetadata(regs);
            tag.putInt("assembly", stage);
            tag.putBoolean("superconducting", superconducting);
            tag.putBoolean("enabled", false);
            tag.putBoolean("bath_primed", false);
            tag.putInt("preparation", 0);
            rack.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, regs, tag));
        }
        rack.setChanged();
        rack.tick();
        level.sendBlockUpdated(pos, rack.getBlockState(), rack.getBlockState(), Block.UPDATE_ALL);
        return rack;
    }

    private static void aim(ServerPlayer player, double cx, double cy, double cz, double tx, double ty, double tz) {
        double dx = tx - cx, dy = ty - cy, dz = tz - cz;
        double dist = Math.hypot(dx, dz);
        camYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        camPitch = (float) -Math.toDegrees(Math.atan2(dy, dist));
        player.setGameMode(GameType.SPECTATOR);
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
        // Teleport sets feet position; subtract eye height so the camera lands exactly at (cx, cy, cz).
        player.connection.teleport(cx, cy - player.getEyeHeight(), cz, camYaw, camPitch);
        player.setYRot(camYaw);
        player.setXRot(camPitch);
    }

    private static void build(Shot shot, ServerPlayer player) {
        var level = player.level();
        clearArea(level);
        clearArmor(player);
        player.getInventory().clearContent();
        run(player, "time set noon");
        run(player, "weather clear");

        switch (shot) {
            case EMPTY -> {
                buildChamber(player, level, BASE, 0, 0, false, false);
                aim(player, 15.2, 106.2, 17.6, 8.5, 103.2, 6.0);
            }
            case HATCH -> {
                buildChamber(player, level, BASE, 0, 3, false, false);
                mannequin(level, 14.0, 100.0, 7.4, 125, true, new ItemStack(ModItems.CRYOSTAT_COIL.get()));
                aim(player, 20.5, 103.6, 10.6, 11.6, 102.9, 5.5);
            }
            case ASSEMBLING -> {
                buildChamber(player, level, BASE, 0, 3, false, false);
                mannequin(level, 10.6, 101.0, 6.2, 90, true, new ItemStack(ModItems.CRYOSTAT_COIL.get()));
                aim(player, 11.2, 104.0, 17.4, 8.5, 103.3, 6.0);
            }
            case FLOODED -> {
                buildChamber(player, level, BASE, 0, 5, false, true);
                mannequin(level, 6.5, 102.1, 6.4, -50, true, ItemStack.EMPTY);
                aim(player, 12.9, 106.3, 17.4, 8.5, 103.2, 6.0);
            }
            case FRONT -> {
                buildChamber(player, level, BASE, 0, 5, false, true);
                mannequin(level, 6.5, 102.1, 6.4, -50, true, ItemStack.EMPTY);
                aim(player, 8.5, 103.6, 18.2, 8.5, 103.4, 6.0);
            }
            case BACK -> {
                buildChamber(player, level, BASE, 0, 5, false, true);
                aim(player, 1.0, 107.5, -6.4, 8.5, 103.0, 5.5);
            }
            case SUPER -> {
                buildChamber(player, level, BASE, 0, 5, true, true);
                aim(player, 9.7, 104.1, 12.4, 8.5, 103.6, 6.0);
            }
            case INSIDE -> {
                buildChamber(player, level, BASE, 0, 5, false, true);
                aim(player, 6.45, 102.75, 7.35, 9.0, 103.6, 5.0);
            }
            case SIZES -> {
                buildChamber(player, level, new BlockPos(-3, 100, 8), 0, 5, false, true);
                buildChamber(player, level, new BlockPos(8, 100, 8), 1, 5, false, true);
                buildChamber(player, level, new BlockPos(21, 100, 8), 2, 5, true, true);
                aim(player, 10.5, 110.5, 35.5, 10.5, 103.2, 5.0);
            }
            case OLD_SAVE -> {
                compact = true;
                buildChamber(player, level, BASE, 0, 5, false, true);
                compact = false;
                aim(player, 13.5, 104.6, 14.6, 8.5, 102.4, 6.2);
            }
            case SUIT_FRONT -> {
                mannequin(level, 8.5, 100.0, 8.5, 24, true, ItemStack.EMPTY);
                aim(player, 8.5, 101.15, 11.8, 8.5, 100.98, 8.5);
            }
            case SUIT_BACK -> {
                mannequin(level, 8.5, 100.0, 8.5, 204, true, ItemStack.EMPTY);
                aim(player, 8.5, 101.15, 11.8, 8.5, 100.98, 8.5);
            }
            case ITEMS -> {
                player.setGameMode(GameType.SURVIVAL);
                var inv = player.getInventory();
                inv.setItem(9, new ItemStack(ModItems.CRYO_HELMET.get()));
                inv.setItem(10, new ItemStack(ModItems.CRYO_CHESTPLATE.get()));
                inv.setItem(11, new ItemStack(ModItems.CRYO_LEGGINGS.get()));
                inv.setItem(12, new ItemStack(ModItems.CRYO_BOOTS.get()));
                inv.setItem(18, new ItemStack(ModItems.CRYOSTAT_MOUNT.get()));
                inv.setItem(19, new ItemStack(ModItems.CRYOSTAT_STAGES.get()));
                inv.setItem(20, new ItemStack(ModItems.NITROGEN_RISERS.get()));
                inv.setItem(21, new ItemStack(ModItems.CRYOSTAT_COIL.get()));
                inv.setItem(22, new ItemStack(ModItems.QUANTUM_CHIP.get()));
                inv.setItem(23, new ItemStack(ModItems.SUPERCONDUCTING_COIL.get()));
                player.connection.teleport(8.5, 100.0, 12.0, 180, 0);
                camYaw = 180;
                camPitch = 0;
            }
        }
    }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (!ON || !ready || !(event.getEntity() instanceof ServerPlayer player)) return;
        if (++ticks == 1) {
            run(player, "time set noon");
            run(player, "weather clear");
            clearArea(player.level());
        }
        if (ticks < 20) return;
        if (applied != requested) {
            age = 0;
            build(Shot.values()[requested], player);
            applied = requested;
        }
        age++;
    }

    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (!ON) return;
        var game = Minecraft.getInstance();
        if (game.level == null || game.player == null) return;
        if (!ready && game.screen == null && game.getOverlay() == null) ready = true;
        if (requested != applied) return;
        var shot = Shot.values()[requested];
        if (captured) {
            saving = captured = false;
            frames = 0;
            if (game.screen != null) game.setScreen(null);
            if (requested == Shot.values().length - 1) {
                Files.writeString(game.gameDirectory.toPath().resolve("capture-complete.txt"),
                        "PASS " + Shot.values().length + " views");
                game.stop();
            } else requested++;
            return;
        }
        game.options.fov().set(shot == Shot.SUIT_FRONT || shot == Shot.SUIT_BACK ? 48 : shot == Shot.INSIDE ? 78 : 54);
        game.options.setCameraType(CameraType.FIRST_PERSON);
        game.options.hideGui = shot != Shot.ITEMS;
        if (shot == Shot.ITEMS && frames == 15) game.setScreen(new InventoryScreen(game.player));
        if (!saving) {
            game.player.setYRot(camYaw);
            game.player.setXRot(camPitch);
            game.player.yRotO = camYaw;
            game.player.xRotO = camPitch;
        }
        if (++frames > 900) throw new AssertionError("Timed out at " + shot.file);
        if (saving || age < (shot.file.startsWith("camara") ? 140 : 45) || frames < (requested == 0 ? 80 : 30)) return;
        saving = true;
        Screenshot.grab(game.gameDirectory, shot.file + ".png", game.getMainRenderTarget(), 1, m -> captured = true);
    }
}
