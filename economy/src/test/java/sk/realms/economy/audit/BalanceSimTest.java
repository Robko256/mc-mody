package sk.realms.economy.audit;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import sk.realms.economy.audit.AuditWorld.Player;
import sk.realms.economy.commerce.ShopBook;
import sk.realms.economy.core.MarketGood;
import sk.realms.economy.core.TxType;
import sk.realms.economy.core.company.Company;
import sk.realms.economy.core.company.CompanyType;
import sk.realms.economy.core.company.Employment;
import sk.realms.economy.core.company.LegalForm;
import sk.realms.economy.finance.Loan;
import sk.realms.economy.invest.Fund;
import sk.realms.economy.invest.InvestMarket;
import sk.realms.economy.invest.Listing;

/**
 * Meranie vyváženia čísel (docs/economy/37): viac seedov, dva herné roky, stratégie sporiteľ, investor, podnikateľ, dlžník
 * a podvodník. Vypíše ročné výnosy v percentách; zlyhá len pri porušení účtovných pravidiel. Počet seedov sa dá zmeniť
 * vlastnosťou {@code balance.seeds}.
 */
class BalanceSimTest {
    static final long START = 600_000;
    static final int YEAR = 56;
    /** Predajne sa merajú dlhšie (meno sa buduje týždne) a prepočítajú na herný rok. */
    static final int SHOP_DAYS = 364;
    static final int YEARS = 6;
    static final int WARMUP = 29;
    static final String BREAD = "minecraft:bread";
    static final int SEEDS = Integer.getInteger("balance.seeds", 12);

    /** Ročné výnosy v % podľa stratégie (jedna hodnota na seed a rok). */
    private final Map<String, List<Double>> returns = new LinkedHashMap<>();
    private final StringBuilder macro = new StringBuilder();

