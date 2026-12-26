package sk.realms.governance.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.SavedDataStorage;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.api.BusinessBan;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.TradeBook;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.NpcService;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.content.FlagBlockEntity;
import sk.realms.governance.content.GovBlock;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.core.Agency;
import sk.realms.governance.core.Atlas;
import sk.realms.governance.core.Citizen;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Corps;
import sk.realms.governance.core.Crisis;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Fiscal;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Law;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Plot;
import sk.realms.governance.core.Province;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.Sector;
import sk.realms.governance.core.Spend;
import sk.realms.governance.core.Spend;
import sk.realms.governance.core.State;
import sk.realms.governance.core.Suit;
import sk.realms.governance.core.Tax;
import sk.realms.governance.core.Treaty;
import sk.realms.governance.core.War;
import sk.realms.governance.core.Warfare;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.menu.Window;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;
import sk.realms.governance.world.Garrison;
import sk.realms.governance.world.GovSavedData;
import sk.realms.governance.world.GovService;
import sk.realms.governance.world.SoldierEntity;
import sk.realms.governance.world.StateHouse;

/**
 * GameTesty Governance. Štáty v testoch bez blokov ležia ďaleko od seba, aby sa ich územia neprekrývali; každý test
 * svoj štát na konci odstráni. Vlastné prostredie ich drží v osobitnej dávke, lebo tabule Economy presahujú do susedných plôch.
 */
