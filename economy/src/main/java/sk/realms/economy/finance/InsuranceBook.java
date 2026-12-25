package sk.realms.economy.finance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.Finance.Refusal;
import sk.realms.economy.finance.Finance.Result;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/**
 * Poisťovne, zmluvy a škody (docs/economy/31). Bloky sveta sem prinesie až služba sveta ako obsah zóny; tu sú len
 * peniaze, podmienky a záznamy. Poisťovňa hráča je firma typu INSURANCE, mestská má vlastný účet.
 */
public final class InsuranceBook {
    public static final String CITY = "city";
    public static final String CITY_ACCOUNT = "insurer:city";
    /** Zaisťovňa z iného mesta: platí 40 % škôd za 40 % poistného. */
    public static final String REINSURER = "insurer:re";
    public static final int REINSURANCE_PCT = 40;
    /** Poistiť sa dá najviac desaťnásobok peňazí poisťovne. */
    public static final int LEVERAGE = 40;
    public static final int MAX_ZONES = 4;
    public static final long NPC_VALUE = 24_000;

    /** Poistná suma domu NPC pri dnešnej mzde mesta. */
    public static long npcValue() { return sk.realms.economy.core.PriceLevel.live(NPC_VALUE); }
    /** Najviac domácností z mesta v jednej poisťovni. */
    static final int MAX_CLIENTS = 200;
    /** Majetok poisťovne, od ktorého záujem domácností rastie nad bežnú úroveň. */
    static final long STRONG = 80_000;
    /** Poistná suma firmy NPC na jedného zamestnanca (sklad, zariadenie, výpadok výroby). */
    static final long FIRM_VALUE = 6_000;
    /** Akú časť rezerv poisťovňa drží v dlhopisoch mesta a firiem (v %). */
    static final int RESERVE_INVESTED = 60;
    /** K poistke domu patrí poistenie splácania úveru; pri hypotéke ju banka vyžaduje. Stav z posledného týždňa, neukladá sa. */
    private transient long loanCover;
    private transient Map<String, Long> firmCover = new java.util.HashMap<>();

    /** Poistná suma jednej domácnosti: dom a jej priemerný úver. */
    long homeValue() { return npcValue() + loanCover; }

    public static final int REPAIR = 0, MONEY = 1, CHOICE = 2;

    /** Podmienky poisťovne; prirážky v % a základ v stotinách percenta z hodnoty za týždeň. */
    public static final class Terms {
        public int base = 25, wood = 20, dark = 15, lava = 40, water = 10, claim = 25, deductible = 10, payout = REPAIR;
        public boolean reinsured;

        /** Nastaviteľné čísla v poradí obrazovky. */
        public int get(int i) {
            return switch (i) { case 0 -> base; case 1 -> wood; case 2 -> dark; case 3 -> lava; case 4 -> water; case 5 -> claim; default -> deductible; };
        }

        public void set(int i, long value) {
            int v = (int) Math.max(0, Math.min(i == 0 ? 1_000 : i == 4 || i == 6 ? 50 : 300, value));
            switch (i) {
                case 0 -> base = Math.max(3, v);
                case 1 -> wood = v;
                case 2 -> dark = v;
                case 3 -> lava = v;
                case 4 -> water = v;
                case 5 -> claim = v;
                default -> deductible = v;
            }
        }
    }

    public static final class Insurer {
        public Terms terms = new Terms();
        /** NPC klienti (záznamy) a výsledok týždňa. */
        public int clients;
        /** Koľko z nich malo škodu posledný týždeň. */
        public int damaged;
        public long premiums;
        public long claims;
        public long lastPremiums;
        public long lastClaims;
        public List<Long> profits = new ArrayList<>();
    }

    public static final class Policy {
        public long id;
        public String owner = "";
        public String ownerName = "";
        public String insurer = CITY;
        public List<Zone> zones = new ArrayList<>();
        /** Podmienky platné pri podpise (zmena cenníka sa prejaví až v novej zmluve). */
        public Terms terms = new Terms();
        public int claimsPaid;
        public long day;
        public long starts;
        public long nextPay;
        public long unpaidSince = -1;

