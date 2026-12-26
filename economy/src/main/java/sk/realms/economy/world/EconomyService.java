package sk.realms.economy.world;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.BanknoteItem;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.TxResult;

/**
 * Herné operácie s peniazmi na serveri (pokladňa CB; banka v {@link BankService}). Každá operácia najprv zapíše
 * transakciu do účtovnej knihy a až po úspechu zmení predmety – v jednom serverovom kroku, takže nevznikne
 * stav „mince aj zostatok“ ani „ani jedno“.
 */
public final class EconomyService {
    public static final long TICKS_PER_DAY = 24_000L;

    private EconomyService() {
    }

    /** Výsledok akcie pre hráča. {@code messageKey} je kľúč prekladu s jedným číselným parametrom. */
    public record Outcome(boolean ok, String messageKey, long amount, int units) {
        static Outcome fail(TxResult.Reject reason) {
            return new Outcome(false, reason.translationKey(), 0, 0);
        }
    }

    public static EconomyState state(MinecraftServer server) {
        return EconomySavedData.get(server).state();
    }

    /** Čas ekonomiky v tikoch: odohraný čas sveta a prespané noci ({@link EconomyClock}); /time ho neposúva a pri vypnutej hre stojí. */
    public static long time(MinecraftServer server) { return EconomyClock.time(server); }

    /** Ekonomický deň = {@link #time} / 24000. */
    public static long day(MinecraftServer server) {
        return time(server) / TICKS_PER_DAY;
    }

    public static Account account(ServerPlayer player) {
        return state(player.level().getServer()).playerAccount(player.getUUID(), player.getGameProfile().name(), day(player.level().getServer()));
    }

    public static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static BuybackRule ruleFor(ItemStack stack) {
        return EconomyConfig.buybackRules().get(itemId(stack));
    }

    public static long cashValue(ItemStack stack) {
        if (!(stack.getItem() instanceof BanknoteItem coin)) return 0;
        return Math.multiplyExact(coin.value(), (long) stack.getCount());
    }

    /** Vklad mincí v pobočke Mestskej banky (mince zaniknú, suma pribudne na účet). Odmietne mince, ktoré CB nevydala. */
    public static Outcome depositCoins(ServerPlayer player, ItemStack stack) {
        return BankService.depositAtBranch(player, stack);
    }

    /** Výber hotovosti v pobočke Mestskej banky (do hranice bez ohlásenia a zásoby trezoru). */
    public static Outcome withdraw(ServerPlayer player, long amount) {
        if (amount <= 0) return Outcome.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        return BankService.withdrawAtBranch(player, amount);
    }

    /** Výkup suroviny centrálnou bankou: nové peniaze na účet, zo stacku sa odoberie len vykúpené množstvo. */
    public static Outcome sell(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return Outcome.fail(TxResult.Reject.NOT_ACCEPTED);
        BuybackRule rule = ruleFor(stack);
        if (rule == null || rule.weeklyLimit() == 0) return Outcome.fail(TxResult.Reject.NOT_ACCEPTED);
        MinecraftServer server = player.level().getServer();
        EconomyState state = state(server);
        Account account = account(player);
        CentralBank.BuybackResult result = state.centralBank().buyback(state.ledger(), state.events(), rule,
                player.getUUID().toString(), account.id(), stack.getCount(), day(server), time(server),
                EconomyConfig.periodDays(), null);
        if (!result.ok()) return Outcome.fail(result.result().reason());
        stack.shrink(result.accepted());
        return new Outcome(true, "realms_economy.msg.sold", result.paid(), result.accepted());
    }

    /** Ponuka CB na predmet bez zmeny stavu (pre obrazovku). */
    public static CentralBank.Quote quote(ServerPlayer player, BuybackRule rule, int units) {
        MinecraftServer server = player.level().getServer();
        return state(server).centralBank().quote(rule, player.getUUID().toString(), units, day(server), EconomyConfig.periodDays());
    }

    /** Raz za tick: ak sa začal nový ekonomický deň, spracuje dennú (a 7-dňovú) dávku. */
    public static void tick(MinecraftServer server) {
        EconomyClock.tick(server);
        advance(server, day(server));
        InvestService.payouts(server);
        FinanceWorld.tick(server);
    }

    /** Denná dávka všetkých častí v pevnom poradí; volá sa každý tik, počíta len pri novom dni. */
    public static void advance(MinecraftServer server, long day) {
        EconomySavedData data = EconomySavedData.get(server);
        PowerService.wire(server);
        CommerceService.wire(server);
        CapitalService.wire(server);
        sk.realms.economy.api.Prestige.bind(data.state().companies()::company);
        if (server.getTickCount() % 20 == 0) data.state().companies().repool(day, time(server));
        boolean newDay = data.state().lastProcessedDay() < day;
        if (newDay) {
            data.state().companies().setRules(EconomyConfig.companyRules(NpcService.cityMoney(server)));
            data.state().advanceTo(day, EconomyConfig.periodDays(), EconomyConfig.bankRules(), EconomyConfig.marketRules(), EconomyConfig.rateRules());
            data.setDirty();
        }
        CommerceService.beforeFunds(server, day);
        InvestService.beforeTick(server, data.state());
        NpcService.tick(server, data, day);
        InvestService.tick(server, data, day);
        FinanceService.tick(server, day);
        CommerceService.tick(server, day);
        CommerceService.live(server, day);
        PowerService.tick(server, day);
        CapitalService.tick(server, day);
        CasinoService.tick(server, day);
        if (newDay) CompanyService.accountants(server, day);
        sk.realms.economy.mind.Minds.daily(server);
    }
}
