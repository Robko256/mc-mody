package sk.realms.governance.world;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import sk.realms.economy.capital.BondBook;
import sk.realms.economy.capital.CapitalRules;
import sk.realms.economy.capital.CapitalState;
import sk.realms.economy.core.Leg;
import sk.realms.economy.core.TxType;
import sk.realms.economy.finance.Finance;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;
import sk.realms.economy.npc.NpcFirm;
import sk.realms.economy.world.CapitalService;
import sk.realms.economy.world.FinanceService;
import sk.realms.governance.core.Diplomacy;
import sk.realms.governance.core.Nation;
import sk.realms.governance.core.Power;
import sk.realms.governance.core.Realm;
import sk.realms.governance.core.State;
import sk.realms.governance.net.GovView;

/**
 * Majetok štátu: akcie, znárodnenie, investičný fond a dlhopisy. Všetko robí Economy na účte pokladnice, dividendy aj úroky
 * preto chodia samé. Rozhoduje hráč, ktorému ústava dáva rozpočet.
 */
public final class StateProperty {
    /** Koľko dní po znárodnení nesmie prísť ďalšie. */
    public static final int WAIT = 28;

    private StateProperty() {
    }

    private static boolean rules(State s, UUID who) { return who.equals(Realm.decidingPlayer(s, Realm.decider(s, Power.BUDGET))); }

    private static Realm.Refusal refusal(InvestMarket.Refusal r) {
        return switch (r) {
            case FUNDS -> Realm.Refusal.MONEY;
            case NOT_FOUND -> Realm.Refusal.NOT_FOUND;
            case AMOUNT -> Realm.Refusal.AMOUNT;
            default -> Realm.Refusal.MARKET;
        };
    }

    /** Kladný počet = kúpa akcií, záporný = predaj. */
    static Realm.Refusal shares(Finance.Ctx c, State s, UUID who, String id, int count) {
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        var out = count > 0 ? c.invest().buy(c.investCtx(), s.account(), id, count) : c.invest().sell(c.investCtx(), s.account(), id, -(long) count);
        if (!out.ok()) return refusal(out.refusal());
        Listing l = c.invest().listings.get(id);
        s.record(c.day(), count > 0 ? "shares.buy" : "shares.sell", name(l), Integer.toString(Math.abs(count)), Long.toString(out.amount()));
        return Realm.Refusal.NONE;
    }

    /** Štát prevezme všetky akcie firmy a ostatným majiteľom zaplatí 0, 50 alebo 100 % ich ceny. */
    static Realm.Refusal seize(Finance.Ctx c, Realm realm, State s, UUID who, String id, int percent) {
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (percent != 0 && percent != 50 && percent != 100) return Realm.Refusal.NOT_FOUND;
        Listing l = c.invest().listings.get(id);
        NpcFirm f = l == null || !l.npc ? null : c.npc().firm(id);
        if (f == null) return Realm.Refusal.NOT_FOUND;
        if (s.seized > 0 && c.day() - s.seized < WAIT) return Realm.Refusal.NOT_YET;
        List<Leg> legs = new ArrayList<>();
        List<String> owners = f.owners().keySet().stream().filter(o -> !o.equals(s.account())).toList();
        long bill = 0;
        for (String o : owners) {
            long part = c.invest().shares(c.investCtx(), l, o) * l.price * percent / 10_000;
            if (part <= 0 || !c.ledger().hasAccount(o)) continue;
            legs.add(new Leg(s.account(), o, part));
            bill += part;
        }
        if (owners.isEmpty()) return Realm.Refusal.SAME;
        if (bill > c.ledger().balance(s.account())) return Realm.Refusal.MONEY;
        if (!legs.isEmpty() && !c.ledger().post(TxType.STATE_TRANSFER, legs, "seize " + id, null, c.day(), c.day() * 24_000L).ok()) return Realm.Refusal.MONEY;
        for (String o : owners) c.invest().transfer(c.investCtx(), id, o, s.account(), Listing.SHARES);
        // Obyvatelia vlastnia aj zlomky akcie, ktoré prevod nechá pri nich; štát preberá celú firmu.
        f.owners().keySet().removeIf(o -> !o.equals(s.account()));
        f.owners().put(s.account(), (int) Listing.SHARES * 10);
        s.seized = c.day();
        realm.seized(s, name(l), percent, c.day());
        return Realm.Refusal.NONE;
    }

