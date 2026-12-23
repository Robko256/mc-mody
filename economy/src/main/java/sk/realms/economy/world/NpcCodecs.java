package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.npc.FirmStyle;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.BankProducts;
import sk.realms.economy.npc.LoanRequest;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.NpcState;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.npc.Temperament;

/**
 * Codecy NPC ekonomiky ({@code data/realms_economy_npc.dat}). Peniaze tu nie sú (sú v účtovnej knihe), len počty
 * domácností, podiely bánk, firmy a štatistika. Schéma má verziu {@link NpcEconomy#SCHEMA_VERSION}.
 */
public final class NpcCodecs {
    private NpcCodecs() {
    }

    private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.xmap(name -> Enum.valueOf(type, name), Enum::name);
    }

    private record GroupData(sk.realms.economy.npc.Education edu, HouseholdClass cls, Temperament temp, int households, Map<String, Integer> shares,
                             List<Long> day, Map<String, Long> loans) {
    }

    private static final Codec<HouseholdGroup> GROUP = RecordCodecBuilder.<GroupData>create(i -> i.group(
            enumCodec(sk.realms.economy.npc.Education.class).fieldOf("education").forGetter(GroupData::edu),
            enumCodec(HouseholdClass.class).fieldOf("class").forGetter(GroupData::cls),
            enumCodec(Temperament.class).fieldOf("temperament").forGetter(GroupData::temp),
            Codec.INT.fieldOf("households").forGetter(GroupData::households),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("shares", Map.of()).forGetter(GroupData::shares),
            Codec.LONG.listOf().optionalFieldOf("day", List.of()).forGetter(GroupData::day),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("loans", Map.of()).forGetter(GroupData::loans)
    ).apply(i, GroupData::new)).xmap(d -> {
        HouseholdGroup g = new HouseholdGroup(NpcEconomy.CITY, d.edu(), d.temp(), d.households());
        g.setHouseholdClass(d.cls());
        g.bankShares().putAll(d.shares());
        g.loans().putAll(d.loans());
        List<Long> day = d.day();
        if (day.size() >= 4) g.restore((int) (long) day.get(0), day.get(1), day.get(2), (int) (long) day.get(3));
        if (day.size() >= 5) g.restoreUnemployed((int) (long) day.get(4));
        return g;
    }, g -> new GroupData(g.education(), g.householdClass(), g.temperament(), g.households(), new LinkedHashMap<>(g.bankShares()),
            List.of((long) g.employed(), g.income(), g.spending(), (long) g.fulfilledBps(), (long) g.unemployed()), new LinkedHashMap<>(g.loans())));

    private record BankData(String id, List<Long> values, java.util.Optional<PlayerBankData> player) {
    }

    /** Banka hráča: firma, vlastník, meno, produkty z konfigurátora, sieť a čakajúce žiadosti o úver. */
    private record PlayerBankData(String companyId, String owner, String name, List<Long> products, List<Long> values,
                                  List<LoanRequest> pending) {
    }

    private static final Codec<LoanRequest> LOAN_REQUEST = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("firm").forGetter(LoanRequest::firmId),
            Codec.LONG.fieldOf("amount").forGetter(LoanRequest::amount),
            Codec.LONG.fieldOf("day").forGetter(LoanRequest::day)
    ).apply(i, LoanRequest::new));

    private static final Codec<PlayerBankData> PLAYER_BANK = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("company").forGetter(PlayerBankData::companyId),
            Codec.STRING.optionalFieldOf("owner", "").forGetter(PlayerBankData::owner),
            Codec.STRING.optionalFieldOf("name", "").forGetter(PlayerBankData::name),
            Codec.LONG.listOf().optionalFieldOf("products", List.of()).forGetter(PlayerBankData::products),
            Codec.LONG.listOf().optionalFieldOf("values", List.of()).forGetter(PlayerBankData::values),
            LOAN_REQUEST.listOf().optionalFieldOf("pending", List.of()).forGetter(PlayerBankData::pending)
    ).apply(i, PlayerBankData::new));

    private static final Codec<NpcBank> BANK = RecordCodecBuilder.<BankData>create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(BankData::id),
            Codec.LONG.listOf().fieldOf("values").forGetter(BankData::values),
            PLAYER_BANK.optionalFieldOf("player").forGetter(BankData::player)
    ).apply(i, BankData::new)).xmap(d -> {
        List<Long> v = d.values();
        NpcBank b = new NpcBank(d.id(), 0, 0, 0, 0, 0);
        b.restore((int) at(v, 0), (int) at(v, 1), (int) at(v, 2), (int) at(v, 3), at(v, 4), at(v, 5), at(v, 6));
        b.restoreState(v.size() <= 7 || at(v, 7) != 0, at(v, 8), (int) at(v, 9));
        d.player().ifPresent(p -> {
            List<Long> pv = p.values();
            b.restorePlayer(p.companyId(), p.owner(), p.name(), BankProducts.fromList(p.products()), (int) at(pv, 0),
                    (int) at(pv, 1), (int) at(pv, 2), at(pv, 3), at(pv, 4), p.pending());
        });
        return b;
    }, b -> new BankData(b.id(), List.of((long) b.depositRateBps(), (long) b.loanRateBps(), (long) b.network(),
            (long) b.reputation(), b.targetCapital(), b.interestPaidWeek(), b.interestEarnedWeek(),
            b.active() ? 1L : 0L, b.failedDay(), (long) b.panicDays()),
            b.isPlayer() ? java.util.Optional.of(new PlayerBankData(b.companyId(), b.owner(), b.displayName(),
                    b.products().toList(), List.of((long) b.branches(), (long) b.atms(), (long) b.supervisionStrikes(),
                    b.feesWeek(), b.lastWeekProfit()), List.copyOf(b.pending()))) : java.util.Optional.empty()));

    private record FirmHead(String id, Sector sector, FirmStyle style, String bank, String nameKey, String nameArg,
                            boolean founding, long founded) {
    }

    private static final Codec<FirmHead> FIRM_HEAD = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(FirmHead::id),
            enumCodec(Sector.class).fieldOf("sector").forGetter(FirmHead::sector),
            enumCodec(FirmStyle.class).fieldOf("style").forGetter(FirmHead::style),
            Codec.STRING.fieldOf("bank").forGetter(FirmHead::bank),
            Codec.STRING.fieldOf("name_key").forGetter(FirmHead::nameKey),
            Codec.STRING.optionalFieldOf("name_arg", "").forGetter(FirmHead::nameArg),
            Codec.BOOL.optionalFieldOf("founding", false).forGetter(FirmHead::founding),
            Codec.LONG.optionalFieldOf("founded", 0L).forGetter(FirmHead::founded)
    ).apply(i, FirmHead::new));

    private record FirmData(FirmHead head, boolean active, List<Long> values, Map<String, Integer> owners, String companyId) {
    }

    private static final Codec<NpcFirm> FIRM = RecordCodecBuilder.<FirmData>create(i -> i.group(
            FIRM_HEAD.fieldOf("head").forGetter(FirmData::head),
            Codec.BOOL.optionalFieldOf("active", true).forGetter(FirmData::active),
            Codec.LONG.listOf().fieldOf("values").forGetter(FirmData::values),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("owners", Map.of()).forGetter(FirmData::owners),
            Codec.STRING.optionalFieldOf("company_id", "").forGetter(FirmData::companyId)
    ).apply(i, FirmData::new)).xmap(d -> {
        FirmHead h = d.head();
        List<Long> v = d.values();
        NpcFirm f = new NpcFirm(h.id(), h.sector(), h.style(), h.bank(), h.nameKey(), h.nameArg(), h.founding(), h.founded(),
                (int) at(v, 0), Math.max(1, at(v, 1)));
        f.restore(d.active(), (int) at(v, 2), at(v, 3), (int) at(v, 4), at(v, 5), at(v, 6), at(v, 7), at(v, 8), at(v, 9),
                at(v, 10), at(v, 11), at(v, 12));
        f.restoreDistress((int) at(v, 13));
        for (int c = 0; c < 4; c++) f.wagesOwed()[c] = at(v, 14 + c);
        f.owners().putAll(d.owners());
        f.setCompanyId(d.companyId());
        return f;
    }, f -> new FirmData(new FirmHead(f.id(), f.sector(), f.style(), f.bankId(), f.nameKey(), f.nameArg(), f.founding(),
            f.foundedDay()), f.active(), List.of((long) f.workers(), f.priceCenti(), (long) f.scarcityBps(), f.loan(),
            (long) f.lossWeeks(), f.demandToday(), f.soldToday(), f.capacityToday(), f.revenueWeek(), f.costsWeek(),
            f.lastWeekRevenue(), f.lastWeekProfit(), f.lastDividend(), (long) f.distress(), f.wagesOwed()[0], f.wagesOwed()[1], f.wagesOwed()[2], f.wagesOwed()[3]), new LinkedHashMap<>(f.owners()), f.companyId()));

    private static final Codec<NpcEconomy.DaySummary> DAY = Codec.LONG.listOf().xmap(
            v -> new NpcEconomy.DaySummary(at(v, 0), (int) at(v, 1), at(v, 2), at(v, 3), at(v, 4), at(v, 5), (int) at(v, 6), (int) at(v, 7)),
            s -> List.of(s.day(), (long) s.employmentBps(), s.householdMoney(), s.foodPrice(), s.craftsPrice(),
                    s.housingPrice(), (long) s.fulfilledBps(), (long) s.activeFirms()));

    private record CityData(String city, boolean seeded, long lastDay, long nextFirm, List<HouseholdGroup> groups,
                            List<NpcFirm> firms, List<NpcBank> banks, List<NpcEconomy.DaySummary> history,
                            List<Long> demand, List<Long> sold, List<Double> labor) {
    }

    private static final Codec<CityData> CITY_FIELDS_A = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("city").forGetter(CityData::city),
            Codec.BOOL.optionalFieldOf("seeded", false).forGetter(CityData::seeded),
            Codec.LONG.optionalFieldOf("last_day", 0L).forGetter(CityData::lastDay),
            Codec.LONG.optionalFieldOf("next_firm", 1L).forGetter(CityData::nextFirm),
            GROUP.listOf().fieldOf("groups").forGetter(CityData::groups),
            FIRM.listOf().optionalFieldOf("firms", List.of()).forGetter(CityData::firms),
            BANK.listOf().optionalFieldOf("banks", List.of()).forGetter(CityData::banks),
            DAY.listOf().optionalFieldOf("history", List.of()).forGetter(CityData::history),
            Codec.LONG.listOf().optionalFieldOf("demand_week", List.of()).forGetter(CityData::demand),
            Codec.LONG.listOf().optionalFieldOf("sold_week", List.of()).forGetter(CityData::sold),
            Codec.DOUBLE.listOf().optionalFieldOf("labor", List.of()).forGetter(CityData::labor)
    ).apply(i, CityData::new));

    public static final Codec<NpcEconomy> CITY = CITY_FIELDS_A.xmap(d -> {
        NpcEconomy e = new NpcEconomy(d.city());
        e.restore(d.seeded(), d.lastDay(), d.nextFirm(), new ArrayList<>(d.groups()), new ArrayList<>(d.firms()),
                new ArrayList<>(d.banks()), d.history(), toArray(d.demand()), toArray(d.sold()));
        List<Double> l = d.labor();
        if (l.size() >= 5) e.restoreLabor(l.get(0), (int) (double) l.get(1), (int) (double) l.get(2), l.get(3), (int) (double) l.get(4));
        return e;
    }, e -> new CityData(e.city(), e.seeded(), e.lastProcessedDay(), e.nextFirmNo(), e.groups(), e.firms(), e.banks(),
            e.history(), toList(e.demandWeek()), toList(e.soldWeek()),
            List.of(e.baseWage(), (double) e.school(), (double) e.university(), e.lastPriceLevel(), (double) e.students())));

    private record StateData(int schema, NpcEconomy city) {
    }

    public static final Codec<NpcState> STATE = RecordCodecBuilder.<StateData>create(i -> i.group(
            Codec.INT.optionalFieldOf("schema", NpcEconomy.SCHEMA_VERSION).forGetter(StateData::schema),
            CITY.fieldOf("city").forGetter(StateData::city)
    ).apply(i, StateData::new)).xmap(d -> new NpcState(d.city()), s -> new StateData(NpcEconomy.SCHEMA_VERSION, s.city()));

    private static long at(List<Long> values, int i) { return i < values.size() ? values.get(i) : 0L; }

    private static long[] toArray(List<Long> values) {
        long[] out = new long[values.size()];
        for (int i = 0; i < out.length; i++) out[i] = values.get(i);
        return out;
    }

    private static List<Long> toList(long[] values) {
        List<Long> out = new ArrayList<>();
        for (long v : values) out.add(v);
        return out;
    }
}
