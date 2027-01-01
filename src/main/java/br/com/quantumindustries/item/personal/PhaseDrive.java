package br.com.quantumindustries.item.personal;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.facility.ReconstructionChamber;
import br.com.quantumindustries.relay.ArrivalArchive;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class PhaseDrive {
    public static final int BRACER = 32, SUIT = 128, BRACER_RANGE = 32, SUIT_RANGE = 64, STONE_RANGE = 512;
    private static final String POWER = "phase_charge";
    private PhaseDrive() {}

    public static Component tr(String key, Object... args) {
        return Component.translatable("item.quantumindustries.phase." + key, args);
    }
    public static CompoundTag tag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }
    public static int capacity(ItemStack device) {
        if (device.is(ModItems.QUANTUM_CHESTPLATE.get())) return SUIT;
        return device.is(ModItems.PHASE_BRACER.get()) ? BRACER : 0;
    }
    public static int charge(ItemStack device) {
        int max = capacity(device);
        return Math.clamp(tag(device).getIntOr(POWER, max), 0, max);
    }
    public static void charge(ItemStack device, int amount) {
        if (capacity(device) == 0) return;
        var tag = tag(device);
        tag.putInt(POWER, Math.clamp(amount, 0, capacity(device)));
        CustomData.set(DataComponents.CUSTOM_DATA, device, tag);
    }
    static void describe(ItemStack stack, Consumer<Component> lines) {
        lines.accept(tr("battery", charge(stack), capacity(stack)));
        lines.accept(tr("jump", Component.keybind("key.quantumindustries.phase"),
                capacity(stack) == SUIT ? SUIT_RANGE : BRACER_RANGE));
        lines.accept(tr("back", Component.keybind("key.sneak"), Component.keybind("key.quantumindustries.phase")));
    }
    public static boolean available(ServerPlayer actor) {
        return actor.isAlive() && !actor.isSpectator() && actor.mayBuild() && !actor.isSleeping()
                && !actor.isPassenger() && !actor.isVehicle() && actor.containerMenu == actor.inventoryMenu;
    }
    /** A deliberately held bracer takes priority so a suit owner can use a second destination. */
    public static ItemStack select(ServerPlayer actor) {
        if (actor.getMainHandItem().is(ModItems.PHASE_BRACER.get())) return actor.getMainHandItem();
        if (actor.getOffhandItem().is(ModItems.PHASE_BRACER.get())) return actor.getOffhandItem();
        if (QuantumArmor.complete(actor)) return actor.getItemBySlot(EquipmentSlot.CHEST);
        for (int i = 0; i < 36; i++) {
            var stack = actor.getInventory().getItem(i);
            if (stack.is(ModItems.PHASE_BRACER.get())) return stack;
        }
        return ItemStack.EMPTY;
    }
    static void refill(ServerPlayer actor, ItemStack device, ItemStack vial) {
        if (!device.is(ModItems.PHASE_BRACER.get()) || !vial.is(ModItems.ENDERIN_VIAL.get())) return;
        if (charge(device) == BRACER) { actor.sendOverlayMessage(tr("full")); return; }
        if (!actor.isCreative()) {
            vial.shrink(1);
            actor.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
        }
        charge(device, BRACER);
        actor.sendOverlayMessage(tr("battery", BRACER, BRACER));
    }

    /** A standing box is required even if the player requested the jump while sneaking. */
    public static boolean safe(ServerPlayer actor, ServerLevel world, BlockPos feet) {
        var floor = feet.below();
        if (!world.isInWorldBounds(floor) || !world.isInWorldBounds(feet.above()) || !world.hasChunkAt(feet)
                || !world.getWorldBorder().isWithinBounds(feet) || !world.mayInteract(actor, floor)
                || !world.mayInteract(actor, feet) || !world.mayInteract(actor, feet.above())
                || !world.isEmptyBlock(feet) || !world.isEmptyBlock(feet.above())) return false;
        var state = world.getBlockState(floor);
        if (!state.isFaceSturdy(world, floor, Direction.UP) || !state.getFluidState().isEmpty()
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.POWDER_SNOW)) return false;
        var box = actor.getDimensions(Pose.STANDING).makeBoundingBox(feet.getBottomCenter());
        return world.getWorldBorder().isWithinBounds(box) && world.noCollision(actor, box);
    }

    private static boolean nearby(ServerPlayer actor, BlockPos feet, int range) {
        double d = actor.distanceToSqr(feet.getBottomCenter());
        return d >= 1.0 && d <= (double) range * range;
    }
    public static BlockPos aim(ServerPlayer actor, int range) {
        var world = actor.level();
        Vec3 origin = actor.getEyePosition(), look = actor.getLookAngle();
        // Never cast a ray through ungenerated terrain or travel through its first solid hit.
        Vec3 end = origin;
        for (int i = 1; i <= range; i++) {
            var p = origin.add(look.scale(i));
            var block = BlockPos.containing(p);
            if (!world.isInWorldBounds(block) || !world.getWorldBorder().isWithinBounds(block) || !world.hasChunkAt(block)) break;
            end = p;
        }
        var hit = world.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, actor));
        if (hit.getType() == HitResult.Type.BLOCK) {
            var p = hit.getBlockPos().relative(hit.getDirection());
            if (hit.getDirection() == Direction.DOWN) return null;
            int depth = hit.getDirection() == Direction.UP ? 0 : 2;
            for (int i = 0; i <= depth; i++) {
                var target = p.below(i);
                if (safe(actor, world, target) && nearby(actor, target, range)) return target;
                if (!world.isEmptyBlock(target)) break;
            }
            return null;
        }
        // Looking along the horizon on a flat path is sufficient. Never search through a floor.
        for (int n = 0; n <= 3; n++) {
            var p = BlockPos.containing(end.subtract(look.scale(n)));
            for (int i = 0; i <= 3; i++) {
                var feet = p.below(i);
                if (!world.hasChunkAt(feet) || !world.isEmptyBlock(feet)) break;
                if (nearby(actor, feet, range) && safe(actor, world, feet)) return feet;
            }
        }
        return null;
    }

    private static boolean error(ServerPlayer actor, String key) {
        actor.sendOverlayMessage(tr(key));
        return false;
    }
    private static boolean stone(ServerPlayer actor, ItemStack bracer) {
        var world = actor.level();
        var data = tag(bracer);
        if (!data.contains("lodestone") || !data.getStringOr("operator", "").equals(actor.getUUID().toString()))
            return error(actor, "bind");
        if (!data.getStringOr("world", "").equals(ArrivalArchive.get(world).first().world().toString())
                || !data.getStringOr("dimension", "").equals(world.dimension().identifier().toString()))
            return error(actor, "dimension");
        var base = BlockPos.of(data.getLongOr("lodestone", 0));
        var target = base.above();
        if (!nearby(actor, target, STONE_RANGE) || !world.isInWorldBounds(base)
                || !world.getWorldBorder().isWithinBounds(base)) return error(actor, "range");
        if (!world.hasChunkAt(base) || !world.getBlockState(base).is(Blocks.LODESTONE)) return error(actor, "lost");
        return move(actor, world, target, false) || error(actor, "blocked");
    }
    private static void effect(ServerLevel level, Vec3 point, boolean rescue) {
        level.sendParticles(rescue ? ParticleTypes.END_ROD : ParticleTypes.REVERSE_PORTAL, point.x, point.y + .85,
                point.z, rescue ? 68 : 34, .38, .73, .38, .09);
        level.playSound(null, BlockPos.containing(point), SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS,
                .65f, rescue ? .68f : 1.28f);
    }
    public static boolean move(ServerPlayer actor, ServerLevel destination, BlockPos feet, boolean rescue) {
        return move(actor, destination, feet, rescue, actor.getYRot(), actor.getXRot());
    }
    public static boolean move(ServerPlayer actor, ServerLevel destination, BlockPos feet, boolean rescue,
                               float yaw, float pitch) {
        if (actor.isRemoved() || actor.isPassenger() || actor.isVehicle() || !safe(actor, destination, feet)) return false;
        var from = actor.level();
        var origin = actor.position();
        var p = feet.getBottomCenter();
        if (!actor.teleportTo(destination, p.x, p.y, p.z, Set.of(), yaw, pitch, true)
                || actor.level() != destination || actor.distanceToSqr(p) > 1.0e-5) return false;
        actor.setDeltaMovement(Vec3.ZERO);
        actor.resetFallDistance();
        effect(from, origin, rescue);
        effect(destination, p, rescue);
        return true;
    }

    public static boolean jump(ServerPlayer actor, boolean recall) {
        if (!available(actor)) return false;
        var device = select(actor);
        if (device.isEmpty()) return error(actor, "missing");
        if (actor.getCooldowns().isOnCooldown(device)) return false;
        boolean suit = device.is(ModItems.QUANTUM_CHESTPLATE.get());
        var profile = suit ? SuitMind.read(actor) : null;
        int price = !recall ? 1 : suit ? 4 : 2;
        int before = charge(device);
        if (!actor.isCreative() && before < price) return error(actor, "low");
        if (recall) {
            if (suit) {
                if (!ReconstructionChamber.recall(actor, false)) return error(actor, "offline");
            } else if (!stone(actor, device)) return false;
        } else {
            var start = actor.position();
            var orbital = suit ? SuitMind.orbital(actor) : null;
            int range = suit && SuitMind.effectiveRank(actor, SuitMind.Task.TRAVEL) == 4
                    && orbital.flux() >= 20 ? 192 : suit ? profile.range() : BRACER_RANGE;
            var target = aim(actor, range);
            if (target == null || !move(actor, actor.level(), target, false)) return error(actor, "blocked");
            if (suit && range == 192) SuitMind.payOverdrive(actor);
            if (suit) SuitMind.traveled(actor, start.distanceToSqr(actor.position()));
        }
        if (!actor.isCreative()) charge(device, before - price);
        int delay = recall ? 60 : suit ? (SuitMind.effectiveRank(actor, SuitMind.Task.TRAVEL) == 4 ? 2 : profile.delay()) : 20;
        actor.getCooldowns().addCooldown(new ItemStack(ModItems.PHASE_BRACER.get()), delay);
        actor.getCooldowns().addCooldown(new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()), delay);
        actor.sendOverlayMessage(tr("arrived", charge(device), capacity(device)));
        return true;
    }
}
