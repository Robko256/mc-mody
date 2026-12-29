package sk.realms.religion.church;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.PriceLevel;
import sk.realms.economy.core.TxType;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;
import sk.realms.religion.compat.StateLink;
import sk.realms.religion.core.Church;
import sk.realms.religion.core.Church.Answer;
import sk.realms.religion.core.ChurchData;
import sk.realms.religion.core.Cult;
import sk.realms.religion.core.God;
import sk.realms.religion.world.CultService;

/** Čo cirkev robí vo svete. Rozhoduje server; trieda potrebuje Civilization. */
public final class ChurchService {
    /** Koľko dní drží kázeň a na koľko ľudí v meste siahne. */
    private static final int DAYS = 7, CROWD = 60;

    /** Mesto s kostolom; {@code priest} je obyvateľ, ktorý tam slúži, {@code null} = farára poslalo biskupstvo. */
    public record Parish(UUID town, String name, BlockPos center, @Nullable BlockPos desk, @Nullable UUID priest, String priestName, int people) { }

    private ChurchService() {
    }

    public static List<Parish> parishes(MinecraftServer server) {
        List<Parish> out = new ArrayList<>();
        for (var s : CivilizationApi.settlements(server)) {
            var churches = CivilizationApi.buildings(server, s.id(), "church");
            if (churches.isEmpty()) continue;
            var b = churches.getFirst();
            // Farár je muž: prvý muž z obsadenia kostola. Keď tam žiadny neslúži, pošle ho biskupstvo.
            var man = churches.stream().flatMap(x -> x.staff().stream()).map(id -> CivilizationApi.person(server, id).orElse(null)).filter(x -> x != null && !x.female()).findFirst().orElse(null);
            UUID priest = man == null ? null : man.id();
            String name = man == null ? "" : man.name();
            out.add(new Parish(s.id(), s.name(), s.center(), b.desk(), priest, name, s.population()));
        }
        return out;
    }

    public static @Nullable Parish parish(MinecraftServer server, UUID town) { return parishes(server).stream().filter(p -> p.town().equals(town)).findFirst().orElse(null); }

    private static Church church(MinecraftServer server) { return ChurchData.get(server).church; }

    private static long day(MinecraftServer server) { return EconomyService.day(server); }

    private static String account(UUID town) { return "church:" + town; }

    /** Zakladateľov kult, ak mu hráč velí a siaha na biskupov (5. úroveň). */
    public static @Nullable Cult cult(ServerPlayer sp) {
        if (!CultService.commands(sp, God.FOUNDER)) return null;
        Cult c = CultService.cult(sp.level().getServer());
        return c.level >= Cult.LEVELS ? c : null;
    }

    public static StateLink.@Nullable State state(MinecraftServer server, Parish p) { return ModList.get().isLoaded("realms_governance") ? StateLink.at(server, p.center()) : null; }

    // ------------------------------------------------------------------ hráč

    private static boolean move(MinecraftServer server, String from, String to, long sum, String memo) {
        Ledger ledger = EconomyService.state(server).ledger();
        if (sum <= 0 || ledger.balance(from) < sum || !ledger.transfer(TxType.TRANSFER, from, to, sum, memo, null, day(server), EconomyService.time(server)).ok()) return false;
        EconomySavedData.get(server).setDirty();
        return true;
    }

    private static void open(MinecraftServer server, UUID town) {
        Ledger ledger = EconomyService.state(server).ledger();
        if (!ledger.hasAccount(account(town))) ledger.openAccount(account(town), AccountKind.HOUSEHOLD, "", "realms_religion.church.account", day(server));
    }

    public static Answer donate(ServerPlayer sp, UUID town, int size) {
        MinecraftServer server = sp.level().getServer();
        if (parish(server, town) == null) return Answer.NO_CHURCH;
        long sum = PriceLevel.live(Church.GIFTS[Math.clamp(size, 0, Church.GIFTS.length - 1)]);
        open(server, town);
        if (!move(server, EconomyService.account(sp).id(), account(town), sum, "realms_religion.memo.church")) return Answer.NO_MONEY;
        church(server).donate(church(server).diocese(town.toString()), sp.getUUID().toString(), sum, day(server));
        return done(server);
    }

