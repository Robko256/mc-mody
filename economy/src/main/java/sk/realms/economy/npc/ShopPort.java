package sk.realms.economy.npc;

import java.util.List;

/** Predajne hráčov a trhoviská očami NPC ekonomiky (míľnik 3). Pripojí sa cez {@link NpcEconomy#setShops}. */
public interface ShopPort {
    ShopPort NONE = new ShopPort() {
    };

    /** Predajne hráčov, ktoré dnes predávajú tovar sektora. {@code unitPrice} = bežná cena jednotky v meste (stotiny eura). */
    default List<Storefront> open(Sector sector, long unitPrice) { return List.of(); }

    /** Čo si domácnosti dnes už kúpili naživo pri pultoch a aká časť dňa je tým predaná. */
    record Live(double covered, java.util.Map<String, long[]> units, java.util.Map<String, Long> spent) {
        public static final Live NONE = new Live(0, java.util.Map.of(), java.util.Map.of());
    }

    default Live live() { return Live.NONE; }

    /** Dobré meno NPC firmy (0 až 1). */
    default double nameOf(NpcFirm f) { return 0.5; }

    /** O koľko je firma bližšie k ľuďom vďaka stánku na trhovisku (0 až 1). */
    default double nearBonus(NpcFirm f) { return 0; }

    /** Vlastnosti NPC firmy pre výber zákazníka. */
    default Appeal.Traits traits(NpcFirm f) {
        double quality = switch (f.style()) {
            case STABLE -> 0.52;
            case GROWTH -> 0.56;
            case SPECULATIVE -> 0.44;
        };
        double stock = f.demandToday() <= 0 ? 0.8 : Math.min(1, f.capacityToday() / (double) f.demandToday());
        return new Appeal.Traits(quality, nameOf(f), 0.25 + 0.4 * stock, 0.35 + Math.min(0.3, f.workers() / 100.0) + nearBonus(f),
                f.style() == FirmStyle.GROWTH ? 0.55 : 0.45);
    }
}
