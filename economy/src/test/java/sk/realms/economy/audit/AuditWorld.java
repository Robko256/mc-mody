package sk.realms.economy.audit;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import sk.realms.economy.capital.CapitalRules;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.commerce.CommerceRules;
import sk.realms.economy.commerce.CommerceState;
import sk.realms.economy.core.Account;
import sk.realms.economy.core.BankRules;
import sk.realms.economy.core.CityMarket;
import sk.realms.economy.core.EconomyState;
import sk.realms.economy.core.Ledger;
import sk.realms.economy.core.MarketRules;
import sk.realms.economy.core.RateRules;
import sk.realms.economy.core.Tuning;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.FoundingRequest;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.core.company.OwnerKind;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.finance.FinanceRules;
import sk.realms.economy.finance.FinanceState;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.InvestRules;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcEconomy;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.npc.NpcRules;
import sk.realms.economy.power.PowerRules;
import sk.realms.economy.power.PowerState;
import sk.realms.economy.world.PlayerBankService;

/**
 * Celá Economy bez Minecraftu v jednej účtovnej knihe, v rovnakom poradí dennej dávky ako {@code EconomyService.advance}.
 * Spoločný základ auditových testov: náhodné operácie, zneužitia, dlhá simulácia a meranie výkonu.
 */
public final class AuditWorld {
    public EconomyState state = EconomyState.fresh(300);
    public NpcEconomy npc = NpcEconomy.create(NpcRules.defaults());
    public final NpcRules npcRules = NpcRules.defaults();
    public InvestMarket invest = new InvestMarket();
    public FinanceState finance = new FinanceState();
    public CommerceState commerce = new CommerceState();
    public PowerState power = new PowerState();
    public CapitalState capital = new CapitalState();
    /** Cenová hladina sveta pre pevné sumy (10 000 = sumy z pravidiel bez prepočtu; hra začína na 30 000). */
    public final int level;
    public final CapitalRules capitalRules;
    public final CommerceRules commerceRules;
    public Random random;
    public long day;

    public record Player(String id, String name, String account) {
    }

    public final List<Player> players = new ArrayList<>();

    public AuditWorld(long seed) { this(seed, 10_000); }

    public AuditWorld(long seed, int level) {
        this.level = level;
        capitalRules = CapitalRules.DEFAULTS.scaled(level);
        commerceRules = CommerceRules.DEFAULTS.scaled(level);
        state.companies().setRules(sk.realms.economy.core.company.CompanyRules.DEFAULTS.scaled(level));
        Tuning.clear();
        random = new Random(seed);
        attach();
    }

    /** Svet po „reštarte servera“: všetko prejde cez tie isté kodeky ako pri uložení sveta. */
    public static AuditWorld reloaded(AuditWorld w, long seed) {
        AuditWorld n = new AuditWorld(seed, w);
        return n;
    }

