package sk.realms.economy.mind;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.RealmsEconomy;

/**
 * Adresár všetkých ľudí sveta. Záznamy vlastnia mody (obyvateľ patrí Civilization, úrad Governance, mešťan Economy), tu sa len
 * spájajú podľa ID: ten istý človek je obyvateľ, poslanec aj cieľ Elity naraz. Nič sa neukladá a nenačítava sa žiadny chunk.
 */
public final class Folk {
    /** Čo človek vo svete robí: kľúč prekladu a miesto (osada, štát). */
    public record Role(String key, String place) {
    }

    /**
     * @param name meno; na začiatku „#“ znamená kľúč prekladu ({@link #name})
     * @param wealth majetok a {@code standing} spoločenský vplyv v %
     * @param home stred miesta, kde žije (len Svet); {@code null} = mesto z Economy
     */
    public record Person(UUID id, String name, boolean female, int age, List<Role> roles, int wealth, int standing, @Nullable BlockPos home) {
        public boolean adult() { return age >= 16; }

        /** Doplní, čo o tom istom človeku vie iný mod. */
        Person with(Person o) {
            List<Role> all = new ArrayList<>(roles);
            for (Role r : o.roles) if (!all.contains(r)) all.add(r);
            return new Person(id, name, female, age, List.copyOf(all), Math.max(wealth, o.wealth), Math.max(standing, o.standing), home == null ? o.home : home);
        }
    }

    /** Podoba človeka: vzhľad ({@link sk.realms.economy.people.Look}) a vek tela. */
    public record Face(int look, int age) {
    }

    /** Kde je človek teraz; {@code body} = jeho postava, ak je v načítanom svete. */
    public record Where(ResourceKey<Level> level, BlockPos pos, @Nullable Entity body) {
    }

    /** Jeden mod a jeho ľudia. Volá sa len na serveri. */
    public interface Source {
        Collection<Person> all(MinecraftServer server);

        @Nullable Person find(MinecraftServer server, UUID id);

        default @Nullable Where where(MinecraftServer server, UUID id) { return null; }

        /** Ako človek vyzerá; {@code null} = vzhľad sa odvodí z ID a pohlavia, vek zo záznamu. */
        default @Nullable Face face(MinecraftServer server, UUID id) { return null; }

        /** Čí je to postava. */
        default @Nullable UUID of(Entity body) { return null; }

        /** Hráč smie človeka osloviť aj na diaľku (vlastník osady). */
        default boolean known(ServerPlayer player, UUID id) { return false; }
    }

    private static final List<Source> SOURCES = new CopyOnWriteArrayList<>();

    private Folk() {
    }

    public static void add(Source source) { SOURCES.add(source); }

    /** Zdroj, ktorý má pri otázke „kde je“ prednosť: mod, ktorý človeku dočasne zmenil telo. */
    public static void first(Source source) { SOURCES.add(0, source); }

    /** Chyba v jednom mode nesmie zhodiť ostatné. */
    private interface Ask<T> {
        T of(Source s);
    }

    private static <T> @Nullable T ask(Source s, Ask<T> q) {
        try {
            return q.of(s);
        } catch (RuntimeException e) {
            RealmsEconomy.LOGGER.error("Adresár ľudí: zdroj {} zlyhal", s.getClass().getName(), e);
            return null;
        }
    }

    /** Podoba človeka pre každé telo, ktoré ho vo svete predstavuje. */
    public static @Nullable Face face(MinecraftServer server, UUID id) {
        for (Source s : SOURCES) {
            Face f = ask(s, x -> x.face(server, id));
            if (f != null) return f;
        }
        Person p = find(server, id);
        return p == null ? null : new Face(sk.realms.economy.people.Person.lookOf(id, p.female), p.age);
    }

    public static Map<UUID, Person> all(MinecraftServer server) {
        Map<UUID, Person> out = new LinkedHashMap<>();
        for (Source s : SOURCES) {
            Collection<Person> some = ask(s, x -> x.all(server));
            if (some != null) for (Person p : some) out.merge(p.id(), p, Person::with);
        }
        return out;
    }

    public static @Nullable Person find(MinecraftServer server, UUID id) {
        Person out = null;
        for (Source s : SOURCES) {
            Person p = ask(s, x -> x.find(server, id));
            if (p != null) out = out == null ? p : out.with(p);
        }
        return out;
    }

    public static @Nullable Where where(MinecraftServer server, UUID id) {
        for (Source s : SOURCES) {
            Where w = ask(s, x -> x.where(server, id));
            if (w != null) return w;
        }
        return null;
    }

    public static @Nullable UUID of(Entity body) {
        for (Source s : SOURCES) {
            UUID id = ask(s, x -> x.of(body));
            if (id != null) return id;
        }
        return null;
    }

    /** Smie ho hráč osloviť: stojí blízko neho, alebo ho pozná jeho mod. */
    public static boolean reaches(ServerPlayer p, UUID id) {
        for (Source s : SOURCES) if (Boolean.TRUE.equals(ask(s, x -> x.known(p, id)))) return true;
        Where w = where(p.level().getServer(), id);
        return w != null && w.body() != null && w.body().level() == p.level() && w.body().distanceToSqr(p) < 12 * 12;
    }

    public static Component name(String name) { return name.startsWith("#") ? Component.translatable(name.substring(1)) : Component.literal(name); }

    // ------------------------------------------------------------------ hľadanie

    /**
     * Hľadanie na diaľku (12.1, 12.46): text v mene alebo mieste, časť kľúča úlohy, emócia a jej najmenšia sila, najmenší majetok
     * a vplyv. Prázdne alebo {@code null} = nezáleží.
     */
    public record Query(String text, String role, @Nullable Emotion emotion, int level, int wealth, int standing) {
        public static final Query ANY = new Query("", "", null, 0, 0, 0);
    }

    /** Nájdený človek a emócia, podľa ktorej sa triedi (bez zadanej jeho najsilnejšia). */
    public record Found(Person person, @Nullable Emotion emotion, int level) {
    }

    public static List<Found> search(MinecraftServer server, Query q, int limit) {
        long day = Minds.day(server);
        String text = q.text.strip().toLowerCase(Locale.ROOT);
        List<Found> out = new ArrayList<>();
        for (Person p : all(server).values()) {
            if (p.wealth < q.wealth || p.standing < q.standing) continue;
            if (!q.role.isEmpty() && p.roles.stream().noneMatch(r -> r.key.contains(q.role))) continue;
            if (!text.isEmpty() && !name(p.name).getString().toLowerCase(Locale.ROOT).contains(text) && p.roles.stream().noneMatch(r -> r.place.toLowerCase(Locale.ROOT).contains(text))) continue;
            Mind m = Minds.of(server, p.id);
            Emotion e = q.emotion;
            if (e == null) {
                Mind.Feeling f = m.strongest(day);
                e = f == null ? null : f.emotion;
            }
            int level = e == null ? 0 : m.level(e, day);
            if (level < q.level) continue;
            out.add(new Found(p, e, level));
        }
        out.sort(java.util.Comparator.comparingInt((Found f) -> -f.level).thenComparing(f -> f.person.id));
        return out.size() > limit ? List.copyOf(out.subList(0, limit)) : out;
    }
}
