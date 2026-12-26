package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.Blueprint.Kind;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.build.DistrictService;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Admin.Act;
import sk.realms.civilization.core.Admin.Freedom;
import sk.realms.civilization.core.Admin.Office;
import sk.realms.civilization.core.Admin.Proposal;
import sk.realms.civilization.core.Admin.Steward;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Guest;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Stock;

/**
 * Správcovia: raz za deň si pozrú svoj úrad a buď navrhnú, alebo sami urobia, čo treba. Koľko smú, určuje hráč; výdavok
 * nad štvrtinu pokladnice schvaľuje vždy on.
 */
public final class StewardService {
    static final int SURPLUS = 320, KEEP = 128;

    /** Od koľkých obyvateľov má budova zmysel, v poradí dôležitosti. */
    private static final Map<Kind, Integer> WANTED = new EnumMap<>(Map.ofEntries(Map.entry(Kind.BUILDER, 2), Map.entry(Kind.WAREHOUSE, 2), Map.entry(Kind.FARM, 4), Map.entry(Kind.FORESTER, 4),
            Map.entry(Kind.KITCHEN, 8), Map.entry(Kind.SAWMILL, 10), Map.entry(Kind.MASONRY, 10), Map.entry(Kind.MINE, 12), Map.entry(Kind.SMITHY, 14), Map.entry(Kind.INFIRMARY, 15), Map.entry(Kind.SCHOOL, 15),
            Map.entry(Kind.BAKERY, 16), Map.entry(Kind.TAVERN, 16), Map.entry(Kind.GUARDHOUSE, 20), Map.entry(Kind.MARKET, 20), Map.entry(Kind.BREWERY, 24), Map.entry(Kind.CEMETERY, 25), Map.entry(Kind.TREASURY, 30), Map.entry(Kind.CHURCH, 35), Map.entry(Kind.OFFICE, 40), Map.entry(Kind.BATHS, 30), Map.entry(Kind.ARENA, 60), Map.entry(Kind.ACADEMY, 50)));

    private StewardService() {
    }

    // ------------------------------------------------------------------ vymenovanie

    /** Úrad bez správcu a správca bez úradu nemôžu ostať (odchod, smrť, zmena práce). */
    static void clean(Settlement s, List<Citizen> people) {
        Admin a = s.admin();
        if (!a.stewards.isEmpty()) a.stewards.entrySet().removeIf(e -> people.stream().noneMatch(c -> c.id().equals(e.getValue().who()) && c.job() == Job.STEWARD && !c.child()));
        for (Citizen c : people) if (c.job() == Job.STEWARD && a.officeOf(c.id()) == null) {
            c.setJob(Job.NONE);
            c.setChosen(false);
        }
        if (!a.proposals.isEmpty()) a.proposals.removeIf(p -> !a.stewards.containsKey(p.office()));
    }