        public long value() { return zones.stream().mapToLong(z -> z.value).sum(); }
        public boolean covers(long today) { return today >= starts && unpaidSince < 0; }
    }

    public static final int NEW = 0, REPAIRING = 1, PAID = 2, REPAIRED = 3, REJECTED = 4;
    /** Príčina škody; {@code OWN} poisťovňa neplatí. */
    public static final int CREEPER = 0, FIRE = 1, LIGHTNING = 2, EXPLOSION = 3, PLAYER = 4, MOB = 5, OWN = 6;

    public static final class Claim {
        public long id;
        public long policy;
        public int zone;
        public int cause;
        public long day;
        public long value;
        public int status;
        /** Zničené bunky zóny a koľko z nich už stavbári vrátili. */
        public List<Integer> cells = new ArrayList<>();
        public int repaired;
        public long paid;
        public long deductible;
        /** Účet hráča, ktorý škodu spôsobil; poisťovňa ju od neho vymáha. */
        public String culprit = "";
        public long recovered;
        /** Páska okolo škody ({@code dim|x|y|z}). */
        public List<String> tape = new ArrayList<>();
    }

    public long nextId = 1;
    public Map<String, Insurer> insurers = new LinkedHashMap<>();
    public List<Policy> policies = new ArrayList<>();
    public List<Claim> claims = new ArrayList<>();
    /** Rozpísané obhliadky hráčov (časti domu, ktoré ešte nie sú v zmluve). */
    public Map<String, List<Zone>> drafts = new LinkedHashMap<>();
    /** Vyplatené škody hráča; prirážka ide s ním aj do novej zmluvy a raz za 28 dní o jednu klesne. */
    public Map<String, Integer> history = new LinkedHashMap<>();

    static void ensureAccounts(Ctx c) {
        c.ledger().openCreditAccount(CITY_ACCOUNT, "", "insurer.city", c.day());
        c.ledger().openCreditAccount(REINSURER, "", "insurer.re", c.day());
    }

    // ---------------------------------------------------------------- poisťovne

    public Insurer insurer(String id) { return insurers.computeIfAbsent(id, k -> new Insurer()); }

    public static boolean canInsure(Company co) { return co.type() == CompanyType.INSURANCE && co.licensed(); }

    /** Mestská a všetky činné poisťovne hráčov. */
    public List<String> available(Ctx c) {
        List<String> out = new ArrayList<>(List.of(CITY));
        for (Company co : c.companies().all()) if (canInsure(co)) out.add(co.id());
        return out;
    }

    public static String account(String insurer) { return insurer.equals(CITY) ? CITY_ACCOUNT : Company.accountId(insurer); }

    public long insured(String insurer) {
        long sum = insurers.containsKey(insurer) ? insurers.get(insurer).clients * homeValue() + (firmCover == null ? 0 : firmCover.getOrDefault(insurer, 0L)) : 0;
        for (Policy p : policies) if (p.insurer.equals(insurer)) sum += p.value();
        return sum;
    }

    /** Koľko majetku ešte poisťovňa smie poistiť. */
    public long room(Ctx c, String insurer) {
        return insurer.equals(CITY) ? Long.MAX_VALUE : Math.max(0, c.ledger().balance(account(insurer)) * LEVERAGE - insured(insurer));
    }

    public Result setTerm(Ctx c, String owner, String insurer, int index, long value) {
        Company co = c.companies().company(insurer).orElse(null);
        if (co == null || !canInsure(co) || !co.ownedBy(OwnerKind.PLAYER, owner)) return Result.no(Refusal.NOT_OWNER);
        Terms t = insurer(insurer).terms;
        if (index == 7) t.payout = (int) Math.max(0, Math.min(2, value));
        else if (index == 8) t.reinsured = value > 0;
        else if (index >= 0 && index < 7) t.set(index, value);
        else return Result.no(Refusal.NOT_FOUND);
        return Result.ok(0);
    }

