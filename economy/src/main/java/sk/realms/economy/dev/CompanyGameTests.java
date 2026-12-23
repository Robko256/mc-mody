package sk.realms.economy.dev;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.CompanyContent;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyStatus;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.menu.CompanyMenu;
import sk.realms.economy.menu.TerminalMenu;
import sk.realms.economy.net.CompanyRequest;
import sk.realms.economy.net.CompanySnapshot;
import sk.realms.economy.world.CompanyService;
import sk.realms.economy.world.EconomyService;

/** GameTesty míľnika Firmy: register cez reálny blok a menu, terminál firmy, mzdy a zatvorenie. */
public final class CompanyGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> FOUND =
            TESTS.register("company_found_register", () -> CompanyGameTests::foundRegister);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> TERMINAL =
            TESTS.register("company_terminal_revenue", () -> CompanyGameTests::terminalRevenue);
    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> WAGES =
            TESTS.register("company_wages_close", () -> CompanyGameTests::wagesAndClose);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> ACCOUNTANT =
            TESTS.register("company_accountant_recipes", () -> CompanyGameTests::accountantAndRecipes);

    private CompanyGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        return player;
    }

    private static EconomyState state(GameTestHelper helper) {
        return EconomyService.state(helper.getLevel().getServer());
    }

    /** Peniaze na účet hráča (nové peniaze ako pri výkupe), aby test nezávisel od výkupných cien. */
    private static void earn(ServerPlayer player, long amount) {
        EconomyService.state(player.level().getServer()).ledger().transfer(sk.realms.economy.core.TxType.BUYBACK,
                sk.realms.economy.core.Ledger.ISSUANCE, EconomyService.account(player).id(), amount, "", "", 0, 0);
    }

    private static CompanyMenu registry(GameTestHelper helper, ServerPlayer player, int id) {
        sk.realms.economy.content.CompanyRegistryBlock.placeAt(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), net.minecraft.core.Direction.NORTH);
        return new CompanyMenu(id, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
    }

    private static Company found(GameTestHelper helper, ServerPlayer owner, CompanyMenu menu, String name, long capital) {
        menu.handle(owner, new CompanyRequest(menu.containerId, CompanyRequest.FOUND, name, CompanyType.WORKSHOP.ordinal(),
                LegalForm.LLC.ordinal(), capital * 3));
        Company c = CompanyService.companiesOf(owner).stream().filter(x -> x.name().equals(name)).findFirst().orElse(null);
        helper.assertTrue(c != null, "Firma " + name + " nevznikla");
        return c;
    }

    /** Založenie cez blok: imanie a poplatok z účtu, dvojklik nič nezdvojí, cudzí hráč firmu neovláda. */
    static void foundRegister(GameTestHelper helper) {
        ServerPlayer owner = player(helper);
        ServerPlayer stranger = player(helper);
        earn(owner, 100_000);
        CompanyMenu menu = registry(helper, owner, 1);
        helper.assertTrue(menu.stillValid(owner), "Menu registra nie je platné");
        long before = EconomyService.account(owner).balance();
        Company c = found(helper, owner, menu, "Dielňa Test", 5_000);
        menu.handle(owner, new CompanyRequest(menu.containerId, CompanyRequest.FOUND, "Dielňa Test", CompanyType.WORKSHOP.ordinal(),
                LegalForm.LLC.ordinal(), 5_000));
        helper.assertTrue(CompanyService.companiesOf(owner).size() == 1, "Dvojklik založil druhú firmu");
        long fee = state(helper).companies().rules().registryFee();
        helper.assertTrue(EconomyService.account(owner).balance() == before - 15_000 - fee, "Z účtu odišla iná suma");
        helper.assertTrue(state(helper).ledger().balance(c.accountId()) == 15_000, "Imanie nie je na účte firmy");

        CompanySnapshot snap = menu.buildSnapshot(owner);
        helper.assertTrue(snap.detail() != null && snap.detail().id().equals(c.id()), "Karta firmy chýba po založení");
        menu.handle(owner, new CompanyRequest(menu.containerId, CompanyRequest.WITHDRAW, "", 0, 0, 2_000));
        helper.assertTrue(state(helper).ledger().balance(c.accountId()) == 13_000, "Výber z firmy nesedí");

        CompanyMenu foreign = new CompanyMenu(2, stranger.getInventory(), ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(BlockPos.ZERO)));
        foreign.handle(stranger, new CompanyRequest(2, CompanyRequest.SELECT, c.id(), 0, 0, 0));
        foreign.handle(stranger, new CompanyRequest(2, CompanyRequest.WITHDRAW, "", 0, 0, 1_000));
        helper.assertTrue(state(helper).ledger().balance(c.accountId()) == 13_000, "Cudzí hráč vybral peniaze firmy");
        helper.assertTrue(foreign.buildSnapshot(stranger).detail() == null, "Cudzí hráč vidí kartu firmy");
        helper.assertTrue(state(helper).ledger().checksum() == 0, "Kniha nesedí");
        helper.succeed();
    }

    /** Terminál firmy: poplatok platí firma, platba zákazníka je tržba firmy (nie hráča). */
    static void terminalRevenue(GameTestHelper helper) {
        ServerPlayer owner = player(helper);
        ServerPlayer customer = player(helper);
        earn(owner, 100_000);
        earn(customer, 1_000);
        CompanyMenu menu = registry(helper, owner, 1);
        Company c = found(helper, owner, menu, "Krčma Test", 5_000);
        menu.handle(owner, new CompanyRequest(1, CompanyRequest.TERMINAL, "", 0, 0, 0));
        TerminalData data = null;
        for (ItemStack stack : owner.getInventory().getNonEquipmentItems()) {
            if (stack.has(EconomyContent.TERMINAL_DATA.get())) data = stack.get(EconomyContent.TERMINAL_DATA.get());
        }
        helper.assertTrue(data != null, "Terminál firmy chýba");
        long fee = sk.realms.economy.config.EconomyConfig.bankRules().terminalFee();
        helper.assertTrue(state(helper).ledger().balance(c.accountId()) == 15_000 - fee, "Poplatok za terminál neplatila firma");

        helper.setBlock(new BlockPos(1, 0, 0), EconomyContent.BANK_COUNTER.get());
        new BankMenu(BankMenu.Mode.BRANCH, 2, customer.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 0, 0)))).clickMenuButton(customer, BankMenu.BUTTON_CARD);
        BlockPos rel = new BlockPos(0, 0, 1);
        helper.setBlock(rel, EconomyContent.PAYMENT_TERMINAL.get());
        PaymentTerminalBlockEntity be = helper.getBlockEntity(rel, PaymentTerminalBlockEntity.class);
        be.setData(data);
        ContainerLevelAccess access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(rel));
        helper.assertTrue(new TerminalMenu(3, owner.getInventory(), access).typedPrice(owner, 100), "Cena nenastavená");
        long ownerBalance = EconomyService.account(owner).balance();
        TerminalMenu pay = new TerminalMenu(4, customer.getInventory(), access);
        pay.buildSnapshot(customer);
        helper.assertTrue(pay.clickMenuButton(customer, TerminalMenu.BUTTON_PAY), "Platba zlyhala");
        long paymentFee = sk.realms.economy.config.EconomyConfig.bankRules().paymentFee(100);
        helper.assertTrue(state(helper).ledger().balance(c.accountId()) == 15_000 - fee + 100 - paymentFee, "Platba neprišla firme");
        helper.assertTrue(EconomyService.account(owner).balance() == ownerBalance, "Platba išla hráčovi namiesto firmy");
        long day = EconomyService.day(helper.getLevel().getServer());
        helper.assertTrue(state(helper).companies().currentPeriod(c.id(), day).revenue() == 100, "Tržba sa nezapísala do výsledku");
        helper.assertTrue(state(helper).ledger().checksum() == 0, "Kniha nesedí");
        helper.succeed();
    }

    /** Účtovník sa dá najať aj prepustiť, nepočíta sa medzi predavačov; nový hráč pozná recepty blokov. */
    static void accountantAndRecipes(GameTestHelper helper) {
        ServerPlayer owner = player(helper);
        earn(owner, 100_000);
        CompanyMenu menu = registry(helper, owner, 1);
        Company c = found(helper, owner, menu, "Uctovnik Test", 5_000);
        CompanyRequest toggle = new CompanyRequest(1, CompanyRequest.ACCOUNTANT, "", 0, 0, 0);
        menu.handle(owner, toggle);
        var companies = state(helper).companies();
        helper.assertTrue(companies.employees(c.id()).stream().anyMatch(sk.realms.economy.core.company.Employment::accountant), "Účtovník nenastúpil");
        helper.assertTrue(sk.realms.economy.commerce.ShopBook.workers(companies, c.id()) == 0, "Účtovník sa ráta ako predavač");
        menu.handle(owner, toggle);
        helper.assertTrue(companies.employees(c.id()).isEmpty(), "Účtovník neodišiel");
        sk.realms.economy.world.PlayerEvents.unlockRecipes(owner);
        var key = net.minecraft.resources.ResourceKey.create(Registries.RECIPE,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(RealmsEconomy.MODID, "central_bank_counter"));
        helper.assertTrue(owner.getRecipeBook().contains(key), "Recept pokladne CB nie je v knihe receptov");
        helper.succeed();
    }

    /** Mzdy každý deň z účtu firmy, výsledok za obdobie, zatvorenie vráti zostatok. */
    static void wagesAndClose(GameTestHelper helper) {
        ServerPlayer owner = player(helper);
        earn(owner, 300_000);
        CompanyMenu menu = registry(helper, owner, 1);
        Company c = found(helper, owner, menu, "Statok Test", 50_000);
        menu.handle(owner, new CompanyRequest(1, CompanyRequest.NPC_WORKERS, "", 3, 0, 240));
        helper.assertTrue(state(helper).companies().employees(c.id()).size() == 1, "NPC pracovníci nenastúpili");
        EconomyState state = state(helper);
        long start = state.lastProcessedDay();
        long household0 = state.ledger().balance(CompanyService.workersAccount(0));
        int period = state.companies().rules().periodDays();
        // Stav je spoločný pre všetky testy: iný test ho mohol posunúť pred deň servera, v ktorom firma vznikla.
        // Výplata preto príde v prvý spracovaný deň po uplynutí obdobia a pokrýva všetky dni od založenia.
        long payday = Math.max(start + 1, c.foundedDay() + period);
        for (long d = start + 1; d <= payday; d++) state.advanceTo(d, period);
        helper.assertTrue(state.ledger().balance(CompanyService.workersAccount(0)) - household0 == 720L * (payday - c.foundedDay()), "Mzdy NPC nesedia");
        helper.assertTrue(state.companies().lastReport(c.id()).isPresent(), "Výsledok za obdobie nevznikol");
        long rest = state.ledger().balance(c.accountId());
        long before = EconomyService.account(owner).balance();
        menu.handle(owner, new CompanyRequest(1, CompanyRequest.CLOSE, "", 0, 0, 0));
        helper.assertTrue(state.companies().company(c.id()).orElseThrow().status() == CompanyStatus.CLOSED, "Firma sa nezatvorila");
        helper.assertTrue(EconomyService.account(owner).balance() == before + rest, "Zostatok sa nevrátil vlastníkovi");
        helper.assertTrue(state.ledger().checksum() == 0, "Kniha nesedí");
        helper.succeed();
    }
}
