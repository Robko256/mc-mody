package sk.realms.economy.commerce;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import sk.realms.economy.commerce.Commerce.Refusal;
import sk.realms.economy.commerce.Commerce.Result;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/**
 * Súkromné trhoviská hráčov. Kniha objednávok je spoločná s mestom ({@link CityMarket}); trhovisko dostáva poplatok z
 * predaja zadaného pri jeho stánkoch, nájom a skladné. Voľné stánky majiteľa si prenajímajú mestské firmy.
 */
public final class PlaceBook {
    /** Bežný strop poplatku trhoviska; vyšší poplatok hra dovolí do {@link #FEE_HARD}, ale stánkari odídu ({@link #worth}). */
    public static final int MAX_FEE_BPS = 300, FEE_HARD = 10_000;
    public static final int MAX_STALLS = 12;

    /** Stánok v dosahu brány. */
    public static final class Stall {
        /** UUID hráča, ktorý ho postavil. */
        public String owner = "";
        public String ownerName = "";
        /** Mestská firma v nájme (len v stánku majiteľa trhoviska). */
        public String tenant = "";
        public long since;
        /** Predaj nájomcu v tomto a minulom týždni. */
        public long week;
        public long lastWeek;
        /** Hráč, ktorý nezaplatil nájom; kým ho nedoplatí, predávať tu nemôže. */
        public long owes;
    }

    public static final class Place {
        public String company = "";
        public String pos = "";
        public int feeBps = 100;
        public long rent = 60;
        public long storage = 5;
        public boolean open = true;
        /** Pozvaní predajcovia (mená malými písmenami), ak trhovisko nie je pre každého. */
        public Set<String> invited = new LinkedHashSet<>();
        public Map<String, Stall> stalls = new LinkedHashMap<>();
        /** Príjmy a výdavky: bežiaci a posledný uzavretý týždeň {obrat, poplatky, nájom, skladné, údržba}. */
        public long[] week = new long[5];
        public long[] lastWeek = new long[5];

        public static long profit(long[] w) { return w[1] + w[2] + w[3] - w[4]; }
    }

    public Map<String, Place> places = new LinkedHashMap<>();

    // ---------------------------------------------------------------- miesta

    public Place at(String pos) {
        for (Place p : places.values()) if (p.pos.equals(pos)) return p;
        return null;
    }

    public Result open(Finance.Ctx c, String companyId, String pos) {
        Company co = c.companies().company(companyId).orElse(null);
        if (co == null || !co.active()) return Result.no(Refusal.NOT_FOUND);
        if (co.type() != CompanyType.MARKETPLACE) return Result.no(Refusal.WRONG_COMPANY);
        if (at(pos) != null || places.containsKey(companyId)) return Result.no(Refusal.ALREADY);
        Place p = new Place();
        p.company = companyId;
        p.pos = pos;
        places.put(companyId, p);
        return Result.ok(0);
    }

    /** Brána zmizla: trhovisko zanikne, stánky patria zase mestu. */
    public void close(String pos) { places.values().removeIf(p -> p.pos.equals(pos)); }

    /** Trhovisko, ku ktorému patrí stánok na danom mieste, podľa vzdialenosti od brány. */
    public Place near(String pos, int radius) {
        Place best = null;
        double nearest = Double.MAX_VALUE;
        for (Place p : places.values()) {
            double d = distance(p.pos, pos);
            if (d <= radius && d < nearest) {
                nearest = d;
                best = p;
            }
        }
        return best;
    }

    private static double distance(String a, String b) {
        String[] x = a.split("\\|"), y = b.split("\\|");
        if (x.length != 4 || y.length != 4 || !x[0].equals(y[0])) return Double.MAX_VALUE;
        double sum = 0;
        for (int i = 1; i < 4; i++) sum += Math.pow(Integer.parseInt(x[i]) - Integer.parseInt(y[i]), 2);
        return Math.sqrt(sum);
    }

