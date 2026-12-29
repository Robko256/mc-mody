package sk.realms.civilization.api;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Species;
import sk.realms.civilization.world.CivSavedData;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.Hooks;
import sk.realms.civilization.world.InstitutionService;

/**
 * Verejné rozhranie Civilization pre ostatné mody REALMS. Iné mody nečítajú SavedData Civilization priamo, len toto rozhranie,
 * {@link InstitutionRules} a udalosti {@link CitizenEvent} a {@link SettlementEvent}. Čítanie a zmeny volať len na serveri,
 * registrácie pri štarte modu. Vlastné údaje o ľuďoch si každý mod vedie sám podľa {@link Person#id()}.
 */
public final class CivilizationApi {
    private CivilizationApi() {
    }

    // ------------------------------------------------------------------ čítanie

    /** Základné údaje osady: stabilné ID, vlastník, stred a polomer územia (štvorec), počet obyvateľov. */
    public record SettlementInfo(UUID id, String name, UUID owner, BlockPos center, int radius, int population) {
    }

    /** Obyvateľ. {@code job} je kľúč povolania ({@code priest}), {@code skill} jeho zručnosť v %, {@code species} prázdne = človek. */
    public record Person(UUID id, UUID settlement, String name, int years, boolean female, String job, int skill, @Nullable UUID work, int mood, int health, String species) {
        public boolean adult() { return years >= Citizen.ADULT; }
    }

    /** Hotová budova. {@code kind} je kľúč druhu ({@code church}), {@code desk} pult, {@code staff} zamestnanci. */
    public record Building(UUID id, UUID settlement, String kind, BlockPos origin, Direction facing, @Nullable BlockPos desk, List<UUID> staff) {
    }

    /** Osada, v ktorej území leží blok (Svet; ostatné dimenzie zatiaľ nemajú osady). */
    public static Optional<SettlementInfo> settlementAt(MinecraftServer server, BlockPos pos) { return state(server).at(pos).map(CivilizationApi::info); }

    public static Optional<SettlementInfo> settlement(MinecraftServer server, UUID id) { return Optional.ofNullable(state(server).settlement(id)).map(CivilizationApi::info); }

    public static List<SettlementInfo> settlements(MinecraftServer server) {
        List<SettlementInfo> out = new java.util.ArrayList<>();
        for (Settlement s : state(server).settlements()) out.add(info(s));
        return out;
    }

    public static List<Person> people(MinecraftServer server, UUID settlement) {
        Settlement s = state(server).settlement(settlement);
        return s == null ? List.of() : state(server).citizensOf(s).stream().map(CivilizationApi::info).toList();
    }

    public static Optional<Person> person(MinecraftServer server, UUID id) { return Optional.ofNullable(state(server).citizen(id)).map(CivilizationApi::info); }

    /** Hotové budovy osady; {@code kind} prázdne = všetky. */
    public static List<Building> buildings(MinecraftServer server, UUID settlement, String kind) {
        CivilizationState state = state(server);
        return state.sitesOf(settlement).stream().filter(x -> x.done() && x.kind() != null && (kind.isEmpty() || x.kind().key().equals(kind))).map(x -> info(state, x)).toList();
    }

    public static long stock(MinecraftServer server, UUID settlement, Item item) {
        Settlement s = state(server).settlement(settlement);
        return s == null ? 0 : s.stock().count(new net.minecraft.world.item.ItemStackTemplate(item));
    }

    // ------------------------------------------------------------------ zmeny

    /** Vezme zo skladu presne {@code count} kusov, alebo nič. */
    public static boolean take(MinecraftServer server, UUID settlement, Item item, int count) { return InstitutionService.take(server, state(server).settlement(settlement), item, count); }

    /** Pridá do skladu, koľko sa zmestí; vráti počet uložených kusov. Zvyšok si volajúci musí nechať. */
    public static int give(MinecraftServer server, UUID settlement, Item item, int count) { return InstitutionService.give(server, state(server).settlement(settlement), item, count); }

