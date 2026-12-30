package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.entity.ClientMannequin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.component.ResolvableProfile;
import br.com.quantumindustries.item.personal.NaniteSwarm;
import br.com.quantumindustries.item.personal.QuantumArmor;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import static br.com.quantumindustries.qa.SupplyLinePreview.ORIGIN;
import static br.com.quantumindustries.qa.SupplyLinePreview.camera;

/** Fits full and individual pieces on normal avatar render states and on the local player. */
@EventBusSubscriber(modid = "quantumindustries", value = Dist.CLIENT)
public final class NanoPreview extends FactoryScene<NanoPreview.Shot> {
    enum Shot { SUIT, DETAIL, PROFILE, FLOWER, REAR, PIECES, LAUNCH, EQUIPPED, BACK, VEIN, BARRIER, REPAIR, OFF, HAND, RESTORED }
    private static final NanoPreview RUN = "nano".equals(System.getProperty("quantumindustries.productionPreview"))
            ? new NanoPreview() : null;
    private static final BlockPos SITE = ORIGIN.above(24);
    private final boolean video = Boolean.getBoolean("quantumindustries.captureFrames");
    private final StellarCapture capture = new StellarCapture();
    private int frame;
    private Vec3 walkStart;
    private volatile int elapsed;
    private volatile Shot view;
    private volatile int fov = 53;
    private final Mannequin[] models = new Mannequin[4];
    private NanoPreview() { super(Shot.values()); }

    @SubscribeEvent public static void server(PlayerTickEvent.Post event) {
        if (RUN != null && event.getEntity() instanceof ServerPlayer player) RUN.server(player);
    }
    @SubscribeEvent public static void client(ClientTickEvent.Post event) throws Exception {
        if (RUN == null) return;
        RUN.client();
    }

    @SubscribeEvent public static void walk(ClientTickEvent.Pre event) {
        if (RUN == null || RUN.view != Shot.EQUIPPED) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        // Forward is relative to the client's yaw. Mouse movement can turn it between ticks.
        mc.player.setYRot(0);
        mc.player.setXRot(0);
        int age = RUN.elapsed;
        mc.options.keyUp.setDown(age >= 14 && age < 23 && mc.player.getZ() < SITE.getZ() + 2.6);
    }

    @SubscribeEvent public static void lens(ViewportEvent.ComputeFov event) {
        if (RUN != null && event.usedConfiguredFov()) event.setFOV(RUN.fov);
    }
    @SubscribeEvent public static void recordVideo(RenderFrameEvent.Post event) {
        if (RUN == null || !RUN.video || RUN.view == null || RUN.elapsed < (RUN.view == Shot.LAUNCH || RUN.view == Shot.OFF ? 1 : 7) || RUN.view == Shot.RESTORED) return;
        RUN.capture.grab(Minecraft.getInstance(), "nano-"+RUN.view.name().toLowerCase(java.util.Locale.ROOT),++RUN.frame);
    }
    @Override protected int duration(Shot shot) {
        if (shot == Shot.EQUIPPED) return 54;
        if (!video) return 24;
        if (shot == Shot.RESTORED) return capture.finished() ? 24 : 500;
        return switch (shot) {
            case LAUNCH -> 69;
            case BARRIER, VEIN, REPAIR -> 52;
            default -> 33;
        };
    }
    @Override protected String result() { return "Nano suit, four separate slots, avatar, wide/slim, forward walk, four programs, standby, hand and skin restoration"; }

    private static void equip(LivingEntity actor, int mask) {
        actor.setItemSlot(EquipmentSlot.HEAD, (mask&1)!=0 ? new ItemStack(ModItems.QUANTUM_HELMET.get()) : ItemStack.EMPTY);
        actor.setItemSlot(EquipmentSlot.CHEST, (mask&2)!=0 ? new ItemStack(ModItems.QUANTUM_CHESTPLATE.get()) : ItemStack.EMPTY);
        actor.setItemSlot(EquipmentSlot.LEGS, (mask&4)!=0 ? new ItemStack(ModItems.QUANTUM_LEGGINGS.get()) : ItemStack.EMPTY);
        actor.setItemSlot(EquipmentSlot.FEET, (mask&8)!=0 ? new ItemStack(ModItems.QUANTUM_BOOTS.get()) : ItemStack.EMPTY);
    }
    private void display(ServerLevel level, int i, double x, float yaw, int mask) {
        if (models[i] == null) {
            models[i] = new Mannequin(EntityType.MANNEQUIN,level);
            var type = i == 0 ? PlayerModelType.SLIM : PlayerModelType.WIDE;
            var profile = new JsonObject();
            profile.addProperty("texture", type == PlayerModelType.SLIM
                    ? "minecraft:entity/player/slim/alex" : "minecraft:entity/player/wide/steve");
            profile.addProperty("model", type.getSerializedName());
            models[i].setComponent(DataComponents.PROFILE,
                    ResolvableProfile.CODEC.parse(JsonOps.INSTANCE,profile).getOrThrow());
            level.addFreshEntity(models[i]);
        }
        var mannequin = models[i];
        mannequin.snapTo(SITE.getX()+.5+x,SITE.getY(),SITE.getZ()+.5,yaw,0);
        mannequin.setYHeadRot(yaw);
        mannequin.setYBodyRot(yaw);
        equip(mannequin,mask);
        check(QuantumArmor.complete(mannequin)==(mask==15),"partial armor");
    }

