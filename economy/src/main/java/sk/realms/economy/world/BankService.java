package sk.realms.economy.world;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CardColor;
import sk.realms.economy.content.CardData;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.content.PaymentCardItem;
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
        return EconomyService.time(server(player));
    }

    /** Banka, v ktorej má hráč účet (Mestská banka alebo banka hráča). Karty a terminály platia len v jej sieti. */
    public static CommercialBank home(ServerPlayer player) {
        EconomyState state = state(player);
        CommercialBank bank = state.bank(state.homeBankId(player.getUUID().toString()));
        return bank == null ? home(player) : bank;
    }

    /** Pravidlá banky, v ktorej má hráč účet. */
    public static sk.realms.economy.core.BankRules rules(ServerPlayer player) { return rules(player.level().getServer(), home(player).id()); }

    /** Ceny služieb: Mestská banka podľa nastavení sveta, banka hráča podľa toho, čo si jej vlastník nastavil v Produktoch. */
    public static sk.realms.economy.core.BankRules rules(net.minecraft.server.MinecraftServer server, String bankId) {
        sk.realms.economy.core.BankRules base = EconomyConfig.bankRules();
        sk.realms.economy.npc.NpcBank b = NpcService.city(server).bank(bankId);
        if (b == null || !b.isPlayer()) return base;
        var s = b.products().service();
        long city = sk.realms.economy.npc.BankProducts.Service.CITY;
        return new sk.realms.economy.core.BankRules(s.cardFee() == city ? base.cardFee() : s.cardFee(), s.terminalFee() == city ? base.terminalFee() : s.terminalFee(),
                s.paymentFeeBps() == city ? base.paymentFeeBps() : s.paymentFeeBps(), s.atmLimit() == city ? base.atmDailyLimit() : s.atmLimit(),
                base.instantLimit(), base.vaultTarget(), base.orderDelayDays());
    }

    private static EconomyService.Outcome fail(TxResult.Reject reason) {
        return new EconomyService.Outcome(false, reason.translationKey(), 0, 0);
    }

    private static EconomyService.Outcome ok(String key, long amount) {
        return new EconomyService.Outcome(true, key, amount, 0);
    }

    /** Prvá karta banky hráča (kde má účet) v inventári (platná alebo nie). */
    public static @Nullable CardData findCard(ServerPlayer player) {
        CardData found = null;
        CommercialBank home = home(player);
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            CardData data = stack.get(EconomyContent.CARD_DATA.get());
            if (data == null || !data.bank().equals(home.id())) continue;
            if (home.cardValid(player.getUUID().toString(), data.number())) return data;
            if (found == null) found = data;
        }
        return found;
    }

    /** Vydá mince v čo najmenšom počte kusov; čo sa nezmestí do inventára, padne k nohám. */
    public static void giveCoins(ServerPlayer player, long amount) {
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
        if (card == null || !home(player).cardValid(player.getUUID().toString(), card.number())) {
            return fail(TxResult.Reject.CARD_INVALID);
        }
        return deposit(player, stack, "atm");
    }

    /** Od tejto sumy sa po výbere a vklade hneď uloží inventár aj kniha. */
    private static final long SAVE_FROM = 3_000;

    /**
     * Hotovosť je v inventári, peniaze v knihe: keby server spadol medzi dvoma uloženiami, vrátilo by sa len jedno z nich
     * a bankovky by vznikli dvakrát (audit N6). Zapisuje sa na pozadí, svet (chunky) sa neukladá.
     */
    private static void saveCash(ServerPlayer player, long amount) {
        if (amount < sk.realms.economy.core.PriceLevel.live(SAVE_FROM) || player.connection == null) return;
        saveNow(player.level().getServer());
    }

    static void saveNow(net.minecraft.server.MinecraftServer server) {
        server.getPlayerList().saveAll();
        server.getDataStorage().scheduleSave();
    }

    private static EconomyService.Outcome deposit(ServerPlayer player, ItemStack stack, String channel) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BanknoteItem)) return fail(TxResult.Reject.NOT_ACCEPTED);
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        long amount = EconomyService.cashValue(stack);
        CommercialBank.Result r = home(player).deposit(state.ledger(), state.events(), account.id(), amount, channel, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        stack.setCount(0);
        saveCash(player, amount);
        return ok("realms_economy.msg.deposited", amount);
    }

    /**
     * Vklad napísanej sumy: banka si vezme mince z inventára (od najväčších), a ak sa suma nedá zložiť presne,
     * vydá drobné. Do knihy ide len čistá suma, takže mince v obehu klesnú presne o vklad.
     */
    public static EconomyService.Outcome depositFromInventory(ServerPlayer player, long amount, boolean atm) {
        if (amount <= 0) return fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        if (atm) {
            CardData card = findCard(player);
            if (card == null || !home(player).cardValid(player.getUUID().toString(), card.number())) {
                return fail(TxResult.Reject.CARD_INVALID);
            }
        }
        Inventory inv = player.getInventory();
        Denomination[] byValue = Denomination.values().clone();
        java.util.Arrays.sort(byValue, (a, b) -> Long.compare(b.value(), a.value()));
        Map<Denomination, Long> have = new EnumMap<>(Denomination.class);
        long total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.getItem() instanceof BanknoteItem coin) {
                have.merge(coin.denomination(), (long) stack.getCount(), Long::sum);
                total = Math.addExact(total, EconomyService.cashValue(stack));
            }
        }
        if (total < amount) return fail(TxResult.Reject.NOT_ENOUGH_COINS);
        Map<Denomination, Long> take = new EnumMap<>(Denomination.class);
        long rest = amount;
        for (Denomination d : byValue) {
            long n = Math.min(have.getOrDefault(d, 0L), rest / d.value());
            if (n > 0) {
                take.put(d, n);
                rest -= n * d.value();
            }
        }
        long change = 0;
        if (rest > 0) {
            // Zostali len mince väčšie ako zvyšok – vezmi najmenšiu z nich a vráť drobné.
            for (int k = byValue.length - 1; k >= 0; k--) {
                Denomination d = byValue[k];
                if (have.getOrDefault(d, 0L) > take.getOrDefault(d, 0L) && d.value() >= rest) {
                    take.merge(d, 1L, Long::sum);
                    change = d.value() - rest;
                    rest = 0;
                    break;
                }
            }
            if (rest > 0) return fail(TxResult.Reject.NOT_ENOUGH_COINS);
        }
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = home(player).deposit(state.ledger(), state.events(), account.id(), amount, atm ? "atm" : "branch",
                day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        for (Map.Entry<Denomination, Long> e : take.entrySet()) {
            long left = e.getValue();
            for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
                ItemStack stack = inv.getItem(i);
                if (stack.getItem() instanceof BanknoteItem coin && coin.denomination() == e.getKey()) {
                    int n = (int) Math.min(left, stack.getCount());
                    stack.shrink(n);
                    left -= n;
                }
            }
        }
        if (change > 0) giveCoins(player, change);
        inv.setChanged();
        saveCash(player, amount);
        return ok("realms_economy.msg.deposited", amount);
    }

    public static EconomyService.Outcome withdrawAtBranch(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = home(player).withdrawAtBranch(state.ledger(), state.events(), rules(player),
                account.id(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        giveCoins(player, amount);
        saveCash(player, amount);
        return ok("realms_economy.msg.withdrawn", amount);
    }

    public static EconomyService.Outcome withdrawAtAtm(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        CardData card = findCard(player);
        if (card == null) return fail(TxResult.Reject.CARD_INVALID);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = home(player).withdrawAtAtm(state.ledger(), state.events(), rules(player),
                player.getUUID().toString(), account.id(), card.number(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        giveCoins(player, amount);
        saveCash(player, amount);
        return ok("realms_economy.msg.withdrawn", amount);
    }

    public static EconomyService.Outcome orderCash(ServerPlayer player, long amount) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        CommercialBank.Result r = home(player).orderCash(state.ledger(), state.events(), rules(player),
                player.getUUID().toString(), account.id(), amount, day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.order_placed", amount);
    }

    /** Vyzdvihne všetky pripravené ohlásené výbery. */
    public static EconomyService.Outcome collectOrders(ServerPlayer player) {
        EconomyState state = state(player);
        CommercialBank bank = home(player);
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
        List<CommercialBank.CashOrder> mine = home(player).ordersOf(owner);
        if (mine.isEmpty()) return fail(TxResult.Reject.NO_ORDER);
        CommercialBank.Result r = home(player).cancelOrder(state.ledger(), state.events(), owner, mine.getLast().id(), day(player), time(player));
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.order_cancelled", r.number());
    }

    // ---------------------------------------------------------------- karty a terminály

    public static EconomyService.Outcome issueCard(ServerPlayer player, CardColor color) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        String owner = player.getUUID().toString();
        int tier = tier(color);
        var credit = FinanceService.state(player.level().getServer()).credit;
        var refusal = credit.cardAllowed(account.id(), tier);
        if (refusal != sk.realms.economy.finance.Finance.Refusal.NONE) return new EconomyService.Outcome(false, refusal.translationKey(), 0, 0);
        long fee = cardFee(player, color);
        CommercialBank.Result r = home(player).issueCard(state.ledger(), state.events(), rules(player).withCardFee(fee),
                owner, account.id(), day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        credit.setCardTier(account.id(), tier);
        FinanceService.dirty(player.level().getServer());
        // Hráč má vždy len jednu kartu: staré kópie z tejto banky, ktoré má pri sebe, banka pri výmene stiahne.
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            CardData old = inv.getItem(i).get(EconomyContent.CARD_DATA.get());
            if (old != null && old.owner().equals(owner) && old.bank().equals(home(player).id())) inv.setItem(i, ItemStack.EMPTY);
        }
        ItemStack card = new ItemStack(EconomyContent.PAYMENT_CARD.get());
        PaymentCardItem.apply(card, new CardData(home(player).id(), owner, player.getGameProfile().name(), r.number(), color.id()));
        player.getInventory().placeItemBackInInventory(card);
        return ok("realms_economy.msg.card_issued", fee);
    }

    /** Zlatá a platinová karta sú kreditné (zadanie zakladateľa, docs/economy/48); ostatné farby sú len vzhľad. */
    public static int tier(CardColor color) {
        return color == CardColor.GOLD ? sk.realms.economy.finance.CreditBook.GOLD
                : color == CardColor.SILVER ? sk.realms.economy.finance.CreditBook.PLATINUM : sk.realms.economy.finance.CreditBook.DEBIT;
    }

    public static long cardFee(ServerPlayer player, CardColor color) {
        return rules(player).cardFee() * sk.realms.economy.finance.CreditBook.CARD_FEE_TIMES[tier(color)];
    }

    /** Čerpanie z rámca kreditnej karty na účet. Kartu treba mať pri sebe. */
    public static EconomyService.Outcome drawCredit(ServerPlayer player, long amount) {
        CardData card = findCard(player);
        if (card == null || !home(player).cardValid(player.getUUID().toString(), card.number())) return fail(TxResult.Reject.CARD_INVALID);
        MinecraftServer server = player.level().getServer();
        var c = FinanceService.ctx(server);
        var r = FinanceService.state(server).credit.cardDraw(c, EconomyService.account(player).id(), player.getUUID().toString(), home(player).id(), amount);
        if (!r.ok()) return new EconomyService.Outcome(false, r.refusal().translationKey(), 0, 0);
        FinanceService.dirty(server);
        return ok("realms_economy.msg.credit_drawn", amount);
    }

    /** Splátka dlhu na karte z účtu (0 = celý dlh). */
    public static EconomyService.Outcome repayCredit(ServerPlayer player, long amount) {
        MinecraftServer server = player.level().getServer();
        var c = FinanceService.ctx(server);
        var r = FinanceService.state(server).credit.cardRepay(c, EconomyService.account(player).id(), amount);
        if (!r.ok()) return new EconomyService.Outcome(false, r.refusal().translationKey(), 0, 0);
        FinanceService.dirty(server);
        return ok("realms_economy.msg.credit_repaid", r.amount());
    }

    /** Prefarbí platnú kartu hráča (len vzhľad, zadarmo). Vráti false, ak hráč pri sebe platnú kartu nemá. */
    public static boolean recolorCard(ServerPlayer player, CardColor color) {
        // Zmena medzi bežnou a kreditnou kartou nie je len farba: tú vydá banka za poplatok.
        if (tier(color) != FinanceService.state(player.level().getServer()).credit.cardTier(EconomyService.account(player).id())) return false;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            CardData data = stack.get(EconomyContent.CARD_DATA.get());
            if (data == null || !data.bank().equals(home(player).id())) continue;
            if (!home(player).cardValid(player.getUUID().toString(), data.number())) continue;
            PaymentCardItem.apply(stack, data.withColor(color));
            return true;
        }
        return false;
    }

    /** Terminál z prepážky je vylepšenie podniku, nie predmet. */
    public static EconomyService.Outcome buyTerminal(ServerPlayer player) { return CommerceService.terminal(player); }

    /** Terminál ako blok; ostal pre staré svety. */
    public static EconomyService.Outcome issueTerminal(ServerPlayer player) {
        EconomyState state = state(player);
        Account account = EconomyService.account(player);
        String owner = player.getUUID().toString();
        CommercialBank.Result r = home(player).issueTerminal(state.ledger(), state.events(), rules(player),
                owner, account.id(), day(player), time(player), null);
        if (!r.ok()) return fail(r.reason());
        player.getInventory().placeItemBackInInventory(terminalItem(new TerminalData(home(player).id(), r.number(), owner, player.getGameProfile().name())));
        return ok("realms_economy.msg.terminal_issued", rules(player).terminalFee());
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
        if (data == null) return fail(TxResult.Reject.TERMINAL_INVALID);
        EconomyState state = state(payer);
        CommercialBank bank = state.bank(data.bank());
        if (bank == null) return fail(TxResult.Reject.TERMINAL_INVALID);
        // Karta platí len v sieti svojej banky: zákazník musí mať účet v banke terminálu.
        if (!bank.id().equals(home(payer).id())) return fail(TxResult.Reject.CARD_INVALID);
        if (!data.owner().equals(bank.terminalOwner(data.id()))) return fail(TxResult.Reject.TERMINAL_INVALID);
        CardData card = findCard(payer);
        if (card == null) return fail(TxResult.Reject.CARD_INVALID);
        Account account = EconomyService.account(payer);
        // Terminál firmy: platba ide na účet firmy (tržba), inak na účet hráča – majiteľa terminálu.
        String merchantAccount = state.companies().terminalCompany(data.id())
                .map(sk.realms.economy.core.company.Company::accountId)
                .orElse(Ledger.playerAccountId(java.util.UUID.fromString(data.owner())));
        if (!state.ledger().hasAccount(merchantAccount)) {
            state.playerAccount(java.util.UUID.fromString(data.owner()), data.ownerName(), day(payer));
        }
        // Kreditná karta: čo na účte chýba, doplní rámec karty.
        var payRules = rules(payer.level().getServer(), bank.id());
        long need = terminal.price() - account.balance();
        if (need > 0 && terminal.price() == expectedPrice && bank.cardValid(payer.getUUID().toString(), card.number())
                && FinanceService.state(payer.level().getServer()).credit.cardTier(account.id()) > 0) {
            drawCredit(payer, need);
            account = EconomyService.account(payer);
        }
        CommercialBank.Result r = bank.pay(state.ledger(), state.events(), payRules, data.id(), terminal.price(), expectedPrice,
                payer.getUUID().toString(), account.id(), card.number(), merchantAccount, day(payer), time(payer), requestId);
        if (r.tx().status() == TxResult.Status.DUPLICATE) return ok("realms_economy.msg.paid", terminal.price());
        if (!r.ok()) return fail(r.reason());
        return ok("realms_economy.msg.paid", terminal.price());
    }
}
