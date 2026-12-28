package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CitizenEvent;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Trait;

/**
 * Obyvatelia osád ako ľudia s mysľou ({@link Minds} v Economy): čo sa im v osade stane, to cítia a pamätajú si, a čo cítia,
 * mení ich spokojnosť a výkon. Počíta sa raz denne pri dennej dávke osady.
 */
public final class MindLink implements Folk.Source {
    /** Koľko % dospelých má za deň stretnutie, ktoré si zapamätá. */
    private static final int MEETINGS = 25;
    /** Koľko % dospelých si za deň s niekým povie, čo je nové ({@link sk.realms.economy.mind.Rumor}). */
    private static final int GOSSIP = 55;

    /** Ako na tom bol človek včera; po štarte servera sa prvý deň len zapíše. */
    private record Yesterday(Job job, boolean sick, boolean home) {
    }

    private static final Map<UUID, Yesterday> BEFORE = new HashMap<>();

    private MindLink() {
    }

    public static void register(IEventBus bus) {
        Folk.add(new MindLink());
        // Z karty človeka vedie tlačidlo na jeho prácu a bývanie v knihe osady.
        sk.realms.economy.menu.PersonMenu.addBook((sp, id) -> {
            sk.realms.civilization.core.Citizen c = CivilizationService.state(sp.level().getServer()).citizen(id);
            sk.realms.civilization.core.Settlement s = c == null ? null : CivilizationService.state(sp.level().getServer()).settlement(c.settlement());
            return s == null || !s.owner().equals(sp.getUUID()) ? null : () -> CivilizationService.openCitizen(sp, c);
        });
        bus.addListener(ServerStoppedEvent.class, e -> BEFORE.clear());
        bus.addListener(ServerStartedEvent.class, e -> {
            CivilizationState state = CivilizationService.state(e.getServer());
            for (Settlement s : state.settlements()) for (Citizen c : state.citizensOf(s)) feel(e.getServer(), c);
        });
        bus.addListener(MindEvent.class, e -> {
            if (e.kind() == MindEvent.Kind.KILLED || e.kind() == MindEvent.Kind.ERASED) {
                CivilizationState state = CivilizationService.state(e.server());
                Citizen dead = state.citizen(e.person());
                Settlement s = dead == null ? null : state.settlement(dead.settlement());
                if (s != null) FamilyService.taken(e.server().overworld(), s, dead, e.kind() == MindEvent.Kind.ERASED);
                return;
            }
            if (e.kind() != MindEvent.Kind.SWAYED) return;
            Citizen c = CivilizationService.state(e.server()).citizen(e.person());
            if (c != null) feel(e.server(), c);
        });
        bus.addListener(CitizenEvent.class, e -> {
            UUID id = e.person().id();
            if (e.gone()) {
                BEFORE.remove(id);
                Minds.gone(e.server(), id);
            } else if (e.kind() == CitizenEvent.Kind.MOVED) Minds.happen(e.server(), id, Happening.MOVED);
        });
    }

    /** Emócie do výkonu hneď, do spokojnosti pri najbližšom dennom prepočte. */
    private static void feel(MinecraftServer server, Citizen c) { c.drive = Minds.of(server, c.id()).drive(Minds.day(server)); }

    /** Dôvod spokojnosti podľa emócií; volá sa pred prepočtom nálad osady. */
    static void moods(MinecraftServer server, List<Citizen> people) {
        long day = Minds.day(server);
        for (Citizen c : people) {
            feel(server, c);
            int n = Minds.of(server, c.id()).wellbeing(day);
            if (n == 0) continue;
            List<Mood> now = new ArrayList<>(c.extra);
            now.add(new Mood(Mood.Reason.HEART, n));
            c.extra = now;
        }
    }

    /** Koniec dennej dávky osady: čo sa dnes komu stalo a kto koho stretol. */
    static void day(ServerLevel level, Settlement s, People.Day life, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        List<Citizen> all = state.citizensOf(s);
        String owner = s.owner().toString(), ruler = s.ownerName();
        for (Citizen c : all) {
            UUID id = c.id();
            Yesterday was = BEFORE.put(id, new Yesterday(c.job(), c.sick > 0, c.home() != null));
            if (c.hungry()) Minds.happen(server, id, Happening.HUNGER, owner, ruler);
            if (c.paid == 0) Minds.happen(server, id, Happening.UNPAID, owner, ruler);
            if (c.home() == null) Minds.happen(server, id, Happening.HOMELESS);
            if (was == null) continue;
            if (c.home() != null && !was.home) Minds.happen(server, id, Happening.NEW_HOME);
            if (c.sick > 0 && !was.sick) Minds.happen(server, id, Happening.ILLNESS);
            if (c.sick == 0 && was.sick) Minds.happen(server, id, Happening.RECOVERED);
            if (c.child() || c.laid() || c.away) continue;
            boolean works = c.job() != Job.NONE, worked = was.job != Job.NONE;
            if (works && !worked) Minds.happen(server, id, Happening.GOT_JOB, owner, ruler);
            // Keď ho z práce poslal preč vlastník, je to vyhodenie, nie smola.
            if (!works && worked && !c.elder()) Minds.happen(server, id, c.chosen() ? Happening.SACKED : Happening.LOST_JOB, owner, ruler);
        }
        for (Citizen c : life.wed) {
            Citizen o = c.partner == null ? null : state.citizen(c.partner);
            if (o != null) Minds.happen(server, c.id(), Happening.WEDDING, o.id().toString(), o.fullName());
        }
        for (Citizen c : life.born) for (UUID p : c.parents) if (state.citizen(p) != null) Minds.happen(server, p, Happening.CHILD, c.id().toString(), c.fullName());
        meet(server, s, all, day);
    }