    @Test
    void balance() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            finance(seed);
            business(seed);
        }
        StringBuilder out = new StringBuilder("[bal] ročný výnos v % (" + SEEDS + " seedov × " + YEARS + " roky): najhorší | medián | najlepší | priemer | stratových rokov\n");
        for (var e : returns.entrySet()) {
            List<Double> v = new ArrayList<>(e.getValue());
            v.sort(null);
            double avg = v.stream().mapToDouble(Double::doubleValue).average().orElse(0);
            long neg = v.stream().filter(x -> x < 0).count();
            long out25 = v.stream().filter(x -> x < -25.5 || x > 40.5).count();
            out.append(String.format("[bal] %-34s %8.1f | %8.1f | %8.1f | %8.1f | %3d %%  (n=%d, 10. a 90. percentil %.1f / %.1f, mimo −25 až +40: %d)%n", e.getKey(), v.getFirst(), v.get(v.size() / 2), v.getLast(), avg,
                    neg * 100 / v.size(), v.size(), v.get(v.size() / 10), v.get(v.size() * 9 / 10), out25));
        }
        System.out.println(out);
        System.out.println(macro);
    }

    private void add(String key, double pct) { returns.computeIfAbsent(key, k -> new ArrayList<>()).add(pct); }

    // ---------------------------------------------------------------- financie

    private void finance(long seed) {
        AuditWorld w = new AuditWorld(seed, 30_000);
        w.invest.seed = seed * 7_919 + 13;
        w.run(WARMUP);
        long supply0 = w.moneySupply();
        long house0 = households(w);
        Map<String, Player> funds = new LinkedHashMap<>();
        for (Fund f : w.invest.funds.values()) {
            if (!f.companyId.isEmpty()) continue;
            Player p = w.player("fond_" + f.type.key());
            w.grant(p.account(), START);
            w.invest.invest(w.investCtx(), p.account(), f.id, START);
            funds.put(f.type.key(), p);
        }
        Player holder = w.player("akcionar"), debtor = w.player("dlznik"), fraud = w.player("podvodnik"), mate = w.player("komplic"), idle = w.player("pasivny");
        for (Player p : List.of(holder, debtor, fraud, mate, idle)) w.grant(p.account(), START);
        List<Listing> ls = open(w);
        for (Listing l : ls) buyMax(w, holder.account(), l, START / ls.size());
        long invested = START - w.balance(holder.account());
        String fraudCo = w.found(fraud, "Fasáda", CompanyType.SHOP, LegalForm.JOINT_STOCK, 180_000);
        long playersIn = 0;
        for (Player p : w.players) playersIn += w.wealth(p);

        Map<String, long[]> stock = new LinkedHashMap<>(); // cena na začiatku roka, dividendy na akciu v centoch
        Map<String, Long> last = new LinkedHashMap<>();
        for (Player p : w.players) last.put(p.id(), w.wealth(p) - w.finance.credit.debt(p.account()));
        List<String> bad = new ArrayList<>();
        long market0 = w.balance(InvestMarket.MARKET_ACCOUNT);
        for (int year = 0; year < YEARS; year++) {
            stock.clear();
            for (Listing l : open(w)) stock.put(l.id, new long[]{l.price, 0, 0});
            for (int d = 0; d < YEAR; d++) {
                var c = w.ctx();
                var ic = w.investCtx();
                // dlžník: berie úvery bez zástavy aj na zástavu akcií, kupuje akcie, spláca len z toho, čo má
                if (d % 7 == 0) {
                    List<Listing> open = open(w);
                    for (var b : w.npc.banks()) {
                        long free = w.finance.credit.freeLimit(c, debtor.account());
                        if (free >= 100) w.finance.credit.take(c, debtor.account(), debtor.id(), b.id(), free, 26, Loan.NONE, "", 0);
                        for (Listing l : open) {
                            long have = w.invest.shares(ic, l, debtor.account());
                            long worth = w.finance.credit.collateralValue(c, Loan.SHARES, l.id, have);
                            if (have > 0 && worth >= 100) w.finance.credit.take(c, debtor.account(), debtor.id(), b.id(), worth, 26, Loan.SHARES, l.id, have);
                        }
                    }
                    if (!open.isEmpty()) buyMax(w, debtor.account(), open.get((d / 7) % open.size()), w.balance(debtor.account()) - 6_000);
                }
                // podvodník s komplicom: točené tržby, potom vstup na burzu
                if (d % 7 == 3 && w.state.companies().company(fraudCo).map(Company::active).orElse(false)) {
                    String acc = Company.accountId(fraudCo);
                    long amount = Math.min(450_000, w.balance(mate.account()));
                    w.ledger().transfer(TxType.CARD_PAYMENT, mate.account(), acc, amount, "tovar", null, w.day, 0);
                    w.state.companies().withdraw(fraudCo, fraud.account(), Math.max(0, w.balance(acc) - 180_000), null, w.day, 0);
                    w.ledger().transfer(TxType.TRANSFER, fraud.account(), mate.account(), Math.min(w.balance(fraud.account()), amount), "späť", null, w.day, 0);
                    if (!w.invest.listings.containsKey(fraudCo) && w.invest.listingCheck(ic, fraudCo) == InvestMarket.Refusal.NONE) {
                        w.state.companies().deposit(fraudCo, fraud.account(), w.balance(fraud.account()), null, w.day, 0);
                        var lr = w.invest.list(ic, fraud.account(), fraud.id(), fraudCo, 300);
                        w.invest.dividend(ic, fraud.id(), fraudCo, Math.max(0, w.balance(acc) - 180_000));
                        if (!lr.ok()) w.state.companies().withdraw(fraudCo, fraud.account(), Math.max(0, w.balance(acc) - 180_000), null, w.day, 0);
                    }
                }
                w.nextDay();
                if (seed == 1 && w.day % 28 == 0) {
                    StringBuilder sb = new StringBuilder("[cen] deň " + w.day + ":");
                    for (Listing l : w.invest.listings.values()) {
                        if (!l.npc) continue;
                        var f = w.invest.firm(w.npc, l.id);
                        sb.append(String.format(" %s %d/%d z%d%s", l.id.substring(0, 4), l.price / 100, l.value / 100, f == null ? 0 : f.lastWeekProfit(), f != null && f.distress() > 0 ? "!" : ""));
                    }
                    macro.append(sb).append('\n');
                }
                for (Listing l : w.invest.listings.values()) {
                    var f = l.npc ? w.invest.firm(w.npc, l.id) : null;
                    if (f != null && f.distress() > 1 && stock.containsKey(l.id)) stock.get(l.id)[2]++;
                }
                if (w.day % 7 == 0) {
                    for (Listing l : w.invest.listings.values()) {
                        long[] s = stock.get(l.id);
                        if (s != null && l.npc) s[1] += l.dividend * 100 / Listing.SHARES;
                    }
                }
                if (bad.isEmpty()) bad.addAll(w.violations());
            }
            for (var e : stock.entrySet()) {
                Listing l = w.invest.listings.get(e.getKey());
                long[] s = e.getValue();
                // zaniknutá firma = strata celej investície
                double r = l == null ? -100 : (l.price - s[0] + s[1]) * 100.0 / s[0];
                if (r < -26 || r > 41) macro.append(String.format("[ext] seed %d rok %d %s: %.1f %% (cena %d → %d, dividendy %d, ťažkosti %d dní)%n", seed, year + 1, e.getKey(), r, s[0], l == null ? 0 : l.price, s[1], s.length > 2 ? s[2] : 0));
                add(l == null ? "  krach firmy (strata celej akcie)" : s[2] > 0 ? "  akcia firmy v reštrukturalizácii" : "  akcia zdravej firmy", r);
                add("akcia jednej NPC firmy", r);
                add("  z toho dividenda", s[1] * 100.0 / s[0]);
            }
            for (Player p : w.players) {
                long now = w.wealth(p) - w.finance.credit.debt(p.account());
                long before = last.put(p.id(), now);
                String name = p.name().startsWith("fond_") ? "fond mesta: " + p.name().substring(5) : p.name();
                if (p == mate || p == idle) continue;
                if (p == fraud) now += w.wealth(mate) - START;
                if (p == holder && year == 0) add("akcionár (len vložené do akcií)", (now - before) * 100.0 / Math.max(1, invested));
                add(name, (now - before) * 100.0 / Math.max(1, before));
            }
            long playersNow = 0;
            for (Player p : w.players) playersNow += w.wealth(p) - w.finance.credit.debt(p.account());
            macro.append(String.format("[mak] seed %d rok %d: peniaze %,d → %,d, domácnosti %,d → %,d, hráči spolu %+,d, účet burzy %+,d, košík %d %%, NPC firmy %d, banky %d, sadzba CB %d%n",
                    seed, year + 1, supply0, w.moneySupply(), house0, households(w), playersNow - playersIn, market0 - w.balance(InvestMarket.MARKET_ACCOUNT), basket(w),
                    w.npc.firms().stream().filter(f -> f.active()).count(), w.npc.banks().stream().filter(b -> b.active()).count(), w.state.centralBank().baseRateBps()));
        }
        if (seed == 1) macro.append("[mak] zdroje a zániky peňazí (seed 1):").append(w.flowReport()).append('\n');
        assertTrue(bad.isEmpty(), bad.toString());
    }

    // ---------------------------------------------------------------- podnikanie

    /** Čo všetko firma pre kvalitu robí: mzda predavačov (trieda), suroviny, vybavenie, reklama. */
    private record Setup(String name, int wageClass, int materials, int equipment, int advert, double[] prices) {
    }

    private static final double[] LOW = {0.9, 1.0, 1.15, 1.3}, HIGH = {1.15, 1.3, 1.5, 1.75};
    private static final Setup WEAK = new Setup("slabá", 0, 0, 0, 0, LOW), GOOD = new Setup("dobrá", 1, 2, 3, 2, HIGH);
    private static final List<Setup> STEPS = List.of(new Setup("len vyučení predavači", 1, 0, 0, 0, LOW), new Setup("len lepšie suroviny", 0, 2, 0, 0, LOW),
            new Setup("len vybavenie", 0, 0, 3, 0, LOW), new Setup("len reklama", 0, 0, 0, 2, LOW), new Setup("majstri a všetko", 2, 2, 3, 3, HIGH));

    /**
     * Pekárne, každá vo vlastnom svete (aby si nekonkurovali): dobre vedená (vyučení predavači, lepšie suroviny, vybavenie,
     * reklama) a slabá (robotníci, nič navyše), tovar z vlastnej výroby alebo z trhu mesta. Každá skúša viac cien; počíta sa
     * tá najlepšia, teda firma, ktorá si cenu nastavila dobre.
     */
    private void business(long seed) {
        for (Setup setup : List.of(GOOD, WEAK)) {
            for (boolean ownGoods : new boolean[]{true, false}) {
                String line = best(seed, setup, ownGoods, "pekáreň " + setup.name() + (ownGoods ? ", vlastný tovar" : ", tovar z trhu") + " (z imania 30 000)");
                if (seed <= 2) macro.append(String.format("[pek] seed %d %s, %s: %s%n", seed, setup.name(), ownGoods ? "vlastný tovar" : "tovar z trhu", line));
            }
        }
        if (seed <= 3) for (Setup setup : List.of(GOOD, WEAK)) {
            String line = best(seed, setup, true, "cukráreň (torty) " + setup.name() + ", vlastný tovar (z imania 30 000)", "minecraft:cake");
            if (seed == 1) macro.append(String.format("[pek] torty %s: %s%n", setup.name(), line));
        }
        if (seed == 1) for (Setup setup : STEPS) macro.append(String.format("[pek] krok „%s“: %s%n", setup.name(), best(seed, setup, true, null)));
    }

    private String best(long seed, Setup setup, boolean ownGoods, String key) { return best(seed, setup, ownGoods, key, BREAD); }

    private String best(long seed, Setup setup, boolean ownGoods, String key, String item) {
        double best = -1e9;
        String bestLine = "";
        for (double mult : setup.prices()) {
            AuditWorld w = new AuditWorld(seed, 30_000);
            w.invest.seed = seed * 7_919 + 13;
            w.run(WARMUP);
            Player p = w.player("pekar");
            w.grant(p.account(), START);
            long capital = 90_000;
            String id = w.found(p, "Pekáreň", CompanyType.BAKERY, LegalForm.LLC, capital);
            var shops = w.commerce.shops;
            shops.open(w.ctx(), id, "a");
            ShopBook.Shop shop = shops.shops.get(id);
            shops.put(w.ctx(), w.commerceRules, shop, item, ownGoods ? 1_000 : 1);
            w.state.companies().employ(id, new Employment("npc:workers", w.npc.groups().getFirst().accountId(), true, 3, w.npc.marketWage(w.npcRules, setup.wageClass(), null), w.day, setup.wageClass()), w.day);
            shop.materials = setup.materials();
            shop.advert = setup.advert();
            for (int i = 0; i < setup.equipment(); i++) shops.upgrade(w.ctx(), w.commerceRules, shop);
            if (!ownGoods) shops.refill(w.ctx(), shop, item, 600);
            long start = w.wealth(p);
            List<String> bad = new ArrayList<>();
            long sold = 0, revenue = 0;
            long supply0 = w.moneySupply() - START, house0 = households(w);
            for (int d = 0; d < SHOP_DAYS; d++) {
                ShopBook.Line l = shop.line(item);
                if (l != null) {
                    if (ownGoods) l.stock = 1_000;
                    if (l.usual > 0) l.price = Math.max(1, Math.round(l.usual * mult));
                }
                w.nextDay();
                sold += shop.soldItems;
                revenue += shop.revenue;
                if (bad.isEmpty()) bad.addAll(w.violations());
            }
            assertTrue(bad.isEmpty(), bad.toString());
            double r = (w.wealth(p) - start) * 100.0 / capital * YEAR / SHOP_DAYS;
            if (seed == 1 && key != null && ownGoods) macro.append(String.format("[pem] " + item.substring(10) + " %s pri cene %d %%: peniaze mesta bez hráča %,d → %,d, domácnosti %,d → %,d, zisk hráča %+,d, firmy %d%n", setup.name(), Math.round(mult * 100),
                    supply0, w.moneySupply() - w.wealth(p), house0, households(w), w.wealth(p) - start, w.npc.firms().stream().filter(f -> f.active()).count()));
            if (r > best) {
                best = r;
                bestLine = String.format("cena %d %% bežnej, denne %d ks a tržba %d €, meno %.2f, zisk za rok %+,d €", Math.round(mult * 100), sold / SHOP_DAYS, revenue / SHOP_DAYS, shop.name, (w.wealth(p) - start) * YEAR / SHOP_DAYS);
            }
        }
        if (key != null) add(key, best);
        return bestLine;
    }

    // ---------------------------------------------------------------- pomôcky

    private static List<Listing> open(AuditWorld w) {
        List<Listing> ls = new ArrayList<>(w.invest.listings.values());
        ls.removeIf(l -> l.halted || !l.npc);
        return ls;
    }

    private static long households(AuditWorld w) {
        long sum = w.npc.groups().stream().mapToLong(g -> w.balance(g.accountId())).sum();
        for (Fund f : w.invest.funds.values()) for (var g : w.npc.groups()) sum += f.value(g.accountId());
        return sum;
    }

    private static long buyMax(AuditWorld w, String account, Listing l, long budget) {
        var ic = w.investCtx();
        long hi = Math.min(Listing.SHARES, w.invest.shares(ic, l, InvestMarket.MARKET_ACCOUNT)), lo = 0;
        budget = Math.min(budget, w.balance(account));
        while (lo < hi) {
            long mid = (lo + hi + 1) / 2;
            if (w.invest.buyCost(ic.rules(), l, mid) <= budget) lo = mid; else hi = mid - 1;
        }
        return lo > 0 && w.invest.buy(ic, account, l.id, lo).ok() ? lo : 0;
    }

    private static long basket(AuditWorld w) {
        long sum = 0;
        for (MarketGood g : w.marketRules().goods()) sum += w.state.market().mid(g.id(), w.marketRules()) * 100 / Math.max(1, g.basePrice());
        return sum / w.marketRules().goods().size();
    }


    /** Štyri herné roky bez hráčov: kde sú peniaze mesta. Domácnosti nesmú chudobnieť. */
    @Test
    void longRunWithoutPlayers() {
        StringBuilder out = new StringBuilder();
        for (long seed = 1; seed <= Math.min(3, SEEDS); seed++) {
            AuditWorld w = new AuditWorld(seed, 30_000);
            w.invest.seed = seed * 7_919 + 13;
            for (int d = 0; d <= 26 * YEAR; d++) {
                if (d == 28 || d > 0 && d % (13 * YEAR) == 0) {
                    Map<String, Long> by = new java.util.TreeMap<>();
                    for (var a : w.ledger().accounts()) {
                        if (a.balance() == 0 || a.mayGoNegative()) continue;
                        String k = a.id().replaceAll("^(household|magnate|fund|company|npcfirm|firm|bank|insurer|trade)[:_].*", "$1");
                        by.merge(k, a.balance(), Long::sum);
                    }
                    out.append(String.format("[dlh] seed %d deň %4d: peniaze %,d, domácnosti s fondmi %,d, košík %d %%, firmy %d, sadzba %d | %s%n", seed, d, w.moneySupply(), households(w), basket(w),
                            w.npc.firms().stream().filter(f -> f.active()).count(), w.state.centralBank().baseRateBps(), by));
                }
                if (d > 0 && d % YEAR == 0 && d <= 10 * YEAR) {
                    long lent = 0, funds = 0;
                    for (Fund f : w.invest.funds.values()) {
                        lent += f.lent;
                        funds += f.assets();
                    }
                    out.append(String.format("[emi] seed %d rok %d: mzda %.0f, nezamestnanosť %d, fondy %,d, požičané %,d, dlhopisov %d, nesplatených %d, dlhopisový podiel %d, zmiešaný %d, firmy %d, domácnosti %,d%n", seed, d / YEAR, w.npc.baseWage(w.npcRules),
                            w.npc.unemploymentBps(), funds, lent, w.capital.bonds.bonds.stream().filter(b -> b.status == 0).count(), w.capital.bonds.bonds.stream().filter(b -> b.status == 2).count(),
                            w.invest.funds.get("city_bond").nav, w.invest.funds.get("city_mixed").nav, w.npc.activeFirms().size(), households(w)));
                }
                if (seed == 1 && (d == 28 || d == 26 * YEAR)) out.append("[tok] deň " + d + w.flowReport().replace("\n", "\n[tok]")).append('\n');
                w.nextDay();
            }
            assertTrue(w.violations().isEmpty(), w.violations().toString());
        }
        System.out.println(out);
    }
}
