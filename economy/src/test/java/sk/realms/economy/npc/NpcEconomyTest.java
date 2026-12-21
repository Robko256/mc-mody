package sk.realms.economy.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.NpcCodecs;

/** NPC ekonomika: domácnosti, banky a firmy v jednej knihe, stabilita, vznik a krach firiem, uloženie. */
class NpcEconomyTest {
    private record World(Ledger ledger, EventJournal events, NpcRules rules, NpcEconomy npc) {
        void run(long from, long to) {
            for (long d = from; d <= to; d++) npc.onNewDay(ledger, events, rules, d);
        }
    }

    private static World world(NpcRules rules) {
        return new World(new Ledger(), new EventJournal(), rules, NpcEconomy.create(rules));
    }

    @Test
    void twelveGroupsTwoBanksEightFirms() {
        World w = world(NpcRules.defaults());
        assertEquals(12, w.npc().groups().size());
        assertEquals(2, w.npc().banks().size());
        assertEquals(8, w.npc().firms().size());
        int total = 0;
        for (HouseholdGroup g : w.npc().groups()) {
            total += g.households();
            int shares = g.bankShares().values().stream().mapToInt(Integer::intValue).sum();
            assertEquals(10_000, shares, g.key());
        }
        assertEquals(NpcRules.defaults().totalHouseholds(), total);
    }

    @Test
    void seedOnceAndMoneyIsConserved() {
        World w = world(NpcRules.defaults());
        w.run(1, 1);
        long supply = w.ledger().moneySupply();
        assertTrue(supply > 0);
        assertTrue(w.npc().seeded());
        w.run(2, 120);
        // NPC toky len presúvajú peniaze: žiadne nové nevznikajú ani nezanikajú.
        assertEquals(supply, w.ledger().moneySupply());
        assertEquals(0, w.ledger().checksum());
        assertEquals(0, w.ledger().balance(w.npc().clearingAccountId()));
        for (Account a : w.ledger().accounts()) if (!a.mayGoNegative()) assertTrue(a.balance() >= 0, a.id());
        assertEquals(1, w.ledger().journal().stream().filter(t -> t.type() == TxType.NPC_SEED).count());
        assertTrue(w.events().recent(10_000, e -> e.type().equals("npc_tx_rejected")).isEmpty());
    }

    @Test
    void economyStaysAliveForAYear() {
        World w = world(NpcRules.defaults());
        w.run(1, 360);
        NpcEconomy.DaySummary last = w.npc().history().getLast();
        assertTrue(last.employmentBps() > 5_000 && last.employmentBps() < 9_500, "zamestnanosť " + last.employmentBps());
        assertTrue(last.fulfilledBps() > 8_500, "potreby " + last.fulfilledBps());
        assertTrue(last.activeFirms() >= 8);
        for (HouseholdClass c : HouseholdClass.values()) {
            long money = 0;
            for (HouseholdGroup g : w.npc().groupsOf(c)) money += w.ledger().balance(g.accountId());
            assertTrue(money > 0, c.key());
        }
        assertEquals(NpcEconomy.HISTORY_DAYS, w.npc().history().size());
        // Výsledky firiem raz za 7 dní (podklad pre burzu a nástenku).
        assertFalse(w.events().recent(100, e -> e.type().equals("npc_firm_week")).isEmpty());
    }

    @Test
    void sameDayTwiceIsProcessedOnce() {
        World w = world(NpcRules.defaults());
        assertEquals(1, w.npc().advanceTo(w.ledger(), w.events(), w.rules(), 1));
        int journal = w.ledger().journal().size();
        assertEquals(0, w.npc().advanceTo(w.ledger(), w.events(), w.rules(), 1));
        assertEquals(journal, w.ledger().journal().size());
        // Dlhá prestávka (vypnutá hra, zmena času) sa nedobieha.
        assertEquals(1, w.npc().advanceTo(w.ledger(), w.events(), w.rules(), 500));
    }

    @Test
    void depositsMoveSlowlyToBetterBankAndLoyalStay() {
        World w = world(NpcRules.defaults());
        w.run(1, 1);
        HouseholdGroup greedy = group(w.npc(), HouseholdClass.MIDDLE, Temperament.GREEDY);
        HouseholdGroup loyal = group(w.npc(), HouseholdClass.MIDDLE, Temperament.LOYAL);
        int greedyBefore = greedy.share("merchant");
        int loyalBefore = loyal.share("merchant");
        w.npc().bank("merchant").setDepositRate(60);
        w.npc().bank("merchant").setReputation(90);
        w.run(2, 2);
        int greedyDay = greedy.share("merchant") - greedyBefore;
        assertTrue(greedyDay > 0 && greedyDay < 500, "presun za deň " + greedyDay);
        w.run(3, 30);
        assertTrue(greedy.share("merchant") - greedyBefore > 1_000);
        assertTrue(loyal.share("merchant") - loyalBefore < greedy.share("merchant") - greedyBefore);
        assertTrue(w.npc().deposits(w.ledger(), "merchant") > 0);
    }

