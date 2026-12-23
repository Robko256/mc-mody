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
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.NpcCodecs;

/** NPC ekonomika: domácnosti, banky a firmy v jednej knihe, stabilita, vznik a krach firiem, uloženie. */
class NpcEconomyTest {
    private record World(Ledger ledger, EventJournal events, CentralBank cb, NpcRules rules, NpcEconomy npc) {
        void run(long from, long to) {
            for (long d = from; d <= to; d++) npc.onNewDay(ledger, events, cb, rules, d);
        }

        long outstandingLoans() {
            long sum = 0;
            for (NpcBank b : npc.banks()) sum -= ledger.balance(b.creditAccountId());
            return sum;
        }
    }

    private static World world(NpcRules rules) {
        return new World(new Ledger(), new EventJournal(), new CentralBank(300), rules, NpcEconomy.create(rules));
    }

    @Test
    void sixteenGroupsTwoBanksEightFirms() {
        World w = world(NpcRules.defaults());
        assertEquals(16, w.npc().groups().size());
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
        long issued = w.ledger().balance(Ledger.ISSUANCE);
        w.run(2, 120);
        // Nové peniaze vznikajú len úvermi bánk (z vkladov, cez úverový účet) a zanikajú splátkami;
        // bez núdzových úverov CB sa emisný účet nehýbe.
        assertTrue(w.cb().loans().isEmpty(), () -> "cb loans " + w.cb().loans() + " " + w.events().recent(5, e -> e.type().contains("emergency") || e.type().contains("bank")));
        assertEquals(issued, w.ledger().balance(Ledger.ISSUANCE));
        assertEquals(w.ledger().moneySupply(), -issued + w.outstandingLoans());
        assertEquals(0, w.ledger().checksum());
        assertEquals(0, w.ledger().balance(w.npc().clearingAccountId()));
        for (Account a : w.ledger().accounts()) if (!a.mayGoNegative()) assertTrue(a.balance() >= 0, a.id());
        assertEquals(1, w.ledger().journal().stream().filter(t -> t.type() == TxType.NPC_SEED).count());
        assertTrue(w.events().recent(10_000, e -> e.type().equals("npc_tx_rejected")).isEmpty(), () -> "rejected " + w.events().recent(3, e -> e.type().equals("npc_tx_rejected")));
    }

    @Test
    void economyStaysAliveForAYear() {
        World w = world(NpcRules.defaults());
        w.run(1, 360);
        NpcEconomy.DaySummary last = w.npc().history().getLast();
        assertTrue(last.employmentBps() > 5_000 && last.employmentBps() <= 10_000, "zamestnanosť " + last.employmentBps());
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
        assertEquals(1, w.npc().advanceTo(w.ledger(), w.events(), w.cb(), w.rules(), 1));
        int journal = w.ledger().journal().size();
        assertEquals(0, w.npc().advanceTo(w.ledger(), w.events(), w.cb(), w.rules(), 1));
        assertEquals(journal, w.ledger().journal().size());
        // Dlhá prestávka (vypnutá hra, zmena času) sa nedobieha.
        assertEquals(1, w.npc().advanceTo(w.ledger(), w.events(), w.cb(), w.rules(), 500));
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
        assertTrue(greedy.share("merchant") - greedyBefore > 800, "presun za 28 dní " + (greedy.share("merchant") - greedyBefore) + " sadzba " + w.npc().bank("merchant").depositRateBps());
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
        // (Stredná trieda a bohatí si to môžu dovoliť – domácnosti míňajú len to, čo si rozložia do výplaty.)
        rules.needs[HouseholdClass.MIDDLE.ordinal()][Sector.CRAFTS.ordinal()] = 400;
        rules.needs[HouseholdClass.RICH.ordinal()][Sector.CRAFTS.ordinal()] = 1_500;
        World w = world(rules);
        w.run(1, 7);
        List<NpcFirm> founded = w.npc().firms().stream().filter(f -> !f.founding()).toList();
        assertFalse(founded.isEmpty(), "nová firma");
        NpcFirm firm = founded.getFirst();
        assertTrue(w.ledger().balance(firm.accountId()) > 0);
        assertEquals(1, w.events().recent(1_000, e -> e.type().equals("npc_firm_founded")).size());

        // Firma bez tržieb krachuje postupne: ťažkosti → reštrukturalizácia → konkurz → zánik; platí aj pre zakladajúce.
        NpcRules noMining = NpcRules.defaults();
        noMining.craftsInputBps = 0; // remeslá nepotrebujú suroviny → baníctvo nemá odbyt
        noMining.housingInputBps = 0;
        World b = world(noMining);
        b.run(1, 1);
        NpcFirm doomed = new NpcFirm("test_doomed", Sector.MINING, FirmStyle.SPECULATIVE, "city", "realms_economy.npc.new_firm.mining",
                "kral", false, 1, 10, 200);
        addFirm(b.npc(), doomed);
        b.ledger().openAccount(doomed.accountId(), sk.realms.economy.core.AccountKind.COMPANY, "", "x", 1);
        List<Integer> stages = new ArrayList<>();
        for (long d = 2; d <= 120 && doomed.active(); d++) {
            b.run(d, d);
            if (stages.isEmpty() || stages.getLast() != doomed.distress()) stages.add(doomed.distress());
        }
        assertFalse(doomed.active());
        assertEquals(List.of(0, 1, 2, 3), stages, "stupne krachu");
        assertTrue(doomed.workers() < 10, "pri reštrukturalizácii prepúšťa");
        assertEquals(0, b.ledger().balance(doomed.accountId()));
        assertEquals(0, doomed.loan());
        assertEquals(1, b.events().recent(1_000, e -> e.type().equals("npc_firm_bankrupt") && doomed.accountId().equals(e.subject())).size());
        b.run(121, 200);
        NpcFirm mine = b.npc().firm("zelezne_vrchy");
        assertTrue(mine.distress() > 0 || !mine.active(), "zakladajúca firma bez odbytu tiež upadá");
        assertEquals(0, b.ledger().checksum());
        for (Account a : b.ledger().accounts()) if (!a.mayGoNegative()) assertTrue(a.balance() >= 0, a.id());
    }