    /** Biskup káže: {@code peace} = upokojí mesto, inak ho za hráča pochváli. */
    public static Answer preach(ServerPlayer sp, UUID town, boolean peace) {
        MinecraftServer server = sp.level().getServer();
        Parish p = parish(server, town);
        if (p == null) return Answer.NO_CHURCH;
        Church church = church(server);
        Church.Diocese d = church.diocese(town.toString());
        long day = day(server);
        if (day - d.preached < Church.WEEK) return Answer.WAIT;
        if (!(d.held && cult(sp) != null) && !church.spend(d, sp.getUUID().toString(), PriceLevel.live(Church.SERMON), day)) return Answer.NO_FAVOUR;
        d.preached = day;
        int n = 0;
        for (var person : CivilizationApi.people(server, town)) {
            if (n >= CROWD || !person.adult() || Folk.find(server, person.id()) == null) continue;
            n++;
            if (peace) {
                Minds.impose(server, person.id(), Emotion.CONTENT, 60, "", "", DAYS);
                for (Emotion e : List.of(Emotion.ANGER, Emotion.FEAR, Emotion.REVENGE)) Minds.impose(server, person.id(), e, 0, "", "", DAYS);
            } else Minds.edit(server, person.id()).bond(sp.getUUID().toString(), sp.getGameProfile().name(), 10, 8, day);
        }
        return done(server);
    }

    /** Biskup zoženie hlasy za alebo proti návrhu v štáte; každý návrh raz za biskupstvo. Uznanému vládcovi idú dvakrát toľko. */
    public static Answer sway(ServerPlayer sp, UUID town, int motion, boolean yes) {
        MinecraftServer server = sp.level().getServer();
        Parish p = parish(server, town);
        StateLink.State s = p == null ? null : state(server, p);
        if (s == null) return Answer.NO_STATE;
        if (s.motions().stream().noneMatch(m -> m.id() == motion)) return Answer.NO_MOTION;
        Church church = church(server);
        Church.Diocese d = church.diocese(town.toString());
        String key = s.id() + ":" + motion, who = sp.getUUID().toString();
        if (d.swayed.contains(key)) return Answer.ALREADY;
        boolean free = d.held && cult(sp) != null;
        long cost = church.voteCost(PriceLevel.live(Church.VOTE));
        if (!free && church.favour(d, who, day(server)) < cost) return Answer.NO_FAVOUR;
        if (!StateLink.sway(server, s.id(), motion, yes)) return Answer.ALREADY;
        if (church.recognised.contains(who) && s.head().equals(sp.getUUID())) StateLink.sway(server, s.id(), motion, yes);
        if (!free) church.spend(d, who, cost, day(server));
        d.swayed.add(key);
        while (d.swayed.size() > 40) d.swayed.removeFirst();
        return done(server);
    }

    /** Pápež uzná hlavu štátu: ľudia mesta jej viac veria a biskupove hlasy pre ňu vážia dvojnásobne. */
    public static Answer recognise(ServerPlayer sp, UUID town) {
        MinecraftServer server = sp.level().getServer();
        Parish p = parish(server, town);
        StateLink.State s = p == null ? null : state(server, p);
        if (s == null) return Answer.NO_STATE;
        if (!s.head().equals(sp.getUUID())) return Answer.NOT_HEAD;
        Church church = church(server);
        String who = sp.getUUID().toString();
        if (church.recognised.contains(who)) return Answer.ALREADY;
        if (!church.spend(church.diocese(town.toString()), who, PriceLevel.live(Church.RECOGNITION), day(server))) return Answer.NO_FAVOUR;
        church.recognised.add(who);
        for (var person : CivilizationApi.people(server, town)) if (person.adult() && Folk.find(server, person.id()) != null)
            Minds.edit(server, person.id()).bond(who, sp.getGameProfile().name(), 12, 15, day(server));
        return done(server);
    }

    // ------------------------------------------------------------------ kult

    /** Kult si kúpi biskupa: odvtedy káže a zháňa hlasy zadarmo a spovede idú do archívu kultu. */
    public static Answer take(ServerPlayer sp, UUID town) {
        MinecraftServer server = sp.level().getServer();
        if (parish(server, town) == null) return Answer.NO_CHURCH;
        if (!CultService.commands(sp, God.FOUNDER)) return Answer.NOT_CULT;
        Cult c = cult(sp);
        if (c == null) return Answer.LEVEL;
        Church.Diocese d = church(server).diocese(town.toString());
        if (d.held) return Answer.HELD;
        if (!pay(server, sp, PriceLevel.live(Church.TAKE))) return Answer.NO_MONEY;
        d.held = true;
        d.sins.forEach(c::learn);
        sk.realms.religion.core.CultData.get(server).setDirty();
        return done(server);
    }

