package sk.realms.economy.core;

import java.util.Map;
import java.util.UUID;

/**
 * Celý ekonomický stav sveta (účtovná kniha, centrálna banka, denník udalostí). Bez závislosti na Minecrafte,
 * aby sa dal testovať v JUnit. V hre ho drží {@code EconomySavedData}.
 */
public final class EconomyState {
    public static final int SCHEMA_VERSION = 1;

    private final Ledger ledger;
    private final CentralBank centralBank;
    private final EventJournal events;
    private long lastProcessedDay;

    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, long lastProcessedDay) {
        this.ledger = ledger;
        this.centralBank = centralBank;
        this.events = events;
        this.lastProcessedDay = lastProcessedDay;
    }

    public static EconomyState fresh(int baseRateBps) {
        return new EconomyState(new Ledger(), new CentralBank(baseRateBps), new EventJournal(), 0);
    }

    public Ledger ledger() { return ledger; }
    public CentralBank centralBank() { return centralBank; }
    public EventJournal events() { return events; }
    public long lastProcessedDay() { return lastProcessedDay; }

    /** Vráti účet hráča; pri prvom použití ho otvorí (jeden hráč = jeden účet, nikdy duplicitný). */
    public Account playerAccount(UUID player, String name, long day) {
        String id = Ledger.playerAccountId(player);
        boolean existed = ledger.hasAccount(id);
        Account account = ledger.openAccount(id, AccountKind.PLAYER, player.toString(), name, day);
        if (!existed) events.record(day, "account_opened", EventVisibility.PRIVATE, id, 0, Map.of("kind", "player"));
        return account;
    }

    /**
     * Posunie ekonomický čas na {@code currentDay}. Spracuje každý nový deň práve raz; pri vypnutej hre
     * herný čas nebeží, takže sa nič nedobieha.
     *
     * @return počet spracovaných dní
     */
    public int advanceTo(long currentDay, int periodDays) {
        int processed = 0;
        // Ochrana: mod pridaný do starého sveta alebo zmena času – nedobiehať stovky dní naraz.
        if (currentDay - lastProcessedDay > 1) lastProcessedDay = currentDay - 1;
        while (lastProcessedDay < currentDay) {
            lastProcessedDay++;
            centralBank.onNewDay(ledger, events, lastProcessedDay, periodDays);
            processed++;
        }
        return processed;
    }
}
