package sk.realms.economy.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyRegistry;
import sk.realms.economy.core.company.CompanyReport;
import sk.realms.economy.core.company.CompanyStatus;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.LicenseKind;
import sk.realms.economy.core.company.OwnerKind;

/** Codecy registra firiem (časť {@code companies} v uloženom ekonomickom stave). */
public final class CompanyCodecs {
    private CompanyCodecs() {
    }

    private static <E extends Enum<E>> Codec<E> enumCodec(Class<E> type) {
        return Codec.STRING.xmap(name -> Enum.valueOf(type, name), Enum::name);
    }

    public static final Codec<Company> COMPANY = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("id").forGetter(Company::id),
            Codec.STRING.fieldOf("name").forGetter(Company::name),
            enumCodec(CompanyType.class).fieldOf("type").forGetter(Company::type),
            enumCodec(LegalForm.class).fieldOf("form").forGetter(Company::form),
            enumCodec(OwnerKind.class).fieldOf("owner_kind").forGetter(Company::ownerKind),
            Codec.STRING.optionalFieldOf("owner", "").forGetter(Company::owner),
            Codec.STRING.optionalFieldOf("city", "city").forGetter(Company::cityId),
            Codec.STRING.optionalFieldOf("bank", "city").forGetter(Company::bankId),
            Codec.LONG.optionalFieldOf("capital", 0L).forGetter(Company::capital),
            enumCodec(LicenseKind.class).optionalFieldOf("license", LicenseKind.NONE).forGetter(Company::license),
            Codec.LONG.optionalFieldOf("founded", 0L).forGetter(Company::foundedDay),
            enumCodec(CompanyStatus.class).optionalFieldOf("status", CompanyStatus.ACTIVE).forGetter(Company::status)
    ).apply(i, Company::new));

    public static final Codec<Employment> EMPLOYMENT = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("employee").forGetter(Employment::employeeId),
            Codec.STRING.fieldOf("payee").forGetter(Employment::payeeAccountId),
            Codec.BOOL.optionalFieldOf("npc", false).forGetter(Employment::npc),
            Codec.INT.optionalFieldOf("headcount", 1).forGetter(Employment::headcount),
            Codec.LONG.fieldOf("wage").forGetter(Employment::dailyWage),
            Codec.LONG.optionalFieldOf("hired", 0L).forGetter(Employment::hiredDay),
            Codec.INT.optionalFieldOf("level", -1).forGetter(Employment::level)
    ).apply(i, Employment::new));

    private static final Codec<CompanyRegistry.DayTotals> DAY = Codec.LONG.listOf().xmap(
            l -> new CompanyRegistry.DayTotals(get(l, 0), get(l, 1), get(l, 2), get(l, 3), get(l, 4)),
            t -> List.of(t.revenue, t.wages, t.costs, t.ownerNet, t.unpaid));

    private static long get(List<Long> l, int index) {
        return index < l.size() ? l.get(index) : 0;
    }

    private record ReportNumbers(long from, long to, long revenue, long wages, long costs, long owner, long balance,
                                 int headcount, long unpaid) {
    }

    private static final Codec<ReportNumbers> REPORT_NUMBERS = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("from").forGetter(ReportNumbers::from),
            Codec.LONG.fieldOf("to").forGetter(ReportNumbers::to),
            Codec.LONG.optionalFieldOf("revenue", 0L).forGetter(ReportNumbers::revenue),
            Codec.LONG.optionalFieldOf("wages", 0L).forGetter(ReportNumbers::wages),
            Codec.LONG.optionalFieldOf("costs", 0L).forGetter(ReportNumbers::costs),
            Codec.LONG.optionalFieldOf("owner", 0L).forGetter(ReportNumbers::owner),
            Codec.LONG.optionalFieldOf("balance", 0L).forGetter(ReportNumbers::balance),
            Codec.INT.optionalFieldOf("headcount", 0).forGetter(ReportNumbers::headcount),
            Codec.LONG.optionalFieldOf("unpaid", 0L).forGetter(ReportNumbers::unpaid)
    ).apply(i, ReportNumbers::new));

    private record ReportData(String company, ReportNumbers n, List<Long> daily, CompanyReport.Verdict verdict) {
    }

    public static final Codec<CompanyReport> REPORT = RecordCodecBuilder.<ReportData>create(i -> i.group(
            Codec.STRING.fieldOf("company").forGetter(ReportData::company),
            REPORT_NUMBERS.fieldOf("numbers").forGetter(ReportData::n),
            Codec.LONG.listOf().optionalFieldOf("daily", List.of()).forGetter(ReportData::daily),
            enumCodec(CompanyReport.Verdict.class).optionalFieldOf("verdict", CompanyReport.Verdict.NO_ACTIVITY).forGetter(ReportData::verdict)
    ).apply(i, ReportData::new)).xmap(
            d -> new CompanyReport(d.company(), d.n().from(), d.n().to(), d.n().revenue(), d.n().wages(), d.n().costs(),
                    d.n().owner(), d.n().balance(), d.daily(), d.n().headcount(), d.n().unpaid(), d.verdict()),
            r -> new ReportData(r.companyId(), new ReportNumbers(r.fromDay(), r.toDay(), r.revenue(), r.wages(), r.costs(),
                    r.ownerNet(), r.balanceEnd(), r.headcount(), r.unpaidWages()), r.dailyProfit(), r.verdict()));

    private record BookData(long periodStart, long closedDay, List<Employment> employees, Map<String, Integer> streak,
                            Map<String, CompanyRegistry.DayTotals> days, Optional<CompanyReport> last, List<Long> terminals,
                            List<Long> profits) {
    }

    private static final Codec<CompanyRegistry.Book> BOOK = RecordCodecBuilder.<BookData>create(i -> i.group(
            Codec.LONG.optionalFieldOf("period_start", 0L).forGetter(BookData::periodStart),
            Codec.LONG.optionalFieldOf("closed_day", -1L).forGetter(BookData::closedDay),
            EMPLOYMENT.listOf().optionalFieldOf("employees", List.of()).forGetter(BookData::employees),
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("unpaid_streak", Map.of()).forGetter(BookData::streak),
            Codec.unboundedMap(Codec.STRING, DAY).optionalFieldOf("days", Map.of()).forGetter(BookData::days),
            REPORT.optionalFieldOf("last_report").forGetter(BookData::last),
            Codec.LONG.listOf().optionalFieldOf("terminals", List.of()).forGetter(BookData::terminals),
            Codec.LONG.listOf().optionalFieldOf("profits", List.of()).forGetter(BookData::profits)
    ).apply(i, BookData::new)).xmap(d -> {
        CompanyRegistry.Book book = new CompanyRegistry.Book();
        book.periodStart = d.periodStart();
        book.closedDay = d.closedDay();
        book.employees.addAll(d.employees());
        book.unpaidStreak.putAll(d.streak());
        for (Map.Entry<String, CompanyRegistry.DayTotals> e : d.days().entrySet()) book.days.put(Long.parseLong(e.getKey()), e.getValue());
        book.lastReport = d.last().orElse(null);
        book.terminals.addAll(d.terminals());
        book.profits.addAll(d.profits());
        return book;
    }, b -> {
        Map<String, CompanyRegistry.DayTotals> days = new LinkedHashMap<>();
        for (Map.Entry<Long, CompanyRegistry.DayTotals> e : b.days.entrySet()) days.put(Long.toString(e.getKey()), e.getValue());
        return new BookData(b.periodStart, b.closedDay, new ArrayList<>(b.employees), new LinkedHashMap<>(b.unpaidStreak),
                days, Optional.ofNullable(b.lastReport), new ArrayList<>(b.terminals), new ArrayList<>(b.profits));
    });

    private record RegistryData(List<Company> companies, Map<String, CompanyRegistry.Book> books, Map<String, String> requests) {
    }

    public static final Codec<CompanyRegistry> REGISTRY = RecordCodecBuilder.<RegistryData>create(i -> i.group(
            COMPANY.listOf().optionalFieldOf("companies", List.of()).forGetter(RegistryData::companies),
            Codec.unboundedMap(Codec.STRING, BOOK).optionalFieldOf("books", Map.of()).forGetter(RegistryData::books),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("requests", Map.of()).forGetter(RegistryData::requests)
    ).apply(i, RegistryData::new)).xmap(d -> {
        CompanyRegistry registry = new CompanyRegistry();
        registry.restore(d.companies(), d.books(), d.requests());
        return registry;
    }, r -> new RegistryData(new ArrayList<>(r.all()), new LinkedHashMap<>(r.books()), new LinkedHashMap<>(r.foundingRequests())));
}
