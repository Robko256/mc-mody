package sk.realms.economy.invest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.Temperament;

/**
 * Domácnosti ako klienti fondov a maklérov (docs/economy/30). Raz za 7 dní stredná a bohatá vrstva upraví, koľko má
 * vo fondoch, a skupina zadá jeden pokyn na akcie. Druh fondu určuje povaha, konkrétnu spoločnosť výnos po poplatkoch.
 * Domácnosti nekupujú akcie hráčskych firiem, aby ich majiteľ mohol vždy stiahnuť z burzy.
 */
final class NpcInvestors {
    /** Časť majetku (peniaze + fondy), ktorú chce mať trieda vo fondoch. */
    private static final int[] CLASS_BPS = {4_000, 7_000, 9_000};
    /** Násobok podľa povahy: opatrný, chamtivý, verný, pohodlný. */
    private static final int[] TEMPERAMENT_BPS = {7_000, 14_000, 10_000, 8_000};
    /** Rozdelenie podľa druhu fondu (peňažný, dlhopisový, zmiešaný, akciový, realitný). */
    private static final int[][] TYPE_BPS = {
            {5_000, 5_000, 0, 0, 0},
            {0, 0, 3_000, 7_000, 0},
            {0, 4_000, 6_000, 0, 0},
            {3_000, 0, 2_000, 0, 5_000}};
    /** O koľko výnosu (bps za 28 dní) sa líšia ponuky, aby si jedna získala zhruba 2,7× viac klientov. */
    private static final double[] SENSITIVITY = {80, 40, 160, 100};
    /** Náskok známej Mestskej investičnej v rovnakých jednotkách. */
    private static final int[] CITY_TRUST = {30, 0, 50, 15};
    /** Za týždeň sa presunie najviac štvrtina rozdielu, v kríze cieľ klesne. */
    private static final int WEEKLY_STEP = 4;
    /** Dôvera, ktorú si fond spoločnosti vybuduje za TRACK_YEARS rokov bez straty (bps do skóre). */
    private static final double TRACK_BPS = 120, TRACK_YEARS = 3;
    private static final int CRISIS_BPS = 7_000;
    /** Pokyn na akcie: časť hotovosti skupiny; trhu ostane dosť akcií pre hráčov. */
    private static final int ORDER_BPS = 200;
    private static final long KEEP_AVAILABLE = 200;
    private static final long MARKET_MAX = 450;

    private NpcInvestors() {
    }

    static void week(InvestMarket market, InvestMarket.Ctx c, Random rnd) {
        market.npcBrokers.clear();
        Shock crisis = market.crisis(c.day());
        boolean bad = crisis != null && crisis.effectBps() < 0;
        for (HouseholdGroup g : c.npc().groups()) {
            if (CLASS_BPS[g.householdClass().ordinal()] == 0 || g.households() == 0) continue;
            invest(market, c, g, bad);
            order(market, c, g, rnd);
        }
    }

    private static void invest(InvestMarket market, InvestMarket.Ctx c, HouseholdGroup g, boolean bad) {
        String account = g.accountId();
        int t = g.temperament().ordinal();
        long wealth = c.ledger().balance(account);
        for (Fund f : market.funds.values()) wealth += f.value(account);
        double target = wealth * (CLASS_BPS[g.householdClass().ordinal()] / 10_000.0) * (TEMPERAMENT_BPS[t] / 10_000.0)
                * (c.rules().npcInvestBps() / 10_000.0) * (c.npc().literacyBps() / 10_000.0) * (bad ? CRISIS_BPS / 10_000.0 : 1);
        List<Fund> buy = new ArrayList<>();
        List<Long> amounts = new ArrayList<>();
        for (FundType type : FundType.values()) {
            List<Fund> offers = new ArrayList<>();
            List<Double> weights = new ArrayList<>();
            double sum = 0;
            for (Fund f : market.funds.values()) {
                if (f.type != type) continue;
                double w = market.managed(c, f) ? Math.exp(score(market, f, g.temperament()) / SENSITIVITY[t]) : 0;
                offers.add(f);
                weights.add(w);
                sum += w;
            }
            for (int i = 0; i < offers.size(); i++) {
                Fund f = offers.get(i);
                double want = sum == 0 ? 0 : target * TYPE_BPS[t][type.ordinal()] / 10_000.0 * weights.get(i) / sum;
                long have = f.value(account);
                // Malé odchýlky sa neriešia, inak by poplatky zjedli výnos.
                if (Math.abs(want - have) < want / 10) continue;
                long step = Math.round((want - have) / WEEKLY_STEP);
                if (step >= InvestMarket.MIN_INVEST) {
                    buy.add(f);
                    amounts.add(step);
                } else if (have > 0 && want < have) {
                    market.redeem(c, account, f.id, Math.max(InvestMarket.MIN_INVEST, -step));
                }
            }
        }
        for (int i = 0; i < buy.size(); i++) market.invest(c, account, buy.get(i).id, amounts.get(i));
    }

