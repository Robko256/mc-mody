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
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.world.EconomyService;
import sk.realms.governance.RealmsGovernance;
import sk.realms.governance.content.FlagBlockEntity;
import sk.realms.governance.content.GovContent;
import sk.realms.governance.core.Constitution;
import sk.realms.governance.core.Flag;
import sk.realms.governance.core.Form;
import sk.realms.governance.core.Motion;
import sk.realms.governance.core.Regime;
import sk.realms.governance.core.State;
import sk.realms.governance.menu.GovMenu;
import sk.realms.governance.menu.Place;
import sk.realms.governance.net.GovNetwork;
import sk.realms.governance.net.GovNetwork.Action;
import sk.realms.governance.net.GovView;
import sk.realms.governance.world.GovSavedData;
import sk.realms.governance.world.GovService;

/**
 * GameTesty Governance G1. Štáty v testoch bez blokov ležia ďaleko od seba, aby sa ich územia neprekrývali; každý test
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

    private static void cleanup(GameTestHelper helper, State s) { GovService.realm(server(helper)).states.remove(s); }

    private static boolean place(GameTestHelper helper, ServerPlayer p, Block block, BlockPos at) {
        helper.setBlock(at.below(), Blocks.STONE);
        BlockPos floor = helper.absolutePos(at.below());
        BlockHitResult hit = new BlockHitResult(floor.getCenter().add(0, 0.5, 0), Direction.UP, floor, false);
        return new ItemStack(block).useOn(new UseOnContext(helper.getLevel(), p, InteractionHand.MAIN_HAND, new ItemStack(block), hit)).consumesAction();
    }

    // ------------------------------------------------------------------ testy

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
            helper.assertTrue(r.constitution.same(s.constitution) && r.constitution.headTitle.equals("Veľký dóža") && r.flag.code().equals(s.flag.code()), "Ústava alebo vlajka po načítaní nesedí");
            helper.assertTrue(r.judge != null && r.judge.name.equals(s.judge.name) && r.council.size() == s.council.size() && r.motions.size() == 1 && r.motions.getFirst().person != null, "Úrady alebo návrhy po načítaní nesedia");
            r.constitution.copy().clean();
        } catch (Exception e) {
            helper.fail("Načítanie zlyhalo: " + e);
            return;
        }
        cleanup(helper, s);
        helper.succeed();
    }
}
