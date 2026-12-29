package sk.realms.religion.core;

import java.util.List;
import org.jspecify.annotations.Nullable;
import sk.realms.religion.core.Cult.Task;

/**
 * Bohovia, ktorých kult je už v hre. Hierarchia, úrovne a ceny sú pre všetkých rovnaké ({@link Cult}); boh určuje len vzhľad,
 * slová a prácu kultu. Ďalší boh = ďalší riadok, jeho modely s predponou, farby stavby v {@code crypt/Style} a texty s príponou.
 */
public enum God {
    /** Boh emócií, premeny a stvorenia: pripravuje ľudí na prevzatie. */
    FOUNDER(0, "", List.of(Task.FAVOUR, Task.CALM, Task.RAGE, Task.SECRET)),
    /** Boh smrti a duší: smútiaci a starí mu zasvätia dušu; žijú ďalej a duša príde až po ich smrti. */
    NECROMANCER(4, "necro", List.of(Task.FAVOUR, Task.CALM, Task.FUNERAL, Task.SECRET)),
    /** Boh prísah, záväzkov a odplaty: ukrivdení mu prisahajú a sú jeho svedkami. */
    JUDGE(1, "judge", List.of(Task.FAVOUR, Task.CALM, Task.PEACE, Task.SECRET)),
    /** Boh priestoru a dimenzií: nespokojní a odvážni strážia jeho brány. Poradie sa ukladá v blokoch, nový boh ide na koniec. */
    DIMENSIONIST(2, "dimen", List.of(Task.FAVOUR, Task.CALM, Task.PART, Task.SECRET)),
    /** Boh klamu, identity a tajomstiev: závistliví a klamári mu požičajú tvár a hrajú preňho. */
    PHANTOM(3, "phantom", List.of(Task.FAVOUR, Task.CALM, Task.SCANDAL, Task.SECRET));

    /** Pozícia v Elite. */
    public final int seat;
    /** Prípona vlastných textov a predpona modelov a portrétov; zakladateľ má základné. */
    public final String own;
    /** Štyri príkazy, ktoré tento kult vie splniť. */
    public final List<Task> tasks;

    God(int seat, String own, List<Task> tasks) {
        this.seat = seat;
        this.own = own;
        this.tasks = tasks;
    }

    public static @Nullable God at(int seat) {
        for (God g : values()) if (g.seat == seat) return g;
        return null;
    }

    /** Boh podľa pozície; neznáma patrí zakladateľovi. */
    public static God of(int seat) {
        God g = at(seat);
        return g == null ? FOUNDER : g;
    }

    /** Model alebo portrét v podobe tohto boha. */
    public String art(String name) { return own.isEmpty() ? name : own + "_" + name; }

    /** Kľúč vlastného znenia textu, ak ho boh má; {@code has} povie, či taký preklad je. */
    public String text(String key, java.util.function.Predicate<String> has) {
        String mine = key + "." + (this == FOUNDER ? "founder" : own);
        return has.test(mine) ? mine : key;
    }
}
