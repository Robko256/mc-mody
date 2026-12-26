package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.api.InstitutionRules;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildSite;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Focus;
import sk.realms.civilization.core.Haul;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Species;
import sk.realms.civilization.core.Stock;

/**
 * Inštitúcie (prístav, lodenica, kostol, fakulta, úrad): základné správanie, kým ich nepreberie ďalší mod, a miesto, kde sa
 * jeho pravidlá volajú.
 */
public final class InstitutionService {
    /** Práca na jednu rybu a najväčší denný úlovok jedného prístavu pri plnej vode okolo. */
    static final int FISH_WORK = 8, CATCH = 120;
    /** Menej vody (v %) už prístav nie je prístav. */
    static final int MIN_WATER = 10;
    /** O koľko % zručnosti sa žiak fakulty denne zlepší a po akú úroveň ho naučí. */
    static final int LESSON = 2, LESSON_MAX = 80;
    /** Koľko % dane sa vyberie bez úradu. */
    static final int NO_OFFICE = 60;

    private InstitutionService() {
    }

    // ------------------------------------------------------------------ prístav a lode

    /** Podiel vody do 16 blokov od budovy, 0 až 100. Nenačítané okolie nechá posledné meranie. */
    static int water(ServerLevel level, Site x, int last) {
        if (last >= 0 && level.getGameTime() % 1200 >= 20) return last;
        var b = x.box();
        if (b == null || !level.hasChunksAt(b.minX() - 16, b.minZ() - 16, b.maxX() + 16, b.maxZ() + 16)) return last;
        int wet = 0, all = 0;
        for (int px = b.minX() - 16; px <= b.maxX() + 16; px += 3) for (int pz = b.minZ() - 16; pz <= b.maxZ() + 16; pz += 3) {
            if (px >= b.minX() && px <= b.maxX() && pz >= b.minZ() && pz <= b.maxZ()) continue;
            all++;
            BlockPos top = new BlockPos(px, level.getHeight(Heightmap.Types.WORLD_SURFACE, px, pz) - 1, pz);
            if (level.getFluidState(top).is(FluidTags.WATER)) wet++;
        }
        // Prístav stojí na brehu: polovica okolia pod vodou je plný výnos.
        return all == 0 ? 0 : Math.min(100, 200 * wet / all);
    }

    /** Koľko rýb sa dnes dá nachytať; bez zmeranej vody nič. */
    static int catchLimit(int water) { return water < MIN_WATER ? 0 : CATCH * water / 100; }

    private static boolean staffed(CivilizationState state, Settlement s, Blueprint.Kind kind) {
        for (Site x : state.sitesOf(s.id())) if (x.kind() == kind && x.working() && (kind != Blueprint.Kind.PORT || x.workplace().water >= MIN_WATER))
            for (Citizen c : state.citizensOf(s)) if (x.id().equals(c.work()) && !c.laid() && !c.away) return true;
        return false;
    }

    /** Pláva sa, ak majú obe sídla obsadený prístav pri vode. */
    public static boolean sea(CivilizationState state, Settlement a, Settlement b) { return staffed(state, a, Blueprint.Kind.PORT) && staffed(state, b, Blueprint.Kind.PORT); }

    /** Náklad na jednu cestu: loď z vlastnej lodenice unesie dvojnásobok voza. */
    public static int load(CivilizationState state, Settlement from, Settlement to) { return sea(state, from, to) && staffed(state, from, Blueprint.Kind.SHIPYARD) ? Haul.SHIP : Haul.MAX; }

    static long travel(MinecraftServer server, CivilizationState state, Settlement from, Settlement to) {
        boolean sea = sea(state, from, to);
        long usual = sea ? Haul.travel(from, to) / 2 : Haul.travel(from, to);
        CivilizationApi.Freight f = CivilizationApi.freight();
        long[] t = {usual};
        if (f != null) Hooks.guarded("doprava", () -> t[0] = f.ticks(server, CivilizationApi.info(from), CivilizationApi.info(to), sea, usual));
        return Math.max(20, t[0]);
    }

    // ------------------------------------------------------------------ denná dávka

    /** Koho sa služba budovy týka: kostol a úrad všetkých, fakulta dospelých v práci, ktorí sa ešte majú čo učiť. */
    static int clients(Blueprint.Kind kind, List<Citizen> people) { return kind == Blueprint.Kind.ACADEMY ? (int) people.stream().filter(InstitutionService::student).count() : people.size(); }

