package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.governance.core.FiscalTest.World;

/** Korupcia: peniaze sedia, kúpené hlasy rozhodnú a dôkazy pribúdajú podľa zákonov štátu. */
class GraftTest {
    private static final java.util.UUID ME = FiscalTest.ME, EVA = FiscalTest.OTHER;

    private static World world(Form form) {
        World w = new World(form, s -> { });
        for (var id : List.of(ME, EVA)) w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, "player:" + id, 400_000, "", null, w.day, 0);
        w.ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, w.s.account(), 100_000, "", null, w.day, 0);
        return w;
    }

    /** Štát s radou, ktorá rozhoduje o zákonoch, a s čakajúcim návrhom. */
    private static Motion pending(World w) {
        w.s.constitution.council = true;
        w.s.constitution.powers.put(Power.LAWS, Holder.COUNCIL);
        if (w.s.council.isEmpty()) for (int i = 0; i < 31; i++) w.s.council.add(Person.random(new Random(i), w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.law(w.s, ME, Law.PRESS, w.s.law(Law.PRESS) == 2 ? 0 : 2, w.day));
        return w.s.motions.getLast();
    }

    /** Cudzia moc (Elite) pohne hlasmi oboma smermi a v dôvodoch je len nálada v sále. */
    @Test
    void foreignSwayMovesVotes() {
        World w = world(Form.PRESIDENTIAL_REPUBLIC);
        Motion m = pending(w);
        int before = Realm.estimate(w.s, m).percent();
        m.sway = 40;
        int pushed = Realm.estimate(w.s, m).percent();
        m.sway = -40;
        int blocked = Realm.estimate(w.s, m).percent();
        assertTrue(pushed > before && blocked < before, blocked + " < " + before + " < " + pushed);
        assertTrue(pushed >= m.needed && blocked < m.needed, "Dva zásahy majú rozhodnúť bežný návrh");
    }

    @Test
    void boughtVotesDecideAndMoneyStaysInTheCity() {
        World w = world(Form.PRESIDENTIAL_REPUBLIC);
        Motion m = pending(w);
        List<Person> all = Graft.buyable(w.s, m);
        assertTrue(all.stream().allMatch(p -> p.honesty < Graft.HONEST));
        int before = Realm.estimate(w.s, m).percent();
        boolean push = before < 50;
        long had = w.ledger.balance("player:" + ME), cost = Graft.price(w.s, m, all.size());
        assertEquals(Realm.Refusal.UNBOUGHT, w.realm.bribe(w.s, ME, m.id, push, all.size() + 1, w.env()));
        assertEquals(Realm.Refusal.NONE, w.realm.bribe(w.s, ME, m.id, push, all.size(), w.env()));
        assertEquals(Realm.Refusal.SAME, w.realm.bribe(w.s, ME, m.id, push, 1, w.env()));
        assertEquals(had - cost, w.ledger.balance("player:" + ME));
        assertEquals(0, w.ledger.checksum());
        int after = Realm.estimate(w.s, m).percent();
        assertTrue(push ? after > before : after < before, before + " → " + after);
        assertFalse(Realm.estimate(w.s, m).why().equals("sold") || Realm.estimate(w.s, m).whyNot().equals("sold"), "Dôvod nesmie prezradiť úplatok");
    }

    @Test
    void lobbyHasDiminishingReturnsAndTheLawLimitsIt() {
        World w = world(Form.PRESIDENTIAL_REPUBLIC);
        Motion m = pending(w);
        w.s.laws.put(Law.LOBBY, 0);
        assertEquals(Realm.Refusal.NONE, w.realm.lobby(w.s, ME, m.id, true, 2_000, w.env()));
        int one = Graft.lobby(w.s, m);
        assertEquals(Realm.Refusal.NONE, w.realm.lobby(w.s, ME, m.id, true, 2_000, w.env()));
        int two = Graft.lobby(w.s, m);
        assertTrue(one > 0 && two > one && two - one < one, one + " " + two);
        w.s.laws.put(Law.LOBBY, 1);
        assertEquals(two / 2, Graft.lobby(w.s, m));
        w.s.laws.put(Law.LOBBY, 2);
        assertEquals(Realm.Refusal.LAW_FORBIDS, w.realm.lobby(w.s, ME, m.id, true, 100, w.env()));
        assertEquals(0, w.ledger.checksum());
    }

    /** Vlastná firma dostane zákazku: prirážka ostane jej, práca sa zaplatí ľuďom, a po čase príde súd. */
    @Test
    void skimmingIsFoundFasterByAnIndependentProsecutor() {
        double[] days = new double[3];
        for (int watch = 0; watch < 3; watch++) {
            World w = world(Form.DICTATORSHIP);
            w.s.laws.put(Law.WATCH, watch);
            long has = w.ledger.balance(w.s.account());
            assertEquals(Realm.Refusal.AMOUNT, w.realm.skim(w.s, ME, has / 2, w.env()));
            assertEquals(Realm.Refusal.NONE, w.realm.skim(w.s, ME, has / 10, w.env()));
            assertEquals(Realm.Refusal.NOT_HEAD, w.realm.skim(w.s, EVA, 100, w.env()));
            assertEquals(has - has / 10, w.ledger.balance(w.s.account()));
            days[watch] = Graft.daysLeft(w.s, w.s.deals.getFirst());
        }
        System.out.println("KORUPCIA dni do súdu podľa vyšetrovania: " + days[0] + " " + days[1] + " " + days[2]);
        assertTrue(days[0] >= 10 && days[0] < 60 && days[1] > days[0] * 2);
    }

    @Test
    void verdictTakesTheMoneyBackAndTheOffice() {
        World w = world(Form.DICTATORSHIP);
        w.s.judge.honesty = 90;
        w.s.judge.skill = 95;
        w.s.mood = 60;
        assertEquals(Realm.Refusal.NONE, w.realm.skim(w.s, ME, 10_000, w.env()));
        Deal d = w.s.deals.getFirst();
        d.evidence = 99.9;
        long had = w.ledger.balance("player:" + ME);
        w.run(1);
        assertEquals(Deal.Status.CHARGED, d.status);
        assertEquals(Suit.Kind.GRAFT, w.s.suits.stream().filter(x -> x.id == d.suit).findFirst().orElseThrow().kind);
        w.run(Court.DAYS + 1);
        assertEquals(Deal.Status.PUNISHED, d.status);
        assertTrue(w.ledger.balance("player:" + ME) <= had - 15_000);
        assertTrue(w.s.citizens.get(ME).officeBan > w.day);
        assertTrue(w.s.scandal > 0 && w.s.isHead(ME), "Suverén ostáva pri moci, ale škandál cítiť v nálade");
    }

    /** Zákazka vlastnej firme: firma si nechá prirážku a desatinu ceny, ostatné dostanú ľudia. */
    @Test
    void contractPaysTheCompanyAndThePeople() {
        World w = world(Form.DICTATORSHIP);
        w.eco.companies().found(new FoundingRequest("Stavby", CompanyType.WORKSHOP, LegalForm.LLC, OwnerKind.PLAYER, ME.toString(), "player:" + ME, 20_000, "city", "city", null), w.day, 0);
        Company firm = w.eco.companies().ownedBy(OwnerKind.PLAYER, ME.toString()).getFirst();
        long state = w.ledger.balance(w.s.account()), had = w.ledger.balance(firm.accountId());
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.contract(w.s, EVA, firm.id(), 1_000, 50, w.env()));
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.contract(w.s, ME, firm.id(), 1_000, 90, w.env()));
        assertEquals(Realm.Refusal.AMOUNT, w.realm.contract(w.s, ME, firm.id(), state, 50, w.env()));
        assertEquals(Realm.Refusal.NONE, w.realm.contract(w.s, ME, firm.id(), 10_000, 50, w.env()));
        assertEquals(state - 15_000, w.ledger.balance(w.s.account()));
        assertEquals(had + 6_000, w.ledger.balance(firm.accountId()));
        assertEquals(6_000, w.s.deals.getFirst().gain);
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void coverAndConfessionAndProbe() {
        World w = world(Form.DICTATORSHIP);
        w.realm.skim(w.s, ME, 10_000, w.env());
        Deal d = w.s.deals.getFirst();
        d.evidence = 60;
        d.status = Deal.Status.RUMOUR;
        double rate = Graft.rate(w.s, d);
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.cover(w.s, EVA, d.id, w.env()));
        assertEquals(Realm.Refusal.NONE, w.realm.cover(w.s, ME, d.id, w.env()));
        assertTrue(d.evidence == 20 && d.status == Deal.Status.HIDDEN && Graft.rate(w.s, d) > rate);
        w.s.citizens.get(EVA).since = 1;
        assertEquals(Realm.Refusal.NONE, w.realm.probe(w.s, EVA, w.env()));
        assertEquals(45, d.evidence);
        assertEquals(Realm.Refusal.TOO_SOON, w.realm.probe(w.s, EVA, w.env()));
        long state = w.ledger.balance(w.s.account());
        assertEquals(Realm.Refusal.NONE, w.realm.confess(w.s, ME, d.id, w.env()));
        assertEquals(state + 12_000, w.ledger.balance(w.s.account()));
        assertEquals(Deal.Status.CONFESSED, d.status);
        assertEquals(0, w.s.citizens.get(ME).officeBan);
        assertEquals(0, w.ledger.checksum());
    }

    @Test
    void honestJudgeReportsTheBribeAndCrookedOneObeys() {
        World w = world(Form.DICTATORSHIP);
        assertEquals(Realm.Refusal.NONE, w.realm.sue(w.s, ME, EVA, 1_000, w.env()));
        Suit x = w.s.suits.getLast();
        w.s.judge.honesty = 95;
        assertEquals(Realm.Refusal.HONEST, w.realm.bribeJudge(w.s, ME, x.id, w.env()));
        assertEquals(1, w.s.deals.size());
        w.s.judge.honesty = 30;
        assertEquals(Realm.Refusal.NONE, w.realm.bribeJudge(w.s, ME, x.id, w.env()));
        x.evidence = 20;
        w.run(Court.DAYS);
        assertEquals(Suit.Status.UPHELD, x.status);
        assertNotEquals("sold", x.why);
    }

    /** Celé volebné obdobia so skorumpovaným kancelárom: peniaze sedia a skôr či neskôr príde trest. */
    @Test
    void crookedChancellorEndsInCourt() {
        World w = world(Form.CONSTITUTIONAL_MONARCHY);
        w.s.laws.put(Law.WATCH, 0);
        List<Deal> seen = new ArrayList<>();
        for (int i = 0; i < 196; i++) {
            if (w.s.chancellor != null && w.s.chancellor.player == null) w.s.chancellor.honesty = 5;
            w.run(1);
            for (Deal d : w.s.deals) if (!seen.contains(d)) seen.add(d);
        }
        System.out.println("KORUPCIA obchodov kancelárov " + seen.size() + ": " + seen.stream().map(d -> d.kind + " " + d.gain + " " + d.status).toList());
        assertTrue(seen.stream().anyMatch(d -> d.byId.isEmpty() && d.status == Deal.Status.PUNISHED));
    }
}
