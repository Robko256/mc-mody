package sk.realms.economy.core;

import java.util.EnumMap;
import java.util.Map;

/** Nominálne hodnoty bankoviek v € (1, 10, 100; zakladateľ 21.12.2026: žiadne mince). Vydáva ich len centrálna banka. */
public enum Denomination {
    ONE(1),
    TEN(10),
    HUNDRED(100);

    private final long value;

    Denomination(long value) {
        this.value = value;
    }

    public long value() { return value; }

    /** Rozklad sumy na čo najmenej mincí (od najvyššej hodnoty). */
    public static Map<Denomination, Long> breakdown(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount < 0");
        Map<Denomination, Long> out = new EnumMap<>(Denomination.class);
        long rest = amount;
        Denomination[] all = values();
        for (int i = all.length - 1; i >= 0; i--) {
            long count = rest / all[i].value;
            if (count > 0) out.put(all[i], count);
            rest -= count * all[i].value;
        }
        return out;
    }
}