    @Test
    void wagesArePaidWeekly() {
        World w = world(NpcRules.defaults());
        w.run(1, 21);
        List<sk.realms.economy.core.Transaction> wages = w.ledger().journal().stream().filter(t -> t.type() == TxType.WAGE).toList();
        assertEquals(3, wages.size(), "výplata raz za 7 dní");
        for (sk.realms.economy.core.Transaction t : wages) assertEquals(0, t.gameDay() % 7, "deň výplaty " + t.gameDay());
        // Domácnosť si výplatu rozloží: potreby sú pokryté aj deň pred výplatou.
        assertTrue(w.npc().history().getLast().fulfilledBps() > 9_000, "potreby pred výplatou");
    }

    @Test
    void dividendsGoToOwnersByShares() {
        World w = world(NpcRules.defaults());
        NpcFirm firm = w.npc().firm("zlaty_klas");
        int total = firm.owners().values().stream().mapToInt(Integer::intValue).sum();
        assertEquals(10_000, total);
        assertTrue(firm.owners().keySet().stream().noneMatch(id -> id.contains("none_")), "chudobní nevlastnia");
        w.run(1, 70);
        List<sk.realms.economy.core.Transaction> paid = w.ledger().journal().stream().filter(t -> t.type() == TxType.DIVIDEND).toList();
        assertFalse(paid.isEmpty());
        for (sk.realms.economy.core.Transaction t : paid) {
            for (sk.realms.economy.core.Leg leg : t.legs()) {
                assertTrue(leg.to().contains("trained_") || leg.to().contains("master_") || leg.to().contains("expert_"), leg.to());
            }
        }
    }

    @Test
    void bankLendsFromDepositsCreatingMoney() {
        World w = world(NpcRules.defaults());
        w.run(1, 1);
        NpcFirm firm = w.npc().firm("kovacsky_cech");
        NpcBank bank = w.npc().bank(firm.bankId());
        long supply = w.ledger().moneySupply();
        long loansBefore = w.outstandingLoans();
        w.ledger().transfer(TxType.TRANSFER, firm.accountId(), "household:city:expert_greedy", w.ledger().balance(firm.accountId()),
                "test", null, 1, 0);
        w.run(2, 2);
        assertTrue(w.outstandingLoans() > loansBefore, "banka požičala");
        assertTrue(w.ledger().balance(bank.creditAccountId()) < 0);
        assertTrue(w.ledger().moneySupply() > supply, "úver vytvoril nové peniaze");
        assertEquals(0, w.ledger().checksum());
    }

