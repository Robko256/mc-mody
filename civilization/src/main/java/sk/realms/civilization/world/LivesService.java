package sk.realms.civilization.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Fate;
import sk.realms.civilization.core.Fate.Arc;
import sk.realms.civilization.core.Fate.Hidden;
import sk.realms.civilization.core.Fate.Path;
import sk.realms.civilization.core.Fitting;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.LifeEvent;
import sk.realms.civilization.core.Lives;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.content.Gesture;
import sk.realms.economy.core.TxType;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Emotion;
import sk.realms.economy.mind.Folk;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.PersonTalk;
import sk.realms.economy.mind.Reactions;
import sk.realms.economy.mind.Rumor;
import sk.realms.economy.mind.Trait;
import sk.realms.economy.net.PersonSnapshot;
import sk.realms.economy.world.EconomySavedData;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.PowerService;
import sk.realms.economy.world.RivalService;

/**
 * Vlastné životy vo svete (docs/civilization/40): denná dávka {@link Lives}, kto s kým obeduje a trávi večer, čo si pri tom hovoria,
 * nočné cesty s tajomstvom, stretnutie s tým, kto sa vrátil, a možnosti na karte človeka. Pravidlá a čísla má {@link Lives}.
 */
public final class LivesService {
    private static final int SETTLE = 10, WORK = 11, REFUSE = 12, MOCK = 13, ACCEPT = 14, DECLINE = 15, REPORT = 20, SILENT = 21, BLACKMAIL = 22, PRAISE = 23, INITIATE = 24, SCARE = 25, SUPPORT = 26, SMALL = 30, BIG = 31, PASS = 32;
    /** Kedy v noci chodia tí, čo niečo skrývajú. */
    private static final int OUT = 13_200, IN = 17_800;
    private static final int HEAR = 14, SPOT = 10, MEET = 26;

    /** Dnešné dvojice osady (obaja smerom k sebe). */
    private record Pairs(long day, Map<UUID, UUID> of) {
    }

    /** Človek ide za hráčom; {@code lead} = ten, kto s ním chce hovoriť, ostatní idú s ním. */
    public static final class Visit {
        final UUID player, lead;
        final long until;
        boolean there;

        Visit(UUID player, UUID lead, long until) {
            this.player = player;
            this.lead = lead;
            this.until = until;
        }
    }

    private static final Map<UUID, Pairs> PAIRS = new HashMap<>();
    private static final Map<UUID, Visit> VISITS = new HashMap<>();

    private LivesService() {
    }

