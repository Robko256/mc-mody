package sk.realms.economy.people;

import java.util.Random;
import java.util.UUID;

/** Človek REALMS vo svete: vzhľad ({@link Look}) a vekový stupeň (1 dospelý, 2 starší, 3 starec). Obe sa odvodia z jeho identity. */
public interface Person {
    int look();

    int stage();

    static int lookOf(UUID id) {
        Random r = new Random(id.getLeastSignificantBits() ^ id.getMostSignificantBits());
        return Look.random(r, r.nextBoolean());
    }
}
