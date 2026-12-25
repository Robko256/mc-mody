package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Parcel;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.WorkService;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;

/** GameTesty míľnika C6: účet osady, tržnica nad skutočným trhom mesta, parcely, firma, uloženie a veľká osada. */
final class MoneyGameTests {
    private static int next;

    private MoneyGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_money_days", () -> WorkGameTests.loud(MoneyGameTests::days));
        tests.register("civ_money_market", () -> WorkGameTests.loud(MoneyGameTests::market));
        tests.register("civ_money_parcels", () -> WorkGameTests.loud(MoneyGameTests::parcels));
        tests.register("civ_money_menu", () -> WorkGameTests.loud(MoneyGameTests::menu));
        tests.register("civ_money_robbed", () -> WorkGameTests.loud(MoneyGameTests::robbed));
        tests.register("civ_money_thousand", () -> WorkGameTests.loud(MoneyGameTests::thousand));
    }

    private static Ledger ledger(GameTestHelper h) { return EconomyService.state(h.getLevel().getServer()).ledger(); }

    private static void fund(GameTestHelper h, String account, long amount) {
        ledger(h).post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, amount)), "test", null, 0, 0);
    }

    private static Settlement town(GameTestHelper h, UUID owner, int people) {
        return WorkGameTests.town(h, new BlockPos(4_000_000 + 1000 * next++, 64, 2_000_000), 48, owner, people, people);
    }

    private static void check(GameTestHelper h, Settlement s) {
        long sum = WorkGameTests.state(h).citizensOf(s).stream().mapToLong(Citizen::purse).sum();
        h.assertTrue(sum == ledger(h).balance(Purses.people(s)), "Podiely " + sum + ", účet " + ledger(h).balance(Purses.people(s)));
        h.assertTrue(ledger(h).checksum() == 0, "Kniha nie je vyrovnaná");
    }

    /** Desať dní so skutočným trhom: mzdy sa platia, ľudia míňajú, peňazí je stále rovnako. */
    private static void days(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Settlement s = town(h, UUID.randomUUID(), 16);
        WorkGameTests.place(h, s, Blueprint.Kind.FARM);
        WorkGameTests.place(h, s, Blueprint.Kind.MARKET);
        WorkGameTests.store(s, Items.BREAD, 4000);
        for (int i = 0; i < 3; i++) WorkService.second(h.getLevel(), s, 1000, i * 20L);
        h.assertTrue(MoneyService.hands(WorkGameTests.state(h).sitesOf(s.id()), WorkGameTests.state(h).citizensOf(s)) > 0, "V tržnici nikto nie je");
        MoneyService.open(server, s);
        fund(h, Purses.treasury(s), 50_000);
        long supply = ledger(h).moneySupply();
        long first = CivilizationService.day(server) + 1;
        for (int i = 0; i < 10; i++) {
            CivilizationService.runDay(h.getLevel(), s, first + i);
            check(h, s);
        }
        Budget.Day d = s.budget().days.getLast();
        h.assertTrue(s.budget().days.size() == 10 && d.of(Budget.Flow.WAGES) > 0 && d.of(Budget.Flow.RENT) > 0 && d.of(Budget.Flow.FOOD) > 0, "Rozpočet je prázdny: " + d.sums);
        h.assertTrue(ledger(h).moneySupply() == supply, "Peniaze vznikli alebo zmizli: " + supply + " → " + ledger(h).moneySupply());
        h.assertTrue(WorkGameTests.state(h).citizensOf(s).stream().anyMatch(c -> c.paid == 100), "Nikto nedostal mzdu");
        WorkGameTests.done(h, s);
    }

    /** Predaj a nákup: kusy zo skladu a peniaze sedia, pod cieľ sa nepredáva a nad cieľ nekupuje. */
    private static void market(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Settlement s = town(h, UUID.randomUUID(), 8);
        WorkGameTests.place(h, s, Blueprint.Kind.MARKET);
        WorkGameTests.store(s, Items.BREAD, 500);
        WorkGameTests.store(s, Items.WHEAT, 90);
        MoneyService.open(server, s);
        fund(h, Purses.treasury(s), 20_000);
        s.budget().deals.put("minecraft:wheat", new Budget.Deal(Budget.Trade.SELL, 60, 0, 0));
        for (int i = 0; i < 3; i++) WorkService.second(h.getLevel(), s, 1000, i * 20L);
        long day = CivilizationService.day(server) + 1;
        ItemStackTemplate wheat = new ItemStackTemplate(Items.WHEAT);
        CivilizationService.runDay(h.getLevel(), s, day);
        Budget.Deal d = s.budget().deal("minecraft:wheat");
        h.assertTrue(d.units() > 0 && d.money() > 0 && s.stock().count(wheat) == 90 - d.units() && s.stock().count(wheat) >= 60, "Predaj nesedí: " + d + ", v sklade " + s.stock().count(wheat));
        h.assertTrue(s.budget().day(day).of(Budget.Flow.SALES) == d.money(), "Tržba nie je v rozpočte");
        String warehouse = Purses.treasury(s);
        h.assertTrue(EconomyService.state(server).market().takeFromWarehouse(warehouse, "minecraft:wheat", 1000) == 0, "Nepredaný tovar ostal v sklade trhu");
        // Ten istý deň druhýkrát nič neurobí.
        long wheatNow = s.stock().count(wheat), money = MoneyService.balance(server, s);
        CivilizationService.runDay(h.getLevel(), s, day);
        h.assertTrue(s.stock().count(wheat) == wheatNow && MoneyService.balance(server, s) == money, "Dávka prebehla dvakrát");
        s.budget().deals.put("minecraft:wheat", new Budget.Deal(Budget.Trade.BUY, wheatNow > 0 ? (int) wheatNow + 20 : 20, 0, 0));
        CivilizationService.runDay(h.getLevel(), s, day + 1);
        d = s.budget().deal("minecraft:wheat");
        h.assertTrue(d.units() > 0 && d.units() <= 20 && d.money() < 0 && s.stock().count(wheat) == wheatNow + d.units(), "Nákup nesedí: " + d);
        check(h, s);
        WorkGameTests.done(h, s);
    }

    /** Kataster: zlé parcely neprejdú, cudzí hráč si parcelu prenajme, stavia len on a po neplatení o ňu príde. */
    private static void parcels(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), guest = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 4);
        WorkGameTests.store(s, Items.BREAD, 500);
        MoneyService.open(server, s);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.CADASTRE, null), g = new CivMenu(1, guest.getInventory(), s.id(), Place.CADASTRE, null);
        int x = s.center().getX(), z = s.center().getZ();
        String good = "1 " + x + " " + z + " " + (x + 9) + " " + (z + 9);
        h.assertTrue(!g.act(guest, CivAction.of(1, CivAction.Kind.PARCEL_ADD, null, 50, good)), "Cudzí hráč vytýčil parcelu");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_ADD, null, 50, good)), "Parcela sa nevytýčila");
        for (String bad : new String[]{good, "0 " + (x + 20) + " " + z + " " + (x + 21) + " " + z, "0 " + (x + 40) + " " + z + " " + (x + 60) + " " + (z + 9), "0 a b c d", ""})
            h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_ADD, null, 50, bad)), "Prešla zlá parcela „" + bad + "“");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_ADD, null, 0, "0 " + (x - 20) + " " + z + " " + (x - 11) + " " + (z + 9))), "Parcela zadarmo");
        Parcel p = s.budget().parcels.getFirst();
        BlockPos inside = new BlockPos(x + 3, 64, z + 3);
        h.assertTrue(MoneyService.mayBuild(owner, inside), "Voľná parcela bráni vlastníkovi stavať");
        long had = ledger(h).balance(EconomyService.account(guest).id());
        if (had > 0) ledger(h).transfer(TxType.TRANSFER, EconomyService.account(guest).id(), Purses.treasury(s), had, "test", null, 0, 0);
        h.assertTrue(!g.act(guest, CivAction.of(1, CivAction.Kind.PARCEL_TAKE, p.id, 0, "")) && g.buildSnapshot(guest).notice().equals("realms_civilization.money.player_short"), "Parcela bez peňazí");
        fund(h, EconomyService.account(guest).id(), 120);
        h.assertTrue(g.act(guest, CivAction.of(1, CivAction.Kind.PARCEL_TAKE, p.id, 0, "")) && guest.getUUID().equals(p.holder), "Prenájom neprešiel");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_TAKE, p.id, 0, "")) && !m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_DEL, p.id, 0, "")), "Obsadená parcela sa dala vziať alebo zrušiť");
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(MoneyService.mayBuild(guest, inside) && !MoneyService.mayBuild(owner, inside) && MoneyService.mayBuild(owner, inside.offset(20, 0, 0)), "Ochrana parcely nesedí");
        long day = CivilizationService.day(server) + 1;
        CivilizationService.runDay(h.getLevel(), s, day);
        h.assertTrue(p.owes == 0 && ledger(h).balance(EconomyService.account(guest).id()) == 20, "Nájom sa nezaplatil");
        CivilizationService.runDay(h.getLevel(), s, day + 1);
        CivilizationService.runDay(h.getLevel(), s, day + 2);
        h.assertTrue(p.owes == 2 && p.holder != null, "Nájom zanikol priskoro");
        CivilizationService.runDay(h.getLevel(), s, day + 3);
        h.assertTrue(p.holder == null, "Neplatič parcelu nestratil");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.PARCEL_DEL, p.id, 0, "")) && s.budget().parcels.isEmpty(), "Voľná parcela sa nezrušila");
        WorkGameTests.done(h, s);
    }

    /** Akcie obrazovky, práva a prehľad cez sieť; rozpočet osady sa uloží a načíta rovnaký. */
    private static void menu(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 6);
        Site farm = WorkGameTests.place(h, s, Blueprint.Kind.FARM);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.TREASURY, null), foreign = new CivMenu(1, other.getInventory(), s.id(), Place.TREASURY, null);
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.DEPOSIT, null, 10, "")), "Vklad bez účtu");
        h.assertTrue(!foreign.act(other, CivAction.of(1, CivAction.Kind.OPEN_MONEY, null, 0, "")) && m.act(owner, CivAction.of(1, CivAction.Kind.OPEN_MONEY, null, 0, "")) && s.budget().open, "Účet sa neotvoril");
        String mine = EconomyService.account(owner).id();
        fund(h, mine, 1000);
        long had = ledger(h).balance(mine);
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.DEPOSIT, null, 700, "")) && MoneyService.balance(server, s) == 700 && ledger(h).balance(mine) == had - 700, "Vklad nesedí");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.WITHDRAW, null, 701, "")) && !m.act(owner, CivAction.of(1, CivAction.Kind.WITHDRAW, null, -5, "")) && !foreign.act(other, CivAction.of(1, CivAction.Kind.WITHDRAW, null, 5, "")), "Prešiel zlý výber");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.WITHDRAW, null, 200, "")) && MoneyService.balance(server, s) == 500, "Výber nesedí");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.RATE, null, 9999, "WAGE")) && s.budget().rate(Budget.Rate.WAGE) == Budget.Rate.WAGE.max && !m.act(owner, CivAction.of(1, CivAction.Kind.RATE, null, 5, "NIC")), "Sadzba nesedí");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.JOB_PAY, null, 2, "150")) && !m.act(owner, CivAction.of(1, CivAction.Kind.JOB_PAY, null, 2, "-5")) && !m.act(owner, CivAction.of(1, CivAction.Kind.JOB_PAY, null, 99, "50")), "Mzda práce nesedí");
        h.assertTrue(m.act(owner, CivAction.of(1, CivAction.Kind.DEAL, null, 32, "minecraft:wheat SELL")) && !m.act(owner, CivAction.of(1, CivAction.Kind.DEAL, null, 32, "minecraft:bedrock SELL")) && !m.act(owner, CivAction.of(1, CivAction.Kind.DEAL, null, 32, "minecraft:wheat DAR")), "Obchod nesedí");
        h.assertTrue(!m.act(owner, CivAction.of(1, CivAction.Kind.COMPANY, farm.id(), 0, "cudzia")) && farm.workplace().company.isEmpty(), "Pracovisko dostala neznáma firma");
        CivSnapshot snap = m.buildSnapshot(owner);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        CivSnapshot back = CivSnapshot.STREAM_CODEC.decode(buf);
        h.assertTrue(back.money().equals(snap.money()) && back.money().balance() == 500 && back.citizens().equals(snap.citizens()) && buf.readableBytes() == 0, "Prehľad peňazí neprešiel sieťou");
        var json = Settlement.CODEC.encodeStart(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), s).getOrThrow();
        Settlement copy = Settlement.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE), json).getOrThrow();
        h.assertTrue(copy.budget().open && copy.budget().pay(sk.realms.civilization.core.Job.values()[2]) == 150 && copy.budget().deal("minecraft:wheat").keep() == 32, "Rozpočet sa neuložil");
        // Stavba na parcele neprejde.
        s.budget().parcels.add(new Parcel(UUID.randomUUID(), s.center().getX() - 30, s.center().getZ() - 30, s.center().getX() + 17, s.center().getZ() + 17, false, 10));
        h.assertTrue(s.budget().parcelAt(s.center().getX(), s.center().getZ()) != null, "Parcela nie je v katastri");
        WorkGameTests.done(h, s);
    }

    /** Okradnutie opitého: bankovky zmiznú z batoha a rovnaká suma pribudne na účte ľudí, najviac pätina. */
    private static void robbed(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, UUID.randomUUID(), 4);
        MoneyService.open(server, s);
        player.getInventory().clearContent();
        fund(h, Ledger.CASH, 100);
        ItemStack notes = new ItemStack(sk.realms.economy.content.EconomyContent.BANKNOTE_10.get(), 10);
        h.assertTrue(EconomyService.cashValue(notes) == 100, "Bankovky nemajú hodnotu 100 €");
        player.getInventory().add(notes);
        long supply = ledger(h).moneySupply(), taken = MoneyService.rob(player, s);
        long left = player.getInventory().getNonEquipmentItems().stream().mapToLong(EconomyService::cashValue).sum();
        h.assertTrue(taken > 0 && taken <= 20 && left == 100 - taken && ledger(h).balance(Purses.people(s)) == taken, "Zmizlo " + taken + ", ostalo " + left);
        h.assertTrue(ledger(h).moneySupply() == supply, "Okradnutie zmenilo množstvo peňazí");
        check(h, s);
        WorkGameTests.done(h, s);
    }

    /** Tisíc obyvateľov s účtom: denná dávka sa zmestí do 50 ms a každé euro sedí. */
    private static void thousand(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        Settlement s = town(h, UUID.randomUUID(), 1000);
        for (Blueprint.Kind k : Blueprint.Kind.values()) if (k.workplace() || k == Blueprint.Kind.LARGE_HOUSE) for (int i = 0; i < 6; i++) WorkGameTests.place(h, s, k);
        WorkGameTests.store(s, Items.BREAD, 60_000);
        // Iný tovar než v civ_money_market: tisícka by zaplavila spoločný trh pšenicou.
        WorkGameTests.store(s, Items.CARROT, 5_000);
        s.budget().deals.put("minecraft:carrot", new Budget.Deal(Budget.Trade.BOTH, 200, 0, 0));
        s.budget().sellHomes = true;
        for (int i = 0; i < 3; i++) WorkService.second(h.getLevel(), s, 1000, i * 20L);
        MoneyService.open(server, s);
        fund(h, Purses.treasury(s), 2_000_000);
        long day = CivilizationService.day(server) + 1;
        for (int i = 0; i < 5; i++) CivilizationService.runDay(h.getLevel(), s, day + i);
        // Stredný deň, nie priemer: jedna pauza zberu pamäte na vyťaženom stroji nesmie zhodiť test výkonu.
        // Čas procesora tohto vlákna, nie hodiny na stene: do merania nepatrí to, čo na zdieľanom stroji beží vedľa.
        java.lang.management.ThreadMXBean cpu = java.lang.management.ManagementFactory.getThreadMXBean();
        long[] took = new long[20];
        for (int i = 5; i < 25; i++) {
            long t = cpu.getCurrentThreadCpuTime();
            CivilizationService.runDay(h.getLevel(), s, day + i);
            took[i - 5] = cpu.getCurrentThreadCpuTime() - t;
        }
        java.util.Arrays.sort(took);
        double daily = took[took.length / 2] / 1e6;
        RealmsCivilization.LOGGER.info("[c6] 1000 obyvateľov s účtom: denná dávka {} ms, rozpočet {}", String.format("%.2f", daily), s.budget().days.getLast().sums);
        check(h, s);
        h.assertTrue(daily < 50, "Denná dávka trvá " + daily + " ms");
        WorkGameTests.done(h, s);
    }
}
