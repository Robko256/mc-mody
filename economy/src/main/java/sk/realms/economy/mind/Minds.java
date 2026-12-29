package sk.realms.economy.mind;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.world.EconomyService;

/**
 * Verejné rozhranie myslí pre všetky mody REALMS (Elite, Supreme, Religion). ID je ID človeka z {@link Folk}. Volať len na serveri.
 * Následky emócií počítajú mody, ktorým človek patrí: osada náladu a výkon, štát hlasovanie a oddanosť, mesto vzťahy magnátov.
 */
public final class Minds {
    private static final List<Predicate<ServerPlayer>> SIGHT = new CopyOnWriteArrayList<>();
    private static final List<Function<ServerPlayer, @Nullable Guise>> GUISES = new CopyOnWriteArrayList<>();
    private static final Mind BLANK = new Mind();

    /** Za koho človek hráča považuje: ID do vzťahov a spomienok a meno. Peniaze, práva a podpisy patria vždy skutočnému hráčovi. */
    public record Guise(String id, String name) {
    }

    private Minds() {
    }

    public static long day(MinecraftServer server) { return EconomyService.day(server); }

    /** Myseľ len na čítanie; kto ešte nič neprežil, má prázdnu. Meniť cez {@link #edit}. */
    public static Mind of(MinecraftServer server, UUID id) {
        Mind m = MindData.get(server).book.minds.get(id.toString());
        return m == null ? BLANK : m;
    }

    /** Myseľ na zmenu; uloží sa. */
    public static Mind edit(MinecraftServer server, UUID id) {
        MindData d = MindData.get(server);
        d.setDirty();
        return d.book.minds.computeIfAbsent(id.toString(), k -> new Mind());
    }

    // ------------------------------------------------------------------ život

    public static void happen(MinecraftServer server, UUID id, Happening h) { happen(server, id, h, "", ""); }

    /** {@code about} = ID toho, koho sa to týka, {@code who} = jeho meno do spomienky. */
    public static void happen(MinecraftServer server, UUID id, Happening h, String about, String who) { edit(server, id).happen(id, h, about, who, day(server)); }

