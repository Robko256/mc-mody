package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.InfraService;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Housing;
import sk.realms.civilization.core.Infra;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;

/** Rodiny vo svete: premietne denný výpočet {@link People} do osady, svadby, pohreby, školu, ošetrovňu a lavičky. */
public final class FamilyService {
    /** Svadba a pohreb trvajú dve minúty denného svetla. */
    static final int GATHERING = 120;

    private FamilyService() {
    }

    /** Denná dávka: prepočet ľudí, zápis udalostí a správy vlastníkovi. */
    static People.Day day(ServerLevel level, Settlement s, long day, boolean food, Random rng) {
        CivilizationState state = CivilizationService.state(level.getServer());
        List<Citizen> citizens = new ArrayList<>(state.citizensOf(s));
        int adults = (int) citizens.stream().filter(c -> !c.child()).count();
        int beds = Math.max(0, s.beds().size() - citizens.size());
        if (citizens.size() >= CivilizationService.cap(s)) beds = 0;
        int[] school = care(state, s, Blueprint.Kind.SCHOOL), cure = care(state, s, Blueprint.Kind.INFIRMARY);
        People.Town town = new People.Town(s.id(), day, CivilizationService.time(level.getServer()), beds, food, CivilizationConfig.death(), s.migration() != MigrationMode.CLOSED,
                school[0], school[1], cure[0], cure[1], CivilizationService.firstOf(state, s, Blueprint.Kind.CEMETERY) != null,
                Math.max(InfraService.lit(level, s), 0), InfraService.percent(s, Infra.SQUARE) == 100, adults >= 8, s.budget().open ? s.budget().rate(Budget.Rate.WAGE) : 0);
        People.Day d = People.day(citizens, town, rng);
        for (Citizen c : d.dead) gone(level, state, s, c, true);
        for (Citizen c : d.left) gone(level, state, s, c, false);
        for (Citizen c : d.born) {
            Citizen parent = c.parents.isEmpty() ? null : state.citizen(c.parents.getFirst());
            if (parent != null) c.species = parent.species;
            state.addCitizen(c);
            Hooks.citizen(level.getServer(), c, sk.realms.civilization.api.CitizenEvent.Kind.BORN);
        }
        for (LifeEvent e : d.events) {
            s.record(e);
            Component text = Component.translatable(e.kind().translationKey(), e.who(), e.other(), e.years());
            if (e.kind() != LifeEvent.Kind.ADULT) CivilizationService.tell(level.getServer(), s, text);
        }
        if (!d.gloomy.isEmpty()) CivilizationService.tell(level.getServer(), s, Component.translatable("realms_civilization.gloom.warning", d.gloomy.getFirst().fullName(), d.gloomy.size()));
        gather(level, state, s, d);
        return d;
    }

    private static void gone(ServerLevel level, CivilizationState state, Settlement s, Citizen c, boolean died) {
        MoneyService.gone(level.getServer(), s, c, died);
        if (died) {
            MindLink.mourn(level.getServer(), c, c.partner, state.citizensOf(s));
            LivesService.died(level.getServer(), s, c);
        }
        CivilizationService.discardBody(level, c);
        state.removeCitizen(c.id());
        Hooks.citizen(level.getServer(), c, died ? sk.realms.civilization.api.CitizenEvent.Kind.DIED : sk.realms.civilization.api.CitizenEvent.Kind.LEFT);
    }

    /** Lôžka, ktoré dnes ostanú na odvykanie: obsluhované miesta bez chorých. Bez liečiteľa žiadne. */
    static int detoxBeds(CivilizationState state, Settlement s) {
        int room = Math.min(care(state, s, Blueprint.Kind.INFIRMARY)[0], s.careBeds.size());
        for (Citizen c : state.citizensOf(s)) if (c.sick > 0) room--;
        return Math.max(0, room);
    }

