package sk.realms.governance.api;

import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntBiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Fiscal;
import sk.realms.governance.core.Politics;
import sk.realms.governance.core.State;
import sk.realms.governance.world.GovService;

/** Verejné rozhranie Governance pre ostatné mody. Iné mody nečítajú uložené dáta priamo. Volať len na serveri. */
public final class GovernanceApi {
    private static @Nullable ToIntBiFunction<MinecraftServer, StateInfo> population, mood;

    private GovernanceApi() {
    }

    /** {@code account} je účet štátnej pokladnice v účtovnej knihe Economy. */
    public record StateInfo(UUID id, String name, UUID head, BlockPos seat, int radius, String account, Constitution constitution) {
    }

    /** Štát, na ktorého území leží blok (len Svet). */
    public static Optional<StateInfo> stateAt(MinecraftServer server, BlockPos pos) {
        return Optional.ofNullable(GovService.realm(server).at(pos.getX(), pos.getZ())).map(GovernanceApi::info);
    }

    public static Optional<StateInfo> state(MinecraftServer server, UUID id) { return Optional.ofNullable(GovService.realm(server).byId(id)).map(GovernanceApi::info); }

    /** Civilization tadiaľto dodá počet obyvateľov osád na území štátu; pripočíta sa k domácnostiam mesta Economy. */
    public static void setPopulationSource(@Nullable ToIntBiFunction<MinecraftServer, StateInfo> source) { population = source; }

    public static @Nullable ToIntBiFunction<MinecraftServer, StateInfo> populationSource() { return population; }

    /** Civilization tadiaľto dodá priemernú spokojnosť obyvateľov osád na území štátu, 0 až 100; −1 = žiadna osada. */
    public static void setMoodSource(@Nullable ToIntBiFunction<MinecraftServer, StateInfo> source) { mood = source; }

    public static @Nullable ToIntBiFunction<MinecraftServer, StateInfo> moodSource() { return mood; }

    /** Sadzba dane z príjmu v %, 0 bez štátu. */
    public static int incomeTax(MinecraftServer server, UUID state) {
        State s = GovService.realm(server).byId(state);
        return s == null ? 0 : Fiscal.income(s, HouseholdClass.MIDDLE);
    }

    /**
     * Daň z príjmu za mzdy osady: peniaze prejdú z účtu {@code account} do štátnej pokladnice. {@code collected} = koľko %
     * dane sa podarí vybrať, zvyšok sa zapíše ako únik. Vráti zaplatenú sumu.
     */
    public static long townTax(MinecraftServer server, UUID state, String account, long wages, int collected) { return GovService.townTax(server, state, account, wages, collected); }

    /** Sídlo na území štátu: jeho pokladnica v knihe Economy a počet ľudí. */
    public record Town(String treasury, int people) {
    }

    public interface TownSource {
        java.util.List<Town> towns(MinecraftServer server, StateInfo state);
    }

    private static @Nullable TownSource towns;

    /** Civilization tadiaľto dodá sídla s otvoreným účtom; štát im posiela ich diel rozpočtu podľa počtu ľudí. */
    public static void setTownSource(@Nullable TownSource source) { towns = source; }

    public static @Nullable TownSource townSource() { return towns; }

    /** Koľko štát poslal na tento účet od posledného opýtania (sídlo si to zapíše do rozpočtu). */
    public static long takeGrant(MinecraftServer server, String account) { return GovService.takeGrant(account); }

    public interface Purse {
        /** Účet, z ktorého smie hráč zaplatiť vklad pri založení štátu (pokladnica jeho osady), alebo {@code null}. */
        @Nullable String account(MinecraftServer server, UUID player);
    }

    private static @Nullable Purse purse;

    public static void setPurse(@Nullable Purse p) { purse = p; }

    public static @Nullable Purse purse() { return purse; }

    /** O koľko bodov služby štátu zlepšujú život ľuďom v sídlach (0 až 8); počíta sa z toho, čo štát naozaj míňa. */
    public static int care(MinecraftServer server, UUID state) {
        State s = GovService.realm(server).byId(state);
        return s == null ? 0 : Math.min(8, Fiscal.joy(s) / 3);
    }

    // ------------------------------------------------------------------ voľby

    /** Uchádzač vo voľbách, za ktorým stojí strana. */
    public record Candidate(int party, String name) {
    }

