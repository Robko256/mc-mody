package sk.realms.governance.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcRules;

/** Dane, rozpočet a súd na skutočnej NPC ekonomike mesta: peniaze sedia na euro a sadzby majú merateľný dôsledok. */
class FiscalTest {
    private static final UUID ME = new UUID(7, 7), OTHER = new UUID(8, 8);

    private static final class World {
        final EconomyState eco = EconomyState.fresh(300);
        final NpcRules rules = NpcRules.defaults();
        final NpcEconomy npc = NpcEconomy.create(rules);
        final Realm realm = new Realm();
        final Ledger ledger = eco.ledger();
        State s;
        long day;

        World(Form form, Consumer<State> set) {
            npc.setRegistry(eco.companies());
            for (day = 1; day < 29; day++) npc.onNewDay(ledger, eco.events(), eco.centralBank(), rules, day);
            Constitution c = Constitution.of(form);
            c.initiative = false;
            s = realm.found(new UUID(5, 5), ME, "Dev", "Mesto", c, new Flag(), 0, 64, 0, 128, 600, day);
            ledger.openAccount(s.account(), AccountKind.CITY, "", "Mesto", day);
            for (UUID id : List.of(ME, OTHER)) {
                ledger.openAccount("player:" + id, AccountKind.PLAYER, id.toString(), "", day);
                ledger.transfer(TxType.OPERATOR, Ledger.ISSUANCE, "player:" + id, 1_000, "", null, day, 0);
            }
            Citizen o = new Citizen();
            o.name = "Eva";
            s.citizens.put(OTHER, o);
            npc.setSalesTax(f -> Fiscal.salesBps(s, f.sector()));
            set.accept(s);
        }

        Fiscal.Env env() { return new Fiscal.Env(ledger, npc, eco.companies(), day); }

        World run(int days) {
            for (int i = 0; i < days; i++) {
                day++;
                npc.onNewDay(ledger, eco.events(), eco.centralBank(), rules, day);
                var h = npc.history().getLast();
                realm.newDay(s, 600, day, new Politics.Pulse(h.fulfilledBps() / 100, h.employmentBps() / 100), env());
                assertEquals(0, ledger.checksum());
                for (Account a : ledger.accounts()) if (!a.mayGoNegative()) assertTrue(a.balance() >= 0, a.id());
            }
            return this;
        }

        long money(HouseholdClass c) { return npc.groupsOf(c).stream().map(HouseholdGroup::accountId).mapToLong(ledger::balance).sum(); }

        long week(boolean in) { return Fiscal.last(s).stream().mapToLong(d -> in ? d.taxes() : d.spent()).sum(); }

        String line(String name) {
            var h = npc.history().getLast();
            return name + ": dane/týždeň " + week(true) + ", výdavky " + week(false) + ", zárobky/týždeň " + Fiscal.last(s).stream().mapToLong(d -> d.earned).sum() + ", pokladnica " + ledger.balance(s.account())
                    + ", chudobní " + money(HouseholdClass.POOR) + ", potreby " + h.fulfilledBps() / 100 + " %, práca " + h.employmentBps() / 100 + " %, firmy " + h.activeFirms() + ", úniky " + s.evasion + " %, nálada " + s.mood + " " + s.moodWhy;
        }
    }

    private static void all(State s, int rate) { for (Tax t : Tax.values()) s.taxes.put(t, rate); }

    private static void split(State s, int... parts) { for (Spend x : Spend.values()) s.budget.put(x, parts[x.ordinal()]); }

    @Test
    void ratesHaveMeasurableConsequences() {
        World none = new World(Form.DICTATORSHIP, s -> { }).run(84);
        World mild = new World(Form.DICTATORSHIP, s -> { all(s, 15); split(s, 30, 30, 10, 0, 20); }).run(84);
        World hard = new World(Form.DICTATORSHIP, s -> { all(s, 50); split(s, 30, 30, 10, 0, 20); }).run(84);
        World hoard = new World(Form.DICTATORSHIP, s -> all(s, 30)).run(84);
        World sales = new World(Form.DICTATORSHIP, s -> s.taxes.put(Tax.SALES, 30)).run(84);
        for (var w : Map.of("bez daní", none, "15 % a služby", mild, "50 % a služby", hard, "30 % do pokladnice", hoard, "len predaj 30 %", sales).entrySet()) System.out.println("DANE " + w.getValue().line(w.getKey()));
        assertEquals(0, none.week(true));
        assertTrue(mild.week(true) > 0 && mild.week(false) > 0);
        assertTrue(hard.week(true) > mild.week(true), "Vyššia sadzba má priniesť viac");
        assertTrue(hard.s.mood < mild.s.mood - 10, "Ťažké dane majú ľudí hnevať");
        assertTrue(hard.s.evasion > mild.s.evasion);
        assertTrue(mild.s.mood >= none.s.mood - 3, "Mierne dane so službami nemajú štát poškodiť");
        assertTrue(hoard.npc.history().getLast().fulfilledBps() < none.npc.history().getLast().fulfilledBps(), "Peniaze ležiace v pokladnici majú mestu chýbať");
    }