    /** Smrť mimo staroby (vojna gangov, návyk): pohreb, smútok rodiny a zápis v kronike. */
    static void bury(ServerLevel level, Settlement s, Citizen c, long day) {
        CivilizationState state = CivilizationService.state(level.getServer());
        People.Day d = new People.Day();
        d.dead.add(c);
        for (Citizen o : state.citizensOf(s)) {
            boolean partner = c.id().equals(o.partner);
            if (partner || o.parents.contains(c.id()) || c.parents.contains(o.id())) o.grief = People.GRIEF_DAYS;
            if (partner) o.partner = null;
        }
        s.record(new LifeEvent(day, LifeEvent.Kind.DEATH, c.fullName(), "", c.years));
        gone(level, state, s, c, true);
        gather(level, state, s, d);
    }

    /** Zomrel cudzou mocou; {@code erased} = bez pohrebu a smútku, nikto si naňho nespomenie. */
    static void taken(ServerLevel level, Settlement s, Citizen c, boolean erased) {
        if (!erased) {
            bury(level, s, c, CivilizationService.day(level.getServer()));
            return;
        }
        CivilizationState state = CivilizationService.state(level.getServer());
        for (Citizen o : state.citizensOf(s)) if (c.id().equals(o.partner)) o.partner = null;
        CivilizationService.discardBody(level, c);
        gone(level, state, s, c, false);
    }

    /** Miesta (žiaci, pacienti) a priemerná práca obsluhy v percentách. */
    private static int[] care(CivilizationState state, Settlement s, Blueprint.Kind kind) {
        int room = 0, work = 0, staff = 0;
        List<Citizen> people = state.citizensOf(s);
        for (Site x : state.sitesOf(s.id())) {
            if (x.kind() != kind || !x.working()) continue;
            for (Citizen c : people) if (x.id().equals(c.work()) && !c.laid()) {
                room += kind.care();
                work += c.output();
                staff++;
            }
        }
        return new int[]{room, staff == 0 ? 0 : work / staff};
    }

    // ------------------------------------------------------------------ svadby a pohreby

    static void gather(ServerLevel level, CivilizationState state, Settlement s, People.Day d) {
        List<Citizen> all = state.citizensOf(s);
        Site cemetery = CivilizationService.firstOf(state, s, Blueprint.Kind.CEMETERY);
        var chapel = sk.realms.civilization.api.CivilizationApi.chapel();
        BlockPos altar = chapel == null ? null : chapel.altar(level.getServer(), s.id());
        if (!d.dead.isEmpty() && cemetery != null && cemetery.desk() != null) {
            List<UUID> who = new ArrayList<>();
            for (Citizen c : all) if (c.grief == People.GRIEF_DAYS) who.add(c.id());
            List<UUID> crowd = crowd(who, all);
            if (altar != null) chapel.held(level.getServer(), s.id(), "death", d.dead.stream().map(Citizen::id).toList(), crowd);
            s.gatherings.add(new Settlement.Gathering(LifeEvent.Kind.DEATH, crowd, yard(cemetery), GATHERING));
        }
        if (!d.wed.isEmpty()) {
            List<UUID> who = new ArrayList<>(d.wed.stream().limit(2).map(Citizen::id).toList());
            List<UUID> crowd = crowd(who, all);
            if (altar != null) chapel.held(level.getServer(), s.id(), "wedding", who, crowd);
            // S kostolom je sobáš pri oltári a po ňom hostina v krčme.
            Settlement.Gathering vows = new Settlement.Gathering(LifeEvent.Kind.WEDDING, crowd, altar != null ? altar : square(s), GATHERING);
            // Farár a mladomanželia stoja pri oltári.
            if (altar != null) vows.front = front(crowd, who);
            s.gatherings.add(vows);
            Site tavern = CivilizationService.firstOf(state, s, Blueprint.Kind.TAVERN);
            if (altar != null && tavern != null && tavern.desk() != null) s.gatherings.add(new Settlement.Gathering(LifeEvent.Kind.FEAST, crowd, tavern.desk(), GATHERING));
        }
        if (altar != null && !d.born.isEmpty()) {
            Citizen child = d.born.getFirst();
            List<UUID> who = new ArrayList<>(List.of(child.id()));
            who.addAll(child.parents);
            chapel.held(level.getServer(), s.id(), "birth", List.of(child.id()), who);
            s.gatherings.add(new Settlement.Gathering(LifeEvent.Kind.BIRTH, who, altar, GATHERING));
        }
        while (s.gatherings.size() > 5) s.gatherings.removeFirst();
    }

