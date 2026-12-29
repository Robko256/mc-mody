package sk.realms.civilization.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;

/**
 * Peniaze osady nad účtovnou knihou Economy. Osada má v knihe dva účty: pokladnicu a spoločný účet svojich ľudí. Podiel
 * každého človeka na druhom z nich je jeho {@code purse}; súčet podielov sa vždy rovná zostatku účtu, preto sa menia len tu
 * a len spolu s knihou.
 */
public final class Purses {
    /** Kniha, bežná denná mzda mesta a herný čas. */
    public record Bank(Ledger ledger, long cityWage, long day, long time) {
    }

    /** Dom osady s počtom lôžok (na predaj rodinám). */
    public record Home(UUID site, int beds) {
    }

    private Purses() {
    }

    public static String treasury(Settlement s) { return "settlement:" + s.id(); }
    public static String people(Settlement s) { return "settlers:" + s.id(); }

    /** Otvorí osade účty; opakované volanie nič nezmení. */
    public static void open(Bank b, Settlement s) {
        b.ledger.openAccount(treasury(s), AccountKind.CITY, s.id().toString(), "realms_civilization.account.treasury", b.day);
        b.ledger.openAccount(people(s), AccountKind.HOUSEHOLD, s.id().toString(), "realms_civilization.account.people", b.day);
        s.budget().open = true;
    }

    /** Pravdu má kniha: keby sa podiely s účtom rozišli (obnova sveta zo zálohy), dorovnajú sa podľa neho. */
    public static void reconcile(Bank b, Settlement s, List<Citizen> people) {
        long sum = 0, real = b.ledger.balance(people(s));
        for (Citizen c : people) sum += c.purse;
        if (sum == real || people.isEmpty()) return;
        if (sum < real) people.getFirst().purse += real - sum;
        else for (Citizen c : richest(people)) {
            long cut = Math.min(c.purse, sum - real);
            c.purse -= cut;
            sum -= cut;
        }
    }

    private static List<Citizen> richest(Collection<Citizen> people) {
        return people.stream().sorted(Comparator.comparingLong((Citizen c) -> c.purse).reversed()).toList();
    }

    // ------------------------------------------------------------------ výplata

    /**
     * Vyplatí z účtu sumy ľuďom. Keď peniaze nestačia, každý dostane rovnaký podiel zo svojho nároku.
     * Vráti vyplatenú sumu; druhá výplata s rovnakým {@code request} sa nevykoná.
     */
    public static long pay(Bank b, Settlement s, String from, TxType type, Map<Citizen, Long> claims, String memo, String request) {
        long owed = 0;
        for (long v : claims.values()) owed += v;
        long have = Math.min(owed, b.ledger.balance(from));
        if (have <= 0) return 0;
        Map<Citizen, Long> share = new LinkedHashMap<>();
        long sum = 0;
        for (var e : claims.entrySet()) {
            long v = have == owed ? e.getValue() : (long) ((double) e.getValue() * have / owed);
            share.put(e.getKey(), v);
            sum += v;
        }
        if (sum <= 0 || !b.ledger.transfer(type, from, people(s), sum, memo, request, b.day, b.time).ok()) return 0;
        share.forEach((c, v) -> c.purse += v);
        return sum;
    }

    /** Vyberie od ľudí presne tieto sumy v prospech účtu. Buď všetko, alebo nič. */
    public static boolean collect(Bank b, Settlement s, String to, TxType type, Map<Citizen, Long> dues, String memo) {
        long sum = 0;
        for (var e : dues.entrySet()) {
            if (e.getValue() < 0 || e.getKey().purse < e.getValue()) return false;
            sum += e.getValue();
        }
        if (sum == 0) return true;
        if (!b.ledger.transfer(type, people(s), to, sum, memo, null, b.day, b.time).ok()) return false;
        dues.forEach((c, v) -> c.purse -= v);
        return true;
    }

    // ------------------------------------------------------------------ rodiny

    /** Rodina hospodári spolu: partneri a ich nedospelé deti. */
    static final class Household {
        final Set<Citizen> members = new LinkedHashSet<>();

