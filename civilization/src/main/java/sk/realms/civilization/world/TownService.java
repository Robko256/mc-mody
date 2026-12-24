package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.build.BuildService;
import sk.realms.civilization.build.Cost;
import sk.realms.civilization.build.WallService;
import sk.realms.civilization.config.CivilizationConfig;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Wall;

/** Mesto ako celok: rozširovanie územia, chátranie a opravy budov, stráže a bezpečnosť. */
public final class TownService {
    public static final int STEP = 16;
    /** Od koľkých ľudí obyvateľom chýbajú stráže a koľko ľudí ustráži jeden strážnik. */
    public static final int TOWN = 20, PER_GUARD = 15;
    private static final int[] PEOPLE = {15, 30, 50, 80, 120};

    private TownService() {
    }

    // ------------------------------------------------------------------ územie

    /** Koľké rozšírenie by bolo to ďalšie (od 1). */
    private static int step(Settlement s) { return 1 + Math.max(0, (s.radius() - CivilizationConfig.territoryRadius() + STEP - 1) / STEP); }

    public static int nextRadius(Settlement s) { return Math.min(CivilizationConfig.maxTerritory(), s.radius() + STEP); }

    /** Potreby ďalšieho rozšírenia: ľudia, kameň a drevo (kusy). */
    public static int[] expansion(Settlement s) {
        int k = step(s);
        return new int[]{PEOPLE[Math.min(k, PEOPLE.length) - 1], 64 * k, 32 * k};
    }

    public static String expandProblem(CivilizationState state, Settlement s) {
        int next = nextRadius(s);
        if (next <= s.radius()) return "realms_civilization.expand.max";
        for (Settlement o : state.settlements()) if (o != s && o.overlaps(s.center(), next)) return "realms_civilization.expand.neighbour";
        int[] need = expansion(s);
        if (s.citizens().size() < need[0]) return "realms_civilization.expand.people";
        if (s.stock().units(Material.STONE) < (long) need[1] * Material.UNITS || s.stock().units(Material.WOOD) < (long) need[2] * Material.UNITS) return "realms_civilization.expand.material";
        return "";
    }

    /** Posunie hranice osady; kameň a drevo sú hraničné kamene a koly. */
    public static String expand(ServerLevel level, Settlement s) {
        CivilizationState state = CivilizationService.state(level.getServer());
        String problem = expandProblem(state, s);
        if (!problem.isEmpty()) return problem;
        int[] need = expansion(s);
        long day = CivilizationService.day(level.getServer());
        s.stock().takeUnits(Material.STONE, need[1] * Material.UNITS, day);
        s.stock().takeUnits(Material.WOOD, need[2] * Material.UNITS, day);
        s.setRadius(nextRadius(s));
        for (Citizen c : state.citizensOf(s)) if (c.body() != null && level.getEntity(c.body()) instanceof CitizenEntity e) e.setHomeTo(s.center(), s.radius());
        CivilizationService.rescan(level, s);
        return "";
    }

    // ------------------------------------------------------------------ chátranie a opravy

    /** Úbytok stavu za deň v stotinách percenta. */
    private static int wear(Blueprint.Kind k) {
        int base = k.workplace() ? 120 : k == Blueprint.Kind.CEMETERY ? 40 : 80;
        return base * CivilizationConfig.decay() / 100;
    }

    /** Ráno: budovy o kúsok zostarnú a ľudia zistia, v akom dome a v akom bezpečí žijú. */
    static void day(CivilizationState state, Settlement s) {
        List<Site> sites = state.sitesOf(s.id());
        List<Citizen> people = state.citizensOf(s);
        for (Site x : sites) if (x.done() && x.kind() != null && !x.own()) x.condition = Math.max(0, x.condition - wear(x.kind()));
        s.safety = safety(s, sites, people);
        int feel = people.size() < TOWN ? 0 : s.safety >= 75 ? 1 : s.safety < 45 ? -1 : 0;
        for (Citizen c : people) {
            Site home = c.homeSite == null ? null : state.site(c.homeSite);
            c.shabby = home != null && home.condition < Site.FULL * 4 / 10;
            c.safe = feel;
        }
    }

    /** Budova, ktorú treba opraviť najskôr: vybúrané diery, potom najhorší stav. */
    static Site worst(ServerLevel level, List<Site> sites) {
        Site worst = null;
        boolean hole = false;
        for (Site x : sites) {
            if (!x.done() || x.own()) continue;
            // Diery sa dajú zaplátať len v načítanom svete, stav sa opravuje aj na diaľku.
            boolean mend = !x.broken.isEmpty() && level.isLoaded(x.broken.getFirst());
            if (!mend && x.condition > Site.FULL * 97 / 100) continue;
            if (worst == null || mend && !hole || mend == hole && x.condition < worst.condition) {
                worst = x;
                hole = mend;
            }
        }
        return worst;
    }

    /** Koľko údržbárov má prácu: na desať zanedbaných budov jeden. */
    static int keepers(List<Site> sites) {
        int n = 0;
        for (Site x : sites) if (x.done() && !x.own() && (!x.broken.isEmpty() || x.condition < Site.FULL * 9 / 10)) n++;
        return (n + 9) / 10;
    }

