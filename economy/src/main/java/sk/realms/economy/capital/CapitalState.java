package sk.realms.economy.capital;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.finance.Finance.Ctx;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.power.MagnateBook;
import sk.realms.economy.power.PowerState;

/** Uložený stav míľnika 5 (JSON): veľké fondy, dlhopisy, nebankovka, exekútor, audítor a stopy. Peniaze tu nie sú, tie drží účtovná kniha. */
public final class CapitalState {
    /** Odhalený podvod, o ktorom sa hráč ešte nedozvedel. */
    public record Found(String player, String company, String kind, long fine, long days, long day) {
    }

    public long seed = 1;
    public long lastDay = -1;
    public FundBook funds = new FundBook();
    public EquityBook equity = new EquityBook();
    public HedgeBook hedge = new HedgeBook();
    public InfraBook infra = new InfraBook();
    public BondBook bonds = new BondBook();
    public EmissionDesk desk = new EmissionDesk();
    public LenderBook lender = new LenderBook();
    public BailiffBook bailiffs = new BailiffBook();
    public AuditBook audits = new AuditBook();
    public TraceBook traces = new TraceBook();
    public List<Found> found = new ArrayList<>();

    private transient FinanceState finance;
    private transient MagnateBook magnates;

    public FinanceState finance() { return finance; }
    public MagnateBook magnates() { return magnates; }

    /** Napojí cesty na obchod medzi mestami, exekútora na úvery bánk a audit na holding (lacné, len odkazy). */
    public void wire(Supplier<Ctx> c, CapitalRules r, FinanceState f, PowerState power) {
        finance = f;
        magnates = power.magnates;
        power.setCapital(this);
        f.trade.setRoads(infra.roads(c, this));
        f.credit.setBailiff((ctx, l, from, got) -> bailiffs.bankSale(ctx, r, l, from, got));
        f.holding.setAudited(id -> audits.fresh(id, c.get().day()));
        Ctx now = c.get();
        f.credit.setAudited(account -> audits.loanPct(c.get().companies(), account, c.get().day()));
        if (now.invest() != null) now.invest().setTrust(id -> audits.sharePct(id, c.get().day()));
        now.npc().setBonds(bonds.port(c, this), r.boostPct(), r.emissionDays());
        f.setDebts(id -> bonds.debt(Company.accountId(id)));
    }

    /** Denná dávka po NPC ekonomike, burze, míľniku 2, predajniach a novinách. */
    public void onNewDay(Ctx c, CapitalRules r) {
        equity.onNewDay(c, this);
        hedge.onNewDay(c, r, this, finance.trade);
        infra.onNewDay(c, r, this);
        lender.onNewDay(c, r, this);
        bailiffs.onNewDay(c, r, this);
        bonds.onNewDay(c, r, this);
        audits.onNewDay(c, r, this);
        traces.onNewDay(c, r, this);
        funds.onNewDay(c, r, this);
        lastDay = c.day();
    }
}
