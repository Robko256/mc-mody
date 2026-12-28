package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxResult;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.net.PlayerBankSnapshot;
import sk.realms.economy.npc.BankProducts;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.NpcRules;

/**
 * Banka hráča (17, bod 4) vo svete: firma typu BANK s plnou licenciou sa zaradí medzi banky mesta (NPC domácnosti
 * a firmy si ju môžu vybrať), dostane vlastnú sieť (pobočky, bankomaty, karty, terminály) a vlastník ju riadi
 * konfigurátorom produktov. Peniaze sú len v jednej knihe: rezervy banky = účet jej firmy.
 */
public final class PlayerBankService {
    private PlayerBankService() {
    }

    // ---------------------------------------------------------------- prepojenie

    /**
     * Zaradí banky hráčov z registra do NPC ekonomiky a siete bánk (raz, idempotentne) a napojí spoločné pravidlá:
     * vklady hráčov do povinných rezerv, krach banky (účty hráčov prejdú k nástupcovi), výber vlastníka nad minimum.
     */
    public static NpcEconomy wire(MinecraftServer server) {
        EconomyState state = EconomyService.state(server);
        NpcEconomy city = NpcService.city(server);
        wire(state, city, NpcConfig.rules(), EconomyService.day(server));
        return city;
    }

    /** Bez Minecraftu (JUnit, GameTest). */
    public static void wire(EconomyState state, NpcEconomy city, NpcRules rules, long day) {
        CompanyRegistry registry = state.companies();
        city.setRegistry(registry);
        for (Company c : registry.all()) {
            if (c.type() != CompanyType.BANK || !c.active() || c.license() != LicenseKind.FULL) continue;
            NpcBank b = city.addPlayerBank(state.ledger(), rules, c.id(), c.owner(), c.name(), day);
            state.openPlayerBank(b.id(), b.accountId(), EconomyConfig.bankRules());
            // Čísla, ktoré v okne už nie sú, drží hra (docs/economy/60); starý svet ich mohol mať prepísané.
            for (int f : new int[]{3, 7}) if (b.products().field(f) != BankProducts.DEFAULTS.field(f)) b.setProducts(b.products().with(f, BankProducts.DEFAULTS.field(f)));
            if (b.products().field(11) != BankProducts.Service.CITY) b.setProducts(b.products().with(11, BankProducts.Service.CITY));
        }
        city.setClientDeposits(state::clientDeposits);
        city.onPlayerBankFailed((failed, heir) -> {
            String to = state.bank(heir.id()) != null ? heir.id() : CommercialBank.CITY_BANK;
            for (String player : List.copyOf(state.homeBanks().keySet())) {
                if (state.homeBanks().get(player).equals(failed.id())) state.setHomeBank(player, to);
            }
        });
        registry.setWithdrawFloor(c -> {
            if (c.type() != CompanyType.BANK) return 0;
            NpcBank b = city.playerBankOf(c.id());
            long required = b == null ? 0 : city.requiredReserves(state.ledger(), rules, b.id());
            return Math.max(registry.rules().minCapitalFull(), required + rules.bankMinCapital);
        });
    }

    /** Majiteľ banku zatvára: vklady, úvery aj klientov prevezme iná banka, dlh v CB sa doplatí. {@code false} = na dlh nemá. */
    static boolean windDown(MinecraftServer server, String companyId) {
        NpcEconomy city = wire(server);
        NpcBank b = city.playerBankOf(companyId);
        if (b == null || !b.active()) return true;
        EconomyState state = EconomyService.state(server);
        long owed = state.centralBank().loans().getOrDefault(b.accountId(), 0L), day = EconomyService.day(server);
        if (owed > 0 && !state.centralBank().repayLoan(state.ledger(), state.events(), b.accountId(), owed, 0, day, EconomyService.time(server), null).ok()) return false;
        return city.windDown(state.ledger(), state.events(), b, day);
    }

    public static NpcBank bank(MinecraftServer server, String bankId) {
        NpcBank b = wire(server).bank(bankId);
        return b != null && b.isPlayer() ? b : null;
    }

    /** Prvá fungujúca banka, ktorú hráč vlastní (pri položení pobočky alebo bankomatu). */
    public static NpcBank ownedBy(ServerPlayer p) {
        NpcEconomy city = wire(server(p));
        String uuid = p.getUUID().toString();
        for (NpcBank b : city.playerBanks()) if (b.active() && b.owner().equals(uuid)) return b;
        return null;
    }

    public static boolean isOwner(ServerPlayer p, NpcBank b) {
        return b != null && b.owner().equals(p.getUUID().toString());
    }