    /** Človek zomrel alebo navždy odišiel. */
    public static void gone(MinecraftServer server, UUID id) {
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.GONE));
        MindData d = MindData.get(server);
        if (d.book.minds.remove(id.toString()) != null) d.setDirty();
    }

    /**
     * Cudzia moc človeka zabije ({@code KILLED}: ostanú po ňom blízki a smútok) alebo vymaže ({@code ERASED}: akoby nikdy nebol).
     * {@code false} = magnát alebo neznámy; tomu sa nestane nič.
     */
    public static boolean end(MinecraftServer server, UUID id, MindEvent.Kind how) {
        Folk.Person p = Folk.find(server, id);
        if (p == null || p.roles().stream().anyMatch(r -> r.key().startsWith("realms_economy.mind.role.magnate"))) return false;
        Folk.Where w = Folk.where(server, id);
        if (w != null && w.body() != null && !(w.body() instanceof net.minecraft.world.entity.player.Player)) w.body().discard();
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, how));
        MindData d = MindData.get(server);
        // Obyvateľa pochoval jeho mod, na mieste mešťana je prázdno, kým nedorastie ďalší z rodu.
        if (Folk.find(server, id) != null) d.book.dead.add(id.toString());
        for (Map.Entry<String, Mind> e : d.book.minds.entrySet()) if (how == MindEvent.Kind.ERASED) {
            e.getValue().ties.remove(id.toString());
            e.getValue().memories.removeIf(x -> id.toString().equals(x.about));
            e.getValue().feelings.removeIf(x -> id.toString().equals(x.about));
            e.getValue().heard.removeIf(x -> id.toString().equals(x.about));
        } else if (e.getValue().tie(id.toString()).affection >= 10 && !e.getKey().equals(id.toString())) e.getValue().happen(UUID.fromString(e.getKey()), Happening.LOSS, id.toString(), p.name(), day(server));
        gone(server, id);
        d.setDirty();
        return true;
    }

    /** Hráč sa už s niekým porozprával. */
    public static boolean met(ServerPlayer p) { return MindData.get(p.level().getServer()).book.talkers.contains(p.getUUID().toString()); }

    /** Raz za deň: čo sa stalo mešťanom a upratanie myslí, v ktorých už nič nie je. */
    public static void daily(MinecraftServer server) {
        MindData d = MindData.get(server);
        long day = day(server);
        if (d.book.pruned >= day) return;
        d.book.pruned = day;
        Townsfolk.day(server, d.book);
        // Mesto klebetí tiež: desať stretnutí denne.
        List<UUID> town = d.book.living.stream().sorted().map(UUID::fromString).toList();
        java.util.Random r = new java.util.Random(day * 0x9E3779B97F4A7C15L);
        for (int i = 0; i < 10 && town.size() > 1; i++) gossip(server, town.get(r.nextInt(town.size())), town.get(r.nextInt(town.size())), r);
        d.book.minds.values().removeIf(m -> m.prune(day));
        d.setDirty();
    }

    /** Dvaja ľudia sa stretnú a povedia si, čo ten druhý ešte nepočul. Vráti, čo sa dozvedel {@code b}. */
    public static @Nullable Rumor gossip(MinecraftServer server, UUID a, UUID b, java.util.Random r) {
        if (a.equals(b) || of(server, a).heard.isEmpty() && of(server, b).heard.isEmpty()) return null;
        long day = day(server);
        Mind x = edit(server, a), y = edit(server, b);
        Rumor.tell(y, b, "", x, a, day, r);
        return Rumor.tell(x, a, "", y, b, day, r);
    }

    /** Obyvateľ iného modu stretne niekoho z mesta: reči sa dostanú aj medzi mešťanov a magnátov a späť. */
    public static void gossipTown(MinecraftServer server, UUID a, java.util.Random r) {
        List<String> town = MindData.get(server).book.living.stream().sorted().toList();
        if (!town.isEmpty()) gossip(server, a, UUID.fromString(town.get(r.nextInt(town.size()))), r);
    }

    /** Všetky mysle, ktoré o hráčovi niečo vedia: vzťah, silná emócia alebo klebeta. Prejde všetky, volať len pri otvorení okna alebo raz denne. */
    public static List<UUID> about(MinecraftServer server, String who) {
        List<UUID> out = new java.util.ArrayList<>();
        for (Map.Entry<String, Mind> e : MindData.get(server).book.minds.entrySet()) {
            Mind m = e.getValue();
            if (m.ties.containsKey(who) || m.heard.stream().anyMatch(x -> x.about.equals(who)) || m.feelings.stream().anyMatch(f -> f.about.equals(who))) out.add(UUID.fromString(e.getKey()));
        }
        return out;
    }

    /** Zlá povesť: pozná ho aspoň päť ľudí a v priemere mu neveria. V cudzích podnikoch ho vtedy neobslúžia. */
    public static final int KNOWN = 5, SHUNNED = -20;

    public static boolean shunned(MinecraftServer server, String who) {
        Standing s = standing(server, who);
        return s.known() >= KNOWN && s.trust() <= SHUNNED;
    }

    // ------------------------------------------------------------------ moc nad ľuďmi

    /** Vnúti emóciu na {@code days} dní (−1 = kým ju niekto nezruší); {@code level} 0 ju potlačí. */
    public static void impose(MinecraftServer server, UUID id, Emotion e, int level, String about, String who, int days) {
        long day = day(server);
        // Koho niečo chráni (viera), tomu sa zlá emócia vnúti len napoly.
        if (!e.good && WARDS.stream().anyMatch(w -> w.test(server, id))) level /= 2;
        edit(server, id).impose(e, level, about, who, days < 0 ? -1 : day + days, day);
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.SWAYED));
    }

    /** Zruší vnútenú emóciu; {@code null} = všetky. */
    public static boolean release(MinecraftServer server, UUID id, @Nullable Emotion e) {
        if (!edit(server, id).release(e)) return false;
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.SWAYED));
        return true;
    }

    /** Ako by človek odpovedal; nič sa nezmení. */
    public static Offer.Answer consider(MinecraftServer server, UUID id, Offer offer) { return offer.weigh(id, of(server, id), day(server)); }

    /** Skutočná ponuka: človek odpovie a prijatie či odmietnutie si zapamätá. */
    public static Offer.Answer offer(MinecraftServer server, UUID id, Offer offer) {
        Offer.Answer a = consider(server, id, offer);
        if (of(server, id).grip != null) return a;
        if (a.verdict() == Offer.Verdict.ACCEPT) happen(server, id, Happening.OFFER_TAKEN, offer.by(), offer.byName());
        if (a.verdict() == Offer.Verdict.REFUSE) happen(server, id, Happening.OFFER_REFUSED, offer.by(), offer.byName());
        return a;
    }

    /** Premení človeka: odvtedy pána neodmietne. {@code freedom} = koľko % vlastnej vôle mu ostane. Vráti false, ak už patrí inému. */
    public static boolean bind(MinecraftServer server, UUID id, String master, String power, int freedom) {
        Mind.Grip old = of(server, id).grip;
        if (old != null && !old.master.equals(master)) return false;
        Mind.Grip g = new Mind.Grip();
        g.master = master;
        g.power = power;
        g.since = old == null ? day(server) : old.since;
        if (old != null) {
            g.order = old.order;
            g.detail = old.detail;
            g.ordered = old.ordered;
            g.away = old.away;
        }
        g.freedom = Mind.clamp(freedom, 0, 100);
        edit(server, id).grip = g;
        if (old == null) NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.BOUND));
        return true;
    }

    /** Telo premeneného človeka má mod jeho pána; kým to platí, jeho vlastný mod mu iné nevytvorí. */
    public static void away(MinecraftServer server, UUID id, boolean away) { if (of(server, id).grip != null) edit(server, id).grip.away = away; }

    public static boolean away(MinecraftServer server, UUID id) {
        Mind.Grip g = of(server, id).grip;
        return g != null && g.away;
    }

    /** Ukončí puto. Spomienky z neho ostávajú označené, kým ich pán nevymaže ({@link Mind#forget}). */
    public static boolean unbind(MinecraftServer server, UUID id) {
        if (of(server, id).grip == null) return false;
        edit(server, id).grip = null;
        happen(server, id, Happening.POWER_LOST);
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.FREED));
        return true;
    }

    /** Príkaz viazanému človeku; uloží sa a mod, ktorému patrí {@code order}, ho vykoná. False = tohto pána neposlúcha. Prázdny príkaz ho zruší. */
    public static boolean order(MinecraftServer server, UUID id, String master, String order, String detail) {
        if (!obeys(server, id, master)) return false;
        Mind.Grip g = edit(server, id).grip;
        g.order = order;
        g.detail = detail;
        g.ordered = day(server);
        NeoForge.EVENT_BUS.post(new MindEvent(server, id, MindEvent.Kind.ORDERED));
        return true;
    }

    public static boolean obeys(MinecraftServer server, UUID id, String master) {
        Mind.Grip g = of(server, id).grip;
        return g != null && g.master.equals(master);
    }

    // ------------------------------------------------------------------ kto vidí dovnútra

    /** Kto vníma emócie všetkých ľudí (zakladateľ Elity). Ostatní vidia len to, čo by si všimol okoloidúci. */
    private static final List<java.util.function.BiPredicate<MinecraftServer, UUID>> WARDS = new CopyOnWriteArrayList<>();

    public static void addWard(java.util.function.BiPredicate<MinecraftServer, UUID> who) { WARDS.add(who); }

    public static void addSight(Predicate<ServerPlayer> who) { SIGHT.add(who); }

    public static boolean sees(ServerPlayer p) {
        for (Predicate<ServerPlayer> s : SIGHT) if (s.test(p)) return true;
        return false;
    }

    // ------------------------------------------------------------------ prestrojenie

    /** Kto vie vystupovať ako niekto iný (Prízrak v Elite); {@code null} = teraz je sám sebou. */
    public static void addGuise(Function<ServerPlayer, @Nullable Guise> who) { GUISES.add(who); }

    /** Ako kto pred ľuďmi hráč práve vystupuje. */
    public static Guise guise(ServerPlayer p) {
        for (Function<ServerPlayer, @Nullable Guise> f : GUISES) {
            Guise g = f.apply(p);
            if (g != null) return g;
        }
        return new Guise(p.getUUID().toString(), p.getGameProfile().name());
    }

    /** Povesť jednej osoby medzi ľuďmi: koľkí ju poznajú a ich priemerná dôvera v %. Prejde všetky mysle, volať len pri otvorení okna. */
    public record Standing(int known, int trust) {
    }

    public static Standing standing(MinecraftServer server, String who) {
        int known = 0, sum = 0;
        for (Mind m : MindData.get(server).book.minds.values()) {
            Mind.Tie t = m.ties.get(who);
            if (t == null) continue;
            known++;
            sum += t.trust;
        }
        return new Standing(known, known == 0 ? 0 : Math.round(sum / (float) known));
    }
}