    /** Vymenuje správcu; {@code null} úrad uvoľní. Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String appoint(CivilizationState state, Settlement s, Office office, UUID who) {
        Admin a = s.admin();
        Steward old = a.stewards.get(office);
        Citizen c = who == null ? null : state.citizen(who);
        if (who != null && (c == null || !c.settlement().equals(s.id()) || c.child())) return "realms_civilization.steward.nobody";
        if (c != null) {
            Office other = a.officeOf(who);
            if (other != null) a.stewards.remove(other);
            c.setJob(Job.STEWARD);
            c.setChosen(true);
            a.stewards.put(office, new Steward(who, old == null ? Freedom.ADVISES : old.freedom(), old == null ? 100 : old.limit()));
        } else {
            a.stewards.remove(office);
        }
        clean(s, state.citizensOf(s));
        return "";
    }

    // ------------------------------------------------------------------ denná práca

    static void day(ServerLevel level, Settlement s, long day) {
        Admin a = s.admin();
        CivilizationState state = CivilizationService.state(level.getServer());
        clean(s, state.citizensOf(s));
        if (a.stewards.isEmpty()) return;
        List<Proposal> old = List.copyOf(a.proposals);
        a.proposals.clear();
        int waiting = 0;
        for (Office office : Office.values()) {
            Steward st = a.stewards.get(office);
            if (st == null) continue;
            Citizen who = healthy(state, a, st);
            if (who == null) continue;
            who.worked = true;
            List<Proposal> ideas = switch (office) {
                case CITY -> city(level, state, s);
                case STORE -> store(level, state, s);
                case BUILD -> build(level, state, s);
            };
            long spent = 0;
            for (Proposal p : ideas) {
                if (allowed(level.getServer(), s, st, p, spent)) {
                    if (perform(level, s, p).isEmpty()) {
                        spent += p.cost();
                        a.write(new Admin.Entry(day, office, p.act(), label(p), p.amount(), p.cost(), false));
                    }
                } else if (a.proposals.size() < Admin.MAX_PROPOSALS) {
                    a.proposals.add(p);
                    if (old.stream().noneMatch(p::same)) waiting++;
                }
            }
        }
        if (waiting > 0) CivilizationService.tell(level.getServer(), s, Component.translatable("realms_civilization.steward.proposes", waiting));
    }

    /** Kto dnes úrad vedie: správca, a keď je chorý, zdravý správca iného úradu. {@code null} = chorí sú všetci. */
    private static Citizen healthy(CivilizationState state, Admin a, Steward own) {
        Citizen c = state.citizen(own.who());
        if (c != null && c.sick == 0) return c;
        for (Steward other : a.stewards.values()) {
            Citizen o = state.citizen(other.who());
            if (o != null && o.sick == 0) return o;
        }
        return null;
    }

    private static boolean allowed(MinecraftServer server, Settlement s, Steward st, Proposal p, long spent) {
        if (st.freedom() == Freedom.ADVISES) return false;
        if (p.cost() > 0 && spent + p.cost() > MoneyService.balance(server, s) / 4) return false;
        if (st.freedom() == Freedom.ACTS) return true;
        return p.act() != Act.BUILD && p.act() != Act.EXPAND && spent + p.cost() <= st.limit();
    }

    /** Hosť je v návrhu ako „id|meno“; do denníka patrí len meno. */
    public static String label(Proposal p) { return p.act() == Act.GUEST ? p.what().substring(p.what().indexOf('|') + 1) : p.what(); }

    private static List<Proposal> city(ServerLevel level, CivilizationState state, Settlement s) {
        List<Proposal> out = new ArrayList<>();
        List<Citizen> people = state.citizensOf(s);
        int per = CivilizationConfig.nutritionPerDay(), free = Housing.freeBeds(s, people.size());
        long food = CivilizationService.food(s), need = Math.max(1, CivilizationService.need(people, per));
        if (s.migration() != MigrationMode.CLOSED && food < 2 * need) out.add(Proposal.of(Office.CITY, Act.MIGRATION, "", MigrationMode.CLOSED.ordinal(), 0));
        else if (s.migration() == MigrationMode.CLOSED && free > 0 && food >= (long) (CivilizationConfig.foodReserveDays() + 2) * need) out.add(Proposal.of(Office.CITY, Act.MIGRATION, "", MigrationMode.OPEN.ordinal(), 0));
        if (free > 0 && food >= 3 * need) for (Guest g : s.guests()) if (s.stock().count(g.wish()) >= 2L * g.count()) {
            out.add(Proposal.of(Office.CITY, Act.GUEST, g.citizen().id() + "|" + g.citizen().fullName(), g.count(), 0));
            break;
        }
        Budget b = s.budget();
        if (b.open && !b.days.isEmpty() && !people.isEmpty()) {
            Budget.Day last = b.days.getLast();
            long balance = MoneyService.balance(level.getServer(), s), out1 = Math.max(1, last.total(false)), wages = last.of(Budget.Flow.WAGES);
            int rate = b.rate(Budget.Rate.WAGE), mood = people.stream().mapToInt(c -> c.mood).sum() / people.size();
            if (mood < 45 && balance > 20 * out1 && rate + 5 <= Budget.Rate.WAGE.max) out.add(Proposal.of(Office.CITY, Act.WAGE, "", rate + 5, wages * 5 / Math.max(5, rate)));
            else if (balance < 5 * out1 && last.total(true) < out1 && rate > 10) out.add(Proposal.of(Office.CITY, Act.WAGE, "", rate - 5, 0));
        }
        // Hranice sa posúvajú, až keď je územie naozaj zastavané.
        long built = 0, side = 2L * s.radius() + 1;
        for (Site x : state.sitesOf(s.id())) if (x.box() != null) built += (long) x.box().getXSpan() * x.box().getZSpan();
        if (built * 5 >= side * side && TownService.expandProblem(state, s).isEmpty()) out.add(Proposal.of(Office.CITY, Act.EXPAND, "", TownService.nextRadius(s), 0));
        return out;
    }