    private static boolean student(Citizen c) { return !c.child() && !c.laid() && !c.away && c.job().workplace() && c.skill(c.job()) < LESSON_MAX; }

    static boolean replaced(Blueprint.Kind kind) {
        InstitutionRules rules = kind.institution() ? CivilizationApi.rules(kind) : null;
        return rules != null && rules.replaces();
    }

    public static void daily(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> people = state.citizensOf(s);
        int church = 0, academy = 0, office = 0;
        for (Site x : state.sitesOf(s.id())) {
            if (x.kind() == null || !x.kind().institution() || !x.working()) continue;
            List<Citizen> staff = people.stream().filter(c -> x.id().equals(c.work()) && !c.laid() && !c.away).toList();
            if (staff.isEmpty()) continue;
            InstitutionRules rules = CivilizationApi.rules(x.kind());
            if (!replaced(x.kind())) {
                int room = staff.size() * x.kind().care();
                switch (x.kind()) {
                    case CHURCH -> church += room;
                    case ACADEMY -> academy += room;
                    case OFFICE -> office += room;
                    default -> { }
                }
            }
            if (rules != null) Hooks.guarded("pravidlá " + x.kind().key(), () -> rules.day(server, CivilizationApi.info(state, x), staff.stream().map(CivilizationApi::info).toList()));
        }
        // Útechu dostanú najprv smútiaci.
        List<Citizen> flock = new ArrayList<>(people);
        flock.sort(Comparator.comparingInt((Citizen c) -> -c.grief));
        for (int i = 0; i < flock.size(); i++) {
            Citizen c = flock.get(i);
            c.blessed = i < church;
            if (c.blessed && c.grief > 0) c.grief--;
        }
        for (int i = 0; i < people.size(); i++) people.get(i).attended = i < office;
        people.stream().filter(InstitutionService::student).sorted(Comparator.comparingInt((Citizen c) -> c.skill(c.job()))).limit(academy)
                .forEach(c -> c.setSkill(c.job(), Math.min(LESSON_MAX, c.skill(c.job()) + LESSON)));
        LeisureService.daily(level, state, s, people, day);
        moods(server, people);
        tax(server, state, s, office > 0, day);
    }

    private static void moods(MinecraftServer server, List<Citizen> people) {
        Map<CivilizationApi.MoodFrom, CivilizationApi.MoodSource> all = CivilizationApi.moods();
        for (Citizen c : people) c.extra = List.of();
        for (var e : all.entrySet()) Hooks.guarded("nálada " + e.getKey(), () -> {
            for (Citizen c : people) {
                int n = Math.max(-CivilizationApi.MOOD_LIMIT, Math.min(CivilizationApi.MOOD_LIMIT, e.getValue().points(server, CivilizationApi.info(c))));
                if (n == 0) continue;
                List<Mood> now = new ArrayList<>(c.extra);
                now.add(new Mood(e.getKey().reason, n));
                c.extra = now;
            }
        });
        MindLink.moods(server, people);
    }

    /** Štát zdaní mzdy, ktoré dnes osada vyplatila. */
    private static void tax(MinecraftServer server, CivilizationState state, Settlement s, boolean office, long day) {
        CivilizationApi.Taxes taxes = CivilizationApi.taxes();
        if (!s.budget().open) return;
        // Diel rozpočtu štátu, ktorý prišiel do pokladnice od včera.
        Hooks.guarded("peniaze štátu", () -> {
            long grant = CivilizationApi.grants() == null ? 0 : CivilizationApi.grants().applyAsLong(server, Purses.treasury(s));
            if (grant > 0) s.budget().book(day, Budget.Flow.STATE, grant);
        });
        if (taxes == null) return;
        long wages = s.budget().day(day).sums.getOrDefault(Budget.Flow.WAGES, 0L);
        if (wages <= 0) return;
        Hooks.guarded("dane", () -> {
            CivilizationApi.Tax t = taxes.collect(server, CivilizationApi.info(s), Purses.treasury(s), wages, office ? 100 : NO_OFFICE);
            if (t != null && t.paid() > 0) s.budget().book(day, Budget.Flow.TAX, t.paid());
        });
    }

