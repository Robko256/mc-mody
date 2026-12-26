package sk.realms.economy.finance;

import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.npc.HouseholdGroup;

/** Uložený stav míľnika 2 (JSON). Peniaze tu nie sú, tie drží účtovná kniha. */
public final class FinanceState {
    public long seed = 1;
    public long lastDay = -1;
    public CreditBook credit = new CreditBook();
    public InsuranceBook insurance = new InsuranceBook();
    public HoldingBook holding = new HoldingBook();
    public TradeBook trade = new TradeBook();
    /** Páska a listy, ktoré treba zo sveta zložiť, keď sa ich miesto načíta ({@code dim|x|y|z}). */
    public java.util.List<String> cleanup = new java.util.ArrayList<>();

    /** Napojí register firiem: firma s dlhom sa nedá zatvoriť. */
    public void wire(sk.realms.economy.core.company.CompanyRegistry companies) {
        companies.setIndebted(id -> credit.debt(Company.accountId(id)) > 0 || debts != null && debts.applyAsLong(id) > 0);
    }

    /** Ďalšie dlhy firmy (dlhopisy). */
    private transient java.util.function.ToLongFunction<String> debts;

    public void setDebts(java.util.function.ToLongFunction<String> f) { debts = f; }

    /** Denná dávka po NPC ekonomike a burze. */
    public void onNewDay(Ctx c) {
        wire(c.companies());
        credit.onNewDay(c);
        insurance.settle(c, cleanup);
        holding.onNewDay(c, this);
        trade.onNewDay(c);
        if (c.day() % 7 == 0) recirculate(c);
        lastDay = c.day();
    }

    /** Zásoba, ktorú si trh burzy nechá na výkup akcií; zvyšok patrí domácnostiam. */
    static final long MARKET_RESERVE = 75_000;

    /**
     * Trh burzy drží akcie NPC firiem a dividendy z nich sa na jeho účte len hromadili, takže mesto pomaly chudobnelo
     * (24 000 € za 28 dní). Raz za 7 dní preto prebytok dostanú domácnosti podľa toho, koľko majú.
     */
    private static void recirculate(Ctx c) {
        long extra = c.ledger().balance(InvestMarket.MARKET_ACCOUNT) - sk.realms.economy.core.PriceLevel.live(MARKET_RESERVE);
        long money = c.npc().householdMoney(c.ledger());
        if (extra <= 0 || money <= 0) return;
        for (HouseholdGroup g : c.npc().groups()) {
            c.pay(TxType.DIVIDEND, InvestMarket.MARKET_ACCOUNT, g.accountId(), extra * Math.max(0, c.ledger().balance(g.accountId())) / money, "market");
        }
    }
}
