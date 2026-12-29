package sk.realms.economy.power;

import java.util.List;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.commerce.MarketEvents;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceState;

/** Uložený stav míľnika 4 (JSON): noviny, magnáti, postavenie a pečať. Peniaze tu nie sú, tie drží účtovná kniha. */
public final class PowerState {
    public long seed = 1;
    public long lastDay = -1;
    public PressBook press = new PressBook();
    public MagnateBook magnates = new MagnateBook();
    public StandingBook standing = new StandingBook();
    public SealBook seal = new SealBook();
    public MightBook mights = new MightBook();

    private transient CommerceState commerce;
    private transient FinanceState finance;
    private transient sk.realms.economy.capital.CapitalState capital;

    private transient Valuation.Outside outside = Valuation.Outside.NONE;

    /** Budovy, kasíno a pravidlá predajní pre ocenenie majetku. */
    public Valuation.Outside outside() { return outside == null ? Valuation.Outside.NONE : outside; }

    public void setOutside(Valuation.Outside o) { outside = o; }

    /** Veľké fondy a dlhy (míľnik 5); pečať mení aj ich čísla. */
    public sk.realms.economy.capital.CapitalState capital() { return capital; }

    public void setCapital(sk.realms.economy.capital.CapitalState c) { capital = c; }

    public FinanceState finance() { return finance; }
    public ShopBook shops() { return commerce.shops; }
    public MarketEvents events() { return commerce.events; }
    public List<MarketEvents.Event> marketEvents() { return commerce.events.events; }

    /** Napojí noviny, cenové vojny a pečať na ostatné systémy (lacné, len odkazy). */
    public void wire(Finance.Ctx c, CommerceState shops, FinanceState f) {
        commerce = shops;
        finance = f;
        shops.demand = (good, day) -> press.demand(good, day) * seal.demand(good);
        shops.shops.ads = press::sellAdvert;
        c.npc().setPriceCut(x -> magnates.wars.containsKey(x.id()) && magnates.wars.get(x.id()).until() >= c.day() ? magnates.wars.get(x.id()).cutBps() : 0);
        seal.live = mights.live(c.day());
        seal.apply(c, this);
    }

    /** Denná dávka po NPC ekonomike, burze, míľniku 2 a predajniach. */
    public void onNewDay(Finance.Ctx c, PowerRules r) {
        seal.onNewDay(c, r, this);
        mights.onNewDay(c, this);
        magnates.onNewDay(c, r, this);
        standing.onNewDay(c, this);
        press.onNewDay(c, r, this);
        lastDay = c.day();
    }

    /** Peniaze, ktoré pridal alebo vzal operátor; v knihe majú vlastný druh. */
    static void operatorMoney(Finance.Ctx c, String account, long delta) {
        if (delta > 0) c.pay(TxType.OPERATOR, Ledger.ISSUANCE, account, delta, "operator");
        else if (delta < 0) c.pay(TxType.OPERATOR, account, Ledger.ISSUANCE, Math.min(-delta, Math.max(0, c.ledger().balance(account))), "operator");
    }
}
