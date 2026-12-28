package sk.realms.civilization.dev;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Fate;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.net.FolkSnapshot;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.FolkService;
import sk.realms.civilization.world.LivesData;
import sk.realms.civilization.world.LivesService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.economy.mind.Happening;
import sk.realms.economy.mind.Mind;
import sk.realms.economy.mind.Minds;
import sk.realms.economy.mind.Rumor;

/** GameTesty vlastných životov: návrat za hráčom, tajomstvo, pomoc v núdzi, prehľad pre hráča a cena jedného dňa. */
final class LivesGameTests {
    private LivesGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_lives_return", () -> WorkGameTests.loud(LivesGameTests::comeback));
        tests.register("civ_lives_secret", () -> WorkGameTests.loud(LivesGameTests::secret));
        tests.register("civ_lives_batch", () -> WorkGameTests.loud(LivesGameTests::batch));
        tests.register("civ_lives_seeker", () -> WorkGameTests.loud(LivesGameTests::seeker));
        tests.register("civ_lives_cult", () -> WorkGameTests.loud(LivesGameTests::cult));
        tests.register("civ_lives_field", () -> WorkGameTests.loud(LivesGameTests::field));
    }

    private static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }

    private static Fate fate(GameTestHelper h, Citizen c) { return LivesData.get(server(h)).book.fates.computeIfAbsent(c.id().toString(), k -> new Fate()); }

    private static void finish(GameTestHelper h, Settlement s) {
        for (Citizen c : WorkGameTests.state(h).citizensOf(s)) LivesData.get(server(h)).book.fates.remove(c.id().toString());
        WorkGameTests.done(h, s);
    }

    /** Člen kultu nesie členstvo ako tajomstvo, svojmu bohu sa neskrýva a po prezradení oň kult príde. */
    private static void cult(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = LawGameTests.town(h, UUID.randomUUID(), 3);
        Citizen c = WorkGameTests.state(h).citizensOf(s).getFirst();
        LawGameTests.body(h, s, c, 11, 12, 12, 12, true);
        LawGameTests.at(h, p, 12, 12, 11, 12);
        LawGameTests.fund(h, p, 1_000);
        java.util.Set<UUID> members = new java.util.HashSet<>(List.of(c.id()));
        var was = sk.realms.civilization.api.CivilizationApi.faith();
        LawGameTests.seen(h, s, () -> {
            sk.realms.civilization.api.CivilizationApi.setFaith(new sk.realms.civilization.api.CivilizationApi.Faith() {
                @Override public boolean member(MinecraftServer server, UUID person) { return members.contains(person); }
                @Override public boolean serves(MinecraftServer server, UUID person, ServerPlayer god) { return false; }
                @Override public void exposed(MinecraftServer server, UUID person) { members.remove(person); }
            });
            try {
                long day = CivilizationService.day(server(h));
                fate(h, c).hidden = Fate.Hidden.NONE;
                LivesService.devDay(h.getLevel(), s, day + 1);
                h.assertTrue(fate(h, c).hidden == Fate.Hidden.CULTIST, "Členstvo v kulte nie je tajomstvom: " + fate(h, c).hidden);
                fate(h, c).known.add(p.getUUID().toString());
                h.assertTrue(PersonMenu.open(p, c.id()) && PersonMenu.plea(p, c.id()) != null, "Karta tajomstvo neponúka");
                PersonMenu.choose(p, c.id(), 20);
                h.assertTrue(members.isEmpty() && fate(h, c).exposed, "Kult o prezradeného neprišiel");
                LivesService.devDay(h.getLevel(), s, day + 2);
                h.assertTrue(fate(h, c).hidden == Fate.Hidden.NONE, "Tajomstvo ostalo aj po odchode z kultu");
            } finally {
                sk.realms.civilization.api.CivilizationApi.setFaith(was);
            }
            finish(h, s);
        });
    }

    /** Pátrač po Elite: člen ho získa na svoju stranu, cudzí o Elite nič nevie, bez zásahu to skončí v novinách. */
    private static void seeker(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = LawGameTests.town(h, UUID.randomUUID(), 3);
        Citizen c = WorkGameTests.state(h).citizensOf(s).getFirst(), o = WorkGameTests.state(h).citizensOf(s).get(1);
        LawGameTests.body(h, s, c, 11, 12, 12, 12, true);
        LawGameTests.at(h, p, 12, 12, 11, 12);
        java.util.Set<UUID> members = new java.util.HashSet<>();
        var was = sk.realms.civilization.api.CivilizationApi.circle();
        LawGameTests.seen(h, s, () -> {
            sk.realms.civilization.api.CivilizationApi.setCircle(new sk.realms.civilization.api.CivilizationApi.Circle() {
                @Override public boolean active(MinecraftServer server) { return true; }
                @Override public boolean member(MinecraftServer server, UUID player) { return members.contains(player); }
            });
            try {
                long day = CivilizationService.day(server(h));
                LivesService.devDay(h.getLevel(), s, day + 1);
                for (Citizen x : List.of(c, o)) {
                    fate(h, x).hidden = Fate.Hidden.SEEKER;
                    fate(h, x).exposed = false;
                    fate(h, x).trail = 98;
                    fate(h, x).known.clear();
                }
                var talk = sk.realms.economy.mind.Minds.edit(server(h), c.id());
                talk.traits = new java.util.EnumMap<>(java.util.Map.of(sk.realms.economy.mind.Trait.HONESTY, 40, sk.realms.economy.mind.Trait.STUBBORN, 40));
                PersonMenu.open(p, c.id());
                var plea = PersonMenu.plea(p, c.id());
                h.assertTrue(plea == null || !plea.text().contains("seeker"), "Cudzí hráč vie o pátraní bez prichytenia");
                members.add(p.getUUID());
                h.assertTrue(sk.realms.civilization.api.CivilizationApi.whispers(server(h)).stream().filter(w -> w.kind().equals("seeker") && w.person().equals(c.id())).count() == 1, "Elita o pátračovi nevie");
                PersonMenu.open(p, c.id());
                plea = PersonMenu.plea(p, c.id());
                h.assertTrue(plea != null && plea.text().endsWith("seeker.elite") && plea.choices().size() == 3, "Karta zasvätenie neponúka");
                PersonMenu.choose(p, c.id(), 24);
                h.assertTrue(fate(h, c).hidden == Fate.Hidden.ACOLYTE, "Pátrač sa nedal zasvätiť");
                LivesService.devDay(h.getLevel(), s, day + 2);
                h.assertTrue(fate(h, o).exposed, "Pátranie sa neskončilo v novinách: " + fate(h, o).trail);
                h.assertTrue(sk.realms.economy.world.PowerService.state(server(h)).press.stories.stream().anyMatch(x -> x.type.equals("life_seeker") && x.args.contains("t:" + o.fullName())), "Noviny o pátraní nepíšu");
                h.assertTrue(fate(h, c).hidden == Fate.Hidden.ACOLYTE, "Zasvätený nevydržal do druhého dňa");
            } finally {
                sk.realms.civilization.api.CivilizationApi.setCircle(was);
            }
            finish(h, s);
        });
    }

    /** Roľník sa po poli naozaj pohybuje: obíde viac políčok a v ruke má náradie alebo osivo. */
    private static void field(GameTestHelper h) {
        WorkGameTests.ground(h, 20);
        Settlement s = WorkGameTests.town(h, h.absolutePos(new net.minecraft.core.BlockPos(10, 2, 10)), 12, UUID.randomUUID(), 1, 1);
        var farm = WorkGameTests.place(h, s, sk.realms.civilization.build.Blueprint.Kind.FARM);
        var z = WorkGameTests.zone(farm, sk.realms.civilization.core.ZoneUse.WHEAT, h.absolutePos(new net.minecraft.core.BlockPos(4, 1, 4)), 8, 8);
        WorkGameTests.run(h, s, 400);
        Citizen c = farm.workplace().staff.getFirst();
        CitizenEntity e = LawGameTests.body(h, s, c, 10, 10, 6, 6, false);
        java.util.Set<net.minecraft.core.BlockPos> been = new java.util.HashSet<>();
        h.onEachTick(() -> { if (!e.getMainHandItem().isEmpty() && z.contains(e.getBlockX(), e.getBlockZ())) been.add(e.blockPosition()); });
        h.succeedWhen(() -> {
            h.assertTrue(been.size() >= 8, "Roľník obišiel len " + been.size() + " políčok, stojí " + e.position() + ", robí " + e.doing());
            finish(h, s);
        });
    }

    /** Kto sa vrátil, príde za hráčom sám, povie prečo a odškodnenie príbeh uzavrie bez straty peňazí. */
    private static void comeback(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = LawGameTests.town(h, UUID.randomUUID(), 3);
        Citizen c = WorkGameTests.state(h).citizensOf(s).getFirst();
        String me = p.getUUID().toString();
        Minds.happen(server(h), c.id(), Happening.HUMILIATED, me, "Hráč");
        Fate f = fate(h, c);
        f.arc = new Fate.Arc();
        f.arc.foe = true;
        f.arc.path = Fate.Path.FIGHTER;
        f.arc.stage = 2;
        f.arc.about = me;
        f.arc.who = "Hráč";
        f.arc.cause = Happening.HUMILIATED.key();
        f.arc.next = 1_000_000;
        f.garb = f.arc.path.garb();
        CitizenEntity e = LawGameTests.body(h, s, c, 4, 4, 12, 12, false);
        LawGameTests.at(h, p, 16, 16, 4, 4);
        LawGameTests.fund(h, p, 5_000);
        long before = LawGameTests.money(h, s, p);
        h.succeedWhen(() -> {
            h.assertTrue(f.arc.met, "Ešte neprišiel: " + e.position() + " návšteva " + (LivesService.devVisit(c.id()) != null) + " noc " + h.getLevel().isDarkOutside());
            h.assertTrue(e.distanceTo(p) < 4 && !e.said().isEmpty() && e.garb().equals("gladiator"), "Príchod: " + e.distanceTo(p) + " " + e.said() + " " + e.garb());
            h.assertTrue(PersonMenu.open(p, c.id()) && PersonMenu.plea(p, c.id()) != null, "Karta nemá čo vybaviť");
            long wage = MoneyService.cityWage(server(h)), purse = c.purse();
            PersonMenu.choose(p, c.id(), 10);
            h.assertTrue(!f.arc.live() && c.purse() == purse + wage * 3, "Odškodné nedošlo: " + (c.purse() - purse));
            LawGameTests.check(h, s, p, before);
            finish(h, s);
        });
    }

    /** Tajomstvo sa ponúkne až tomu, kto ho pozná; vydieranie berie z vrecka, udanie ide do pokladnice a mesto o tom hovorí. */
    private static void secret(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = LawGameTests.town(h, UUID.randomUUID(), 4);
        List<Citizen> all = WorkGameTests.state(h).citizensOf(s);
        Citizen a = all.get(0), b = all.get(1), poor = all.get(2);
        LawGameTests.body(h, s, a, 11, 12, 12, 12, true);
        LawGameTests.body(h, s, b, 13, 12, 12, 12, true);
        LawGameTests.body(h, s, poor, 12, 14, 12, 12, true);
        LawGameTests.at(h, p, 12, 12, 11, 12);
        LawGameTests.fund(h, p, 5_000);
        long before = LawGameTests.money(h, s, p);
        String me = p.getUUID().toString();
        LawGameTests.seen(h, s, () -> {
            for (Citizen c : List.of(a, b)) {
                fate(h, c).hidden = Fate.Hidden.THIEF;
                c.setHungry(false);
                h.assertTrue(PersonMenu.plea(p, c.id()) == null || !PersonMenu.plea(p, c.id()).title().endsWith("secret"), "Tajomstvo vidí aj ten, kto ho nepozná");
                fate(h, c).known.add(me);
                Minds.edit(server(h), c.id()).setTrait(sk.realms.economy.mind.Trait.COURAGE, 10);
            }
            long purse = a.purse();
            h.assertTrue(PersonMenu.open(p, a.id()) && PersonMenu.plea(p, a.id()).title().endsWith("secret"), "Chýba možnosť pri tajomstve");
            PersonMenu.choose(p, a.id(), 22);
            h.assertTrue(a.purse() < purse && Minds.of(server(h), a.id()).tie(me).trust < 0, "Vydieranie: " + purse + " → " + a.purse());
            PersonMenu.open(p, b.id());
            PersonMenu.choose(p, b.id(), 20);
            h.assertTrue(fate(h, b).exposed && Minds.of(server(h), b.id()).memories.stream().anyMatch(m -> m.key.equals(Happening.REPORTED.key())), "Udanie sa nezapísalo");
            // Pomoc v núdzi: pamätá si ju a dobré meno sa šíri.
            fate(h, poor);
            poor.setHome(null);
            PersonMenu.open(p, poor.id());
            h.assertTrue(PersonMenu.plea(p, poor.id()) != null, "Človek v núdzi nič nežiada");
            PersonMenu.choose(p, poor.id(), 31);
            Mind m = Minds.of(server(h), poor.id());
            h.assertTrue(m.tie(me).trust > 0 && Rumor.best(m.heard, me, "", Minds.day(server(h))) != null, "Pomoc sa nezapísala");
            h.assertTrue(PersonMenu.plea(p, poor.id()) == null, "Pomôcť sa dá raz za týždeň");
            FolkSnapshot.View v = FolkService.view(p);
            h.assertTrue(v.known >= 3 && v.people.stream().anyMatch(x -> x.id().equals(a.id().toString()) && x.why().equals(Happening.BLACKMAILED.key())), "Okno nevie, kto si hráča pamätá");
            h.assertTrue(v.talks.stream().anyMatch(FolkSnapshot.Talk::mine), "Okno nevie, čo sa o hráčovi hovorí");
            LawGameTests.check(h, s, p, before);
            finish(h, s);
        });
    }

    /** Osada s 200 ľuďmi: deň životov a otvorenie okna sa zmestia do zlomku sekundy a peniaze sedia. */
    private static void batch(GameTestHelper h) {
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        Settlement s = LawGameTests.town(h, UUID.randomUUID(), 200);
        long before = LawGameTests.money(h, s, p);
        long day = CivilizationService.day(server(h));
        long most = 0, sum = 0;
        for (int i = 0; i < 30; i++) {
            long t = System.nanoTime();
            LivesService.devDay(h.getLevel(), s, day + i);
            t = (System.nanoTime() - t) / 1000;
            sum += t;
            most = Math.max(most, t);
        }
        long t = System.nanoTime();
        FolkSnapshot.View v = FolkService.view(p);
        long view = (System.nanoTime() - t) / 1000;
        System.out.println("LIVES batch 200 ľudí: priemer " + sum / 30 + " µs, najviac " + most + " µs, okno " + view + " µs, životov " + v.lives.size());
        LawGameTests.check(h, s, p, before);
        h.assertTrue(most < 1_000_000, "Deň životov trvá " + most + " µs");
        finish(h, s);
    }
}
