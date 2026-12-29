package sk.realms.civilization.dev;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.api.CivilizationApi;
import sk.realms.civilization.content.CivContent;
import sk.realms.civilization.content.TaleBlock;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Tale;
import sk.realms.civilization.world.CitizenEntity;
import sk.realms.civilization.world.LivesService;
import sk.realms.civilization.world.TaleService;
import sk.realms.economy.menu.PersonMenu;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.RivalService;
import sk.realms.economy.world.VenueData;
import sk.realms.economy.world.VenueSite;

/** Prvé mesto (docs/civilization/39): všetko naozaj stojí, podniky majú tovar a konkurent zlacní pod hráča. */
final class TownStartGameTests {
    private TownStartGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_first_town", () -> WorkGameTests.loud(TownStartGameTests::town));
    }

    /** Príbeh Etely (docs/civilization/41): zamknutá izba, stopy, kľúč a obe rozhodnutia s trvalým následkom. */
    private static void tale(GameTestHelper h, Settlement s) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = server.overworld();
        Tale t = TaleService.of(server);
        h.assertTrue(t != null, "Etela sa nenasťahovala");
        for (String key : List.of("chair", "marks", "drawing", "horse", "bed", "grave", "mourn", "plate", "hers", "seat", "door", "landing")) h.assertTrue(t.spots.containsKey(key), "Chýba miesto " + key);
        for (String free : List.of("landing", "mourn")) {
            BlockPos at = TaleService.devSpot(server, free);
            h.assertTrue(level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty() && !level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(), "Miesto " + free + " nie je voľné: " + level.getBlockState(at) + " na " + level.getBlockState(at.below()));
        }
        Citizen c = CivilizationService.state(server).citizen(UUID.fromString(t.person));
        h.assertTrue(c != null && c.fullName().startsWith("Etela ") && c.job() == sk.realms.civilization.core.Job.BAKER && c.home() != null && s.citizens().contains(c.id()), "Etela nemá domov alebo prácu");
        h.assertTrue(c.bound, "Etela sa smie vydať alebo odísť uprostred príbehu");

        BlockPos landing = TaleService.devSpot(server, "landing");
        level.setChunkForced(landing.getX() >> 4, landing.getZ() >> 4, true);
        ServerPlayer p = h.makeMockServerPlayerInLevel();
        p.teleportTo(landing.getX() + .5, landing.getY(), landing.getZ() + .5);
        CitizenEntity[] e = {null};
        h.startSequence().thenWaitUntil(() -> h.assertTrue(level.isPositionEntityTicking(landing), "Miesto sa nenačítalo")).thenExecute(() -> {
            e[0] = CivContent.CITIZEN.get().create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            e[0].bind(c, s);
            e[0].setNoAi(true);
            e[0].snapTo(landing.getX() + .5, landing.getY(), landing.getZ() + .5);
            c.setBody(e[0].getUUID());
            level.addFreshEntity(e[0]);
        }).thenWaitUntil(() -> h.assertTrue(TaleService.devBody(level) != null, "Etela nemá telo")).thenExecute(() -> {
            c.setHome(TaleService.devSpot(server, "landing"));
            story(h, server, level, s, c, p, t);
        }).thenSucceed();
    }

    private static void story(GameTestHelper h, MinecraftServer server, ServerLevel level, Settlement s, Citizen c, ServerPlayer p, Tale t) {
        BlockPos door = TaleService.devSpot(server, "door"), plate = TaleService.devSpot(server, "plate");
        h.assertTrue(TaleService.use(p, door) && TaleService.use(p, door.above()), "Izba nie je zamknutá");
        h.assertTrue(PersonMenu.plea(p, c.id()) == null, "Príbeh sa ponúka cudziemu hráčovi");
        TaleService.devStage(server, p, Tale.Stage.INVITED);
        PersonMenu.open(p, c.id());
        h.assertTrue(PersonMenu.plea(p, c.id()) != null && PersonMenu.plea(p, c.id()).choices().size() == 2, "Pozvanie nie je na karte");
        h.assertTrue(TaleService.use(p, plate) && t.stage == Tale.Stage.FED && !level.getBlockState(plate).getValue(TaleBlock.Setting.FULL), "Večera sa nezjedla");
        PersonMenu.open(p, c.id());
        PersonMenu.choose(p, c.id(), 3);
        h.assertTrue(t.stage == Tale.Stage.FED, "Kľúč dostal bez stôp");
        TaleService.use(p, TaleService.devSpot(server, "marks"));
        TaleService.use(p, TaleService.devSpot(server, "grave"));
        PersonMenu.open(p, c.id());
        PersonMenu.choose(p, c.id(), 3);
        h.assertTrue(t.stage == Tale.Stage.KEY && !TaleService.use(p, door), "Po rozhovore nemá kľúč: " + t.stage + " " + t.clues);
        TaleService.use(p, TaleService.devSpot(server, "drawing"));
        h.assertTrue(t.stage == Tale.Stage.TRUTH, "Kresba nič neprezradila");

        // Vrátiť: smútok, čierne šaty, domov a každé ráno plný tanier.
        PersonMenu.open(p, c.id());
        PersonMenu.choose(p, c.id(), 5);
        h.assertTrue(t.stage == Tale.Stage.RETURNED && c.grief > 0 && LivesService.fate(server, c.id()).garb.equals("widow"), "Smútok sa nevrátil");
        h.assertTrue(CivilizationApi.tales(server).stream().anyMatch(x -> x.resolved() && x.end().equals("returned") && p.getUUID().equals(x.hero())), "Ostatné mody o rozhodnutí nevedia");
        h.assertTrue(TaleService.use(p, plate) && !p.hasEffect(net.minecraft.world.effect.MobEffects.HEALTH_BOOST), "Prázdny tanier nasýtil");
        TaleService.devDay(level, s);
        h.assertTrue(TaleService.use(p, plate) && p.hasEffect(net.minecraft.world.effect.MobEffects.HEALTH_BOOST), "Domov nič nedáva");
        PersonMenu.open(p, c.id());
        PersonMenu.choose(p, c.id(), 4);
        h.assertTrue(t.stage == Tale.Stage.RETURNED, "Rozhodnutie sa dalo zmeniť");

        // Vziať: po chlapcovi neostane nič, len hrob, a zárobok ide hráčovi.
        TaleService.devStage(server, p, Tale.Stage.TRUTH);
        PersonMenu.open(p, c.id());
        PersonMenu.choose(p, c.id(), 4);
        h.assertTrue(t.stage == Tale.Stage.TAKEN && level.getBlockState(plate).isAir() && level.getBlockState(TaleService.devSpot(server, "bed")).isAir() && level.getBlockState(TaleService.devSpot(server, "drawing")).isAir(), "V dome ostali jeho veci");
        h.assertTrue(level.getBlockState(TaleService.devSpot(server, "grave")).is(CivContent.HEADSTONE.get()), "Hrob zmizol");
        long purse = c.purse(), before = EconomyService.account(p).balance();
        TaleService.devDay(level, s);
        h.assertTrue(purse > 0 && c.purse() == 0 && EconomyService.account(p).balance() == before + purse, "Zárobok neodovzdala: " + purse + " " + c.purse());
        h.assertTrue(EconomyService.state(server).ledger().checksum() == 0, "Kniha nie je vyrovnaná");
        level.setChunkForced(TaleService.devSpot(server, "landing").getX() >> 4, TaleService.devSpot(server, "landing").getZ() >> 4, false);
        TaleService.devForget(server);
        CivilizationService.removeSettlement(level, s);
    }

    private static void town(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        UUID owner = UUID.randomUUID();
        TaleService.devForget(server);
        Settlement s = FirstTown.devBuild(server, owner, "Test", new BlockPos(3_000_000, 64, 3_000_000));
        h.assertTrue(s != null, "Mesto nevzniklo");
        List<Site> sites = CivilizationService.state(server).sitesOf(s.id());
        h.assertTrue(sites.size() == 29 && sites.stream().allMatch(Site::done), "Stavby: " + sites.size() + ", hotové " + sites.stream().filter(Site::done).count());
        h.assertTrue(s.citizens().size() >= 40 && s.citizens().size() <= s.beds().size(), "Obyvatelia " + s.citizens().size() + ", postele " + s.beds().size());
        h.assertTrue(!s.roads().isEmpty(), "Mesto nemá ulice");
        h.assertTrue(sk.realms.civilization.build.WallService.standing(s) && s.admin().wall.gates.size() == 4, "Hradby so štyrmi bránami nestoja");
        h.assertTrue(s.fittings().stream().filter(f -> f.kind == sk.realms.civilization.core.Fitting.Kind.BENCH && f.done).count() >= 4, "Osada nevie o lavičkách");
        h.assertTrue(EconomyService.state(server).ledger().checksum() == 0, "Kniha nie je vyrovnaná");

        List<Company> mine = EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, owner.toString());
        h.assertTrue(mine.isEmpty(), "Hráč dostal podnik, o ktorý nežiadal: " + mine.size());
        // Voľnú budovu oproti konkurentovi si hráč zoberie tým, že na jej pulte otvorí podnik.
        VenueData.Site free = VenueData.get(server).all().stream().filter(x -> x.vacant() && x.origin.closerThan(s.hall(), 200)).findFirst().orElseThrow();
        ServerLevel level = server.overworld();
        BlockPos counter = VenueSite.counter(level, free);
        h.assertTrue(counter != null && CommerceService.state(server).shops.at(CommerceService.key(level, counter)) == null, "Voľná budova nemá voľný pult");
        String account = Ledger.playerAccountId(owner);
        EconomyService.state(server).ledger().openAccount(account, AccountKind.PLAYER, owner.toString(), "Test", EconomyService.day(server));
        var opened = EconomyService.state(server).companies().open("Skúšobná pekáreň", CompanyType.BAKERY, owner.toString(), account, "city", "", EconomyService.day(server), 0);
        h.assertTrue(opened.ok() && CommerceService.attach(server, opened.company().id(), CommerceService.key(level, counter)).ok(), "Vo voľnej budove sa podnik otvoriť nedá: " + opened.refusal());
        h.assertTrue(!free.vacant() && free.company.equals(opened.company().id()) && free.owner.equals(owner.toString()), "Budova nepatrí novému podniku");
        mine = EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, owner.toString());
        String rival = RivalService.rivalOf(server, owner.toString());
        h.assertTrue(rival != null && RivalService.door(server, rival) != null, "Konkurent nemá budovu");
        BlockPos his = RivalService.door(server, rival), my = RivalService.door(server, mine.getFirst().id());
        h.assertTrue(his.getZ() == my.getZ() && Math.abs(his.getX() - my.getX()) <= 12, "Konkurent nestojí oproti: " + his + " a " + my);

        ShopBook.Shop a = CommerceService.state(server).shops.shops.get(mine.getFirst().id()), b = CommerceService.state(server).shops.shops.get(rival);
        h.assertTrue(!a.lines.isEmpty() && !b.lines.isEmpty(), "Podnik nemá tovar");
        ShopBook.Line sold = b.lines.stream().filter(l -> a.line(l.item) != null).findFirst().orElseThrow();
        ShopBook.Line line = a.line(sold.item);
        long before = sold.price;
        line.price = before;
        List<DirectorBook.Cut> cuts = RivalService.react(server);
        h.assertTrue(sold.price < before && cuts.stream().anyMatch(c -> c.item().equals(sold.item)), "Konkurent nezlacnil: " + before + " → " + sold.price);
        line.price = 1;
        RivalService.react(server);
        h.assertTrue(sold.price > 1, "Konkurent predáva pod náklad");

        RivalService.devClear(h.getLevel().getServer().overworld(), my, 200);
        FirstTown.devForget(server);
        tale(h, s);
    }
}
