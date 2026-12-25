package sk.realms.economy.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import sk.realms.economy.core.CentralBank;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.net.HubSnapshot.Series;
import sk.realms.economy.npc.NpcEconomy;

/**
 * Vývoj trhu pre hlavné menu (docs/economy/51): rady hodnôt, ktoré hra už aj tak denne zapisuje (ceny tovaru, cenová hladina,
 * sadzba, inflácia, práca, akcie, fondy). Nič nepočíta navyše, len ich skladá do jedného zoznamu.
 */
public final class MarketTrend {
    /** Jednotky radu: eurá, percentá (bázické body), počet, cena tovaru za kus. */
    public static final int EURO = 0, PERCENT = 1, COUNT = 2, PRICE = 3;
    /** Skupiny: mesto, tovar, akcie, fondy. */
    public static final String CITY = "city", GOOD = "good", STOCK = "stock", FUND = "fund";

    private MarketTrend() {
    }

    public static List<Series> series(MinecraftServer server) {
        List<Series> out = new ArrayList<>();
        EconomyState state = EconomyService.state(server);
        CityMarket market = state.market();
        MarketRules rules = MarketService.rules();
        List<Long> basket = new ArrayList<>();
        int days = rules.goods().isEmpty() ? 0 : market.history(rules.goods().getFirst().id()).size();
        for (int back = days - 1; back >= 0; back--) basket.add(market.basketIndexBps(back));
        out.add(new Series(CITY, "prices", PERCENT, basket));
        List<Long> rate = new ArrayList<>(), inflation = new ArrayList<>();
        for (CentralBank.RateRecord r : state.centralBank().rateHistory()) {
            rate.add((long) r.rateBps());
            inflation.add(r.inflationBps());
        }
        out.add(new Series(CITY, "rate", PERCENT, rate));
        out.add(new Series(CITY, "inflation", PERCENT, inflation));
        List<Long> work = new ArrayList<>(), money = new ArrayList<>(), firms = new ArrayList<>(), food = new ArrayList<>(), housing = new ArrayList<>();
        for (NpcEconomy.DaySummary d : NpcService.city(server).history()) {
            work.add((long) d.employmentBps());
            money.add(d.householdMoney());
            firms.add((long) d.activeFirms());
            food.add(d.foodPrice());
            housing.add(d.housingPrice());
        }
        out.add(new Series(CITY, "work", PERCENT, work));
        out.add(new Series(CITY, "savings", EURO, money));
        out.add(new Series(CITY, "firms", COUNT, firms));
        out.add(new Series(CITY, "food", PRICE, food));
        out.add(new Series(CITY, "housing", PRICE, housing));
        for (MarketGood g : rules.goods()) {
            List<Long> mids = new ArrayList<>();
            for (CityMarket.DayStat st : market.history(g.id())) mids.add(st.mid());
            mids.add(market.mid(g.id(), rules));
            out.add(new Series(GOOD, g.id(), PRICE, mids));
        }
        InvestMarket invest = InvestService.market(server);
        for (Listing l : invest.listings.values()) out.add(new Series(STOCK, l.name, EURO, List.copyOf(l.history)));
        for (Fund f : invest.funds.values()) {
            String firm = f.companyId.isEmpty() ? "" : state.companies().company(f.companyId).map(sk.realms.economy.core.company.Company::name).orElse("");
            out.add(new Series(FUND, f.type.translationKey() + "|" + firm, EURO, List.copyOf(f.history)));
        }
        return out;
    }
}
