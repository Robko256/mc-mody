package sk.realms.civilization.dev;

import com.mojang.serialization.JsonOps;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.civilization.RealmsCivilization;
import sk.realms.civilization.build.Blueprint;
import sk.realms.civilization.core.Citizen;
import sk.realms.civilization.core.CivilizationState;
import sk.realms.civilization.core.Haul;
import sk.realms.civilization.core.Job;
import sk.realms.civilization.core.Material;
import sk.realms.civilization.core.MigrationMode;
import sk.realms.civilization.core.People;
import sk.realms.civilization.core.Purses;
import sk.realms.civilization.core.Role;
import sk.realms.civilization.core.Settlement;
import sk.realms.civilization.core.SettlementKind;
import sk.realms.civilization.menu.CivMenu;
import sk.realms.civilization.menu.Place;
import sk.realms.civilization.net.CivAction;
import sk.realms.civilization.world.CivilizationService;
import sk.realms.civilization.world.MoneyService;
import sk.realms.civilization.world.RealmService;
import sk.realms.civilization.world.WorkService;

/** GameTesty míľnika C8: ďalšie sídla, sťahovanie bez duplikátu, vozy, dotácie, Nether a 500 ľudí v troch sídlach. */
final class RealmGameTests {
    private static final ItemStackTemplate BREAD = new ItemStackTemplate(Items.BREAD);

    private RealmGameTests() {
    }

    static void add(DeferredRegister<Consumer<GameTestHelper>> tests) {
        tests.register("civ_realm_found", () -> WorkGameTests.loud(RealmGameTests::found));
        tests.register("civ_realm_move", () -> WorkGameTests.loud(RealmGameTests::move));
        tests.register("civ_realm_labor", () -> WorkGameTests.loud(RealmGameTests::labor));
        tests.register("civ_realm_hauls", () -> WorkGameTests.loud(RealmGameTests::hauls));
        tests.register("civ_realm_nether", () -> WorkGameTests.loud(RealmGameTests::nether));
        tests.register("civ_realm_three", () -> WorkGameTests.loud(RealmGameTests::three));
        tests.register("civ_realm_save", () -> WorkGameTests.loud(RealmGameTests::save));
        tests.register("civ_realm_rights", () -> WorkGameTests.loud(RealmGameTests::rights));
    }

    // ------------------------------------------------------------------ pomocné

    private static Settlement town(GameTestHelper h, UUID owner, int people, int beds) {
        Settlement s = WorkGameTests.farTown(h, 0, 0, owner);
        for (int i = 0; i < beds; i++) s.beds().add(s.center().offset(i % 60 - 30, 0, -40 + i / 60));
        for (int i = 0; i < people; i++) {
            Citizen c = CivilizationService.devAddCitizen(DenGameTests.server(h), s, i, i < 2 ? Role.FOUNDER : Role.SETTLER);
            c.years = 30;
            c.mood = 50;
        }
        WorkGameTests.store(s, Items.BREAD, 5_000);
        return s;
    }

    /** Každý človek je práve v jednom zozname a zoznam sedí s jeho sídlom. */
    private static void once(GameTestHelper h, List<Settlement> realm, int expected) {
        Set<UUID> seen = new HashSet<>();
        for (Settlement s : realm) for (UUID id : s.citizens()) {
            Citizen c = WorkGameTests.state(h).citizen(id);
            h.assertTrue(seen.add(id) && c != null && c.settlement().equals(s.id()), "Človek je v dvoch sídlach alebo v zlom zozname");
        }
        h.assertTrue(seen.size() == expected, "Ľudí je " + seen.size() + " namiesto " + expected);
    }

    private static void done(GameTestHelper h, Settlement... all) {
        for (Settlement s : all) CivilizationService.removeSettlement(h.getLevel(), s);
        h.succeed();
    }

    private static long day(GameTestHelper h) { return CivilizationService.day(DenGameTests.server(h)); }