    private static List<Proposal> store(ServerLevel level, CivilizationState state, Settlement s) {
        List<Proposal> out = new ArrayList<>();
        if (!s.budget().open || CivilizationService.firstOf(state, s, Kind.MARKET) == null) return out;
        List<Citizen> people = state.citizensOf(s);
        Map<Material, Integer> need = new EnumMap<>(Material.class);
        for (Site x : state.sitesOf(s.id())) x.need.forEach((m, n) -> need.merge(m, n, Integer::sum));
        for (var e : need.entrySet()) {
            int lack = Material.pieces(e.getValue() - s.stock().units(e.getKey()));
            if (lack > 0) buy(level.getServer(), s, e.getKey().item(), Math.min(512, Material.pieces(e.getValue())), lack, out);
        }
        long day = CivilizationService.need(people, CivilizationConfig.nutritionPerDay()), food = CivilizationService.food(s);
        if (food < 3 * day) {
            int each = Math.max(1, CivilizationService.nutrition(new net.minecraft.world.item.ItemStackTemplate(Items.BREAD))), want = (int) Math.min(512, 5 * day / each);
            buy(level.getServer(), s, Items.BREAD, want, want, out);
        }
        if (out.size() < 3) for (Stock.Line l : s.stock().lines()) {
            Item item = l.item().create().getItem();
            String good = id(item);
            if (out.size() >= 3) break;
            if (l.count() < SURPLUS || !l.item().components().isEmpty() || !MoneyService.tradable(good) || s.budget().deal(good).trade() != Budget.Trade.NONE) continue;
            // Čo potrebujú rozostavané stavby, sa nepredáva.
            boolean used = false;
            for (Material m : need.keySet()) used |= m.accepts(l.item());
            if (!used) out.add(Proposal.of(Office.STORE, Act.SELL, good, KEEP, 0));
        }
        return out;
    }

    private static void buy(MinecraftServer server, Settlement s, Item item, int keep, int lack, List<Proposal> out) {
        String good = id(item);
        if (!MoneyService.tradable(good)) return;
        Budget.Deal d = s.budget().deal(good);
        if (d.trade().buys() && d.keep() >= keep) return;
        out.add(Proposal.of(Office.STORE, Act.BUY, good, keep, (MoneyService.price(server, good)[1] * lack + 99) / 100));
    }

    private static String id(Item item) { return BuiltInRegistries.ITEM.getKey(item).toString(); }

