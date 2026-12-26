package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.config.BurzaConfig;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.config.FinanceConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.content.FinanceContent;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.CreditBook;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.finance.Finance.Result;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.finance.HoldingBook;
import sk.realms.economy.finance.InsuranceBook;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.finance.Zone;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.menu.FinanceMenu;
import sk.realms.economy.net.FinanceRequest;
import sk.realms.economy.net.FinanceSnapshot;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;

/** Úvery, register, poisťovňa, holding a obchod na serveri: denná dávka po burze, akcie hráča s overením a prehľady. */
public final class FinanceService {
    private FinanceService() {
    }

    public static FinanceState state(MinecraftServer server) { return FinanceSavedData.get(server).state(); }

    public static long lastDay(MinecraftServer server) { return state(server).lastDay; }

    public static void dirty(MinecraftServer server) {
        FinanceSavedData.get(server).setDirty();
        InvestSavedData.get(server).setDirty();
        EconomySavedData.get(server).setDirty();
        NpcSavedData.get(server).setDirty();
    }

    /** Dávka jedného dňa bez Minecraftu (testy a scenár snímok). */
    public static void advance(FinanceState f, EconomyState state, NpcEconomy npc, InvestMarket market, long day) {
        f.onNewDay(ctx(f, state, npc, market, day));
    }