    // ------------------------------------------------------------------ testy

    /** Druhé sídlo vznikne len s vystrojenými osadníkmi; náklad sa presunie celý a jediný raz, ľudí je rovnako. */
    private static void found(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel();
        CivilizationState state = WorkGameTests.state(h);
        Settlement s = town(h, owner.getUUID(), 14, 14);
        BlockPos far = s.center().offset(400, 0, 0);
        h.assertTrue("realms_civilization.found.need_charter".equals(CivilizationService.placementProblem(owner, far, 48)), "Sídlo bez výpravy prešlo");
        CivilizationService.townHallPlaced(owner, far);
        h.assertTrue(state.realm(owner.getUUID()).size() == 1, "Vzniklo sídlo bez výpravy");
        CivMenu m = new CivMenu(1, owner.getInventory(), s.id(), Place.HALL, null);
        h.assertTrue(!m.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, SettlementKind.VILLAGE.ordinal(), "")), "Výprava bez dreva prešla");
        WorkGameTests.store(s, Material.WOOD.item(), 200);
        WorkGameTests.store(s, Material.STONE.item(), 200);
        long bread = s.stock().count(BREAD);
        h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, SettlementKind.VILLAGE.ordinal(), "")) && s.stock().count(BREAD) < bread, "Osadníci sa nevystrojili");
        h.assertTrue(!m.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, SettlementKind.MINE.ordinal(), "")), "Dve výpravy naraz");
        h.assertTrue(m.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, -1, "")) && s.stock().count(BREAD) == bread, "Zrušená výprava nevrátila jedlo");
        m.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, SettlementKind.VILLAGE.ordinal(), ""));
        h.assertTrue("realms_civilization.found.too_close".equals(CivilizationService.placementProblem(owner, s.center().offset(60, 0, 0), 48)), "Územia sa prekryli");
        h.assertTrue(CivilizationService.placementProblem(owner, far, 48) == null, "Vystrojená výprava sa neusadila");
        CivilizationService.townHallPlaced(owner, far);
        List<Settlement> realm = state.realm(owner.getUUID());
        h.assertTrue(realm.size() == 2 && s.outlook().charter == null, "Sídlo nevzniklo");
        Settlement v = realm.get(1);
        h.assertTrue(v.outlook().kind == SettlementKind.VILLAGE && v.radius() < s.radius() && !v.name().isEmpty() && !v.citizens().isEmpty(), "Dedina nesedí");
        h.assertTrue(v.stock().count(BREAD) + s.stock().count(BREAD) == bread, "Chlieb sa stratil alebo pribudol");
        once(h, realm, 14);
        h.assertTrue(state.ownedBy(owner.getUUID()).orElseThrow() == s && state.at(far).orElseThrow() == v, "Hlavné sídlo sa zmenilo");
        CivilizationService.townHallPlaced(owner, far.offset(400, 0, 0));
        h.assertTrue(state.realm(owner.getUUID()).size() == 2, "Druhá radnica bez výpravy založila sídlo");
        done(h, s, v);
    }

    /** Rodina prejde celá aj s úsporami; druhý raz už nemá kto ísť a peňazí je rovnako. */
    private static void move(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        Settlement a = town(h, owner, 5, 5), b = town(h, owner, 2, 10);
        MoneyService.open(DenGameTests.server(h), a);
        DenGameTests.fund(h, Purses.treasury(a), 9_000);
        List<Citizen> people = state.citizensOf(a);
        Citizen one = people.get(2), two = people.get(3), kid = people.get(4);
        People.marry(one, two);
        kid.years = 7;
        kid.parents.add(one.id());
        kid.parents.add(two.id());
        one.setJob(Job.BUILDER);
        one.setSkill(Job.BUILDER, 60);
        h.assertTrue(Purses.pay(MoneyService.bank(DenGameTests.server(h)), a, Purses.treasury(a), sk.realms.economy.core.TxType.WAGE, java.util.Map.of(one, 500L, two, 77L), "test", null) == 577, "Výplata zlyhala");
        long supply = DenGameTests.ledger(h).moneySupply();
        h.assertTrue(RealmService.sendFamily(h.getLevel(), a, b.id()).isEmpty(), "Rodina neodišla");
        h.assertTrue(b.citizens().containsAll(List.of(one.id(), two.id(), kid.id())) && a.citizens().size() == 2, "Rodina sa rozdelila");
        h.assertTrue(state.citizen(one.id()) == one && one.purse() == 500 && two.purse() == 77 && one.skill(Job.BUILDER) == 60 && one.job() == Job.NONE && one.home() != null, "Človek prišiel o svoje veci");
        once(h, List.of(a, b), 7);
        DenGameTests.check(h, a, supply);
        DenGameTests.check(h, b, supply);
        h.assertTrue("realms_civilization.move.nobody".equals(RealmService.sendFamily(h.getLevel(), a, b.id())), "Zakladatelia odišli");
        h.assertTrue(!RealmService.sendFamily(h.getLevel(), a, UUID.randomUUID()).isEmpty(), "Presun do neznáma prešiel");
        done(h, a, b);
    }

    /** Ľudia bez práce prejdú tam, kde práca je; do zatvoreného sídla nikto nepríde. */
    private static void labor(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        Settlement a = town(h, owner, 12, 12), b = town(h, owner, 2, 12), c = town(h, owner, 2, 12);
        for (int i = 0; i < 2; i++) {
            WorkGameTests.place(h, b, Blueprint.Kind.SAWMILL);
            WorkGameTests.place(h, c, Blueprint.Kind.SAWMILL);
        }
        b.setMigration(MigrationMode.OPEN);
        long day = day(h);
        for (Settlement s : List.of(a, b, c)) CivilizationService.rescan(h.getLevel(), s);
        for (int d = 1; d <= 6; d++) {
            for (Settlement s : List.of(a, b, c)) WorkService.second(h.getLevel(), s);
            RealmService.day(h.getLevel(), state, List.of(a, b, c), day + d);
        }
        for (Settlement s : List.of(a, b, c)) WorkService.second(h.getLevel(), s);
        h.assertTrue(b.citizens().size() > 2 && c.citizens().size() == 2, "Sťahovanie: " + a.citizens().size() + ", " + b.citizens().size() + ", " + c.citizens().size());
        h.assertTrue(state.citizensOf(b).stream().filter(x -> x.role() == Role.SETTLER).allMatch(x -> x.job() == Blueprint.Kind.SAWMILL.job()), "Prisťahovaní nepracujú");
        once(h, List.of(a, b, c), 16);
        int settled = b.citizens().size();
        for (int d = 7; d <= 12; d++) RealmService.day(h.getLevel(), state, List.of(a, b, c), day + d);
        h.assertTrue(b.citizens().size() == settled, "Ľudia sa sťahujú sem a tam");
        done(h, a, b, c);
    }

    /** Tovar je vždy práve na jednom mieste: v sklade, na voze alebo pred plným skladom. */
    private static void hauls(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        var server = DenGameTests.server(h);
        Settlement a = town(h, owner, 2, 2), b = town(h, owner, 2, 2);
        long time = h.getLevel().getGameTime(), all = a.stock().count(BREAD) + b.stock().count(BREAD);
        h.assertTrue(RealmService.send(server, a, b, BREAD, 9_999).isEmpty(), "Voz neodišiel");
        Haul one = state.hauls().stream().filter(x -> x.from().equals(a.id())).findFirst().orElseThrow();
        h.assertTrue(one.count() == Haul.MAX && a.stock().count(BREAD) + b.stock().count(BREAD) == all - Haul.MAX, "Voz nesedí so skladom");
        RealmService.arrivals(server, state, time);
        h.assertTrue(state.hauls().contains(one), "Voz prišiel hneď");
        b.warehouses().clear();
        RealmService.arrivals(server, state, one.arrive());
        h.assertTrue(state.hauls().contains(one), "Voz vyložil do ničoho");
        b.warehouses().add(b.center());
        for (int i = 0; i < 3; i++) RealmService.arrivals(server, state, one.arrive());
        long left = state.hauls().stream().filter(x -> x.id().equals(one.id())).mapToInt(Haul::count).sum();
        h.assertTrue(a.stock().count(BREAD) + b.stock().count(BREAD) + left == all, "Chlieb sa stratil alebo pribudol");
        for (int i = 0; i < 40; i++) b.warehouses().add(b.center().offset(i, 0, 1));
        RealmService.arrivals(server, state, one.arrive());
        h.assertTrue(state.hauls().stream().noneMatch(x -> x.id().equals(one.id())) && a.stock().count(BREAD) + b.stock().count(BREAD) == all, "Voz nedovyložil");
        // Stále zásobovanie: pošle len chýbajúce, na ceste počíta a zdroju nechá polovicu.
        ItemStackTemplate plank = new ItemStackTemplate(Items.OAK_PLANKS);
        WorkGameTests.store(a, Items.OAK_PLANKS, 300);
        h.assertTrue(RealmService.order(server, a, b, plank, 100).isEmpty(), "Objednávka neprešla");
        RealmService.day(h.getLevel(), state, List.of(a, b), day(h) + 1);
        RealmService.day(h.getLevel(), state, List.of(a, b), day(h) + 2);
        h.assertTrue(a.stock().count(plank) == 200, "Objednávka poslala " + (300 - a.stock().count(plank)));
        h.assertTrue(RealmService.order(server, a, b, plank, 0).isEmpty() && b.outlook().orders.isEmpty(), "Objednávka sa nezrušila");
        for (int i = 0; i < 20; i++) RealmService.send(server, a, b, BREAD, 1);
        h.assertTrue(RealmService.hauls(state, a) == RealmService.MAX_HAULS, "Vozov je " + RealmService.hauls(state, a));
        h.assertTrue(!RealmService.send(server, a, a, BREAD, 1).isEmpty() && !RealmService.send(server, a, b, BREAD, -5).isEmpty(), "Nezmyselný voz prešiel");
        done(h, a, b);
    }

    /** Výprava: štyria preč, nejedia zo skladu, vrátia sa raz a s nálezom; bez portálu nejdú. */
    private static void nether(GameTestHelper h) {
        CivilizationState state = WorkGameTests.state(h);
        Settlement s = town(h, UUID.randomUUID(), 10, 10);
        WorkGameTests.store(s, Items.IRON_INGOT, 20);
        h.assertTrue("realms_civilization.nether.no_portal".equals(RealmService.expedition(h.getLevel(), s)), "Bez portálu odišli");
        s.outlook().portal = s.center();
        String problem = RealmService.expedition(h.getLevel(), s);
        h.assertTrue(problem.isEmpty(), "Neodišli: " + problem);
        List<Citizen> party = state.citizensOf(s).stream().filter(c -> c.away).toList();
        h.assertTrue(party.size() == RealmService.PARTY && party.stream().allMatch(c -> c.role() != Role.FOUNDER && c.output() == 0 && !c.worker()), "Zlá výprava");
        h.assertTrue(CivilizationService.need(state.citizensOf(s), 6) == 36, "Ľudia na výprave jedia zo skladu");
        h.assertTrue(!RealmService.expedition(h.getLevel(), s).isEmpty(), "Dve výpravy naraz");
        ItemStackTemplate quartz = new ItemStackTemplate(Items.QUARTZ);
        long back = s.outlook().expedition.arrive();
        RealmService.second(h.getLevel(), s, back - 1);
        h.assertTrue(s.outlook().expedition != null, "Vrátili sa priskoro");
        RealmService.second(h.getLevel(), s, back);
        long found = s.stock().count(quartz);
        RealmService.second(h.getLevel(), s, back + 1);
        h.assertTrue(found >= 40 && s.stock().count(quartz) == found && s.outlook().trips == 1 && state.citizensOf(s).stream().noneMatch(c -> c.away) && s.citizens().size() == 10, "Návrat nesedí, kremeň " + found);
        done(h, s);
    }

    /** Tri sídla, 500 ľudí, 30 dní: nikto sa nezdvojí, kniha sedí a deň je rýchly. */
    private static void three(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        var server = DenGameTests.server(h);
        Settlement[] all = {town(h, owner, 300, 320), town(h, owner, 120, 200), town(h, owner, 80, 200)};
        all[1].outlook().kind = SettlementKind.VILLAGE;
        all[2].outlook().kind = SettlementKind.MINE;
        // Strop dediny je 120: pri plnej kapacite sa do nej nikto neprisťahuje.
        for (Settlement s : all) {
            s.setMigration(MigrationMode.REGULATED);
            MoneyService.open(server, s);
            WorkGameTests.store(s, Items.BREAD, 90_000);
            for (int i = 0; i < 12; i++) WorkGameTests.place(h, s, i % 3 == 0 ? Blueprint.Kind.SAWMILL : i % 3 == 1 ? Blueprint.Kind.MASONRY : Blueprint.Kind.KITCHEN);
        }
        DenGameTests.fund(h, Purses.treasury(all[0]), 200_000);
        long day = day(h), start = 0;
        for (int d = 1; d <= 30; d++) {
            if (d == 6) start = System.nanoTime();
            for (Settlement s : all) {
                CivilizationService.runDay(h.getLevel(), s, day + d);
                WorkService.second(h.getLevel(), s);
            }
            RealmService.day(h.getLevel(), state, List.of(all), day + d);
        }
        double ms = (System.nanoTime() - start) / 1e6 / 25;
        RealmsCivilization.LOGGER.info("[c8] 3 sídla, {} ľudí: deň {} ms", all[0].citizens().size() + all[1].citizens().size() + all[2].citizens().size(), String.format("%.2f", ms));
        once(h, List.of(all), all[0].citizens().size() + all[1].citizens().size() + all[2].citizens().size());
        h.assertTrue(all[1].citizens().size() <= 120 + 4 && all[2].citizens().size() <= 80 + 4, "Strop sídla neplatí: " + all[1].citizens().size() + ", " + all[2].citizens().size());
        for (Settlement s : all) DenGameTests.check(h, s, DenGameTests.ledger(h).moneySupply());
        h.assertTrue(MoneyService.balance(server, all[2]) > 0, "Hlavné sídlo nedoplatilo mzdy");
        h.assertTrue(ms < 50, "Deň trvá " + ms + " ms");
        done(h, all);
    }

    /** Uloženie a načítanie zachová druh, osadníkov, vozy, objednávky aj výpravu. */
    private static void save(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        CivilizationState state = WorkGameTests.state(h);
        var server = DenGameTests.server(h);
        Settlement a = town(h, owner, 12, 12), b = town(h, owner, 2, 4);
        WorkGameTests.store(a, Items.IRON_INGOT, 20);
        WorkGameTests.store(a, Material.WOOD.item(), 200);
        WorkGameTests.store(a, Material.STONE.item(), 200);
        b.outlook().kind = SettlementKind.TRADE_POST;
        a.outlook().portal = a.center();
        a.outlook().standing = true;
        RealmService.outfit(server, a, SettlementKind.OUTPOST);
        RealmService.expedition(h.getLevel(), a);
        RealmService.send(server, a, b, BREAD, 10);
        RealmService.order(server, a, b, BREAD, 64);
        var ops = h.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        CivilizationState back = CivilizationState.CODEC.parse(ops, CivilizationState.CODEC.encodeStart(ops, state).getOrThrow()).getOrThrow();
        Settlement x = back.settlement(a.id()), y = back.settlement(b.id());
        h.assertTrue(x.outlook().charter.equals(a.outlook().charter) && x.outlook().expedition.equals(a.outlook().expedition) && x.outlook().standing && x.outlook().portal.equals(a.center()), "Stratili sa osadníci alebo výprava");
        h.assertTrue(y.outlook().kind == SettlementKind.TRADE_POST && y.outlook().orders.equals(b.outlook().orders) && back.hauls().containsAll(state.hauls().stream().filter(q -> q.from().equals(a.id())).toList()), "Stratili sa vozy alebo objednávky");
        h.assertTrue(back.citizensOf(x).stream().filter(c -> c.away).count() == RealmService.PARTY, "Ľudia na výprave sa objavili doma");
        done(h, a, b);
    }

    /** Cudzí hráč nevidí sídla a nič nimi nepohne; ani vlastník nepošle tovar do cudzieho sídla. */
    private static void rights(GameTestHelper h) {
        ServerPlayer owner = h.makeMockServerPlayerInLevel(), other = h.makeMockServerPlayerInLevel();
        CivilizationState state = WorkGameTests.state(h);
        Settlement a = town(h, owner.getUUID(), 12, 12), b = town(h, owner.getUUID(), 2, 9), foreign = town(h, other.getUUID(), 2, 9);
        WorkGameTests.store(a, Material.WOOD.item(), 200);
        WorkGameTests.store(a, Material.STONE.item(), 200);
        CivMenu guest = new CivMenu(1, other.getInventory(), a.id(), Place.HALL, null), mine = new CivMenu(1, owner.getInventory(), a.id(), Place.HALL, null);
        h.assertTrue(guest.buildSnapshot(other).realm().places().isEmpty() && mine.buildSnapshot(owner).realm().places().size() == 2, "Prehľad sídiel nesedí");
        for (CivAction.Kind k : new CivAction.Kind[]{CivAction.Kind.CHARTER, CivAction.Kind.PROMOTE, CivAction.Kind.SUBSIDY, CivAction.Kind.SEND_FAMILY, CivAction.Kind.HAUL, CivAction.Kind.SUPPLY_ORDER, CivAction.Kind.EXPEDITION, CivAction.Kind.STANDING, CivAction.Kind.OPEN_REALM})
            h.assertTrue(!guest.act(other, new CivAction(1, k.ordinal(), foreign.id(), 1, "", Optional.of(BREAD))), "Cudzí hráč riadi sídlo: " + k);
        for (CivAction.Kind k : new CivAction.Kind[]{CivAction.Kind.SUBSIDY, CivAction.Kind.SEND_FAMILY, CivAction.Kind.HAUL, CivAction.Kind.SUPPLY_ORDER, CivAction.Kind.OPEN_REALM})
            h.assertTrue(!mine.act(owner, new CivAction(1, k.ordinal(), foreign.id(), 5, "", Optional.of(BREAD))), "Vlastník siahol na cudzie sídlo: " + k);
        h.assertTrue(!mine.act(owner, DenGameTests.act(CivAction.Kind.CHARTER, null, 99, "")) && !mine.act(owner, DenGameTests.act(CivAction.Kind.PROMOTE, null, 0, "")), "Nezmyselná žiadosť prešla");
        h.assertTrue(foreign.stock().count(BREAD) == 5_000 && state.hauls().stream().noneMatch(x -> x.from().equals(a.id())) && a.outlook().charter == null, "Niečo sa zmenilo");
        h.assertTrue(mine.act(owner, new CivAction(1, CivAction.Kind.HAUL.ordinal(), b.id(), 64, "", Optional.of(BREAD))), "Vlastný voz neodišiel");
        done(h, a, b, foreign);
    }
}
