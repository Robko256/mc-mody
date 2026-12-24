package sk.realms.economy.content;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * Poistka záložky tvorivého inventára: čo má mod zaregistrované a nikto to do záložky nedal, doplní sa na jej koniec.
 * Hráč tak nikdy nemusí hľadať blok alebo predmet cez príkaz.
 */
public final class TabFill {
    private TabFill() {}

    /** @param skip predmety, ktoré majú vlastnú záložku alebo do inventára nepatria */
    public static void register(IEventBus modBus, String modId, ResourceKey<CreativeModeTab> tab, Predicate<Item> skip) {
        modBus.addListener(EventPriority.LOWEST, BuildCreativeModeTabContentsEvent.class, event -> {
            if (event.getTabKey() != tab) return;
            Set<Item> present = new HashSet<>();
            for (ItemStack s : event.getParentEntries()) present.add(s.getItem());
            for (Item item : BuiltInRegistries.ITEM) {
                if (!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(modId) || present.contains(item) || skip.test(item)) continue;
                event.accept(new ItemStack(item));
            }
        });
    }

    /** Predmety modu, ktoré nie sú v žiadnej z daných záložiek (na test). */
    public static Set<String> missing(String modId, Iterable<CreativeModeTab> tabs, Predicate<Item> skip) {
        Set<Item> present = new HashSet<>();
        for (CreativeModeTab t : tabs) for (ItemStack s : t.getDisplayItems()) present.add(s.getItem());
        Set<String> out = new java.util.TreeSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            var key = BuiltInRegistries.ITEM.getKey(item);
            if (key.getNamespace().equals(modId) && !present.contains(item) && !skip.test(item)) out.add(key.getPath());
        }
        return out;
    }
}
