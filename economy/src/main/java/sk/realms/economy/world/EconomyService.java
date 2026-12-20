package sk.realms.economy.world;

import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import sk.realms.economy.config.EconomyConfig;
import sk.realms.economy.content.CoinItem;
import sk.realms.economy.content.EconomyContent;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.BuybackRule;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.Denomination;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.TxResult;

/**
 * Herné operácie s peniazmi na serveri (pokladňa CB, neskôr pobočky a bankomaty). Každá operácia najprv zapíše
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

    /** Ekonomický deň = odohraný čas sveta / 24000 (spánok ani /time ho neposúvajú; pri vypnutej hre stojí). */
    public static long day(MinecraftServer server) {
        return server.overworld().getGameTime() / TICKS_PER_DAY;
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

    public static long coinValue(ItemStack stack) {
        if (!(stack.getItem() instanceof CoinItem coin)) return 0;
        return Math.multiplyExact(coin.value(), (long) stack.getCount());
    }

    /** Vklad mincí: mince zaniknú, suma pribudne na účet. Odmietne mince, ktoré CB nevydala. */
    public static Outcome depositCoins(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof CoinItem)) return Outcome.fail(TxResult.Reject.NOT_ACCEPTED);
        MinecraftServer server = player.level().getServer();
        EconomyState state = state(server);
        Account account = account(player);
        long amount = coinValue(stack);
        TxResult result = state.centralBank().depositCash(state.ledger(), state.events(), account.id(), amount,
                day(server), server.overworld().getGameTime(), null);
        if (!result.ok()) return Outcome.fail(result.reason());
        stack.setCount(0);
        return new Outcome(true, "realms_economy.msg.deposited", amount, 0);
    }

    /** Výber hotovosti: suma odíde z účtu, hráč dostane mince (čo sa nezmestí, padne k nohám). */
    public static Outcome withdraw(ServerPlayer player, long amount) {
        if (amount <= 0) return Outcome.fail(TxResult.Reject.NON_POSITIVE_AMOUNT);
        MinecraftServer server = player.level().getServer();
        EconomyState state = state(server);
        Account account = account(player);
        TxResult result = state.centralBank().withdrawCash(state.ledger(), state.events(), account.id(), amount,
                day(server), server.overworld().getGameTime(), null);
        if (!result.ok()) return Outcome.fail(result.reason());
        for (Map.Entry<Denomination, Long> e : Denomination.breakdown(amount).entrySet()) {
            long count = e.getValue();
            while (count > 0) {
                int n = (int) Math.min(count, 64);
                player.getInventory().placeItemBackInInventory(new ItemStack(EconomyContent.coin(e.getKey()), n));
                count -= n;
            }
        }
        return new Outcome(true, "realms_economy.msg.withdrawn", amount, 0);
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
                player.getUUID().toString(), account.id(), stack.getCount(), day(server), server.overworld().getGameTime(),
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
        long day = day(server);
        EconomySavedData data = EconomySavedData.get(server);
        if (data.state().lastProcessedDay() < day) {
            data.state().advanceTo(day, EconomyConfig.periodDays());
            data.setDirty();
        }
    }
}
