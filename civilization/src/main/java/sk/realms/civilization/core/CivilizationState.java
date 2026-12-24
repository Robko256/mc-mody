package sk.realms.civilization.core;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/**
 * Celý stav civilizácie na serveri: osady a obyvatelia. Uložený s verziou schémy, aby sa dal neskôr migrovať.
 * Obyvateľ patrí práve jednej osade; zoznam v osade a mapa obyvateľov sa menia len cez metódy tejto triedy.
 */
public final class CivilizationState {
    public static final int SCHEMA = 1;

    public static final Codec<CivilizationState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("schema").forGetter(s -> SCHEMA),
            Codec.LONG.fieldOf("last_day").forGetter(s -> s.lastProcessedDay),
            Settlement.CODEC.listOf().fieldOf("settlements").forGetter(s -> List.copyOf(s.settlements.values())),
            Citizen.CODEC.listOf().fieldOf("citizens").forGetter(s -> List.copyOf(s.citizens.values())),
            Site.CODEC.listOf().optionalFieldOf("sites", List.of()).forGetter(s -> List.copyOf(s.sites)),
            Haul.CODEC.listOf().optionalFieldOf("hauls", List.of()).forGetter(s -> List.copyOf(s.hauls))
    ).apply(i, (schema, day, settlements, citizens, sites, hauls) -> {
        CivilizationState s = new CivilizationState();
        s.lastProcessedDay = day;
        settlements.forEach(x -> s.settlements.put(x.id(), x));
        citizens.forEach(c -> s.citizens.put(c.id(), c));
        s.sites.addAll(sites);
        s.hauls.addAll(hauls);
        s.repair();
        return s;
    }));

    private final Map<UUID, Settlement> settlements = new LinkedHashMap<>();
    private final Map<UUID, Citizen> citizens = new LinkedHashMap<>();
    private long lastProcessedDay = -1;
    /** Stavby všetkých osád; poradie rozostavaných v rámci osady určuje hráč. */
    private final List<Site> sites = new ArrayList<>();

    /** Vozy na ceste medzi sídlami. */
    private final List<Haul> hauls = new ArrayList<>();

    public List<Haul> hauls() { return hauls; }

    public List<Site> sites() { return sites; }

    public List<Site> sitesOf(UUID settlement) { return sites.stream().filter(s -> s.settlement().equals(settlement)).toList(); }

    public Site site(UUID id) {
        for (Site s : sites) if (s.id().equals(id)) return s;
        return null;
    }

    /** Posunie rozostavanú stavbu v poradí osady o jedno miesto. */
    public boolean moveSite(Site site, int by) {
        List<Site> queue = sites.stream().filter(s -> s.settlement().equals(site.settlement()) && !s.done()).toList();
        int at = queue.indexOf(site), to = at + by;
        if (at < 0 || to < 0 || to >= queue.size()) return false;
        Collections.swap(sites, sites.indexOf(site), sites.indexOf(queue.get(to)));
        return true;
    }

    public long lastProcessedDay() { return lastProcessedDay; }
    public void setLastProcessedDay(long day) { this.lastProcessedDay = day; }

    public Iterable<Settlement> settlements() { return settlements.values(); }
    public Settlement settlement(UUID id) { return settlements.get(id); }
    public Citizen citizen(UUID id) { return citizens.get(id); }

    /** Obyvateľ alebo hosť krčmy (obaja majú postavu vo svete). */
    public Citizen person(UUID id) {
        Citizen c = citizens.get(id);
        if (c != null) return c;
        for (Settlement s : settlements.values()) {
            for (Guest g : s.guests()) if (g.citizen().id().equals(id)) return g.citizen();
            for (Citizen v : s.visitors) if (v.id().equals(id)) return v;
        }
        return null;
    }
    public int citizenCount() { return citizens.size(); }

    /** Všetky sídla hráča; prvé je hlavné. */
    public List<Settlement> realm(UUID player) { return settlements.values().stream().filter(s -> s.owner().equals(player)).toList(); }

    /** Hlavné (najstaršie) sídlo hráča. */
    public Optional<Settlement> ownedBy(UUID player) {
        return settlements.values().stream().filter(s -> s.owner().equals(player)).findFirst();
    }

    public Optional<Settlement> at(BlockPos pos) {
        return settlements.values().stream().filter(s -> s.contains(pos)).findFirst();
    }

    public List<Citizen> citizensOf(Settlement settlement) {
        List<Citizen> out = new ArrayList<>();
        for (UUID id : settlement.citizens()) {
            Citizen c = citizens.get(id);
            if (c != null) out.add(c);
        }
        return out;
    }

    public void addSettlement(Settlement settlement) {
        settlements.put(settlement.id(), settlement);
    }

    public void addCitizen(Citizen citizen) {
        Settlement s = settlements.get(citizen.settlement());
        if (s == null) throw new IllegalArgumentException("Neznáma osada " + citizen.settlement());
        if (citizens.putIfAbsent(citizen.id(), citizen) != null) throw new IllegalStateException("Obyvateľ už existuje " + citizen.id());
        s.citizens().add(citizen.id());
    }

    /** Presunie obyvateľa do iného sídla; je vždy práve v jednom zozname. */
    public void moveCitizen(Citizen c, Settlement to) {
        if (citizens.get(c.id()) != c || settlements.get(to.id()) != to) throw new IllegalArgumentException("Presun mimo evidencie " + c.id());
        Settlement from = settlements.get(c.settlement());
        if (from == to) return;
        from.citizens().remove(c.id());
        c.setSettlement(to.id());
        to.citizens().add(c.id());
    }

    /** Obyvateľ natrvalo odišiel. */
    public void removeCitizen(UUID id) {
        Citizen c = citizens.remove(id);
        if (c != null && settlements.get(c.settlement()) != null) settlements.get(c.settlement()).citizens().remove(id);
    }

    /** Odstráni osadu aj s jej obyvateľmi. */
    public void removeSettlement(UUID id) {
        Settlement s = settlements.remove(id);
        if (s != null) s.citizens().forEach(citizens::remove);
        sites.removeIf(x -> x.settlement().equals(id));
        hauls.removeIf(h -> h.to().equals(id) && !settlements.containsKey(h.from()) || h.from().equals(id) && !settlements.containsKey(h.to()));
    }

    /** Opraví nekonzistencie po načítaní (obyvateľ bez osady, dvojité záznamy v zozname). */
    private void repair() {
        citizens.values().removeIf(c -> !settlements.containsKey(c.settlement()));
        sites.removeIf(p -> !settlements.containsKey(p.settlement()));
        for (Settlement s : settlements.values()) {
            List<UUID> unique = s.citizens().stream().distinct().filter(id -> {
                Citizen c = citizens.get(id);
                return c != null && c.settlement().equals(s.id());
            }).toList();
            s.citizens().clear();
            s.citizens().addAll(unique);
        }
        java.util.Set<UUID> known = new java.util.HashSet<>();
        for (Settlement s : settlements.values()) known.addAll(s.citizens());
        for (Citizen c : citizens.values()) {
            Settlement s = settlements.get(c.settlement());
            if (known.add(c.id())) s.citizens().add(c.id());
        }
    }
}