    /** Každé euro sa zdaní raz a presne podľa sadzby. */
    @Test
    void incomeIsTaxedOnceToTheEuro() {
        World w = new World(Form.DICTATORSHIP, s -> s.taxes.put(Tax.INCOME, 20)).run(1);
        String me = "player:" + ME;
        w.ledger.transfer(TxType.WAGE, w.npc.firms().getFirst().accountId(), me, 10, "", null, w.day, 0);
        w.ledger.transfer(TxType.TRANSFER, "player:" + OTHER, me, 500, "", null, w.day, 0);
        w.run(1);
        assertEquals(1_000 + 10 + 500 - 2, w.ledger.balance(me));
        w.run(3);
        assertEquals(1_508, w.ledger.balance(me));
    }

    @Test
    void progressiveTaxAndFreeFood() {
        World w = new World(Form.DICTATORSHIP, s -> all(s, 40));
        assertEquals(40, Fiscal.income(w.s, HouseholdClass.RICH));
        assertEquals(4_000, Fiscal.salesBps(w.s, sk.realms.economy.npc.Sector.FOOD));
        int before = Fiscal.pain(w.s);
        w.s.laws.put(Law.SCALE, 1);
        w.s.laws.put(Law.FOOD, 1);
        assertEquals(20, Fiscal.income(w.s, HouseholdClass.POOR));
        assertEquals(60, Fiscal.income(w.s, HouseholdClass.RICH));
        assertEquals(0, Fiscal.salesBps(w.s, sk.realms.economy.npc.Sector.FOOD));
        assertTrue(Fiscal.pain(w.s) < before);
    }