    /** Klik na pult: {@code true} = budovu prebral ďalší mod a otvoril vlastnú obrazovku. */
    static boolean opened(ServerPlayer player, CivilizationState state, Settlement s, BlockPos pos) {
        Site x = BuildSite.siteAt(state, s, pos);
        InstitutionRules rules = x == null || x.kind() == null || !x.done() ? null : CivilizationApi.rules(x.kind());
        boolean[] done = {false};
        if (rules != null) Hooks.guarded("obrazovka " + x.kind().key(), () -> done[0] = rules.open(player, CivilizationApi.info(state, x)));
        return done[0];
    }

    /** Riadky ďalšieho modu na stránku pracoviska. */
    public static List<net.minecraft.network.chat.Component> lines(MinecraftServer server, CivilizationState state, Site x) {
        InstitutionRules rules = x.kind() == null ? null : CivilizationApi.rules(x.kind());
        List<net.minecraft.network.chat.Component> out = new ArrayList<>();
        if (x.kind() == Blueprint.Kind.ARENA && !replaced(x.kind())) {
            int days = LeisureService.daysToGames(x, CivilizationService.day(server));
            out.add(days == 0 ? net.minecraft.network.chat.Component.translatable("realms_civilization.games.tonight") : net.minecraft.network.chat.Component.translatable("realms_civilization.games.in_days", days));
        }
        if (rules != null) Hooks.guarded("riadky " + x.kind().key(), () -> out.addAll(rules.lines(server, CivilizationApi.info(state, x)).stream().limit(2).toList()));
        return out;
    }

    // ------------------------------------------------------------------ zmeny z iných modov

    public static boolean take(MinecraftServer server, @Nullable Settlement s, Item item, int count) {
        ItemStackTemplate t = new ItemStackTemplate(item);
        if (s == null || count <= 0 || s.stock().count(t) < count) return false;
        s.stock().take(t, count, Stock.Reason.GIFT, CivilizationService.day(server));
        CivilizationService.dirty(server);
        return true;
    }

    public static int give(MinecraftServer server, @Nullable Settlement s, Item item, int count) {
        if (s == null || count <= 0 || s.warehouses().isEmpty()) return 0;
        int n = (int) Math.min(count, s.stock().room(new ItemStack(item), CivilizationService.capacity(s)));
        if (n <= 0) return 0;
        s.stock().add(new ItemStackTemplate(item), n, Stock.Reason.GIFT, CivilizationService.day(server));
        CivilizationService.dirty(server);
        return n;
    }

    public static List<Citizen> settle(MinecraftServer server, @Nullable Settlement s, String species, int count) {
        List<Citizen> came = new ArrayList<>();
        if (s == null || !Species.known(species)) return came;
        Random rng = new Random(s.id().getMostSignificantBits() ^ server.overworld().getGameTime() ^ s.citizens().size());
        while (came.size() < count && s.citizens().size() < CivilizationService.cap(s)) {
            Citizen c = CivilizationService.addCitizen(server, s, rng, rng.nextBoolean(), Role.SETTLER, null, 18 + rng.nextInt(30), species);
            MoneyService.arrived(server, s, c);
            came.add(c);
        }
        if (!came.isEmpty()) CivilizationService.house(server, s);
        return came;
    }

    public static @Nullable Settlement foundForeign(MinecraftServer server, UUID owner, String ownerName, String name, BlockPos hall, int radius) {
        CivilizationState state = CivilizationService.state(server);
        int r = Math.max(16, Math.min(radius, 256));
        for (Settlement o : state.settlements()) {
            int gap = o.radius() + r;
            if (Math.abs(o.center().getX() - hall.getX()) <= gap && Math.abs(o.center().getZ() - hall.getZ()) <= gap) return null;
        }
        Settlement s = new Settlement(UUID.randomUUID(), name, owner, ownerName, hall, r, CivilizationService.day(server));
        state.addSettlement(s);
        CivilizationService.dirty(server);
        Hooks.settlement(server, s, sk.realms.civilization.api.SettlementEvent.Kind.FOUNDED);
        return s;
    }

    public static String order(MinecraftServer server, @Nullable Settlement s, String style, String kind, BlockPos origin, Direction facing) {
        if (s == null || facing.getAxis().isVertical()) return "realms_civilization.block.no_settlement";
        for (Blueprint.Kind k : Blueprint.Kind.values()) if (k.key().equals(kind)) {
            Blueprint plan = Blueprint.of(Focus.of(style), k);
            if (plan != null) return BuildSite.order(server.overworld(), s, plan, origin, facing);
        }
        return "realms_civilization.block.no_settlement";
    }
}
