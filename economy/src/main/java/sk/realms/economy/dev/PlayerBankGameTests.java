package sk.realms.economy.dev;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import sk.realms.economy.RealmsEconomy;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PlayerBankAtmBlock;
import sk.realms.economy.content.PlayerBankBranchBlock;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyResult;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.menu.BankMenu;
import sk.realms.economy.net.AmountRequest;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.world.EconomyService;
import sk.realms.economy.world.PlayerBankService;

/**
 * GameTesty banky hráča (míľnik 4): založenie, pobočka a bankomat v sieti banky, presun účtu, karta tejto banky,
 * výber z jej bankomatu, cudzí bankomat odmietne, rozbitie bloku zmenší sieť. Kniha musí sedieť (súčet = 0).
 */
public final class PlayerBankGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
            DeferredRegister.create(Registries.TEST_FUNCTION, RealmsEconomy.MODID);

    public static final DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> NETWORK =
            TESTS.register("player_bank_network", () -> PlayerBankGameTests::network);

    private PlayerBankGameTests() {
    }

    public static void register(IEventBus modBus) {
        TESTS.register(modBus);
    }

    /** Hráč s peniazmi založí banku; vráti jej záznam v meste. */
    @SuppressWarnings("removal")
    static NpcBank foundBank(GameTestHelper helper, ServerPlayer player, String name) {
        EconomyState state = EconomyService.state(helper.getLevel().getServer());
        Account acc = EconomyService.account(player);
        long day = EconomyService.day(helper.getLevel().getServer());
        // Imanie banky sa odvíja od úspor domácností mesta, ktoré iné testy v spoločnom svete menia.
        long capital = Math.max(600_000, state.companies().rules().minCapitalFull());
        state.ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, acc.id(), capital + 100_000)), "test", null, day, 0);
        CompanyResult r = state.companies().found(new FoundingRequest(name, CompanyType.BANK, LegalForm.JOINT_STOCK, OwnerKind.PLAYER,
                player.getUUID().toString(), acc.id(), capital, "city", "city", "gt-" + name), day, 0);
        helper.assertTrue(r.ok(), "Založenie banky zlyhalo: " + r.refusal());
        NpcBank bank = PlayerBankService.ownedBy(player);
        helper.assertTrue(bank != null, "Banka sa nezaradila medzi banky mesta");
        return bank;
    }

    static void network(GameTestHelper helper) {
        @SuppressWarnings("removal") ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() + 0.5);
        EconomyState state = EconomyService.state(helper.getLevel().getServer());
        NpcBank bank = foundBank(helper, player, "Banka Test");

        BlockPos branch = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos atm = helper.absolutePos(new BlockPos(2, 1, 1));
        PlayerBankBranchBlock.placeAt(helper.getLevel(), branch, Direction.NORTH, bank.id(), bank.displayName());
        PlayerBankAtmBlock.placeAt(helper.getLevel(), atm, Direction.NORTH, bank.id(), bank.displayName());
        helper.assertTrue(bank.branches() == 1 && bank.atms() == 1 && bank.network() == 3, "Sieť banky: " + bank.network());

        // Pred presunom účtu bankomat banky hráča odmietne (účet je v Mestskej banke).
        BankMenu own = new BankMenu(BankMenu.Mode.ATM, 1, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), atm));
        own.setNetworkBank(bank.id());
        helper.assertTrue(own.stillValid(player), "Bankomat banky hráča nie je platné menu");
        own.typedAction(player, AmountRequest.WITHDRAW, 50);
        helper.assertTrue(own.buildSnapshot(player).messageKey().equals("realms_economy.msg.other_bank"), "Cudzí klient prešiel");

        long balance = EconomyService.account(player).balance();
        // Mestskú banku môžu iné skúšky v tom istom svete vybrať; rezervu za tento účet musí mať z čoho poslať.
        String cityBank = state.bank(state.homeBankId(player.getUUID().toString())).accountId();
        state.ledger().post(TxType.NPC_SEED, List.of(new Leg(Ledger.ISSUANCE, cityBank, balance)), "test", null, 0, 0);
        long reservesBefore = state.ledger().balance(bank.accountId());
        helper.assertTrue(PlayerBankService.moveAccount(player, bank.id()).ok(), "Presun účtu zlyhal");
        helper.assertTrue(state.homeBankId(player.getUUID().toString()).equals(bank.id()), "Domovská banka sa nezmenila");
        // S účtom prejde povinná rezerva (10 %), nie celý zostatok (audit Z3).
        helper.assertTrue(state.ledger().balance(bank.accountId()) == reservesBefore + balance / 10, "Rezervy neprišli s účtom");

        BankMenu counter = new BankMenu(BankMenu.Mode.BRANCH, 2, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), branch));
        counter.setNetworkBank(bank.id());
        helper.assertTrue(counter.stillValid(player), "Prepážka banky hráča nie je platné menu");
        counter.clickMenuButton(player, BankMenu.BUTTON_CARD);
        CardData card = null;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            CardData d = s.get(EconomyContent.CARD_DATA.get());
            if (d != null) card = d;
        }
        helper.assertTrue(card != null && card.bank().equals(bank.id()), "Karta banky hráča nevznikla");

        own.typedAction(player, AmountRequest.WITHDRAW, 50);
        long cash = 0;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) if (s.getItem() instanceof BanknoteItem) cash += EconomyService.cashValue(s);
        helper.assertTrue(cash == 50, "Výber z bankomatu banky hráča: " + cash);

        // Bankomat Mestskej banky kartu banky hráča neprijme.
        BlockPos cityAtm = helper.absolutePos(new BlockPos(3, 1, 1));
        sk.realms.economy.content.AtmBlock.placeAt(helper.getLevel(), cityAtm, Direction.NORTH);
        BankMenu city = new BankMenu(BankMenu.Mode.ATM, 3, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), cityAtm));
        city.typedAction(player, AmountRequest.WITHDRAW, 10);
        helper.assertTrue(city.buildSnapshot(player).messageKey().equals("realms_economy.msg.other_bank"), "Mestský bankomat prijal cudzieho klienta");

        helper.getLevel().setBlock(branch, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(bank.branches() == 0, "Odstránená pobočka sa nezapočítala");
        helper.assertTrue(state.ledger().checksum() == 0, "Účtovná kniha nesedí");
        helper.succeed();
    }
}