    /** Koľko prvých ľudí v zozname patrí k obradu: všetko po posledného z {@code main}. */
    private static int front(List<UUID> crowd, List<UUID> main) {
        return main.stream().mapToInt(crowd::indexOf).max().orElse(-1) + 1;
    }

    /** Najbližší a k nim zopár susedov, aby sa nezastavila celá osada. */
    private static List<UUID> crowd(List<UUID> near, List<Citizen> all) {
        List<UUID> who = new ArrayList<>(near);
        // Najprv tí, čo práve nemajú prácu: svadba nesmie vyprázdniť dielne.
        for (boolean busy : new boolean[]{false, true}) for (Citizen c : all) if (who.size() < 14 && c.job().workplace() == busy && c.sick == 0 && !who.contains(c.id())) who.add(c.id());
        return who;
    }

    /** Miesto v lavici pre {@code n}-tého hosťa, od oltára dozadu; {@code null}, keď už nie je kam. */
    static BlockPos pew(ServerLevel level, Settlement.Gathering g, int n) {
        if (g.pews == null) {
            List<BlockPos> seats = new ArrayList<>();
            for (BlockPos p : BlockPos.betweenClosed(g.at.offset(-14, -2, -22), g.at.offset(14, 1, 22)))
                if (p.distSqr(g.at) <= 22 * 22 && level.getBlockState(p).getBlock() instanceof sk.realms.civilization.content.Furniture.Seat) seats.add(p.immutable());
            seats.sort(java.util.Comparator.comparingDouble((BlockPos p) -> p.distSqr(g.at)).thenComparingLong(BlockPos::asLong));
            g.pews = seats;
        }
        return n >= 0 && n < g.pews.size() ? g.pews.get(n) : null;
    }

    /** Dvor cintorína pred kaplnkou: pri pamätnej stene je na smútočný zástup málo miesta. */
    private static BlockPos yard(Site cemetery) {
        return cemetery.origin().relative(cemetery.facing(), 4);
    }

    private static BlockPos square(Settlement s) {
        for (Fitting f : s.fittings()) if (f.done && (f.kind == Fitting.Kind.FOUNTAIN || f.kind == Fitting.Kind.WELL)) return f.pos.relative(f.dir, 3);
        return s.hall();
    }

    /** Len vývoj a testy: obyvateľ zomrie. */
    public static void devDie(ServerLevel level, Settlement s, Citizen c) { bury(level, s, c, CivilizationService.day(level.getServer())); }

    /** Len vývoj a testy: usporiada svadbu alebo pohreb hneď. */
    public static void devGather(ServerLevel level, Settlement s, LifeEvent.Kind kind, List<Citizen> near) {
        CivilizationState state = CivilizationService.state(level.getServer());
        Site c = CivilizationService.firstOf(state, s, Blueprint.Kind.CEMETERY);
        s.gatherings.add(new Settlement.Gathering(kind, crowd(near.stream().map(Citizen::id).toList(), state.citizensOf(s)), kind == LifeEvent.Kind.DEATH && c != null ? yard(c) : square(s), GATHERING * 5));
    }

    /** Raz za sekundu: odpočet zhromaždenia (len za svetla) a srdiečka nad novomanželmi. */
    static void second(ServerLevel level, Settlement s) {
        Settlement.Gathering g = s.gatherings.peekFirst();
        if (g == null || level.isDarkOutside()) return;
        if (--g.left <= 0) {
            s.gatherings.removeFirst();
            return;
        }
        if (g.kind != LifeEvent.Kind.WEDDING) return;
        CivilizationState state = CivilizationService.state(level.getServer());
        int from = g.front > 2 ? g.front - 2 : 0;
        for (UUID id : g.people.subList(from, Math.min(from + 2, g.people.size()))) {
            Citizen c = state.person(id);
            Entity e = c == null || c.body() == null ? null : level.getEntity(c.body());
            if (e != null) level.sendParticles(ParticleTypes.HEART, e.getX(), e.getY() + e.getBbHeight() + 0.3, e.getZ(), 1, 0.3, 0.2, 0.3, 0);
        }
    }