    /** Smrť človeka zasiahne partnera, rodičov a deti. */
    static void mourn(MinecraftServer server, Citizen dead, @Nullable UUID partner, List<Citizen> all) {
        for (Citizen o : all) {
            if (o != dead && (o.id().equals(partner) || o.parents.contains(dead.id()) || dead.parents.contains(o.id()))) Minds.happen(server, o.id(), Happening.LOSS, dead.id().toString(), dead.fullName());
        }
    }

    /** Štvrtina dospelých dnes stretne kolegu, spolubývajúceho alebo suseda; podľa povahy z toho je priateľstvo alebo hádka. */
    private static void meet(MinecraftServer server, Settlement s, List<Citizen> all, long day) {
        Map<UUID, List<Citizen>> circles = new HashMap<>();
        List<Citizen> town = new ArrayList<>();
        for (Citizen c : all) {
            if (c.child() || c.away) continue;
            town.add(c);
            if (c.work() != null) circles.computeIfAbsent(c.work(), k -> new ArrayList<>()).add(c);
            if (c.homeSite != null) circles.computeIfAbsent(c.homeSite, k -> new ArrayList<>()).add(c);
        }
        if (town.size() < 2) return;
        Random r = new Random(s.id().getLeastSignificantBits() ^ day * 0xC2B2AE3D27D4EB4FL);
        for (Citizen c : town) {
            int roll = r.nextInt(100);
            if (roll >= GOSSIP) continue;
            List<Citizen> near = circles.get(r.nextBoolean() && c.work() != null ? c.work() : c.homeSite);
            if (near == null || near.size() < 2) near = town;
            Citizen o = near.get(r.nextInt(near.size()));
            if (o == c) continue;
            Minds.gossip(server, c.id(), o.id(), r);
            if (roll >= MEETINGS) continue;
            Mind a = Minds.of(server, c.id()), b = Minds.of(server, o.id());
            int warm = (a.trait(c.id(), Trait.KINDNESS) + b.trait(o.id(), Trait.KINDNESS)) / 2, hot = (a.trait(c.id(), Trait.TEMPER) + b.trait(o.id(), Trait.TEMPER)) / 2;
            int score = 12 + warm - hot + a.tie(o.id().toString()).affection / 2 + a.wellbeing(day) + r.nextInt(81) - 40;
            Happening h = score > 10 ? Happening.FRIEND : score < -25 ? Happening.QUARREL : null;
            if (h == null) continue;
            Minds.happen(server, c.id(), h, o.id().toString(), o.fullName());
            Minds.happen(server, o.id(), h, c.id().toString(), c.fullName());
        }
        for (int i = 0; i < 2; i++) Minds.gossipTown(server, town.get(r.nextInt(town.size())).id(), r);
    }

    // ------------------------------------------------------------------ adresár ľudí

    @Override
    public Collection<Folk.Person> all(MinecraftServer server) {
        CivilizationState state = CivilizationService.state(server);
        List<Folk.Person> out = new ArrayList<>();
        for (Settlement s : state.settlements()) for (Citizen c : state.citizensOf(s)) out.add(person(s, c));
        return out;
    }

    @Override
    public Folk.@Nullable Person find(MinecraftServer server, UUID id) {
        CivilizationState state = CivilizationService.state(server);
        Citizen c = state.citizen(id);
        Settlement s = c == null ? null : state.settlement(c.settlement());
        return s == null ? null : person(s, c);
    }

    @Override
    public Folk.@Nullable Face face(MinecraftServer server, UUID id) {
        Citizen c = CivilizationService.state(server).person(id);
        if (c == null) return null;
        c.grow(CivilizationService.time(server));
        return new Folk.Face(c.skin(), c.bodyAge());
    }

    private static Folk.Person person(Settlement s, Citizen c) {
        String role = c.child() ? "realms_civilization.folk.child." + (c.female() ? "f" : "m") : c.job() == Job.NONE ? c.role().translationKey(c.female()) : c.job().translationKey(c.female());
        int standing = c.child() ? 0 : 10 + (c.role() == Role.FOUNDER ? 25 : 0) + (c.job() == Job.STEWARD ? 35 : 0) + (c.job() == Job.NONE ? 0 : c.skill(c.job()) / 5) + c.schooling / 5;
        int wealth = (int) Math.min(100, 5 + Math.max(0, c.purse()) / 40 + (c.ownHome ? 20 : 0));
        return new Folk.Person(c.id(), c.fullName(), c.female(), c.years, List.of(new Folk.Role(role, s.name())), wealth, standing, s.hall());
    }

    @Override
    public Folk.@Nullable Where where(MinecraftServer server, UUID id) {
        CivilizationState state = CivilizationService.state(server);
        Citizen c = state.citizen(id);
        Settlement s = c == null ? null : state.settlement(c.settlement());
        if (s == null) return null;
        ServerLevel level = server.overworld();
        Entity body = c.body() == null ? null : level.getEntity(c.body());
        // Bez postavy vo svete je tam, kde podľa záznamu žije.
        return new Folk.Where(level.dimension(), body != null ? body.blockPosition() : c.home() != null ? c.home() : s.hall(), body);
    }

    @Override
    public @Nullable UUID of(Entity body) {
        Citizen c = body instanceof CitizenEntity e ? e.citizen() : null;
        return c == null ? null : c.id();
    }

    @Override
    public boolean known(ServerPlayer player, UUID id) {
        CivilizationState state = CivilizationService.state(player.level().getServer());
        Citizen c = state.citizen(id);
        Settlement s = c == null ? null : state.settlement(c.settlement());
        return s != null && s.owner().equals(player.getUUID());
    }
}
