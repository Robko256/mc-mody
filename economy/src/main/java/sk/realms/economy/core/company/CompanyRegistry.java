package sk.realms.economy.core.company;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import sk.realms.economy.api.CompanyApi;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.EventJournal;
import sk.realms.economy.core.EventVisibility;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.Transaction;
import sk.realms.economy.core.TxResult;
import sk.realms.economy.core.TxType;

/**
 * Register firiem mesta (všetky mestá v jednom registri, Fáza 1 má jedno). Firmy hráčov aj NPC firmy.
 *
 * <p>Výsledok hospodárenia sa skladá sám: register počúva účtovnú knihu a každý pohyb na účte firmy pripíše do
 * denného súčtu podľa {@link CompanyFlow}. Mzdy platí raz za herný deň, obdobie uzatvára raz za
 * {@link CompanyRules#periodDays()} dní. Nič sa nedobieha, keď hra nebeží.</p>
 *
 * Trieda nie je vláknovo bezpečná; volá sa len zo serverového vlákna.
 */
public final class CompanyRegistry implements CompanyApi {
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} .&'-]{3,32}");
    private static final int REQUEST_MEMORY = 1_024;
    public static final int PROFIT_HISTORY = 4;

    /** Firmy na burze: výber zisku nahrádza dividenda a zatvoriť sa dá až po stiahnutí z burzy. */
    private java.util.function.Predicate<String> listed = id -> false;

    public void setListed(java.util.function.Predicate<String> f) { listed = f == null ? id -> false : f; }

    public boolean listed(String companyId) { return listed.test(companyId); }

    private long listedMaxWage = Long.MAX_VALUE;

    /** Najvyššia denná mzda hráča vo firme na burze; vyšším platom by majiteľ obišiel dividendu a ostatných akcionárov. */
    private long[] marketWage = {240, 384, 600, 960};
    private int[] freeWorkers = {1_000, 1_000, 1_000, 1_000};
    /** Pod touto časťou bežnej mzdy začnú NPC ľudia odchádzať (percentá). */
    public static final int LEAVE_BELOW_PCT = 85;
    /** Za takúto mzdu oproti bežnej prídu ľudia aj od iných firiem, keď v meste nie sú voľní (percentá). */
    public static final int POACH_PCT = 110;

    @Override
    public void setLabor(long[] wages, int[] free) {
        marketWage = wages.clone();
        freeWorkers = free.clone();
    }

    /** Bežná denná mzda v meste za prácu stupňa. */
    public long marketWage(int level) { return marketWage[Math.max(0, Math.min(marketWage.length - 1, level))]; }

    public int freeWorkers(int level) { return freeWorkers[Math.max(0, Math.min(freeWorkers.length - 1, level))]; }

    /** Stupeň práce záznamu; pri neurčenom podľa mzdy (najvyšší stupeň, na ktorý mzda stačí). */
    public int levelOf(Employment e) {
        if (e.level() >= 0) return Math.min(marketWage.length - 1, e.level());
        int level = 0;
        for (int i = 1; i < marketWage.length; i++) if (e.dailyWage() >= marketWage[i]) level = i;
        return level;
    }

    @Override
    public int[] npcJobs() {
        int[] out = new int[marketWage.length];
        for (Book b : books.values()) for (Employment e : b.employees) if (e.npc()) out[levelOf(e)] += e.headcount();
        return out;
    }

    public void setListedMaxWage(long wage) { listedMaxWage = wage <= 0 ? Long.MAX_VALUE : wage; }

    /** Pri vstupe na burzu klesnú vyššie mzdy hráčov na strop; doterajšie dni sa vyplatia podľa starej mzdy. */
    public void capWages(String companyId, long max, long day) {
        for (Employment e : employees(companyId)) {
            if (!e.npc() && e.dailyWage() > max) {
                employ(companyId, new Employment(e.employeeId(), e.payeeAccountId(), false, e.headcount(), max, day), day);
            }
        }
    }

    /** Firmy s nesplateným úverom sa nedajú zatvoriť (inak by dlh zmizol). */
    private java.util.function.Predicate<String> indebted = id -> false;

    public void setIndebted(java.util.function.Predicate<String> f) { indebted = f == null ? id -> false : f; }

    public List<Long> profits(String companyId) {
        Book b = books.get(companyId);
        return b == null ? List.of() : List.copyOf(b.profits);
    }

    /** Poplatky za zmenu právnej formy (schválené 22.12.2026). */
    public static final long FORM_FEE = 150;
    public static final long FORM_FEE_JOINT_STOCK = 1_000;

    public static long formFee(LegalForm next) { return sk.realms.economy.core.PriceLevel.of(next == LegalForm.JOINT_STOCK ? FORM_FEE_JOINT_STOCK : FORM_FEE); }

    /** Smie sa firma typu {@code type} zmeniť z {@code from} na {@code next}? (Nahor, medzi s.r.o., alebo a.s. → s.r.o.) */
    public static boolean canChange(CompanyType type, LegalForm from, LegalForm next) {
        return next != null && next != from && type.allows(next) && next != LegalForm.SOLE_TRADER;
    }

    /** Koľko vlastník zaplatí pri zmene formy: poplatok a doplatok imania na minimum novej formy. */
    public long formChangeCost(Company c, LegalForm next) {
        return formFee(next) + Math.max(0, rules.minCapital(c.type(), next) - c.capital());
    }

    /**
     * Zmena právnej formy: hore (živnosť → s.r.o. → a.s.) vždy, keď ju typ dovoľuje; dole len a.s. → s.r.o.
     * mimo burzy. Späť na živnosť sa nedá. Prenáša sa všetko (účet, meno, zamestnanci, výsledky).
     */
    public CompanyResult changeForm(String companyId, LegalForm next, String fundingAccountId, long day, long time) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        if (!c.active()) return CompanyResult.refused(CompanyRefusal.NOT_ACTIVE);
        if (!canChange(c.type(), c.form(), next)) {
            return CompanyResult.refused(CompanyRefusal.FORM_NOT_ALLOWED);
        }
        if (listed(companyId)) return CompanyResult.refused(CompanyRefusal.LISTED);
        long fee = formFee(next);
        long topUp = Math.max(0, rules.minCapital(c.type(), next) - c.capital());
        if (ledger.balance(fundingAccountId) < fee + topUp) return CompanyResult.refused(CompanyRefusal.INSUFFICIENT_FUNDS);
        TxResult tx = ledger.transfer(TxType.REGISTRY_FEE, fundingAccountId, cityAccountId(c.cityId()), fee, "form:" + companyId, "", day, time);
        if (topUp > 0) {
            tx = ledger.transfer(TxType.COMPANY_CAPITAL, fundingAccountId, c.accountId(), topUp, "capital:" + companyId, "", day, time);
        }
        Company changed = c.withForm(next, c.capital() + topUp);
        companies.put(companyId, changed);
        events.record(day, "company_form_changed", EventVisibility.PUBLIC, c.accountId(), fee,
                Map.of("company", companyId, "name", c.name(), "form", next.name()));
        return CompanyResult.ok(changed, tx);
    }

    private java.util.function.Predicate<String> stocked = id -> false;

    /** Firma s tovarom v predajni sa nedá zatvoriť, kým si ho majiteľ nevezme. */
    public void setStocked(java.util.function.Predicate<String> f) { stocked = f == null ? id -> false : f; }

    /** Zmena majiteľa (predaj celej firmy na zmluvnom stole). Účet, meno, zamestnanci, dlhy aj výsledky ostávajú firme. */
    public Company transfer(String companyId, OwnerKind kind, String owner) {
        Company c = companies.get(companyId).withOwner(kind, owner);
        companies.put(companyId, c);
        repool(0, 0);
        return c;
    }

    /** Zvýšenie základného imania: vlastník vloží peniaze a imanie v registri sa zvýši. */
    public CompanyResult raiseCapital(String companyId, String fromAccountId, long amount, String requestId, long day, long time) {
        CompanyResult r = deposit(companyId, fromAccountId, amount, requestId, day, time);
        if (!r.ok() || r.tx() == null || r.tx().status() == TxResult.Status.DUPLICATE) return r;
        Company c = companies.get(companyId);
        Company changed = c.withForm(c.form(), c.capital() + amount);
        companies.put(companyId, changed);
        events.record(day, "company_capital_raised", EventVisibility.PUBLIC, c.accountId(), amount,
                Map.of("company", companyId, "name", c.name()));
        return CompanyResult.ok(changed, r.tx());
    }

    /** Súčty jedného dňa na účte firmy. */
    public static final class DayTotals {
        public long revenue;
        public long wages;
        public long costs;
        public long ownerNet;
        public long unpaid;

        public DayTotals() {}

        public DayTotals(long revenue, long wages, long costs, long ownerNet, long unpaid) {
            this.revenue = revenue;
            this.wages = wages;
            this.costs = costs;
            this.ownerNet = ownerNet;
            this.unpaid = unpaid;
        }

        long profit() { return revenue - wages - costs; }
    }

    /** Uložiteľný stav jednej firmy okrem samotného záznamu. */
    public static final class Book {
        public long periodStart;
        public long closedDay = -1;
        public final List<Employment> employees = new ArrayList<>();
        public final Map<String, Integer> unpaidStreak = new LinkedHashMap<>();
        public final Map<Long, DayTotals> days = new LinkedHashMap<>();
        /** Platobné terminály banky, ktorých platby idú na účet firmy. */
        public final List<Long> terminals = new ArrayList<>();
        public CompanyReport lastReport;
        /** Zisky posledných uzavretých výsledkov (najnovší posledný, najviac {@link #PROFIT_HISTORY}). */
        public final List<Long> profits = new ArrayList<>();
    }

    private final Map<String, Company> companies = new LinkedHashMap<>();
    private final Map<String, Book> books = new HashMap<>();
    private final LinkedHashMap<String, String> foundingRequests = new LinkedHashMap<>();
    private CompanyRules rules = CompanyRules.DEFAULTS;
    private Ledger ledger;
    private EventJournal events;

    /** Napojí register na knihu a denník (pri vytvorení stavu aj po načítaní). */
    public void attach(Ledger ledger, EventJournal events) {
        this.ledger = ledger;
        this.events = events;
        ledger.addListener(this::onTransaction);
        for (Company c : companies.values()) ensureAccounts(c, c.foundedDay());
    }

    // ------------------------------------------------------------------ spoločná peňaženka (docs/economy/60)

    private boolean pooling;

    /** Zapne spoločnú peňaženku: podniky hráča platia aj zarábajú priamo na jeho účet. V hre stále zapnuté. */
    public void setPooling(boolean on) {
        if (pooling == on) return;
        pooling = on;
        repool(0, 0);
    }

    /** Podniky, ktorých peniaze patria aj niekomu inému (klienti, akcionári), majú vlastnú pokladnicu. */
    private boolean shares(Company c) {
        return pooling && c.active() && c.ownerKind() == OwnerKind.PLAYER && !listed(c.id())
                && c.type() != CompanyType.BANK && c.type() != CompanyType.INSURANCE && c.type() != CompanyType.INVESTMENT_COMPANY;
    }

    public boolean pooled(String companyId) { return ledger != null && ledger.pooled(Company.accountId(companyId)); }

    /** Peniaze, ktoré patria len podniku (v spoločnej peňaženke žiadne). */
    public long ownCash(Company c) { return pooled(c.id()) ? 0 : ledger.balance(c.accountId()); }

    /** Zosúladí peňaženky so stavom firiem (vznik, predaj, burza, zatvorenie). Volá sa často, mení len rozdiely. */
    public void repool(long day, long time) {
        if (ledger == null) return;
        for (Company c : companies.values()) {
            String account = c.accountId(), owner = "player:" + c.owner();
            boolean want = shares(c), is = ledger.pooled(account);
            if (is && (!want || !ledger.purse(account).equals(owner))) {
                ledger.unpool(account);
                is = false;
            }
            if (!want || is) continue;
            ledger.openAccount(owner, AccountKind.PLAYER, c.owner(), "", day);
            long cash = ledger.balance(account);
            if (cash > 0) ledger.transfer(TxType.COMPANY_WITHDRAWAL, account, owner, cash, "pool:" + c.id(), "", day, time);
            ledger.pool(account, owner);
        }
    }

    /** Pred vstupom na burzu: podnik dostane od majiteľa vlastné peniaze. {@code false}, ak ich majiteľ nemá. */
    public boolean separate(String companyId, long money, long day, long time) {
        String account = Company.accountId(companyId);
        if (!ledger.pooled(account)) return true;
        String owner = ledger.purse(account);
        if (ledger.balance(owner) < money) return false;
        ledger.unpool(account);
        if (money > 0) ledger.transfer(TxType.COMPANY_CAPITAL, owner, account, money, "separate:" + companyId, "", day, time);
        return true;
    }

    public void setRules(CompanyRules rules) { this.rules = rules == null ? CompanyRules.DEFAULTS : rules; }
    public CompanyRules rules() { return rules; }

    /** Najmenší zostatok, pod ktorý vlastník nesmie vybrať (banka hráča: minimum licencie a povinné rezervy). */
    private java.util.function.ToLongFunction<Company> withdrawFloor = c -> 0;

    public void setWithdrawFloor(java.util.function.ToLongFunction<Company> f) { withdrawFloor = f == null ? c -> 0 : f; }

    public long withdrawFloor(Company c) { return Math.max(0, withdrawFloor.applyAsLong(c)); }

    public static String cityAccountId(String cityId) { return "city:" + cityId; }

    // ------------------------------------------------------------------ čítanie

    @Override
    public Optional<Company> company(String companyId) { return Optional.ofNullable(companies.get(companyId)); }

    public Collection<Company> all() { return java.util.Collections.unmodifiableCollection(companies.values()); }

    @Override
    public Collection<Company> register(String cityId) {
        List<Company> out = new ArrayList<>();
        for (Company c : companies.values()) if (c.cityId().equals(cityId)) out.add(c);
        return out;
    }

    @Override
    public List<Company> ownedBy(OwnerKind ownerKind, String owner) {
        List<Company> out = new ArrayList<>();
        for (Company c : companies.values()) if (c.ownedBy(ownerKind, owner)) out.add(c);
        return out;
    }

    public static String normalize(String name) {
        return name == null ? "" : name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static boolean validName(String name) {
        return name != null && NAME.matcher(name.trim().replaceAll("\\s+", " ")).matches();
    }

    @Override
    public boolean nameAvailable(String cityId, String name) {
        return nameAvailable(cityId, name, Long.MAX_VALUE);
    }

    private boolean nameAvailable(String cityId, String name, long day) {
        String key = normalize(name);
        for (Company c : companies.values()) {
            if (!c.cityId().equals(cityId) || !normalize(c.name()).equals(key)) continue;
            if (c.active()) return false;
            Book book = books.get(c.id());
            long closed = book == null ? -1 : book.closedDay;
            if (day == Long.MAX_VALUE || closed < 0 || day - closed < rules.nameReserveDays()) return false;
        }
        return true;
    }

    @Override
    public boolean hasLicense(String companyId, LicenseKind license) {
        Company c = companies.get(companyId);
        return c != null && c.active() && c.license().ordinal() >= license.ordinal();
    }

    @Override
    public List<Employment> employees(String companyId) {
        Book book = books.get(companyId);
        return book == null ? List.of() : List.copyOf(book.employees);
    }

    @Override
    public Optional<CompanyReport> lastReport(String companyId) {
        Book book = books.get(companyId);
        return book == null ? Optional.empty() : Optional.ofNullable(book.lastReport);
    }

    @Override
    public CompanyReport currentPeriod(String companyId, long day) {
        Book book = books.get(companyId);
        if (book == null) return null;
        CompanyReport r = buildReport(companyId, book, book.periodStart, Math.max(book.periodStart, day));
        // Mzdy sa vyplácajú až na konci obdobia; rozpracované obdobie ukáže, koľko už firma dlhuje.
        long accrued = 0;
        for (Employment e : book.employees) accrued += earned(e, book, day + 1);
        if (accrued == 0) return r;
        return new CompanyReport(r.companyId(), r.fromDay(), r.toDay(), r.revenue(), r.wages() + accrued, r.costs(), r.ownerNet(),
                r.balanceEnd(), r.dailyProfit(), r.headcount(), r.unpaidWages(), r.verdict());
    }

    /** Mzda, ktorú zamestnanec zarobil v tomto období za dni pred dňom {@code untilDay}. */
    private static long earned(Employment e, Book book, long untilDay) {
        long days = untilDay - Math.max(e.hiredDay(), book.periodStart);
        return days <= 0 ? 0 : e.dailyCost() * days;
    }

    public Book book(String companyId) { return books.get(companyId); }

    /** Zaregistruje terminál banky ako terminál firmy (platby pôjdu na účet firmy). */
    public void addTerminal(String companyId, long terminalId) {
        Book book = books.get(companyId);
        if (book != null && !book.terminals.contains(terminalId)) book.terminals.add(terminalId);
    }

    /** Firma, ktorej patrí terminál, alebo prázdne, ak je to terminál hráča (alebo je firma zatvorená). */
    public Optional<Company> terminalCompany(long terminalId) {
        for (Map.Entry<String, Book> e : books.entrySet()) {
            if (e.getValue().terminals.contains(terminalId)) {
                Company c = companies.get(e.getKey());
                return c != null && c.active() ? Optional.of(c) : Optional.empty();
            }
        }
        return Optional.empty();
    }

    // ------------------------------------------------------------------ zmeny

    @Override
    public CompanyResult found(FoundingRequest r, long day, long time) {
        if (r.requestId() != null && !r.requestId().isEmpty()) {
            String existing = foundingRequests.get(r.requestId());
            if (existing != null) return CompanyResult.ok(companies.get(existing), null);
        }
        String city = r.cityId() == null || r.cityId().isEmpty() ? "city" : r.cityId();
        if (!validName(r.name())) return CompanyResult.refused(CompanyRefusal.NAME_INVALID);
        String name = r.name().trim().replaceAll("\\s+", " ");
        if (!nameAvailable(city, name, day)) return CompanyResult.refused(CompanyRefusal.NAME_TAKEN);
        if (r.type() == null || r.form() == null) return CompanyResult.refused(CompanyRefusal.FORM_NOT_ALLOWED);
        if (r.type().phase() > 1 || (r.type() == CompanyType.BANK && !rules.banksEnabled())) {
            return CompanyResult.refused(CompanyRefusal.TYPE_NOT_AVAILABLE);
        }
        if (!r.type().allows(r.form())) return CompanyResult.refused(CompanyRefusal.FORM_NOT_ALLOWED);
        if (r.capital() < 0 || r.capital() < rules.minCapital(r.type(), r.form())) {
            return CompanyResult.refused(CompanyRefusal.CAPITAL_TOO_LOW);
        }
        long fees = rules.foundingFees(r.type());
        long total;
        try {
            total = Math.addExact(r.capital(), fees);
        } catch (ArithmeticException e) {
            return CompanyResult.refused(CompanyRefusal.AMOUNT_INVALID);
        }
        if (!ledger.hasAccount(r.fundingAccountId()) || ledger.balance(r.fundingAccountId()) < total) {
            return CompanyResult.refused(CompanyRefusal.INSUFFICIENT_FUNDS);
        }

        return create(name, r.type(), r.form(), r.ownerKind(), r.owner(), r.fundingAccountId(), r.capital(), fees, city, r.bankId(), r.requestId(), day, time);
    }

    /** Zapíše firmu a prevedie peniaze; volajúci už overil meno aj krytie. */
    private CompanyResult create(String name, CompanyType type, LegalForm form, OwnerKind kind, String owner, String funding, long capital, long fees,
                                 String city, String bankId, String requestId, long day, long time) {
        String id = UUID.randomUUID().toString();
        Company company = new Company(id, name, type, form, kind, owner, city, bankId, capital, type.requiredLicense(), day, CompanyStatus.ACTIVE);
        Book book = new Book();
        book.periodStart = day;
        companies.put(id, company);
        books.put(id, book);
        ensureAccounts(company, day);
        repool(day, time);

        // Pokrytie je overené vopred a kniha beží v jednom vlákne, takže obe transakcie prejdú.
        TxResult tx = null;
        String req = requestId == null ? "" : requestId;
        if (fees > 0) {
            tx = ledger.transfer(TxType.REGISTRY_FEE, funding, cityAccountId(city), fees,
                    "register:" + id, req.isEmpty() ? "" : req + ":fee", day, time);
        }
        if (capital > 0) {
            tx = ledger.transfer(TxType.COMPANY_CAPITAL, funding, company.accountId(), capital,
                    "found:" + id, req, day, time);
        }
        if (!req.isEmpty()) rememberRequest(req, id);
        events.record(day, "company_founded", EventVisibility.PUBLIC, company.accountId(), capital, Map.of(
                "company", id, "name", name, "type", type.name(), "form", form.name(),
                "license", company.license().name(), "owner_kind", kind.name(), "city", city));
        return CompanyResult.ok(company, tx);
    }

    /**
     * Otvorí podnik na jeden klik: bez formy, licencie a imania, len jedna cena (docs/economy/60). Obsadené meno dostane číslo.
     * Pod povrchom je podnik akciovka, aby mohol hneď na burzu aj vydávať dlhopisy.
     */
    public CompanyResult open(String wish, CompanyType type, String owner, String account, String city, String requestId, long day, long time) {
        String known = requestId == null || requestId.isEmpty() ? null : foundingRequests.get(requestId);
        if (known != null) return CompanyResult.ok(companies.get(known), null);
        if (!CompanyRules.OPENABLE.contains(type)) return CompanyResult.refused(CompanyRefusal.TYPE_NOT_AVAILABLE);
        String base = wish == null ? "" : wish.trim().replaceAll("\\s+", " ");
        if (!validName(base)) return CompanyResult.refused(CompanyRefusal.NAME_INVALID);
        String name = base;
        for (int n = 2; !nameAvailable(city, name, day); n++) name = base.substring(0, Math.min(base.length(), 28)).trim() + " " + n;
        long price = rules.openingPrice(type), capital = rules.openingCapital(type);
        if (ledger.balance(account) < price + capital) return CompanyResult.refused(CompanyRefusal.INSUFFICIENT_FUNDS);
        return create(name, type, LegalForm.JOINT_STOCK, OwnerKind.PLAYER, owner, account, capital, price, city, "city", requestId, day, time);
    }

    @Override
    public CompanyResult registerNpc(String rawName, CompanyType type, LegalForm form, String owner, String cityId, long day) {
        String city = cityId == null || cityId.isEmpty() ? "city" : cityId;
        if (!validName(rawName)) return CompanyResult.refused(CompanyRefusal.NAME_INVALID);
        String name = rawName.trim().replaceAll("\\s+", " ");
        if (!nameAvailable(city, name, day)) return CompanyResult.refused(CompanyRefusal.NAME_TAKEN);
        if (type == null || form == null || !type.allows(form)) return CompanyResult.refused(CompanyRefusal.FORM_NOT_ALLOWED);
        String id = UUID.randomUUID().toString();
        Company company = new Company(id, name, type, form, OwnerKind.NPC, owner, city, "", 0,
                type.requiredLicense(), day, CompanyStatus.ACTIVE);
        Book book = new Book();
        book.periodStart = day;
        companies.put(id, company);
        books.put(id, book);
        ensureAccounts(company, day);
        events.record(day, "company_founded", EventVisibility.PUBLIC, company.accountId(), 0, Map.of(
                "company", id, "name", name, "type", type.name(), "form", form.name(),
                "license", company.license().name(), "owner_kind", OwnerKind.NPC.name(), "city", city));
        return CompanyResult.ok(company, null);
    }

    @Override
    public CompanyResult deposit(String companyId, String fromAccountId, long amount, String requestId, long day, long time) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        if (!c.active()) return CompanyResult.refused(CompanyRefusal.NOT_ACTIVE);
        if (amount <= 0) return CompanyResult.refused(CompanyRefusal.AMOUNT_INVALID);
        TxResult tx = ledger.transfer(TxType.COMPANY_CAPITAL, fromAccountId, c.accountId(), amount, "deposit:" + companyId, requestId, day, time);
        if (tx.status() == TxResult.Status.REJECTED) return CompanyResult.refused(CompanyRefusal.INSUFFICIENT_FUNDS);
        return CompanyResult.ok(c, tx);
    }

    @Override
    public CompanyResult withdraw(String companyId, String toAccountId, long amount, String requestId, long day, long time) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        if (!c.active()) return CompanyResult.refused(CompanyRefusal.NOT_ACTIVE);
        if (amount <= 0) return CompanyResult.refused(CompanyRefusal.AMOUNT_INVALID);
        if (listed(companyId)) return CompanyResult.refused(CompanyRefusal.LISTED);
        long floor = withdrawFloor(c);
        if (floor > 0 && ledger.balance(c.accountId()) - amount < floor) return CompanyResult.refused(CompanyRefusal.BANK_MINIMUM);
        TxResult tx = ledger.transfer(TxType.COMPANY_WITHDRAWAL, c.accountId(), toAccountId, amount, "withdraw:" + companyId, requestId, day, time);
        if (tx.status() == TxResult.Status.REJECTED) {
            return CompanyResult.refused(tx.reason() == TxResult.Reject.INSUFFICIENT_FUNDS ? CompanyRefusal.COMPANY_FUNDS : CompanyRefusal.AMOUNT_INVALID);
        }
        return CompanyResult.ok(c, tx);
    }

    @Override
    public CompanyResult employ(String companyId, Employment employment, long day) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        if (!c.active()) return CompanyResult.refused(CompanyRefusal.NOT_ACTIVE);
        if (employment.payeeAccountId().equals(c.accountId())) return CompanyResult.refused(CompanyRefusal.EMPLOYEE_CONFLICT);
        if (!employment.npc() && employment.dailyWage() > listedMaxWage && listed(companyId)) return CompanyResult.refused(CompanyRefusal.WAGE_CAP);
        Book book = books.get(companyId);
        // Zmena počtu alebo mzdy: doterajšie odpracované dni sa vyplatia podľa starej mzdy, nová platí odo dňa zmeny.
        List<Employment> old = book.employees.stream().filter(e -> e.employeeId().equals(employment.employeeId())).toList();
        settle(c, old, book, day, day);
        boolean replaced = book.employees.removeAll(old) && !old.isEmpty();
        book.employees.add(employment);
        events.record(day, replaced ? "employee_updated" : "employee_hired", EventVisibility.PRIVATE, c.accountId(),
                employment.dailyWage(), Map.of("company", companyId, "employee", employment.employeeId(),
                        "headcount", Integer.toString(employment.headcount())));
        return CompanyResult.ok(c, null);
    }

    @Override
    public CompanyResult dismiss(String companyId, String employeeId, long day) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        Book book = books.get(companyId);
        Employment gone = book.employees.stream().filter(e -> e.employeeId().equals(employeeId)).findFirst().orElse(null);
        if (gone == null) return CompanyResult.refused(CompanyRefusal.EMPLOYEE_CONFLICT);
        // Pri odchode dostane zamestnanec mzdu za odpracované dni tohto obdobia (ak na ňu firma má).
        settle(c, List.of(gone), book, day, day);
        book.employees.remove(gone);
        book.unpaidStreak.remove(employeeId);
        events.record(day, "employee_dismissed", EventVisibility.PRIVATE, c.accountId(), 0,
                Map.of("company", companyId, "employee", employeeId));
        return CompanyResult.ok(c, null);
    }

    @Override
    public CompanyResult close(String companyId, String toAccountId, long day, long time) {
        Company c = companies.get(companyId);
        if (c == null) return CompanyResult.refused(CompanyRefusal.NO_SUCH_COMPANY);
        if (!c.active()) return CompanyResult.refused(CompanyRefusal.NOT_ACTIVE);
        if (listed(companyId)) return CompanyResult.refused(CompanyRefusal.LISTED);
        if (indebted.test(companyId)) return CompanyResult.refused(CompanyRefusal.HAS_LOAN);
        if (stocked.test(companyId)) return CompanyResult.refused(CompanyRefusal.HAS_STOCK);
        Book openBook = books.get(companyId);
        settle(c, List.copyOf(openBook.employees), openBook, day, day);
        long balance = ownCash(c);
        TxResult tx = null;
        if (balance > 0) {
            tx = ledger.transfer(TxType.COMPANY_WITHDRAWAL, c.accountId(), toAccountId, balance, "close:" + companyId, "", day, time);
            if (!tx.ok()) return CompanyResult.refused(CompanyRefusal.AMOUNT_INVALID);
        }
        Book book = books.get(companyId);
        book.lastReport = buildReport(companyId, book, book.periodStart, day);
        book.employees.clear();
        book.unpaidStreak.clear();
        book.days.clear();
        book.closedDay = day;
        Company closed = c.withStatus(CompanyStatus.CLOSED);
        companies.put(companyId, closed);
        repool(day, time);
        events.record(day, "company_closed", EventVisibility.PUBLIC, c.accountId(), balance,
                Map.of("company", companyId, "name", c.name(), "city", c.cityId()));
        return CompanyResult.ok(closed, tx);
    }

    // ------------------------------------------------------------------ denná dávka

    /**
     * Nový herný deň: na konci obdobia (raz za {@code periodDays}, predvolene 7 dní) vyplatí mzdy za odpracované dni
     * a uzavrie výsledok. Sadzba mzdy je za deň, výplata týždenná (zakladateľ 21.12.2026).
     * Cena: O(firmy + zamestnanci), žiadne prehľadávanie denníka transakcií.
     */
    public void onNewDay(long newDay) {
        for (Company c : List.copyOf(companies.values())) {
            if (!c.active()) continue;
            Book book = books.get(c.id());
            if (newDay - book.periodStart >= rules.periodDays()) {
                payWages(c, book, newDay);
                closePeriod(c, book, newDay);
            }
        }
    }

    /** Výplata: mzdy za obdobie zaúčtované v jeho poslednom dni, aby patrili do výsledku toho obdobia. */
    private void payWages(Company c, Book book, long newDay) {
        List<Employment> quitting = settle(c, List.copyOf(book.employees), book, newDay, newDay - 1);
        for (Employment e : quitting) {
            book.employees.remove(e);
            book.unpaidStreak.remove(e.employeeId());
            events.record(newDay, "employee_quit", EventVisibility.PRIVATE, c.accountId(), e.dailyCost(),
                    Map.of("company", c.id(), "employee", e.employeeId(), "headcount", Integer.toString(e.headcount())));
        }
        // Ľudia so zvoleným stupňom, ktorým firma platí zreteľne menej, než je v meste bežné, postupne odchádzajú.
        for (Employment e : List.copyOf(book.employees)) {
            if (!e.npc() || e.accountant() || e.level() < 0 || e.dailyWage() * 100 >= marketWage(e.level()) * LEAVE_BELOW_PCT) continue;
            int leave = Math.max(1, e.headcount() / 4);
            book.employees.remove(e);
            if (e.headcount() > leave) {
                book.employees.add(new Employment(e.employeeId(), e.payeeAccountId(), true, e.headcount() - leave, e.dailyWage(), e.hiredDay(), e.level()));
            }
            events.record(newDay, "workers_left", EventVisibility.PRIVATE, c.accountId(), marketWage(e.level()),
                    Map.of("company", c.id(), "left", Integer.toString(leave), "wage", Long.toString(e.dailyWage())));
        }
    }

    /**
     * Vyplatí zamestnancom mzdu za dni obdobia pred {@code untilDay} jednou transakciou (dátum {@code bookDay}).
     * Čo firma nezaplatí, zapíše sa ako nezaplatené; vráti NPC, ktorí kvôli tomu odchádzajú.
     */
    private List<Employment> settle(Company c, List<Employment> who, Book book, long untilDay, long bookDay) {
        List<Employment> quitting = new ArrayList<>();
        if (who.isEmpty()) return quitting;
        long available = ledger.balance(c.accountId());
        List<Leg> legs = new ArrayList<>();
        long unpaid = 0;
        for (Employment e : who) {
            long cost = earned(e, book, untilDay);
            if (cost == 0) continue;
            if (cost <= available && ledger.hasAccount(e.payeeAccountId())) {
                legs.add(new Leg(c.accountId(), e.payeeAccountId(), cost));
                available -= cost;
                book.unpaidStreak.remove(e.employeeId());
            } else {
                unpaid += cost;
                int streak = book.unpaidStreak.merge(e.employeeId(), 1, Integer::sum);
                if (e.npc() && streak >= rules.unpaidPaydaysToQuit()) quitting.add(e);
            }
        }
        if (!legs.isEmpty()) ledger.post(TxType.WAGE, legs, "wages:" + c.id(), "", bookDay, 0);
        if (unpaid > 0) {
            book.days.computeIfAbsent(bookDay, d -> new DayTotals()).unpaid += unpaid;
            events.record(bookDay, "wages_unpaid", EventVisibility.PRIVATE, c.accountId(), unpaid, Map.of("company", c.id()));
        }
        return quitting;
    }

    private void closePeriod(Company c, Book book, long newDay) {
        CompanyReport report = buildReport(c.id(), book, book.periodStart, newDay - 1);
        book.lastReport = report;
        book.profits.add(report.profit());
        while (book.profits.size() > PROFIT_HISTORY) book.profits.remove(0);
        // Mzdy dňa newDay už patria do nového obdobia.
        DayTotals today = book.days.get(newDay);
        book.days.clear();
        if (today != null) book.days.put(newDay, today);
        book.periodStart = newDay;
        events.record(newDay, "company_report", EventVisibility.PRIVATE, c.accountId(), report.profit(), Map.of(
                "company", c.id(), "revenue", Long.toString(report.revenue()), "wages", Long.toString(report.wages()),
                "costs", Long.toString(report.costs()), "verdict", report.verdict().name()));
    }

    CompanyReport buildReport(String companyId, Book book, long from, long to) {
        long revenue = 0, wages = 0, costs = 0, owner = 0, unpaid = 0;
        List<Long> daily = new ArrayList<>();
        for (long d = from; d <= to; d++) {
            DayTotals t = book.days.get(d);
            if (t == null) {
                daily.add(0L);
                continue;
            }
            revenue += t.revenue;
            wages += t.wages;
            costs += t.costs;
            owner += t.ownerNet;
            unpaid += t.unpaid;
            daily.add(t.profit());
        }
        long balance = ledger == null ? 0 : ledger.balance(Company.accountId(companyId));
        int headcount = 0;
        for (Employment e : book.employees) headcount += e.headcount();
        return new CompanyReport(companyId, from, to, revenue, wages, costs, owner, balance, daily, headcount, unpaid,
                verdict(revenue, wages, costs, unpaid, balance));
    }

    static CompanyReport.Verdict verdict(long revenue, long wages, long costs, long unpaid, long balance) {
        long profit = revenue - wages - costs;
        if (unpaid > 0) return CompanyReport.Verdict.UNPAID_WAGES;
        if (revenue == 0 && wages == 0 && costs == 0) return CompanyReport.Verdict.NO_ACTIVITY;
        if (profit < 0) return balance < -profit * 2 ? CompanyReport.Verdict.LOSS_DANGER : CompanyReport.Verdict.LOSS;
        if (profit * 10 < revenue) return CompanyReport.Verdict.PROFIT_THIN;
        return CompanyReport.Verdict.PROFIT;
    }

    // ------------------------------------------------------------------ počúvanie knihy

    private void onTransaction(Transaction tx) {
        for (Leg leg : tx.legs()) {
            book(leg.to(), tx, leg.amount(), true, leg.from());
            book(leg.from(), tx, leg.amount(), false, leg.to());
        }
        returned(tx);
    }

    /**
     * Platí firme jej vlastník alebo iná firma toho istého vlastníka? Také príjmy nie sú tržby (inak by si majiteľ
     * nákupom vo vlastnej predajni vyrobil zisk, hodnotu akcií aj úverový limit z ničoho); rátajú sa ako vklad vlastníka.
     */
    private boolean relatedPayer(String companyId, String payerAccount) {
        Company c = companies.get(companyId);
        if (c == null || c.ownerKind() != OwnerKind.PLAYER) return false;
        if (payerAccount.equals("player:" + c.owner())) return true;
        if (!payerAccount.startsWith(Company.ACCOUNT_PREFIX)) return false;
        Company other = companies.get(payerAccount.substring(Company.ACCOUNT_PREFIX.length()));
        return other != null && other.ownedBy(OwnerKind.PLAYER, c.owner());
    }

    /** Hráč, ktorému patrí účet (jeho vlastný alebo účet jeho firmy); prázdne = mesto, domácnosť, NPC. */
    private String playerBehind(String account) {
        if (account.startsWith("player:")) return account.substring(7);
        if (!account.startsWith(Company.ACCOUNT_PREFIX)) return "";
        Company c = companies.get(account.substring(Company.ACCOUNT_PREFIX.length()));
        return c == null || c.ownerKind() != OwnerKind.PLAYER ? "" : c.owner();
    }

    /** Koľko dní dozadu sa hľadajú peniaze, ktoré sa medzi dvoma hráčmi len točia dokola (štyri výkazy, z ktorých ráta burza). */
    private static final int RETURN_DAYS = 28;

    /**
     * Vrátené peniaze (audit Z4): keď majiteľ firmy v posledných 28 dňoch poslal hráčovi peniaze a ten nimi platí jeho firme, nie sú
     * to tržby; rovnako keď ich majiteľ pošle späť až potom. Vráti, o koľko touto transakciou narástli peniaze, ktoré obehli dokola.
     * Kniha sa prechádza len pri platbe medzi dvoma hráčmi.
     */
    private void returned(Transaction tx) {
        for (Leg leg : tx.legs()) {
            String from = playerBehind(leg.from());
            String to = playerBehind(leg.to());
            if (from.isEmpty() || to.isEmpty() || from.equals(to)) continue;
            if (sale(tx, leg)) circle(tx, leg, to, from, Company.accountId(companyOf(leg.to())), true);
            // Majiteľ (from) vracia hráčovi (to), ktorý mu predtým „nakupoval“.
            String shop = gift(tx, leg) ? lastShop(tx, from, to) : "";
            if (!shop.isEmpty() && !shop.equals(leg.from())) circle(tx, leg, from, to, shop, false);
        }
    }

    private static String companyOf(String account) { return account.substring(Company.ACCOUNT_PREFIX.length()); }

    /** Platba hráča firme iného hráča, ktorá by inak bola tržbou. */
    private boolean sale(Transaction tx, Leg leg) {
        return leg.to().startsWith(Company.ACCOUNT_PREFIX) && CompanyFlow.classify(tx.type(), true) == CompanyFlow.REVENUE;
    }

    /** Peniaze, ktoré by sa mohli vrátiť dokola. Mzda, dividenda a úrok sú odmena, nie vrátené peniaze. */
    private static boolean gift(Transaction tx, Leg leg) {
        return switch (tx.type()) {
            case WAGE, DIVIDEND, INTEREST -> false;
            default -> true;
        };
    }

    /** Firma hráča {@code owner}, ktorej {@code buyer} naposledy platil. */
    private String lastShop(Transaction now, String owner, String buyer) {
        for (Transaction t : ledger.recent(now.gameDay() - RETURN_DAYS)) {
            if (t.id() == now.id()) continue;
            for (Leg l : t.legs()) if (sale(t, l) && playerBehind(l.to()).equals(owner) && playerBehind(l.from()).equals(buyer)) return l.to();
        }
        return "";
    }

    private void circle(Transaction tx, Leg leg, String owner, String buyer, String shopAccount, boolean paid) {
        long sales = 0;
        long back = 0;
        for (Transaction t : ledger.recent(tx.gameDay() - RETURN_DAYS)) {
            if (t.id() == tx.id()) continue;
            for (Leg l : t.legs()) {
                if (sale(t, l) && playerBehind(l.to()).equals(owner) && playerBehind(l.from()).equals(buyer)) sales += l.amount();
                // Čo zaplatila sama predajňa, má už v nákladoch.
                else if (gift(t, l) && !l.from().equals(shopAccount) && playerBehind(l.from()).equals(owner) && playerBehind(l.to()).equals(buyer)) back += l.amount();
            }
        }
        long before = Math.min(sales, back);
        long after = paid ? Math.min(sales + leg.amount(), back) : Math.min(sales, back + leg.amount());
        long fake = after - before;
        Book book = books.get(companyOf(shopAccount));
        if (fake <= 0 || book == null) return;
        DayTotals t = book.days.computeIfAbsent(tx.gameDay(), d -> new DayTotals());
        if (paid) t.revenue -= fake;
        else t.costs += fake;
        t.ownerNet += fake;
    }

    private void book(String accountId, Transaction tx, long amount, boolean incoming, String other) {
        if (!accountId.startsWith(Company.ACCOUNT_PREFIX)) return;
        String companyId = accountId.substring(Company.ACCOUNT_PREFIX.length());
        Book book = books.get(companyId);
        if (book == null) return;
        DayTotals t = book.days.computeIfAbsent(tx.gameDay(), d -> new DayTotals());
        CompanyFlow flow = CompanyFlow.classify(tx.type(), incoming);
        if (flow == CompanyFlow.REVENUE && relatedPayer(companyId, other)) flow = CompanyFlow.OWNER;
        switch (flow) {
            case REVENUE -> t.revenue += amount;
            case WAGES -> t.wages += amount;
            case COSTS -> t.costs += amount;
            case OWNER -> t.ownerNet += incoming ? amount : -amount;
            case FINANCING -> { }
        }
    }

    // ------------------------------------------------------------------ pomocné

    private void ensureAccounts(Company c, long day) {
        ledger.openAccount(c.accountId(), AccountKind.COMPANY, c.owner(), c.name(), day);
        ledger.openAccount(cityAccountId(c.cityId()), AccountKind.CITY, "", "city." + c.cityId(), day);
    }

    private void rememberRequest(String requestId, String companyId) {
        foundingRequests.put(requestId, companyId);
        Iterator<String> it = foundingRequests.keySet().iterator();
        while (foundingRequests.size() > REQUEST_MEMORY && it.hasNext()) {
            it.next();
            it.remove();
        }
    }

    // ------------------------------------------------------------------ perzistencia

    public Map<String, String> foundingRequests() { return java.util.Collections.unmodifiableMap(foundingRequests); }

    public Map<String, Book> books() { return java.util.Collections.unmodifiableMap(books); }

    /** Obnoví register z uložených dát (pred {@link #attach}). */
    public void restore(Collection<Company> savedCompanies, Map<String, Book> savedBooks, Map<String, String> requests) {
        companies.clear();
        books.clear();
        for (Company c : savedCompanies) {
            companies.put(c.id(), c);
            Book book = savedBooks.get(c.id());
            if (book == null) {
                book = new Book();
                book.periodStart = c.foundedDay();
            }
            books.put(c.id(), book);
        }
        foundingRequests.clear();
        foundingRequests.putAll(requests);
    }
}
