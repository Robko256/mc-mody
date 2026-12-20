package sk.realms.economy.core;

import java.util.Map;

/**
 * Evidovaná ekonomická udalosť – fakt so simulačným dátumom (herný deň), ktorý neskôr použije
 * nástenka, noviny a magazín (šablóny z herných dát, bez AI). Udalosť je vždy fakt, nikdy komentár či odhad.
 *
 * @param id       poradové číslo (rastie, nikdy sa neopakuje)
 * @param gameDay  herný deň (24000 tickov hrania)
 * @param type     typ, napr. {@code buyback}, {@code daily_summary}; kľúč šablóny {@code realms_economy.event.<type>}
 * @param subject  hlavný aktér (ID účtu) alebo prázdne
 * @param amount   hlavná suma v zlatých (0, ak nedáva zmysel)
 * @param data     doplnkové údaje pre šablónu (text → text)
 */
public record EconomicEvent(long id, long gameDay, String type, EventVisibility visibility, String subject, long amount, Map<String, String> data) {
    public EconomicEvent {
        subject = subject == null ? "" : subject;
        data = Map.copyOf(data);
    }
}
