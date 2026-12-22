package br.com.quantumindustries.qa;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import br.com.quantumindustries.facility.ServiceHatch;
import br.com.quantumindustries.matter.AtomicBank;
import br.com.quantumindustries.matter.MatterMaterial;
import br.com.quantumindustries.menu.FactoryMenu;
import br.com.quantumindustries.orders.FactoryReport;
import br.com.quantumindustries.orders.FactorySurvey;
import br.com.quantumindustries.orders.QuantumComputer;
import br.com.quantumindustries.orders.RequestPart;
import br.com.quantumindustries.production.PlantBlockEntity;
import br.com.quantumindustries.production.Station;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.neoforged.neoforge.common.util.FakePlayer;

import static br.com.quantumindustries.orders.FactoryReport.Role.*;

final class CentralRestart extends RestartScene {
    private static final BlockPos DESK = ORIGIN.above(), LINE = Chamber.outlet(DESK), BANK = LINE.west(3), TURN = LINE.west(),
            A = LINE.east(2), B = A.east(), BARREL = B.east(), LOOT = LINE.west(5), PRIVATE = LOOT.west(), GAP = LINE.east().below();
    private FakePlayer owner;
    private AtomicBank bank;
    private QuantumComputer desk;
    private PlantBlockEntity lathe;
    private FactoryMenu menu;
    private boolean paused;