public final class GovGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsGovernance.MODID);
    private static final BlockPos DESK = new BlockPos(1, 1, 1);

    static {
        TESTS.register("gov_blocks", () -> GovGameTests::blocks);
        TESTS.register("gov_found_money", () -> GovGameTests::foundMoney);
        TESTS.register("gov_amend_vote", () -> GovGameTests::amendVote);
        TESTS.register("gov_foreign_player", () -> GovGameTests::foreignPlayer);
        TESTS.register("gov_ballot_box", () -> GovGameTests::ballotBox);
        TESTS.register("gov_campaign_money", () -> GovGameTests::campaignMoney);
        TESTS.register("gov_election_term", () -> GovGameTests::electionTerm);
        TESTS.register("gov_politics_cheats", () -> GovGameTests::politicsCheats);
        TESTS.register("gov_treasury", () -> GovGameTests::treasury);
        TESTS.register("gov_court_money", () -> GovGameTests::courtMoney);
        TESTS.register("gov_finance_cheats", () -> GovGameTests::financeCheats);
        TESTS.register("gov_shadow_money", () -> GovGameTests::shadowMoney);
        TESTS.register("gov_shadow_cheats", () -> GovGameTests::shadowCheats);
        TESTS.register("gov_world_trade", () -> GovGameTests::worldTrade);
        TESTS.register("gov_world_cheats", () -> GovGameTests::worldCheats);
        TESTS.register("gov_power_money", () -> GovGameTests::powerMoney);
        TESTS.register("gov_power_cheats", () -> GovGameTests::powerCheats);
        TESTS.register("gov_map_war", () -> GovGameTests::mapWar);
        TESTS.register("gov_map_cheats", () -> GovGameTests::mapCheats);
        TESTS.register("gov_people", () -> GovGameTests::people);
        TESTS.register("gov_soldiers", () -> GovGameTests::soldiers);
        TESTS.register("gov_state_house", () -> GovGameTests::stateHouse);
        TESTS.register("gov_save_reload", () -> GovGameTests::saveReload);
    }

    private GovGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    // ------------------------------------------------------------------ pomocné

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }

    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos at = helper.absolutePos(DESK);
        p.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 1.5);
        p.setGameMode(GameType.SURVIVAL);
        String account = EconomyService.account(p).id();
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long have = ledger.balance(account);
        if (have > 0) ledger.transfer(TxType.NPC_SEED, account, Ledger.ISSUANCE, have, "test", null, 0, 0);
        if (money > 0) ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, account, money, "test", null, 0, 0);
        return p;
    }

    private static GovNetwork.Request draft(Action action, String name, Constitution constitution, Flag flag) {
        GovView.Draft d = new GovView.Draft();
        d.name = name;
        d.constitution = constitution;
        d.flag = flag;
        return GovNetwork.Request.of(0, action, 0, GovNetwork.GSON.toJson(d));
    }

    private static GovMenu found(GameTestHelper helper, ServerPlayer p, BlockPos pos, String name, Form form) {
        GovMenu menu = GovMenu.of(0, Place.DESK, null, pos);
        GovService.handle(p, menu, Action.FOUND, draft(Action.FOUND, name, Constitution.of(form), new Flag()));
        return menu;
    }

    private static State state(GameTestHelper helper, GovMenu menu) { return GovService.realm(server(helper)).byId(menu.state()); }

    private static BlockPos far(int n) { return new BlockPos(2_000_000 + n * 10_000, 64, 2_000_000); }

    private static void cleanup(GameTestHelper helper, State s) {
        Realm r = GovService.realm(server(helper));
        r.states.remove(s);
        r.land.values().removeIf(x -> x.owner.equals(Diplomacy.key(s)));
    }

    private static boolean place(GameTestHelper helper, ServerPlayer p, Block block, BlockPos at) {
        helper.setBlock(at.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(at.below());
        BlockHitResult hit = new BlockHitResult(floor.getCenter().add(0, 0.5, 0), Direction.UP, floor, false);
        return new ItemStack(block).useOn(new UseOnContext(helper.getLevel(), p, InteractionHand.MAIN_HAND, new ItemStack(block), hit)).consumesAction();
    }

    // ------------------------------------------------------------------ testy

    /** Politici sú ľudia: úrady dostanú mešťania, emócie menia oddanosť a po odchode človeka nastúpi zástupca. */
    static void people(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        ServerPlayer p = player(helper, 5_000);
        Realm realm = GovService.realm(server);
        // Mešťania patria najstaršiemu štátu, preto sa ostatné štáty testov na chvíľu odložia.
        List<State> others = List.copyOf(realm.states);
        realm.states.clear();
        GovMenu menu = found(helper, p, far(77), "Ľudový štát", Form.CONSTITUTIONAL_MONARCHY);
        State s = state(helper, menu);
        realm.states.addAll(others);
        sk.realms.governance.core.Person judge = s.judge;
        helper.assertTrue(judge.real && sk.realms.economy.mind.Folk.find(server, judge.id).roles().size() == 2, "sudcom je mešťan, má dve úlohy");
        helper.assertTrue(s.council.stream().map(c -> c.id).distinct().count() == s.council.size(), "každý v rade je iný človek");
        helper.assertTrue(!sk.realms.economy.mind.Minds.of(server, judge.id).memories.isEmpty(), "na získanie úradu si pamätá");
        int loyalty = judge.loyalty;
        String head = p.getUUID().toString();
        sk.realms.economy.mind.Minds.impose(server, judge.id, sk.realms.economy.mind.Emotion.REVENGE, 100, head, "Hlava", -1);
        helper.assertTrue(judge.loyalty < loyalty - 20 || judge.loyalty <= 5, "vnútená pomsta zhodí oddanosť: " + loyalty + " → " + judge.loyalty);
        sk.realms.economy.mind.Minds.release(server, judge.id, null);
        helper.assertTrue(judge.loyalty == loyalty, "po uvoľnení sa vráti: " + judge.loyalty);
        java.util.UUID was = judge.id;
        String name = judge.name;
        sk.realms.economy.mind.Minds.gone(server, was);
        helper.assertTrue(!s.judge.name.equals(name) && !was.equals(s.judge.id) && s.judge.id != null, "po odchode nastúpi zástupca");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Štátny dom: plán dostane len hlava štátu s plnou pokladnicou, stavia sa len na území štátu, platí štát a dá sa v ňom chodiť. */
    static void stateHouse(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        var level = server.overworld();
        BlockPos at = new BlockPos(-7_000, 0, -7_000);
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
            level.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
        }
        BlockPos o = at.atY(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
        ServerPlayer p = player(helper, 5_000), other = player(helper, 0);
        GovMenu menu = found(helper, p, o, "Štát s domom", Form.ABSOLUTE_MONARCHY);
        State s = state(helper, menu);
        Ledger ledger = EconomyService.state(server).ledger();
        long cost = StateHouse.cost();
        GovNetwork.Request ask = GovNetwork.Request.of(0, Action.SEAT, 0, "");
        java.util.function.Function<ServerPlayer, ItemStack> plan = x -> {
            for (int i = 0; i < x.getInventory().getContainerSize(); i++) if (sk.realms.economy.content.VenuePlanItem.order(x.getInventory().getItem(i)) != null) return x.getInventory().getItem(i);
            return ItemStack.EMPTY;
        };
        GovService.handle(p, menu, Action.SEAT, ask);
        helper.assertTrue(plan.apply(p).isEmpty(), "plán sa dá získať bez peňazí v pokladnici");
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), cost * 2, "test", null, 0, 0);
        GovService.handle(other, menu, Action.SEAT, ask);
        helper.assertTrue(plan.apply(other).isEmpty(), "plán dostal cudzí hráč");
        GovService.handle(p, menu, Action.SEAT, ask);
        var order = sk.realms.economy.content.VenuePlanItem.order(plan.apply(p));
        helper.assertTrue(order != null && order.company().equals(StateHouse.builder(s)), "hlava štátu plán nedostala");
        for (ServerPlayer x : List.of(p, other)) {
            x.setServerLevel(level);
            x.setPos(o.getX(), o.getY(), o.getZ() + 20);
        }
        var here = order.at(java.util.Optional.of(o.offset(0, 0, 12)), Direction.SOUTH);
        long before = ledger.balance(s.account());
        helper.assertTrue(!sk.realms.economy.world.VenueSite.order(other, here).ok() && ledger.balance(s.account()) == before, "cudzí hráč minul štátne peniaze");
        var info = sk.realms.economy.world.VenuePlan.info(StateHouse.PLAN);
        var by = sk.realms.economy.world.VenueSponsor.ALL.get(StateHouse.KIND);
        helper.assertTrue(by.problem(level, s.id.toString(), info.lot(o, Direction.SOUTH)) == null && by.problem(level, s.id.toString(), info.lot(o.offset(3_000, 0, 0), Direction.SOUTH)) != null, "dom sa dá postaviť mimo územia");
        var out = sk.realms.economy.world.VenueSite.order(p, here);
        helper.assertTrue(out.ok() && ledger.balance(s.account()) == before - cost, "stavbu nezaplatila štátna pokladnica: " + out);
        helper.assertTrue(!sk.realms.economy.world.VenueSite.order(p, here).ok() && ledger.balance(s.account()) == before - cost, "druhý dom na ten istý plán");
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(StateHouse.of(server, s).getFirst().done(), "dom ešte nestojí")).thenExecute(() -> {
            var site = StateHouse.of(server, s).getFirst();
            helper.assertTrue(s.courtX != null, "súd sa nepresťahoval");
            java.util.Set<Place> places = java.util.EnumSet.noneOf(Place.class);
            var walk = new sk.realms.economy.world.VenueWalk(level, site);
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-14, 0, -12), o.offset(14, 3, 14))) {
                if (!(level.getBlockState(q).getBlock() instanceof GovBlock b)) continue;
                boolean near = false;
                for (Direction d : Direction.Plane.HORIZONTAL) near |= walk.reaches(q.relative(d));
                helper.assertTrue(near, "k bloku sa nedá prísť: " + b.place());
                places.add(b.place());
            }
            helper.assertTrue(places.size() == 9, "v dome chýbajú štátne bloky: " + places);
            var report = sk.realms.economy.dev.VenueAudit.run(level, site);
            helper.assertTrue(!report.broken(), "dom má chyby: " + report);
            helper.assertTrue(sk.realms.economy.world.VenueAccess.manages(p, site) && !sk.realms.economy.world.VenueAccess.manages(other, site), "dom spravuje hlava štátu");
            GovNetwork.Request raze = GovNetwork.Request.of(0, Action.RAZE_SEAT, 0, "");
            GovService.handle(other, menu, Action.RAZE_SEAT, raze);
            helper.assertTrue(site.done() && !StateHouse.of(server, s).isEmpty(), "dom zbúral cudzí hráč");
            long money = ledger.balance(s.account());
            GovService.handle(p, menu, Action.RAZE_SEAT, raze);
            helper.assertTrue(StateHouse.of(server, s).isEmpty() && s.records.getLast().key().equals("seat_razed"), "hlava štátu dom nezbúra");
            int entries = s.records.size();
            GovService.handle(p, menu, Action.RAZE_SEAT, raze);
            helper.assertTrue(s.records.size() == entries && ledger.balance(s.account()) == money, "dom sa dá zbúrať dvakrát alebo zbúranie hýbe peniazmi");
        }).thenWaitUntil(() -> helper.assertTrue(sk.realms.economy.world.VenueData.get(server).of(StateHouse.builder(s)).isEmpty() && level.getBlockState(o.offset(0, 1, -5)).isAir(), "dom ešte nie je zbúraný")).thenExecute(() -> cleanup(helper, s)).thenSucceed();
    }

    /** Bloky položené ako hráč: stôl, súd, vlajka podľa štátu a ochrana pred cudzími. */
    static void blocks(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        helper.assertTrue(place(helper, p, GovContent.STATE_DESK.get(), DESK), "Štátny stôl sa nedá položiť");
        BlockPos desk = helper.absolutePos(DESK);
        GovService.openBlock(p, desk, Place.DESK);
        helper.assertTrue(p.containerMenu instanceof GovMenu m && m.state() == null, "Stôl neotvoril zakladanie");
        GovMenu menu = (GovMenu) p.containerMenu;
        menu.handle(p, draft(Action.FOUND, "Skúšobný štát", Constitution.of(Form.ABSOLUTE_MONARCHY), new Flag()));
        State s = state(helper, menu);
        helper.assertTrue(s != null, "Štát nevznikol");
        helper.assertTrue(place(helper, p, GovContent.JUDGE_BENCH.get(), new BlockPos(2, 1, 1)), "Stolec sa nedá položiť");
        helper.assertTrue(s.courtX != null && s.courtX == helper.absolutePos(new BlockPos(2, 1, 1)).getX(), "Súd sa nepresťahoval k stolcu");
        BlockPos chest = helper.absolutePos(new BlockPos(2, 1, 0));
        helper.assertTrue(place(helper, p, GovContent.TREASURY.get(), new BlockPos(2, 1, 0)), "Pokladnica sa nedá položiť");
        GovService.openBlock(p, chest, Place.TREASURY);
        helper.assertTrue(p.containerMenu instanceof GovMenu m && m.getType() == GovContent.FINANCE.get() && s.id.equals(m.state()), "Pokladnica neotvorila financie");
        helper.setBlock(new BlockPos(0, 1, 2), GovContent.STATE_FLAG.get());
        ServerPlayer other = player(helper, 0);
        helper.assertTrue(!GovService.mayBreak(other, desk) && GovService.mayBreak(p, desk), "Štátny stôl smie zbúrať cudzí hráč");
        GovNetwork.Request flag = draft(Action.FLAG, "", null, Flag.of(Flag.Layout.CROSS, 3, 4, 5, Flag.Emblem.TREE, 6));
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(helper.getBlockEntity(new BlockPos(0, 1, 2), FlagBlockEntity.class).code().equals(s.flag.code()), "Stožiar nemá vlajku štátu");
            menu.handle(p, flag);
            helper.runAfterDelay(25, () -> {
                helper.assertTrue(s.flag.layout == Flag.Layout.CROSS && helper.getBlockEntity(new BlockPos(0, 1, 2), FlagBlockEntity.class).code().equals(s.flag.code()), "Nová vlajka sa na stožiari neukázala");
                helper.setBlock(new BlockPos(2, 1, 1), Blocks.AIR);
                GovService.view(p, menu);
                helper.assertTrue(s.courtX == null, "Zbúraný stolec je stále sídlom súdu");
                cleanup(helper, s);
                helper.succeed();
            });
        });
    }

    /** Vklad prejde presne raz; bez peňazí štát nevznikne; druhý štát a prekryté územie sa odmietnu. */
    static void foundMoney(GameTestHelper helper) {
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        ServerPlayer poor = player(helper, 999);
        helper.assertTrue(found(helper, poor, far(1), "Chudobný", Form.DICTATORSHIP).state() == null, "Štát vznikol bez peňazí");
        helper.assertTrue(ledger.balance(EconomyService.account(poor).id()) == 999, "Neúspešné založenie vzalo peniaze");
        // Vklad smie zaplatiť pokladnica osady hráča (háčik pre Civilization).
        var purse = sk.realms.governance.api.GovernanceApi.purse();
        String town = "test:town:" + poor.getUUID();
        ledger.openAccount(town, sk.realms.economy.core.AccountKind.CITY, poor.getUUID().toString(), "Osada", 0);
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, town, 1_200, "test", null, 0, 0);
        sk.realms.governance.api.GovernanceApi.setPurse((srv, id) -> id.equals(poor.getUUID()) ? town : null);
        try {
            GovMenu fromTown = found(helper, poor, far(41), "Osadný", Form.DICTATORSHIP);
            State st = state(helper, fromTown);
            helper.assertTrue(st != null && ledger.balance(st.account()) == 1_000 && ledger.balance(town) == 200 && ledger.balance(EconomyService.account(poor).id()) == 999,
                    "Vklad z pokladnice osady nesedí");
            cleanup(helper, st);
        } finally {
            sk.realms.governance.api.GovernanceApi.setPurse(purse);
        }
        ServerPlayer p = player(helper, 1_500);
        long all = ledger.checksum();
        GovMenu menu = found(helper, p, far(1), "Pokladový", Form.DICTATORSHIP);
        State s = state(helper, menu);
        helper.assertTrue(s != null && ledger.balance(s.account()) == 1_000 && ledger.balance(EconomyService.account(p).id()) == 500, "Vklad nesedí");
        GovService.handle(p, menu, Action.FOUND, draft(Action.FOUND, "Druhý", Constitution.of(Form.DICTATORSHIP), new Flag()));
        helper.assertTrue(ledger.balance(s.account()) == 1_000 && ledger.checksum() == all, "Opakované založenie pohlo peniazmi");
        ServerPlayer near = player(helper, 5_000);
        helper.assertTrue(found(helper, near, far(1).offset(200, 0, 0), "Sused", Form.DICTATORSHIP).state() == null, "Prekryté územie prešlo");
        helper.assertTrue(found(helper, near, far(2), "pokladový", Form.DICTATORSHIP).state() == null, "Rovnaký názov prešiel");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Zmena ústavy: diktátor hneď, rada až na ďalší deň, zakladateľ ju môže v suverénnom režime presadiť. */
    static void amendVote(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        GovMenu menu = found(helper, p, far(3), "Hlasovací", Form.DICTATORSHIP);
        State s = state(helper, menu);
        long day = GovService.day(server(helper));
        GovService.handle(p, menu, Action.AMEND, draft(Action.AMEND, "", Constitution.of(Form.PARLIAMENTARY_REPUBLIC), null));
        helper.assertTrue(s.constitution.form == Form.PARLIAMENTARY_REPUBLIC && s.constitution.version == 2 && s.council.size() % 2 == 1 && s.past.size() == 1, "Diktátor nezmenil ústavu hneď");
        Constitution grab = Constitution.of(Form.DICTATORSHIP);
        GovService.handle(p, menu, Action.AMEND, draft(Action.AMEND, "", grab, null));
        Motion m = s.motions.getLast();
        helper.assertTrue(m.status == Motion.Status.OPEN && s.constitution.version == 2, "Parlament mal rozhodovať až zajtra");
        GovService.realm(server(helper)).newDay(s, 0, day + 1);
        helper.assertTrue(m.status == Motion.Status.REJECTED && m.total == s.council.size(), "Rada zrušila samu seba: " + m.status);
        GovService.handle(p, menu, Action.FORCE, GovNetwork.Request.of(0, Action.FORCE, m.id, ""));
        helper.assertTrue(m.status == Motion.Status.FORCED && s.constitution.form == Form.DICTATORSHIP, "Zakladateľ návrh nepresadil");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč môže čítať, ale nič nezmení; podvrhnuté dáta nič nepokazia. */
    static void foreignPlayer(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(4), "Uzavretý", Form.ABSOLUTE_MONARCHY));
        GovMenu menu = GovMenu.of(0, Place.CHARTER, s.id, null);
        GovView v = GovService.view(other, menu);
        helper.assertTrue(v.state == s && !v.head && !v.sovereign, "Cudzí hráč má práva hlavy štátu");
        String flag = s.flag.code();
        GovService.handle(other, menu, Action.RENAME, GovNetwork.Request.of(0, Action.RENAME, 0, "Ukradnutý"));
        GovService.handle(other, menu, Action.FLAG, draft(Action.FLAG, "", null, Flag.of(Flag.Layout.PLAIN, 1, 1, 1, Flag.Emblem.SKULL, 5)));
        GovService.handle(other, menu, Action.AMEND, draft(Action.AMEND, "", Constitution.of(Form.THEOCRACY), null));
        GovService.handle(other, menu, Action.JUDGE, GovNetwork.Request.of(0, Action.JUDGE, 0, ""));
        for (String bad : List.of("", "{", "[]", "{\"constitution\":{\"form\":\"X\"}}", "null")) {
            GovService.handle(p, menu, Action.AMEND, GovNetwork.Request.of(0, Action.AMEND, 0, bad));
            GovService.handle(p, menu, Action.FLAG, GovNetwork.Request.of(0, Action.FLAG, 0, bad));
        }
        GovService.handle(p, menu, Action.JUDGE, GovNetwork.Request.of(0, Action.JUDGE, -7, ""));
        helper.assertTrue(s.name.equals("Uzavretý") && s.flag.code().equals(flag) && s.motions.stream().noneMatch(m -> m.person != null), "Cudzí hráč alebo podvrh zmenil štát");
        cleanup(helper, s);
        helper.succeed();
    }

    private static GovNetwork.Request party(Action action, String name, int order, int market) {
        GovView.Draft d = new GovView.Draft();
        d.name = name;
        d.color = 4;
        d.order = order;
        d.market = market;
        return GovNetwork.Request.of(0, action, 0, GovNetwork.GSON.toJson(d));
    }

    private static void act(ServerPlayer p, GovMenu menu, Action action, int number, String text) { GovService.handle(p, menu, action, GovNetwork.Request.of(0, action, number, text)); }

    /** Urna otvorí politiku, tlačidlo prepne na správu štátu a späť, cudzí hráč ju nezbúra. */
    static void ballotBox(GameTestHelper helper) {
        BlockPos box = helper.absolutePos(DESK);
        // Štáty iných testov siahajú 128 blokov a bežia naraz: kým niektorý prekrýva toto miesto, „mimo štátu“ sa overiť nedá.
        if (GovService.at(helper.getLevel(), box) != null) {
            helper.runAfterDelay(3, () -> ballotBox(helper));
            return;
        }
        ServerPlayer p = player(helper, 5_000);
        helper.assertTrue(place(helper, p, GovContent.BALLOT_BOX.get(), DESK), "Urna sa nedá položiť");
        GovService.openBlock(p, box, Place.BALLOT);
        helper.assertTrue(!(p.containerMenu instanceof GovMenu), "Urna sa otvorila mimo štátu");
        State s = state(helper, found(helper, p, box.offset(3, 0, 0), "Urnový", Form.PARLIAMENTARY_REPUBLIC));
        GovService.openBlock(p, box, Place.BALLOT);
        helper.assertTrue(p.containerMenu instanceof GovMenu m && m.getType() == GovContent.POLITICS.get() && s.id.equals(m.state()), "Urna neotvorila politiku");
        ((GovMenu) p.containerMenu).handle(p, GovNetwork.Request.of(0, Action.SWITCH, 0, ""));
        helper.assertTrue(p.containerMenu instanceof GovMenu m && m.getType() == GovContent.MENU.get(), "Prepnutie na správu štátu zlyhalo");
        ServerPlayer other = player(helper, 0);
        helper.assertTrue(!GovService.mayBreak(other, box) && GovService.mayBreak(p, box), "Urnu smie zbúrať cudzí hráč");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Kampaň zaplatí hráč presne raz, peniaze v ekonomike ostanú; strop a nedostatok peňazí platbu zastavia. */
    static void campaignMoney(GameTestHelper helper) {
        ServerPlayer p = player(helper, 2_000);
        GovMenu menu = found(helper, p, far(6), "Kampaňový", Form.PARLIAMENTARY_REPUBLIC);
        State s = state(helper, menu);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        String account = EconomyService.account(p).id();
        long all = ledger.moneySupply();
        act(p, menu, Action.CAMPAIGN, 300, "ADS,99");
        helper.assertTrue(ledger.balance(account) == 1_000, "Kampaň bez strany vzala peniaze");
        GovService.handle(p, menu, Action.PARTY, party(Action.PARTY, "Strana testu", 50, 50));
        helper.assertTrue(s.ledBy(p.getUUID()) != null, "Strana nevznikla");
        for (int bad : new int[]{0, -500, Integer.MIN_VALUE, 1_001}) act(p, menu, Action.CAMPAIGN, bad, "ADS," + s.ledBy(p.getUUID()).id);
        for (String bad : new String[]{"", "ADS", "ADS,-1", "NIC,1"}) act(p, menu, Action.CAMPAIGN, 300, bad);
        helper.assertTrue(ledger.balance(account) == 1_000, "Neplatná suma pohla peniazmi");
        act(p, menu, Action.CAMPAIGN, 300, "ADS," + s.ledBy(p.getUUID()).id);
        helper.assertTrue(ledger.balance(account) == 700 && s.ledBy(p.getUUID()).campaign == 300 && ledger.moneySupply() == all, "Platba kampane nesedí");
        s.laws.put(Law.CAMPAIGN, 1);
        act(p, menu, Action.CAMPAIGN, 300, "ADS," + s.ledBy(p.getUUID()).id);
        helper.assertTrue(ledger.balance(account) == 700, "Strop kampane neplatí");
        int mine = s.ledBy(p.getUUID()).id;
        act(p, menu, Action.CAMPAIGN, 200, "BUY," + mine);
        long left = ledger.balance(account);
        helper.assertTrue(left < 700 && left >= 500 && ledger.moneySupply() == all && s.acts.getLast().amount > 0 && s.deals.getLast().kind == sk.realms.governance.core.Deal.Kind.VOTES, "Kúpené hlasy nesedia");
        helper.assertTrue(GovService.view(p, menu).acts.size() == 2, "Hráč nevidí svoje zásahy");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Celé obdobie: hlas hráča, voľby, vláda, správa pre noviny a okno bez cudzích hlasov. */
    static void electionTerm(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        GovMenu menu = found(helper, p, far(7), "Volebný", Form.PARLIAMENTARY_REPUBLIC);
        State s = state(helper, menu);
        s.constitution.initiative = false; // NPC by za obdobie mohli samy prijať ten istý zákon
        GovService.handle(p, menu, Action.PARTY, party(Action.PARTY, "Stred", 48, 52));
        int mine = s.ledBy(p.getUUID()).id;
        act(p, menu, Action.VOTE, mine, "");
        helper.assertTrue(s.citizens.get(p.getUUID()).vote == mine, "Hlas sa nezapísal");
        long day = GovService.day(server(helper));
        for (int d = 1; d <= 29; d++) GovService.realm(server(helper)).newDay(s, 600, day + d);
        helper.assertTrue(s.council.size() == 29 && s.chancellor != null && s.seats(mine) > 0, "Voľby neprebehli: kresiel " + s.council.size() + ", moje " + s.seats(mine));
        act(p, menu, Action.LAW, Law.BALLOT.ordinal() * 10 + 1, "");
        Motion m = s.motions.getLast();
        helper.assertTrue(m.law == Law.BALLOT && m.party == mine, "Návrh zákona sa nepodal");
        act(p, menu, Action.LINE, m.id, "yes");
        helper.assertTrue(m.status != Motion.Status.OPEN || Boolean.TRUE.equals(m.lines.get(mine)), "Stranícka línia sa nezapísala");
        helper.assertTrue(!EconomyService.state(server(helper)).events().recent(5, e -> e.type().equals("state_election") && "Volebný".equals(e.data().get("name"))).isEmpty(), "Správa o voľbách neprišla do Economy");
        GovView v = GovService.view(p, menu);
        String json = GovNetwork.GSON.toJson(v);
        helper.assertTrue(!json.contains("\"citizens\"") && json.contains("\"poll\"") && json.length() < 200_000, "Okno dostalo hlasy hráčov alebo je priveľké: " + json.length());
        GovView back = GovNetwork.GSON.fromJson(json, GovView.class);
        helper.assertTrue(back.me.party == mine && back.state != null && back.state.parties.size() == s.parties.size(), "Prehľad sa po prenose zmenil");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Kto nie je občan, nič nezmení a nezmyselné čísla server neprijme. */
    static void politicsCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(8), "Pevný", Form.PARLIAMENTARY_REPUBLIC));
        GovMenu menu = GovMenu.of(0, Place.BALLOT, s.id, null, Window.POLITICS);
        int parties = s.parties.size(), motions = s.motions.size();
        GovService.handle(other, menu, Action.PARTY, party(Action.PARTY, "Cudzia", 1, 1));
        for (Action a : new Action[]{Action.CITIZEN, Action.JOIN, Action.LEAVE, Action.VOTE, Action.VOTE_HEAD, Action.LAW, Action.LINE, Action.CONFIDENCE, Action.COALITION, Action.CALL, Action.CAMPAIGN, Action.PROGRAM})
            for (int n : new int[]{1, 0, -1, 99, Integer.MAX_VALUE, Integer.MIN_VALUE}) act(other, menu, a, n, "yes");
        helper.assertTrue(!s.isCitizen(other.getUUID()) && s.parties.size() == parties && s.motions.size() == motions && s.electionDay - s.founded == s.constitution.term, "Cudzí hráč zmenil politiku");
        for (Action a : new Action[]{Action.JOIN, Action.VOTE, Action.VOTE_HEAD, Action.LAW, Action.LINE, Action.COALITION})
            for (int n : new int[]{-1, 99, Integer.MAX_VALUE, Integer.MIN_VALUE}) act(p, menu, a, n, "");
        helper.assertTrue(s.citizens.get(p.getUUID()).party == 0 && s.motions.size() == motions, "Nezmyselné číslo prešlo");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Vklad prejde presne raz, dane a rozpočet diktátor zmení hneď a zmysluplne. */
    static void treasury(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(11), "Bohatý", Form.DICTATORSHIP));
        GovMenu menu = GovMenu.of(0, Place.TREASURY, s.id, null, Window.FINANCE);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        String mine = EconomyService.account(p).id();
        long all = ledger.checksum(), had = ledger.balance(mine), state = ledger.balance(s.account());
        act(p, menu, Action.DEPOSIT, 300, "");
        for (int n : new int[]{0, -5, Integer.MIN_VALUE, Integer.MAX_VALUE}) act(p, menu, Action.DEPOSIT, n, "");
        helper.assertTrue(ledger.balance(mine) == had - 300 && ledger.balance(s.account()) == state + 300 && ledger.checksum() == all, "Vklad nesedí");
        act(p, menu, Action.TAX, Tax.SALES.ordinal() * 100 + 20, "");
        act(p, menu, Action.TAX, Tax.INCOME.ordinal() * 100 + 55, "");
        act(p, menu, Action.TAX, Tax.INCOME.ordinal() * 100 + 7, "");
        helper.assertTrue(s.tax(Tax.SALES) == 20 && s.tax(Tax.INCOME) == 0, "Dane nesedia: " + s.taxes);
        act(p, menu, Action.BUDGET, 0, "10,20,30,0,40");
        for (String bad : new String[]{"60,60,0,0,0", "10,20", "-10,0,0,0,0", "5,0,0,0,0", "a,b,c,d,e", ""}) act(p, menu, Action.BUDGET, 0, bad);
        helper.assertTrue(s.budget(Spend.WELFARE) == 10 && s.budget(Spend.ORDER) == 40 && s.budget(Spend.SUPPORT) == 0, "Rozpočet nesedí: " + s.budget);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Žaloba: poplatok, dôkaz z knihy, priznanie, vrátené peniaze; zákaz podnikania platí v Economy a milosť ho zruší. */
    static void courtMoney(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 50);
        GovMenu menu = found(helper, p, far(9), "Súdny", Form.ABSOLUTE_MONARCHY);
        State s = state(helper, menu);
        Citizen c = new Citizen();
        c.name = "Dlžník";
        s.citizens.put(other.getUUID(), c);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        String a = EconomyService.account(p).id(), b = EconomyService.account(other).id();
        long day = GovService.day(server(helper));
        ledger.transfer(TxType.TRANSFER, a, b, 1_000, "test", null, day, 0);
        long all = ledger.checksum();
        act(p, menu, Action.SUE, 1_000, other.getUUID().toString());
        act(p, menu, Action.SUE, 1_000, other.getUUID().toString());
        helper.assertTrue(s.suits.size() == 1 && s.suits.getFirst().evidence == 80 && ledger.balance(a) == 5_000 - 1_000 - 1_000 - 50, "Žaloba nesedí: " + ledger.balance(a));
        act(p, menu, Action.ANSWER, s.suits.getFirst().id, "yes");
        helper.assertTrue(s.suits.getFirst().admitted == null, "Za žalovaného odpovedal niekto iný");
        act(other, GovMenu.of(0, Place.COURT, s.id, null, Window.FINANCE), Action.ANSWER, s.suits.getFirst().id, "yes");
        ledger.transfer(TxType.TRANSFER, b, Ledger.TREASURY, 550, "test", null, day, 0);
        GovService.realm(server(helper)).newDay(s, 600, day + 3, null, new Fiscal.Env(ledger, NpcService.city(server(helper)), EconomyService.state(server(helper)).companies(), day + 3));
        helper.assertTrue(s.suits.getFirst().status == Suit.Status.UPHELD && ledger.balance(b) == 0 && ledger.balance(a) == 3_450 && ledger.checksum() == all, "Rozsudok nesedí: " + ledger.balance(a) + ", " + ledger.balance(b));
        helper.assertTrue(s.debts.size() == 1 && s.debts.getFirst().left == 500, "Zvyšok nie je dlh");
        c.businessBan = c.officeBan = day + 20;
        GovService.wire(server(helper));
        helper.assertTrue(BusinessBan.banned(server(helper), other.getUUID()) && !BusinessBan.banned(server(helper), p.getUUID()), "Zákaz podnikania neplatí");
        act(p, menu, Action.PARDON, 0, other.getUUID().toString());
        helper.assertTrue(!BusinessBan.banned(server(helper), other.getUUID()) && s.debts.size() == 1, "Milosť nezrušila zákaz alebo odpustila cudzí dlh");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč nesiahne na peniaze štátu, Imperátora zapne len zakladateľ a každé použitie ostane v kronike. */
    static void financeCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(10), "Strážený", Form.DICTATORSHIP));
        GovMenu menu = GovMenu.of(0, Place.TREASURY, s.id, null, Window.FINANCE);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long has = ledger.balance(s.account()), all = ledger.checksum();
        int motions = s.motions.size(), records = s.records.size();
        for (Action a : new Action[]{Action.TAX, Action.GRANT, Action.SUE, Action.ANSWER, Action.PARDON, Action.CHEAT, Action.MINT, Action.BUDGET})
            for (int n : new int[]{1, 0, -1, 20, 410, Integer.MAX_VALUE, Integer.MIN_VALUE})
                for (String t : new String[]{"", "yes", "ON", "WELFARE", "10,10,10,10,10", p.getUUID().toString()}) act(other, menu, a, n, t);
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && s.motions.size() == motions && s.records.size() == records && !s.imperator.on, "Cudzí hráč zmenil financie");
        act(p, menu, Action.MINT, 500, "");
        helper.assertTrue(ledger.balance(s.account()) == has, "Peniaze z ničoho pri vypnutom Imperátorovi");
        act(p, menu, Action.CHEAT, 0, "ON");
        act(p, menu, Action.MINT, 500, "");
        act(p, menu, Action.CHEAT, 80, "MOOD");
        act(p, menu, Action.CHEAT, 101, "MOOD");
        helper.assertTrue(s.imperator.on && s.mood == 80 && ledger.balance(s.account()) == has + 500 && s.records.stream().filter(r -> r.key().startsWith("cheat.")).count() == 3, "Imperátor nesedí");
        ledger.transfer(TxType.NPC_SEED, s.account(), Ledger.ISSUANCE, 500, "test", null, 0, 0);
        String json = GovNetwork.GSON.toJson(GovService.view(p, menu));
        helper.assertTrue(!json.contains("\"profits\"") && GovNetwork.GSON.fromJson(json, GovView.class).imperator, "Prehľad financií sa po prenose zmenil");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Predražená zákazka, peniaze z pokladnice, zametanie a priznanie: každé euro sedí a cudzí o tajnom obchode nevie. */
    static void shadowMoney(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(12), "Zákulisný", Form.DICTATORSHIP));
        GovMenu menu = GovMenu.of(0, Place.ARCHIVE, s.id, null, Window.SHADOW);
        var eco = EconomyService.state(server(helper));
        Ledger ledger = eco.ledger();
        long day = GovService.day(server(helper));
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), 10_000, "test", null, day, 0);
        String mine = EconomyService.account(p).id();
        long all = ledger.checksum(), had = ledger.balance(mine), treasury = ledger.balance(s.account());
        act(p, menu, Action.SKIM, 1_000, "");
        helper.assertTrue(ledger.balance(mine) == had + 1_000 && ledger.balance(s.account()) == treasury - 1_000 && s.deals.size() == 1, "Peniaze z pokladnice nesedia");
        act(p, menu, Action.SKIM, 9_000, "");
        helper.assertTrue(s.deals.size() == 1, "Prešlo viac než 20 % pokladnice");
        String json = GovNetwork.GSON.toJson(GovService.view(p, menu)), foreign = GovNetwork.GSON.toJson(GovService.view(other, menu));
        helper.assertTrue(GovNetwork.GSON.fromJson(json, GovView.class).cases.size() == 1 && GovNetwork.GSON.fromJson(foreign, GovView.class).cases.isEmpty(), "Tajný obchod vidí nesprávny hráč");
        helper.assertTrue(!json.contains("\"deals\"") && !json.contains("\"bought\":{") && !json.contains("\"lean\""), "Tajné údaje odišli klientovi");
        s.deals.getFirst().evidence = 50;
        act(p, menu, Action.COVER, s.deals.getFirst().id, "");
        helper.assertTrue(s.deals.getFirst().evidence == 10, "Zametanie nesedí");
        act(p, menu, Action.CONFESS, s.deals.getFirst().id, "");
        helper.assertTrue(ledger.balance(s.account()) == treasury + 200 && ledger.checksum() == all, "Priznanie nevrátilo peniaze");
        ledger.transfer(TxType.NPC_SEED, s.account(), Ledger.ISSUANCE, ledger.balance(s.account()), "test", null, day, 0);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč so zlými číslami nepohne peniazmi štátu ani nevyrobí obchod. */
    static void shadowCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(13), "Pozorný", Form.DICTATORSHIP));
        GovMenu menu = GovMenu.of(0, Place.ARCHIVE, s.id, null, Window.SHADOW);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long has = ledger.balance(s.account()), all = ledger.checksum();
        for (Action a : new Action[]{Action.LOBBY, Action.BRIBE, Action.BRIBE_JUDGE, Action.CONTRACT, Action.SKIM, Action.COVER, Action.CONFESS, Action.PROBE})
            for (int n : new int[]{1, 0, -1, 100, Integer.MAX_VALUE, Integer.MIN_VALUE})
                for (String t : new String[]{"", "yes", "1,yes", "-1,no", "firma,100", "99999999999,yes", ",", "a,b,c"}) act(other, menu, a, n, t);
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && s.deals.isEmpty(), "Cudzí hráč zasiahol do zákulisia");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Kríza, služba, razia a rod: peniaze sedia na euro, štrajk zastaví firmy a tajné veci nevidí cudzí hráč. */
    static void powerMoney(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(17), "Nepokojný", Form.DICTATORSHIP));
        owner(helper, s);
        GovMenu menu = GovMenu.of(0, Place.BELL, s.id, null, Window.UNREST);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long day = GovService.day(server(helper));
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), 400_000, "test", null, day, 0);
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, EconomyService.account(p).id(), 60_000, "test", null, day, 0);
        long all = ledger.checksum(), had = ledger.balance(s.account());
        Crisis c = new Crisis();
        c.kind = Crisis.Kind.STRIKE;
        c.want = Crisis.Want.BUDGET;
        c.option = 60;
        c.strength = 80;
        c.day = day;
        s.crises.add(c);
        GovView v = GovService.view(p, menu);
        helper.assertTrue(v.crisis != null && v.crisis.stopped() == 36 && v.agency != null && v.gangs.size() == 3, "Okno nemá krízu, službu alebo podsvetie");
        // Testovací svet ešte nemá domácnosti, preto sa peniaze nesmú pohnúť; platbu ľuďom overuje UnrestTest.
        act(p, menu, Action.APPEASE, 0, "");
        helper.assertTrue(c.strength == (ledger.balance(s.account()) == had ? 80 : 45) && ledger.checksum() == all, "Upokojenie ľudí nesedí");
        act(p, menu, Action.ACCEPT, 0, "");
        helper.assertTrue(c.status == Crisis.Status.SETTLED && s.budget(Spend.WELFARE) == 60, "Ústupok neplatí");
        had = ledger.balance(s.account());
        act(p, menu, Action.AGENCY, 5, "");
        act(p, menu, Action.MISSION, Agency.Mission.PLOTS.ordinal(), "");
        helper.assertTrue(s.agency.on && s.agency.mission == Agency.Mission.PLOTS && ledger.balance(s.account()) == had - v.agencyCost - v.costs.getFirst() && ledger.checksum() == all, "Tajná služba nesedí");
        long mine = ledger.balance(EconomyService.account(p).id());
        act(p, menu, Action.HOUSE, 0, "Horskí");
        act(p, menu, Action.FEAST, 1_000, "");
        helper.assertTrue(s.houseOf(p.getUUID()) != null && ledger.balance(EconomyService.account(p).id()) == mine - v.houseCost - 1_000 && ledger.checksum() == all, "Rod alebo hostina nesedí");
        act(p, menu, Action.PATRON, 1, "");
        Plot plot = new Plot();
        plot.leader = "Tajný Vodca";
        s.plots.add(plot);
        String json = GovNetwork.GSON.toJson(GovService.view(p, menu)), foreign = GovNetwork.GSON.toJson(GovService.view(other, menu));
        helper.assertTrue(!json.contains("Tajný Vodca") && !foreign.contains("\"funding\"") && !foreign.contains("patronName") && !foreign.contains("\"plots\""), "Tajné údaje odišli klientovi");
        helper.assertTrue(GovNetwork.GSON.fromJson(json, GovView.class).gangs.getFirst().mine() && !GovNetwork.GSON.fromJson(foreign, GovView.class).gangs.getFirst().mine(), "Krytie vidí cudzí hráč");
        ledger.transfer(TxType.NPC_SEED, s.account(), Ledger.ISSUANCE, ledger.balance(s.account()), "test", null, day, 0);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč so zlými číslami nezasiahne do krízy, služby, podsvetia ani rodov. */
    static void powerCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(18), "Ostražitý", Form.ABSOLUTE_MONARCHY));
        GovMenu menu = GovMenu.of(0, Place.BELL, s.id, null, Window.UNREST);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        Crisis c = new Crisis();
        c.kind = Crisis.Kind.REVOLT;
        c.want = Crisis.Want.POWER;
        c.strength = 60;
        s.crises.add(c);
        long has = ledger.balance(s.account()), all = ledger.checksum();
        String houses = GovNetwork.GSON.toJson(s.houses);
        for (Action a : new Action[]{Action.ACCEPT, Action.TALK, Action.APPEASE, Action.CRUSH, Action.RALLY, Action.LAUNCH, Action.ARREST, Action.AGENCY, Action.MISSION, Action.RAID, Action.PATRON, Action.TITLE, Action.HOUSE, Action.FEAST, Action.WED, Action.HAND_OVER})
            for (int n : new int[]{1, 0, -1, 4, 100, Integer.MAX_VALUE, Integer.MIN_VALUE}) for (String t : new String[]{"", "up", "down", "port", "nikto", "99999999999", "Rod"}) act(other, menu, a, n, t);
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && c.open() && c.strength == 60 && !s.agency.on && s.plots.isEmpty() && s.deals.isEmpty() && s.isHead(p.getUUID()) && houses.equals(GovNetwork.GSON.toJson(s.houses)), "Cudzí hráč zasiahol do moci");
        for (Action a : new Action[]{Action.AGENCY, Action.MISSION, Action.RAID, Action.TITLE, Action.FEAST, Action.WED, Action.RALLY, Action.ARREST}) for (int n : new int[]{-1, 11, 999, Integer.MAX_VALUE, Integer.MIN_VALUE}) act(p, menu, a, n, "x");
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && !s.agency.on && s.plots.isEmpty(), "Zlé číslo zmenilo štát");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Mapa, provincia, vojna a mier cez skutočné správy okna; vojsko nevidí cudzí hráč. */
    static void mapWar(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        helper.assertTrue(place(helper, p, GovContent.MAP_TABLE.get(), DESK), "Mapový stôl sa nedá položiť");
        BlockPos at = far(19);
        State s = state(helper, found(helper, p, at, "Mapový", Form.DICTATORSHIP));
        owner(helper, s);
        GovMenu menu = GovMenu.of(0, Place.MAP, s.id, null, Window.MAP);
        Realm realm = GovService.realm(server(helper));
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long day = GovService.day(server(helper));
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, s.account(), 400_000, "test", null, day, 0);
        long all = ledger.checksum();
        String me = Diplomacy.key(s);
        GovView.Chart c = GovService.view(p, menu).chart;
        int cx = Sector.of(at.getX()), cz = Sector.of(at.getZ());
        helper.assertTrue(c != null && c.terrain.length() == GovView.Chart.W * GovView.Chart.H && c.countries.size() >= 3 && c.tiles.stream().filter(t -> t.owner() == 0).count() == Atlas.of(realm, me).size() && !c.tiles.isEmpty(), "Mapa nesedí");
        Sector edge = Atlas.of(realm, me).stream().filter(x -> !x.core).findFirst().orElseThrow();
        act(p, menu, Action.PROVINCE, 0, edge.x + "," + edge.z + ",Juh");
        helper.assertTrue(s.provinces.size() == 1 && edge.province == s.provinces.getFirst().id, "Provincia nevznikla");
        act(p, menu, Action.RULE, s.provinces.getFirst().id * 10 + Province.Rule.AUTONOMY.ordinal(), "");
        helper.assertTrue(s.provinces.getFirst().rule == Province.Rule.AUTONOMY, "Samospráva neplatí");
        // Testovací svet nemusí mať remeselné firmy; vtedy sa peniaze ani územie nesmú pohnúť.
        long had = ledger.balance(s.account());
        act(p, menu, Action.RECRUIT, 2, "INFANTRY");
        helper.assertTrue(had - ledger.balance(s.account()) == Warfare.cost(Corps.Kind.INFANTRY, Warfare.men(realm, me)) && ledger.checksum() == all, "Nábor nesedí s peniazmi");
        had = ledger.balance(s.account());
        int size = Atlas.of(realm, me).size();
        act(p, menu, Action.CLAIM, 0, (Atlas.of(realm, me).stream().mapToInt(x -> x.x).max().orElseThrow() + 1) + "," + cz);
        helper.assertTrue(had - ledger.balance(s.account()) == (Atlas.of(realm, me).size() - size) * c.claimCost && ledger.checksum() == all, "Záber nesedí s peniazmi");
        Corps k = new Corps();
        k.id = 9_999;
        k.men = 7;
        k.x = k.toX = cx;
        k.z = k.toZ = cz;
        realm.armies.computeIfAbsent(me, x -> new java.util.ArrayList<>()).add(k);
        act(p, menu, Action.MARCH, k.id, edge.x + "," + edge.z);
        helper.assertTrue(k.toX == edge.x && k.toZ == edge.z, "Oddiel nedostal rozkaz");
        act(p, menu, Action.WAR, War.Aim.LAND.ordinal(), "port");
        War w = realm.wars.getLast();
        helper.assertTrue(w.open() && w.of(me) && w.of("port"), "Vojna sa nezačala");
        c = GovService.view(p, menu).chart;
        GovView.Chart foreign = GovService.view(other, menu).chart;
        helper.assertTrue(c.units.stream().anyMatch(u -> u.id() == k.id) && c.peace.size() == War.Peace.values().length, "Okno nemá vojsko alebo odhad mieru");
        helper.assertTrue(foreign.units.isEmpty() && foreign.men == 0 && foreign.peace.isEmpty(), "Cudzí hráč vidí vojsko");
        act(p, menu, Action.PEACE, w.id * 10 + War.Peace.WHITE.ordinal(), "");
        helper.assertTrue(w.offers.containsKey(me), "Ponuka mieru neodišla");
        act(p, menu, Action.DISBAND, k.id, "");
        helper.assertTrue(!realm.armies.get(me).contains(k), "Oddiel sa nerozpustil");
        realm.wars.remove(w);
        realm.armies.remove(me);
        ledger.transfer(TxType.NPC_SEED, s.account(), Ledger.ISSUANCE, ledger.balance(s.account()), "test", null, day, 0);
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč a zlé čísla nezmenia mapu, provincie, vojsko ani vojnu. */
    static void mapCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(20), "Hraničný", Form.DICTATORSHIP));
        GovMenu menu = GovMenu.of(0, Place.MAP, s.id, null, Window.MAP);
        Realm realm = GovService.realm(server(helper));
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long has = ledger.balance(s.account()), all = ledger.checksum();
        int land = realm.land.size(), wars = realm.wars.size();
        int cx = Sector.of(far(20).getX()), cz = Sector.of(far(20).getZ());
        String[] texts = {"", "x", ",", "0,0", "99999999999,1", cx + "," + cz, cx + 1 + "," + (cz + 1) + ",Cudzia", cx + "," + cz + ",Stred", "INFANTRY", "port", "nikto", "yes", "no"};
        Action[] actions = {Action.CLAIM, Action.PROVINCE, Action.ASSIGN, Action.RULE, Action.GOVERNOR, Action.RECRUIT, Action.MARCH, Action.DISBAND, Action.WAR, Action.PEACE, Action.ANSWER_PEACE};
        for (Action a : actions) for (int n : new int[]{0, 1, -1, 12, 100, Integer.MAX_VALUE, Integer.MIN_VALUE}) for (String t : texts) act(other, menu, a, n, t);
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && realm.land.size() == land && realm.wars.size() == wars && s.provinces.isEmpty() && s.motions.isEmpty() && Warfare.men(realm, Diplomacy.key(s)) == 0, "Cudzí hráč zasiahol do mapy");
        for (Action a : actions) for (int n : new int[]{-1, Integer.MAX_VALUE, Integer.MIN_VALUE}) for (String t : texts) if (a != Action.PROVINCE) act(p, menu, a, n, t);
        act(p, menu, Action.PROVINCE, 0, cx + "," + cz + ",Stred");
        helper.assertTrue(ledger.balance(s.account()) == has && ledger.checksum() == all && realm.land.size() == land && realm.wars.size() == wars && s.provinces.isEmpty() && Warfare.men(realm, Diplomacy.key(s)) == 0, "Zlé číslo zmenilo mapu");
        cleanup(helper, s);
        helper.succeed();
    }

    /** Vojak je len obraz muža z oddielu: neukladá sa, nič nepustí, jeho smrť uberie jedného muža a nepriatelia sa bijú. */
    static void soldiers(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        Realm realm = GovService.realm(server);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        String a = "test_a", b = "test_b";
        Corps ours = new Corps(), theirs = new Corps();
        ours.id = 70_001;
        theirs.id = 70_002;
        ours.kind = Corps.Kind.CAVALRY;
        ours.men = theirs.men = 30;
        // Oddiely stoja ďaleko, aby ich správca postáv pri hráčoch neukázal sám.
        ours.x = ours.toX = theirs.x = theirs.toX = 400_000;
        realm.armies.put(a, new java.util.ArrayList<>(java.util.List.of(ours)));
        realm.armies.put(b, new java.util.ArrayList<>(java.util.List.of(theirs)));
        War w = new War();
        w.id = 70_000;
        w.attackers.add(a);
        w.defenders.add(b);
        realm.wars.add(w);
        SoldierEntity one = Garrison.spawn(helper.getLevel(), realm, a, ours, 0, helper.absolutePos(new BlockPos(0, 1, 1)), 0);
        SoldierEntity two = Garrison.spawn(helper.getLevel(), realm, b, theirs, 0, helper.absolutePos(new BlockPos(2, 1, 1)), 0);
        helper.assertTrue(one != null && two != null && !one.getType().canSerialize() && one.kind() == Corps.Kind.CAVALRY, "Vojak nevznikol alebo sa ukladá");
        helper.assertTrue(Garrison.figures(ours, 0) == 10 && Garrison.figures(ours, 4) == 6 && Garrison.figures(ours, 50) == 0, "Počet postáv nesedí");
        helper.assertTrue(!one.isAlliedTo(two) && one.canAttack(two), "Nepriatelia sa nemôžu biť");
        helper.succeedWhen(() -> {
            helper.assertTrue(one.isDeadOrDying() || two.isDeadOrDying(), "Boj ešte trvá");
            helper.assertTrue(ours.men + theirs.men == 59, "Padlý vojak nechýba oddielu: " + ours.men + " " + theirs.men);
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, one.getBoundingBox().inflate(3), i -> i.getItem().is(net.minecraft.world.item.Items.IRON_SPEAR) || i.getItem().is(net.minecraft.world.item.Items.STONE_SPEAR)).isEmpty(), "Vojak pustil zbraň");
            one.discard();
            two.discard();
            realm.wars.remove(w);
            realm.armies.remove(a);
            realm.armies.remove(b);
        });
    }

    static void saveReload(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        Constitution c = Constitution.of(Form.MERCHANT_REPUBLIC);
        c.regime = Regime.SANDBOX;
        c.headTitle = "Veľký dóža";
        GovMenu menu = GovMenu.of(0, Place.DESK, null, far(5));
        GovService.handle(p, menu, Action.FOUND, draft(Action.FOUND, "Prístav", c, Flag.of(Flag.Layout.PALE, 2, 0, 8, Flag.Emblem.ANCHOR, 4)));
        State s = state(helper, menu);
        GovService.handle(p, menu, Action.CHANCELLOR, GovNetwork.Request.of(0, Action.CHANCELLOR, 1, ""));
        MinecraftServer server = server(helper);
        server.getDataStorage().saveAndJoin();
        try (SavedDataStorage fresh = new SavedDataStorage(server.getWorldPath(LevelResource.DATA), server.getFixerUpper(), server.registryAccess())) {
            GovSavedData loaded = fresh.get(GovSavedData.TYPE);
            State r = loaded == null ? null : loaded.realm().byId(s.id);
            helper.assertTrue(r != null && r.name.equals("Prístav") && r.head.equals(p.getUUID()) && r.contains(far(5).getX(), far(5).getZ()), "Štát sa neuložil");
            Sector home = Atlas.at(loaded.realm(), Sector.of(far(5).getX()), Sector.of(far(5).getZ()));
            helper.assertTrue(home != null && home.core && home.owner.equals(Diplomacy.key(r)), "Územie sa neuložilo");
            helper.assertTrue(r.constitution.same(s.constitution) && r.constitution.headTitle.equals("Veľký dóža") && r.flag.code().equals(s.flag.code()), "Ústava alebo vlajka po načítaní nesedí");
            helper.assertTrue(r.judge != null && r.judge.name.equals(s.judge.name) && r.council.size() == s.council.size() && r.motions.size() == 1 && r.motions.getFirst().person != null && r.isCitizen(p.getUUID()) && r.electionDay == s.electionDay && r.laws.equals(s.laws), "Úrady alebo návrhy po načítaní nesedia");
            r.constitution.copy().clean();
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        cleanup(helper, s);
        helper.succeed();
    }

    /** Štát dočasne vlastní mesto z Economy; test beží v jednom tiku, takže iným testom neprekáža. */
    private static void owner(GameTestHelper helper, State s) {
        var all = GovService.realm(server(helper)).states;
        all.remove(s);
        all.addFirst(s);
        GovService.wire(server(helper));
    }

    /** Clo platí v obchode Economy, zmluva ho zruší, embargo zavrie cestu a dar sadne na euro. */
    static void worldTrade(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(14), "Prihraničný", Form.DICTATORSHIP));
        owner(helper, s);
        var realm = GovService.realm(server(helper));
        GovMenu menu = GovMenu.of(0, Place.GLOBE, s.id, null, Window.WORLD);
        var c = FinanceService.ctx(server(helper));
        TradeBook trade = FinanceService.state(server(helper)).trade;
        Ledger ledger = c.ledger();
        TradeBook.City port = TradeBook.City.PORT;
        act(p, menu, Action.DUTY, 20, "port");
        var q = trade.quote(c, port, "minecraft:bread", 100, false, false, false);
        helper.assertTrue(s.duty("port") == 20 && q.duty() == (q.goods() * 20 + 99) / 100 && q.importCost() == q.goods() + q.freight() + q.duty(), "Clo v obchode nesedí: " + q);
        long treasury = ledger.balance(s.account()), all = ledger.checksum();
        ledger.transfer(TxType.NPC_SEED, Ledger.ISSUANCE, EconomyService.account(p).id(), 60_000, "test", null, c.day(), 0);
        var firm = c.companies().found(new FoundingRequest("Prevozník", CompanyType.WORKSHOP, LegalForm.LLC, OwnerKind.PLAYER, p.getUUID().toString(), EconomyService.account(p).id(), 50_000, "city", "city", null), c.day(), 0);
        helper.assertTrue(firm.ok(), "Firma nevznikla: " + firm);
        String id = c.companies().ownedBy(OwnerKind.PLAYER, p.getUUID().toString()).getFirst().id();
        q = trade.quote(c, port, "minecraft:bread", 10, false, false, false);
        helper.assertTrue(trade.send(c, p.getUUID().toString(), id, port, "minecraft:bread", 10, false, false, false).ok(), "Dovoz neprešiel");
        helper.assertTrue(q.duty() > 0 && ledger.balance(s.account()) == treasury + q.duty() && ledger.checksum() == all, "Clo neprišlo do pokladnice");
        act(p, menu, Action.TREATY, 1, "port,TRADE");
        Diplomacy.relation(realm, Diplomacy.key(s), "port").value = 95;
        helper.assertTrue(realm.treaties.stream().anyMatch(t -> t.by.equals(Diplomacy.key(s)) && t.status == Treaty.Status.OFFERED), "Ponuka nevznikla");
        realm.treaties.getLast().status = Treaty.Status.ACTIVE;
        helper.assertTrue(trade.quote(c, port, "minecraft:bread", 100, false, false, false).duty() == 0, "Zmluva clo nezrušila");
        act(p, menu, Action.EMBARGO, 1, "port");
        helper.assertTrue(trade.send(c, p.getUUID().toString(), id, port, "minecraft:bread", 10, false, false, false).refusal() == sk.realms.economy.finance.Finance.Refusal.BORDER_CLOSED, "Embargo tovar pustilo");
        long before = ledger.balance(s.account());
        act(p, menu, Action.GIFT, 1, "high");
        helper.assertTrue(ledger.balance(s.account()) == before - 1 && ledger.checksum() == all, "Dar nesedí");
        GovView v = GovNetwork.GSON.fromJson(GovNetwork.GSON.toJson(GovService.view(p, menu)), GovView.class);
        helper.assertTrue(v.lands.size() >= 2 && v.lands.getFirst().closed(), "Okno nemá krajiny");
        realm.treaties.removeIf(t -> t.of(Diplomacy.key(s)));
        cleanup(helper, s);
        helper.succeed();
    }

    /** Cudzí hráč so zlými číslami nezmení zmluvy, clá ani majetok štátu. */
    static void worldCheats(GameTestHelper helper) {
        ServerPlayer p = player(helper, 5_000), other = player(helper, 5_000);
        State s = state(helper, found(helper, p, far(16), "Opatrný", Form.DICTATORSHIP));
        owner(helper, s);
        var realm = GovService.realm(server(helper));
        GovMenu menu = GovMenu.of(0, Place.GLOBE, s.id, null, Window.WORLD);
        Ledger ledger = EconomyService.state(server(helper)).ledger();
        long has = ledger.balance(s.account()), all = ledger.checksum();
        for (ServerPlayer who : new ServerPlayer[]{other, p}) for (Action a : new Action[]{Action.TREATY, Action.DUTY, Action.EMBARGO, Action.LEAGUE, Action.GIFT, Action.SHARES, Action.SEIZE, Action.TRUST, Action.BOND})
            for (int n : who == p ? new int[]{-1, 7, 5_000_000, Integer.MAX_VALUE, Integer.MIN_VALUE} : new int[]{0, 1, 2, 20, 50, 1_105})
                for (String t : new String[]{"", "port", "port,TRADE", "nikto", "nikto,PACT", "port,X", who == p ? "9999,1" : "800,28", "99999999,1", ",", "a,b,c"}) act(who, menu, a, n, t);
        // Jediný platný pokus je dar 7 € prístavu od vládcu.
        helper.assertTrue(ledger.balance(s.account()) == has - 7 && ledger.checksum() == all && s.duties.isEmpty() && s.embargo.isEmpty() && s.motions.isEmpty() && Diplomacy.league(realm, Diplomacy.key(s)) == null
                && realm.treaties.stream().noneMatch(t -> t.of(Diplomacy.key(s))), "Zlý vstup zmenil zahraničie: " + (ledger.balance(s.account()) - has) + " " + s.duties + s.embargo + GovNetwork.GSON.toJson(s.motions));
        cleanup(helper, s);
        helper.succeed();
    }
}
