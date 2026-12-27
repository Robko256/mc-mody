package sk.realms.civilization.dev;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.FirstTown;
import sk.realms.economy.commerce.DirectorBook;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.RivalService;

/** Prvé mesto (docs/civilization/39): všetko naozaj stojí, podniky majú tovar a konkurent zlacní pod hráča. */
final class TownStartGameTests {
    private TownStartGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_first_town", () -> WorkGameTests.loud(TownStartGameTests::town));
    }

    private static void town(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        UUID owner = UUID.randomUUID();
        Settlement s = FirstTown.devBuild(server, owner, "Test", new BlockPos(3_000_000, 64, 3_000_000));
        h.assertTrue(s != null, "Mesto nevzniklo");
        List<Site> sites = CivilizationService.state(server).sitesOf(s.id());
        h.assertTrue(sites.size() == 16 && sites.stream().allMatch(Site::done), "Stavby: " + sites.size() + ", hotové " + sites.stream().filter(Site::done).count());
        h.assertTrue(s.citizens().size() >= 24 && s.citizens().size() <= s.beds().size(), "Obyvatelia " + s.citizens().size() + ", postele " + s.beds().size());
        h.assertTrue(!s.roads().isEmpty(), "Mesto nemá ulice");
        h.assertTrue(EconomyService.state(server).ledger().checksum() == 0, "Kniha nie je vyrovnaná");

        List<Company> mine = EconomyService.state(server).companies().ownedBy(OwnerKind.PLAYER, owner.toString());
        h.assertTrue(mine.size() == 1, "Hráč má podnikov " + mine.size());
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
        WorkGameTests.done(h, s);
    }
}
