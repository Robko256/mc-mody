package sk.realms.economy.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.EconomyCodecs;
import sk.realms.economy.world.NpcCodecs;
import sk.realms.economy.world.PlayerBankService;

/** Banka hráča (17, bod 4): založenie, klienti, automat úverov, ručné schválenie, rezervy a dohľad, výber zisku, uloženie. */
class PlayerBankTest {
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-0000000000b1");

    private static final class World {
        final EconomyState state = EconomyState.fresh(300);
        final NpcRules rules = NpcRules.defaults();
        final NpcEconomy npc = NpcEconomy.create(rules);
        long day;

        void run(int days) {
            for (int i = 0; i < days; i++) {
                day++;
                PlayerBankService.wire(state, npc, rules, day);
                npc.onNewDay(state.ledger(), state.events(), state.centralBank(), rules, day);
                state.companies().onNewDay(day);
            }
        }

        Ledger ledger() { return state.ledger(); }
    }

    /** Svet po 7 dňoch a hráč s 700 000 €, ktorý založí banku (a.s., plná licencia). */
    private static World withBank() {
        World w = new World();
        w.run(7);
        Account acc = w.state.playerAccount(OWNER, "Simon", w.day);
        w.ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, acc.id(), 700_000)), "test", null, w.day, 0);
        CompanyResult r = w.state.companies().found(new FoundingRequest("Banka Simon", CompanyType.BANK, LegalForm.JOINT_STOCK,
                OwnerKind.PLAYER, OWNER.toString(), acc.id(), 600_000, "city", "city", "found-bank"), w.day, 0);
        assertTrue(r.ok(), () -> "založenie: " + r.refusal());
        PlayerBankService.wire(w.state, w.npc, w.rules, w.day);
        return w;
    }

    private static NpcBank bank(World w) {
        NpcBank b = w.npc.playerBanks().getFirst();
        assertNotNull(b);
        return b;
    }

    @Test
    void foundedBankJoinsCityWithOwnNetworkAndCapitalAsReserves() {
        World w = withBank();
        NpcBank b = bank(w);
        assertTrue(b.isPlayer());
        assertEquals(OWNER.toString(), b.owner());
        assertEquals("Banka Simon", b.displayName());
        assertTrue(b.accountId().startsWith(Company.ACCOUNT_PREFIX));
        assertEquals(600_000, w.ledger().balance(b.accountId()));
        assertNotNull(w.state.bank(b.id()), "sieť bánk (karty, terminály) pozná banku hráča");
        assertEquals(3, w.npc.banks().size());
        // Druhé prepojenie nič nezdvojí.
        PlayerBankService.wire(w.state, w.npc, w.rules, w.day);
        assertEquals(3, w.npc.banks().size());
    }

    @Test
    void ownerClosesBankAndNobodyLosesDeposit() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setProducts(BankProducts.Template.PREMIUM.products().with(1, 60));
        b.setNetwork(2, 2);
        w.run(28);
        long homes = 0, after = 0, own = w.ledger().balance(b.accountId());
        for (HouseholdGroup g : w.npc.groups()) homes += w.ledger().balance(g.accountId());
        assertTrue(w.npc.deposits(w.ledger(), b.id()) > 0);
        assertTrue(w.npc.windDown(w.ledger(), w.state.events(), b, w.day));
        for (HouseholdGroup g : w.npc.groups()) after += w.ledger().balance(g.accountId());
        assertEquals(homes, after);
        assertEquals(own, w.ledger().balance(b.accountId()), "rezervy ostávajú majiteľovi");
        assertEquals(0, w.npc.deposits(w.ledger(), b.id()));
        assertTrue(!b.active() && w.npc.firms().stream().noneMatch(f -> f.bankId().equals(b.id())));
        assertEquals(0, w.ledger().balance(b.creditAccountId()));
        assertEquals(0, w.ledger().checksum());
        w.run(7);
        assertEquals(0, w.ledger().checksum());
    }

    @Test
    void withoutNetworkNoClientsWithNetworkDepositsArrive() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setProducts(BankProducts.Template.PREMIUM.products().with(1, 60));
        w.run(14);
        assertEquals(0, w.npc.deposits(w.ledger(), b.id()), "bez pobočky a bankomatu nikto");
        b.setNetwork(2, 2);
        w.run(28);
        assertTrue(w.npc.deposits(w.ledger(), b.id()) > 0, "s pobočkami prichádzajú vklady");
        assertTrue(w.npc.clients(b.id()) > 0);
        assertEquals(0, w.ledger().checksum());
    }

    @Test
    void firmsSwitchToCheaperLoansAndAutomatApprovesWithinLimit() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(1, 1);
        b.setProducts(new BankProducts(0, 5, 0, 0, 20, 26, 1_000_000, 10_000));
        w.run(35);
        long switched = w.npc.firms().stream().filter(f -> f.bankId().equals(b.id())).count();
        assertTrue(switched > 0, "firmy prešli k lacnejšiemu úveru");
        assertFalse(w.state.events().recent(1_000, e -> e.type().equals("npc_firm_switched_bank")).isEmpty());
        assertEquals(0, w.ledger().checksum());
        for (Account a : w.ledger().accounts()) if (!a.mayGoNegative()) assertTrue(a.balance() >= 0, a.id());
    }

    @Test
    void firmGetsAtMostWhatOwnerAllows() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(1, 0);
        // Majiteľ dovolil najviac 100 € naraz: firma dostane toľko a nič nečaká na schválenie.
        b.setProducts(new BankProducts(0, 5, 0, 0, 20, 26, 100, 10_000));
        NpcFirm f = w.npc.activeFirms().getFirst();
        f.setBank(b.id());
        long day = w.day;
        // Firma prišla o hotovosť – na výplatu si musí požičať.
        w.ledger().transfer(TxType.TRANSFER, f.accountId(), Ledger.TREASURY, w.ledger().balance(f.accountId()), "loss", null, w.day, 0);
        w.run(21);
        var loans = w.state.events().recent(1_000, e -> e.type().equals("player_bank_loan"));
        assertFalse(loans.isEmpty(), "banka po dni " + day + " nič nepožičala");
        assertTrue(loans.stream().allMatch(e -> e.amount() <= 100));
        assertTrue(b.pending().isEmpty());
        assertEquals(0, w.ledger().checksum());
    }

    @Test
    void feesAndSavingsInterestAreWeeklyIncomeAndCost() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(3, 3);
        b.setProducts(new BankProducts(5, 40, 0, 0, 500, 4, 0, 500));
        w.run(42);
        assertTrue(w.state.events().recent(1_000, e -> e.type().equals("player_bank_week")).size() >= 5);
        long fees = w.ledger().journal().stream().filter(t -> t.type() == TxType.FEE)
                .mapToLong(t -> t.netFor(b.accountId())).sum();
        assertTrue(fees > 0, "poplatky za bežný účet");
    }

    @Test
    void supervisionWarnsWhenReservesBelowRequired() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(3, 3);
        b.setProducts(BankProducts.Template.PREMIUM.products().with(1, 80));
        w.run(28);
        assertTrue(w.npc.deposits(w.ledger(), b.id()) > 0);
        // Vlastník „vyberie“ rezervy mimo pravidiel (simulácia straty) – dohľad to zachytí.
        long reserves = w.ledger().balance(b.accountId());
        w.ledger().transfer(TxType.TRANSFER, b.accountId(), Ledger.TREASURY, reserves - 1, "loss", null, w.day, 0);
        w.run(7);
        assertTrue(b.supervisionStrikes() > 0 || !b.active());
        assertFalse(w.state.events().recent(1_000, e -> e.type().startsWith("cb_supervision")).isEmpty()
                && b.active(), "upozornenie dohľadu alebo krach");
    }

    @Test
    void ownerWithdrawsOnlyAboveLicenceMinimumAndReserves() {
        World w = withBank();
        NpcBank b = bank(w);
        Company c = w.state.companies().company(b.companyId()).orElseThrow();
        long floor = w.state.companies().withdrawFloor(c);
        assertEquals(500_000, floor);
        String acc = Ledger.playerAccountId(OWNER);
        CompanyResult tooMuch = w.state.companies().withdraw(c.id(), acc, 100_001, null, w.day, 0);
        assertEquals(CompanyRefusal.BANK_MINIMUM, tooMuch.refusal());
        assertTrue(w.state.companies().withdraw(c.id(), acc, 100_000, null, w.day, 0).ok());
    }

    @Test
    void playerAccountCountsAsDepositOfHomeBank() {
        World w = withBank();
        NpcBank b = bank(w);
        String player = OWNER.toString();
        assertEquals("city", w.state.homeBankId(player));
        w.state.setHomeBank(player, b.id());
        assertEquals(b.id(), w.state.homeBankId(player));
        assertEquals(w.ledger().balance(Ledger.playerAccountId(OWNER)), w.npc.allDeposits(w.ledger(), b.id()));
    }

    @Test
    void saveAndLoadKeepsPlayerBank() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(2, 1);
        b.setProducts(BankProducts.Template.CHEAP.products());
        b.pending().add(new LoanRequest("zlaty_klas", 50_000, 3));
        w.state.setHomeBank(OWNER.toString(), b.id());
        Tag tag = NpcCodecs.STATE.encodeStart(NbtOps.INSTANCE, new NpcState(w.npc)).getOrThrow();
        NpcBank loaded = NpcCodecs.STATE.parse(NbtOps.INSTANCE, tag).getOrThrow().city().bank(b.id());
        assertTrue(loaded.isPlayer());
        assertEquals(b.companyId(), loaded.companyId());
        assertEquals(b.displayName(), loaded.displayName());
        assertEquals(BankProducts.Template.CHEAP.products(), loaded.products());
        assertEquals(2, loaded.branches());
        assertEquals(1, loaded.atms());
        assertEquals(b.pending(), loaded.pending());
        assertEquals(b.accountId(), loaded.accountId());
        Tag st = EconomyCodecs.STATE.encodeStart(NbtOps.INSTANCE, w.state).getOrThrow();
        EconomyState back = EconomyCodecs.STATE.parse(NbtOps.INSTANCE, st).getOrThrow();
        assertEquals(b.id(), back.homeBankId(OWNER.toString()));
        assertEquals(b.accountId(), back.bank(b.id()).accountId());
    }

    /** Záporné ceny: peniaze idú z účtu banky, nikdy nevzniknú z ničoho, a štedrá banka láka viac ľudí než drahá. */
    @Test
    void negativePricesArePaidByTheBank() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(2, 2);
        BankProducts base = b.products();
        int now = w.npc.targetClients(w.ledger(), w.rules, b.id());
        assertTrue(w.npc.targetClients(w.ledger(), w.rules, b.id(), base.with(0, -200)) > now);
        assertTrue(w.npc.targetClients(w.ledger(), w.rules, b.id(), base.with(0, 5_000)) < now / 4, "vydieračský poplatok ľudí odplaší");
        assertEquals(base, b.products(), "odhad nič nezmení");
        b.setProducts(base.with(0, -50).with(1, 200).with(4, -100).with(3, -300));
        w.run(35);
        assertEquals(0, w.ledger().checksum());
        assertTrue(w.npc.clients(b.id()) > 0);
        assertTrue(w.ledger().balance(b.accountId()) >= 0);
        assertTrue(b.lastWeekProfit() < 0, "banka klientom platí");
    }

    /** Rady hovoria, čo zmeniť; každá musí naozaj viesť k viac ľuďom. */
    @Test
    void tipsReallyBringMorePeople() {
        World w = withBank();
        NpcBank b = bank(w);
        b.setNetwork(1, 0);
        b.setProducts(new BankProducts(200, 0, 50_000, 0, 400, 12, 0, 4_000));
        int now = w.npc.targetClients(w.ledger(), w.rules, b.id());
        var tips = w.npc.tips(w.ledger(), w.rules, b.id());
        assertFalse(tips.isEmpty());
        for (var t : tips) {
            assertTrue(t.clients() > now);
            if (t.field() >= 0) assertEquals(t.clients(), w.npc.targetClients(w.ledger(), w.rules, b.id(), b.products().with(t.field(), t.value())));
        }
        assertEquals(1, b.branches());
    }

    @Test
    void productsAreClampedAndTemplatesDiffer() {
        BankProducts p = BankProducts.DEFAULTS.with(1, 99_999_999);
        assertEquals(BankProducts.HARD_BPS, p.savingsRateBps());
        // Hráč smie dať aj úrok nad bežnú hranicu (docs/economy/51); obrazovka varuje.
        assertEquals(2_500, BankProducts.DEFAULTS.with(4, 2_500).loanRateBps());
        assertTrue(2_500 > BankProducts.usual(4));
        assertEquals(1, BankProducts.DEFAULTS.with(5, 0).loanTermWeeks());
        assertTrue(BankProducts.Template.PREMIUM.products().savingsMin() > BankProducts.Template.CHEAP.products().savingsMin());
        assertEquals(BankProducts.DEFAULTS, BankProducts.fromList(BankProducts.DEFAULTS.toList()));
        // 10 000 € na 10 týždňov pri 1 % = 1 000 istiny + 100 úroku.
        assertEquals(1_100, new BankProducts(0, 0, 0, 0, 100, 10, 0, 5_000).weeklyInstallment(10_000));
    }
}
