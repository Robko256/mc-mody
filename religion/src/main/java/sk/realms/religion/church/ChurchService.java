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
import sk.realms.religion.core.Gazette;
import sk.realms.religion.core.God;
import sk.realms.religion.core.Grain;
import sk.realms.elite.api.EliteApi;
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

    public static Church church(MinecraftServer server) { return ChurchData.get(server).church; }

    public static long day(MinecraftServer server) { return EconomyService.day(server); }

    public static String account(UUID town) { return "church:" + town; }

    /** Od tejto úrovne kult pozná tajomstvá kardinálov a smie na nich zatlačiť. */
    public static final int PRESSURE = 3;

    public static @Nullable Cult cult(ServerPlayer sp) {
        if (!CultService.commands(sp, God.FOUNDER)) return null;
        Cult c = CultService.cult(sp.level().getServer());
        return c.level >= PRESSURE ? c : null;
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

    private static boolean cursed(ServerPlayer sp) { return church(sp.level().getServer()).excommunicated.contains(sp.getUUID().toString()); }

    /** Ľudia mesta zmenia názor na hráča. */
    static void turn(MinecraftServer server, UUID town, ServerPlayer sp, int affection, int trust) {
        for (var person : CivilizationApi.people(server, town))
            if (person.adult() && Folk.find(server, person.id()) != null) Minds.edit(server, person.id()).bond(sp.getUUID().toString(), sp.getGameProfile().name(), affection, trust, day(server));
    }

    public static Answer donate(ServerPlayer sp, UUID town, int size) {
        MinecraftServer server = sp.level().getServer();
        if (parish(server, town) == null) return Answer.NO_CHURCH;
        if (cursed(sp)) return Answer.CURSED;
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
        if (cursed(sp)) return Answer.CURSED;
        Church church = church(server);
        Church.Diocese d = church.diocese(town.toString());
        long day = day(server);
        if (day - d.preached < Church.WEEK) return Answer.WAIT;
        if (!church.spend(d, sp.getUUID().toString(), PriceLevel.live(Church.SERMON), day)) return Answer.NO_FAVOUR;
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
        long cost = PriceLevel.live(Church.VOTE);
        if (church.favour(d, who, day(server)) < cost) return Answer.NO_FAVOUR;
        if (!StateLink.sway(server, s.id(), motion, yes)) return Answer.ALREADY;
        if (church.recognised.contains(who) && s.head().equals(sp.getUUID())) StateLink.sway(server, s.id(), motion, yes);
        church.spend(d, who, cost, day(server));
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
        if (cursed(sp)) return Answer.CURSED;
        if (church.recognised.contains(who)) return Answer.ALREADY;
        if (!church.spend(church.diocese(town.toString()), who, PriceLevel.live(Church.RECOGNITION), day(server))) return Answer.NO_FAVOUR;
        church.recognised.add(who);
        for (var person : CivilizationApi.people(server, town)) if (person.adult() && Folk.find(server, person.id()) != null)
            Minds.edit(server, person.id()).bond(who, sp.getGameProfile().name(), 12, 15, day(server));
        return done(server);
    }

    /** Biskup odporučí veriacim kandidáta; v jedných voľbách raz. */
    public static Answer endorse(ServerPlayer sp, UUID town, int party) {
        MinecraftServer server = sp.level().getServer();
        Parish p = parish(server, town);
        StateLink.State s = p == null ? null : state(server, p);
        if (s == null) return Answer.NO_STATE;
        if (cursed(sp)) return Answer.CURSED;
        Church church = church(server);
        Church.Diocese d = church.diocese(town.toString());
        String key = s.id() + ":" + s.election(), who = sp.getUUID().toString();
        if (church.endorsed.contains(key)) return Answer.ALREADY;
        long cost = PriceLevel.live(Church.VOTE);
        if (church.favour(d, who, day(server)) < cost) return Answer.NO_FAVOUR;
        if (!StateLink.endorse(server, s.id(), party)) return Answer.NO_MOTION;
        church.spend(d, who, cost, day(server));
        church.endorsed.add(key);
        while (church.endorsed.size() > 12) church.endorsed.removeFirst();
        return done(server);
    }

    // ------------------------------------------------------------------ sedem zrniek

    /** Čo o zakladateľovi a meste práve platí. */
    public static Grain.Now now(ServerPlayer sp, Parish p) {
        MinecraftServer server = sp.level().getServer();
        Church church = church(server);
        String who = sp.getUUID().toString();
        long hour = server.overworld().getOverworldClockTime() % 24_000;
        boolean at = p.desk() != null && sp.level() == server.overworld() && sp.blockPosition().closerThan(p.desk(), 8);
        return new Grain.Now(p.town().toString(), hour >= 13_000, at, church.favour(church.diocese(p.town().toString()), who, day(server)) >= PriceLevel.live(Grain.ALMS),
                CultService.cult(server).level, church.recognised.contains(who));
    }

    public static Answer grain(ServerPlayer sp, UUID town, int number) {
        MinecraftServer server = sp.level().getServer();
        Parish p = parish(server, town);
        if (p == null || number < 0 || number >= Grain.values().length) return Answer.NO_CHURCH;
        if (!CultService.commands(sp, God.FOUNDER)) return Answer.NOT_CULT;
        Grain g = Grain.values()[number];
        Church church = church(server);
        if (g.has(church)) return Answer.ALREADY;
        if (!g.ready(church, now(sp, p))) return Answer.NOT_READY;
        if (g.take(church)) {
            EliteApi.unchain(server);
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news.unchained").withStyle(net.minecraft.ChatFormatting.GOLD));
        }
        return done(server);
    }

    // ------------------------------------------------------------------ kult

    /** Zakladateľ zatlačí na kardinála, aby volil vybraného kandidáta. */
    public static Answer push(ServerPlayer sp, String candidate) {
        MinecraftServer server = sp.level().getServer();
        if (!CultService.commands(sp, God.FOUNDER)) return Answer.NOT_CULT;
        if (cult(sp) == null) return Answer.LEVEL;
        Answer r = church(server).push(candidate, day(server));
        return r == Answer.NONE ? done(server) : r;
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

    /** Meno duchovného, ktorý neprišiel z mesta, je dané jeho ID. */
    public static String name(UUID id) {
        int n = (int) Math.floorMod(id.getLeastSignificantBits(), 100_000L);
        return sk.realms.economy.people.Calendar.at(false, n) + " " + sk.realms.economy.people.Surnames.at(false, n);
    }

    /** Doplní úrady cirkvi podľa toho, ktoré mestá a štáty dnes sú. */
    public static void staff(MinecraftServer server) {
        Church church = church(server);
        List<Parish> all = parishes(server);
        List<String> states = all.stream().map(p -> state(server, p)).filter(x -> x != null).map(x -> x.id().toString()).distinct().toList();
        church.staff(all.stream().map(p -> p.town().toString()).toList(), states, day(server), ChurchService::name, town -> {
            Parish p = parish(server, UUID.fromString(town));
            // Povolanie dostane najmladší dospelý muž mesta, ktorý ešte neslúži v kostole.
            var man = CivilizationApi.people(server, UUID.fromString(town)).stream()
                    .filter(x -> x.adult() && !x.female() && x.species().isEmpty() && (p == null || !x.id().equals(p.priest())) && church.person(x.id().toString()) == null)
                    .min(Comparator.<CivilizationApi.Person>comparingInt(CivilizationApi.Person::years).thenComparing(CivilizationApi.Person::id)).orElse(null);
            return man == null ? null : new Church.Recruit(man.id().toString(), man.name(), man.years());
        });
    }

    private static void tell(MinecraftServer server, String key, Object... args) {
        server.getPlayerList().broadcastSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news." + key, args), false);
    }

    /** Raz za sekundu; denná práca len pri novom dni (po dlhom spánku najviac mesiac), kolá konkláve podľa hodiny. */
    public static void daily(MinecraftServer server) {
        Church church = church(server);
        long today = day(server);
        // Nové mesto či štát dostane duchovných hneď, nie až ďalší deň.
        int before = church.clergy.size();
        staff(server);
        if (church.clergy.size() != before) ChurchData.get(server).setDirty();
        Treasury.endow(server);
        if (church.day < today) {
            if (church.day == Long.MIN_VALUE) church.day = today;
            List<Parish> all = parishes(server);
            for (long day = Math.max(church.day + 1, today - 28); day <= today; day++) {
                for (Parish p : all) day(server, church, p, day);
                for (Church.Clergy dead : church.mortality(day)) tell(server, dead.rank == Church.Rank.POPE ? "pope_dead" : "dead", dead.name);
                if (day % Church.WEEK == 0) {
                    vision(server, church, all);
                    Treasury.week(server, all);
                }
                gazette(server, church, day);
            }
            church.day = today;
            staff(server);
            Orders.daily(server);
            ChurchData.get(server).setDirty();
        }
        conclave(server);
    }

    /** Škandály a nedeľné číslo novín. */
    private static void gazette(MinecraftServer server, Church church, long today) {
        Gazette.brew(church, today);
        for (var s : Gazette.day(church, today)) {
            tell(server, "news.unmasked", s.name);
            // Kto si škandál vymyslel, pôjde z cirkvi.
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) if (CultService.commands(sp, God.FOUNDER)) Treasury.excommunicate(server, sp);
        }
        if (Gazette.issue(church, today))
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (!CultService.commands(sp, God.FOUNDER)) continue;
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news.warning").withStyle(net.minecraft.ChatFormatting.GOLD));
                for (Parish p : parishes(server)) for (var person : CivilizationApi.people(server, p.town()))
                    if (person.adult() && Folk.find(server, person.id()) != null) Minds.edit(server, person.id()).bond(sp.getUUID().toString(), sp.getGameProfile().name(), -5, -3, today);
            }
    }

    /** Zakladateľove ťahy proti novinám: rozšíriť skrytý škandál, vymyslieť nový, kúpiť tlačiara, podstrčiť správu. */
    public static Answer spread(ServerPlayer sp, UUID town) {
        MinecraftServer server = sp.level().getServer();
        Answer no = ears(sp, 1);
        if (no != Answer.NONE) return no;
        Church church = church(server);
        var s = church.scandals.stream().filter(x -> !x.open).findFirst().orElse(null);
        if (s == null) return Answer.NOTHING;
        Gazette.publish(church, s, day(server));
        return done(server);
    }

    public static Answer invent(ServerPlayer sp, UUID town) {
        MinecraftServer server = sp.level().getServer();
        Answer no = ears(sp, PRESSURE);
        if (no != Answer.NONE) return no;
        return Gazette.invent(church(server), town.toString(), day(server)) == null ? Answer.NOTHING : done(server);
    }

    public static Answer printer(ServerPlayer sp, UUID town, boolean plant) {
        MinecraftServer server = sp.level().getServer();
        Answer no = ears(sp, 1);
        if (no != Answer.NONE) return no;
        Church church = church(server);
        if (plant ? church.planted : church.bought) return Answer.ALREADY;
        open(server, town);
        if (!move(server, EconomyService.account(sp).id(), account(town), PriceLevel.live(Gazette.PRINTER), "realms_religion.memo.printer")) return Answer.NO_MONEY;
        if (plant) church.planted = true;
        else church.bought = true;
        return done(server);
    }

    private static Answer ears(ServerPlayer sp, int level) {
        if (!CultService.commands(sp, God.FOUNDER)) return Answer.NOT_CULT;
        return CultService.cult(sp.level().getServer()).level >= level ? Answer.NONE : Answer.LEVEL;
    }

    /** Deň po smrti pápeža idú tri kolá: ráno, na obed a večer. Kto ich prespí, dozvie sa výsledok. */
    public static void conclave(MinecraftServer server) {
        Church church = church(server);
        if (church.conclave == null) return;
        long today = day(server), hour = EconomyService.time(server) % 24_000;
        int due = today > church.conclave.day ? Church.ROUNDS : today < church.conclave.day ? 0 : hour >= 11_000 ? 3 : hour >= 6_000 ? 2 : hour >= 1_000 ? 1 : 0;
        while (church.conclave != null && church.conclave.round < due) {
            if (church.electors(today).isEmpty()) return;
            Church.Clergy pope = church.round(today);
            if (pope == null) tell(server, "black");
            else tell(server, "white", pope.name, church.popeName);
            ChurchData.get(server).setDirty();
        }
    }

    public static int believers(List<Parish> all) { return all.stream().mapToInt(Parish::people).sum(); }

    /** Týždenné videnie. Zakladateľ sa o ňom dozvie; keď pápež vysloví jeho meno, mestá sa od neho odvrátia. */
    private static void vision(MinecraftServer server, Church church, List<Parish> all) {
        if (all.isEmpty() || church.pope() == null || server.getPlayerList().getPlayers().stream().noneMatch(x -> CultService.commands(x, God.FOUNDER))) return;
        boolean named = church.vision(believers(all));
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (!CultService.commands(sp, God.FOUNDER)) continue;
            sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("realms_religion.church.news." + (named ? "named" : "vision"), church.popeName, church.suspicion));
            if (!named) continue;
            Treasury.excommunicate(server, sp);
            for (Parish p : all) turn(server, p.town(), sp, -10, -5);
        }
    }

    private static void day(MinecraftServer server, Church church, Parish p, long day) {
        Church.Diocese d = church.diocese(p.town().toString());
        for (String who : church.confess(d, conscience(server, p))) Rites.confessed(server, p, who);
        church.attended.values().removeIf(last -> day - last > Church.MEMORY);
        // Raz za týždeň cirkev rozdá časť darov mestu; milosrdný pápež všetko.
        if (day % Church.WEEK == 0) {
            long has = EconomyService.state(server).ledger().hasAccount(account(p.town())) ? EconomyService.state(server).ledger().balance(account(p.town())) : 0;
            long give = church.program() == Church.Program.MERCY ? has : has / 2;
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
        if (p == null) return 0;
        Church church = church(server);
        StateLink.State state = state(server, p);
        return (church.program() == Church.Program.MERCY ? 4 : 2) + (church.officer(Church.Office.ALMONER) == null ? 0 : 1)
                + (state != null && church.concordats.contains(state.id().toString()) ? 2 : 0);
    }
}