    /** Stánok sa ohlásil (raz za čas, keď je načítaný): zaradí sa k trhovisku v dosahu. Vráti trhovisko alebo {@code null}. */
    public Place touch(String pos, String owner, String ownerName, int radius, long day) {
        Place now = near(pos, radius);
        for (Place p : places.values()) if (p != now) p.stalls.remove(pos);
        if (now == null) return null;
        Stall s = now.stalls.get(pos);
        if (s == null) {
            if (now.stalls.size() >= MAX_STALLS) return null;
            s = new Stall();
            s.since = day;
            now.stalls.put(pos, s);
        }
        s.owner = owner;
        s.ownerName = ownerName;
        return now;
    }

    public void removeStall(String pos) { for (Place p : places.values()) p.stalls.remove(pos); }

    // ---------------------------------------------------------------- pravidlá

    public Result fee(Place p, long bps) {
        if (bps < 0 || bps > FEE_HARD) return Result.no(Refusal.AMOUNT);
        p.feeBps = (int) bps;
        return Result.ok(0);
    }

    public Result rent(Place p, long amount) {
        if (amount < 0 || amount > 10_000) return Result.no(Refusal.AMOUNT);
        p.rent = amount;
        return Result.ok(amount);
    }

    public Result storage(Place p, long amount) {
        if (amount < 0 || amount > 1_000) return Result.no(Refusal.AMOUNT);
        p.storage = amount;
        return Result.ok(amount);
    }

    public Result invite(Place p, String name) {
        String key = name.trim().toLowerCase(java.util.Locale.ROOT);
        if (key.isEmpty() || key.length() > 16) return Result.no(Refusal.NOT_FOUND);
        if (!p.invited.remove(key)) {
            if (p.invited.size() >= 20) return Result.no(Refusal.TOO_MANY);
            p.invited.add(key);
        }
        return Result.ok(0);
    }

    /** Smie hráč na trhovisku predávať? Kupovať môže vždy každý. */
    public boolean maySell(Finance.Ctx c, Place p, String player, String name) {
        if (c.companies().company(p.company).map(co -> co.owner().equals(player)).orElse(false)) return true;
        for (Stall s : p.stalls.values()) if (s.owner.equals(player) && s.owes > 0) return false;
        return p.open || p.invited.contains(name.toLowerCase(java.util.Locale.ROOT));
    }

    public CityMarket.Venue venue(Place p) { return new CityMarket.Venue(Company.accountId(p.company), p.feeBps); }

    /** O koľko je mestská firma bližšie k ľuďom, keď má stánok na trhovisku. */
    double nearBonus(String firm) {
        int n = 0;
        for (Place p : places.values()) for (Stall s : p.stalls.values()) if (s.tenant.equals(firm)) n++;
        return Math.min(0.2, n * 0.1);
    }

    // ---------------------------------------------------------------- dávka

    void onNewDay(Finance.Ctx c, CommerceRules r) {
        places.values().removeIf(p -> c.companies().company(p.company).map(co -> !co.active()).orElse(true));
        for (Place p : places.values()) {
            String owner = c.companies().company(p.company).orElseThrow().owner();
            long[] sold = c.economy().market().drainVenueSales(Company.accountId(p.company));
            p.week[0] += sold[0];
            p.week[1] += sold[1];
            for (Stall s : p.stalls.values()) {
                if (!s.owner.equals(owner)) {
                    s.tenant = "";
                    continue;
                }
                NpcFirm f = s.tenant.isEmpty() ? null : c.npc().firm(s.tenant);
                if (f == null || !f.active()) s.tenant = "";
                if (s.tenant.isEmpty()) {
                    seekTenant(c, r, p, s);
                    continue;
                }
                s.week += dailySale(f, r);
            }
            if (c.day() % 7 == 0) settle(c, r, p, owner);
        }
    }

    static long dailySale(NpcFirm f, CommerceRules r) { return f.soldToday() * f.priceCenti() / 10_000 * r.tenantTradeBps() / 10_000; }