        long money() {
            long sum = 0;
            for (Citizen c : members) sum += c.purse;
            return sum;
        }

        /** Rozdelí platbu medzi členov od najbohatšieho a pripíše ju k sumám {@code dues}. */
        void split(long amount, Map<Citizen, Long> dues) {
            for (Citizen c : richest(members)) {
                if (amount <= 0) return;
                long part = Math.min(amount, c.purse - dues.getOrDefault(c, 0L));
                if (part > 0) dues.merge(c, part, Long::sum);
                amount -= Math.max(0, part);
            }
        }
    }

    /** Rodiny osady: partneri so spoločnými nedospelými deťmi. */
    public static List<List<Citizen>> families(List<Citizen> people) { return households(people).stream().map(h -> List.copyOf(h.members)).toList(); }

    /** Človek sa sťahuje do iného sídla toho istého hráča aj s úsporami. {@code false} = kniha prevod odmietla a nič sa nezmenilo. */
    public static boolean carry(Bank b, Settlement from, Settlement to, Citizen c) {
        if (!from.budget().open || c.purse == 0) return true;
        open(b, to);
        // Podiel ide s človekom, súčet podielov tak v oboch sídlach naďalej sedí s účtom.
        return b.ledger.transfer(TxType.TRANSFER, people(from), people(to), c.purse, "realms_civilization.tx.moving", null, b.day, b.time).ok();
    }

    static List<Household> households(List<Citizen> people) {
        Map<UUID, Citizen> byId = new HashMap<>();
        for (Citizen c : people) byId.put(c.id(), c);
        Map<UUID, Household> of = new LinkedHashMap<>();
        for (Citizen c : people) if (!c.child()) {
            Household h = c.partner == null ? null : of.get(c.partner);
            if (h == null) h = new Household();
            h.members.add(c);
            of.put(c.id(), h);
        }
        for (Citizen c : people) if (c.child()) {
            Household h = null;
            for (UUID p : c.parents) if (h == null) h = of.get(p);
            if (h == null) h = new Household();
            h.members.add(c);
            of.put(c.id(), h);
        }
        return List.copyOf(new LinkedHashSet<>(of.values()));
    }

    // ------------------------------------------------------------------ denná dávka

    /**
     * Deň osady: mzdy a dôchodky, potom nájom, jedlo a krčma, nakoniec kúpa domu. Beží raz za herný deň.
     *
     * @param employer účet firmy, ktorej patrí pracovisko (chýba = osada)
     * @param homes    hotové domy osady
     */
    public static void day(Bank b, Settlement s, List<Citizen> people, Map<UUID, String> employer, List<Home> homes) {
        Budget budget = s.budget();
        if (!budget.open || budget.lastDay >= b.day) return;
        budget.lastDay = b.day;
        reconcile(b, s, people);
        for (Citizen c : people) {
            c.paid = -1;
            c.poor = c.ownHome = false;
        }
        wages(b, s, people, employer);
        support(b, s, people);
        List<Household> families = households(people);
        costs(b, s, people, families);
        if (budget.sellHomes) buyHomes(b, s, families, homes);
        for (Household h : families) for (Citizen c : h.members) {
            Budget.Deed d = c.homeSite == null ? null : budget.deeds.get(c.homeSite);
            c.ownHome = d != null && h.members.stream().anyMatch(o -> o.id().equals(d.owner()));
        }
    }

