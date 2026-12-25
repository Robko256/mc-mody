package sk.realms.economy.power;

import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import sk.realms.economy.api.Prestige;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.Appeal;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;
import sk.realms.economy.power.Power.Refusal;
import sk.realms.economy.power.Power.Result;

/**
 * Noviny (docs/economy/34). Každé mesto má jedny štátne, ďalšie vydávajú hráči. Správy sú vždy pravdivé a vznikajú z herných dát,
 * komentár vydavateľa je v novinách označený. Čitatelia si noviny vyberajú rovnakým vzorcom ako predajňu: rýchlosť a redakcia,
 * dôvera, sieť stánkov, reklama a až potom cena.
 */
public final class PressBook {
    public static final String CITY = "city";
    public static final int NONE = 0, PRAISE = 1, CRITICIZE = 2;
    public static final int AD_SLOTS = 3, POSTERS = 3, KEEP_ISSUES = 4, STORY_DAYS = 6;
    /** Technický strop ceny novín a predplatného; bežná cena je do {@link #USUAL_PRICE}, drahšie noviny kúpi málokto. */
    public static final long MAX_PRICE = 1_000_000, USUAL_PRICE = 50;
    static final double START_TRUST = 0.4, CITY_TRUST = 0.55;

    public static final class Paper {
        public String company = "";
        public String press = "";
        public Set<String> stands = new LinkedHashSet<>();
        public Set<String> boards = new LinkedHashSet<>();
        public long price = 2;
        /** Cena jedného vydania pre predplatiteľa. */
        public long subscription = 2;
        public long adPrice = 60;
        public long posterPrice = 25;
        public double trust = START_TRUST;
        /** Akú časť ľudí triedy noviny majú (0 až 1). */
        public double[] readers = new double[3];
        public int nextNo = 1;
        public long nextDay = -1;
        public boolean license;
        /** Čo si vydavateľ vybral do ďalšieho čísla. */
        public long headline;
        public int comment;
        public boolean ready;
        /** Akým tónom noviny píšu o tom, koho sa titulka týka: −1 zle, 1 dobre, 0 podľa pravdy. Nastaví ho iný mod. */
        public int tint;
        /** Posledná správa, ktorú redakcia dostala vopred do ruky. */
        public long told;
        public Books last = new Books();
        public List<Issue> issues = new ArrayList<>();
        public List<Promise> promises = new ArrayList<>();
        public List<Integer> reach = new ArrayList<>();

        public boolean city() { return company.equals(CITY); }
        public Issue latest() { return issues.isEmpty() ? null : issues.getLast(); }
    }

    /** Účet posledného vydania. */
    public static final class Books {
        public long day = -1;
        public int sold;
        public int subscribers;
        public long sales;
        public long subscriptions;
        public int adCount;
        public long adverts;
        public int posterCount;
        public long posters;
        public long shopAdverts;
        public long material;
        public long wages;

        public long profit() { return sales + subscriptions + adverts + posters + shopAdverts - material - wages; }
    }

    /** Komentár, ktorý sa môže ukázať ako nepravda. */
    public record Promise(String bank, int comment, long until) {
    }

    public static final class Story {
        public long id;
        public long day;
        public String type = "";
        public List<String> args = new ArrayList<>();
        /** Rubrika: market, exchange, city. */
        public String topic = "city";
        /** 1 slabá, 2 stredná, 3 silná. */
        public int strength = 1;
        /** Koho sa správa týka: {@code bank:…}, {@code good:…}, {@code firm:…}; prázdne = nikoho konkrétneho. */
        public String target = "";
        /** −1 zlá, 1 dobrá správa pre toho, koho sa týka. */
        public int tone;
        /** Správa prišla skôr, než sa to stalo; poznajú ju len redakcie s licenciou. */
        public long publicDay;
    }

    /** Riadok rubriky: o čom, hodnota, zmena v bázických bodoch ({@link #FLAT} = bez zmeny). */
    public record Row(String word, String value, long changeBps) {
    }

    public static final long FLAT = Long.MIN_VALUE;