    public static void register() {
        FolkService.register();
        PersonMenu.addPleas(new PersonMenu.Pleas() {
            @Override public PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) { return LivesService.plea(sp, person); }
            @Override public void choose(ServerPlayer sp, UUID person, int choice) { LivesService.choose(sp, person, choice); }
        });
        PersonTalk.addVoice((server, id, me, n) -> {
            Citizen c = CivilizationService.state(server).citizen(id);
            String told = c == null ? null : TaleService.voice(server, c);
            if (told != null) return told;
            return c == null || c.child() ? null : Chatter.line(server, c, fate(server, id), me, new Random(id.hashCode() * 31L + Minds.day(server) * 7 + n));
        });
        PersonTalk.addTale(LivesService::story);
    }

    public static void reset() {
        PAIRS.clear();
        Chores.reset();
        VISITS.clear();
    }

    public static @Nullable Fate fate(MinecraftServer server, UUID id) { return LivesData.get(server).book.of(id); }

    /** Zapíše do života človeka niečo zvonka (príbeh, {@link TaleService}); kto záznam ešte nemá, dostane ho. */
    static void fate(MinecraftServer server, UUID id, java.util.function.Consumer<Fate> change) {
        change.accept(LivesData.get(server).book.fates.computeIfAbsent(id.toString(), k -> new Fate()));
        dirty(server);
    }

    /** Vydal sa do sveta a ešte sa nevrátil. */
    static boolean travels(MinecraftServer server, Citizen c) {
        Fate f = fate(server, c.id());
        return f != null && f.back > 0;
    }

    private static boolean isPlayer(MinecraftServer server, String id) {
        try {
            return CivilizationService.state(server).person(UUID.fromString(id)) == null && Folk.find(server, UUID.fromString(id)) == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static long wage(MinecraftServer server) { return MoneyService.cityWage(server); }

    private static void dirty(MinecraftServer server) {
        LivesData.get(server).setDirty();
        CivilizationService.dirty(server);
        EconomySavedData.get(server).setDirty();
    }

    private static Lives.Day batch(MinecraftServer server, Settlement s, long day) {
        Map<String, Boolean> players = new HashMap<>();
        return new Lives.Day(s, CivilizationService.state(server).citizensOf(s), id -> Minds.edit(server, id), id -> players.computeIfAbsent(id, x -> isPlayer(server, x)), wage(server), day,
                new Random(s.id().getMostSignificantBits() ^ day * 0xD1B54A32D192ED03L), LivesData.get(server).book);
    }

    // ------------------------------------------------------------------ deň

    /** Denná dávka osady; volá sa po prepočte rodín. */
    static void day(ServerLevel level, Settlement s, long day) {
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        faith(server, state, s);
        circle(server, state, s, day);
        Lives.Day d = batch(server, s, day);
        Lives.run(d);
        for (LifeEvent e : d.events) s.record(e);
        for (Lives.Deed x : d.deeds) switch (x.act()) {
            case LEAVE -> {
                // Miesto po ňom osada obsadí; po návrate si nájde nové.
                x.who().setJob(Job.NONE);
                x.who().setChosen(false);
                CivilizationService.discardBody(level, x.who());
            }
            case RETURN -> back(server, s, x.who(), x.fate());
            case STRIKE -> strike(level, s, x.who(), x.fate(), day);
            default -> { }
        }
        if (!d.wed.isEmpty()) {
            People.Day p = new People.Day();
            p.wed.addAll(d.wed);
            for (Citizen c : d.wed) {
                Citizen o = c.partner == null ? null : state.citizen(c.partner);
                if (o != null) Minds.happen(server, c.id(), Happening.WEDDING, o.id().toString(), o.fullName());
            }
            FamilyService.gather(level, state, s, p);
            CivilizationService.house(server, s);
        }
        PAIRS.remove(s.id());
        dirty(server);
    }

    /** Kto patrí tajnému kultu, nesie to ako svoje tajomstvo; kto z neho odišiel, už nič neskrýva. */
    private static void faith(MinecraftServer server, CivilizationState state, Settlement s) {
        var faith = CivilizationApi.faith();
        for (Citizen c : state.citizensOf(s)) {
            Fate f = fate(server, c.id());
            if (f == null) continue;
            boolean member = faith != null && faith.member(server, c.id());
            if (member == (f.hidden == Hidden.CULTIST)) continue;
            f.hidden = member ? Hidden.CULTIST : Hidden.NONE;
            f.exposed = false;
            f.known.clear();
        }
    }

    private static final int SEEKERS = 2;

    /**
     * Pátranie po Elite: koho sa dotkla cudzia moc, alebo je veľmi bystrý a odvážny, začne hľadať, kto za tým stojí. Asi za dva týždne
     * to povie novinám, ak ho Elita dovtedy nezískala alebo neodplašila. Človek na strane Elity pátranie v osade brzdí.
     */
    private static void circle(MinecraftServer server, CivilizationState state, Settlement s, long day) {
        var circle = CivilizationApi.circle();
        boolean on = circle != null && circle.active(server);
        List<Citizen> all = state.citizensOf(s).stream().filter(c -> !c.child() && !c.away && fate(server, c.id()) != null).toList();
        int seekers = 0;
        boolean helped = false;
        for (Citizen c : all) {
            Fate f = fate(server, c.id());
            if (!on && (f.hidden == Hidden.SEEKER || f.hidden == Hidden.ACOLYTE)) quit(f);
            if (f.hidden == Hidden.SEEKER && !f.exposed) seekers++;
            helped |= f.hidden == Hidden.ACOLYTE;
        }
        if (!on) return;
        Random r = new Random(s.id().getLeastSignificantBits() ^ day * 0x9E3779B97F4A7C15L);
        for (Citizen c : all) {
            Fate f = fate(server, c.id());
            Mind m = Minds.of(server, c.id());
            int wit = m.trait(c.id(), Trait.WIT), courage = m.trait(c.id(), Trait.COURAGE);
            if (f.hidden == Hidden.NONE && !f.exposed && f.trail == 0 && seekers < SEEKERS) {
                boolean touched = m.grip == null && m.memories.stream().anyMatch(x -> x.under || x.altered);
                if (touched ? wit + courage < 80 || r.nextInt(3) != 0 : wit < 75 || courage < 55 || r.nextInt(30) != 0) continue;
                f.hidden = Hidden.SEEKER;
                f.trail = touched ? 25 : 1;
                f.known.clear();
                f.tell(day, "seek", "");
                seekers++;
            } else if (f.hidden == Hidden.SEEKER && !f.exposed) {
                f.trail += (4 + wit / 20) / (helped ? 2 : 1);
                if (f.trail >= 100) reveal(server, state, s, c, f, day, r);
            }
        }
    }

    private static void quit(Fate f) {
        f.hidden = Hidden.NONE;
        f.exposed = false;
        f.known.clear();
    }

    /** Pátrač povedal novinám, čo zistil: žiadne meno, len že v tieni niekto je. Mesto sa zľakne. */
    private static void reveal(MinecraftServer server, CivilizationState state, Settlement s, Citizen c, Fate f, long day, Random r) {
        f.trail = 100;
        f.exposed = true;
        f.tell(day, "revealed", "");
        PowerService.state(server).press.add(EconomyService.day(server), "life_seeker", "city", 3, "", 0, "t:" + c.fullName(), "t:" + (s.name().isEmpty() ? s.ownerName() : s.name()));
        for (Citizen o : state.citizensOf(s)) if (o != c && !o.child() && r.nextInt(3) == 0) Minds.edit(server, o.id()).feel(Emotion.FEAR, 25, "", "", "", day);
    }

    /** Pre Elitu: kto po nej pátra a kto sa chystá na niekoho z nich. Čo sa len chystá, vie povedať iba človek na jej strane v tej osade. */
    public static List<CivilizationApi.Whisper> whispers(MinecraftServer server) {
        var circle = CivilizationApi.circle();
        List<CivilizationApi.Whisper> out = new ArrayList<>();
        if (circle == null) return out;
        CivilizationState state = CivilizationService.state(server);
        for (Settlement s : state.settlements()) {
            List<Citizen> all = state.citizensOf(s);
            boolean helped = all.stream().anyMatch(c -> fate(server, c.id()) instanceof Fate f && f.hidden == Hidden.ACOLYTE);
            Component town = CivilizationService.displayName(s);
            for (Citizen c : all) {
                Fate f = fate(server, c.id());
                if (f == null) continue;
                if (f.hidden == Hidden.SEEKER && !f.exposed) out.add(new CivilizationApi.Whisper(c.id(), c.fullName(), town, "seeker", "", Math.min(99, f.trail)));
                Arc a = f.arc;
                if (a != null && a.foe && a.live() && (a.stage == 2 || helped) && member(server, circle, a.about))
                    out.add(new CivilizationApi.Whisper(c.id(), c.fullName(), town, a.stage == 2 ? "back" : "foe", a.who, a.stage == 2 ? 60 : 50));
            }
        }
        out.sort(Comparator.comparingInt(w -> -w.progress()));
        return out;
    }

    private static boolean member(MinecraftServer server, CivilizationApi.Circle circle, String id) {
        try {
            return circle.member(server, UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return false;                                                   // meno, pod ktorým niekto vystupuje
        }
    }

    /** Raz denne: životy ľudí, ktorí už v žiadnej osade nie sú, sa zahodia. */
    static void prune(MinecraftServer server) {
        CivilizationState state = CivilizationService.state(server);
        LivesData.get(server).book.fates.keySet().removeIf(id -> state.person(UUID.fromString(id)) == null);
    }

    /** Človek zomrel: silná krivda alebo vďaka voči hráčovi prejde na jeho dospelé dieťa. */
    static void died(MinecraftServer server, Settlement s, Citizen dead) {
        Lives.inherit(batch(server, s, CivilizationService.day(server)), dead, Minds.of(server, dead.id()));
        Fate f = fate(server, dead.id());
        if (f != null && f.arc != null && f.arc.live()) release(server, f.arc);
        LivesData.get(server).setDirty();
    }

    private static void tell(MinecraftServer server, String who, Component text) {
        ServerPlayer p = find(server, who);
        if (p != null) p.sendSystemMessage(text);
    }

    private static @Nullable ServerPlayer find(MinecraftServer server, String who) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Minds.guise(p).id().equals(who)) return p;
        return null;
    }

    private static MutableComponent tr(String key, Object... args) { return Component.translatable("realms_civilization.lives." + key, args); }

    private static void back(MinecraftServer server, Settlement s, Citizen c, Fate f) {
        if (f.arc != null && f.arc.stage == 2) tell(server, f.arc.about, tr("back." + f.arc.path.key(), c.fullName(), CivilizationService.displayName(s)).withStyle(ChatFormatting.GOLD));
    }

    /** Kto sa vrátil, sa každých pár dní ozve: podnikom, novinami, rečami alebo prázdnou pokladnicou. */
    private static void strike(ServerLevel level, Settlement s, Citizen c, Fate f, long day) {
        MinecraftServer server = level.getServer();
        Arc a = f.arc;
        if (a == null) return;
        Path how = a.path;
        if (how == Path.TRADER) {
            if (a.company.isEmpty()) {
                var firm = RivalService.independent(server).stream().findFirst().orElse(null);
                if (firm != null) {
                    a.company = firm.id();
                    RivalService.manage(server, firm.id(), c.fullName(), DirectorBook.Goal.CRUSH, a.about);
                    String name = firm.name();
                    f.tell(day, "company", name);
                    tell(server, a.about, tr("company", c.fullName(), name).withStyle(ChatFormatting.GOLD));
                    return;
                }
                how = Path.SCRIBE;
            } else return;
        }
        if (how == Path.POLITICIAN) {
            var politics = CivilizationApi.politics();
            String land = politics == null ? null : politics.enter(server, CivilizationApi.info(s), c.id());
            if (land != null) {
                f.tell(day, "seat", land);
                tell(server, a.about, tr("seat", c.fullName(), land).withStyle(ChatFormatting.GOLD));
                return;
            }
        }
        if (how == Path.THIEF) {
            long sum = s.owner().toString().equals(a.about) && s.budget().open ? Math.min(MoneyService.balance(server, s) / 40, wage(server) * 3) : 0;
            if (sum > 0 && Purses.pay(MoneyService.bank(server), s, Purses.treasury(s), TxType.TRANSFER, Map.of(c, sum), "realms_civilization.tx.missing", null) > 0) {
                tell(server, a.about, tr("missing", sum).withStyle(ChatFormatting.GOLD));
                return;
            }
            how = Path.SCRIBE;
        }
        Random r = new Random(c.id().hashCode() ^ day);
        spread(server, s, c, a.foe ? Rumor.Topic.CRUEL : Rumor.Topic.KIND, a.about, a.who, 4, r);
        if (how == Path.FIGHTER) a.met = false;                             // príde si po odpoveď znova
        else if (a.strikes % 2 == 1) {
            // Noviny napíšu, čo im povie: krivda, politik alebo vďaka.
            PowerService.state(server).press.add(EconomyService.day(server), "life_" + (a.foe ? how == Path.POLITICIAN ? "politician" : "grudge" : "thanks"), "city", 2, "", 0, "t:" + c.fullName(), "t:" + a.who);
        }
    }

    private static void release(MinecraftServer server, Arc a) {
        if (!a.company.isEmpty()) RivalService.release(server, a.company);
        a.company = "";
    }

    /** Niekoľko ľudí osady sa od neho dozvie toto. */
    private static void spread(MinecraftServer server, Settlement s, Citizen from, Rumor.Topic topic, String about, String who, int count, Random r) {
        List<Citizen> all = CivilizationService.state(server).citizensOf(s).stream().filter(c -> !c.child() && !c.away && c != from).toList();
        if (all.isEmpty()) return;
        long day = Minds.day(server);
        Minds.edit(server, from.id()).learn(topic, about, who, day);
        for (int i = 0; i < count; i++) {
            Citizen o = all.get(r.nextInt(all.size()));
            Rumor.tell(Minds.edit(server, from.id()), from.id(), "", Minds.edit(server, o.id()), o.id(), day, r);
        }
    }

    // ------------------------------------------------------------------ kto s kým a kde

    private static Map<UUID, UUID> pairs(CivilizationState state, Settlement s, MinecraftServer server) {
        long day = CivilizationService.day(server);
        Pairs p = PAIRS.get(s.id());
        if (p != null && p.day == day) return p.of;
        Map<UUID, UUID> of = new HashMap<>();
        Fate.Book book = LivesData.get(server).book;
        // Zaľúbení majú prednosť pred priateľmi.
        for (int pass = 0; pass < 2; pass++) for (Citizen c : state.citizensOf(s)) {
            Fate f = book.of(c.id());
            if (f == null || !free(c) || of.containsKey(c.id())) continue;
            String with = pass == 0 ? f.goal == Fate.Goal.LOVE ? f.with : "" : f.friend;
            Citizen o = with.isEmpty() ? null : state.citizen(UUID.fromString(with));
            if (o == null || o == c || !free(o) || of.containsKey(o.id())) continue;
            of.put(c.id(), o.id());
            of.put(o.id(), c.id());
        }
        PAIRS.put(s.id(), new Pairs(day, of));
        return of;
    }

    private static boolean free(Citizen c) { return !c.child() && !c.away && !c.laid() && c.job() != Job.GUARD && c.job() != Job.INNKEEPER && c.job() != Job.HOST; }

    /** S kým dnes obeduje alebo trávi večer: dvojica má na dnes len jedno z toho. {@code null} = sám. */
    static @Nullable UUID company(CivilizationState state, Settlement s, Citizen c, int clock) {
        boolean lunch = WorkService.lunch(clock);
        if (!lunch && !WorkService.evening(clock)) return null;
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return null;
        UUID o = pairs(state, s, server).get(c.id());
        if (o == null) return null;
        Fate f = fate(server, c.id()), g = fate(server, o);
        boolean love = f != null && f.goal == Fate.Goal.LOVE && f.with.equals(o.toString()) || g != null && g.goal == Fate.Goal.LOVE && g.with.equals(c.id().toString());
        return love || Math.floorMod((c.id().hashCode() ^ o.hashCode()) + CivilizationService.day(server), 2L) == (lunch ? 0 : 1) ? o : null;
    }

    /** Miesto dvojice: lavička, lampa, studňa alebo strom, každá má svoje; bez nich plocha pri radnici. */
    static BlockPos spot(CivilizationState state, Settlement s, int salt, boolean evening) {
        int k = Math.floorMod(salt * 0x9E3779B9 >>> 8, 1 << 20);
        Site t = evening && k % 3 == 0 ? CivilizationService.firstOf(state, s, Blueprint.Kind.TAVERN) : null;
        if (t != null) return Blueprint.get(t.plan()).entrance(t.origin(), t.facing());
        List<Fitting> all = s.fittings().stream().filter(f -> f.done && (f.kind == Fitting.Kind.LAMP || f.kind == Fitting.Kind.WELL || f.kind == Fitting.Kind.FOUNTAIN || f.kind == Fitting.Kind.TREE || f.kind == Fitting.Kind.SIGN)).toList();
        if (!all.isEmpty()) return all.get(k % all.size()).pos;
        int[] at = {5 + k % 5, 5 + k / 5 % 5};
        return s.hall().offset((k & 64) == 0 ? at[0] : -at[0], 0, (k & 128) == 0 ? at[1] : -at[1]);
    }

    /** Obed alebo večer s priateľom; {@code null} = človek dnes nikoho nemá. */
    static @Nullable BlockPos together(CivilizationState state, Settlement s, Citizen c, int clock) {
        UUID o = company(state, s, c, clock);
        return o == null ? null : spot(state, s, c.id().hashCode() ^ o.hashCode(), WorkService.evening(clock));
    }

    // ------------------------------------------------------------------ nočné cesty

    static boolean prowling(@Nullable ServerLevel level, @Nullable Citizen c) {
        if (level == null || c == null || c.child() || c.laid() || c.away || c.job() == Job.GUARD || c.job() == Job.HOST) return false;
        int clock = WorkService.clock(level);
        if (clock < OUT || clock > IN) return false;
        Fate f = fate(level.getServer(), c.id());
        return f != null && Lives.prowls(f, c.id(), CivilizationService.day(level.getServer()));
    }

    /** Kam v noci ide: zlodej a záletník k cudzím dverám, pašerák za sklad, hráč ku krčme, básnik pod strom. */
    static BlockPos hideout(MinecraftServer server, CivilizationState state, Settlement s, Citizen c) {
        Fate f = fate(server, c.id());
        Hidden h = f == null ? Hidden.POET : f.hidden;
        long day = CivilizationService.day(server);
        int salt = c.id().hashCode() ^ (int) (h == Hidden.THIEF || h == Hidden.SEEKER ? day * 7919 : 77);
        Site x = switch (h) {
            case THIEF, AFFAIR -> {
                List<Site> homes = state.sitesOf(s.id()).stream().filter(y -> y.done() && y.kind() == Blueprint.Kind.HOUSE && !y.id().equals(c.homeSite)).toList();
                yield homes.isEmpty() ? null : homes.get(Math.floorMod(salt, homes.size()));
            }
            case SMUGGLER -> CivilizationService.firstOf(state, s, Blueprint.Kind.WAREHOUSE);
            case GAMBLER -> CivilizationService.firstOf(state, s, Blueprint.Kind.TAVERN);
            default -> null;
        };
        // Kult sa schádza na jednom mieste, každý stojí kúsok od ostatných.
        if (h == Hidden.CULTIST) return spot(state, s, s.id().hashCode(), false).offset(Math.floorMod(salt, 5) - 2, 0, Math.floorMod(salt / 5, 5) - 2);
        Blueprint plan = x == null ? null : Blueprint.get(x.plan());
        return plan == null ? spot(state, s, salt, false) : plan.entrance(x.origin(), x.facing());
    }

    private static void discover(ServerPlayer p, CitizenEntity e, Citizen c, Fate f) {
        String me = Minds.guise(p).id();
        if (f.known.contains(me)) return;
        var faith = CivilizationApi.faith();
        if (f.hidden == Hidden.CULTIST && faith != null && faith.serves(p.level().getServer(), c.id(), p)) return;
        f.known.add(me);
        dirty(p.level().getServer());
        e.say(Chatter.one("caught." + f.hidden.key(), c.id().hashCode()), 100);
        e.getLookControl().setLookAt(p, 60, 60);
        Reactions.act(p.level(), e, Gesture.GASP, SoundEvents.VILLAGER_NO);
        p.sendSystemMessage(tr("seen." + f.hidden.key(), c.fullName()).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ sekunda osady

    /** Raz za sekundu, len pri hráčovi: rozhovory dvojíc, prichytený nočný chodec a príchod toho, kto sa vrátil. */
    static void second(ServerLevel level, Settlement s) {
        MinecraftServer server = level.getServer();
        if (!VISITS.isEmpty()) VISITS.values().removeIf(v -> v.until < level.getGameTime());
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || Math.abs(p.getX() - s.center().getX()) > s.radius() + 24 || Math.abs(p.getZ() - s.center().getZ()) > s.radius() + 24) continue;
            List<CitizenEntity> near = level.getEntitiesOfClass(CitizenEntity.class, p.getBoundingBox().inflate(HEAR, 5, HEAR), e -> s.id().equals(e.settlementId()) && !e.isSleeping());
            CivilizationState state = CivilizationService.state(server);
            for (CitizenEntity e : near) {
                Citizen c = e.citizen();
                Fate f = c == null ? null : fate(server, c.id());
                if (f == null || VISITS.containsKey(c.id())) continue;
                if (prowling(level, c)) {
                    if (e.distanceToSqr(p) < SPOT * SPOT && e.blockPosition().distSqr(hideout(server, state, s, c)) < 40 && p.hasLineOfSight(e)) discover(p, e, c, f);
                    continue;
                }
                if (f.arc != null && f.arc.stage == 2 && !f.arc.met && visit(level, p, e, c, f, near)) continue;
                talk(level, state, s, e, c, f);
            }
        }
        // Kto sa vrátil a hráč stojí ďalej, ide si ho nájsť.
        if (server.getTickCount() % 100 < 20 && !level.isDarkOutside()) for (Citizen c : CivilizationService.state(server).citizensOf(s)) {
            Fate f = fate(server, c.id());
            if (f == null || f.arc == null || f.arc.stage != 2 || f.arc.met || VISITS.containsKey(c.id()) || c.body() == null || !(level.getEntity(c.body()) instanceof CitizenEntity e)) continue;
            ServerPlayer p = find(server, f.arc.about);
            if (p != null && p.level() == level && !p.isSpectator() && p.distanceToSqr(e) < 48 * 48) visit(level, p, e, c, f, level.getEntitiesOfClass(CitizenEntity.class, e.getBoundingBox().inflate(16, 4, 16)));
        }
    }

    /** Dvojica pri sebe sa rozpráva: raz hovorí jeden, raz druhý. */
    private static void talk(ServerLevel level, CivilizationState state, Settlement s, CitizenEntity e, Citizen c, Fate f) {
        if (!e.said().isEmpty() || e.mark() != 0 || e.getRandom().nextInt(4) != 0 || TaleService.voice(level.getServer(), c) != null) return;
        UUID with = company(state, s, c, WorkService.clock(level));
        CitizenEntity o = null;
        for (CitizenEntity x : level.getEntitiesOfClass(CitizenEntity.class, e.getBoundingBox().inflate(3.5, 1.5, 3.5))) {
            if (x == e || x.isSleeping()) continue;
            if (!x.said().isEmpty()) return;                                // teraz hovorí niekto iný
            if (with != null && with.equals(x.citizenId())) o = x;
            else if (o == null && x.getNavigation().isDone()) o = x;
        }
        if (o == null || with == null && (!e.getNavigation().isDone() || e.getRandom().nextInt(6) != 0)) return;
        e.getLookControl().setLookAt(o, 30, 30);
        Gesture.TALK.play(e);
        e.say(Chatter.line(level.getServer(), c, f, o.citizenId().toString(), new Random(e.getRandom().nextLong())), 80);
    }

    // ------------------------------------------------------------------ stretnutie s tým, kto sa vrátil

    private static boolean visit(ServerLevel level, ServerPlayer p, CitizenEntity e, Citizen c, Fate f, List<CitizenEntity> near) {
        if (!Minds.guise(p).id().equals(f.arc.about) || level.isDarkOutside() || VISITS.values().stream().anyMatch(v -> v.player.equals(p.getUUID())) || LawService.errand(c.id()) != null) return false;
        long until = level.getGameTime() + 900;
        VISITS.put(c.id(), new Visit(p.getUUID(), c.id(), until));
        if (f.arc.path == Path.FIGHTER || f.arc.path == Path.TRADER) near.stream().filter(o -> o != e && o.citizen() != null && free(o.citizen()) && !VISITS.containsKey(o.citizenId()) && !o.sitting())
                .sorted(Comparator.comparingInt(o -> -Minds.of(level.getServer(), o.citizenId()).tie(c.id().toString()).affection)).limit(2).forEach(o -> VISITS.put(o.citizenId(), new Visit(p.getUUID(), c.id(), until)));
        return true;
    }

    /** Za kým práve ide. */
    static @Nullable ServerPlayer visiting(CitizenEntity mob) {
        Visit v = VISITS.isEmpty() || mob.citizenId() == null ? null : VISITS.get(mob.citizenId());
        return v != null && mob.level().getPlayerByUUID(v.player) instanceof ServerPlayer p && !p.isSpectator() && p.distanceToSqr(mob) < 60 * 60 ? p : null;
    }

    /** Došiel k hráčovi: povie, kto je, a otvorí sa jeho karta. */
    static void arrived(CitizenEntity mob, ServerPlayer p) {
        Visit v = VISITS.get(mob.citizenId());
        if (v == null || v.there) return;
        v.there = true;
        MinecraftServer server = p.level().getServer();
        if (!v.lead.equals(mob.citizenId())) {
            mob.say(Chatter.one("mate", mob.citizenId().hashCode()), 60);
            Gesture.FIST.play(mob);
            return;
        }
        Fate f = fate(server, mob.citizenId());
        if (f == null || f.arc == null || !f.arc.live()) return;
        f.arc.met = true;
        dirty(server);
        mob.say(Chatter.one("meet." + f.arc.path.key(), mob.citizenId().hashCode()), 160);
        Reactions.act(p.level(), mob, f.arc.foe ? Gesture.POINT : Gesture.WAVE, f.arc.foe ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES);
        p.sendSystemMessage(tr(f.arc.foe ? "met.foe" : "met.friend", mob.citizen().fullName()).withStyle(ChatFormatting.GOLD));
        // Všetci, čo prišli s ním, sa po rozhovore rozídu.
        for (Visit x : VISITS.values()) if (x.lead.equals(v.lead)) x.there |= x == v;
        if (p.containerMenu == p.inventoryMenu) PersonMenu.open(p, mob.citizenId());
    }

    private static void leave(UUID lead) { VISITS.values().removeIf(v -> v.lead.equals(lead)); }

    // ------------------------------------------------------------------ karta človeka

    private static PersonSnapshot.Choice choice(int id, String key, long sum, boolean open) {
        return new PersonSnapshot.Choice(id, "realms_civilization.lives.choice." + key, "realms_civilization.lives.choice." + key + ".text", sum, open);
    }

    /** O človeku v núdzi: hladný, bez domova, bez peňazí alebo na dne. */
    private static @Nullable String need(MinecraftServer server, Settlement s, Citizen c, Fate f) {
        if (f.arc != null && f.arc.stage == 0 && f.arc.foe) return null;
        if (c.home() == null) return "homeless";
        if (c.hungry()) return "hungry";
        return s.budget().open && c.purse() < wage(server) / 4 ? "poor" : null;
    }

    private static PersonSnapshot.@Nullable Plea plea(ServerPlayer sp, UUID person) {
        MinecraftServer server = sp.level().getServer();
        CivilizationState state = CivilizationService.state(server);
        Citizen c = state.citizen(person);
        Settlement s = c == null ? null : state.settlement(c.settlement());
        Fate f = s == null || c.child() ? null : fate(server, person);
        if (f == null) return null;
        String me = Minds.guise(sp).id();
        long have = LawService.funds(sp), wage = wage(server);
        Mind m = Minds.of(server, person);
        if (f.arc != null && f.arc.stage == 2 && f.arc.about.equals(me)) {
            Arc a = f.arc;
            String text = "realms_civilization.lives." + (a.heir ? "heir" : a.foe ? "foe" : "patron");
            if (!a.foe) return new PersonSnapshot.Plea("realms_civilization.lives.friend", text, List.of(), "realms_civilization.lives.hint.friend", 0,
                    List.of(choice(ACCEPT, "accept", gift(server, s, c), true), choice(DECLINE, "decline", 0, true)));
            List<PersonSnapshot.Choice> all = new ArrayList<>();
            all.add(choice(SETTLE, "settle", wage * 3, have >= wage * 3));
            if (s.owner().equals(sp.getUUID())) all.add(choice(WORK, "work", 0, !f.known.contains("no:" + me)));
            all.add(choice(REFUSE, "refuse", 0, true));
            all.add(choice(MOCK, "mock", 0, true));
            return new PersonSnapshot.Plea("realms_civilization.lives.return", text, List.of(), "realms_civilization.lives.hint." + a.path.key(), 0, all);
        }
        var circle = CivilizationApi.circle();
        boolean inside = circle != null && circle.member(server, sp.getUUID());
        // Elita o pátračovi vie z vlastných novín, ostatní ho musia v noci prichytiť.
        if (f.hidden == Hidden.SEEKER && !f.exposed && !f.known.contains("ok:" + me) && (inside || f.known.contains(me)))
            return new PersonSnapshot.Plea("realms_civilization.lives." + (inside ? "seeker" : "secret"), "realms_civilization.lives.secret.seeker" + (inside ? ".elite" : ""), List.of(), "realms_civilization.lives.hint.seeker." + (!inside ? "alone" : m.trait(person, Trait.COURAGE) >= BRAVE ? "brave" : "timid"), 0,
                    inside ? List.of(choice(INITIATE, "initiate", 0, !f.known.contains("no:" + me)), choice(SCARE, "scare", 0, true), choice(SILENT, "leave", 0, true)) : List.of(choice(SUPPORT, "support", 0, true), choice(SILENT, "silent", 0, true)));
        if (f.hidden != Hidden.NONE && f.hidden != Hidden.SEEKER && f.hidden != Hidden.ACOLYTE && !f.exposed && f.known.contains(me) && !f.known.contains("ok:" + me)) {
            if (f.hidden == Hidden.POET) return new PersonSnapshot.Plea("realms_civilization.lives.secret", "realms_civilization.lives.secret.poet", List.of(), "realms_civilization.lives.hint.poet", 0, List.of(choice(PRAISE, "praise", 0, true), choice(SILENT, "silent", 0, true)));
            return new PersonSnapshot.Plea("realms_civilization.lives.secret", "realms_civilization.lives.secret." + f.hidden.key(), List.of(), "realms_civilization.lives.hint." + (m.trait(person, Trait.COURAGE) >= 60 ? "bold" : "scared"), 0, List.of(
                    choice(REPORT, f.hidden == Hidden.AFFAIR ? "tell" : "report", 0, true), choice(SILENT, "silent", 0, true), choice(BLACKMAIL, "blackmail", hush(server, c), hush(server, c) > 0)));
        }
        String need = need(server, s, c, f);
        if (need == null || Minds.day(server) - f.helped < 7 || m.tie(me).trust < -25) return null;
        long small = Math.max(5, wage / 10);
        return new PersonSnapshot.Plea("realms_civilization.lives.need", "realms_civilization.lives.need." + need, List.of(), "realms_civilization.lives.hint.need", 0,
                List.of(choice(BIG, "big", wage, have >= wage), choice(SMALL, "small", small, have >= small), choice(PASS, "pass", 0, true)));
    }

    private static final int BRAVE = 65;

    private static boolean inside(ServerPlayer sp) {
        var circle = CivilizationApi.circle();
        return circle != null && circle.member(sp.level().getServer(), sp.getUUID());
    }

    private static long gift(MinecraftServer server, Settlement s, Citizen c) { return s.budget().open ? Math.min(c.purse() / 3, wage(server) * 2) : 0; }

    private static long hush(MinecraftServer server, Citizen c) { return Math.min(c.purse() / 2, wage(server) * 2); }

    /** Peniaze z vrecka človeka na účet hráča. */
    private static boolean take(ServerPlayer sp, Settlement s, Citizen c, long sum, String memo) {
        MinecraftServer server = sp.level().getServer();
        return sum <= 0 || s.budget().open && Purses.collect(MoneyService.bank(server), s, EconomyService.account(sp).id(), TxType.TRANSFER, Map.of(c, sum), memo);
    }

    private static void close(MinecraftServer server, Fate f, String step) {
        f.arc.stage = 3;
        f.garb = "";
        f.tell(Minds.day(server), step, f.arc.who);
        release(server, f.arc);
    }

    private static void choose(ServerPlayer sp, UUID person, int choice) {
        ServerLevel level = sp.level();
        MinecraftServer server = level.getServer();
        CivilizationState state = CivilizationService.state(server);
        Citizen c = state.citizen(person);
        Settlement s = c == null ? null : state.settlement(c.settlement());
        Fate f = s == null ? null : fate(server, person);
        CitizenEntity body = c == null || c.body() == null ? null : level.getEntity(c.body()) instanceof CitizenEntity e ? e : null;
        if (f == null || body == null || body.distanceToSqr(sp) > 100) return;
        Minds.Guise me = Minds.guise(sp);
        long day = Minds.day(server), wage = wage(server);
        Mind m = Minds.of(server, person);
        Random r = new Random(person.hashCode() ^ day * 31);
        String say;
        Gesture g = Gesture.TALK;
        boolean good = true;
        switch (choice) {
            case SETTLE -> {
                if (!LawService.give(sp, s, c, TxType.FINE, wage * 3, "realms_civilization.tx.amends")) return;
                Minds.happen(server, person, Happening.RECONCILED, me.id(), me.name());
                close(server, f, "settled");
                say = "settled";
                g = Gesture.DEAL;
            }
            case WORK -> {
                if (m.trait(person, Trait.STUBBORN) > 60 && m.tie(me.id()).trust < -30 || !hire(state, s, c)) {
                    f.known.add("no:" + me.id());
                    say = "stubborn";
                    good = false;
                } else {
                    Minds.happen(server, person, Happening.RECONCILED, me.id(), me.name());
                    close(server, f, "settled");
                    say = "hired";
                    g = Gesture.DEAL;
                }
            }
            case REFUSE -> {
                f.arc.next = Math.min(f.arc.next, day + 2);
                say = "refused";
                good = false;
                g = Gesture.POINT;
            }
            case MOCK -> {
                Minds.happen(server, person, Happening.HUMILIATED, me.id(), me.name());
                f.arc.cause = Happening.HUMILIATED.key();
                f.arc.next = day + 1;
                f.arc.strikes = 0;
                f.tell(day, "mocked", me.name());
                say = "mocked";
                good = false;
                g = Gesture.FIST;
            }
            case ACCEPT -> {
                if (!take(sp, s, c, gift(server, s, c), "realms_civilization.tx.gift")) return;
                close(server, f, "thanked");
                Minds.edit(server, person).bond(me.id(), me.name(), 10, 10, day);
                String foe = warning(server, me.id());
                say = foe == null ? "gift" : "warn|" + foe;
                g = Gesture.DEAL;
            }
            case DECLINE -> {
                Minds.happen(server, person, Happening.HELPED, me.id(), me.name());
                close(server, f, "thanked");
                String foe = warning(server, me.id());
                say = foe == null ? "declined" : "warn|" + foe;
            }
            case REPORT -> {
                f.exposed = true;
                Citizen partner = f.hidden == Hidden.AFFAIR && c.partner != null ? state.citizen(c.partner) : null;
                if (partner != null) {
                    Lives.Day d = batch(server, s, day);
                    Lives.part(d, c, partner);
                    for (LifeEvent e : d.events) s.record(e);
                } else if (s.budget().open) {
                    long fine = Math.min(c.purse() / 2, wage * 2);
                    if (fine > 0 && Purses.collect(MoneyService.bank(server), s, Purses.treasury(s), TxType.FINE, Map.of(c, fine), "realms_civilization.tx.fine")) s.budget().book(CivilizationService.day(server), sk.realms.civilization.core.Budget.Flow.FINES, fine);
                }
                Minds.happen(server, person, Happening.REPORTED, me.id(), me.name());
                var faith = CivilizationApi.faith();
                if (f.hidden == Hidden.CULTIST && faith != null) faith.exposed(server, person);
                spread(server, s, c, f.hidden == Hidden.AFFAIR ? Rumor.Topic.AFFAIR : Rumor.Topic.SECRET, person.toString(), c.fullName(), 0, r);
                for (Citizen o : state.citizensOf(s)) if (!o.child() && o != c && r.nextInt(4) == 0) Minds.edit(server, o.id()).learn(f.hidden == Hidden.AFFAIR ? Rumor.Topic.AFFAIR : Rumor.Topic.SECRET, person.toString(), c.fullName(), day);
                f.tell(day, "exposed", me.name());
                say = "reported";
                good = false;
                g = Gesture.FIST;
            }
            case INITIATE -> {
                if (!inside(sp) || f.hidden != Hidden.SEEKER || f.exposed) return;
                if (m.tie(me.id()).trust < -25 || m.trait(person, Trait.HONESTY) + m.trait(person, Trait.STUBBORN) > 140) {
                    f.known.add("no:" + me.id());
                    f.trail = Math.min(95, f.trail + 10);
                    say = "unwilling";
                    good = false;
                } else {
                    f.hidden = Hidden.ACOLYTE;
                    f.trail = 0;
                    Minds.happen(server, person, Happening.OFFER_TAKEN, me.id(), me.name());
                    f.tell(day, "initiated", me.name());
                    say = "initiated";
                    g = Gesture.DEAL;
                }
            }
            case SCARE -> {
                if (!inside(sp) || f.hidden != Hidden.SEEKER || f.exposed) return;
                Minds.happen(server, person, Happening.THREATENED, me.id(), me.name());
                good = false;
                if (m.trait(person, Trait.COURAGE) >= BRAVE) {
                    f.trail = Math.min(95, f.trail + 25);
                    f.known.add("ok:" + me.id());
                    say = "defiant";
                    g = Gesture.POINT;
                } else {
                    // Stopa ostáva zapísaná, aby ten istý človek nezačal zajtra odznova.
                    quit(f);
                    f.tell(day, "scared", me.name());
                    say = "scared";
                    g = Gesture.COWER;
                }
            }
            case SUPPORT -> {
                if (f.hidden != Hidden.SEEKER || f.exposed) return;
                f.known.add("ok:" + me.id());
                f.trail = Math.min(99, f.trail + 20);
                Minds.happen(server, person, Happening.HELPED, me.id(), me.name());
                say = "supported";
                g = Gesture.CHEER;
            }
            case SILENT, PRAISE -> {
                f.known.add("ok:" + me.id());
                // Pátrač nevie, že ho Elita spoznala; nemá za čo ďakovať.
                boolean unaware = f.hidden == Hidden.SEEKER && inside(sp);
                if (!unaware) Minds.happen(server, person, Happening.KEPT_SECRET, me.id(), me.name());
                say = unaware ? "unaware" : choice == PRAISE ? "praised" : "silent";
            }
            case BLACKMAIL -> {
                f.known.add("ok:" + me.id());
                if (m.trait(person, Trait.COURAGE) >= 60 && m.trait(person, Trait.TEMPER) >= 45) {
                    Minds.happen(server, person, Happening.QUARREL, me.id(), me.name());
                    say = "bold";
                    g = Gesture.FIST;
                } else {
                    if (!take(sp, s, c, hush(server, c), "realms_civilization.tx.blackmail")) return;
                    Minds.happen(server, person, Happening.BLACKMAILED, me.id(), me.name());
                    say = "blackmailed";
                    g = Gesture.COWER;
                }
                good = false;
            }
            case BIG, SMALL -> {
                long sum = choice == BIG ? wage : Math.max(5, wage / 10);
                if (!LawService.give(sp, s, c, TxType.TRANSFER, sum, "realms_civilization.tx.help")) return;
                f.helped = day;
                if (choice == BIG) {
                    Minds.happen(server, person, Happening.HELPED, me.id(), me.name());
                    f.tell(day, "helped", me.name());
                } else {
                    Minds.edit(server, person).bond(me.id(), me.name(), 10, 6, day);
                    Minds.edit(server, person).learn(Rumor.Topic.KIND, me.id(), me.name(), day);
                }
                say = choice == BIG ? "helped" : "small";
                g = Gesture.CHEER;
            }
            case PASS -> {
                f.helped = day - 5;
                say = "passed";
                g = Gesture.SAD;
            }
            default -> {
                return;
            }
        }
        leave(person);
        dirty(server);
        Reactions.act(level, body, g, good ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO);
        PersonMenu.send(sp, "realms_civilization.lives.say." + say);
    }

    /** Najlepšie voľné miesto podľa toho, čo človek vie; staviteľom sa môže stať vždy. */
    private static boolean hire(CivilizationState state, Settlement s, Citizen c) {
        List<Job> jobs = new ArrayList<>();
        for (Site x : state.sitesOf(s.id())) if (x.working() && x.kind().job() != null && x.kind().job() != Job.HOST && !jobs.contains(x.kind().job())
                && state.citizensOf(s).stream().filter(o -> x.id().equals(o.work())).count() < x.wanted()) jobs.add(x.kind().job());
        jobs.sort(Comparator.comparingInt(j -> -c.skill(j)));
        for (Job j : jobs) if (WorkService.choose(state, s, c, j)) return true;
        return WorkService.choose(state, s, c, Job.BUILDER);
    }

    /** Kto sa na hráča chystá; vďačný človek ho varuje. */
    private static @Nullable String warning(MinecraftServer server, String me) {
        for (var e : LivesData.get(server).book.fates.entrySet()) {
            Arc a = e.getValue().arc;
            if (a == null || !a.foe || !a.live() || !a.about.equals(me)) continue;
            Citizen c = CivilizationService.state(server).citizen(UUID.fromString(e.getKey()));
            if (c != null) return c.fullName();
        }
        return null;
    }

    // ------------------------------------------------------------------ príbeh do karty

    /** Čím človek žije; tajomstvo sa sem nikdy nedostane. */
    private static PersonSnapshot.@Nullable Story story(ServerPlayer p, UUID person, boolean open) {
        MinecraftServer server = p.level().getServer();
        Citizen c = CivilizationService.state(server).citizen(person);
        Fate f = c == null || c.child() ? null : fate(server, person);
        if (f == null) return null;
        long day = Minds.day(server);
        List<String> notes = new ArrayList<>();
        if (open) {
            Citizen o = f.friend.isEmpty() ? null : CivilizationService.state(server).citizen(UUID.fromString(f.friend));
            if (o != null) notes.add("realms_civilization.life.friend|" + o.fullName());
            if (f.debt != null) notes.add("realms_civilization.life.debt|" + f.debt.who + "|" + f.debt.sum);
            if (f.arc != null && f.arc.stage < 3) notes.add("realms_civilization.life.arc." + (f.arc.foe ? "foe" : "friend") + "|" + f.arc.who);
        }
        return new PersonSnapshot.Story(open ? goal(f) : "", f.goal == null ? 0 : f.progress, notes, steps(f, open, day, 7));
    }

    /** Posledné udalosti, najnovšie prvé; cudzí vie len to, čo videlo celé mesto. */
    static List<PersonSnapshot.Step> steps(Fate f, boolean open, long day, int limit) {
        List<PersonSnapshot.Step> steps = new ArrayList<>();
        for (Fate.Step x : f.steps.reversed()) if (steps.size() < limit && (open || x.key.equals("left") || x.key.equals("returned") || x.key.equals("dream.love") || x.key.equals("split") || x.key.startsWith("path."))) steps.add(new PersonSnapshot.Step("realms_civilization.life.step." + x.key + (x.who.isEmpty() ? "" : "|" + x.who), day - x.day));
        return steps;
    }

    public static String goal(Fate f) { return f.goal == null ? "realms_civilization.life.goal.none" : f.goal.key() + (f.name.isEmpty() ? "" : "|" + f.name); }

    // ------------------------------------------------------------------ skúšobné

    public static @Nullable Visit devVisit(UUID citizen) { return VISITS.get(citizen); }

    public static void devDay(ServerLevel level, Settlement s, long day) { day(level, s, day); }
}
