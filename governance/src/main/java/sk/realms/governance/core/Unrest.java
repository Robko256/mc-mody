package sk.realms.governance.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;

/**
 * Napätie v štáte a krízy, ktoré z neho vzídu: štrajk, protest, povstanie a prevrat (docs/governance/09). Kríza vždy povie, čo ju vyvolalo
 * a čo žiada; štát môže ustúpiť, vyjednávať, zaplatiť alebo zasiahnuť.
 */
public final class Unrest {
    /** Od akého napätia môže kríza vzniknúť, od akého je z nej povstanie a koľko dní medzi krízami býva pokoj. */
    public static final int CRISIS = 45, REVOLT = 75, REST = 7, REVOLT_DAYS = 7, READY = 70;
    /** Koľko % sily štrajku chýba vo výrobe. */
    public static final int STOP = 45;
    private static final int KEEP = 12, LOOT = 20;

    private Unrest() {
    }

    public static @Nullable Crisis open(State s) { return s.crises.isEmpty() || !s.crises.getLast().open() ? null : s.crises.getLast(); }

    /** O koľko % štrajk zníži výrobu firiem. */
    public static int stopped(State s) {
        Crisis c = open(s);
        return c == null || c.kind == Crisis.Kind.COUP || c.kind == Crisis.Kind.PROTEST ? 0 : c.strength * STOP / 100;
    }

    // ------------------------------------------------------------------ odhady pre okno

    public static long payCost(State s, Crisis c) { return Math.max(100, PriceLevel.live(Math.max(200, s.population) * (long) c.strength / 10)); }

    /** Šanca zásahu stráží v %. */
    public static int crushChance(State s, Crisis c) { return Politics.clamp(58 + 2 * Fiscal.guard(s) + Agents.level(s) / 5 - c.strength * 7 / 10, 5, 92); }

    public static int talkChance(State s, Crisis c) {
        Person p = s.chancellor != null ? s.chancellor : Politics.headAs(s);
        return Politics.clamp(30 + p.skill / 2 + (s.mood - 50) / 2 - c.strength / 4, 10, 90);
    }

    /** Čo stojí proti prevratu, v %. */
    public static int defence(State s) {
        int loyal = s.houses.stream().mapToInt(h -> (h.loyalty - 50) * h.prestige / 400).sum();
        return Politics.clamp(26 + Fiscal.guard(s) + Agents.level(s) / 5 + s.mood / 4 + loyal, 10, 95);
    }

    // ------------------------------------------------------------------ odpovede štátu

    /** Krízu rieši hlava štátu alebo kancelár. */
    static boolean rules(State s, UUID who) { return s.isHead(who) || s.chancellorIs(who); }

    static Realm.Refusal talk(State s, UUID who, long day, List<Realm.News> news) {
        Crisis c = open(s);
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (c == null || c.kind == Crisis.Kind.COUP) return Realm.Refusal.NOT_FOUND;
        if (c.talked >= 0 && day - c.talked < 3) return Realm.Refusal.TOO_SOON;
        c.talked = day;
        boolean ok = dice(s, day, 31) < talkChance(s, c);
        weaken(s, c, ok ? 22 : -4, day, news);
        s.record(day, ok ? "crisis.talk" : "crisis.talk.no");
        return ok ? Realm.Refusal.NONE : Realm.Refusal.FAILED;
    }