    @Test
    void marketIndexRaisesWhatHouseholdsPay() {
        World cheap = world(NpcRules.defaults());
        World dear = world(NpcRules.defaults());
        List<Long> reported = new ArrayList<>();
        dear.npc().setMarket(new MarketPort() {
            @Override public int priceIndexBps(String city, Sector sector, long day) { return sector == Sector.FOOD ? 15_000 : 10_000; }
            @Override public void reportConsumption(String city, Sector sector, long units, long money, long day) {
                if (sector == Sector.FOOD) reported.add(money);
            }
        });
        cheap.run(1, 3);
        dear.run(1, 3);
        String food = cheap.npc().firm("zlaty_klas").accountId();
        assertTrue(dear.ledger().balance(food) > cheap.ledger().balance(food));
        assertEquals(3, reported.size());
        assertTrue(reported.getFirst() > 0);
    }

    @Test
    void shortageFoundsNewFirmAndFailingFirmGoesBankrupt() {
        NpcRules rules = NpcRules.defaults();
        // Mesto s veľkým dopytom po remeslách a firmou, ktorá ich nestíha vyrábať.
        rules.needs[HouseholdClass.POOR.ordinal()][Sector.CRAFTS.ordinal()] = 200;
        World w = world(rules);
        w.run(1, 7);
        List<NpcFirm> founded = w.npc().firms().stream().filter(f -> !f.founding()).toList();
        assertFalse(founded.isEmpty(), "nová firma");
        NpcFirm firm = founded.getFirst();
        assertTrue(w.ledger().balance(firm.accountId()) > 0);
        assertEquals(1, w.events().recent(100, e -> e.type().equals("npc_firm_founded")).size());

        // Firma bez tržieb a s vyčerpaným úverom po 3 stratových týždňoch skrachuje; zvyšok peňazí ide banke.
        NpcRules noMining = NpcRules.defaults();
        noMining.craftsInputBps = 0; // remeslá nepotrebujú suroviny → baníctvo nemá odbyt
        World b = world(noMining);
        b.run(1, 1);
        NpcFirm doomed = new NpcFirm("test_doomed", Sector.MINING, FirmStyle.SPECULATIVE, "city", "realms_economy.npc.new_firm.mining",
                "kral", false, 1, 10, 200);
        addFirm(b.npc(), doomed);
        b.ledger().openAccount(doomed.accountId(), sk.realms.economy.core.AccountKind.COMPANY, "", "x", 1);
        b.run(2, 60);
        assertFalse(doomed.active());
        assertTrue(b.npc().firm("zelezne_vrchy").active(), "zakladajúca firma mesta nekrachuje");
        assertEquals(0, b.ledger().balance(doomed.accountId()));
        assertEquals(0, doomed.loan());
        assertEquals(1, b.events().recent(100, e -> e.type().equals("npc_firm_bankrupt")).size());
        assertEquals(0, b.ledger().checksum());
    }

    @Test
    void saveAndLoadKeepsEverything() {
        World w = world(NpcRules.defaults());
        w.run(1, 15);
        NpcState state = new NpcState(w.npc());
        Tag tag = NpcCodecs.STATE.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        NpcEconomy loaded = NpcCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow().city();
        assertEquals(w.npc().lastProcessedDay(), loaded.lastProcessedDay());
        assertEquals(w.npc().history(), loaded.history());
        assertEquals(w.npc().firms().size(), loaded.firms().size());
        for (int i = 0; i < loaded.firms().size(); i++) {
            NpcFirm a = w.npc().firms().get(i);
            NpcFirm b = loaded.firms().get(i);
            assertEquals(a.workers(), b.workers());
            assertEquals(a.priceCenti(), b.priceCenti());
            assertEquals(a.revenueWeek(), b.revenueWeek());
            assertEquals(a.lastWeekProfit(), b.lastWeekProfit());
        }
        for (int i = 0; i < loaded.groups().size(); i++) {
            assertEquals(w.npc().groups().get(i).bankShares(), loaded.groups().get(i).bankShares());
            assertEquals(w.npc().groups().get(i).spending(), loaded.groups().get(i).spending());
        }
        assertEquals(w.npc().bank("merchant").depositRateBps(), loaded.bank("merchant").depositRateBps());
        // Načítaný stav pokračuje rovnako ako pôvodný (deterministické).
        Ledger copy = sk.realms.economy.world.EconomyCodecs.LEDGER.parse(NbtOps.INSTANCE,
                sk.realms.economy.world.EconomyCodecs.LEDGER.encodeStart(NbtOps.INSTANCE, w.ledger()).getOrThrow()).getOrThrow();
        w.run(16, 20);
        for (long d = 16; d <= 20; d++) loaded.onNewDay(copy, new EventJournal(), w.rules(), d);
        assertEquals(w.ledger().balance(w.npc().firms().getFirst().accountId()), copy.balance(loaded.firms().getFirst().accountId()));
        assertNotEquals(0, copy.balance(loaded.groups().getFirst().accountId()));
    }

    private static HouseholdGroup group(NpcEconomy npc, HouseholdClass c, Temperament t) {
        for (HouseholdGroup g : npc.groups()) if (g.householdClass() == c && g.temperament() == t) return g;
        throw new AssertionError();
    }

    private static void addFirm(NpcEconomy npc, NpcFirm firm) {
        List<NpcFirm> firms = new ArrayList<>(npc.firms());
        firms.add(firm);
        npc.restore(npc.seeded(), npc.lastProcessedDay(), npc.nextFirmNo(), new ArrayList<>(npc.groups()), firms,
                new ArrayList<>(npc.banks()), npc.history(), npc.demandWeek().clone(), npc.soldWeek().clone());
    }
}
