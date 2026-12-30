package br.com.quantumindustries.client.gui;

import br.com.quantumindustries.QuantumIndustries;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Only the client resolves translated names. Build them in short slices after a computer comes into range. */
@EventBusSubscriber(modid = QuantumIndustries.MODID, value = Dist.CLIENT)
public final class TerminalNames {
    record Name(Item item, String text, boolean own) {}
    private static final Map<Item, Name> names = new IdentityHashMap<>();
    private static volatile boolean requested;
    private static Language language;
    private static Iterator<Item> pending;

    private TerminalNames() {}
    public static void request() { requested = true; }
    static void prepare() {
        request();
        var current = Language.getInstance();
        if (language == current) return;
        names.clear();
        language = current;
        pending = BuiltInRegistries.ITEM.iterator();
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        requested = false;
        pending = null;
        language = null;
        names.clear();
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!requested || Minecraft.getInstance().level == null) return;
        prepare();
        if (pending == null) return;
        long until = System.nanoTime() + 1_500_000;
        while (pending.hasNext()) {
            of(pending.next());
            if (System.nanoTime() >= until) return;
        }
        pending = null;
    }
    static Name of(Item item) {
        return names.computeIfAbsent(item, key -> {
            var id = BuiltInRegistries.ITEM.getKey(key);
            String translated;
            try {
                translated = new ItemStack(key).getHoverName().getString();
            } catch (RuntimeException ex) {
                // Some optional items require components that a default stack does not have.
                translated = language.getOrDefault(key.getDescriptionId());
            }
            return new Name(key, FactoryIndex.normalize(translated) + " " + id,
                    id.getNamespace().equals(QuantumIndustries.MODID));
        });
    }
}
