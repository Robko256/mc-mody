package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.api.CitizenEvent;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.api.InstitutionRules;
import sk.realms.civilization.api.SettlementEvent;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Haul;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Mood;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.InstitutionService;
import sk.realms.civilization.world.LeisureService;
import sk.realms.civilization.world.RealmService;
import sk.realms.civilization.world.WorkService;

/** GameTesty C9: inštitúcie bez ďalších modov, rozhranie pre ne a prepojenie s Governance. */
final class HookGameTests {
    private static final ItemStackTemplate BREAD = new ItemStackTemplate(Items.BREAD);

    private HookGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_hook_harbor", () -> WorkGameTests.loud(HookGameTests::harbor));
        tests.register("civ_hook_ships", () -> WorkGameTests.loud(HookGameTests::ships));
        tests.register("civ_hook_service", () -> WorkGameTests.loud(HookGameTests::service));
        tests.register("civ_leisure_baths", () -> WorkGameTests.loud(HookGameTests::baths));
        tests.register("civ_leisure_games", () -> WorkGameTests.loud(HookGameTests::games));
        tests.register("civ_hook_rules", () -> WorkGameTests.loud(HookGameTests::rules));
        tests.register("civ_hook_events", () -> WorkGameTests.loud(HookGameTests::events));
        tests.register("civ_hook_foreign", () -> WorkGameTests.loud(HookGameTests::foreign));
        tests.register("civ_hook_save", () -> WorkGameTests.loud(HookGameTests::save));
        // Governance je nepovinná: trieda s jej typmi sa načíta, len keď je v hre.
        tests.register("civ_hook_state", () -> WorkGameTests.loud(h -> {
            if (ModList.get().isLoaded("realms_governance")) StateLinkTest.run(h);
            else h.succeed();
        }));
    }

    // ------------------------------------------------------------------ pomocné

    static Settlement town(GameTestHelper h, UUID owner, int people) {
        Settlement s = WorkGameTests.farTown(h, people, people, owner);
        for (Citizen c : WorkGameTests.state(h).citizensOf(s)) {
            c.years = 30;
            c.mood = 50;
        }
        WorkGameTests.store(s, Items.BREAD, 5_000);
        return s;
    }

    /** Hotová inštitúcia so zvoleným zamestnancom {@code who}. */
    static Site staffed(GameTestHelper h, Settlement s, Blueprint.Kind kind, int who) {
        Site x = WorkGameTests.place(h, s, kind);
        if (kind == Blueprint.Kind.PORT) x.workplace().water = 100;
        h.assertTrue(WorkService.choose(WorkGameTests.state(h), s, WorkGameTests.state(h).citizensOf(s).get(who), kind.job()), "Voľba práce zlyhala: " + kind);
        return x;
    }

    private static void work(GameTestHelper h, Settlement s, int seconds) {
        for (int i = 0; i < seconds; i++) WorkService.second(h.getLevel(), s, 1_000, 10_000_005L + i * 20L);
    }

    private static void day(GameTestHelper h, Settlement s) { InstitutionService.daily(h.getLevel(), s, CivilizationService.day(DenGameTests.server(h)) + 1); }

    private static void done(GameTestHelper h, Settlement... all) {
        for (Settlement s : all) CivilizationService.removeSettlement(h.getLevel(), s);
        h.succeed();
    }

    // ------------------------------------------------------------------ základné správanie

    /** Rybár loví len pri vode, najviac po denný strop, a ryby sú v sklade. */
    private static void harbor(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 4);
        Site x = staffed(h, s, Blueprint.Kind.PORT, 2);
        Workplace w = x.workplace();
        w.water = 0;
        work(h, s, 60);
        h.assertTrue(w.status == Workplace.Status.NO_WATER && s.stock().count(new ItemStackTemplate(Items.COD)) == 0, "Na suchu sa loví: " + w.status);
        w.water = 10;
        work(h, s, 600);
        long fish = s.stock().count(new ItemStackTemplate(Items.COD)) + s.stock().count(new ItemStackTemplate(Items.SALMON));
        h.assertTrue(w.today == 12 && w.status == Workplace.Status.NO_FISH && fish > 0 && fish <= 12, "Úlovok nesedí: " + w.today + " " + w.status + " sklad " + fish);
        h.assertTrue(!w.status.trouble() && Workplace.Status.NO_WATER.trouble(), "Vylovené nie je porucha, sucho áno");
        done(h, s);
    }

    /** Dva obsadené prístavy = polovičný čas, lodenica v zdroji = dvojnásobný náklad; tovar sa nestratí. */
    private static void ships(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        MinecraftServer server = DenGameTests.server(h);
        Settlement a = town(h, owner, 4), b = town(h, owner, 4);
        long road = Haul.travel(a, b), now = h.getLevel().getGameTime();
        staffed(h, a, Blueprint.Kind.PORT, 2);
        h.assertTrue(!InstitutionService.sea(state, a, b) && InstitutionService.load(state, a, b) == Haul.MAX, "Jeden prístav stačil");
        Site far = staffed(h, b, Blueprint.Kind.PORT, 2);
        h.assertTrue(InstitutionService.sea(state, a, b) && InstitutionService.load(state, a, b) == Haul.MAX, "Prístavy nefungujú");
        staffed(h, a, Blueprint.Kind.SHIPYARD, 3);
        long all = a.stock().count(BREAD) + b.stock().count(BREAD);
        h.assertTrue(RealmService.send(server, a, b, BREAD, 9_999).isEmpty(), "Loď neodišla");
        Haul one = state.hauls().stream().filter(x -> x.from().equals(a.id())).findFirst().orElseThrow();
        h.assertTrue(one.count() == Haul.SHIP && Math.abs(one.arrive() - now - road / 2) <= 1, "Loď veze " + one.count() + ", cesta " + (one.arrive() - now) + " z " + road);
        RealmService.arrivals(server, state, one.arrive());
        h.assertTrue(a.stock().count(BREAD) + b.stock().count(BREAD) + state.hauls().stream().filter(x -> x.id().equals(one.id())).mapToInt(Haul::count).sum() == all, "Chlieb sa stratil");
        far.workplace().water = 0;
        h.assertTrue(!InstitutionService.sea(state, a, b), "Prístav bez vody pláva");
        // Lodiar stavia do cieľovej zásoby.
        WorkGameTests.store(a, Items.OAK_PLANKS, 200);
        work(h, a, 900);
        h.assertTrue(a.stock().count(new ItemStackTemplate(Items.OAK_BOAT)) > 0, "Lodenica nič nepostavila");
        done(h, a, b);
    }

    /** Kúpele kúria raz za deň, na druhý deň sú ľudia umytí a spokojnejší; bez dreva je voda studená. */
    private static void baths(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 6);
        CivilizationState state = WorkGameTests.state(h);
        Workplace w = staffed(h, s, Blueprint.Kind.BATHS, 2).workplace();
        work(h, s, 3);
        h.assertTrue(w.status == Workplace.Status.COLD && w.status.trouble(), "Bez dreva sa kúpe: " + w.status);
        day(h, s);
        h.assertTrue(state.citizensOf(s).stream().noneMatch(c -> c.bathed), "Studená voda umyla");
        WorkGameTests.store(s, Items.OAK_LOG, 100);
        work(h, s, 3);
        long left = s.stock().count(new ItemStackTemplate(Items.OAK_LOG));
        work(h, s, 60);
        h.assertTrue(w.status == Workplace.Status.BATHING && left < 100 && s.stock().count(new ItemStackTemplate(Items.OAK_LOG)) == left, "Kúrenie nesedí: " + w.status + " " + left);
        day(h, s);
        h.assertTrue(state.citizensOf(s).stream().allMatch(c -> c.bathed), "Umytí nie sú všetci");
        done(h, s);
    }

    /** Hry sú práve raz za sedem dní, len s dvojicou bojovníkov, a ľudia si ich tri dni pamätajú. */
    private static void games(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 8);
        CivilizationState state = WorkGameTests.state(h);
        long today = CivilizationService.day(DenGameTests.server(h));
        Site x = staffed(h, s, Blueprint.Kind.ARENA, 2);
        work(h, s, 2);
        long show = today + LeisureService.daysToGames(x, today);
        InstitutionService.daily(h.getLevel(), s, show);
        h.assertTrue(state.citizensOf(s).stream().noneMatch(c -> c.ticket), "Hry s jedným bojovníkom");
        h.assertTrue(WorkService.choose(state, s, state.citizensOf(s).get(3), Job.GLADIATOR), "Druhý bojovník");
        work(h, s, 2);
        int nights = 0, happy = 0;
        for (int i = 0; i < 7; i++) {
            InstitutionService.daily(h.getLevel(), s, show + i);
            if (state.citizensOf(s).stream().allMatch(c -> c.ticket)) nights++;
            if (state.citizensOf(s).stream().allMatch(c -> c.amused)) happy++;
        }
        h.assertTrue(nights == 1 && happy == LeisureService.REMEMBERED, "Hier za týždeň " + nights + ", dobrá nálada " + happy);
        h.assertTrue(LeisureService.playing(x, show, 11_000) && !LeisureService.playing(x, show, 3_000) && !LeisureService.playing(x, show + 1, 11_000), "Čas hier nesedí");
        done(h, s);
    }

    /** Kostol uteší smútiacich, fakulta zlepší najslabších a úrad vybaví ľudí; bez obsluhy nič. */
    private static void service(GameTestHelper h) {
        CivilizationState state = WorkGameTests.state(h);
        Settlement s = town(h, UUID.randomUUID(), 8);
        List<Citizen> people = state.citizensOf(s);
        Citizen sad = people.get(0), cook = people.get(5);
        sad.grief = 5;
        WorkGameTests.place(h, s, Blueprint.Kind.CHURCH);
        day(h, s);
        h.assertTrue(!sad.blessed && sad.grief == 5, "Prázdny kostol utešuje");
        staffed(h, s, Blueprint.Kind.OFFICE, 3);
        staffed(h, s, Blueprint.Kind.ACADEMY, 4);
        staffed(h, s, Blueprint.Kind.KITCHEN, 5);
        h.assertTrue(WorkService.choose(state, s, people.get(2), Job.PRIEST), "Kňaz nemá miesto");
        work(h, s, 5);
        cook.setSkill(Job.COOK, 10);
        day(h, s);
        h.assertTrue(sad.blessed && sad.attended && sad.grief == 4 && cook.skill(Job.COOK) == 12, "Služby nesedia: " + sad.blessed + sad.attended + sad.grief + " " + cook.skill(Job.COOK));
        CivilizationService.runDay(h.getLevel(), s, CivilizationService.day(DenGameTests.server(h)) + 2);
        List<Mood> why = sad.why;
        h.assertTrue(why.stream().anyMatch(m -> m.reason() == Mood.Reason.CHURCH) && why.stream().anyMatch(m -> m.reason() == Mood.Reason.OFFICE), "Spokojnosť nepozná kostol");
        cook.setSkill(Job.COOK, 80);
        day(h, s);
        h.assertTrue(cook.skill(Job.COOK) == 80, "Fakulta učí nad strop");
        done(h, s);
    }

    // ------------------------------------------------------------------ rozhranie

    /** Ďalší mod prevezme kostol a pridá náladu; jeho chyba osadu nezastaví. */
    private static void rules(GameTestHelper h) {
        Settlement s = town(h, UUID.randomUUID(), 4);
        Site x = staffed(h, s, Blueprint.Kind.CHURCH, 2);
        Citizen c = WorkGameTests.state(h).citizensOf(s).getFirst();
        int[] calls = {0};
        try {
            CivilizationApi.setRules("church", new InstitutionRules() {
                @Override
                public boolean replaces() { return true; }

                @Override
                public void day(MinecraftServer server, CivilizationApi.Building b, List<CivilizationApi.Person> staff) {
                    if (!b.settlement().equals(s.id())) return;
                    calls[0]++;
                    h.assertTrue(b.id().equals(x.id()) && b.kind().equals("church") && staff.size() == 1 && staff.getFirst().job().equals("priest"), "Pravidlá dostali zlé údaje");
                    throw new IllegalStateException("skúšobná chyba");
                }

                @Override
                public List<Component> lines(MinecraftServer server, CivilizationApi.Building b) { return List.of(Component.literal("a"), Component.literal("b"), Component.literal("c")); }
            });
            CivilizationApi.setMood(CivilizationApi.MoodFrom.WORLD, (server, p) -> p.settlement().equals(s.id()) ? 99 : 0);
            work(h, s, 5);
            day(h, s);
            h.assertTrue(calls[0] == 1 && !c.blessed, "Prevzatý kostol robí aj po starom");
            h.assertTrue(x.workplace().status == Workplace.Status.SERVICE && InstitutionService.lines(DenGameTests.server(h), WorkGameTests.state(h), x).size() == 2, "Stránka budovy nesedí");
            h.assertTrue(c.extra.size() == 1 && c.extra.getFirst().value() == CivilizationApi.MOOD_LIMIT, "Nálada z modu prešla cez strop");
        } finally {
            CivilizationApi.setRules("church", null);
            CivilizationApi.setMood(CivilizationApi.MoodFrom.WORLD, null);
        }
        day(h, s);
        h.assertTrue(c.blessed && c.extra.isEmpty(), "Po odobratí modu sa kostol nevrátil");
        try {
            CivilizationApi.setRules("house", new InstitutionRules() { });
            throw h.assertionException(Component.literal("Dom prijal pravidlá inštitúcie"));
        } catch (IllegalArgumentException expected) {
            // v poriadku
        }
        done(h, s);
    }

    /** Udalosti prídu po zápise: príchod, sťahovanie, stavba. Sklad cez rozhranie nejde do mínusu. */
    private static void events(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        MinecraftServer server = DenGameTests.server(h);
        Settlement s = town(h, owner, 3);
        for (int i = 0; i < 10; i++) s.beds().add(s.center().offset(i, 0, 5));
        List<String> seen = new ArrayList<>();
        Consumer<CitizenEvent> people = e -> { if (e.person().settlement().equals(s.id())) seen.add(e.kind() + (CivilizationApi.person(e.server(), e.person().id()).isPresent() ? "" : "?")); };
        Consumer<SettlementEvent> places = e -> { if (e.settlement().id().equals(s.id())) seen.add(e.kind().name()); };
        NeoForge.EVENT_BUS.addListener(CitizenEvent.class, people);
        NeoForge.EVENT_BUS.addListener(SettlementEvent.class, places);
        try {
            CivilizationApi.registerSpecies("test_elf", 300, Map.of("forester", 130, "miner", 60));
            List<CivilizationApi.Person> elves = CivilizationApi.settle(server, s.id(), "test_elf", 2);
            h.assertTrue(elves.size() == 2 && elves.getFirst().species().equals("test_elf") && seen.equals(List.of("ARRIVED", "ARRIVED")), "Prišli " + elves + " " + seen);
            h.assertTrue(CivilizationApi.settle(server, s.id(), "neznamy", 1).isEmpty(), "Neznámy druh prešiel");
            Citizen elf = WorkGameTests.state(h).citizen(elves.getFirst().id());
            elf.years = 90;
            h.assertTrue(!elf.elder() && elf.bodyAge() < 60, "Dlhoveký druh starne ako človek");
            Settlement b = town(h, owner, 1);
            CivilizationService.removeSettlement(h.getLevel(), b);
        } finally {
            NeoForge.EVENT_BUS.unregister(people);
            NeoForge.EVENT_BUS.unregister(places);
        }
        long bread = s.stock().count(BREAD);
        h.assertTrue(!CivilizationApi.take(server, s.id(), Items.BREAD, (int) bread + 1) && !CivilizationApi.take(server, s.id(), Items.BREAD, -5) && s.stock().count(BREAD) == bread, "Sklad išiel do mínusu");
        h.assertTrue(CivilizationApi.take(server, s.id(), Items.BREAD, 10) && CivilizationApi.give(server, s.id(), Items.BREAD, 4) == 4 && s.stock().count(BREAD) == bread - 6, "Sklad cez rozhranie nesedí");
        h.assertTrue(CivilizationApi.stock(server, s.id(), Items.BREAD) == bread - 6 && CivilizationApi.people(server, s.id()).size() == 5, "Čítanie nesedí");
        done(h, s);
    }

    /** World založí cudzie sídlo, zadá stavbu a osídli ho; hráč v ňom nemá práva a územia sa neprekryjú. */
    private static void foreign(GameTestHelper h) {
        MinecraftServer server = DenGameTests.server(h);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        BlockPos at = new BlockPos(12_000_000, 64, 12_000_000);
        UUID elves = UUID.randomUUID();
        CivilizationApi.SettlementInfo info = CivilizationApi.found(server, elves, "Elfovia", "Lipový háj", at, 48).orElseThrow();
        h.assertTrue(CivilizationApi.found(server, elves, "Elfovia", "Druhý", at.offset(60, 0, 0), 48).isEmpty(), "Územia sa prekryli");
        h.assertTrue(CivilizationApi.settlementAt(server, at.offset(20, 0, 20)).orElseThrow().equals(info) && info.owner().equals(elves), "Sídlo sa nenašlo");
        Settlement s = WorkGameTests.state(h).settlement(info.id());
        h.assertTrue(WorkGameTests.state(h).realm(player.getUUID()).isEmpty() && !s.owner().equals(player.getUUID()), "Hráč získal cudzie sídlo");
        for (int i = 0; i < 6; i++) s.beds().add(at.offset(i, 0, 5));
        h.assertTrue(CivilizationApi.settle(server, s.id(), "", 4).size() == 4 && !CivilizationApi.build(server, s.id(), "harbor", "nezmysel", at, Direction.SOUTH).isEmpty(), "Osídlenie alebo stavba nesedí");
        CivilizationService.runDay(h.getLevel(), s, CivilizationService.day(server) + 1);
        done(h, s);
    }

    /** Druh, práca inštitúcie a zmeraná voda prežijú uloženie; starý záznam bez nich sa načíta. */
    private static void save(GameTestHelper h) {
        CivilizationState state = WorkGameTests.state(h);
        Settlement s = town(h, UUID.randomUUID(), 4);
        Site port = staffed(h, s, Blueprint.Kind.PORT, 2);
        port.workplace().water = 63;
        Citizen c = state.citizensOf(s).get(1);
        c.species = "zmiznuty";
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        CivilizationState back = CivilizationState.CODEC.parse(ops, CivilizationState.CODEC.encodeStart(ops, state).getOrThrow()).getOrThrow();
        Citizen x = back.citizen(c.id());
        h.assertTrue(x.species.equals("zmiznuty") && x.bodyAge() == x.years && back.site(port.id()).workplace().water == 63 && back.citizen(state.citizensOf(s).get(2).id()).job() == Job.FISHER, "Uloženie nesedí");
        done(h, s);
    }
}