    private static <T> T trip(com.mojang.serialization.Codec<T> codec, T value) {
        var json = codec.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, value).getOrThrow();
        return codec.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
    }

    private AuditWorld(long seed, AuditWorld w) {
        level = w.level;
        capitalRules = w.capitalRules;
        commerceRules = w.commerceRules;
        random = new Random(seed);
        state = trip(sk.realms.economy.world.EconomyCodecs.STATE, w.state);
        npc = trip(sk.realms.economy.world.NpcCodecs.CITY, w.npc);
        invest = trip(sk.realms.economy.world.InvestSavedData.STATE, w.invest);
        finance = trip(sk.realms.economy.world.FinanceSavedData.STATE, w.finance);
        commerce = trip(sk.realms.economy.world.CommerceSavedData.STATE, w.commerce);
        power = trip(sk.realms.economy.world.PowerSavedData.STATE, w.power);
        capital = trip(sk.realms.economy.world.CapitalSavedData.STATE, w.capital);
        state.companies().setRules(w.state.companies().rules());
        day = w.day;
        players.addAll(w.players);
        attach();
    }

    private void attach() {
        npc.setRegistry(state.companies());
        state.companies().setListed(invest.listings::containsKey);
        state.companies().setListedMaxWage(sk.realms.economy.invest.InvestRules.DEFAULTS.scaled(level).listedMaxWage());
        finance.wire(state.companies());
        InvestMarket.ensureAccounts(state.ledger(), 0);
        state.ledger().addListener(tx -> {
            for (var leg : tx.legs()) {
                boolean out = source(leg.from()), in = source(leg.to());
                if (out == in) continue;
                String key = tx.type().name() + " " + (out ? leg.from() : leg.to()).replaceAll("bank:[^:]*:credit", "bank:*:credit");
                flows.merge(key, out ? leg.amount() : -leg.amount(), Long::sum);
            }
        });
    }

    /** Čisté peniaze, ktoré do ekonomiky pritiekli (+) alebo z nej zanikli (−), podľa typu transakcie a zdroja. */
    public final Map<String, Long> flows = new java.util.TreeMap<>();

    private boolean source(String account) {
        Account a = state.ledger().account(account);
        return a != null && a.mayGoNegative();
    }

    public String flowReport() {
        StringBuilder sb = new StringBuilder();
        flows.forEach((k, v) -> { if (v != 0) sb.append(String.format("%n  %-48s %,14d", k, v)); });
        return sb.toString();
    }

    public Ledger ledger() { return state.ledger(); }

    public Player player(String name) {
        UUID id = new UUID(0x1000 + players.size(), name.hashCode());
        Player p = new Player(id.toString(), name, state.playerAccount(id, name, day).id());
        players.add(p);
        return p;
    }

    public MarketRules marketRules() { return Tuning.market(MarketRules.DEFAULTS.scaled(level)); }

    public InvestMarket.Ctx investCtx() {
        return new InvestMarket.Ctx(ledger(), state.events(), state.companies(), npc, InvestRules.DEFAULTS.scaled(level), state.centralBank().baseRateBps(),
                state.market().fundInflationBps(7), day);
    }

    public Finance.Ctx ctx() {
        return new Finance.Ctx(state, npc, npcRules, invest, investCtx(), marketRules(), FinanceRules.DEFAULTS.scaled(level), random, day);
    }

    public CityMarket.Ctx marketCtx() { return state.marketCtx(marketRules(), day, day * 24_000L); }

    public void wire() {
        PlayerBankService.wire(state, npc, npcRules, day);
        power.wire(ctx(), commerce, finance);
        commerce.wire(this::ctx, commerceRules, state, npc);
        capital.wire(this::ctx, capitalRules, finance, power);
    }

    /** Jeden herný deň všetkých častí. */
    /** Čas jednotlivých častí dennej dávky v nanosekundách (pre meranie výkonu). */
    public final long[] phase = new long[7];
    public static final String[] PHASES = {"jadro+trh", "NPC", "burza", "financie", "obchod", "moc", "kapitál"};

    public void nextDay() {
        day++;
        wire();
        long t = System.nanoTime();
        state.advanceTo(day, 7, BankRules.DEFAULTS.scaled(level), marketRules(), RateRules.DEFAULTS);
        t = lap(0, t);
        npc.onNewDay(ledger(), state.events(), state.centralBank(), npcRules, day);
        t = lap(1, t);
        invest.onNewDay(investCtx());
        invest.payDue(investCtx(), day * 24_000L + InvestMarket.PAYOUT_TICKS);
        t = lap(2, t);
        finance.onNewDay(ctx());
        t = lap(3, t);
        commerce.onNewDay(ctx(), commerceRules);
        t = lap(4, t);
        power.onNewDay(ctx(), PowerRules.DEFAULTS.scaled(level));
        t = lap(5, t);
        capital.onNewDay(ctx(), capitalRules);
        lap(6, t);
    }

    private long lap(int i, long since) {
        long now = System.nanoTime();
        phase[i] += now - since;
        return now;
    }

    public void run(int days) { for (int i = 0; i < days; i++) nextDay(); }

    /** Peniaze z ničoho pre test (ako výkup CB). */
    public void grant(String account, long amount) { ledger().transfer(TxType.BUYBACK, Ledger.ISSUANCE, account, amount, "audit", null, day, 0); }

    public long balance(String account) { return ledger().balance(account); }

    public String found(Player p, String name, CompanyType type, LegalForm form, long capital) {
        var r = state.companies().found(new FoundingRequest(name, type, form, OwnerKind.PLAYER, p.id(), p.account(), capital, "city", "city", null), day, 0);
        if (!r.ok()) throw new IllegalStateException(name + ": " + r.refusal());
        wire();
        return r.company().id();
    }

    /** Všetko, čo hráč vlastní v peniazoch: účet, firmy, fondy, akcie v dnešnej cene. Tovar sa neráta. */
    public long wealth(Player p) {
        long sum = balance(p.account());
        for (var co : state.companies().ownedBy(OwnerKind.PLAYER, p.id())) {
            if (co.active()) sum += balance(co.accountId()) + sk.realms.economy.invest.BranchBook.owned(invest, co.id());
        }
        for (var f : invest.funds.values()) sum += f.value(p.account());
        for (Listing l : invest.listings.values()) sum += invest.shares(investCtx(), l, p.account()) * l.price / 100;
        return sum;
    }

    // ---------------------------------------------------------------- invarianty

    /** Vráti zoznam porušených pravidiel (prázdny = v poriadku). */
    public List<String> violations() {
        List<String> out = new ArrayList<>();
        Ledger l = ledger();
        if (l.checksum() != 0) out.add("súčet knihy = " + l.checksum());
        for (Account a : l.accounts()) if (a.balance() < 0 && !a.mayGoNegative()) out.add("záporný účet " + a.id() + " = " + a.balance());
        if (l.balance(CityMarket.ESCROW) != state.market().escrowOwed()) {
            out.add("zábezpeka trhu: účet " + l.balance(CityMarket.ESCROW) + " ≠ objednávky " + state.market().escrowOwed());
        }
        for (var e : state.market().warehouse().entrySet()) {
            for (var g : e.getValue().entrySet()) if (g.getValue() < 0) out.add("záporný sklad " + e.getKey() + " " + g.getKey());
        }
        for (var e : state.market().stock().entrySet()) if (e.getValue() < 0) out.add("záporná zásoba mesta " + e.getKey());
        for (Listing x : invest.listings.values()) {
            if (x.npc) {
                NpcFirm f = invest.firm(npc, x.id);
                if (f == null) continue;
                int sum = 0;
                for (Map.Entry<String, Integer> o : f.owners().entrySet()) {
                    if (o.getValue() < 0) out.add("záporný podiel " + x.id + " " + o.getKey());
                    sum += o.getValue();
                }
                if (sum != 10_000) out.add("podiely NPC firmy " + x.id + " = " + sum + " bps");
            } else {
                long sum = 0;
                for (Map.Entry<String, Long> o : x.holders.entrySet()) {
                    if (o.getValue() < 0) out.add("záporné akcie " + x.id + " " + o.getKey());
                    sum += o.getValue();
                }
                if (sum != Listing.SHARES) out.add("akcie firmy " + x.id + " = " + sum);
            }
        }
        for (var f : invest.funds.values()) {
            for (var h : f.holders.entrySet()) if (h.getValue().units < 0) out.add("záporné podiely fondu " + f.id + " " + h.getKey());
        }
        // Čo má fond požičané, presne sedí s dlhopismi, ktoré drží.
        for (var f : invest.funds.values()) {
            long lent = 0;
            for (var b : capital.bonds.bonds) if (b.status == sk.realms.economy.capital.BondBook.RUNNING) lent += b.holders.getOrDefault(f.accountId(), 0L);
            if (lent != f.lent) out.add("požičané fondu " + f.id + ": " + f.lent + " ≠ dlhopisy " + lent);
        }
        return out;
    }

    /** Peniaze, ktoré dnes existujú (mínus všetkých účtov, čo smú do mínusu). */
    public long moneySupply() { return ledger().moneySupply(); }
}
