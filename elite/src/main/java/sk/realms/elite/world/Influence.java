package sk.realms.elite.world;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.elite.core.Order;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Elita hýbe svetom (docs/elite/03): zakladateľ vypustí z palice amoka alebo akumu a tá zmení, čo cítia ľudia celého miesta.
 * Miesta a ľudí berie zo spoločného adresára ({@link Folk}), emócie vnucuje cez {@link Minds}; následky (spokojnosť a výkon
 * osady, hlasy politikov) počítajú mody, ktorým ľudia patria. Počíta sa len pri otvorení okna a pri zásahu.
 */
public final class Influence {
    /** Vplyv drží týždeň a vnúti emóciu na 80 %. */
    public static final int DAYS = 7, LEVEL = 80, SHOWN = 12;
    public static final String SETTLEMENT = "settlement", STATE = "state", CITY = "city", AREA = "area";
    /** Dosah okolo Argosa (bloky) a ako dlho tam vplyv drží: ľudí dni, tvory sekundy. */
    public static final int AROUND = 48, AREA_DAYS = 2, AREA_SECONDS = 180;

    public enum Refusal { NONE, NOT_FOUNDER, NO_PLACE, NO_INSECT, ACTIVE, NO_MOTION, LIMIT, ASLEEP }

    /** Otvorený návrh v štáte; dodá ho Governance. */
    public record Motion(int id, String kind, int yes, int needed, int sway) {
    }

    /** Most do Governance; bez neho štáty nemajú návrhy. */
    public interface Chamber {
        List<Motion> open(MinecraftServer server, String state);

        boolean sway(MinecraftServer server, String state, int motion, boolean yes);

        /** Daň z príjmu v štáte v %. */
        int tax(MinecraftServer server, String state);
    }

    public static @Nullable Chamber chamber;

    /** {@code content} a {@code fear}: priemer medzi ľuďmi miesta v %; {@code kind} vplyvu −1 = žiadny. */
    public record Place(String key, String type, String name, int people, int content, int fear, int kind, int daysLeft, List<Motion> motions) {
    }

    private Influence() {
    }

    public static String key(String type, String name) { return type + ":" + name; }

    private static @Nullable String type(Folk.Role r) {
        return r.key().startsWith("realms_civilization.") ? SETTLEMENT : r.key().startsWith("realms_governance.") ? STATE : r.key().startsWith("realms_economy.") ? CITY : null;
    }

    /** Ľudia podľa miesta; človek s úradom patrí do osady aj do štátu. */
    public static Map<String, List<UUID>> byPlace(MinecraftServer server) {
        Map<String, List<UUID>> out = new LinkedHashMap<>();
        for (Folk.Person p : Folk.all(server).values()) {
            if (!p.adult()) continue;
            for (Folk.Role r : p.roles()) {
                String t = type(r);
                // Mesto z Economy nemá meno, kým vo svete nestojí osada.
                if (t == null || r.place().isEmpty() && !t.equals(CITY)) continue;
                List<UUID> l = out.computeIfAbsent(key(t, r.place()), k -> new ArrayList<>());
                if (!l.contains(p.id())) l.add(p.id());
            }
        }
        return out;
    }

    /** Všetci dospelí, ktorí žijú na tom istom mieste ako tento človek (osada, inak mesto alebo štát); neznámy žije sám. */
    public static List<UUID> neighbours(MinecraftServer server, UUID id) {
        List<UUID> best = List.of(id);
        // Aj dieťa niekam patrí, hoci medzi dospelými miesta nie je.
        Folk.Person self = Folk.find(server, id);
        List<String> homes = self == null ? List.of() : self.roles().stream().filter(r -> type(r) != null).map(r -> key(type(r), r.place())).toList();
        for (Map.Entry<String, List<UUID>> e : byPlace(server).entrySet()) if (homes.contains(e.getKey())) {
            // Kto má viac miest, patrí tam, kde žije s najviac ľuďmi; na poradí nezáleží.
            if (e.getValue().size() > best.size()) best = e.getValue();
            if (e.getValue().size() > 1 && e.getKey().startsWith(SETTLEMENT + ":")) return e.getValue();
        }
        return best;
    }

    /**
     * Vydanie EliNews: {@code percent} dospelých celého sveta prijme pocit z titulky. Kto noviny číta, je dané jeho ID, nie
     * náhodou, takže denný čitateľ ostáva denným čitateľom. Miesto, na ktoré zakladateľ pustil hmyz sám, si nechá svoje.
     */
    static List<UUID> read(MinecraftServer server, int percent, int ink) {
        long day = Minds.day(server);
        Order o = EliteService.order(server);
        java.util.Set<UUID> people = new java.util.LinkedHashSet<>();
        java.util.Set<UUID> held = new java.util.HashSet<>();
        for (Map.Entry<String, List<UUID>> e : byPlace(server).entrySet()) (o.sway(e.getKey(), day) == null ? people : held).addAll(e.getValue());
        people.removeAll(held);
        List<UUID> readers = new ArrayList<>();
        for (UUID id : people) {
            if (Math.floorMod(id.hashCode(), 100) >= percent) continue;
            for (Feel f : FEELS[ink]) Minds.impose(server, id, f.emotion, f.level, "", "", Press.DAYS);
            readers.add(id);
        }
        return readers;
    }