    private static void wages(Bank b, Settlement s, List<Citizen> people, Map<UUID, String> employer) {
        Budget budget = s.budget();
        Map<String, Map<Citizen, Long>> byPayer = new LinkedHashMap<>();
        for (Citizen c : people) {
            long wage = c.job() == Job.NONE || c.job() == Job.HOST || c.child() ? 0 : budget.wage(b.cityWage, c);
            if (wage > 0) byPayer.computeIfAbsent(c.work() == null ? treasury(s) : employer.getOrDefault(c.work(), treasury(s)), k -> new LinkedHashMap<>()).put(c, wage);
        }
        byPayer.forEach((payer, claims) -> {
            boolean own = payer.equals(treasury(s));
            if (!own) {
                // Firma dostane za odpracovaný deň mzdu a pätinu navyše; za človeka, ktorý stál, nič.
                long reward = 0;
                for (var e : claims.entrySet()) if (e.getKey().worked) reward += e.getValue() * 120 / 100;
                reward = Math.min(reward, b.ledger.balance(treasury(s)));
                if (reward > 0 && b.ledger.transfer(TxType.TRANSFER, treasury(s), payer, reward, "realms_civilization.tx.contract", request(s, b, "contract:" + payer), b.day, b.time).ok())
                    budget.book(b.day, Budget.Flow.CONTRACTS, reward);
            }
            long owed = 0;
            for (long v : claims.values()) owed += v;
            long paid = pay(b, s, payer, TxType.WAGE, claims, "realms_civilization.tx.wages", request(s, b, "wages:" + payer));
            for (Citizen c : claims.keySet()) c.paid = (int) (paid * 100 / owed);
            if (own) budget.book(b.day, Budget.Flow.WAGES, paid);
        });
    }

    private static void support(Bank b, Settlement s, List<Citizen> people) {
        long each = s.budget().support(b.cityWage);
        if (each <= 0) return;
        Map<Citizen, Long> claims = new LinkedHashMap<>();
        for (Citizen c : people) if (!c.child() && c.job() == Job.NONE) claims.put(c, each);
        if (!claims.isEmpty()) s.budget().book(b.day, Budget.Flow.SUPPORT, pay(b, s, treasury(s), TxType.TRANSFER, claims, "realms_civilization.tx.support", request(s, b, "support")));
    }

    private static String request(Settlement s, Bank b, String what) { return "civ:" + s.id() + ":" + b.day + ":" + what; }

    /** Nájom, jedlo, krčma a lístky do arény. Kto nemá dosť, zaplatí, čo má: bývanie a jedlo mu osada nechá, ale je nespokojný. */
    private static void costs(Bank b, Settlement s, List<Citizen> people, List<Household> families) {
        Budget budget = s.budget();
        Map<UUID, Citizen> byId = new HashMap<>();
        for (Citizen c : people) byId.put(c.id(), c);
        long rent = budget.rent(b.cityWage), food = budget.food(b.cityWage), drink = budget.wage(b.cityWage) / 20;
        Map<Citizen, Long> foods = new LinkedHashMap<>(), rents = new LinkedHashMap<>(), drinks = new LinkedHashMap<>(), tickets = new LinkedHashMap<>(), landlords = new LinkedHashMap<>();
        for (Household h : families) {
            long left = h.money(), wantFood = 0, wantRent = 0, wantDrink = 0, wantTicket = 0;
            Map<Citizen, Long> toLandlord = new LinkedHashMap<>();
            for (Citizen c : h.members) {
                if (!c.hungry()) wantFood += c.child() ? food / 2 : food;
                if (c.drank) wantDrink += drink;
                if (c.ticket) wantTicket += c.child() ? drink / 2 : drink;
                if (c.home() == null) continue;
                Budget.Deed d = c.homeSite == null ? null : budget.deeds.get(c.homeSite);
                Citizen owner = d == null ? null : byId.get(d.owner());
                if (owner == null) wantRent += rent;
                else if (!h.members.contains(owner)) toLandlord.merge(owner, rent, Long::sum);
            }
            Map<Citizen, Long> all = new LinkedHashMap<>();
            left -= take(h, Math.min(left, wantFood), all, foods);
            long rented = take(h, Math.min(left, wantRent), all, rents);
            left -= rented;
            boolean lacking = sum(h, foods) < wantFood || rented < wantRent;
            for (var e : toLandlord.entrySet()) {
                long part = Math.min(left, e.getValue());
                Map<Citizen, Long> dues = new LinkedHashMap<>();
                take(h, part, all, dues);
                dues.forEach((c, v) -> landlords.merge(c, -v, Long::sum));
                landlords.merge(e.getKey(), part, Long::sum);
                left -= part;
                lacking |= part < e.getValue();
            }
            left -= take(h, Math.min(left, wantDrink), all, drinks);
            take(h, Math.min(left, wantTicket), all, tickets);
            if (lacking) for (Citizen c : h.members) c.poor = true;
        }
        if (collect(b, s, treasury(s), TxType.TRANSFER, foods, "realms_civilization.tx.food")) budget.book(b.day, Budget.Flow.FOOD, total(foods));
        if (collect(b, s, treasury(s), TxType.TRANSFER, rents, "realms_civilization.tx.rent")) budget.book(b.day, Budget.Flow.RENT, total(rents));
        if (collect(b, s, treasury(s), TxType.TRANSFER, drinks, "realms_civilization.tx.tavern")) budget.book(b.day, Budget.Flow.TAVERN, total(drinks));
        if (collect(b, s, treasury(s), TxType.TRANSFER, tickets, "realms_civilization.tx.games")) budget.book(b.day, Budget.Flow.GAMES, total(tickets));
        // Nájom medzi obyvateľmi ostáva na ich spoločnom účte, mení sa len podiel (súčet je nula).
        landlords.forEach((c, v) -> c.purse += v);
    }