    // ---------------------------------------------------------------- zmluva

    /** Prirážka spolu v %: každá časť domu prispieva podľa svojej hodnoty. */
    public static long surcharge(Terms t, List<Zone> zones, int claimsPaid) {
        long value = Math.max(1, zones.stream().mapToLong(z -> z.value).sum());
        long sum = 0;
        for (Zone z : zones) sum += z.value * ((z.wood ? t.wood : 0) + (z.dark ? t.dark : 0) + (z.lava ? t.lava : 0) - (z.water ? t.water : 0));
        return sum / value + (long) claimsPaid * t.claim;
    }

    public static long base(Terms t, List<Zone> zones) {
        return Math.max(1, zones.stream().mapToLong(z -> z.value).sum() * t.base / 10_000);
    }

    public static long premium(Terms t, List<Zone> zones, int claimsPaid) {
        return Math.max(1, base(t, zones) * Math.max(20, 100 + surcharge(t, zones, claimsPaid)) / 100);
    }

    public long premium(Policy p) { return premium(p.terms, p.zones, p.claimsPaid); }

    public Policy policy(long id) {
        for (Policy p : policies) if (p.id == id) return p;
        return null;
    }

    public List<Policy> of(String owner) { return policies.stream().filter(p -> p.owner.equals(owner)).toList(); }

    /** Nová zmluva zo zón obhliadky. Platí od nasledujúceho dňa, prvé poistné hneď. */
    public Result sign(Ctx c, String account, String owner, String ownerName, String insurer, List<Zone> zones) {
        if (zones.isEmpty()) return Result.no(Refusal.NO_ZONE);
        if (zones.size() > MAX_ZONES) return Result.no(Refusal.TOO_MANY);
        if (!available(c).contains(insurer)) return Result.no(Refusal.NOT_FOUND);
        for (Policy p : policies) for (Zone a : p.zones) for (Zone b : zones) if (a.overlaps(b)) return Result.no(Refusal.OVERLAP);
        for (int i = 0; i < zones.size(); i++) for (int j = 0; j < i; j++) if (zones.get(i).overlaps(zones.get(j))) return Result.no(Refusal.OVERLAP);
        long value = zones.stream().mapToLong(z -> z.value).sum();
        if (value <= 0) return Result.no(Refusal.NO_ZONE);
        if (value > room(c, insurer)) return Result.no(Refusal.INSURER_FULL);
        Policy p = new Policy();
        p.zones.addAll(zones);
        Terms t = insurer(insurer).terms;
        for (int i = 0; i < 7; i++) p.terms.set(i, t.get(i));
        p.terms.payout = t.payout;
        p.insurer = insurer;
        p.claimsPaid = history.getOrDefault(owner, 0);
        ensureAccounts(c);
        long premium = premium(p);
        if (!collect(c, p, account, premium)) return Result.no(Refusal.FUNDS);
        p.id = nextId++;
        p.owner = owner;
        p.ownerName = ownerName;
        p.day = c.day();
        p.starts = c.day() + 1;
        p.nextPay = c.day() + 7;
        policies.add(p);
        return Result.ok(premium);
    }

    /** Nová obhliadka po prestavbe: nahradí časť, s ktorou sa prekrýva. Vráti zmluvu, alebo {@code null}, ak sa nehodí. */
    public Policy resurvey(Ctx c, String owner, Zone zone) {
        for (Policy p : of(owner)) {
            for (int i = 0; i < p.zones.size(); i++) {
                Zone old = p.zones.get(i);
                if (!old.overlaps(zone)) continue;
                int at = i;
                boolean open = claims.stream().anyMatch(k -> k.policy == p.id && k.zone == at && (k.status == NEW || k.status == REPAIRING));
                boolean clash = policies.stream().flatMap(x -> x.zones.stream()).anyMatch(z -> z != old && z.overlaps(zone));
                if (open || clash || zone.value - old.value > room(c, p.insurer)) return null;
                p.zones.set(i, zone);
                claims.removeIf(k -> k.policy == p.id && k.zone == at); // vybavené škody patrili starej obhliadke
                return p;
            }
        }
        return null;
    }

