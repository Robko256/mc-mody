package sk.realms.elite.api;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.elite.core.Order;
import sk.realms.elite.world.EliteService;
import sk.realms.elite.world.Influence;
import sk.realms.elite.world.Press;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * Verejné rozhranie Elity pre ďalšie mody (Religion, Magic). Volať len na serveri. Kto v Elite sedí, je tajomstvo: výsledok
 * týchto volaní nesmie odísť klientovi, ktorý do Elity nepatrí. Supreme tu nie je a nebude.
 */
public final class EliteApi {
    /** Stále ID božskej domény podľa pozície; prázdne = doména ešte nie je určená (docs/religion/03, cirkev Elity). */
    private static final String[] DOMAINS = {"authority", "", "", "", "", "", ""};

    /** Číslo EliNews napísané pocitom práve vyšlo: {@code readers} sú ľudia z Folk, ktorí ho odteraz {@code days} dní cítia, {@code reach} čítanosť v %. */
    public interface Printed {
        void printed(MinecraftServer server, Emotion emotion, int days, int reach, List<UUID> readers);
    }

    /** Sudca alebo porušená prísaha vypálili niekomu znak: tvár a meno, pod ktorými prisahal. */
    public interface Marked {
        void marked(MinecraftServer server, String face, String name);
    }

    /** Bránou Dimenzionistu prešiel cudzí hráč: jeho meno a meno brány. */
    public interface Crossed {
        void crossed(MinecraftServer server, String who, String gate);
    }

    /** Prízrakovi niekto strhol tvár; {@code face} je meno, pod ktorým vystupoval. */
    public interface Torn {
        void torn(MinecraftServer server, String face);
    }

    private static final int LINES = 4;
    private static final List<Function<MinecraftServer, List<Component>>> PAGES = new CopyOnWriteArrayList<>();
    private static final List<Printed> PRINTED = new CopyOnWriteArrayList<>();
    private static final List<Marked> MARKED = new CopyOnWriteArrayList<>();
    private static final List<Crossed> CROSSED = new CopyOnWriteArrayList<>();
    private static final List<Torn> TORN = new CopyOnWriteArrayList<>();

    private EliteApi() {
    }

    // ------------------------------------------------------------------ útočisko (docs/religion/06)

    private static final List<java.util.function.BiPredicate<MinecraftServer, UUID>> SHELTERS = new CopyOnWriteArrayList<>(), SCHOOLS = new CopyOnWriteArrayList<>();

    /** {@code sheltered}: k človeku sa Autorita nedostane vôbec; {@code schooled}: nedá sa mu zlomiť vôľa. */
    public static void addSanctuary(java.util.function.BiPredicate<MinecraftServer, UUID> sheltered, java.util.function.BiPredicate<MinecraftServer, UUID> schooled) {
        SHELTERS.add(sheltered);
        SCHOOLS.add(schooled);
    }

    public static boolean sheltered(MinecraftServer server, UUID who) { return SHELTERS.stream().anyMatch(x -> x.test(server, who)); }

    public static boolean schooled(MinecraftServer server, UUID who) { return SCHOOLS.stream().anyMatch(x -> x.test(server, who)); }

    /** Sedem zrniek z cirkvi roztrhne reťaze: moc zakladateľa sa už nedá uspať. */
    public static void unchain(MinecraftServer server) {
        var s = sk.realms.elite.supreme.SupremeService.supreme(server);
        s.unchained = true;
        s.asleep = 0;
        sk.realms.elite.supreme.SupremeService.dirty(server);
    }

    // ------------------------------------------------------------------ noviny EliNews (docs/elite/06)

    /** Riadky na tajnú stranu novín; spolu sa zmestia štyri krátke. Server ich pošle len členom Elity. */
    public static void addPage(Function<MinecraftServer, List<Component>> lines) { PAGES.add(lines); }

    /** Symbiont z kukly kultu: ID a meno človeka, z ktorého sa zrodil, a v koľkých ľuďoch už žil. */
    public record Symbiont(String id, String name, int lives) {
    }

    private static final List<Function<MinecraftServer, @Nullable Symbiont>> COCOONS = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Kult dodá zrelého symbionta zo svojej krypty. */
    public static void addCocoon(Function<MinecraftServer, @Nullable Symbiont> cocoon) { COCOONS.add(cocoon); }

