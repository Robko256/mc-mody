package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.governance.core.FiscalTest.World;

/** Ovplyvňovanie volieb: odhad sedí s výsledkom, peniaze sedia, špinavé cesty nechajú stopu a trest. */
class CanvassTest {
    private static final java.util.UUID ME = FiscalTest.ME;

    private static World world() {
        World w = new World(Form.PARLIAMENTARY_REPUBLIC, s -> { });
        w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, "player:" + ME, 400_000, "", null, w.day, 0);
        return w;
    }

    private static int share(World w, Party p) { return Canvass.forecast(w.s, false, w.s.acts, null, 0, 0).getOrDefault(p.id, 0); }

    @Test
    void everyWayMovesTheForecastAndTheMoneyFits() {
        for (Canvass.Move move : Canvass.Move.values()) {
            World w = world();
            Party p = w.s.parties.get(2);
            if (move == Canvass.Move.PROMISE) p.leader.player = ME;
            int before = share(w, p), n = Canvass.amount(w.s, Canvass.prices(w.s), move, p.id, 3_000);
            int said = Canvass.forecast(w.s, false, w.s.acts, move, p.id, n).get(p.id);
            assertEquals(before, share(w, p), "Skúšobný odhad niečo zmenil");
            long had = w.ledger.balance("player:" + ME);
            assertEquals(Realm.Refusal.NONE, w.realm.canvass(w.s, ME, move, p.id, 3_000, w.env()), move.name());
            assertEquals(had - Canvass.cost(Canvass.prices(w.s), move, n, 3_000), w.ledger.balance("player:" + ME));
            assertEquals(0, w.ledger.checksum());
            assertEquals(said, share(w, p), "Odhad pred zaplatením nesedí: " + move);
            System.out.println(move + ": " + before + " → " + said + " %, stopa " + Canvass.trail(w.s, move, n));
            assertTrue(move == Canvass.Move.SMEAR ? said < before : said > before, move + " " + before + " → " + said);
            assertEquals(move.dirty ? 1 : 0, w.s.deals.size());
        }
    }

    @Test
    void boughtVotesKeepTheTotal() {
        World w = world();
        Map<Integer, Integer> votes = new LinkedHashMap<>(Map.of(1, 50, 2, 30, 3, 20));
        Canvass.Act a = new Canvass.Act();
        a.move = Canvass.Move.RIG;
        a.party = 3;
        a.amount = 25;
        Canvass.apply(w.s, votes, List.of(a, a, a, a));
        assertEquals(Map.of(1, 0, 2, 0, 3, 100), votes);
    }

    @Test
    void limitsHoldAndTheRestOfTheMoneyStays() {
        World w = world();
        Party p = w.s.parties.getFirst();
        assertEquals(Realm.Refusal.LEADER, w.realm.canvass(w.s, ME, Canvass.Move.PROMISE, p.id, 0, w.env()));
        long had = w.ledger.balance("player:" + ME);
        assertEquals(Realm.Refusal.NONE, w.realm.canvass(w.s, ME, Canvass.Move.RIG, p.id, 300_000, w.env()));
        assertEquals(had - Canvass.RIG_MAX * Canvass.prices(w.s).point(), w.ledger.balance("player:" + ME));
        assertEquals(Realm.Refusal.UNBOUGHT, w.realm.canvass(w.s, ME, Canvass.Move.RIG, p.id, 10_000, w.env()));
        assertEquals(Realm.Refusal.AMOUNT, w.realm.canvass(w.s, ME, Canvass.Move.BUY, p.id, 1, w.env()));
        w.s.laws.put(Law.CAMPAIGN, 1);
        assertEquals(Realm.Refusal.CAP, w.realm.canvass(w.s, ME, Canvass.Move.ADS, p.id, Law.CAP + 1, w.env()));
        w.s.laws.put(Law.CAMPAIGN, 2);
        assertEquals(Realm.Refusal.LAW_FORBIDS, w.realm.canvass(w.s, ME, Canvass.Move.ADS, p.id, 100, w.env()));
    }

    @Test
    void promisesCostTrustOnlyAfterWinning() {
        World w = world();
        Party in = w.s.party(w.s.coalition.getFirst()), out = w.s.parties.stream().filter(x -> !w.s.coalition.contains(x.id)).findFirst().orElseThrow();
        out.promises = 3;
        Canvass.after(w.s);
        assertEquals(0, w.s.distrust);
        in.promises = 2;
        Canvass.after(w.s);
        assertEquals(2 * Canvass.BROKEN, w.s.distrust);
        assertEquals(0, in.promises);
    }
}
