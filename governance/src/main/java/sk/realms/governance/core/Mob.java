package sk.realms.governance.core;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.Random;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcFirm;

/** Podsvetie: skupiny rastú v nepokojnom štáte so slabými strážami a raz za týždeň si berú svoje. */
public final class Mob {
    public static final int RAID_WAIT = 3, CUT = 50;

    private Mob() {
    }

    public static long raidCost() { return PriceLevel.live(1_500); }

    public static int raidChance(State s, Gang g) { return Politics.clamp(38 + Fiscal.guard(s) * 3 / 2 + Agents.level(s) / 4 - g.strength / 3, 5, 92); }

    public static long patronCost(Gang g) { return PriceLevel.live(1_000 + 60L * g.strength); }

    /** Čo skupina berie za týždeň. */
    public static long weekly(Gang g) { return switch (g.kind) { case RACKET -> PriceLevel.live(60L * g.strength); case GAMBLING -> PriceLevel.live(35L * g.strength); case SMUGGLING -> PriceLevel.live(45L * g.strength); }; }

    /** O koľko bodov pašeráci zvýšia daňové úniky. */
    static int smuggling(State s) { return s.gangs.stream().filter(g -> g.kind == Gang.Kind.SMUGGLING).mapToInt(g -> g.strength / 8).sum(); }

    private static @Nullable Gang gang(State s, int id) { return s.gangs.stream().filter(g -> g.id == id).findFirst().orElse(null); }

    static Realm.Refusal raid(State s, UUID who, int id, Fiscal.Env e, List<Realm.News> news) {
        Gang g = gang(s, id);
        if (!Unrest.rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (g == null) return Realm.Refusal.NOT_FOUND;
        if (g.raid >= 0 && e.day() - g.raid < RAID_WAIT) return Realm.Refusal.TOO_SOON;
        if (!pay(e, TxType.STATE_SPENDING, s.account(), Unrest.home(e, HouseholdClass.MIDDLE), raidCost(), "raid")) return Realm.Refusal.MONEY;
        Fiscal.today(s, e.day()).out[Spend.ORDER.ordinal()] += raidCost();
        g.raid = e.day();
        boolean ok = Unrest.dice(s, e.day(), 71 + id) < raidChance(s, g);
        s.record(e.day(), ok ? "raid" : "raid.no", g.name);
        if (!ok) {
            g.strength = Math.min(100, g.strength + 4);
            return Realm.Refusal.FAILED;
        }
        long loot = Math.min(e.balance(Unrest.home(e, HouseholdClass.RICH)) / 10, PriceLevel.live(50L * g.strength));
        if (pay(e, TxType.FINE, Unrest.home(e, HouseholdClass.RICH), s.account(), loot, "raid")) Fiscal.today(s, e.day()).other += loot;
        g.strength = Math.max(3, g.strength - 40);
        Deal d = deal(s, g);
        if (d != null && d.active()) d.evidence = Math.max(d.evidence, 99);
        news.add(new Realm.News("state_raid", g.name, 0, true));
        return Realm.Refusal.NONE;
    }

    /** Občan začne skupinu kryť za podiel z jej koristi, alebo s tým skončí. */
    static Realm.Refusal patron(State s, UUID who, int id, Fiscal.Env e) {
        Gang g = gang(s, id);
        Citizen c = s.citizens.get(who);
        if (c == null || !c.citizen()) return Realm.Refusal.NOT_CITIZEN;
        if (g == null) return Realm.Refusal.NOT_FOUND;
        if (g.patron.equals(who.toString())) {
            drop(g);
            return Realm.Refusal.NONE;
        }
        if (!g.patron.isEmpty()) return Realm.Refusal.FULL;
        if (!pay(e, TxType.BRIBE, "player:" + who, Unrest.home(e, HouseholdClass.RICH), patronCost(g), "gang")) return Realm.Refusal.MONEY;
        g.patron = who.toString();
        g.patronName = c.name;
        g.deal = Graft.gang(s, who, c.name, g.name, patronCost(g), e.day()).id;
        return Realm.Refusal.NONE;
    }

    private static void drop(Gang g) {
        g.patron = g.patronName = "";
        g.deal = 0;
    }

    private static @Nullable Deal deal(State s, Gang g) { return s.deals.stream().filter(d -> d.id == g.deal).findFirst().orElse(null); }

    static void day(State s, Fiscal.@Nullable Env e, Random r, long day) {
        if (s.gangs.isEmpty()) s.gangs.addAll(Gang.start());
        for (Gang g : s.gangs) {
            Deal d = deal(s, g);
            if (!g.patron.isEmpty() && (d == null || !d.active())) drop(g);
            int target = Politics.clamp(14 + s.unrest / 3 + s.evasion / 4 + 6 * s.law(Law.WATCH) + (g.patron.isEmpty() ? 0 : 12) - Fiscal.guard(s) * 3 / 2 - Agents.level(s) / 8, 3, 95);
            g.strength = Politics.clamp(g.strength + Integer.signum(target - g.strength) + (r.nextInt(5) == 0 ? r.nextInt(5) - 2 : 0), 3, 100);
            if (e == null || !e.city() || Math.floorMod(day + g.id, Realm.WEEK) != 0) continue;
            collect(s, g, d, e);
        }
    }

    private static void collect(State s, Gang g, @Nullable Deal d, Fiscal.Env e) {
        String boss = Unrest.home(e, HouseholdClass.RICH);
        List<Leg> legs = new ArrayList<>();
        long want = weekly(g), sum = 0;
        if (g.kind == Gang.Kind.RACKET) {
            List<NpcFirm> firms = e.npc().activeFirms();
            for (NpcFirm f : firms) {
                long part = Math.min(want / Math.max(1, firms.size()), e.balance(f.accountId()) / 40);
                if (part > 0) legs.add(new Leg(f.accountId(), boss, part));
            }
        } else {
            // Pašeráci zarábajú na strednej triede, herne na chudobných.
            for (HouseholdGroup h : e.npc().groupsOf(g.kind == Gang.Kind.GAMBLING ? HouseholdClass.POOR : HouseholdClass.MIDDLE)) {
                long part = Math.min(want, e.balance(h.accountId()) / 50);
                if (part > 0 && !h.accountId().equals(boss)) legs.add(new Leg(h.accountId(), boss, part));
                want -= part;
            }
        }
        for (Leg l : legs) sum += l.amount();
        g.taken = e.pay(TxType.RACKET, legs, g.name) ? sum : 0;
        long cut = g.taken * CUT / 100;
        if (d == null || !d.active() || !pay(e, TxType.RACKET, boss, "player:" + g.patron, cut, g.name)) return;
        d.gain += cut;
        d.amount += cut;
    }

    private static boolean pay(Fiscal.Env e, TxType type, String from, String to, long amount, String memo) {
        return amount > 0 && e.balance(from) >= amount && e.pay(type, List.of(new Leg(from, to, amount)), memo);
    }
}
