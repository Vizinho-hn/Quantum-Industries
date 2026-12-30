package br.com.quantumindustries.orders;

import br.com.quantumindustries.ModItems;
import br.com.quantumindustries.core.ModBlocks;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class StorageRack extends BlockEntity {
    static final int BAYS = 4, TYPES = 64, CAPACITY = 1_048_576;
    private static final String CONTENTS = "qi_items";
    private final List<Drive> drives = new ArrayList<>();
    private UUID owner;

    public StorageRack(BlockPos pos, BlockState state) {
        super(ModBlocks.STORAGE_RACK_ENTITY.get(), pos, state);
    }

    boolean ownedBy(UUID actor) { return actor != null && actor.equals(owner); }
    boolean bind(ServerPlayer player) {
        if (level != player.level() || player.isSpectator() || !player.mayBuild()
                || !level.mayInteract(player, worldPosition)) return false;
        if (owner == null) {
            owner = player.getUUID();
            setChanged();
        }
        return ownedBy(player.getUUID());
    }

    List<Drive> drives() { return List.copyOf(drives); }
    int used() { return drives.stream().mapToInt(Drive::used).sum(); }

    boolean mount(ItemStack held) {
        if (drives.size() >= BAYS || !held.is(ModItems.STORAGE_SSD.get()) || held.isEmpty()) return false;
        var drive = new Drive(held.copyWithCount(1));
        if (!drive.readable) return false;
        drives.add(drive);
        held.shrink(1);
        setChanged();
        return true;
    }

    ItemStack eject() {
        if (drives.isEmpty()) return ItemStack.EMPTY;
        var disk = drives.removeLast().save();
        setChanged();
        return disk;
    }

    /** Only plain items have a digital representation. Unknown IDs leave the original disk intact. */
    final class Drive {
        private final ItemStack disk;
        private final Map<Item, Integer> amounts = new LinkedHashMap<>();
        private final boolean readable;
        private int used;

        private Drive(ItemStack disk) {
            this.disk = disk;
            readable = read();
            if (!readable) {
                amounts.clear();
                used = 0;
            }
        }
        private boolean read() {
            if (!disk.is(ModItems.STORAGE_SSD.get())) return false;
            var tag = disk.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            if (!tag.contains(CONTENTS)) return true;
            var data = tag.getCompound(CONTENTS).orElse(null);
            if (data == null || data.size() > TYPES) return false;
            for (String key : data.keySet()) {
                var id = Identifier.tryParse(key);
                var item = id == null ? null : BuiltInRegistries.ITEM.getValue(id);
                int count = data.getIntOr(key, 0);
                if (item == null || item == Items.AIR || item == ModItems.STORAGE_SSD.get()
                        || count < 1 || count > CAPACITY - used || amounts.put(item, count) != null) return false;
                used += count;
            }
            return true;
        }
        private ItemStack save() {
            if (readable) CustomData.update(DataComponents.CUSTOM_DATA, disk, tag -> {
                if (amounts.isEmpty()) tag.remove(CONTENTS);
                else {
                    var data = new CompoundTag();
                    amounts.forEach((item, count) -> data.putInt(BuiltInRegistries.ITEM.getKey(item).toString(), count));
                    tag.put(CONTENTS, data);
                }
            });
            return disk;
        }
        int used() { return used; }
        int count(Item item) { return amounts.getOrDefault(item, 0); }
        Iterable<Item> items() { return amounts.keySet(); }
        int room(ItemStack stack) {
            if (!readable || !OrderStock.plain(stack) || stack.is(ModItems.STORAGE_SSD.get())
                    || amounts.size() >= TYPES && !amounts.containsKey(stack.getItem())) return 0;
            return CAPACITY - used;
        }
        void set(Item item, int count) {
            used += count - count(item);
            if (count == 0) amounts.remove(item);
            else amounts.put(item, count);
            setChanged();
        }
    }

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        for (int i = 0; i < drives.size(); i++) out.store("disk_" + i, ItemStack.CODEC, drives.get(i).save());
    }
    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        drives.clear();
        for (int i = 0; i < BAYS; i++) in.read("disk_" + i, ItemStack.CODEC).ifPresent(disk -> drives.add(new Drive(disk)));
    }
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server)
            while (!drives.isEmpty()) Block.popResource(server, pos, eject());
    }
}
