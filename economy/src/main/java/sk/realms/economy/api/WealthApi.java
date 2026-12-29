package sk.realms.economy.api;

import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.power.Valuation;
import sk.realms.economy.world.FinanceService;
import sk.realms.economy.world.PowerService;

/**
 * Majetok hráča a hodnota firiem pre iné mody (docs/economy/62): tie isté čísla, aké hráč vidí v okne Majetok. Volá sa na vlákne servera,
 * funguje aj pre hráča mimo hry. Výpočet prejde všetky firmy, preto ho volaj raz za herný deň alebo na požiadanie, nie každý tik.
 */
public final class WealthApi {
    private WealthApi() {
    }

    /** Čistý majetok hráča v €: peniaze, firmy, akcie, fondy a tovar po odpočítaní dlhov; hráč bez účtu má 0. */
    public static long worth(MinecraftServer server, UUID player) {
        return Valuation.of(FinanceService.ctx(server), state(server), Ledger.playerAccountId(player)).parts.total();
    }

    /** Hodnota firmy v € po odpočítaní jej dlhov; pri firme na burze cena celej firmy, nielen podielu majiteľa. Neznáma alebo zrušená má 0. */
    public static long company(MinecraftServer server, String companyId) {
        var c = FinanceService.ctx(server);
        var l = c.invest().listings.get(companyId);
        if (l != null) return l.price * sk.realms.economy.invest.Listing.SHARES / 100;
        return c.companies().company(companyId).filter(sk.realms.economy.core.company.Company::active).map(co -> Valuation.firm(c, state(server), co).value()).orElse(0L);
    }

    private static PowerState state(MinecraftServer server) { return PowerService.wired(server); }
}
