package sk.realms.economy.core;

import java.util.Map;
import java.util.UUID;

import sk.realms.economy.core.company.CompanyRegistry;

/**
 * Celý ekonomický stav sveta (účtovná kniha, centrálna banka, denník udalostí). Bez závislosti na Minecrafte,
 * aby sa dal testovať v JUnit. V hre ho drží {@code EconomySavedData}.
 */
public final class EconomyState {
    public static final int SCHEMA_VERSION = 2;

    private final Ledger ledger;
    private final CentralBank centralBank;
    private final EventJournal events;
    private final CommercialBank cityBank;
    private final CompanyRegistry companies;
    private long lastProcessedDay;

    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, CommercialBank cityBank, long lastProcessedDay) {
        this(ledger, centralBank, events, cityBank, new CompanyRegistry(), lastProcessedDay);
    }

    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, CommercialBank cityBank,
                        CompanyRegistry companies, long lastProcessedDay) {
        this.ledger = ledger;
        this.centralBank = centralBank;
        this.events = events;
        this.cityBank = cityBank;
        this.companies = companies;
        this.lastProcessedDay = lastProcessedDay;
        cityBank.ensureAccounts(ledger, lastProcessedDay);
        companies.attach(ledger, events);
    }

    public static EconomyState fresh(int baseRateBps) {
        return fresh(baseRateBps, BankRules.DEFAULTS);
    }

    public static EconomyState fresh(int baseRateBps, BankRules rules) {
        return new EconomyState(new Ledger(), new CentralBank(baseRateBps), new EventJournal(), newCityBank(rules), 0);
    }

    /** Mestská banka nového sveta (alebo sveta z míľnika 1 bez bánk) s počiatočnou zásobou mincí v trezore. */
    public static CommercialBank newCityBank(BankRules rules) {
        CommercialBank bank = new CommercialBank(CommercialBank.CITY_BANK);
        bank.openVault(rules);
        return bank;
    }

    public Ledger ledger() { return ledger; }
    public CentralBank centralBank() { return centralBank; }
    public EventJournal events() { return events; }
    /** Fáza 1: jediná (NPC) banka, ktorá vedie účty hráčov. */
    public CommercialBank cityBank() { return cityBank; }
    public long lastProcessedDay() { return lastProcessedDay; }
    /** Register firiem (hráčske aj NPC firmy), {@link sk.realms.economy.api.CompanyApi}. */
    public CompanyRegistry companies() { return companies; }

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
        return advanceTo(currentDay, periodDays, BankRules.DEFAULTS);
    }

    public int advanceTo(long currentDay, int periodDays, BankRules rules) {
        int processed = 0;
        // Ochrana: mod pridaný do starého sveta alebo zmena času – nedobiehať stovky dní naraz.
        if (currentDay - lastProcessedDay > 1) lastProcessedDay = currentDay - 1;
        while (lastProcessedDay < currentDay) {
            lastProcessedDay++;
            centralBank.onNewDay(ledger, events, lastProcessedDay, periodDays);
            cityBank.onNewDay(ledger, events, rules, lastProcessedDay);
            companies.onNewDay(lastProcessedDay);
            processed++;
        }
        return processed;
    }
}
