package sk.realms.governance.world;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;
import sk.realms.governance.core.Atlas;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Relation;
import sk.realms.governance.core.Sector;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Terrain;
import sk.realms.governance.core.War;
import sk.realms.governance.core.Warfare;
import sk.realms.governance.net.GovView;
import sk.realms.governance.net.GovView.Chart;

/** Mapa štátu pre okno. Povrch sa číta z biómov generátora, takže sa kvôli mape nenačíta ani jeden chunk. */
final class StateMap {
    private static final Map<Long, Terrain> TERRAIN = new HashMap<>();
    private static @Nullable ServerLevel cached;

    private StateMap() {
    }

    static Terrain terrain(ServerLevel level, int x, int z) {
        if (cached != level || TERRAIN.size() > 50_000) {
            TERRAIN.clear();
            cached = level;
        }
        return TERRAIN.computeIfAbsent(Sector.key(x, z), k -> {
            int half = Sector.SIZE / 2;
            return of(level.getUncachedNoiseBiome((x * Sector.SIZE + half) >> 2, level.getSeaLevel() >> 2, (z * Sector.SIZE + half) >> 2));
        });
    }

    private static Terrain of(Holder<Biome> b) {
        if (b.is(BiomeTags.IS_OCEAN) || b.is(BiomeTags.IS_RIVER)) return Terrain.WATER;
        if (b.is(BiomeTags.IS_MOUNTAIN) || b.is(BiomeTags.IS_HILL)) return Terrain.HILLS;
        if (b.is(Tags.Biomes.IS_SNOWY)) return Terrain.SNOW;
        if (b.is(Tags.Biomes.IS_DESERT) || b.is(BiomeTags.IS_BADLANDS) || b.is(BiomeTags.IS_BEACH)) return Terrain.DESERT;
        if (b.is(Tags.Biomes.IS_SWAMP)) return Terrain.MARSH;
        return b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA) || b.is(BiomeTags.IS_JUNGLE) || b.is(Biomes.DARK_FOREST) ? Terrain.FOREST : Terrain.PLAINS;
    }

    /** Sektor zo správy klienta „x,z“. */
    static int @Nullable [] at(String text) {
        String[] t = text.split(",");
        return t.length != 2 || !t[0].matches("-?\\d{1,6}") || !t[1].matches("-?\\d{1,6}") ? null : new int[]{Integer.parseInt(t[0]), Integer.parseInt(t[1])};
    }

    /** {@code ours} = pozerá sa občan alebo vláda; cudzí hráč nevidí vojsko ani odhady mieru. */
    static Chart view(MinecraftServer server, Realm r, State s, boolean ours) {
        Chart c = new Chart();
        String me = Diplomacy.key(s);
        long day = GovService.day(server);
        int[] home = Atlas.capital(r, me);
        c.x = home[0] - Chart.W / 2;
        c.z = home[1] - Chart.H / 2;
        StringBuilder t = new StringBuilder(Chart.W * Chart.H);
        for (int z = 0; z < Chart.H; z++) for (int x = 0; x < Chart.W; x++) t.append((char) ('0' + Atlas.terrain(r, c.x + x, c.z + z).ordinal()));
        c.terrain = t.toString();
        List<String> keys = new ArrayList<>();
        keys.add(me);
        keys.addAll(Diplomacy.others(r, s));
        for (String k : keys) {
            State x = Diplomacy.state(r, k);
            int[] cap = Atlas.capital(r, k);
            Relation rel = k.equals(me) ? new Relation() : Diplomacy.relation(r, me, k);
            boolean seen = ours && Warfare.sees(r, me, k, day);
            c.countries.add(new GovView.Country(k, x == null ? "@" + k : x.name, cap[0], cap[1], Atlas.of(r, k).size(), seen ? Warfare.men(r, k) : -1, seen ? Warfare.power(r, k) : -1, rel.value,
                    Warfare.barred(r, me, k, day), rel.threat == 0 ? 0 : Math.max(1, rel.threat + Warfare.WARNING - day), Math.max(0, rel.truce - day), Warfare.tribute(r, k)));
            if (seen) for (Corps u : Warfare.army(r, k)) c.units.add(new GovView.Unit(u.id, keys.indexOf(k), u.kind, u.men, u.morale, u.training, u.power(), u.x, u.z, k.equals(me) ? u.toX : u.x, k.equals(me) ? u.toZ : u.z));
        }
        for (int z = 0; z < Chart.H; z++) for (int x = 0; x < Chart.W; x++) {
            Sector at = Atlas.at(r, c.x + x, c.z + z);
            if (at != null) c.tiles.add(new GovView.Tile(at.x, at.z, keys.indexOf(at.owner), at.held == null ? -1 : keys.indexOf(at.held), at.province, at.core));
        }
        for (War w : r.wars) if (w.of(me)) c.wars.add(w);
        War w = c.wars.isEmpty() || !c.wars.getLast().open() ? null : c.wars.getLast();
        if (w != null && ours) {
            c.score = Warfare.score(r, w, me);
            c.gains = Warfare.gains(r, w, me);
            String foe = w.enemies(me).getFirst();
            if (w.leads(me) && r.nation(foe) != null) for (War.Peace p : War.Peace.values()) c.peace.put(p.name(), Warfare.wants(r, w, foe, me, p));
        }
        for (Province p : s.provinces) {
            c.ties.put(p.id, Atlas.ties(r, s, p));
            c.sizes.put(p.id, Atlas.size(r, s, p.id));
        }
        c.claimCost = Atlas.claimCost(s);
        c.claimWait = Math.max(0, s.claimed + Atlas.CLAIM_WAIT - day);
        c.upkeep = ours ? Warfare.upkeep(r, me) : 0;
        c.men = ours ? Warfare.men(r, me) : 0;
        c.limit = Warfare.limit(s);
        for (Corps.Kind k : Corps.Kind.values()) {
            c.gear.add(Warfare.cost(k, 1));
            c.wage.add(Warfare.wage(k));
        }
        return c;
    }
}
