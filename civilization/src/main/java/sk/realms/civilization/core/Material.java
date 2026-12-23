package sk.realms.civilization.core;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;

/**
 * Suroviny, z ktorých stavitelia vyrábajú diely stavby. Hráč nosí do skladu len suroviny, nie desiatky druhov blokov.
 * Jeden kus suroviny = {@link #UNITS} dielov (doska je 1 diel, plný kváder 4).
 */
public enum Material {
    WOOD(Items.OAK_LOG), STONE(Items.COBBLESTONE), CLAY(Items.CLAY_BALL), SAND(Items.SAND), WOOL(Items.WHITE_WOOL),
    IRON(Items.IRON_INGOT), COAL(Items.COAL), WHEAT(Items.WHEAT);

    public static final int UNITS = 4;

    private final Item refund;

    Material(Item refund) {
        this.refund = refund;
    }

    /** Čo sa vráti do skladu pri zbúraní (a ikona v zoznamoch). */
    public Item item() {
        return refund;
    }

    public String translationKey() {
        return "realms_civilization.material." + name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Hodí sa predmet ako táto surovina? Predmety s vlastnými údajmi (meno, očarovanie) stavitelia neberú. */
    public boolean accepts(ItemStackTemplate t) {
        if (!t.components().isEmpty()) return false;
        ItemStack s = t.create();
        return switch (this) {
            case WOOD -> s.is(ItemTags.LOGS);
            case STONE -> s.is(ItemTags.STONE_CRAFTING_MATERIALS) || s.is(Items.STONE) || s.is(Items.ANDESITE) || s.is(Items.DIORITE) || s.is(Items.GRANITE) || s.is(Items.TUFF);
            case CLAY -> s.is(Items.CLAY_BALL) || s.is(Items.BRICK);
            case SAND -> s.is(Items.SAND) || s.is(Items.RED_SAND);
            case WOOL -> s.is(ItemTags.WOOL);
            case IRON -> s.is(Items.IRON_INGOT);
            case COAL -> s.is(Items.COAL) || s.is(Items.CHARCOAL);
            case WHEAT -> s.is(Items.WHEAT);
        };
    }

    /** Počet celých kusov na toľko dielov. */
    public static int pieces(long units) {
        return (int) ((units + UNITS - 1) / UNITS);
    }
}
