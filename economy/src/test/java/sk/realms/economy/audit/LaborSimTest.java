package sk.realms.economy.audit;

import org.junit.jupiter.api.Test;
import sk.realms.economy.npc.Education;
import sk.realms.economy.npc.HouseholdClass;
import sk.realms.economy.npc.HouseholdGroup;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.Sector;

/** Trh práce bez hráčov: základná mzda, nezamestnanosť, ceny a triedy po rokoch (docs/economy/40). */
class LaborSimTest {
    @Test
    void laborMarketOverYears() {
        StringBuilder out = new StringBuilder();
        for (long seed = 1; seed <= 2; seed++) {
            AuditWorld w = new AuditWorld(seed);
            for (int d = 1; d <= 56 * 10; d++) {
                w.nextDay();
                if (d == 7 || d % 112 == 0) out.append(line(w, seed, d));
            }
        }
        System.out.println(out);
    }

    static String line(AuditWorld w, long seed, int d) {
        long money = 0;
        long[] byClass = new long[3];
        int[] homes = new int[3];
        for (HouseholdGroup g : w.npc.groups()) {
            long b = w.state.ledger().balance(g.accountId());
            money += b;
            byClass[g.householdClass().ordinal()] += b;
            homes[g.householdClass().ordinal()] += g.households();
        }
        int workers = 0, firms = 0;
        for (NpcFirm f : w.npc.firms()) if (f.active()) {
            workers += f.workers();
            firms++;
        }
        StringBuilder edu = new StringBuilder();
        for (Education e : Education.values()) edu.append(w.npc.households(e)).append('/').append(w.npc.unemploymentBps(e) / 100).append("% ");
        long[] inc = new long[4], sp = new long[4], ful = new long[4];
        int[] n = new int[4];
        for (HouseholdGroup g : w.npc.groups()) {
            int e = g.education().ordinal();
            inc[e] += g.income();
            sp[e] += g.spending();
            ful[e] += (long) g.fulfilledBps() * g.households();
            n[e] += g.households();
        }
        for (int e = 0; e < 4; e++) edu.append(String.format("| %d: +%d −%d %d%% ", e, inc[e] / Math.max(1, n[e]), sp[e] / Math.max(1, n[e]), ful[e] / Math.max(1, n[e]) / 100));
        long bankCash = 0, firmCash = 0, loans = 0;
        for (var b : w.npc.banks()) { bankCash += w.state.ledger().balance(b.accountId()); loans += w.npc.householdLoans(b.id()); }
        for (var f : w.npc.firms()) firmCash += Math.max(0, w.state.ledger().balance(f.accountId()));
        System.out.printf("[lab2] s%d d%4d banky %,d firmy %,d úvery domácností %,d peniaze spolu %,d%n", seed, d, bankCash, firmCash, loans, w.state.ledger().moneySupply());
        return String.format("[lab] s%d d%4d mzda %4d nezam %4.1f%% miesta %3d firmy %2d ceny %d/%d/%d/%d dom %,d (ch %d:%,d s %d:%,d b %d:%,d) mesto %,d vzdel %s%n",
                seed, d, w.npc.baseWageEuro(), w.npc.unemploymentBps() / 100.0, workers, firms,
                w.npc.sectorPrice(Sector.FOOD), w.npc.sectorPrice(Sector.MINING), w.npc.sectorPrice(Sector.CRAFTS), w.npc.sectorPrice(Sector.HOUSING),
                money, homes[0], byClass[0], homes[1], byClass[1], homes[2], byClass[2],
                w.state.ledger().balance(sk.realms.economy.core.company.CompanyRegistry.cityAccountId("city")), edu);
    }
}
