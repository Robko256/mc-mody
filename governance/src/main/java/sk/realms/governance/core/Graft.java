package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;

/**
 * Korupcia a legálny lobing (docs/governance/07). Podvod sa vždy oplatí hneď a trest príde neskôr: dôkazy pribúdajú každý deň,
 * rýchlejšie pri nezávislom vyšetrovaní, slobodnej tlači a dobre platených strážach. Peniaze sa len presúvajú.
 */
public final class Graft {
    /** Od koľkých % dôkazov píšu noviny; koľko % zisku stojí zametanie a priznanie; koľkokrát sa dá zametať. */
    public static final int RUMOUR = 40, COVER_COST = 20, CONFESS_COST = 120, CLAIM = 150, COVERS = 3, COVERED = 40;
    /** Kto je takto poctivý, úplatok nevezme nikdy; od {@link #WARY} časť oslovených zanechá dôkaz. */
    public static final int HONEST = 85, WARY = 55;
    public static final int BAN = 28, KEEP = 60, PROBE_WAIT = 7, PROBE = 25, SKIM_LIMIT = 20;
    public static final int[] MARKUPS = {0, 25, 50, 100};
    private static final int LOBBY_MAX = 18;

    private Graft() {
    }

    // ------------------------------------------------------------------ lobing

    /** O koľko bodov lobing posunie každý hlas; ďalšie peniaze pomáhajú stále menej. Verejný register ho oslabí na polovicu. */
    public static int lobby(State s, Motion m) { return points(s, m.lobbyFor) - points(s, m.lobbyAgainst); }

    public static int points(State s, long paid) {
        int p = (int) Math.min(LOBBY_MAX, Math.round(6 * Math.log(1 + (double) paid / PriceLevel.live(500))));
        return s.law(Law.LOBBY) == 1 ? p / 2 : s.law(Law.LOBBY) == 2 ? 0 : p;
    }

    static Realm.Refusal lobby(State s, Fiscal.Env e, UUID by, int motion, boolean yes, long amount) {
        Motion m = s.motion(motion);
        Citizen c = s.citizens.get(by);
        if (c == null) return Realm.Refusal.NOT_CITIZEN;
        if (m == null || m.status != Motion.Status.OPEN) return Realm.Refusal.NOT_FOUND;
        if (s.law(Law.LOBBY) == 2) return Realm.Refusal.LAW_FORBIDS;
        if (amount <= 0) return Realm.Refusal.AMOUNT;
        if (!pay(e, TxType.TRANSFER, "player:" + by, home(e, HouseholdClass.MIDDLE), amount, "lobby")) return Realm.Refusal.MONEY;
        if (yes) m.lobbyFor += amount;
        else m.lobbyAgainst += amount;
        if (s.law(Law.LOBBY) == 1) s.record(e.day(), "lobby", c.name, Long.toString(amount));
        return Realm.Refusal.NONE;
    }

    // ------------------------------------------------------------------ úplatky

    /** Cena jedného človeka: čím poctivejší, tým drahší. */
    public static long price(Person p) { return PriceLevel.live(300 + 12L * p.honesty); }

    /** Koho sa dá pri návrhu kúpiť, od najlacnejšieho. O referende rozhodujú stovky ľudí, tam úplatky nefungujú. */
    public static List<Person> buyable(State s, Motion m) {
        if (m.status != Motion.Status.OPEN || m.holder == Holder.PEOPLE) return List.of();
        return Voting.voters(s, m.holder).stream().filter(p -> p.player == null && p.honesty < HONEST).sorted(Comparator.comparingInt(p -> p.honesty)).toList();
    }

    public static long price(State s, Motion m, int votes) { return buyable(s, m).stream().limit(votes).mapToLong(Graft::price).sum(); }