    /** Pobočka alebo bankomat banky bol položený (+1) alebo odstránený (−1). */
    public static void networkChanged(MinecraftServer server, String bankId, boolean atm, int delta) {
        NpcBank b = bank(server, bankId);
        if (b == null) return;
        if (atm) b.setNetwork(b.branches(), b.atms() + delta);
        else b.setNetwork(b.branches() + delta, b.atms());
        NpcSavedData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- klient banky

    /**
     * Presun účtu hráča do inej banky: rezervy za jeho zostatok prejdú zo starej banky do novej (zúčtovanie medzi
     * bankami). Karta starej banky v novej sieti neplatí. Ohlásené výbery v starej banke treba najprv vyzdvihnúť.
     */
    public static EconomyService.Outcome moveAccount(ServerPlayer p, String bankId) {
        MinecraftServer server = server(p);
        NpcEconomy city = wire(server);
        EconomyService.account(p);
        EconomyService.Outcome out = moveAccount(EconomyService.state(server), city, NpcConfig.rules(), p.getUUID(), bankId, EconomyService.day(server),
                EconomyService.time(server));
        if (out.ok()) dirty(server);
        return out;
    }

    /**
     * Presun účtu bez Minecraftu (JUnit). S účtom prejde medzi bankami len povinná rezerva za jeho zostatok
     * ({@link NpcRules#reserveRatioBps}), nie celý zostatok: inak by nová banka dostala 100 % krytie, jej vlastník by si 90 %
     * vybral ako „voľné rezervy“ a chýbajúce peniaze by Mestskej banke doplnila centrálna banka (peniaze z ničoho).
     */
    public static EconomyService.Outcome moveAccount(EconomyState state, NpcEconomy city, NpcRules rules, java.util.UUID player, String bankId, long day, long time) {
        String uuid = player.toString();
        String from = state.homeBankId(uuid);
        if (from.equals(bankId)) return fail("realms_economy.pbank.msg.already_client");
        NpcBank target = city.bank(bankId);
        if (target == null || !target.active() || state.bank(bankId) == null) return fail("realms_economy.pbank.msg.no_bank");
        CommercialBank old = state.bank(from);
        if (old != null && !old.ordersOf(uuid).isEmpty()) return fail("realms_economy.pbank.msg.orders_pending");
        NpcBank source = city.bank(from);
        long balance = Math.max(0, state.ledger().balance(Ledger.playerAccountId(player)));
        String sourceAccount = source == null ? old.accountId() : source.accountId();
        long have = Math.max(0, state.ledger().balance(sourceAccount));
        long backing = balance / 10_000 * rules.reserveRatioBps + balance % 10_000 * rules.reserveRatioBps / 10_000;
        long move = Math.min(backing, have);
        if (move > 0) {
            TxResult r = state.ledger().transfer(TxType.INTERBANK, sourceAccount, target.accountId(), move, "account move " + uuid, null, day, time);
            if (!r.ok()) return fail(r.reason().translationKey());
        }
        state.setHomeBank(uuid, bankId);
        state.events().record(day, "account_moved", sk.realms.economy.core.EventVisibility.PRIVATE,
                Ledger.playerAccountId(player), balance, java.util.Map.of("from", from, "to", bankId));
        return ok("realms_economy.pbank.msg.moved", balance);
    }

    // ---------------------------------------------------------------- vlastník

    public static EconomyService.Outcome setProduct(ServerPlayer p, String bankId, int field, long value) {
        NpcBank b = bank(server(p), bankId);
        if (!isOwner(p, b)) return fail("realms_economy.pbank.msg.not_owner");
        if (field < 0 || field >= BankProducts.FIELDS) return fail("realms_economy.pbank.msg.invalid");
        BankProducts next = b.products().with(field, value);
        b.setProducts(next);
        dirty(server(p));
        return ok("realms_economy.pbank.msg.saved", next.field(field));
    }

    /** Výber zisku vlastníkom: len nad minimum licencie a povinné rezervy (stráži register). */
    public static EconomyService.Outcome withdraw(ServerPlayer p, String bankId, long amount) {
        return ownerMoney(p, bankId, amount, false);
    }

    /** Vklad vlastníka do kapitálu banky (z jeho účtu). */
    public static EconomyService.Outcome deposit(ServerPlayer p, String bankId, long amount) {
        return ownerMoney(p, bankId, amount, true);
    }

    private static EconomyService.Outcome ownerMoney(ServerPlayer p, String bankId, long amount, boolean in) {
        MinecraftServer server = server(p);
        NpcBank b = bank(server, bankId);
        if (!isOwner(p, b)) return fail("realms_economy.pbank.msg.not_owner");
        EconomyState state = EconomyService.state(server);
        String account = EconomyService.account(p).id();
        long day = EconomyService.day(server);
        long time = EconomyService.time(server);
        CompanyResult r = in
                ? state.companies().deposit(b.companyId(), account, amount, null, day, time)
                : state.companies().withdraw(b.companyId(), account, amount, null, day, time);
        if (!r.ok()) return fail(r.refusal().translationKey());
        dirty(server);
        return ok(in ? "realms_economy.pbank.msg.deposited" : "realms_economy.pbank.msg.withdrawn", amount);
    }

    // ---------------------------------------------------------------- prehľad pre obrazovku

    public static PlayerBankSnapshot snapshot(ServerPlayer p, String bankId, net.minecraft.core.BlockPos pos, EconomyService.Outcome outcome) {
        return snapshot(p, bankId, pos, outcome, -1, 0);
    }

    /** Prehľad s odhadom, koľko ľudí by prišlo pri práve písanej hodnote; nič sa neuloží. */
    public static PlayerBankSnapshot preview(ServerPlayer p, String bankId, net.minecraft.core.BlockPos pos, int field, long value) {
        return snapshot(p, bankId, pos, null, field < 0 || field >= BankProducts.FIELDS ? -1 : field, value);
    }

    private static PlayerBankSnapshot snapshot(ServerPlayer p, String bankId, net.minecraft.core.BlockPos pos, EconomyService.Outcome outcome, int field, long value) {
        MinecraftServer server = server(p);
        NpcEconomy city = wire(server);
        EconomyState state = EconomyService.state(server);
        NpcRules rules = NpcConfig.rules();
        Ledger ledger = state.ledger();
        NpcBank b = city.bank(bankId);
        if (b == null || !b.isPlayer()) {
            return PlayerBankSnapshot.missing(pos, outcome == null ? "realms_economy.pbank.msg.no_bank" : outcome.messageKey());
        }
        boolean owner = isOwner(p, b);
        String home = state.homeBankId(p.getUUID().toString());
        long deposits = city.allDeposits(ledger, b.id());
        long total = 0;
        for (NpcBank other : city.banks()) if (other.active()) total += city.allDeposits(ledger, other.id());
        long reserves = ledger.balance(b.accountId());
        long cbLoan = state.centralBank().loans().getOrDefault(b.accountId(), 0L);
        Company company = state.companies().company(b.companyId()).orElse(null);
        long floor = company == null ? 0 : state.companies().withdrawFloor(company);
        List<PlayerBankSnapshot.Loan> loans = new ArrayList<>();
        long staff = 0;
        if (owner) {
            for (var e : state.companies().employees(b.companyId())) staff += e.dailyCost() * (EconomyService.day(server) % 7 + 1);
            for (NpcFirm f : city.borrowers(b.id())) {
                loans.add(new PlayerBankSnapshot.Loan(f.id(), f.nameKey(), f.nameArg(), 0, f.loan(), f.lastWeekRevenue(),
                        b.products().weeklyInstallment(f.loan()), f.distress()));
            }
        }
        int playerClients = 0;
        for (String v : state.homeBanks().values()) if (v.equals(b.id())) playerClients++;
        long withdrawable = Math.max(0, reserves - floor);
        return new PlayerBankSnapshot(pos, b.id(), b.displayName(), owner, b.active(), home.equals(b.id()),
                EconomyService.account(p).balance(), b.products().toList(),
                new long[]{reserves, city.requiredReserves(ledger, rules, b.id()), deposits, total == 0 ? 0 : deposits * 10_000 / total,
                        city.clients(b.id()), playerClients, city.loans(ledger, b.id()), city.loanRoom(ledger, rules, b), b.reputation(),
                        b.branches(), b.atms(), city.panic(b) ? 1 : 0, cbLoan, b.lastWeekProfit(),
                        b.interestEarnedWeek() + b.feesWeek() - b.interestPaidWeek(), b.supervisionStrikes(), floor, withdrawable, city.targetClients(ledger, rules, b.id()),
                        owner ? field : -1, value, owner && field >= 0 ? city.targetClients(ledger, rules, b.id(), b.products().with(field, value)) : 0,
                        city.groups().stream().mapToLong(g -> g.households()).sum(), b.interestEarnedWeek(), b.feesWeek(), b.interestPaidWeek(), staff},
                List.of(), loans, owner ? city.tips(ledger, rules, b.id()).stream().map(t -> new PlayerBankSnapshot.Tip(t.field(), t.value(), t.clients())).toList() : List.of(), cityOffer(city), outcome == null ? "" : outcome.messageKey(), outcome == null ? 0 : outcome.amount(),
                outcome != null && outcome.ok());
    }

    /** Čísla Mestskej banky v poradí {@link BankProducts#field}; kde ich nemá, bežná hodnota. */
    private static List<Long> cityOffer(NpcEconomy city) {
        List<Long> v = new ArrayList<>(BankProducts.DEFAULTS.toList());
        NpcBank b = city.bank(CommercialBank.CITY_BANK);
        sk.realms.economy.core.BankRules r = EconomyConfig.bankRules();
        v.set(0, 0L);
        v.set(1, b == null ? 0L : (long) b.depositRateBps());
        v.set(2, 0L);
        if (b != null) v.set(4, (long) b.loanRateBps());
        v.set(8, r.cardFee());
        v.set(9, r.terminalFee());
        v.set(10, (long) r.paymentFeeBps());
        v.set(11, r.atmDailyLimit());
        return v;
    }

    // ---------------------------------------------------------------- pomocné

    private static MinecraftServer server(ServerPlayer p) { return p.level().getServer(); }

    private static void dirty(MinecraftServer server) {
        NpcSavedData.get(server).setDirty();
        EconomySavedData.get(server).setDirty();
    }

    private static EconomyService.Outcome ok(String key, long amount) {
        return new EconomyService.Outcome(true, key, amount, 0);
    }

    private static EconomyService.Outcome fail(String key) {
        return new EconomyService.Outcome(false, key, 0, 0);
    }
}