    /** Hotové vydanie. Predmet v ruke je jeho kópia, takže sa dá čítať navždy. */
    public static final class Issue {
        public String paper = "";
        public String name = "";
        public int no;
        public long day;
        public long price;
        public Story head;
        public List<Story> news = new ArrayList<>();
        public int comment;
        public String commentBank = "";
        public String advert = "";
        public List<Row> market = new ArrayList<>();
        public List<Row> exchange = new ArrayList<>();
        public List<Row> city = new ArrayList<>();
        public List<StandingBook.Rank> ranking = new ArrayList<>();
    }

    /** Predplatné hráča: noviny → posledný deň; {@code got} = posledné doručené číslo. */
    public static final class Subscription {
        public String paper = "";
        public long until;
        public int got;
    }

    public Map<String, Paper> papers = new LinkedHashMap<>();
    public List<Story> stories = new ArrayList<>();
    public long nextStory = 1;
    public long lastEvent;
    /** Holubník → majiteľ (UUID). */
    public Map<String, String> dovecotes = new LinkedHashMap<>();
    public Map<String, List<Subscription>> subscriptions = new LinkedHashMap<>();
    /** Tovar, po ktorom sa ľudia po správe zháňajú: dopyt v % a posledný deň. */
    public Map<String, Rush> rushes = new LinkedHashMap<>();

    public record Rush(int demandPct, long until) {
    }

    public PressBook() {
        Paper c = new Paper();
        c.company = CITY;
        c.trust = CITY_TRUST;
        c.readers = new double[]{0.35, 0.4, 0.4};
        papers.put(CITY, c);
    }

    public Paper city() { return papers.get(CITY); }

    public Paper paper(String company) { return papers.get(company); }

    // ---------------------------------------------------------------- bloky

    public Paper atPress(String where) {
        for (Paper p : papers.values()) if (p.press.equals(where) && !where.isEmpty()) return p;
        return null;
    }

    /** Noviny, ktoré predáva stánok; bez vydavateľa sú to mestské. */
    public Paper atStand(String where) {
        for (Paper p : papers.values()) if (p.stands.contains(where)) return p;
        return city();
    }

    public Paper atBoard(String where) {
        for (Paper p : papers.values()) if (p.boards.contains(where)) return p;
        return null;
    }