    private boolean collect(Ctx c, Policy p, String account, long premium) {
        if (!c.pay(TxType.INSURANCE_PREMIUM, account, account(p.insurer), premium, "policy " + p.id)) return false;
        earned(c, p.insurer, premium, reinsured(c, p.insurer, account));
        return true;
    }

    /** Zaisťovňa sa nepodieľa na zmluve, kde si majiteľ poisťuje dom sám u seba: ani poistným, ani škodou. */
    private boolean reinsured(Ctx c, String insurer, String clientAccount) {
        return insurer(insurer).terms.reinsured
                && c.companies().company(insurer).filter(co -> !clientAccount.equals("player:" + co.owner())).isPresent();
    }

    private void earned(Ctx c, String insurer, long premium, boolean reinsured) {
        Insurer i = insurer(insurer);
        long own = premium;
        if (reinsured) {
            long part = premium * REINSURANCE_PCT / 100;
            if (c.pay(TxType.INSURANCE_PREMIUM, account(insurer), REINSURER, part, "reinsurance")) own -= part;
        }
        i.premiums += own;
    }

    public Result cancel(String owner, long id) {
        Policy p = policy(id);
        if (p == null || !p.owner.equals(owner)) return Result.no(Refusal.NOT_FOUND);
        if (claims.stream().anyMatch(k -> k.policy == id && k.status == REPAIRING)) return Result.no(Refusal.NOT_ALLOWED);
        policies.remove(p);
        claims.removeIf(k -> k.policy == id && k.status == NEW);
        return Result.ok(0);
    }

    /** Doplatenie zmeškaného poistného; krytie sa hneď obnoví. */
    public Result payOverdue(Ctx c, String account, String owner, long id) {
        Policy p = policy(id);
        if (p == null || !p.owner.equals(owner) || p.unpaidSince < 0) return Result.no(Refusal.NOT_FOUND);
        long premium = premium(p);
        if (!collect(c, p, account, premium)) return Result.no(Refusal.FUNDS);
        p.unpaidSince = -1;
        p.nextPay = c.day() + 7;
        return Result.ok(premium);
    }

    // ---------------------------------------------------------------- škody

    public Claim claim(long id) {
        for (Claim k : claims) if (k.id == id) return k;
        return null;
    }

    public List<Claim> claimsOf(long policy) { return claims.stream().filter(k -> k.policy == policy).toList(); }

    /** Zapíše zničené bloky; ďalšie škody z tej istej príčiny a dňa sa pridajú k nevybavenej udalosti. */
    public Claim damage(Ctx c, Policy p, int zone, int cause, String culprit, List<Integer> cells) {
        Zone z = p.zones.get(zone);
        List<Integer> fresh = new ArrayList<>();
        for (int cell : cells) if (z.insured(cell) && !fresh.contains(cell) && !broken(p, zone, cell)) fresh.add(cell);
        if (fresh.isEmpty()) return null;
        Claim k = claims.stream().filter(x -> x.policy == p.id && x.zone == zone && x.cause == cause && x.status == NEW && x.day == c.day()
                && x.culprit.equals(culprit)).findFirst().orElse(null);
        if (k == null) {
            k = new Claim();
            k.id = nextId++;
            k.policy = p.id;
            k.zone = zone;
            k.cause = cause;
            k.day = c.day();
            k.culprit = culprit;
            claims.add(k);
        }
        k.cells.addAll(fresh);
        for (int cell : fresh) k.value += z.priceOf(cell);
        return k;
    }

    /** Je bunka súčasťou neopravenej škody? */
    public boolean broken(Policy p, int zone, int cell) {
        for (Claim k : claims) {
            if (k.policy == p.id && k.zone == zone && (k.status == NEW || k.status == REPAIRING) && k.cells.indexOf(cell) >= (k.status == REPAIRING ? k.repaired : 0)) return true;
        }
        return false;
    }