    /** Vyberie z rodiny sumu, ktorú ešte má; {@code all} drží, čo už dnes minula. */
    private static long take(Household h, long amount, Map<Citizen, Long> all, Map<Citizen, Long> into) {
        if (amount <= 0) return 0;
        Map<Citizen, Long> before = new HashMap<>(all);
        h.split(amount, all);
        long sum = 0;
        for (Citizen c : h.members) {
            long part = all.getOrDefault(c, 0L) - before.getOrDefault(c, 0L);
            if (part > 0) into.merge(c, part, Long::sum);
            sum += part;
        }
        return sum;
    }

    private static long sum(Household h, Map<Citizen, Long> m) {
        long sum = 0;
        for (Citizen c : h.members) sum += m.getOrDefault(c, 0L);
        return sum;
    }

    private static long total(Map<Citizen, Long> m) {
        long sum = 0;
        for (long v : m.values()) sum += v;
        return sum;
    }

    // ------------------------------------------------------------------ domy a dedičstvo

    /** Rodina, ktorá našetrila na celý dom, v ktorom býva, si ho kúpi (najviac jeden dom na rodinu). */
    private static void buyHomes(Bank b, Settlement s, List<Household> families, List<Home> homes) {
        Budget budget = s.budget();
        for (Household h : families) {
            Set<UUID> ids = new HashSet<>();
            for (Citizen c : h.members) ids.add(c.id());
            if (budget.deeds.values().stream().anyMatch(d -> ids.contains(d.owner()))) continue;
            for (Home home : homes) {
                long price = budget.homePrice(b.cityWage, home.beds);
                Citizen buyer = richest(h.members).stream().filter(c -> !c.child() && home.site.equals(c.homeSite)).findFirst().orElse(null);
                if (buyer == null || budget.deeds.containsKey(home.site) || h.money() < price) continue;
                Map<Citizen, Long> dues = new LinkedHashMap<>();
                h.split(price, dues);
                if (!collect(b, s, treasury(s), TxType.TRANSFER, dues, "realms_civilization.tx.home")) continue;
                budget.deeds.put(home.site, new Budget.Deed(buyer.id(), buyer.fullName(), price, b.day));
                budget.book(b.day, Budget.Flow.HOMES, price);
                break;
            }
        }
    }

    /** Osada vykúpi dom späť za sumu, za ktorú ho predala. {@code false} = nemá na to. */
    public static boolean buyBack(Bank b, Settlement s, Citizen owner, UUID site) {
        Budget.Deed d = s.budget().deeds.get(site);
        if (d == null) return true;
        if (owner != null) {
            if (b.ledger.balance(treasury(s)) < d.price()) return false;
            s.budget().book(b.day, Budget.Flow.BUYBACK, pay(b, s, treasury(s), TxType.TRANSFER, Map.of(owner, d.price()), "realms_civilization.tx.home", null));
        }
        s.budget().deeds.remove(site);
        return true;
    }