    /** Deň najbližších volieb; 0 = štát sa nevolí. */
    public static long electionDay(MinecraftServer server, UUID state) {
        State s = GovService.realm(server).byId(state);
        return s == null || !Politics.active(s) ? 0 : s.electionDay;
    }

    public static java.util.List<Candidate> runners(MinecraftServer server, UUID state) {
        State s = GovService.realm(server).byId(state);
        if (s == null || !Politics.active(s)) return java.util.List.of();
        return Politics.runners(s).stream().filter(r -> r.party() != 0).map(r -> new Candidate(r.party(), r.name())).toList();
    }

    /** Cudzia autorita (cirkev) odporučí stranu: ako kampaň zadarmo, asi polovica najväčšieho účinku. */
    public static boolean endorse(MinecraftServer server, UUID state, int party) {
        State s = GovService.realm(server).byId(state);
        sk.realms.governance.core.Party p = s == null || !Politics.active(s) ? null : s.party(party);
        if (p == null) return false;
        p.campaign += Math.max(100, s.electorate * 2L);
        sk.realms.governance.world.GovSavedData.get(server).setDirty();
        return true;
    }

    // ------------------------------------------------------------------ cudzia moc nad hlasovaním

    /** Jeden zásah pohne každým hlasujúcim o toľko bodov; spolu najviac {@link #SWAY_MAX} na jeden návrh. */
    public static final int SWAY_STEP = 20, SWAY_MAX = 40;

    /** Otvorený návrh: {@code kind} je druh malými písmenami ({@code law}), {@code yes} odhad súhlasu a {@code needed} potrebný súhlas v %. */
    public record OpenMotion(int id, String kind, int yes, int needed, int sway, String law) {
    }

    public static java.util.List<OpenMotion> openMotions(MinecraftServer server, UUID state) {
        State s = GovService.realm(server).byId(state);
        java.util.List<OpenMotion> out = new java.util.ArrayList<>();
        if (s != null) for (sk.realms.governance.core.Motion m : s.motions) {
            if (m.status == sk.realms.governance.core.Motion.Status.OPEN) out.add(new OpenMotion(m.id, m.kind.name().toLowerCase(java.util.Locale.ROOT), sk.realms.governance.core.Realm.estimate(s, m).percent(), m.needed, m.sway, m.law == null ? "" : m.law.name().toLowerCase(java.util.Locale.ROOT)));
        }
        return out;
    }

    /**
     * Cudzia moc (Elite) pohne hlasmi o otvorenom návrhu: {@code yes} za, inak proti. Governance nevie, kto to bol; v dôvodoch
     * hlasovania sa to ukáže len ako nálada v sále. {@code false} = návrh nie je otvorený alebo je už na strope.
     */
    public static boolean sway(MinecraftServer server, UUID state, int motion, boolean yes) {
        State s = GovService.realm(server).byId(state);
        sk.realms.governance.core.Motion m = s == null ? null : s.motion(motion);
        if (m == null || m.status != sk.realms.governance.core.Motion.Status.OPEN) return false;
        int next = Math.max(-SWAY_MAX, Math.min(SWAY_MAX, m.sway + (yes ? SWAY_STEP : -SWAY_STEP)));
        if (next == m.sway) return false;
        m.sway = next;
        sk.realms.governance.world.GovSavedData.get(server).setDirty();
        return true;
    }

    /**
     * Skutočný človek zasadne do rady namiesto vymysleného poslanca a prevezme jeho stranu. Hlasuje podľa toho, čo cíti k hlave štátu.
     * {@code false} = štát nemá radu, nie je v nej voľné miesto alebo človek už úrad má.
     */
    public static boolean seat(MinecraftServer server, UUID state, UUID person) {
        State s = GovService.realm(server).byId(state);
        if (s == null || !sk.realms.governance.world.PeopleLink.seat(server, s, person)) return false;
        sk.realms.governance.world.GovSavedData.get(server).setDirty();
        return true;
    }

    /** Štát podľa mena (adresár ľudí pozná miesta podľa mena). */
    public static Optional<StateInfo> stateNamed(MinecraftServer server, String name) {
        for (State s : GovService.realm(server).states) if (s.name.equals(name)) return Optional.of(info(s));
        return Optional.empty();
    }

    public static StateInfo info(State s) { return new StateInfo(s.id, s.name, s.head, new BlockPos(s.x, s.y, s.z), s.radius, s.account(), s.constitution.copy()); }
}