    public static long deductible(Policy p, Claim k) { return Finance.ceil(k.value / 100 * p.terms.deductible, 100); }

    /** Celá hodnota škody v eurách. */
    public static long euros(Claim k) { return Math.max(1, k.value / 100); }

    /**
     * Klient škodu odsúhlasí. Oprava: klient zaplatí spoluúčasť, poisťovňa zvyšok, peniaze idú stavbárom a bloky sa
     * vrátia. Peniaze: poisťovňa pošle sumu bez spoluúčasti a zničené bloky vypadnú zo zmluvy.
     */
    public Result settle(Ctx c, String account, String owner, long claimId, boolean money) {
        Claim k = claim(claimId);
        Policy p = k == null ? null : policy(k.policy);
        if (p == null || !p.owner.equals(owner) || k.status != NEW) return Result.no(Refusal.NOT_FOUND);
        if (money ? p.terms.payout == REPAIR : p.terms.payout == MONEY) return Result.no(Refusal.NOT_ALLOWED);
        long total = euros(k);
        long own = Math.min(total, deductible(p, k));
        long cover = total - own;
        String from = account(p.insurer);
        Insurer i = insurer(p.insurer);
        boolean re = reinsured(c, p.insurer, account);
        if (!p.insurer.equals(CITY) && c.ledger().balance(from) + (re ? cover * REINSURANCE_PCT / 100 : 0) < cover) return Result.no(Refusal.INSURER_FUNDS);
        String builders = money ? null : builders(c);
        if (!money && !c.pay(TxType.INSURANCE_CLAIM, account, builders, own, "claim " + k.id)) return Result.no(Refusal.FUNDS);
        long net = cover;
        if (re) {
            long part = cover * REINSURANCE_PCT / 100;
            if (c.pay(TxType.INSURANCE_CLAIM, REINSURER, from, part, "reinsurance")) net -= part;
        }
        if (cover > 0) c.pay(TxType.INSURANCE_CLAIM, from, money ? account : builders, cover, "claim " + k.id);
        i.claims += net;
        k.paid = cover;
        k.deductible = own;
        p.claimsPaid++;
        history.merge(owner, 1, Integer::sum);
        if (money) {
            k.status = PAID;
            Zone z = p.zones.get(k.zone);
            for (int cell : k.cells) z.exclude(cell);
        } else {
            k.status = REPAIRING;
            java.util.Collections.sort(k.cells); // stavbári idú zdola hore
        }
        if (!k.culprit.isEmpty() && c.ledger().hasAccount(k.culprit)) {
            long back = Math.min(cover, Math.max(0, c.ledger().balance(k.culprit)));
            if (back > 0 && c.pay(TxType.INSURANCE_CLAIM, k.culprit, from, back, "recourse " + k.id)) {
                k.recovered = back;
                i.claims -= back;
            }
        }
        return Result.ok(cover);
    }

