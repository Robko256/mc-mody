package sk.realms.economy.people;

import java.util.Random;
import java.util.UUID;

/** Človek REALMS vo svete: vzhľad ({@link Look}) a vek tela. Telo musí mať ten istý vek, aký o človeku ukazujú okná; čo s ním vek urobí, určí {@link Life}. */
public interface Person {
    int look();

    /** Vek tela v rokoch. */
    int age();

    /** 0 dieťa, 1 dospelý, 2 starší, 3 starec. */
    default int stage() { return Life.stage(age()); }

    /** Odev, v ktorom človek práve je (názov povolania, prázdne = bežný); podobu mu dá {@code client/people/Outfits}. */
    default String garb() { return ""; }

    /** Gesto, ktoré človek naposledy začal, a vek jeho tela v tikoch pri začiatku. */
    default sk.realms.economy.content.@org.jspecify.annotations.Nullable Gesture gesture() { return null; }

    default int gestureAt() { return 0; }

    /** Značka nad hlavou: 0 nič, 1 videl tvár, 2 videl len kabát, 3 len počul, 4 stráž ide po hráčovi. Kreslí ju {@code client/people/Marks}. */
    default int mark() { return 0; }

    /** Čo práve hovorí ({@code mind/Say}), prázdne = mlčí. Kreslí {@code client/people/Speech}. */
    default String said() { return ""; }

    /** Sedí na stoličke pri hre. */
    default boolean seated() { return false; }

    static int lookOf(UUID id) {
        Random r = new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits());
        return Look.random(r, r.nextBoolean());
    }

    /** Vzhľad človeka, o ktorom vieme aj pohlavie. */
    static int lookOf(UUID id, boolean female) { return Look.random(new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits()), female); }
}
