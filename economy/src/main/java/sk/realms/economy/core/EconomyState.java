package sk.realms.economy.core;

import java.util.Map;
import java.util.UUID;

import sk.realms.economy.core.company.CompanyRegistry;

/**
 * Celý ekonomický stav sveta (účtovná kniha, centrálna banka, denník udalostí). Bez závislosti na Minecrafte,
 * aby sa dal testovať v JUnit. V hre ho drží {@code EconomySavedData}.
 */
public final class EconomyState {
    public static final int SCHEMA_VERSION = 5;

    private final Ledger ledger;
    private final CentralBank centralBank;
    private final EventJournal events;
    private final CommercialBank cityBank;
    private final CityMarket market;
    private final CompanyRegistry companies;
    private long lastProcessedDay;
    /** Banky hráčov (karty, terminály, trezor bankomatov), podľa ID banky. */
    private final Map<String, CommercialBank> playerBanks = new java.util.LinkedHashMap<>();
    /** V ktorej banke má hráč účet (UUID → ID banky); bez záznamu = Mestská banka. */
    private final Map<String, String> homeBanks = new java.util.LinkedHashMap<>();

    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, CommercialBank cityBank, long lastProcessedDay) {
        this(ledger, centralBank, events, cityBank, new CityMarket(), MarketRules.DEFAULTS, new CompanyRegistry(), lastProcessedDay);
    }

    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, CommercialBank cityBank,
                        CompanyRegistry companies, long lastProcessedDay) {
        this(ledger, centralBank, events, cityBank, new CityMarket(), MarketRules.DEFAULTS, companies, lastProcessedDay);
    }

    /** Míľnik 3: s mestským trhom (svet zo schémy 1–2 dostane nový trh so zásobou v rovnováhe) a registrom firiem. */
    public EconomyState(Ledger ledger, CentralBank centralBank, EventJournal events, CommercialBank cityBank, CityMarket market,
                        MarketRules marketRules, CompanyRegistry companies, long lastProcessedDay) {
        this.ledger = ledger;
        this.centralBank = centralBank;
        this.events = events;
        this.cityBank = cityBank;
        this.market = market;
        this.companies = companies;
        this.lastProcessedDay = lastProcessedDay;
        cityBank.ensureAccounts(ledger, lastProcessedDay);
        companies.attach(ledger, events);
        market.ensure(ledger, marketRules, lastProcessedDay);
    }

    public static EconomyState fresh(int baseRateBps) {
        return fresh(baseRateBps, BankRules.DEFAULTS);
    }

    public static EconomyState fresh(int baseRateBps, BankRules rules) {
        return fresh(baseRateBps, rules, MarketRules.DEFAULTS);
    }

    public static EconomyState fresh(int baseRateBps, BankRules rules, MarketRules marketRules) {
        return new EconomyState(new Ledger(), new CentralBank(baseRateBps), new EventJournal(), newCityBank(rules), new CityMarket(), marketRules, new CompanyRegistry(), 0);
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
    /** Fáza 1: mestský trh a trhovisko jediného mesta. */
    public CityMarket market() { return market; }

    /** Prostredie pre operáciu na trhu v danom čase. */
    public CityMarket.Ctx marketCtx(MarketRules rules, long day, long time) {
        return new CityMarket.Ctx(ledger, events, centralBank, rules, day, time);
    }
    public long lastProcessedDay() { return lastProcessedDay; }

    // ---------------------------------------------------------------- viac bánk (banka hráča)

    public Map<String, CommercialBank> playerBanks() { return java.util.Collections.unmodifiableMap(playerBanks); }
    public Map<String, String> homeBanks() { return java.util.Collections.unmodifiableMap(homeBanks); }

    /** Banka podľa ID (prázdne alebo {@code city} = Mestská banka); {@code null}, ak taká nie je. */
    public CommercialBank bank(String id) {
        if (id == null || id.isEmpty() || id.equals(cityBank.id())) return cityBank;
        return playerBanks.get(id);
    }

    /** Otvorí pobočkovú sieť banky hráča (raz); príjmy idú na účet firmy banky. */
    public CommercialBank openPlayerBank(String bankId, String accountId, BankRules rules) {
        return playerBanks.computeIfAbsent(bankId, id -> {
            CommercialBank b = new CommercialBank(id, accountId);
            b.openVault(rules);
            b.ensureAccounts(ledger, lastProcessedDay);
            return b;
        });
    }

    /** ID banky, v ktorej má hráč účet. */
    public String homeBankId(String player) {
        String id = homeBanks.get(player);
        return id == null || bank(id) == null ? cityBank.id() : id;
    }

    /** Hráč presunul účet do inej banky (staré karty prestanú platiť v novej sieti). */
    public void setHomeBank(String player, String bankId) {
        if (bankId == null || bankId.equals(cityBank.id())) homeBanks.remove(player);
        else homeBanks.put(player, bankId);
    }

    /** Hráči s účtom v banke a súčet ich zostatkov (vklady pre povinné rezervy). */
    public long clientDeposits(String bankId) {
        long sum = 0;
        for (Map.Entry<String, String> e : homeBanks.entrySet()) {
            if (!e.getValue().equals(bankId)) continue;
            try {
                sum += Math.max(0, ledger.balance(Ledger.playerAccountId(UUID.fromString(e.getKey()))));
            } catch (IllegalArgumentException ignored) {
                // poškodený záznam – nepočíta sa
            }
        }
        return sum;
    }

    public void restoreBanks(java.util.List<CommercialBank> banks, Map<String, String> homes) {
        playerBanks.clear();
        for (CommercialBank b : banks) playerBanks.put(b.id(), b);
        homeBanks.clear();
        homeBanks.putAll(homes);
    }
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
        return advanceTo(currentDay, periodDays, rules, MarketRules.DEFAULTS, RateRules.DEFAULTS);
    }

    public int advanceTo(long currentDay, int periodDays, BankRules rules, MarketRules marketRules, RateRules rateRules) {
        int processed = 0;
        // Ochrana: mod pridaný do starého sveta alebo zmena času – nedobiehať stovky dní naraz.
        if (currentDay - lastProcessedDay > 1) lastProcessedDay = currentDay - 1;
        while (lastProcessedDay < currentDay) {
            lastProcessedDay++;
            centralBank.onNewDay(ledger, events, lastProcessedDay, periodDays);
            cityBank.onNewDay(ledger, events, rules, lastProcessedDay);
            for (CommercialBank b : playerBanks.values()) b.onNewDay(ledger, events, rules, lastProcessedDay);
            market.ensure(ledger, marketRules, lastProcessedDay);
            market.onNewDay(marketCtx(marketRules, lastProcessedDay, 0), periodDays);
            // Sadzba CB podľa inflácie košíka cien mestského trhu (raz za obdobie).
            if (lastProcessedDay % Math.max(1, periodDays) == 0) {
                centralBank.reviewRate(events, lastProcessedDay, market.inflationBps(periodDays), rateRules);
            }
            companies.onNewDay(lastProcessedDay);
            processed++;
        }
        return processed;
    }
}