    @Test
    void bankRunEndsInFailureWithoutCentralBankHelp() {
        NpcRules rules = NpcRules.defaults();
        rules.cbEmergencyLimit = 0;
        World w = world(rules);
        w.run(1, 7);
        NpcBank merchant = w.npc().bank("merchant");
        long deposits = w.npc().allDeposits(w.ledger(), "merchant");
        assertTrue(deposits > 0);
        merchant.setReputation(5); // klebeta / škandál: dôvera padne
        w.run(8, 120);
        assertFalse(merchant.active(), "Kupecká banka skrachovala");
        assertFalse(w.events().recent(10_000, e -> e.type().equals("npc_bank_failed")).isEmpty());
        for (HouseholdGroup g : w.npc().groups()) assertEquals(0, g.share("merchant"), g.key());
        for (NpcFirm f : w.npc().firms()) assertNotEquals("merchant", f.bankId());
        assertEquals(0, w.ledger().balance(merchant.creditAccountId()));
        assertTrue(w.npc().bank("city").active());
        assertEquals(0, w.ledger().checksum());
        // Mestská banka je systémová: CB ju pri rune zachráni úverom.
        World c = world(NpcRules.defaults());
        c.run(1, 7);
        c.npc().bank("city").setReputation(5);
        c.run(8, 60);
        assertTrue(c.npc().bank("city").active());
    }

    @Test
    void firmsAreInCityRegistryAndResultsComeFromIt() {
        World w = world(NpcRules.defaults());
        sk.realms.economy.core.company.CompanyRegistry registry = new sk.realms.economy.core.company.CompanyRegistry();
        registry.attach(w.ledger(), w.events());
        w.npc().setRegistry(registry);
        for (long d = 1; d <= 14; d++) {
            w.npc().onNewDay(w.ledger(), w.events(), w.cb(), w.rules(), d);
            registry.onNewDay(d);
        }
        assertTrue(registry.register("city").size() >= 8);
        for (NpcFirm f : w.npc().firms()) {
            var company = registry.company(f.companyId()).orElseThrow();
            assertEquals(sk.realms.economy.core.company.OwnerKind.NPC, company.ownerKind());
            assertEquals(company.accountId(), f.accountId());
            assertTrue(w.ledger().balance(f.accountId()) > 0, f.id());
        }
        NpcFirm mill = w.npc().firm("zlaty_klas");
        var report = registry.currentPeriod(mill.companyId(), 14);
        assertTrue(report.revenue() > 0, "tržby z nákupov domácností");
        assertTrue(report.wages() > 0, "mzdy NPC zamestnancom");
        assertEquals(0, w.ledger().checksum());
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
        assertEquals(w.npc().bank("merchant").active(), loaded.bank("merchant").active());
        assertEquals(w.npc().firms().getFirst().owners(), loaded.firms().getFirst().owners());
        assertEquals(w.npc().firms().getFirst().distress(), loaded.firms().getFirst().distress());
        assertEquals(w.npc().firms().getFirst().companyId(), loaded.firms().getFirst().companyId());
        // Načítaný stav pokračuje rovnako ako pôvodný (deterministické).
        Ledger copy = sk.realms.economy.world.EconomyCodecs.LEDGER.parse(NbtOps.INSTANCE,
                sk.realms.economy.world.EconomyCodecs.LEDGER.encodeStart(NbtOps.INSTANCE, w.ledger()).getOrThrow()).getOrThrow();
        CentralBank copyCb = new CentralBank(300);
        w.run(16, 20);
        for (long d = 16; d <= 20; d++) loaded.onNewDay(copy, new EventJournal(), copyCb, w.rules(), d);
        assertEquals(w.ledger().balance(w.npc().firms().getFirst().accountId()), copy.balance(loaded.firms().getFirst().accountId()));
        long groupMoney = 0;
        for (HouseholdGroup g : loaded.groups()) groupMoney += copy.balance(g.accountId());
        assertNotEquals(0, groupMoney);
        assertEquals(w.npc().groups().getFirst().loanTotal(), loaded.groups().getFirst().loanTotal());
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
