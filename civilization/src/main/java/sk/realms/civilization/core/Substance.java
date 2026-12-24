package sk.realms.civilization.core;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import sk.realms.civilization.content.CivContent;

/**
 * Vymyslené látky podsvetia. Názvy, rastliny aj účinky patria len do tohto sveta. Každá sa vyrába inak (pozri {@link Lab})
 * a každá dávka má účinok, po ňom dojazd a zvyšuje návyk.
 */
public enum Substance {
    /** Pokoj a hojenie, na druhý deň nechuť pracovať. */ MIST(() -> CivContent.MIST_LEAF.get(), () -> CivContent.MIST.get(), 12, 5),
    /** Rýchle ruky, potom hlad a slabosť. */ SPARK(() -> CivContent.SPARK_CAP.get(), () -> CivContent.SPARK.get(), 17, 8),
    /** Necíti ranu; najsilnejší návyk a najhorší dojazd. */ HONEY(() -> CivContent.NIGHT_HONEY.get(), () -> CivContent.BLACK_HONEY.get(), 26, 13);

    private final Supplier<? extends Item> raw, item;
    private final int price, hook;

    Substance(Supplier<? extends Item> raw, Supplier<? extends Item> item, int price, int hook) {
        this.raw = raw;
        this.item = item;
        this.price = price;
        this.hook = hook;
    }

    public Item raw() { return raw.get(); }
    public Item item() { return item.get(); }
    /** O koľko percent zvýši návyk jedna dávka. Kvalita na tom nič nemení. */
    public int hook() { return hook; }
    public String translationKey() { return "realms_civilization.substance." + name().toLowerCase(Locale.ROOT); }

    /** Cena kusa na ulici: podiel z dennej mzdy mesta podľa kvality, riedenia a zákona. */
    public long street(long wage, Grade g, int dilution, Admin.Law law) {
        long v = wage * price / 100 * g.price / 100 * (100 - dilution / 3) / 100;
        return Math.max(1, v * (law == Admin.Law.BANNED ? 180 : law == Admin.Law.TAXED ? 110 : 100) / 100);
    }

    /** Kvalita: mení cenu a dojazd, návyk nie. */
    public enum Grade {
        ROUGH(70, 150), CLEAN(100, 100), MASTER(150, 60);

        public final int price, crash;

        Grade(int price, int crash) {
            this.price = price;
            this.crash = crash;
        }

        public static Grade of(int quality) { return quality >= 80 ? MASTER : quality >= 50 ? CLEAN : ROUGH; }
        public String translationKey() { return "realms_civilization.grade." + name().toLowerCase(Locale.ROOT); }
    }
}
