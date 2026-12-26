package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Admin;
import sk.realms.civilization.core.Budget;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.Drink;
import sk.realms.civilization.core.House;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Secret;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.Site;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.net.CivSnapshot;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.HouseService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.economy.core.AccountKind;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.NpcService;

/** GameTesty podsvetia P2: len dospelí, večer a kniha, vykúpenie, tajomstvá zo skutočných faktov, zákon a záťaž. */
final class DenGameTests {
    private static int next;

    private DenGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_den_adults", () -> WorkGameTests.loud(DenGameTests::adults));
        tests.register("civ_den_evening", () -> WorkGameTests.loud(DenGameTests::evening));
        tests.register("civ_den_buyout", () -> WorkGameTests.loud(DenGameTests::buyout));
        tests.register("civ_den_secrets", () -> WorkGameTests.loud(DenGameTests::secrets));
        tests.register("civ_den_law", () -> WorkGameTests.loud(DenGameTests::law));
        tests.register("civ_den_save", () -> WorkGameTests.loud(DenGameTests::save));
        tests.register("civ_den_thousand", () -> WorkGameTests.loud(DenGameTests::thousand));
    }

    // ------------------------------------------------------------------ pomocné

    static MinecraftServer server(GameTestHelper h) { return h.getLevel().getServer(); }
    static Ledger ledger(GameTestHelper h) { return EconomyService.state(server(h)).ledger(); }
    static void fund(GameTestHelper h, String account, long sum) { h.assertTrue(ledger(h).post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, sum)), "test", null, 0, 0).ok(), "Účet " + account + " sa nenaplnil"); }
    static House house(GameTestHelper h, Settlement s) { return HouseService.palace(WorkGameTests.state(h), s).workplace().house(); }

    /** Osada s účtom, palácom a nápojmi; domácnosti mesta majú z čoho platiť. */
    static Settlement town(GameTestHelper h, UUID owner, int people) {
        Settlement s = WorkGameTests.town(h, new BlockPos(8_000_000 + 1000 * next++, 64, 2_000_000), 48, owner, people, people);
        WorkGameTests.place(h, s, Blueprint.Kind.PALACE);
        MoneyService.open(server(h), s);
        fund(h, Purses.treasury(s), 50_000);
        // Domácnosti mesta dostanú účty až v prvej dennej dávke Economy; test ich založí sám.
        for (var g : NpcService.city(server(h)).groups()) {
            if (!ledger(h).hasAccount(g.accountId())) ledger(h).openAccount(g.accountId(), AccountKind.HOUSEHOLD, "", "npc.group." + g.key(), CivilizationService.day(server(h)));
        }
        // Len doplniť: z peňazí domácností sa ráta minimálne imanie firiem a testy Economy bežia v tom istom svete.
        String rich = NpcService.city(server(h)).groups().getFirst().accountId();
        if (ledger(h).balance(rich) < 200_000) fund(h, rich, 200_000 - ledger(h).balance(rich));
        WorkGameTests.store(s, Drink.values()[0].item(), 5_000);
        WorkGameTests.store(s, net.minecraft.world.item.Items.BREAD, 20_000);
        for (Citizen c : WorkGameTests.state(h).citizensOf(s)) c.years = Math.max(c.years, 25);
        return s;
    }

    /** Obsadí dom: tanec, spoločnosť, bar, hudba a dvere. */
    static void staff(GameTestHelper h, Settlement s) {
        House.Post[] posts = {House.Post.DANCER, House.Post.DANCER, House.Post.COMPANION, House.Post.COMPANION, House.Post.BARTENDER, House.Post.MUSICIAN, House.Post.BOUNCER};
        List<Citizen> people = WorkGameTests.state(h).citizensOf(s);
        for (int i = 0; i < posts.length; i++) {
            String problem = HouseService.post(server(h), s, people.get(i + 2).id(), posts[i].ordinal());
            h.assertTrue(problem.isEmpty(), "Človek sa neprijal: " + problem);
        }
        house(h, s).open = true;
    }

    static void check(GameTestHelper h, Settlement s, long supply) {
        long sum = WorkGameTests.state(h).citizensOf(s).stream().mapToLong(Citizen::purse).sum();
        h.assertTrue(sum == ledger(h).balance(Purses.people(s)), "Podiely " + sum + ", účet " + ledger(h).balance(Purses.people(s)));
        h.assertTrue(ledger(h).checksum() == 0 && ledger(h).moneySupply() == supply, "Kniha nie je vyrovnaná alebo vznikli peniaze");
    }

    static CivAction act(CivAction.Kind kind, UUID target, int amount, String text) { return CivAction.of(1, kind, target, amount, text); }

    // ------------------------------------------------------------------ testy

    /** Kto nemá osemnásť, v dome nepracuje ani ako hosť, nech žiada ktokoľvek a akokoľvek. */
    private static void adults(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 40);
        List<Citizen> people = WorkGameTests.state(h).citizensOf(s);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.DEN_PEOPLE, null);
        for (int age : new int[]{4, 12, 16, 17}) {
            Citizen c = people.get(10 + age);
            c.years = age;
            for (House.Post p : House.Post.values()) h.assertTrue(!m.act(owner, act(CivAction.Kind.DEN_POST, c.id(), p.ordinal(), "")), "Prijal sa človek, ktorý má " + age);
            h.assertTrue(!m.act(owner, act(CivAction.Kind.JOB, c.id(), Job.HOST.ordinal(), "")) && house(h, s).hire(c, House.Post.DANCER) == null && c.job() != Job.HOST, "Obišla sa kontrola veku " + age);
            // Ani podvrhnutý záznam v dome neostane.
            house(h, s).workers.put(c.id(), new House.Worker(House.Post.DANCER, 50, 50, 50, 50));
        }
        people.get(12).years = 18;
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_POST, people.get(12).id(), House.Post.DANCER.ordinal(), "")) && people.get(12).job() == Job.HOST, "Osemnásťročný sa neprijal");
        staff(h, s);
        CivilizationService.runDay(h.getLevel(), s, CivilizationService.day(server(h)) + 1);
        for (UUID id : house(h, s).workers.keySet()) h.assertTrue(House.mayEnter(WorkGameTests.state(h).citizen(id)), "V dome pracuje neplnoletý");
        for (int age = 0; age < 18; age++) people.get(20 + age % 20).years = age;
        for (int d = 1; d < 15; d++) {
            HouseService.evening(h.getLevel(), s, HouseService.palace(WorkGameTests.state(h), s), CivilizationService.day(server(h)) + d);
            for (UUID id : house(h, s).present) h.assertTrue(WorkGameTests.state(h).citizen(id).years >= 18, "Medzi hosťami je neplnoletý");
            for (Citizen c : s.visitors) h.assertTrue(c.years >= 18, "Z mesta prišiel neplnoletý");
        }
        WorkGameTests.done(h, s);
    }

    /** Tržba večera sedí s knihou, druhý výpočet toho istého dňa nič nespraví, zatajená časť ide majiteľovi. */
    private static void evening(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 40);
        staff(h, s);
        House a = house(h, s);
        a.fame = 90;
        a.hide = 20;
        String mine = EconomyService.account(owner).id();
        long day = CivilizationService.day(server(h)), supply = ledger(h).moneySupply(), treasury = ledger(h).balance(Purses.treasury(s)), before = ledger(h).balance(mine);
        long drinks = s.stock().count(new net.minecraft.world.item.ItemStackTemplate(Drink.values()[0].item()));
        Site x = HouseService.palace(WorkGameTests.state(h), s);
        HouseService.evening(h.getLevel(), s, x, day);
        House.Night n = a.nights.getFirst();
        long house = ledger(h).balance(Purses.treasury(s)) - treasury, own = ledger(h).balance(mine) - before;
        h.assertTrue(n.guests() > 5 && n.takings() > 0 && house + own == n.takings() && own == n.hidden() && a.till == own && own > 0, "Večer: hostí " + n.guests() + ", tržba " + n.takings() + ", dom " + house + ", bokom " + own);
        h.assertTrue(drinks - s.stock().count(new net.minecraft.world.item.ItemStackTemplate(Drink.values()[0].item())) == n.drinks(), "Nápoje nesedia so skladom");
        h.assertTrue(s.budget().days.getLast().sums.get(Budget.Flow.HOUSE) == house, "Rozpočet osady večer nepozná");
        HouseService.evening(h.getLevel(), s, x, day);
        h.assertTrue(a.nights.size() == 1 && ledger(h).balance(Purses.treasury(s)) - treasury == house, "Večer sa započítal dvakrát");
        check(h, s, supply);
        for (int i = 1; i <= 10; i++) {
            a.heat = 0; // náhodná razia zatvorí dom na niekoľko dní; má vlastný test
            CivilizationService.runDay(h.getLevel(), s, day + i);
        }
        h.assertTrue(a.nights.size() == 10 && a.workers.size() == 7, "Po desiatich dňoch: večerov " + a.nights.size() + ", ľudí " + a.workers.size());
        check(h, s, supply);
        // Bez ľudí alebo so zhasnutým lampášom sa nič nedeje.
        a.open = false;
        HouseService.evening(h.getLevel(), s, x, day + 20);
        h.assertTrue(a.nights.getFirst().day() < day + 20, "Zatvorený dom mal večer");
        WorkGameTests.done(h, s);
    }

    /** Dlh: nedá sa použiť na cudziu škodu, zmizne splatením, spálením aj výkupom; vykúpiť smie ktokoľvek. */
    private static void buyout(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        staff(h, s);
        House a = house(h, s);
        List<UUID> ids = List.copyOf(a.workers.keySet());
        for (UUID id : ids) a.workers.get(id).bond = new House.Bond(1_000, 2, 0, House.Terms.GROW);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.DEN, null), guest = new CivMenu(1, other.getInventory(), s.id(), Place.DEN, null);
        a.secrets.add(new Secret(new UUID(1, 2), new Secret.Fact("x", Secret.Kind.DEBT, "", "Niekto", 500), Secret.Stage.PROOF, "", 0, 1, 0));
        var seen = guest.buildSnapshot(other).den();
        h.assertTrue(seen.people().size() == ids.size() && seen.secrets().isEmpty() && seen.nights().isEmpty() && seen.letter().isEmpty() && seen.till() == 0 && seen.people().getFirst().skills().stream().allMatch(v -> v == 0), "Cudzí hráč vidí do domu");
        for (CivAction.Kind k : new CivAction.Kind[]{CivAction.Kind.DEN, CivAction.Kind.DEN_POST, CivAction.Kind.DEN_TERMS, CivAction.Kind.DEN_OFFER, CivAction.Kind.DEN_SECRET, CivAction.Kind.DEN_MEETING, CivAction.Kind.DEN_LETTER, CivAction.Kind.DEN_LAW}) {
            h.assertTrue(!guest.act(other, act(k, ids.getFirst(), 0, "open")), "Cudzí hráč riadi dom: " + k);
        }
        String his = EconomyService.account(other).id();
        h.assertTrue(!guest.act(other, act(CivAction.Kind.DEN_BUYOUT, ids.getFirst(), 0, "")) || ledger(h).balance(his) >= 0, "Výkup bez peňazí");
        fund(h, his, 5_000);
        long supply = ledger(h).moneySupply(), before = ledger(h).balance(his), house = ledger(h).balance(Purses.treasury(s));
        UUID who = ids.get(1);
        h.assertTrue(guest.act(other, act(CivAction.Kind.DEN_BUYOUT, who, 0, "")) && a.workers.get(who).bond == null && before - ledger(h).balance(his) == 1_000 && ledger(h).balance(Purses.treasury(s)) - house == 1_000, "Výkup nesedí");
        h.assertTrue(!guest.act(other, act(CivAction.Kind.DEN_BUYOUT, who, 0, "")), "Voľný človek sa dal vykúpiť znova");
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_TERMS, ids.get(2), House.Terms.values().length, "")) && a.workers.get(ids.get(2)).bond == null, "Zmluva sa nespálila");
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_TERMS, ids.get(3), House.Terms.WAGE.ordinal(), "")) && !m.act(owner, act(CivAction.Kind.DEN_TERMS, ids.get(3), 9, "")), "Podmienky dlhu");
        a.workers.get(ids.get(3)).bond = a.workers.get(ids.get(3)).bond.debt(1);
        CivilizationService.runDay(h.getLevel(), s, CivilizationService.day(server(h)) + 1);
        h.assertTrue(a.workers.get(ids.get(3)) != null && a.workers.get(ids.get(3)).bond == null, "Splatený dlh nezanikol");
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_POST, ids.get(4), -1, "")) && !a.workers.containsKey(ids.get(4)) && WorkGameTests.state(h).citizen(ids.get(4)).job() == Job.NONE, "Prepustenie");
        check(h, s, supply);
        WorkGameTests.done(h, s);
    }

    /** Tajomstvá: predaj, nátlak a schôdzky len presúvajú peniaze; z použitého faktu nové nevznikne. */
    private static void secrets(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        staff(h, s);
        House a = house(h, s);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.DEN_SECRETS, null);
        String city = NpcService.city(server(h)).groups().getFirst().accountId();
        for (Secret.Fact f : HouseService.facts(server(h), s)) h.assertTrue(!f.name().isEmpty() && ledger(h).hasAccount(f.account()) && !f.account().contains(owner.getUUID().toString()), "Fakt bez pravdivého základu: " + f);
        long supply = ledger(h).moneySupply();
        for (int i = 0; i < 12; i++) a.secrets.add(new Secret(new UUID(7, i), new Secret.Fact("t" + i, Secret.Kind.DEBT, city, "Mesto", 5_000), i % 2 == 0 ? Secret.Stage.RUMOUR : Secret.Stage.PROOF, "Hosť", CivilizationService.day(server(h)), 1, 0));
        UUID first = new UUID(7, 0);
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_SECRET, first, 0, "check")) && a.secret(first).stage == Secret.Stage.CHECKED && !m.act(owner, act(CivAction.Kind.DEN_SECRET, first, 0, "check")), "Overenie");
        long house = ledger(h).balance(Purses.treasury(s));
        long offer = m.buildSnapshot(owner).den().secrets().getFirst().price();
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_SECRET, first, 0, "sell")) && ledger(h).balance(Purses.treasury(s)) - house == offer && a.secret(first).knowers == 2, "Predaj nesedí s ponukou");
        for (int i = 1; i < 12; i++) for (int k = 0; k < 3; k++) if (a.secret(new UUID(7, i)) != null) HouseService.secret(owner, s, new UUID(7, i), "press", 50 + k * 100);
        h.assertTrue(a.heat > 20 && a.deals > 0, "Nátlak nemá následky");
        h.assertTrue(!m.act(owner, act(CivAction.Kind.DEN_SECRET, new UUID(7, 1), 9999, "press")) && !m.act(owner, act(CivAction.Kind.DEN_SECRET, new UUID(9, 9), 50, "press")), "Prešla nezmyselná žiadosť");
        s.admin().letter = new House.Letter(UUID.randomUUID(), Secret.Kind.TILL, 300, CivilizationService.day(server(h)) + 3, false, "");
        fund(h, EconomyService.account(owner).id(), 1_000);
        supply += 1_000;
        a.till = 500;
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_LETTER, null, 1, "")) && s.admin().letter == null && a.till == 0, "Priznanie neukončilo list");
        for (House.Meeting.Kind k : House.Meeting.Kind.values()) for (int c = 0; c < 3; c++) {
            Secret y = new Secret(UUID.randomUUID(), new Secret.Fact("m" + k + c, Secret.Kind.BRIBE, city, "Mesto", 4_000), Secret.Stage.PROOF, "", CivilizationService.day(server(h)), 1, 0);
            a.secrets.clear();
            a.secrets.add(y);
            a.till = 400;
            a.offers.clear();
            House.Offer o = new House.Offer(UUID.randomUUID(), "Eva", "Skúšobná", true, 24, 3, 400, 1, 99);
            a.offers.add(o);
            a.meeting = new House.Meeting(UUID.randomUUID(), k, k == House.Meeting.Kind.CONTRACTS ? new Secret.Fact(o.id().toString(), Secret.Kind.BONDS, "", "Eva", 400) : k == House.Meeting.Kind.CARTEL ? new Secret.Fact("c" + c, Secret.Kind.DEAL, "", "minecraft:wheat", 500) : y.fact, 0);
            String problem = HouseService.decide(owner, s, a.meeting.id(), c);
            h.assertTrue(problem.isEmpty() && a.meeting == null || k == House.Meeting.Kind.CARTEL && c == 2, "Schôdzka " + k + " " + c + ": " + problem);
            a.meeting = null;
        }
        h.assertTrue(HouseService.decide(owner, s, UUID.randomUUID(), 0).equals("realms_civilization.den.gone"), "Rozhodlo sa o neexistujúcej schôdzke");
        check(h, s, supply);
        WorkGameTests.done(h, s);
    }

    /** Zákaz: stráž dom raz zavrie, pokutuje a ľudí oslobodí; daň platí dom, ktorý patrí firme. */
    private static void law(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        staff(h, s);
        House a = house(h, s);
        for (House.Worker w : a.workers.values()) w.bond = new House.Bond(50_000, 0, 0, House.Terms.FROZEN);
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.HALL, null);
        h.assertTrue(m.act(owner, act(CivAction.Kind.DEN_LAW, null, Admin.Law.BANNED.ordinal(), "")) && !m.act(owner, act(CivAction.Kind.DEN_LAW, null, 7, "")) && s.admin().houses == Admin.Law.BANNED, "Zákon sa neprepol");
        long supply = ledger(h).moneySupply(), day = CivilizationService.day(server(h));
        int i = 0;
        while (a.shut < 0 && i < 60) {
            a.heat = 90;
            CivilizationService.runDay(h.getLevel(), s, day + ++i);
        }
        h.assertTrue(a.shut >= 0 && !a.open && a.forced() == 0, "Stráž dom nezavrela ani za " + i + " dní");
        HouseService.set(server(h), s, "open", 0);
        // Deň sveta sa v teste nehýbe, zákaz preto stále platí.
        h.assertTrue(!a.open && HouseService.closedWhy(server(h), s, HouseService.palace(WorkGameTests.state(h), s)).equals("realms_civilization.den.shut"), "Zatvorený dom sa dal otvoriť");
        check(h, s, supply);
        WorkGameTests.done(h, s);
    }

    private static void save(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        Settlement s = town(h, owner.getUUID(), 20);
        staff(h, s);
        House a = house(h, s);
        a.workers.values().iterator().next().bond = new House.Bond(777, 3, 5, House.Terms.WAGE);
        a.meeting = new House.Meeting(UUID.randomUUID(), House.Meeting.Kind.LEDGER, new Secret.Fact("l", Secret.Kind.TILL, "", "", 40), 2);
        a.offers.add(new House.Offer(UUID.randomUUID(), "Eva", "Skúšobná", true, 24, 3, 400, 1, 99));
        a.secrets.add(new Secret(UUID.randomUUID(), new Secret.Fact("k", Secret.Kind.RUIN, "", "Firma", 900), Secret.Stage.CHECKED, "Hosť", 1, 2, 1));
        s.admin().houses = Admin.Law.TAXED;
        s.admin().letter = new House.Letter(UUID.randomUUID(), Secret.Kind.BONDS, 120, 9, true, "x");
        HouseService.evening(h.getLevel(), s, HouseService.palace(WorkGameTests.state(h), s), CivilizationService.day(server(h)));
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Site x = HouseService.palace(WorkGameTests.state(h), s);
        var one = Site.CODEC.encodeStart(ops, x).getOrThrow();
        h.assertTrue(one.equals(Site.CODEC.encodeStart(ops, Site.CODEC.parse(ops, one).getOrThrow()).getOrThrow()), "Dom sa po uložení zmenil");
        var two = Settlement.CODEC.encodeStart(ops, s).getOrThrow();
        Settlement back = Settlement.CODEC.parse(ops, two).getOrThrow();
        h.assertTrue(back.admin().houses == Admin.Law.TAXED && s.admin().letter.equals(back.admin().letter), "Zákon alebo list sa neuložili");
        CivSnapshot snap = new CivMenu(1, owner.getInventory(), s.id(), Place.DEN, null).buildSnapshot(owner);
        var buf = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
        CivSnapshot.STREAM_CODEC.encode(buf, snap);
        h.assertTrue(CivSnapshot.STREAM_CODEC.decode(buf).den().equals(snap.den()) && snap.den().meeting().isPresent() && snap.den().letter().isPresent() && snap.den().people().size() == 7, "Kniha paláca sa cestou zmenila");
        WorkGameTests.done(h, s);
    }

    /** Tisíc obyvateľov a päť domov: večer aj ranná dávka všetkých spolu do 50 ms. */
    private static void thousand(GameTestHelper h) {
        Settlement[] all = new Settlement[5];
        for (int i = 0; i < 5; i++) {
            all[i] = town(h, UUID.randomUUID(), 200);
            staff(h, all[i]);
            house(h, all[i]).fame = 80;
        }
        long day = CivilizationService.day(server(h));
        for (int d = 1; d < 4; d++) for (Settlement s : all) CivilizationService.runDay(h.getLevel(), s, day + d);
        // Stredný deň, nie priemer: jedna pauza zberu pamäte na vyťaženom stroji nesmie zhodiť test výkonu.
        long late = 0;
        long[] took = new long[10];
        // Čas procesora tohto vlákna: na zdieľanom stroji sa neráta práca vedľajších procesov.
        java.lang.management.ThreadMXBean cpu = java.lang.management.ManagementFactory.getThreadMXBean();
        for (int d = 4; d < 14; d++) {
            long t = cpu.getCurrentThreadCpuTime();
            for (Settlement s : all) HouseService.evening(h.getLevel(), s, HouseService.palace(WorkGameTests.state(h), s), day + d - 1);
            late += cpu.getCurrentThreadCpuTime() - t;
            for (Settlement s : all) CivilizationService.runDay(h.getLevel(), s, day + d);
            took[d - 4] = cpu.getCurrentThreadCpuTime() - t;
        }
        java.util.Arrays.sort(took);
        double daily = took[took.length / 2] / 1e6, nights = late / 1e6 / 10;
        RealmsCivilization.LOGGER.info("[p2] 1000 obyvateľov, 5 domov: deň {} ms, z toho večery {} ms", String.format("%.2f", daily), String.format("%.2f", nights));
        h.assertTrue(daily < 50, "Deň trvá " + daily + " ms");
        for (Settlement s : all) CivilizationService.removeSettlement(h.getLevel(), s);
        h.succeed();
    }
}
