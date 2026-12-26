package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.config.BurzaConfig;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.EconomicEvent;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRefusal;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.invest.BranchBook;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.FundType;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.invest.Shock;
import sk.realms.economy.menu.ExchangeMenu;
import sk.realms.economy.net.ExchangeRequest;
import sk.realms.economy.net.ExchangeSnapshot;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.Sector;

/** Burza a fondy na serveri: denná dávka po NPC ekonomike, akcie hráča s overením a prehľad pre obrazovku. */
public final class InvestService {
    private InvestService() {
    }

    public static InvestMarket market(MinecraftServer server) {
        return InvestSavedData.get(server).state();
    }

    public static long lastDay(MinecraftServer server) {
        return market(server).lastDay;
    }

    /** Napojí burzu na mesto a register: udalosti menia dopyt, firmy na burze majú obmedzený výber a zatvorenie. */
    static void wire(InvestMarket market, EconomyState state, NpcEconomy city) {
        state.companies().setListed(market.listings::containsKey);
        state.companies().setPooling(true);
        state.companies().setListedMaxWage(BurzaConfig.rules().listedMaxWage());
        city.setDemandShock(sector -> market.demandBps(sector, city.lastProcessedDay() + 1));
    }

    /** Pred NPC ekonomikou: napojenie (lacné, len odkazy). */
    static void beforeTick(MinecraftServer server, EconomyState state) {
        wire(market(server), state, NpcSavedData.get(server).state().city());
    }