    @Override protected void enter(Shot v, ServerPlayer p, ServerLevel level) {
        elapsed = 0;
        view = v;
        switch (v) {
            case SUIT -> {
                new FactoryHall(level,SITE).build(11,18);
                for(int x=-8;x<=8;x++) {
                    for(int y=0;y<=5;y++) for(int z : new int[]{-7,15}) {
                        var block=Math.abs(x)==4 || Math.abs(x)==7 ? Blocks.POLISHED_BASALT :
                                Math.abs(x)==5 && y<5 ? Blocks.SEA_LANTERN :
                                y==0 || y==5 ? Blocks.DEEPSLATE_TILES : Blocks.CYAN_TERRACOTTA;
                        place(level,SITE.offset(x,y,z),block);
                    }
                    for(int z=-6;z<=14;z++) place(level,SITE.offset(x,-1,z),
                            z==-1 || z==5 ? Blocks.WAXED_OXIDIZED_CUT_COPPER : Blocks.POLISHED_ANDESITE);
                }
                display(level,0,-1.22,35,15);
                display(level,1,0,0,15);
                display(level,2,1.22,155,15);
                camera(p,SITE,2.55,180,2,.98);
            }
            case DETAIL -> camera(p,SITE,1.35,180,1,1.46);
            case PROFILE -> {
                models[0].discard();
                models[0]=null;
                models[2].discard();
                models[2]=null;
                camera(p,SITE,2.46,141,4,.99);
            }
            case FLOWER -> {
                models[1].discard();
                models[1]=null;
                display(level,1,0,100,15);
                camera(p,SITE,1.7,180,1,1.1);
            }
            case REAR -> {
                models[1].discard();
                models[1]=null;
                display(level,1,0,150,15);
                camera(p,SITE,2.46,180,3,1);
            }
            case PIECES -> {
                for(int i=0;i<4;i++) display(level,i,(i-1.5)*1.18,0,1 << i);
                camera(p,SITE,3.16,180,3,1);
            }
            case LAUNCH -> {
                for (var model : models) model.discard();
                CabinetPreview.stand(p,SITE);
                p.connection.teleport(SITE.getX()+.5,SITE.getY(),SITE.getZ()+.5,0,0);
                equip(p,15);
                check(QuantumArmor.complete(p),"actual player");
                fov=33;
            }
            case EQUIPPED -> {
                walkStart = p.position();
                fov=54;
            }
            case BACK -> {
                Vec3 delta = p.position().subtract(walkStart);
                check(delta.z > 1 && delta.z < 6.5 && Math.abs(delta.x) < .25 && Math.abs(delta.y) < .1,
                        "walk from " + walkStart + " to " + p.position() + " delta=" + delta);
                System.out.println("NANO_WALK blocks=" + delta.z + " delta=" + delta);
            }
            case HAND -> {
                fov=54;
                check(QuantumArmor.complete(p),"hand");
            }
            case RESTORED -> {
                equip(p,0);
                check(!QuantumArmor.complete(p),"unequip");
            }
            default -> {
                fov=v==Shot.OFF ? 36 : 48;
                NaniteSwarm.control(p,false);
            }
        }
    }
    @Override protected void tick(Shot v, ServerPlayer p, ServerLevel level) {
        elapsed = age;
        if (v==Shot.LAUNCH && age==12) {
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.NANITE_CELL.get(),4));
            for(int i=0;i<4;i++) check(NaniteSwarm.load(p,InteractionHand.MAIN_HAND),"load");
            p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        }
        if (v==Shot.EQUIPPED && (age==0 || age==41))
            System.out.println("NANO_PLAYER pos="+p.position());
        if (v.ordinal() >= Shot.LAUNCH.ordinal() && v.ordinal() <= Shot.OFF.ordinal()) {
            var info = NaniteSwarm.read(p.getItemBySlot(EquipmentSlot.CHEST));
            check(info.units()==(v==Shot.LAUNCH && age<12 ? 0 : 256), "nanite charge");
            check(info.mode().name().equals(v==Shot.LAUNCH || v==Shot.EQUIPPED || v==Shot.BACK ? "AUTO" : v.name()),"mode");
        }
    }
    @Override protected boolean screen(Shot shot) { return shot == Shot.HAND; }

    @Override protected boolean interact(Shot v, Minecraft game) {
        if (v == Shot.DETAIL) {
            for (int i=0; i<2; i++) {
                var actor = (ClientMannequin) game.level.getEntity(models[i].getId());
                check(actor != null, "missing mannequin");
                var type = actor.getSkin().model();
                System.out.println("NANO_SKIN " + i + " " + type + " " + actor.getSkin().body().texturePath());
                check(type == (i==0 ? PlayerModelType.SLIM : PlayerModelType.WIDE), "skin model " + i);
            }
        }
        game.options.setCameraType(view==Shot.HAND ? CameraType.FIRST_PERSON : view==Shot.BACK ? CameraType.THIRD_PERSON_BACK :
                view.ordinal()>=Shot.LAUNCH.ordinal() ? CameraType.THIRD_PERSON_FRONT : CameraType.FIRST_PERSON);
        return true;
    }
}