    /** Suroviny na opravu jedného percenta: celá oprava schátranej budovy stojí štvrtinu novej. */
    public static java.util.Map.Entry<Material, Integer> repairCost(Site x) {
        var all = Blueprint.get(x.plan()).materials();
        Material main = Material.WOOD;
        int sum = 0;
        for (var e : all.entrySet()) {
            sum += e.getValue();
            if (e.getValue() > all.getOrDefault(main, 0)) main = e.getKey();
        }
        return java.util.Map.entry(main, Math.max(1, sum / 400));
    }

    /** Vybúraný blok na mieste {@code at} patrí budove: zapíše sa na opravu. */
    public static void exploded(ServerLevel level, List<BlockPos> blocks) {
        if (level.dimension() != Level.OVERWORLD || blocks.isEmpty()) return;
        CivilizationState state = CivilizationService.state(level.getServer());
        Settlement s = null;
        for (BlockPos p : blocks) if (s == null) s = state.at(p).orElse(null);
        if (s == null) return;
        boolean any = false;
        for (Site x : state.sitesOf(s.id())) {
            if (!x.done() || x.own() || x.box() == null) continue;
            List<BlockPos> in = blocks.stream().filter(x.box()::isInside).toList();
            if (in.isEmpty()) continue;
            var index = Blueprint.get(x.plan()).index(x.facing());
            int size = Math.max(1, Blueprint.get(x.plan()).size());
            for (BlockPos p : in) {
                var want = index.get(p.subtract(x.origin()));
                if (want == null || want.isAir() || level.getBlockState(p).isAir() || x.broken.size() >= Site.MAX_BROKEN || x.broken.contains(p)) continue;
                x.broken.add(p.immutable());
                x.condition = Math.max(0, x.condition - Math.max(1, 2 * Site.FULL / size));
                any = true;
            }
        }
        if (any) CivilizationService.dirty(level.getServer());
    }

    /** Vráti na miesto jeden vybúraný blok. {@code null} = chýba surovina, {@code false} = netreba ho alebo sa sem nedá dostať. */
    static Boolean mend(ServerLevel level, Settlement s, Site x) {
        // Zdola nahor, aby mali lampy a dvere na čom stáť.
        x.broken.sort(java.util.Comparator.comparingInt(BlockPos::getY));
        BlockPos p = x.broken.getFirst();
        if (!level.isLoaded(p)) return false;
        var want = Blueprint.get(x.plan()).index(x.facing()).get(p.subtract(x.origin()));
        Cost c = want == null ? Cost.FREE : Cost.of(want);
        if (want == null || !level.getBlockState(p).canBeReplaced() || BuildService.half(want)) {
            x.broken.removeFirst();
            return false;
        }
        if (!c.free() && !s.stock().takeUnits(c.material(), c.units(), CivilizationService.day(level.getServer()))) return null;
        BuildService.put(level, p, want);
        x.broken.removeFirst();
        x.condition = Math.min(Site.FULL, x.condition + Math.max(1, 2 * Site.FULL / Math.max(1, Blueprint.get(x.plan()).size())));
        return true;
    }

    // ------------------------------------------------------------------ stráže

    /** Bezpečnosť v %: základ, stráže podľa počtu ľudí a hotové hradby. */
    public static int safety(Settlement s, List<Site> sites, List<Citizen> people) {
        int need = Math.max(1, (people.size() + PER_GUARD - 1) / PER_GUARD), have = 0;
        for (Citizen c : people) if (c.job() == Job.GUARD && c.sick == 0) have++;
        return 40 + 40 * Math.min(need, have) / need + (WallService.standing(s) ? 20 : 0);
    }

    /** Má strážnik práve službu? Polovica stráží slúži cez deň, polovica v noci. */
    static boolean onDuty(Site post, Citizen c, boolean dark) {
        List<Citizen> staff = post.workplace().staff;
        int i = staff.indexOf(c);
        return i >= 0 && (staff.size() == 1 || i % 2 == 1) == dark;
    }

    /** Hliadkové miesta: strážnica, brány, radnica a kúsok každej cesty. */
    static BlockPos patrol(Settlement s, Site post, Citizen c, long time) {
        List<BlockPos> at = new ArrayList<>();
        if (post.desk() != null) at.add(post.desk());
        at.add(s.hall());
        Wall w = s.admin().wall;
        if (w != null) for (int g : w.gates) {
            int[] p = w.at(g);
            at.add(new BlockPos(p[0] + p[2] * 3, w.ground.get(g) + 1, p[1] + p[3] * 3));
        }
        for (var r : s.roads()) for (int i = 6; i < r.line.size() && at.size() < 40; i += 18) at.add(r.line.get(i).above());
        return at.get((int) Math.floorMod(time / 700 * 7 + 5L * post.workplace().staff.indexOf(c), (long) at.size()));
    }

    static void repelled(ServerLevel level, UUID settlement) {
        Settlement s = CivilizationService.state(level.getServer()).settlement(settlement);
        if (s == null) return;
        s.admin().repelled++;
        CivilizationService.dirty(level.getServer());
    }

    static void sparks(ServerLevel level, BlockPos p) {
        if (level.isLoaded(p)) level.sendParticles(ParticleTypes.WAX_ON, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 3, 0.4, 0.4, 0.4, 0);
    }
}