    static void tick(MinecraftServer server, EconomySavedData economy, long day) {
        InvestSavedData data = InvestSavedData.get(server);
        NpcEconomy city = NpcSavedData.get(server).state().city();
        if (!NpcConfig.enabled() || data.state().lastDay >= day || city.lastProcessedDay() < day) return;
        advance(data.state(), economy.state(), city, day);
        data.setDirty();
        economy.setDirty();
        NpcSavedData.get(server).setDirty();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p.containerMenu instanceof ExchangeMenu menu) menu.refreshIfNewDay(p);
            report(p, data.state(), day);
        }
    }

    /** Správa hráčovi o pokynoch, ktoré jeho maklér dnes vybavil. */
    private static void report(ServerPlayer p, InvestMarket market, long day) {
        if (market.orders.isEmpty()) return;
        String account = EconomyService.account(p).id();
        for (sk.realms.economy.invest.BrokerOrder o : market.orders) {
            if (o.doneDay != day || !o.account.equals(account)) continue;
            var name = net.minecraft.network.chat.Component.translatable(o.name);
            p.sendSystemMessage(o.refusal == InvestMarket.Refusal.NONE
                    ? net.minecraft.network.chat.Component.translatable("realms_economy.exchange.broker.done." + (o.buy ? "buy" : "sell"), o.shares, name, o.amount)
                    : net.minecraft.network.chat.Component.translatable("realms_economy.exchange.broker.failed", name,
                            net.minecraft.network.chat.Component.translatable(o.refusal.translationKey())));
        }
    }

    /** Jeden deň burzy (aj pre testy a scenár snímok). */
    public static void advance(InvestMarket market, EconomyState state, NpcEconomy city, long day) {
        wire(market, state, city);
        market.onNewDay(ctx(state, city, day));
    }

    private static InvestMarket.Ctx ctx(EconomyState state, NpcEconomy city, long day) {
        return new InvestMarket.Ctx(state.ledger(), state.events(), state.companies(), city, BurzaConfig.rules(),
                state.centralBank().baseRateBps(), state.market().fundInflationBps(EconomyConfig.periodDays()), day);
    }

    private static InvestMarket.Ctx ctx(ServerPlayer p) {
        MinecraftServer server = p.level().getServer();
        EconomyState state = EconomyService.state(server);
        state.companies().setRules(EconomyConfig.companyRules(NpcService.cityMoney(server)));
        return ctx(state, NpcSavedData.get(server).state().city(),
                Math.max(EconomyService.day(server), lastDay(server)));
    }

    private static void dirty(MinecraftServer server) {
        InvestSavedData.get(server).setDirty();
        EconomySavedData.get(server).setDirty();
        NpcSavedData.get(server).setDirty();
    }

    // ---------------------------------------------------------------- akcie hráča

    /** Čo sa dá robiť z maklérskej knihy; správa firmy a fondov ostáva pri kurzovej tabuli. */
    private static final java.util.Set<Integer> REMOTE = java.util.Set.of(ExchangeRequest.BUY, ExchangeRequest.SELL, ExchangeRequest.INVEST,
            ExchangeRequest.REDEEM, ExchangeRequest.BROKER, ExchangeRequest.CANCEL_ORDER, ExchangeRequest.PAYOUT);

    public static EconomyService.Outcome handle(ServerPlayer p, ExchangeRequest r) { return handle(p, r, false); }

    public static EconomyService.Outcome handle(ServerPlayer p, ExchangeRequest r, boolean remote) {
        if (remote && !REMOTE.contains(r.action())) {
            return new EconomyService.Outcome(false, InvestMarket.Refusal.AT_BOARD.translationKey(), 0, 0);
        }
        MinecraftServer server = p.level().getServer();
        InvestMarket market = market(server);
        InvestMarket.Ctx c = ctx(p);
        String account = EconomyService.account(p).id();
        String owner = p.getUUID().toString();
        InvestMarket.ensureAccounts(c.ledger(), c.day());
        if (r.action() >= ExchangeRequest.BRANCH_OPEN) return branch(server, market, c, owner, r);
        if (r.action() >= ExchangeRequest.BOND_ASK) return CapitalService.bonds(p, r);
        if (r.action() >= ExchangeRequest.ALLY) return PowerService.defend(p, r);
        InvestMarket.Result result = switch (r.action()) {
            case ExchangeRequest.BUY -> remote ? market.order(c, account, r.id(), true, r.amount()) : market.buy(c, account, r.id(), r.amount());
            case ExchangeRequest.SELL -> remote ? market.order(c, account, r.id(), false, r.amount()) : market.sell(c, account, r.id(), r.amount());
            case ExchangeRequest.INVEST -> market.invest(c, account, r.id(), r.amount());
            case ExchangeRequest.REDEEM -> market.redeem(c, account, r.id(), r.amount());
            case ExchangeRequest.LIST -> market.list(c, account, owner, r.id(), r.amount());
            case ExchangeRequest.DIVIDEND -> market.dividend(c, owner, r.id(), r.amount());
            case ExchangeRequest.DELIST -> market.delist(c, account, owner, r.id());
            case ExchangeRequest.CREATE_FUND -> r.a() < FundType.values().length
                    ? market.createFund(c, owner, r.id(), FundType.values()[r.a()]) : null;
            case ExchangeRequest.SET_FUND, ExchangeRequest.PICK -> setFund(p, market, r);
            case ExchangeRequest.BROKER -> market.chooseBroker(c, account, r.id());
            case ExchangeRequest.CANCEL_ORDER -> market.cancelOrder(account, r.amount());
            case ExchangeRequest.PAYOUT -> market.payout(account, r.id(), r.a() == 1);
            case ExchangeRequest.BROKER_FEE -> market.setBrokerFee(c, owner, r.id(), r.amount());
            default -> null;
        };
        if (result == null) return null;
        dirty(server);
        String key = result.ok() ? "realms_economy.exchange.msg."
                + (remote && r.action() <= ExchangeRequest.SELL ? "ordered" : MESSAGES[r.action()]) : result.refusal().translationKey();
        return new EconomyService.Outcome(result.ok(), key, result.amount(), 0);
    }

    private static EconomyService.Outcome branch(MinecraftServer server, InvestMarket market, InvestMarket.Ctx c, String owner, ExchangeRequest r) {
        InvestMarket.Result result = switch (r.action()) {
            case ExchangeRequest.BRANCH_OPEN -> market.branches.open(c, owner, r.id(), r.a());
            case ExchangeRequest.BRANCH_CLOSE -> market.branches.close(market, c, owner, r.id(), r.a());
            default -> market.branches.keep(market, c, owner, r.id(), r.a() - 1);
        };
        dirty(server);
        String key = result.ok() ? "realms_economy.exchange.msg." + switch (r.action()) {
            case ExchangeRequest.BRANCH_OPEN -> "branch_open";
            case ExchangeRequest.BRANCH_CLOSE -> "branch_closed";
            default -> "keep";
        } : result.refusal().translationKey();
        return new EconomyService.Outcome(result.ok(), key, result.amount(), 0);
    }

    /** Pobočky a vlastné peniaze jednej investičnej spoločnosti pre obrazovku. */
    private static ExchangeSnapshot.Branches branches(InvestMarket market, String company) {
        List<ExchangeSnapshot.Town> towns = new java.util.ArrayList<>();
        for (int city = 0; city < sk.realms.economy.finance.TradeBook.City.values().length; city++) {
            int level = market.branches.level(company, city);
            boolean more = level < BranchBook.MAX_LEVEL;
            long deposits = BranchBook.deposits(market, company, city);
            towns.add(new ExchangeSnapshot.Town(level, deposits, BranchBook.clients(deposits), BranchBook.capacity(level), BranchBook.upkeep(level),
                    more ? BranchBook.cost(level + 1) : -1, more ? BranchBook.capacity(level + 1) : 0));
        }
        return new ExchangeSnapshot.Branches(company, towns, market.branches.own.getOrDefault(company, -1), BranchBook.owned(market, company));
    }

    private static final String[] MESSAGES = {"bought", "sold", "invested", "redeemed", "listed", "dividend", "delisted", "fund_created",
            "fund_set", "fund_set", "broker", "order_cancelled", "fund_set", "payout"};

    private static InvestMarket.Result setFund(ServerPlayer p, InvestMarket market, ExchangeRequest r) {
        Fund f = market.fund(r.id());
        if (f == null) return new InvestMarket.Result(InvestMarket.Refusal.NOT_FOUND, 0);
        if (f.companyId.isEmpty() || CompanyService.owned(p, f.companyId).filter(Company::active).isEmpty()) {
            return new InvestMarket.Result(InvestMarket.Refusal.NOT_OWNER, 0);
        }
        int v = (int) (r.a() < 4 ? Math.max(-InvestMarket.FEE_HARD, Math.min(InvestMarket.FEE_HARD, r.amount())) : Math.max(-1, Math.min(10_000, r.amount())));
        if (r.action() == ExchangeRequest.PICK) {
            boolean firm = market.listings.containsKey(r.target());
            // Klient si pýta 0 aj pre firmu, ktorá medzitým z burzy zmizla.
            if (!firm && !Fund.KINDS.contains(r.target()) && !f.parts.containsKey(r.target())) return new InvestMarket.Result(InvestMarket.Refusal.NOT_FOUND, 0);
            if (firm && !f.parts.containsKey(r.target()) && f.parts.size() >= Fund.MAX_PARTS) return new InvestMarket.Result(InvestMarket.Refusal.AMOUNT, 0);
            f.part(r.target(), (int) Math.max(0, Math.min(100, r.amount())));
        } else {
            switch (r.a()) {
                case 0 -> f.entryBps = v;
                case 1 -> f.manageBps = v;
                case 2 -> f.perfBps = v;
                case 3 -> f.exitBps = v;
                case 4 -> f.mix = v;
                case 5 -> f.mixStocks = v;
                case 6 -> f.hedge = v > 0;
                case 7 -> {
                    f.wholeMarket = v > 0;
                    if (f.wholeMarket) f.picks.clear();
                }
                case 8 -> {
                    f.sector = v < Sector.values().length ? v : -1;
                    rule(f);
                }
                case 9 -> {
                    f.style = v < FirmStyle.values().length ? v : -1;
                    rule(f);
                }
                case 10 -> {
                    f.top = v;
                    rule(f);
                }
                default -> {
                    return null;
                }
            }
        }
        InvestMarket.clamp(f);
        return new InvestMarket.Result(InvestMarket.Refusal.NONE, 0);
    }

    /** Zmena pravidla výberu vypne celý trh aj ručný výber. */
    private static void rule(Fund f) {
        f.wholeMarket = false;
        f.picks.clear();
    }

    // ---------------------------------------------------------------- právna forma a imanie (register firiem)

    public static EconomyService.Outcome changeForm(ServerPlayer p, String companyId, LegalForm next) {
        if (CompanyService.owned(p, companyId).isEmpty()) return CompanyService.refused(CompanyRefusal.NOT_OWNER);
        InvestMarket.Ctx c = ctx(p);
        var r = c.companies().changeForm(companyId, next, EconomyService.account(p).id(), c.day(), c.day() * EconomyService.TICKS_PER_DAY);
        dirty(p.level().getServer());
        return r.ok() ? CompanyService.ok("realms_economy.company.msg.form_changed", 0) : CompanyService.refused(r.refusal());
    }

    public static EconomyService.Outcome raiseCapital(ServerPlayer p, String companyId, long amount) {
        if (CompanyService.owned(p, companyId).isEmpty()) return CompanyService.refused(CompanyRefusal.NOT_OWNER);
        InvestMarket.Ctx c = ctx(p);
        var r = c.companies().raiseCapital(companyId, EconomyService.account(p).id(), amount, null, c.day(), c.day() * EconomyService.TICKS_PER_DAY);
        dirty(p.level().getServer());
        return r.ok() ? CompanyService.ok("realms_economy.company.msg.capital_raised", amount) : CompanyService.refused(r.refusal());
    }

    // ---------------------------------------------------------------- prehľad

    /** Údaje pre kurzovú tabuľu vo svete (JSON): kurzy, vývoj indexu a nálada trhu. */
    public static String board(MinecraftServer server) {
        InvestMarket market = market(server);
        BoardData d = new BoardData();
        for (Listing l : market.listings.values()) {
            d.rows.add(new BoardData.Row(l.npc ? l.name + ".short" : l.name, l.halted ? 0 : l.price, l.changeBps()));
        }
        d.index.addAll(market.index);
        Shock crisis = market.crisis(Math.max(EconomyService.day(server), market.lastDay));
        d.mood = crisis == null ? 0 : Integer.signum(crisis.effectBps());
        return GSON.toJson(d);
    }

    private static final com.google.gson.Gson GSON = new com.google.gson.Gson();

    /** Čo ukazuje tabuľa; {@code price} v centoch, 0 = ešte sa neobchoduje. */
    public static final class BoardData {
        public record Row(String name, long price, long day) {
        }

        public List<Row> rows = new ArrayList<>();
        public List<Long> index = new ArrayList<>();
        public int mood;

        public static BoardData parse(String json) {
            BoardData d = json.isEmpty() ? null : GSON.fromJson(json, BoardData.class);
            return d == null ? new BoardData() : d;
        }
    }

    /** Výnos, ktorý je práve na ceste na účet; keď žiadny nie je, dnešný výnos. */
    private static long pending(InvestMarket market, String account, String fund, long today) {
        for (InvestMarket.Payout x : market.payouts) if (x.account().equals(account) && x.fund().equals(fund)) return x.amount();
        return today;
    }

    /** O koľko herných hodín príde výnos na účet; −1 = nič nie je na ceste. */
    private static int coming(ServerPlayer p, InvestMarket market, String account, String fund) {
        long now = EconomyService.time(p.level().getServer());
        for (InvestMarket.Payout x : market.payouts) {
            if (x.account().equals(account) && x.fund().equals(fund)) return (int) Math.max(1, (x.at() - now + 999) / 1_000);
        }
        return -1;
    }

    /** Výnosy, ktorých čas prišiel: na účet a správa hráčovi. Volá sa každý tik, väčšinou nerobí nič. */
    static void payouts(MinecraftServer server) {
        InvestMarket market = market(server);
        if (market.payouts.isEmpty()) return;
        long now = EconomyService.time(server);
        if (market.payouts.stream().noneMatch(x -> x.at() <= now)) return;
        EconomyState state = EconomyService.state(server);
        InvestMarket.Ctx c = ctx(state, NpcSavedData.get(server).state().city(), Math.max(EconomyService.day(server), lastDay(server)));
        for (InvestMarket.Payout x : market.payDue(c, now)) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!EconomyService.account(p).id().equals(x.account())) continue;
                Fund f = market.fund(x.fund());
                p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_economy.exchange.payout.arrived",
                        net.minecraft.network.chat.Component.translatable(f.type.translationKey()), CompanyService.money(x.amount())));
                if (p.containerMenu instanceof ExchangeMenu menu) menu.sendSnapshot(p);
            }
        }
        dirty(server);
    }

    public static ExchangeSnapshot.View view(ServerPlayer p, EconomyService.Outcome outcome) { return view(p, outcome, false); }

    public static ExchangeSnapshot.View view(ServerPlayer p, EconomyService.Outcome outcome, boolean remote) {
        InvestMarket market = market(p.level().getServer());
        InvestMarket.Ctx c = ctx(p);
        InvestRules rules = c.rules();
        String account = EconomyService.account(p).id();
        ExchangeSnapshot.View v = new ExchangeSnapshot.View();
        v.day = c.day();
        v.remote = remote;
        v.broker = market.brokerOf(c, account);
        v.brokerBps = market.brokerBps(rules, v.broker);
        v.brokers.add(new ExchangeSnapshot.Broker("", "", rules.cityBrokerBps(), market.brokerClients(c, "")));
        for (Company co : c.companies().all()) {
            if (InvestMarket.canBroker(co)) v.brokers.add(new ExchangeSnapshot.Broker(co.id(), co.name(), market.brokerBps(rules, co.id()),
                    market.brokerClients(c, co.id())));
        }
        for (sk.realms.economy.invest.BrokerOrder o : market.orders) {
            if (o.account.equals(account)) {
                v.orders.addFirst(new ExchangeSnapshot.Order(o.id, o.name, o.npc, o.buy, o.shares, o.day, o.doneDay, o.refusal.ordinal(), o.amount, o.fee));
            }
        }
        v.balance = c.ledger().balance(account);
        v.influenceBps = CommerceService.state(p.level().getServer()).fair.share.getOrDefault(p.getUUID().toString(), 0);
        v.influenceCapBps = sk.realms.economy.config.CommerceConfig.rules().influenceBps();
        v.spreadBps = rules.spreadBps();
        v.listingFee = rules.listingFee();
        v.listingCapital = rules.listingMinCapital();
        v.listingReports = rules.listingReports();
        v.listingProfitable = rules.listingProfitable();
        v.listingFloatBps = rules.listingMinFloatBps();
        Shock crisis = market.crisis(c.day());
        v.crisisBps = crisis == null ? 0 : crisis.effectBps();
        v.index.addAll(market.index);
        for (Listing l : market.listings.values()) {
            v.stocks.add(new ExchangeSnapshot.Stock(l.id, l.npc, l.name, l.sector.ordinal(), l.style.ordinal(), l.price, l.changeBps(),
                    l.changeBps(7), List.copyOf(l.history), List.copyOf(l.profits), l.debt, l.dividend, l.halted,
                    market.shares(c, l, InvestMarket.MARKET_ACCOUNT), market.shares(c, l, account), l.costs.getOrDefault(account, 0L)));
        }
        for (Fund f : market.funds.values()) {
            Company co = f.companyId.isEmpty() ? null : c.companies().company(f.companyId).orElse(null);
            Fund.Holding h = f.holders.get(account);
            boolean mine = co != null && co.active() && co.ownedBy(OwnerKind.PLAYER, p.getUUID().toString());
            v.funds.add(new ExchangeSnapshot.Fund(f.id, co == null ? "" : co.name(), f.type.ordinal(), f.nav, List.copyOf(f.history),
                    market.risk(f), f.entryBps, f.manageBps, f.perfBps, f.exitBps, f.value(account), h == null ? 0 : h.cost, f.assets(), mine,
                    f.mix, f.mixStocks, f.hedge, f.wholeMarket, f.sector, f.style, f.top, new ArrayList<>(f.picks), market.clients(c, f),
                    h != null && h.payout, h == null ? 0 : pending(market, account, f.id, h.dayGain), coming(p, market, account, f.id), f.lent,
                    mine ? new java.util.LinkedHashMap<>(f.parts) : java.util.Map.of(), mine ? List.copyOf(f.people) : List.of()));
        }
        for (Company co : CompanyService.companiesOf(p)) {
            boolean investment = co.type() == CompanyType.INVESTMENT_COMPANY;
            if (!co.active()) continue;
            Listing l = market.listings.get(co.id());
            v.firms.add(new ExchangeSnapshot.Firm(co.id(), co.name(), co.form() == LegalForm.JOINT_STOCK, investment, co.capital(),
                    c.ledger().balance(co.accountId()), c.companies().profits(co.id()), l != null,
                    l != null ? 0 : market.listingCheck(c, co.id()).ordinal(),
                    l != null ? l.price * Listing.SHARES / 100 : market.estimate(c, co) * Listing.SHARES / 100,
                    l == null ? 0 : market.shares(c, l, account), market.earnedWeek(co.id())));
        }
        if (!remote) PowerService.takeovers(p, v);
        if (!remote) CapitalService.bonds(p, v);
        if (!remote) for (Company co : CompanyService.companiesOf(p)) {
            if (co.active() && co.type() == CompanyType.INVESTMENT_COMPANY) v.branches.add(branches(market, co.id()));
        }
        if (!remote) for (ExchangeSnapshot.Firm f : v.firms) if (f.investment()) offers(p, market, c, v, f.id());
        if (outcome != null) {
            v.message = outcome.messageKey();
            v.messageAmount = outcome.amount();
            v.messageOk = outcome.ok();
        }
        return v;
    }

    /** Odhad klientov každého fondu, makléra a emisií spoločnosti a najlepšia zmena poplatku. */
    private static void offers(ServerPlayer p, InvestMarket market, InvestMarket.Ctx c, ExchangeSnapshot.View v, String company) {
        for (Fund f : market.funds.values()) {
            if (!f.companyId.equals(company)) continue;
            int now = sk.realms.economy.invest.NpcInvestors.expected(market, c, f), best = now, field = -1;
            long value = 0;
            for (int i = 0; i < 4; i++) {
                int fee = fee(f, i);
                if (fee <= 0) continue;
                int n = expected(market, c, f, i, fee / 2);
                if (n <= best) continue;
                best = n;
                field = i;
                value = fee / 2;
            }
            v.offers.add(new ExchangeSnapshot.Offer(f.id, "fund", now, field, value, best));
        }
        int fee = market.brokerBps(c.rules(), company), low = Math.min(fee, c.rules().cityBrokerBps()) - 10;
        int now = sk.realms.economy.invest.NpcInvestors.expected(market, c, company, fee), more = sk.realms.economy.invest.NpcInvestors.expected(market, c, company, low);
        v.offers.add(new ExchangeSnapshot.Offer(company, "broker", now, more > now ? 0 : -1, low, more));
        int part = CapitalService.emissionShare(p, company, null), better = CapitalService.emissionShare(p, company, 200);
        v.offers.add(new ExchangeSnapshot.Offer(company, "desk", part, better > part ? 0 : -1, 200, better));
    }

    private static int fee(Fund f, int field) {
        return switch (field) { case 0 -> f.entryBps; case 1 -> f.manageBps; case 2 -> f.perfBps; default -> f.exitBps; };
    }

    private static void fee(Fund f, int field, int bps) {
        switch (field) {
            case 0 -> f.entryBps = bps;
            case 1 -> f.manageBps = bps;
            case 2 -> f.perfBps = bps;
            default -> f.exitBps = bps;
        }
    }

    private static int expected(InvestMarket market, InvestMarket.Ctx c, Fund f, int field, int bps) {
        int now = fee(f, field);
        fee(f, field, bps);
        try {
            return sk.realms.economy.invest.NpcInvestors.expected(market, c, f);
        } finally {
            fee(f, field, now);
        }
    }

    /** Koľko klientov by prišlo pri poplatku, ktorý majiteľ práve píše. */
    public static void preview(ServerPlayer p, ExchangeSnapshot.View v, ExchangeRequest r) {
        InvestMarket market = market(p.level().getServer());
        InvestMarket.Ctx c = ctx(p);
        if (v.offers.stream().noneMatch(o -> o.id().equals(r.id()) && o.kind().equals(r.target())) || Math.abs(r.amount()) > InvestMarket.FEE_HARD) return;
        int bps = (int) r.amount();
        v.draftClients = switch (r.target()) {
            case "fund" -> r.a() < 4 ? expected(market, c, market.fund(r.id()), r.a(), bps) : 0;
            case "broker" -> sk.realms.economy.invest.NpcInvestors.expected(market, c, r.id(), bps);
            default -> CapitalService.emissionShare(p, r.id(), bps);
        };
        v.draft = r.id() + "/" + r.target();
        v.draftField = r.a();
        v.draftValue = r.amount();
    }

    /** Správy z burzy pre nástenku: náznaky, krízy, vstupy, dividendy a nové fondy za posledných 14 dní, najnovšie prvé. */
    public static List<EconomicEvent> news(EconomyState state, long day, int max) {
        return state.events().recent(max, e -> e.gameDay() >= day - 14 && NEWS.contains(e.type()));
    }

    private static final java.util.Set<String> NEWS = java.util.Set.of("exchange_hint", "exchange_crisis", "exchange_boom",
            "exchange_listed", "exchange_delisted", "exchange_dividend", "fund_opened",
            "loan_default", "holding_caught", "trade_storm", "trade_shortage", "trade_glut",
            "market_hint", "market_start", "market_end", "company_sold", "fund_manipulation", "state_founded", "state_constitution",
            "state_election", "state_head", "state_government", "state_crisis", "state_law", "state_tax_up", "state_tax_down",
            "state_rumour", "state_charged", "state_guilty",
            "state_treaty", "state_treaty_end", "state_embargo", "state_embargo_end", "state_league", "state_nationalised",
            "state_strike", "state_protest", "state_revolt", "state_coup", "state_calm", "state_toppled", "state_plot", "state_raid", "state_war", "state_peace", "state_threat", "state_offer", "state_province", "state_secede");
}