    public static Ctx ctx(FinanceState f, EconomyState state, NpcEconomy npc, InvestMarket market, long day) {
        InvestMarket.Ctx invest = new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), npc, BurzaConfig.rules(),
                state.centralBank().baseRateBps(), state.market().fundInflationBps(EconomyConfig.periodDays()), day);
        return new Ctx(state, npc, NpcConfig.rules(), market, invest, EconomyConfig.marketRules(), FinanceConfig.rules(), new Random(f.seed * 31 + day * 7_919 + f.trade.nextId), day);
    }

    public static Ctx ctx(MinecraftServer server) { return ctx(server, Math.max(EconomyService.day(server), state(server).lastDay)); }

    static Ctx ctx(MinecraftServer server, long day) {
        EconomyState state = EconomyService.state(server);
        state.companies().setRules(EconomyConfig.companyRules(NpcService.cityMoney(server)));
        NpcEconomy npc = PlayerBankService.wire(server);
        FinanceState f = state(server);
        f.wire(state.companies());
        InvestMarket market = InvestSavedData.get(server).state();
        state.companies().setListed(market.listings::containsKey);
        state.companies().setPooling(true);
        return ctx(f, state, npc, market, day);
    }

    static void tick(MinecraftServer server, long day) {
        FinanceState f = state(server);
        if (!NpcConfig.enabled() || f.lastDay >= day || InvestService.lastDay(server) < day) return;
        f.onNewDay(ctx(server, day));
        dirty(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.containerMenu instanceof FinanceMenu menu) menu.refreshIfNewDay(p);
    }

    // ---------------------------------------------------------------- akcie hráča

    /** Čo sa dá urobiť z papiera v ruke; zmluvy, nové úvery a zásielky len pri bloku. */
    private static final Set<Integer> REMOTE = Set.of(FinanceRequest.PAY_POLICY, FinanceRequest.SETTLE, FinanceRequest.CANCEL_POLICY,
            FinanceRequest.REPAY, FinanceRequest.CLEAR_SURVEY);

    public static EconomyService.Outcome handle(ServerPlayer p, FinanceMenu menu, FinanceRequest r) {
        if (menu.remote() && !REMOTE.contains(r.action())) return refused(Refusal.NOT_ALLOWED);
        MinecraftServer server = p.level().getServer();
        FinanceState f = state(server);
        Ctx c = ctx(server);
        String account = EconomyService.account(p).id();
        String owner = p.getUUID().toString();
        String name = p.getGameProfile().name();
        String key;
        Result res;
        switch (r.action()) {
            case FinanceRequest.SIGN -> {
                List<Zone> zones = f.insurance.drafts.getOrDefault(owner, List.of());
                res = f.insurance.sign(c, account, owner, name, r.id(), new ArrayList<>(zones));
                key = "signed";
                if (res.ok()) {
                    f.insurance.drafts.remove(owner);
                    p.getInventory().placeItemBackInInventory(new ItemStack(FinanceContent.INSURANCE_POLICY.get()));
                    p.getInventory().placeItemBackInInventory(new ItemStack(FinanceContent.INSURANCE_PLAQUE.get()));
                }
            }
            case FinanceRequest.CLEAR_SURVEY -> {
                f.insurance.drafts.remove(owner);
                res = Result.ok(0);
                key = "survey_cleared";
            }
            case FinanceRequest.CANCEL_POLICY -> {
                for (InsuranceBook.Claim k : f.insurance.claimsOf(num(r.id()))) if (k.status == InsuranceBook.NEW) f.cleanup.addAll(k.tape);
                res = f.insurance.cancel(owner, num(r.id()));
                key = "policy_cancelled";
            }
            case FinanceRequest.PAY_POLICY -> {
                res = f.insurance.payOverdue(c, account, owner, num(r.id()));
                key = "policy_paid";
            }
            case FinanceRequest.SETTLE -> {
                res = f.insurance.settle(c, account, owner, num(r.id()), r.a() == 1);
                key = r.a() == 1 ? "claim_paid" : "claim_repair";
                InsuranceBook.Claim k = f.insurance.claim(num(r.id()));
                if (res.ok() && r.a() == 1 && k != null) {
                    f.cleanup.addAll(k.tape);
                    k.tape.clear();
                }
            }
            case FinanceRequest.SET_TERM -> {
                res = f.insurance.setTerm(c, owner, r.id(), r.a(), r.amount());
                key = "saved";
            }
            case FinanceRequest.ATTACH -> {
                res = f.holding.attach(c, r.id(), owner, r.target());
                key = "attached";
            }
            case FinanceRequest.DETACH -> {
                res = f.holding.detach(c, r.id(), owner, r.target());
                key = "detached";
            }
            case FinanceRequest.MANAGE -> {
                res = f.holding.manage(c, r.id(), owner, r.target(), r.a(), r.b() & 3, r.b() >> 2);
                key = r.a() > 0 ? "managed" : "self_managed";
            }
            case FinanceRequest.MOVE -> {
                res = f.holding.move(c, r.id(), owner, r.target(), r.amount(), r.a() == 1);
                key = r.a() == 1 ? "moved_up" : "moved_down";
            }
            case FinanceRequest.SIPHON -> {
                // Presuny sa zadávajú len z trezora za portrétom.
                res = menu.kind() == FinanceMenu.Kind.PORTRAIT ? f.holding.siphon(c, f, r.id(), owner, r.target(), r.a(), r.amount()) : Result.no(Refusal.NOT_ALLOWED);
                key = "siphoned";
            }
            case FinanceRequest.LOOKUP -> {
                res = f.credit.lookup(c, account, name, r.id());
                key = "looked_up";
            }
            case FinanceRequest.TAKE_LOAN -> {
                String borrower = borrower(p, account, r.id());
                String[] t = r.target().split("\\|", 3); // banka|zástava
                if (borrower == null || t.length < 2) return refused(Refusal.NOT_OWNER);
                res = f.credit.take(c, borrower, owner, t[0], r.amount(), r.a(), r.b() & 3, t[1], r.b() >> 2);
                key = "loan_taken";
            }
            case FinanceRequest.REPAY -> {
                String borrower = borrower(p, account, r.id());
                if (borrower == null) return refused(Refusal.NOT_OWNER);
                res = f.credit.repay(c, num(r.target()), borrower, r.amount());
                key = "loan_repaid";
            }
            case FinanceRequest.REMIND, FinanceRequest.FORGIVE, FinanceRequest.AUTO_REMIND, FinanceRequest.REMINDER_FEE -> {
                NpcBank bank = c.npc().bank(r.id());
                if (bank == null || !bank.isPlayer() || !bank.owner().equals(owner)) return refused(Refusal.NOT_OWNER);
                switch (r.action()) {
                    case FinanceRequest.REMIND -> {
                        res = f.credit.remind(c, bank, r.target());
                        key = c.npc().firm(r.target()) != null ? "reminded_firm" : "reminded";
                    }
                    case FinanceRequest.FORGIVE -> {
                        res = f.credit.forgive(c, bank, r.target());
                        key = "forgiven";
                    }
                    case FinanceRequest.AUTO_REMIND -> {
                        f.credit.manualBanks.remove(bank.id());
                        if (r.a() == 0) f.credit.manualBanks.add(bank.id());
                        res = Result.ok(0);
                        key = "saved";
                    }
                    default -> {
                        if (r.amount() > 500) return refused(Refusal.AMOUNT);
                        f.credit.reminderFees.put(bank.id(), r.amount());
                        res = Result.ok(0);
                        key = "saved";
                    }
                }
            }
            case FinanceRequest.SEND -> {
                if (r.a() >= TradeBook.City.values().length) return null;
                res = f.trade.send(c, owner, r.id(), TradeBook.City.values()[r.a()], r.target(), r.amount(), (r.b() & 1) != 0, (r.b() & 2) != 0, (r.b() & 4) != 0);
                key = (r.b() & 1) != 0 ? "exported" : "imported";
                if (res.ok() && !p.getInventory().contains(s -> s.is(FinanceContent.WAYBILL.get()))) {
                    p.getInventory().placeItemBackInInventory(new ItemStack(FinanceContent.WAYBILL.get()));
                }
            }
            default -> {
                return null;
            }
        }
        dirty(server);
        return res.ok() ? new EconomyService.Outcome(true, "realms_economy.finance.msg." + key, res.amount(), 0) : refused(res.refusal());
    }

    private static EconomyService.Outcome refused(Refusal r) { return new EconomyService.Outcome(false, r.translationKey(), 0, 0); }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Účet, na ktorý si hráč smie požičať: vlastný alebo účet svojej firmy. */
    private static String borrower(ServerPlayer p, String account, String id) {
        if (id.isEmpty()) return account;
        return CompanyService.owned(p, id).map(Company::accountId).orElse(null);
    }

    // ---------------------------------------------------------------- prehľady

    public static FinanceSnapshot.View view(ServerPlayer p, FinanceMenu menu, EconomyService.Outcome outcome) {
        MinecraftServer server = p.level().getServer();
        FinanceState f = state(server);
        Ctx c = ctx(server);
        String account = EconomyService.account(p).id();
        FinanceSnapshot.View v = new FinanceSnapshot.View();
        v.day = c.day();
        v.balance = c.ledger().balance(account);
        v.name = p.getGameProfile().name();
        v.remote = menu.remote();
        // výrobné firmy prvé: vozy posielajú hlavne ony
        for (Company co : CompanyService.companiesOf(p).stream().sorted(java.util.Comparator.comparing(x -> x.type().financial() || x.type() == CompanyType.HOLDING)).toList()) if (co.active()) v.firms.add(new FinanceSnapshot.Firm(co.id(), co.name(), c.ledger().balance(co.accountId())));
        switch (menu.kind()) {
            case INSURANCE -> insurance(v, f.insurance, c, p);
            case HOLDING, PORTRAIT -> holding(v, f, c, p);
            case REGISTER -> register(v, f.credit, c, p, account);
            case LOANS -> loans(v, f, c, p, account, menu.bank());
            case TRADE -> trade(v, f.trade, c, p);
        }
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageOk = outcome.ok();
        }
        return v;
    }

    private static List<Integer> terms(InsuranceBook.Terms t) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) out.add(t.get(i));
        out.add(t.payout);
        out.add(t.reinsured ? 1 : 0);
        return out;
    }

    private static List<FinanceSnapshot.Zone> zones(List<Zone> zones) {
        return zones.stream().map(z -> new FinanceSnapshot.Zone(z.sx, z.sy, z.sz, z.value, z.wood, z.dark, z.lava, z.water, HouseSketch.kind(z), HouseSketch.of(z, List.of(), 0))).toList();
    }

    private static String companyName(Ctx c, String id) { return c.companies().company(id).map(Company::name).orElse(""); }

    private static void insurance(FinanceSnapshot.View v, InsuranceBook b, Ctx c, ServerPlayer p) {
        String owner = p.getUUID().toString();
        List<Zone> draft = b.drafts.getOrDefault(owner, List.of());
        v.survey.addAll(zones(draft));
        long value = draft.stream().mapToLong(z -> z.value).sum();
        for (String id : b.available(c)) {
            InsuranceBook.Terms t = b.insurer(id).terms;
            v.insurers.add(new FinanceSnapshot.Insurer(id, companyName(c, id), terms(t), draft.isEmpty() ? 0 : InsuranceBook.base(t, draft),
                    draft.isEmpty() ? 0 : InsuranceBook.surcharge(t, draft, 0), draft.isEmpty() ? 0 : InsuranceBook.premium(t, draft, 0), value <= b.room(c, id)));
        }
        for (InsuranceBook.Policy x : b.of(owner)) {
            v.policies.add(new FinanceSnapshot.Policy(x.id, companyName(c, x.insurer), zones(x.zones), x.value(), b.premium(x), x.starts, x.nextPay, x.unpaidSince, x.claimsPaid));
            for (InsuranceBook.Claim k : b.claimsOf(x.id)) {
                Map<String, long[]> sums = new LinkedHashMap<>();
                Zone z = x.zones.get(k.zone);
                if (k.status != InsuranceBook.PAID) {
                    for (int cell : k.cells) {
                        if (!z.insured(cell)) continue;
                        String state = z.stateOf(cell);
                        int bracket = state.indexOf('[');
                        long[] s = sums.computeIfAbsent(bracket < 0 ? state : state.substring(0, bracket), q -> new long[2]);
                        s[0]++;
                        s[1] += z.priceOf(cell);
                    }
                }
                List<FinanceSnapshot.Item> items = new ArrayList<>();
                sums.entrySet().stream().sorted((m, n) -> Long.compare(n.getValue()[1], m.getValue()[1])).limit(6)
                        .forEach(e -> items.add(new FinanceSnapshot.Item(e.getKey(), (int) e.getValue()[0], e.getValue()[1] / 100)));
                v.claims.addFirst(new FinanceSnapshot.Claim(k.id, x.id, k.zone, k.cause, k.day, InsuranceBook.euros(k),
                        k.status == InsuranceBook.NEW ? InsuranceBook.deductible(x, k) : k.deductible, x.terms.payout, k.status, k.repaired, k.cells.size(), k.paid, items,
                        k.status == InsuranceBook.PAID ? null : HouseSketch.of(z, k.cells, k.repaired)));
            }
        }
        for (Company co : CompanyService.companiesOf(p)) {
            if (!InsuranceBook.canInsure(co)) continue;
            InsuranceBook.Insurer i = b.insurer(co.id());
            int policies = (int) b.policies.stream().filter(x -> x.insurer.equals(co.id())).count();
            v.mine.add(new FinanceSnapshot.MyInsurer(co.id(), co.name(), terms(i.terms), i.clients, policies, i.lastPremiums, i.lastClaims,
                    c.ledger().balance(co.accountId()), b.insured(co.id()), List.copyOf(i.profits), i.damaged));
        }
        // Na mapu patria vlastné domy a domy klientov vlastnej poisťovne; cudzie zmluvy hráč nevidí.
        Set<String> own = new java.util.HashSet<>();
        for (FinanceSnapshot.MyInsurer m : v.mine) own.add(m.id());
        String dim = p.level().dimension().identifier().toString();
        for (InsuranceBook.Policy x : b.policies) {
            boolean mine = x.owner.equals(owner);
            if (!mine && !own.contains(x.insurer)) continue;
            List<InsuranceBook.Claim> open = b.claimsOf(x.id);
            for (int i = 0; i < x.zones.size() && v.houses.size() < 600; i++) {
                Zone z = x.zones.get(i);
                if (!z.dim.equals(dim)) continue;
                int at = i, state = x.unpaidSince >= 0 ? 2 : 0;
                for (InsuranceBook.Claim k : open) if (k.zone == at && k.status <= InsuranceBook.REPAIRING) state = k.status == InsuranceBook.NEW ? 1 : 3;
                v.houses.add(new FinanceSnapshot.House(x.id, i, x.ownerName, mine, z.x, z.z, z.sx, z.sz, state, z.value, b.premium(x), HouseSketch.kind(z)));
            }
        }
    }

    private static void holding(FinanceSnapshot.View v, FinanceState f, Ctx c, ServerPlayer p) {
        String owner = p.getUUID().toString();
        v.finePct = c.rules().finePct();
        List<Company> mine = CompanyService.companiesOf(p);
        Set<String> taken = new java.util.HashSet<>();
        for (Company h : mine) {
            if (!h.active() || h.type() != CompanyType.HOLDING) continue;
            HoldingBook.Group g = f.holding.group(h.id());
            List<FinanceSnapshot.Daughter> ds = new ArrayList<>();
            long debt = f.credit.debt(h.accountId());
            for (Map.Entry<String, HoldingBook.Daughter> e : g.daughters.entrySet()) {
                HoldingBook.Daughter d = e.getValue();
                String id = e.getKey();
                taken.add(id);
                NpcFirm firm = c.npc().firm(id);
                debt += f.credit.debt(Company.accountId(id)) + (firm == null ? 0 : firm.loan());
                ds.add(new FinanceSnapshot.Daughter(id, HoldingBook.name(c, id), firm != null, f.holding.share(c, h.id(), id), d.manager, d.goal, d.own,
                        d.suspicion, HoldingBook.auditChance(c.rules(), d.suspicion), d.siphonedTotal(), d.lastProfit, d.lastDividend,
                        c.ledger().balance(HoldingBook.account(c, id)), d.note, HoldingBook.manageable(c, id), f.holding.outsiders(c, f, h.id(), id),
                        List.of(f.holding.siphonMax(c, id, 0), f.holding.siphonMax(c, id, 1), f.holding.siphonMax(c, id, 2)), HoldingBook.workers(c, id)));
            }
            v.holdings.add(new FinanceSnapshot.Holding(h.id(), h.name(), c.ledger().balance(h.accountId()), debt, ds));
        }
        for (Company co : mine) {
            if (co.active() && co.type() != CompanyType.HOLDING && !taken.contains(co.id())) v.candidates.add(new FinanceSnapshot.Candidate(co.id(), co.name(), false, Listing.SHARES));
        }
        for (Listing l : c.invest().listings.values()) {
            if (!l.npc || taken.contains(l.id)) continue;
            long shares = c.invest().shares(c.investCtx(), l, "player:" + owner);
            for (FinanceSnapshot.Holding h : v.holdings) shares = Math.max(shares, c.invest().shares(c.investCtx(), l, Company.accountId(h.id())) + c.invest().shares(c.investCtx(), l, "player:" + owner));
            if (shares >= HoldingBook.CONTROL) v.candidates.add(new FinanceSnapshot.Candidate(l.id, l.name, true, shares));
        }
    }

    private static FinanceSnapshot.Loan loan(Loan l, Ctx c) {
        NpcBank b = c.npc().bank(l.bank);
        return new FinanceSnapshot.Loan(l.id, bankName(b), l.principal, l.left, l.installment(), l.nextDue, l.owed(), l.lateDays(c.day()), l.reminders, l.status, l.collateral);
    }

    /** Meno banky: kľúč prekladu NPC banky alebo meno banky hráča. */
    private static String bankName(NpcBank b) { return b == null ? "" : b.isPlayer() ? b.displayName() : "realms_economy." + b.nameKey(); }

    private static FinanceSnapshot.Person person(CreditBook b, Ctx c, String key, String name, boolean known) {
        NpcFirm firm = c.npc().firm(key);
        if (firm != null) {
            return new FinanceSnapshot.Person(key, firm.nameKey() + "|" + firm.nameArg(), true, known ? CreditBook.grade(firm) : -1, known && firm.loan() > 0 ? 1 : 0,
                    known ? firm.loan() : 0, known ? firm.lossWeeks() * 7L : 0, 0, 0);
        }
        CreditBook.Entry e = b.entry(key);
        int open = (int) b.of(key).stream().filter(Loan::open).count();
        if (e == null) e = new CreditBook.Entry();
        return new FinanceSnapshot.Person(key, name, false, known ? b.grade(key) : -1, known ? open : 0, known ? b.debt(key) : 0, known ? e.worstDelay : 0,
                known ? e.thirds : 0, known ? e.defaults : 0);
    }

    private static void register(FinanceSnapshot.View v, CreditBook b, Ctx c, ServerPlayer p, String account) {
        v.lookupFee = c.rules().lookupFee();
        v.me = person(b, c, account, v.name, true);
        for (Loan l : b.of(account)) v.loans.add(loan(l, c));
        CreditBook.Entry mine = b.entry(account);
        if (mine != null) for (CreditBook.Lookup l : mine.lookups) v.looks.add(new FinanceSnapshot.Look(l.who(), l.day()));
        Set<String> own = new java.util.HashSet<>(List.of(account));
        for (Company co : CompanyService.companiesOf(p)) own.add(co.accountId());
        for (String key : b.entries.keySet()) {
            if (!key.equals(account) && c.ledger().hasAccount(key)) v.people.add(person(b, c, key, c.ledger().account(key).name(), own.contains(key) || b.seen(account, key, c.day())));
        }
        for (NpcFirm f : c.npc().activeFirms()) v.people.add(person(b, c, f.id(), "", b.seen(account, f.id(), c.day())));
    }

    private static void loans(FinanceSnapshot.View v, FinanceState f, Ctx c, ServerPlayer p, String account, String atBank) {
        String owner = p.getUUID().toString();
        CreditBook b = f.credit;
        v.atBank = atBank;
        List<Company> mine = CompanyService.companiesOf(p);
        v.borrowers.add(borrower(b, c, account, "", v.name));
        for (Company co : mine) if (co.active() || b.debt(co.accountId()) > 0) v.borrowers.add(borrower(b, c, co.accountId(), co.id(), co.name()));
        for (NpcBank bank : c.npc().banks()) {
            if (!bank.active() || !atBank.isEmpty() && !atBank.equals(bank.id())) continue;
            List<Integer> rates = v.borrowers.stream().map(x -> b.rate(bank, x.company() ? Company.accountId(x.account()) : account)).toList();
            v.banks.add(new FinanceSnapshot.Bank(bank.id(), bankName(bank), rates, c.npc().loanRoom(c.ledger(), c.npcRules(), bank), bank.isPlayer() ? bank.products().autoApproveMax() : -1));
        }
        c.economy().market().warehouseOf(owner).forEach((good, units) -> v.pledges.add(new FinanceSnapshot.Pledge(Loan.GOODS, "", good, good, units, b.collateralValue(c, Loan.GOODS, good, 100))));
        for (Listing l : c.invest().listings.values()) {
            for (FinanceSnapshot.Borrower x : v.borrowers) {
                long n = c.invest().shares(c.investCtx(), l, x.company() ? Company.accountId(x.account()) : account);
                if (n > 0) v.pledges.add(new FinanceSnapshot.Pledge(Loan.SHARES, x.account(), l.id, l.name, n, b.collateralValue(c, Loan.SHARES, l.id, 100)));
            }
        }
        for (NpcBank bank : c.npc().playerBanks()) {
            if (!bank.owner().equals(owner) || !bank.active()) continue;
            List<FinanceSnapshot.Debtor> debtors = new ArrayList<>();
            for (Loan l : b.loans) {
                if (l.bank.equals(bank.id()) && l.owed() > 0) debtors.add(new FinanceSnapshot.Debtor(Long.toString(l.id), c.ledger().account(l.borrower).name(), false, l.owed(), l.lateDays(c.day()), l.reminders, l.left));
            }
            for (NpcFirm firm : c.npc().borrowers(bank.id())) {
                if (firm.distress() > 0) debtors.add(new FinanceSnapshot.Debtor(firm.id(), firm.nameKey(), true, bank.products().weeklyInstallment(firm.loan()), firm.distress() * 7L, 0, firm.loan()));
            }
            v.myBanks.add(new FinanceSnapshot.MyBank(bank.id(), bank.displayName(), !b.manualBanks.contains(bank.id()), b.reminderFee(c, bank.id()), debtors));
        }
    }

    private static FinanceSnapshot.Borrower borrower(CreditBook b, Ctx c, String account, String company, String name) {
        return new FinanceSnapshot.Borrower(company, name, !company.isEmpty(), c.ledger().balance(account), b.grade(account), b.freeLimit(c, account),
                b.of(account).stream().map(l -> loan(l, c)).toList());
    }

    private static void trade(FinanceSnapshot.View v, TradeBook b, Ctx c, ServerPlayer p) {
        String owner = p.getUUID().toString();
        MarketRules rules = c.marketRules();
        for (MarketGood g : rules.goods()) {
            List<Double> factor = new ArrayList<>(), pressure = new ArrayList<>();
            for (TradeBook.City city : TradeBook.City.values()) {
                factor.add(b.factor(c, city, g.id()));
                pressure.add(b.pressureOf(city, g.id()));
            }
            v.goods.add(new FinanceSnapshot.Good(g.id(), Math.max(1, Math.round(c.economy().market().mid(g.id(), rules) / 100.0)), g.basePrice(), g.targetStock(),
                    c.economy().market().warehouseOf(owner, g.id()), factor, pressure));
        }
        for (TradeBook.News n : b.news) v.news.add(new FinanceSnapshot.News(n.city, n.good, n.pct, n.until));
        for (TradeBook.Shipment s : b.shipments) {
            if (s.owner.equals(owner)) v.shipments.add(new FinanceSnapshot.Shipment(s.city, s.export, s.good, s.units, s.money, s.departed, s.arrives, s.insured, s.prepaid, s.status));
        }
        v.freightBps = c.rules().freightBps();
        for (TradeBook.City city : TradeBook.City.values()) {
            v.roadDays.add(b.days(city));
            v.tolls.add(b.roads().toll(city));
            v.dutyOut.add(b.dutyBps(city, true));
            v.dutyIn.add(b.dutyBps(city, false));
            v.closed.add(b.customs().closed(city));
        }
        v.insuranceBps = c.rules().cargoInsuranceBps();
        v.lossBps = c.rules().lossBps();
    }
}