    /** Kto dedí: partner, inak deti rovnakým dielom. */
    private static List<Citizen> heirs(Citizen gone, List<Citizen> living) {
        for (Citizen c : living) if (gone.id().equals(c.partner) || c.id().equals(gone.partner)) return List.of(c);
        return new ArrayList<>(living.stream().filter(c -> c.parents.contains(gone.id())).toList());
    }

    /**
     * Peniaze a dom človeka, ktorý už nie je v osade. Po zosnulom dedí partner alebo deti, bez dedičov osada.
     * Kto sa odsťahoval, vezme si peniaze so sebou na účet {@code away}.
     */
    public static void settle(Bank b, Settlement s, Citizen gone, List<Citizen> living, String away) {
        if (!s.budget().open) return;
        List<Citizen> heirs = away == null ? heirs(gone, living) : List.of();
        long money = gone.purse;
        if (!heirs.isEmpty()) {
            for (int i = 0; i < heirs.size(); i++) heirs.get(i).purse += money / heirs.size() + (i < money % heirs.size() ? 1 : 0);
            gone.purse = 0;
        } else if (money > 0) {
            boolean leaves = away != null && b.ledger.hasAccount(away);
            if (collect(b, s, leaves ? away : treasury(s), TxType.TRANSFER, Map.of(gone, money), leaves ? "realms_civilization.tx.away" : "realms_civilization.tx.estate") && !leaves)
                s.budget().book(b.day, Budget.Flow.ESTATE, money);
        }
        for (var e : List.copyOf(s.budget().deeds.entrySet())) if (e.getValue().owner().equals(gone.id())) {
            Budget.Deed d = e.getValue();
            if (heirs.isEmpty()) s.budget().deeds.remove(e.getKey());
            else s.budget().deeds.put(e.getKey(), new Budget.Deed(heirs.getFirst().id(), heirs.getFirst().fullName(), d.price(), d.day()));
        }
    }

    /** Prisťahovalec si prinesie úspory z mesta, ak ich mestské domácnosti majú. */
    public static void bring(Bank b, Settlement s, Citizen c, String from, long amount) {
        if (!s.budget().open || amount <= 0 || !b.ledger.hasAccount(from) || b.ledger.balance(from) < amount) return;
        pay(b, s, from, TxType.TRANSFER, Map.of(c, amount), "realms_civilization.tx.away", null);
    }

    /** Peniaze, ktoré človek získal mimo osady (napríklad z vrecka opitého hráča). */
    public static boolean gain(Bank b, Settlement s, Citizen c, String from, TxType type, long amount, String memo) {
        return pay(b, s, from, type, Map.of(c, amount), memo, null) == amount;
    }

    /** Z vrecka do vrecka v tej istej osade: spoločný účet sa nezmení, len podiely. {@code false} = nemá toľko. */
    static boolean hand(Citizen from, Citizen to, long sum) {
        if (sum <= 0 || from == to || from.purse < sum) return false;
        from.purse -= sum;
        to.purse += sum;
        return true;
    }

    /** Nákup za úspory: {@code spent} už z účtu ľudí odišlo, zníži podiely tých, čo nakupovali. */
    public static void spent(Map<Citizen, Long> wishes, long spent) {
        // Druhé kolo dorovná eurá, o ktoré nákup zaokrúhlením prekročil želania.
        for (int round = 0; round < 2; round++) for (Citizen c : richest(wishes.keySet())) {
            long part = Math.min(spent, round == 0 ? Math.min(c.purse, wishes.get(c)) : c.purse);
            if (part <= 0) continue;
            c.purse -= part;
            c.treated = true;
            spent -= part;
        }
    }
    /** Milodar z vreciek ľudí na cudzí účet (zbierka na omši): každý dá najviac {@code each}. Vráti vyzbieranú sumu. */
    public static long alms(Bank b, Settlement s, Collection<Citizen> givers, long each, String to, String memo) {
        long sum = 0;
        for (Citizen c : givers) {
            long part = Math.min(each, c.purse);
            if (part <= 0 || !b.ledger.transfer(TxType.TRANSFER, people(s), to, part, memo, null, b.day, b.time).ok()) continue;
            c.purse -= part;
            sum += part;
        }
        return sum;
    }

}