    static Realm.Refusal bribe(State s, Fiscal.Env e, UUID by, int motion, boolean yes, int votes) {
        Motion m = s.motion(motion);
        Citizen c = s.citizens.get(by);
        if (c == null || m == null || !m.bought.isEmpty()) return m != null && !m.bought.isEmpty() ? Realm.Refusal.SAME : Realm.Refusal.NOT_FOUND;
        List<Person> all = buyable(s, m);
        if (votes <= 0 || votes > all.size()) return Realm.Refusal.UNBOUGHT;
        List<Person> heads = all.subList(0, votes);
        long cost = heads.stream().mapToLong(Graft::price).sum();
        if (!pay(e, TxType.BRIBE, "player:" + by, home(e, HouseholdClass.RICH), cost, "bribe")) return Realm.Refusal.MONEY;
        for (Person p : heads) m.bought.put(p.name, yes);
        Deal d = open(s, Deal.Kind.BRIBE, by, c.name, cost, cost, e.day());
        d.account = "player:" + by;
        d.with = m.holder == Holder.GOVERNMENT ? heads.getFirst().name : "";
        heads.forEach(p -> d.heads.add(p.name));
        d.evidence = trail(heads);
        return Realm.Refusal.NONE;
    }

    /** Čím viac ľudí o veci vie a čím sú poctivejší, tým viac dôkazov ostane hneď. */
    public static int trail(List<Person> heads) { return Math.min(60, heads.size() + heads.stream().mapToInt(p -> Math.max(0, p.honesty - WARY) / 3).sum()); }

    public static long judgePrice(Person judge) { return PriceLevel.live(1_000 + 40L * judge.honesty); }

    /** Úplatok sudcovi: len vo vlastnom spore. Poctivý sudca ho ohlási. */
    static Realm.Refusal bribeJudge(State s, Fiscal.Env e, UUID by, int suit) {
        Suit x = s.suits.stream().filter(o -> o.id == suit && o.status == Suit.Status.OPEN).findFirst().orElse(null);
        Citizen c = s.citizens.get(by);
        String me = by.toString();
        if (c == null || x == null || s.judge == null || s.judge.player != null || !x.plaintiffId.equals(me) && !x.defendantId.equals(me)) return Realm.Refusal.NOT_FOUND;
        if (x.lean != 0) return Realm.Refusal.SAME;
        long cost = judgePrice(s.judge);
        if (s.judge.honesty >= HONEST) {
            Deal d = open(s, Deal.Kind.JUDGE, by, c.name, 0, cost, e.day());
            d.account = "player:" + by;
            d.evidence = 70;
            return Realm.Refusal.HONEST;
        }
        if (!pay(e, TxType.BRIBE, "player:" + by, home(e, HouseholdClass.RICH), cost, "bribe")) return Realm.Refusal.MONEY;
        x.lean = x.plaintiffId.equals(me) ? 45 : -45;
        Deal d = open(s, Deal.Kind.JUDGE, by, c.name, cost, Math.max(cost, x.claim), e.day());
        d.account = "player:" + by;
        d.with = s.judge.name;
        d.evidence = trail(List.of(s.judge));
        return Realm.Refusal.NONE;
    }

    // ------------------------------------------------------------------ štátne peniaze

