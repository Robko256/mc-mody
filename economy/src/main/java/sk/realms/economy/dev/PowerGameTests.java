package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.api.WealthApi;
import sk.realms.economy.content.PanelBlock;
import sk.realms.economy.content.PowerContent;
import sk.realms.economy.content.PowerItems;
import sk.realms.economy.content.PowerPanel;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.menu.CommerceMenu;
import sk.realms.economy.menu.PowerMenu;
import sk.realms.economy.net.PowerRequest;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.PressBook;
import sk.realms.economy.power.Might;
import sk.realms.economy.power.MightBook;
import sk.realms.economy.power.SealBook;
import sk.realms.economy.world.CommerceService;
import sk.realms.economy.world.CompanyService;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.HubService;
import sk.realms.economy.world.MagnateVisits;
import sk.realms.economy.world.PowerSavedData;
import sk.realms.economy.world.PowerService;

/** GameTesty míľnika 4: bloky, vydavateľstvo a kúpa novín, pečať len pre operátora, návšteva magnáta a uloženie. */
public final class PowerGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS = DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> DROPS = TESTS.register("panel_blocks_drop_once", () -> PowerGameTests::drops);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ONE_DROP = TESTS.register("big_blocks_drop_once", () -> OneDrop::run);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> BLOCKS = TESTS.register("power_blocks", () -> PowerGameTests::blocks);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> PRESS = TESTS.register("power_press", () -> PowerGameTests::press);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SEAL = TESTS.register("power_seal", () -> PowerGameTests::seal);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> VISIT = TESTS.register("power_visit", () -> PowerGameTests::visit);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> SAVE = TESTS.register("power_save_reload", () -> PowerGameTests::saveReload);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WEALTH = TESTS.register("power_wealth", () -> PowerGameTests::wealth);

    private static final BlockPos AT = new BlockPos(1, 1, 1);

    private PowerGameTests() {
    }

    public static void register(IEventBus modBus) { TESTS.register(modBus); }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, long money) {
        ServerPlayer p = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(AT);
        p.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() - 2.5);
        String account = EconomyService.account(p).id();
        if (money > 0) eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, account, money)), "test", null, EconomyService.day(server(helper)), 0);
        return p;
    }

    private static MinecraftServer server(GameTestHelper helper) { return helper.getLevel().getServer(); }
    private static EconomyState eco(GameTestHelper helper) { return EconomyService.state(server(helper)); }
    private static PowerState state(GameTestHelper helper) { return PowerService.state(server(helper)); }
    private static void ledger(GameTestHelper helper) { helper.assertTrue(eco(helper).ledger().checksum() == 0, "Kniha musí sedieť"); }

    /** Majetok: okno z menu, rovnaké číslo pre iný mod, firma s cenou a bankovky pri sebe. */
    private static void wealth(GameTestHelper helper) {
        ServerPlayer p = player(helper, 90_000);
        long start = WealthApi.worth(server(helper), p.getUUID());
        helper.assertTrue(start >= 90_000, "Peniaze na účte sú majetok: " + start);
        helper.assertTrue(WealthApi.worth(server(helper), java.util.UUID.randomUUID()) == 0, "Neznámy hráč nemá nič");
        var r = CompanyService.open(p, "Oceňovaná", CompanyType.WORKSHOP, false, "wealth");
        helper.assertTrue(r != null && r.ok(), "Firma sa má otvoriť");
        eco(helper).companies().book(r.company().id()).profits.add(40_000L);
        p.getInventory().add(new net.minecraft.world.item.ItemStack(sk.realms.economy.content.EconomyContent.BANKNOTE_100.get(), 3));
        HubService.open(p, HubService.Target.WEALTH.ordinal(), "");
        if (!(p.containerMenu instanceof CommerceMenu m) || m.kind() != CommerceMenu.Kind.WEALTH) throw helper.assertionException("Okno Majetok sa neotvorilo");
        var w = CommerceService.view(p, m, null).wealth;
        helper.assertTrue(w.sheet.firms.size() == 1 && w.sheet.firms.getFirst().value() >= 10_000L * w.weeks, "Firma má cenu podľa zisku");
        helper.assertTrue(w.sheet.items.stream().anyMatch(i -> i.word().endsWith("item.notes") && i.value() == 300), "Bankovky pri sebe sa rátajú");
        helper.assertTrue(w.sheet.parts.total() == WealthApi.worth(server(helper), p.getUUID()), "Iný mod vidí to isté číslo");
        helper.assertTrue(WealthApi.company(server(helper), r.company().id()) == w.sheet.firms.getFirst().value(), "Aj cenu firmy");
        ledger(helper);
        helper.succeed();
    }

    private static void build(GameTestHelper helper, PanelBlock block) {
        BlockPos pos = helper.absolutePos(AT);
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, 0, 0), pos.offset(1, 4, 0))) helper.getLevel().setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
        PanelBlock.placeAt(helper.getLevel(), block, pos, Direction.NORTH);
    }

    private static PowerMenu open(GameTestHelper helper, ServerPlayer p, PowerMenu.Kind kind, String subject) {
        boolean block = kind != PowerMenu.Kind.SEAL && kind != PowerMenu.Kind.OFFER;
        PowerMenu.open(p, kind, block ? helper.getLevel() : null, block ? helper.absolutePos(AT) : null, subject);
        if (!(p.containerMenu instanceof PowerMenu menu)) throw helper.assertionException("Okno " + kind + " sa neotvorilo");
        return menu;
    }

    private static boolean act(PowerMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        menu.handle(p, new PowerRequest(menu.containerId, action, id, a, b, amount));
        return menu.lastOutcome() != null && menu.lastOutcome().ok();
    }

    private static void ok(GameTestHelper helper, PowerMenu menu, ServerPlayer p, int action, String id, int a, int b, long amount) {
        helper.assertTrue(act(menu, p, action, id, a, b, amount), "Akcia " + action + " má prejsť: " + (menu.lastOutcome() == null ? "null" : menu.lastOutcome().messageKey()));
    }

    private static Company found(GameTestHelper helper, ServerPlayer p, String name, CompanyType type) {
        // Imanie a zápis sú v násobkoch mzdy mesta (trojnásobok súm, na ktoré sú testy písané); rozdiel hráč dostane navyše.
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, EconomyService.account(p).id(),
                20_000 + eco(helper).companies().rules().registryFee() * 2 / 3)), "test", null, EconomyService.day(server(helper)), 0);
        var r = eco(helper).companies().found(new FoundingRequest(name + " " + p.getUUID().toString().substring(0, 6), type, LegalForm.SINGLE_MEMBER_LLC, OwnerKind.PLAYER, p.getUUID().toString(),
                EconomyService.account(p).id(), 30_000, "city", "city", "power-gt-" + name + p.getUUID()), EconomyService.day(server(helper)), 0);
        if (r.company() == null) throw helper.assertionException("Firma " + name + " nevznikla: " + r.refusal());
        return r.company();
    }

    /** Veľké bloky sa postavia celé a rozbitím jednej časti zmiznú. */
    private static void blocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(helper, 0);
        int x = 2;
        for (PowerPanel b : List.<PowerPanel>of(PowerContent.PRINTING_PRESS.get(), PowerContent.NEWS_STAND.get(), PowerContent.POSTER_BOARD.get(), PowerContent.DOVECOTE.get(), PowerContent.CHESS_TABLE.get())) {
            BlockPos o = helper.absolutePos(new BlockPos(x, 2, 44));
            PanelBlock.placeAt(level, b, o, Direction.SOUTH);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).is(b), b + " chýba časť " + i);
            BlockPos last = b.pos(o, Direction.SOUTH, b.parts() - 1);
            level.getBlockState(last).getBlock().playerWillDestroy(level, last, level.getBlockState(last), p);
            level.setBlock(last, Blocks.AIR.defaultBlockState(), 3);
            for (int i = 0; i < b.parts(); i++) helper.assertTrue(level.getBlockState(b.pos(o, Direction.SOUTH, i)).isAir(), b + " ostala časť " + i);
            x += 5;
        }
        helper.succeed();
    }

    /** Každý veľký blok sa pri rozbití v survivale vráti najviac raz (stánok s novinami padal osemkrát). */
    private static void drops(GameTestHelper helper) {
        // Padnutý predmet sa dá nájsť, až keď je kus sveta celý načítaný; to beží na pozadí.
        BlockPos at = helper.absolutePos(new BlockPos(6, 0, 6));
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) helper.getLevel().setChunkForced((at.getX() >> 4) + x, (at.getZ() >> 4) + z, true);
        helper.runAfterDelay(30, () -> dropOnce(helper));
    }

    private static void dropOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer p = player(helper, 0);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.NETHERITE_AXE));
        // Vysoko nad ostatnými skúškami: v bežnej výške susedí skúška trezora a v jeho miestnosti cudzí hráč nič nerozbije.
        // Vodorovne sa posunúť nedá, v nenačítanom kuse sveta by sa padnuté predmety nemuseli dať nájsť.
        BlockPos o = helper.absolutePos(new BlockPos(6, 150, 6));
        var area = new net.minecraft.world.phys.AABB(o).inflate(9);
        for (var block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (!(block instanceof PanelBlock b)) continue;
            for (BlockPos q : BlockPos.betweenClosed(o.offset(-5, -1, -5), o.offset(5, 6, 5))) level.setBlock(q, (q.getY() < o.getY() ? Blocks.STONE : Blocks.AIR).defaultBlockState(), 2 | 16 | 32);
            PanelBlock.placeAt(level, b, o, Direction.SOUTH);
            BlockPos last = b.pos(o, Direction.SOUTH, b.parts() - 1);
            helper.assertTrue(level.getBlockState(last).is(b), b + " sa nepostavil");
            p.setPos(o.getX() + 0.5, o.getY(), o.getZ() + 2.5);
            helper.assertTrue(p.gameMode.destroyBlock(last), b + " sa nedal rozbiť");
            int n = 0;
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
                n += item.getItem().getCount();
                item.discard();
            }
            helper.assertTrue(n <= 1 && (n == 1 || b != PowerContent.NEWS_STAND.get()), b + " zhodil kusov: " + n);
        }
        helper.succeed();
    }

    /** Vydavateľ otvorí lis a nastaví cenu, cudzí hráč nie; čitateľ si v stánku kúpi vydanie a peniaze prídu vydavateľstvu. */
    private static void press(GameTestHelper helper) {
        ServerPlayer a = player(helper, 30_000), b = player(helper, 100);
        Company co = found(helper, a, "Kuriér", CompanyType.PUBLISHER);
        build(helper, PowerContent.PRINTING_PRESS.get());
        PowerMenu mb = open(helper, b, PowerMenu.Kind.PRESS, "");
        helper.assertTrue(!act(mb, b, PowerRequest.OPEN_PRESS, co.id(), 0, 0, 0), "Cudzia firma sa nedá použiť");
        PowerMenu ma = open(helper, a, PowerMenu.Kind.PRESS, "");
        ok(helper, ma, a, PowerRequest.OPEN_PRESS, co.id(), 0, 0, 0);
        ok(helper, ma, a, PowerRequest.PRICE, "", 0, 0, 5);
        helper.assertTrue(!act(mb, b, PowerRequest.PRICE, "", 0, 0, 1), "Cenu mení len vydavateľ");
        PressBook book = state(helper).press;
        PressBook.Paper paper = book.paper(co.id());
        helper.assertTrue(paper != null && paper.price == 5, "Cena je 5 €");
        PressBook.Issue issue = new PressBook.Issue();
        issue.paper = co.id();
        issue.name = co.name();
        issue.no = 1;
        issue.head = book.add(EconomyService.day(server(helper)), "event.drought", "market", 3, "", 0, "i:minecraft:bread", "m:8", "m:6");
        paper.issues.add(issue);

        // Lis sa odstráni až po prečítaní vydania: stánok stojí na rovnakom mieste a patrí novinám.
        build(helper, PowerContent.NEWS_STAND.get());
        String stand = CommerceService.key(helper.getLevel(), helper.absolutePos(AT));
        paper.stands.add(stand);
        long firm = eco(helper).ledger().balance(co.accountId());
        PowerMenu read = open(helper, b, PowerMenu.Kind.READ, "");
        ok(helper, read, b, PowerRequest.BUY, "", 0, 0, 0);
        helper.assertTrue(EconomyService.account(b).balance() == 95 && eco(helper).ledger().balance(co.accountId()) == firm + 5, "Čitateľ zaplatí 5 € vydavateľstvu");
        var held = b.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(PowerContent.NEWSPAPER.get())).findFirst().orElse(null);
        helper.assertTrue(held != null, "Noviny majú byť v inventári");
        PressBook.Issue back = PowerItems.issue(held.getOrDefault(PowerContent.ISSUE.get(), ""));
        helper.assertTrue(back != null && back.no == 1 && back.head.type.equals("event.drought"), "Vydanie v ruke má rovnaký obsah");
        ledger(helper);
        book.papers.remove(co.id());
        helper.succeed();
    }

    /** Zasahovať smie len operátor; číslo sa zmení cez knihu a zápis v denníku sa dá vrátiť. */
    private static void seal(GameTestHelper helper) {
        ServerPlayer p = player(helper, 0);
        String treasury = sk.realms.economy.core.company.CompanyRegistry.cityAccountId("city");
        long was = eco(helper).ledger().balance(treasury);
        PowerMenu.open(p, PowerMenu.Kind.SEAL, null, null, "");
        helper.assertTrue(!(p.containerMenu instanceof PowerMenu), "Bežnému hráčovi sa pečať neotvorí");
        PowerMenu menu;
        server(helper).getPlayerList().op(p.nameAndId());
        try {
            menu = open(helper, p, PowerMenu.Kind.SEAL, "");
            ok(helper, menu, p, PowerRequest.MIGHT, "", Might.TREASURY.ordinal(), PowerRequest.flags(0, false), was + 777);
            helper.assertTrue(eco(helper).ledger().balance(treasury) == was + 777, "Pokladnica má o 777 € viac");
            ledger(helper);
            MightBook.Act act = state(helper).mights.log.getLast();
            helper.assertTrue(act.might == Might.TREASURY && act.amount == was + 777, "Zásah je v denníku");
            ok(helper, menu, p, PowerRequest.UNDO, "", 0, 0, act.id);
            helper.assertTrue(eco(helper).ledger().balance(treasury) == was, "Vrátenie obnoví pôvodné číslo");
            ledger(helper);
            String account = sk.realms.economy.core.Ledger.playerAccountId(p.getUUID());
            long had = eco(helper).ledger().balance(account);
            ok(helper, menu, p, PowerRequest.MIGHT, account, Might.RICH.ordinal(), PowerRequest.flags(0, true), 5_000);
            helper.assertTrue(eco(helper).ledger().balance(account) == had + 5_000, "Hráč má na účte o 5 000 € viac");
            ledger(helper);
            ok(helper, menu, p, PowerRequest.UNDO, "", 0, 0, state(helper).mights.log.getLast().id);
            helper.assertTrue(eco(helper).ledger().balance(account) == had, "Vrátenie obnoví účet hráča");
            ledger(helper);
        } finally {
            server(helper).getPlayerList().deop(p.nameAndId());
        }
        act(menu, p, PowerRequest.MIGHT, "", Might.TREASURY.ordinal(), 0, was + 5);
        helper.assertTrue(eco(helper).ledger().balance(treasury) == was, "Kto prestal byť operátorom, nič nezmení ani v otvorenom okne");
        helper.succeed();
    }

    /** Magnát príde s kočom, hovorí len s majiteľom firmy a po predaji odíde. */
    private static void visit(GameTestHelper helper) {
        ServerPlayer a = player(helper, 20_000), b = player(helper, 0);
        Company co = found(helper, a, "Pila", CompanyType.WORKSHOP);
        PowerState s = state(helper);
        MagnateBook.Magnate m = new MagnateBook.Magnate();
        m.id = "drozd";
        eco(helper).ledger().openAccount(m.account(), sk.realms.economy.core.AccountKind.HOUSEHOLD, "", "realms_economy.magnate.drozd", EconomyService.day(server(helper)));
        eco(helper).ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, m.account(), 50_000)), "test", null, EconomyService.day(server(helper)), 0);
        s.magnates.magnates.add(m);
        MagnateBook.Offer o = new MagnateBook.Offer();
        o.magnate = m.id;
        o.company = co.id();
        o.owner = a.getUUID().toString();
        o.price = 15_000;
        o.until = EconomyService.day(server(helper)) + 3;
        s.magnates.offers.add(o);
        MagnateVisits.spawn(helper.getLevel(), helper.absolutePos(new BlockPos(2, 30, 2)), 0, o);
        helper.assertTrue(MagnateVisits.cast(co.id()) == 18, "Koč, dva kone, koberec, magnát a dvaja strážcovia: " + MagnateVisits.cast(co.id()));
        MagnateVisits.talk(b, MagnateVisits.magnate(co.id()));
        helper.assertTrue(!(b.containerMenu instanceof PowerMenu), "Cudzí hráč ponuku nevidí");
        MagnateVisits.talk(a, MagnateVisits.magnate(co.id()));
        if (!(a.containerMenu instanceof PowerMenu menu) || menu.kind() != PowerMenu.Kind.OFFER) throw helper.assertionException("Ponuka sa neotvorila");
        long was = EconomyService.account(a).balance();
        ok(helper, menu, a, PowerRequest.ANSWER, co.id(), 1, 0, 0);
        helper.assertTrue(EconomyService.account(a).balance() == was + 15_000, "Majiteľ dostane 15 000 €");
        helper.assertTrue(!eco(helper).companies().company(co.id()).orElseThrow().owner().equals(a.getUUID().toString()), "Firma má nového majiteľa");
        helper.assertTrue(MagnateVisits.cast(co.id()) == 0, "Koč odišiel");
        ledger(helper);
        s.magnates.magnates.remove(m);
        helper.succeed();
    }

    private static void saveReload(GameTestHelper helper) {
        PowerState s = new PowerState();
        s.lastDay = 12;
        PressBook.Paper p = new PressBook.Paper();
        p.company = "x";
        p.price = 4;
        p.stands.add("a");
        s.press.papers.put("x", p);
        s.press.add(12, "event.drought", "market", 3, "good:minecraft:bread", -1, "i:minecraft:bread", "m:8", "m:6");
        SealBook.Pin pin = new SealBook.Pin();
        pin.mode = SealBook.LOCK;
        pin.until = Long.MAX_VALUE;
        pin.value = 18;
        s.seal.pins.put("price|minecraft:iron_ingot", pin);
        MagnateBook.Magnate m = new MagnateBook.Magnate();
        m.id = "kral";
        m.pact.put("hráč", 40L);
        s.magnates.magnates.add(m);
        var tag = PowerSavedData.TYPE.codec().encodeStart(NbtOps.INSTANCE, new PowerSavedData(s)).getOrThrow();
        helper.assertTrue(tag instanceof CompoundTag, "Uložené dáta majú byť NBT");
        PowerState back = PowerSavedData.TYPE.codec().parse(NbtOps.INSTANCE, tag).getOrThrow().state();
        helper.assertTrue(back.lastDay == 12 && back.press.papers.get("x").price == 4 && back.press.papers.get("x").stands.contains("a") && back.press.stories.size() == 1
                && back.seal.pins.get("price|minecraft:iron_ingot").until == Long.MAX_VALUE && back.magnates.get("kral").pact.get("hráč") == 40, "Stav sa má po načítaní zhodovať");
        helper.succeed();
    }
}