    /** Hlavný pocit atramentu (poradie Order.FEAR až Order.JOY). */
    static Emotion emotion(int ink) { return FEELS[ink][0].emotion; }

    private record Feel(Emotion emotion, int level) {
    }

    /** Čo spraví ktorý atrament; 0 = pocit potlačí. */
    private static final Feel[][] FEELS = {
            {new Feel(Emotion.FEAR, LEVEL), new Feel(Emotion.CONTENT, 0), new Feel(Emotion.ANGER, 0)},
            {new Feel(Emotion.ANGER, LEVEL), new Feel(Emotion.CONTENT, 0), new Feel(Emotion.FEAR, 0)},
            {new Feel(Emotion.CONTENT, LEVEL), new Feel(Emotion.FEAR, 0), new Feel(Emotion.ANGER, 0)},
            {new Feel(Emotion.AMBITION, LEVEL), new Feel(Emotion.CONTENT, LEVEL), new Feel(Emotion.FEAR, 0), new Feel(Emotion.ANGER, 0)}};

    /** Miesta sveta, najľudnatejšie prvé; najviac {@link #SHOWN}. */
    public static List<Place> places(MinecraftServer server) {
        long day = Minds.day(server);
        Order o = EliteService.order(server);
        List<Place> out = new ArrayList<>();
        for (Map.Entry<String, List<UUID>> e : byPlace(server).entrySet()) {
            String type = e.getKey().substring(0, e.getKey().indexOf(':')), name = e.getKey().substring(type.length() + 1);
            long content = 0, fear = 0;
            for (UUID id : e.getValue()) {
                Mind m = Minds.of(server, id);
                content += m.level(Emotion.CONTENT, day);
                fear += m.level(Emotion.FEAR, day);
            }
            int n = e.getValue().size();
            Order.Sway s = o.sway(e.getKey(), day);
            List<Motion> motions = type.equals(STATE) && chamber != null ? chamber.open(server, name) : List.of();
            out.add(new Place(e.getKey(), type, name, n, (int) (content / n), (int) (fear / n), s == null ? -1 : s.kind, s == null ? 0 : (int) (s.until - day), motions));
        }
        out.sort(Comparator.comparingInt((Place p) -> -p.people()).thenComparing(Place::key));
        return out.size() > SHOWN ? new ArrayList<>(out.subList(0, SHOWN)) : out;
    }

    /** Prvé miesto zoznamu je vždy tu, kde Argos stojí: vplyv je hneď vidieť a funguje aj na obyčajné tvory, bez osady a bez mesta. */
    private static Place around(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        long day = Minds.day(server), content = 0, fear = 0;
        List<UUID> people = beside(sp);
        for (UUID id : people) {
            Mind m = Minds.of(server, id);
            content += m.level(Emotion.CONTENT, day);
            fear += m.level(Emotion.FEAR, day);
        }
        int[] wild = sk.realms.elite.reign.Beasts.census(sp, AROUND);
        int n = people.size() + wild[0];
        return new Place(key(AREA, ""), AREA, "", n, n == 0 ? 0 : (int) ((content + wild[1] * 100L) / n), n == 0 ? 0 : (int) ((fear + wild[2] * 100L) / n), -1, 0, List.of());
    }

    private static List<UUID> beside(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        List<UUID> out = new ArrayList<>();
        for (Folk.Person p : Folk.all(server).values()) {
            Folk.Where w = p.adult() ? Folk.where(server, p.id()) : null;
            if (w != null && w.level() == sp.level().dimension() && w.pos().distToCenterSqr(sp.position()) < AROUND * AROUND) out.add(p.id());
        }
        return out;
    }

    /** Miesta pre okno Argosa: najprv jeho okolie, potom svet. */
    public static List<Place> places(ServerPlayer sp) {
        List<Place> out = new ArrayList<>(places(sp.level().getServer()));
        out.addFirst(around(sp));
        return out;
    }

    public static int hash(String key) { return key.hashCode() & 0xFFFFF; }

    private static @Nullable String find(MinecraftServer server, int hash) {
        for (String k : byPlace(server).keySet()) if (hash(k) == hash) return k;
        return null;
    }