    /**
     * Očakávaný výnos pre klienta za 28 dní po poplatkoch (bps). Mladý fond nemá výsledky, preto sa zatiaľ posudzuje
     * podľa rovnakého fondu Mestskej investičnej a rozdielu v poplatku za správu.
     */
    static double score(InvestMarket market, Fund f, Temperament temperament) {
        Fund city = market.funds.get("city_" + f.type.key());
        double own = past(f);
        double peer = city == null || city == f ? own : past(city) + (city.manageBps - f.manageBps) * 28.0 / market.yearDays;
        double known = Math.min(1, f.history.size() / 28.0);
        double r = Math.max(-500, Math.min(500, known * own + (1 - known) * peer));
        double fees = (f.entryBps + f.exitBps) / 4.0 + Math.max(0, r) * f.perfBps / 10_000;
        // Meno sa buduje: fond spoločnosti, ktorý roky funguje a neprerába, získava dôveru nad rámec Mestskej investičnej.
        double track = f.companyId.isEmpty() ? CITY_TRUST[temperament.ordinal()] : own >= 0 ? TRACK_BPS * Math.min(1, f.history.size() / (TRACK_YEARS * (double) market.yearDays)) : 0;
        return r - fees + track;
    }

    private static double past(Fund f) {
        int n = f.history.size();
        if (n < 2) return 0;
        long from = f.history.get(Math.max(0, n - 29));
        return (f.nav - from) * 10_000.0 / from;
    }

    private static void order(InvestMarket market, InvestMarket.Ctx c, HouseholdGroup g, Random rnd) {
        int t = g.temperament().ordinal();
        List<String> brokers = market.activeBrokers(c);
        double[] weights = new double[brokers.size()];
        double sum = 0;
        for (int i = 0; i < weights.length; i++) {
            String b = brokers.get(i);
            // Poplatok sa platí pri každom pokyne, zákazník ho vníma dvojnásobne.
            sum += weights[i] = Math.exp((-2.0 * market.brokerBps(c.rules(), b) + (b.isEmpty() ? CITY_TRUST[t] : 0)) / SENSITIVITY[t]);
        }
        double pick = rnd.nextDouble() * sum;
        int i = 0;
        while (i < weights.length - 1 && (pick -= weights[i]) >= 0) i++;
        String broker = brokers.get(i);
        market.npcBrokers.put(g.accountId(), broker);

        boolean buy = rnd.nextBoolean();
        Listing best = null;
        double bestScore = 0;
        for (Listing l : market.listings.values()) {
            if (!l.npc || l.halted) continue;
            long free = market.shares(c, l, InvestMarket.MARKET_ACCOUNT);
            if (buy ? free <= sk.realms.economy.core.PriceLevel.live(KEEP_AVAILABLE) : free >= sk.realms.economy.core.PriceLevel.live(MARKET_MAX) || market.shares(c, l, g.accountId()) <= 0) continue;
            double s = switch (g.temperament()) {
                case GREEDY -> l.changeBps(7);
                case CAUTIOUS -> -Math.abs(l.changeBps(7));
                case LOYAL -> l.dividend * 10_000.0 / l.price;
                case COMFORT -> rnd.nextDouble();
            };
            if (!buy) s = -s;
            if (best == null || s > bestScore) {
                best = l;
                bestScore = s;
            }
        }
        if (best == null) return;
        long money = c.ledger().balance(g.accountId()) * ORDER_BPS / 10_000 * c.rules().npcInvestBps() / 10_000 * c.npc().literacyBps() / 10_000;
        long n = (long) Math.floor(money * 100.0 / best.price + rnd.nextDouble());
        long free = market.shares(c, best, InvestMarket.MARKET_ACCOUNT);
        n = Math.min(n, buy ? free - sk.realms.economy.core.PriceLevel.live(KEEP_AVAILABLE) : Math.min(sk.realms.economy.core.PriceLevel.live(MARKET_MAX) - free, market.shares(c, best, g.accountId())));
        if (n > 0) market.npcOrder(c, g.accountId(), best.id, buy, n, broker);
    }

    /** Koľko domácností skupiny má peniaze v tomto fonde: každá si vyberie jeden fond, podľa podielu na úsporách skupiny. */
    static int households(InvestMarket market, HouseholdGroup g, Fund f) {
        long mine = f.value(g.accountId());
        if (mine <= 0) return 0;
        long all = 0;
        for (Fund o : market.funds.values()) all += o.value(g.accountId());
        return (int) Math.max(1, Math.round(g.households() * (double) mine / all));
    }

}
