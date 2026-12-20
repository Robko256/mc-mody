package sk.realms.economy.world;

import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.CoinItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PaymentTerminalBlockEntity;
import sk.realms.economy.content.TerminalData;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.CommercialBank;
import sk.realms.economy.core.Denomination;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxResult;

/**
 * Herné operácie Mestskej banky (pobočka, bankomat, terminál). Ako pri pokladni CB: najprv transakcia v knihe,
 * predmety (mince, karta, terminál) sa vydajú alebo zničia až po úspechu – v jednom serverovom kroku.
 */
public final class BankService {
    private BankService() {
    }

    private static MinecraftServer server(ServerPlayer player) {
        return player.level().getServer();
    }

    private static EconomyState state(ServerPlayer player) {
        return EconomyService.state(server(player));
    }

    private static long day(ServerPlayer player) {
        return EconomyService.day(server(player));
    }

    private static long time(ServerPlayer player) {
        return server(player).overworld().getGameTime();
    }

    private static EconomyService.Outcome fail(TxResult.Reject reason) {
        return new EconomyService.Outcome(false, reason.translationKey(), 0, 0);
    }

    private static EconomyService.Outcome ok(String key, long amount) {
        return new EconomyService.Outcome(true, key, amount, 0);
    }

    /** Prvá karta Mestskej banky v inventári hráča (platná alebo nie). */
    public static @Nullable CardData findCard(ServerPlayer player) {
        CardData found = null;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            CardData data = stack.get(EconomyContent.CARD_DATA.get());
            if (data == null || !data.bank().equals(CommercialBank.CITY_BANK)) continue;
            if (state(player).cityBank().cardValid(player.getUUID().toString(), data.number())) return data;
            if (found == null) found = data;
        }
        return found;
    }

    /** Vydá mince v čo najmenšom počte kusov; čo sa nezmestí do inventára, padne k nohám. */
    static void giveCoins(ServerPlayer player, long amount) {
        for (Map.Entry<Denomination, Long> e : Denomination.breakdown(amount).entrySet()) {
            long count = e.getValue();
            while (count > 0) {
                int n = (int) Math.min(count, 64);
                player.getInventory().placeItemBackInInventory(new ItemStack(EconomyContent.coin(e.getKey()), n));
                count -= n;
            }
        }
    }

    // ---------------------------------------------------------------- hotovosť

    public static EconomyService.Outcome depositAtBranch(ServerPlayer player, ItemStack stack) {
        return deposit(player, stack, "branch");
    }

    /** Vklad do bankomatu: len s platnou kartou. */
    public static EconomyService.Outcome depositAtAtm(ServerPlayer player, ItemStack stack) {
        CardData card = findCard(player);
        if (card == null || !state(player).cityBank().cardValid(player.getUUID().toString(), card.number())) {
            return fail(TxResult.Reject.CARD_INVALID);
        }
        return deposit(player, stack, "atm");
    }

    private static EconomyService.Outcome deposit(ServerPlayer player, ItemStack stack, String channel) {
        if (stack.isEmpty() || !(stack.getItem() instanceof CoinItem)) return fail(TxResult.Reject.NOT_ACCEPTED);
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        long amount = EconomyService.coinValue(stack);
        CommercialBank.Result r = state.cityBank().deposit(state.ledger(), state.events(), account.id(), amount, channel, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        stack.setCount(0);
        return ok("realms_economy.msg.deposited", amount);
    }

    public static EconomyService.Outcome withdrawAtBranch(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = state.cityBank().withdrawAtBranch(state.ledger(), state.events(), EconomyConfig.bankRules(),
                account.id(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        giveCoins(player, amount);
        return ok("realms_economy.msg.withdrawn", amount);
    }

    public static EconomyService.Outcome withdrawAtAtm(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        CardData card = findCard(player);
        if (card == null) return fail(TxResult.Reject.CARD_INVALID);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = state.cityBank().withdrawAtAtm(state.ledger(), state.events(), EconomyConfig.bankRules(),
                player.getUUID().toString(), account.id(), card.number(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        giveCoins(player, amount);
        return ok("realms_economy.msg.withdrawn", amount);
    }

    public static EconomyService.Outcome orderCash(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = state.cityBank().orderCash(state.ledger(), state.events(), EconomyConfig.bankRules(),
                player.getUUID().toString(), account.id(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.order_placed", amount);
    }

    /** Vyzdvihne všetky pripravené ohlásené výbery. */
    public static EconomyService.Outcome collectOrders(ServerPlayer player) {
        EconomyState state = state(player);
        CommercialBank bank = state.cityBank();
        String owner = player.getUUID().toString();
        List<CommercialBank.CashOrder> mine = bank.ordersOf(owner);
        if (mine.isEmpty()) return fail(TxResult.Reject.NO_ORDER);
        long total = 0;
        for (CommercialBank.CashOrder order : mine) {
            CommercialBank.Result r = bank.collectOrder(state.ledger(), state.events(), owner, order.id(), day(player), time(player));
            if (r.ok()) {
                giveCoins(player, r.number());
                total += r.number();
            }
        }
        return total > 0 ? ok("realms_economy.msg.order_collected", total) : fail(TxResult.Reject.NOT_READY);
    }

    public static EconomyService.Outcome cancelLatestOrder(ServerPlayer player) {
        EconomyState state = state(player);
        String owner = player.getUUID().toString();
        List<CommercialBank.CashOrder> mine = state.cityBank().ordersOf(owner);
        if (mine.isEmpty()) return fail(TxResult.Reject.NO_ORDER);
        CommercialBank.Result r = state.cityBank().cancelOrder(state.ledger(), state.events(), owner, mine.getLast().id(), day(player), time(player));
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.order_cancelled", r.number());
    }

    // ---------------------------------------------------------------- karty a terminály

    public static EconomyService.Outcome issueCard(ServerPlayer player) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        String owner = player.getUUID().toString();
        CommercialBank.Result r = state.cityBank().issueCard(state.ledger(), state.events(), EconomyConfig.bankRules(),
                owner, account.id(), day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        ItemStack card = new ItemStack(EconomyContent.PAYMENT_CARD.get());
        card.set(EconomyContent.CARD_DATA.get(), new CardData(CommercialBank.CITY_BANK, owner, player.getGameProfile().name(), r.number()));
        player.getInventory().placeItemBackInInventory(card);
        return ok("realms_economy.msg.card_issued", EconomyConfig.bankRules().cardFee());
    }

    public static EconomyService.Outcome issueTerminal(ServerPlayer player) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        String owner = player.getUUID().toString();
        CommercialBank.Result r = state.cityBank().issueTerminal(state.ledger(), state.events(), EconomyConfig.bankRules(),
                owner, account.id(), day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        player.getInventory().placeItemBackInInventory(terminalItem(new TerminalData(CommercialBank.CITY_BANK, r.number(), owner, player.getGameProfile().name())));
        return ok("realms_economy.msg.terminal_issued", EconomyConfig.bankRules().terminalFee());
    }

    public static ItemStack terminalItem(TerminalData data) {
        ItemStack stack = new ItemStack(EconomyContent.PAYMENT_TERMINAL_ITEM.get());
        stack.set(EconomyContent.TERMINAL_DATA.get(), data);
        return stack;
    }

    /**
     * Platba kartou na termináli. {@code expectedPrice} je cena, ktorú server naposledy ukázal zákazníkovi.
     * {@code requestId} chráni pred dvojitým zapísaním (dvojklik).
     */
    public static EconomyService.Outcome pay(ServerPlayer payer, PaymentTerminalBlockEntity terminal, long expectedPrice, String requestId) {
        TerminalData data = terminal.data();
        if (data == null || !data.bank().equals(CommercialBank.CITY_BANK)) return fail(TxResult.Reject.TERMINAL_INVALID);
        EconomyState state = state(payer);
        CommercialBank bank = state.cityBank();
        if (!data.owner().equals(bank.terminalOwner(data.id()))) return fail(TxResult.Reject.TERMINAL_INVALID);
        CardData card = findCard(payer);
        if (card == null) return fail(TxResult.Reject.CARD_INVALID);
        Account account = EconomyService.account(payer);
        String merchantAccount = Ledger.playerAccountId(java.util.UUID.fromString(data.owner()));
        if (!state.ledger().hasAccount(merchantAccount)) {
            state.playerAccount(java.util.UUID.fromString(data.owner()), data.ownerName(), day(payer));
        }
        CommercialBank.Result r = bank.pay(state.ledger(), state.events(), EconomyConfig.bankRules(), data.id(), terminal.price(), expectedPrice,
                payer.getUUID().toString(), account.id(), card.number(), merchantAccount, day(payer), time(payer), requestId);
        if (r.tx().status() == TxResult.Status.DUPLICATE) return ok("realms_economy.msg.paid", terminal.price());
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.paid", terminal.price());
    }
}
