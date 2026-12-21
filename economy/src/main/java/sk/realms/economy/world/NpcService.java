package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.net.CitySnapshot;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcBank;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.config.NpcConfig;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.npc.NpcEconomy;

/** Denná dávka NPC ekonomiky na serveri: raz za herný deň, po dennej dávke centrálnej a Mestskej banky. */
public final class NpcService {
    private NpcService() {
    }

    public static NpcEconomy city(MinecraftServer server) {
        return NpcSavedData.get(server).state().city();
    }

    static void tick(MinecraftServer server, EconomySavedData economy, long day) {
        if (!NpcConfig.enabled()) return;
        NpcSavedData npc = NpcSavedData.get(server);
        NpcEconomy city = npc.state().city();
        if (city.lastProcessedDay() >= day) return;
        EconomyState state = economy.state();
        PlayerBankService.wire(state, city, NpcConfig.rules(), day);
        city.advanceTo(state.ledger(), state.events(), state.centralBank(), NpcConfig.rules(), day);
        npc.setDirty();
        economy.setDirty();
    }

    /** Verejný prehľad mesta pre obrazovku (len čísla, ktoré by videl obyvateľ alebo investor). */
    public static CitySnapshot snapshot(MinecraftServer server) {
        NpcEconomy city = city(server);
        Ledger ledger = EconomyService.state(server).ledger();
        List<CitySnapshot.Day> history = new ArrayList<>();
        for (NpcEconomy.DaySummary d : city.history()) {
            history.add(new CitySnapshot.Day(d.day(), d.employmentBps(), d.householdMoney(), d.fulfilledBps()));
        }
        List<CitySnapshot.ClassRow> classes = new ArrayList<>();
        for (HouseholdClass c : HouseholdClass.values()) {
            int households = 0, employed = 0;
            long money = 0, spending = 0, income = 0, fulfilled = 0;
            for (HouseholdGroup g : city.groupsOf(c)) {
                households += g.households();
                employed += g.employed();
                money += ledger.balance(g.accountId());
                spending += g.spending();
                income += g.income();
                fulfilled += (long) g.fulfilledBps() * g.households();
            }
            classes.add(new CitySnapshot.ClassRow(households, employed, money, spending, income,
                    households == 0 ? 0 : (int) (fulfilled / households)));
        }
        long total = 0;
        for (NpcBank b : city.banks()) total += city.deposits(ledger, b.id());
        List<CitySnapshot.BankRow> banks = new ArrayList<>();
        for (NpcBank b : city.banks()) {
            long deposits = city.deposits(ledger, b.id());
            banks.add(new CitySnapshot.BankRow(b.nameKey(), deposits, total == 0 ? 0 : (int) (deposits * 10_000 / total),
                    b.depositRateBps(), b.network(), b.reputation(), ledger.balance(b.accountId())));
        }
        List<CitySnapshot.FirmRow> firms = new ArrayList<>();
        int founded = 0, bankrupt = 0;
        for (NpcFirm f : city.firms()) {
            if (!f.founding()) founded++;
            if (!f.active()) {
                bankrupt++;
                continue;
            }
            NpcBank b = city.bank(f.bankId());
            firms.add(new CitySnapshot.FirmRow(f.nameKey(), f.nameArg(), f.sector().ordinal(), f.style().ordinal(), f.workers(),
                    f.priceCenti(), f.lastWeekProfit(), f.lastWeekRevenue(), b == null ? "" : b.nameKey(), f.founding()));
        }
        return new CitySnapshot(city.lastProcessedDay(), history, classes, banks, firms, founded, bankrupt);
    }
}
