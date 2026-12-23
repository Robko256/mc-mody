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
            for (String label : List.of("banka", "banka+", "poistovna", "investicna")) {
                // „banka+“ = dobre riadená banka
                String kind = label.replace("+", "");
                AuditWorld w = new AuditWorld(seed, 30_000);
                Player p = w.player("majitel");
                w.run(8);
                var r = sk.realms.economy.core.company.CompanyRules.DEFAULTS.scaled(30_000).forCity(w.ledger().householdMoney(), 1_200, 500, 300, 1_000);
                w.state.companies().setRules(r);
                long own = switch (kind) { case "banka" -> r.minCapitalFull(); case "poistovna" -> r.minCapitalInsurer(); default -> r.minCapitalInvestment(); };
                long fee = switch (kind) { case "banka" -> r.fullLicenseFee(); case "poistovna" -> r.insurerLicenseFee(); default -> r.investmentLicenseFee(); };
                long capital = own + fee + r.registryFee();
                w.grant(p.account(), capital + 3_000);
                CompanyType type = switch (kind) { case "banka" -> CompanyType.BANK; case "poistovna" -> CompanyType.INSURANCE; default -> CompanyType.INVESTMENT_COMPANY; };
                String co = w.found(p, "Firma " + kind, type, kind.equals("investicna") ? LegalForm.LLC : LegalForm.JOINT_STOCK, own);
                if (kind.equals("investicna")) for (FundType t : FundType.values()) w.invest.createFund(w.investCtx(), p.id(), co, t);
                if (kind.equals("banka")) {
                    if (label.endsWith("+")) {
                        // dobre riadená: dvojnásobná sieť, úver o 10 lacnejší než NPC banky, automat schvaľuje aj veľké úvery
                        w.npc.playerBanks().getFirst().setNetwork(4, 8);
                        w.npc.playerBanks().getFirst().setProducts(sk.realms.economy.npc.BankProducts.Template.BALANCED.products().with(4, 100).with(6, 1_000_000));
                    } else w.npc.playerBanks().getFirst().setNetwork(2, 4);
                    w.wire();
                }
                long start = w.wealth(p);
                List<String> bad = new ArrayList<>();
                StringBuilder years = new StringBuilder();
                String note = "";
                long[] bankResult = new long[1];
                long[] parts = new long[3];
                w.state.events().addListener(e -> {
                    if (!e.type().equals("player_bank_week")) return;
                    parts[0] += Long.parseLong(e.data().get("fees")); parts[1] += Long.parseLong(e.data().get("interest_earned")); parts[2] += Long.parseLong(e.data().get("interest_paid"));
                    bankResult[0] += Long.parseLong(e.data().get("fees")) + Long.parseLong(e.data().get("interest_earned")) - Long.parseLong(e.data().get("interest_paid"));
                });
                long last = start;
                for (int y = 0; y < YEARS; y++) {
                    for (int d = 0; d < YEAR; d++) {
                        w.nextDay();
                        if (kind.equals("banka") && d % 7 == 0) {
                            var b = w.npc.playerBanks().getFirst();
                            for (var req : List.copyOf(b.pending())) w.npc.approveLoan(w.ledger(), w.state.events(), w.npcRules, b.id(), req.firmId(), w.day);
                        }
                        if (bad.isEmpty()) bad.addAll(w.violations());
                    }
                    long now = w.wealth(p);
                    if (kind.equals("banka")) {
                        // výsledok banky: poplatky a úroky; rezervy za vklady klientov nie sú zisk
                        var b = w.npc.playerBanks().getFirst();
                        now = start + bankResult[0];
                        if (y == YEARS - 1) note = String.format(", poplatky %,d, úroky prijaté %,d, vyplatené %,d (za 6 rokov), vklady %,d, úvery %,d", parts[0], parts[1], parts[2], w.npc.allDeposits(w.ledger(), b.id()), w.npc.loans(w.ledger(), b.id()));
                    }
                    years.append(String.format(" %+,d", now - last));
                    last = now;
                }
                assertTrue(bad.isEmpty(), bad.toString());
                long aum = 0;
                for (Fund f : w.invest.funds.values()) if (f.companyId.equals(co)) aum += f.assets();
                out.append(String.format("[ins] seed %d %s: vložené %,d, zisk po rokoch%s, spolu %.1f %% ročne%s%n", seed, label, capital, years,
                        (last - start) * 100.0 / capital / YEARS, kind.equals("investicna") ? ", vo fondoch " + String.format("%,d", aum) + emissions(w, co) : note));
            }
        }
        System.out.println(out);
    }

    private static String emissions(AuditWorld w, String co) {
        var x = w.capital.desk.service(co);
        return String.format(", emisie %d za %,d, provízie %,d, meno %d, nesplatené %d", x.count, x.volume, x.earned, x.name, x.defaults);
    }
}
