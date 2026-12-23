package sk.realms.economy.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import sk.realms.economy.capital.CapitalRules;

/** Nastavenia veľkých fondov, dlhov a auditu (súbor {@code serverconfig/realms_economy-fondy.toml}). */
public final class CapitalConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.LongValue EQUITY, HEDGE, INFRA, AUDIT;
    private static final ModConfigSpec.IntValue DAYS, RAISE, EARLY, RETURN, TRADE, AUDIT_DAYS, SEAL, BAILIFF, TRACE, FINE, NPC, EMISSION, LEND, BOOST;

    static {
        CapitalRules d = CapitalRules.DEFAULTS;
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("Veľké fondy").push("funds");
        EQUITY = b.comment("Najmenší vklad do private equity v eurách").defineInRange("equity_min", d.equityMin(), 1, 10_000_000L);
        HEDGE = b.comment("Najmenší vklad do hedge fondu v eurách").defineInRange("hedge_min", d.hedgeMin(), 1, 10_000_000L);
        INFRA = b.comment("Najmenší vklad do infraštruktúrneho fondu v eurách").defineInRange("infra_min", d.infraMin(), 1, 10_000_000L);
        DAYS = b.comment("Koľko herných dní trvá private equity fond").defineInRange("equity_days", d.equityDays(), 21, 365);
        RAISE = b.comment("Koľko prvých dní private equity prijíma vklady").defineInRange("equity_raise_days", d.raiseDays(), 1, 56);
        EARLY = b.comment("Poplatok za predčasný výber z private equity (stotiny %)").defineInRange("equity_early_fee_bps", d.earlyFeeBps(), 0, 9_000);
        RETURN = b.comment("Koľko % ceny stavby dostanú investori, kým mýto prejde mestu").defineInRange("infra_return_pct", d.infraReturnPct(), 100, 500);
        TRADE = b.comment("Dopravca a banka z predaja hedge fondu (stotiny %)").defineInRange("hedge_trade_fee_bps", d.tradeFeeBps(), 0, 5_000);
        NPC = b.comment("Ako veľmi domácnosti vkladajú do veľkých fondov a dlhopisov (10000 = bežne)").defineInRange("household_interest_bps", d.npcBps(), 0, 50_000);
        b.pop();
        b.comment("Emisie dlhopisov firiem a mesta").push("emissions");
        EMISSION = b.comment("Na koľko dní miezd si firma mesta raz za herný rok požičia dlhopisom (0 = emisie vypnuté)").defineInRange("firm_wage_days", d.emissionDays(), 0, 112);
        LEND = b.comment("Koľko % dlhopisovej časti majetku smú fondy požičať firmám a mestu").defineInRange("fund_lend_pct", d.lendPct(), 0, 90);
        BOOST = b.comment("O koľko % viac vyrobí firma, ktorá požičané peniaze investovala").defineInRange("firm_boost_pct", d.boostPct(), 0, 50);
        b.pop();
        b.comment("Exekútor, audítor a podvody").push("debts");
        SEAL = b.comment("Koľko dní má dlžník po zapečatení na zaplatenie").defineInRange("seal_days", d.sealDays(), 1, 13);
        BAILIFF = b.comment("Odmena exekútora z predaja zástavy (stotiny %)").defineInRange("bailiff_fee_bps", d.bailiffBps(), 0, 5_000);
        AUDIT = b.comment("Cena auditu v eurách").defineInRange("audit_fee", d.auditFee(), 0, 1_000_000L);
        AUDIT_DAYS = b.comment("Ako dlho známka od audítora platí").defineInRange("audit_days", d.auditDays(), 7, 365);
        TRACE = b.comment("Denná šanca na odhalenie podvodu na jeden bod stopy (stotiny %); stopy časom silnejú").defineInRange("trace_chance_bps", d.traceBps(), 0, 1_000);
        FINE = b.comment("Trest za odhalený podvod v % získanej výhody").defineInRange("fraud_fine_pct", d.finePct(), 0, 1_000);
        b.pop();
        SPEC = b.build();
    }

    private CapitalConfig() {
    }

    public static CapitalRules rules() { return rulesRaw().scaled(sk.realms.economy.core.PriceLevel.bps()); }

    private static CapitalRules rulesRaw() {
        if (!SPEC.isLoaded()) return CapitalRules.DEFAULTS;
        return new CapitalRules(EQUITY.get(), HEDGE.get(), INFRA.get(), DAYS.get(), RAISE.get(), EARLY.get(), RETURN.get(), TRADE.get(), AUDIT.get(), AUDIT_DAYS.get(),
                SEAL.get(), BAILIFF.get(), TRACE.get(), FINE.get(), NPC.get(), EMISSION.get(), LEND.get(), BOOST.get());
    }
}