    @Test
    void taxesAndBudgetFollowTheConstitution() {
        World w = new World(Form.PARLIAMENTARY_REPUBLIC, s -> { });
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.tax(w.s, ME, Tax.INCOME, 17, w.day));
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.tax(w.s, ME, Tax.INCOME, 55, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.tax(w.s, ME, Tax.INCOME, 15, w.day));
        assertEquals(Realm.Refusal.PENDING, w.realm.tax(w.s, ME, Tax.INCOME, 20, w.day));
        assertEquals(0, w.s.tax(Tax.INCOME));
        assertEquals(Realm.Refusal.BUDGET, w.realm.budget(w.s, ME, Map.of(Spend.WELFARE, 60, Spend.ORDER, 50), w.day));
        Motion m = w.s.motions.getLast();
        w.run(1);
        assertTrue(m.status != Motion.Status.OPEN);
        assertEquals(m.status == Motion.Status.PASSED ? 15 : 0, w.s.tax(Tax.INCOME));
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.grant(w.s, OTHER, Spend.WELFARE, 10, w.env()));
    }

    /** NPC strany samy menia dane aj rozpočet, ak im to ústava dovolí. */
    @Test
    void partiesMoveTaxesOnTheirOwn() {
        int changed = 0, budgets = 0;
        for (int n = 0; n < 6; n++) {
            World w = new World(Form.PARLIAMENTARY_REPUBLIC, s -> { });
            w.s.id = new UUID(n, n * 31L);
            w.ledger.openAccount(w.s.account(), AccountKind.CITY, "", "Mesto", w.day);
            w.s.constitution.initiative = true;
            w.run(126);
            if (w.s.records.stream().anyMatch(r -> r.key().startsWith("tax."))) changed++;
            if (w.s.records.stream().anyMatch(r -> r.key().equals("budget"))) budgets++;
            System.out.println("STRANY " + w.s.taxes + " " + w.s.budget + " " + w.line("štát " + n));
        }
        assertTrue(changed >= 3 && budgets >= 1, changed + " " + budgets);
    }

    @Test
    void refundSuitUsesTheLedger() {
        World w = new World(Form.DICTATORSHIP, s -> { });
        w.run(1);
        w.s.judge.skill = 100;
        w.s.judge.honesty = 90;
        String me = "player:" + ME, other = "player:" + OTHER;
        w.ledger.transfer(TxType.TRANSFER, me, other, 300, "", null, w.day, 0);
        assertEquals(Realm.Refusal.NONE, w.realm.sue(w.s, ME, OTHER, 300, w.env()));
        assertEquals(Realm.Refusal.PENDING, w.realm.sue(w.s, ME, OTHER, 300, w.env()));
        Suit x = w.s.suits.stream().filter(y -> y.kind == Suit.Kind.REFUND).findFirst().orElseThrow();
        assertEquals(80, x.evidence);
        assertEquals(1_000 - 300 - 15, w.ledger.balance(me));
        assertEquals(Realm.Refusal.NOT_FOUND, w.realm.answer(w.s, ME, x.id, true));
        assertEquals(Realm.Refusal.NONE, w.realm.answer(w.s, OTHER, x.id, false));
        w.run(3);
        assertEquals(Suit.Status.UPHELD, x.status);
        assertEquals(985, w.ledger.balance(me));
        assertEquals(1_000 - 30, w.ledger.balance(other), "Popieranie jasnej veci stojí pokutu 10 %");
        // Bez platby v knihe niet dôkazu.
        assertEquals(Realm.Refusal.NONE, w.realm.sue(w.s, OTHER, ME, 400, w.env()));
        w.run(3);
        assertEquals(Suit.Status.DISMISSED, w.s.suits.stream().filter(y -> y.kind == Suit.Kind.REFUND).reduce((a, b) -> b).orElseThrow().status);
    }

    /** Kto nezaplatí, tomu dlh narastie, exekútor ho strhne hneď, ako má peniaze, a po dvoch týždňoch príde zákaz. */
    @Test
    void debtsReachBailiffAndBan() {
        World w = new World(Form.DICTATORSHIP, s -> { });
        w.run(1);
        String other = "player:" + OTHER;
        w.ledger.transfer(TxType.TRANSFER, other, "player:" + ME, 1_000, "", null, w.day, 0);
        Fiscal.debt(w.s, other, w.s.account(), OTHER.toString(), 200, w.day);
        w.run(8);
        assertTrue(w.s.debts.getFirst().bailiff);
        assertEquals(220, w.s.debts.getFirst().left);
        assertEquals(0, w.s.citizens.get(OTHER).businessBan);
        w.run(7);
        assertTrue(w.s.citizens.get(OTHER).businessBan > w.day);
        w.ledger.transfer(TxType.TRANSFER, "player:" + ME, other, 500, "", null, w.day, 0);
        w.run(1);
        assertTrue(w.s.debts.isEmpty());
        assertEquals(280, w.ledger.balance(other));
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.pardon(w.s, OTHER, OTHER, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.pardon(w.s, ME, OTHER, w.day));
        assertEquals(0, w.s.citizens.get(OTHER).businessBan);
    }

    @Test
    void imperatorIsVoluntaryAndRecorded() {
        World w = new World(Form.PRESIDENTIAL_REPUBLIC, s -> s.constitution.regime = Regime.SANDBOX);
        assertEquals(Realm.Refusal.CHEATS_OFF, w.realm.cheat(w.s, ME, Realm.Cheat.MOOD, 90, w.day));
        assertEquals(Realm.Refusal.NOT_HEAD, w.realm.cheat(w.s, OTHER, Realm.Cheat.ON, 0, w.day));
        assertEquals(Realm.Refusal.NONE, w.realm.cheat(w.s, ME, Realm.Cheat.ON, 0, w.day));
        assertTrue(w.s.headContested());
        w.realm.cheat(w.s, ME, Realm.Cheat.GUARD, 0, w.day);
        assertFalse(w.s.headContested());
        w.realm.cheat(w.s, ME, Realm.Cheat.INSTANT, 0, w.day);
        assertEquals(Realm.Refusal.NONE, w.realm.tax(w.s, ME, Tax.LAND, 10, w.day));
        assertEquals(10, w.s.tax(Tax.LAND));
        Party weak = w.s.parties.stream().min(java.util.Comparator.comparingInt(p -> w.s.seats(p.id))).orElseThrow();
        w.realm.cheat(w.s, ME, Realm.Cheat.WINNER, weak.id, w.day);
        Politics.council(w.s, new Random(1), w.day, new java.util.ArrayList<>());
        assertTrue(w.s.seats(weak.id) * 2 > w.s.council.size(), "Určená strana nemá väčšinu");
        Election e = w.s.elections.getLast();
        assertEquals(e.electorate, e.lines.stream().mapToInt(Election.Line::votes).sum());
        assertTrue(w.s.records.stream().filter(r -> r.key().startsWith("cheat.")).count() >= 4);
    }
}