    private static List<Proposal> build(ServerLevel level, CivilizationState state, Settlement s) {
        List<Site> sites = state.sitesOf(s.id());
        if (sites.stream().filter(x -> !x.done()).count() >= 2) return List.of();
        int people = s.citizens().size();
        List<Kind> ideas = new ArrayList<>();
        int coming = 0;
        for (Site x : sites) if (!x.done() && x.kind() != null && x.kind().home()) coming += Blueprint.get(x.plan()).beds();
        boolean homes = Housing.freeBeds(s, people) + coming < 2 + people / 12;
        for (var e : WANTED.entrySet().stream().sorted(Map.Entry.<Kind, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).toList()) {
            if (e.getValue() <= people && sites.stream().noneMatch(x -> x.kind() == e.getKey())) ideas.add(e.getKey());
        }
        // Najprv staviteľ a sklad, potom bývanie, až potom ostatné.
        if (homes) ideas.add(Math.min(ideas.size(), (int) ideas.stream().filter(k -> k == Kind.BUILDER || k == Kind.WAREHOUSE).count()), people < 12 ? Kind.HOUSE : Kind.LARGE_HOUSE);
        for (Kind k : ideas.stream().limit(2).toList()) {
            Blueprint plan = Blueprint.of(s.focus(), k, (int) sites.stream().filter(x -> x.kind() != null && x.kind().home()).count());
            DistrictService.Lot lot = plan == null ? null : DistrictService.spot(level, s, plan);
            if (lot != null) return List.of(new Proposal(UUID.randomUUID(), Office.BUILD, Act.BUILD, plan.id(), plan.beds(), 0, Optional.of(lot.origin()), lot.facing().get2DDataValue()));
        }
        return List.of();
    }

    // ------------------------------------------------------------------ vykonanie

    /** Urobí, čo je v návrhu. Vráti dôvod odmietnutia, alebo prázdny text. */
    static String perform(ServerLevel level, Settlement s, Proposal p) {
        Budget b = s.budget();
        switch (p.act()) {
            case MIGRATION -> s.setMigration(MigrationMode.values()[Math.floorMod(p.amount(), MigrationMode.values().length)]);
            case WAGE -> b.setRate(Budget.Rate.WAGE, p.amount());
            case EXPAND -> {
                return TownService.nextRadius(s) != p.amount() ? "realms_civilization.steward.old" : TownService.expand(level, s);
            }
            case GUEST -> {
                return CivilizationService.accept(level, s, UUID.fromString(p.what().substring(0, p.what().indexOf('|'))));
            }
            case BUY, SELL -> {
                if (!MoneyService.tradable(p.what())) return "realms_civilization.steward.old";
                Budget.Deal d = b.deal(p.what());
                boolean both = p.act() == Act.BUY ? d.trade().sells() : d.trade().buys();
                b.deals.put(p.what(), new Budget.Deal(both ? Budget.Trade.BOTH : p.act() == Act.BUY ? Budget.Trade.BUY : Budget.Trade.SELL, p.amount(), d.units(), d.money()));
            }
            case BUILD -> {
                Blueprint plan = Blueprint.get(p.what());
                if (plan == null || p.at().isEmpty()) return "realms_civilization.steward.old";
                return BuildSite.order(level, s, plan, p.at().get(), Direction.from2DDataValue(p.facing()));
            }
        }
        return "";
    }

    /** Hráč návrh prijal alebo odmietol. */
    public static String decide(ServerLevel level, Settlement s, UUID id, boolean yes) {
        Admin a = s.admin();
        Proposal p = a.proposals.stream().filter(x -> x.id().equals(id)).findFirst().orElse(null);
        if (p == null) return "realms_civilization.steward.old";
        a.proposals.remove(p);
        if (!yes) return "";
        String problem = perform(level, s, p);
        if (problem.isEmpty()) a.write(new Admin.Entry(CivilizationService.day(level.getServer()), p.office(), p.act(), label(p), p.amount(), p.cost(), true));
        return problem;
    }

    /** Len testy a snímky: deň správcov bez čakania na úsvit. */
    public static void devDay(ServerLevel level, Settlement s) { day(level, s, CivilizationService.day(level.getServer())); }
}