    static Realm.Refusal pay(State s, UUID who, Fiscal.Env e, List<Realm.News> news) {
        Crisis c = open(s);
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (c == null || c.kind == Crisis.Kind.COUP) return Realm.Refusal.NOT_FOUND;
        if (c.paid >= 0 && e.day() - c.paid < 3) return Realm.Refusal.TOO_SOON;
        long cost = payCost(s, c);
        if (cost > e.balance(s.account()) || Fiscal.give(s, e, Fiscal.today(s, e.day()), Spend.WELFARE, cost) <= 0) return Realm.Refusal.MONEY;
        c.paid = e.day();
        s.record(e.day(), "crisis.pay", Long.toString(cost));
        weaken(s, c, 35, e.day(), news);
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal crush(State s, UUID who, long day, List<Realm.News> news) {
        Crisis c = open(s);
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (c == null) return Realm.Refusal.NOT_FOUND;
        if (c.crushed == day) return Realm.Refusal.TOO_SOON;
        return strike(s, c, day, news) ? Realm.Refusal.NONE : Realm.Refusal.FAILED;
    }

    private static boolean strike(State s, Crisis c, long day, List<Realm.News> news) {
        c.crushed = day;
        boolean ok = dice(s, day, 57) < crushChance(s, c);
        s.distrust = Math.min(30, s.distrust + (c.kind == Crisis.Kind.COUP ? 0 : 8));
        s.record(day, ok ? "crisis.crush" : "crisis.crush.no");
        if (ok) {
            finish(s, c, Crisis.Status.CRUSHED, day, news);
            punish(s, c, day);
        } else c.strength = Math.min(100, c.strength + 15);
        return ok;
    }

    private static void weaken(State s, Crisis c, int by, long day, List<Realm.News> news) {
        c.strength = Politics.clamp(c.strength - by, 0, 100);
        if (c.strength <= 15) finish(s, c, Crisis.Status.SETTLED, day, news);
    }

    static void finish(State s, Crisis c, Crisis.Status how, long day, List<Realm.News> news) {
        c.status = how;
        c.ended = day;
        s.unrest = Math.max(10, s.unrest - (how == Crisis.Status.SETTLED ? 30 : how == Crisis.Status.CRUSHED ? 18 : 10));
        s.record(day, "crisis.end." + how.name().toLowerCase(java.util.Locale.ROOT));
        news.add(new Realm.News("state_calm", c.leader, 0, true));
    }

    /** Neúspešný prevrat: hráč príde o úrady, rod o prestíž. */
    private static void punish(State s, Crisis c, long day) {
        if (c.kind != Crisis.Kind.COUP) return;
        outlaw(s, c.leader, c.leaderId, c.house, day);
    }

    static void outlaw(State s, String leader, String id, int house, long day) {
        if (!id.isEmpty() && s.citizens.get(UUID.fromString(id)) != null) {
            Citizen x = s.citizens.get(UUID.fromString(id));
            x.officeBan = Math.max(x.officeBan, day + Graft.BAN);
        }
        House h = s.house(house);
        if (h != null) {
            h.prestige = Math.max(0, h.prestige - 25);
            h.title = House.Title.NONE;
            if (h.player.isEmpty()) Nobles.next(s, h, day);
        }
        s.record(day, id.isEmpty() ? "jailed" : "banned", leader);
    }

    // ------------------------------------------------------------------ deň

    static void day(Realm realm, State s, Fiscal.@Nullable Env e, Random r, long day, List<Realm.News> news) {
        tension(s);
        plots(s, r, day, news);
        Crisis c = open(s);
        if (c != null) {
            run(realm, s, c, e, r, day, news);
            return;
        }
        long last = s.crises.isEmpty() ? s.founded : s.crises.getLast().ended;
        if (day - last < REST) return;
        Plot ready = s.plots.stream().filter(p -> p.leaderId.isEmpty() && p.support >= READY).findFirst().orElse(null);
        if (ready != null) launch(s, ready, day, news);
        else if (s.unrest >= CRISIS && r.nextInt(100) < s.unrest - CRISIS + 6) begin(s, r, day, news);
    }

    /** Napätie v % a čo ho ťahá; za deň prejde pätinu cesty. */
    static void tension(State s) {
        Map<String, Integer> why = new LinkedHashMap<>();
        why.put("mood", Politics.clamp((55 - s.mood) * 9 / 10, -15, 45));
        if (s.scandal > 2) why.put("scandal", Math.min(12, s.scandal / 2));
        if (s.distrust > 1) why.put("distrust", s.distrust / 2);
        if (s.constitution.headPowers() >= 5) why.put("power", 6);
        if (s.law(Law.PRESS) == 2) why.put("press", 5);
        int gangs = s.gangs.stream().mapToInt(g -> g.strength).sum() / 15;
        if (gangs > 0) why.put("gangs", gangs);
        int nobles = s.houses.stream().filter(h -> h.loyalty < 35).mapToInt(h -> h.prestige / 20).sum();
        if (nobles > 0) why.put("nobles", nobles);
        if (s.war < 0) why.put("war", -s.war / 2);
        int angry = (int) s.provinces.stream().filter(p -> p.angry > 0).count();
        if (angry > 0) why.put("provinces", 4 * angry);
        int guard = Fiscal.guard(s) / 3 + Agents.level(s) / 12;
        if (guard > 0) why.put("guards", -guard);
        int target = Politics.clamp(20 + why.values().stream().mapToInt(Integer::intValue).sum(), 0, 100), gap = target - s.unrest;
        s.unrest += gap == 0 ? 0 : Math.abs(gap) < 5 ? Integer.signum(gap) : gap / 5;
        s.unrestWhy = why;
    }

    static Crisis begin(State s, Random r, long day, List<Realm.News> news) {
        Crisis c = add(s, day);
        int money = weight(s, "taxes", "jobs", "supply"), politics = weight(s, "laws", "power", "scandal", "distrust", "government");
        c.kind = s.unrest >= REVOLT ? Crisis.Kind.REVOLT : money >= politics ? Crisis.Kind.STRIKE : Crisis.Kind.PROTEST;
        c.strength = Politics.clamp(s.unrest + r.nextInt(11) - 5, 30, 90);
        c.leader = Person.random(r, day).name;
        demand(s, c);
        s.record(day, "crisis." + c.kind.name().toLowerCase(java.util.Locale.ROOT), c.leader);
        news.add(new Realm.News("state_" + c.kind.name().toLowerCase(java.util.Locale.ROOT), c.leader, 0, false));
        return c;
    }

    private static Crisis add(State s, long day) {
        Crisis c = new Crisis();
        c.id = s.crises.isEmpty() ? 1 : s.crises.getLast().id + 1;
        c.day = day;
        s.crises.add(c);
        if (s.crises.size() > KEEP) s.crises.removeFirst();
        return c;
    }

    private static int weight(State s, String... keys) {
        int sum = 0;
        for (String k : keys) sum -= Math.min(0, s.moodWhy.getOrDefault(k, 0));
        return sum;
    }

    /** Čo ľudia žiadajú: najťažšiu daň nižšie, dávky, voľnejší zákon alebo nové voľby. */
    private static void demand(State s, Crisis c) {
        if (c.kind == Crisis.Kind.REVOLT) {
            c.want = Crisis.Want.POWER;
            return;
        }
        if (c.kind == Crisis.Kind.STRIKE) {
            Tax worst = s.tax(Tax.INCOME) >= s.tax(Tax.SALES) ? Tax.INCOME : Tax.SALES;
            if (s.tax(worst) >= 10) {
                c.want = Crisis.Want.TAX;
                c.tax = worst;
                c.option = s.tax(worst) - 10;
            } else {
                c.want = Crisis.Want.BUDGET;
                c.option = Math.min(60, s.budget(Spend.WELFARE) + 20);
            }
            return;
        }
        Law worst = null;
        for (Law l : Law.values()) if (l.political() && l != Law.EARLY && s.law(l) > 0 && (worst == null || l.order[s.law(l)] > worst.order[s.law(worst)])) worst = l;
        c.want = worst == null ? Crisis.Want.ELECTION : Crisis.Want.LAW;
        c.law = worst;
        c.option = worst == null ? 0 : s.law(worst) - 1;
    }

    /** Je už splnené, čo kríza žiada? Stačí aj bežný zákon alebo daň, nemusí to byť odpoveď na krízu. */
    static boolean met(State s, Crisis c) {
        return switch (c.want) {
            case TAX -> s.tax(c.tax) <= c.option;
            case LAW -> s.law(c.law) <= c.option;
            case BUDGET -> s.budget(Spend.WELFARE) >= c.option;
            case ELECTION, POWER -> false;
        };
    }

    private static void run(Realm realm, State s, Crisis c, Fiscal.@Nullable Env e, Random r, long day, List<Realm.News> news) {
        if (c.kind == Crisis.Kind.COUP) {
            if (c.day >= day) return;
            // Vládca NPC zasiahne sám; hráč mal na to celý deň.
            if (s.headPerson != null && c.crushed < 0 && strike(s, c, day, news)) return;
            if (c.strength > defence(s) + r.nextInt(13) - 6) {
                loot(s, e, HouseholdClass.RICH, c.leaderId);
                realm.topple(s, c, day, news);
            } else {
                finish(s, c, Crisis.Status.FADED, day, news);
                punish(s, c, day);
            }
            return;
        }
        if (met(s, c)) {
            finish(s, c, Crisis.Status.SETTLED, day, news);
            return;
        }
        Motion m = c.motion == 0 ? null : s.motion(c.motion);
        if (m != null && m.status == Motion.Status.OPEN) return;
        if (m != null) {
            // Štát sľúbil a nesplnil.
            c.motion = 0;
            c.strength = Math.min(100, c.strength + 10);
        }
        if (s.headPerson != null && (day - c.day) % 3 == 1) {
            if (s.headPerson.order > 60) {
                if (strike(s, c, day, news)) return;
            } else {
                realm.concede(s, c, null, day);
                if (!c.open()) return;
            }
        }
        c.strength = Politics.clamp(c.strength + (s.unrest - 52) / 5 + r.nextInt(5) - 2 - (day - c.day > 14 ? 3 : 0), 0, 100);
        if (c.strength <= 15) finish(s, c, Crisis.Status.FADED, day, news);
        else if (c.kind == Crisis.Kind.REVOLT && day - c.day >= REVOLT_DAYS) {
            if (c.strength < 50) finish(s, c, Crisis.Status.FADED, day, news);
            else {
                loot(s, e, HouseholdClass.POOR, "");
                realm.topple(s, c, day, news);
            }
        } else if (c.kind != Crisis.Kind.REVOLT && c.strength >= 90) {
            c.kind = Crisis.Kind.REVOLT;
            c.want = Crisis.Want.POWER;
            c.day = day;
            s.record(day, "crisis.revolt", c.leader);
            news.add(new Realm.News("state_revolt", c.leader, 0, false));
        }
    }

    /** Pri zmene moci zmizne pätina pokladnice; ide do rúk víťazov, nie do prázdna. */
    private static void loot(State s, Fiscal.@Nullable Env e, HouseholdClass to, String player) {
        if (e == null) return;
        long sum = e.balance(s.account()) * LOOT / 100;
        String account = !player.isEmpty() && e.ledger().hasAccount("player:" + player) ? "player:" + player : home(e, to);
        if (sum <= 0 || !e.pay(TxType.STATE_SPENDING, List.of(new Leg(s.account(), account, sum)), "loot")) return;
        Fiscal.today(s, e.day()).lost += sum;
        s.record(e.day(), "crisis.loot", Long.toString(sum));
    }

    static String home(Fiscal.Env e, HouseholdClass c) {
        return e.npc().groupsOf(c).stream().map(HouseholdGroup::accountId).filter(e.ledger()::hasAccount).findFirst().orElse(sk.realms.economy.core.Ledger.TREASURY);
    }

    /** Kocka dňa: pri rovnakom dni a stave je výsledok rovnaký, opakované klikanie ho nezmení. */
    static int dice(State s, long day, int salt) { return new Random(s.id.getLeastSignificantBits() * 31 + day * 7_919 + salt + s.records.size()).nextInt(100); }

    // ------------------------------------------------------------------ prevraty

    private static void plots(State s, Random r, long day, List<Realm.News> news) {
        s.plots.removeIf(p -> !p.leaderId.isEmpty() && s.isHead(UUID.fromString(p.leaderId)));
        for (Plot p : List.copyOf(s.plots)) {
            House h = s.house(p.house);
            if (p.leaderId.isEmpty()) {
                p.support += Politics.clamp((s.unrest - 32) / 7 + (h == null ? 0 : h.prestige / 30) + r.nextInt(3) - 1, -4, 9);
                // Keď sa rod uzmieri s vládcom alebo sa štát upokojí, príprava zanikne.
                if (p.support <= 0 || h == null || h.loyalty > 60) {
                    s.plots.remove(p);
                    continue;
                }
                p.support = Math.min(90, p.support);
            } else p.support = Math.max(0, p.support - 1);
            p.trace = Math.min(100, p.trace + 1 + Fiscal.guard(s) / 10 + Agents.level(s) / 18 + p.support / 30);
            if (p.trace < 100) continue;
            if (!p.known) {
                p.known = true;
                s.record(day, "plot.known", p.leader);
                news.add(new Realm.News("state_plot", p.leader, 0, true));
            } else if (s.headPerson != null) arrest(s, p, day);
        }
        if (Math.floorMod(day + s.id.hashCode(), Realm.WEEK) != 3 || s.unrest < 48 || s.plots.stream().anyMatch(p -> p.leaderId.isEmpty())) return;
        House angry = s.houses.stream().filter(h -> h.player.isEmpty() && h.loyalty < 38 && h.id != s.reign).max(java.util.Comparator.comparingInt(h -> h.prestige - h.loyalty)).orElse(null);
        if (angry == null || r.nextInt(100) >= s.unrest) return;
        Plot p = plot(s, day);
        p.leader = angry.leader.name;
        p.house = angry.id;
        p.support = 15 + angry.prestige / 5;
    }

    private static Plot plot(State s, long day) {
        Plot p = new Plot();
        p.id = s.nextPlot++;
        p.day = day;
        s.plots.add(p);
        return p;
    }

    private static @Nullable Plot own(State s, UUID who) { return s.plots.stream().filter(p -> p.leaderId.equals(who.toString())).findFirst().orElse(null); }

    /** Občan začne pripravovať prevrat alebo získava ďalších ľudí; peniaze dostanú bohatí, ktorých presviedča. */
    static Realm.Refusal rally(State s, UUID who, long amount, Fiscal.Env e) {
        Citizen c = s.citizens.get(who);
        if (c == null || !c.citizen()) return Realm.Refusal.NOT_CITIZEN;
        if (s.isHead(who)) return Realm.Refusal.SAME;
        if (c.officeBan > 0) return Realm.Refusal.BANNED;
        if (amount < 1) return Realm.Refusal.AMOUNT;
        String from = "player:" + who;
        if (e.balance(from) < amount || !e.pay(TxType.BRIBE, List.of(new Leg(from, home(e, HouseholdClass.RICH), amount)), "plot")) return Realm.Refusal.MONEY;
        Plot p = own(s, who);
        if (p == null) {
            p = plot(s, e.day());
            p.leader = c.name;
            p.leaderId = who.toString();
            House h = s.houseOf(who);
            p.house = h == null ? 0 : h.id;
            p.support = 5 + (h == null ? 0 : h.prestige / 5);
        }
        p.support = Math.min(90, p.support + backing(s, amount));
        p.trace = Math.min(100, p.trace + 4);
        return Realm.Refusal.NONE;
    }

    /** Koľko % podpory sa za sumu dá získať; v spokojnom štáte menej. */
    public static int backing(State s, long amount) { return backing(s, amount, unit()); }

    public static long unit() { return Math.max(1, PriceLevel.live(20)); }

    public static int backing(State s, long amount, long unit) { return (int) Math.min(40, Math.sqrt(amount / (double) unit) * (60 + s.unrest) / 100); }

    static Realm.Refusal launch(State s, UUID who, long day, List<Realm.News> news) {
        Plot p = own(s, who);
        if (p == null) return Realm.Refusal.NOT_FOUND;
        if (open(s) != null) return Realm.Refusal.PENDING;
        launch(s, p, day, news);
        return Realm.Refusal.NONE;
    }

    static void launch(State s, Plot p, long day, List<Realm.News> news) {
        Crisis c = add(s, day);
        c.kind = Crisis.Kind.COUP;
        c.want = Crisis.Want.POWER;
        c.strength = p.support;
        c.leader = p.leader;
        c.leaderId = p.leaderId;
        c.house = p.house;
        s.plots.remove(p);
        s.record(day, "crisis.coup", p.leader);
        news.add(new Realm.News("state_coup", p.leader, 0, false));
    }

    /** Zatknutie vodcu odhaleného sprisahania. */
    static Realm.Refusal arrest(State s, UUID who, int id, long day) {
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        Plot p = s.plots.stream().filter(x -> x.id == id && x.known).findFirst().orElse(null);
        if (p == null) return Realm.Refusal.NOT_FOUND;
        arrest(s, p, day);
        return Realm.Refusal.NONE;
    }

    private static void arrest(State s, Plot p, long day) {
        s.plots.remove(p);
        s.record(day, "plot.arrest", p.leader);
        outlaw(s, p.leader, p.leaderId, p.house, day);
    }
}