    // ------------------------------------------------------------------ kde kto je

    /** Miesto na lavičke pre seniora: každý má svoju, podľa poradia. {@code null}, ak na neho nevyšla. */
    static Fitting bench(Settlement s, Citizen c, List<Citizen> all) {
        int n = 0;
        for (Citizen o : all) {
            if (o == c) break;
            if (o.elder() && !o.job().workplace()) n++;
        }
        for (Fitting f : s.fittings()) if (f.kind == Fitting.Kind.BENCH && f.done && n-- == 0) return f;
        return null;
    }

    /** Večerná prechádzka páru: každý druhý pár má svoje miesto pri lavičke alebo lampe. {@code null}, ak dnes nejde. */
    static BlockPos stroll(Settlement s, Citizen c) {
        if (c.partner == null || c.child() || c.laid() || !s.citizens().contains(c.partner)) return null;
        int pair = c.id().hashCode() ^ c.partner.hashCode();
        if ((pair >>> 4 & 1) == 0) return null;
        List<Fitting> spots = s.fittings().stream().filter(f -> f.done && (f.kind == Fitting.Kind.BENCH || f.kind == Fitting.Kind.LAMP)).toList();
        return spots.isEmpty() ? null : spots.get(Math.floorMod(pair, spots.size())).pos;
    }

    /** Lôžka ošetrovne dostanú chorí v poradí, v akom ich lieči denný výpočet. */
    static void patients(CivilizationState state, Settlement s) {
        int room = Math.min(care(state, s, Blueprint.Kind.INFIRMARY)[0], s.careBeds.size());
        int n = 0;
        List<Citizen> all = state.citizensOf(s);
        for (Citizen c : all) c.careBed = null;
        for (Citizen c : People.patients(all)) if (n < room) c.careBed = s.careBeds.get(n++);
        for (Citizen c : all) if (c.sick == 0 && c.habit.detox > 0 && n < s.careBeds.size()) c.careBed = s.careBeds.get(n++);
    }

    /** Dospelí s vlastnou posteľou, ktorí majú partnera alebo deti, bývajú s nimi. */
    static void house(Settlement s, List<Citizen> citizens, Map<BlockPos, UUID> where) {
        for (Citizen c : citizens) c.homeSite = c.home() == null ? null : where.get(c.home());
        Housing.reunite(s, citizens, where::get);
        for (Citizen c : citizens) c.homeSite = c.home() == null ? null : where.get(c.home());
    }

    // ------------------------------------------------------------------ príchod rodiny

    /** Prisťahovalec, vo väčšej osade občas celá rodina (najviac {@code room} ľudí). */
    static List<Citizen> arrive(ServerLevel level, Settlement s, Random rng, int population, int room, long day) {
        List<Citizen> came = new ArrayList<>();
        Citizen a = CivilizationService.addCitizen(level.getServer(), s, rng, rng.nextBoolean(), Role.SETTLER, null, 18 + rng.nextInt(30));
        came.add(a);
        if (population >= 6 && room >= 2 && rng.nextInt(100) < 35) {
            Citizen b = CivilizationService.addCitizen(level.getServer(), s, rng, People.partnerFemale(a, rng), Role.SETTLER, null, Math.max(18, a.years - 4 + rng.nextInt(9)));
            People.marry(a, b);
            came.add(b);
            int kids = Math.min(room - 2, rng.nextInt(4) - 1), oldest = Math.min(a.years, b.years) - 18;
            for (int i = 0; i < kids && oldest >= 1; i++) {
                Citizen k = CivilizationService.addCitizen(level.getServer(), s, rng, rng.nextBoolean(), Role.SETTLER, a.lastName(), 1 + rng.nextInt(Math.min(13, oldest)));
                k.setLastName(sk.realms.civilization.core.Names.family(a.lastName(), k.female()));
                k.parents.add(a.id());
                k.parents.add(b.id());
                came.add(k);
            }
            a.lastBirth = b.lastBirth = day;
        }
        s.record(new LifeEvent(day, LifeEvent.Kind.ARRIVED, a.fullName(), "", came.size()));
        return came;
    }
}
