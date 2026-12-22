package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.EconomicEvent;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.core.TxType;

/**
 * Codecy ekonomického stavu pre uloženie sveta. Schéma má verziu ({@link EconomyState#SCHEMA_VERSION});
 * pri zmene formátu pridať migráciu v {@link #STATE}, staré polia nemazať.
 */
public final class EconomyCodecs {
    private EconomyCodecs() {
    }

    private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.xmap(name -> Enum.valueOf(type, name), Enum::name);
    }

    public static final Codec<Account> ACCOUNT = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Account::id),
            enumCodec(AccountKind.class).fieldOf("kind").forGetter(Account::kind),
            Codec.STRING.optionalFieldOf("owner", "").forGetter(Account::owner),
            Codec.STRING.optionalFieldOf("name", "").forGetter(Account::name),
            Codec.BOOL.optionalFieldOf("negative", false).forGetter(Account::mayGoNegative),
            Codec.LONG.optionalFieldOf("opened", 0L).forGetter(Account::openedDay),
            Codec.LONG.fieldOf("balance").forGetter(Account::balance)
    ).apply(i, Account::new));

    public static final Codec<Leg> LEG = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("from").forGetter(Leg::from),
            Codec.STRING.fieldOf("to").forGetter(Leg::to),
            Codec.LONG.fieldOf("amount").forGetter(Leg::amount)
    ).apply(i, Leg::new));

    public static final Codec<Transaction> TRANSACTION = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(Transaction::id),
            Codec.LONG.fieldOf("day").forGetter(Transaction::gameDay),
            Codec.LONG.optionalFieldOf("time", 0L).forGetter(Transaction::gameTime),
            enumCodec(TxType.class).fieldOf("type").forGetter(Transaction::type),
            LEG.listOf().fieldOf("legs").forGetter(Transaction::legs),
            Codec.STRING.optionalFieldOf("memo", "").forGetter(Transaction::memo),
            Codec.STRING.optionalFieldOf("request", "").forGetter(Transaction::requestId)
    ).apply(i, Transaction::new));

    public static final Codec<EconomicEvent> EVENT = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(EconomicEvent::id),
            Codec.LONG.fieldOf("day").forGetter(EconomicEvent::gameDay),
            Codec.STRING.fieldOf("type").forGetter(EconomicEvent::type),
            enumCodec(EventVisibility.class).fieldOf("visibility").forGetter(EconomicEvent::visibility),
            Codec.STRING.optionalFieldOf("subject", "").forGetter(EconomicEvent::subject),
            Codec.LONG.optionalFieldOf("amount", 0L).forGetter(EconomicEvent::amount),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("data", Map.of()).forGetter(EconomicEvent::data)
    ).apply(i, EconomicEvent::new));

    private record LedgerData(List<Account> accounts, List<Transaction> journal, long nextTx, Map<String, Long> requests) {
    }

    private static final Codec<LedgerData> LEDGER_DATA = RecordCodecBuilder.create(i -> i.group(
            ACCOUNT.listOf().fieldOf("accounts").forGetter(LedgerData::accounts),
            TRANSACTION.listOf().optionalFieldOf("journal", List.of()).forGetter(LedgerData::journal),
            Codec.LONG.optionalFieldOf("next_tx", 1L).forGetter(LedgerData::nextTx),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("requests", Map.of()).forGetter(LedgerData::requests)
    ).apply(i, LedgerData::new));

    public static final Codec<Ledger> LEDGER = LEDGER_DATA.xmap(
            d -> Ledger.restore(new ArrayList<>(d.accounts()), d.journal(), d.nextTx(), d.requests()),
            l -> new LedgerData(new ArrayList<>(l.accounts()), l.journal(), l.nextTxId(), new LinkedHashMap<>(l.processedRequests())));

    private record CentralBankData(int rate, long window, Map<String, Integer> sold, Map<String, List<Long>> stats,
                                   Map<String, Long> loans, long today, List<CentralBank.RateRecord> rates) {
    }

    public static final Codec<CentralBank.RateRecord> RATE_RECORD = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(CentralBank.RateRecord::day),
            Codec.INT.fieldOf("rate_bps").forGetter(CentralBank.RateRecord::rateBps),
            Codec.LONG.optionalFieldOf("inflation_bps", 0L).forGetter(CentralBank.RateRecord::inflationBps)
    ).apply(i, CentralBank.RateRecord::new));

    private static final Codec<CentralBankData> CB_DATA = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("rate_bps").forGetter(CentralBankData::rate),
            Codec.LONG.optionalFieldOf("window", 0L).forGetter(CentralBankData::window),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("sold", Map.of()).forGetter(CentralBankData::sold),
            Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()).optionalFieldOf("stats", Map.of()).forGetter(CentralBankData::stats),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("loans", Map.of()).forGetter(CentralBankData::loans),
            Codec.LONG.optionalFieldOf("bought_today", 0L).forGetter(CentralBankData::today),
            RATE_RECORD.listOf().optionalFieldOf("rate_history", List.of()).forGetter(CentralBankData::rates)
    ).apply(i, CentralBankData::new));

    public static final Codec<CentralBank> CENTRAL_BANK = CB_DATA.xmap(d -> {
        CentralBank cb = new CentralBank(d.rate());
        Map<String, long[]> stats = new LinkedHashMap<>();
        d.stats().forEach((k, v) -> stats.put(k, new long[] {v.size() > 0 ? v.get(0) : 0, v.size() > 1 ? v.get(1) : 0}));
        cb.restore(d.rate(), d.window(), new HashMap<>(d.sold()), stats, new LinkedHashMap<>(d.loans()), d.today());
        cb.restoreRateHistory(d.rates());
        return cb;
    }, cb -> {
        Map<String, List<Long>> stats = new LinkedHashMap<>();
        cb.windowStats().forEach((k, v) -> stats.put(k, List.of(v[0], v[1])));
        return new CentralBankData(cb.baseRateBps(), cb.windowIndex(), new HashMap<>(cb.soldInWindow()), stats,
                new LinkedHashMap<>(cb.loans()), cb.boughtToday(), cb.rateHistory());
    });

    private record EventsData(List<EconomicEvent> events, long nextId) {
    }

    public static final Codec<EventJournal> EVENTS = RecordCodecBuilder.<EventsData>create(i -> i.group(
            EVENT.listOf().optionalFieldOf("events", List.of()).forGetter(EventsData::events),
            Codec.LONG.optionalFieldOf("next_id", 1L).forGetter(EventsData::nextId)
    ).apply(i, EventsData::new)).xmap(d -> EventJournal.restore(d.events(), d.nextId()), j -> new EventsData(j.all(), j.nextId()));

    public static final Codec<CommercialBank.CashOrder> CASH_ORDER = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(CommercialBank.CashOrder::id),
            Codec.STRING.fieldOf("owner").forGetter(CommercialBank.CashOrder::owner),
            Codec.STRING.fieldOf("account").forGetter(CommercialBank.CashOrder::accountId),
            Codec.LONG.fieldOf("amount").forGetter(CommercialBank.CashOrder::amount),
            Codec.LONG.fieldOf("ready_day").forGetter(CommercialBank.CashOrder::readyDay)
    ).apply(i, CommercialBank.CashOrder::new));

    /** Kľúče máp musia byť v NBT reťazce – čísla kariet a terminálov sa ukladajú ako text. */
    private static final Codec<Map<Long, String>> LONG_KEY_STRING_MAP = Codec.unboundedMap(Codec.STRING, Codec.STRING).xmap(
            m -> { Map<Long, String> out = new LinkedHashMap<>(); m.forEach((k, v) -> out.put(Long.parseLong(k), v)); return out; },
            m -> { Map<String, String> out = new LinkedHashMap<>(); m.forEach((k, v) -> out.put(Long.toString(k), v)); return out; });
    private static final Codec<Map<Long, Long>> LONG_KEY_LONG_MAP = Codec.unboundedMap(Codec.STRING, Codec.LONG).xmap(
            m -> { Map<Long, Long> out = new LinkedHashMap<>(); m.forEach((k, v) -> out.put(Long.parseLong(k), v)); return out; },
            m -> { Map<String, Long> out = new LinkedHashMap<>(); m.forEach((k, v) -> out.put(Long.toString(k), v)); return out; });

    private record BankCounters(long vault, long incoming, long nextCard, long nextTerminal, long nextOrder, long fees, long payments) {
    }

    private static final Codec<BankCounters> BANK_COUNTERS = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.optionalFieldOf("vault", 0L).forGetter(BankCounters::vault),
            Codec.LONG.optionalFieldOf("incoming", 0L).forGetter(BankCounters::incoming),
            Codec.LONG.optionalFieldOf("next_card", 1L).forGetter(BankCounters::nextCard),
            Codec.LONG.optionalFieldOf("next_terminal", 1L).forGetter(BankCounters::nextTerminal),
            Codec.LONG.optionalFieldOf("next_order", 1L).forGetter(BankCounters::nextOrder),
            Codec.LONG.optionalFieldOf("fees_today", 0L).forGetter(BankCounters::fees),
            Codec.LONG.optionalFieldOf("payments_today", 0L).forGetter(BankCounters::payments)
    ).apply(i, BankCounters::new));

    private record BankData(String id, BankCounters counters, Map<String, Long> cards, Map<Long, String> terminals,
                            Map<Long, Long> atm, List<CommercialBank.CashOrder> orders, String account) {
    }

    public static final Codec<CommercialBank> BANK = RecordCodecBuilder.<BankData>create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(BankData::id),
            BANK_COUNTERS.fieldOf("counters").forGetter(BankData::counters),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("cards", Map.of()).forGetter(BankData::cards),
            LONG_KEY_STRING_MAP.optionalFieldOf("terminals", Map.of()).forGetter(BankData::terminals),
            LONG_KEY_LONG_MAP.optionalFieldOf("atm_used", Map.of()).forGetter(BankData::atm),
            CASH_ORDER.listOf().optionalFieldOf("orders", List.of()).forGetter(BankData::orders),
            Codec.STRING.optionalFieldOf("account", "").forGetter(BankData::account)
    ).apply(i, BankData::new)).xmap(d -> {
        CommercialBank bank = new CommercialBank(d.id(), d.account());
        BankCounters c = d.counters();
        bank.restore(c.vault(), c.incoming(), c.nextCard(), c.nextTerminal(), c.nextOrder(), c.fees(), c.payments(),
                d.cards(), d.terminals(), d.atm(), d.orders());
        return bank;
    }, b -> new BankData(b.id(), new BankCounters(b.vaultCash(), b.incomingCash(), b.nextCardNumber(), b.nextTerminalId(),
            b.nextOrderId(), b.feesToday(), b.paymentsToday()), new LinkedHashMap<>(b.cards()), new LinkedHashMap<>(b.terminals()),
            new LinkedHashMap<>(b.atmUsedToday()), new ArrayList<>(b.orders()), b.accountId()));

    // ---------------------------------------------------------------- mestský trh (schéma 3)

    public static final Codec<CityMarket.Order> MARKET_ORDER = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("id").forGetter(CityMarket.Order::id),
            Codec.STRING.fieldOf("owner").forGetter(CityMarket.Order::owner),
            Codec.STRING.fieldOf("account").forGetter(CityMarket.Order::account),
            Codec.STRING.fieldOf("good").forGetter(CityMarket.Order::good),
            enumCodec(CityMarket.Side.class).fieldOf("side").forGetter(CityMarket.Order::side),
            Codec.LONG.fieldOf("price").forGetter(CityMarket.Order::price),
            Codec.LONG.fieldOf("qty").forGetter(CityMarket.Order::qty),
            Codec.LONG.fieldOf("day").forGetter(CityMarket.Order::day),
            Codec.LONG.optionalFieldOf("filled", 0L).forGetter(CityMarket.Order::filled),
            Codec.LONG.optionalFieldOf("settled", 0L).forGetter(CityMarket.Order::settled),
            RecordCodecBuilder.<CityMarket.Venue>create(v -> v.group(
                    Codec.STRING.fieldOf("account").forGetter(CityMarket.Venue::account),
                    Codec.INT.fieldOf("fee_bps").forGetter(CityMarket.Venue::feeBps)
            ).apply(v, CityMarket.Venue::new)).optionalFieldOf("venue", CityMarket.Venue.CITY).forGetter(CityMarket.Order::venue)
    ).apply(i, CityMarket.Order::new));

    public static final Codec<CityMarket.DayStat> DAY_STAT = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("day").forGetter(CityMarket.DayStat::day),
            Codec.LONG.fieldOf("mid").forGetter(CityMarket.DayStat::mid),
            Codec.LONG.optionalFieldOf("volume", 0L).forGetter(CityMarket.DayStat::volume),
            Codec.LONG.optionalFieldOf("top_trader", 0L).forGetter(CityMarket.DayStat::topTrader)
    ).apply(i, CityMarket.DayStat::new));

    private static final Codec<Map<String, Map<String, Long>>> NESTED_LONGS =
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.LONG));

    private record MarketData(Map<String, Long> stock, List<CityMarket.Order> orders, Map<String, Map<String, Long>> warehouse,
                              Map<String, List<CityMarket.DayStat>> history, Map<String, Long> volume,
                              Map<String, Map<String, Long>> traders, long nextOrder) {
    }

    public static final Codec<CityMarket> MARKET = RecordCodecBuilder.<MarketData>create(i -> i.group(
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("stock", Map.of()).forGetter(MarketData::stock),
            MARKET_ORDER.listOf().optionalFieldOf("orders", List.of()).forGetter(MarketData::orders),
            NESTED_LONGS.optionalFieldOf("warehouse", Map.of()).forGetter(MarketData::warehouse),
            Codec.unboundedMap(Codec.STRING, DAY_STAT.listOf()).optionalFieldOf("history", Map.of()).forGetter(MarketData::history),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("volume_today", Map.of()).forGetter(MarketData::volume),
            NESTED_LONGS.optionalFieldOf("traders_today", Map.of()).forGetter(MarketData::traders),
            Codec.LONG.optionalFieldOf("next_order", 1L).forGetter(MarketData::nextOrder)
    ).apply(i, MarketData::new)).xmap(d -> {
        CityMarket m = new CityMarket();
        m.restore(d.stock(), d.orders(), d.warehouse(), d.history(), d.volume(), d.traders(), d.nextOrder());
        return m;
    }, m -> {
        Map<String, List<CityMarket.DayStat>> h = new LinkedHashMap<>();
        m.historyAll().forEach((k, v) -> h.put(k, List.copyOf(v)));
        Map<String, Map<String, Long>> w = new LinkedHashMap<>();
        m.warehouse().forEach((k, v) -> w.put(k, new LinkedHashMap<>(v)));
        Map<String, Map<String, Long>> t = new LinkedHashMap<>();
        m.traderToday().forEach((k, v) -> t.put(k, new LinkedHashMap<>(v)));
        return new MarketData(new LinkedHashMap<>(m.stock()), List.copyOf(m.orders()), w, h, new LinkedHashMap<>(m.volumeToday()), t, m.nextOrderId());
    });

    private record StateData(int schema, Ledger ledger, CentralBank cb, EventJournal events, Optional<CommercialBank> bank,
                             Optional<CityMarket> market, long lastDay, Optional<sk.realms.economy.core.company.CompanyRegistry> companies,
                             List<CommercialBank> playerBanks, Map<String, String> homeBanks) {
    }

    public static final Codec<EconomyState> STATE = RecordCodecBuilder.<StateData>create(i -> i.group(
            Codec.INT.optionalFieldOf("schema", EconomyState.SCHEMA_VERSION).forGetter(StateData::schema),
            LEDGER.fieldOf("ledger").forGetter(StateData::ledger),
            CENTRAL_BANK.fieldOf("central_bank").forGetter(StateData::cb),
            EVENTS.fieldOf("events").forGetter(StateData::events),
            // Schéma 1 (míľnik 1) banku nemá – vznikne nová Mestská banka s počiatočnou zásobou mincí.
            BANK.optionalFieldOf("city_bank").forGetter(StateData::bank),
            // Schéma 1–2 trh nemá – vznikne nový mestský trh so zásobou v rovnováhe.
            MARKET.optionalFieldOf("city_market").forGetter(StateData::market),
            Codec.LONG.optionalFieldOf("last_day", 0L).forGetter(StateData::lastDay),
            // Svet bez firiem (míľnik 1–2) dostane prázdny register.
            CompanyCodecs.REGISTRY.optionalFieldOf("companies").forGetter(StateData::companies),
            // Schéma 5 (banka hráča): pobočky bánk hráčov a v ktorej banke má hráč účet.
            BANK.listOf().optionalFieldOf("player_banks", List.of()).forGetter(StateData::playerBanks),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("home_banks", Map.of()).forGetter(StateData::homeBanks)
    ).apply(i, StateData::new)).xmap(
            d -> {
                EconomyState st = new EconomyState(d.ledger(), d.cb(), d.events(),
                        d.bank().orElseGet(() -> EconomyState.newCityBank(EconomyConfig.bankRules())),
                        d.market().orElseGet(CityMarket::new), EconomyConfig.marketRules(),
                        d.companies().orElseGet(sk.realms.economy.core.company.CompanyRegistry::new), d.lastDay());
                st.restoreBanks(d.playerBanks(), d.homeBanks());
                return st;
            },
            s -> new StateData(EconomyState.SCHEMA_VERSION, s.ledger(), s.centralBank(), s.events(), Optional.of(s.cityBank()),
                    Optional.of(s.market()), s.lastProcessedDay(), Optional.of(s.companies()),
                    List.copyOf(s.playerBanks().values()), new LinkedHashMap<>(s.homeBanks())));
}