    /** Vklad do fondu (kladná suma) alebo výber. */
    static Realm.Refusal trust(Finance.Ctx c, State s, UUID who, String id, int amount) {
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        if (amount == 0) return Realm.Refusal.AMOUNT;
        var out = amount > 0 ? c.invest().invest(c.investCtx(), s.account(), id, amount) : c.invest().redeem(c.investCtx(), s.account(), id, -(long) amount);
        if (!out.ok()) return refusal(out.refusal());
        s.record(c.day(), amount > 0 ? "trust.in" : "trust.out", Long.toString(out.amount()));
        return Realm.Refusal.NONE;
    }

    static Realm.Refusal bond(Finance.Ctx c, CapitalRules rules, CapitalState state, State s, UUID who, int amount, int rate, int days) {
        if (!rules(s, who)) return Realm.Refusal.NOT_HEAD;
        var out = state.bonds.issueState(c, rules, state, s.account(), s.name, amount, rate, days);
        if (!out.ok()) return switch (out.refusal()) {
            case AMOUNT -> Realm.Refusal.AMOUNT;
            case TOO_MANY -> Realm.Refusal.FULL;
            default -> Realm.Refusal.MARKET;
        };
        s.record(c.day(), "bond", Long.toString(out.amount()), Integer.toString(rate / 100), Integer.toString(days));
        return Realm.Refusal.NONE;
    }

    /** Nesplatený štátny dlhopis zhorší dôveru ľudí; beží raz denne. */
    static void day(MinecraftServer server, State s) {
        if (CapitalService.state(server).bonds.bonds.stream().anyMatch(b -> b.issuer.equals(s.account()) && b.status == BondBook.DEFAULT)) s.distrust = Math.max(s.distrust, 10);
    }

    /** Mestská firma má v burzovom zozname kľúč mena; mriežka klientovi povie, že ho má preložiť. */
    private static String name(Listing l) { return l.npc ? "#" + l.name + ".short" : l.name; }

    static void view(GovView v, Realm realm, State s, ServerPlayer sp) {
        MinecraftServer server = sp.level().getServer();
        Finance.Ctx c = FinanceService.ctx(server);
        String me = Diplomacy.key(s);
        for (String other : Diplomacy.others(realm, s)) {
            Nation n = realm.nation(other);
            State x = Diplomacy.state(realm, other);
            var rel = Diplomacy.relation(realm, me, other);
            var pacts = new java.util.LinkedHashMap<String, GovView.Pact>();
            for (var k : sk.realms.governance.core.Treaty.Kind.values()) {
                var now = Diplomacy.active(realm, me, other, k);
                pacts.put(k.name(), new GovView.Pact(now != null, Diplomacy.offered(realm, me, other, k) != null, now == null || now.ends < 0 ? -1 : (int) (now.ends - v.day),
                        n == null ? java.util.Map.of() : Diplomacy.wants(realm, s, n, k)));
            }
            var league = Diplomacy.league(realm, other);
            v.lands.add(new GovView.Land(other, n != null ? n.word() : x.name, n != null, n != null ? n.form : x.constitution.form, n != null ? n.ruler.name : x.headName,
                    n != null ? n.flag.code() : x.flag.code(), n != null ? n.people : x.population, rel.value, rel.why, n == null ? 0 : Diplomacy.duty(realm, s, n, true),
                    n == null ? 0 : Diplomacy.duty(realm, s, n, false), Diplomacy.closed(realm, s, other), league == null ? "" : league.name, pacts,
                    n == null || v.league == null ? java.util.Map.of() : Diplomacy.wants(realm, s, n, v.league.level, v.league.fee)));
        }
        if (realm.states.getFirst() != s) return;
        v.seizeWait = s.seized == 0 ? 0 : Math.max(0, s.seized + WAIT - v.day);
        for (Listing l : c.invest().listings.values()) {
            if (l.halted) continue;
            long own = c.invest().shares(c.investCtx(), l, s.account());
            v.shares.add(new GovView.Share(l.id, name(l), l.npc, l.price, own, c.invest().shares(c.investCtx(), l, InvestMarket.MARKET_ACCOUNT), (Listing.SHARES - own) * l.price / 100, l.dividend));
        }
        v.shares.sort(java.util.Comparator.comparingLong((GovView.Share x) -> -x.own()).thenComparingLong(x -> -x.price()));
        for (Fund f : c.invest().funds.values()) if (f.companyId.isEmpty()) v.trusts.add(new GovView.Trust(f.id, f.type.name().toLowerCase(java.util.Locale.ROOT), f.value(s.account()), f.nav * 100 / Fund.NAV_START));
        for (BondBook.Bond b : CapitalService.state(server).bonds.bonds) if (b.issuer.equals(s.account()) && b.status != BondBook.PAID) v.bonds.add(new GovView.Bond(b.left(), b.rateBps / 100, b.due, b.status));
    }
}