    /** Zakuklení si vezmú najzrelšieho symbionta; {@code null} = žiadna kukla ešte nedozrela. */
    public static @Nullable Symbiont hatch(MinecraftServer server) {
        for (var c : COCOONS) {
            Symbiont s = c.apply(server);
            if (s != null) return s;
        }
        return null;
    }

    public static void addPrinted(Printed p) { PRINTED.add(p); }

    public static void addMarked(Marked m) { MARKED.add(m); }

    public static void addCrossed(Crossed c) { CROSSED.add(c); }

    /** Volá len Elite. */
    public static void crossed(MinecraftServer server, String who, String gate) { for (Crossed c : CROSSED) c.crossed(server, who, gate); }

    /** Koľko strážcov brán má Dimenzionista vo svojom kulte; posilňujú jeho sieť. */
    public static void guards(MinecraftServer server, int n) { sk.realms.elite.dimen.DimenService.guards(server, n); }

    public static void addTorn(Torn t) { TORN.add(t); }

    /** Volá len Elite. */
    public static void torn(MinecraftServer server, String face) { for (Torn t : TORN) t.torn(server, face); }

    /** Koľko hercov má Prízrak vo svojom kulte; po strhnutí tváre mu skrátia čakanie. Vráti nové čakanie v sekundách. */
    public static int actors(MinecraftServer server, int n) {
        sk.realms.elite.phantom.PhantomService.actors(server, n);
        return sk.realms.elite.phantom.PhantomService.phantom(server).torn();
    }

    /** Človek z kultu požičia Prízrakovi svoju tvár. */
    public static boolean lend(MinecraftServer server, UUID person) { return sk.realms.elite.phantom.PhantomService.lend(server, person); }

    /** Osoby, ktoré si Prízrak vymyslel: ID v očiach ľudí a meno. */
    public static java.util.Map<String, String> roles(MinecraftServer server) { return sk.realms.elite.phantom.PhantomService.roles(server); }

    /** Volá len Elite. */
    public static void marked(MinecraftServer server, String face, String name) { for (Marked m : MARKED) m.marked(server, face, name); }

    /**
     * Pocit, ktorým vyjdú ďalšie čísla: FEAR, ANGER, CONTENT, AMBITION, alebo {@code null} = bez zásahu. Prepíše voľbu
     * zakladateľa, preto volať len na jeho príkaz. {@code false} = zakladateľ noviny nemá alebo taký atrament nie je.
     */
    public static boolean ink(MinecraftServer server, @Nullable Emotion emotion) { return Press.ink(server, emotion); }

    /** Volá len Elite. */
    public static List<Component> page(MinecraftServer server) { return PAGES.stream().flatMap(f -> f.apply(server).stream()).limit(LINES).toList(); }

    /** Volá len Elite. */
    public static void printed(MinecraftServer server, Emotion emotion, int days, int reach, List<UUID> readers) { for (Printed p : PRINTED) p.printed(server, emotion, days, reach, readers); }

    /** Pozícia hráča v Elite (0 = zakladateľ), alebo −1. */
    public static int seat(MinecraftServer server, UUID player) { return EliteService.order(server).seats.indexOf(player.toString()); }

    public static boolean member(MinecraftServer server, UUID player) { return seat(server, player) >= 0; }

    /** Kto drží pozíciu; {@code null} = voľná. */
    public static @Nullable UUID holder(MinecraftServer server, int seat) {
        Order o = EliteService.order(server);
        return seat < 0 || seat >= o.seats.size() || o.seats.get(seat).isEmpty() ? null : UUID.fromString(o.seats.get(seat));
    }

    public static String domain(int seat) { return seat < 0 || seat >= DOMAINS.length ? "" : DOMAINS[seat]; }

    /** Miesta sveta s tým, čo ich ľudia cítia a či tam drží vplyv Elity. */
    public static List<Influence.Place> places(MinecraftServer server) { return Influence.places(server); }

    /**
     * Skutočný zásah člena (odpoveď na prosbu veriacich): pokoj alebo strach na celé miesto. Stojí hmyz z palice ako v okne
     * Elity; bez neho sa nestane nič a cirkev nesmie zásah predstierať.
     */
    public static Influence.Refusal sway(ServerPlayer member, String place, boolean calm) { return Influence.sway(member, place, calm ? Order.BUTTERFLY : Order.MOTH); }
}