    /** Stavbári: NPC firma v bývaní; keď žiadna nie je, robotníci z domácností. */
    private static String builders(Ctx c) {
        for (NpcFirm f : c.npc().activeFirms()) if (f.sector() == Sector.HOUSING && c.ledger().hasAccount(f.accountId())) return f.accountId();
        // V prvý deň sveta mesto ešte účty nemá; domácnosť, ktorá opravu urobí, ho dostane hneď.
        HouseholdGroup g = c.npc().groups().getFirst();
        c.ledger().openAccount(g.accountId(), sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), c.day());
        return g.accountId();
    }

    // ---------------------------------------------------------------- denná dávka

    void onNewDay(Ctx c) {
        ensureAccounts(c);
        for (Policy p : List.copyOf(policies)) {
            Company co = p.insurer.equals(CITY) ? null : c.companies().company(p.insurer).orElse(null);
            if (!p.insurer.equals(CITY) && (co == null || !canInsure(co))) { // zatvorená poisťovňa: zmluvu preberie mestská
                p.insurer = CITY;
            }
            if (c.day() < p.nextPay) continue;
            long premium = premium(p);
            if (collect(c, p, "player:" + p.owner, premium)) {
                p.unpaidSince = -1;
                p.nextPay += 7;
            } else if (p.unpaidSince < 0) {
                p.unpaidSince = c.day();
            } else if (c.day() - p.unpaidSince >= 7 && claims.stream().noneMatch(k -> k.policy == p.id && k.status == REPAIRING)) {
                policies.remove(p);
                claims.removeIf(k -> k.policy == p.id);
            }
        }
        claims.removeIf(k -> k.status >= PAID && k.day + 28 <= c.day());
        insurers.keySet().removeIf(id -> !id.equals(CITY) && c.companies().company(id).filter(InsuranceBook::canInsure).isEmpty());
        if (c.day() % 28 == 0) {
            for (Policy p : policies) p.claimsPaid = Math.max(0, p.claimsPaid - 1);
            history.replaceAll((k, n) -> n - 1);
            history.values().removeIf(n -> n <= 0);
        }
        if (c.day() % 7 != 0) return;
        for (String id : available(c)) insurer(id); // nová poisťovňa získava klientov, aj keď do nej majiteľ ešte neprišiel
        for (Map.Entry<String, Insurer> x : insurers.entrySet()) {
            Insurer i = x.getValue();
            if (!x.getKey().equals(CITY)) npcClients(c, x.getKey(), i);
            i.profits.add(i.premiums - i.claims);
            while (i.profits.size() > 8) i.profits.removeFirst();
            i.lastPremiums = i.premiums;
            i.lastClaims = i.claims;
            i.premiums = i.claims = 0;
        }
    }

    /** Pomer ceny hráčovej a mestskej poisťovne pre bežný dom (1 = rovnako drahá). */
    static double relativePrice(Terms t) {
        double risk = (t.wood * 0.5 + t.dark * 0.4 + t.lava * 0.1 - t.water * 0.3) / 100;
        return t.base / 25.0 * (1 + risk) / 1.17 * (1 + (t.deductible - 10) / 100.0);
    }

    /** Podcenené prirážky pritiahnu domy, ktoré inde stoja viac. */
    static double badRisks(Terms t) {
        return 1 + Math.max(0, 20 - t.wood) / 60.0 + Math.max(0, 15 - t.dark) / 40.0 + Math.max(0, 40 - t.lava) / 80.0 + Math.max(0, 25 - t.claim) / 100.0;
    }

    private void npcClients(Ctx c, String id, Insurer i) {
        double price = Math.max(0.2, relativePrice(i.terms));
        // Silnej poisťovni ľudia veria viac: záujem rastie s jej majetkom, strop je len počet domácností mesta.
        long homes = 0;
        for (HouseholdGroup g : c.npc().groups()) homes += g.households();
        double strength = Math.sqrt(Math.max(1, c.ledger().balance(account(id)) / (double) sk.realms.economy.core.PriceLevel.live(STRONG)));
        long debt = 0;
        for (HouseholdGroup g : c.npc().groups()) debt += g.loanTotal();
        loanCover = homes <= 0 ? 0 : debt / homes;
        if (firmCover == null) firmCover = new java.util.HashMap<>();
        long value = homeValue();
        // Kto má hypotéku, poistku potrebuje: záujem je dvojnásobný oproti mestu bez úverov.
        int base = debt > 0 ? 120 : 60;
        // Poisťovni majiteľa s výsadným menom ľudia veria najviac v meste.
        if (sk.realms.economy.api.Prestige.financeFirm(id)) base = base * sk.realms.economy.api.Prestige.INSURER_PCT / 100;
        int target = (int) Math.max(0, Math.min(homes, Math.round(base / (price * price) * strength)));
        int room = (int) Math.min(homes, Math.max(0, c.ledger().balance(account(id)) * LEVERAGE - insured(id)) / Math.max(1, value));
        int step = Math.max(3, i.clients / 10);
        i.clients = Math.max(0, i.clients + Math.max(-step, Math.min(Math.min(step, room), target - i.clients)));
        i.damaged = 0;
        reserveYield(c, id);
        if (i.clients == 0) {
            firmCover.remove(id);
            return;
        }
        List<HouseholdGroup> groups = c.npc().groups();
        double rate = i.terms.base / 10_000.0 * (1 + (i.terms.wood * 0.5 + i.terms.dark * 0.4 + i.terms.lava * 0.1 - i.terms.water * 0.3) / 100);
        long each = Math.max(1, Math.round(value * rate));
        int paying = 0;
        for (int n = 0; n < i.clients; n++) {
            HouseholdGroup g = groups.get(n % groups.size());
            if (!c.pay(TxType.INSURANCE_PREMIUM, g.accountId(), account(id), each, "npc policy")) continue;
            earned(c, id, each, i.terms.reinsured);
            paying++;
        }
        for (int n = 0; n < paying; n++) {
            if (c.random().nextDouble() >= 0.0075 * badRisks(i.terms)) continue;
            long damage = Math.round(value * (0.05 + c.random().nextDouble() * 0.3) * (100 - i.terms.deductible) / 100);
            claim(c, id, i, groups.get(n % groups.size()).accountId(), damage);
        }
        // Firmy mesta: poisťovňa, ktorú má veľa domácností, poisťuje rovnaký podiel majetku firiem.
        double share = homes <= 0 ? 0 : i.clients / (double) homes;
        long covered = 0;
        for (sk.realms.economy.npc.NpcFirm f : c.npc().activeFirms()) {
            long sum = Math.round(f.workers() * sk.realms.economy.core.PriceLevel.live(FIRM_VALUE) * share);
            long premium = Math.round(sum * rate);
            if (sum <= 0 || premium <= 0 || !c.pay(TxType.INSURANCE_PREMIUM, f.accountId(), account(id), premium, "npc firm policy")) continue;
            earned(c, id, premium, i.terms.reinsured);
            covered += sum;
            if (c.random().nextDouble() >= 0.0075 * badRisks(i.terms)) continue;
            claim(c, id, i, f.accountId(), Math.round(sum * (0.05 + c.random().nextDouble() * 0.3) * (100 - i.terms.deductible) / 100));
        }
        firmCover.put(id, covered);
    }

    private void claim(Ctx c, String id, Insurer i, String to, long damage) {
        long net = damage;
        if (i.terms.reinsured && c.pay(TxType.INSURANCE_CLAIM, REINSURER, account(id), damage * REINSURANCE_PCT / 100, "reinsurance")) net -= damage * REINSURANCE_PCT / 100;
        long pay = Math.min(damage, Math.max(0, c.ledger().balance(account(id))));
        c.pay(TxType.INSURANCE_CLAIM, account(id), to, pay, "npc claim");
        i.claims += net;
        i.damaged++;
    }

    /** Rezervy pracujú: časť peňazí poisťovne nesie výnos dlhopisového fondu mesta za posledných 7 dní (aj stratu). */
    private void reserveYield(Ctx c, String id) {
        sk.realms.economy.invest.Fund bond = c.invest() == null ? null : c.invest().funds.get("city_bond");
        if (bond == null || bond.history.size() < 8) return;
        long now = bond.history.getLast(), before = bond.history.get(bond.history.size() - 8);
        long amount = Math.round(c.ledger().balance(account(id)) * (RESERVE_INVESTED / 100.0) * (now - before) / (double) Math.max(1, before));
        if (amount > 0) c.pay(TxType.INTEREST, sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT, account(id), amount, "reserves");
        else if (amount < 0) c.pay(TxType.INTEREST, account(id), sk.realms.economy.invest.InvestMarket.MARKET_ACCOUNT, -amount, "reserves");
    }
}
