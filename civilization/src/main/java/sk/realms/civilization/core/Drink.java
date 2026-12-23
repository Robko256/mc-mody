package sk.realms.civilization.core;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import sk.realms.civilization.content.CivContent;

/** Nápoje pivovaru: z čoho sú, ako dlho kvasia a koľko ich je z jednej várky (jeden kvasný sud). */
public enum Drink {
    BEER(() -> CivContent.BEER.get(), () -> List.of(Items.WHEAT), 1, 8, 15),
    WINE(() -> CivContent.WINE.get(), () -> List.of(CivContent.GRAPES.get()), 3, 6, 25),
    BRANDY(() -> CivContent.BRANDY.get(), () -> List.of(Items.APPLE, Items.POTATO), 2, 4, 40);

    /** Koľko kusov suroviny ide do jednej várky. */
    public static final int INPUT = 12;

    private final Supplier<? extends Item> item;
    private final Supplier<List<Item>> inputs;
    private final int days, yield, strength;

    Drink(Supplier<? extends Item> item, Supplier<List<Item>> inputs, int days, int yield, int strength) {
        this.item = item;
        this.inputs = inputs;
        this.days = days;
        this.yield = yield;
        this.strength = strength;
    }

    public Item item() { return item.get(); }
    /** Prípustné suroviny; dajú sa miešať. */
    public List<Item> inputs() { return inputs.get(); }
    /** Dni kvasenia v sude. */
    public int days() { return days; }
    /** Nápojov z jednej várky. */
    public int yield() { return yield; }
    /** O koľko percent podnapije hráča. */
    public int strength() { return strength; }
    public String translationKey() { return "realms_civilization.drink." + name().toLowerCase(Locale.ROOT); }

    public static Drink at(int i) { return values()[Math.floorMod(i, values().length)]; }
}
