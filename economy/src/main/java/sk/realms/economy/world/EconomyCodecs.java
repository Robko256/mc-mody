package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.CentralBank;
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
                                   Map<String, Long> loans, long today) {
    }

    private static final Codec<CentralBankData> CB_DATA = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("rate_bps").forGetter(CentralBankData::rate),
            Codec.LONG.optionalFieldOf("window", 0L).forGetter(CentralBankData::window),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("sold", Map.of()).forGetter(CentralBankData::sold),
            Codec.unboundedMap(Codec.STRING, Codec.LONG.listOf()).optionalFieldOf("stats", Map.of()).forGetter(CentralBankData::stats),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("loans", Map.of()).forGetter(CentralBankData::loans),
            Codec.LONG.optionalFieldOf("bought_today", 0L).forGetter(CentralBankData::today)
    ).apply(i, CentralBankData::new));

    public static final Codec<CentralBank> CENTRAL_BANK = CB_DATA.xmap(d -> {
        CentralBank cb = new CentralBank(d.rate());
        Map<String, long[]> stats = new LinkedHashMap<>();
        d.stats().forEach((k, v) -> stats.put(k, new long[] {v.size() > 0 ? v.get(0) : 0, v.size() > 1 ? v.get(1) : 0}));
        cb.restore(d.rate(), d.window(), new HashMap<>(d.sold()), stats, new LinkedHashMap<>(d.loans()), d.today());
        return cb;
    }, cb -> {
        Map<String, List<Long>> stats = new LinkedHashMap<>();
        cb.windowStats().forEach((k, v) -> stats.put(k, List.of(v[0], v[1])));
        return new CentralBankData(cb.baseRateBps(), cb.windowIndex(), new HashMap<>(cb.soldInWindow()), stats,
                new LinkedHashMap<>(cb.loans()), cb.boughtToday());
    });

    private record EventsData(List<EconomicEvent> events, long nextId) {
    }

    public static final Codec<EventJournal> EVENTS = RecordCodecBuilder.<EventsData>create(i -> i.group(
            EVENT.listOf().optionalFieldOf("events", List.of()).forGetter(EventsData::events),
            Codec.LONG.optionalFieldOf("next_id", 1L).forGetter(EventsData::nextId)
    ).apply(i, EventsData::new)).xmap(d -> EventJournal.restore(d.events(), d.nextId()), j -> new EventsData(j.all(), j.nextId()));

    private record StateData(int schema, Ledger ledger, CentralBank cb, EventJournal events, long lastDay) {
    }

    public static final Codec<EconomyState> STATE = RecordCodecBuilder.<StateData>create(i -> i.group(
            Codec.INT.optionalFieldOf("schema", EconomyState.SCHEMA_VERSION).forGetter(StateData::schema),
            LEDGER.fieldOf("ledger").forGetter(StateData::ledger),
            CENTRAL_BANK.fieldOf("central_bank").forGetter(StateData::cb),
            EVENTS.fieldOf("events").forGetter(StateData::events),
            Codec.LONG.optionalFieldOf("last_day", 0L).forGetter(StateData::lastDay)
    ).apply(i, StateData::new)).xmap(
            d -> new EconomyState(d.ledger(), d.cb(), d.events(), d.lastDay()),
            s -> new StateData(EconomyState.SCHEMA_VERSION, s.ledger(), s.centralBank(), s.events(), s.lastProcessedDay()));
}