    CentralRestart(ServerLevel level) { super(level); }
    private void chest(BlockPos pos, ChestType type, int n) {
        var state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.SOUTH).setValue(ChestBlock.TYPE, type);
        level.setBlock(pos, state, 18);
        ((Container) level.getBlockEntity(pos)).setItem(0, new ItemStack(Items.COPPER_INGOT, n));
    }
    @Override protected void start() {
        owner = player("Analyst");
        chamber = resumed ? Chamber.find(level, owner, DESK) : Chamber.build(this, owner, DESK);
    }
    @Override protected void begin() {
        if (!resumed) {
            place(TURN, Station.PRECISION_LATHE.block());
            place(BANK, ModBlocks.ATOMIC_BANK.get());
            place(BANK.west(), ModBlocks.MATTER_DECOMPOSER.get());
            place(BANK.east(), ModBlocks.MATTER_ASSEMBLER.get());
            for (int i = -6; i <= 4; i++) place(LINE.east(i).below(), ModBlocks.DATA_BUS.get());
            for (var pos : List.of(A, B, BARREL, PRIVATE, LOOT)) {
                place(pos, ModBlocks.STOCK_READER.get());
                ((ServiceHatch) level.getBlockEntity(pos)).assign(
                        pos.equals(PRIVATE) ? player("Other").getUUID() : owner.getUUID());
            }
            chest(A.north(), ChestType.RIGHT, 12);
            chest(B.north(), ChestType.LEFT, 24);
            for (var pos : List.of(BARREL, PRIVATE, LOOT)) place(pos.north(), Blocks.BARREL);
            ((Container) level.getBlockEntity(PRIVATE.north())).setItem(0, new ItemStack(Items.DIAMOND, 52));
            var renamed = new ItemStack(Items.BAMBOO, 7);
            renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Only the owner should see this"));
            ((Container) level.getBlockEntity(BARREL.north())).setItem(5, renamed);
            ((RandomizableContainerBlockEntity) level.getBlockEntity(LOOT.north())).setLootTable(BuiltInLootTables.SIMPLE_DUNGEON);
        }
        desk = chamber.desk();
        bank = (AtomicBank) level.getBlockEntity(BANK);
        lathe = (PlantBlockEntity) level.getBlockEntity(TURN);
        check(desk.bind(owner), "owner");
        menu = new FactoryMenu(3, owner.getInventory(), DESK);
        owner.containerMenu = menu;
        check(menu.stillValid(owner) && !menu.stillValid(player("Other")), "owner-only report");
        check(!menu.clickMenuButton(owner, 29000) && FactorySurvey.read(3, player("Other"), desk) == null, "reject forgery");
        if (!resumed) {
            bank.inventory().setItem(AtomicBank.CARDS, MatterMaterial.COPPER.card());
            check(bank.supply(MatterMaterial.COPPER.sample()), "copper accepted");
            check(desk.supply(new ItemStack(Items.COPPER_INGOT, 5)), "cpu stock");
            check(desk.supply(new ItemStack(RequestPart.BRONZE_INGOT.item(), 2))
                    && desk.supply(new ItemStack(ModItems.PLANT_GREASE.get())), "lathe inputs");
            check(desk.request(RequestPart.BRONZE_GEAR, 1), "gear");
        }
        check(BuiltInLootTables.SIMPLE_DUNGEON.equals(((RandomizableContainerBlockEntity)
                level.getBlockEntity(LOOT.north())).getLootTable()), "loot deferred");
        audit();
        if (resumed) check(lathe.reservedForDesk(), "restored reservation");
    }
    private int sum(FactoryReport report, Item item, FactoryReport.Role role) {
        return report.stock().stream().filter(l -> l.item() == item && l.role() == role).mapToInt(FactoryReport.Lot::amount).sum();
    }
    private FactoryReport audit() {
        var report = FactorySurvey.read(3, owner, desk);
        check(report != null && report.banks().size() == 1, "bank connected");
        check(report.links().stream().filter(l -> l.kind() == FactoryReport.Kind.WIRE).count() == report.wires(), "routes");
        check(report.links().stream().noneMatch(l -> l.pos().equals(PRIVATE.north())), "hide restricted container");
        var vault = report.banks().getFirst();
        check(vault.arms() == 3 && vault.designs() == 1 && vault.balance().getFirst() == bank.balance(0), "vault status");
        check(sum(report, Items.COPPER_INGOT, STORED) == 36, "one double chest, two readers");
        check(sum(report, Items.COPPER_INGOT, READY) == 5, "only five ingots available");
        check(sum(report, Items.BAMBOO, STORED) == 7 && report.stock().stream().anyMatch(
                l -> l.item() == Items.BAMBOO && l.variant()), "variant count");
        check(sum(report, Items.DIAMOND, STORED) == 0 && (report.flags() & FactoryReport.PARTIAL) != 0, "private reader");
        check(((RandomizableContainerBlockEntity) level.getBlockEntity(LOOT.north())).getLootTable() != null, "reading cannot roll loot");
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            FactoryReport.CODEC.encode(buf, report);
            check(!buf.toString(java.nio.charset.StandardCharsets.UTF_8).contains("Only the owner"), "private tag");
            check(FactoryReport.CODEC.decode(buf).equals(report) && buf.readableBytes() == 0, "wire round trip");
        } finally { buf.release(); }
        return report;
    }
    @Override protected boolean tick() {
        desk.receiveEnergy(96);
        lathe.receiveEnergy(64);
        bank.receiveEnergy(96);
        if (!resumed) {
            if (lathe.progress() < 15) return false;
            var r = audit();
            check(r.orders().size() == 1 && sum(r, RequestPart.BRONZE_INGOT.item(), RESERVED) == 2
                    && sum(r, RequestPart.BRONZE_INGOT.item(), READY) == 0, "no double reservation");
            return true;
        }
        if (!paused) {
            paused = true;
            place(GAP, Blocks.AIR);
            check(sum(FactorySurvey.read(3, owner, desk), Items.COPPER_INGOT, STORED) == 0, "lost cable removes contents");
            place(GAP, ModBlocks.DATA_BUS.get());
            place(B.north().above(), Blocks.STONE);
            check(sum(FactorySurvey.read(3, owner, desk), Items.COPPER_INGOT, STORED) == 0, "whole double chest obstructed");
            place(B.north().above(), Blocks.AIR);
            place(LINE.east(), ModBlocks.QUANTUM_COMPUTER.get());
            var conflict = FactorySurvey.read(3, owner, desk);
            check((conflict.flags() & FactoryReport.CONFLICT) != 0 && conflict.nodes().size() == 2,
                    "conflict leaves only the desk and its console " + conflict.nodes().size());
            place(LINE.east(), Blocks.AIR);
        }
        if (desk.delivered() != 1 || bank.balance(0) != 1) return false;
        var r = audit();
        check(sum(r, ModItems.BRONZE_GEAR.get(), DELIVERY) == 1 && r.orders().isEmpty(), "result now in delivery slot");
        check(r.stock().stream().noneMatch(l -> l.role() == RESERVED), "no stale reservations");
        owner.setPos(DESK.getCenter().add(0, 0, 9));
        check(!menu.stillValid(owner) && FactorySurvey.read(3, owner, desk) == null, "lost reach");
        owner.setPos(DESK.getCenter());
        place(DESK, Blocks.AIR);
        place(DESK, ModBlocks.QUANTUM_COMPUTER.get());
        check(!menu.stillValid(owner) && FactorySurvey.read(3, owner, desk) == null, "replacement invalidates menu");
        return true;
    }
}
