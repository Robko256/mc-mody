package sk.realms.civilization.dev;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.Priority;
import sk.realms.civilization.core.Recipe;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Shipment;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.core.Workplace;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.SupplyService;
import sk.realms.civilization.world.WorkService;

/** GameTesty míľnika C5: dielne, baňa, kuriéri, dôležitosť. Osady sú záznamy v nenačítanom svete, sekundy volá test. */
final class CraftGameTests {
    private CraftGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_craft_chain", () -> WorkGameTests.loud(CraftGameTests::chain));
        tests.register("civ_craft_mine", () -> WorkGameTests.loud(CraftGameTests::mine));
        tests.register("civ_craft_couriers", () -> WorkGameTests.loud(CraftGameTests::couriers));
        tests.register("civ_craft_priority", () -> WorkGameTests.loud(CraftGameTests::priority));
        tests.register("civ_craft_menu", () -> WorkGameTests.loud(CraftGameTests::menu));
        tests.register("civ_craft_save", () -> WorkGameTests.loud(CraftGameTests::save));
    }

    private static long stored(Settlement s, Item item) { return s.stock().count(new ItemStackTemplate(item)); }

    private static void run(GameTestHelper h, Settlement s, int from, int seconds) { for (int i = from; i < from + seconds; i++) WorkService.second(h.getLevel(), s, 1000, i * 20L); }

    /** Strom, dosky, tyče a železo, z nich sekera; pomery surovín sedia presne a cieľ výrobu zastaví. */
    private static void chain(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 12, 12);
        Site saw = WorkGameTests.place(h, s, Blueprint.Kind.SAWMILL), smith = WorkGameTests.place(h, s, Blueprint.Kind.SMITHY), bakery = WorkGameTests.place(h, s, Blueprint.Kind.BAKERY);
        WorkGameTests.store(s, Items.OAK_LOG, 200);
        WorkGameTests.store(s, Items.RAW_IRON, 100);
        WorkGameTests.store(s, Items.COAL, 40);
        WorkGameTests.store(s, Items.WHEAT, 90);
        for (Recipe r : Recipe.of(Job.CARPENTER)) saw.workplace().goals.put(r, 0);
        saw.workplace().goals.put(Recipe.PLANKS, 100);
        run(h, s, 0, 400);
        h.assertTrue(saw.workplace().staff.size() == 3 && smith.workplace().staff.size() == 3 && bakery.workplace().staff.size() == 2, "Dielne nemajú ľudí");
        h.assertTrue(stored(s, Items.OAK_PLANKS) == 100 && stored(s, Items.OAK_LOG) == 175, "Dosky nesedia: " + stored(s, Items.OAK_PLANKS) + " z " + (200 - stored(s, Items.OAK_LOG)));
        h.assertTrue(saw.workplace().status == Workplace.Status.ENOUGH, "Píla nestojí pri splnenom cieli: " + saw.workplace().status);
        h.assertTrue(stored(s, Items.BREAD) == 30 && stored(s, Items.WHEAT) == 0 && bakery.workplace().status == Workplace.Status.NO_INPUT, "Chlieb nesedí: " + stored(s, Items.BREAD));
        saw.workplace().goals.remove(Recipe.STICKS);
        run(h, s, 400, 1200);
        long iron = stored(s, Items.IRON_INGOT) + 3 * (stored(s, Items.IRON_AXE) + stored(s, Items.IRON_PICKAXE) + stored(s, Items.BUCKET)) + 2 * stored(s, Items.IRON_HOE) + stored(s, Items.LANTERN);
        h.assertTrue(stored(s, Items.IRON_AXE) == 4 && stored(s, Items.LANTERN) == 8, "Nástroje chýbajú: " + stored(s, Items.IRON_AXE));
        h.assertTrue(iron == 100 - stored(s, Items.RAW_IRON), "Železo sa stratilo alebo pribudlo: " + iron + " z " + (100 - stored(s, Items.RAW_IRON)));
        // Tesár si po odpracovanom dni vezme sekeru a robí o pätinu viac.
        Citizen c = saw.workplace().staff.getFirst();
        int before = c.output();
        c.worked = true;
        WorkService.newDay(WorkGameTests.state(h), s, 5);
        h.assertTrue(c.tool == Citizen.TOOL_DAYS && stored(s, Items.IRON_AXE) < 4 && c.output() > before, "Tesár nemá nástroj");
        WorkGameTests.done(h, s);
    }

    /** Baňa neprekročí dennú hranicu, nedá vzácne kamene a ďalšia štôlňa hranicu zdvihne. */
    private static void mine(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 12, 12);
        Site x = WorkGameTests.place(h, s, Blueprint.Kind.MINE);
        Workplace w = x.workplace();
        long seed = x.origin().asLong();
        for (Recipe r : Recipe.of(Job.MINER)) w.goals.put(r, 5000);
        run(h, s, 0, 2500);
        for (Recipe r : Recipe.of(Job.MINER)) h.assertTrue(stored(s, r.out) == r.limit(seed, 1), r + " má " + stored(s, r.out) + ", hranica " + r.limit(seed, 1));
        h.assertTrue(w.status == Workplace.Status.NO_ORE, "Baňa nehlási hranicu: " + w.status);
        h.assertTrue(stored(s, Items.DIAMOND) == 0 && stored(s, Items.EMERALD) == 0, "Baňa vydala vzácny kameň");
        h.assertTrue(!WorkService.deepen(s, x, 1).isEmpty() && w.digging == 0, "Štôlňa sa razí bez materiálu");
        WorkGameTests.store(s, Items.OAK_LOG, 64);
        WorkGameTests.store(s, Items.IRON_INGOT, 16);
        long stone = s.stock().units(Material.STONE);
        String why = WorkService.deepen(s, x, 1);
        h.assertTrue(why.isEmpty() && s.stock().units(Material.STONE) == stone - 48L * Material.UNITS && !WorkService.deepen(s, x, 1).isEmpty(), "Štôlňa sa nezačala: " + why);
        run(h, s, 2500, 600);
        h.assertTrue(w.level == 2 && w.digging == 0, "Štôlňa nie je hotová: " + w.digging);
        h.assertTrue(w.mined.get(Recipe.COBBLESTONE) > Recipe.COBBLESTONE.limit(seed, 1) || Recipe.COBBLESTONE.limit(seed, 2) > Recipe.COBBLESTONE.limit(seed, 1), "Hranica nestúpla");
        WorkService.newDay(WorkGameTests.state(h), s, 5);
        h.assertTrue(w.mined.isEmpty(), "Nový deň nezačal od nuly");
        WorkGameTests.done(h, s);
    }

    private static int mined(Workplace w) { return w.mined.values().stream().mapToInt(Integer::intValue).sum(); }

    /** Každý kus je práve na jednom mieste: na kope, na ceste alebo v sklade. Nič sa nestratí ani po zániku kuriérov. */
    private static void couriers(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 14, 14);
        Site mine = WorkGameTests.place(h, s, Blueprint.Kind.MINE), store = WorkGameTests.place(h, s, Blueprint.Kind.WAREHOUSE);
        Workplace w = mine.workplace(), v = store.workplace();
        for (Recipe r : Recipe.of(Job.MINER)) w.goals.put(r, 5000);
        v.wanted = 2;
        int most = 0;
        for (int i = 0; i < 900; i++) {
            run(h, s, i, 1);
            long all = s.stock().lines().stream().mapToLong(l -> l.count()).sum() + w.waiting() + v.shipments.stream().mapToInt(Shipment::count).sum();
            h.assertTrue(all == mined(w), "Sekunda " + i + ": spolu " + all + ", vyťažené " + mined(w));
            h.assertTrue(v.shipments.stream().map(Shipment::courier).distinct().count() == v.shipments.size(), "Kuriér nesie dve zásielky");
            most = Math.max(most, v.shipments.size());
        }
        h.assertTrue(v.staff.size() == 2 && most == 2 && v.today > 0, "Kuriéri nechodia: " + v.staff.size() + ", " + most + ", " + v.today);
        h.assertTrue(w.waiting() <= SupplyService.PILE, "Na pracovisku je priveľa tovaru");
        v.wanted = 0;
        run(h, s, 900, 2);
        h.assertTrue(w.outbox.isEmpty() && v.shipments.isEmpty() && s.stock().lines().stream().mapToLong(l -> l.count()).sum() == mined(w), "Bez kuriérov ostal tovar mimo skladu");
        v.wanted = 2;
        run(h, s, 902, 20);
        SupplyService.release(s, mine, 1);
        SupplyService.release(s, store, 1);
        h.assertTrue(s.stock().lines().stream().mapToLong(l -> l.count()).sum() == mined(w), "Zbúraním sa tovar stratil alebo zdvojil");
        WorkGameTests.done(h, s);
    }

    /** Dôležitejšia dielňa má ľudí aj suroviny prvá; drevo pre rozostavanú stavbu si vezme len kritická. */
    private static void priority(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 3, 3);
        Site saw = WorkGameTests.place(h, s, Blueprint.Kind.SAWMILL), mason = WorkGameTests.place(h, s, Blueprint.Kind.MASONRY);
        saw.workplace().wanted = mason.workplace().wanted = 1;
        saw.workplace().priority = Priority.LOW;
        mason.workplace().priority = Priority.HIGH;
        // Dvaja zakladatelia aj osadník môžu robiť; miesto je pre všetkých okrem jedného.
        WorkGameTests.state(h).citizensOf(s).getFirst().setChosen(true);
        WorkGameTests.state(h).citizensOf(s).get(1).setChosen(true);
        run(h, s, 0, 1);
        h.assertTrue(mason.workplace().staff.size() == 1 && saw.workplace().staff.isEmpty(), "Človek nešiel na dôležitejšie miesto");
        mason.workplace().wanted = 0;
        s.setAutoJobs(false);
        run(h, s, 1, 1);
        h.assertTrue(WorkService.choose(WorkGameTests.state(h), s, WorkGameTests.state(h).citizensOf(s).getLast(), Job.CARPENTER), "Tesár nedostal miesto");
        Site house = WorkGameTests.place(h, s, Blueprint.Kind.HOUSE);
        house.setState(Site.State.BUILDING);
        house.need.put(Material.WOOD, 40 * Material.UNITS);
        WorkGameTests.store(s, Items.OAK_LOG, 50);
        run(h, s, 1, 200);
        h.assertTrue(stored(s, Items.OAK_LOG) == 40 && saw.workplace().status == Workplace.Status.NO_INPUT, "Píla zobrala drevo stavbe: " + stored(s, Items.OAK_LOG));
        saw.workplace().priority = Priority.CRITICAL;
        run(h, s, 201, 200);
        h.assertTrue(stored(s, Items.OAK_LOG) < 40, "Kritická píla nedostala drevo");
        WorkGameTests.done(h, s);
    }

    /** Ciele, dôležitosť a štôlňa z obrazovky: práva, hranice hodnôt a prehľad cez sieť. */
    private static void menu(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        Settlement s = WorkGameTests.town(h, new BlockPos(2_700_000, 64, 2_700_000), 48, player.getUUID(), 12, 12);
        Site saw = WorkGameTests.place(h, s, Blueprint.Kind.SAWMILL), mine = WorkGameTests.place(h, s, Blueprint.Kind.MINE), store = WorkGameTests.place(h, s, Blueprint.Kind.WAREHOUSE);
        CivMenu m = new CivMenu(1, player.getInventory(), s.id(), Place.CHRONICLE, null), foreign = new CivMenu(1, other.getInventory(), s.id(), Place.CHRONICLE, null);
        h.assertTrue(!foreign.act(other, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), 5, "PLANKS")) && !foreign.act(other, CivAction.of(1, CivAction.Kind.PRIORITY, saw.id(), 0, "")), "Cudzí hráč zmenil dielňu");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), 5, "PLANKS")) && saw.workplace().goals.get(Recipe.PLANKS) == 5, "Cieľ sa nezmenil");
        h.assertTrue(!m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), 5, "BREAD")) && !m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), 5, "nič"))
                && !m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), 10_000, "PLANKS")) && !m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), -2, "PLANKS")), "Prešiel zlý cieľ");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.GOAL, saw.id(), -1, "PLANKS")) && saw.workplace().goals.isEmpty(), "Predvolený cieľ sa nevrátil");
        h.assertTrue(m.act(player, CivAction.of(1, CivAction.Kind.PRIORITY, saw.id(), 1, "")) && saw.workplace().priority == Priority.HIGH && !m.act(player, CivAction.of(1, CivAction.Kind.PRIORITY, saw.id(), 9, "")), "Dôležitosť nesedí");
        h.assertTrue(!m.act(player, CivAction.of(1, CivAction.Kind.DEEPEN, saw.id(), 0, "")) && !m.act(player, CivAction.of(1, CivAction.Kind.DEEPEN, mine.id(), 0, "")), "Štôlňa bez bane alebo materiálu");
        run(h, s, 0, 60);
        CivSnapshot snap = m.buildSnapshot(player);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        CivSnapshot back = CivSnapshot.STREAM_CODEC.decode(buf);
        h.assertTrue(back.works().equals(snap.works()) && back.trips().equals(snap.trips()) && !snap.trips().isEmpty(), "Prehľad dielní neprešiel sieťou");
        h.assertTrue(snap.works().stream().filter(x -> x.id().equals(mine.id())).allMatch(x -> x.craft().goods().size() == 3 * Recipe.of(Job.MINER).size()), "Chýbajú výrobky bane");
        h.assertTrue(store.workplace().staff.size() == 1, "Kuriérov má byť 1, je " + store.workplace().staff.size());
        WorkGameTests.done(h, s);
    }

    /** Uloženie: ciele, štôlne, vyťažené kusy, tovar na odvoz aj zásielky ostanú rovnaké; staré pracovisko sa načíta. */
    private static void save(GameTestHelper h) {
        Settlement s = WorkGameTests.farTown(h, 4, 4);
        Site x = WorkGameTests.place(h, s, Blueprint.Kind.MINE);
        Workplace w = x.workplace();
        w.priority = Priority.LOW;
        w.goals.put(Recipe.COAL, 77);
        w.level = 3;
        w.digging = 40;
        w.mined.putAll(Map.of(Recipe.COAL, 5, Recipe.SAND, 2));
        w.outbox.add(new Workplace.Parcel(new ItemStackTemplate(Items.COAL), 9, sk.realms.civilization.core.Stock.Reason.MINED));
        w.shipments.add(new Shipment(UUID.randomUUID(), x.id(), new ItemStackTemplate(Items.SAND), 32, sk.realms.civilization.core.Stock.Reason.MINED, 100, 500));
        RegistryOps<net.minecraft.nbt.Tag> ops = h.getLevel().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
        var tag = Site.CODEC.encodeStart(ops, x).getOrThrow();
        Workplace b = Site.CODEC.parse(ops, tag).getOrThrow().workplace();
        h.assertTrue(b.priority == Priority.LOW && b.goals.equals(w.goals) && b.level == 3 && b.digging == 40 && b.mined.equals(w.mined) && b.outbox.equals(w.outbox) && b.shipments.equals(w.shipments), "Baňa sa po uložení zmenila");
        Citizen c = WorkGameTests.state(h).citizensOf(s).getLast();
        c.setJob(Job.MINER);
        c.tool = 7;
        h.assertTrue(Citizen.CODEC.parse(ops, Citizen.CODEC.encodeStart(ops, c).getOrThrow()).getOrThrow().tool == 7, "Nástroj sa neuložil");
        WorkGameTests.done(h, s);
    }
}