    /** Prídu noví dospelí obyvatelia daného druhu, najviac po strop osady; vráti ich. */
    public static List<Person> settle(MinecraftServer server, UUID settlement, String species, int count) {
        return InstitutionService.settle(server, state(server).settlement(settlement), species, count).stream().map(CivilizationApi::info).toList();
    }

    /**
     * Cudzie sídlo bez hráča (World): {@code owner} je stabilné ID civilizácie, {@code ownerName} jej meno. Prázdne, ak by sa
     * územie prekrývalo s iným sídlom. Budovy a ľudí pridajú {@link #build} a {@link #settle}.
     */
    public static Optional<SettlementInfo> found(MinecraftServer server, UUID owner, String ownerName, String name, BlockPos hall, int radius) {
        return Optional.ofNullable(InstitutionService.foundForeign(server, owner, ownerName, name, hall, radius)).map(CivilizationApi::info);
    }

    /** Zadá stavbu do poradia osady; {@code style} je kľúč zamerania ({@code harbor}). Vráti dôvod odmietnutia, alebo prázdny text. */
    public static String build(MinecraftServer server, UUID settlement, String style, String kind, BlockPos origin, Direction facing) {
        return InstitutionService.order(server, state(server).settlement(settlement), style, kind, origin, facing);
    }

    // ------------------------------------------------------------------ registrácie

    private static final Map<Blueprint.Kind, InstitutionRules> RULES = new java.util.concurrent.ConcurrentHashMap<>();

    /** Prevezme pravidlá inštitúcie: {@code port}, {@code shipyard}, {@code church}, {@code academy} alebo {@code office}; {@code null} ich vráti. */
    public static void setRules(String kind, @Nullable InstitutionRules rules) {
        for (Blueprint.Kind k : Blueprint.Kind.values()) if (k.institution() && k.key().equals(kind)) {
            if (rules == null) RULES.remove(k);
            else RULES.put(k, rules);
            return;
        }
        throw new IllegalArgumentException("Nie je inštitúcia: " + kind);
    }

    public static @Nullable InstitutionRules rules(Blueprint.Kind kind) { return RULES.get(kind); }

    /** Od koho je dôvod spokojnosti; hráč ho vidí na karte obyvateľa. */
    public enum MoodFrom {
        FAITH(Mood.Reason.FAITH), MAGIC(Mood.Reason.MAGIC), LAW(Mood.Reason.LAW), WORLD(Mood.Reason.WORLD);

        public final Mood.Reason reason;

        MoodFrom(Mood.Reason reason) { this.reason = reason; }
    }

    /** Najviac toľko bodov spokojnosti smie jeden mod pridať alebo ubrať. */
    public static final int MOOD_LIMIT = 15;

    @FunctionalInterface
    public interface MoodSource {
        /** Body spokojnosti pre jedného človeka, 0 = nič. Volá sa raz za herný deň. */
        int points(MinecraftServer server, Person person);
    }

    private static final Map<MoodFrom, MoodSource> MOODS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void setMood(MoodFrom from, @Nullable MoodSource source) {
        if (source == null) MOODS.remove(from);
        else MOODS.put(from, source);
    }

    public static Map<MoodFrom, MoodSource> moods() { return MOODS; }

    @FunctionalInterface
    public interface Freight {
        /** Čas cesty tovaru medzi sídlami v tikoch; {@code usual} je čas podľa Civilization. */
        long ticks(MinecraftServer server, SettlementInfo from, SettlementInfo to, boolean sea, long usual);
    }

    private static @Nullable Freight freight;

    /** Maritime: skutočná plavba medzi prístavmi. */
    public static void setFreight(@Nullable Freight f) { freight = f; }

    public static @Nullable Freight freight() { return freight; }

    /** Čo osada odviedla štátu: {@code paid} v €, {@code rate} sadzba v %. */
    public record Tax(String state, int rate, long paid) {
    }

    @FunctionalInterface
    public interface Taxes {
        /** Vyberie dennú daň z účtu {@code account}; {@code collected} = koľko % dane sa podarí vybrať. {@code null} = osada nie je v štáte. */
        @Nullable Tax collect(MinecraftServer server, SettlementInfo settlement, String account, long wages, int collected);
    }