    /** Koľko % z predaja by nájomcu stál stánok (nájom + poplatok + skladné); nad 6 % sa mu neoplatí. */
    static boolean worth(Place p, long weekSale) {
        return weekSale > 0 && (p.rent + p.storage + weekSale * p.feeBps / 10_000) * 100 <= weekSale * 6;
    }

    private void seekTenant(Finance.Ctx c, CommerceRules r, Place p, Stall s) {
        if (c.day() <= s.since || c.random().nextInt(100) >= 45) return;
        List<NpcFirm> interested = new ArrayList<>();
        for (NpcFirm f : c.npc().activeFirms()) {
            if (f.sector() == Sector.HOUSING || !worth(p, dailySale(f, r) * 7)) continue;
            if (p.stalls.values().stream().noneMatch(x -> x.tenant.equals(f.id()))) interested.add(f);
        }
        if (interested.isEmpty()) return;
        s.tenant = interested.get(c.random().nextInt(interested.size())).id();
        s.since = c.day();
        s.week = s.lastWeek = 0;
    }

    private void settle(Finance.Ctx c, CommerceRules r, Place p, String owner) {
        String account = Company.accountId(p.company);
        for (Stall s : p.stalls.values()) {
            if (!s.tenant.isEmpty()) {
                NpcFirm f = c.npc().firm(s.tenant);
                long fee = s.week * p.feeBps / 10_000;
                long due = p.rent + p.storage + fee;
                if (f != null && c.pay(TxType.MARKET_RENT, f.accountId(), account, due, "stall")) {
                    f.charge(due);
                    p.week[0] += s.week;
                    p.week[1] += fee;
                    p.week[2] += p.rent;
                    p.week[3] += p.storage;
                }
                s.lastWeek = s.week;
                s.week = 0;
                if (c.day() - s.since >= 7 && !worth(p, s.lastWeek)) s.tenant = "";
            } else if (!s.owner.equals(owner) && !s.owner.isEmpty()) {
                s.owes += p.rent;
                collect(c, p, s);
            }
        }
        storageFees(c, p, owner, account);
        long upkeep = Math.min(r.stallUpkeep() * p.stalls.size(), c.ledger().balance(account));
        if (upkeep > 0 && !c.npc().groups().isEmpty() && c.pay(TxType.MARKET_RENT, account, c.npc().groups().getFirst().accountId(), upkeep, "upkeep")) p.week[4] += upkeep;
        p.lastWeek = p.week;
        p.week = new long[5];
    }

    /** Stiahne dlžný nájom hráča; vráti, či je vyrovnaný. */
    public boolean collect(Finance.Ctx c, Place p, Stall s) {
        if (s.owes <= 0) return true;
        String player;
        try {
            player = Ledger.playerAccountId(java.util.UUID.fromString(s.owner));
        } catch (IllegalArgumentException e) {
            return false;
        }
        if (!c.ledger().hasAccount(player) || !c.pay(TxType.MARKET_RENT, player, Company.accountId(p.company), s.owes, "stall rent")) return false;
        p.week[2] += s.owes;
        s.owes = 0;
        return true;
    }

    /** Skladné: za každých začatých 100 kusov, ktoré hráč ponúka cez toto trhovisko. */
    private void storageFees(Finance.Ctx c, Place p, String owner, String account) {
        Map<String, Long> units = new LinkedHashMap<>();
        for (CityMarket.Order o : c.economy().market().orders()) {
            if (o.side() == CityMarket.Side.SELL && o.venue().account().equals(account) && !o.owner().equals(owner)) units.merge(o.account(), o.remaining(), Long::sum);
        }
        units.forEach((payer, n) -> {
            long due = (n + 99) / 100 * p.storage;
            if (due > 0 && c.pay(TxType.MARKET_RENT, payer, account, due, "storage")) p.week[3] += due;
        });
    }
}
