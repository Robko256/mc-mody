package sk.realms.civilization.core;

import java.util.Locale;
import sk.realms.civilization.build.Blueprint;

/** Druh sídla (docs/civilization/25). Čísla: podiel polomeru mesta v %, najviac ľudí, drevo, kameň a jedlo na cestu. */
public enum SettlementKind {
    TOWN(100, Integer.MAX_VALUE, 128, 128, 1200),
    VILLAGE(75, 120, 64, 48, 800),
    MINE(60, 80, 96, 32, 800),
    OUTPOST(50, 24, 48, 32, 600),
    TRADE_POST(60, 80, 96, 48, 600);

    /** Prirážka práce v odbore sídla a koľko ľudí treba na povýšenie na mesto. */
    public static final int BONUS = 120, TOWN_PEOPLE = 30;

    public final int territory, people, wood, stone, food;

    SettlementKind(int territory, int people, int wood, int stone, int food) {
        this.territory = territory;
        this.people = people;
        this.wood = wood;
        this.stone = stone;
        this.food = food;
    }

    public String key() { return name().toLowerCase(Locale.ROOT); }
    public String translationKey() { return "realms_civilization.kind." + key(); }

    public static SettlementKind of(String key) {
        for (SettlementKind k : values()) if (k.key().equals(key)) return k;
        return TOWN;
    }

    public int radius(int town) { return Math.max(16, town * territory / 100); }

    /** Výkon pracoviska v %: sídlo robí lepšie to, na čo vzniklo. */
    public int work(Blueprint.Kind k) {
        boolean good = switch (this) {
            case VILLAGE -> k == Blueprint.Kind.FARM || k == Blueprint.Kind.FORESTER || k == Blueprint.Kind.KITCHEN;
            case MINE -> k == Blueprint.Kind.MINE || k == Blueprint.Kind.MASONRY || k == Blueprint.Kind.SMITHY;
            case TRADE_POST -> k == Blueprint.Kind.MARKET || k == Blueprint.Kind.WAREHOUSE;
            default -> false;
        };
        return good ? BONUS : 100;
    }
}