    private static @Nullable Taxes taxes;

    public static void setTaxes(@Nullable Taxes t) { taxes = t; }

    public static @Nullable Taxes taxes() { return taxes; }

    private static java.util.function.@Nullable ToLongBiFunction<MinecraftServer, String> grants;

    /** Štát tadiaľto povie, koľko poslal do pokladnice sídla od posledného opýtania. */
    public static void setGrants(java.util.function.@Nullable ToLongBiFunction<MinecraftServer, String> g) { grants = g; }

    public static java.util.function.@Nullable ToLongBiFunction<MinecraftServer, String> grants() { return grants; }

    /** Tajný kult (Religion): jeho člen v osade má tajomstvo, na ktoré sa dá v noci prísť. */
    public interface Faith {
        /** Patrí človek niektorému kultu? */
        boolean member(MinecraftServer server, UUID person);

        /** Slúži práve tomuto hráčovi? Vlastného boha sa človek neskrýva. */
        boolean serves(MinecraftServer server, UUID person, net.minecraft.server.level.ServerPlayer god);

        /** Hráč ho prezradil osade. */
        void exposed(MinecraftServer server, UUID person);
    }

    private static @Nullable Faith faith;

    public static void setFaith(@Nullable Faith f) { faith = f; }

    public static @Nullable Faith faith() { return faith; }

    /** Cirkev (Religion): obrady v kostole. */
    public interface Chapel {
        /** Kde sa v osade slúži; {@code null} = nemá kostol. */
        @Nullable BlockPos altar(MinecraftServer server, UUID settlement);

        /**
         * Začína sa obrad {@code rite} ({@code wedding}, {@code birth}, {@code death}). {@code main} sú tí, koho sa týka,
         * do {@code people} môže cirkev pridať farára a krstných rodičov.
         */
        void held(MinecraftServer server, UUID settlement, String rite, List<UUID> main, List<UUID> people);
    }

    private static @Nullable Chapel chapel;

    public static void setChapel(@Nullable Chapel c) { chapel = c; }

    public static @Nullable Chapel chapel() { return chapel; }

    /** Zvolá ľudí na {@code seconds} sekúnd svetla; {@code front} prví stoja na mieste, ostatní sadnú do lavíc. {@code kind}: {@code mass}, {@code confession}. */
    public static void assemble(MinecraftServer server, UUID settlement, String kind, List<UUID> people, BlockPos at, int front, int seconds) {
        Settlement s = state(server).settlement(settlement);
        if (s == null || people.isEmpty()) return;
        LifeEvent.Kind k = LifeEvent.Kind.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
        s.gatherings.removeIf(g -> g.kind == k && k == LifeEvent.Kind.MASS);
        Settlement.Gathering g = new Settlement.Gathering(k, new java.util.ArrayList<>(people), at, seconds);
        g.front = front;
        // Omša má prednosť pred rozbehnutými drobnosťami.
        if (k == LifeEvent.Kind.MASS) s.gatherings.addFirst(g);
        else s.gatherings.add(g);
        while (s.gatherings.size() > 5) s.gatherings.removeFirst();
    }

    /** Koho práve zvolali (prvé zhromaždenie v poradí), pre testy a okná. */
    public static List<UUID> assembled(MinecraftServer server, UUID settlement, String kind) {
        Settlement s = state(server).settlement(settlement);
        if (s == null) return List.of();
        return s.gatherings.stream().filter(g -> g.kind.name().equalsIgnoreCase(kind)).flatMap(g -> g.people.stream()).toList();
    }

    public static void setGodparents(MinecraftServer server, UUID child, List<UUID> who) {
        var c = state(server).citizen(child);
        if (c == null) return;
        c.godparents.clear();
        c.godparents.addAll(who);
        CivSavedData.get(server).setDirty();
    }

    /** Útecha pri pohrebe: smútok sa skráti na polovicu. */
    public static void comfort(MinecraftServer server, UUID person) {
        var c = state(server).citizen(person);
        if (c != null) c.grief /= 2;
    }

