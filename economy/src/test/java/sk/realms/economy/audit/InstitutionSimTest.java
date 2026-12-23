package sk.realms.economy.audit;

import org.junit.jupiter.api.Test;
import sk.realms.economy.audit.AuditWorld.Player;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.FundType;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ročný výsledok finančných firiem hráča pri predvolených nastaveniach (docs/economy/39). Herný rok = 56 dní. */
class InstitutionSimTest {
    static final int YEAR = 56, YEARS = 6;

    @Test
    void institutions() {
        StringBuilder out = new StringBuilder();
        for (long seed = 1; seed <= 4; seed++) {
            for (String kind : List.of("banka", "poistovna", "investicna")) {
                AuditWorld w = new AuditWorld(seed);
                Player p = w.player("majitel");
                w.run(8);
                long capital = switch (kind) { case "banka" -> 550_000; case "poistovna" -> 165_000; default -> 55_000; };
                w.grant(p.account(), capital + 1_000);
                CompanyType type = switch (kind) { case "banka" -> CompanyType.BANK; case "poistovna" -> CompanyType.INSURANCE; default -> CompanyType.INVESTMENT_COMPANY; };
                String co = w.found(p, "Firma " + kind, type, LegalForm.JOINT_STOCK, capital - (kind.equals("banka") ? 50_000 : kind.equals("poistovna") ? 15_000 : 5_000));
                if (kind.equals("investicna")) for (FundType t : FundType.values()) w.invest.createFund(w.investCtx(), p.id(), co, t);
                if (kind.equals("banka")) {
                    w.npc.playerBanks().getFirst().setNetwork(2, 4);
                    w.wire();
                }
                long start = w.wealth(p);
                List<String> bad = new ArrayList<>();
                StringBuilder years = new StringBuilder();
                long last = start;
                for (int y = 0; y < YEARS; y++) {
                    for (int d = 0; d < YEAR; d++) {
                        w.nextDay();
                        if (bad.isEmpty()) bad.addAll(w.violations());
                    }
                    long now = w.wealth(p);
                    years.append(String.format(" %+,d", now - last));
                    last = now;
                }
                assertTrue(bad.isEmpty(), bad.toString());
                long aum = 0;
                for (Fund f : w.invest.funds.values()) if (f.companyId.equals(co)) aum += f.assets();
                out.append(String.format("[ins] seed %d %s: vložené %,d, zisk po rokoch%s, spolu %.1f %% ročne%s%n", seed, kind, capital, years,
                        (last - start) * 100.0 / capital / YEARS, kind.equals("investicna") ? ", vo fondoch " + String.format("%,d", aum) : ""));
            }
        }
        System.out.println(out);
    }
}
