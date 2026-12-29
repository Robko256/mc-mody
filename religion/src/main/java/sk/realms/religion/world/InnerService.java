package sk.realms.religion.world;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.MindEvent;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.world.EconomyService;
import sk.realms.elite.api.EliteApi;
import sk.realms.religion.church.ChurchService;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.Cult.Refusal;
import sk.realms.religion.core.CultData;
import sk.realms.religion.core.Inner;
import sk.realms.religion.core.Words;
import sk.realms.religion.crypt.Wall;

/** Vnútorný poriadok kultu zakladateľa vo svete ({@link Inner}): vysviacky, kukly, súd, nálada mesta, proroctvo a boj s cirkvou. */
public final class InnerService {
    /** Najviac blízkych, ktorých sa pohreb dotkne, a odkedy je niekto blízky. */
    private static final int KIN = 12, CLOSE = 10;

    private InnerService() {
    }

    private static long day(MinecraftServer server) { return EconomyService.day(server); }

    /** Cirkev je len vo svete s Civilization. */
    private static boolean church() { return ModList.get().isLoaded("realms_civilization"); }

    // ------------------------------------------------------------------ hodnosti

    public static Refusal ordain(ServerPlayer sp, String person, Cult.Power p) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        if (in == null) return Refusal.NOT_YOURS;
        if (!CultService.present(sp)) return Refusal.COME;
        Inner.Cocoon x = in.next(day(server));
        Refusal r = in.ordain(c, person, p, day(server));
        if (r != Refusal.NONE) return r;
        CryptLife.ordain(server, c, person, x == null ? "" : x.id);
        Wall.show(server, c);
        CultService.dirty(server);
        return r;
    }

    public static Refusal recall(ServerPlayer sp, UUID person) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        if (in == null) return Refusal.NOT_YOURS;
        if (!CultService.present(sp)) return Refusal.COME;
        Refusal r = in.recall(c, person.toString(), day(server));
        if (r != Refusal.NONE) return r;
        die(server, person);
        Wall.show(server, c);
        CultService.dirty(server);
        return r;
    }

    // ------------------------------------------------------------------ smrť a kukly

    private static void die(MinecraftServer server, UUID person) {
        if (Minds.of(server, person).grip != null) Minds.unbind(server, person);
        Minds.end(server, person, MindEvent.Kind.KILLED);
    }

    /** Kto za človekom bude smútiť. */
    /** Väzba môže byť aj k firme alebo hráčovi; smútiť za mŕtvym vie len človek zo sveta. */
    private static boolean human(MinecraftServer server, String key) {
        try { return Folk.find(server, UUID.fromString(key)) != null; } catch (IllegalArgumentException e) { return false; }
    }

    private static List<String> kin(MinecraftServer server, UUID person) {
        return Minds.of(server, person).ties.entrySet().stream().filter(e -> e.getValue().affection >= CLOSE && human(server, e.getKey())).sorted(Comparator.comparingInt((Map.Entry<String, Mind.Tie> e) -> -e.getValue().affection).thenComparing(Map.Entry::getKey))
                .limit(KIN).map(Map.Entry::getKey).toList();
    }

    /** Niekto zomrel: naplní sa proroctvo a kto patril kultu alebo ho cirkev nepochová, ide do kukly. */
    static void death(MinecraftServer server, Cult c, UUID person) {
        Inner in = c.inner();
        if (in == null || c.level == 0) return;
        String id = person.toString();
        long day = day(server);
        if (in.happened(c, Inner.Omen.DEATH, day)) prophecy(server, c);
        if (in.trial != null && in.trial.id.equals(id)) in.trial = null;
        if (in.cocoon(id) != null) return;
        Cult.Human known = c.member(id);
        if (known == null) known = c.subject(id);
        if (known == null) known = c.chosen(id);
        Folk.Person p = Folk.find(server, person);
        // Cudzieho si kult vezme, len keď nemá žiadnu kuklu a zosnulý nechodil na omšu; ostatných pochová cirkev.
        boolean ours = known != null || c.used.containsKey(id), stray = p != null && p.adult() && in.cocoons.isEmpty() && !faithful(server, id, day);
        if ((ours || stray) && (known != null || p != null)) in.bury(c, id, known != null ? known.name : p.name(), kin(server, person), day);
        CultService.dirty(server);
    }

    private static boolean faithful(MinecraftServer server, String id, long day) { return church() && ChurchService.church(server).faithful(id, day); }

    /** Vyvolený ide do kukly za živa: boh ním zaplatí symbionta. */
    public static Refusal wrap(ServerPlayer sp, UUID person) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        if (in == null) return Refusal.NOT_YOURS;
        Cult.Chosen h = c.chosen(person.toString());
        Folk.Person p = Folk.find(server, person);
        if (h == null || p == null) return Refusal.NOBODY;
        if (People.magnate(p)) return Refusal.MIGHTY;
        if (c.level < 2 || c.site == null || c.site.built < 2) return Refusal.YOUNG;
        if (!CultService.present(sp)) return Refusal.COME;
        if (!in.bury(c, h.id, h.name, kin(server, person), day(server))) return Refusal.COCOONS;
        die(server, person);
        CultService.dirty(server);
        return Refusal.NONE;
    }

    public static Refusal burn(ServerPlayer sp, String id) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        if (in == null) return Refusal.NOT_YOURS;
        if (!CultService.present(sp)) return Refusal.COME;
        Inner.Cocoon x = in.cocoon(id);
        Refusal r = in.burn(c, id, day(server));
        if (r != Refusal.NONE || x == null) return r;
        for (String k : x.kin) {
            UUID who = UUID.fromString(k);
            if (Folk.find(server, who) == null) continue;
            Minds.impose(server, who, Emotion.SADNESS, 0, "", "", CultService.DAYS);
            Minds.edit(server, who).bond(c.god, sp.getGameProfile().name(), 15, 15, day(server));
        }
        CryptLife.burn(server, c, id);
        CultService.dirty(server);
        return r;
    }

    /** Zakuklení si prídu po symbionta (EliteApi.hatch). */
    static EliteApi.@Nullable Symbiont hatch(MinecraftServer server) {
        Cult c = CultService.cult(server);
        Inner in = c.inner();
        Inner.Cocoon x = in == null ? null : in.hatch(c, day(server));
        if (x == null) return null;
        CultService.dirty(server);
        return new EliteApi.Symbiont(x.id, x.name, x.lives);
    }

    // ------------------------------------------------------------------ súd

    public static Refusal mercy(ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        Inner.Trial t = in == null ? null : in.mercy(c, day(server));
        if (t == null) return Refusal.NOBODY;
        CultService.free(server, c, t.uuid());
        CultService.dirty(server);
        return Refusal.NONE;
    }

    // ------------------------------------------------------------------ nočný obrad a proroctvo

    /** Pocit sa rozleje mestom: najprv k tým, čo sú už rozrušení, lebo v nich nájde pôdu. Vráti počet ľudí. */
    static int mood(MinecraftServer server, Cult c, Emotion e) {
        Inner in = java.util.Objects.requireNonNull(c.inner());
        long day = day(server);
        List<Folk.Person> l = Folk.all(server).values().stream().filter(p -> p.adult() && !CultData.get(server).taken(p.id().toString()) && Minds.of(server, p.id()).grip == null && !EliteApi.sheltered(server, p.id()))
                .sorted(Comparator.comparingInt((Folk.Person p) -> -Minds.of(server, p.id()).level(e, day)).thenComparing(Folk.Person::id)).limit(in.reach(c)).toList();
        for (Folk.Person p : l) Minds.impose(server, p.id(), e, in.strength(c), "", "", CultService.DAYS);
        if (!l.isEmpty()) c.report(day, "mood", "#" + e.key(), Integer.toString(l.size()));
        return l.size();
    }

    public static Refusal prophesy(ServerPlayer sp, Inner.Omen o) {
        MinecraftServer server = sp.level().getServer();
        Cult c = CultService.cult(sp);
        Inner in = c == null ? null : c.inner();
        if (in == null) return Refusal.NOT_YOURS;
        if (o != Inner.Omen.DEATH && !in.parson) return Refusal.NO_CHURCH;
        Refusal r = in.prophesy(c, o, day(server));
        if (r != Refusal.NONE) return r;
        in.repute = church() ? ChurchService.church(server).reputation : 0;
        CultService.dirty(server);
        return r;
    }

    private static void prophecy(MinecraftServer server, Cult c) {
        ServerPlayer sp = CultService.god(server, c);
        if (sp != null) Mail.send(sp, c.kind(), List.of(Words.tr(c, "letter.omen")));
    }

    /** Veriaci cirkvi prišiel ku kultu. */
    static void turned(MinecraftServer server, Cult c, UUID person) {
        Inner in = c.inner();
        long day = day(server);
        if (in == null || !faithful(server, person.toString(), day)) return;
        ChurchService.church(server).attended.remove(person.toString());
        if (in.happened(c, Inner.Omen.FAITH, day)) prophecy(server, c);
    }

    // ------------------------------------------------------------------ deň

    /** Pred ránom sa kult pozrie na cirkev. */
    static void look(MinecraftServer server, Cult c) {
        Inner in = c.inner();
        if (in == null) return;
        c.settle(day(server));
        if (!church()) return;
        Church ch = ChurchService.church(server);
        List<ChurchService.Parish> all = ChurchService.parishes(server);
        in.parson = !all.isEmpty();
        in.exorcist = ch.exorcists.stream().anyMatch(e -> !e.fallen);
        in.church = ChurchService.believers(all) * ch.reputation / 100;
        if (in.omen == Inner.Omen.SHAME && ch.reputation <= in.repute - 5 && in.happened(c, Inner.Omen.SHAME, day(server))) prophecy(server, c);
    }

    /** Čo priniesla noc; správy pôjdu bohu listom. */
    static void night(MinecraftServer server, Cult c, Inner.Night n, List<Component> news) {
        Inner in = c.inner();
        if (in == null) return;
        long day = c.day;
        for (Cult.Human h : n.healed) {
            church(server, c, h);
            news.add(Words.tr(c, "letter.healed", Folk.name(h.name)));
        }
        for (Cult.Human h : n.saved) {
            church(server, c, h);
            news.add(Words.tr(c, "letter.saved", Folk.name(h.name)));
        }
        for (int i = 0; i < n.names; i++) name(server, c, news);
        for (Cult.Human h : n.dead) {
            Folk.Person p = Folk.find(server, h.uuid());
            if (p != null && !People.magnate(p)) {
                in.bury(c, h.id, h.name, kin(server, h.uuid()), day);
                die(server, h.uuid());
            } else CultService.free(server, c, h.uuid());
            news.add(Words.tr(c, "letter.judged", Folk.name(h.name)));
        }
        if (n.week && c.holds(Cult.Power.PRESS)) name(server, c, news);
        if (n.broken) broken(server, c, day);
        if (in.trial != null && in.trial.nights == 0) news.add(Words.tr(c, "letter.betrayed", Folk.name(in.trial.name)));
        Cult.Member p = in.patient(c);
        if (p != null && p.healed == day) news.add(Words.tr(c, "letter.healing", Folk.name(p.name), in.patience(c)));
    }

    /** Vrátil sa k cirkvi: je voľný a odteraz chodí na omšu. */
    private static void church(MinecraftServer server, Cult c, Cult.Human h) {
        CultService.free(server, c, h.uuid());
        if (church()) ChurchService.church(server).attended.put(h.id, day(server));
    }

    /** Zradca alebo Našepkávači povedia jedno meno: jeho tajomstvo ide do archívu. */
    private static void name(MinecraftServer server, Cult c, List<Component> news) {
        Folk.Person p = People.targets(server, c, 60).stream().filter(x -> !c.confessed.contains(x.id().toString())).findFirst().orElse(null);
        if (p == null) return;
        c.learn(p.id().toString());
        c.report(c.day, "named", p.name());
        news.add(Words.tr(c, "letter.named", Folk.name(p.name())));
    }

    /** Silnejší kult láme veriacich: jeden týždenne prestane veriť a zostane mu strach. */
    private static void broken(MinecraftServer server, Cult c, long day) {
        if (!church()) return;
        Church ch = ChurchService.church(server);
        String who = ch.attended.keySet().stream().sorted().filter(x -> {
            Folk.Person p = Folk.find(server, UUID.fromString(x));
            return p != null && p.adult() && !CultData.get(server).taken(x) && !EliteApi.sheltered(server, p.id()) && !EliteApi.schooled(server, p.id());
        }).findFirst().orElse(null);
        if (who == null) return;
        ch.attended.remove(who);
        UUID id = UUID.fromString(who);
        Minds.impose(server, id, Emotion.FEAR, 50, "", "", CultService.DAYS);
        c.report(day, "broken", java.util.Objects.requireNonNull(Folk.find(server, id)).name());
    }
}
