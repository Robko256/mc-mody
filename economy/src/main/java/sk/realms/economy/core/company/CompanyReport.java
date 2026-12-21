package sk.realms.economy.core.company;

import java.util.List;
import java.util.Locale;

/**
 * Výsledok hospodárenia firmy za obdobie (predvolene 7 herných dní, 10). Podklad pre kartu „Výsledok firmy“
 * (3–5 čísel, graf, jedna veta vysvetlenia) a pre NPC firmy, burzu a banku hráča (bonita klienta).
 *
 * @param fromDay      prvý deň obdobia
 * @param toDay        posledný deň obdobia (vrátane)
 * @param revenue      tržby
 * @param wages        mzdy
 * @param costs        ostatné náklady
 * @param ownerNet     vklady vlastníka mínus výbery vlastníka (nie je súčasť zisku)
 * @param balanceEnd   zostatok účtu na konci obdobia
 * @param dailyProfit  zisk po dňoch (graf), najstarší prvý
 * @param headcount    počet zamestnancov na konci obdobia
 * @param unpaidWages  mzdy, ktoré firma pre nedostatok peňazí nezaplatila
 * @param verdict      kľúč vety vysvetlenia
 */
public record CompanyReport(String companyId, long fromDay, long toDay, long revenue, long wages, long costs,
                            long ownerNet, long balanceEnd, List<Long> dailyProfit, int headcount, long unpaidWages,
                            Verdict verdict) {
    public CompanyReport {
        dailyProfit = List.copyOf(dailyProfit);
    }

    /** Zisk (strata, ak je záporný) = tržby − mzdy − náklady. */
    public long profit() {
        return revenue - wages - costs;
    }

    /** Marža v bázických bodoch z tržieb (0, ak tržby nie sú). */
    public int marginBps() {
        return revenue <= 0 ? 0 : (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, profit() * 10_000 / revenue));
    }

    /** Veta vysvetlenia na karte. Kľúč prekladu: {@code realms_economy.company.verdict.<name lowercase>}. */
    public enum Verdict {
        /** Firma za obdobie nemala žiadne tržby ani náklady. */
        NO_ACTIVITY,
        /** Firma nezaplatila všetky mzdy – hrozí odchod ľudí a krach. */
        UNPAID_WAGES,
        /** Strata, ktorú zostatok ešte dlho neunesie (menej ako 2 obdobia). */
        LOSS_DANGER,
        /** Strata, zostatok ju zatiaľ unesie. */
        LOSS,
        /** Zisk, ale mzdy zjedia väčšinu tržieb. */
        PROFIT_THIN,
        /** Zdravý zisk. */
        PROFIT;

        public String translationKey() {
            return "realms_economy.company.verdict." + name().toLowerCase(Locale.ROOT);
        }
    }
}