    /** Kult s biskupom v hrsti zvolá konkláve a vyberie pápeža. */
    public static Answer conclave(ServerPlayer sp, int choice) {
        MinecraftServer server = sp.level().getServer();
        if (cult(sp) == null) return Answer.NOT_CULT;
        Church church = church(server);
        if (!church.holdsAny()) return Answer.NOT_CULT;
        if (day(server) - church.popeSince < Church.WEEK) return Answer.WAIT;
        if (!pay(server, sp, PriceLevel.live(Church.CONCLAVE))) return Answer.NO_MONEY;
        church.conclave(Church.Stance.of(choice), day(server));
        return done(server);
    }

    /** Peniaze pre kardinálov a ich rodiny skončia v domácnostiach mesta, nezanikajú. */
    private static boolean pay(MinecraftServer server, ServerPlayer sp, long sum) {
        String from = EconomyService.account(sp).id();
        if (EconomyService.state(server).ledger().balance(from) < sum) return false;
        share(server, from, sum, "realms_religion.memo.church");
        return true;
    }

    private static void share(MinecraftServer server, String from, long sum, String memo) {
        List<HouseholdGroup> homes = List.copyOf(NpcService.city(server).groups());
        long left = sum;
        for (int i = 0; i < homes.size(); i++) {
            long part = left / (homes.size() - i);
            if (part > 0 && move(server, from, homes.get(i).accountId(), part, memo)) left -= part;
        }
    }

    private static Answer done(MinecraftServer server) {
        ChurchData.get(server).setDirty();
        return Answer.NONE;
    }

    // ------------------------------------------------------------------ deň

    /** Raz za sekundu; pracuje len pri novom dni. Po dlhom spánku sa dobehne najviac mesiac. */
    public static void daily(MinecraftServer server) {
        Church church = church(server);
        long today = day(server);
        if (church.day >= today) return;
        if (church.day == Long.MIN_VALUE) church.popeSince = church.day = today;
        List<Parish> all = parishes(server);
        for (long day = Math.max(church.day + 1, today - 28); day <= today; day++) {
            if (church.reignOver(day)) church.conclave(Church.Stance.of(church.papacy + 1), day);
            for (Parish p : all) day(server, church, p, day);
        }
        church.day = today;
        ChurchData.get(server).setDirty();
    }

    private static void day(MinecraftServer server, Church church, Parish p, long day) {
        Church.Diocese d = church.diocese(p.town().toString());
        List<String> heard = church.confess(d, conscience(server, p));
        if (d.held) {
            Cult c = CultService.cult(server);
            heard.forEach(c::learn);
            sk.realms.religion.core.CultData.get(server).setDirty();
        }
        // Raz za týždeň cirkev rozdá časť darov mestu; milosrdný pápež všetko.
        if (day % Church.WEEK == 0) {
            long has = EconomyService.state(server).ledger().hasAccount(account(p.town())) ? EconomyService.state(server).ledger().balance(account(p.town())) : 0;
            long give = church.stance == Church.Stance.MERCY ? has : has / 2;
            if (give > 0) share(server, account(p.town()), give, "realms_religion.memo.charity");
        }
    }

    /** Dospelí mesta od najťažšieho svedomia (najhlbší zážitok), bez farára. */
    private static List<String> conscience(MinecraftServer server, Parish p) {
        record Heart(String id, int weight) { }
        return CivilizationApi.people(server, p.town()).stream().filter(x -> x.adult() && !x.id().equals(p.priest()) && Folk.find(server, x.id()) != null)
                .map(x -> new Heart(x.id().toString(), Minds.of(server, x.id()).memories.stream().mapToInt(m -> Math.abs(m.weight)).max().orElse(0)))
                .sorted(Comparator.<Heart>comparingInt(h -> -h.weight()).thenComparing(Heart::id)).map(Heart::id).toList();
    }

    /** Spokojnosť z viery v meste s kostolom. */
    public static int mood(MinecraftServer server, UUID town) {
        Parish p = parish(server, town);
        return p == null ? 0 : church(server).stance == Church.Stance.MERCY ? 4 : 2;
    }
}