    public Result open(Finance.Ctx c, String companyId, String where) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active()) return Result.no(Refusal.NOT_FOUND);
        if (co.type() != CompanyType.PUBLISHER) return Result.no(Refusal.WRONG_COMPANY);
        if (atPress(where) != null) return Result.no(Refusal.ALREADY);
        Paper p = papers.get(companyId);
        if (p == null) {
            p = new Paper();
            p.company = companyId;
            p.nextDay = c.day() + 1;
            papers.put(companyId, p);
        }
        p.press = where;
        return Result.ok(0);
    }

    /** Stánok alebo tabuľu si vydavateľ priradí svojim novinám; opakovaný klik ju pustí. */
    public Result assign(Paper p, String where, boolean board) {
        if (p.city()) return Result.no(Refusal.NOT_ALLOWED);
        Paper now = board ? atBoard(where) : atStand(where);
        if (now != null && !now.city() && now != p) return Result.no(Refusal.ALREADY);
        Set<String> all = board ? p.boards : p.stands;
        if (!all.remove(where)) all.add(where);
        return Result.ok(all.contains(where) ? 1 : 0);
    }

    public void removed(String where) {
        for (Paper p : papers.values()) {
            if (p.press.equals(where)) p.press = "";
            p.stands.remove(where);
            p.boards.remove(where);
        }
        dovecotes.remove(where);
    }

    /** Noviny s výsadným menom ({@link Prestige#press}): vychádzajú denne, všetko vedia o deň skôr a ľudia im veria. */
    public static boolean lead(Finance.Ctx c, Paper p) {
        return !p.city() && c.companies().company(p.company).map(co -> co.ownerKind() == OwnerKind.PLAYER && Prestige.press(co.owner())).orElse(false);
    }

    /** Koľko dní je medzi dvoma vydaniami. */
    public static int every(Finance.Ctx c, PowerRules r, Paper p) { return lead(c, p) ? 1 : r.issueDays(); }

    private static void hold(Finance.Ctx c, Paper p) { if (lead(c, p)) p.trust = Math.max(Prestige.PRESS_TRUST, p.trust); }

    /** Vydavateľ má licenciu a vlastný holubník. */
    public boolean early(Finance.Ctx c, Paper p) {
        if (lead(c, p)) return true;
        if (!p.license) return false;
        String owner = c.companies().company(p.company).map(Company::owner).orElse("");
        return !owner.isEmpty() && dovecotes.containsValue(owner);
    }

    // ---------------------------------------------------------------- akcie vydavateľa

    public Result price(Paper p, long price) { return number(price, v -> p.price = v); }
    public Result subscription(Paper p, long price) { return number(price, v -> p.subscription = v); }
    public Result adPrice(Paper p, long price) { return price <= 0 || price > 1_000_000_000L ? Result.no(Refusal.AMOUNT) : set(price, v -> p.adPrice = v); }
    public Result posterPrice(Paper p, long price) { return price <= 0 || price > 1_000_000_000L ? Result.no(Refusal.AMOUNT) : set(price, v -> p.posterPrice = v); }

    private static Result number(long v, java.util.function.LongConsumer set) { return v <= 0 || v > MAX_PRICE ? Result.no(Refusal.AMOUNT) : set(v, set); }

    private static Result set(long v, java.util.function.LongConsumer set) {
        set.accept(v);
        return Result.ok(v);
    }

    public Result print(Finance.Ctx c, Paper p, long story, int comment) {
        if (available(c, p).stream().noneMatch(s -> s.id == story)) return Result.no(Refusal.NO_STORY);
        if (comment < NONE || comment > CRITICIZE) return Result.no(Refusal.AMOUNT);
        if (comment != NONE && commentBank(c, p, comment) == null) return Result.no(Refusal.NOT_FOUND);
        p.headline = story;
        p.comment = comment;
        p.ready = true;
        return Result.ok(0);
    }

    public Result license(Finance.Ctx c, PowerRules r, Paper p) {
        if (p.license) return Result.no(Refusal.ALREADY);
        if (reachBps(c, p) < r.licenseReach()) return Result.no(Refusal.FEW_READERS);
        if (!c.pay(TxType.REGISTRY_FEE, Company.accountId(p.company), c.cityTreasury(), r.licenseFee(), "news license")) return Result.no(Refusal.COMPANY_FUNDS);
        p.license = true;
        return Result.ok(r.licenseFee());
    }

    /** Vlastná banka vydavateľa pri pochvale; najslabšia cudzia pri kritike. */
    public NpcBank commentBank(Finance.Ctx c, Paper p, int comment) {
        String owner = c.companies().company(p.company).map(Company::owner).orElse("");
        NpcBank out = null;
        for (NpcBank b : c.npc().banks()) {
            if (!b.active()) continue;
            boolean mine = b.isPlayer() && b.owner().equals(owner);
            if (mine != (comment == PRAISE)) continue;
            if (out == null || b.reputation() < out.reputation()) out = b;
        }
        return out;
    }

    // ---------------------------------------------------------------- hráč ako čitateľ

    public long subscriptionPrice(PowerRules r, Paper p) {
        long issues = Math.max(1, 7 / Math.max(1, r.issueDays()));
        return Math.max(1, Math.round(p.price * issues * r.readerPrice() / 100.0) + (p.price * issues > 4 ? 1 : 0));
    }

    /** Kam ide platba za noviny. */
    public static String till(Finance.Ctx c, Paper p) { return p.city() ? c.cityTreasury() : Company.accountId(p.company); }

    public Result buy(Finance.Ctx c, Paper p, String account) {
        if (p.latest() == null) return Result.no(Refusal.NOT_FOUND);
        return c.pay(TxType.PRESS_SALE, account, till(c, p), p.price, "paper") ? Result.ok(p.price) : Result.no(Refusal.FUNDS);
    }

    public Result subscribe(Finance.Ctx c, PowerRules r, Paper p, String player, String account) {
        long cost = subscriptionPrice(r, p);
        if (!c.pay(TxType.PRESS_SALE, account, till(c, p), cost, "subscription")) return Result.no(Refusal.FUNDS);
        List<Subscription> mine = subscriptions.computeIfAbsent(player, k -> new ArrayList<>());
        Subscription s = subscribed(player, p.company);
        if (s == null) {
            s = new Subscription();
            s.paper = p.company;
            s.got = p.latest() == null ? 0 : p.latest().no;
            s.until = c.day();
            mine.add(s);
        }
        s.until = Math.max(s.until, c.day()) + 7;
        return Result.ok(cost);
    }

    public Subscription subscribed(String player, String paper) {
        for (Subscription s : subscriptions.getOrDefault(player, List.of())) if (s.paper.equals(paper)) return s;
        return null;
    }

    /** Vydania, ktoré má hráč dostať do ruky (najviac posledné od každých novín). */
    public List<Issue> deliver(String player) {
        List<Issue> out = new ArrayList<>();
        for (Subscription s : subscriptions.getOrDefault(player, List.of())) {
            Paper p = papers.get(s.paper);
            Issue i = p == null ? null : p.latest();
            if (i == null || i.no <= s.got || i.day > s.until) continue;
            s.got = i.no;
            out.add(i);
        }
        return out;
    }

    // ---------------------------------------------------------------- vlastnosti novín

    public static int population(Finance.Ctx c, PowerRules r) {
        int n = 0;
        for (HouseholdGroup g : c.npc().groups()) n += g.households();
        return n * r.people();
    }

    static int people(Finance.Ctx c, PowerRules r, HouseholdClass k) {
        int n = 0;
        for (HouseholdGroup g : c.npc().groupsOf(k)) n += g.households();
        return n * r.people();
    }

    /** Akú časť mesta noviny čítajú (bázické body). */
    public static int reachBps(Finance.Ctx c, Paper p) {
        double sum = 0;
        int all = 0;
        for (HouseholdClass k : HouseholdClass.values()) {
            int n = people(c, PowerRules.DEFAULTS, k);
            sum += n * p.readers[k.ordinal()];
            all += n;
        }
        return all == 0 ? 0 : (int) Math.round(sum * 10_000 / all);
    }

    /** Redakcia: počet redaktorov a ich zručnosť, rýchlosť správ. */
    public double quality(Finance.Ctx c, Paper p) {
        if (p.city()) return 0.4;
        if (lead(c, p)) return 1;
        int staff = ShopBook.workers(c.companies(), p.company);
        double skill = ShopBook.skill(c.npcRules(), c.companies(), p.company);
        return Power.clamp(0.2 + 0.3 * Math.min(3, staff) / 3 + 0.3 * skill + (early(c, p) ? 0.2 : 0));
    }

    /** Sieť: stánky a plagátové tabule. */
    public static double network(Finance.Ctx c, Paper p) { return lead(c, p) ? 1 : network(p); }

    private static double network(Paper p) { return p.city() ? 0.5 : Power.clamp(0.1 + 0.16 * p.stands.size() + 0.05 * p.boards.size()); }

    public Appeal.Traits traits(Finance.Ctx c, Paper p) {
        return new Appeal.Traits(quality(c, p), p.trust, 0.7, network(c, p), p.city() ? 0.35 : 0.15 + 0.15 * p.boards.size());
    }

    // ---------------------------------------------------------------- správy z herných dát

    public List<Story> available(Finance.Ctx c, Paper p) {
        boolean early = early(c, p);
        List<Story> out = new ArrayList<>();
        for (Story s : stories) if (s.publicDay <= c.day() || early) out.add(s);
        long last = p.issues.isEmpty() ? -1 : p.issues.getLast().day;
        // Čerstvé a silné správy sú hore; o čom už noviny písali, klesá.
        out.sort(Comparator.comparingInt((Story s) -> s.strength * 3 + (s.day > last ? 4 : 0) - (int) Math.min(6, c.day() - s.day)).reversed().thenComparing(s -> -s.id));
        return out;
    }

    /** O tej istej veci (firma, banka, tovar) sa rovnaká správa neopakuje skôr než po troch dňoch. */
    boolean told(long day, String type, String target) {
        return !target.isEmpty() && stories.stream().anyMatch(s -> s.type.equals(type) && s.target.equals(target) && s.day > day - 4);
    }

    public Story add(long day, String type, String topic, int strength, String target, int tone, String... args) {
        Story s = new Story();
        s.id = nextStory++;
        s.day = day;
        s.publicDay = day;
        s.type = type;
        s.topic = topic;
        s.strength = strength;
        s.target = target;
        s.tone = tone;
        s.args.addAll(List.of(args));
        stories.add(s);
        return s;
    }

    Story story(long id) {
        for (Story s : stories) if (s.id == id) return s;
        return null;
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Finance.Ctx c, PowerRules r, PowerState all) {
        NewsDesk.gather(this, c, all);
        stories.removeIf(s -> s.day < c.day() - STORY_DAYS && papers.values().stream().noneMatch(p -> p.headline == s.id));
        rushes.values().removeIf(x -> x.until() < c.day());
        papers.values().removeIf(p -> !p.city() && c.companies().company(p.company).map(co -> !co.active()).orElse(true));
        checkPromises(c);
        for (Paper p : papers.values()) hold(c, p);
        List<Paper> due = new ArrayList<>();
        for (Paper p : papers.values()) if (p.nextDay <= c.day() && (p.city() || !p.press.isEmpty())) due.add(p);
        if (due.isEmpty()) return;
        choose(c, r);
        for (Paper p : due) issue(c, r, all, p);
        for (List<Subscription> l : subscriptions.values()) l.removeIf(s -> s.until < c.day() - 2);
        subscriptions.values().removeIf(List::isEmpty);
    }

    /** Pri pár eurách hľadia ľudia na cenu menej než pri chlebe: dvojnásobok ceny vnímajú ako tretinu navyše. */
    static double priceRatio(long price, long usual) {
        double d = price / (double) Math.max(1, usual) - 1;
        return 1 + d * (d > 0 ? 0.35 : 0.2);
    }

    /** Kto si čo prečíta: podiely tried sa posunú o polovicu rozdielu k novej ponuke. */
    void choose(Finance.Ctx c, PowerRules r) {
        List<Paper> leads = new ArrayList<>();
        for (Paper p : papers.values()) if (!p.press.isEmpty() && lead(c, p)) leads.add(p);
        for (HouseholdClass k : HouseholdClass.values()) {
            Map<Paper, Double> w = new LinkedHashMap<>();
            double sum = 0, best = 0, rest = 1;
            // Noviny s výsadným menom si čitateľov vezmú prvé a stánky nepotrebujú; pustia ich len nehoráznou cenou.
            for (Paper p : leads) {
                double part = Prestige.PRESS_SHARE / leads.size() * Math.min(1, Prestige.PRESS_PRICE * r.cityPrice() / (double) Math.max(1, p.price));
                p.readers[k.ordinal()] += (0.95 * part - p.readers[k.ordinal()]) * 0.5;
                rest -= part;
            }
            for (Paper p : papers.values()) {
                if (leads.contains(p)) continue;
                if (!p.city() && (p.press.isEmpty() || p.stands.isEmpty())) continue;
                Appeal.Traits t = traits(c, p);
                double v = Appeal.weight(k, t, 1 + 9 * network(c, p), priceRatio(p.price, r.cityPrice()));
                w.put(p, v);
                sum += v;
                if (v > 0) best = Math.max(best, Appeal.value(k, t));
            }
            // Koľko ľudí vôbec číta, určuje najlepšia ponuka v meste.
            double interest = new double[]{0.35, 0.55, 0.65}[k.ordinal()] + 0.45 * best;
            for (Paper p : papers.values()) {
                if (leads.contains(p)) continue;
                double target = sum <= 0 ? 0 : rest * Math.min(0.95, interest) * w.getOrDefault(p, 0.0) / sum;
                // Kto nemá noviny kde kúpiť, ten ich nečíta: jeden stánok celé mesto neobslúži.
                target *= Math.min(1, 0.25 + network(c, p));
                p.readers[k.ordinal()] += (target - p.readers[k.ordinal()]) * 0.5;
            }
        }
    }

    private void issue(Finance.Ctx c, PowerRules r, PowerState all, Paper p) {
        if (p.city()) p.price = p.subscription = r.cityPrice();
        boolean lead = lead(c, p);
        p.nextDay = c.day() + every(c, r, p);
        List<Story> news = available(c, p);
        Story head = p.ready ? story(p.headline) : null;
        if (head == null) head = news.isEmpty() ? null : news.getFirst();
        if (head == null) head = NewsDesk.quiet(this, c);

        Books b = new Books();
        b.day = c.day();
        b.wages = p.city() ? 0 : wages(c, p.company) * every(c, r, p);
        sell(c, r, p, b);
        adverts(c, r, p, b);
        p.last = b;
        p.reach.add(reachBps(c, p));
        while (p.reach.size() > 14) p.reach.removeFirst();

        Issue i = new Issue();
        i.paper = p.company;
        i.name = p.city() ? "" : c.companies().company(p.company).map(Prestige::pressName).orElse("");
        i.no = p.nextNo++;
        i.day = c.day();
        i.price = p.price;
        i.head = head;
        for (Story s : news) if (s != head && i.news.size() < (lead ? 12 : 6) && (lead || s.publicDay <= c.day())) i.news.add(s);
        NpcBank about = p.ready && p.comment != NONE ? commentBank(c, p, p.comment) : null;
        if (about != null) {
            i.comment = p.comment;
            i.commentBank = Words.bank(about);
            p.promises.add(new Promise(about.id(), p.comment, c.day() + 14));
        }
        i.advert = advertName(c, p);
        NewsDesk.pages(i, c, all);
        p.issues.add(i);
        while (p.issues.size() > KEEP_ISSUES) p.issues.removeFirst();
        react(c, p, head, about);
        // Dôvera rastie pomaly vydaním, ktoré stojí za čítanie.
        double goal = p.city() ? CITY_TRUST : Power.clamp(0.25 + 0.75 * quality(c, p));
        p.trust += (goal - p.trust) * (goal > p.trust ? 0.05 : 0.08);
        hold(c, p);
        p.ready = false;
        p.headline = 0;
        p.comment = NONE;
    }

    static long wages(Finance.Ctx c, String company) {
        long sum = 0;
        for (var e : c.companies().employees(company)) if (!e.accountant()) sum += e.dailyCost();
        return sum;
    }

    private void sell(Finance.Ctx c, PowerRules r, Paper p, Books b) {
        String till = till(c, p);
        int[] copies = new int[3];
        int all = 0;
        for (HouseholdClass k : HouseholdClass.values()) all += copies[k.ordinal()] = (int) Math.round(people(c, r, k) * p.readers[k.ordinal()]);
        // Tlač sa platí vopred: bez peňazí na papier vyjde menej výtlačkov.
        long cost = Power.ceil((long) all * r.paperCenti(), 100);
        long have = c.ledger().balance(till);
        double printed = cost == 0 ? 0 : Math.min(1, Math.max(0, have) / (double) cost);
        if (p.city()) printed = 1;
        b.material = Math.min(have, Math.round(cost * printed));
        payCrafts(c, till, b.material);
        for (HouseholdClass k : HouseholdClass.values()) {
            int n = (int) (copies[k.ordinal()] * printed);
            int subs = (int) Math.round(n * Math.min(0.6, p.trust * 0.35));
            long due = (n - subs) * p.price + subs * p.subscription;
            long paid = collect(c, k, till, due);
            if (due <= 0 || paid <= 0) continue;
            double part = paid / (double) due;
            int s = (int) Math.round(subs * part), o = (int) Math.round((n - subs) * part);
            long subMoney = Math.min(paid, s * p.subscription);
            b.subscribers += s;
            b.sold += o;
            b.subscriptions += subMoney;
            b.sales += paid - subMoney;
        }
    }

    /** Domácnosti triedy zaplatia podľa toho, koľko majú; vráti skutočne zaplatené. */
    static long collect(Finance.Ctx c, HouseholdClass k, String to, long amount) {
        List<HouseholdGroup> groups = c.npc().groupsOf(k);
        long money = 0, paid = 0;
        for (HouseholdGroup g : groups) money += Math.max(0, c.ledger().balance(g.accountId()));
        amount = Math.min(amount, money / 10);
        if (amount <= 0) return 0;
        for (HouseholdGroup g : groups) {
            long part = amount * Math.max(0, c.ledger().balance(g.accountId())) / money;
            if (part > 0 && c.pay(TxType.PRESS_SALE, g.accountId(), to, part, "paper")) paid += part;
        }
        // Zvyšok po zaokrúhlení doplatí skupina, ktorá naň má.
        for (HouseholdGroup g : groups) {
            if (paid >= amount) break;
            long rest = Math.min(amount - paid, Math.max(0, c.ledger().balance(g.accountId())));
            if (rest > 0 && c.pay(TxType.PRESS_SALE, g.accountId(), to, rest, "paper")) paid += rest;
        }
        return paid;
    }

    private static void payCrafts(Finance.Ctx c, String from, long amount) {
        List<NpcFirm> firms = new ArrayList<>();
        for (NpcFirm f : c.npc().activeFirms()) if (f.sector() == Sector.CRAFTS) firms.add(f);
        long left = amount;
        for (int i = 0; i < firms.size(); i++) {
            long part = left / (firms.size() - i);
            if (part > 0 && c.pay(TxType.PRESS_COST, from, firms.get(i).accountId(), part, "paper and ink")) firms.get(i).earn(part);
            left -= part;
        }
        if (firms.isEmpty() && !from.equals(c.cityTreasury())) c.pay(TxType.PRESS_COST, from, c.cityTreasury(), amount, "paper and ink");
    }

    // ---------------------------------------------------------------- inzeráty a plagáty

    /** Koľko je firma ochotná dať za jeden inzerát: podľa počtu čitateľov a dôvery. */
    public static long advertWorth(PowerRules r, Paper p, int copies) { return Math.round(copies * (0.4 + p.trust) * r.adValueCenti() / 100.0); }

    public static long posterWorth(PowerRules r, Finance.Ctx c) { return Math.max(1, Math.round(population(c, r) * 0.06)); }

    private void adverts(Finance.Ctx c, PowerRules r, Paper p, Books b) {
        if (p.city()) return;
        List<NpcFirm> firms = new ArrayList<>(c.npc().activeFirms());
        firms.removeIf(f -> f.distress() > 0 || !f.sector().consumer());
        if (firms.isEmpty()) return;
        String till = till(c, p);
        int from = p.nextNo;
        boolean lead = lead(c, p);
        // Do najčítanejších novín chce každý: inzerenti dajú toľko, koľko im inzerát stojí.
        if (lead) p.adPrice = Math.max(1, advertWorth(r, p, b.sold + b.subscribers));
        if (p.adPrice <= advertWorth(r, p, b.sold + b.subscribers)) {
            for (int i = 0; i < Math.min(lead ? Prestige.PRESS_ADS : AD_SLOTS, firms.size()); i++) {
                NpcFirm f = firms.get((from + i) % firms.size());
                if (!c.pay(TxType.ADVERT, f.accountId(), till, p.adPrice, "advert")) continue;
                f.charge(p.adPrice);
                b.adCount++;
                b.adverts += p.adPrice;
            }
        }
        if (p.posterPrice > posterWorth(r, c)) return;
        for (int i = 0; i < p.boards.size() * POSTERS; i++) {
            NpcFirm f = firms.get((from + i) % firms.size());
            if (!c.pay(TxType.ADVERT, f.accountId(), till, p.posterPrice, "poster")) continue;
            f.charge(p.posterPrice);
            b.posterCount++;
            b.posters += p.posterPrice;
        }
    }

    /** Vlastný plagát hráča na tabuli: na prenajatej platí vydavateľovi jeho cenu, na mestskej mestu bežnú cenu. */
    public Result ownPoster(Finance.Ctx c, PowerRules r, @Nullable Paper p, String from) {
        long price = p == null ? posterWorth(r, c) : p.posterPrice;
        if (!c.pay(TxType.ADVERT, from, p == null ? c.cityTreasury() : till(c, p), price, "own poster")) return Result.no(Refusal.COMPANY_FUNDS);
        if (p != null) {
            p.last.posterCount++;
            p.last.posters += price;
        }
        return Result.ok(price);
    }

    public static long ownPosterPrice(Finance.Ctx c, PowerRules r, @Nullable Paper p) { return p == null ? posterWorth(r, c) : p.posterPrice; }

    private String advertName(Finance.Ctx c, Paper p) {
        String owner = p.city() ? "" : c.companies().company(p.company).map(Company::owner).orElse("");
        // Vlastná banka má v novinách miesto zadarmo.
        for (NpcBank b : c.npc().banks()) if (b.active() && b.isPlayer() && b.owner().equals(owner)) return Words.bank(b);
        List<NpcFirm> firms = c.npc().activeFirms();
        return firms.isEmpty() ? "" : Words.firm(firms.get(p.nextNo % firms.size()));
    }

    /** Reklama predajne: rozdelí sa medzi vydavateľov podľa toho, koho ľudia čítajú. */
    public boolean sellAdvert(Finance.Ctx c, String from, long amount) {
        if (c.ledger().balance(from) < amount) return false;
        double sum = 0;
        for (Paper p : papers.values()) sum += reachBps(c, p);
        long left = amount;
        for (Paper p : papers.values()) {
            if (p.city() || sum <= 0) continue;
            long part = Math.min(left, Math.round(amount * reachBps(c, p) / sum));
            if (part <= 0 || !c.pay(TxType.ADVERT, from, till(c, p), part, "shop advert")) continue;
            p.last.shopAdverts += part;
            left -= part;
        }
        return c.pay(TxType.ADVERT, from, c.cityTreasury(), left, "shop advert");
    }

    // ---------------------------------------------------------------- čo správa urobí s mestom

    private void react(Finance.Ctx c, Paper p, Story s, NpcBank about) {
        double weight = reachBps(c, p) / 10_000.0 * (0.4 + p.trust);
        if (about != null) c.npc().setReputation(about, about.reputation() + (int) Math.round((p.comment == PRAISE ? 5 : -5) * weight));
        int tone = p.tint != 0 ? p.tint : s.tone;
        if (s.target.isEmpty() || tone == 0) return;
        int cut = s.target.indexOf(':');
        String what = s.target.substring(0, cut), id = s.target.substring(cut + 1);
        switch (what) {
            case "bank" -> {
                NpcBank b = c.npc().bank(id);
                if (b != null && b.active()) c.npc().setReputation(b, b.reputation() + (int) Math.round(tone * s.strength * 3 * weight));
            }
            // Pri zlej správe si ľudia robia zásoby, pri dobrej počkajú.
            case "good" -> rushes.put(id, new Rush((int) Math.round(100 + (tone < 0 ? 18 : -8) * s.strength * weight), c.day() + 2));
            case "firm" -> {
                Listing l = c.invest().listings.get(id);
                if (l != null) l.mood = Math.max(-0.5, Math.min(0.5, l.mood + tone * s.strength * 0.015 * weight));
            }
            default -> {
            }
        }
    }

    /** Pochvala banky, ktorá padla do paniky, alebo kritika banky, ktorá 14 dní vydržala, stojí noviny dôveru. */
    private void checkPromises(Finance.Ctx c) {
        for (Paper p : papers.values()) {
            for (Promise x : List.copyOf(p.promises)) {
                NpcBank b = c.npc().bank(x.bank());
                boolean bad = b == null || !b.active() || c.npc().panic(b);
                if (!bad && c.day() < x.until()) continue;
                p.promises.remove(x);
                boolean lie = bad == (x.comment() == PRAISE);
                if (lie && lead(c, p)) continue;
                p.trust = Power.clamp(p.trust + (lie ? -0.12 : 0.02));
                if (lie) add(c.day(), "press_lie", "city", 2, "", 0, p.city() ? Words.key("press.city_paper") : Words.company(c, p.company), b == null ? Words.text("?") : Words.bank(b));
            }
        }
    }

    /** Ako sa po správach zmenil dopyt po tovare. */
    public double demand(String good, long day) {
        Rush r = rushes.get(good);
        return r == null || r.until() < day ? 1 : r.demandPct() / 100.0;
    }
}