    /** Zákazka pre vlastnú firmu. Skutočná práca sa zaplatí ľuďom, prirážka ostane firme. */
    static Realm.Refusal contract(State s, Fiscal.Env e, UUID by, String company, long worth, int markup) {
        if (!by.equals(Realm.decidingPlayer(s, Realm.decider(s, Power.BUDGET)))) return Realm.Refusal.NOT_HEAD;
        Company firm = e.companies().company(company).filter(x -> x.active() && x.owner().equals(by.toString()) && e.playerCompany(x.accountId()) != null).orElse(null);
        boolean known = java.util.Arrays.stream(MARKUPS).anyMatch(v -> v == markup);
        if (firm == null || !known) return Realm.Refusal.NOT_FOUND;
        long bill = worth + worth * markup / 100, work = worth * 9 / 10;
        if (worth < 100 || bill > e.balance(s.account())) return Realm.Refusal.AMOUNT;
        if (!pay(e, TxType.STATE_SPENDING, s.account(), firm.accountId(), bill, "contract")) return Realm.Refusal.AMOUNT;
        pay(e, TxType.STATE_SPENDING, firm.accountId(), home(e, HouseholdClass.MIDDLE), work, "contract");
        // Ľudia cítia len prácu, nie prirážku.
        Fiscal.today(s, e.day()).out[Spend.WORKS.ordinal()] += worth;
        Fiscal.today(s, e.day()).lost += bill - worth;
        s.record(e.day(), "contract", firm.name(), Long.toString(bill));
        Deal d = open(s, Deal.Kind.CONTRACT, by, name(s, by), bill, bill - work, e.day());
        d.account = firm.accountId();
        d.with = firm.name();
        d.evidence = markup / 10;
        d.ruler = true;
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal skim(State s, Fiscal.Env e, UUID by, long amount) {
        if (!s.isHead(by) && !s.chancellorIs(by)) return Realm.Refusal.NOT_HEAD;
        if (amount <= 0 || amount > e.balance(s.account()) * SKIM_LIMIT / 100) return Realm.Refusal.AMOUNT;
        if (!pay(e, TxType.STATE_SPENDING, s.account(), "player:" + by, amount, "office")) return Realm.Refusal.MONEY;
        Fiscal.today(s, e.day()).lost += amount;
        Deal d = open(s, Deal.Kind.SKIM, by, name(s, by), amount, amount, e.day());
        d.account = "player:" + by;
        d.ruler = true;
        return Realm.Refusal.NONE;
    }

    private static Deal open(State s, Deal.Kind kind, @Nullable UUID by, String name, long amount, long gain, long day) {
        Deal d = new Deal();
        d.id = s.nextDeal++;
        d.kind = kind;
        d.by = name;
        d.byId = by == null ? "" : by.toString();
        d.amount = amount;
        d.gain = gain;
        d.day = day;
        d.ruler = by == null || s.isHead(by) || s.chancellorIs(by);
        s.deals.add(d);
        if (s.deals.size() > KEEP) s.deals.stream().filter(o -> !o.active() && o.status != Deal.Status.CHARGED).findFirst().ifPresent(s.deals::remove);
        return d;
    }

    /** Hráč kryje skupinu podsvetia; zisk pribúda s každým podielom. */
    static Deal gang(State s, UUID by, String name, String gang, long paid, long day) {
        Deal d = open(s, Deal.Kind.GANG, by, name, paid, paid, day);
        d.account = "player:" + by;
        d.with = gang;
        return d;
    }

    /** Zneužitie tajnej služby; peniaze boli štátne, vracia ich ten, kto rozkaz dal. */
    static void smear(State s, Agency a, long cost, int evidence, long day) {
        Deal d = open(s, Deal.Kind.SMEAR, UUID.fromString(a.byId), a.by, cost, cost, day);
        d.account = "player:" + a.byId;
        d.evidence = evidence;
        d.ruler = true;
    }

    /** Špinavý zásah do volieb. */
    static void election(State s, UUID by, Canvass.Move move, String party, long cost, int evidence, long day) {
        Deal d = open(s, move == Canvass.Move.SMEAR ? Deal.Kind.SMEAR : move == Canvass.Move.BUY ? Deal.Kind.VOTES : Deal.Kind.RIG, by, name(s, by), cost, cost, day);
        d.account = "player:" + by;
        d.with = party;
        d.evidence = evidence;
    }

    // ------------------------------------------------------------------ zametanie, priznanie, vyšetrovanie

    public static long coverCost(Deal d) { return Math.max(PriceLevel.live(200), d.gain * COVER_COST / 100); }

    public static long confessCost(Deal d) { return d.gain * CONFESS_COST / 100; }

    static Realm.Refusal cover(State s, Fiscal.Env e, UUID by, int id) {
        Deal d = own(s, by, id);
        if (d == null) return Realm.Refusal.NOT_FOUND;
        if (d.covers >= COVERS) return Realm.Refusal.UNBOUGHT;
        if (!pay(e, TxType.BRIBE, "player:" + by, home(e, HouseholdClass.RICH), coverCost(d), "cover")) return Realm.Refusal.MONEY;
        d.covers++;
        d.evidence = Math.max(0, d.evidence - COVERED);
        if (d.evidence < RUMOUR) d.status = Deal.Status.HIDDEN;
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal confess(State s, Fiscal.Env e, UUID by, int id) {
        Deal d = own(s, by, id);
        if (d == null) return Realm.Refusal.NOT_FOUND;
        if (!pay(e, TxType.FINE, "player:" + by, s.account(), confessCost(d), "confession")) return Realm.Refusal.MONEY;
        Fiscal.today(s, e.day()).other += confessCost(d);
        d.status = Deal.Status.CONFESSED;
        s.scandal += 3;
        s.record(e.day(), "confessed", d.by);
        return Realm.Refusal.NONE;
    }

    private static @Nullable Deal own(State s, UUID by, int id) {
        return s.deals.stream().filter(o -> o.id == id && o.active() && o.byId.equals(by.toString())).findFirst().orElse(null);
    }

    public static long probeCost() { return PriceLevel.live(600); }

    /** Vyšetrovateľ, ktorého si zaplatí občan: každému cudziemu obchodu pribudnú dôkazy. */
    static Realm.Refusal probe(State s, Fiscal.Env e, UUID by) {
        Citizen c = s.citizens.get(by);
        if (c == null || !c.citizen()) return Realm.Refusal.NOT_CITIZEN;
        if (c.probe > 0 && e.day() - c.probe < PROBE_WAIT) return Realm.Refusal.TOO_SOON;
        if (!pay(e, TxType.TRANSFER, "player:" + by, home(e, HouseholdClass.MIDDLE), probeCost(), "probe")) return Realm.Refusal.MONEY;
        c.probe = e.day();
        List<Deal> found = s.deals.stream().filter(d -> d.active() && !d.byId.equals(by.toString())).toList();
        found.forEach(d -> d.evidence += PROBE);
        c.probed = found.size();
        return found.isEmpty() ? Realm.Refusal.CLEAN : Realm.Refusal.NONE;
    }

    /** Koľko % dôkazov pribudne za deň. */
    public static double rate(State s, Deal d) {
        double watch = switch (s.law(Law.WATCH)) {
            case 0 -> 1.4;
            // Vyšetrovateľ pod vládou si vládu nevšíma, ostatných áno.
            case 1 -> d.ruler ? .4 : 1.4;
            default -> .4;
        };
        double press = s.law(Law.PRESS) == 0 ? 1.25 : s.law(Law.PRESS) == 1 ? 1 : d.ruler ? .5 : .9;
        double size = 1 + Math.min(1.5, d.gain / (double) PriceLevel.live(40_000));
        return d.kind.rate * watch * press * size * (.8 + Fiscal.guard(s) / 50.0) * (1 + d.covers * .35);
    }

    /** O koľko dní pri dnešných pravidlách príde vec na súd. */
    public static int daysLeft(State s, Deal d) { return (int) Math.ceil(Math.max(0, 100 - d.evidence) / Math.max(.05, rate(s, d))); }

    // ------------------------------------------------------------------ deň

    static void day(State s, Fiscal.Env e, Random r, List<Realm.News> news) {
        for (Deal d : List.copyOf(s.deals)) {
            if (!d.active()) continue;
            d.evidence += rate(s, d) * (.6 + r.nextDouble() * .8);
            if (d.evidence >= 100) charge(s, e, d, news);
            else if (d.evidence >= RUMOUR && d.status == Deal.Status.HIDDEN) {
                d.status = Deal.Status.RUMOUR;
                if (d.ruler) s.scandal += 4;
                news.add(new Realm.News("state_rumour", d.by, 0, !d.ruler));
                if (s.law(Law.PRESS) < 2 || !d.ruler) s.record(e.day(), "rumour", d.by);
            }
        }
        // Nepoctivý kancelár NPC si raz za čas vezme zo štátneho.
        Person c = s.chancellor;
        long has = e.balance(s.account());
        if (c != null && c.player == null && c.honesty < 50 && has > PriceLevel.live(2_000) && r.nextInt(700) < 50 - c.honesty + 10) {
            String to = home(e, HouseholdClass.RICH);
            long take = Math.min(PriceLevel.live(30_000), has * (3 + r.nextInt(6)) / 100);
            if (pay(e, TxType.STATE_SPENDING, s.account(), to, take, "office")) {
                Fiscal.today(s, e.day()).lost += take;
                open(s, Deal.Kind.SKIM, null, c.name, take, take, e.day()).account = to;
            }
        }
    }

    private static void charge(State s, Fiscal.Env e, Deal d, List<Realm.News> news) {
        d.status = Deal.Status.CHARGED;
        d.suit = Court.accuse(s, d, e.day()).id;
        if (d.ruler) s.scandal += 5;
        s.record(e.day(), "charged", d.by);
        news.add(new Realm.News("state_charged", d.by, 0, !d.ruler));
    }

    /** Po rozsudku: tresty okrem peňazí. Vráti, či tým padla vláda. */
    static boolean settle(State s, Random r, long day, List<Realm.News> news) {
        boolean falls = false;
        for (Deal d : s.deals) {
            if (d.status != Deal.Status.CHARGED) continue;
            Suit x = s.suits.stream().filter(o -> o.id == d.suit).findFirst().orElse(null);
            if (x != null && x.status == Suit.Status.OPEN) continue;
            if (x == null || x.status == Suit.Status.DISMISSED) {
                d.status = Deal.Status.CLEARED;
                s.record(day, "cleared", d.by);
                continue;
            }
            d.status = Deal.Status.PUNISHED;
            s.record(day, d.byId.isEmpty() ? "jailed" : "guilty", d.by);
            news.add(new Realm.News("state_guilty", d.by, 0, true));
            if (d.ruler) s.scandal += 6;
            if (s.chancellor != null && (s.chancellor.name.equals(d.by) || s.chancellor.name.equals(d.with))) falls = true;
            if (!d.byId.isEmpty()) {
                UUID id = UUID.fromString(d.byId);
                Citizen c = s.citizens.get(id);
                if (c != null) c.officeBan = Math.max(c.officeBan, day + BAN);
                // Podľa pravidiel príde hlava štátu o úrad v nových voľbách; suverén ostáva, ale ľudia mu to nezabudnú.
                if (s.isHead(id)) {
                    s.scandal += 8;
                    if (s.headContested() && s.electionDay > day + Realm.WEEK) {
                        s.electionDay = day + Realm.WEEK;
                        s.record(day, "early");
                    }
                }
            }
            // Ukradnuté voľby sa opakujú.
            if ((d.kind == Deal.Kind.VOTES || d.kind == Deal.Kind.RIG) && s.constitution.elected() && s.councilSince >= d.day && s.electionDay > day + Realm.WEEK) {
                s.electionDay = day + Realm.WEEK;
                s.record(day, "stolen", d.with);
            }
            // Kto vzal peniaze, príde o kreslo; sudcu nahradí ďalší uchádzač.
            for (int i = 0; i < s.council.size(); i++) {
                Person p = s.council.get(i);
                if (!d.heads.contains(p.name) || p.player != null) continue;
                Party party = s.party(p.party);
                s.council.set(i, party == null ? Person.seated(r, s.constitution.seating, day) : Person.member(r, party, day));
            }
            if (d.kind == Deal.Kind.JUDGE && s.judge != null && s.judge.name.equals(d.with)) {
                s.judge = s.judges.isEmpty() ? null : s.judges.removeFirst();
                if (s.judge != null) s.judge.since = day;
            }
        }
        return falls;
    }

    // ------------------------------------------------------------------ pomocné

    private static String name(State s, UUID by) {
        Citizen c = s.citizens.get(by);
        return s.isHead(by) ? s.headName : c == null ? "" : c.name;
    }

    /** Ľudia v meste, ku ktorým peniaze prejdú; v ekonomike tak ostanú. */
    static String home(Fiscal.Env e, HouseholdClass c) {
        return e.npc().groupsOf(c).stream().map(HouseholdGroup::accountId).filter(e.ledger()::hasAccount).findFirst().orElse(sk.realms.economy.core.Ledger.TREASURY);
    }

    static boolean pay(Fiscal.Env e, TxType type, String from, String to, long amount, String memo) {
        return amount > 0 && e.balance(from) >= amount && e.pay(type, new ArrayList<>(List.of(new Leg(from, to, amount))), memo);
    }
}