    /**
     * Vypustí amok (pierko: pokoj) alebo akumu (mora: strach) na celé miesto. Mora sa minie; na jednom mieste drží naraz len
     * jeden vplyv, opačný ho nahradí.
     */
    public static Refusal sway(ServerPlayer sp, int placeHash, int kind) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        if (placeHash == hash(key(AREA, ""))) return near(sp, kind);
        String place = find(server, placeHash);
        return place == null ? Refusal.NO_PLACE : sway(sp, place, kind);
    }

    /** Okolie: tvory hneď stíchnu alebo sa rozutekajú, ľudia to cítia dva dni. Moru to nestojí. */
    public static Refusal near(ServerPlayer sp, int kind) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        if (sk.realms.elite.supreme.SupremeService.blocked(sp, kind == Order.BUTTERFLY ? sk.realms.elite.core.Supreme.ESSENCE : sk.realms.elite.core.Supreme.AUTHORITY)) return Refusal.ASLEEP;
        boolean calm = kind == Order.BUTTERFLY;
        List<UUID> people = beside(sp);
        String who = sp.getUUID().toString();
        for (UUID id : people) {
            Minds.impose(server, id, calm ? Emotion.CONTENT : Emotion.FEAR, LEVEL, "", who, AREA_DAYS);
            Minds.impose(server, id, calm ? Emotion.FEAR : Emotion.CONTENT, 0, "", who, AREA_DAYS);
        }
        if (sk.realms.elite.reign.Beasts.sway(sp, AROUND, calm, AREA_SECONDS) + people.size() == 0) return Refusal.NO_PLACE;
        fly(sp, kind);
        return Refusal.NONE;
    }

    public static Refusal sway(ServerPlayer sp, String place, int kind) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        if (sk.realms.elite.supreme.SupremeService.blocked(sp, kind == Order.BUTTERFLY ? sk.realms.elite.core.Supreme.ESSENCE : sk.realms.elite.core.Supreme.AUTHORITY)) return Refusal.ASLEEP;
        List<UUID> people = byPlace(server).get(place);
        if (people == null || people.isEmpty()) return Refusal.NO_PLACE;
        Order o = EliteService.order(server);
        long day = Minds.day(server);
        // Opačný vplyv ten starý nahradí; ten istý by moru len zmaril.
        Order.Sway held = o.sway(place, day);
        if (held != null && held.kind == kind) return Refusal.ACTIVE;
        // Pokoj nesie amok (pierko, ktoré sa neminie), strach akuma z palice.
        boolean calm = kind == Order.BUTTERFLY;
        int level = LEVEL, days = DAYS;
        if (!calm) {
            int piece = o.best(sp.getUUID(), Order.MOTH);
            if (o.spend(sp.getUUID(), Order.MOTH) != Order.Refusal.NONE) return Refusal.NO_INSECT;
            level = Order.power(piece);
            days = Order.days(piece);
        } else o.member(sp.getUUID()).swayed++;
        String who = sp.getUUID().toString();
        for (UUID id : people) {
            Minds.impose(server, id, calm ? Emotion.CONTENT : Emotion.FEAR, level, "", who, days);
            // Pokoj strach potlačí, strach spokojnosť.
            Minds.impose(server, id, calm ? Emotion.FEAR : Emotion.CONTENT, 0, "", who, days);
        }
        o.sway(place, kind, day + days);
        EliteSavedData.get(server).setDirty();
        fly(sp, kind);
        return Refusal.NONE;
    }

    /** Akuma pohne hlasmi o otvorenom návrhu v štáte: za, alebo proti. */
    public static Refusal vote(ServerPlayer sp, int placeHash, int motion, boolean yes) {
        if (!EliteService.acting(sp)) return Refusal.NOT_FOUNDER;
        MinecraftServer server = sp.level().getServer();
        String place = find(server, placeHash);
        if (place == null || !place.startsWith(STATE + ":") || chamber == null) return Refusal.NO_PLACE;
        String state = place.substring(STATE.length() + 1);
        Motion m = chamber.open(server, state).stream().filter(x -> x.id() == motion).findFirst().orElse(null);
        if (m == null) return Refusal.NO_MOTION;
        Order o = EliteService.order(server);
        Order.Member me = o.member(sp.getUUID());
        if (me == null || !me.has(Order.MOTH)) return Refusal.NO_INSECT;
        if (!chamber.sway(server, state, motion, yes)) return Refusal.LIMIT;
        o.spend(sp.getUUID(), Order.MOTH);
        EliteSavedData.get(server).setDirty();
        fly(sp, Order.MOTH);
        return Refusal.NONE;
    }

    /** Hmyz vyletí z palice a rozplynie sa; nikto iný nevie kam. */
    private static void fly(ServerPlayer sp, int kind) {
        sk.realms.elite.reign.Beasts.wave(sp, kind == Order.MOTH ? sk.realms.elite.reign.Act.MORA : sk.realms.elite.reign.Act.PERO);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BAT_TAKEOFF, SoundSource.PLAYERS, 0.4F, 1.9F);
        sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, kind == Order.MOTH ? 0.7F : 1.5F);
    }
}
