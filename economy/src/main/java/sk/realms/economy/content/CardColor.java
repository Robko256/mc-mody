package sk.realms.economy.content;

/** Farby platobnej karty. Farba je len vzhľad: platnosť karty určuje záznam v banke, nie predmet. */
public enum CardColor {
    GREEN("green"),
    BLUE("blue"),
    BURGUNDY("burgundy"),
    BLACK("black"),
    GOLD("gold"),
    SILVER("silver");

    private final String id;

    CardColor(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "realms_economy.card_color." + id;
    }

    public static CardColor byId(String id) {
        for (CardColor c : values()) if (c.id.equals(id)) return c;
        return GREEN;
    }

    public static CardColor byIndex(int index) {
        CardColor[] all = values();
        return index >= 0 && index < all.length ? all[index] : GREEN;
    }
}