    public static void cheer(MinecraftServer server, UUID person, int mood) {
        var c = state(server).citizen(person);
        if (c != null) c.mood = Math.clamp(c.mood + mood, 0, 100);
    }

    /** Zbierka: z vreciek ľudí na účet {@code to}; vráti sumu. */
    public static long alms(MinecraftServer server, UUID settlement, List<UUID> givers, long each, String to, String memo) {
        Settlement s = state(server).settlement(settlement);
        if (s == null || !s.budget().open) return 0;
        var who = givers.stream().map(state(server)::citizen).filter(x -> x != null).toList();
        long sum = sk.realms.civilization.core.Purses.alms(sk.realms.civilization.world.MoneyService.bank(server), s, who, each, to, memo);
        if (sum > 0) CivSavedData.get(server).setDirty();
        return sum;
    }

    /** Tajný kruh mocných (Elite). Bez neho v osadách nikto po ničom nepátra. */
    public interface Circle {
        /** Je v tomto svete niekto, po kom sa dá pátrať? */
        boolean active(MinecraftServer server);

        /** Patrí do neho tento hráč? Len takému sa smie povedať, o koho ide. */
        boolean member(MinecraftServer server, UUID player);
    }

    private static @Nullable Circle circle;

    public static void setCircle(@Nullable Circle c) { circle = c; }

    public static @Nullable Circle circle() { return circle; }

    /** Čo sa medzi ľuďmi chystá: {@code seeker} pátra po kruhu ({@code progress} %), {@code foe} sa chystá na hráča menom {@code about}, {@code back} sa za ním už vrátil. */
    public record Whisper(UUID person, String name, net.minecraft.network.chat.Component town, String kind, String about, int progress) {
    }

    /** Najvážnejšie veci prvé. Tajné: výsledok smie vidieť len člen kruhu. */
    public static List<Whisper> whispers(MinecraftServer server) { return sk.realms.civilization.world.LivesService.whispers(server); }

    @FunctionalInterface
    public interface Politics {
        /** Človek z osady sa dostane do rady štátu; vráti meno štátu, {@code null} = nie je kam alebo už úrad má. */
        @Nullable String enter(MinecraftServer server, SettlementInfo settlement, UUID person);
    }

    private static @Nullable Politics politics;

    /** Governance: kto sa vrátil ako politik, získa skutočný hlas. */
    public static void setPolitics(@Nullable Politics p) { politics = p; }

    public static @Nullable Politics politics() { return politics; }

    /** Nový druh bytostí: dĺžka života a výkon v povolaniach v % človeka; kľúče povolaní ako v {@link Person#job()}. */
    public static void registerSpecies(String id, int life, Map<String, Integer> talents) {
        Map<Job, Integer> byJob = new HashMap<>();
        for (Job j : Job.values()) if (talents.containsKey(j.key())) byJob.put(j, talents.get(j.key()));
        Species.register(new Species(id, life, byJob));
    }

    // ------------------------------------------------------------------ prevod

    private static CivilizationState state(MinecraftServer server) { return CivilizationService.state(server); }

    public static SettlementInfo info(Settlement s) { return new SettlementInfo(s.id(), s.name(), s.owner(), s.center(), s.radius(), s.citizens().size()); }

    public static Person info(Citizen c) { return new Person(c.id(), c.settlement(), c.fullName(), c.years, c.female(), c.job().key(), c.skill(c.job()), c.work(), c.mood, c.health, c.species); }

    public static Building info(CivilizationState state, Site x) {
        Settlement s = state.settlement(x.settlement());
        List<UUID> staff = s == null ? List.of() : state.citizensOf(s).stream().filter(c -> x.id().equals(c.work())).map(Citizen::id).toList();
        return new Building(x.id(), x.settlement(), x.kind().key(), x.origin(), x.facing(), x.desk(), staff);
    }

    /** Zavolá cudzí kód tak, aby jeho chyba osadu nezastavila. */
    public static void guarded(String what, Runnable r) { Hooks.guarded(what, r); }
}
