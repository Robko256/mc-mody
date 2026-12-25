package sk.realms.governance.core;

import java.util.List;
import java.util.Random;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.npc.HouseholdClass;

/** Pravidlá tajnej služby: peniaze, úroveň a úlohy so šancou, ktorú hráč vidí vopred. */
public final class Agents {
    private Agents() {
    }

    public static int level(State s) { return s.agency.on ? s.agency.level : 0; }

    public static long founding() { return PriceLevel.live(3_000); }

    public static long cost(Agency.Mission m) { return PriceLevel.live(m.cost); }

    public static int chance(State s, Agency.Mission m) { return Politics.clamp(40 + s.agency.level * 2 / 3 + (s.agency.chief == null ? 0 : (s.agency.chief.skill - 50) / 3) - m.hard, 5, 95); }

    /** Založí alebo zruší službu, alebo zmení jej podiel na príjme štátu. */
    static Realm.Refusal fund(State s, UUID who, int percent, Fiscal.Env e) {
        Agency a = s.agency;
        if (!Unrest.rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (percent < 0 || percent > Agency.FUNDING) return Realm.Refusal.AMOUNT;
        if (!a.on) {
            if (percent == 0) return Realm.Refusal.SAME;
            if (!pay(s, e, founding())) return Realm.Refusal.MONEY;
            s.agency = a = new Agency();
            a.on = true;
            Random r = new Random(s.id.getMostSignificantBits() + e.day());
            a.chief = Person.cast(Person.random(r, e.day()));
            s.record(e.day(), "agency", a.chief.name);
        } else if (percent == a.funding) return Realm.Refusal.SAME;
        a.funding = percent;
        if (percent == 0) {
            a.on = false;
            a.mission = null;
            s.record(e.day(), "agency.end");
        }
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal send(Realm realm, State s, UUID who, Agency.Mission m, String target, Fiscal.Env e) {
        Agency a = s.agency;
        if (!Unrest.rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (!a.on) return Realm.Refusal.NOT_FOUND;
        if (a.mission != null) return Realm.Refusal.PENDING;
        if (m == Agency.Mission.SMEAR && (!target.matches("\\d{1,6}") || s.party(Integer.parseInt(target)) == null)) return Realm.Refusal.NOT_FOUND;
        if (m.abroad() && realm.nation(target) == null) return Realm.Refusal.NOT_FOUND;
        if (!pay(s, e, cost(m))) return Realm.Refusal.MONEY;
        a.mission = m;
        a.target = target;
        a.ends = e.day() + m.days;
        a.byId = who.toString();
        a.by = s.isHead(who) ? s.headName : s.citizens.containsKey(who) ? s.citizens.get(who).name : "";
        return Realm.Refusal.NONE;
    }

    private static boolean pay(State s, Fiscal.Env e, long sum) {
        if (sum <= 0) return true;
        if (e.balance(s.account()) < sum || !e.pay(TxType.STATE_SPENDING, List.of(new Leg(s.account(), Unrest.home(e, HouseholdClass.MIDDLE), sum)), "agency")) return false;
        Fiscal.today(s, e.day()).out[Spend.ORDER.ordinal()] += sum;
        return true;
    }

    static void day(Realm realm, State s, Fiscal.@Nullable Env e, Random r, long day) {
        Agency a = s.agency;
        if (!a.on) return;
        long sum = Fiscal.daily(s) * a.funding / 100;
        boolean paid = e == null || pay(s, e, sum);
        int target = paid ? Math.min(95, 15 + 8 * a.funding) : 5;
        a.level += Integer.signum(target - a.level) * (paid ? 1 : 2);
        if (a.mission == null || day < a.ends) return;
        Agency.Mission m = a.mission;
        a.mission = null;
        finish(realm, s, a, m, r.nextInt(100) < chance(s, m), day, r);
    }

    static void finish(Realm realm, State s, Agency a, Agency.Mission m, boolean ok, long day, Random r) {
        String key = m.name().toLowerCase(java.util.Locale.ROOT);
        switch (m) {
            case PLOTS -> {
                List<Plot> all = s.plots.stream().filter(p -> !p.known).toList();
                if (!ok) a.report(day, "none");
                else if (all.isEmpty()) a.report(day, "plots.clean");
                else for (Plot p : all) {
                    p.known = true;
                    p.trace = 100;
                    a.report(day, "plots", p.leader, Integer.toString(p.support));
                    s.record(day, "plot.known", p.leader);
                }
            }
            case GANGS -> {
                Gang g = s.gangs.stream().max(java.util.Comparator.comparingInt(x -> x.strength)).orElse(null);
                if (!ok || g == null) a.report(day, "none");
                else {
                    g.strength = Math.max(3, g.strength - 25);
                    if (g.patronName.isEmpty()) a.report(day, "gangs.free", g.name);
                    else a.report(day, "gangs", g.name, g.patronName);
                }
            }
            case SMEAR -> {
                Party p = s.party(a.target.isEmpty() ? 0 : Integer.parseInt(a.target));
                if (p == null) return;
                if (ok) {
                    p.campaign /= 2;
                    p.smear = Math.min(20, p.smear + 10);
                    a.report(day, key, p.name);
                } else {
                    s.scandal += 8;
                    a.report(day, key + ".no", p.name);
                    s.record(day, "agency.caught", p.name);
                }
                Graft.smear(s, a, PriceLevel.live(m.cost), ok ? 10 : 60, day);
            }
            case SPY, TURN -> {
                Nation n = realm.nation(a.target);
                if (n == null) return;
                Relation rel = Diplomacy.relation(realm, Diplomacy.key(s), n.id);
                if (!ok) {
                    rel.grudge += m == Agency.Mission.TURN ? 35 : 14;
                    a.report(day, key + ".no", n.word());
                    s.record(day, "agency.abroad", n.word());
                } else if (m == Agency.Mission.SPY) {
                    rel.intel = day + 28;
                    a.report(day, key, n.word());
                } else {
                    n.crown(r, day);
                    n.order = (n.order + 2 * Diplomacy.order(s)) / 3;
                    n.market = (n.market + 2 * s.constitution.model.market) / 3;
                    rel.grudge = 0;
                    rel.favour = 25;
                    a.report(day, key, n.word(), n.ruler.name);
                }
            }
        }
    }
}
